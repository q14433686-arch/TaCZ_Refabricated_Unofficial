package com.tacz.guns.client.render.scope;

import net.minecraft.client.renderer.RenderPassLayouts;
import com.tacz.guns.client.resource.pojo.display.attachment.ScopeLensConfig;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.renderpearl.api.commands.CommandEncoder;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.tacz.guns.GunMod;
import com.tacz.guns.api.DefaultAssets;
import com.tacz.guns.api.client.gameplay.IClientPlayerGunOperator;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.api.item.attachment.AttachmentType;
import com.tacz.guns.client.model.bedrock.BedrockCube;
import com.tacz.guns.client.model.bedrock.BedrockCubeBox;
import com.tacz.guns.compat.iris.IrisCompat;
import com.tacz.guns.config.client.RenderConfig;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.pipeline.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector4f;

import java.util.Optional;

/**
 * 【Step 2 正式版】把当帧所有目镜几何画进离屏掩码。
 *
 * <h2>这一步要证明什么</h2>
 * 预览块里应出现一个<b>随枪移动的白色形状</b>。
 * 它一次性验证整个方案最核心的假设：
 * <b>裁剪区域 = 目镜几何的屏幕投影</b>。
 *
 * <p>这正是上游 stencil 的真实语义（{@code SCOPE_UPSTREAM_TRUTH} §1）：
 * <pre>
 * renderOcularStencil: colorMask(false×4) + stencilOp(KEEP,KEEP,REPLACE)
 *     → 模板非 0 区 = 目镜的【屏幕投影形状】
 * scope_body: stencilFunc(EQUAL, 0)   // 只在目镜没盖到处画镜身
 * </pre>
 * 形状对 = 后续「镜身采样掩码并 discard」必然成立；
 * 形状不对（不跟枪动 / 位置错） = 还有更深的误解，此时止损远比继续写划算。
 *
 * <h2>为什么不用 collector / RenderType</h2>
 * r51 就是那么干的 —— 给目镜配一个 {@code outputTarget} 不同的 RenderType，
 * 照常走 collector。结果引擎按 RenderType 分批执行时，把
 * 「主 target → 掩码 target → 主 target」的切换<b>零散穿插</b>进 solid 阶段内部，
 * 触发 {@code VK_ERROR_DEVICE_LOST}。
 *
 * <p>所以这里<b>完全绕开 collector</b>，自建顶点缓冲，在阶段边界一次性画完。
 * 该时机的安全性已由上一轮的空 pass 探针实测证实（预览块变绿）。
 *
 * <h2>绘制配方（逐项对照 {@code PreparedRenderType#drawFromBuffer} 反汇编）</h2>
 * <pre>
 * createRenderPass(名字, 颜色附件, 清空色)
 * setPipeline(pipeline)
 * RenderSystem.bindDefaultUniforms(pass)               // ← 少这句会缺 Projection/Fog
 * setUniform("DynamicTransforms", 写入 ModelView)      // ← 少这句 shader 拿不到 ModelViewMat
 * setVertexBuffer(0, vertexBuffer.slice())
 * setIndexBuffer(共享四边形索引, 类型)
 * drawIndexed(0, 0, indexCount, 1)
 * </pre>
 */
@Environment(EnvType.CLIENT)
public final class ScopeMaskRenderer {

    /**
     * 掩码管线。
     *
     * <h3>为什么用 {@code POSITION} 而不是 {@code ENTITY} 格式</h3>
     * 掩码只关心「这个像素有没有被目镜盖到」，<b>不需要</b>贴图、光照、法线。
     * 用最简格式有三个好处：
     * <ul>
     *   <li>顶点数据最小（每顶点 12 字节）；</li>
     *   <li>{@code core/position} 这套 shader <b>不声明任何 sampler</b> ——
     *       彻底避开 r52 那次 {@code Missing sampler Sampler0} 的坑；</li>
     *   <li>不需要自己写 shader，用 vanilla 现成的，也就没有
     *       r46 那种「shader 声明的 uniform 与管线不匹配」的风险。</li>
     * </ul>
     *
     * <h3>关于颜色</h3>
     * {@code position.fsh} 输出 {@code apply_fog(ColorModulator, ...)}。
     * {@code ColorModulator} 由 DynamicTransforms 提供，我们写入纯白，
     * 于是目镜覆盖处 = 白，其余 = 清空色（黑）。正好是一张二值掩码。
     *
     * <p>雾在近距离（手持物就在眼前）几乎不衰减，不影响判读；
     * 何况本步骤只看<b>形状</b>，不看颜色精度。
     *
     * <h3>深度与剔除</h3>
     * 深度状态传 {@code Optional.empty()}：掩码 target 是 {@code useDepth=false}
     * 建的，没有深度附件，管线必须声明自己不需要深度。
     *
     * <p>{@code withCull(false)}：目镜是<b>单层薄片</b>（实测 30/33 个瞄具的
     * 目镜 z 厚度 &lt; 0.15），背面剔除可能把它整个剔掉，取决于建模朝向。
     * 掩码只要「投影形状」，正反面都算数。
     */
    private static final RenderPipeline MASK_PIPELINE = RenderPipeline.builder(RenderPipelines.MATRICES_FOG_SNIPPET)
            // 用 MATRICES_FOG_SNIPPET 而不是自己拼 GLOBALS + MATRICES_PROJECTION。
            //
            // 上一版实测报错：
            //     Couldn't compile pipeline tacz:pipeline/scope_mask:
            //         Unable to find shader defined uniform (Fog)
            // 原因是 core/position.fsh 里 apply_fog(...) 引用了 Fog uniform 块，
            // 而 BindGroupLayouts.MATRICES_PROJECTION 只声明了
            // DynamicTransforms + Projection 两个 uniform（字节码确认），
            // Fog / Globals 是【各自独立】的 layout。少一个就编译不过。
            //
            // vanilla 早就把这个组合封装好了（RenderPipelines <clinit> 偏移 30-57）：
            //     MATRICES_FOG_SNIPPET = builder(GLOBALS_SNIPPET)
            //                              .withBindGroupLayout(MATRICES_PROJECTION)
            //                              .withBindGroupLayout(FOG)
            // 即 Globals + DynamicTransforms + Projection + Fog，
            // 正是 core/position 这套 shader 需要的全套。直接复用，不再手拼。
            .withLocation(Identifier.fromNamespaceAndPath(GunMod.MOD_ID, "pipeline/scope_mask"))
            .withVertexShader(Identifier.fromNamespaceAndPath(GunMod.MOD_ID, "core/scope_mask_coverage"))
            .withFragmentShader(Identifier.fromNamespaceAndPath(GunMod.MOD_ID, "core/scope_mask_coverage"))
            // 不混合、不写深度：掩码就是「盖到=白，没盖到=清空色」的二值图，
            // 直接覆写即可。Optional.empty() 表示【不启用 blend】
            // （对照 ColorTargetState 的两个构造：单参版是「带 blend」，
            //  两参版第一个是 Optional<BlendFunction>，empty = 关闭混合）。
            .withColorTargetState(new ColorTargetState(
                    Optional.empty(), ColorTargetState.WRITE_ALL))
            // 掩码 target 是 useDepth=false 建的 —— 它【没有深度附件】。
            //
            // 这里必须传 Optional.empty() 而不是一个 DepthStencilState 实例。
            // 上一版传的是 new DepthStencilState(ALWAYS_PASS, false)，本意是「不测试不写入」，
            // 但 RenderPipeline#wantsDepthTexture() 的判据是
            //     return this.depthStencilState != null;
            // 也就是说【只要设了这个字段，管线就声明自己需要深度附件】，
            // 与它内部是不是 ALWAYS_PASS 无关。而我们的 render pass 压根没给深度附件，
            // 声明与实际不符，绘制被丢弃 —— 表现为「日志说画了 36 indices，画面却全黑」。
            //
            // vanilla 对「无深度附件」一律用 Optional.empty()（<clinit> 里 4 处，
            // 全是 TEXT_SEE_THROUGH / GUI_TEXT 这类不需要深度的管线）。照抄该惯例。
            .withDepthStencilState(Optional.empty())
            // 目镜是【单层薄片】（实测 30/33 个瞄具的目镜 z 厚度 < 0.15），
            // 背面剔除可能因建模朝向把它整个剔掉。掩码只要投影形状，正反面都算。
            .withCull(false)
            .withVertexBinding(0, DefaultVertexFormat.POSITION_COLOR)
            .withPrimitiveTopology(PrimitiveTopology.QUADS)
            .build();

