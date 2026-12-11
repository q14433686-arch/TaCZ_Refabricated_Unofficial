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

    /** -1 = 未判定；后端在进程生命周期内不会变（切换需重启）。 */
    private static byte glBackend = -1;

    private static boolean hasCurrentGlContext() {
        if (glBackend < 0) {
            boolean vulkan = false;
            try {
                String name = com.mojang.blaze3d.systems.RenderSystem.getDevice().getDeviceInfo().backendName();
                vulkan = name != null && name.toLowerCase(java.util.Locale.ROOT).contains("vulkan");
            } catch (Throwable ignored) {
            }
            glBackend = (byte) (vulkan ? 0 : 1);
        }
        if (glBackend == 0) return false;
        // LWJGL 的 GL capabilities 是线程局部的，只有 OpenGL 后端在渲染线程上调过
        // GL.createCapabilities()；Vulkan 后端从不调用，此时 getCapabilities() 抛
        // IllegalStateException。（26.3 编译期类路径上没有 org.lwjgl.glfw，不能用 glfwGetCurrentContext。）
        try {
            return org.lwjgl.opengl.GL.getCapabilities() != null;
        } catch (Throwable t) {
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
