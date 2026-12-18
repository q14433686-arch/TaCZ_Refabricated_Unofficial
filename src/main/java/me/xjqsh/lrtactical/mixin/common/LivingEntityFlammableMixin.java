package me.xjqsh.lrtactical.mixin.common;

import me.xjqsh.lrtactical.effect.BurnedEffect;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * 易燃效果的火焰伤害倍率。上游挂在 NeoForge {@code LivingDamageEvent.Pre}（护甲、魔法减免、
 * 伤害吸收都算完之后、扣血之前）。原版对应位置是 {@code actuallyHurt} 里调用
 * {@code CombatTracker#recordDamage} 之前，所以在那里改写 {@code dmg}。
 *
 * <p>{@code Player} 覆写了 {@code actuallyHurt} 且不调 super，见 {@link PlayerFlammableMixin}。
 */
@Mixin(LivingEntity.class)
public abstract class LivingEntityFlammableMixin {
    @ModifyVariable(method = "actuallyHurt", argsOnly = true, ordinal = 0,
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/world/damagesource/CombatTracker;recordDamage(Lnet/minecraft/world/damagesource/DamageSource;F)V"))
    private float lrtactical$flammable(float dmg, ServerLevel level, DamageSource source) {
        return BurnedEffect.modifyFireDamage((LivingEntity) (Object) this, source, dmg);
    }
}
