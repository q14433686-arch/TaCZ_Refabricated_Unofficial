package me.xjqsh.lrtactical.client.camera;

import cn.sh1rocu.simplebedrockmodel.api.event.ViewportEvent;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * 爆炸屏幕震动（上游 {@code ClientEventsHandler#handleShakeClient} 与 {@code #computeCameraAngles}）。
 *
 * <p>公式逐字照搬上游（上游注释称来自 SuperbWarfare）。上游的倍率来自客户端配置
 * {@code explodeScreenShakeMultiplier}（默认 1.0）；本移植没有 LR 配置界面，固定为默认值 1.0。
 * 衰减 {@code lerp(0.05 * partialTick, time, 0)} 按渲染帧执行，所以和上游一样会随帧率略有不同。
 */
@Environment(EnvType.CLIENT)
public final class ScreenShake {
    private static final float MULTIPLIER = 1.0F;

    private static double shakeTime;
    private static double shakeRadius;
    private static double shakeAmplitude;
    private static Vec3 shakePos = Vec3.ZERO;
    private static double shakeType;

    private ScreenShake() {
    }

    public static void start(double time, double radius, double amplitude, Vec3 position) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || player.isSpectator() || MULTIPLIER <= 0 || radius <= 0) {
            return;
        }
        shakeTime = time;
        shakeRadius = radius;
        shakeAmplitude = amplitude * Mth.DEG_TO_RAD * MULTIPLIER;
        shakePos = position;
        shakeType = 2 * (Math.random() - 0.5);
    }

    /** 立即结束当前震动（客户端测试用它让后续截图回到静止镜头）。 */
    public static void stop() {
        shakeTime = 0;
    }

    public static boolean isActive() {
        return shakeTime > 0;
    }

    public static void onComputeCameraAngles(ViewportEvent.ComputeCameraAngles event) {
        if (shakeTime <= 0) {
            return;
        }
        shakeTime = Mth.lerp(0.05 * event.getPartialTick(), shakeTime, 0);
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || shakeTime <= 1.0E-3) {
            if (shakeTime <= 1.0E-3) {
                shakeTime = 0;
            }
            return;
        }
        float distanceFactor = (float) Math.clamp(1 - player.position().distanceTo(shakePos) / shakeRadius, 0, 1);
        boolean onVehicle = player.getVehicle() != null;
        double f = shakeTime * Math.sin(0.5 * Math.PI * shakeTime) * shakeAmplitude * distanceFactor
                * (onVehicle ? 0.1 : 1);

        float yaw = event.getYaw();
        float pitch = event.getPitch();
        float roll = event.getRoll();
        if (shakeType > 0) {
            event.setYaw((float) (yaw + f * shakeType));
            event.setPitch((float) (pitch - f * shakeType));
            event.setRoll((float) (roll - f));
        } else {
            event.setYaw((float) (yaw - f * shakeType));
            event.setPitch((float) (pitch + f * shakeType));
            event.setRoll((float) (roll + f));
        }
    }
}
