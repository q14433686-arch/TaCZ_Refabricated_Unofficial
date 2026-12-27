package me.xjqsh.lrtactical.client.renderer.item;

import com.google.common.base.Suppliers;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.tacz.guns.api.client.animation.statemachine.LuaAnimationStateMachine;
import com.tacz.guns.api.client.event.BeforeRenderHandEvent;
import com.tacz.guns.client.model.SlotModel;
import com.tacz.guns.client.model.bedrock.BedrockPart;
import com.tacz.guns.client.renderer.item.AnimateGeoItemRenderer;
import com.tacz.guns.client.resource.pojo.display.block.BlockTransformParser;
import me.xjqsh.lrtactical.api.animation.FlashShieldAnimationStateContext;
import me.xjqsh.lrtactical.client.renderer.JumpSwayUtil;
import me.xjqsh.lrtactical.client.renderer.model.CustomBedrockModel;
import me.xjqsh.lrtactical.client.resource.display.ShieldDisplayInstance;
import me.xjqsh.lrtactical.client.resource.display.DisplayTransform;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.MissingTextureAtlasSprite;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.cuboid.ItemTransforms;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

import javax.annotation.Nullable;
import java.util.Optional;
import java.util.function.Supplier;

import static net.minecraft.world.item.ItemDisplayContext.GUI;

/**
 * 闪光盾（上游 {@code FlashShieldItemRenderer}）的 Bedrock 模型 + Lua 动画渲染。
 *
 * <p>结构直接沿用 {@link ConsumableItemRenderer}（26.3 的 {@code SubmitNodeCollector} 管线、
 * 视角延滞、slot 贴图等），差异只有三处：display 来自 {@code display/shield}、上下文是
 * {@link FlashShieldAnimationStateContext}、收起时间是上游写死的 320 ms。
 *
 * <p>上游第三人称左手直接不画（盾只能主手持）；这里照做。</p>
 */
