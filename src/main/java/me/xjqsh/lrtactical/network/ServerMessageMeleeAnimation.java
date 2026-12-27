package me.xjqsh.lrtactical.network;

import me.xjqsh.lrtactical.EquipmentMod;
import me.xjqsh.lrtactical.api.melee.MeleeAction;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.networking.v1.PacketSender;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/**
 * 通知附近玩家「某人发起了一次近战攻击」，用来播放第三人称攻击动画（上游 {@code SMeleeAnimationSync}）。
 *
 * <p>只发给<b>正在追踪攻击者的其他玩家</b>：攻击者自己在按键时已经本地播放过了。
 * 这个包纯粹是表现，客户端收到后找不到实体、没装 PAL、或者内容包没写第三人称动画，都会直接忽略。
 *
 * @param entityId 攻击者的实体 id
 * @param combo    这次攻击之前已经打出的次数（第一击为 0），用于在动画列表里轮流选取
 */
public record ServerMessageMeleeAnimation(int entityId, MeleeAction action, int combo) implements CustomPacketPayload {
    public static final Identifier PACKET_ID = Identifier.fromNamespaceAndPath(EquipmentMod.MOD_ID, "s2c_melee_animation");
    public static final CustomPacketPayload.Type<ServerMessageMeleeAnimation> TYPE = new CustomPacketPayload.Type<>(PACKET_ID);
    public static final StreamCodec<FriendlyByteBuf, ServerMessageMeleeAnimation> CODEC =
            StreamCodec.ofMember(ServerMessageMeleeAnimation::write, ServerMessageMeleeAnimation::new);

    public ServerMessageMeleeAnimation(FriendlyByteBuf buf) {
        this(buf.readVarInt(), buf.readEnum(MeleeAction.class), buf.readVarInt());
    }

    public void write(FriendlyByteBuf buf) {
        buf.writeVarInt(entityId);
        buf.writeEnum(action);
        buf.writeVarInt(combo);
    }

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    @Environment(EnvType.CLIENT)
    public void handle(LocalPlayer player, PacketSender responseSender) {
        if (player == null || player.level() == null) {
            return;
        }
        if (player.level().getEntity(entityId) instanceof AbstractClientPlayer attacker && attacker != player) {
            me.xjqsh.lrtactical.client.animation.LrThirdPersonAnimation.onAttack(attacker, action, combo);
        }
    }
}
