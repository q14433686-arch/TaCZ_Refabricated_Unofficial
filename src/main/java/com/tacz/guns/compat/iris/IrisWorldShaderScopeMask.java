package com.tacz.guns.compat.iris;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuSampler;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import com.mojang.renderpearl.util.TextureViewAndSampler;
import com.tacz.guns.GunMod;
import com.tacz.guns.client.render.scope.ScopeMaskRenderer;
import com.tacz.guns.client.render.scope.ScopeMaskTarget;
import com.tacz.guns.config.client.RenderConfig;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector4f;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

/**
 * 光影下的镜内裁剪 · Iris 1.12.x（26.3-new 分支，Vulkan / OpenGL 通用渲染器）。
 *
 * <h2>为什么需要第二套桥</h2>
 * 旧桥（{@code IrisShaderCreatorMixin} + {@code IrisGlCommandEncoderMixin} +
 * {@code IrisExtendedShaderMixin}）建立在 Iris ≤ 1.11 的 OpenGL 实现上：
 * 在 {@code ShaderCreator.link} 里改 fragment 源码，再在 {@code GlCommandEncoder.setupDraw}
 * 里用 {@code glUniform1i} 写 {@code tacz_ScopeMaskMode}、手动绑掩码纹理。
 * Iris 1.12 把整个世界着色器路径重写了：没有 {@code link}、没有 {@code iris$setupState}，
 * Vulkan 后端更没有 {@code GlCommandEncoder}。三个钩子全部「静默不装」，
 * HAND 程序里没有裁剪分支 → 镜身在孔径内照常画 → 镜内是一块深色镜身（玩家截图 2026-12-12）。
 *
 * <h2>新桥的三个点（全部经反射 / 字符串 mixin，不对 Iris 编译期依赖）</h2>
 * <ol>
 *   <li><b>源码</b>：{@code ExtendedShader.<init>} 调 {@code WorldShaderTransformer.patchMatrices}
 *       之前，给 HAND 程序（及 {@code entities_eyes_trans}）的 fragment 注入两个采样器与 discard 分支。</li>
 *   <li><b>采样器</b>：Iris 1.12 对未登记的 {@code sampler2D} 会回退绑到 albedo；所以在
 *       {@code ProgramSamplers.finish()} 之前把 {@link #BODY_SAMPLER} / {@link #RETICLE_SAMPLER}
 *       登记成<b>逐 draw 解析</b>的采样器（与 Iris 自己的 world/texture/0 同一机制）。</li>
 *   <li><b>按 draw 判定</b>：{@code ExtendedShader.apply(...)} 每次 draw 前被调用，其 {@code resources}
 *       只包含<b>这条管线声明过</b>的采样器（{@code WorldRenderPass.beforeDraw} 按声明过滤）。
 *       镜身/枪口裁剪管线声明 {@code ScopeMaskSampler}（mode 1 = 孔径内 discard），
 *       准星/镜内文字声明 {@code ScopeMaskMode2Sampler}（mode 2 = 孔径外 discard）——
 *       与旧桥 {@code IrisScopeMaskState.resolveModeFromDeclaredUniforms} 同一约定。</li>
 * </ol>
 *
 * <p>不再用 int uniform 传 mode（Iris 1.12 会把未登记的 loose uniform 改写成常量 0），
 * 改成「两个采样器，绑什么纹理就是什么模式」：</p>
 * <ul>
 *   <li>mode 1：{@link #BODY_SAMPLER} = 掩码，{@link #RETICLE_SAMPLER} = 1×1 白；</li>
 *   <li>mode 2：{@link #BODY_SAMPLER} = 1×1 黑，{@link #RETICLE_SAMPLER} = 掩码；</li>
 *   <li>其它 draw（枪身、手臂……）：黑 + 白 → 两条规则都不触发，像素与未注入时一致。</li>
 * </ul>
 */
public final class IrisWorldShaderScopeMask {
    public static final String BODY_SAMPLER = "tacz_ScopeBodyMask";
    public static final String RETICLE_SAMPLER = "tacz_ScopeReticleMask";
    private static final String MASK_SAMPLER = "ScopeMaskSampler";
    private static final String MODE2_SAMPLER = "ScopeMaskMode2Sampler";
    private static final String MARKER = "tacz_ScopeBodyMask";

    /** 当前正在 apply 的 draw 的资源表（仅渲染线程、仅 apply 期间有效）。 */
    @Nullable
    private static Map<?, ?> currentResources;

