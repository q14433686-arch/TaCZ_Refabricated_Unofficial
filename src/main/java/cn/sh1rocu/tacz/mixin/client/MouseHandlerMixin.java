package cn.sh1rocu.tacz.mixin.client;

import cn.sh1rocu.tacz.api.event.InputEvent;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalBooleanRef;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.input.MouseButtonInfo;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MouseHandler.class)
public abstract class MouseHandlerMixin {
    @Shadow
    @Final
    private Minecraft minecraft;

    @Inject(method = "onButton", at = @At("HEAD"), cancellable = true)
    private void tacz$onMouseButtonPre(long windowPointer, MouseButtonInfo buttonInfo, int action, CallbackInfo ci,
            @Share("tacz$screenPress") LocalBooleanRef screenPress) {
        if (windowPointer != this.minecraft.getWindow().handle()) return;
        screenPress.set(action == InputConstants.PRESS && minecraft.gui.screen() != null);
        InputEvent.MouseButton.Pre event = new InputEvent.MouseButton.Pre(buttonInfo.button(), action, buttonInfo.modifiers());
        InputEvent.MouseButton.Pre.EVENT.invoker().onMousePre(event);

        if (event.isCanceled()) {
            ci.cancel();
        }
    }

    @Inject(method = "onButton", at = @At("TAIL"))
    private void tacz$onMouseButtonPost(long windowPointer, MouseButtonInfo buttonInfo, int action, CallbackInfo ci,
            @Share("tacz$screenPress") LocalBooleanRef screenPress) {
        // Mirror Fabric contextual input for raw post events; always forward releases.
        if (screenPress.get() && minecraft.gui.screen() == null) return;
        if (windowPointer == this.minecraft.getWindow().handle()) {
            InputEvent.MouseButton.Post event = new InputEvent.MouseButton.Post(buttonInfo.button(), action, buttonInfo.modifiers());
            InputEvent.MouseButton.Post.EVENT.invoker().onMousePost(event);
        }
    }
}
