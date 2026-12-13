package cn.sh1rocu.tacz.compat.meshloader.render;

import net.minecraft.client.renderer.RenderPassLayouts;
import cn.sh1rocu.tacz.compat.meshloader.config.MeshyConfig;
import cn.sh1rocu.tacz.compat.meshloader.core.PolyMesh;
import javax.annotation.Nullable;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.renderpearl.api.commands.CommandEncoder;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuSampler;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.tacz.guns.GunMod;
import com.tacz.guns.client.render.scope.ScopeMaskRenderer;
import com.tacz.guns.compat.iris.IrisCompat;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.pipeline.RenderPipelines;
import net.minecraft.client.renderer.StagedVertexBuffer;
import net.minecraft.client.renderer.rendertype.PreparedRenderType;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.MissingTextureAtlasSprite;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import org.joml.Matrix4f;
import org.joml.Matrix4fStack;
import org.joml.Vector4f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;

/**
 * poly_mesh 的 GPU 静态烘焙渲染器 —— <b>仅第一人称手部 pass</b>。
 *
 * <h2>为什么前几次内置失败、这次怎么改</h2>
 *
 * <p>26.2 的 {@code entity.vsh} 是 {@code ProjMat * ModelViewMat * Position}。
 * 立方体路径把 submit 时的 pose 烘焙进顶点，再以 identity PoseStack 交给 collector，
 * 绘制时 ModelViewMat = I。GPU 路径把顶点留在骨骼本地、把同一份 pose 写成
 * DynamicTransforms.ModelViewMat，数学上等价。</p>
 *
 * <p>关 PR（#33/#69/#70/#71）的两条硬伤不在这套代数上：</p>
 * <ol>
 *   <li><b>全局 WORLD_DRAWS 表</b>：GUI / 掉落物 / 展示框 / 第三人称的 submit
 *       也被登记，然后在<b>世界</b>那次 {@code renderAllFeatures} 用世界投影画出去。
 *       这就是「帖图不对」——枪出现在错误的 pass / 投影里。</li>
 *   <li><b>弹匣</b>：没接 26.2 的 {@code IMirrorGeometry}，纯 mesh 弹匣在主路径里
 *       被漏画。</li>
 * </ol>
 *
 * <p>这次 GPU 表<b>只收第一人称手部 pass 当时登记的骨骼</b>，并且只在
 * {@code inHandPass=true} 的 {@code renderAllFeatures} 里、{@code executeSolid}
 * <b>之后</b>画（立方体已经进深度，投影是手部 FOV）。世界/GUI 全部走 collector。</p>
 *
 * <h2>管线配方（对照 26.2 jar 逐符号核对）</h2>
 * <p>底子用 {@code MATRICES_FOG_SNIPPET}（Globals + DynamicTransforms + Projection
 * + Fog —— 与 {@code ScopeMaskRenderer.MASK_PIPELINE} 同一理由：core shader 的
 * apply_fog 引用 Fog uniform 块，手拼 layout 少一个就编译不过）。shader 用 vanilla
 * {@code core/entity}：defines 取 {@code ALPHA_CUTOUT 0.1 + NO_OVERLAY +
 * NO_CARDINAL_LIGHTING}，即「顶点色直通 + lightmap 采样」——法线方向光在枪模上
 * 本来就被 NO_CARDINAL 掉（与 collector 的 entityCutout 视觉差异只有 overlay，
 * 枪不受伤没有 overlay）。lightmap 拿不到时退化 EMISSIVE 管线（不采 Sampler2）。</p>
 */
@Environment(EnvType.CLIENT)
public final class PolyMeshGpuRenderer {

    private static final org.slf4j.Logger LOGGER = org.slf4j.LoggerFactory.getLogger("TacZMeshLoader");

    public static final int FULL_BRIGHT = 0xF000F0;
    private static final Vector4f WHITE = new Vector4f(1f, 1f, 1f, 1f);
    private static final int LIGHT_GRID = 4;

    private static final RenderPipeline LIT_PIPELINE = RenderPipeline.builder(RenderPipelines.MATRICES_FOG_SNIPPET)
            .withLocation(Identifier.fromNamespaceAndPath(GunMod.MOD_ID, "pipeline/mesh_entity"))
            .withVertexShader("core/entity")
            .withFragmentShader("core/entity")
            .withShaderDefine("ALPHA_CUTOUT", 0.1F)
            .withShaderDefine("NO_OVERLAY")
            .withShaderDefine("NO_CARDINAL_LIGHTING")
            .withBindGroupLayout(BindGroupLayouts.SAMPLER0)
            .withBindGroupLayout(BindGroupLayouts.SAMPLER2)
            .withCull(false)
            .withVertexBinding(0, DefaultVertexFormat.ENTITY)
            .withPrimitiveTopology(PrimitiveTopology.QUADS)
            .withDepthStencilState(DepthStencilState.DEFAULT)
            .withColorTargetState(ColorTargetState.DEFAULT)
            .build();

    private static final RenderPipeline EMISSIVE_PIPELINE = RenderPipeline.builder(RenderPipelines.MATRICES_FOG_SNIPPET)
            .withLocation(Identifier.fromNamespaceAndPath(GunMod.MOD_ID, "pipeline/mesh_entity_emissive"))
            .withVertexShader("core/entity")
            .withFragmentShader("core/entity")
            .withShaderDefine("ALPHA_CUTOUT", 0.1F)
            .withShaderDefine("EMISSIVE")
            .withShaderDefine("NO_OVERLAY")
            .withShaderDefine("NO_CARDINAL_LIGHTING")
            .withBindGroupLayout(BindGroupLayouts.SAMPLER0)
            .withCull(false)
            .withVertexBinding(0, DefaultVertexFormat.ENTITY)
            .withPrimitiveTopology(PrimitiveTopology.QUADS)
            .withDepthStencilState(DepthStencilState.DEFAULT)
            .withColorTargetState(ColorTargetState.DEFAULT)
            .build();

    /**
     * 【开镜 mesh 枪身裁剪 · 5.2-bis 第 9 项】LIT_PIPELINE 的目镜掩码变体。
     *
     * <p>缺口（26.1.2 分支 ee77059 点名的同款）：collector 提交的枪身经
     * {@code ScopeBodyRenderTypes.clipForViewmodel} 换成 SCOPE_MASK 管线，
     * 开镜时孔径内的枪身像素被 discard；GPU 手部表画的 mesh 枪身走本类自己的
     * 管线，从不经过那次替换 —— mesh 枪管会穿进镜内画面。</p>
     *
     * <p>修法按<b>本仓自己的掩码语义</b>（不是 26.1.2 的深度孔径架构）：
     * {@code core/scope_body} 着色器 = vanilla entity 逐字拷贝 + SCOPE_MASK
     * discard 段，且各 define 分支齐全 —— 给它 NO_OVERLAY + NO_CARDINAL_LIGHTING
     * 就得到与 LIT_PIPELINE 语义一致、只多一步「孔径内 discard」的管线。
     * 掩码纹理在 pass 内直接绑定，与镜身/火光同一张、同一帧语义。</p>
     *
     * <p>启用判据用 {@code ScopeBodyRenderTypes.maskReadyForViewmodelAtDraw()} ——
     * 与 collector 枪身裁剪<b>同一组</b>前置（掩码开关/光影回退/低倍 sight 的
     * reticle-only 掩码不许裁枪身/掩码 target 就绪），两条路径的裁剪行为
     * 同开同关，不会出现「立方体裁了 mesh 没裁」的分叉。</p>
     *
     * <p><b>为什么是 AtDraw 变体（2026-09-02 修复：裁剪自实装起从未生效）</b>：
     * 初版直接调 submit 期那个 {@code maskReadyForViewmodel(true)}，但它问的是
     * {@code ScopeMaskGeometry} 的当场状态，而 {@code ScopeMaskRenderer.renderAtPhaseBoundary()}
     * 在 {@code finally} 里无条件清空几何（防掩码粘住），清空点在 {@code executeSolid}
     * <b>之前</b>、本类的绘制点在其<b>之后</b> ⇒ {@code isEmpty()} 恒 true ⇒
     * 判定恒 false ⇒ 从未裁过。AtDraw 变体改问 {@code ScopeMaskRenderer} 的帧快照
     * （掩码画成那一刻记下的 {@code isViewmodelClipEnabled}），其余闸门逐条相同。
     * 姊妹线（26.2 Neo）同架构同移植同病，同法同修。</p>
     *
     * <p>光影下不走本管线（useRenderTypeRoute 走 RenderType 路线），那一侧由
     * clipForViewmodel 替换 renderType 覆盖（见 drawViaRenderTypeCore）。</p>
     */
    private static final RenderPipeline LIT_CLIPPED_PIPELINE = RenderPipeline.builder(RenderPipelines.MATRICES_FOG_SNIPPET)
            .withLocation(Identifier.fromNamespaceAndPath(GunMod.MOD_ID, "pipeline/mesh_entity_scope_clipped"))
            .withVertexShader(Identifier.fromNamespaceAndPath(GunMod.MOD_ID, "core/scope_body"))
            .withFragmentShader(Identifier.fromNamespaceAndPath(GunMod.MOD_ID, "core/scope_body"))
            .withShaderDefine("ALPHA_CUTOUT", 0.1F)
            .withShaderDefine("NO_OVERLAY")
            .withShaderDefine("NO_CARDINAL_LIGHTING")
            .withShaderDefine("SCOPE_MASK")
            .withBindGroupLayout(BindGroupLayouts.SAMPLER0)
            .withBindGroupLayout(BindGroupLayouts.SAMPLER2)
            .withBindGroupLayout(com.tacz.guns.client.render.scope.ScopeBodyRenderTypes.maskSamplerLayout())
            .withCull(false)
            .withVertexBinding(0, DefaultVertexFormat.ENTITY)
            .withPrimitiveTopology(PrimitiveTopology.QUADS)
            .withDepthStencilState(DepthStencilState.DEFAULT)
            .withColorTargetState(ColorTargetState.DEFAULT)
            .build();