    /**
     * 凸包顶点的 NDC 合理范围。视口是 [-1,1]，留一倍余量容纳部分出屏的目镜。
     *
     * <p>超出即判为近平面伪影：第一人称视模离相机极近，顶点擦过近平面时
     * w 会小到让 NDC 飙上几百几千，一个这样的点就能把凸包撑满全屏。
     */
    private static final float NDC_SANITY_LIMIT = 2.0f;

    /** 顶点暂存区。复用同一个，避免每帧分配。 */
    private static final ByteBufferBuilder SCRATCH = new ByteBufferBuilder(4096);

    /**
     * 本帧目镜几何在 NDC 里的包围盒，{@code {minX, minY, maxX, maxY}}。
     *
     * <h3>它是干什么的</h3>
     * 给镜内画面的合成加一道<b>硬件剪裁</b>。合成本来只靠着色器里的
     * 「掩码为假就 discard」来约束范围，那是<b>软</b>约束 —— 掩码纹理一旦有任何问题
     * （没绑上、内容不对、采样坐标错位），discard 就不触发，那张放大的世界会被
     * <b>整屏</b>糊上去。用户实测到的「放大画面溢出到镜外、和正常画面撞在一起」正是这个形态。
     *
     * <p>而目镜几何在屏幕上的包围盒是我们<b>本来就算得出来</b>的东西。
     * 用它开 scissor，合成就在物理上不可能画到镜片之外 ——
     * 掩码依旧负责镜片内部的精确形状，scissor 负责「绝不越界」这条底线。
     * 两道约束一软一硬，任何一道失效都还有另一道兜着。
     */
    private static final float[] MASK_BOUNDS_NDC = new float[4];
    private static boolean maskBoundsValid = false;

    /** 本帧是否算出了可用的目镜屏幕包围盒。 */
    public static boolean hasMaskBounds() {
        return maskBoundsValid;
    }

    /** @return {@code {minX, minY, maxX, maxY}}，NDC 空间；仅在 {@link #hasMaskBounds()} 为真时有效 */
    public static float[] maskBoundsNdc() {
        return MASK_BOUNDS_NDC;
    }

    /**
     * 把一个 NDC 点并入本帧包围盒。
     *
     * <p>已经过 {@link #NDC_SANITY_LIMIT} 过滤，所以近平面伪影不会把盒子撑爆。
     */
    private static void accumulateBounds(float ndcX, float ndcY) {
        if (!maskBoundsValid) {
            maskBoundsValid = true;
            MASK_BOUNDS_NDC[0] = ndcX;
            MASK_BOUNDS_NDC[1] = ndcY;
            MASK_BOUNDS_NDC[2] = ndcX;
            MASK_BOUNDS_NDC[3] = ndcY;
            return;
        }
        MASK_BOUNDS_NDC[0] = Math.min(MASK_BOUNDS_NDC[0], ndcX);
        MASK_BOUNDS_NDC[1] = Math.min(MASK_BOUNDS_NDC[1], ndcY);
        MASK_BOUNDS_NDC[2] = Math.max(MASK_BOUNDS_NDC[2], ndcX);
        MASK_BOUNDS_NDC[3] = Math.max(MASK_BOUNDS_NDC[3], ndcY);
    }

    private static boolean failed = false;
    private static boolean loggedSuccess = false;
    /** 凸包模式读投影 UBO 失败只喊一次（之后每帧静默回退逐立方体描摹）。 */
    private static boolean loggedProjReadFailure = false;
    /** 「开着调试却没有任何目镜几何」只警告一次，避免刷屏。 */
    private static boolean loggedEmpty = false;

    /**
     * 当前是否正在渲染手持物（第一人称枪械）。
     *
     * <p>{@code renderAllFeatures} 每帧被调用多次（世界一次、手持一次），
     * 而瞄具只出现在手持那次。掩码必须<b>只在手持那次</b>绘制：
     * 若在世界那次也跑，会先把 target 清空一遍，把手持那次的结果冲掉。
     * 由 {@code GameRendererMixin} 的 {@code renderItemInHand} HEAD/RETURN 维护。</p>
     */
    private static boolean inHandPass = false;

