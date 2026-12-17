package me.xjqsh.lrtactical.mixin.common;

import me.xjqsh.lrtactical.api.item.ICustomItem;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.ItemCombinerMenu;
import net.minecraft.world.inventory.ItemCombinerMenuSlotDefinition;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 铁砧不能把两个<b>不同</b>的 LR 物品合在一起（上游 {@code AnvilMenuMixin}）。
 *
 * <p>同类的 LR 物品共用一个注册物品（所有近战武器都是同一个 {@code MeleeItem}，靠 {@code CUSTOM_DATA}
 * 里的 id 区分），原版铁砧只看注册物品是否相同，于是会允许「拿一根棒球棍去修一把刀」，
 * 附魔也会跟着合并过去。这里在 {@code createResult} 开头拦下：两个输入都是 LR 物品、
 * 但 {@link ICustomItem#isSame} 判为不同时，清空结果和花费。
 *
 * <p>26.3 的字段与上游一致：{@code private final DataSlot cost}、{@code private int repairItemCountCost}，
 * 输入/输出槽是父类 {@code ItemCombinerMenu} 的 {@code protected} 字段。
 */
@Mixin(AnvilMenu.class)
public abstract class AnvilMenuMixin extends ItemCombinerMenu {
    @Shadow
    @Final
    private DataSlot cost;

    @Shadow
    private int repairItemCountCost;

    public AnvilMenuMixin(@Nullable MenuType<?> menuType, int containerId, Inventory inventory,
                           ContainerLevelAccess access, ItemCombinerMenuSlotDefinition slots) {
        super(menuType, containerId, inventory, access, slots);
    }

    @Inject(method = "createResult", at = @At("HEAD"), cancellable = true)
    private void lrtactical$rejectDifferentCustomItems(CallbackInfo ci) {
        ItemStack first = this.inputSlots.getItem(0);
        ItemStack second = this.inputSlots.getItem(1);
        if (first.getItem() instanceof ICustomItem item && second.getItem() instanceof ICustomItem
                && !item.isSame(first, second)) {
            this.resultSlots.setItem(0, ItemStack.EMPTY);
            this.cost.set(0);
            this.repairItemCountCost = 0;
            ci.cancel();
        }
    }
}