    /** 一根骨骼烘出的常驻 VBO。顶点是骨骼本地坐标，light 已按量化档烘进 UV2。 */
    public static final class BakedBone {
        public final GpuBuffer vertexBuffer;
        public final int indexCount;

        BakedBone(GpuBuffer vertexBuffer, int indexCount) {
            this.vertexBuffer = vertexBuffer;
            this.indexCount = indexCount;
        }

        public void close() {
            vertexBuffer.close();
        }
    }

    public record DrawEntry(Matrix4f model, Identifier texture, BakedBone bone) {
    }

    /**
     * 「镜内裁剪真的生效了」的一次性播报。
     *
     * <p>为什么值得单独一行：这条判据曾经<b>恒 false</b>（判定时机在几何被清空之后），
     * 而「没裁」在画面上极难与「镜内画面本来就不含视模」区分 —— 二次渲染那一遍
     * 渲染的是不含视模的整幅世界，枪身在镜内「消失」看着正像裁掉了。有了这一行，
     * 「裁剪是否生效」在日志里就是直接事实，不必靠观感反推。</p>
     */
    private static boolean loggedOcularClipActive = false;

    private static void logOcularClipActiveOnce(String route) {
        if (!loggedOcularClipActive) {
            loggedOcularClipActive = true;
            LOGGER.info("[TacZMeshLoader] GPU hand mesh pass: ocular clip ACTIVE ({} route) - the "
                    + "draw-time gate read ScopeMaskRenderer's per-frame viewmodel-clip snapshot, so "
                    + "in-lens mesh gun pixels are discarded like the cube gun body. (logged once)", route);
        }
    }

    /** 仅第一人称手部。世界/GUI 禁止写入。 */
    private static final List<DrawEntry> HAND_DRAWS = new ArrayList<>();

    /**
     * 世界语境（第三人称/掉落物/展示框/展示台）的登记表。
     *
     * <p>与关 PR 的全局 WORLD_DRAWS 表不同名同义但<b>约束完全不同</b>——泄漏靠
     * 提交侧闸门（{@link #shouldSubmitGpuWorld}）从源头掐死：GUI 语境、Screen
     * 提取窗口、手部 pass、阴影 pass 的提交一概进不来。消费侧只认世界帧图那一次
     * {@code executeSolid}（非手部、非阴影、在 {@code LevelRenderer#render}
     * 括号内），并且 {@link #beginFrame} 每帧清空 —— 任何一帧内没被消费的残留
     * 都活不过下一帧。</p>
     *
     * <p><b>镜内那一遍（PIP 二次渲染）也在这张表上，各遍各自一份</b>：26.2 的
     * extract 阶段产出的是<b>提交节点</b>，而「把节点画出来」那一步在每一遍
     * {@code LevelRenderer#render} 里各跑一次（枪模的 submit 就在那一步里，
     * 2026-09-02 用户实机日志证实）—— 所以镜内那遍与主画面那遍<b>各自登记、
     * 各自画、画完即清</b>。见 {@link #shouldSubmitGpuWorld} 与
     * {@link #renderWorldAfterSolid}。</p>
     */
    private static final List<DrawEntry> WORLD_DRAWS = new ArrayList<>();

    /**
     * 延迟释放池：世界烘焙缓存（LRU）被逐出/失效的 VBO 先进这里，
     * 下一帧 {@link #beginFrame} 才真正 close。
     *
     * <p>为什么不能当场 close：同一帧内两个掉落物共享同一个模型实例，
     * 甲的 submit 已把某档光照的 VBO 登记进 {@link #WORLD_DRAWS}，
     * 乙的 submit 触发 LRU 逐出同一档 —— 当场 close 的话，
     * 帧末绘制会引用已销毁的 buffer。绘制永远发生在本帧提交之后、
     * 下一帧 beginFrame 之前，所以「下一帧再关」是最小充分延迟。</p>
     */
    private static final List<BakedBone> DEFERRED_RELEASE = new ArrayList<>();

    private static boolean loggedFirstDraw = false;
    /** 世界表在<b>自定义 pass</b>（无光影/强制自定义）上的首画；与手部的首画各记一次。 */
    private static boolean loggedFirstWorldDrawCustomPass = false;
    private static boolean loggedFirstWorldDraw = false;
    /**
     * 镜内那一遍（PIP 二次渲染）首次「提交 + 绘制」世界表时记一条 info。
     *
     * <p>用途是把「镜内到底有没有走 GPU 烘焙」从<b>靠帧率反推</b>变成日志里的
     * 一条事实（用户 2026-09-01 的回报只能靠帧率变化倒推）。1.21.11 的
     * {@code 237dc153} 与 26.1.2 的 {@code db360639} 有同名日志，本行是它的
     * 26.2 版。</p>
     */
    private static boolean loggedScopeWorldDraw = false;
    /**
     * 首次发现「世界 mesh 提交也发生在镜内那一遍」时记一条 info。
     *
     * <p>这行是 2026-09-02 推翻旧结论（「世界提交只在 extract 阶段发生一次」）的
     * 那条实机证据的常驻版本：它证明 26.2 的每一遍 {@code LevelRenderer#render}
     * 都会把本帧提交节点重画一次，因此镜内那遍必须自己登记、自己画、画完即清。</p>
     */
    private static boolean loggedScopeWorldSubmitInsideScopePass = false;
    private static boolean loggedBakeBudget = false;
    private static boolean loggedFirstIrisDraw = false;
    /**
     * 分表禁用（下游审查 A2 采纳）：手部与世界各自独立降级 ——
     * 世界路径出异常不连坐已实机 PASS 的手部路径，反之亦然。
     * <b>只改内存标志，绝不回写配置文件</b>：渲染线程 set() 会把 ForgeConfig
     * spec 弄 dirty 触发磁盘写，且重启后仍是关的（用户得去 TOML 里找回来）。
     */
    private static boolean gpuDisabledThisSession = false;
    private static boolean gpuWorldDisabledThisSession = false;
    private static boolean lightmapUnavailable;
    /**
     * 本帧已画过。Iris 的 HandRenderer 一帧跑两次 renderAllFeatures
     * （solid 与 translucent，两次都会重新 submit），不挡的话同一批骨骼
     * 会被画两遍 —— 不透明几何画两遍视觉无差但白付一倍顶点成本。
     */
    private static boolean drawnThisFrame = false;
    /** 世界表同款「一帧一画」闸门（Iris 一帧两次 renderAllFeatures 的重复消费防线）。 */
    private static boolean worldDrawnThisFrame = false;
    /** 本帧已执行的世界烘焙次数（额度见 {@link #tryReserveBake}）。 */
    private static int bakesThisFrame = 0;
    /**
     * 烘焙世代号：光影包开关每翻转一次 +1（{@link #beginFrame} 逐帧检测）。
     *
     * <p>烘焙产物依赖当时的光影状态——Iris 激活时会扩展实体顶点格式
     * （附加属性、stride 变化），经 {@code BufferBuilder} 写出的常驻 VBO
     * 布局随之不同；切换光影后用新管线按新 stride 解读旧 buffer，
     * 属性错位表现为<b>模型拉伸</b>（用户实测：站着不动开关光影必现，
     * 光照跨档触发重烘后“自愈”）。持有烘焙缓存的模型在 submit 时比对
     * 世代号，不匹配立即重烘——不受光照档节流约束。</p>
     */
    private static int bakeGeneration = 0;
    private static boolean lastShaderPackState = false;
    /** ENTITY 顶点格式的字节 stride 哨兵（A5：光影开关之外的格式变化也要触发整代失效）。 */
    private static int lastEntityStride = -1;

    private PolyMeshGpuRenderer() {
    }

    /**
     * poly-mesh 管线预热（同 {@code ScopeBodyRenderTypes#prewarmCompiledPipelines}，
     * 见 {@link com.tacz.guns.client.render.scope.ScopePipelinePrewarm} 类注释
     * 2026-09-20 光影开镜崩溃一案）。
     */
    public static void prewarmCompiledPipelines() {
        com.tacz.guns.client.render.scope.ScopePipelinePrewarm.touch(LIT_PIPELINE);
        com.tacz.guns.client.render.scope.ScopePipelinePrewarm.touch(EMISSIVE_PIPELINE);
        com.tacz.guns.client.render.scope.ScopePipelinePrewarm.touch(LIT_CLIPPED_PIPELINE);
    }

    /**
     * 当前这次 submit 是否该走 GPU。必须同时满足：
     * <ul>
     *   <li>配置打开且本会话未因异常关闭；</li>
     *   <li>光影包未启用（或实验开关强开）；</li>
     *   <li><b>现在就在手部 pass 里</b>——用 {@code ScopeMaskRenderer.isInHandPass()}，
     *       而不是 {@code transformType.firstPerson()}。后者对「用第一人称上下文
     *       画 GUI」这类路径也会为 true，正是关 PR WORLD_DRAWS 泄漏的入口。</li>
     * </ul>
     */
    public static boolean shouldSubmitGpu() {
        if (!isGpuPathUsable()) {
            return false;
        }
        return ScopeMaskRenderer.isInHandPass();
    }

