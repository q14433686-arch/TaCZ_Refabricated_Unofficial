package com.tacz.guns.compat.iris;

import com.tacz.guns.GunMod;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import org.jetbrains.annotations.Nullable;

import java.lang.ref.WeakReference;
import java.lang.reflect.Method;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 安全网（<b>规避，不是修复</b>）：Iris 1.12 上 TACZ 自己的管线若被画进一个它的程序没有登记的 phase，
 * 跳过这次绘制并记一次日志，而不是让 {@code no attachment group for …} 掀翻整局游戏。
 *
 * <p>真正的修复是 {@code IrisCompat.PinnedPass}：每条钉在 HAND 系程序上的管线都按它实际所在的
 * pass 归类。这里只兜「将来又有哪条管线归错了」——那时的代价是那一类几何在光影下这一帧不显示，
 * 日志里会点名，便于补上正确的归类。</p>
 *
 * <p>范围刻意收窄：只拦 {@code IllegalArgumentException("no attachment group for …")}，且只在管线的
 * 源 location 命名空间是 {@code tacz} 时；其它 mod 与原版保持 Iris 的原样行为（照抛）。</p>
 *
 * <p>为什么不能让异常抛出去再由调用方降级：异常从 Iris 的世界 pass 里穿出时，pass 的调试组没出栈，
 * {@code close()} 本身再抛 "Render pass had debug groups left open"，pass 关不掉，
 * 下一条命令（下一帧 Iris 写帧 UBO）就是 "Close the existing render pass…" —— 必崩（RawOutput-4）。</p>
 */
public final class IrisPhaseGuard {
    private static final String NO_GROUP = "no attachment group for ";

    /** 当前「这条管线不能画」的那个 WorldRenderPass（弱引用：pass 关闭后自然失效）。 */
    @Nullable
    private static WeakReference<Object> skippingPass;

    private static final Set<String> REPORTED = ConcurrentHashMap.newKeySet();
    @Nullable
    private static Method sourceMethod;
    private static boolean sourceLookupFailed;

    private IrisPhaseGuard() {
    }

    /** setPipeline 成功：该 pass 恢复正常绘制。 */
    public static void pipelineAccepted(Object pass) {
        WeakReference<Object> ref = skippingPass;
        if (ref != null && ref.get() == pass) {
            skippingPass = null;
        }
    }

    /**
     * setPipeline 抛了异常。是 TACZ 管线的 phase 归属问题则吞掉、标记跳过并返回 true；否则返回 false（调用方照抛）。
     */
    public static boolean pipelineRejected(Object pass, Object backendPipeline, Object phase, RuntimeException failure) {
        String message = failure.getMessage();
        if (!(failure instanceof IllegalArgumentException) || message == null || !message.startsWith(NO_GROUP)) {
            return false;
        }
        RenderPipeline source = sourceOf(backendPipeline);
        if (source == null || !"tacz".equals(source.getLocation().getNamespace())) {
            return false;
        }
        skippingPass = new WeakReference<>(pass);
        String key = source.getLocation() + "@" + phase;
        if (REPORTED.add(key)) {
            GunMod.LOGGER.warn("[TACZ Iris] Skipping draws of {} in Iris phase {}: its Iris program ({}) has no "
                            + "attachment group in that phase. This is a safety net so the game does not crash; "
                            + "that geometry is not drawn under shaders. Please report this line.",
                    source.getLocation(), phase, message.substring(NO_GROUP.length()));
        }
        return true;
    }

    public static boolean shouldSkipDraw(Object pass) {
        WeakReference<Object> ref = skippingPass;
        return ref != null && ref.get() == pass;
    }

    @Nullable
    private static RenderPipeline sourceOf(Object backendPipeline) {
        if (backendPipeline == null || sourceLookupFailed) {
            return null;
        }
        try {
            Method method = sourceMethod;
            if (method == null || !method.getDeclaringClass().isInstance(backendPipeline)) {
                method = backendPipeline.getClass().getMethod("source");
                sourceMethod = method;
            }
            Object source = method.invoke(backendPipeline);
            return source instanceof RenderPipeline pipeline ? pipeline : null;
        } catch (NoSuchMethodException e) {
            return null;
        } catch (Throwable t) {
            sourceLookupFailed = true;
            GunMod.LOGGER.warn("[TACZ Iris] Phase guard cannot read the pipeline source; guard disabled.", t);
            return null;
        }
    }
}
