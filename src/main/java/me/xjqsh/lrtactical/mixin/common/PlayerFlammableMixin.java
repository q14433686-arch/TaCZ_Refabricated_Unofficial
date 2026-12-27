package me.xjqsh.lrtactical.mixin.common;

import me.xjqsh.lrtactical.effect.BurnedEffect;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * {@link LivingEntityFlammableMixin} 的玩家版：{@code Player#actuallyHurt} 是完整覆写、不调 super。
 */
@Mixin(Player.class)
public abstract class PlayerFlammableMixin {
    @ModifyVariable(method = "actuallyHurt", argsOnly = true, ordinal = 0,
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/world/damagesource/CombatTracker;recordDamage(Lnet/minecraft/world/damagesource/DamageSource;F)V"))
    private float lrtactical$flammable(float dmg, ServerLevel level, DamageSource source) {
        return BurnedEffect.modifyFireDamage((LivingEntity) (Object) this, source, dmg);
    }
}