    /**
     * 当前这次<b>世界语境</b> submit 是否该走 GPU（登记进 {@link #WORLD_DRAWS}）。
     *
     * <p>提交侧闸门 —— 关 PR 世界表泄漏的每个入口都在这里逐个封死：</p>
     * <ul>
     *   <li>配置 {@code MeshGpuWorld} 打开、GPU 路径本会话可用；</li>
     *   <li><b>不在</b>手部 pass（手部有自己的表；这里进来的只能是世界提取阶段）；</li>
     *   <li><b>不在</b> Screen 提取窗口 —— {@link ScreenRenderTracker} 精确框住
     *       {@code Screen} 的 extract 阶段，背包人偶/枪匠桌预览这类 GUI 内嵌 3D
     *       的 submit 全落在这个窗口里；它们的 pose 是 GUI 投影，落进世界表就是
     *       关 PR 的「枪画进世界」事故。这里保留 Screen 的精确提取窗口；
     *       延迟 PIP 预览另由物品语境的 {@code RenderDistance.isGuiRender()}
     *       显式作用域拦截，不再依赖会影响世界提取的 100ms 时间窗；</li>
     *   <li><b>允许</b>镜内那一遍（PIP 二次渲染）—— 这条闸门在 2026-09-02 被
     *       <b>实机日志推翻后删除</b>。原以为「世界提交只发生在 extract 阶段、
     *       镜内那遍只是重画同一批节点」，但用户实机 latest.log 打出了本类自己的
     *       哨兵行（{@code A world mesh submit was attempted inside the scope PIP
     *       re-render pass}）：<b>镜内那遍确实在重新提交世界 mesh 枪</b>。
     *       机理（与本仓既有取证一致，此前被我读反）：extract 阶段产出的是
     *       <b>提交节点</b>（{@code SubmitNodeStorage} 里的 {@code Submit} +
     *       {@code ItemStackRenderState}/{@code GunModelSubmit} 载荷，见
     *       {@code SCOPE_PIP_FPS_DECAY_INVESTIGATION_2026_08_29.md} §4.5 的
     *       VisualVM 指纹），而<b>把节点画出来的那一步在每一遍 render 里各跑一次</b>
     *       —— 枪模的 {@code submit}（也就是本方法的调用点）就在那一步里。
     *       于是在这里拒收 ⇒ 镜内那遍只能回 collector + 顶点预算 ⇒
     *       超过 {@code MeshWorldMaxVertices} 的高模枪被打成裸立方体，而主画面
     *       那遍照常 GPU 烘焙 —— 正是用户回报的「镜内不烘焙、退镜/关二次渲染
     *       就正常」。与 1.21.11 {@code 237dc153} / 26.1.2 {@code db360639}
     *       同因同修。消费侧（{@link #renderWorldAfterSolid}）同步改为
     *       「镜内那遍画完即清表」；</li>
     *   <li><b>不在</b>阴影 pass —— Iris 阴影遍的投影/MV 是太阳视角，
     *       登记进主视角的表必然画错；{@code MeshPolyInShadow=false} 时提交
     *       在 {@code PolyRenderPolicy} 就被拦了，这里是 true 时的第二道保险。</li>
     * </ul>
     */
    public static boolean shouldSubmitGpuWorld() {
        if (!isGpuPathUsable() || gpuWorldDisabledThisSession || !MeshyConfig.GPU_WORLD.get()) {
            return false;
        }
        if (ScopeMaskRenderer.isInHandPass()) {
            return false;
        }
        if (ScreenRenderTracker.isExtractingScreen()) {
            return false;
        }
        // 【2026-09-02 实机推翻后删除的闸门】这里曾按 isInsideScopeLevelRender() 拒收，
        // 理由是「世界提交只发生在 extract 阶段、镜内那遍不会重新提交」。用户实机
        // latest.log 打印出了本类自己的哨兵行，证明【镜内那遍确实会重新提交】：
        // 26.2 的 extract 阶段产出的是提交节点（SubmitNodeStorage 里的 Submit +
        // ItemStackRenderState/GunModelSubmit 载荷），而「把节点画出来」那一步在
        // 每一遍 LevelRenderer#render 里各跑一次，枪模的 submit 就在那一步里。
        // 拒收等于把镜内那遍打回 collector + 顶点预算 ⇒ 超过 MeshWorldMaxVertices
        // 的高模枪在镜内退化成裸立方体（用户回报的症状），而主画面那遍照常 GPU 烘焙。
        // 与 1.21.11 237dc153 / 26.1.2 db360639 同因同修。配套的消费侧改动
        // （镜内那遍画完即清表）见 renderWorldAfterSolid。
        // 下面这段 if 只剩播报职责：把「本线也是每遍各自提交」这件事记进日志一次。
        if (com.tacz.guns.client.render.scope.ScopePipRenderer.isInsideScopeLevelRender()
                && !loggedScopeWorldSubmitInsideScopePass) {
            loggedScopeWorldSubmitInsideScopePass = true;
            LOGGER.info("[TacZMeshLoader] World mesh submits are produced inside the scope PIP re-render "
                    + "pass on 26.2 too (each LevelRenderer#render pass re-runs the draw step of this "
                    + "frame's submit nodes), so that pass registers and draws its own world entries. "
                    + "(logged once)");
        }
        return !IrisCompat.isRenderShadow();
    }

    public static boolean isGpuPathUsable() {
        if (gpuDisabledThisSession || !MeshyConfig.GPU_BAKING.get()) {
            return false;
        }
        // 光影下 GPU 路径默认【走 vanilla RenderType 管道】而非自定义 pass：
        // RenderType.prepare() + PreparedRenderType.drawFromBuffer() 用的是
        // entityCutout 的 RenderPipeline —— Iris 26.2 的 IrisPipelines 静态表
        // 已内置该管线的映射，且按「绘制时刻 HandRenderer 是否活跃」逐 draw 分派
        // （手部 pass → gbuffers_hand，否则 → gbuffers_entities），Iris 按管线拦截，
        // 枪体因此拿到光影光照。顶点常驻 VBO 不变，每帧仍只写 O(骨骼) 个 DynamicTransforms。
        // MeshGpuUnderShaders=true 时改走自定义 pass（绕开光影管线，无光影光照，
        // 但绘制语义与无光影路径逐位一致 —— 留作排查光影兼容问题的对照组）。
        return true;
    }

    /** 本帧是否该走「vanilla RenderType 管道」变体（光影激活且未强制自定义 pass）。 */
    private static boolean useRenderTypeRoute() {
        return IrisCompat.isUsingRenderPack() && !MeshyConfig.GPU_UNDER_SHADERS.get();
    }

    /**
     * 光照 4 级量化：光照烘在顶点里，逐帧光照变化本会逼着逐帧重烘，
     * 量化 + {@code ensureBaked} 的 1 秒节流把重烘频率压到「跨光照档才发生」。
     */
    public static int quantizeLight(int packedLight) {
        int block = Math.min(15, Math.max(0, (packedLight >> 4) & 0xF));
        int sky = Math.min(15, Math.max(0, (packedLight >>> 20) & 0xF));
        int qb = (block / LIGHT_GRID) * LIGHT_GRID;
        int qs = (sky / LIGHT_GRID) * LIGHT_GRID;
        return LightCoordsUtil.pack(qb, qs);
    }

    public static BakedBone bakeBone(List<PolyMesh> meshes, int lightKey) {
        int vertexCount = 0;
        for (PolyMesh mesh : meshes) {
            vertexCount += mesh.getVertexCount();
        }
        if (vertexCount == 0) {
            return null;
        }
        // ENTITY 格式 stride 36 字节，预留些余量避免 grow。
        long capacity = vertexCount * 48L + 1024L;
        ByteBufferBuilder scratch = new ByteBufferBuilder((int) Math.min(capacity, Integer.MAX_VALUE));
        BufferBuilder builder = new BufferBuilder(scratch, PrimitiveTopology.QUADS, DefaultVertexFormat.ENTITY);
        for (PolyMesh mesh : meshes) {
            mesh.writeRaw(builder, lightKey);
        }
        MeshData meshData = builder.build();
        if (meshData == null) {
            scratch.close();
            return null;
        }
        try (meshData) {
            GpuBuffer vertexBuffer = RenderSystem.getDevice().createBuffer(
                    () -> "tacz_mesh_bone", GpuBuffer.USAGE_VERTEX, meshData.vertexBuffer());
            return new BakedBone(vertexBuffer, meshData.drawState().indexCount());
        } catch (Exception e) {
            LOGGER.error("[TacZMeshLoader] Failed to bake bone geometry", e);
            return null;
        } finally {
            scratch.close();
        }
    }

    /** 已在 pass 外触碰过（= 已完成懒加载上传）的贴图 id。资源重载时纹理对象重建，这里也一并清空。 */
    private static final java.util.Set<Identifier> TOUCHED_TEXTURES = new java.util.HashSet<>();

