package cn.sh1rocu.tacz.mixin.client;

import cn.sh1rocu.tacz.api.event.InputEvent;
import net.minecraft.client.KeyboardHandler;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalBooleanRef;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.KeyEvent;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(KeyboardHandler.class)
public class KeyboardHandlerMixin {
    @Shadow
    @Final
    private Minecraft minecraft;

    @Inject(method = "keyPress", at = @At("HEAD"))
    private void tacz$rememberScreen(long window, int action, KeyEvent event, CallbackInfo ci,
            @Share("tacz$screenPress") LocalBooleanRef screenPress) {
        screenPress.set(action == InputConstants.PRESS && minecraft.gui.screen() != null);
    }

    @Inject(method = "keyPress", at = @At("TAIL"))
    private void tacz$onKey(long window, int action, KeyEvent event, CallbackInfo ci,
            @Share("tacz$screenPress") LocalBooleanRef screenPress) {
        // A screen can close during keyPress. Do not replay its press in gameplay.
        if (screenPress.get() && minecraft.gui.screen() == null) return;
        if (window == this.minecraft.getWindow().handle()) {
            InputEvent.Key.EVENT.invoker().onKey(new InputEvent.Key(event.key(), event.keycode(), action, event.modifiers()));
        }
    }
}
