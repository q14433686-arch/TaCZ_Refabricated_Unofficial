package me.xjqsh.lrtactical.mixin.common;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalFloatRef;
import me.xjqsh.lrtactical.enchantment.Backstab;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * 「背刺」附魔对原版攻击（持剑、斧等）的挂接 —— 代替上游的 NeoForge {@code CriticalHitEvent}。
 *
 * <p>26.3 {@code Player#attack}：
 * <pre>
 * criticalAttack = fullStrengthAttack &amp;&amp; this.canCriticalAttack(entity);
 * if (criticalAttack) baseDamage *= 1.5f;
 * </pre>
 * 包住 {@code canCriticalAttack}：从背后命中时强制暴击，并把倍率记到共享局部量里；
 * 再改写紧随其后的常量 {@code 1.5f}。暴击粒子/音效随 {@code criticalAttack} 自然出现。
 *
 * <p>与上游的一处差别：NeoForge 的事件在「蓄力未满」时也会触发，而这里
 * {@code canCriticalAttack} 被 {@code fullStrengthAttack &&} 短路，蓄力未满的攻击不会背刺。
 * 这与原版「未蓄满不能暴击」一致，取它而不是另找注入点。
 */
@Mixin(Player.class)
public abstract class PlayerAttackBackstabMixin {
    @WrapOperation(method = "attack", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/player/Player;canCriticalAttack(Lnet/minecraft/world/entity/Entity;)Z"))
    private boolean lrtactical$backstabCrit(Player self, Entity target, Operation<Boolean> original,
                                            @Share("backstab") LocalFloatRef multiplier) {
        boolean vanilla = original.call(self, target);
        float value = Backstab.multiplier(self, target, vanilla);
        multiplier.set(value);
        return vanilla || value > 0F;
    }

    @ModifyExpressionValue(method = "attack", at = @At(value = "CONSTANT", args = "floatValue=1.5"))
    private float lrtactical$backstabMultiplier(float original, @Share("backstab") LocalFloatRef multiplier) {
        float value = multiplier.get();
        return value > 0F ? value : original;
    }
}