    /**
     * 【2026-09-21 实机日志】在<b>提交时刻</b>（pass 尚未打开）把贴图摸一遍，触发懒加载上传。
     *
     * <p>26.3 起两张表的消费点都身处 vanilla/Iris 已打开的 render pass 内部（复用 externalPass），
     * 而 {@code RenderType.prepare()} → {@code RenderSetup.prepareTextures} →
     * {@code TextureManager.getTexture} 对未加载贴图会走 {@code registerAndLoad} →
     * {@code writeToTexture} —— «pass 开着不许发其他命令» ⇒
     * {@code IllegalStateException: Close the existing render pass before performing additional commands}
     * ⇒ 首帧即 "GPU hand mesh pass failed; falling back to collector path for this session"
     * （用户 latest.log 00:52:39，kar98un 全 GPU 提交、没有 collector 兄弟先去请求贴图）。
     * 上一版消费点在 renderItemInHand RETURN（pass 已关）所以没暴露；drawList 那一路的
     * resolveTextureView 早就为此写在 pass 外，但如今整个方法都在 pass 里，同样失效。
     * 提交阶段（submitHandsWithItems / 实体 submit）在 createRenderPass 之前，是安全点。</p>
     */
    public static void touchTexture(Identifier texture) {
        if (texture == null || !TOUCHED_TEXTURES.add(texture)) {
            return;
        }
        try {
            Minecraft.getInstance().getTextureManager().getTexture(texture);
        } catch (Exception e) {
            TOUCHED_TEXTURES.remove(texture);
            if (LOGGED_TEXTURE_FAILURES.add(texture)) {
                LOGGER.error("[TacZMeshLoader] Failed to preload texture {} at submit time (logged once)", texture, e);
            }
        }
    }

    /** 资源重载后纹理对象全部重建，触碰缓存必须失效。 */
    public static void onResourceReload() {
        TOUCHED_TEXTURES.clear();
    }

    public static void submitBone(Matrix4f bonePose, Identifier texture, BakedBone bone) {
        if (bone == null) {
            return;
        }
        touchTexture(texture);
        HAND_DRAWS.add(new DrawEntry(new Matrix4f(bonePose), texture, bone));
    }

    /** 世界语境版本：调用方必须已通过 {@link #shouldSubmitGpuWorld} 闸门。 */
    public static void submitBoneWorld(Matrix4f bonePose, Identifier texture, BakedBone bone) {
        if (bone == null) {
            return;
        }
        touchTexture(texture);
        WORLD_DRAWS.add(new DrawEntry(new Matrix4f(bonePose), texture, bone));
    }

    /**
     * 把一个被 LRU 逐出/失效的烘焙骨骼交给延迟释放池（下一帧才 close）。
     * 见 {@link #DEFERRED_RELEASE} 的注释 —— 本帧可能已有 DrawEntry 引用它。
     */
    public static void releaseDeferred(BakedBone bone) {
        if (bone != null) {
            DEFERRED_RELEASE.add(bone);
        }
    }

    /** 挂在 {@code GameRenderer#extract} HEAD（与 ScopeMaskRenderer.beginFrame 同点）。 */
    public static void beginFrame() {
        boolean shaders = IrisCompat.isUsingRenderPack();
        if (shaders != lastShaderPackState) {
            lastShaderPackState = shaders;
            bakeGeneration++;
            LOGGER.info("[TacZMeshLoader] Shader pack state changed (active={}); mesh bake generation -> {}",
                    shaders, bakeGeneration);
        }
        // 【A5 · 第二道格式哨兵】世代号原来只认光影开关翻转；若有别的 mod 也
        // 改写 ENTITY 顶点格式（stride 变化），旧 VBO 会被按新 stride 解读
        // （= 模型拉伸）。逐帧比对格式字节数，变了立刻整代失效。
        int stride = DefaultVertexFormat.ENTITY.getVertexSize();
        if (stride != lastEntityStride) {
            if (lastEntityStride != -1) {
                bakeGeneration++;
                LOGGER.info("[TacZMeshLoader] ENTITY vertex format stride changed ({} -> {}); "
                        + "mesh bake generation -> {}", lastEntityStride, stride, bakeGeneration);
            }
            lastEntityStride = stride;
        }
        HAND_DRAWS.clear();
        WORLD_DRAWS.clear();
        drawnThisFrame = false;
        worldDrawnThisFrame = false;
        bakesThisFrame = 0;
        // LevelRendererWorldPassMixin 的 RETURN 注入在异常路径不触发，
        // 括号标志可能泄漏 —— 每帧兜底归零。
        insideLevelRender = false;
        if (!DEFERRED_RELEASE.isEmpty()) {
            // 上一帧被逐出的 VBO：绘制已经结束（上一帧帧末），现在关是安全的。
            for (BakedBone bone : DEFERRED_RELEASE) {
                bone.close();
            }
            DEFERRED_RELEASE.clear();
        }
    }

    /**
     * 申请一次「本帧烘焙额度」。
     *
     * <p>病理场景：世界里同帧出现的量化光照档数超过 LRU 容量（比如一排掉落枪
     * 横跨明暗边界），没有额度闸门的话，每帧都会「逐出-重烘」打摆 ——
     * 烘焙风暴比 collector 还慢。额度用完后本帧余下的枪回退 collector，
     * 下一帧额度重置，缓存逐帧收敛到稳态。</p>
     */
    public static boolean tryReserveBake() {
        // 额度与 LRU 容量解耦（下游审查 A6 采纳）：容量是显存语义、额度是
        // 每帧 CPU/上传成本语义，一个旋钮当两个用会让「省显存调容量到 1」
        // 的用户额度仍被顶到 4、想调大额度的用户白花显存撑 LRU。
        if (bakesThisFrame >= MeshyConfig.GPU_BAKE_BUDGET_PER_FRAME.get()) {
            if (!loggedBakeBudget) {
                loggedBakeBudget = true;
                LOGGER.info("[TacZMeshLoader] World bake budget ({} per frame) exhausted; overflow guns use the "
                        + "collector path this frame and converge over the next frames. Raise "
                        + "MeshGpuBakeBudgetPerFrame if this scene is typical for you. (logged once)",
                        MeshyConfig.GPU_BAKE_BUDGET_PER_FRAME.get());
            }
            return false;
        }
        bakesThisFrame++;
        return true;
    }

    /** 当前烘焙世代号。烘焙缓存持有者在 submit 时比对，不匹配须立即重烘。 */
    public static int getBakeGeneration() {
        return bakeGeneration;
    }

