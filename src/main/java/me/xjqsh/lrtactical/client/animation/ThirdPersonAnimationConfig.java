package me.xjqsh.lrtactical.client.animation;

import com.google.gson.annotations.SerializedName;
import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 近战 display 里的 {@code third_person_animation} 段（上游 {@code compat.player_animator.ThirdPersonAnimationConfig}）。
 *
 * <pre>
 * "third_person_animation": {
 *   "animation": "lrtactical:melee/baseball_bat",       // player_animator/ 下的动画文件
 *   "upper": { "idle": "hold_upper", "attack_left": ["melee_upper", "melee_upper2"], ... },
 *   "lower": { "idle": "hold_lower", "walk": "walk_lower", ... }
 * }
 * </pre>
 * 每个键可以写一个动画名或一个列表；列表按次数循环取用。本类不依赖 PAL，没装 PAL 时也能正常解析。
 */
public class ThirdPersonAnimationConfig {
    @SerializedName("animation")
    private String animationPath;

    @SerializedName("upper")
    private Map<String, Object> upper = new HashMap<>();

    @SerializedName("lower")
    private Map<String, Object> lower = new HashMap<>();

    @Nullable
    public Identifier getAnimationPath() {
        return animationPath == null ? null : Identifier.tryParse(animationPath);
    }

    /** @param upperLayer true = 上半身；{@code action} 为状态名（idle/walk/…）或 attack_left/attack_right */
    @Nullable
    public String getAnimation(boolean upperLayer, String action, int index) {
        Map<String, Object> actions = upperLayer ? upper : lower;
        Object value = actions == null ? null : actions.get(action);
        if (value instanceof String name) {
            return name;
        }
        if (value instanceof List<?> list && !list.isEmpty()) {
            Object item = list.get(Math.floorMod(index, list.size()));
            return item instanceof String name ? name : null;
        }
        return null;
    }
}
