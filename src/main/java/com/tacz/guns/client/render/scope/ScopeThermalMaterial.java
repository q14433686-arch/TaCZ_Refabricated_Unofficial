package com.tacz.guns.client.render.scope;

import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.tacz.guns.mixin.client.ThermalRenderSetupAccessor;
import com.tacz.guns.mixin.client.ThermalRenderTypeAccessor;
import com.tacz.guns.mixin.client.ThermalTextureBindingAccessor;
import net.minecraft.client.renderer.pipeline.RenderPipelines;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.resources.Identifier;
import java.util.HashMap;
import java.util.Map;

/** The heat mask stores surface coverage, not the optical material's translucency.
 * Replay the same model/pose/UVs with texture cutout coverage and ordinary depth testing. */
final class ScopeThermalMaterial {
    /**
     * 无光影：重放与场景里那份深度逐位相同（同一原版着色器、同一矩阵），普通深度测试即可，不加偏移。
     */
    private static final RenderPipeline COVERAGE = coverage("tacz:pipeline/thermal_coverage", "tacz:core/scope_body", false,
            DepthStencilState.DEFAULT);
    /**
     * 光影包：场景深度由光影的实体程序写入（TAA 亚像素抖动、不同的矩阵链），与这里原版矩阵的重放
     * 只差一点点 —— 不处理就是 z-fighting：实体/镜头一动就分块地在热/冷之间跳，正对镜头的面
     * （鸡的正面、史莱姆整只）不显示（FEATURE_VALIDITY_26_3「运动热像丢块和史莱姆缺失」，2026-12 在 Vulkan 上复发）。
     *
     * <p>两层容差，各管一种误差，都由管线/着色器自己施加（GL、Vulkan 一致，不再碰裸 GL）：</p>
     * <ul>
     *   <li><b>坡度偏移</b>（{@code DepthStencilState} depth bias，slope 2）：斜面上亚像素抖动造成的深度差
     *       随坡度放大，按坡度给容差。</li>
     *   <li><b>固定深度微调</b>（{@code thermal_coverage.vsh} 的 {@code THERMAL_DEPTH_NUDGE}）：两条矩阵链的
     *       浮点舍入是近似固定的<b>绝对</b>深度误差。D32F 的 bias 常量单位按深度值指数<b>相对</b>计算，
     *       反向 Z 下几乎为零 —— 只靠 {@code glPolygonOffset(2, 2)} 时正对镜头的面（坡度≈0）全部输掉深度测试，
     *       2026-12-12 玩家截图（Vulkan + Complementary）。数值与穿墙容差的推算见该着色器注释。</li>
     * </ul>
     * <p>26.3 是反向深度，正偏移 = 朝向相机，墙体遮挡照旧（容差远小于一格墙）。
     * 旧的 {@code IrisThermalDepthBias} 只能在 GL 上工作，Vulkan 上为避免 JVM 崩溃被关掉，问题因此复发。</p>
     */
    private static final RenderPipeline COVERAGE_BIASED = coverage("tacz:pipeline/thermal_coverage_biased",
            "tacz:core/thermal_coverage", false,
            new DepthStencilState(DepthStencilState.DEFAULT.depthTest(), DepthStencilState.DEFAULT.writeDepth(), 2f, 2f));
    /**
     * 光影包下的<b>史莱姆和鸡</b>：Complementary 的 {@code FLICKERING_FIX} 专门把这两种实体在裁剪空间里
     * 往相机挪一个常量（{@code gl_Position.z -= 0.0001 + 0.00005·TAA_JITTER²}），场景深度因此比任何
     * 「同一表面」的容差都更近 —— 正对镜头的面在深度测试里全部输掉（2026-12-12 玩家截图：鸡只剩侧面、史莱姆整只消失）。
     * 26.2 线早就处理过（{@code MATCH_SHIFTED_FACE}），26.3 移植时丢了。这里按同一偏移把重放挪过去，
     * 换算与容差见 {@code thermal_coverage.vsh}。挪得更近只会让本来就能通过的片元继续通过（≥ 测试），
     * 所以不需要再画一遍未偏移的版本；不带该修正的光影包上只是这两种实体的遮挡判断放宽约 0.3% 距离。
     */
    private static final RenderPipeline COVERAGE_SHIFTED = coverage("tacz:pipeline/thermal_coverage_shifted",
            "tacz:core/thermal_coverage", true,
            new DepthStencilState(DepthStencilState.DEFAULT.depthTest(), DepthStencilState.DEFAULT.writeDepth(), 2f, 2f));

    /** 重放材质：无光影 / 光影 / 光影下被光影包挪过深度的实体。 */
    enum Variant { NATIVE, PACK, PACK_SHIFTED_FACE }
    private record Key(Identifier texture, Variant variant) {}
    private static final Map<Key, RenderType> TYPES = new HashMap<>();
    private static boolean loggedBiased, loggedShifted;

