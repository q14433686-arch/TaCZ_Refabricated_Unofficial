package com.tacz.guns.compat;

import com.mojang.blaze3d.systems.RenderSystem;

import java.util.Locale;

/**
 * 26.3 起 Minecraft 支持 Vulkan 渲染后端（26.2 引入、26.3 为实验性选项、26.4 起成为默认）。
 * LWJGL 的 OpenGL 绑定在 Vulkan 后端下没有可用的 GL 上下文，任何 {@code gl*} 调用都会失败。
 *
 * <p>本模组的渲染主路径已经全部走 {@code RenderSystem.getDevice()} /
 * {@code RenderPipeline} / {@code SubmitNodeCollector} 这类跨后端抽象，因此不需要为 Vulkan
 * 另写一套渲染。只有两处只在 OpenGL 语义下成立的兼容代码需要闸门：
 * Iris 光影（Iris 本身是 OpenGL shader 方案）与它依赖的 polygon offset 回放。
 *
 * <p>后端判定使用官方 {@link com.mojang.renderpearl.api.device.DeviceInfo#backendName()}，
 * 不依赖类名或字符串猜测。
 */
public final class GlBackendGuard {
    private static Boolean openGl;

    private GlBackendGuard() {
    }

    /**
     * @return 当前渲染后端是否为 OpenGL。取不到设备信息时返回 {@code false}（按非 OpenGL 处理），
     *         且不缓存该结果，以便设备稍后就绪时能重新判定。
     */
    public static boolean isOpenGl() {
        Boolean cached = openGl;
        if (cached != null) {
            return cached;
        }
        String backend = backendName();
        if (backend == null) {
            return false;
        }
        boolean result = !backend.toLowerCase(Locale.ROOT).contains("vulkan");
        openGl = result;
        return result;
    }

    private static String backendName() {
        try {
            var device = RenderSystem.getDevice();
            if (device == null) {
                return null;
            }
            var info = device.getDeviceInfo();
            return info == null ? null : info.backendName();
        } catch (Throwable ignored) {
            return null;
        }
    }
}