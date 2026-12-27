package me.xjqsh.lrtactical.compat.pal;

import com.zigythebird.playeranimcore.animation.layered.modifier.AdjustmentModifier;
import com.zigythebird.playeranimcore.math.Vec3f;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.Pose;

import java.util.Optional;
import java.util.function.Function;

/**
 * 上游 {@code AdjustmentYRotModifier} 的 PAL 版：动画播放时仍让头、身体跟随视角。
 *
 * <p>正负号照抄 TACZ 的 {@code PalRotationAdjustment}（PAL 的身体 X/Y 轴与 KosmX 相反，
 * 那边已经实测校正过）；与它唯一的区别是保留上游的设定：手臂俯仰限制在 ±15°，
 * 这样低头/抬头挥棒时手臂不会整条甩上去。
 */
final class LrPalRotationAdjustment implements Function<String, Optional<AdjustmentModifier.PartModifier>> {
    private static final float ARM_PITCH_LIMIT = 15.0F;

    private final Avatar avatar;

    LrPalRotationAdjustment(Avatar avatar) {
        this.avatar = avatar;
    }

    @Override
    public Optional<AdjustmentModifier.PartModifier> apply(String partName) {
        Minecraft minecraft = Minecraft.getInstance();
        // 26.1.2: 当前界面在 Minecraft#screen 字段（26.2 起才移到 gui.screen()）。
        if (avatar == minecraft.player && minecraft.screen != null) {
            return Optional.empty();
        }
        if (avatar.getVehicle() != null && "body".equals(partName)) {
            return Optional.empty();
        }

        float partialTick = minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        float bodyYaw = Mth.rotLerp(partialTick, avatar.yBodyRotO, avatar.yBodyRot);
        float headYaw = Mth.rotLerp(partialTick, avatar.yHeadRotO, avatar.yHeadRot);
        float pitchDegrees = Mth.wrapDegrees(Mth.lerp(partialTick, avatar.xRotO, avatar.getXRot()));
        float yaw = Mth.clamp(Mth.wrapDegrees(headYaw - bodyYaw), -85.0F, 85.0F) * Mth.DEG_TO_RAD;
        float pitch = pitchDegrees * Mth.DEG_TO_RAD;
        float armPitch = Mth.clamp(pitchDegrees, -ARM_PITCH_LIMIT, ARM_PITCH_LIMIT) * Mth.DEG_TO_RAD;

        return switch (partName) {
            case "body" -> {
                if (!avatar.isSwimming() && avatar.getPose() == Pose.SWIMMING) {
                    yield Optional.of(part(0, 0, -yaw));
                }
                yield Optional.of(part(0, yaw, 0));
            }
            case "head" -> Optional.of(part(pitch, 0, 0));
            case "left_arm", "right_arm" -> Optional.of(part(armPitch, 0, 0));
            default -> Optional.empty();
        };
    }

    private static AdjustmentModifier.PartModifier part(float x, float y, float z) {
        return new AdjustmentModifier.PartModifier(new Vec3f(x, y, z), Vec3f.ZERO);
    }
}
