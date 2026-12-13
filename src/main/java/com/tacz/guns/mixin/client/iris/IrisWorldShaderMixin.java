package com.tacz.guns.mixin.client.iris;

import com.mojang.renderpearl.api.GpuFormat;
import com.tacz.guns.compat.iris.IrisWorldShaderScopeMask;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.lang.reflect.Field;
import java.nio.ByteBuffer;
import java.util.Map;

/**
 * Iris 1.12.x（26.3-new）世界着色器的镜内裁剪钩子。说明见 {@link IrisWorldShaderScopeMask}。
 *
 * <p>只由 {@link IrisCompatMixinPlugin} 在检测到 Iris 1.12 渲染器
 * （{@code net.irisshaders.iris.targets.WorldRenderTargets} 存在）时应用：
 * Iris ≤ 1.11 的 {@code ExtendedShader} 也有 {@code apply}，签名不同，
 * 不加闸门会在类加载时抛 InvalidInjectionException。描述符也写全，双保险。</p>
 */
@Mixin(targets = "net.irisshaders.iris.pipeline.programs.ExtendedShader", remap = false)
public abstract class IrisWorldShaderMixin {
    @ModifyArg(
            method = "<init>",
            at = @At(value = "INVOKE",
                    target = "Lnet/irisshaders/iris/pipeline/transform/WorldShaderTransformer;patchMatrices(Ljava/util/Map;Z)Ljava/util/Map;"),
            index = 0,
            require = 0)
    @SuppressWarnings("rawtypes")
    private Map tacz$injectScopeMask(Map sources) {
        return IrisWorldShaderScopeMask.patchSources(sources, tacz$programName(this));
    }

    @Inject(
            method = "apply(Lnet/irisshaders/iris/backend/IrisRenderPass;Lnet/irisshaders/iris/pipeline/IrisRenderPipeline;Lnet/irisshaders/iris/targets/WorldRenderTargets$Phase;Lcom/mojang/renderpearl/api/GpuFormat;Ljava/util/Map;Ljava/nio/ByteBuffer;JJ)V",
            at = @At("HEAD"),
            require = 0)
    private void tacz$beginScopeMaskDraw(@Coerce Object context, @Coerce Object override, @Coerce Object phase,
                                         GpuFormat depthFormat, Map<?, ?> resources, ByteBuffer pushConstants,
                                         long tick, long frame, CallbackInfo ci) {
        IrisWorldShaderScopeMask.beginDraw(resources);
    }

    @Inject(
            method = "apply(Lnet/irisshaders/iris/backend/IrisRenderPass;Lnet/irisshaders/iris/pipeline/IrisRenderPipeline;Lnet/irisshaders/iris/targets/WorldRenderTargets$Phase;Lcom/mojang/renderpearl/api/GpuFormat;Ljava/util/Map;Ljava/nio/ByteBuffer;JJ)V",
            at = @At("RETURN"),
            require = 0)
    private void tacz$endScopeMaskDraw(CallbackInfo ci) {
        IrisWorldShaderScopeMask.endDraw();
    }

    private static Field tacz$nameField;

    private static String tacz$programName(Object shader) {
        try {
            if (tacz$nameField == null) {
                Field f = shader.getClass().getDeclaredField("name");
                f.setAccessible(true);
                tacz$nameField = f;
            }
            Object value = tacz$nameField.get(shader);
            return value instanceof String s ? s : null;
        } catch (Throwable t) {
            return null;
        }
    }
}
