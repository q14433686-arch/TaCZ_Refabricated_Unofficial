package com.tacz.guns.client.renderer.crosshair;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3x2f;

/**
 * A translucent elliptical annulus (or a piece of one, {@code sweep} radians from {@code start}, clockwise on
 * screen) is a single GUI mesh, not overlapping dots or a stretched stock PNG.
 */
record RingBand(Matrix3x2f pose, float ix, float iy, float ox, float oy, float start, float sweep, int color,
                @Nullable ScreenRectangle scissorArea, ScreenRectangle bounds) implements GuiElementRenderState {
    private static final int N = 128;
    private static final float FULL = (float) (2 * Math.PI);
    private static final float[] COS = new float[N], SIN = new float[N];
    static {
        for (int i = 0; i < N; i++) {
            double a = i * (2 * Math.PI / N);
            COS[i] = (float) Math.cos(a); SIN[i] = (float) Math.sin(a);
        }
    }

    static void draw(GuiGraphicsExtractor gui, float ix, float iy, float ox, float oy, int color) {
        arc(gui, ix, iy, ox, oy, 0, FULL, color);
    }

    static void arc(GuiGraphicsExtractor gui, float ix, float iy, float ox, float oy, float start, float sweep, int color) {
        if (ox <= 0 || oy <= 0 || sweep <= 0 || (color >>> 24) == 0) return;
        var pose = new Matrix3x2f(gui.pose());
        int x = (int) Math.ceil(ox), y = (int) Math.ceil(oy);
        var bounds = new ScreenRectangle(-x, -y, 2*x, 2*y).transformMaxBounds(pose);
        var scissor = gui.scissorStack.peek();
        if (scissor != null) bounds = bounds.intersection(scissor);
        if (bounds != null) gui.guiRenderState.addGuiElement(new RingBand(pose, ix, iy, ox, oy, start, Math.min(sweep, FULL), color, scissor, bounds));
    }

    @Override public void buildVertices(VertexConsumer vertices) {
        float radius = Math.max(ox, oy);
        int step = radius > 40 ? 1 : radius > 12 ? 2 : 4;
        if (sweep < FULL - 1e-4f) {
            int pieces = Math.max(1, (int) Math.ceil(sweep / FULL * N / step));
            for (int i = 0; i < pieces; i++) {
                float a = start + sweep * i / pieces, b = start + sweep * (i + 1) / pieces;
                float ca = (float) Math.cos(a), sa = (float) Math.sin(a), cb = (float) Math.cos(b), sb = (float) Math.sin(b);
                vertices.addVertexWith2DPose(pose, ix * ca, iy * sa).setColor(color);
                vertices.addVertexWith2DPose(pose, ix * cb, iy * sb).setColor(color);
                vertices.addVertexWith2DPose(pose, ox * cb, oy * sb).setColor(color);
                vertices.addVertexWith2DPose(pose, ox * ca, oy * sa).setColor(color);
            }
            return;
        }
        for (int i = 0; i < N; i += step) {
            int j = (i + step) % N;
            vertices.addVertexWith2DPose(pose, ix * COS[i], iy * SIN[i]).setColor(color);
            vertices.addVertexWith2DPose(pose, ix * COS[j], iy * SIN[j]).setColor(color);
            vertices.addVertexWith2DPose(pose, ox * COS[j], oy * SIN[j]).setColor(color);
            vertices.addVertexWith2DPose(pose, ox * COS[i], oy * SIN[i]).setColor(color);
        }
    }

    @Override public RenderPipeline pipeline() { return RenderPipelines.GUI; }
    @Override public TextureSetup textureSetup() { return TextureSetup.noTexture(); }
}
