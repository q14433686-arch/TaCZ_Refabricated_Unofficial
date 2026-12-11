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
    private static final RenderPipeline COVERAGE = coverage("tacz:pipeline/thermal_coverage", DepthStencilState.DEFAULT);
    /**
     * 光影包：场景深度由光影的实体程序写入（TAA 亚像素抖动、不同的顶点变换），与这里原版着色器的重放
     * 只差一点点 —— 不加偏移就是 z-fighting：静止时勉强、实体/镜头一动就分块地在热/冷之间跳，
     * 半透明史莱姆外壳整片丢失（同一现象，FEATURE_VALIDITY_26_3「运动热像丢块和史莱姆缺失」）。
     *
     * <p>偏移写进<b>管线状态</b>而不是裸 GL 调用（2026-12，Iris 1.12 + Vulkan）：两个后端都原生实现
     * {@code DepthStencilState} 的 depth bias（GL：绑定管线时 {@code glPolygonOffset(scale, constant)}；
     * Vulkan：光栅化状态 {@code depthBiasSlopeFactor/ConstantFactor}）。数值沿用 GL 上验证过的
     * {@code glPolygonOffset(2, 2)}；26.3 是反向深度，正偏移 = 朝向相机，墙体遮挡照旧（墙比偏移量远得多）。
     * 之前的 {@code IrisThermalDepthBias} 只能在 GL 上工作，Vulkan 上为避免 JVM 崩溃被关掉，于是两个症状一起回来了。</p>
     */
    private static final RenderPipeline COVERAGE_BIASED = coverage("tacz:pipeline/thermal_coverage_biased",
            new DepthStencilState(DepthStencilState.DEFAULT.depthTest(), DepthStencilState.DEFAULT.writeDepth(), 2f, 2f));
    private record Key(Identifier texture, boolean biased) {}
    private static final Map<Key, RenderType> TYPES = new HashMap<>();
    private static boolean loggedBiased;

    private static RenderPipeline coverage(String location, DepthStencilState depth) {
        return RenderPipeline.builder(RenderPipelines.ENTITY_SNIPPET)
                .withLocation(Identifier.parse(location))
                .withVertexShader(Identifier.parse("tacz:core/scope_body"))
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
            com.tacz.guns.GunMod.LOGGER.info("[TACZ Scope] Thermal replay under a shader pack: using the depth-biased coverage pipeline (backend-applied, GL and Vulkan).");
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
