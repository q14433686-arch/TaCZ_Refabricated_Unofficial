# 26.3 R1-hotfix 系列的 Iris 1.12 / Vulkan 修复：给 26.2(main) 与姊妹线的移植单

> 写于 2026-12-02，26.3 线。来源：`26.3` 的 `1.2.0+fabric.26.3.R1-hotfix`（tag `26.3的mod文件_1.2.0_R1_HOTFIX` → `820a1065`），
> 以及之后在工作分支 `arena/badd64dd-tacz-refabricated-unofficial` 上的修复，截至 `d16cd4e`。
> 这些修复随 `1.2.0+fabric.26.3.R1-hotfix2` 发布，见 [CHANGELOG_26_3_R1.md](../../CHANGELOG_26_3_R1.md#120-r1-hotfix2)。
>
> **这是交接单，不是兼容公告。** 和 [README](README.md) 的规则一样：每条接收线各自出 JAR、各自验证，
> 然后回填 [交接账本](../HANDOFF_LEDGER.md)。**不要跨分支直接 cherry-pick**，这批改动大量依赖 Iris 1.12 的内部类名和 26.3 的渲染 API。

证据级别：

| 标记 | 含义 |
|---|---|
| ✅ | 玩家在真实机器上确认过：Windows、AMD RX 7800 XT、**Vulkan**、Iris 1.12.3、Sodium、Voxy，光影为 Complementary r5.9.3 + Euphoria 1.10.5 |
| 🔧 | 只在 CI 上通过：Mesa 软件渲染 + Iris 1.11.6 / GL，见 [CI 实机测试指南](../../ci/REAL_GAME_TESTING.md) |
| ❌ | 已知没修好 |
| ❓ | 目标线上没人踩过，只是推测 |

---

## 1. 先判断：目标线到底会不会遇到这些问题

这批问题**几乎全部来自 Iris 1.12 的新架构**，不是 Minecraft 本身带来的。Iris 1.12 有这些变化：

- 世界着色器管线改成 `WorldRenderTargets`、`WorldRenderPass`、`ForwardingRenderPass`；
- 支持 Vulkan；
- `HandRenderer` 改成懒加载单例；
- 去掉了 `ShaderCreator.link` 和 `ExtendedShader.iris$setupState`。

所以要看的是目标线**能装上的 Iris 是哪一代**。下表是 2026-12-02 核对的结果。

| 接收线（核对时的 HEAD） | 游戏版本 / 模组版本 | 能用的 Iris | Vulkan + 光影 | 这批修复要不要搬 |
|---|---|---|---|---|
| `26.2(main)` · `ea2204fa` | MC 26.2 / `1.2.0+fabric.26.2.R1` | Iris 的 `26.2` 分支（HEAD `4ce5bb6d`，2026-10-09）**完全没有 Vulkan 代码**，也没有上面那几个 1.12 类。`DepthTransformer` 有，但只走 GL 那一支 | 26.2 原版自带 Vulkan 后端，但 Iris 在 26.2 上只能跑 GL。想在 Vulkan 下用光影，得装 **Sulkan**，那是另一个独立模组，和 Iris 是并列关系。本线 `IrisCompat` 对 Sulkan 只做“模组在不在”的探测，在就走保守回退 | **大部分不用搬**，见 §3 |
| `26.4` | `gradle.properties` 目前还是 `minecraft_version=26.3`、`1.1.8+fabric.26.3.R1-hotfix`，落后于 26.3 线 | Iris 的 `26.4` 分支**已经是完整的 1.12 架构** | 有 | **整包都要搬**。真正切到 MC 26.4 之后，它是最直接的接收方 |
| `26.1.2` | MC 26.1.2 / `1.2.0+fabric.26.1.2.R1` | `iris_curse_file=8402621`。Iris 的 `26.1` 分支连 `DepthTransformer` 都没有 | 没有 | 不用搬，只参考 §4 的通用规则 |
| `1.21.11` | MC 1.21.11 / `1.2.0+fabric.1.21.11.R1`（Java 21） | `iris_curse_file=7805348`，GL | 没有 | 不用搬，只参考 §4 的通用规则 |
| 姊妹仓库 TaCZ_Renovated（NeoForge） | 以对方分支为准 | 如果在 26.3 及以上用 Iris 1.12 的 NeoForge 构建，Mixin 目标是同一份 Iris 公共代码 | 有可能 | ❓ 逻辑整包都适用。Fabric 专有的入口要重写，比如 `IrisCompatMixinPlugin`、`tacz.iris.mixins.json`、`FabricLoader` 判断；参照 [Renovated 移植指南](../PORT_GUIDE_26_3_FOR_RENOVATED_NEOFORGE_20260921.md) §6 |

**“封存线”**：玩家反馈过，已封存的线在 Vulkan 加光影时有同样甚至更严重的渲染问题。封存线不再接收移植，这份文档只记录原因，方便日后有人想重新打开某条线时参考。

---

## 2. 修复清单

全部是 26.3 线上的提交。排查经过见各提交的说明，以及 [FEATURE_VALIDITY_26_3.md](../../investigations/FEATURE_VALIDITY_26_3.md)。

| 提交 | 症状（玩家看到的） | 根因 | 主要文件 | 什么条件下才需要 | 证据 |
|---|---|---|---|---|---|
| `c560fb0`（已随 R1-hotfix 发布） | 开着 Improved Transparency（OIT）时崩溃 | TaCZ 的半透明世界材质没有对应的 OIT 管线 | `OitMaterials` 等 | 目标版有 OIT 设置 | ✅ |
| `9c69602` | 崩溃：`no attachment group for hand_cutout` | Iris 1.12 删掉了 `HandRenderer.INSTANCE`，改成懒加载的 `getInstance()`，旧反射永远拿到 null，手部分阶段修正从来没生效 | `IrisCompat`、`FirstPersonHandsAndItemsRendererMixin` | Iris ≥ 1.12 | ✅ |
| `0acfec9` → `7f2dec5` → `b69f62f` | 打开热成像镜就崩：LWJGL 报 `No context is current` | `IrisThermalDepthBias` 无条件调用 GL11 的 polygon offset，Vulkan 下根本没有 GL 上下文。Java 的 try/catch 接不住这个错误 | `IrisThermalDepthBias` | Vulkan 后端 | ✅（中间两个提交只算过渡，看最终版即可） |
| `e5ab6d2` + `de3b7a1` | 光影下镜片发黑，PIP 开关都一样 | Iris 1.12 去掉了 `ShaderCreator.link`、`ExtendedShader.iris$setupState` 和 GL 命令编码器，镜内 discard 分支再也注入不进 HAND 程序。`de3b7a1` 修的是注入的 GLSL 里 `bool tacz_bIn` 被同名 float 遮蔽，导致整个光影包编译失败 | `IrisWorldShaderScopeMask`（新）、`IrisWorldShaderMixin`、`IrisProgramSamplersMixin` | Iris ≥ 1.12 | ✅ |
| `23babfb` | 切换全屏的瞬间崩：`missing or closed sampler texture: tacz/scope_mask/body` | 手部阶段里 `ScopeMaskTarget` 按新尺寸重建了，这一帧排队的绘制还拿着旧的、已经关闭的视图 | `ScopeMaskTextureHandle`、`ScopeMaskTarget`、桥接层 | Iris ≥ 1.12 | ✅ |
| `2991a0a` | 开镜开火时崩：仍是 `hand_cutout` | 开镜后第一人称的世界粒子和烟会换成 clipped 材质。它们是带混合的世界提交，画在 TRANSLUCENT 阶段，却被指派到 Iris HAND，也就是只允许 OPAQUE 的 `HAND_CUTOUT`。修法是按**实际绘制的那一遍**来固定管线，并加一道阶段安全网 | `IrisCompat`（`PinnedPass`）、`IrisPhaseGuard`（新）、`ScopeBodyRenderTypes`、`SnowstormMaterials`、`IrisWorldRenderPassGuardMixin`、`IrisForwardingRenderPassGuardMixin` | Iris ≥ 1.12 | ✅ |
| `c2765f1`、`d934f32`、`b732be6` | 无（加固和诊断） | 守卫也覆盖 `multiDraw*`；HAND_TRANSLUCENT 用了非默认指派时打一次日志；CI 失败时把日志摘要分块打印出来 | `IrisPhaseGuard`、CI | Iris ≥ 1.12 | 🔧 |
| `b3ee261`、`817788c`、`f9cff37` | 光影下热成像里移动目标一块冷一块热地跳 | Vulkan 修复关掉了 GL polygon offset 之后，热成像重放就没有深度容差了。改成放进管线状态的坡度偏移 `DepthStencilState(…, 2, 2)`，GL 和 Vulkan 都认；再在 `thermal_coverage.vsh` 里加固定的 `z += 1e-6·w` 微调 | `ScopeThermalMaterial`、`thermal_coverage.vsh`（新） | 任何光影 | 🔧。**单靠这几个提交，修不好下面那一行** |
| `d16cd4e` | 问题 6：热成像里史莱姆整只不发热；问题 7：鸡正对镜头的面是暗的 | 见 §5。Complementary 的 `FLICKERING_FIX` 只对史莱姆和鸡往相机方向挪了一个常量深度 | `ScopeThermalMaterial`（新增 `Variant.PACK_SHIFTED_FACE`）、`thermal_coverage.vsh`（`THERMAL_FACE_SHIFT`） | Complementary 系光影包，GL 和 Vulkan 都会有 | ✅（2026-12-02 玩家确认） |

问题 6 和 7 在 `f9cff37` 时 ❌：玩家 `latest-6.log` 里已经出现 depth-tolerant 那行日志，问题仍在。`d16cd4e` 按 §5 的根因补上之后，玩家在同一环境确认修好（随 `1.2.0+fabric.26.3.R1-hotfix2` 发布）。CI 复现不了这个组合，原因见 CI 文档 §6。

---

## 3. 26.2(main) 的具体做法

26.2 上的 Iris 只跑 GL，Vulkan 下的光影由 Sulkan 负责，而本线对 Sulkan 只做存在探测、直接回退。所以：

1. **不用搬**：`9c69602`、`e5ab6d2`/`de3b7a1`、`23babfb`、`2991a0a`、`c2765f1`。这几个修的 Iris 1.12 类在 Iris 26.2 里根本不存在。
   - 硬搬会出现 `require=0` 的 Mixin 静默不生效，或者反射找不到类。
   - 本线本来也没有 `IrisPhaseGuard`、`IrisWorldShaderScopeMask`、`OitMaterials`、`FirstPersonHandsAndItemsRendererMixin`、`IrisThermalDepthBias`。
2. **要检查但多半不用改**：裸 GL 调用。
   - 2026-12-02 用 `git grep` 查 `org.lwjgl.opengl` / `GLxx.`，`26.2(main)` 只有 `compat/iris/IrisScopeMaskState.java` 一个文件在用。
   - 它只在 Iris 光影开着时被调用，而 Iris 在 26.2 只跑 GL，所以安全。
   - **以后新增任何裸 GL 调用，都要先判断后端**，比如 `RenderSystem.getDevice().getDeviceInfo()` 的后端名或 `isZZeroToOne()`。26.2 原版能切到 Vulkan，一旦漏判就是 `b69f62f` 那种 `No context is current` 崩溃。
3. **热成像不用搬**：26.2 的热成像本来就比 26.3 完整。
   - 它有 `ScopeThermalMaterial.Depth` 的 `NATIVE` / `SCENE` / `SHIFTED` 三种：
     - `SCENE` 用 `ThermalSceneDepth` 采样场景深度，片元着色器写 `gl_FragDepth`；
     - `SHIFTED` 只给光影下的 SLIME/CHICKEN 用，是 `EQUAL` 比较、不写深度，顶点着色器在 `MATCH_SHIFTED_FACE` 下做 `gl_Position.z -= 0.00015`。
   - 26.3 的 `d16cd4e` 就是把这个思路搬回来，而不是反过来。
   - 26.3 的做法和 26.2 不同：26.3 用的是 `≥` 测试加上朝相机的偏移，原因见 §5 末尾。不要用 26.3 的实现替换 26.2 的。
   - 唯一值得核对的一点：26.2 的 `-0.00015` 是按 **GL 的 `z = -z` 换算**推出来的，在 Iris 26.2 上没问题。如果哪天 26.2 换成能跑 Vulkan 的着色器加载器，这个符号和幅度要按 §5 的表重算。
4. **要搬**：只有 `c560fb0`，而且前提是 26.2 有 Improved Transparency（OIT）设置。没有就标“不适用”。
5. **验证**：
   - 26.2 的 CI 比 26.3 多三个 workflow：`client-suites.yml`、`distribution-smoke.yml`、`shader-optics.yml`；
   - 26.2 的热成像回归在 `shader-optics.yml`（“ADS on Complementary r5.8.1”）的 `thermal-reap`、`thermal-xl50` 两个 suite 里，跑的是**真的 Complementary**，比 26.3 的 `iris-smoke` 更接近玩家环境，但仍然是 GL；
   - 用法见 [CI 实机测试指南](../../ci/REAL_GAME_TESTING.md) §7。

## 4. 通用规则：任何接 Iris 1.12 的线都应遵守

这些规则是从上面每一次崩溃里总结出来的，26.4 线和 Renovated 搬运时请逐条对照。

- **管线要指派到它真正被画的那一遍。**
  - Iris 1.12 选目标阶段的规则：SHADOW；否则看 `isBeforeTranslucent`，是就 OPAQUE，不是就 TRANSLUCENT。
  - 手部的那几遍会把所有 feature 一次画完。
  - `HAND_CUTOUT` 这个 key 只允许 OPAQUE：
    - 第一人称模型（VIEWMODEL）指派到 HAND；
    - 带混合的世界提交（LEVEL）指派到 HAND_TRANSLUCENT；
    - 其余指派到 HAND。
  - 同一份材质如果既给枪模用又给世界粒子用，就**拆成两个**，比如 `scope_flash_translucent_clipped_world`、`snowstorm_{add,emissive}_clipped_world`。
- **绝不交给 Iris 关闭的或 null 的 `GpuTextureView`。** 尺寸变化，比如全屏和缩放窗口，会在帧中途重建目标。
- **Iris 1.12 不能用 `uniform int` 做模式开关**，要用 shader define。
  - 注入的 GLSL 只要错一个字，整个光影包都会挂。
  - 提交前用 glslang 把每种 define 组合都编一遍，做法见 CI 文档 §8。
- **Vulkan 上 GL 状态一律不可用**，包括 polygon offset、`glGet*`、`GL11.*`。
  - 深度偏移放进 `DepthStencilState(depthTest, writeDepth, biasScale, biasConst)`，两种后端都生效。
  - `backend.opengl.*` 下的 Mixin 目标在 Vulkan 上**永远不会执行**。
- **`require = 0` 的 Mixin 失败时不报错。** 每个这种注入都要配一条“生效了”的单次日志，否则玩家日志里根本看不出来它没跑。这一批里的单次日志：
  - `using the depth-tolerant coverage pipeline`
  - `slime/chicken use the pack face-shift compensation`
  - HAND_TRANSLUCENT 非默认指派日志
- **Iris 和 GLFW 不在 26.3 的编译 classpath 上**，所以 Mixin 目标用字符串写，调用走反射。

## 5. 深度换算（热成像问题 6/7 的根因）

Iris 的 `DepthTransformer` 会先让光影包在**正向 Z** 的裁剪空间里计算，然后再换回 Minecraft 26.x 的反向 Z（`MainTarget` 是 `D32_FLOAT`，投影是反向深度）：

| 后端 | Iris 写回的 `gl_Position.z`（非阴影 pass） |
|---|---|
| Vulkan，`DeviceInfo.isZZeroToOne() == true` | `z' = 0.5 · (w − z)` |
| GL（没有 clip control） | `z' = −z` |
| 阴影 pass | `0.5 · (z + w)` |

Complementary Reimagined 的 `shaders/program/gbuffers_entities.glsl` 默认开着 `FLICKERING_FIX`（定义在 `lib/common.glsl`）。它对 `entityId == 50084`，也就是**史莱姆和鸡**，执行：

```glsl
gl_Position.z -= 0.0001 + 0.00005 * pow2(TAA_JITTER);   // TAA_JITTER 默认为 1，所以 s = 0.00015
```

- 这个量是**常量，不乘 w**。
- 按上表换算，GL 和 Vulkan 的结果相同：窗口深度都朝相机方向多出 `0.5 · s / w`。
- 2 格距离时约 4e-5，是 `f9cff37` 那个 `1e-6·w` 微调的几十倍。所以通用容差怎么调都救不回这两种实体的正面。
- 也**不能**把通用容差整体调大，否则所有实体都会透墙显示。

26.3 `d16cd4e` 的补偿：只在光影开着、而且 `EntityRenderState.entityType` 是 SLIME 或 CHICKEN 时，在原版反向 Z 的裁剪空间里加回同样的量。

- zZeroToOne 时加 `0.5 · s`，否则加 `s`；
- `s` 取 0.0003，能覆盖 `TAA_JITTER` 0 到 2；
- 用哪一支，在**管线首次构建时**通过 `DeviceInfo.isZZeroToOne()` 决定。

为什么 26.3 用 `≥` 测试加偏移，而不像 26.2 那样用 `EQUAL`：

- 26.3 没有 `ThermalSceneDepth` 那套场景深度采样；
- 26.3 重放时用的是**复制来的场景深度**加普通的大于等于测试；
- 往相机方向挪，只会让本来通过的片元继续通过，所以不需要再画一遍不偏移的版本；
- 代价是这两种实体的遮挡判断放宽约 0.3% 的距离，100 格时约 30 cm，远小于一格墙。

**其他光影包**：

- Euphoria Patches 叠加在 Complementary 上，沿用同一份 `gbuffers_entities`。
- 其他光影包如果也给特定实体做常量深度偏移，会出现同类症状，但实体 ID 和幅度不同，需要单独看。
- 判断方法：只有特定种类的实体出问题，而且是正对镜头的那几个面。

## 6. 回填

照 [README §如何交接结果](README.md#如何交接结果) 的格式回填 [HANDOFF_LEDGER](../HANDOFF_LEDGER.md)：目标 SHA、该线 JAR 和 CI 链接、无可选模组 / Iris / （有的话）Vulkan 三种实测结果、不适用项及原因。

- §3 判定“不用搬”的条目要写明理由，比如“Iris 26.2 无此类”，**不要写“已通过”**；
- 问题 6/7 在 26.3 上已由玩家确认修好；在别的线上，要在那条线的真实 Vulkan/光影环境确认之后才能关闭。
