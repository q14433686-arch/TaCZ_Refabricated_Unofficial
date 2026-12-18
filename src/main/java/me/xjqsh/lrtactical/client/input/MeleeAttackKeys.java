package me.xjqsh.lrtactical.client.input;

import com.mojang.blaze3d.platform.InputConstants;
import cn.sh1rocu.tacz.api.event.InputEvent;
import me.xjqsh.lrtactical.api.item.IMeleeWeapon;
import me.xjqsh.lrtactical.api.melee.MeleeAction;
import me.xjqsh.lrtactical.init.ModCapabilities;
import me.xjqsh.lrtactical.network.ClientMessagePrepareMeleeAttack;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;

import static com.tacz.guns.util.InputExtraCheck.isInGame;

/**
 * 近战攻击的客户端按键入口。
 *
 * <h2>为什么需要它（第 3 步的两个限制都由此解决）</h2>
 * 第 3 步只挂了 {@code AttackEntityCallback}，它<b>只在左键点到实体时</b>触发，
 * 于是留下两个缺口：
 * <ul>
 *   <li><b>挥空不触发</b> → 锥形/OBB 的 AOE 必须先命中一个目标才能带出周围的；</li>
 *   <li><b>右键完全没接</b> → 右键在原版是「使用物品」语义，不走攻击回调。</li>
 * </ul>
 * 直接监听鼠标按键即可绕开这两点：<b>挥空也会发包</b>，服务端照常索敌，
 * 因此 AOE 不再依赖「先命中一个」。
 *
 * <h2>为什么不新建 KeyMapping</h2>
 * 上游为左右键各注册了一个 {@code KeyMapping}（绑定到鼠标左/右键）。
 * 本移植<b>直接复用原版的攻击键/使用键</b>，理由：
 * <ol>
 *   <li>新建绑定到同一物理按键的 KeyMapping 会与原版<b>冲突</b>，
 *       在按键设置界面显示成红色，且玩家改键后行为会分裂；</li>
 *   <li>本仓库 {@code TaCZKeyCategory} 记录过一个相关的坑 ——
 *       26.2 的按键分类标题从 {@code Identifier} 推导，
 *       写错命名空间会导致界面显示原始键名。新增分类等于多踩一次；</li>
 *   <li>近战攻击本来就该跟随玩家自定义的攻击键，而不是硬编码鼠标左键。</li>
 * </ol>
 * <p>当前直接按<b>物理鼠标左右键</b>判定（与上游一致，上游那两个 KeyMapping
 * 也是硬绑到鼠标左右键的）。若日后要支持自定义键位，
 * 应改为比对 {@code Minecraft#options} 的 {@code keyAttack}/{@code keyUse}，
 * 而不是新建 KeyMapping。
 *
 * <h2>与 {@code AttackEntityCallback} 的关系</h2>
 * 两条路<b>会同时触发</b>（点到实体时）。为避免同一次点击结算两遍，
 * 第 3 步的 {@code MeleeAttackHandler} 已改为<b>只拦截、不结算</b>，
 * 真正的结算统一走本类 → C2S 包 → {@code CombatProperties#preAttack}。
 * 服务端 {@code preAttack} 自带冷却校验，即便两条路都发了包也只会生效一次。
 */
@Environment(EnvType.CLIENT)
public final class MeleeAttackKeys {
    /**
     * 客户端早按缓冲：冷却只剩这么多 tick 时按下的键，等冷却结束立即出手，而不是吞掉。
     * 连点时节奏因此稳定，不会因为某一下点早了几十毫秒就整拍丢失。必须小于服务端的
     * {@link me.xjqsh.lrtactical.capability.CombatProperties#SERVER_INPUT_BUFFER_TICKS}，
     * 留出网络延迟的余量。
     */
    public static final int CLIENT_INPUT_BUFFER_TICKS = 3;

    /** 物理左键是否按住（在 Pre 里记录：Post 在 Pre 被取消时不会触发，松开事件可能丢失）。 */
    private static boolean leftHeld;
    private static MeleeAction queued;

    private MeleeAttackKeys() {
    }

    /** 记录左键按住状态，供 {@link #onClientTick} 的按住连击使用。 */
    public static void onMouseButtonPre(InputEvent.MouseButton.Pre event) {
        if (event.getButton() == InputConstants.MOUSE_BUTTON_LEFT) {
            leftHeld = event.getAction() != InputConstants.RELEASE;
        }
    }

    /**
     * 每个客户端 tick 末尾（玩家 tick 已经把冷却减过）：
     * <ol>
     *   <li>执行早按缓冲里的那一击；</li>
     *   <li>按住左键时，冷却一到就继续轻击（上游 {@code AttackKeys#tick} 用 {@code isDown()} 轮询，同样只对左键）。</li>
     * </ol>
     */
    public static void onClientTick(Minecraft mc) {
        LocalPlayer player = mc.player;
        if (player == null || !isInGame() || !(player.getMainHandItem().getItem() instanceof IMeleeWeapon)) {
            queued = null;
            if (player == null) leftHeld = false;
            return;
        }
        var combat = ModCapabilities.combatProperties(player);
        if (queued != null) {
            int coolDown = combat.getCoolDownTick();
            if (coolDown <= 0) {
                MeleeAction action = queued;
                queued = null;
                tryAttack(action);
            } else if (coolDown > CLIENT_INPUT_BUFFER_TICKS) {
                queued = null; // 期间换了武器（进入拔出时间）之类：作废
            }
        }
        // 只在冷却已到时出手：按住不进早按缓冲，否则松手后缓冲里那一击还会打出去
        if (leftHeld && queued == null && combat.getCoolDownTick() <= 0) {
            tryAttack(MeleeAction.LEFT);
        }
    }

