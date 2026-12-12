package com.tacz.guns.client.particle;

import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.config.client.RenderConfig;
import com.tacz.guns.client.resource.GunDisplayInstance;
import com.tacz.guns.client.resource.index.ClientAmmoIndex;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import javax.annotation.Nullable;
import com.tacz.guns.init.ModBlocks;
import com.tacz.guns.particles.BulletHoleOption;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.renderer.state.level.QuadParticleRenderState;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.NotNull;
import org.joml.Quaternionf;

/**
 * Author: Forked from MrCrayfish, continued by Timeless devs
 * 26.2: TextureSheetParticle → SingleQuadParticle, render → extract
 */
public class BulletHoleParticle extends SingleQuadParticle {
    private final Direction direction;
    private final float surfaceOffset;
    private final BlockPos pos;
    private int uOffset;
    private int vOffset;
    private float textureDensity;

    public BulletHoleParticle(ClientLevel world, double x, double y, double z, Direction direction, BlockPos pos, String ammoId, String gunId, String gunDisplayId) {
        this(world, x, y, z, direction, pos, ImpactStyle.resolve(ammoId, gunId, gunDisplayId));
    }

    private BulletHoleParticle(ClientLevel world, double x, double y, double z, Direction direction, BlockPos pos, ImpactStyle style) {
        super(world, x, y, z, getSpriteForPos(pos));
        this.direction = direction;
        this.surfaceOffset = this.random.nextFloat() * .005f + .005f;
        this.pos = pos;
        this.lifetime = this.getLifetimeFromConfig(world);
        this.hasPhysics = false;
        this.gravity = 0.0F;
        this.quadSize = 0.05F;
        if (!style.decal() || world.getBlockState(pos).is(ModBlocks.TARGET) || shouldRemove()) remove();
        float[] color = style.gun == null ? null : style.gun.getTracerColor();
        if (color == null && style.ammo != null) color = style.ammo.getTracerColor();
        if (color != null) setColor(color[0], color[1], color[2]);
        this.alpha = 0.9F;
    }

    private record ImpactStyle(@Nullable ClientAmmoIndex ammo, @Nullable GunDisplayInstance gun) {
        static ImpactStyle resolve(String ammo, String gun, String display) {
            var a = Identifier.tryParse(ammo);
            var g = Identifier.tryParse(gun);
            return new ImpactStyle(a == null ? null : TimelessAPI.getClientAmmoIndex(a).orElse(null),
                    g == null ? null : TimelessAPI.getGunDisplay(Identifier.tryParse(display), g).orElse(null));
        }

        boolean decal() {
            Boolean override = gun == null ? null : gun.getBulletHoleEnabled();
            return override != null ? override : ammo == null || ammo.isBulletHoleEnabled();
        }
    }

    private static TextureAtlasSprite getSpriteForPos(BlockPos pos) {
        Minecraft minecraft = Minecraft.getInstance();
        Level world = minecraft.level;
        if (world != null) {
            BlockState state = world.getBlockState(pos);
            return minecraft.getModelManager().getBlockStateModelSet().getParticleMaterial(state).sprite();
        }
        // Fallback: should not normally happen
        return minecraft.getModelManager().getBlockStateModelSet().missingModel().particleMaterial().sprite();
    }

    private int getLifetimeFromConfig(ClientLevel world) {
        int configLife = RenderConfig.BULLET_HOLE_PARTICLE_LIFE.get();
        if (configLife <= 1) {
            return configLife;
        }
        return configLife + world.getRandom().nextInt(configLife / 2);
    }

    @Override
    protected void setSprite(TextureAtlasSprite sprite) {
        super.setSprite(sprite);
        this.uOffset = this.random.nextInt(16);
        this.vOffset = this.random.nextInt(16);
        // 材质应该都是方形
        this.textureDensity = (sprite.getU1() - sprite.getU0()) / 16.0F;
    }

    @Override
    protected float getU0() {
        return this.sprite.getU0() + this.uOffset * this.textureDensity;
    }

    @Override
    protected float getV0() {
        return this.sprite.getV0() + this.vOffset * this.textureDensity;
    }

    @Override
    protected float getU1() {
        return this.getU0() + this.textureDensity;
    }

    @Override
    protected float getV1() {
        return this.getV0() + this.textureDensity;
    }

