package me.xjqsh.lrtactical.client.animation;

import com.tacz.guns.compat.playeranimator.PlayerAnimatorCompat;
import me.xjqsh.lrtactical.api.melee.MeleeAction;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.player.AbstractClientPlayer;

/**
 * 近战武器第三人称动画的入口（上游 {@code compat.player_animator.*}）。
 *
 * <p>本类<b>不引用任何 PAL 类型</b>，只有确认装了 Player Animation Library 之后
 * 才会去调用 {@link me.xjqsh.lrtactical.compat.pal.LrPalAnimations}。没装 PAL 时那个类永远不会被加载，
 * 所以 PAL 仍然只是可选依赖（与 TACZ 的 {@link PlayerAnimatorCompat} 同一套做法）。
 *
 * <h2>与上游的差异</h2>
 * <ul>
 *   <li>上游基于 KosmX PlayerAnimator（没有 26.3 版），这里改用 TACZ 已经接入的 zigythebird PAL，
 *       控制器的注册、淡入、停止方式都照搬 {@code PalAnimationManager}，
 *       包括「停止只能 FADE_IN 到 null、不能 fadeOut」那条规避。</li>
 *   <li>上游的攻击动画由服务端的 {@code SMeleeAnimationSync} 驱动，攻击者自己也要等这个包。
 *       本移植的结算放在服务端，所以攻击者在按键时<b>本地立刻</b>播放，
 *       其他玩家由 {@code ServerMessageMeleeAnimation} 通知（服务端发包时跳过攻击者本人）。</li>
 * </ul>
 */
@Environment(EnvType.CLIENT)
public final class LrThirdPersonAnimation {
    private LrThirdPersonAnimation() {
    }

    /**
     * 必须在 {@code ClientSetupEvent.init()} 之后调用 ——
     * {@link PlayerAnimatorCompat#isInstalled()} 要等它跑过才有值。
     */
    public static void init() {
        if (PlayerAnimatorCompat.isInstalled()) {
            me.xjqsh.lrtactical.compat.pal.LrPalAnimations.init();
        }
    }

    /** 播放一次攻击动画；{@code combo} 是这次攻击之前已经打出的次数（第一击为 0）。 */
    public static void onAttack(AbstractClientPlayer player, MeleeAction action, int combo) {
        if (PlayerAnimatorCompat.isInstalled()) {
            me.xjqsh.lrtactical.compat.pal.LrPalAnimations.playAttack(player, action, combo);
        }
    }
}
