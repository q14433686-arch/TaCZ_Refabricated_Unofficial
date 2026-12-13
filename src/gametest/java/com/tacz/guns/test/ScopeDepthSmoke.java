package com.tacz.guns.test;

import com.mojang.renderpearl.api.pipeline.CompareOp;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.tacz.guns.GunMod;
import com.tacz.guns.api.client.gameplay.IClientPlayerGunOperator;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.api.item.attachment.AttachmentType;
import com.tacz.guns.api.item.builder.GunItemBuilder;
import com.tacz.guns.client.input.AimKey;
import com.tacz.guns.client.model.bedrock.IlluminatedMaterials;
import com.tacz.guns.client.render.scope.ScopeBodyRenderTypes;
import com.tacz.guns.client.render.scope.ScopeMaskRenderer;
import com.tacz.guns.client.render.scope.ScopeMaskTarget;
import com.tacz.guns.client.render.scope.ScopeTextRenderTypes;
import com.tacz.guns.mixin.client.ThermalRenderSetupAccessor;
import com.tacz.guns.mixin.client.ThermalRenderTypeAccessor;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionHand;

import javax.imageio.ImageIO;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

final class ScopeDepthSmoke {
    private static DepthStencilState depth(RenderType type) {
        var setup = ((ThermalRenderTypeAccessor) (Object) type).tacz$thermalSetup();
        return ((ThermalRenderSetupAccessor) (Object) setup).tacz$pipelineProvider().apply(null).getDepthStencilState();
    }

    static void run(ClientGameTestContext ctx, TestSingleplayerContext world) {
        boolean bob = ctx.computeOnClient(mc -> mc.options.bobView().get());
        try {
            ctx.runOnClient(mc -> mc.options.bobView().set(false));
            checkDepth(ctx, world);
            ctx.waitFor(mc -> !ScopeMaskRenderer.hasMaskThisFrame() && !ScopeMaskRenderer.hadMaskLastFrame());
        } finally {
            ctx.runOnClient(mc -> mc.options.bobView().set(bob));
        }
    }

    static void reload(ClientGameTestContext ctx) {
        var old = ctx.computeOnClient(mc -> ScopeMaskTarget.current().getColorTextureView());
        var reload = ctx.computeOnClient(mc -> mc.reloadResourcePacks());
        ctx.waitFor(mc -> reload.isDone() && mc.gui.overlay() == null, 600);
        reload.join();
        ctx.runOnClient(mc -> {
            if (!old.isClosed()) throw new AssertionError("Previous mask retained across reload");
        });
        GunMod.LOGGER.info("PORT_DEPTH: released old mask on resource reload");
    }

    private static void checkDepth(ClientGameTestContext ctx, TestSingleplayerContext world) {
        var id = Identifier.parse("tacz:scope_mk4ert");
        ctx.runOnClient(mc -> {
            var texture = Identifier.parse("tacz:textures/attachment/uv/scope_mk4ert.png");
            var vanilla = RenderTypes.entityCutout(texture);
            var expected = depth(vanilla);
            if (expected == null || !expected.writeDepth()) throw new AssertionError("Missing vanilla depth reference");
            var body = ScopeBodyRenderTypes.clipped(texture);
            var materials = List.of(body, ScopeBodyRenderTypes.armClipped(texture),
                    ScopeTextRenderTypes.clippedText(texture), ScopeBodyRenderTypes.emissive(texture),
                    ScopeBodyRenderTypes.reticle(texture), ScopeBodyRenderTypes.reticleEmissive(texture),
                    IlluminatedMaterials.forBody(vanilla, true), IlluminatedMaterials.forBody(body, true));
            for (var type : materials) {
                var actual = depth(type);
                if (!expected.equals(actual)) throw new AssertionError(type + " depth: " + actual + ", expected " + expected);
            }
            var overlay = new DepthStencilState(CompareOp.ALWAYS_PASS, false);
            var overlays = List.of(ScopeTextRenderTypes.finalText(texture), ScopeBodyRenderTypes.finalOcularRing(texture),
                    ScopeBodyRenderTypes.finalReticle(texture, false), ScopeBodyRenderTypes.finalReticle(texture, true));
            for (var type : overlays) {
                if (!overlay.equals(depth(type))) throw new AssertionError("Wrong final overlay depth: " + type);
            }
            GunMod.LOGGER.info("PORT_DEPTH: {} viewmodel and {} final overlay states passed", materials.size(), overlays.size());
        });
        world.getServer().runOnServer(server -> world.getConnection().getServerPlayer().setItemInHand(
                InteractionHand.MAIN_HAND, GunItemBuilder.create().setId(Identifier.parse("tacz:m700"))
                        .putAttachment(AttachmentType.SCOPE, id).build()));
        ctx.waitFor(mc -> mc.player.getMainHandItem().getItem() instanceof IGun gun
                && id.equals(gun.getAttachmentId(mc.player.getMainHandItem(), AttachmentType.SCOPE)));
        ctx.waitTicks(50);
        checkIdleFrame(PackClientSmoke.saveFrame(ctx, "scope_idle"));
        ctx.getInput().holdKey(AimKey.AIM_KEY);
        try {
            ctx.waitFor(mc -> IClientPlayerGunOperator.fromLocalPlayer(mc.player).getClientAimingProgress(1) > .99f);
            ctx.waitTicks(10);
            PackClientSmoke.saveFrame(ctx, "scope_ads");
            ctx.runOnClient(mc -> {
                if (!ScopeMaskRenderer.hadMaskLastFrame()) throw new AssertionError("Scope mask was not rendered");
            });
        } finally {
            ctx.getInput().releaseKey(AimKey.AIM_KEY);
        }
    }

    // The front lens is fully occluded from the idle camera. Look for its bright mint
    // texels in the model area, excluding the HUD and the dim rear glass reflection.
    private static void checkIdleFrame(Path path) {
        try {
            var frame = ImageIO.read(path.toFile());
            if (frame == null) throw new AssertionError("Unreadable idle frame: " + path);
            int w = frame.getWidth(), h = frame.getHeight();
            int leaked = 0;
            for (int y = h / 3; y < h * 3 / 4; y++) {
                for (int x = w / 2; x < w * 4 / 5; x++) {
                    int rgb = frame.getRGB(x, y);
                    int r = (rgb >> 16) & 255, g = (rgb >> 8) & 255, b = rgb & 255;
                    if (near(r, g, b, 88, 155, 130) || near(r, g, b, 216, 252, 198)) leaked++;
                }
            }
            if (leaked > w * h / 10000) throw new AssertionError("Visible front lens pixels: " + leaked);
            GunMod.LOGGER.info("PORT_DEPTH: idle lens occlusion passed ({} matching pixels)", leaked);
        } catch (IOException e) {
            throw new AssertionError("Cannot inspect idle frame", e);
        }
    }

    private static boolean near(int r, int g, int b, int red, int green, int blue) {
        return Math.abs(r - red) <= 5 && Math.abs(g - green) <= 5 && Math.abs(b - blue) <= 5;
    }
}