    /** 鼠标按下时触发（左键=轻击，右键=重击）。 */
    public static void onMousePress(InputEvent.MouseButton.Post event) {
        if (event.getAction() != InputConstants.PRESS) {
            return;
        }
        // 必须用本仓库既有的 isInGame()，不能自己写 mc.screen != null ——
        // 26.2 的 GUI 重组已把 Minecraft#screen 移到 Hud#screen()（字节码确认
        // Minecraft 上已无 screen 字段），该工具类的注释里正记录了这次变更。
        // 它还一并检查了「加载覆盖层 / 鼠标是否被捕获 / 窗口是否激活」，
        // 比只判断一个 screen 更严谨（否则 alt-tab 出去点击也会挥刀）。
        if (!isInGame()) {
            return;
        }
        int button = event.getButton();
        if (button == InputConstants.MOUSE_BUTTON_LEFT) {
            tryAttack(MeleeAction.LEFT);
        } else if (button == InputConstants.MOUSE_BUTTON_RIGHT) {
            tryAttack(MeleeAction.RIGHT);
        }
    }

    /**
     * 发起一次攻击。
     *
     * <p>客户端先自行走一遍 {@code preAttack}：
     * 一来做本地冷却判断（避免冷却中疯狂发包），
     * 二来触发前冲位移与挥手动画。真实伤害由服务端结算。
     */
    private static void tryAttack(MeleeAction action) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || player.isSpectator() || mc.gameMode == null) {
            return;
        }
        ItemStack stack = player.getMainHandItem();
        if (!(stack.getItem() instanceof IMeleeWeapon weapon)) {
            return;
        }
        if (!weapon.canAttack(player, stack, action)) {
            return;
        }

        var combat = ModCapabilities.combatProperties(player);
        if (combat.getCoolDownTick() > 0) {
            if (combat.getCoolDownTick() <= CLIENT_INPUT_BUFFER_TICKS) {
                queued = action; // 只留最新一个，连点不会攒出多击
            }
            return;
        }

        var origin = player.getEyePosition();
        var direction = player.getLookAngle().normalize();

        // 客户端本地状态机：进入冷却 + 排前冲位移
        if (!combat.preAttack(action, origin, direction)) {
            return;
        }
        // 先触发 LRTactical 内容包里的攻击动画。
        //
        // 对照上游 1.21.1 的 AttackKeys：preAttack 成功后会立即
        // renderer.triggerAnimation(stack, "attack_left"/"attack_right")，再 swing 手臂。
        // 本移植此前只做了冷却/位移/发包/vanilla swing，漏掉了这一句；所以 draw、inspect
        // 这类由其它输入触发的动画正常，唯独左右键攻击没有内容包动作。
        triggerAttackAnimation(stack, action);
        // 第三人称（PAL）攻击动画。preAttack 已经自增过计数，减 1 得到与服务端广播一致的 combo
        me.xjqsh.lrtactical.client.animation.LrThirdPersonAnimation.onAttack(
                player, action, combat.getActionCount(action) - 1);
        // 通知服务端做权威结算。先确保服务端知道当前选中格（上游同）：
        // 刚切到这把武器的同一 tick 出手时，否则服务端会按旧物品判定并拒绝。
        mc.gameMode.ensureHasSentCarriedItem();
        ClientPlayNetworking.send(new ClientMessagePrepareMeleeAttack(action, origin, direction));
        // 挥手动画（纯表现）
        // 26.3: swing(hand) 单参重载已删，签名变为 swing(hand, SwingAnimation, boolean)。
        // 这里是近战物品的表现性挥手，取主手物品自己的攻击动画（与 vanilla
        // Minecraft#startAttack 的取法一致）；第三参 sendToSwingingEntity=false
        // 同 vanilla 客户端侧的一贯传法 —— 本调用在客户端，服务端的权威结算由
        // 上一行的 ClientMessagePrepareMeleeAttack 负责，不靠这次挥手同步。
        player.swing(InteractionHand.MAIN_HAND,
                player.getItemInHand(InteractionHand.MAIN_HAND).getAttackAnimation(), false);
    }

    private static void triggerAttackAnimation(ItemStack stack, MeleeAction action) {
        var renderer = cn.sh1rocu.tacz.compat.fabric.BuiltinItemRendererRegistry.INSTANCE.get(stack.getItem());
        if (renderer instanceof com.tacz.guns.client.renderer.item.AnimateGeoItemRenderer<?, ?> animated) {
            animated.triggerAnimation(stack, action.getId());
        }
    }
}
