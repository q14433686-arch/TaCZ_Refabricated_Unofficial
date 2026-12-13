# Minecraft 26.4 正式版：从故障现象查调用点

[版本与验证记录](CHANGELOG_26_4_R1.md) · [全部 Mixin → 目标类 / 成员](MIXINS_26_4.md) · [找 JAR、反编译与断点](DEBUG_26_4.md) · [CI 日志与截图](ci/README.md)

**使用顺序**：先确定发生在哪一侧、哪一帧、哪个阶段。用下表选第一处断点，再沿下面的链路检查上游有没有提交、下游有没有消费。箭头也表示事件注册、数据传递和跨帧依赖，不一定是同步 Java 调用。类名比旧行号可靠；本文以 `6ec46ef` 的 26.4 正式版为基线，不套用 Snapshot 或 26.3 的指令偏移。

## 1. 从现象反查

| 现象 | 先查 | 再查 / 判据 |
|---|---|---|
| 启动即退、`MixinApplyError`、`0/1 succeeded` | `latest.log` 首个失败类 → [注入索引](MIXINS_26_4.md) | 是否登记、插件是否放行、侧别、目标描述符、`@At` 调用方与 `ordinal`；[核查步骤](DEBUG_26_4.md) |
| 主菜单正常，建世界时报 `CommandBox` 或 `SuggestionBox` | `CommandRegistry.onServerStaring` → `RootCommand.register` | `requires`、参数类型、建议提供器必须能被 26.4 转换；查最内层 `Caused by`，不要先删数据包 |
| 包能扫描，条目不见或有配方无模型 | `GunPackLoader.forType` → `GunPackOverlayResolver` | 服务端 `CommonAssetsManager`、客户端 `ClientIndexManager`、网络缓存分开核对同一 ID；见 §2 |
| 重进世界缺条目、更新后界面仍显示旧数据 | `CommonAssetsManager.OnDatapackSync`、`ServerMessageSyncGunPackPart` | 分片是否齐全、连接是否仍有效、`CommonNetworkCacheEvent.onDisconnect` 是否执行 |
| 关闭背包又打开另一界面、鼠标改绑失效 | `cn.sh1rocu.tacz.mixin.client.KeyboardHandlerMixin` / `MouseHandlerMixin` | `GunInputHandler.registerMappings`、`dispatch`、`InputExtraCheck.isInGame`；不要用回调结束时的 GUI 状态代替按下时的状态 |
| 只有第一人称不显示，第三人称正常 | `FirstPersonHandsAndItemsRendererMixin` | 检查 `renderStack`、模型是否为空、是否走原版、外部渲染器接管、Iris 手部阶段；见 §3 |
| 只有第三人称、掉落物、展示架或 GUI 异常 | `ItemInHandLayerMixin` / `PlayerModelMixin`、`TaczDynamicItemModel`、`DroppedGunSprite` | 对比 `ItemDisplayContext`、LOD、纹理 ID、`PolyMeshGpuRenderer` 手部表与世界表；不要改第一人称掩码来修 GUI |
| 未开镜出现穿透、开镜后模型缺面 | `OitMaterials.ENTITY`、`IlluminatedMaterials.forBody`、`ScopeBodyRenderTypes` | 比较实际 `getDepthStencilState()`、遮罩范围、正反向裁剪；见 §4，复测 `ScopeDepthSmoke` |
| 镜框正常但字、分划或局部画面越界 | `BedrockAttachmentModel.submit` → `ScopeTextSubmitter` / `ReticleRendererRegistry` | 当前视图对应的节点、掩码是否就绪、字体页 view 是否已关闭、是否进入最终叠加队列 |
| 开启透明度改进后消失但没崩溃 | 搜日志 `[TACZ OIT]` → `PreparedRenderTypeOitGuardMixin` | 防崩逻辑会跳过缺少阶段管线的 `tacz_` 几何；回查 `OitMaterials.build` 的三阶段及绑定布局 |
| 镜内外一起缩放、黑屏或重影 | `CameraMixin`、`CameraSetupEvent` → `ScopePipRenderer` | 先区分默认整屏 FOV、重投影和二次世界渲染；查上一帧预测与当帧掩码，见 §3 |
| 重载资源或切世界后才闪烁、旧图残留 | `ScopePipRenderer.invalidateLensResources` | 从资源重载与登出两个入口分别断；旧目标应关闭，字体借用句柄和待绘制队列应清空 |
| 仅有可选模组时出错 | `fabric.mod.json` 的 `entrypoints` 和各 `*.mixins.json` 的 `plugin` | 先核实玩家实际安装版本，再对那一版 JAR 查目标。`compileOnly`、`provides`、无报错均不是兼容证明 |

## 2. 启动、资源和同步

源码根是 `src/main/java/`。平台桥在 [`cn.sh1rocu.tacz`](../src/main/java/cn/sh1rocu/tacz)，核心在 [`com.tacz.guns`](../src/main/java/com/tacz/guns)，内置兼容层在 [`me.xjqsh.lrtactical`](../src/main/java/me/xjqsh/lrtactical)。**同名 Mixin 先看包名**，尤其 `MouseHandlerMixin`、`LivingEntityMixin`。