    @Nullable
    private static RenderTarget black;
    @Nullable
    private static RenderTarget white;
    private static boolean constantsFailed;

    private static final Set<String> LOGGED_PROGRAMS = ConcurrentHashMap.newKeySet();
    private static int injectedPrograms;
    private static boolean loggedRegistration;
    private static boolean loggedRegistrationFailure;
    private static boolean loggedActive;
    private static boolean loggedConstantFallback;

    private IrisWorldShaderScopeMask() {
    }

    // ------------------------------------------------------------------
    // 1. 源码注入
    // ------------------------------------------------------------------

    /**
     * @param sources {@code EnumMap<PatchShaderType, String>}（Iris 的局部变量，可直接改）
     */
    @SuppressWarnings({"unchecked", "rawtypes"})
    public static Map patchSources(Map sources, @Nullable String programName) {
        try {
            if (sources == null || programName == null) {
                return sources;
            }
            RenderConfig.IrisScopeMaskInjection policy = IrisScopeMaskState.injectionPolicy();
            if (policy == RenderConfig.IrisScopeMaskInjection.OFF) {
                return sources;
            }
            String lower = programName.toLowerCase(Locale.ROOT);
            boolean hand = lower.contains("hand");
            boolean muzzle = lower.equals("entities_eyes_trans");
            if (!hand && !muzzle && policy != RenderConfig.IrisScopeMaskInjection.ALL) {
                return sources;
            }
            Object fragmentKey = null;
            for (Object key : sources.keySet()) {
                if (key instanceof Enum<?> e && "FRAGMENT".equals(e.name())) {
                    fragmentKey = key;
                    break;
                }
            }
            if (fragmentKey == null) {
                return sources;
            }
            Object value = sources.get(fragmentKey);
            if (!(value instanceof String source) || source.contains(MARKER)) {
                return sources;
            }
            String patched = inject(source);
            if (patched == null) {
                if (LOGGED_PROGRAMS.add(programName + "#nomain")) {
                    GunMod.LOGGER.warn("[TACZ Scope] Iris 1.12: no verifiable 'void main() {' in program {}; "
                            + "scope clipping will not apply to it.", programName);
                }
                return sources;
            }
            sources.put(fragmentKey, patched);
            if (LOGGED_PROGRAMS.add(programName)) {
                injectedPrograms++;
                GunMod.LOGGER.info("[TACZ Scope] Iris 1.12 world-shader scope mask injected into program {} ({} so far).",
                        programName, injectedPrograms);
            }
        } catch (Throwable t) {
            if (LOGGED_PROGRAMS.add("#error")) {
                GunMod.LOGGER.warn("[TACZ Scope] Iris 1.12 scope-mask source injection failed; leaving shaders untouched.", t);
            }
        }
        return sources;
    }

    @Nullable
    private static String inject(String source) {
        int[] site = findMain(source);
        if (site == null) {
            return null;
        }
        String declarations = "\n// TACZ Iris 1.12 scope mask bridge (body: discard inside lens; reticle: discard outside)\n"
                + "uniform sampler2D " + BODY_SAMPLER + ";\n"
                + "uniform sampler2D " + RETICLE_SAMPLER + ";\n\n";
        String branch = "\n    {\n"
                + clipBlock(BODY_SAMPLER, "tacz_b", "tacz_bInside")
                + "        if (tacz_bInside) discard;\n"
                + clipBlock(RETICLE_SAMPLER, "tacz_r", "tacz_rInside")
                + "        if (!tacz_rInside) discard;\n"
                + "    }\n";
        return source.substring(0, site[0]) + declarations
                + source.substring(site[0], site[1] + 1) + branch
                + source.substring(site[1] + 1);
    }

