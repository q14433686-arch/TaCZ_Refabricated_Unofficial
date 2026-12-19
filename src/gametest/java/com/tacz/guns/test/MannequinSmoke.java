package com.tacz.guns.test;

import com.tacz.guns.GunMod;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.api.item.builder.GunItemBuilder;
import com.tacz.guns.test.PalRuntimeSmoke.Frames;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.item.ItemStack;

import java.util.function.Predicate;

/**
 * Issue #145: a {@code minecraft:mannequin} is an {@code Avatar} but not a {@code Player}. PAL runs every
 * registered animation factory from the {@code Avatar} constructor, and TACZ's own avatar render hooks see
 * mannequins too. Reproduces the report end to end, with the same command: real {@code /summon} on the
 * integrated server, the spawn packet, the client's {@code ClientMannequin}, then actual rendered frames
 * while it holds nothing, a TACZ gun and an LR melee weapon.
 *
 * <p>Runs in the default smoke (no PAL: TACZ render mixins) and in the PAL workflow (the reported crash);
 * with PAL it also asserts that the mannequin gets no TACZ/LR layers while the local player keeps them.
 */
public final class MannequinSmoke {
    private MannequinSmoke() {
    }

    static void run(ClientGameTestContext ctx, TestSingleplayerContext world) {
        var server = world.getServer();
        var facing = ctx.computeOnClient(mc -> new float[]{mc.player.getYRot(), mc.player.getXRot()});
        ctx.getInput().lookAt(0, 10);
        server.runCommand("kill @e[type=minecraft:mannequin]");
        server.runCommand("execute as @p at @s run summon minecraft:mannequin ~-1.5 ~ ~3.5 {Rotation:[-90f,0f],immovable:true}");
        int id = server.computeOnServer(s -> {
            var p = world.getConnection().getServerPlayer();
            var found = p.level().getEntitiesOfClass(Mannequin.class, p.getBoundingBox().inflate(8));
            if (found.size() != 1) throw new AssertionError("/summon minecraft:mannequin produced " + found.size() + " mannequins");
            return found.get(0).getId();
        });
        try {
            ctx.waitFor(mc -> mc.level.getEntity(id) instanceof Mannequin, 100);
            ctx.runOnClient(mc -> { Frames.watched = id; Frames.count = 0; });
            ctx.waitFor(mc -> Frames.count > 0, 100); // its PlayerModel actually set up, not just constructed
            ctx.takeScreenshot("tacz_mannequin_empty");

            var gun = GunItemBuilder.create().setId(Identifier.fromNamespaceAndPath("tacz", "ak47")).build();
            hold(ctx, world, id, gun, held -> held.getItem() instanceof IGun);
            ctx.takeScreenshot("tacz_mannequin_gun");

            var bat = ctx.computeOnClient(mc -> me.xjqsh.lrtactical.resource.CommonAssetsManager.get()
                    .getMeleeIndex(Identifier.fromNamespaceAndPath("lrtactical", "baseball_bat")).createItemStack());
            hold(ctx, world, id, bat, held -> ItemStack.isSameItemSameComponents(held, bat));
            ctx.takeScreenshot("tacz_mannequin_bat");

            String pal = Boolean.getBoolean("tacz.test.pal")
                    ? ctx.computeOnClient(mc -> PalRuntimeSmoke.mannequinLayers((Mannequin) mc.level.getEntity(id), mc.player))
                    : "PAL not loaded";
            int frames = ctx.computeOnClient(mc -> Frames.count);
            GunMod.LOGGER.info("PORT_MANNEQUIN: /summon minecraft:mannequin rendered {} frames empty/gun/bat without errors; {}", frames, pal);
        } finally {
            ctx.runOnClient(mc -> Frames.watched = Integer.MIN_VALUE);
            server.runCommand("kill @e[type=minecraft:mannequin]");
            ctx.getInput().lookAt(facing[0], facing[1]);
        }
    }

    private static void hold(ClientGameTestContext ctx, TestSingleplayerContext world, int id, ItemStack stack, Predicate<ItemStack> synced) {
        var copy = stack.copy();
        world.getServer().runOnServer(s -> {
            var m = world.getConnection().getServerPlayer().level().getEntity(id);
            if (!(m instanceof Mannequin mannequin)) throw new AssertionError("Server mannequin vanished");
            mannequin.setItemSlot(EquipmentSlot.MAINHAND, copy);
        });
        ctx.waitFor(mc -> mc.level.getEntity(id) instanceof Mannequin m && synced.test(m.getMainHandItem()), 100);
        int before = ctx.computeOnClient(mc -> Frames.count);
        ctx.waitFor(mc -> Frames.count > before + 10, 100); // rendered for a while with the new item
    }
}