    private static RenderPipeline coverage(String location, String vertexShader, boolean faceShift, DepthStencilState depth) {
        var builder = RenderPipeline.builder(RenderPipelines.ENTITY_SNIPPET);
        if (!"tacz:core/scope_body".equals(vertexShader)) builder.withShaderDefine("THERMAL_DEPTH_NUDGE");
        if (faceShift) {
            builder.withShaderDefine("THERMAL_FACE_SHIFT");
            if (zZeroToOne()) builder.withShaderDefine("THERMAL_Z_ZERO_TO_ONE");
        }
        return builder
                .withLocation(Identifier.parse(location))
                .withVertexShader(Identifier.parse(vertexShader))
                .withFragmentShader(Identifier.parse("tacz:core/thermal_coverage"))
                .withShaderDefine("EMISSIVE")
                .withShaderDefine("NO_OVERLAY")
                .withShaderDefine("NO_CARDINAL_LIGHTING")
                .withColorTargetState(ColorTargetState.DEFAULT)
                .withDepthStencilState(depth)
                .withCull(false)
                .build();
    }

    /** Vulkan 为 true；GL 视 clip control 支持而定。管线在首次使用（渲染线程、设备已建）时才构建。 */
    private static boolean zZeroToOne() {
        try {
            return com.mojang.blaze3d.systems.RenderSystem.getDevice().getDeviceInfo().isZZeroToOne();
        } catch (Throwable t) {
            return true;
        }
    }

    /** 光影包是否开着、以及这具身体是不是会被光影包挪深度的那两种实体。 */
    static Variant variantFor(Object renderState) {
        if (!com.tacz.guns.compat.iris.IrisCompat.isUsingRenderPack()) return Variant.NATIVE;
        if (renderState instanceof net.minecraft.client.renderer.entity.state.EntityRenderState state
                && (state.entityType == net.minecraft.world.entity.EntityTypes.SLIME
                    || state.entityType == net.minecraft.world.entity.EntityTypes.CHICKEN)) {
            return Variant.PACK_SHIFTED_FACE;
        }
        return Variant.PACK;
    }

    private ScopeThermalMaterial() {}

    static ModelFeatureRenderer.Submit<?> coverage(ModelFeatureRenderer.Submit<?> model) {
        // Replay every eligible body with the sensor material, including the opaque
        // slime core. Reusing its optical/Iris material makes the face nearest the
        // copied scene depth disappear while translucent/back faces remain hot.
        var setup = ((ThermalRenderTypeAccessor)(Object)model.renderType()).tacz$thermalSetup();
        var binding = ((ThermalRenderSetupAccessor)(Object)setup).tacz$thermalTextures().get("Sampler0");
        // Nonstandard model shaders without a base texture keep their existing replay.
        if (!(binding instanceof ThermalTextureBindingAccessor texture)) return model;
        Variant variant = variantFor(model.state());
        if (variant != Variant.NATIVE && !loggedBiased) {
            loggedBiased = true;
            com.tacz.guns.GunMod.LOGGER.info("[TACZ Scope] Thermal replay under a shader pack: using the depth-tolerant coverage pipeline (slope bias + fixed depth nudge; GL and Vulkan).");
        }
        if (variant == Variant.PACK_SHIFTED_FACE && !loggedShifted) {
            loggedShifted = true;
            com.tacz.guns.GunMod.LOGGER.info("[TACZ Scope] Thermal replay: slime/chicken use the pack face-shift compensation (Complementary FLICKERING_FIX, zZeroToOne={}).", zZeroToOne());
        }
        var type = TYPES.computeIfAbsent(new Key(texture.tacz$thermalTexture(), variant), key -> RenderType.create(
                switch (key.variant()) {
                    case NATIVE -> "tacz_thermal_coverage";
                    case PACK -> "tacz_thermal_coverage_biased";
                    case PACK_SHIFTED_FACE -> "tacz_thermal_coverage_shifted";
                },
                RenderSetup.builder(switch (key.variant()) {
                    case NATIVE -> COVERAGE;
                    case PACK -> COVERAGE_BIASED;
                    case PACK_SHIFTED_FACE -> COVERAGE_SHIFTED;
                }).withTexture("Sampler0", key.texture()).createRenderSetup()));
        return copy(model, type);
    }

    private static <S> ModelFeatureRenderer.Submit<S> copy(ModelFeatureRenderer.Submit<S> model, RenderType type) {
        return new ModelFeatureRenderer.Submit<>(type, model.pose(), model.model(), model.state(),
                model.lightCoords(), model.overlayCoords(), model.tintedColor(), model.uvMapping(), model.sheetedDecalPose());
    }

    static void clear() { TYPES.clear(); }
}
