package com.tacz.guns.test;

import com.mojang.blaze3d.platform.InputConstants;
import com.tacz.guns.GunMod;
import me.xjqsh.lrtactical.api.item.IConsumable;
import me.xjqsh.lrtactical.entity.GrenadeEntity;
import me.xjqsh.lrtactical.init.ModCapabilities;
import me.xjqsh.lrtactical.resource.CommonAssetsManager;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

import java.awt.image.BufferedImage;

/**
 * LRTactical behaviours added for upstream parity, each with a control that fails without the feature:
 * <ul>
 *   <li>toggle-use consumables through the real input path, with Use bound to the mouse and to a keyboard key
 *       (vanilla potion = release still stops use; HUD bar read from the framebuffer);</li>
 *   <li>grenade screen shake end to end: server explosion -> S2C payload -> camera angles
 *       (an explosion outside radius x2 must not move the camera);</li>
 *   <li>the anvil guard (same LR content repairs, different LR content on the shared base item does not).</li>
 * </ul>
 */
final class LrTacticalSmoke {
    private static final Identifier AI2 = Identifier.fromNamespaceAndPath("lrtactical", "ai2");
    private static final Identifier MEDICAL = Identifier.fromNamespaceAndPath("lrtactical", "medical");

    static void run(ClientGameTestContext ctx, TestSingleplayerContext world) {
        var oldUse = ctx.computeOnClient(mc -> KeyMappingHelper.getBoundKeyOf(mc.options.keyUse));
        var facing = ctx.computeOnClient(mc -> new float[]{mc.player.getYRot(), mc.player.getXRot()});
        var input = ctx.getInput();
        try {
            bindUse(ctx, InputConstants.Type.MOUSE.getOrCreate(InputConstants.MOUSE_BUTTON_RIGHT));
            input.lookAt(facing[0], -60); // sky behind the HUD bar: green bar pixels are unambiguous
            toggleUse(ctx, world);
            anvil(world);
            shake(ctx, world);
        } finally {
            input.releaseKey(o -> o.keyUse);
            ctx.runOnClient(mc -> {
                mc.options.keyUse.setKey(oldUse);
                KeyMapping.resetMapping();
            });
            RackPreviewSmoke.equip(world, ItemStack.EMPTY);
            input.lookAt(facing[0], facing[1]);
        }
    }

    private static void bindUse(ClientGameTestContext ctx, InputConstants.Key key) {
        ctx.runOnClient(mc -> {
            mc.options.keyUse.setKey(key);
            KeyMapping.resetMapping();
        });
    }

    // ------------------------------------------------------------------ toggle use

    private static void toggleUse(ClientGameTestContext ctx, TestSingleplayerContext world) {
        var input = ctx.getInput();
        // Control: a vanilla drink stops when Use is released (hunger/game mode do not matter for potions).
        RackPreviewSmoke.equip(world, new ItemStack(Items.POTION));
        ctx.waitFor(mc -> mc.player.getMainHandItem().is(Items.POTION));
        ctx.waitTicks(5);
        input.holdKey(o -> o.keyUse);
        ctx.waitTicks(4);
        assertUsing(ctx, world, true, "potion while held");
        input.releaseKey(o -> o.keyUse);
        ctx.waitTicks(4);
        assertUsing(ctx, world, false, "potion after release (vanilla control)");

        RackPreviewSmoke.equip(world, ai2());
        ctx.waitFor(mc -> mc.player.getMainHandItem().getItem() instanceof IConsumable);
        ctx.waitTicks(25); // draw_time 14
        ctx.waitFor(mc -> !ModCapabilities.coolDowns(mc.player).isOnCooldown(MEDICAL), 200);

        // 1) mouse-bound Use: release keeps using, second press cancels without restarting
        input.holdKey(o -> o.keyUse);
        ctx.waitTicks(4);
        input.releaseKey(o -> o.keyUse);
        ctx.waitTicks(40);
        assertUsing(ctx, world, true, "ai2 40 ticks after mouse release");
        int scale = ctx.computeOnClient(mc -> mc.getWindow().getGuiScale());
        int using = greenBar(SnowstormMaterialSmoke.read(ctx.takeScreenshot("tacz_lr_toggle_using")), scale);
        input.pressKey(o -> o.keyUse);
        ctx.waitTicks(3);
        assertUsing(ctx, world, false, "ai2 after second mouse press");
        ctx.waitTicks(6);
        assertUsing(ctx, world, false, "ai2 restarted by the cancelling mouse press");
        int cancelled = greenBar(SnowstormMaterialSmoke.read(ctx.takeScreenshot("tacz_lr_toggle_cancelled")), scale);
        if (using < 20 * scale * scale || cancelled > 4)
            throw new AssertionError("Toggle HUD bar: using=" + using + " px, cancelled=" + cancelled + " px (scale " + scale + ")");
        assertNotConsumed(world, "mouse cancel");

        // 2) keyboard-bound Use (key events are not cancellable here; UsePressGate must stop the restart)
        bindUse(ctx, InputConstants.Type.KEYBOARD.getOrCreate(InputConstants.KEY_J));
        input.holdKey(o -> o.keyUse);
        ctx.waitTicks(4);
        input.releaseKey(o -> o.keyUse);
        ctx.waitTicks(10);
        assertUsing(ctx, world, true, "ai2 after keyboard release");
        input.holdKey(o -> o.keyUse);
        ctx.waitTicks(8); // still held: the gate must keep vanilla from starting a new use
        assertUsing(ctx, world, false, "ai2 while the cancelling key is still held");
        input.releaseKey(o -> o.keyUse);
        ctx.waitTicks(3);
        assertUsing(ctx, world, false, "ai2 after keyboard cancel");
        assertNotConsumed(world, "keyboard cancel");

        // 3) mouse again, released and left alone: the use completes (cooldown category starts on the server)
        bindUse(ctx, InputConstants.Type.MOUSE.getOrCreate(InputConstants.MOUSE_BUTTON_RIGHT));
        input.holdKey(o -> o.keyUse);
        ctx.waitTicks(4);
        input.releaseKey(o -> o.keyUse);
        world.getServer().waitFor(s -> ModCapabilities.coolDowns(world.getConnection().getServerPlayer()).isOnCooldown(MEDICAL), 200);
        assertUsing(ctx, world, false, "ai2 after completion");
        GunMod.LOGGER.info("PORT_LR_TOGGLE: potion control released; ai2 kept using after mouse/key release, mouse and held-key cancel without restart or cooldown, completed after release; HUD bar {} px using / {} px cancelled",
                using, cancelled);
    }

