package me.xjqsh.lrtactical.client.input;

import cn.sh1rocu.tacz.api.event.InputEvent;
import com.mojang.blaze3d.platform.InputConstants;
import me.xjqsh.lrtactical.api.LrTacticalAPI;
import me.xjqsh.lrtactical.api.item.IConsumable;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * 消耗品的「切换使用」模式（{@code "use_mode": "toggle"}，内置 10 种消耗品全部是这个模式）。
 *
 * <p>行为与上游 0.4.4 相同：右键一次开始读条，<b>松开右键也继续</b>，直到读完或再按一次右键取消。
 * 上游由三处组成，这里一一对应：
 * <ul>
 *   <li>{@code MinecraftMixin#lrtactical$shouldReleaseUsingItem}：
 *       {@code handleKeybinds} 发现右键已松开时不调 {@code releaseUsingItem}
 *       → {@link #shouldKeepUsing} + {@code mixin/client/MinecraftToggleUseMixin}；</li>
 *   <li>{@code ConsumableInputHandler}：使用中再按右键就取消
 *       → {@link #onMousePress} / {@link #onKeyPress}；</li>
 *   <li>{@code CCancelToggleConsumableUse}：通知服务端停止。这里<b>不需要新包</b>：
 *       直接走 {@code MultiPlayerGameMode#releaseUsingItem}，它会发原版的 {@code RELEASE_USE_ITEM}，
 *       服务端照常 {@code releaseUsingItem()}；{@code ConsumableItem} 没有覆写 {@code releaseUsing}，
 *       所以只是停止读条、不产生效果，与上游的 {@code stopUsingItem()} 结果一致。</li>
 * </ul>
 */
@Environment(EnvType.CLIENT)
public final class ConsumableToggleUse {
    private ConsumableToggleUse() {
    }

    /** {@code handleKeybinds} 里右键松开时是否应当<b>继续</b>使用（即跳过那次 release）。 */
    public static boolean shouldKeepUsing(Player player) {
        return player != null && player.isUsingItem() && isToggleConsumable(player.getUseItem());
    }

    private static boolean isToggleConsumable(ItemStack stack) {
        return stack.getItem() instanceof IConsumable
                && LrTacticalAPI.getConsumableIndex(stack).map(index -> index.getData().isToggleUse()).orElse(false);
    }

    /** 1.21.11 的 KeyMapping#matches 不再接受 InputConstants.Key，用绑定键比对（与 GunInputHandler 同法）。 */
    private static boolean matchesUse(Minecraft mc, InputConstants.Key key) {
        return !mc.options.keyUse.isUnbound()
                && net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper.getBoundKeyOf(mc.options.keyUse).equals(key);
    }

    /** 鼠标绑定的使用键：在原版处理之前截下这次按压，避免它被当成一次新的使用。 */
    public static void onMousePress(InputEvent.MouseButton.Pre event) {
        if (event.getAction() != org.lwjgl.glfw.GLFW.GLFW_PRESS) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (matchesUse(mc, InputConstants.Type.MOUSE.getOrCreate(event.getButton())) && tryCancel(mc)) {
            event.setCanceled(true);
        }
    }

    /** 键盘绑定的使用键（键盘事件在本仓库只有 TAIL、不可取消，靠 {@link UsePressGate} 挡住按住不放时的重新开始）。 */
    public static void onKeyPress(InputEvent.Key event) {
        if (event.getAction() != org.lwjgl.glfw.GLFW.GLFW_PRESS) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (matchesUse(mc, InputConstants.getKey(new net.minecraft.client.input.KeyEvent(
                event.getKey(), event.getScanCode(), event.getModifiers())))) {
            tryCancel(mc);
        }
    }

    private static boolean tryCancel(Minecraft mc) {
        LocalPlayer player = mc.player;
        if (player == null || player.isSpectator() || mc.gameMode == null || mc.screen != null) {
            return false;
        }
        if (!shouldKeepUsing(player)) {
            return false;
        }
        // 上游：只有主手在用时才处理（消耗品本来就拒绝副手使用，这里保持同样的判断）
        if (player.getUsedItemHand() != InteractionHand.MAIN_HAND) {
            return false;
        }
        mc.gameMode.releaseUsingItem(player);
        // 这次按压已经用来取消了，不能再开始一次新的使用：
        // 清掉排队的点击，并让 UsePressGate 在松手之前一直挡住 startUseItem。
        while (mc.options.keyUse.consumeClick()) {
            // drain
        }
        UsePressGate.consumeCurrentPress();
        return true;
    }
}
