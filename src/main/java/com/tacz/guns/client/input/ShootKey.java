package com.tacz.guns.client.input;

import com.mojang.blaze3d.platform.InputConstants;
import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.client.gameplay.IClientPlayerGunOperator;
import com.tacz.guns.api.entity.ShootResult;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.api.item.gun.FireMode;
import com.tacz.guns.client.gameplay.LocalPlayerSprint;
import com.tacz.guns.client.sound.SoundPlayManager;
import com.tacz.guns.compat.controllable.ControllableCompat;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.item.ItemStack;
import org.lwjgl.glfw.GLFW;

import static com.tacz.guns.util.InputExtraCheck.isInGame;

@Environment(EnvType.CLIENT)
public class ShootKey {
    public static final KeyMapping SHOOT_KEY = new KeyMapping("key.tacz.shoot.desc",
            InputConstants.Type.MOUSE,
            GLFW.GLFW_MOUSE_BUTTON_LEFT,
            TaCZKeyCategory.TACZ);
    private static boolean lastTimeShootSuccess = false;
    private static boolean lastBurstKeyDown = false;
    private static boolean lastBurstControllerDown = false;
    private static boolean controllerShootDown = false;

    /**
     * Render-frame trigger polling for non-charge BURST guns.
     * Tick-only polling loses release-then-press cycles inside a single 50ms tick; checking every
     * render frame and consuming clickCount guarantees every physical press is observed once.
     * Charge-enabled guns stay on tick-only polling so chargeProgress is never accumulated per frame.
     */
    public static void pollBurstFrame(Minecraft mc) {
        if (!isInGame()) {
            lastBurstKeyDown = SHOOT_KEY.isDown();
            lastBurstControllerDown = controllerShootDown;
            drainShootClicks();
            return;
        }
        LocalPlayer player = mc.player;
        if (player == null || player.isSpectator()) {
            lastBurstKeyDown = SHOOT_KEY.isDown();
            lastBurstControllerDown = controllerShootDown;
            drainShootClicks();
            return;
        }
        ItemStack mainHandItem = player.getMainHandItem();
        if (!(mainHandItem.getItem() instanceof IGun iGun)) {
            drainShootClicks();
            lastBurstKeyDown = SHOOT_KEY.isDown();
            lastBurstControllerDown = controllerShootDown;
            return;
        }
        FireMode fireMode = iGun.getFireMode(mainHandItem);
        if (!isNonChargeBurst(iGun, mainHandItem, fireMode)) {
            drainShootClicks();
            lastBurstKeyDown = SHOOT_KEY.isDown();
            lastBurstControllerDown = controllerShootDown;
            return;
        }
        pollBurstTrigger(IClientPlayerGunOperator.fromLocalPlayer(player), mainHandItem, fireMode,
                isBurstAutoShoot(mainHandItem, iGun), drainShootClicks());
    }

    private static boolean isNonChargeBurst(IGun iGun, ItemStack mainHandItem, FireMode fireMode) {
        return fireMode == FireMode.BURST
                && TimelessAPI.getCommonGunIndex(iGun.getGunId(mainHandItem))
                        .map(index -> index.getGunData().getChargeData(fireMode) == null)
                        .orElse(false);
    }

    private static boolean isBurstAutoShoot(ItemStack mainHandItem, IGun iGun) {
        return TimelessAPI.getCommonGunIndex(iGun.getGunId(mainHandItem))
                .map(index -> index.getGunData().getBurstData().isContinuousShoot())
                .orElse(false);
    }

    private static boolean drainShootClicks() {
        boolean any = false;
        while (SHOOT_KEY.consumeClick()) {
            any = true;
        }
        return any;
    }

    private static void pollBurstTrigger(IClientPlayerGunOperator operator, ItemStack mainHandItem,
                                         FireMode fireMode, boolean isBurstAuto, boolean clicked) {
        boolean keyDown = SHOOT_KEY.isDown();
        boolean isShootDown = keyDown || controllerShootDown;
        boolean keyRising = keyDown && !lastBurstKeyDown;
        boolean controllerRising = controllerShootDown && !lastBurstControllerDown;
        lastBurstKeyDown = keyDown;
        lastBurstControllerDown = controllerShootDown;
        LocalPlayerSprint.stopSprint = isShootDown;
        boolean newPress = clicked || keyRising || controllerRising;
        // Continuous BURST keeps firing while held (a sub-frame tap also fires one group);
        // manual BURST fires strictly on a discrete trigger pull (shoot() buffers up to 50ms early itself).
        boolean shouldShoot = newPress || (isBurstAuto && isShootDown);
        if (!shouldShoot) {
            if (!isShootDown) {
                lastTimeShootSuccess = false;
                SoundPlayManager.resetDryFireSound();
            }
            return;
        }
        if (operator.shoot() == ShootResult.SUCCESS) {
            lastTimeShootSuccess = true;
            ControllableCompat.onGunShoot(mainHandItem, fireMode);
        }
    }

    public static void autoShoot(Minecraft mc, boolean isPhaseEnd) {
        if (!isPhaseEnd || !isInGame()) {
            return;
        }
        LocalPlayerSprint.stopSprint = false;

        LocalPlayer player = mc.player;
        if (player == null || player.isSpectator()) {
            return;
        }
        ItemStack mainHandItem = player.getMainHandItem();
        if (mainHandItem.getItem() instanceof IGun iGun) {
            FireMode fireMode = iGun.getFireMode(mainHandItem);
            if (isNonChargeBurst(iGun, mainHandItem, fireMode)) {
                // Manual BURST trigger/click state is owned exclusively by per-frame pollBurstFrame.
                // Continuous BURST is level-triggered and safe to poll from tick as well (idempotent guards in shoot()).
                boolean isBurstAuto = isBurstAutoShoot(mainHandItem, iGun);
                if (isBurstAuto) {
                    pollBurstTrigger(IClientPlayerGunOperator.fromLocalPlayer(player), mainHandItem, fireMode, true, false);
                } else {
                    LocalPlayerSprint.stopSprint = SHOOT_KEY.isDown() || controllerShootDown;
                }
                return;
            }
            boolean isBurstAuto = fireMode == FireMode.BURST && TimelessAPI.getCommonGunIndex(iGun.getGunId(mainHandItem))
                    .map(index -> index.getGunData().getBurstData().isContinuousShoot())
                    .orElse(false);
            IClientPlayerGunOperator operator = IClientPlayerGunOperator.fromLocalPlayer(player);
            boolean isShootDown = SHOOT_KEY.isDown() || controllerShootDown;
            boolean canContinuouslyShoot = fireMode == FireMode.AUTO || isBurstAuto;
            boolean shouldCharge = isShootDown && (canContinuouslyShoot || !lastTimeShootSuccess);
            if (operator.chargeShoot(shouldCharge)) {
                LocalPlayerSprint.stopSprint = true;
                if (!canContinuouslyShoot && lastTimeShootSuccess) {
                    // 非全自动情况，禁止连续开火，也不应在按住上一枪扳机时继续蓄力
                    return;
                }
                if (operator.shoot() == ShootResult.SUCCESS) {
                    lastTimeShootSuccess = true;
                    ControllableCompat.onGunShoot(mainHandItem, fireMode);
                }
            }
            if (isShootDown) {
                LocalPlayerSprint.stopSprint = true;
            } else {
                lastTimeShootSuccess = false;
                SoundPlayManager.resetDryFireSound();
            }
        }
    }

    public static boolean shootControllerTick(boolean isShootDown) {
        controllerShootDown = isShootDown;
        return false;
    }
}