public class FlashShieldItemRenderer
        extends AnimateGeoItemRenderer<CustomBedrockModel, FlashShieldAnimationStateContext> {

    /**
     * 26.3/26.4 平台差异（两段式）：
     * 1) renderpearl 管线的 entity/item cutout 只做 discard 不做 alpha 混合，闪光盾的
     *    玻璃部件（半透明贴图）会整体不透明 —— 必须用 translucent 提交（1.21.11 的旧
     *    管线 cutout 自带混合，不受影响，无需覆写）；
     * 2) translucent 通道里必须选 {@code itemTranslucent} 而不是 {@code entityTranslucent}：
     *    后者是<b>世界实体</b>半透明通道，在 Iris 光影下手持物品经该通道提交会先于
     *    光影包的实体半透明排序写入深度，透过盾玻璃的世界半透明几何（史莱姆外膜等）
     *    被深度裁剪；{@code itemTranslucent} 是原版手持半透明物品（染色玻璃板等）的
     *    标准通道，光影下的合成顺序与原版一致。
     */
    @Override
    public RenderType getRenderType(ItemStack stack) {
        return RenderTypes.itemTranslucent(getTextureLocation(stack));
    }
    private static final SlotModel SLOT_MODEL = new SlotModel();

    /** 全局单例，由 {@code FlashShieldItem#getCustomRenderer} 取出。 */
    public static final Supplier<FlashShieldItemRenderer> INSTANCE =
            Suppliers.memoize(FlashShieldItemRenderer::new);

    @Override
    public FlashShieldAnimationStateContext initContext(ItemStack stack, Player player, float partialTick) {
        FlashShieldAnimationStateContext context = new FlashShieldAnimationStateContext();
        this.updateContext(context, stack, player, partialTick);
        return context;
    }

    @Override
    public void updateContext(FlashShieldAnimationStateContext context, ItemStack stack,
                              Player player, float partialTick) {
        context.setCurrentItem(stack);
        context.setUsing(player.isUsingItem());
        context.setUsingTick(player.getTicksUsingItem());
        context.setPartialTicks(partialTick);
    }

    @Override
    @Nullable
    public Identifier getTextureLocation(ItemStack stack) {
        return display().map(ShieldDisplayInstance::getTexture).orElse(null);
    }

    @Override
    @Nullable
    public LuaAnimationStateMachine<FlashShieldAnimationStateContext> getStateMachine(ItemStack stack) {
        return display().map(ShieldDisplayInstance::getStateMachine).orElse(null);
    }

    @Override
    @Nullable
    public CustomBedrockModel getModel(ItemStack stack) {
        return display().map(ShieldDisplayInstance::getModel).orElse(null);
    }

    private static Optional<ShieldDisplayInstance> display() {
        return Optional.ofNullable(me.xjqsh.lrtactical.client.resource.LrClientAssetsManager.INSTANCE
                .getShieldDisplay(me.xjqsh.lrtactical.item.FlashShieldItem.ID));
    }

    @Override
    public long getPutAwayTime(ItemStack stack) {
        return 320L;   // 上游写死，单位毫秒
    }

    @Override
    public void renderFirstPerson(LocalPlayer player, ItemStack stack, ItemDisplayContext ctx, PoseStack poseStack,
                                  SubmitNodeCollector collector, int light, float partialTick) {
        CustomBedrockModel model = getModel(stack);
        if (model == null) {
            return;
        }
        poseStack.pushPose();

        var stateMachine = getStateMachine(stack);
        if (stateMachine != null) {
            stateMachine.processContextIfExist(context -> updateContext(context, stack, player, partialTick));
            stateMachine.update();
        }

        // 逆转原版施加在手上的视角延滞，改为写入模型动画数据（与 MeleeItemRenderer 同款）
        float xRotOffset = Mth.lerp(partialTick, player.xBobO, player.xBob);
        float yRotOffset = Mth.lerp(partialTick, player.yBobO, player.yBob);
        float xRot = player.getViewXRot(partialTick) - xRotOffset;
        float yRot = player.getViewYRot(partialTick) - yRotOffset;
        poseStack.mulPose(Axis.XP.rotationDegrees(xRot * -0.1F));
        poseStack.mulPose(Axis.YP.rotationDegrees(yRot * -0.1F));
        BedrockPart rootNode = model.getRootNode();
        if (rootNode != null) {
            xRot = (float) Math.tanh(xRot / 25) * 25;
            yRot = (float) Math.tanh(yRot / 25) * 25;
            rootNode.offsetX += yRot * 0.1F / 16F / 3F;
            rootNode.offsetY += -xRot * 0.1F / 16F / 3F;
            rootNode.additionalQuaternion.mul(Axis.XP.rotationDegrees(xRot * 0.05F));
            rootNode.additionalQuaternion.mul(Axis.YP.rotationDegrees(yRot * 0.05F));
        }

        // 从渲染原点 (0, 24, 0) 移动到模型原点，并翻转上下颠倒的基岩版模型
        poseStack.translate(0, 1.5f, 0);
        poseStack.mulPose(Axis.ZP.rotationDegrees(180f));
        doExtraTransforms(poseStack, model, stack);

        model.submit(poseStack, ctx, collector, getRenderType(stack), light, OverlayTexture.NO_OVERLAY);
        model.cleanAnimationTransform();
        poseStack.popPose();
    }

    @Override
    public void applyItemInHandCameraAnimation(BeforeRenderHandEvent event, ItemStack stack, float multiplier) {
        super.applyItemInHandCameraAnimation(event, stack, multiplier);
        // 摄像机动画数据到这里已消费完毕，清掉以免累积
        CustomBedrockModel model = this.getModel(stack);
        if (model != null) {
            model.cleanCameraAnimationTransform();
        }
    }

    @Override
    public void doExtraTransforms(PoseStack poseStack, CustomBedrockModel model, ItemStack stack) {
        super.doExtraTransforms(poseStack, model, stack);
        // 26.2：Minecraft#getTimer() 已改名 getDeltaTracker()
        JumpSwayUtil.applyJumpingSway(model,
                Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(true));
    }

    @Override
    public void renderByItem(ItemStack stack, ItemDisplayContext ctx, PoseStack poseStack,
                             SubmitNodeCollector collector, int light, int overlay) {
        if (ctx.firstPerson() || ctx == ItemDisplayContext.THIRD_PERSON_LEFT_HAND) {
            return;
        }
        ShieldDisplayInstance display = display().orElse(null);
        if (display == null) {
            submitSlotTexture(poseStack, collector, light, overlay, MissingTextureAtlasSprite.getLocation());
            return;
        }

        // GUI 用平面 slot 贴图，而不是把 3D 模型塞进 16×16 的槽位
        if (ctx == GUI && display.getSlotTexture() != null) {
            submitSlotTexture(poseStack, collector, light, overlay, display.getSlotTexture());
            return;
        }

        CustomBedrockModel model = display.getModel();
        if (model == null) {
            submitSlotTexture(poseStack, collector, light, overlay, MissingTextureAtlasSprite.getLocation());
            return;
        }

        poseStack.pushPose();
        ItemTransforms transforms = display.getTransforms();
        if (transforms != null && transforms != ItemTransforms.NO_TRANSFORMS) {
            poseStack.translate(0.5F, 0.5F, 0.5F);
            transforms.getTransform(ctx).apply(BlockTransformParser.isLeftHand(ctx), poseStack.last());
        }

        // display_offset：位置理由见 MeleeItemRenderer#renderByItem 的同名注释
        DisplayTransform.applyOffset(poseStack, display.getDisplayOffset());

        poseStack.translate(0.5, 1.5f, 0.5);
        poseStack.mulPose(Axis.ZP.rotationDegrees(180f));

        RenderType renderType = RenderTypes.entityCutout(display.getTexture());
        model.submit(poseStack, ctx, collector, renderType, light, overlay);
        poseStack.popPose();
    }

    /** 见 {@link MeleeItemRenderer} 类注释：回调必须用参数 {@code pose} 而非外层 poseStack。 */
    private static void submitSlotTexture(PoseStack poseStack, SubmitNodeCollector collector,
                                          int light, int overlay, Identifier texture) {
        poseStack.pushPose();
        poseStack.translate(0.5, 1.5, 0.5);
        poseStack.mulPose(Axis.ZN.rotationDegrees(180));
        collector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucent(texture), (pose, buffer) -> {
            PoseStack snapshot = new PoseStack();
            snapshot.last().pose().set(pose.pose());
            snapshot.last().normal().set(pose.normal());
            SLOT_MODEL.renderToBuffer(snapshot, buffer, light, overlay, 1.0F, 1.0F, 1.0F, 1.0F);
        });
        poseStack.popPose();
    }
}
