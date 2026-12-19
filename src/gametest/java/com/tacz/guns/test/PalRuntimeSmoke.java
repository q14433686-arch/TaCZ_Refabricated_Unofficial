package com.tacz.guns.test;

import com.mojang.authlib.GameProfile;
import com.tacz.guns.GunMod;
import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.item.builder.GunItemBuilder;
import com.tacz.guns.compat.playeranimator.AnimationName;
import com.tacz.guns.compat.playeranimator.PlayerAnimatorCompat;
import com.tacz.guns.compat.playeranimator.pal.PalAssetManager;
import com.zigythebird.playeranim.animation.PlayerAnimationController;
import com.zigythebird.playeranim.api.PlayerAnimationAccess;
import com.zigythebird.playeranimcore.animation.Animation;
import com.zigythebird.playeranimcore.api.firstPerson.FirstPersonMode;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;

import java.util.Set;
import java.util.UUID;

/** One integrated client, actual PAL controllers, one additional client-side avatar in its world.
 * The observing hook counts model setups, not ticks, so an offscreen interval cannot pass by
 * inadvertently continuing to animate in a second view. This is not a second network client. */
public final class PalRuntimeSmoke {
    public static final class Frames {
        public static int watched = Integer.MIN_VALUE, count;
        public static PartPose leftArm;
    }