| 阶段 | 实际入口与后续路径 | 检查点 |
|---|---|---|
| 公共初始化 | [TaCZFabric.onInitialize](../src/main/java/cn/sh1rocu/tacz/TaCZFabric.java) → `GunMod.setup` → [CommonRegistry.onSetupEvent](../src/main/java/com/tacz/guns/init/CommonRegistry.java) | FCAP v6：`LOCAL` / `SYNCED` / `CLIENT`；公共入口不能直接加载客户端类。`CommandRegistry.onServerStaring` 是源码中的实际拼写 |
| 客户端初始化 | [TaCZFabricClient.onInitializeClient](../src/main/java/cn/sh1rocu/tacz/client/TaCZFabricClient.java) → `ClientSetupEvent.init`、`ModContainerScreen.registerScreens`、`ModEntitiesRender.registerEntityRenderers` | 26.4 改看 `BuiltInClientRegistries`、`ClientRendererRegistration`；界面注册和每帧提取是两件事 |
| 包发现 | `ServerPacksSourceMixin` / `PackRepositoryMixin` → `AddPackFindersEvent` → `CommonRegistry.onAddPackFinders` → [GunPackLoader.forType](../src/main/java/com/tacz/guns/resource/GunPackLoader.java) | 区分 `CLIENT_RESOURCES` / `SERVER_DATA`。核对 ZIP 根、`gunpack.meta.json`、依赖谓词、`compat_26_4` 覆盖顺序；`GunPackLangCompat` 处理翻译文件 |
| 公共数据 | [CommonAssetsManager](../src/main/java/com/tacz/guns/resource/CommonAssetsManager.java) 的两个 `onReload` → 注册监听 / 标签就绪 → `ServerMessageSyncGunPackPart.prepare` | `TableRecipeManager` 查配方；默认包入口 `src/main/resources/assets/tacz/custom/tacz_default_gun/`，清单与原始缺口见[变更记录](CHANGELOG_26_4_R1.md) |
| 网络 | [NetworkHandler](../src/main/java/com/tacz/guns/network/NetworkHandler.java) 的 `registerC2SPackets` 内先 `registerPayloads`；客户端 `registerS2CPackets`，另有 `HandshakeNetworking.init` | `SYNC_DATA_PACK_CONTENTS` → `OnDatapackSync` → `Snapshot.send`。按连接走兼容或分片路径；分片经 `GunPackSync.Receiver.accept` → `ServerMessageSyncGunPack.installCache`，核对 `isCurrent` |
| 客户端资源 | `ClientSetupEvent.onClientResourceReload` → [ClientAssetsManager.reloadAndRegister](../src/main/java/com/tacz/guns/client/resource/ClientAssetsManager.java) → `ClientIndexManager.reload` | `TimelessAPI.getClientGunIndex` 与 `CommonNetworkCache.INSTANCE.getGunIndex` 必须分别有值。贴图、骨骼、动画状态机查 `assets/`，公共配方和标签查 `data/` |
| 输入和 HUD | `KeyboardHandler.keyPress` / `MouseHandler.onButton` → [GunInputHandler](../src/main/java/com/tacz/guns/client/input/GunInputHandler.java)；`GuiMixin` 对应 `Hud.extractRenderState` 等 | Fabric `IN_GAME` 与改装界面特例；保留释放事件。HUD 用 `GuiGraphicsExtractor`，不要照搬旧版 `render` 参数 |
| 内置兼容 | `EquipmentMod` / `LrNetworkHandler`、`me.xjqsh.lrtactical.client.init.ModEntitiesRender`；[TML](MESH_LOADER.md) 在 `cn.sh1rocu.tacz.compat.meshloader` | `provides` 仅提供依赖标识；网络、注册、模型和 HUD 应分开验证 |

## 3. 一帧里哪些地方该打断点

以下是**查找顺序**，不是承诺所有后端都走同一遍。`extract`、提交几何、准备批次、实际绘制是不同阶段。游戏暂停、无手部、Iris 多遍渲染时，不能假定次数相等。