    private static ItemStack ai2() {
        var index = CommonAssetsManager.get().getConsumableIndex(AI2);
        if (index == null) throw new AssertionError("Missing lrtactical:ai2 consumable index");
        return index.createItemStack();
    }

    private static void assertUsing(ClientGameTestContext ctx, TestSingleplayerContext world, boolean expected, String what) {
        boolean client = ctx.computeOnClient(mc -> mc.player.isUsingItem());
        boolean server = world.getServer().computeOnServer(s -> world.getConnection().getServerPlayer().isUsingItem());
        if (client != expected || server != expected)
            throw new AssertionError(what + ": expected using=" + expected + ", client=" + client + ", server=" + server);
    }

    private static void assertNotConsumed(TestSingleplayerContext world, String what) {
        world.getServer().runOnServer(s -> {
            var player = world.getConnection().getServerPlayer();
            var held = player.getMainHandItem();
            if (!(held.getItem() instanceof IConsumable) || held.getCount() != 1 || ModCapabilities.coolDowns(player).isOnCooldown(MEDICAL))
                throw new AssertionError(what + " consumed or cooled down: " + held + ", cooldown=" + ModCapabilities.coolDowns(player).isOnCooldown(MEDICAL));
        });
    }

    /** Green toggle bar (0x80 alpha) over sky: green clearly above both red and blue. Sky alone has blue > green. */
    private static int greenBar(BufferedImage image, int scale) {
        int cx = image.getWidth() / 2, cy = image.getHeight() / 2;
        int count = 0;
        for (int y = cy + 15 * scale; y < cy + 21 * scale && y < image.getHeight(); y++) {
            for (int x = cx - 17 * scale; x < cx + 17 * scale; x++) {
                int p = image.getRGB(x, y);
                int r = p >> 16 & 255, g = p >> 8 & 255, b = p & 255;
                if (g > r + 40 && g > b + 30) count++;
            }
        }
        return count;
    }

    // ------------------------------------------------------------------ anvil

    private static void anvil(TestSingleplayerContext world) {
        world.getServer().runOnServer(s -> {
            var player = world.getConnection().getServerPlayer();
            var manager = CommonAssetsManager.get();
            var batId = Identifier.fromNamespaceAndPath("lrtactical", "baseball_bat");
            var daggerId = Identifier.fromNamespaceAndPath("lrtactical", "dagger");
            ItemStack damaged = manager.getMeleeIndex(batId).createItemStack();
            damaged.setDamageValue(100);
            if (!damaged.isDamageableItem()) throw new AssertionError("Bat fixture is not damageable: " + damaged);

            var same = new AnvilMenu(0, player.getInventory(), ContainerLevelAccess.NULL);
            same.getSlot(0).set(damaged.copy());
            same.getSlot(1).set(manager.getMeleeIndex(batId).createItemStack());
            var repaired = same.getSlot(2).getItem();
            if (repaired.isEmpty() || repaired.getDamageValue() >= 100)
                throw new AssertionError("Control: bat + bat should repair, got " + repaired);

            var mixed = new AnvilMenu(1, player.getInventory(), ContainerLevelAccess.NULL);
            mixed.getSlot(0).set(damaged.copy());
            mixed.getSlot(1).set(manager.getMeleeIndex(daggerId).createItemStack());
            if (!mixed.getSlot(2).getItem().isEmpty() || mixed.getCost() != 0)
                throw new AssertionError("Bat + dagger (same base item) must not combine, got " + mixed.getSlot(2).getItem() + " cost " + mixed.getCost());
            GunMod.LOGGER.info("PORT_LR_ANVIL: bat+bat repaired to damage {}, bat+dagger empty", repaired.getDamageValue());
        });
    }

