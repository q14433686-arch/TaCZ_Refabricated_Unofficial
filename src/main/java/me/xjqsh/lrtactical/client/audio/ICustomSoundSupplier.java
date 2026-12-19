package me.xjqsh.lrtactical.client.audio;

import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.Nullable;

import java.util.Map;

/**
 * 能按<b>名字</b>提供音效 id 的 display 数据。
 *
 * <p>内容包在 {@code display/*.json} 的 {@code sounds} 段里写
 * {@code {"crit": "minecraft:entity.player.attack.crit"}} 这样的映射，
 * 代码侧则用固定的键名（如 {@code "crit"}）取用，从而做到<b>音效可被内容包替换</b>。
 *
 * <p>26.2 变更：{@code ResourceLocation} → {@link Identifier}，其余不变。
 */
public interface ICustomSoundSupplier {
    /**
     * 上游 0.4.4：只发给攻击者本人的「命中反馈」音效键 = 普通键 + 本后缀；
     * 内容包没单独配置反馈音时回退到普通键（见 {@link #getSound}）。
     */
    String FEEDBACK_SUFFIX = "_feedback";

    Map<String, Identifier> getSounds();

    /**
     * @return 内容包未定义该音效名时返回 {@code null}（调用方应视为「不播」，而非崩溃）
     */
    @Nullable
    default Identifier getSound(String key) {
        Identifier sound = getSounds().get(key);
        if (sound == null && key.endsWith(FEEDBACK_SUFFIX)) {
            sound = getSounds().get(key.substring(0, key.length() - FEEDBACK_SUFFIX.length()));
        }
        return sound;
    }
}
