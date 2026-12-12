package com.tacz.guns.mixin.client.iris;

import com.tacz.guns.compat.iris.IrisWorldShaderScopeMask;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Iris 1.12.x：在 {@code ProgramSamplers.finish()} 之前登记 TACZ 镜内裁剪采样器。
 * finish() 会把所有未登记的 sampler2D 回退绑到 albedo，所以必须赶在它之前。
 * 只在 {@link IrisCompatMixinPlugin} 判定为 Iris 1.12 渲染器时应用。
 */
@Mixin(targets = "net.irisshaders.iris.samplers.ProgramSamplers", remap = false)
public abstract class IrisProgramSamplersMixin {
    @Inject(method = "finish()V", at = @At("HEAD"), require = 0)
    private void tacz$registerScopeMaskSamplers(CallbackInfo ci) {
        IrisWorldShaderScopeMask.registerSamplers(this);
    }
}
