package me.xjqsh.lrtactical.network;

import me.xjqsh.lrtactical.EquipmentMod;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.networking.v1.PacketSender;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;

/**
 * 爆炸屏幕震动（上游 {@code SShakeScreenMessage}）。由 {@code GrenadeEntity#onDeath} 发给爆点附近
 * {@code radius} 范围内的玩家；参数含义与上游一致，计算在 {@code client/camera/ScreenShake}。
 *
 * @param time      震动持续量（内容包 {@code screen_shake_time}，默认 20）
 * @param radius    影响半径（上游传 爆炸半径 × 2），离爆点越远越弱
 * @param amplitude 振幅，单位为度（内容包 {@code screen_shake_amplitude}，默认 50）
 */
public record ServerMessageScreenShake(double time, double radius, double amplitude, Vec3 position)
        implements CustomPacketPayload {
    public static final Identifier PACKET_ID = Identifier.fromNamespaceAndPath(EquipmentMod.MOD_ID, "s2c_screen_shake");
    public static final CustomPacketPayload.Type<ServerMessageScreenShake> TYPE = new CustomPacketPayload.Type<>(PACKET_ID);
    public static final StreamCodec<FriendlyByteBuf, ServerMessageScreenShake> CODEC =
            StreamCodec.ofMember(ServerMessageScreenShake::write, ServerMessageScreenShake::new);

    public ServerMessageScreenShake(FriendlyByteBuf buf) {
        this(buf.readDouble(), buf.readDouble(), buf.readDouble(),
                new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble()));
    }

    public void write(FriendlyByteBuf buf) {
        buf.writeDouble(time);
        buf.writeDouble(radius);
        buf.writeDouble(amplitude);
        buf.writeDouble(position.x);
        buf.writeDouble(position.y);
        buf.writeDouble(position.z);
    }

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    @Environment(EnvType.CLIENT)
    public void handle(LocalPlayer player, PacketSender responseSender) {
        me.xjqsh.lrtactical.client.camera.ScreenShake.start(time, radius, amplitude, position);
    }
}