    /**
     * 本帧掩码 target 里是否真有一张画好的掩码。
     *
     * <p>{@link ScopeMaskGeometry} 在 {@link #renderAtPhaseBoundary()} 的 finally 里
     * 被无条件清空，所以<b>合成阶段没法再靠「清单空不空」判断本帧有没有掩码</b>。
     * {@code ScopePipRenderer} 紧跟在掩码之后合成镜内画面，需要这个答案。</p>
     *
     * <h3>语义是「本帧任意时刻画过」，因此只能<b>每帧</b>清一次</h3>
     * 早前的实现把它清在「每次手部 pass 开始时」，那在原版下没问题（一帧只有一次手部
     * {@code renderAllFeatures}），但在 <b>Iris 光影下是错的</b>：
     * {@code HandRenderer} 一帧里调用两次 —— {@code renderSolid} 与
     * {@code renderTranslucent}，两次的 {@code ACTIVE} 都是 true（字节码实读）。于是：
     * <pre>
     * ① solid       清零 → 目镜几何在册 → 画掩码 → true
     * ② translucent 清零 → 几何已被 ① 消费掉，清单是空的 → 提前 return → 【false】
     * </pre>
     * 每帧结束时恒为 false，{@code ScopePipRenderer} 于是永远看不到掩码，
     * PIP 在光影下整个不工作、退回整屏变焦 —— 这正是用户实测到的现象。
     *
     * <p>改为每帧清一次之后，本标志在一帧之内是<b>单调</b>的（false → true，不会回落），
     * 「本帧画过没有」这个语义才真正成立。
     */
    private static boolean maskDrawnThisFrame = false;

    /**
     * 上一帧的 {@link #maskDrawnThisFrame} 快照。
     *
     * <p>为什么需要它：掩码画在手部渲染里，而两个消费者跑在那之前 ——
     * FOV 事件在 {@code extract} 阶段、镜内画面的抓取在 {@code renderLevel} 里。
     * 它们要问的是「上一帧有没有掩码」，读当帧的值只会恒得 false。</p>
     */
    private static boolean maskDrawnLastFrame = false;

    /**
     * 本帧「掩码<b>也</b>用于裁剪视模」的快照 —— 专供<b>绘制期</b>判据使用。
     *
     * <h3>为什么必须有这一位（mesh 枪身裁剪从未生效一案）</h3>
     * 「掩码是否可用于裁视模」的原始事实存在 {@code ScopeMaskGeometry} 里
     * （{@code ENTRIES} 非空 + {@code viewmodelClipEnabled}），而
     * {@link #renderAtPhaseBoundary()} 在 {@code finally} 里<b>无条件</b>把它清空
     * （防收起瞄具后掩码粘住）。清空发生在 {@code executeSolid} <b>之前</b>，
     * 于是所有跑在 executeSolid <b>之后</b>的消费者读到的恒是「空」：
     * <pre>
     * submit 期（几何在册）  → 立方体枪身/手臂/火光  ⇒ 判定 true，裁剪一直正常
     * 阶段边界              → 画掩码 → finally 清空
     * executeSolid 之后     → mesh GPU 手部表        ⇒ 判定【恒 false】，从未裁过
     * </pre>
     * 因此在掩码画成的那一刻把结论<b>快照</b>下来：绘制期改问这一位，
     * 与 submit 期同开同关。语义与 {@link #maskDrawnThisFrame} 一致 ——
     * 每帧开头复位、帧内单调（false → true）。
     *
     * <p>只在 {@link #drawMask} 的<b>成功路径</b>上置位：掩码没真画进 target 时
     * 让绘制期继续走未裁剪管线，最坏回到「镜内见枪身」，绝不因裁剪特性画错模型。</p>
     */
    private static boolean viewmodelClipMaskThisFrame = false;
    private static boolean viewmodelClipMaskLastFrame = false;
    public static boolean wasViewmodelClipMaskLastFrame() { return viewmodelClipMaskLastFrame; }

    private ScopeMaskRenderer() {
    }

    /** 掩码管线预热（同 {@code ScopeBodyRenderTypes#prewarmCompiledPipelines}）。 */
    public static void prewarmCompiledPipelines() {
        ScopePipelinePrewarm.touch(MASK_PIPELINE, RenderPassLayouts.COLOR_ONLY.subpass(0));
    }

    public static void setInHandPass(boolean value) {
        inHandPass = value;
    }

    public static boolean isInHandPass() {
        return inHandPass || IrisCompat.isHandRendererActive();
    }

    static @Nullable ScopeLensConfig lensThisFrame, lensLastFrame;

    /**
     * 每帧开头调用一次，快照上一帧结果并把本帧归零。
     *
     * <p>接在 {@code GameRenderer#extract} 的 HEAD 上 —— 那是
     * {@code Minecraft#runTick} 里 <b>extract(偏移 441) → render(偏移 520)</b>
     * 这条顺序的最前面，因此本帧所有消费者（FOV 事件、镜内抓取、合成）
     * 看到的都是同一份、定义明确的状态。</p>
     *
     * <p>刻意<b>不</b>放在手部 pass 里：Iris 一帧有两次手部 pass，
     * 放那儿会被第二次抹掉，见 {@link #maskDrawnThisFrame} 的注释。</p>
     */
    public static void beginFrame() {
        lensLastFrame = lensThisFrame;
        lensThisFrame = null;
        maskDrawnLastFrame = maskDrawnThisFrame;
        maskDrawnThisFrame = false;
        compositedThisFrame = false;
        viewmodelClipMaskLastFrame = viewmodelClipMaskThisFrame;
        viewmodelClipMaskThisFrame = false;
    }

    /** 本帧掩码是否已成功画进 target（供合成阶段判定 —— 它跑在掩码之后）。 */
    public static boolean hasMaskThisFrame() {
        return maskDrawnThisFrame;
    }

    /** 上一帧是否画出过掩码（供 FOV 让位与镜内抓取判定 —— 它们跑在掩码之前）。 */
    public static boolean hadMaskLastFrame() {
        return maskDrawnLastFrame;
    }