    /**
     * 与旧桥逐行同义的「孔径内」判定（含抬镜过程中 G 通道驱动的边缘收缩），
     * 只是采样器换成参数。1×1 常量纹理时 textureSize = 1，UV 越界由 clamp 取到唯一纹素。
     */
    private static String clipBlock(String sampler, String p, String inside) {
        return "        vec2 " + p + "Uv = gl_FragCoord.xy / max(vec2(textureSize(" + sampler + ", 0)), vec2(1.0));\n"
                + "        vec2 " + p + "S = texture(" + sampler + ", " + p + "Uv).rg;\n"
                + "        bool " + inside + " = " + p + "S.r > 0.5;\n"
                + "        if (" + inside + " && " + p + "S.g < 0.999) {\n"
                + "            float " + p + "Hit = 0.0;\n"
                + "            float " + p + "Tot = 0.0;\n"
                + "            vec2 " + p + "Size = vec2(textureSize(" + sampler + ", 0));\n"
                + "            for (int " + p + "R = 1; " + p + "R <= 3; " + p + "R++) {\n"
                + "                float " + p + "Rad = 0.055 * float(" + p + "R) / 3.0;\n"
                + "                for (int " + p + "I = 0; " + p + "I < 8; " + p + "I++) {\n"
                + "                    float " + p + "A = 6.2831853 * float(" + p + "I) / 8.0;\n"
                + "                    vec2 " + p + "Off = vec2(cos(" + p + "A), sin(" + p + "A)) * " + p + "Rad;\n"
                + "                    " + p + "Off.x *= " + p + "Size.y / max(" + p + "Size.x, 1.0);\n"
                + "                    " + p + "Tot += 1.0;\n"
                + "                    " + p + "Hit += texture(" + sampler + ", " + p + "Uv + " + p + "Off).r > 0.5 ? 1.0 : 0.0;\n"
                + "                }\n"
                + "            }\n"
                + "            float " + p + "D = " + p + "Tot > 0.0 ? " + p + "Hit / " + p + "Tot : 1.0;\n"
                + "            if (" + p + "D < 1.0 - " + p + "S.g) " + inside + " = false;\n"
                + "        }\n";
    }

    /** 找真正的 {@code void main() {}}：跳过注释与字符串，返回 {mainStart, bodyBrace}。 */
    @Nullable
    private static int[] findMain(String s) {
        int n = s.length();
        int i = 0;
        while (i < n) {
            char c = s.charAt(i);
            if (c == '/' && i + 1 < n && s.charAt(i + 1) == '/') {
                while (i < n && s.charAt(i) != '\n') i++;
                continue;
            }
            if (c == '/' && i + 1 < n && s.charAt(i + 1) == '*') {
                int end = s.indexOf("*/", i + 2);
                i = end < 0 ? n : end + 2;
                continue;
            }
            if (c == '"') {
                i++;
                while (i < n && s.charAt(i) != '"') i += s.charAt(i) == '\\' ? 2 : 1;
                i++;
                continue;
            }
            if (s.startsWith("void", i) && (i == 0 || !word(s.charAt(i - 1)))) {
                int j = skipWs(s, i + 4);
                if (j > i + 4 && s.startsWith("main", j) && (j + 4 >= n || !word(s.charAt(j + 4)))) {
                    int k = skipWs(s, j + 4);
                    if (k < n && s.charAt(k) == '(') {
                        k = skipWs(s, k + 1);
                        if (s.startsWith("void", k) && (k + 4 >= n || !word(s.charAt(k + 4)))) k = skipWs(s, k + 4);
                        if (k < n && s.charAt(k) == ')') {
                            k = skipWs(s, k + 1);
                            if (k < n && s.charAt(k) == '{') {
                                return new int[]{i, k};
                            }
                        }
                    }
                }
            }
            i++;
        }
        return null;
    }

    private static int skipWs(String s, int i) {
        while (i < s.length() && Character.isWhitespace(s.charAt(i))) i++;
        return i;
    }

    private static boolean word(char c) {
        return c == '_' || Character.isLetterOrDigit(c);
    }

    // ------------------------------------------------------------------
    // 2. 采样器登记（ProgramSamplers.finish() HEAD）
    // ------------------------------------------------------------------

    @Nullable
    private static Constructor<?> bindingCtor;
    @Nullable
    private static Object glNearest;
    private static boolean reflectionResolved;

