package me.xjqsh.lrtactical.client.resource.display;

import com.google.common.base.Preconditions;
import com.google.common.collect.Maps;
import com.google.gson.JsonObject;
import com.google.gson.annotations.SerializedName;
import com.tacz.guns.api.client.animation.AnimationController;
import com.tacz.guns.api.client.animation.Animations;
import com.tacz.guns.api.client.animation.statemachine.LuaAnimationStateMachine;
import com.tacz.guns.api.client.animation.statemachine.LuaStateMachineFactory;
import com.tacz.guns.client.resource.ClientAssetsManager;
import com.tacz.guns.client.resource.pojo.display.block.BlockTransformParser;
import com.tacz.guns.client.resource.pojo.model.BedrockModelPOJO;
import com.tacz.guns.client.resource.pojo.model.BedrockVersion;
import me.xjqsh.lrtactical.api.animation.FlashShieldAnimationStateContext;
import me.xjqsh.lrtactical.client.audio.ICustomSoundSupplier;
import me.xjqsh.lrtactical.client.renderer.model.CustomBedrockModel;
import net.minecraft.client.resources.model.cuboid.ItemTransforms;
import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

import java.util.Map;
import java.util.Objects;

/**
 * 盾牌类物品（目前只有闪光盾）的<b>客户端展示数据</b>，结构与 {@link ConsumableDisplayInstance} 完全平行。
 *
 * <p>由 {@code assets/<ns>/display/shield/<name>.json} 反序列化而来，加载入口是
 * {@link me.xjqsh.lrtactical.client.resource.manager.ShieldDisplayManager}。上游的
 * {@code FlashShieldItemRenderer#onResourceManagerReload} 只读一个写死的文件；这里沿用本仓
 * display manager 的统一做法（排在 TACZ 模型/动画/脚本之后、单个文件失败不影响其它文件）。</p>
 */
public class ShieldDisplayInstance implements ICustomSoundSupplier {
    private Identifier id;
    private CustomBedrockModel model;
    private LuaAnimationStateMachine<FlashShieldAnimationStateContext> stateMachine;
    private Identifier texture;
    @Nullable
    private Identifier slotTexture;
    private ItemTransforms transforms = ItemTransforms.NO_TRANSFORMS;
    /** 官方 0.4.3 {@code display_offset}；未配置时为零向量。 */
    private Vector3f displayOffset = new Vector3f();
    private Map<String, Identifier> sounds;

    private ShieldDisplayInstance() {
    }

    public Identifier getId() {
        return id;
    }

    public CustomBedrockModel getModel() {
        return model;
    }

    public LuaAnimationStateMachine<FlashShieldAnimationStateContext> getStateMachine() {
        return stateMachine;
    }

    public Identifier getTexture() {
        return texture;
    }

    @Nullable
    public Identifier getSlotTexture() {
        return slotTexture;
    }

    public ItemTransforms getTransforms() {
        return transforms;
    }

    public Vector3f getDisplayOffset() {
        return displayOffset;
    }

    @Override
    public Map<String, Identifier> getSounds() {
        return sounds;
    }

    /**
     * 校验并解析。失败一律用 {@code Preconditions} 抛 {@code IllegalArgumentException}，
     * 由 {@code ShieldDisplayManager#apply} 逐个 catch —— 一个内容包写错一件物品，
     * 不该让整个资源重载失败。
     */
    @NotNull
    public static ShieldDisplayInstance create(ShieldDisplay pojo, Identifier id)
            throws IllegalArgumentException {
        ShieldDisplayInstance display = new ShieldDisplayInstance();
        display.id = id;

        Preconditions.checkArgument(pojo != null, "display object is empty");
        Preconditions.checkArgument(pojo.modelLocation != null, "display object missing model field");
        Preconditions.checkArgument(pojo.stateMachineLocation != null, "display object missing state_machine field");
        Preconditions.checkArgument(pojo.textureLocation != null, "display object missing texture field");
        Preconditions.checkArgument(pojo.animationLocation != null, "display object missing animation field");

        BedrockModelPOJO modelPOJO = ClientAssetsManager.INSTANCE.getBedrockModelPOJO(pojo.modelLocation);
        Preconditions.checkArgument(modelPOJO != null, "no corresponding model found for " + pojo.modelLocation);

        // 见 MeleeDisplayInstance 类注释：legacy 版本必须单独一支，
        // 否则 format_version 1.10.0 的模型会被按新格式解析而错位/不显示。
        if (BedrockVersion.isLegacyVersion(modelPOJO)) {
            display.model = new CustomBedrockModel(modelPOJO, BedrockVersion.LEGACY);
        } else {
            display.model = new CustomBedrockModel(modelPOJO, BedrockVersion.NEW);
        }

        var animation = ClientAssetsManager.INSTANCE.getBedrockAnimations(pojo.animationLocation);
        Preconditions.checkArgument(animation != null, "no corresponding animation found for " + pojo.animationLocation);
        AnimationController controller = Animations.createControllerFromBedrock(animation, display.model);

        var script = ClientAssetsManager.INSTANCE.getScript(pojo.stateMachineLocation);
        Preconditions.checkArgument(script != null,
                "no corresponding state machine found for " + pojo.stateMachineLocation);

        display.stateMachine = new LuaStateMachineFactory<FlashShieldAnimationStateContext>()
                .setController(controller)
                .setLuaScripts(script)
                .build();

        display.texture = DisplayPaths.toTexturePath(pojo.textureLocation);
        display.slotTexture = DisplayPaths.toTexturePath(pojo.slotTextureLocation);
        display.transforms = BlockTransformParser.parse(pojo.transforms);
        display.displayOffset = Objects.requireNonNullElseGet(pojo.displayOffset, Vector3f::new);
        display.sounds = Objects.requireNonNullElseGet(pojo.sounds, Maps::newHashMap);

        return display;
    }

    /**
     * display JSON 的原始结构。
     *
     * <p>{@code transforms} 用 {@link JsonObject} 而非 {@code ItemTransforms}，
     * 理由同 {@link MeleeDisplayInstance.MeleeDisplay}（TACZ 的
     * {@code BlockTransformParser} 才认这套字段名）。</p>
     */
    public record ShieldDisplay(
            @SerializedName("model")
            Identifier modelLocation,
            @SerializedName("animation")
            Identifier animationLocation,
            @SerializedName("state_machine")
            Identifier stateMachineLocation,
            @SerializedName("texture")
            Identifier textureLocation,
            @SerializedName("slot_texture")
            Identifier slotTextureLocation,
            @SerializedName("transforms")
            JsonObject transforms,
            @SerializedName("display_offset")
            Vector3f displayOffset,
            @SerializedName("sounds")
            Map<String, Identifier> sounds
    ) {
    }
}
