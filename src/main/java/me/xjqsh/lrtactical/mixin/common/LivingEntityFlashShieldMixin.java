package me.xjqsh.lrtactical.mixin.common;

import me.xjqsh.lrtactical.item.FlashShieldItem;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.tags.DamageTypeTags;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Optional;

/**
 * 闪光盾的被动格挡。
 *
 * <p>上游 1.21.1 改的是 {@code isDamageSourceBlocked} / {@code isBlocking}，再由
 * {@code LivingShieldBlockEvent} 按剩余耐久截断格挡量。26.3 这两个方法都没了：格挡统一走
 * {@code LivingEntity#applyItemBlocking}，且只认「正在使用、带 {@code BLOCKS_ATTACKS} 组件」的物品，
 * 而闪光盾是<b>持有即格挡</b>、不需要按住右键，且（同上游）挡的是所有正面伤害而不只是子弹。所以在入口处接管，规则见
 * {@link FlashShieldItem#tryBlock}；不适用时原样交还原版逻辑。
 */
@Mixin(LivingEntity.class)
public abstract class LivingEntityFlashShieldMixin {
    @Shadow
    protected abstract void blockUsingItem(ServerLevel level, LivingEntity attacker, DamageSource source,
                                           float damage, boolean fullyBlocked);

    // 26.4 起（含 26.4.1）applyItemBlocking 返回 Optional<Float>。
    // Mixin 泛型会擦除，仅把 CallbackInfoReturnable 写成 Float 会通过编译，
    // 但取消注入时仍会把 Float 返回给目标方法，导致运行时 ClassCastException（#149）。
    @Inject(method = "applyItemBlocking", at = @At("HEAD"), cancellable = true)
    private void lrtactical$flashShieldBlock(ServerLevel level, DamageSource source, float damage,
                                             CallbackInfoReturnable<Optional<Float>> cir) {
        Float blocked = FlashShieldItem.tryBlock((LivingEntity) (Object) this, source, damage);
        if (blocked != null) {
            // 与原版 applyItemBlocking 末尾相同：近战格挡后交给 blockUsingItem（未完全挡下时弹开持盾者）。
            // Player 的覆写还会按 BLOCKS_ATTACKS 组件破盾，闪光盾没有该组件，那一支自然跳过，
            // 破防由 FlashShieldItem#tryBlock 自己处理。
            if (blocked > 0F && !source.is(DamageTypeTags.IS_PROJECTILE)
                    && source.getDirectEntity() instanceof LivingEntity attacker) {
                this.blockUsingItem(level, attacker, source, damage, blocked >= damage);
            }
            // Optional presence 表示这次由闪光盾格挡，值是实际挡下的伤害。
            cir.setReturnValue(Optional.of(blocked));
        }
    }
}