    /**
     * 在手部 {@code renderAllFeatures} 的 {@code executeSolid} <b>之后</b>绘制。
     * 世界那次直接清空残留（理论上不应有）。
     *
     * <h2>2026-09-21：消费点从 {@code renderItemInHand} RETURN 搬回 {@code renderAllFeatures} 内部</h2>
     * <p>26.3 首版为了躲「pass 内不许再开 pass」的断言，把本方法挪到了
     * {@code GameRenderer#renderItemInHand} 的 RETURN。那一点<b>两个前提同时失守</b>，
     * 恰好对应用户回报的两个症状：</p>
     * <ol>
     *   <li><b>无光影「只有朝正北才跟手」</b>：renderItemInHand 源码（26.3）
     *       {@code modelViewStack.pushMatrix().mul(viewRotationMatrix)} … renderAllFeatures …
     *       {@code modelViewStack.popMatrix()} —— RETURN 处 MV 栈<b>已经 pop</b>，
     *       两个绘制核心从栈顶取到的 MV_draw 是单位阵，pose_bone 里只剩「相对相机」那层
     *       ⇒ 枪固定在视角空间（yaw=0 即正北时 viewRotation 只剩俯仰，看起来近似正常）。
     *       与 26.2 首版 0ea0fb6 / 世界表挂错 renderLevel 560 是同一个病。</li>
     *   <li><b>光影下第一人称「拉伸成很多片」</b>：Iris 26.3 把 vanilla
     *       {@code submitHandsWithItems} Redirect 成 no-op，手部改由
     *       {@code HandRenderer#renderSolid} 在 {@code LevelRenderer.render} 内部提交+绘制。
     *       我们的 HAND_DRAWS 在那里被登记（{@code isInHandPass} 经 HandRenderer.ACTIVE 为真），
     *       骨骼 VBO 也在那里烘焙 —— 此时 {@code ImmediateState.isRenderingLevel=true}，
     *       {@code MixinBufferBuilder} 把 ENTITY 换成 <b>IrisVertexFormats.ENTITY</b>（更宽 stride）。
     *       而消费却拖到 vanilla renderItemInHand RETURN：已在 LevelRenderer.render 之外，
     *       {@code MixinRenderType#format} 不再扩展 ⇒ 管线按 vanilla 36 字节 stride 解读
     *       Iris 宽格式 VBO ⇒ 正是 docs/MESH_LOADER.md 记录过的「错位 stride ⇒ 模型拉伸」形态；
     *       A5 哨兵测的是 {@code DefaultVertexFormat.ENTITY.getVertexSize()}，Iris 用的是
     *       另一个格式对象，哨兵不响。HandRenderer 也已非活跃，管线还会落到 entities 而非 hand。</li>
     * </ol>
     * <p>正确的点是 {@link FeatureRenderDispatcher#renderAllFeatures} 里 {@code executeSolid}
     * 之后：vanilla 与 Iris HandRenderer 都在各自的 push/pop 之间调用它（MV 栈顶=手部 MV），
     * Iris 下它还在 LevelRenderer.render 括号内（格式一致、HAND program 生效），
     * 与 26.2 的注入点语义完全同构；pass 由形参传入，直接复用，不再自开。</p>
     *
     * @param externalPass {@code renderAllFeatures} 正在录制的 pass（vanilla "Item in hand" /
     *                     Iris HandRenderer "Terrain"）；为 null 时自开（仅兜底）。
     */
    public static void renderAfterSolid(@Nullable RenderPass externalPass) {
        // 【PIP 二次渲染 × 光影 —— 必须最先挡】Iris 把手部渲染搬进
        // LevelRenderer.render 内部，于是镜内那一遍也有自己的手部 pass，
        // 本方法会先于主画面那一遍被调到。不挡的话：
        //   1. 镜内那一遍把 HAND_DRAWS 消费掉并置 drawnThisFrame=true；
        //   2. 主画面那一遍重新 submit 的条目被 drawnThisFrame 闸门拦下；
        //   ⇒ 主画面上 mesh 枪件整个消失（只在开镜 + ScopePipRerender + 光影时触发）。
        // 这里清空本遍的提交、不画也不占用 drawnThisFrame —— 主画面那一遍
        // 会重新 submit 一份并正常绘制。镜内内容不受损：合成只取镜片孔径内
        // 的像素，孔径里本来就该是干净的世界画面，不该有枪件。
        //
        if (com.tacz.guns.client.render.scope.ScopePipRenderer.isInsideScopeLevelRender()) {
            HAND_DRAWS.clear();
            return;
        }
        if (IrisCompat.isRenderShadow()) {
            // Iris ShadowRenderer 也调 renderAllFeatures（26.3 ShadowRenderer:603）：
            // 阴影遍不画、也不清表（与世界表同一处理）。
            return;
        }
        if (!ScopeMaskRenderer.isInHandPass()) {
            // 非手部的 renderAllFeatures：GUI 图集（GuiItemAtlas /
            // PictureInPictureRenderer）或 renderLevel 偏移 560 的收尾调用。
            // 世界表【不在这里】消费 —— MV-PROBE v2 字节码取证：26.2 的世界
            // 实体 pass 根本不经过 renderAllFeatures（LevelRenderer.render 的
            // 帧图 lambda 直调 PreparedFrame.executeSolid，lambda$addMainPass$0
            // 偏移 177），而 renderLevel 560 处 MV 栈已 popMatrix 回单位阵
            // （LevelRenderer.render 内 30-45 push+mul(viewRotation)、591 pop、
            // 560 在 render 返回之后）—— 首版世界烘焙就是在这里被消费的，
            // 单位阵 MV = 丢相机旋转层 = 「枪固定在视角空间」（实测症状，
            // 与第一人称 0ea0fb6 丢 MV_draw 是同一个病）。
            // 世界的正确消费点在 renderWorldAfterSolid
            // （LevelRendererWorldPassMixin 的 LevelRenderer#executeSolid RETURN，MV 栈顶=viewRotation）。
            HAND_DRAWS.clear();
            return;
        }
        if (HAND_DRAWS.isEmpty()) {
            return;
        }
        // 【A1 · 渲染目标覆盖防御 —— 26.3 已无对应物，故删除】
        // 26.2 这里检查 RenderSystem.outputColorTextureOverride：那是个全局量，
        // 别的 mod 设上它就能把后续绘制重定向到未知离屏 target，我们带着它画
        // 等于把枪画丢。26.3 把 output{Color,Depth}TextureOverride 整对移除，
        // 改成「谁绘制谁开 RenderPass，并在 createRenderPass 时显式指定附件」
        // —— 我们的 drawList 正是这么做的（附件取自 mainRenderTarget），
        // 不存在被全局量悄悄改向的通道，这道闸门也就没有可表达的形式了。
        // 这是【该防御在新架构下不再需要】，不是把它绕过去：重定向的机制本身没了。
        if (drawnThisFrame) {
            // Iris 第二次手部 pass（renderTranslucent）的重复 submit：跳过。
            HAND_DRAWS.clear();
            return;
        }
        try {
            if (useRenderTypeRoute()) {
                drawListViaRenderType(HAND_DRAWS, externalPass);
            } else {
                drawList(HAND_DRAWS, externalPass);
            }
            drawnThisFrame = true;
        } catch (Exception | LinkageError e) {
            // LinkageError 也要接（下游审查 A3 采纳）：渲染路径上最常见的失败
            // 恰是链接类 —— Iris/Sodium 升级后签名变了抛 NoSuchMethodError，
            // 那是 Error 不是 Exception，漏接 = 崩游戏而不是回退 collector。
            // 只置内存标志、不回写配置（A2，理由见字段注释）。
            LOGGER.error("[TacZMeshLoader] GPU hand mesh pass failed; falling back to collector path for this session.", e);
            gpuDisabledThisSession = true;
        } finally {
            HAND_DRAWS.clear();
        }
    }

    /**
     * 「此刻在不在 LevelRenderer.render 里」—— 世界消费点的调用者判据，
     * 由 {@code LevelRendererWorldPassMixin} 在 render 的 HEAD/RETURN 置位。
     * RETURN 在异常路径不触发（镜内那遍的失败被上层捕获），
     * {@link #beginFrame} 每帧兜底归零。
     */
    private static boolean insideLevelRender = false;

    public static void setInsideLevelRender(boolean value) {
        insideLevelRender = value;
    }

    /**
     * 世界 poly_mesh GPU 表的消费点。挂在 {@code PreparedFrame.executeSolid}
     * 的 RETURN（{@code LevelRendererWorldPassMixin}）。
     *
     * <h2>为什么是这里（MV-PROBE v2 字节码取证，minecraft-merged-26.2）</h2>
     * <ul>
     *   <li>26.2 世界实体 pass = {@code LevelRenderer.render} 帧图的
     *       {@code lambda$addMainPass$0} <b>直调</b> executeSolid（偏移 177），
     *       不经过 renderAllFeatures —— 首版挂错了地方；</li>
     *   <li>{@code LevelRenderer.render} 开头（30-45）
     *       {@code getModelViewStack().pushMatrix(); mul(viewRotation)}，
     *       帧图执行（572）在 popMatrix（591）之前 ——
     *       <b>本方法执行时 MV 栈顶恰好是 viewRotation</b>，
     *       两个绘制核心（drawList / drawViaRenderTypeCore）从栈顶取 MV_draw
     *       的既有逻辑在这里天然正确，与手部 pass 完全同构。</li>
     * </ul>
     *
     * <h2>executeSolid 的四类调用者怎么分流</h2>
     * <ul>
     *   <li><b>手部 renderAllFeatures</b>（vanilla renderItemInHand 185 /
     *       Iris HandRenderer）：{@code isInHandPass} 拒收 —— 手部有自己的表；</li>
     *   <li><b>GUI renderAllFeatures</b>（GuiItemAtlas /
     *       PictureInPictureRenderer / renderLevel 560 的收尾调用）：
     *       {@code insideLevelRender=false} 拒收；</li>
     *   <li><b>镜内那遍</b>（我们自己驱动的 levelRenderer.render，也在括号内）：
     *       <b>画完即清表</b>，但<b>不占</b> {@code worldDrawnThisFrame}
     *       （那是主世界遍的重复消费防线，两遍是各自独立的提交/消费）。
     *       无光影时 mainRenderTarget() 已重定向到 pip target、MV 栈顶是镜内
     *       那遍自己 push 的 viewRotation（同一个 render 方法、同一段字节码）
     *       —— 语义自动正确。
     *
     *       <p><b>为什么是「画完即清」（2026-09-02 实机改判，与 1.21.11
     *       {@code 237dc153} / 26.1.2 {@code db360639} 同形）</b>：本线曾按
     *       「WORLD_DRAWS 在 extract 阶段登记、每帧只一份」处理成「画而不清」，
     *       并由用户实机 latest.log 推翻 —— 镜内那遍<b>确实重新提交</b>了世界
     *       mesh 枪（哨兵行打印），因为 26.2 的 extract 产出的是<b>提交节点</b>
     *       （{@code SubmitNodeStorage}，节点里挂着 {@code ItemStackRenderState} /
     *       {@code GunModelSubmit} 载荷），而「把节点画出来」那一步在<b>每一遍</b>
     *       {@code LevelRenderer#render} 里各跑一次，枪模的 submit 就在那一步里。
     *       所以镜内那遍有<b>自己的一份表</b>：不清的话主画面那遍会把镜内那次
     *       登记的条目再叠画一遍（白付一倍顶点开销，半透明骨骼还会叠加加倍），
     *       而主画面那遍本来就会重新登记一份全新的。
     *       {@code SimpleFeatureRenderPhaseMixin} 与本条并不矛盾：它保住的是
     *       <b>节点</b>（主遍还要再画一次同一批节点），不是我们的绘制表。
     *       详见 {@code docs/MESH_LOADER.md} §5.2-bis 第 13 项。</p></li>
     *   <li><b>主世界帧图</b>：消费 + 置帧标志 + 清表。</li>
     * </ul>
     *
     * <p>阴影 pass（Iris 有自己的渲染循环，理论到不了这里）：只跳过、
     * <b>不清表</b> —— 它若真跑到，也发生在主 gbuffers 遍之前，
     * 清表等于把主画面的条目扔了。</p>
     *
     * <p>时机安全性：executeSolid 内部逐 phase 开/关各自的 render pass，
     * RETURN 处不在任何 pass 内，createRenderPass 断言安全；
     * 立方体/地形深度已就绪，GPU poly 同一张 depth view 深度测试即正确遮挡。</p>
     */
    /**
     * @param externalPass 26.3 起由调用方（{@code LevelRenderer#executeSolid}）
     *                     传入它正在录制的那个 pass；绘制直接录进去，不再自开。
     */
    public static void renderWorldAfterSolid(@Nullable RenderPass externalPass) {
        if (!insideLevelRender) {
            return;
        }
        if (ScopeMaskRenderer.isInHandPass()) {
            // Iris 把手部 renderAllFeatures 搬进 LevelRenderer.render 内部，
            // 括号内也可能出现手部的 executeSolid —— 那是手部表的事，这里不碰。
            return;
        }
        if (IrisCompat.isRenderShadow()) {
            return;
        }
        if (WORLD_DRAWS.isEmpty()) {
            return;
        }
        // 【A1 · 同上，26.3 无对应物】26.2 这里检查 outputColorTextureOverride
        // 以躲开「别的 mod 注入的离屏遍」。26.3 移除了这对全局量（附件改为
        // createRenderPass 显式传入），离屏重定向这条通道不复存在。
        boolean inScopePass = com.tacz.guns.client.render.scope.ScopePipRenderer.isInsideScopeLevelRender();
        if (!inScopePass && worldDrawnThisFrame) {
            // 主世界重复消费（防御性；正常一帧只有一次主世界帧图）。
            WORLD_DRAWS.clear();
            return;
        }
        try {
            if (useRenderTypeRoute()) {
                drawWorldListViaRenderType(WORLD_DRAWS, externalPass);
            } else {
                drawList(WORLD_DRAWS, externalPass);
            }
            if (!inScopePass) {
                worldDrawnThisFrame = true;
            } else if (!loggedScopeWorldDraw) {
                // 这条 log-once 是「镜内确实走了 GPU 烘焙」的硬证据 ——
                // 用户此前只能靠帧率变化反推（2026-09-01 回报）。
                loggedScopeWorldDraw = true;
                LOGGER.info("[TacZMeshLoader] GPU world mesh pass active inside the scope PIP re-render pass: "
                                + "drew {} world entries submitted by this pass, then cleared the table so the "
                                + "main pass registers and draws its own. (logged once)",
                        WORLD_DRAWS.size());
            }
            // 两遍各自提交 ⇒ 两遍各自消费：画完即清。镜内那遍若不清，主画面那遍会把
            // 镜内那次登记的条目再叠画一遍（白付一倍顶点开销，半透明骨骼还会加倍）。
            WORLD_DRAWS.clear();
        } catch (Exception | LinkageError e) {
            // 分表禁用（A2）：世界路径失败只关世界闸，不连坐手部；
            // 不回写配置；LinkageError 一并接住（A3）。
            LOGGER.error("[TacZMeshLoader] GPU world mesh pass failed; disabling the world GPU path for this session "
                    + "(first-person GPU baking unaffected).", e);
            gpuWorldDisabledThisSession = true;
            WORLD_DRAWS.clear();
        }
    }

