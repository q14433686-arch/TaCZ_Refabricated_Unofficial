package me.xjqsh.lrtactical.init;

import me.xjqsh.lrtactical.EquipmentMod;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;

/**
 * 上游 {@code ModSounds} 的移植：两个固定音效事件（其余音效都由 display 的 {@code sounds} 段按 id 引用）。
 *
 * <p>注册名与事件 id 与上游一致：{@code grenade_bounce} → {@code lrtactical:entity.grenade.bounce}，
 * {@code player_ring} → {@code lrtactical:player.ring}。音源与 {@code sounds.json} 条目由
 * {@code scripts/port_lrtactical_assets.py} 导入（见 {@code LRTACTICAL_ASSETS.tsv}）。
 *
 * <p>{@code init()} 必须显式调用（Fabric 无 DeferredRegister，见 {@link ModEffects}）。
 */
public final class ModSounds {
    public static final Holder<SoundEvent> GRENADE_BOUNCE = register("grenade_bounce", "entity.grenade.bounce");
    public static final Holder<SoundEvent> DEAFENED_RING = register("player_ring", "player.ring");

    private ModSounds() {
    }

    public static void init() {
        // 触发静态初始化，完成注册
    }

    private static Holder<SoundEvent> register(String name, String event) {
        Identifier id = Identifier.fromNamespaceAndPath(EquipmentMod.MOD_ID, name);
        SoundEvent sound = SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath(EquipmentMod.MOD_ID, event));
        return Registry.registerForHolder(BuiltInRegistries.SOUND_EVENT, id, sound);
    }
}
