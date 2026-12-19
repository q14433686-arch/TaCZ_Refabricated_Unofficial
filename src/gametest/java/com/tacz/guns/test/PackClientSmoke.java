package com.tacz.guns.test;

import com.mojang.blaze3d.platform.InputConstants;
import com.tacz.guns.GunMod;
import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.api.item.builder.GunItemBuilder;
import com.tacz.guns.client.gui.GunRefitScreen;
import com.tacz.guns.client.input.RefitKey;
import com.tacz.guns.client.input.ReloadKey;
import com.tacz.guns.client.render.scope.BorrowedScopeTextures;
import com.tacz.guns.client.render.scope.ScopeMaskRenderer;
import com.tacz.guns.client.render.scope.ScopeMaskTarget;
import com.tacz.guns.client.render.scope.ScopeMaskTextureHandle;
import com.tacz.guns.resource.network.CommonNetworkCache;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingContext;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import com.tacz.guns.client.input.GunInputHandler;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionHand;

/** A real join, cache sync and held-item render. The screenshot is evidence, not a pixel oracle. */
public class PackClientSmoke implements FabricClientGameTest {
    @Override public void runTest(ClientGameTestContext context) {
        var id = Identifier.parse("tacz:qr_24");
        GunMod.LOGGER.info("PORT_SMOKE_CLIENT: creating world");
        var world = context.worldBuilder().create();
        var save = world.getWorldSave();
        // 26.3 R2 同步的新增冒烟套件由 runTest 末尾统一调度（见 suitesAtEnd()）。
        try (world) {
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
            checkReboundInput(context);
            GunMod.LOGGER.info("PORT_SMOKE_CLIENT: refit input contexts passed");
            ScopeDepthSmoke.run(context, world);
            ScopeDepthSmoke.reload(context);
            ScopeUserRegressionSmoke.run(context, world);
            ScopeLensSmoke.run(context, world);
        }
        context.runOnClient(mc -> {
            if (ScopeMaskTarget.isAvailable() || ScopeMaskRenderer.hadMaskLastFrame()
                    || ScopeMaskRenderer.hasMaskThisFrame() || ScopeMaskRenderer.hasMaskBounds()
                    || BorrowedScopeTextures.get(ScopeMaskTextureHandle.ID) != null) {
                throw new AssertionError("Stale mask resources survived disconnect");
            }
        });
        try (var reopened = save.open()) {
            context.waitFor(mc -> CommonNetworkCache.INSTANCE.getGunIndex(id) != null
                    && TimelessAPI.getClientGunIndex(id).isPresent());
            reopened.getConnection().waitForChunksRender();
            ScopeDepthSmoke.run(context, reopened);
        }
        GunMod.LOGGER.info("PORT_SMOKE_CLIENT: world closed and reopened with fresh mask");
    }

    private static void checkReboundInput(ClientGameTestContext context) {
        var mapping = RefitKey.REFIT_KEY;
        var original = context.computeOnClient(mc -> KeyMappingHelper.getBoundKeyOf(mapping));
        try {
            context.getInput().pressKey(options -> options.keyInventory);
            context.waitFor(mc -> mc.gui.screen() != null);
            context.runOnClient(mc -> {
                if (KeyMappingContext.of(mapping).isActive(mc)) throw new AssertionError("Refit active in inventory");
                mapping.setKey(KeyMappingHelper.getBoundKeyOf(mc.options.keyInventory));
                KeyMapping.resetMapping();
            });
            // The key that dismisses inventory must not also open refit at the tail of keyPress.
            context.getInput().pressKey(options -> options.keyInventory);
            context.waitTicks(5);
            context.runOnClient(mc -> {
                if (mc.gui.screen() != null) throw new AssertionError("Inventory close leaked: " + mc.gui.screen());
                mapping.setKey(InputConstants.Type.MOUSE.getOrCreate(4));
                KeyMapping.resetMapping();
            });
            context.getInput().pressMouse(4);
            context.waitForScreen(GunRefitScreen.class);
            context.getInput().pressMouse(4);
            context.waitForScreen(null);
        } finally {
            context.runOnClient(mc -> {
                mapping.setKey(original);
                KeyMapping.resetMapping();
            });
        }
    }

    static java.nio.file.Path saveFrame(ClientGameTestContext context, String name) {
        var path = context.takeScreenshot(name);
        try {
            long bytes = java.nio.file.Files.size(path);
            if (bytes <= 0) throw new AssertionError("Empty screenshot: " + path);
            GunMod.LOGGER.info("PORT_SMOKE_CLIENT: saved {} ({} bytes)", path, bytes);
            return path;
        } catch (java.io.IOException e) {
            throw new AssertionError("Unreadable screenshot: " + path, e);
        }
    }
}