    /**
     * 【光影路径】vanilla RenderType 管道变体：常驻 VBO + 官方 prepare()/drawFromBuffer。
     *
     * <h2>为什么这条路在 Iris 下能拿到光影光照</h2>
     * Iris 按 {@code RenderPipeline} 对象拦截绘制：vanilla ENTITY_CUTOUT 在 Iris 26.2
     * 的 {@code IrisPipelines} 静态表里预注册为 {@code getCutout(p)}，手部 pass 内
     * 逐 draw 分派到 gbuffers_hand（抛壳/火光用同一条管线提交，光影下渲染正确）。
     * 这里用 {@code RenderTypes.entityCutout} —— 管线正是那条 ENTITY_CUTOUT，
     * Iris 对它的接管方式与 vanilla 立方体/collector poly 完全一致。
     * （早前这里还会先调 {@code IrisCompat.assignCommonEntityPipelinesToHandIfNeeded()}，
     * 对已预注册的管线那是 no-op，已移除。）
     *
     * <h2>每骨骼矩阵怎么进去（字节码依据：RenderType.prepare() 偏移 55-58）</h2>
     * prepare() 内部 {@code getModelViewMatrixCopy() -> writeDynamicTransforms(mv)}
     * —— 从 ModelView 栈顶取矩阵。所以把 {@code MV_hand × pose_bone} 压栈 →
     * prepare() → 弹栈，每骨骼得到一份独立的 DynamicTransforms 切片，
     * 顶点仍留在骨骼本地系的常驻 VBO 里，零 CPU 变换。
     *
     * <p><b>26.3 的参数形态</b>：{@code drawFromBuffer} 由「六个散参」改为
     * {@code drawFromBuffer(StagedVertexBuffer.ExecuteInfo, RenderPass)}，
     * 且<b>不再自己开 render pass</b>（调用方给）。ExecuteInfo 是 public record
     * {@code (vertexBuffer, customIndexBuffer, indexType, baseVertex, firstIndex,
     * indexCount, topology)} —— 与旧散参逐个对应，语义不变；我们显式传
     * {@code customIndexBuffer = indices.getBuffer(indexCount)} 而不是留 null，
     * 因为 record 的 {@code indexBuffer()} 回退分支调的是无参
     * {@code getBuffer()}，不会为我们的索引数扩容。</p>
     *
     * <h2>视觉对齐</h2>
     * entityCutout = PER_FACE_LIGHTING + overlay + lightmap，与 collector 路径
     * 同一 RenderType —— 无光影时两条路视觉逐位一致；顶点里 UV1=NO_OVERLAY、
     * UV2=量化光照，语义同 collector 写入。
     */
    private static void drawListViaRenderType(List<DrawEntry> draws, @Nullable RenderPass externalPass) {
        // 不再调 IrisCompat.assignCommonEntityPipelinesToHandIfNeeded()：ENTITY_CUTOUT 在
        // Iris 26.2 静态表里本就按「绘制时刻是否在手部 pass」分派到 gbuffers_hand，
        // 那次 assign 对已注册管线是 no-op（抛 already assigned 被吞），见下方
        // drawWorldListViaRenderType 的 javadoc 与 IrisCompat 的说明。
        long totalIndices = drawViaRenderTypeCore(draws, true, externalPass);
        if (!loggedFirstIrisDraw) {
            loggedFirstIrisDraw = true;
            LOGGER.info("[TacZMeshLoader] GPU mesh pass (RenderType route, shader-pack compatible) drew {} bones "
                    + "({} indices) on hand pass.", draws.size(), totalIndices);
        }
    }

    /**
     * 【光影 · 世界 pass】RenderType 管道变体。
     *
     * <h2>「管线被归入 HAND 后世界枪也走 HAND」是误读（下游审查 A4 · 已核实驳回）</h2>
     * Iris 26.2 的 {@code IrisPipelines} 静态表把 vanilla ENTITY_CUTOUT 映射到
     * {@code getCutout(p)} —— 一个<b>逐 draw 求值</b>的函数：
     * {@code HandRenderer.INSTANCE.isActive()} 时给 HAND_CUTOUT_DIFFUSE，
     * 否则给 ENTITIES_CUTOUT_DIFFUSE（gbuffers_entities）。分派是按「绘制那一刻
     * 在不在手部」动态判的，不是按管线对象一锤定音。而且
     * {@code IrisPipelines.assignPipeline} 对已在静态表里的管线直接抛
     * "Shader already assigned" —— 我们 IrisCompat 把该异常当成功吞掉，
     * 即那次 assign 对 vanilla 管线本来就是 no-op。世界枪在世界 pass 里
     * 消费（HandRenderer 非活跃）⇒ 必然落 entities 程序。（源码依据：
     * IrisPipelines.java 26.2 分支 assignToMain/getCutout/assignPipeline 三段。）
     *
     * <p>世界 pass 里 ENTITY_CUTOUT 就是 vanilla 世界实体在用的管线，Iris 对它的
     * 默认接管（gbuffers_entities 链路）正是我们想要的。绘制机制（prepare() 压栈取
     * MV × drawFromBuffer）与手部变体完全同构，两层变换定理不区分 pass。</p>
     */
    private static void drawWorldListViaRenderType(List<DrawEntry> draws, @Nullable RenderPass externalPass) {
        long totalIndices = drawViaRenderTypeCore(draws, false, externalPass);
        if (!loggedFirstWorldDraw) {
            loggedFirstWorldDraw = true;
            LOGGER.info("[TacZMeshLoader] GPU world mesh pass (RenderType route) drew {} bones "
                    + "({} indices) on world pass.", draws.size(), totalIndices);
        }
    }

