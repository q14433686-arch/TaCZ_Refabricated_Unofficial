package me.xjqsh.lrtactical.mixin.client;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import me.xjqsh.lrtactical.client.input.ConsumableToggleUse;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * 切换使用模式的消耗品：松开右键时不结束使用（上游 {@code MinecraftMixin#lrtactical$shouldReleaseUsingItem}）。
 *
 * <p>26.3 的 {@code Minecraft#handleKeybinds} 仍是
 * {@code if (player.isUsingItem()) { if (!keyUse.isDown()) gameMode.releaseUsingItem(player); ... }}，
 * 与 1.21.1 相同，所以注入点照搬。逻辑见 {@link ConsumableToggleUse}。
 */
@Mixin(Minecraft.class)
public abstract class MinecraftToggleUseMixin {
    @WrapWithCondition(
            method = "handleKeybinds",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/multiplayer/MultiPlayerGameMode;releaseUsingItem(Lnet/minecraft/world/entity/player/Player;)V"
            )
    )
    private boolean lrtactical$keepToggleUse(MultiPlayerGameMode gameMode, Player player) {
        return !ConsumableToggleUse.shouldKeepUsing(player);
    }
}
