package com.tacz.guns.compat.iris;

import org.lwjgl.opengl.GL11;

/** Scoped OpenGL-only replay state. Shader-pack jitter makes equality against the
 * already-written entity depth unstable. Slope-scaled offset favours that same surface,
 * without disabling terrain occlusion or modifying the scene's depth attachment.
 * 26.3 uses reversed depth, so a positive offset moves toward the camera. */
public final class IrisThermalDepthBias implements AutoCloseable {
    private static boolean replay;
    private final boolean enabled;
    private final float factor, units;
    private IrisThermalDepthBias() {
        enabled = GL11.glIsEnabled(GL11.GL_POLYGON_OFFSET_FILL);
        factor = GL11.glGetFloat(GL11.GL_POLYGON_OFFSET_FACTOR);
        units = GL11.glGetFloat(GL11.GL_POLYGON_OFFSET_UNITS);
        replay = true;
    }
    /**
     * 【2026-12 · Vulkan 后端 JVM 崩溃】这里原先只看「是否在用光影包」就直接调 GL11。
     * 26.3 + Iris 1.12.x 可以跑在 Vulkan 后端上，此时渲染线程<b>没有当前 GL 上下文</b>，
     * LWJGL 会以 {@code FATAL ERROR in native method: No context is current} 直接中止 JVM
     * （没有 Java 异常、没有崩溃报告，try/catch 也接不住）。
     * 深度偏移重放只在 OpenGL 后端有意义（{@link #apply()} 只由 GlCommandEncoder 的 mixin 调用），
     * 所以没有 GL 上下文时直接不启用：热成像捕获照常进行，只是少了这层防 z-fighting 的偏移。
     */
    public static IrisThermalDepthBias begin() {
        return IrisCompat.isUsingRenderPack() && hasCurrentGlContext() ? new IrisThermalDepthBias() : null;
    }

    private static boolean hasCurrentGlContext() {
        try {
            if (org.lwjgl.glfw.GLFW.glfwGetCurrentContext() == 0L) return false;
            // 有 GLFW 窗口上下文但没建 GL capabilities 的情况（理论上的混合后端）同样不能调 GL。
            return org.lwjgl.opengl.GL.getCapabilities() != null;
        } catch (Throwable t) {
            // GL.getCapabilities() 在当前线程没有 capabilities 时抛 IllegalStateException。
            return false;
        }
    }

    /** After pipeline binding, which otherwise resets polygon offset on each draw. */
    public static void apply() {
        if (replay) {
            GL11.glEnable(GL11.GL_POLYGON_OFFSET_FILL);
            GL11.glPolygonOffset(2f, 2f);
        }
    }
    @Override public void close() {
        replay = false;
        GL11.glPolygonOffset(factor, units);
        if (enabled) GL11.glEnable(GL11.GL_POLYGON_OFFSET_FILL);
        else GL11.glDisable(GL11.GL_POLYGON_OFFSET_FILL);
    }
}
