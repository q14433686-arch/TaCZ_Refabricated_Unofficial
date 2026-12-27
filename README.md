<!-- 此文件按 26.1.2 分支根目录 README.md 的位置和用途编写，可直接复制替换。 -->

# [UNOFFICIAL] TaCZ Refabricated — Minecraft 26.1.2 / Fabric
[![CurseForge Downloads](https://cf.way2muchnoise.eu/full_1627909_downloads.svg)](https://www.curseforge.com/minecraft/mc-mods/unofficial-tacz-refabricated)
[![CurseForge Versions](https://cf.way2muchnoise.eu/versions/1627909.svg)](https://www.curseforge.com/minecraft/mc-mods/unofficial-tacz-refabricated/files)
[![GitHub Downloads](https://img.shields.io/github/downloads/q14433686-arch/TaCZ_Refabricated_Unofficial/total?logo=github&label=GitHub%20Downloads)](https://github.com/q14433686-arch/TaCZ_Refabricated_Unofficial/releases)

> **Unofficial Fabric port of TaCZ (Timeless & Classics Guns: Zero) for Minecraft 26.3,
> 26.2, 26.1.2 and 1.21.11, with an LRTactical compatibility framework. Not an official TaCZ
> release; not reviewed or endorsed by the TACZ Dev Team. GPL-3.0.**

> **非官方社区移植，不是 TaCZ 官方发布，也未获 TACZ Dev Team 审核或背书。**

> **维护状态公告 / Maintenance status（2026-12-19 更新）**：本项目为**不定时更新**（updates are irregular）。
>
> - 作者**仅持续更新最新与最旧的 Minecraft 版本线**（当前为 **`26.4.1`** 与 **`1.21.11`**），**以及作者认为有必要维护的版本**；其余版本不承诺后续更新；
> - **每个版本是否仍有更新，请以 [Releases 页面](https://github.com/q14433686-arch/TaCZ_Refabricated_Unofficial/releases) 为准核对**：已发布的 Release 继续可用，Issue 仍可提交，但不承诺修复；
> - 有意接手维护的开发者**可随意 fork**：代码为 GPL-3.0；默认枪包资源为 CC BY-NC-ND 4.0，fork 后再分发仍受其约束（见 [`LICENSES.md`](LICENSES.md)）。
>
> 本分支（26.1.2）按上述公告视作者需要维护（不定时）。

本分支把 [Sh1roCu/TACZ-Refabricated](https://github.com/Sh1roCu/TACZ-Refabricated)
 的 1.2 内容基线，经已验收的 26.2 实现回移到 **Minecraft 26.1.2 Fabric**；本分支当前源码版本为 **`1.2.0+fabric.26.1.2.R2`**（R2 追平 26.3 R2 的 LRTactical 全量（含闪光盾 `flash_shield`）、HUD3 准星与 CS2 / 无畏契约准星码、PAL 第三人称、近战交互键与工作台展示，并保留本线原有热成像与瞄准镜 / PIP 渲染管线；同时对齐 Neo 1.2.0 R1-hotfix 的 Lua 沙箱加固、低帧率连射轮询、ClothConfig 背景去重与上游 1.2.0-hotfix2 展示柜 / 退弹修复，见[变更说明](CHANGELOG.md)）。

[下载构建](https://github.com/q14433686-arch/TaCZ_Refabricated_Unofficial/releases)
· [问题反馈](https://github.com/q14433686-arch/TaCZ_Refabricated_Unofficial/issues)
· [26.1.2 源码](https://github.com/q14433686-arch/TaCZ_Refabricated_Unofficial/tree/26.1.2)
· [直接上游](https://github.com/Sh1roCu/TACZ-Refabricated/tree/1.21.1)
· [原始 TaCZ 项目](https://github.com/MCModderAnchor/TACZ)

> 仓库源码已使用 R2 版本号；实际可下载版本及其发布日期以 Releases 页面为准。

### 选择你的 Minecraft 版本 / Pick your Minecraft version

| Minecraft | 状态 | Java | 源码分支 | 已发布的文件 |
|---|---|---|---|---|
| **26.4.1** | 持续更新 · 最新版本线 | 25 | [`26.4.1`](https://github.com/q14433686-arch/TaCZ_Refabricated_Unofficial/tree/26.4.1) | [1.2.0 R1-hotfix2](https://github.com/q14433686-arch/TaCZ_Refabricated_Unofficial/releases/tag/26.4.1%E7%9A%84mod%E6%96%87%E4%BB%B6_1.2.0_R1_HOTFIX-2) |
| **26.4** | 视作者需要维护（不定时） | 25 | [`26.4`](https://github.com/q14433686-arch/TaCZ_Refabricated_Unofficial/tree/26.4) | [1.2.0 R2-hotfix2](https://github.com/q14433686-arch/TaCZ_Refabricated_Unofficial/releases/tag/26.4%E7%9A%84mod%E6%96%87%E4%BB%B6_1.2.0_R2_HOTFIX-2) |
| **26.3** | 视作者需要维护（不定时） | 25 | [`26.3`](https://github.com/q14433686-arch/TaCZ_Refabricated_Unofficial/tree/26.3) | [1.2.0 R2-hotfix2](https://github.com/q14433686-arch/TaCZ_Refabricated_Unofficial/releases/tag/26.3%E7%9A%84mod%E6%96%87%E4%BB%B6_1.2.0_R2_HOTFIX-2) |
| **26.2** | 视作者需要维护（不定时） | 25 | [`26.2(main)`](https://github.com/q14433686-arch/TaCZ_Refabricated_Unofficial/tree/26.2%28main%29) | [1.2.0 R2](https://github.com/q14433686-arch/TaCZ_Refabricated_Unofficial/releases/tag/26.2%E7%9A%84mod%E6%96%87%E4%BB%B6_1.2.0_R2) |
| **26.1.2** | 视作者需要维护（不定时） | 25 | [`26.1.2`](https://github.com/q14433686-arch/TaCZ_Refabricated_Unofficial/tree/26.1.2) | [1.2.0 R2](https://github.com/q14433686-arch/TaCZ_Refabricated_Unofficial/releases/tag/26.1.2%E7%9A%84mod%E6%96%87%E4%BB%B6_1.2.0_R2) |
| **1.21.11** | 持续更新 · 最旧版本线 | 21 | [`1.21.11`](https://github.com/q14433686-arch/TaCZ_Refabricated_Unofficial/tree/1.21.11) | [1.2.0 R2-hotfix](https://github.com/q14433686-arch/TaCZ_Refabricated_Unofficial/releases/tag/1.21.11%E7%9A%84mod%E6%96%87%E4%BB%B6_1.2.0_R2_HOTFIX) |

本页面对应 **26.1.2** 分支。源码版本不是 Release 公告。见[本线 1.2 回移与验收记录](docs/PORT_1_2_26_1_2.md)，不要用 26.2 的成品或画面代替本线回执。

---

## 1. 支持环境

| 项目 | 26.1.2 分支要求 |
|---|---|
| Minecraft | **26.1.2** |
| 加载器 | **Fabric Loader 0.19.3+** |
| Java | **25+** |
| Fabric API | **0.155.2+**；R2 构建使用 **0.155.2+26.1.2** |
| Forge Config API Port | **26.1.5+，硬依赖** |
| 本 mod | **`1.2.0+fabric.26.1.2.R2`** |

这里只提供 Fabric 构建，不能与 Forge / NeoForge 版 TaCZ 或 LRTactical 混装。

---

## 2. 项目范围

本仓库包含：

- TaCZ 的 Fabric 26.1.2 端口及随上游带来的默认枪包；
- 为 26.x API 改写的网络、资源加载、GUI 和渲染接线；
- 一套内置的 **LRTactical 兼容框架**；
- 一个内置的 **Mesh 加载器（TML）**：枪包可在 geo.json 骨骼上携带 `poly_mesh`
  网格（`"model_type": "mesh"`），由本 mod 直接解析渲染，并带第一人称 /
  世界语境的 GPU 静态烘焙；详见
  [`docs/MESH_LOADER.md`](docs/MESH_LOADER.md) 与其 §8「枪包怎么用」。
  配置位于 `tacz-client.toml` 的 `[mesh_loader]` 段（18 项，全部接进局内
  「渲染」页）；把 `MeshEnable` 关掉即回退到纯立方体外观，行为等价于未装。
  光影下两条 GPU 开关默认关闭（1211 侧实机结论，照明语义尚不等价）；
  运行期行为在 26.1.2 上**尚未实机验证**，问题请按 MESH_LOADER.md 的
  复测矩阵反馈；
- 若干可选模组的兼容接线。

这不代表本项目是 TaCZ 或 LRTactical 的官方版本，也不代表所有第三方枪包、
战术装备包或 shader pack 都已经兼容。

### LRTactical 的准确范围

本分支的 `fabric.mod.json` 通过 `provides: ["lrtactical"]` 提供依赖标识；源码中已接入
melee、consumable、detonator，以及 explode / sticky / smoke / stun / effect-cloud
五类 throwable 的数据加载和基础运行路径。

同时必须说明：

- 这是**部分代码与数据驱动框架**，不是原作的完整 Fabric 发行版；
- `flash_shield` 没有移植；
- 仓库没有打包原作的完整美术资源集，内容包仍需自带其获准分发的模型、贴图、动画和音效；
- `provides` 只能满足 Fabric 的依赖 ID 检查，不等于任意 LRTactical 内容包都能直接运行；
- 本移植产生的问题请反馈到本仓库，不要要求原作者为本端口提供支持。

---

## 3. 上游瞄具与本端口的可选 PIP

**TaCZ 直接上游的瞄具不是 Picture-in-Picture，也不会为镜片再渲染一次世界。**

人工核对直接上游 1.21.1 的提交
[`d290355`](https://github.com/Sh1roCu/TACZ-Refabricated/commit/d2903554da039d2355920953a81447784a3f2be2)
中 `BedrockAttachmentModel` 与 `BedrockGunModel` 后，可以确认：上游在当前第一人称场景中
使用 stencil 值控制目镜、镜身、准星和枪体片元；镜片后看到的
仍是同一次世界渲染。它没有第二台相机，也没有第二次 `renderLevel`。

26.1.2 端口无法沿用上游的即时 stencil 调用与绘制时序，因此使用 branch-specific 的
**深度孔径**路径：

1. 先保存当前世界深度，再用不可见目镜几何写入孔径深度；
2. 在镜身绘制前立即复制孔径深度；
3. 镜身按孔径裁剪，随后恢复对应的世界深度；
4. 用两份深度判断内外：分划留在真实镜孔内，需要让位的视模和特效留在孔外。

上述是默认的经典模式。选开 `ScopePipEnable` 后，达到倍率门槛的镜片可采样已完成的世界颜色（重投影），仍不必多画一遍世界。另开 `ScopePipRerender` 才是窄 FOV 的第二次世界渲染：26.1.2 在窄遍结束后必须重新提取主遍状态。光影下使用 PIP 还需显式允许 `ScopePipAllowShaderPacks`，这些开关不是所有 shader pack 的兼容保证。`PictureInPictureRenderer` 是工作台 GUI 预览，不是瞄具开关。

Iris 有专门的 HAND/depth 接线；其他 shader pack 没有因此自动获得兼容保证。

---

## 4. 安装

1. 安装 Minecraft 26.1.2、Fabric Loader 0.19.3+ 与 Java 25+；
2. 安装 Fabric API 0.155.2+ 和 Forge Config API Port 26.1.5+；
3. 从 [Releases](https://github.com/q14433686-arch/TaCZ_Refabricated_Unofficial/releases)
   下载明确标注为 **26.1.2 / Fabric** 的构建；
4. 把三个 mod 的 `.jar` 放入 `.minecraft/mods/`；
5. 启动游戏。第三方枪包按下一节安装。

不要只看文件名中的 `1.2.0`：还必须核对 Minecraft 版本与加载器。

---

## 5. 第三方枪包

### 加载目录

现代枪包放在 **`.minecraft/tacz/`**：

```text
.minecraft/
├── mods/
│   ├── TACZ-Refabricated-....jar
│   ├── fabric-api-....jar
│   └── forgeconfigapiport-....jar
├── tacz/
│   ├── some_pack.zip
│   └── another_pack/
└── tacz_backup/
```

zip 可以直接加载，也可以解压为目录。无论哪种形式，包根目录都必须有：

```text
gunpack.meta.json
```

最小示例：

```json
{ "namespace": "your_pack_namespace" }
```

对 zip 来说，该文件必须位于压缩包根部，不能再多套一层目录。缺少它时，
`GunPackLoader` 不会把该文件当作现代枪包加载；zip 情况会在日志中记录
`No gunpack.meta.json found`。

### 旧包转换

不要只凭“适用于 1.20”之类的游戏版本标签判断是否需要转换：部分 1.20.1 枪包已经是
现代布局，可以直接放进 `tacz/`。应以**包结构**为准。

只有旧布局包才放进 `.minecraft/tacz_backup/`，然后在客户端执行：

```text
/tacz convert
```

转换器会生成带 `gunpack.meta.json` 的输出；它不能保证自动修复所有旧资源、配方或脚本差异，
请保留原包备份并检查游戏日志。

已有 `gunpack.meta.json` 的 1.20.1 包还可用 `/tacz convert universal "Example Pack.zip" check` 生成报告，确认后再 `export` 到独立目录；不会在进服时改写或安装源包。见[26.1.2 转换与编辑备份](docs/GUNPACK_CONVERSION_26_1_2.md)。

### 版本约束

枪包可以在 `gunpack.meta.json` 的 `dependencies` 中声明版本谓词。本分支用 `1.2.0`
作为 SemVer 核心，`+fabric.26.1.2.R2` 是构建元数据，不参与 Fabric 的版本先后比较。
例如 `dependencies.tacz` 的 `>=1.2.0`、`[1.2.0]` 匹配，`[1.1.8,1.2.0)` 不匹配。`overlays.entries[].minecraft` 则匹配游戏版本（如 `[26.1.2]`）；匹配层从后向前优先于包根。内置包署名文件的版本不是模组依赖版本。

### 依赖 TacZ:Arcana 的内容

本仓库不提供 Arcana，也没有实现 Arcana 的 API 或资产保护/加载流程。
截至 **2026-08-12** 核对，[Arcana 的官方发布页](https://www.curseforge.com/minecraft/mc-mods/tacz-arcana-timeless-and-classics-guns)
提供的是 **Minecraft 1.20.1 Forge** 文件；因此明确要求 Arcana 的内容不能视为本 Fabric
26.x 端口的受支持内容。

请先查看内容包作者列出的前置依赖。紫黑贴图或模型缺失本身不能证明“这个包一定依赖 Arcana”，
也可能是目录层级、资源路径、版本谓词或包本身不完整造成的。

---

## 6. 当前已知边界

- LRTactical 是部分兼容框架，`flash_shield` 未实现；第三方包兼容性需要逐包验证。
- 26.1.2 的瞄具裁剪是 branch-specific 的深度孔径实现，不应描述成上游 PIP，也不保证每个
  shader pack 都得到完全相同的结果。
- 明确依赖 Arcana 的内容不受支持；其他枪包也不能仅凭“能被扫描到”就视为完全兼容。

提交兼容问题时请给出实际包名与版本、完整日志和最小复现环境，不要只给缺失贴图截图。

---

## 7. 许可与来源

本仓库**不只有一套资产许可，也不应把整个仓库简单概括为“两套许可”**：

- TaCZ 与本端口对应代码使用 GPL-3.0；
- 移入的 LRTactical 代码部分沿用其 GPL-3.0；
- 默认枪包的 `gunpack_info.json` 声明其资源为 CC BY-NC-ND 4.0；
- 随 jar 打包的 Mayday Animation Engine 使用 MIT；
- 其他第三方库、资源和外部内容包可能有各自许可。

详见该分支的
[`LICENSE`](https://github.com/q14433686-arch/TaCZ_Refabricated_Unofficial/blob/26.1.2/LICENSE)
与 [`LICENSES.md`](https://github.com/q14433686-arch/TaCZ_Refabricated_Unofficial/blob/26.1.2/LICENSES.md)。
代码许可不会自动覆盖美术资源，本仓库兼容某个第三方内容包也不代表取得、转授或改变了
该内容包的许可。

本项目按“原样”提供，不附带担保。请勿把本移植的问题提交给 TaCZ 或 LRTactical 原作者。

---

## 8. 从源码构建

需要 Java 25：

```bash
./gradlew build
```

产物位于 `build/libs/`。

若要使用分支内的 Iris/Sodium 开发运行配置：

```bash
./gradlew runClient -PwithIris
```

---

## 9. 反馈

请在[本仓库 Issues](https://github.com/q14433686-arch/TaCZ_Refabricated_Unofficial/issues)提交：

1. 完整 `latest.log` 或崩溃报告；
2. Minecraft、Fabric Loader、Fabric API、Forge Config API Port 与本 mod 的完整版本；
3. 第三方枪包和可选模组的名称与版本；
4. 是否能在“本 mod + 两项硬依赖”的最小环境复现；
5. 使用 shader pack 时，注明 Iris/Sodium 与 shader pack 的具体版本。