    @Override
    public void tick() {
        super.tick();
        if (shouldRemove()) {
            this.remove();
        }
    }

    /**
     * <b>第 8 轮修复：击碎方块时天上出现会变大的怪异方片。</b>
     *
     * <p>原代码写的是：</p>
     * <pre>
     * this.extractRotatedQuad(state, quaternion, red, green, blue, alphaFade);
     * </pre>
     *
     * <p>看起来像是"传旋转 + 颜色"，但 {@code SingleQuadParticle} 里<b>没有</b>
     * 接收颜色的重载（反编译确认，只有三个）：</p>
     * <pre>
     * extractRotatedQuad(QuadParticleRenderState, Camera, Quaternionf, float partialTick)
     * extractRotatedQuad(QuadParticleRenderState, Quaternionf, float x, float y, float z, float partialTick)
     * </pre>
     *
     * <p>于是这次调用被静默绑定到了第二个重载 —— <b>把 r/g/b 当成了 x/y/z 坐标</b>，
     * 把 alpha 当成了 partialTick。颜色是 0~1 的浮点，所以四边形被画在
     * "相对摄像机 (r, g, b)"这个<b>固定偏移</b>处（+x 偏东、+z 偏南、+y 在上方），
     * 与实际弹孔位置完全无关 —— 这就是你看到的"固定出现在西-西南方向屏幕上方"。</p>
     *
     * <p>而颜色取自枪械/弹药的 <b>tracerColor</b>，所以<b>不同枪械出现在不同位置</b>；
     * 随着 {@code colorPercent} 衰减到 0，坐标也趋近摄像机原点，
     * 视觉上就是"逐渐变大后消失"，生命周期约 60 tick ≈ 3 秒 —— 与反馈逐条吻合。</p>
     *
     * <p>正确做法：位置必须是相机相对坐标（无额外偏移时可用带 Camera 的重载）；
     * 颜色则通过 {@code rCol/gCol/bCol/alpha} 字段传递（父类 {@code extractRotatedQuad}
     * 内部用 {@code ARGB.colorFromFloat(this.alpha, this.rCol, this.gCol, this.bCol)} 取值）。</p>
     *
     * <p>弹孔朝向修复同步自姊妹仓 TaCZ_Renovated 26.3 的 9e2ad58f0a97（经 26.2 R3-hotfix3 回移后
     * 于 2026-10-21 同步回本线）：{@code Direction#getRotation()} 把局部 +Y 转到命中面法线，
     * 但 {@code QuadParticleRenderState} 从 XY 平面四角（局部 +Z 法线）生成顶点。
     * 因此先做 Rx(-90°) 的 +Z→+Y 基变换，末尾 Rz(180°) 保留原 XZ 四边形的 UV 走向。
     * 原实现局部 Y 的 0.01×quadSize 防 z-fighting 偏移，改为沿命中面法线移动位置，
     * 再把显式计算的相机相对坐标传入六参数重载，不能把颜色当成坐标。</p>
     */
    @Override
    public void extract(QuadParticleRenderState state, Camera camera, float partialTicks) {
        // 0 - 30 tick 内，从 15 亮度到 0 亮度
        int light = Math.max(15 - this.age / 2, 0);

        // 颜色，逐渐渐变到 0 0 0，也就是黑色
        float colorPercent = light / 15.0f;

        // 透明度，逐渐变成 0，也就是透明
        double threshold = RenderConfig.BULLET_HOLE_PARTICLE_FADE_THRESHOLD.get() * this.lifetime;
        float fade = 1.0f - (float) (Math.max(this.age - threshold, 0) / (this.lifetime - threshold));

        // 备份基色，渲染时临时写入父类字段（父类从这些字段取色），渲染完再还原，
        // 避免把衰减后的颜色累积回基色。
        float baseR = this.rCol;
        float baseG = this.gCol;
        float baseB = this.bCol;
        float baseA = this.alpha;
        this.rCol = baseR * colorPercent;
        this.gCol = baseG * colorPercent;
        this.bCol = baseB * colorPercent;
        this.alpha = baseA * fade;
        try {
            // Direction 的局部 +Y 法线约定 → vanilla XY 四边形的局部 +Z 法线约定。
            // 右乘基变换；Rz(180°) 对齐原 XZ 四边形的 UV 走向。
            Quaternionf quaternion = this.direction.getRotation()
                    .mul(new Quaternionf().rotationX(-Mth.HALF_PI).rotateZ(Mth.PI));
            float offset = this.surfaceOffset;
            Vec3 camPos = camera.position();
            float x = (float) (Mth.lerp(partialTicks, this.xo, this.x) - camPos.x()) + this.direction.getStepX() * offset;
            float y = (float) (Mth.lerp(partialTicks, this.yo, this.y) - camPos.y()) + this.direction.getStepY() * offset;
            float z = (float) (Mth.lerp(partialTicks, this.zo, this.z) - camPos.z()) + this.direction.getStepZ() * offset;
            this.extractRotatedQuad(state, quaternion, x, y, z, partialTicks);
        } finally {
            this.rCol = baseR;
            this.gCol = baseG;
            this.bCol = baseB;
            this.alpha = baseA;
        }
    }

