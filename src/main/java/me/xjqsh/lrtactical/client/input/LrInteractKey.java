package me.xjqsh.lrtactical.client.input;

import me.xjqsh.lrtactical.api.item.IMeleeWeapon;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.world.entity.player.Player;

/**
 * 上游 {@code LrInteractKey} + {@code InteractKeyTextOverlay}：持近战武器时右键被重击占用
 * （见 {@link LrClickBlocker}），开门、开箱、交易改用 TACZ 的交互键。
 *
 * <p>上游另挂了一份按键监听和一份 HUD 层；本仓库直接让 TACZ 的
 * {@code InteractKey#doInteractLogic} 与 {@code InteractKeyTextOverlay} 认这个判断，
 * 交互白名单 / 黑名单（{@code InteractKeyConfigRead}）与提示文字都与持枪时共用一套。
 */
@Environment(EnvType.CLIENT)
public final class LrInteractKey {
    private LrInteractKey() {
    }

    /** 主手是否持有近战武器（含闪光盾，同上游）。 */
    public static boolean mainHandHoldsMelee(Player player) {
        return player.getMainHandItem().getItem() instanceof IMeleeWeapon;
    }
}
