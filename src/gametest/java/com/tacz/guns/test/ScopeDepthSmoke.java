package com.tacz.guns.test;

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
import com.tacz.guns.mixin.client.ThermalRenderSetupAccessor;
import com.tacz.guns.mixin.client.ThermalRenderTypeAccessor;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionHand;

final class ScopeDepthSmoke {
    private static DepthStencilState depth(RenderType type) {
        var setup = ((ThermalRenderTypeAccessor) (Object) type).tacz$thermalSetup();
        return ((ThermalRenderSetupAccessor) (Object) setup).tacz$pipelineProvider().apply(null).getDepthStencilState();
    }

    static void run(ClientGameTestContext ctx, TestSingleplayerContext world) {
        var id = Identifier.parse("tacz:scope_mk4ert");
        ctx.runOnClient(mc -> {
            var texture = Identifier.parse("tacz:textures/attachment/uv/scope_mk4ert.png");
            var vanilla = RenderTypes.entityCutout(texture);
            var expected = depth(vanilla);
            if (expected == null || !expected.writeDepth()) throw new AssertionError("Missing vanilla depth reference");
            var body = ScopeBodyRenderTypes.clipped(texture);
            for (var type : java.util.List.of(body, ScopeBodyRenderTypes.emissive(texture),
                    ScopeBodyRenderTypes.reticle(texture), ScopeBodyRenderTypes.reticleEmissive(texture),
                    IlluminatedMaterials.forBody(vanilla, true), IlluminatedMaterials.forBody(body, true))) {
                var actual = depth(type);
                if (!expected.equals(actual)) throw new AssertionError(type + " depth: " + actual + ", expected " + expected);
            }
            GunMod.LOGGER.info("PORT_DEPTH: six viewmodel materials match vanilla {}", expected);
            mc.options.bobView().set(false);
        });
        world.getServer().runOnServer(server -> world.getConnection().getServerPlayer().setItemInHand(
                InteractionHand.MAIN_HAND, GunItemBuilder.create().setId(Identifier.parse("tacz:m700"))
                        .putAttachment(AttachmentType.SCOPE, id).build()));
        ctx.waitFor(mc -> mc.player.getMainHandItem().getItem() instanceof IGun gun
                && id.equals(gun.getAttachmentId(mc.player.getMainHandItem(), AttachmentType.SCOPE)));
        ctx.waitTicks(50);
        PackClientSmoke.saveFrame(ctx, "scope_idle");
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
}
