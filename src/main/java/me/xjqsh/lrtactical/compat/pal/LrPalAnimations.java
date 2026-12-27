package me.xjqsh.lrtactical.compat.pal;

import com.tacz.guns.compat.playeranimator.AnimationName;
import com.tacz.guns.compat.playeranimator.pal.PalAssetManager;
import com.tacz.guns.compat.playeranimator.pal.SafeAdjustmentModifier;
import com.zigythebird.playeranim.animation.PlayerAnimationController;
import com.zigythebird.playeranim.api.PlayerAnimationAccess;
import com.zigythebird.playeranim.api.PlayerAnimationFactory;
import com.zigythebird.playeranimcore.animation.Animation;
import com.zigythebird.playeranimcore.animation.layered.modifier.AbstractFadeModifier;
import com.zigythebird.playeranimcore.api.firstPerson.FirstPersonMode;
import com.zigythebird.playeranimcore.easing.EasingType;
import com.zigythebird.playeranimcore.enums.PlayState;
import me.xjqsh.lrtactical.EquipmentMod;
import me.xjqsh.lrtactical.api.LrTacticalAPI;
import me.xjqsh.lrtactical.api.item.IMeleeWeapon;
import me.xjqsh.lrtactical.api.melee.MeleeAction;
import me.xjqsh.lrtactical.client.animation.ThirdPersonAnimationConfig;
import me.xjqsh.lrtactical.client.resource.display.MeleeDisplayInstance;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * 近战武器的第三人称 PAL 动画（上游 {@code PlayerAnimatorIntegration}、{@code IdleAnimationHandler}、
 * {@code MeleeAnimationListener} 三个类合在一起）。
 *
 * <h2>层</h2>
 * 上游用三层：上半身 40、下半身 41、视角修正 42，攻击动画与上半身待机<b>共用</b>一层，
 * 每帧检查「攻击动画是否还没播完」来决定要不要切回待机。
 * PAL 的一次性动画播完后控制器会自己变成 inactive，所以这里把攻击单独放一层，
 * 叠在待机上面：攻击时盖住待机，播完自动露出底下的待机，不需要上游那段判断。
 *
 * <p>优先级 97-100 排在 TACZ 的 93-96 之上。两边的触发条件互斥（一个要求手持枪，一个要求手持近战），
 * 所以正常情况下不会同时有动画；切换物品的淡出期间以近战这边为准。
 *
 * <h2>停止</h2>
 * 照搬 {@code PalAnimationManager#stop} 的规避：PAL 的 fadeOut 会让控制器永久哑掉，
 * 所以停止 = 「FADE_IN 到 null」，并且每层只发一次（反复发会不停重置淡入，永远淡不完）。
 */
public final class LrPalAnimations {
    private static final int UPPER_FADE = 4;
    private static final int LOWER_FADE = 8;
    private static final int STOP_FADE = 8;
    private static final int ROTATION_STOP_FADE = 4;

    private static final AtomicBoolean INITIALIZED = new AtomicBoolean();
    /** 已经发过「淡出到 null」的层，见类注释。 */
    private static final Map<AbstractClientPlayer, Set<Layer>> STOPPING =
            Collections.synchronizedMap(new WeakHashMap<>());

    private enum Layer {
        LOWER("melee_lower", 97),
        UPPER("melee_upper", 98),
        ATTACK("melee_attack", 99),
        ROTATION("melee_rotation", 100);

        private final Identifier id;
        private final int priority;

        Layer(String path, int priority) {
            this.id = Identifier.fromNamespaceAndPath(EquipmentMod.MOD_ID, path);
            this.priority = priority;
        }
    }

    private LrPalAnimations() {
    }

    public static void init() {
        if (!INITIALIZED.compareAndSet(false, true)) {
            return;
        }
        for (Layer layer : Layer.values()) {
            registerController(layer);
        }

        // 上游挂在 RenderFrameEvent.Post（每帧）；这里与 TACZ 一样按客户端 tick 更新，
        // 动画本身由 PAL 按自己的时钟推进，状态判定没必要每帧做。
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            if (mc.level != null && !mc.isPaused()) {
                for (var player : mc.level.players()) {
                    if (player instanceof AbstractClientPlayer clientPlayer) {
                        update(clientPlayer);
                    }
                }
            }
        });
    }

    private static void registerController(Layer layer) {
        PlayerAnimationFactory.ANIMATION_DATA_FACTORY.registerFactory(layer.id, layer.priority, avatar -> {
            // 同 PalAnimationManager：PAL 对所有 Avatar（含假人 Mannequin、单人存档里服务端的玩家）
            // 都会调用工厂；这里只驱动客户端玩家，其余返回 null（不挂层）。见 issue #145。
            if (!(avatar instanceof AbstractClientPlayer)) return null;
            PlayerAnimationController controller = new PlayerAnimationController(
                    avatar, (animationController, data, setter) -> PlayState.STOP
            );
            controller.setFirstPersonMode(FirstPersonMode.DISABLED);
            if (layer == Layer.ROTATION) {
                controller.addModifierLast(new SafeAdjustmentModifier(new LrPalRotationAdjustment(avatar)));
            }
            return controller;
        });
    }

    // ---------------------------------------------------------------- 待机 / 移动

    private static void update(AbstractClientPlayer player) {
        ThirdPersonAnimationConfig config = skip(player) ? null : getConfig(player.getMainHandItem());
        Identifier file = config == null ? null : config.getAnimationPath();
        if (file == null || !PalAssetManager.INSTANCE.contains(file)) {
            stopAll(player);
            return;
        }
        String state = movementState(player);
        play(player, Layer.UPPER, file, config.getAnimation(true, state, 0), UPPER_FADE);
        play(player, Layer.LOWER, file, config.getAnimation(false, state, 0), LOWER_FADE);
        // 视角修正层只需要「有一段在播的动画」让修正器生效，动画内容本身是空的
        play(player, Layer.ROTATION, file, AnimationName.EMPTY, UPPER_FADE);
    }

    /** 上游的判定：睡觉、爬梯、游泳、鞘翅飞行时不播放。另外第一人称下的本地玩家也不必播放。 */
    private static boolean skip(AbstractClientPlayer player) {
        if (player.getPose() == Pose.SLEEPING || player.onClimbable() || player.isSwimming()
                || player.getPose() == Pose.FALL_FLYING) {
            return true;
        }
        Minecraft mc = Minecraft.getInstance();
        return player == mc.player && mc.options.getCameraType().isFirstPerson();
    }

    /**
     * 与上游 {@code getPlayerMovementState} 相同的分档和阈值，
     * 只是速度改用「本 tick 与上 tick 的位置差」：远端玩家在客户端上的 deltaMovement 基本不更新，
     * 用它会让别人看起来永远站着不动。
     */
    private static String movementState(AbstractClientPlayer player) {
        double dx = player.getX() - player.xo;
        double dy = player.getY() - player.yo;
        double dz = player.getZ() - player.zo;
        if (!player.onGround()) {
            return dy > 0 ? "jump" : "fall";
        }
        double speed = dx * dx + dz * dz;
        if (player.isCrouching()) {
            return speed > 0.001 ? "sneak_walk" : "sneak";
        }
        if (player.isSprinting()) {
            return "sprint";
        }
        if (speed > 0.001) {
            return speed > 0.05 ? "run" : "walk";
        }
        return "idle";
    }

    @Nullable
    private static ThirdPersonAnimationConfig getConfig(ItemStack stack) {
        if (!(stack.getItem() instanceof IMeleeWeapon)) {
            return null;
        }
        return LrTacticalAPI.getMeleeDisplay(stack)
                .map(MeleeDisplayInstance::getThirdPersonAnimation)
                .orElse(null);
    }

    // ---------------------------------------------------------------- 攻击

    /**
     * 上游 {@code MeleeAnimationListener}：从 {@code upper} 里按动作名取动画，
     * 写成列表时按 {@code combo % size} 轮流使用。
     */
    public static void playAttack(AbstractClientPlayer player, MeleeAction action, int combo) {
        if (skip(player)) {
            return;
        }
        ThirdPersonAnimationConfig config = getConfig(player.getMainHandItem());
        Identifier file = config == null ? null : config.getAnimationPath();
        if (file == null) {
            return;
        }
        String name = config.getAnimation(true, action.getId(), combo);
        Animation animation = name == null ? null : PalAssetManager.INSTANCE.get(file, name).orElse(null);
        PlayerAnimationController controller = controller(player, Layer.ATTACK);
        if (animation == null || controller == null) {
            return;
        }
        clearStopMark(player, Layer.ATTACK);
        // 连击时同一段动画也要从头播，所以这里不做「已经在播就跳过」的判断
        controller.replaceAnimationWithFade(
                AbstractFadeModifier.standardFadeIn(UPPER_FADE, EasingType.EASE_IN_OUT_SINE), animation);
    }

    // ---------------------------------------------------------------- 工具

    private static void play(AbstractClientPlayer player, Layer layer, Identifier file,
                             @Nullable String name, int fadeTicks) {
        if (name == null) {
            stop(player, layer, fadeTicks);
            return;
        }
        Animation animation = PalAssetManager.INSTANCE.get(file, name).orElse(null);
        PlayerAnimationController controller = controller(player, layer);
        if (animation == null || controller == null) {
            return;
        }
        // getCurrentAnimationInstance() 在控制器停下后仍会返回最后一段，所以必须同时检查 isActive()
        if (controller.isActive() && controller.getCurrentAnimationInstance() == animation) {
            return;
        }
        clearStopMark(player, layer);
        controller.replaceAnimationWithFade(
                AbstractFadeModifier.standardFadeIn(fadeTicks, EasingType.EASE_IN_OUT_SINE), animation);
    }

    private static void stopAll(AbstractClientPlayer player) {
        stop(player, Layer.UPPER, STOP_FADE);
        stop(player, Layer.ATTACK, STOP_FADE);
        stop(player, Layer.LOWER, STOP_FADE);
        stop(player, Layer.ROTATION, ROTATION_STOP_FADE);
    }

    private static void stop(AbstractClientPlayer player, Layer layer, int fadeTicks) {
        PlayerAnimationController controller = controller(player, layer);
        if (controller == null || !controller.isActive()) {
            clearStopMark(player, layer);
            return;
        }
        Set<Layer> marks = STOPPING.computeIfAbsent(player,
                unused -> Collections.synchronizedSet(EnumSet.noneOf(Layer.class)));
        if (!marks.add(layer)) {
            return;
        }
        // 见类注释：只能 FADE_IN 到 null，不能 fadeOut
        controller.replaceAnimationWithFade(
                AbstractFadeModifier.standardFadeIn(fadeTicks, EasingType.EASE_IN_OUT_SINE), (Animation) null);
    }

    private static void clearStopMark(AbstractClientPlayer player, Layer layer) {
        Set<Layer> marks = STOPPING.get(player);
        if (marks != null) {
            marks.remove(layer);
        }
    }

    @Nullable
    private static PlayerAnimationController controller(AbstractClientPlayer player, Layer layer) {
        var animationLayer = PlayerAnimationAccess.getPlayerAnimationLayer(player, layer.id);
        return animationLayer instanceof PlayerAnimationController controller ? controller : null;
    }
}