    @Override
    public ParticleRenderType getGroup() {
        return ParticleRenderType.SINGLE_QUADS;
    }

    @Override
    protected Layer getLayer() {
        return Layer.TRANSLUCENT_TERRAIN;
    }

    private boolean shouldRemove() {
        return !attached(level, pos, x, y, z);
    }

    private static boolean attached(ClientLevel level, BlockPos pos, double x, double y, double z) {
        final BlockState blockState = level.getBlockState(pos);
        if (blockState.isAir()) {
            return false;
        } else {
            // 阻止弹孔在与方块不构成有效附着时继续渲染
            VoxelShape shape = blockState.getCollisionShape(level, pos);
            if (shape.isEmpty()) {
                return false;
            }
            AABB baseBlockBoundingBox = shape.bounds();
            AABB blockBoundingBox = baseBlockBoundingBox.move(pos);
            boolean intersects = blockBoundingBox.intersects(
                    x - 0.1, y - 0.1, z - 0.1,
                    x + 0.1, y + 0.1, z + 0.1);
            return intersects;
        }
    }

    @Environment(EnvType.CLIENT)
    public static class Provider implements ParticleProvider<BulletHoleOption> {
        private final java.util.Set<SoundEvent> soundsThisTick = new java.util.HashSet<>();
        private long lastTick = Long.MIN_VALUE;
        private java.lang.ref.WeakReference<ClientLevel> lastLevel = new java.lang.ref.WeakReference<>(null);

        private void playStep(ClientLevel level, BlockState state, Vec3 at) {
            var player = Minecraft.getInstance().player;
            if (player == null || player.distanceToSqr(at) > 64 * 64) return;
            if (level != lastLevel.get() || level.getGameTime() != lastTick) {
                lastTick = level.getGameTime();
                lastLevel = new java.lang.ref.WeakReference<>(level);
                soundsThisTick.clear();
            }
            var sound = state.getSounds(level).stepSound().map(net.minecraft.core.Holder::value).orElse(null);
            if (sound != null && soundsThisTick.add(sound)) level.playLocalSound(at.x, at.y, at.z, sound, SoundSource.BLOCKS,
                    0.6F, 0.9F + level.getRandom().nextFloat() * 0.2F, false);
        }

        @Override
        public BulletHoleParticle createParticle(@NotNull BulletHoleOption option, @NotNull ClientLevel world, double x, double y, double z, double pXSpeed, double pYSpeed, double pZSpeed, RandomSource random) {
            var pos = option.getPos();
            var state = world.getBlockState(pos);
            if (state.is(ModBlocks.TARGET) || !attached(world, pos, x, y, z)) return null;
            var style = ImpactStyle.resolve(option.getAmmoId(), option.getGunId(), option.getGunDisplayId());
            var hit = new Vec3(x, y, z);
            // Keep the existing network codec and the server's separate incendiary particle. A
            // disabled decal must not suppress sound, fragments or a pack's custom impact effect.
            HitSurfaceParticleSpawner.spawn(world, hit, option.getDirection(), state, style.ammo, style.gun, option.isIncendiary());
            playStep(world, state, hit);
            return style.decal() && RenderConfig.BULLET_HOLE_PARTICLE_LIFE.get() > 0
                    ? new BulletHoleParticle(world, x, y, z, option.getDirection(), pos, style) : null;
        }
    }
}
