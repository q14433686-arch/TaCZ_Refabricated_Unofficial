package com.tacz.guns.test;

import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.nio.file.Path;
import java.util.UUID;
import java.util.function.Predicate;

/**
 * 26.4 客户端 gametest API 在 1.21.11 的 Fabric API（client-gametest-api-v1 4.3.5）里缺失部分的等价垫片：
 * <ul>
 *   <li>{@code world.getConnection().getServerPlayer()} → 先 {@link #refresh} 记住玩家 UUID，
 *       再在 server 线程 lambda 里用 {@link #sp}(MinecraftServer) 取；</li>
 *   <li>{@code world.getServer().waitFor(cond, ticks)} → {@link #waitForServer} 轮询；</li>
 *   <li>{@code SnowstormMaterialSmoke.read(Path)} → {@link #read}。</li>
 * </ul>
 */
final class SmokeAccess {
    /** 当前测试的客户端玩家 UUID；每个 suite 开始时 refresh() 一次。 */
    private static volatile UUID pid;

    private SmokeAccess() {}

    static void refresh(ClientGameTestContext ctx) {
        pid = ctx.computeOnClient(mc -> mc.player.getUUID());
    }

    /** 在 server 线程 lambda 内取当前测试玩家；必须在 computeOnServer/runOnServer 的 lambda 里使用。 */
    static ServerPlayer sp(MinecraftServer s) {
        var p = s.getPlayerList().getPlayer(pid);
        if (p == null) throw new IllegalStateException("Server player not present: " + pid);
        return p;
    }

    /** 轮询等待服务端条件成立；timeout 单位与 26.4 的 waitFor 一致按 tick 计（1 tick = 50ms）。 */
    static void waitForServer(TestSingleplayerContext world, Predicate<MinecraftServer> cond, int timeoutTicks) {
        long deadline = System.currentTimeMillis() + timeoutTicks * 50L;
        while (System.currentTimeMillis() < deadline) {
            Boolean ok = world.getServer().computeOnServer(cond::test);
            if (ok) return;
            try {
                Thread.sleep(50);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new AssertionError("waitForServer interrupted");
            }
        }
        throw new AssertionError("waitForServer timed out after " + timeoutTicks + " ticks");
    }

    /** 等价 26.4 TestInput#lookAt：直接设置玩家视角。 */
    static void lookAt(ClientGameTestContext ctx, float yaw, float pitch) {
        ctx.runOnClient(mc -> {
            var p = mc.player;
            if (p != null) {
                // 1.21.11 的 Entity#setRot 是 protected（26.x 才公开），直接用公开 setter 并同步旧值避免插值平滑
                p.setYRot(yaw);
                p.setXRot(pitch);
                p.yRotO = yaw;
                p.xRotO = pitch;
            }
        });
    }

    /** 等价 26.4 RackPreviewSmoke.equip：主手放入物品并同步容器。 */
    static void equip(TestSingleplayerContext world, net.minecraft.world.item.ItemStack stack) {
        world.getServer().runOnServer(s -> {
            var p = sp(s);
            p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, stack);
            p.inventoryMenu.broadcastChanges();
        });
    }

    /** 等价 26.4 SnowstormMaterialSmoke.read(Path)：读取截图为 BufferedImage。 */
    static BufferedImage read(Path path) {
        try {
            return ImageIO.read(path.toFile());
        } catch (Exception e) {
            throw new RuntimeException("Cannot read screenshot " + path, e);
        }
    }
}
