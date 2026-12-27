package me.xjqsh.lrtactical.mixin.client;

import me.xjqsh.lrtactical.item.FlashShieldItem;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 闪光盾的第三人称手臂姿势：主手双臂前举（{@code CROSSBOW_HOLD}），副手空手。
 *
 * <p>上游用 NeoForge 的 {@code IClientItemExtensions#getArmPose}；26.3 Fabric 没有物品级钩子，
 * 唯一来源是 {@code AvatarRenderer#getArmPose(Avatar, ItemStack, InteractionHand)}（private static），
 * 故在其 HEAD 接管，只对闪光盾生效。
 */
@Mixin(AvatarRenderer.class)
public abstract class AvatarRendererArmPoseMixin {
    @Inject(method = "getArmPose(Lnet/minecraft/world/entity/Avatar;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/InteractionHand;)Lnet/minecraft/client/model/HumanoidModel$ArmPose;",
            at = @At("HEAD"), cancellable = true)
    private static void lrtactical$flashShieldPose(Avatar avatar, ItemStack itemInHand, InteractionHand hand,
                                                   CallbackInfoReturnable<HumanoidModel.ArmPose> cir) {
        if (itemInHand.getItem() instanceof FlashShieldItem) {
            cir.setReturnValue(hand == InteractionHand.OFF_HAND
                    ? HumanoidModel.ArmPose.EMPTY : HumanoidModel.ArmPose.CROSSBOW_HOLD);
        }
    }
}
