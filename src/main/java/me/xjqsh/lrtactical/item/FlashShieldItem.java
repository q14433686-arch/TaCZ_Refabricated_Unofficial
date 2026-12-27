package me.xjqsh.lrtactical.item;

import me.xjqsh.lrtactical.EquipmentMod;
import me.xjqsh.lrtactical.api.collision.ConeFilter;
import me.xjqsh.lrtactical.api.item.IMeleeWeapon;
import me.xjqsh.lrtactical.api.melee.MeleeAction;
import me.xjqsh.lrtactical.init.ModCapabilities;
import me.xjqsh.lrtactical.init.ModEffects;
import me.xjqsh.lrtactical.item.melee.CombatData;
import me.xjqsh.lrtactical.item.throwable.flash.StunThrowableData;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * 闪光盾（上游 {@code FlashShieldItem}）。
 *
 * <h2>行为（与上游 0.4.4 对齐）</h2>
 * <ul>
 *   <li><b>被动格挡</b>：主手持有（不用按右键）、不在切入期、未被破防且还有耐久时，
 *       挡正面来的伤害（近战、箭、爆炸、TACZ 子弹等，规则同上游，见 {@link #tryBlock}），
 *       按剩余耐久吸收，吸收多少扣多少耐久。
 *       见 {@link #tryBlock} 与 {@code mixin.common.LivingEntityFlashShieldMixin}；</li>
 *   <li><b>破防</b>：格挡时若直接伤害来源是手持破盾武器（斧）的生物，进入 {@value #DISABLE_TICKS} tick
 *       冷却，期间不能格挡、不能推击、不能闪光；</li>
 *   <li><b>右键蓄力 {@value #CHARGE_TICKS} tick 闪光</b>：对正前方的目标施加致盲/耳鸣（规则同闪光弹），
 *       自己也会短暂致盲耳鸣，随后进入 {@value #FLASH_COOLDOWN} tick 冷却；</li>
 *   <li><b>左键推击</b>：2.5 格、105° 锥形，伤害 = 攻击力属性，击退 1.2。</li>
 * </ul>
 *
 * <p>上游的耐久（450）与闪光冷却（200）来自 {@code ServerConfig}；本移植暂未引入那份配置，
 * 先固定为上游默认值。
 */
public class FlashShieldItem extends Item implements IMeleeWeapon, com.tacz.guns.api.item.IAnimationItem,
        cn.sh1rocu.tacz.api.extension.IItem {
    public static final Identifier ID = Identifier.fromNamespaceAndPath(EquipmentMod.MOD_ID, "flash_shield");
    /** 破防标记，记在 {@code CustomItemCoolDowns} 里（上游同名 {@code shield_disabled}）。 */
    public static final Identifier DISABLED_COOLDOWN = Identifier.fromNamespaceAndPath(EquipmentMod.MOD_ID, "shield_disabled");

    public static final int MAX_DURABILITY = 450;
    public static final int FLASH_COOLDOWN = 200;
    public static final int DISABLE_TICKS = 30;
    public static final int CHARGE_TICKS = 10;
    private static final int DRAW_TICKS = 10;
    private static final int ATTACK_DELAY = 5;
    private static final int ATTACK_COOLDOWN = 20;
    private static final float PUSH_RANGE = 2.5F;
    private static final float PUSH_KNOCKBACK = 1.2F;

    /** 上游用一份默认 {@code StunData}（半径 24，致盲/耳鸣 10..200 tick）。 */
    private static final StunThrowableData.StunData STUN = new StunThrowableData.StunData();

    public FlashShieldItem(Properties properties) {
        super(properties.stacksTo(1).durability(MAX_DURABILITY).attributes(ItemAttributeModifiers.builder()
                .add(Attributes.MOVEMENT_SPEED,
                        new AttributeModifier(Identifier.fromNamespaceAndPath(EquipmentMod.MOD_ID, "shield_speed"),
                                -0.25, AttributeModifier.Operation.ADD_MULTIPLIED_BASE),
                        EquipmentSlotGroup.MAINHAND)
                .build()));
    }

    // ---------------------------------------------------------------- 身份（固定，不走 NBT / index）

    @Override
    public Identifier getId(ItemStack stack) {
        return ID;
    }

    @Override
    public Identifier getDisplayId(ItemStack stack) {
        return ID;
    }

    @Override
    public void setId(ItemStack stack, Identifier id) {
        // 闪光盾只有一种，没有可写的 id
    }

    @Override
    public boolean isSame(ItemStack stack1, ItemStack stack2) {
        return ItemStack.isSameItem(stack1, stack2);
    }

    @Override
    public int getDrawTime(ItemStack stack) {
        return DRAW_TICKS;
    }

    @Override
    public int getPutAwayTime(ItemStack stack) {
        return 0;
    }

    @Override
    public int getMaxUsingTick(ItemStack stack) {
        return CHARGE_TICKS;
    }

    // ---------------------------------------------------------------- 推击（左键）

    public static boolean isDisabled(Player player) {
        return ModCapabilities.coolDowns(player).isOnCooldown(DISABLED_COOLDOWN);
    }

    @Override
    public boolean canAttack(Player attacker, ItemStack stack, MeleeAction action) {
        return action == MeleeAction.LEFT && !isDisabled(attacker);
    }

    @Override
    public boolean canAttack(ItemStack stack, MeleeAction action) {
        return action == MeleeAction.LEFT;
    }

    @Override
    public int getAttackCoolDown(ItemStack stack, MeleeAction action, int combo) {
        return ATTACK_COOLDOWN;
    }

    @Override
    public int getAttackDelay(ItemStack stack, MeleeAction action, int combo) {
        return ATTACK_DELAY;
    }

    /** 右键是蓄力闪光，走原版使用流程，不能屏蔽（上游同）。 */
    @Override
    public boolean shouldBlockUse() {
        return false;
    }

    /** 上游：持盾推击后的冷却期间不能疾跑。 */
    @Override
    public boolean canSprintingAttack() {
        return false;
    }

    @Override
    public @Nullable CombatData.MeleeMovement getAttackMovement(ItemStack stack, MeleeAction action) {
        return null;
    }

    @Override
    public int performAttack(ServerPlayer attacker, ItemStack stack, MeleeAction action, Vec3 origin, Vec3 direction,
                             int combo) {
        if (action != MeleeAction.LEFT || !(attacker.level() instanceof ServerLevel level)) {
            return 0;
        }
        float base = (float) attacker.getAttributeValue(Attributes.ATTACK_DAMAGE);
        int hits = 0;
        for (Entity target : new ConeFilter(PUSH_RANGE, 105).filterTargets(attacker, origin, direction)) {
            boolean marker = target instanceof ArmorStand stand && stand.isMarker();
            if (marker || target.distanceToSqr(attacker) > PUSH_RANGE * PUSH_RANGE) {
                continue;
            }
            if ((IMeleeWeapon.hurtTarget(attacker, target, level, base, PUSH_KNOCKBACK) & HIT) != 0) {
                hits++;
            }
        }
        attacker.causeFoodExhaustion(0.1F);
        return hits;
    }

    // ---------------------------------------------------------------- 闪光（右键蓄力）

    @Override
    public int getUseDuration(@NotNull ItemStack stack, @NotNull LivingEntity entity) {
        return CHARGE_TICKS;
    }

    @Override
    public @NotNull ItemUseAnimation getUseAnimation(@NotNull ItemStack stack) {
        // 第一人称动作完全由 Lua 状态机驱动（读 isUsing/getUsingTick），不要原版的举盾/拉弓姿势
        return ItemUseAnimation.NONE;
    }

    @Override
    public @NotNull InteractionResult use(@NotNull Level level, @NotNull Player player, @NotNull InteractionHand hand) {
        if (hand == InteractionHand.OFF_HAND) {
            return InteractionResult.FAIL;
        }
        boolean coolingDown = ModCapabilities.combatProperties(player).getCoolDownTick() > 0;
        if (coolingDown || isDisabled(player)) {
            return InteractionResult.FAIL;
        }
        player.startUsingItem(hand);
        return InteractionResult.CONSUME;
    }

    @Override
    public @NotNull ItemStack finishUsingItem(@NotNull ItemStack stack, @NotNull Level level, @NotNull LivingEntity entity) {
        if (!level.isClientSide() && entity.getTicksUsingItem() >= CHARGE_TICKS) {
            if (entity instanceof Player player) {
                player.getCooldowns().addCooldown(stack, FLASH_COOLDOWN);
                player.addEffect(new MobEffectInstance(ModEffects.BLIND, 45, 0, false, false));
                player.addEffect(new MobEffectInstance(ModEffects.DEAFENED, 60, 0, false, false));
            }
            AABB area = entity.getBoundingBox().inflate(12);
            for (Entity target : level.getEntities(entity, area, EntitySelector.NO_SPECTATORS)) {
                if (target instanceof LivingEntity living) {
                    applyFlash(entity, living);
                }
            }
        }
        return stack;
    }

    /**
     * 上游 {@code calculateAndApplyEffect}：与闪光弹的差别是多一条「目标在持盾者前方 90° 内」。
     */
    public static void applyFlash(Entity starter, LivingEntity target) {
        Vec3 origin = starter.position().add(0.0, 1.0, 0.0);
        Vec3 eyes = target.getEyePosition(1.0F);
        Vec3 targetToOrigin = origin.subtract(eyes);
        double distance = targetToOrigin.length();
        if (distance > STUN.getRadius() || distance < 1.0E-6) {
            return;
        }
        double targetAngle = Math.toDegrees(Math.acos(clamp(target.getViewVector(1.0F).dot(targetToOrigin.normalize()))));
        double starterAngle = Math.toDegrees(Math.acos(clamp(starter.getViewVector(1.0F).dot(targetToOrigin.scale(-1).normalize()))));
        if (targetAngle > 0 && targetAngle < STUN.getBlind().getMaxAngle() && starterAngle > 0 && starterAngle <= 90.0
                && target.level().clip(new ClipContext(eyes, origin, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, target))
                .getType() == HitResult.Type.MISS) {
            int blind = STUN.calcBlindDuration(distance, targetAngle);
            if (blind > 0) {
                target.addEffect(new MobEffectInstance(ModEffects.BLIND, blind, 0, false, false, true));
            }
        }
        int deafened = STUN.calcDeafenedDuration(distance);
        if (deafened > 0) {
            target.addEffect(new MobEffectInstance(ModEffects.DEAFENED, deafened, 0, false, false, true));
        }
    }

    private static double clamp(double cos) {
        return Math.max(-1.0, Math.min(1.0, cos));
    }

    // ---------------------------------------------------------------- 格挡状态

    /** 上游 {@code LivingEntityMixin#isBlocking} 的条件。 */
    public static boolean canBlock(LivingEntity entity, ItemStack stack) {
        if (!(stack.getItem() instanceof FlashShieldItem) || stack.getDamageValue() >= stack.getMaxDamage()) {
            return false;
        }
        if (entity instanceof Player player) {
            return !ModCapabilities.combatProperties(player).isDrawing() && !isDisabled(player);
        }
        return true;
    }

    /**
     * 上游 {@code LivingEntityMixin#isDamageSourceBlocked} / {@code isBlocking} + {@code ShieldBlockEventHandler}
     * + {@code PlayerMixin#disableShield}，合并到 26.3 的 {@code LivingEntity#applyItemBlocking} 入口。
     *
     * <h2>挡什么（对照 1.21.1 原版 + 上游 mixin）</h2>
     * 上游把 {@code isBlocking()} 改成「持盾即为 true」，于是原版 {@code isDamageSourceBlocked} 对
     * <b>所有</b>正面来的、不带 {@code #bypasses_shield}、不是穿透箭的伤害都返回 true（近战、箭、爆炸……），
     * 另外再单独放行正面的 {@code #tacz:bullets}。本方法照此实现：
     * <ul>
     *   <li>子弹：来源 → 自己的水平向量与视线（{@code getViewVector}）点积 &lt; 0；</li>
     *   <li>其它：同原版，用头部朝向（{@code calculateViewVector(0, yHeadRot)}）判断；</li>
     *   <li>没有来源位置的伤害（摔落、着火、药水……）不挡。</li>
     * </ul>
     * 挡下量 = {@code min(伤害, 剩余耐久)}，挡多少扣多少耐久；完全挡下时播放原版盾牌格挡音
     * （1.21.1 的实体事件 29）。
     *
     * <h2>破防</h2>
     * 非弹射物、直接来源是生物、且该生物主手武器带 {@code minecraft:weapon} 的
     * {@code disable_blocking_for_seconds}（26.3 的斧）时破防 {@value #DISABLE_TICKS} tick
     * ——对应 1.21.1 {@code Player#blockUsingShield} → {@code attacker.canDisableShield()} → {@code disableShield}。
     * 攻击者被弹开由 mixin 调原版 {@code blockUsingItem} 完成。
     *
     * @return 挡下的伤害量；{@code null} 表示闪光盾不处理这次伤害（交还原版格挡逻辑）
     */
    @Nullable
    public static Float tryBlock(LivingEntity entity, net.minecraft.world.damagesource.DamageSource source, float damage) {
        if (damage <= 0F) {
            return null;
        }
        ItemStack stack = entity.getMainHandItem();
        if (!canBlock(entity, stack)) {
            return null;
        }
        Vec3 sourcePos = source.getSourcePosition();
        if (sourcePos == null) {
            return null;
        }
        Vec3 toSelf = sourcePos.vectorTo(entity.position());
        toSelf = new Vec3(toSelf.x, 0.0, toSelf.z);
        boolean frontal;
        if (source.is(com.tacz.guns.init.ModDamageTypes.BULLETS_TAG)) {
            frontal = toSelf.dot(entity.getViewVector(1.0F)) < 0.0;
        } else {
            if (source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_SHIELD)
                    || source.getDirectEntity() instanceof net.minecraft.world.entity.projectile.arrow.AbstractArrow arrow
                    && arrow.getPierceLevel() > 0) {
                return null;
            }
            float yaw = entity.getYHeadRot() * ((float) Math.PI / 180F);
            Vec3 head = new Vec3(-Math.sin(yaw), 0.0, Math.cos(yaw));
            frontal = toSelf.normalize().dot(head) < 0.0;
        }
        if (!frontal) {
            return null;
        }
        int rest = Math.max(0, stack.getMaxDamage() - stack.getDamageValue());
        float blocked = Math.min(damage, rest);
        // 先记下是不是玩家，hurtAndBreak 可能把盾打碎、主手变空
        ServerPlayer player = entity instanceof ServerPlayer serverPlayer ? serverPlayer : null;
        boolean disable = blocked > 0F && player != null
                && !source.is(net.minecraft.tags.DamageTypeTags.IS_PROJECTILE)
                && source.getDirectEntity() instanceof LivingEntity attacker
                && canDisableBlocking(attacker);
        stack.hurtAndBreak((int) blocked, entity, net.minecraft.world.entity.EquipmentSlot.MAINHAND);
        if (blocked >= damage) {
            entity.level().playSound(null, entity.getX(), entity.getY(), entity.getZ(),
                    net.minecraft.sounds.SoundEvents.SHIELD_BLOCK, entity.getSoundSource(),
                    1.0F, 0.8F + entity.getRandom().nextFloat() * 0.4F);
        }
        if (player != null && blocked >= 1F) {
            net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(player,
                    new me.xjqsh.lrtactical.network.ServerMessageShieldFeedback(
                            me.xjqsh.lrtactical.network.ServerMessageShieldFeedback.Kind.BLOCKED));
        }
        if (disable && player.getMainHandItem().getItem() instanceof FlashShieldItem) {
            disable(player, player.getMainHandItem());
        }
        return blocked;
    }

    /**
     * 攻击者手里的武器能否破盾。26.3 原版 {@code getSecondsToDisableBlocking()} 另要求武器是
     * {@code getActiveItem()}（攻击者正在使用别的物品时为 0），这里同样沿用它，保持与原版盾牌一致。
     */
    private static boolean canDisableBlocking(LivingEntity attacker) {
        return attacker.getSecondsToDisableBlocking() > 0F;
    }

    /** 破防（上游 {@code PlayerMixin#disableShield}）。只在服务端调用。 */
    public static void disable(ServerPlayer player, ItemStack stack) {
        player.getCooldowns().addCooldown(stack, DISABLE_TICKS);
        ModCapabilities.coolDowns(player).addCooldown(DISABLED_COOLDOWN, DISABLE_TICKS);
        net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(player,
                new me.xjqsh.lrtactical.network.ServerMessageShieldFeedback(
                        me.xjqsh.lrtactical.network.ServerMessageShieldFeedback.Kind.DISABLED));
    }

    // ---------------------------------------------------------------- 渲染

    @Override
    @net.fabricmc.api.Environment(net.fabricmc.api.EnvType.CLIENT)
    public cn.sh1rocu.tacz.compat.fabric.BuiltinItemRendererRegistry.DynamicItemRenderer getCustomRenderer() {
        return me.xjqsh.lrtactical.client.renderer.item.FlashShieldItemRenderer.INSTANCE.get();
    }

    @Override
    public boolean tacz$onEntitySwing(ItemStack stack, LivingEntity entity) {
        return true;
    }
}
