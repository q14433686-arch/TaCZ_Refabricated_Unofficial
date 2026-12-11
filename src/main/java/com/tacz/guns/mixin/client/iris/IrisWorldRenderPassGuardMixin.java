package com.tacz.guns.mixin.client.iris;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.renderpearl.backend.api.BackendRenderPipeline;
import com.tacz.guns.compat.iris.IrisPhaseGuard;
import org.spongepowered.asm.mixin.Mixin;

/**
 * Iris 1.12：TACZ 管线 phase 归属的安全网，见 {@link IrisPhaseGuard}。
 * 只由 {@link IrisCompatMixinPlugin} 在 Iris 1.12 渲染器上应用。
 */
@Mixin(targets = "net.irisshaders.iris.pipeline.WorldRenderPass", remap = false)
public abstract class IrisWorldRenderPassGuardMixin {
    @WrapMethod(method = "setPipeline(Lcom/mojang/renderpearl/backend/api/BackendRenderPipeline;)V", require = 0)
    private void tacz$guardPhase(BackendRenderPipeline pipeline, Operation<Void> original) {
        try {
            original.call(pipeline);
            IrisPhaseGuard.pipelineAccepted(this);
        } catch (RuntimeException failure) {
            if (!IrisPhaseGuard.pipelineRejected(this, pipeline, tacz$phase(), failure)) {
                throw failure;
            }
        }
    }

    private Object tacz$phase() {
        try {
            return this.getClass().getMethod("getPhase").invoke(this);
        } catch (Throwable t) {
            return "?";
        }
    }
}