    /**
     * 本帧画成的那张掩码<b>是否也用于裁剪视模</b>（供 executeSolid 之后的
     * 绘制期判据使用 —— 那时 {@code ScopeMaskGeometry} 已被清空，问不到原始事实）。
     *
     * <p>与 {@code ScopeMaskGeometry.isViewmodelClipEnabled()} 的区别只在<b>时机</b>：
     * 后者是 submit 期的当场事实，前者是它在掩码画成那一刻的帧快照。</p>
     */
    public static boolean isViewmodelClipMaskThisFrame() {
        return viewmodelClipMaskThisFrame;
    }

    /**
     * 「镜内画面本帧已经合成过」的一次性闸门。
     *
     * <p>同样是 Iris 双手部 pass 惹的：合成若在 solid 与 translucent 两次都跑，
     * 第二次会把 solid 阶段已经画进孔径的东西（蚀刻准星等）整片覆盖掉。
     * 只允许本帧第一次手部 pass 合成。</p>
     */
    private static boolean compositedThisFrame = false;

    /** @return true 表示本次调用取得了合成资格（每帧只有第一次调用会返回 true） */
    public static boolean claimCompositeSlot() {
        if (compositedThisFrame) {
            return false;
        }
        compositedThisFrame = true;
        return true;
    }

    /**
     * 在阶段边界把当帧登记的目镜几何画进掩码 target。
     *
     * <p>无论成败，末尾都会清空当帧清单 —— 见 {@code finally}。
     */
    public static void renderAtPhaseBoundary() {
        boolean activeHandPass = isInHandPass();
        // 【诊断】上一版实测「预览全黑 + 日志一行都没有」，原因是几何一个都没登记，
        // isEmpty() 直接 return，于是连个说法都没有。静默失败最难查，
        // 所以这里补一条：开着调试却收不到任何目镜几何时，明确说出来（只说一次）。
        //
        // 【2026-09-08 收窄】这条 WARN 原先在「手部 pass + 功能开着 + 清单为空」时就打，
        // 而清单为空的常态是【玩家根本没拿装了瞄具的枪】——实机日志里它在进世界后
        // 一秒、手里还是空的时候就出现了，玩家把它当成光影异常的线索。现在只在
        // 主手确实装着瞄具、按理该收到目镜几何却一个都没有时才说话；空手/无镜是正常态，
        // 不值得一行 WARN。
        if (activeHandPass && RenderConfig.SCOPE_MASK_ENABLE.get()
                && ScopeMaskGeometry.isEmpty() && !loggedEmpty && isHoldingGunWithScope()) {
            loggedEmpty = true;
            GunMod.LOGGER.warn("[TACZ Scope] Mask enabled and a scope is equipped, but no ocular geometry "
                    + "was registered this frame. Either the scope is not being aimed, or ocular collection "
                    + "is broken for this scope model.");
        }
        if (!activeHandPass) {
            // 世界渲染那次直接跳过，且【不清空】清单 ——
            // 目镜是在手持渲染的 submit 阶段登记的，而手持渲染发生在世界之后，
            // 所以此刻清单本就是空的；真要清反而会误伤（万一顺序变了）。
            //
            // 那会不会漏清？不会：登记只发生在第一人称手持路径，
            // 而该路径必然紧跟着一次 inHandPass=true 的 renderAllFeatures，
            // 那次的 finally 会兜底清空。
            return;
        }
        if (!RenderConfig.SCOPE_MASK_ENABLE.get()) {
            // 功能没开也要清，否则清单会无限增长。
            ScopeMaskGeometry.clear();
            return;
        }
        try {
            if (failed || ScopeMaskGeometry.isEmpty()) {
                return;
            }
            TextureTarget target = ScopeMaskTarget.getOrCreate();
            if (target == null) {
                return;
            }
            drawMask(target);
        } catch (Exception e) {
            failed = true;
            GunMod.LOGGER.error("[TACZ Scope] Failed to render ocular mask; mask disabled.", e);
        } finally {
            // 关键：无条件清空。哪怕上面 return 了，也不能把几何留到下一帧 ——
            // 否则收起瞄具后掩码会「粘住」不消失。
            ScopeMaskGeometry.clear();
        }
    }

