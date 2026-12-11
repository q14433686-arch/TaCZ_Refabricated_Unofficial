package com.tacz.guns.mixin.client.iris;

import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.tacz.guns.compat.iris.IrisPhaseGuard;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Iris 1.12：配合 {@link IrisWorldRenderPassGuardMixin}，跳过被拒管线之后的绘制调用
 * （在 {@code beforeDraw} 之前取消，免得 Iris 用错的 attachment 去绑管线）。
 * 只有 setPipeline 刚被安全网吞掉异常的那个 pass 才会被拦，其它情况一律直通。
 */
@Mixin(targets = "net.irisshaders.iris.backend.ForwardingRenderPass", remap = false)
public abstract class IrisForwardingRenderPassGuardMixin {
    @Inject(method = "draw(IIII)V", at = @At("HEAD"), cancellable = true, require = 0)
    private void tacz$skipDraw(int count, int instances, int first, int firstInstance, CallbackInfo ci) {
        if (IrisPhaseGuard.shouldSkipDraw(this)) ci.cancel();
    }

    @Inject(method = "drawIndexed(IIIII)V", at = @At("HEAD"), cancellable = true, require = 0)
    private void tacz$skipDrawIndexed(int count, int instances, int first, int offset, int firstInstance, CallbackInfo ci) {
        if (IrisPhaseGuard.shouldSkipDraw(this)) ci.cancel();
    }

    @Inject(method = "drawIndirect(Lcom/mojang/renderpearl/api/buffers/GpuBufferSlice;I)V", at = @At("HEAD"),
            cancellable = true, require = 0)
    private void tacz$skipDrawIndirect(GpuBufferSlice commands, int count, CallbackInfo ci) {
        if (IrisPhaseGuard.shouldSkipDraw(this)) ci.cancel();
    }

    @Inject(method = "drawIndexedIndirect(Lcom/mojang/renderpearl/api/buffers/GpuBufferSlice;I)V", at = @At("HEAD"),
            cancellable = true, require = 0)
    private void tacz$skipDrawIndexedIndirect(GpuBufferSlice commands, int count, CallbackInfo ci) {
        if (IrisPhaseGuard.shouldSkipDraw(this)) ci.cancel();
    }
}
