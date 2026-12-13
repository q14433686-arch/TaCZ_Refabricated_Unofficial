package com.tacz.guns.test;

import com.tacz.guns.GunMod;
import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.api.item.builder.GunItemBuilder;
import com.tacz.guns.client.gui.GunRefitScreen;
import com.tacz.guns.client.input.RefitKey;
import com.tacz.guns.client.input.ReloadKey;
import com.tacz.guns.resource.network.CommonNetworkCache;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingContext;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionHand;

/** A real join, cache sync and held-item render. The screenshot is evidence, not a pixel oracle. */
public class PackClientSmoke implements FabricClientGameTest {
    @Override public void runTest(ClientGameTestContext context) {
        var id = Identifier.parse("tacz:qr_24");
        GunMod.LOGGER.info("PORT_SMOKE_CLIENT: creating world");
        try (var world = context.worldBuilder().create()) {
            context.waitFor(client -> CommonNetworkCache.INSTANCE.getGunIndex(id) != null
                    && TimelessAPI.getClientGunIndex(id).isPresent());
            GunMod.LOGGER.info("PORT_SMOKE_CLIENT: default client index and sync installed");
            context.runOnClient(mc -> DefaultClientCatalogSmoke.client());
            world.getServer().runOnServer(server -> world.getConnection().getServerPlayer().setItemInHand(
                    InteractionHand.MAIN_HAND, GunItemBuilder.create().setId(id).setAmmoCount(3).build()));
            context.waitFor(client -> {
                var stack = client.player.getMainHandItem();
                return stack.getItem() instanceof IGun gun && id.equals(gun.getGunId(stack));
            });
            world.getConnection().waitForChunksRender();
            context.waitTicks(30);
            saveFrame(context, "tacz_held_default_gun");
            context.getInput().pressKey(RefitKey.REFIT_KEY);
            context.waitForScreen(GunRefitScreen.class);
            context.runOnClient(mc -> {
                if (!KeyMappingContext.of(RefitKey.REFIT_KEY).isActive(mc)
                        || KeyMappingContext.of(ReloadKey.RELOAD_KEY).isActive(mc)) {
                    throw new AssertionError("Wrong input contexts in refit screen");
                }
            });
            context.waitTicks(5);
            saveFrame(context, "tacz_refit");
            context.getInput().pressKey(RefitKey.REFIT_KEY);
            context.waitForScreen(null);
            context.waitTicks(5);
            GunMod.LOGGER.info("PORT_SMOKE_CLIENT: refit input contexts passed");
        }
        GunMod.LOGGER.info("PORT_SMOKE_CLIENT: world closed");
    }

    static void saveFrame(ClientGameTestContext context, String name) {
        var path = context.takeScreenshot(name);
        try {
            long bytes = java.nio.file.Files.size(path);
            if (bytes <= 0) throw new AssertionError("Empty screenshot: " + path);
            GunMod.LOGGER.info("PORT_SMOKE_CLIENT: saved {} ({} bytes)", path, bytes);
        } catch (java.io.IOException e) {
            throw new AssertionError("Unreadable screenshot: " + path, e);
        }
    }
}