    public static void registerSamplers(Object programSamplers) {
        try {
            Class<?> cls = programSamplers.getClass();
            Method hasSampler = cls.getMethod("hasSampler", String.class);
            boolean body = (Boolean) hasSampler.invoke(programSamplers, BODY_SAMPLER);
            boolean reticle = (Boolean) hasSampler.invoke(programSamplers, RETICLE_SAMPLER);
            if (!body && !reticle) {
                return;
            }
            resolveReflection();
            if (bindingCtor == null || glNearest == null) {
                throw new IllegalStateException("Iris TextureBinding / GlSampler.NEAREST not found");
            }
            ensureConstants();
            Method add = null;
            for (Method m : cls.getMethods()) {
                if (m.getName().equals("addDrawTextureSampler") && m.getParameterCount() == 3) {
                    add = m;
                    break;
                }
            }
            if (add == null) {
                throw new IllegalStateException("ProgramSamplers#addDrawTextureSampler not found");
            }
            Supplier<Object> nearest = () -> glNearest;
            Supplier<GpuSampler> nativeSampler = IrisWorldShaderScopeMask::nativeSampler;
            if (body) {
                Object binding = bindingCtor.newInstance("tacz/scope_mask/body",
                        (Supplier<GpuTextureView>) () -> view(true), nearest, nativeSampler);
                add.invoke(programSamplers, binding, false, new String[]{BODY_SAMPLER});
            }
            if (reticle) {
                Object binding = bindingCtor.newInstance("tacz/scope_mask/reticle",
                        (Supplier<GpuTextureView>) () -> view(false), nearest, nativeSampler);
                add.invoke(programSamplers, binding, false, new String[]{RETICLE_SAMPLER});
            }
            if (!loggedRegistration) {
                loggedRegistration = true;
                GunMod.LOGGER.info("[TACZ Scope] Iris 1.12 scope-mask samplers registered as per-draw bindings.");
            }
        } catch (Throwable t) {
            // 不能抛：这里在 Iris 建管线的路径上，抛出去会让整个光影包加载失败。
            // 登记失败时 Iris 会把这两个采样器回退到 albedo —— 结果是镜身可能被错误裁剪，
            // 所以同时让 view() 永远不返回掩码（见 registrationBroken）。
            registrationBroken = true;
            if (!loggedRegistrationFailure) {
                loggedRegistrationFailure = true;
                GunMod.LOGGER.warn("[TACZ Scope] Iris 1.12 scope-mask sampler registration failed; "
                        + "scope clipping under shaders will not work. Please report this line.", t);
            }
        }
    }

    private static boolean registrationBroken;

    private static void resolveReflection() {
        if (reflectionResolved) return;
        reflectionResolved = true;
        try {
            Class<?> binding = Class.forName("net.irisshaders.iris.gl.sampler.SamplerHolder$TextureBinding");
            bindingCtor = binding.getConstructor(Object.class, Supplier.class, Supplier.class, Supplier.class);
            Class<?> glSampler = Class.forName("net.irisshaders.iris.gl.sampler.GlSampler");
            glNearest = glSampler.getField("NEAREST").get(null);
        } catch (Throwable t) {
            bindingCtor = null;
            glNearest = null;
        }
    }

    // ------------------------------------------------------------------
    // 3. 逐 draw 解析
    // ------------------------------------------------------------------

    public static void beginDraw(@Nullable Map<?, ?> resources) {
        currentResources = resources;
    }

    public static void endDraw() {
        currentResources = null;
    }

    /** @return 1 = 镜身（孔径内 discard），2 = 准星/文字（孔径外 discard），0 = 不裁 */
    private static int currentMode() {
        Map<?, ?> resources = currentResources;
        if (resources == null || registrationBroken) {
            return 0;
        }
        if (!ScopeMaskRenderer.hasMaskThisFrame() && !ScopeMaskRenderer.hadMaskLastFrame()) {
            return 0;
        }
        if (resources.containsKey(MODE2_SAMPLER)) {
            return 2;
        }
        if (resources.containsKey(MASK_SAMPLER)) {
            return 1;
        }
        return 0;
    }

