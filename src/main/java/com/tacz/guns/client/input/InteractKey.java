package com.tacz.guns.client.input;

import com.tacz.guns.block.AmmoStorageBlock;
import com.tacz.guns.block.GunDisplayCaseBlock;
import com.tacz.guns.client.gui.overlay.DisplayCaseLockHint;
import com.tacz.guns.network.message.ClientMessageAmmoStorageInteract;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import com.mojang.blaze3d.platform.InputConstants;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.config.util.InteractKeyConfigRead;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;

import static com.tacz.guns.util.InputExtraCheck.isInGame;

@Environment(EnvType.CLIENT)
public class InteractKey {
    public static final KeyMapping INTERACT_KEY = new KeyMapping("key.tacz.interact.desc",
            InputConstants.Type.KEYSYM,
            InputConstants.KEY_O,
            TaCZKeyCategory.TACZ);

    public static boolean onInteractControllerPress(boolean isPress) {
        return isPress && isInGame() && doInteractLogic(true);
    }

    /** On 26.2 Friends and Interact both default to O. Yield the global shortcut only
     * where the bound gun action can actually use the current target. Do not dispatch it here. */
    public static boolean hasWorldTarget(InputConstants.Key key) {
        if (INTERACT_KEY.isUnbound() || !INTERACT_KEY.matches(key) || !isInGame()) return false;
        var mc = Minecraft.getInstance();
        var player = mc.player;
        if (player == null || player.isSpectator() || !IGun.mainHandHoldGun(player)) return false;
        if (mc.hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK) {
            var block = player.level().getBlockState(hit.getBlockPos());
            return block.getBlock() instanceof AmmoStorageBlock || InteractKeyConfigRead.canInteractBlock(block);
        }
        return mc.hitResult instanceof EntityHitResult hit && InteractKeyConfigRead.canInteractEntity(hit.getEntity());
    }

    public static boolean sharesUseBinding(KeyMapping use) {
        return !use.isUnbound() && KeyMappingHelper.getBoundKeyOf(INTERACT_KEY).equals(KeyMappingHelper.getBoundKeyOf(use));
    }

    // Only for the synchronous, allowlisted startUseItem call below. A pad (or a mouse rebind)
    // need not have set the keyboard mapping's down flag when Minecraft fires its use event.
    private static boolean dispatchingUse;
    public static boolean isDispatchingUse() { return dispatchingUse; }
    private static void use(Minecraft mc) {
        boolean previous = dispatchingUse;
        dispatchingUse = true;
        try { mc.startUseItem(); } finally { dispatchingUse = previous; }
    }

    static boolean doInteractLogic(boolean controller) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || player.isSpectator()) return false;
        if (!IGun.mainHandHoldGun(player)) {
            // LRTactical：持近战武器时右键是重击，开门 / 交易改走交互键（上游 LrInteractKey）
            return me.xjqsh.lrtactical.client.input.LrInteractKey.mainHandHoldsMelee(player)
                    && doMeleeInteractLogic(mc, !controller && sharesUseBinding(mc.options.keyUse));
        }
        boolean vanillaUse = !controller && sharesUseBinding(mc.options.keyUse);
        if (mc.hitResult instanceof BlockHitResult blockHitResult && blockHitResult.getType() == HitResult.Type.BLOCK) {
            interactBlock(blockHitResult, player, mc, vanillaUse);
            return true;
        }
        if (mc.hitResult instanceof EntityHitResult entityHitResult) {
            if (!vanillaUse && InteractKeyConfigRead.canInteractEntity(entityHitResult.getEntity())) use(mc);
            return true;
        }
        return false;
    }

    /** 上游 LrInteractKey：只做「白名单内的方块 / 实体 → 代发一次使用」，没有枪械专属的展示柜与弹药箱逻辑。 */
    private static boolean doMeleeInteractLogic(Minecraft mc, boolean vanillaUse) {
        if (mc.hitResult instanceof BlockHitResult blockHitResult && blockHitResult.getType() == HitResult.Type.BLOCK) {
            if (!vanillaUse && mc.player != null
                    && InteractKeyConfigRead.canInteractBlock(mc.player.level().getBlockState(blockHitResult.getBlockPos()))) {
                use(mc);
            }
            return true;
        }
        if (mc.hitResult instanceof EntityHitResult entityHitResult) {
            if (!vanillaUse && InteractKeyConfigRead.canInteractEntity(entityHitResult.getEntity())) use(mc);
            return true;
        }
        return false;
    }

    private static void interactBlock(BlockHitResult blockHitResult, LocalPlayer player, Minecraft mc, boolean vanillaUse) {
        BlockPos blockPos = blockHitResult.getBlockPos();
        BlockState block = player.level().getBlockState(blockPos);
        if (block.getBlock() instanceof GunDisplayCaseBlock && block.getValue(GunDisplayCaseBlock.LOCKED)) {
            DisplayCaseLockHint.show(mc, true);
        }
        if (block.getBlock() instanceof AmmoStorageBlock) {
            if (ClientPlayNetworking.canSend(ClientMessageAmmoStorageInteract.TYPE))
                ClientPlayNetworking.send(new ClientMessageAmmoStorageInteract(blockPos));
            return;
        }
        if (!vanillaUse && InteractKeyConfigRead.canInteractBlock(block)) {
            use(mc);
        }
    }
}