    /**
     * @param handPass 手部表才裁目镜（{@code clipForViewmodel}）；世界表不裁 ——
     *                 世界枪本就该出现在镜内画面里，与 collector 的世界枪一致。
     */
    private static long drawViaRenderTypeCore(List<DrawEntry> draws, boolean handPass,
                                              @Nullable RenderPass externalPass) {
        Matrix4fStack mvStack = RenderSystem.getModelViewStack();

        Map<Identifier, List<DrawEntry>> byTexture = new HashMap<>();
        for (DrawEntry entry : draws) {
            byTexture.computeIfAbsent(entry.texture(), k -> new ArrayList<>()).add(entry);
        }

        // 【26.3 改形 · 两阶段】PreparedRenderType.drawFromBuffer 不再自己开
        // render pass，改成由调用方传入（vanilla RenderTypeFeatureRenderer 就是
        // prepareGroup 在 pass 外、executeGroup 在 pass 内）。我们照抄这个切分：
        //   阶段一（pass 外）：逐骨骼 prepare() —— prepare 内部会解析纹理，
        //       而«pass 开着不许发其他命令»，懒加载上传必须发生在 pass 之前
        //       （drawList 那一路的同款踩坑注释见下方 resolveTextureView 段）。
        //   阶段二（pass 内）：逐骨骼 drawFromBuffer。
        // 两个阶段都要在 push(MV_draw × pose_bone) 的作用域内执行，理由不同：
        //   prepare 期 —— prepare() 自己从 MV 栈顶取矩阵写 DynamicTransforms；
        //   draw   期 —— Iris ExtendedShader 在绘制执行那一刻读 MV 栈顶算
        //                iris_NormalMat（26.3 的 ExtendedShader:220-223 与 26.2
        //                逐字相同，法线病灶依旧存在）。
        // 所以两阶段各自 push/pop 同一个矩阵，而不是「prepare 完就把栈还原」。
        record PreparedDraw(PreparedRenderType prepared, StagedVertexBuffer.ExecuteInfo info, Matrix4f model) {
        }
        List<PreparedDraw> preparedDraws = new ArrayList<>();

        long totalIndices = 0;
        for (Map.Entry<Identifier, List<DrawEntry>> group : byTexture.entrySet()) {
            // 【开镜 mesh 枪身裁剪 · 光影侧】与 collector 枪身完全同一份机制：
            // 掩码就绪时把 entityCutout 换成 scope_body_clipped
            // （= entityCutout 配方 + SCOPE_MASK discard，视觉逐状态一致）。
            // 该管线已由 assignScopePipelineToHand 归入 Iris HAND program，
            // IrisScopeMaskState 对它写 tacz_ScopeMaskMode=1 —— 立方体枪身在
            // 光影下裁剪正确走的就是这条已实证链路，mesh 只是同车。
            // 掩码不就绪/未开镜时原样返回 entityCutout，行为与改动前逐位相同。
            //
            // 【2026-09-02 修复】改用 AtDraw 变体（判据问帧快照而非已被清空的
            // ScopeMaskGeometry），与自定义 pass 那一路同因同修。
            RenderType vanillaType = RenderTypes.entityCutout(group.getKey());
            RenderType renderType = vanillaType;
            if (handPass) {
                renderType = com.tacz.guns.client.render.scope.ScopeBodyRenderTypes
                        .clipForViewmodelAtDraw(vanillaType, group.getKey());
                if (renderType != vanillaType) {
                    logOcularClipActiveOnce("RenderType");
                }
            }
            for (DrawEntry entry : group.getValue()) {
                // MV = MV_draw(栈顶) × pose_bone。压栈让 prepare() 自己取。
                //
                // 【弹栈必须在 drawFromBuffer 之后 —— 法线病灶】首版在 prepare()
                // 后立即弹栈，位置对但光照/反光全错。根因（Iris 26.2
                // ExtendedShader.iris$setupState 源码实读）：
                //
                //   if (normalMat > -1) {
                //       tempF = RenderSystem.getModelViewMatrixCopy()
                //           .invert(tempMatrix4f).transpose3x3(normalMatrix).get(tempF);
                //       IrisRenderSystem.uniformMatrix3fv(normalMat, false, tempF);
                //   }
                //
                // 光影包的 gl_NormalMatrix（被 Iris 改名 iris_NormalMat）不来自
                // prepare() 快照的 DynamicTransforms，而是【绘制执行那一刻】的
                // RenderSystem MV 栈顶的逆转置（iris_ModelViewMatInverse 同源）。
                // 我们的顶点法线是骨骼本地系（writeRaw 裸写），指望这个矩阵补上
                // 全部旋转 —— 弹早了，setupState 读到的栈顶只剩 MV_draw，
                // pose_bone 的旋转层丢失 ⇒ 法线仍朝骨骼本地方向 ⇒ 光影的
                // 平行光/反射按错误法线算 ⇒「反光的光源关系不对」（实测症状）。
                // 位置不受影响：ModelViewMat 走的是 prepare() 快照，早已正确。
                //
                // vanilla 无光影路径不受此病影响：核心 entity shader 的
                // NO_CARDINAL_LIGHTING 分支根本不用法线。
                mvStack.pushMatrix();
                mvStack.mul(entry.model());
                try {
                    PreparedRenderType prepared = renderType.prepare();
                    RenderSystem.AutoStorageIndexBuffer indices =
                            RenderSystem.getSequentialBuffer(PrimitiveTopology.QUADS);
                    GpuBuffer indexBuffer = indices.getBuffer(entry.bone().indexCount);
                    // 参数与 26.2 的六散参逐个对应：baseVertex=0、firstIndex=0、
                    // indexCount=骨骼索引数；topology 与烘焙时的 QUADS 一致。
                    StagedVertexBuffer.ExecuteInfo info = new StagedVertexBuffer.ExecuteInfo(
                            entry.bone().vertexBuffer, indexBuffer, indices.type(),
                            0, 0, entry.bone().indexCount, PrimitiveTopology.QUADS);
                    preparedDraws.add(new PreparedDraw(prepared, info, entry.model()));
                } finally {
                    mvStack.popMatrix();
                }
                totalIndices += entry.bone().indexCount;
            }
        }

        if (preparedDraws.isEmpty()) {
            return 0;
        }

        Minecraft mc = Minecraft.getInstance();
        RenderTarget mainTarget = mc.gameRenderer.mainRenderTarget();
        if (mainTarget == null) {
            return 0;
        }
        GpuTextureView colorView = mainTarget.getColorTextureView();
        GpuTextureView depthView = mainTarget.getDepthTextureView();
        if (colorView == null || depthView == null) {
            return 0;
        }

        // 附件取 mainRenderTarget 的颜色/深度，且两个 Optional 都 empty ——
        // 不清屏、不清深度，与 drawList 那一路完全同款（此前立方体/地形画进去的
        // 深度必须留着，GPU poly 才能被正确遮挡）。Iris 在 26.3 自己的
        // HandRenderer:128 / MixinLevelRenderer:265 也是这一模一样的五参写法，
        // 说明光影激活时按此开 pass 是受支持的用法。
        // 【26.3】externalPass != null 时直接复用调用方那个 pass。
        // 26.3 把 pass 的归属倒置：世界/手部的绘制都发生在 vanilla 已经开好的
        // pass 内部（LevelRenderer:443 的 "Solid"、GameRenderer:401 的
        // "Item in hand"），此时再 createRenderPass 会撞
        // "Close the existing render pass before creating a new one!"。
        // 复用而非另开，附件自然与 vanilla 一致（就是主 target 的颜色+深度），
        // 也省掉一次 pass 切换。
        // 【法线 · 每骨骼强制重 bind】见 IrisGlCommandEncoderMixin#tacz$captureScopeRenderPass：
        // Iris 只在管线切换时重算 iris_NormalMat，同管线连续的骨骼会沿用第一根的法线矩阵
        // ⇒ 光影下「平时法线错、开枪/拉栓插入其他管线的瞬间才对」。绘制期间置位，
        // 让每次 draw 都走 pipeline.bind() → Iris setupState 读到本骨骼的 MV 栈顶。
        forcePipelineRebind = true;
        try {
            if (externalPass != null) {
                for (PreparedDraw draw : preparedDraws) {
                    mvStack.pushMatrix();
                    mvStack.mul(draw.model());
                    try {
                        draw.prepared().drawFromBuffer(draw.info(), externalPass);
                    } finally {
                        mvStack.popMatrix();
                    }
                }
                return totalIndices;
            }

            try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(
                    () -> "tacz_mesh_gpu_rendertype", RenderPassLayouts.COLOR_DEPTH,
                    colorView,
                    Optional.empty(),
                    depthView,
                    OptionalDouble.empty())) {
                for (PreparedDraw draw : preparedDraws) {
                    mvStack.pushMatrix();
                    mvStack.mul(draw.model());
                    try {
                        draw.prepared().drawFromBuffer(draw.info(), pass);
                    } finally {
                        mvStack.popMatrix();
                    }
                }
            }
            return totalIndices;
        } finally {
            forcePipelineRebind = false;
        }
    }

    /** GPU poly（RenderType 路线）逐骨骼绘制期间为 true；由 IrisGlCommandEncoderMixin 读取。 */
    private static boolean forcePipelineRebind = false;

    public static boolean isForcingPipelineRebind() {
        return forcePipelineRebind;
    }

    private static void drawList(List<DrawEntry> draws, @Nullable RenderPass externalPass) {
        Minecraft mc = Minecraft.getInstance();
        RenderTarget mainTarget = mc.gameRenderer.mainRenderTarget();
        if (mainTarget == null) {
            return;
        }
        GpuTextureView colorView = mainTarget.getColorTextureView();
        GpuTextureView depthView = mainTarget.getDepthTextureView();
        if (colorView == null || depthView == null) {
            return;
        }
        GpuTextureView lightmapView = resolveLightmap(mc);
        GpuSampler linearSampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);

        // 【朝向恒北 bug 的修复 · 字节码依据】RenderType.prepare() 偏移 55-58：
        //     getModelViewMatrixCopy() -> writeDynamicTransforms(mv)
        // vanilla 画 collector 提交是【两层】变换：顶点里烘 submit 时的 pose，
        // 绘制时 ModelViewMat = RenderSystem 当刻的 MV。GPU 路径顶点在骨骼本地系、
        // pose 写进 DynamicTransforms，若只写 entry.model() 就丢了 MV_draw 这一层
        // —— 枪位置对（pose 带平移）但朝向恒北、俯仰为平，实测症状完全吻合。
        //
        // 【前置条件 · A7】本方法被手部/世界两张表共用，两层变换定理在两个 pass
        // 都成立的前提是：调用时刻的 MV 栈顶必须正是这批 pose 所属 pass 的 MV_draw。
        //   手部：renderItemInHand 在 renderAllFeatures 前后 push/pop arg3
        //        （字节码 96-110/190），executeSolid 后消费 ⇒ 栈顶 = 手部 MV ✓
        //   世界：LevelRenderer.render 在帧图前后 push/pop viewRotation
        //        （30-45/591），executeSolid RETURN 消费 ⇒ 栈顶 = viewRotation ✓
        // 挂错消费点（如 renderLevel 偏移 560，栈已 pop）= 首版「枪固定在
        // 视角空间」事故。改消费点必须重新验证这条前提。
        Matrix4f drawModelView = RenderSystem.getModelViewMatrixCopy();

        Map<Identifier, List<DrawEntry>> byTexture = new HashMap<>();
        for (DrawEntry entry : draws) {
            byTexture.computeIfAbsent(entry.texture(), k -> new ArrayList<>()).add(entry);
        }

        // 【纹理必须在 render pass 之外解析 —— 05170 实机踩坑 2ae4c29 移植】
        // TextureManager.getTexture 对未加载纹理是懒加载：registerAndLoad ->
        // ReloadableTexture.apply -> CommandEncoder.writeToTexture，而«pass 开着
        // 不许发其他命令»的约束会让这次上传直接抛异常。全 GPU 提交的枪
        // （每个可见部件都走 GPU 表）没有 collector 兄弟先去请求贴图，
        // 我们就是第一个请求者 —— 在 pass 里解析 = 贴图永远加载不上、
        // 每帧报错 + 枪面全紫黑（26.1.2 duyupack kar98un 实机复现；本仓
        // resolveTextureView 与其逐字相同，世界 GPU 路径上线后同样暴露）。
        Map<Identifier, GpuTextureView> viewsByTexture = new HashMap<>();
        for (Identifier texture : byTexture.keySet()) {
            GpuTextureView view = resolveTextureView(texture);
            if (view == null) {
                view = resolveTextureView(MissingTextureAtlasSprite.getLocation());
            }
            if (view != null) {
                viewsByTexture.put(texture, view);
            }
        }

        CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();

        // 【开镜 mesh 枪身裁剪】与 collector 枪身的 clipForViewmodel 同一组闸门：
        // 掩码可用 + 允许裁视模时，手部表换用 SCOPE_MASK 变体管线，孔径内的 mesh
        // 枪身像素 discard —— 修掉「mesh 枪管穿进镜内画面」（5.2-bis 第 9 项）。
        // 仅手部表：世界枪不裁（它们本来就该出现在镜内画面里，与 collector 的世界枪一致）。
        // EMISSIVE 回退档不裁：lightmap 都拿不到的会话已在降级态，宁简勿繁。
        //
        // 【2026-09-02 修复】判据换成 AtDraw 变体：本方法跑在 executeSolid 之后，
        // 而 ScopeMaskGeometry 已在阶段边界（executeSolid 之前）被无条件清空，
        // 原来那句 maskReadyForViewmodel(true) 恒返回 false —— 裁剪从未生效。
        boolean clipAgainstOcular = draws == HAND_DRAWS
                && lightmapView != null
                && com.tacz.guns.client.render.scope.ScopeBodyRenderTypes.maskReadyForViewmodelAtDraw();
        GpuTextureView maskView = null;
        if (clipAgainstOcular) {
            RenderTarget maskTarget = com.tacz.guns.client.render.scope.ScopeMaskTarget.current();
            maskView = maskTarget != null ? maskTarget.getColorTextureView() : null;
            clipAgainstOcular = maskView != null;
        }
        if (clipAgainstOcular) {
            logOcularClipActiveOnce("custom pass");
        }

        // 阶段边界不在任何 render pass 内（FeatureRenderDispatcherMixin 的字节码分析），
        // createRenderPass 的 isInRenderPass 断言安全。颜色 Optional.empty() = 不清屏，
        // 深度 OptionalDouble.empty() = 不清深度 —— executeSolid 画好的立方体深度要留着。
        // 26.3: 调用方若已在 pass 内（vanilla 的 "Solid" / "Item in hand"），
        // 必须复用它 —— 再开一个会撞 isInRenderPass 断言。
        if (externalPass != null) {
            drawListInto(externalPass, byTexture, viewsByTexture, draws,
                    lightmapView, linearSampler, drawModelView, clipAgainstOcular, maskView);
            return;
        }
        try (RenderPass pass = encoder.createRenderPass(
                () -> "tacz_mesh_gpu", RenderPassLayouts.COLOR_DEPTH,
                colorView,
                Optional.empty(),
                depthView,
                OptionalDouble.empty())) {
            drawListInto(pass, byTexture, viewsByTexture, draws,
                    lightmapView, linearSampler, drawModelView, clipAgainstOcular, maskView);
        }
    }

    /**
     * 把一组 mesh 绘制录进<b>给定</b>的 render pass。
     *
     * <p>从原 {@code drawList} 的 try(pass) 块原样抽出，一行未改 ——
     * 抽出的唯一目的，是让「自己开 pass」与「复用 vanilla 的 pass」两条路
     * 共享同一段绘制逻辑。26.3 起后者是常态（见 drawList 里的 externalPass 分支）。</p>
     */
    private static void drawListInto(RenderPass pass,
                                     Map<Identifier, List<DrawEntry>> byTexture,
                                     Map<Identifier, GpuTextureView> viewsByTexture,
                                     List<DrawEntry> draws,
                                     @Nullable GpuTextureView lightmapView,
                                     GpuSampler linearSampler,
                                     Matrix4f drawModelView,
                                     boolean clipAgainstOcular,
                                     @Nullable GpuTextureView maskView) {
        boolean lit = lightmapView != null;
        // 26.3: setPipeline 收 CompiledRenderPipeline；三元表达式先选出 RenderPipeline 再编译，
        // 免得两个分支各自被推导成不同类型。
        pass.setPipeline(RenderSystem.getCompiledPipeline(
                clipAgainstOcular ? LIT_CLIPPED_PIPELINE : (lit ? LIT_PIPELINE : EMISSIVE_PIPELINE), pass.activeSubpass()));
        RenderSystem.bindDefaultUniforms(pass);
        if (lit) {
            pass.setUniform("Sampler2", lightmapView,
                    RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST));
        }
        if (clipAgainstOcular) {
            // NEAREST 与 ScopeMaskTextureHandle 的理由相同：掩码是二值数据，
            // 线性过滤会让 > 0.5 判定在边界抖动出毛边。
            pass.setUniform(com.tacz.guns.client.render.scope.ScopeBodyRenderTypes.maskSamplerName(),
                    maskView, RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST));
        }

        for (Map.Entry<Identifier, List<DrawEntry>> group : byTexture.entrySet()) {
            GpuTextureView textureView = viewsByTexture.get(group.getKey());
            if (textureView == null) {
                continue;
            }
            pass.setUniform("Sampler0", textureView, linearSampler);

            for (DrawEntry entry : group.getValue()) {
                // ModelViewMat = MV_draw * pose_submit（乘序同 vanilla：顶点先套
                // pose 再进相机系）。scratch 每骨骼重算，不污染 entry.model()。
                Matrix4f mv = new Matrix4f(drawModelView).mul(entry.model());
                pass.setUniform("DynamicTransforms",
                        RenderSystem.getDynamicUniforms().writeTransform(mv, WHITE));
                pass.setVertexBuffer(0, entry.bone().vertexBuffer.slice());
                RenderSystem.AutoStorageIndexBuffer indices =
                        RenderSystem.getSequentialBuffer(PrimitiveTopology.QUADS);
                pass.setIndexBuffer(indices.getBuffer(entry.bone().indexCount), indices.type());
                pass.drawIndexed(entry.bone().indexCount, 1, 0, 0, 0);
            }
        }
        // 两张表各记一次首画：世界表在自定义 pass 上的首画是「世界 mesh 枪
        // 确实走了 GPU 烘焙」的证据之一，与手部共用一个标志会被手部抢先吃掉
        // （手部 pass 一帧内更早）。光影 RenderType 路线另有 loggedFirstWorldDraw。
        boolean handTable = draws == HAND_DRAWS;
        if (handTable ? !loggedFirstDraw : !loggedFirstWorldDrawCustomPass) {
            if (handTable) {
                loggedFirstDraw = true;
            } else {
                loggedFirstWorldDrawCustomPass = true;
            }
            long indices = 0;
            for (DrawEntry entry : draws) {
                indices += entry.bone().indexCount;
            }
            LOGGER.info("[TacZMeshLoader] GPU mesh pass drew {} bones ({} indices) on the {} pass, lit={}",
                    draws.size(), indices, handTable ? "hand" : "world", lit);
        }
    }

    /** 解析失败按纹理去重打日志（全 GPU 枪失败时逐帧重试，不去重会刷屏）。 */
    private static final java.util.Set<Identifier> LOGGED_TEXTURE_FAILURES =
            java.util.concurrent.ConcurrentHashMap.newKeySet();

    private static GpuTextureView resolveTextureView(Identifier texture) {
        try {
            return Minecraft.getInstance().getTextureManager().getTexture(texture).textureView();
        } catch (Exception e) {
            if (LOGGED_TEXTURE_FAILURES.add(texture)) {
                LOGGER.error("[TacZMeshLoader] Failed to resolve texture view for {} (logged once)", texture, e);
            }
            return null;
        }
    }

    private static GpuTextureView resolveLightmap(Minecraft mc) {
        if (lightmapUnavailable) {
            return null;
        }
        try {
            GpuTextureView view = mc.gameRenderer.levelLightmap();
            if (view == null) {
                lightmapUnavailable = true;
                LOGGER.warn("[TacZMeshLoader] Level lightmap view unavailable; GPU path falls back to EMISSIVE.");
            }
            return view;
        } catch (Throwable t) {
            lightmapUnavailable = true;
            LOGGER.warn("[TacZMeshLoader] Failed to read level lightmap; GPU path falls back to EMISSIVE.", t);
            return null;
        }
    }
}
