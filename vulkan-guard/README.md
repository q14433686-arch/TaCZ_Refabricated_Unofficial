# TaCZ Refabricated 26.3 — Vulkan 后端守卫补丁

一个独立的、最小化的兼容补丁：让 TaCZ 的 **26.3 Fabric 社区移植版**在 Minecraft 26.3 的
Vulkan 渲染后端下不会因为调用 OpenGL 专用 API 而崩溃。

**补丁位置**：本仓库 [`26.3-vulkan-guard`](https://github.com/Anki-Samke/TaCZ_Refabricated_Unofficial_26.3-Fabric-Vulkan/tree/26.3-vulkan-guard) 分支的 `vulkan-guard/` 目录。
默认分支 `26.2(main)` 是从上游 fork 的完整 26.2 源码，未做改动；补丁单独放在上述分支，避免与 26.2 代码混在一起。

## 来源与授权

- **上游项目**：[q14433686-arch/TaCZ_Refabricated_Unofficial](https://github.com/q14433686-arch/TaCZ_Refabricated_Unofficial)
  （非官方 Fabric 移植，GPL-3.0）
- **本补丁基线**：上游 tag `26.3的mod文件_1.2.0_R1`（commit `60a995b750c77eb80b71216a2adbb1afe36db668`，
  模组版本 `1.2.0+fabric.26.3.R1`）
- **补丁作者**：RetroStudio（GitHub: Anki-Samke）
- **许可证**：GPL-3.0。本补丁只含对上游 GPL-3.0 代码的修改，派生作品沿用同一许可证。
  上游默认枪包素材为 CC BY-NC-ND 4.0，不包含在补丁文件中。

## 这个补丁做什么

Minecraft 26.3 引入 Vulkan 渲染后端（实验性选项，默认仍是 OpenGL）。Vulkan 后端下没有
可用的 OpenGL 上下文，任何 `gl*` 调用都会失败。上游 26.3 R1 的渲染主路径已全部走
`RenderSystem.getDevice()` / `RenderPipeline` / `SubmitNodeCollector` 跨后端抽象，
但有两处 Iris 兼容代码仍是 OpenGL 专用：

1. `IrisThermalDepthBias.begin()` — 热成像回放的 polygon offset 状态（`GL11.glIsEnabled` 等）
2. `IrisScopeMaskState.applyToShaderProgram()` — 镜内裁剪的 program uniform 写入
   （`glGetProgrami` / `glUniform1i`）

补丁新增 `GlBackendGuard`，用官方 API `RenderSystem.getDevice().getDeviceInfo().backendName()`
判定后端并缓存结果，在上述两处入口跳过纯 OpenGL 逻辑：

- `IrisThermalDepthBias.begin()` 在 Vulkan 下返回 `null`，热成像退化为不带 polygon offset 的普通绘制；
- `IrisScopeMaskState.applyToShaderProgram()` 在 Vulkan 下整体返回。

判定失败（设备信息取不到）时按非 OpenGL 处理，且不缓存，以便设备就绪后重新判定。
**没有新增任何 Vulkan 渲染代码**——Vulkan 能力由游戏引擎提供，这里只是让既有代码不在 Vulkan 下崩溃。

## 文件

目录位置：`26.3-vulkan-guard` 分支 → `vulkan-guard/`

- `README.md` — 本说明
- `patches/0001-vulkan-backend-guard.patch` — 针对上述基线的完整补丁（两处修改）
- `src/main/java/com/tacz/guns/compat/GlBackendGuard.java` — 需要一并新增的类（补丁本身不含新文件）

## 应用方法

在检出上游基线 tag 后：

```bash
git checkout 26.3的mod文件_1.2.0_R1
git apply /path/to/0001-vulkan-backend-guard.patch
cp /path/to/GlBackendGuard.java src/main/java/com/tacz/guns/compat/
```

## 与上游后续版本的关系（重要）

上游在 2026-12-11 发布了 `1.2.0+fabric.26.3.R1-hotfix2`（issue #140，commit `b69f62f` 等），
**已独立包含同类修复**：`IrisThermalDepthBias` 同样用 `backendName()` 判 Vulkan 后跳过，
并额外加入 `IrisPhaseGuard` 等一整套 Iris 1.12 / Vulkan 修复。

因此：

- 本补丁是作者早期（2026-12-02）独立实现的最小守卫补丁，作为独立记录与备选方案保存；
- 生产环境建议直接使用上游 `R1-hotfix2` 或更新版本，其修复覆盖面更完整；
- 从 `R1-hotfix2` 往前应用本补丁会产生冲突，不应叠加。

## 验证状态

- 应用本补丁的完整定制版编译通过，`build -x test` 成功，27 个 GameTest 全绿。
- 开发环境无 GPU，未做 Vulkan 后端的实机渲染验证。
