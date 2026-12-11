package com.tacz.guns.client.render.scope;

import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.tacz.guns.mixin.client.ThermalRenderSetupAccessor;
import com.tacz.guns.mixin.client.ThermalRenderTypeAccessor;
import com.tacz.guns.mixin.client.ThermalTextureBindingAccessor;
import net.minecraft.client.renderer.RenderPipelines;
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
            "tacz:core/thermal_coverage", true,
            new DepthStencilState(DepthStencilState.DEFAULT.depthTest(), DepthStencilState.DEFAULT.writeDepth(), 2f, 2f));
    private record Key(Identifier texture, boolean biased) {}
    private static final Map<Key, RenderType> TYPES = new HashMap<>();
    private static boolean loggedBiased;

    private static RenderPipeline coverage(String location, String vertexShader, boolean nudge, DepthStencilState depth) {
        var builder = RenderPipeline.builder(RenderPipelines.ENTITY_SNIPPET);
        if (nudge) builder.withShaderDefine("THERMAL_DEPTH_NUDGE");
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

    private ScopeThermalMaterial() {}

    static ModelFeatureRenderer.Submit<?> coverage(ModelFeatureRenderer.Submit<?> model) {
        // Replay every eligible body with the sensor material, including the opaque
        // slime core. Reusing its optical/Iris material makes the face nearest the
        // copied scene depth disappear while translucent/back faces remain hot.
        var setup = ((ThermalRenderTypeAccessor)(Object)model.renderType()).tacz$thermalSetup();
        var binding = ((ThermalRenderSetupAccessor)(Object)setup).tacz$thermalTextures().get("Sampler0");
        // Nonstandard model shaders without a base texture keep their existing replay.
        if (!(binding instanceof ThermalTextureBindingAccessor texture)) return model;
        boolean biased = com.tacz.guns.compat.iris.IrisCompat.isUsingRenderPack();
        if (biased && !loggedBiased) {
            loggedBiased = true;
            com.tacz.guns.GunMod.LOGGER.info("[TACZ Scope] Thermal replay under a shader pack: using the depth-tolerant coverage pipeline (slope bias + fixed depth nudge; GL and Vulkan).");
        }
        var type = TYPES.computeIfAbsent(new Key(texture.tacz$thermalTexture(), biased), key -> RenderType.create(
                key.biased() ? "tacz_thermal_coverage_biased" : "tacz_thermal_coverage",
                RenderSetup.builder(key.biased() ? COVERAGE_BIASED : COVERAGE).withTexture("Sampler0", key.texture()).createRenderSetup()));
        return copy(model, type);
    }

    private static <S> ModelFeatureRenderer.Submit<S> copy(ModelFeatureRenderer.Submit<S> model, RenderType type) {
        return new ModelFeatureRenderer.Submit<>(type, model.pose(), model.model(), model.state(),
                model.lightCoords(), model.overlayCoords(), model.tintedColor(), model.uvMapping(), model.sheetedDecalPose());
    }

    static void clear() { TYPES.clear(); }
}
