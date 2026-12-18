package com.tacz.guns.test;

import com.mojang.blaze3d.platform.InputConstants;
import com.tacz.guns.GunMod;
import me.xjqsh.lrtactical.api.item.IConsumable;
import me.xjqsh.lrtactical.api.item.IMeleeWeapon;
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
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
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
 *   <li>the anvil guard (same LR content repairs, different LR content on the shared base item does not);</li>
 *   <li>melee: every hit after the first still deals damage and starts a cooldown (combo index wraps); a server a few
 *       ticks behind still lands the hit, one far behind does not; early clicks are kept; holding repeats at the cooldown rate.</li>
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
            melee(ctx, world);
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

    // ------------------------------------------------------------------ melee timing

    /**
     * "Swing animation but no damage" (user report): the client starts its cooldown on the click, the server only
     * when the packet arrives, so whenever the server is a few ticks behind (latency, low TPS, draw-time skew)
     * a click made the moment the client is ready used to be dropped silently. The integrated server here runs in
     * step with the client, so the skew is injected by adding ticks to the server-side cooldown.
     * Dagger attack_left: cooldown 12, delay 0, cone 3.5 blocks / 40 degrees.
     */
    private static void melee(ClientGameTestContext ctx, TestSingleplayerContext world) {
        var server = world.getServer();
        var input = ctx.getInput();
        var dagger = CommonAssetsManager.get().getMeleeIndex(Identifier.fromNamespaceAndPath("lrtactical", "dagger")).createItemStack();
        RackPreviewSmoke.equip(world, dagger);
        ctx.waitFor(mc -> mc.player.getMainHandItem().getItem() instanceof IMeleeWeapon);
        Object[] spawned = server.computeOnServer(s -> {
            var p = world.getConnection().getServerPlayer();
            var husk = java.util.Objects.requireNonNull(EntityTypes.HUSK.create(p.level(), EntitySpawnReason.COMMAND));
            husk.setNoAi(true);
            husk.setNoGravity(true);
            husk.setSilent(true);
            husk.setPersistenceRequired();
            husk.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
            husk.setHealth(1000);
            Vec3 anchor = p.position().add(0, 0, 2);
            husk.snapTo(anchor.x, anchor.y, anchor.z, 180, 0);
            if (!p.level().addFreshEntity(husk)) throw new AssertionError("Could not spawn melee target");
            return new Object[]{husk.getId(), anchor};
        });
        int target = (Integer) spawned[0];
        var probes = new java.util.ArrayList<String>();
        Vec3 anchor = (Vec3) spawned[1];
        try {
            ctx.waitFor(mc -> mc.level.getEntity(target) != null);
            input.lookAt(0, 18); // south, at the husk's chest from 2 blocks
            ready(ctx, world);

            // control: the fixture is hit at all, and how much one hit takes off
            click(ctx, probes);
            observe(ctx, world, target, anchor, 4);
            float perHit = 1000 - health(world, target);
            if (perHit <= 0) throw new AssertionError("Fixture: a ready dagger click did not damage the husk; clicks " + probes);

            // 0) the second and third hits (combo 1, 2 on a single-entry attack config) land and start a full cooldown.
            //    Was the user-visible bug: getAttackInfo(action, combo) returned null past the first entry, so every hit
            //    after the first played the swing with no damage and no cooldown until the weapon was switched.
            int consecutive = 0;
            for (int i = 0; i < 2; i++) {
                ready(ctx, world);
                float b = health(world, target);
                click(ctx, probes);
                observe(ctx, world, target, anchor, 4);
                consecutive += hits(b, health(world, target), perHit);
            }
            int cdAfter = ctx.computeOnClient(mc -> ModCapabilities.combatProperties(mc.player).getCoolDownTick());
            GunMod.LOGGER.info("PORT_LR_MELEE_STEP: hits 2-3 at ready -> {} hits, client cooldown afterwards {}", consecutive, cdAfter);
            if (consecutive != 2 || cdAfter < 5)
                throw new AssertionError("Consecutive dagger hits: " + consecutive + "/2 landed, client cooldown " + cdAfter + "; clicks " + probes);

            // 1) server 3 ticks behind: the click at client-ready must still land (was: animation only)
            skewServer(world, 3);
            ctx.waitFor(mc -> ModCapabilities.combatProperties(mc.player).getCoolDownTick() == 0);
            float before = health(world, target);
            click(ctx, probes);
            observe(ctx, world, target, anchor, 10);
            int lagged = hits(before, health(world, target), perHit);
            GunMod.LOGGER.info("PORT_LR_MELEE_STEP: {} hp per hit; server 3 ticks late -> {} hit", perHit, lagged);

            // 2) server 10 ticks behind (beyond the 5-tick buffer): still rejected, the server stays authoritative
            ready(ctx, world);
            click(ctx, probes);
            observe(ctx, world, target, anchor, 2);
            skewServer(world, 10);
            ctx.waitFor(mc -> ModCapabilities.combatProperties(mc.player).getCoolDownTick() == 0);
            before = health(world, target);
            click(ctx, probes);
            observe(ctx, world, target, anchor, 12);
            int early = hits(before, health(world, target), perHit);
            GunMod.LOGGER.info("PORT_LR_MELEE_STEP: server 10 ticks late -> {} hit", early);

            // 3) a click 2 ticks before the client is ready is kept and fires when it is (was: swallowed)
            ready(ctx, world);
            click(ctx, probes);
            var cds = new java.util.ArrayList<Integer>();
            for (int i = 0; i < 30; i++) {
                int cd = ctx.computeOnClient(mc -> ModCapabilities.combatProperties(mc.player).getCoolDownTick());
                cds.add(cd);
                if (cd == 2) break;
                ctx.waitTick();
            }
            if (cds.get(cds.size() - 1) != 2)
                throw new AssertionError("Client cooldown never read 2 after a ready click: " + cds + " (server 3 late "
                        + lagged + ", 10 late " + early + "); clicks " + probes);
            before = health(world, target);
            click(ctx, probes);
            observe(ctx, world, target, anchor, 8);
            int buffered = hits(before, health(world, target), perHit);
            GunMod.LOGGER.info("PORT_LR_MELEE_STEP: click 2 ticks early -> {} hit", buffered);

            // 4) holding the button keeps attacking at the cooldown rate (upstream AttackKeys#tick), and stops on release
            ready(ctx, world);
            before = health(world, target);
            input.holdMouse(InputConstants.MOUSE_BUTTON_LEFT);
            var held = observe(ctx, world, target, anchor, 50);
            input.releaseMouse(InputConstants.MOUSE_BUTTON_LEFT);
            float atRelease = health(world, target);
            observe(ctx, world, target, anchor, 20);
            int heldHits = hits(before, atRelease, perHit);
            int afterRelease = hits(atRelease, health(world, target), perHit);
            int minGap = Integer.MAX_VALUE;
            for (int i = 1; i < held.size(); i++) minGap = Math.min(minGap, held.get(i) - held.get(i - 1));

            if (lagged != 1 || early != 0 || buffered != 1 || heldHits < 4 || heldHits > 5 || minGap < 11 || afterRelease != 0)
                throw new AssertionError("Melee timing: server 3 ticks late " + lagged + " hit (want 1), 10 ticks late " + early
                        + " (want 0), click 2 ticks early " + buffered + " (want 1), held 50 ticks " + heldHits + " at " + held
                        + " (want 4-5, gap >= 11), after release " + afterRelease + " (want 0); clicks " + probes);
            GunMod.LOGGER.info("PORT_LR_MELEE: hits 2-3 landed with cooldown, server 3 ticks late 1 hit, 10 ticks late 0, click 2 ticks early 1, held 50 ticks {} hits at ticks {}, after release 0; {} hp per hit",
                    heldHits, held, perHit);
        } finally {
            input.releaseMouse(InputConstants.MOUSE_BUTTON_LEFT);
            server.runOnServer(s -> {
                var husk = world.getConnection().getServerPlayer().level().getEntity(target);
                if (husk != null) husk.discard();
            });
        }
    }

    /** One real left click; records whether the client actually started an attack (count/cooldown) and why not. */
    private static void click(ClientGameTestContext ctx, java.util.List<String> probes) {
        var input = ctx.getInput();
        int[] before = ctx.computeOnClient(mc -> new int[]{
                ModCapabilities.combatProperties(mc.player).getActionCount(me.xjqsh.lrtactical.api.melee.MeleeAction.LEFT),
                ModCapabilities.combatProperties(mc.player).getCoolDownTick()});
        input.holdMouse(InputConstants.MOUSE_BUTTON_LEFT);
        String after = ctx.computeOnClient(mc -> {
            var combat = ModCapabilities.combatProperties(mc.player);
            return "count " + before[0] + "->" + combat.getActionCount(me.xjqsh.lrtactical.api.melee.MeleeAction.LEFT)
                    + " cd " + before[1] + "->" + combat.getCoolDownTick()
                    + (com.tacz.guns.util.InputExtraCheck.isInGame() ? "" : " NOT-IN-GAME")
                    + (mc.player.getMainHandItem().getItem() instanceof IMeleeWeapon ? "" : " held=" + mc.player.getMainHandItem());
        });
        input.releaseMouse(InputConstants.MOUSE_BUTTON_LEFT);
        ctx.waitTick();
        probes.add(after);
    }

    private static void ready(ClientGameTestContext ctx, TestSingleplayerContext world) {
        ctx.waitFor(mc -> ModCapabilities.combatProperties(mc.player).getCoolDownTick() == 0
                && com.tacz.guns.util.InputExtraCheck.isInGame(), 100);
        world.getServer().waitFor(s -> {
            var combat = ModCapabilities.combatProperties(world.getConnection().getServerPlayer());
            return combat.getCoolDownTick() == 0 && !combat.hasPendingAttack();
        }, 100);
    }

    private static void skewServer(TestSingleplayerContext world, int ticks) {
        world.getServer().runOnServer(s -> {
            var combat = ModCapabilities.combatProperties(world.getConnection().getServerPlayer());
            combat.setCoolDownTick(combat.getCoolDownTick() + ticks);
        });
    }

    /** Waits {@code ticks}, pinning the husk to its anchor each tick (melee push ignores knockback resistance);
     * returns the tick indices at which it lost health. */
    private static java.util.List<Integer> observe(ClientGameTestContext ctx, TestSingleplayerContext world, int target, Vec3 anchor, int ticks) {
        var drops = new java.util.ArrayList<Integer>();
        float last = health(world, target);
        for (int i = 0; i < ticks; i++) {
            ctx.waitTick();
            float now = world.getServer().computeOnServer(s -> {
                var husk = (net.minecraft.world.entity.LivingEntity) world.getConnection().getServerPlayer().level().getEntity(target);
                husk.snapTo(anchor.x, anchor.y, anchor.z, 180, 0);
                husk.setDeltaMovement(Vec3.ZERO);
                return husk.getHealth();
            });
            if (now < last - .01f) drops.add(i);
            last = now;
        }
        return drops;
    }

    private static float health(TestSingleplayerContext world, int target) {
        return world.getServer().computeOnServer(s ->
                ((net.minecraft.world.entity.LivingEntity) world.getConnection().getServerPlayer().level().getEntity(target)).getHealth());
    }

    private static int hits(float before, float after, float perHit) {
        return Math.round((before - after) / perHit);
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
