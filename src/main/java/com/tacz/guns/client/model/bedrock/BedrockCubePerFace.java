package com.tacz.guns.client.model.bedrock;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.tacz.guns.client.resource.pojo.model.FaceItem;
import com.tacz.guns.client.resource.pojo.model.FaceUVsItem;
import net.minecraft.core.Direction;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;

public class BedrockCubePerFace implements BedrockCube {
    private static final BedrockVertex EMPTY = new BedrockVertex(0, 0, 0, 0.0F, 0.0F);
    private static final BedrockVertex[] EMPTY_VERTEX = new BedrockVertex[]{EMPTY, EMPTY, EMPTY, EMPTY};
    /** 渲染线程复用的临时法线：每个方块每帧原本要新建 6 个 Vector3f。 */
    private static final Vector3f TEMP_NORMAL = new Vector3f();
    public final float minX;
    public final float minY;
    public final float minZ;
    public final float maxX;
    public final float maxY;
    public final float maxZ;
    private final BedrockPolygon[] polygons;

    public BedrockCubePerFace(float x, float y, float z, float width, float height, float depth, float delta, float texWidth, float texHeight, FaceUVsItem faces) {
        this.minX = x;
        this.minY = y;
        this.minZ = z;
        this.maxX = x + width;
        this.maxY = y + height;
        this.maxZ = z + depth;
        this.polygons = new BedrockPolygon[6];

        float xEnd = x + width;
        float yEnd = y + height;
        float zEnd = z + depth;
        x = x - delta;
        y = y - delta;
        z = z - delta;
        xEnd = xEnd + delta;
        yEnd = yEnd + delta;
        zEnd = zEnd + delta;

        BedrockVertex vertex1 = new BedrockVertex(x, y, z, 0.0F, 0.0F);
        BedrockVertex vertex2 = new BedrockVertex(xEnd, y, z, 0.0F, 8.0F);
        BedrockVertex vertex3 = new BedrockVertex(xEnd, yEnd, z, 8.0F, 8.0F);
        BedrockVertex vertex4 = new BedrockVertex(x, yEnd, z, 8.0F, 0.0F);
        BedrockVertex vertex5 = new BedrockVertex(x, y, zEnd, 0.0F, 0.0F);
        BedrockVertex vertex6 = new BedrockVertex(xEnd, y, zEnd, 0.0F, 8.0F);
        BedrockVertex vertex7 = new BedrockVertex(xEnd, yEnd, zEnd, 8.0F, 8.0F);
        BedrockVertex vertex8 = new BedrockVertex(x, yEnd, zEnd, 8.0F, 0.0F);

        this.polygons[2] = getTexturedQuad(new BedrockVertex[]{vertex6, vertex5, vertex1, vertex2}, texWidth, texHeight, Direction.DOWN, faces);
        this.polygons[3] = getTexturedQuad(new BedrockVertex[]{vertex3, vertex4, vertex8, vertex7}, texWidth, texHeight, Direction.UP, faces);
        this.polygons[1] = getTexturedQuad(new BedrockVertex[]{vertex1, vertex5, vertex8, vertex4}, texWidth, texHeight, Direction.WEST, faces);
        this.polygons[4] = getTexturedQuad(new BedrockVertex[]{vertex2, vertex1, vertex4, vertex3}, texWidth, texHeight, Direction.NORTH, faces);
        this.polygons[0] = getTexturedQuad(new BedrockVertex[]{vertex6, vertex2, vertex3, vertex7}, texWidth, texHeight, Direction.EAST, faces);
        this.polygons[5] = getTexturedQuad(new BedrockVertex[]{vertex5, vertex6, vertex7, vertex8}, texWidth, texHeight, Direction.SOUTH, faces);
    }

    private BedrockPolygon getTexturedQuad(BedrockVertex[] positionsIn, float texWidth, float texHeight, Direction direction, FaceUVsItem faces) {
        FaceItem face = faces.getFace(direction);
        float u1 = face.getUv()[0];
        float v1 = face.getUv()[1];
        float u2 = u1 + face.getUvSize()[0];
        float v2 = v1 + face.getUvSize()[1];
        if (face == FaceItem.EMPTY) {
            return new BedrockPolygon(EMPTY_VERTEX, u1, v1, u2, v2, texWidth, texHeight, false, direction);
        }
        return new BedrockPolygon(positionsIn, u1, v1, u2, v2, texWidth, texHeight, false, direction);
    }


    /**
     * 只读访问六个面。与 {@code BedrockCubeBox#getPolygons} 同构。
     *
     * <p>目镜几何<b>几乎全部</b>走这个实现（默认枪包 161 个目镜立方体无一例外），
     * 因为它们都带 {@code face_uv}。瞄具掩码依赖本方法取顶点。</p>
     */
    @Override
    public BedrockPolygon[] getPolygons() {
        return this.polygons;
    }

    @Override
    public void compile(PoseStack.Pose pose, VertexConsumer consumer, int light, int overlay, float red, float green, float blue, float alpha) {
        Matrix4f matrix4f = pose.pose();
        Matrix3f matrix3f = pose.normal();

        for (BedrockPolygon polygon : this.polygons) {
            // Absent face_uv entries have four coincident placeholder vertices. Keep the
            // six-face getPolygons() layout for mask/compat readers; never submit that quad.
            // Real faces with a zero-sized UV still cover pixels and must not be culled.
            if (polygon.vertices == EMPTY_VERTEX) continue;
            // 复用临时向量，避免每帧每方块 6 次法线分配
            TEMP_NORMAL.set(polygon.normal).mul(matrix3f);
            float nx = TEMP_NORMAL.x();
            float ny = TEMP_NORMAL.y();
            float nz = TEMP_NORMAL.z();

            for (BedrockVertex vertex : polygon.vertices) {
                float x = vertex.pos.x() / 16.0F;
                float y = vertex.pos.y() / 16.0F;
                float z = vertex.pos.z() / 16.0F;
                // 手写 4x4 变换（等价于 new Vector4f(x,y,z,1).mul(matrix4f)），每顶点少一次 Vector4f 分配
                float tx = matrix4f.m00() * x + matrix4f.m10() * y + matrix4f.m20() * z + matrix4f.m30();
                float ty = matrix4f.m01() * x + matrix4f.m11() * y + matrix4f.m21() * z + matrix4f.m31();
                float tz = matrix4f.m02() * x + matrix4f.m12() * y + matrix4f.m22() * z + matrix4f.m32();
                // 法线已在上面经 matrix3f 变换过一次，必须写裸值：
                // setNormal(Pose,…) 会再乘一次 pose.transformNormal（26.2 字节码确认），
                // 曾导致枪械光照方向错误（见 BedrockCubeBox#compile 注释）。
                consumer.addVertex(tx, ty, tz)
                        .setColor(red, green, blue, alpha)
                        .setUv(vertex.u, vertex.v)
                        .setOverlay(overlay)
                        .setLight(light)
                        .setNormal(nx, ny, nz);
            }
        }
    }
}
