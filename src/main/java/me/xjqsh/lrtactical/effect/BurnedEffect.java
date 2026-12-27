package me.xjqsh.lrtactical.effect;

import me.xjqsh.lrtactical.init.ModEffects;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;

/**
 * 易燃（{@code lrtactical:flammable}），燃烧瓶的火焰云施加。移植自上游 {@code BurnedEffect}。
 *
 * <ul>
 *   <li>每 20 tick 检查一次：正在燃烧且剩余火焰时间不足 40 tick 时续 40 tick；</li>
 *   <li>火焰伤害倍率（0 级 ×2.0，每级 +0.5）见 {@link #modifyFireDamage}。</li>
 * </ul>
 *
 * <p>上游还覆写了 NeoForge 的 {@code fillEffectCures} 清空解药（牛奶无效）。Fabric/原版没有这套
 * 接口，牛奶走 {@code removeAllEffects}，因此这里喝牛奶<b>可以</b>解除——这是已知差异。
 */
public class BurnedEffect extends MobEffect {
    public BurnedEffect(int color) {
        super(MobEffectCategory.HARMFUL, color);
    }

    @Override
    public boolean applyEffectTick(ServerLevel level, LivingEntity entity, int amplifier) {
        if (entity.isOnFire()) {
            int remaining = entity.getRemainingFireTicks();
            if (remaining < 40) {
                entity.setRemainingFireTicks(remaining + 40);
            }
        }
        return true;
    }

    @Override
    public boolean shouldApplyEffectTickThisTick(int duration, int amplifier) {
        return duration % 20 == 0;
    }

    /**
     * 供 {@code LivingEntityFlammableMixin} / {@code PlayerFlammableMixin} 调用：火焰类伤害且带易燃时放大。
     */
    public static float modifyFireDamage(LivingEntity entity, DamageSource source, float dmg) {
        if (source.is(DamageTypeTags.IS_FIRE)) {
            MobEffectInstance effect = entity.getEffect(ModEffects.FLAMMABLE);
            if (effect != null) {
                return dmg * fireDamageMultiplier(effect.getAmplifier());
            }
        }
        return dmg;
    }

    /** 火焰伤害倍率：0 级为 200%，此后每级 +50%（与上游 {@code EntityHurtEventHandler} 一致）。 */
    public static float fireDamageMultiplier(int amplifier) {
        return 2.0f + amplifier * 0.5f;
    }
}
