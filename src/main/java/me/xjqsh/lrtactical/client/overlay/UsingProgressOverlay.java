package me.xjqsh.lrtactical.client.overlay;

import me.xjqsh.lrtactical.api.LrTacticalAPI;
import me.xjqsh.lrtactical.api.item.IConsumable;
import me.xjqsh.lrtactical.api.item.ICustomItem;
import me.xjqsh.lrtactical.api.item.IThrowable;
import me.xjqsh.lrtactical.init.ModCapabilities;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;

/** 26.2 extracted-HUD port of LRTactical's use/cook/melee progress feedback. */
@Environment(EnvType.CLIENT)
public final class UsingProgressOverlay {
    public static final net.minecraft.resources.Identifier ARROW_TEXTURE =
            net.minecraft.resources.Identifier.fromNamespaceAndPath(me.xjqsh.lrtactical.EquipmentMod.MOD_ID, "textures/gui/arrow.png");

    private UsingProgressOverlay() {
    }

    public static void render(GuiGraphicsExtractor graphics, float partialTick) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null) {
            return;
        }

        int x = graphics.guiWidth() / 2 - 16;
        int y = graphics.guiHeight() / 2 + 16;
        ItemStack stack = player.getUseItem();
        if (!stack.isEmpty() && stack.getItem() instanceof ICustomItem customItem) {
            int maxTicks = customItem.getMaxUsingTick(stack);
            int usingTicks = player.getTicksUsingItem();
            if (maxTicks > 0) {
                float progress = Mth.clamp(usingTicks / (float) maxTicks, 0.0F, 1.0F);
                int alpha = progress >= 1.0F
                        ? Mth.clamp((int) (80 + 80 * Math.sin(usingTicks / 2.0F)), 1, 160)
                        : 0x80;
                boolean toggle = stack.getItem() instanceof IConsumable
                        && LrTacticalAPI.getConsumableIndex(stack)
                        .map(index -> index.getData().isToggleUse()).orElse(false);
                int color = (alpha << 24) | (toggle ? 0x00FF00 : 0xFFFFFF);
                graphics.fill(x, y, x + Math.round(progress * 32), y + 4, color);

                if (stack.getItem() instanceof IThrowable throwable) {
                    throwable.getThrowableIndex(stack).ifPresent(index -> {
                        var data = index.getData();
                        int life = data.getEntityData().getLifeTime();
                        int maxCookTicks = Math.max(1, life);
                        if (data.isCookable() && life > 0 && usingTicks >= data.getPrepareTime()) {
                            // Matches ThrowableItem: in-hand detonation at prepare + full lifeTime.
                            // Keep this denominator in lockstep with that threshold, or the bar
                            // will read full before (or after) the grenade actually cooks out.
                            float cooked = Mth.clamp(
                                    (usingTicks - data.getPrepareTime()) / (float) maxCookTicks,
                                    0.0F, 1.0F);
                            graphics.fill(x, y, x + Math.round(cooked * 32), y + 4,
                                    (alpha << 24) | 0xFF0000);
                        }
                    });
                    if (player.isCrouching()) {
                        // 下蹲 = 低抛提示（随 LR 美术一同导入，见 LRTACTICAL_ASSETS.tsv）。
                        // 原图是 16x8；参数与上游 blit(tex, x, y, 0, 0, 8, 4, 8, 4) 相同：
                        // UV 按声明的贴图尺寸 8x4 归一化，因此是把整张图缩到 8x4 画出。
                        // 上游以 0.7 透明度绘制 -> 颜色 0xB3FFFFFF。
                        graphics.blit(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, ARROW_TEXTURE,
                                x + 12, y + 6, 0, 0, 8, 4, 8, 4, 0xB3FFFFFF);
                    }
                }

                if (toggle) {
                    Component hint = Component.translatable("overlay.lrtactical.consumable.toggle_hint");
                    graphics.text(minecraft.font, hint,
                            graphics.guiWidth() / 2 - minecraft.font.width(hint) / 2,
                            y + 8, 0xFFFFFFFF, true);
                }
            }
        }

        var combat = ModCapabilities.combatProperties(player);
        if (combat.getCoolDownTick() > 0 && combat.getLastMaxTick() > 0) {
            float progress = 1.0F - Mth.clamp(
                    combat.getCoolDownTick() / (float) combat.getLastMaxTick(), 0.0F, 1.0F);
            graphics.fill(x, y, x + Math.round(progress * 32), y + 4, 0x80FFFFFF);
        }
    }
}