    static void run(ClientGameTestContext ctx) {
        SmokeAccess.refresh(ctx);
        if (!PlayerAnimatorCompat.isInstalled()) throw new AssertionError("PAL integration is not installed");
        var camera = ctx.computeOnClient(mc -> mc.options.getCameraType());
        var facing = ctx.computeOnClient(mc -> new float[]{mc.player.getYRot(), mc.player.getXRot()});
        SmokeAccess.lookAt(ctx, 180, 0); // look away before constructing the player to the south
        var remote = ctx.computeOnClient(mc -> {
            var actor = new RemotePlayer(mc.level, new GameProfile(UUID.randomUUID(), "PortPose"));
            // A real client's spawn packet supplies the ID before ClientLevel.addEntity looks it up.
            // This local-only fixture has no packet; leave positive server IDs and existing actors alone.
            int id = -1;
            while (mc.level.getEntity(id) != null) id--;
            actor.setId(id);
            // In the original head-on picture the local first-person model hid the remote grip.
            // Keep the observer still; show the avatar in profile on the left of the image.
            actor.snapTo(mc.player.position().add(1.5, 0, 3.5));
            actor.setYRot(90); actor.setYHeadRot(90); actor.yBodyRot = 90;
            actor.setNoGravity(true);
            Frames.watched = actor.getId(); Frames.count = 0;
            mc.level.addEntity(actor);
            return actor;
        });
        try {
            ctx.waitTicks(5);
            var rifle = equip(ctx, remote, "ak47");
            await(ctx, remote, rifle, true, "offscreen initial rifle");
            ctx.waitTicks(5);
            ctx.runOnClient(mc -> {
                var upper = layer(remote, PlayerAnimatorCompat.LOOP_UPPER_ANIMATION);
                if (upper.getAnimationTicks() <= 0 || Frames.count != 0) throw new AssertionError("Offscreen tick/control: model=" + Frames.count + ", time=" + upper.getAnimationTicks());
            });
            SmokeAccess.lookAt(ctx, 0, 0);
            ctx.waitFor(mc -> Frames.count > 0);
            ctx.waitTicks(12); // sample the settled hold, not a transient fade
            var riflePose = ctx.computeOnClient(mc -> Frames.leftArm);
            ctx.takeScreenshot("tacz_pal_remote_rifle");
            SmokeAccess.lookAt(ctx, 180, 0); ctx.waitTicks(3);
            int before = ctx.computeOnClient(mc -> Frames.count);
            ctx.runOnClient(mc -> remote.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY));
            await(ctx, remote, rifle, false, "offscreen put-away");
            var pistol = equip(ctx, remote, "glock_17");
            if (rifle == pistol) throw new AssertionError("Fixture needs distinct hold clips");
            await(ctx, remote, pistol, true, "offscreen pistol");
            if (ctx.computeOnClient(mc -> Frames.count) != before) throw new AssertionError("Avatar was not out of view during switch");
            SmokeAccess.lookAt(ctx, 0, 0);
            ctx.waitFor(mc -> Frames.count > before);
            await(ctx, remote, pistol, true, "visible pistol");
            ctx.waitTicks(12);
            ctx.takeScreenshot("tacz_pal_remote_pistol");
            ctx.runOnClient(mc -> {
                // The two stock hold clips share the right-arm channel. The support (left)
                // arm, not just the displayed item/active clip ID, must take a different pose.
                var pistolPose = Frames.leftArm;
                float dz = Math.abs(riflePose.z() - pistolPose.z());
                float rz = Math.abs(riflePose.zRot() - pistolPose.zRot());
                if (!(dz > 1 && rz > .12f)) throw new AssertionError("Re-entry did not update the rendered support arm: " + riflePose + " / " + pistolPose);
                GunMod.LOGGER.info("PORT_PAL: re-entry support arm Δz={}, Δroll={}", dz, rz);
            });

            var local = ctx.computeOnClient(mc -> mc.player);
            ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_BACK));
            await(ctx, local, rifle, true, "local F5 rifle");
            ctx.runOnClient(mc -> {
                if (layer(local, PlayerAnimatorCompat.LOOP_UPPER_ANIMATION) == layer(remote, PlayerAnimatorCompat.LOOP_UPPER_ANIMATION))
                    throw new AssertionError("PAL controller shared across players");
                mc.options.setCameraType(CameraType.FIRST_PERSON);
            });
            await(ctx, local, rifle, false, "first-person hand isolation");
            await(ctx, remote, pistol, true, "remote unaffected by F5");
            GunMod.LOGGER.info("PORT_PAL: offscreen rifle/empty/pistol, two visible re-entries, independent remote/local controllers and F5 hand isolation passed");
            lrMelee(ctx, remote);
        } finally {
            ctx.runOnClient(mc -> { Frames.watched = Integer.MIN_VALUE; Frames.leftArm = null; remote.discard(); mc.options.setCameraType(camera); });
            SmokeAccess.lookAt(ctx, facing[0], facing[1]);
        }
    }

    private static final Identifier LR_LOWER = Identifier.fromNamespaceAndPath("lrtactical", "melee_lower");
    private static final Identifier LR_UPPER = Identifier.fromNamespaceAndPath("lrtactical", "melee_upper");
    private static final Identifier LR_ATTACK = Identifier.fromNamespaceAndPath("lrtactical", "melee_attack");

    /** LRTactical melee on the same remote avatar: idle/attack layers 97-99, the one-shot ending by itself,
     * and stop -> re-equip (PAL 1.2.x mutes a controller forever after fadeOut; LrPalAnimations must not).
     * The dagger has no third_person_animation and is the negative control for both layer state and arm pose. */
    private static void lrMelee(ClientGameTestContext ctx, RemotePlayer remote) {
        var bat = ctx.computeOnClient(mc -> me.xjqsh.lrtactical.resource.CommonAssetsManager.get()
                .getMeleeIndex(Identifier.fromNamespaceAndPath("lrtactical", "baseball_bat")).createItemStack());
        var dagger = ctx.computeOnClient(mc -> me.xjqsh.lrtactical.resource.CommonAssetsManager.get()
                .getMeleeIndex(Identifier.fromNamespaceAndPath("lrtactical", "dagger")).createItemStack());
        SmokeAccess.lookAt(ctx, 0, 0);
        ctx.runOnClient(mc -> remote.setItemInHand(InteractionHand.MAIN_HAND, dagger));
        ctx.waitFor(mc -> !layer(remote, PlayerAnimatorCompat.LOOP_UPPER_ANIMATION).isActive());
        ctx.waitTicks(15);
        var daggerPose = ctx.computeOnClient(mc -> {
            if (layer(remote, LR_UPPER).isActive() || layer(remote, LR_LOWER).isActive())
                throw new AssertionError("Dagger has no third_person_animation but an LR melee layer is playing");
            return Frames.leftArm;
        });
        ctx.takeScreenshot("tacz_pal_remote_melee_dagger");

        ctx.runOnClient(mc -> remote.setItemInHand(InteractionHand.MAIN_HAND, bat));
        ctx.waitFor(mc -> layer(remote, LR_UPPER).isActive() && layer(remote, LR_LOWER).isActive(), 100);
        ctx.waitTicks(15); // past the idle fade-in
        var idlePose = ctx.computeOnClient(mc -> Frames.leftArm);
        ctx.takeScreenshot("tacz_pal_remote_melee_idle");
        float idleDelta = rotDelta(daggerPose, idlePose);
        if (idleDelta < .5f) throw new AssertionError("Bat hold_upper did not move the rendered support arm: " + daggerPose + " / " + idlePose);

        // attack_right = melee_upper3 (1.2 s); its left arm is raised overhead around 0.3-0.85 s
        ctx.runOnClient(mc -> me.xjqsh.lrtactical.compat.pal.LrPalAnimations.playAttack(remote, me.xjqsh.lrtactical.api.melee.MeleeAction.RIGHT, 0));
        ctx.waitFor(mc -> layer(remote, LR_ATTACK).isActive(), 20);
        ctx.waitTicks(10);
        var swingPose = ctx.computeOnClient(mc -> Frames.leftArm);
        ctx.takeScreenshot("tacz_pal_remote_melee_attack");
        float swingDelta = rotDelta(idlePose, swingPose);
        if (swingDelta < .5f) throw new AssertionError("attack_right did not move the rendered support arm: " + idlePose + " / " + swingPose);
        ctx.waitFor(mc -> !layer(remote, LR_ATTACK).isActive(), 100);
        ctx.runOnClient(mc -> {
            if (!layer(remote, LR_UPPER).isActive()) throw new AssertionError("Idle layer stopped together with the one-shot attack");
            me.xjqsh.lrtactical.compat.pal.LrPalAnimations.playAttack(remote, me.xjqsh.lrtactical.api.melee.MeleeAction.LEFT, 1);
        });
        ctx.waitFor(mc -> layer(remote, LR_ATTACK).isActive(), 20);

        ctx.runOnClient(mc -> remote.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY));
        ctx.waitFor(mc -> !layer(remote, LR_UPPER).isActive() && !layer(remote, LR_ATTACK).isActive() && !layer(remote, LR_LOWER).isActive(), 100);
        ctx.runOnClient(mc -> remote.setItemInHand(InteractionHand.MAIN_HAND, bat));
        ctx.waitFor(mc -> layer(remote, LR_UPPER).isActive(), 100);
        GunMod.LOGGER.info("PORT_PAL_LR: bat idle arm Δrot={} vs dagger, attack_right Δrot={} vs idle; one-shot ended alone, replay, stop and re-equip passed", idleDelta, swingDelta);
    }

    /** #145: PAL calls our factories for every Avatar. Mannequins must get no TACZ/LR layer; client players must. */
    static String mannequinLayers(net.minecraft.world.entity.Avatar mannequin, AbstractClientPlayer player) {
        var ids = java.util.List.of(PlayerAnimatorCompat.LOWER_ANIMATION, PlayerAnimatorCompat.LOOP_UPPER_ANIMATION,
                PlayerAnimatorCompat.ONCE_UPPER_ANIMATION, PlayerAnimatorCompat.ROTATION_ANIMATION, LR_LOWER, LR_UPPER, LR_ATTACK,
                Identifier.fromNamespaceAndPath("lrtactical", "melee_rotation"));
        for (var id : ids) {
            if (PlayerAnimationAccess.getPlayerAnimationLayer(mannequin, id) != null)
                throw new AssertionError("Mannequin received PAL layer " + id);
            layer(player, id); // throws if the player lost it
        }
        return "PAL: mannequin has none of the " + ids.size() + " TACZ/LR layers, local player has all";
    }

    private static float rotDelta(PartPose a, PartPose b) {
        return Math.abs(a.xRot() - b.xRot()) + Math.abs(a.yRot() - b.yRot()) + Math.abs(a.zRot() - b.zRot());
    }

    private static Animation equip(ClientGameTestContext ctx, AbstractClientPlayer actor, String id) {
        return ctx.computeOnClient(mc -> {
            var item = GunItemBuilder.create().setId(Identifier.fromNamespaceAndPath("tacz", id)).build();
            actor.setItemInHand(InteractionHand.MAIN_HAND, item);
            var display = TimelessAPI.getGunDisplay(item).orElseThrow();
            for (var layerId : Set.of(PlayerAnimatorCompat.LOWER_ANIMATION, PlayerAnimatorCompat.LOOP_UPPER_ANIMATION,
                    PlayerAnimatorCompat.ONCE_UPPER_ANIMATION, PlayerAnimatorCompat.ROTATION_ANIMATION)) {
                if (layer(actor, layerId).getFirstPersonMode() != FirstPersonMode.DISABLED) throw new AssertionError("Layer leaked into hand: " + layerId);
            }
            return PalAssetManager.INSTANCE.get(display.getPlayerAnimator3rd(), AnimationName.HOLD_UPPER).orElseThrow();
        });
    }

    private static PlayerAnimationController layer(AbstractClientPlayer actor, Identifier id) {
        if (PlayerAnimationAccess.getPlayerAnimationLayer(actor, id) instanceof PlayerAnimationController c) return c;
        throw new AssertionError("Missing controller: " + id);
    }

    private static void await(ClientGameTestContext ctx, AbstractClientPlayer actor, Animation expected, boolean playing, String name) {
        try {
            ctx.waitFor(mc -> {
                var c = layer(actor, PlayerAnimatorCompat.LOOP_UPPER_ANIMATION);
                return playing ? c.isActive() && c.getCurrentAnimationInstance() == expected : !c.isActive();
            });
        } catch (AssertionError e) { throw new AssertionError("PAL " + name + ": " + ctx.computeOnClient(mc -> String.valueOf(layer(actor, PlayerAnimatorCompat.LOOP_UPPER_ANIMATION).getAnimationState())), e); }
    }
}