1. **帧首**：[GameRendererMixin](../src/main/java/com/tacz/guns/mixin/client/GameRendererMixin.java) 注入 `GameRenderer.extract` 的 `HEAD`。`ScopeMaskRenderer.beginFrame` 先把本帧状态转成上一帧；`ScopePipRenderer.beginFrame` 再预测场景，`PolyMeshGpuRenderer` 与 `ScopeFinalOverlayState` 清空队列。不要移到每次手部 pass 才清。
2. **世界**：同一 Mixin 在 `renderLevel` 内包围 `LevelRenderer.render`。调用前 `renderScopeView` 按配置决定是否另画世界；调用后 `captureScene`，光影路径另看 `compositeAfterLevelUnderShaders`、`renderAfterLevelComposite`。`LevelRendererWorldPassMixin` 在 `LevelRenderer.executeSolid` 返回时调用 `renderWorldAfterSolid`，使用传入的 pass。26.4 形参包含 `ImprovedFogTextures` 和 `improvedFog`。
3. **手部提交**：`FirstPersonHandsAndItems.tick` 维护物品状态；[FirstPersonHandsAndItemsRendererMixin](../src/main/java/com/tacz/guns/mixin/client/FirstPersonHandsAndItemsRendererMixin.java) 包装 `submitHandsWithItems` 内的 `submitArmWithItem` → `AnimateGeoItemRenderer.renderFirstPerson`。`GameRenderer.renderItemInHand` 的 HEAD/RETURN 标记手部阶段。`BedrockAttachmentModel.submit` 选择视图、登记 `ScopeMaskGeometry`，提交实体与文字；**登记不等于 GPU 已画出**。
4. **准备与合成**：[FeatureRenderDispatcherMixin](../src/main/java/com/tacz/guns/mixin/client/FeatureRenderDispatcherMixin.java) 在 `prepareFrame` 返回处依次调用 `renderAtPhaseBoundary`、`compositeAtPhaseBoundary`、`capturePhaseBoundaryTransform`。检查 `isInHandPass()`、`hasMaskThisFrame()`、`hadMaskLastFrame()`、`maskBoundsNdc()`，不要把上一帧状态当成当前成功。二次绘制丢批次再查两个 `*FeatureRenderPhaseMixin.sortInto` 的清表条件。
5. **世界与手部高模不要混淆**：手部消费点是静态 `FeatureRenderDispatcher.renderAllFeatures` 内 `PreparedFrame.executeSolid` **之后** → `PolyMeshGpuRenderer.renderAfterSolid`。不是第 2 步世界的同名方法，也不是 `renderItemInHand` 返回之后。此处已有打开的 `RenderPass`。
6. **重载与退出**：`ClientAssetsManager` 的重载监听和 `TaCZFabricClient` 的 `LOGGING_OUT` → [invalidateLensResources](../src/main/java/com/tacz/guns/client/render/scope/ScopePipRenderer.java)。遮罩目标和顶点缓冲由各自的 `close()` 释放；`BorrowedScopeTextures` 只丢别名，不能替字体管理器销毁图集。`ScopeTextSubmitter.clearPages` 同时清掉两种文字材质缓存。断线网络缓存另由 `CommonNetworkCacheEvent` 管理。

## 4. 一次缺面问题如何缩小范围

**先固定场景**：同一模型、相机、分辨率，分别截取未开镜、过渡、稳定、退出后的画面。分开切换默认路径、PIP、改进透明度和可选渲染模组。记录 `Using graphics backend`；配置偏好不代表实际后端。`RenderConfig` 中可查 `ScopeMaskDebug`、`ScopePipDebugTrace`、`ScopePipDebugNoComposite`，一次只改变一个变量，结束后恢复。

| 材质或通道 | 预期 | 对照文件 |
|---|---|---|
| 普通实体、发光骨骼、普通裁剪文字 | 对照原版 `entityCutout`：`GREATER_THAN_OR_EQUAL`、写深度。发光只影响光照，不意味着能透过前景 | [OitMaterials](../src/main/java/com/tacz/guns/client/render/OitMaterials.java)、`IlluminatedMaterials`、`ScopeTextRenderTypes`。`MATRICES_FOG_SNIPPET` **不提供**旧实体/文字片段的默认深度 |
| 纯颜色离屏遮罩和 PIP 合成 | `COLOR_ONLY`，不请求深度附件；`Optional.empty()` 与 `ALWAYS_PASS` 不等价 | `ScopeMaskRenderer`、`ScopePipRenderer`、`ScopePipelinePrewarm`，预热的 subpass 要与实际 pass 匹配 |
| 最终环、分划、文字覆盖 | `ALWAYS_PASS`、不写深度；不要套用普通实体修复 | `ScopeBodyRenderTypes.finalOcularRing/finalReticle`、`ScopeTextRenderTypes.finalText`、`ScopeFinalOverlayState` |
| 改进透明度 | `pipelineProvider.apply(null)` 是常规路径；非空阶段分别查 `DEPTH_BOUNDS`、`TRANSMITTANCE`、`ACCUMULATE` | `OitMaterials.setup/build`、`FlashMaterials`、`SnowstormMaterials`；阶段布局不可直接复制常规材质 |

[着色器目录](../src/main/resources/assets/tacz/shaders/core)：先看 `scope_mask_coverage` 写入，再看 `scope_body.fsh` 的 `SCOPE_MASK` / `SCOPE_MASK_INVERT`，最后看 `scope_text`、`scope_pip.fsh`、`scope_ring_final.fsh`。查轮廓残留时另看 `ThermalEntityMixin`、`ThermalBodyNodesMixin`、`ScopeThermalCapture` 与 `thermal_coverage`。Java 侧同时核对顶点格式、采样器名、颜色附件数量和 `pass.activeSubpass()`，不能只对比 GLSL。

**复盘**：`37d8a2b` 恢复实体深度，`6e3434b` 增加异常颜色检测，`d1378b6` 补普通文字深度，`0c478f3` 处理重载与登出。只看最后一张成功截图无法证明过渡、重载或另一后端正常。下一次回归按 [CI 检查表](ci/README.md) 找能区分错误与正常状态的断言。