    /**
     * 每次 draw 由 Iris 解析（{@code TextureBinding.resolve}）。Iris 会对返回值做
     * {@code isClosed()} 校验并<b>直接抛异常崩游戏</b>，所以这里绝不能返回已关闭的 view。
     *
     * <p>2026-12-12 崩溃（RawOutput-3）：切全屏后 {@link ScopeMaskTarget#getOrCreate()} 按新尺寸
     * 重建掩码 target、销毁旧纹理；而本帧这次 draw 的资源表里 {@code ScopeMaskSampler} 仍是
     * 重建前同步进 {@code ScopeMaskTextureHandle} 的旧 view —— 旧实现优先返回它，
     * Iris 校验到 closed 即 {@code missing or closed sampler texture: tacz/scope_mask/body}。
     * 现在优先取 {@link ScopeMaskTarget#current()}（总是活着的那张），并对每个候选做存活校验。</p>
     */
    private static GpuTextureView view(boolean bodySampler) {
        int mode = currentMode();
        if (mode == (bodySampler ? 1 : 2)) {
            GpuTextureView mask = maskView(bodySampler ? MASK_SAMPLER : MODE2_SAMPLER);
            if (mask != null) {
                if (!loggedActive) {
                    loggedActive = true;
                    GunMod.LOGGER.info("[TACZ Scope] Iris 1.12 scope-mask bridge active (first clipped draw, mode={}).", mode);
                }
                return mask;
            }
            // 掩码这一帧不可用（正在重建）：本次 draw 不裁剪，落到下面的「关闭」常量。
        }
        GpuTextureView constant = constantView(bodySampler);
        if (constant != null) {
            return constant;
        }
        // 常量纹理不可用（几乎不可能：只在 pass 内首次被问到且建不出来时）。
        // 退而求其次给一张活着的纹理，避免 Iris 抛异常崩游戏；代价是这一帧裁剪可能不对。
        if (!loggedConstantFallback) {
            loggedConstantFallback = true;
            GunMod.LOGGER.warn("[TACZ Scope] Iris 1.12 scope-mask constant textures are missing; clipping may be wrong this frame.");
        }
        // 顺序有讲究：掩码 = 只在孔径内/外错裁；另一张常量 = 整条 draw 全部 discard。前者代价小。
        GpuTextureView mask = maskView(MASK_SAMPLER);
        if (mask != null) {
            return mask;
        }
        GpuTextureView other = constantView(!bodySampler);
        if (other != null) {
            return other;
        }
        // 最后一道：Iris 对 null 同样抛异常崩游戏，给一张原版必定存在的纹理（覆盖层纹理）。
        try {
            GpuTextureView overlay = net.minecraft.client.Minecraft.getInstance().gameRenderer.overlayTexture().getTextureView();
            if (usable(overlay)) {
                return overlay;
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    @Nullable
    private static GpuTextureView constantView(boolean bodySampler) {
        RenderTarget constant = bodySampler ? black : white;
        if (constant == null || !usable(constant.getColorTextureView())) {
            if (constant != null) {
                // 被外部关掉了（理论上不会）：丢弃，下一帧帧首重建。
                if (bodySampler) black = null; else white = null;
            }
            return null;
        }
        return constant != null && usable(constant.getColorTextureView()) ? constant.getColorTextureView() : null;
    }

    @Nullable
    private static GpuTextureView maskView(String key) {
        // 先取掩码 target 的当前 view：它是唯一的所有者，重建后立刻指向新纹理。
        RenderTarget target = ScopeMaskTarget.current();
        if (target != null && usable(target.getColorTextureView())) {
            return target.getColorTextureView();
        }
        Map<?, ?> resources = currentResources;
        if (resources != null && resources.get(key) instanceof TextureViewAndSampler bound && usable(bound.view())) {
            return bound.view();
        }
        return null;
    }

    private static boolean usable(@Nullable GpuTextureView view) {
        try {
            return view != null && !view.isClosed() && !view.texture().isClosed()
                    && (view.texture().usage() & com.mojang.renderpearl.api.textures.GpuTexture.USAGE_TEXTURE_BINDING) != 0;
        } catch (Throwable t) {
            return false;
        }
    }

    private static GpuSampler nativeSampler() {
        return RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST);
    }

    // ------------------------------------------------------------------
    // 常量纹理
    // ------------------------------------------------------------------

    /** 帧首（GameRenderer#extract HEAD，此时没有打开的 render pass）调用。 */
    public static void beginFrame() {
        if (black == null || white == null) {
            ensureConstants();
        }
    }

    /**
     * 只在帧首（{@link #beginFrame()}，不在任何 render pass 内）与加载期调用。
     * 绝不在 draw 路径里调用：pass 内清屏会抛异常，那样每次 draw 都会新建一张纹理再丢掉。
     */
    private static void ensureConstants() {
        if (constantsFailed || (black != null && white != null)) {
            return;
        }
        if (black == null) {
            black = createConstant("tacz_scope_mask_black", 0f);
        }
        if (white == null) {
            white = createConstant("tacz_scope_mask_white", 1f);
        }
    }

    @Nullable
    private static RenderTarget createConstant(String label, float value) {
        RenderTarget t = null;
        try {
            t = new TextureTarget(label, 1, 1, GpuFormat.RGBA8_UNORM, null);
            RenderSystem.getDevice().createCommandEncoder()
                    .clearColorTexture(t.getColorTexture(), new Vector4f(value, value, value, value));
            return t;
        } catch (Throwable failure) {
            if (t != null) {
                try {
                    t.destroyBuffers();
                } catch (Throwable ignored) {
                }
            }
            if (!(failure instanceof IllegalStateException)) {
                // 不是「正处在 pass 里」这种下一帧就能好的情况：别每帧重试。
                constantsFailed = true;
                GunMod.LOGGER.warn("[TACZ Scope] Could not create Iris 1.12 scope-mask constant textures.", failure);
            }
            return null;
        }
    }
}
