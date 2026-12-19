package com.tacz.guns.test;

import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.nio.file.Path;

/** 26.3 R2 测试辅助类（SnowstormMaterialSmoke.read / RackPreviewSmoke.equip）的等价垫片。 */
final class SyncSmokeSupport {
    private SyncSmokeSupport() {}

    static BufferedImage read(Path path) {
        try { return ImageIO.read(path.toFile()); } catch (Exception ex) { throw new RuntimeException(ex); }
    }

    static void equip(TestSingleplayerContext w, ItemStack stack) {
        w.getServer().runOnServer(s -> {
            var p = w.getConnection().getServerPlayer();
            p.setItemInHand(InteractionHand.MAIN_HAND, stack);
            p.inventoryMenu.broadcastChanges();
        });
    }
}