    private static void drawMask(TextureTarget target) {
        MeshData mesh = buildMesh();
        if (mesh == null) {
            // 没有可画的几何：仍然开一次 pass 把掩码清空。
            // 否则上一帧的白色形状会残留在纹理里（target 不会自己变黑）。
            // 掩码内容为空 ⇒ 本帧不该再声称「可裁视模」。
            viewmodelClipMaskThisFrame = false;
            clearOnly(target);
            return;
        }
        try (mesh) {
            MeshData.DrawState draw = mesh.drawState();
            {
                GpuBuffer vertexBuffer = acquireVertexBuffer(mesh.vertexBuffer());

                // 共享的四边形索引缓冲：把 QUADS 展开成三角形。
                // 用 vanilla 现成的，不必自己生成索引。
                RenderSystem.AutoStorageIndexBuffer indices =
                        RenderSystem.getSequentialBuffer(draw.primitiveTopology());
                GpuBuffer indexBuffer = indices.getBuffer(draw.indexCount());

                CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
                try (RenderPass pass = encoder.createRenderPass(
                        () -> "tacz_scope_mask", RenderPassLayouts.COLOR_ONLY,
                        target.getColorTextureView(),
                        // 每帧从全黑重来。掩码是「当帧目镜盖到哪」，没有历史含义。
                        Optional.of(new Vector4f(0.0f, 0.0f, 0.0f, 1.0f)))) {
                    // 26.3: RenderPass#setPipeline 收 CompiledRenderPipeline，
                    // RenderPipeline 需先过 RenderSystem 的编译缓存。
                    pass.setPipeline(RenderSystem.getCompiledPipeline(MASK_PIPELINE, pass.activeSubpass()));
                    // 这两句缺一不可，是照 PreparedRenderType#drawFromBuffer 抄的：
                    //   bindDefaultUniforms 提供 Projection / Fog 等全局 uniform；
                    //   DynamicTransforms 提供 ModelViewMat 与 ColorModulator。
                    // 少任何一句，shader 都会因为 uniform 缺失而画不出正确结果
                    // （症状类似 r46 的 "Unable to find shader defined uniform"）。
                    RenderSystem.bindDefaultUniforms(pass);
                    // 【雾 · 掩码颜色被雾污染】bindDefaultUniforms 绑的 Fog 是
                    // RenderSystem.getShaderFog() —— 手部 pass 期间它仍是 FogMode.WORLD
                    // （GameRenderer 直到屏幕特效之后才切回 NONE）。而掩码管线用的
                    // core/position.fsh 输出 apply_fog(ColorModulator, ...)：R=1/G=进度
                    // 会被按顶点到相机的距离往 FogColor 混。水下（起点 -8，终点 96×
                    // waterVision，刚入水时终点≈0 → 距离 0.1 的手部几何雾系数≈0.9）、
                    // 失明/黑暗效果、下界/夜间开阔地等场合掩码 R 掉到 0.5 以下、G 被
                    // 压成 0 → 镜身「不裁」或永远停在开镜进度 0，且 ScopeMaskDebug 预览
                    // 里肉眼难辨（雾色偏暗时看起来只是"红得没那么亮"）。
                    // 掩码是纯屏幕空间数据，不应有雾：显式换成 FogMode.NONE 的空雾 UBO
                    // （FogColor=0、起止=MAX_VALUE ⇒ apply_fog 恒等）。
                    bindEmptyFog(pass);
                    pass.setUniform("DynamicTransforms",
                            RenderSystem.getDynamicUniforms().writeTransform(
                                    // ScopeMaskGeometry entries are captured with the submit-time ModelView already
                                    // baked into their pose. Do not multiply the phase-boundary ModelView again here:
                                    // under Iris that matrix can represent a stale/world-facing hand state, which pins
                                    // the mask to north. Using identity makes the mask pass consume the exact clip-space
                                    // basis captured when the scope geometry was submitted.
                                    new Matrix4f(),
                                    // R = 1：被目镜盖到的像素，红通道恒为 1（掩码本体）。
                                    // G = 开镜进度：镜身/准星 shader 用它做屏幕空间的渐进收缩。
                                    //
                                    // 为什么把进度塞进颜色通道而不是新加一个 uniform：
                                    // 掩码管线本就要写 ColorModulator，绿通道是现成的空闲载体；
                                    // 新增 uniform 意味着再改一次 bind group layout，
                                    // 而那正是 r46/r52 两次崩溃的来源。能不动就不动。
                                    new Vector4f(1.0f, currentAimingProgress(), 1.0f, 1.0f)));
                    pass.setVertexBuffer(0, vertexBuffer.slice());
                    pass.setIndexBuffer(indexBuffer, indices.type());
                    // 【参数顺序照字节码抄】RenderPass#drawIndexed 是 5 个 int。
                    // vanilla PreparedRenderType#drawFromBuffer 偏移 227-237 的实参依次是：
                    //     aload  indexCount(局部槽6)
                    //     iconst_1
                    //     iload  firstIndex(槽5)
                    //     iload  baseVertex(槽4)
                    //     iconst_0
                    // 即 drawIndexed(indexCount, 1, firstIndex, baseVertex, 0)。
                    // 我们的顶点/索引都是从头开始的单批，所以 firstIndex 与 baseVertex 都是 0。
                    pass.drawIndexed(draw.indexCount(), 1, 0, 0, 0);
                }
                // 走到这里 pass 已经关闭、绘制已提交 —— 掩码 target 里确实有东西了。
                // 镜内画中画的合成阶段就等这一位。
                maskDrawnThisFrame = true;
                lensThisFrame = ScopeMaskGeometry.lens();
                // 【必须在 renderAtPhaseBoundary 的 finally 清空几何之前记下】
                // 这一位是 executeSolid 之后那些绘制期判据的唯一事实来源，
                // 见 viewmodelClipMaskThisFrame 的类内说明。
                viewmodelClipMaskThisFrame = ScopeMaskGeometry.isViewmodelClipEnabled();
                if (!loggedSuccess) {
                    loggedSuccess = true;
                    GunMod.LOGGER.info("[TACZ Scope] Ocular mask drawn: {} indices from {} batches.",
                            draw.indexCount(), ScopeMaskGeometry.entries().size());
                }
            }
        }
    }

    /** 复用的顶点缓冲；只在装不下时才重建。 */
    @Nullable
    private static GpuBuffer pooledVertexBuffer;
    private static int pooledVertexCapacity;

    /**
     * 取一块装得下 {@code data} 的顶点缓冲，并把数据写进去。
     *
     * <h3>为什么改成复用（原来是每帧新建、每帧 close）</h3>
     * 目镜几何确实很小（实测 144 个索引），但这段路径<b>每帧都跑</b>，
     * 而且 Iris 下手部 pass 一帧有两次 —— 于是每帧要向驱动申请、又立刻归还
     * 一到两块 GPU 缓冲。缓冲再小，申请/释放本身也是驱动侧的开销与碎片来源。
     *
     * <p>现在只在「现有的装不下」时才重建，稳态下每帧只剩一次
     * {@code writeToBuffer}。容量只增不减：目镜几何的大小在一局里基本不变，
     * 留着比反复缩容划算，而且省掉一类「刚缩完又要扩」的抖动。
     *
     * <p>不再需要 try/finally 关闭 —— 它的生命周期跟着本类走，
     * 由 {@link #close()} 统一释放。
     */
    private static GpuBuffer acquireVertexBuffer(java.nio.ByteBuffer data) {
        int needed = data.remaining();
        if (pooledVertexBuffer == null || pooledVertexCapacity < needed) {
            if (pooledVertexBuffer != null) {
                pooledVertexBuffer.close();
            }
            pooledVertexBuffer = RenderSystem.getDevice().createBuffer(
                    () -> "tacz_scope_mask_vertices",
                    GpuBuffer.USAGE_VERTEX | GpuBuffer.USAGE_COPY_DST,
                    data);
            pooledVertexCapacity = needed;
            return pooledVertexBuffer;
        }
        RenderSystem.getDevice().createCommandEncoder()
                .writeToBuffer(pooledVertexBuffer.slice(0, needed), data);
        return pooledVertexBuffer;
    }