    // ------------------------------------------------------------------ screen shake

    private static void shake(ClientGameTestContext ctx, TestSingleplayerContext world) {
        RackPreviewSmoke.equip(world, ItemStack.EMPTY);
        ctx.waitFor(mc -> mc.player.getMainHandItem().isEmpty());
        ctx.getInput().lookAt(ctx.computeOnClient(mc -> mc.player.getYRot()), 0);
        ctx.waitTicks(10);
        var home = world.getServer().computeOnServer(s -> {
            var p = world.getConnection().getServerPlayer();
            boolean invulnerable = p.getAbilities().invulnerable;
            p.getAbilities().invulnerable = true; // vanilla explosion damage is not under test
            // Nor is knockback: the client scales the shake by the player's *current* distance to the blast,
            // so being pushed out of radius x2 would silently zero it (seen in CI as near=0.25 deg).
            var resistance = p.getAttribute(Attributes.EXPLOSION_KNOCKBACK_RESISTANCE);
            double oldResistance = resistance.getBaseValue();
            resistance.setBaseValue(1.0);
            return new Object[]{p.position(), invulnerable, oldResistance};
        });
        try {
            float baseline = maxDeviation(ctx, 5);
            boom(world, new Vec3(20, 1, 0));
            float far = maxDeviation(ctx, 15);
            ctx.takeScreenshot("tacz_lr_shake_far");
            boom(world, new Vec3(0, 1, 1.5));
            ctx.waitTicks(2);
            ctx.takeScreenshot("tacz_lr_shake_near");
            float near = maxDeviation(ctx, 15);
            double moved = ctx.computeOnClient(mc -> mc.player.position().distanceTo((Vec3) home[0]));
            if (baseline > .05f || far > .05f || near < 1f || moved > .5)
                throw new AssertionError("Camera deviation: baseline=" + baseline + " far=" + far + " near=" + near
                        + " degrees; player moved " + moved + " blocks");
            // The tail decays per rendered frame (≈ hundreds of ticks); later tests need a still camera.
            ctx.runOnClient(mc -> me.xjqsh.lrtactical.client.camera.ScreenShake.stop());
            ctx.waitTicks(2);
            float rest = ctx.computeOnClient(LrTacticalSmoke::deviation);
            if (rest > .05f) throw new AssertionError("Camera did not return to rest after stop: " + rest);
            GunMod.LOGGER.info("PORT_LR_SHAKE: baseline {} deg, explosion outside radius x2 {} deg, LR grenade 1.8 blocks away {} deg", baseline, far, near);
        } finally {
            ctx.runOnClient(mc -> me.xjqsh.lrtactical.client.camera.ScreenShake.stop());
            world.getServer().runOnServer(s -> {
                var p = world.getConnection().getServerPlayer();
                p.getAbilities().invulnerable = (Boolean) home[1];
                p.getAttribute(Attributes.EXPLOSION_KNOCKBACK_RESISTANCE).setBaseValue((Double) home[2]);
                Vec3 pos = (Vec3) home[0];
                p.teleportTo(pos.x, pos.y, pos.z);
                p.setDeltaMovement(Vec3.ZERO);
            });
        }
    }

    private static void boom(TestSingleplayerContext world, Vec3 offset) {
        world.getServer().runOnServer(s -> {
            var p = world.getConnection().getServerPlayer();
            var grenade = new GrenadeEntity(p, p.level(), 200);
            grenade.setPos(p.position().add(offset));
            grenade.setDamage(0);
            grenade.setRadius(2);
            grenade.setDestroyBlocks(false);
            grenade.setScreenShakeTime(20);
            grenade.setScreenShakeAmplitude(50);
            p.level().addFreshEntity(grenade);
            grenade.onDeath(null);
            grenade.discard();
        });
    }

    private static float maxDeviation(ClientGameTestContext ctx, int ticks) {
        float max = 0;
        for (int i = 0; i < ticks; i++) {
            ctx.waitTick();
            max = Math.max(max, ctx.computeOnClient(LrTacticalSmoke::deviation));
        }
        return max;
    }

    /** Camera angles vs the player's own view angles; the shake only edits the camera. */
    private static float deviation(Minecraft mc) {
        var camera = mc.gameRenderer.mainCamera();
        return Math.abs(Mth.wrapDegrees(camera.yRot() - mc.player.getViewYRot(1))) + Math.abs(camera.xRot() - mc.player.getViewXRot(1));
    }

    private LrTacticalSmoke() {
    }
}
