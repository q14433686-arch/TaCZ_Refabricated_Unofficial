package me.xjqsh.lrtactical.client.input;

import cn.sh1rocu.tacz.api.event.InputEvent;
import com.tacz.guns.client.input.InteractKey;
import me.xjqsh.lrtactical.api.item.ICustomItem;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;

/**
 * 上游 {@code ClientEventsHandler#onClickInput}：主手持 LR 物品时屏蔽原版的攻击 / 使用 / 选取方块。
 *
 * <ul>
 *   <li>近战武器：左键不再挖方块、不走原版攻击（伤害由 {@code MeleeAttackKeys} → 服务端结算）；
 *       右键是重击，不再开门、放方块或与实体交互；</li>
 *   <li>闪光盾：只屏蔽攻击，右键仍走原版使用（蓄力闪光）；</li>
 *   <li>按住 TACZ 交互键、或交互键正在代发一次使用（{@link InteractKey#isDispatchingUse()}，
 *       手柄 / 与使用键同键时）时一律放行 —— 规则与 TACZ 的 {@code ClientPreventGunClick} 相同。</li>
 * </ul>
 *
 * <p>事件由 {@code cn.sh1rocu.tacz.mixin.client.MinecraftMixin} 在 {@code startAttack} /
 * {@code continueAttack} / {@code startUseItem} / {@code pickBlockOrEntity} 处触发。
 */
@Environment(EnvType.CLIENT)
public final class LrClickBlocker {
    private LrClickBlocker() {
    }

    public static void onClickInput(InputEvent.InteractionKeyMappingTriggered event) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) {
            return;
        }
        if (InteractKey.INTERACT_KEY.isDown() || event.isUseItem()
                && (InteractKey.isDispatchingUse() || InteractKey.sharesUseBinding(event.getKeyMapping()))) {
            return;
        }
        ItemStack stack = player.getItemInHand(InteractionHand.MAIN_HAND);
        if (stack.getItem() instanceof ICustomItem item) {
            boolean block = (event.isAttack() && item.shouldBlockAttack())
                    || ((event.isUseItem() || event.isPickBlock()) && item.shouldBlockUse());
            if (block) {
                event.setSwingHand(false);
                event.setCanceled(true);
            }
        }
    }
}