    /** A replacement target must not inherit old aperture bounds or a previous-frame mask. */
    public static void close() {
        lensLastFrame = lensThisFrame = null;
        maskDrawnThisFrame = maskDrawnLastFrame = false;
        viewmodelClipMaskThisFrame = viewmodelClipMaskLastFrame = false;
        compositedThisFrame = maskBoundsValid = false;
        if (pooledVertexBuffer != null) {
            pooledVertexBuffer.close();
            pooledVertexBuffer = null;
        }
        pooledVertexCapacity = 0;
    }

    /**
     * 当前开镜进度（0 = 完全没开镜，1 = 完全开镜）。
     *
     * <p>写进掩码的绿通道，供镜身/准星 shader 做屏幕空间渐进。
     * 与 {@code BedrockAttachmentModel#currentAimingProgress} 同源，
     * 都取自 {@code IClientPlayerGunOperator}。
     */
    private static float currentAimingProgress() {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) {
            return 0.0f;
        }
        return Math.clamp(IClientPlayerGunOperator.fromLocalPlayer(player)
                .getClientAimingProgress(Minecraft.getInstance().getDeltaTracker()
                        .getGameTimeDeltaPartialTick(false)), 0.0f, 1.0f);
    }

    /**
     * 主手是否是一把装了瞄具（外挂或内置）的枪。只给上面那条「没收到目镜几何」的
     * 一次性诊断做前置判定，避免空手/裸枪时误报。
     */
    private static boolean isHoldingGunWithScope() {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) {
            return false;
        }
        ItemStack stack = player.getMainHandItem();
        if (!(stack.getItem() instanceof IGun iGun)) {
            return false;
        }
        Identifier scopeId = iGun.getAttachmentId(stack, AttachmentType.SCOPE);
        if (DefaultAssets.isEmptyAttachmentId(scopeId)) {
            scopeId = iGun.getBuiltInAttachmentId(stack, AttachmentType.SCOPE);
        }
        return !DefaultAssets.isEmptyAttachmentId(scopeId);
    }

    /** 没有几何时也要把 target 刷黑，否则会残留上一帧的形状。 */
    private static void clearOnly(TextureTarget target) {
        CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
        try (RenderPass pass = encoder.createRenderPass(
                () -> "tacz_scope_mask_clear", RenderPassLayouts.COLOR_ONLY,
                target.getColorTextureView(),
                Optional.of(new Vector4f(0.0f, 0.0f, 0.0f, 1.0f)))) {
            pass.pushDebugGroup(() -> "tacz_scope_mask_empty");
            pass.popDebugGroup();
        }
    }

    /**
     * 把当帧登记的所有目镜 cube 写成一份顶点数据。
     *
     * @return 顶点网格；没有任何可画几何时返回 {@code null}
     */
    private static boolean loggedFogBindFailure;

    /** 用 {@code FogRenderer#getBuffer(NONE)} 覆盖默认绑定的 Fog UBO；取不到时保持默认并只警告一次。 */
    private static void bindEmptyFog(RenderPass pass) {
        try {
            var accessor = (com.tacz.guns.mixin.client.GameRendererProjectionAccessor)
                    (Object) Minecraft.getInstance().gameRenderer;
            net.minecraft.client.renderer.fog.FogRenderer fogRenderer = accessor.tacz$getFogRenderer();
            if (fogRenderer != null) {
                pass.setUniform("Fog", fogRenderer.getBuffer(net.minecraft.client.renderer.fog.FogRenderer.FogMode.NONE));
            }
        } catch (Exception e) {
            if (!loggedFogBindFailure) {
                loggedFogBindFailure = true;
                GunMod.LOGGER.warn("[TACZ Scope] Could not bind the empty fog UBO for the ocular mask pass; "
                        + "mask colour may be fog-tinted under water / darkness / in the Nether.", e);
            }
        }
    }

    private static MeshData buildMesh() {
        BufferBuilder builder = new BufferBuilder(SCRATCH, PrimitiveTopology.QUADS, DefaultVertexFormat.POSITION_COLOR);
        boolean hullFill = RenderConfig.SCOPE_MASK_HULL_FILL.get();
        // 每帧重算目镜屏幕包围盒（供合成阶段开硬件剪裁）。
        // 无论走凸包还是逐立方体描摹，都要算 —— 那道底线不能只在其中一条路上生效。
        maskBoundsValid = false;
        computeMaskBounds();
        for (ScopeMaskGeometry.Entry entry : ScopeMaskGeometry.entries()) {
            if (hullFill && writeHullFill(builder, entry.pose(), entry.cubes())) {
                continue;
            }
            for (BedrockCube cube : entry.cubes()) {
                // 通过接口取面，【不做 instanceof 判断】。
                //
                // 第一版写的是 `if (cube instanceof BedrockCubeBox box)`，实测掩码全黑：
                // 默认枪包 161 个目镜立方体【无一例外】都是 BedrockCubePerFace
                // （它们都带 face_uv），被那个 instanceof 百分之百滤掉了。
                // 两个实现的 polygons 结构完全同构，能力应当由接口表达。
                writeCube(builder, entry.pose(), cube);
            }
        }
        // Remove opaque physical rim coverage from the optical aperture. Otherwise
        // the lens vignette is drawn underneath the subsequently restored inner rim.
        for (var rim : ScopeMaskGeometry.rims())
            for (var cube : rim.cubes()) writeCube(builder, rim.pose(), cube, 0xff000000);
        // 一个顶点都没写时 build() 返回 null，调用方据此走「只清空」分支。
        return builder.build();
    }

    /**
     * 【案例③ 第二轮 · 凸包填充模式】把目镜几何投影的 <b>2D 凸包</b>整体涂进掩码。
     *
     * <h2>它解决哪个洞</h2>
     * 「几何描摹」掩码忠实复制目镜网格形状。对全玻璃板目镜（红点/全息）它≈孔径，
     * 表现正确；但对<b>板条拼玻璃</b>的目镜（AUG 3 条十字、elcan 8 片竖板、
     * lpvo 细十字），掩码只剩板条本身 —— 孔径内其余区域的镜身内壁网格全部漏裁，
     * 镜片里残留灰块（AUG 实测最明显）。板条的张开跨度恰好勾勒孔径的内接多边形，
     * 故取凸包即得「孔径近似」，覆盖面严格不小于板条描摹（漏裁类残块必消）。
     *
     * <h2>做法（矩阵链与 {@link #writeCube} 严格同源）</h2>
     * <ol>
     *   <li>条目顶点先按 {@code pos/16 → mul(pose)} 得到绘制空间坐标（与描摹路径一致）；</li>
     *   <li>用<b>本 pass 将实际使用的同一投影矩阵</b>投影到 NDC（xy 做透视除法）；</li>
     *   <li>对 NDC 平面点集求 Andrew 单调链凸包；</li>
     *   <li>凸包顶点用投影的逆变回绘制空间，按<b>退化四边形扇</b>
     *       (v0, hi, hi+1, hi+1) 写出 —— 复用 QUADS 展开索引即可成三角扇，
     *       不动管线与索引结构。着色阶段 DynamicTransforms=单位阵，
     *       顶点再过一次同一投影 ⇒ 精确落回凸包 NDC。</li>
     * </ol>
     *
     * @return 有效点不足（凸包退化，如全重合）时返回 false，调用方回退逐立方体描摹
     */
    private static boolean writeHullFill(BufferBuilder builder, Matrix4f pose, java.util.List<BedrockCube> cubes) {
        java.util.List<float[]> pts = new java.util.ArrayList<>();
        // 【背景】RenderSystem 没有 getProjectionMatrix()——投影矩阵只以
        // GpuBufferSlice（UBO）形式躺在 GPU 侧。CPU 侧要做凸包就得另找同源来源。
        // 取不到时一次 warn，本帧该条目回退逐立方体描摹。
        // 【26.3 改道】原先从 RenderSystem.getProjectionMatrixBuffer() 把 UBO 读回来。
        // 26.3 起那个 buffer 没有 READ 用途标记，map(true, false) 直接抛
        // "Buffer is not readable"（GlBuffer$Direct.map），于是每帧都回退到逐立方体
        // 描摹、掩码形状退化 —— 高倍镜裁剪边缘不准即源于此（2026-09-18 日志）。
        //
        // 改为直接取 CPU 侧的 Projection 对象。同源性不但没丢反而更直接：
        // GameRenderer:683 正是把这同一个 hudProjection 交给 ProjectionMatrixBuffer
        // 编码进 UBO 的，所以 getMatrix() 拿到的与着色器消费的是同一份数据。
        // 必须用 hudProjection 而非 cameraState.projectionMatrix —— 手部 pass 在
        // 绘制前把投影换成了 hudFov 那一套（GameRenderer:679-683），用世界那个会错位。
        Matrix4f proj = new Matrix4f();
        try {
            // 经 Object 中转：mixin 接口在编译期与 GameRenderer 没有继承关系，
            // 直接转型 javac 会判 inconvertible types（运行期由 mixin 注入实现）。
            var accessor = (com.tacz.guns.mixin.client.GameRendererProjectionAccessor)
                    (Object) Minecraft.getInstance().gameRenderer;
            accessor.tacz$getHudProjection().getMatrix(proj);
        } catch (Exception e) {
            if (!loggedProjReadFailure) {
                loggedProjReadFailure = true;
                GunMod.LOGGER.warn("[TACZ Scope] Hull-fill: could not obtain the hand-pass projection matrix; this entry falls back to legacy per-cube tracing.", e);
            }
            return false;
        }
        Vector4f tmp = new Vector4f();
        for (BedrockCube cube : cubes) {
            for (var polygon : cube.getPolygons()) {
                if (polygon == null) {
                    continue;
                }
                for (var vertex : polygon.vertices) {
                    tmp.set(vertex.pos.x() / 16.0F, vertex.pos.y() / 16.0F, vertex.pos.z() / 16.0F, 1.0F);
                    tmp.mul(pose);
                    tmp.mul(proj);
                    // 只收「相机前方」的点：w<=0 的顶点经过透视除法会被翻到
                    // NDC 对面（x/w、y/w 符号反转）。瞄具在极端侧头/切视角瞬间可能
                    // 有顶点落到相机平面后方，若照收，凸包会被这类镜像点拉到屏幕
                    // 另一端，当帧大片画面被错判成“镜内”而整块消失。
                    // 丢掉后凸包不足 3 点会回退逐立方体描摹（=旧行为），安全。
                    if (tmp.w <= 1.0e-6f) {
                        continue;
                    }
                    float ndcX = tmp.x() / tmp.w;
                    float ndcY = tmp.y() / tmp.w;
                    // 【近平面炸包保护】w>0 还不够。瞄具是第一人称视模，离相机只有几厘米，
                    // 而近平面是 0.05 —— 大幅转身/开镜过渡时，目镜的个别顶点会擦过近平面，
                    // w 落到 0.001 这种量级，透视除法后 NDC 直接飙到 ±1000。
                    // 凸包只要吃进一个这样的点就会撑满整个屏幕，掩码于是「全屏为真」，
                    // 镜内画面被贴得到处都是 —— 用户实测「瞄着假人时完美，转身 190° 后
                    // 放大的假人跑到镜外还是放大的」正是这个。
                    //
                    // 合法的目镜投影不可能离视口这么远，所以超出该范围的点一律判为
                    // 近平面伪影丢弃。丢到不足 3 点时下面会回退逐立方体描摹（=旧行为），安全。
                    if (!Float.isFinite(ndcX) || !Float.isFinite(ndcY)
                            || Math.abs(ndcX) > NDC_SANITY_LIMIT || Math.abs(ndcY) > NDC_SANITY_LIMIT) {
                        continue;
                    }
                    pts.add(new float[]{ndcX, ndcY});
                }
            }
        }
        if (pts.size() < 3) {
            return false;
        }
        // Andrew 单调链凸包（输入先按 x、再按 y 排序去重）
        pts.sort((a, b) -> a[0] != b[0] ? Float.compare(a[0], b[0]) : Float.compare(a[1], b[1]));
        java.util.List<float[]> unique = new java.util.ArrayList<>();
        for (float[] p : pts) {
            if (unique.isEmpty()) {
                unique.add(p);
                continue;
            }
            float[] q = unique.get(unique.size() - 1);
            if (Math.abs(q[0] - p[0]) > 1.0e-6f || Math.abs(q[1] - p[1]) > 1.0e-6f) {
                unique.add(p);
            }
        }
        if (unique.size() < 3) {
            return false;
        }
        java.util.List<float[]> hull = new java.util.ArrayList<>();
        // 下壳
        for (float[] p : unique) {
            while (hull.size() >= 2 && cross(hull.get(hull.size() - 2), hull.get(hull.size() - 1), p) <= 0) {
                hull.remove(hull.size() - 1);
            }
            hull.add(p);
        }
        // 上壳
        int lower = hull.size() + 1;
        for (int i = unique.size() - 2; i >= 0; i--) {
            float[] p = unique.get(i);
            while (hull.size() >= lower && cross(hull.get(hull.size() - 2), hull.get(hull.size() - 1), p) <= 0) {
                hull.remove(hull.size() - 1);
            }
            hull.add(p);
        }
        if (hull.size() > 1) {
            hull.remove(hull.size() - 1); // 收尾重复点
        }
        if (hull.size() < 3) {
            return false;
        }
        // 凸包顶点（NDC）逆投影回绘制空间，按退化四边形扇写出
        Matrix4f invProj = proj.invert(new Matrix4f());
        float[] p0 = hull.get(0);
        for (int i = 1; i + 1 < hull.size(); i++) {
            emitNdcAsQuad(builder, invProj, p0, hull.get(i), hull.get(i + 1));
        }
        return true;
    }

    /**
     * 算出本帧全部目镜几何在 NDC 里的包围盒。
     *
     * <p>投影矩阵的取法与 {@link #writeHullFill} 完全同源（同一个 hudProjection），
     * 所以盒子与掩码画出来的形状严格在同一个坐标系里，不会错位。
     * 取不到投影就不设包围盒 —— 合成阶段随之跳过剪裁，退回纯掩码约束（= 旧行为）。
     *
     * <p>【26.3】与 writeHullFill 同因同修：投影 UBO 不再可读回
     * （"Buffer is not readable"），改取 CPU 侧的 hudProjection。
     * 此处原先是<b>静默</b> return —— 失败时包围盒缺失、PIP 合成少一层剪裁，
     * 日志里一个字都不会留，比 writeHullFill 那个至少还有 warn 更隐蔽。</p>
     */
    private static void computeMaskBounds() {
        if (ScopeMaskGeometry.isEmpty()) {
            return;
        }
        Matrix4f proj = new Matrix4f();
        try {
            // 经 Object 中转：mixin 接口在编译期与 GameRenderer 没有继承关系，
            // 直接转型 javac 会判 inconvertible types（运行期由 mixin 注入实现）。
            var accessor = (com.tacz.guns.mixin.client.GameRendererProjectionAccessor)
                    (Object) Minecraft.getInstance().gameRenderer;
            accessor.tacz$getHudProjection().getMatrix(proj);
        } catch (Exception e) {
            return;
        }
        Vector4f tmp = new Vector4f();
        for (ScopeMaskGeometry.Entry entry : ScopeMaskGeometry.entries()) {
            for (BedrockCube cube : entry.cubes()) {
                for (var polygon : cube.getPolygons()) {
                    if (polygon == null) {
                        continue;
                    }
                    for (var vertex : polygon.vertices) {
                        tmp.set(vertex.pos.x() / 16.0F, vertex.pos.y() / 16.0F, vertex.pos.z() / 16.0F, 1.0F);
                        tmp.mul(entry.pose());
                        tmp.mul(proj);
                        if (tmp.w <= 1.0e-6f) {
                            continue;
                        }
                        float ndcX = tmp.x() / tmp.w;
                        float ndcY = tmp.y() / tmp.w;
                        if (!Float.isFinite(ndcX) || !Float.isFinite(ndcY)
                                || Math.abs(ndcX) > NDC_SANITY_LIMIT || Math.abs(ndcY) > NDC_SANITY_LIMIT) {
                            continue;
                        }
                        accumulateBounds(ndcX, ndcY);
                    }
                }
            }
        }
    }

    /** 单调链叉积：(b−a)×(c−a) 的 z 分量。 */
    private static float cross(float[] a, float[] b, float[] c) {
        return (b[0] - a[0]) * (c[1] - a[1]) - (b[1] - a[1]) * (c[0] - a[0]);
    }

    /** 把三个 NDC 点写成一个退化四边形（第 4 顶点重复），顺带回绘制空间。 */
    private static void emitNdcAsQuad(BufferBuilder builder, Matrix4f invProj,
                                      float[] a, float[] b, float[] c) {
        emitNdcVertex(builder, invProj, a);
        emitNdcVertex(builder, invProj, b);
        emitNdcVertex(builder, invProj, c);
        emitNdcVertex(builder, invProj, c);
    }

    private static void emitNdcVertex(BufferBuilder builder, Matrix4f invProj, float[] ndc) {
        Vector4f v = new Vector4f(ndc[0], ndc[1], 0.0f, 1.0f);
        v.mul(invProj);
        if (Math.abs(v.w) > 1.0e-6f) {
            v.div(v.w);
        }
        builder.addVertex(v.x(), v.y(), v.z()).setColor(0xffffffff);
    }

    /**
     * 写一个立方体的 6 个面。
     *
     * <p>顶点变换与 {@link BedrockCubeBox#compile} <b>逐行一致</b>：
     * {@code pos / 16 → mul(matrix)}。两条路径必须用同一套算法，
     * 否则掩码会与画面错位 —— 那种偏差极难排查。
     */
    private static void writeCube(BufferBuilder builder, Matrix4f pose, BedrockCube cube) {
        writeCube(builder, pose, cube, 0xffffffff);
    }

    private static void writeCube(BufferBuilder builder, Matrix4f pose, BedrockCube cube, int color) {
        for (var polygon : cube.getPolygons()) {
            if (polygon == null) {
                continue;
            }
            for (var vertex : polygon.vertices) {
                float x = vertex.pos.x() / 16.0F;
                float y = vertex.pos.y() / 16.0F;
                float z = vertex.pos.z() / 16.0F;
                Vector4f v = new Vector4f(x, y, z, 1.0F);
                v.mul(pose);
                builder.addVertex(v.x(), v.y(), v.z()).setColor(color);
            }
        }
    }
}
