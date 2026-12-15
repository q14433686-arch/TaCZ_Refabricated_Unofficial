package com.tacz.guns.client.model.bedrock;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectList;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.world.item.ItemDisplayContext;
import org.joml.Quaternionf;

import javax.annotation.Nullable;
import java.util.Random;

@Environment(EnvType.CLIENT)
public class BedrockPart {
    /** 渲染线程复用的临时四元数，避免每次骨骼旋转都分配。 */
    private static final Quaternionf TEMP_ROTATION = new Quaternionf();
    @Nullable
    public final String name;
    public final ObjectList<BedrockCube> cubes = new ObjectArrayList<>();
    public final ObjectList<BedrockPart> children = new ObjectArrayList<>();
    public float x;
    public float y;
    public float z;
    public float xRot;
    public float yRot;
    public float zRot;
    public float offsetX;
    public float offsetY;
    public float offsetZ;
    public boolean visible = true;
    public boolean illuminated = false;
    public boolean mirror;
    /**
     * 通常用于动画旋转。
     */
    public Quaternionf additionalQuaternion = new Quaternionf(0, 0, 0, 1);
    public float xScale = 1;
    public float yScale = 1;
    public float zScale = 1;
    protected BedrockPart parent;
    /**
     * 渲染快照使用的不可变 cube 视图。cubes 只在模型加载期填充，渲染期不再变化，
     * 因此这份视图可以跨帧复用；否则每帧每个部件都要 List.copyOf 一次。
     */
    private java.util.List<BedrockCube> cubeView;
    private float initRotX;
    private float initRotY;
    private float initRotZ;

    public BedrockPart(@Nullable String name) {
        this.name = name;
    }

    public void setPos(float x, float y, float z) {
        this.x = x;
        this.y = y;
        this.z = z;
    }

    public void render(PoseStack poseStack, ItemDisplayContext transformType, VertexConsumer consumer, int light, int overlay) {
        this.render(poseStack, transformType, consumer, light, overlay, 1.0F, 1.0F, 1.0F, 1.0F);
    }

    public void render(PoseStack poseStack, ItemDisplayContext transformType, VertexConsumer consumer, int light, int overlay, float red, float green, float blue, float alpha) {
        render(poseStack, transformType, consumer, consumer, light, overlay, red, green, blue, alpha);
    }

    public void render(PoseStack poseStack, ItemDisplayContext transformType, VertexConsumer consumer, VertexConsumer unshadedConsumer, int light, int overlay, float red, float green, float blue, float alpha) {
        int cubePackedLight = light;
        if (illuminated) {
            // 最大亮度；光影下 sky 列走环境真值（IlluminatedRealSky），
            // 否则夜里发光件会继承太阳/月亮亮度。与 poly_mesh 层同一开关。
            cubePackedLight = com.tacz.guns.util.IlluminatedLights.resolve(light);
            consumer = unshadedConsumer;
        }
        if (this.visible) {
            if (!this.cubes.isEmpty() || !this.children.isEmpty()) {
                poseStack.pushPose();
                this.translateAndRotateAndScale(poseStack);
                renderGeometry(poseStack, transformType, consumer, unshadedConsumer, cubePackedLight, overlay, red, green, blue, alpha);
                poseStack.popPose();
            }
        }
    }

    protected final void renderGeometry(PoseStack poseStack, ItemDisplayContext context, VertexConsumer consumer,
                                        VertexConsumer unshadedConsumer, int light, int overlay,
                                        float red, float green, float blue, float alpha) {
        compile(poseStack.last(), consumer, light, overlay, red, green, blue, alpha);
        for (BedrockPart child : children) {
            if (consumer == unshadedConsumer) { // retain virtual dispatch to legacy single-buffer overrides
                child.render(poseStack, context, consumer, light, overlay, red, green, blue, alpha);
            } else {
                child.render(poseStack, context, consumer, unshadedConsumer, light, overlay, red, green, blue, alpha);
            }
        }
    }

    public void translateAndRotateAndScale(PoseStack poseStack) {
        poseStack.translate(this.offsetX, this.offsetY, this.offsetZ);
        poseStack.translate((this.x / 16.0F), (this.y / 16.0F), (this.z / 16.0F));
        // 复用临时四元数：Axis.*.rotation() 每次都会 new 一个 Quaternionf，
        // 而每个骨骼每帧最多三次，整枪几十个骨骼、还要算上配件与第三人称。
        if (this.zRot != 0.0F) {
            poseStack.rotate(TEMP_ROTATION.rotationZ(this.zRot));
        }
        if (this.yRot != 0.0F) {
            poseStack.rotate(TEMP_ROTATION.rotationY(this.yRot));
        }
        if (this.xRot != 0.0F) {
            poseStack.rotate(TEMP_ROTATION.rotationX(this.xRot));
        }
        poseStack.rotate(additionalQuaternion);
        poseStack.scale(xScale, yScale, zScale);
    }

    public void compile(PoseStack.Pose pose, VertexConsumer consumer, int light, int overlay, float red, float green, float blue, float alpha) {
        for (BedrockCube bedrockCube : this.cubes) {
            bedrockCube.compile(pose, consumer, light, overlay, red, green, blue, alpha);
        }
    }

    public BedrockCube getRandomCube(Random random) {
        return this.cubes.get(random.nextInt(this.cubes.size()));
    }

    public boolean isEmpty() {
        return this.cubes.isEmpty();
    }

    public void setInitRotationAngle(float x, float y, float z) {
        this.initRotX = x;
        this.initRotY = y;
        this.initRotZ = z;
    }

    public float getInitRotX() {
        return initRotX;
    }

    public float getInitRotY() {
        return initRotY;
    }

    public float getInitRotZ() {
        return initRotZ;
    }

    public void addChild(BedrockPart model) {
        this.children.add(model);
    }

    public BedrockPart getParent() {
        return parent;
    }

    /** Immutable view of {@link #cubes} for render snapshots; built once after model load. */
    public java.util.List<BedrockCube> cubeView() {
        java.util.List<BedrockCube> view = cubeView;
        if (view == null) {
            cubeView = view = java.util.List.copyOf(cubes);
        }
        return view;
    }
}
