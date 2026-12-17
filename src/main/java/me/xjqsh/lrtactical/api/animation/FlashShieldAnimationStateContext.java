package me.xjqsh.lrtactical.api.animation;

import me.xjqsh.lrtactical.item.FlashShieldItem;
import net.minecraft.world.item.ItemStack;

/**
 * 闪光盾动画上下文（上游同名类）。Lua 可见面：{@code isUsing / getUsingTick / getPrepareTime}
 * 以及 {@link BaseAnimationStateContext} 的全部通用查询。
 *
 * <p>上游的 {@code getPrepareTime} 来自 {@code FlashShieldItem#getMaxUsingTick}（10 tick），
 * 这里覆写基类那个只认投掷物的版本。</p>
 */
@SuppressWarnings("unused")
public class FlashShieldAnimationStateContext extends BaseAnimationStateContext {
    private int usingTick = 0;
    private boolean using = false;
    private int shieldPrepareTime = 0;

    @Override
    public void setCurrentItem(ItemStack currentItem) {
        super.setCurrentItem(currentItem);
        if (currentItem.getItem() instanceof FlashShieldItem shield) {
            this.shieldPrepareTime = shield.getMaxUsingTick(currentItem);
        }
    }

    @Override
    public int getPrepareTime() {
        return shieldPrepareTime;
    }

    public int getUsingTick() {
        return usingTick;
    }

    public void setUsingTick(int usingTick) {
        this.usingTick = usingTick;
    }

    public boolean isUsing() {
        return using;
    }

    public void setUsing(boolean using) {
        this.using = using;
    }
}
