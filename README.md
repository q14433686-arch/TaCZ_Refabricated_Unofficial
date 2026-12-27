# [UNOFFICIAL] TaCZ Refabricated — Minecraft 26.3 / Fabric

[![CurseForge Downloads](https://cf.way2muchnoise.eu/full_1627909_downloads.svg)](https://www.curseforge.com/minecraft/mc-mods/unofficial-tacz-refabricated)
[![CurseForge Versions](https://cf.way2muchnoise.eu/versions/1627909.svg)](https://www.curseforge.com/minecraft/mc-mods/unofficial-tacz-refabricated/files)
[![GitHub Downloads](https://img.shields.io/github/downloads/q14433686-arch/TaCZ_Refabricated_Unofficial/total?logo=github&label=GitHub%20Downloads)](https://github.com/q14433686-arch/TaCZ_Refabricated_Unofficial/releases)

> **Unofficial Fabric port of TaCZ (Timeless & Classics Guns: Zero).** Craft at gunsmithing tables, fit attachments and load community gun packs. In the **26.3 development build**, refit the QR-24, fill an ammo cabinet, preview a gun on your pegboard or set a reticle for just one gun. Optional muzzle and explosion flashes light nearby walls. [In-game gallery](docs/SCREENSHOTS_26_3.md). The other Minecraft versions have separate builds; see the table below. Not an official TaCZ release.

这是一款把 TaCZ 带到新版 Minecraft 的**非官方 Fabric 移植**，基于 [TACZ Dev Team 的原作](https://github.com/MCModderAnchor/TACZ)和 [Sh1roCu 的 Fabric 移植](https://github.com/Sh1roCu/TACZ-Refabricated)。随包提供默认枪包、内置 TML 高模加载和部分 LRTactical 兼容；代码与美术的[许可不同](LICENSES.md)。本项目未获原作者审核或背书，遇到移植问题请到[本仓库反馈](https://github.com/q14433686-arch/TaCZ_Refabricated_Unofficial/issues)。

> **维护状态公告 / Maintenance status（2026-12-19 更新）**：本项目为**不定时更新**（updates are irregular）。
>
> - 作者**仅持续更新最新与最旧的 Minecraft 版本线**（当前为 **`26.4.1`** 与 **`1.21.11`**），**以及作者认为有必要维护的版本**；其余版本不承诺后续更新；
> - **每个版本是否仍有更新，请以 [Releases 页面](https://github.com/q14433686-arch/TaCZ_Refabricated_Unofficial/releases) 为准核对**：已发布的 Release 继续可用，Issue 仍可提交，但不承诺修复；
> - 有意接手维护的开发者**可随意 fork**：代码为 GPL-3.0；默认枪包资源为 CC BY-NC-ND 4.0，fork 后再分发仍受其约束（见 [`LICENSES.md`](LICENSES.md)）。
>
> 本分支（26.3）不在持续更新的两条版本线之列；是否继续维护由作者视需要决定（不定时）。

### 26.3 开发版里可以做什么？

**[从第一张工作台开始：玩家图文指南](docs/PLAYER_GUIDE_26_3.md)** · [实机图册](docs/SCREENSHOTS_26_3.md) · [枪包 Wiki：26.3 与上游的差异](docs/wiki/GUNPACK_26_3.md) · [变更清单](docs/CHANGELOG_26_3_R1.md#120-r1-hotfix2)

- **陈列和收纳**：对准挂板空格，先看手中物品的放置预览；也能用可锁展示柜陈列，用分级弹药库收纳。[展示墙实图](build-reports/visual/44417531060-tacz_display_wall.png) · [功能与测试范围](docs/investigations/PORT_GAPS_26_3_VALIDATION.md)。
- **调自己的持枪位置与准星**：持枪按 **Esc → TaCZ 持枪与准星**。位置按本机启动器账号保存；准星可以只改一把枪，或给整个类别设默认。[玩家设置指南](#玩家设置与普通合成) · [两把同类枪的 HUD 对照](build-reports/visual/44482591156-hud-rules.png)。
- **制作和改装**：先在原版 3×3 合成枪械制造台，再到专用台制作枪、配件或弹药。多装几个枪包时，同名工作台过滤规则不再互盖，客机也不会因为服主只写黑名单就看到空台子。新默认内容包括 QR-24、SVD、.300 BLK 与瞄具增高座。[操作与配方排查](docs/PLAYER_GUIDE_26_3.md#做台子找配方装配件)。
- **看清镜内与墙面**：UH-1 显示距离，XL50 的白热目标会被墙挡住。想在夜间看枪口和爆点附近的墙地一闪，可分别打开「枪口近场散射」「爆炸近场散射」（默认关）；保留枪包镭射光束，不另画落点。[开关与远墙对照](docs/PLAYER_GUIDE_26_3.md#在暗处试墙面和地面的补光)。
- **地上的枪仍可见**：没有可用低模时，默认从 8 格起改用枪包槽位图；近处、手持和墙上展品不受这个回退影响。[远处的 3D／图标对照](docs/SCREENSHOTS_26_3.md#第三人称与地上的枪)。

| 改装完成的 QR-24 | 原包 RPG-7 的游戏内爆点补光（Reimagined） |
|---|---|
| ![QR-24 持枪与改装进度](build-reports/visual/44417531060-tacz_default_refit.png) | ![引爆瞬间照亮爆点附近的墙地](build-reports/visual/44626162782-reimagined-act-tacz_surface_rpg_on.png) |

**下载要分清：**下表是已发布文件。复现本页的工作台、掉落枪和实体补光，请用 [PR #124 的 `a28882da` 测试 ZIP](https://github.com/q14433686-arch/TaCZ_Refabricated_Unofficial/actions/runs/44640438182/artifacts/14587040861)，解压取 JAR；也可[从对应源码构建](#9-从源码构建)。`a14e06e3` 只有墙地补光，没有盔甲架和展品这一层。测试产物有保留期限，版本字符串相同不代表内容相同。

本分支当前源码版本为 **`1.2.0+fabric.26.3.R2-hotfix2`**（R2-hotfix2 对齐 Neo 1.2.0 R1-hotfix 的 Lua 沙箱安全加固、低帧率连射渲染帧轮询与 ClothConfig 警告页背景去重，并同步上游 1.2.0-hotfix2 的默认枪包 66 项资源、展示柜锁手势与退弹循环，见[变更说明](CHANGELOG.md)。R2-hotfix 修复 26.x 新渲染管线下闪光盾玻璃不透明、展示柜玻璃裁剪实体半透明层的两处回归）。26.3 从 1.2.0 起重新以 R1 计数，R1-hotfix 修复开启改进透明度（OIT）时开枪崩溃，R1-hotfix2 修复 Iris 1.12.x（含 Vulkan 后端）下的一组崩溃、镜片发暗与热成像染色问题。R2 加入 LRTactical 原作内容对齐、近战连击修复、假人（Mannequin）兼容修复，以及准星编辑器的 CS2 / 无畏契约准星码导入导出，见[变更清单](docs/CHANGELOG_26_3_R1.md)。以 `0.7.0-forge1.1.8-hotfix` 为基线，已移入上游 **1.2.0-hotfix 的部分能力**，不声明完整 1.2.0 枪包兼容，也不需要安装 1.21.1 的 SimpleBedrockModel。[26.3 移植现状与剩余差异](docs/investigations/PORT_STATUS_26_3_R1.md) · [早期玩家验收台账](docs/investigations/FABRIC_120_PLAYER_CHECKLIST.md) · [移植账本](docs/investigations/FABRIC_120_PORT_26_3.md) · [三条旧线的平行移植指南](docs/lineage/26.3-backports/README.md)。

[下载构建](https://github.com/q14433686-arch/TaCZ_Refabricated_Unofficial/releases)
· [CurseForge](https://www.curseforge.com/minecraft/mc-mods/unofficial-tacz-refabricated)
· [问题反馈](https://github.com/q14433686-arch/TaCZ_Refabricated_Unofficial/issues)
· [直接上游](https://github.com/Sh1roCu/TACZ-Refabricated/tree/1.21.1)
· [原始 TaCZ 项目](https://github.com/MCModderAnchor/TACZ)

### 选择你的 Minecraft 版本 / Pick your Minecraft version

| Minecraft | 状态 | Java | 源码分支 | 已发布的文件 |
|---|---|---|---|---|
| **26.4.1** | 持续更新 · 最新版本线 | 25 | [`26.4.1`](https://github.com/q14433686-arch/TaCZ_Refabricated_Unofficial/tree/26.4.1) | [1.2.0 R1-hotfix2](https://github.com/q14433686-arch/TaCZ_Refabricated_Unofficial/releases/tag/26.4.1%E7%9A%84mod%E6%96%87%E4%BB%B6_1.2.0_R1_HOTFIX-2) |
| **26.4** | 视作者需要维护（不定时） | 25 | [`26.4`](https://github.com/q14433686-arch/TaCZ_Refabricated_Unofficial/tree/26.4) | [1.2.0 R2-hotfix2](https://github.com/q14433686-arch/TaCZ_Refabricated_Unofficial/releases/tag/26.4%E7%9A%84mod%E6%96%87%E4%BB%B6_1.2.0_R2_HOTFIX-2) |
| **26.3** | 视作者需要维护（不定时） | 25 | [`26.3`](https://github.com/q14433686-arch/TaCZ_Refabricated_Unofficial/tree/26.3) | [1.2.0 R2-hotfix2](https://github.com/q14433686-arch/TaCZ_Refabricated_Unofficial/releases/tag/26.3%E7%9A%84mod%E6%96%87%E4%BB%B6_1.2.0_R2_HOTFIX-2) |
| **26.2** | 视作者需要维护（不定时） | 25 | [`26.2(main)`](https://github.com/q14433686-arch/TaCZ_Refabricated_Unofficial/tree/26.2%28main%29) | [1.2.0 R2](https://github.com/q14433686-arch/TaCZ_Refabricated_Unofficial/releases/tag/26.2%E7%9A%84mod%E6%96%87%E4%BB%B6_1.2.0_R2) |
| **26.1.2** | 视作者需要维护（不定时） | 25 | [`26.1.2`](https://github.com/q14433686-arch/TaCZ_Refabricated_Unofficial/tree/26.1.2) | [1.2.0 R2](https://github.com/q14433686-arch/TaCZ_Refabricated_Unofficial/releases/tag/26.1.2%E7%9A%84mod%E6%96%87%E4%BB%B6_1.2.0_R2) |
| **1.21.11** | 持续更新 · 最旧版本线 | 21 | [`1.21.11`](https://github.com/q14433686-arch/TaCZ_Refabricated_Unofficial/tree/1.21.11) | [1.2.0 R2-hotfix](https://github.com/q14433686-arch/TaCZ_Refabricated_Unofficial/releases/tag/1.21.11%E7%9A%84mod%E6%96%87%E4%BB%B6_1.2.0_R2_HOTFIX) |

表内各线都需要对应 MC 版本的 Fabric API 和 Forge Config API Port。本文环境表和下方测试只对应 **26.3**。

> 仓库源码已使用 R2-hotfix2 版本号；上表 26.3 条目指向本次发布的 1.2.0 R2-hotfix2 文件（[tag](https://github.com/q14433686-arch/TaCZ_Refabricated_Unofficial/releases/tag/26.3%E7%9A%84mod%E6%96%87%E4%BB%B6_1.2.0_R2_HOTFIX-2)）。

---

## 1. 支持环境

| 项目 | 26.3 分支要求 |
|---|---|
| Minecraft | **26.3** |
| 加载器 | **Fabric Loader 0.19.5+** |
| Java | **25+** |
| Fabric API | 需要安装；R2-hotfix2 构建使用 **0.160.7+26.3** |
| Forge Config API Port | **26.3.0+，硬依赖** |
| 本 mod | **`1.2.0+fabric.26.3.R2-hotfix2`** |

这里只提供 Fabric 构建，不能与 Forge / NeoForge 版 TaCZ 或 LRTactical 混装。

下列是 26.3 的可选集成，不是硬依赖。[JEI 与 REI 的普通配方及枪包重载](docs/investigations/ORDINARY_CRAFTING_26_3.md)已在两个独立客户端作业验证；不据此推断其他模组组合也已通过。

| 可选 mod | R1 编译 pin / 建议版本 | 用途 |
|---|---|---|
| JEI | 编译 pin **31.8.0.48**（beta） | 内置 Ammo Query 与工作台类别 |
| REI | 编译 pin **26.3.823**（+ Architectury **22.0.3**） | 内置 Ammo Query 与工作台类别 |
| Zoomify | 编译 pin **2.16.3+26.3** | 开镜时按缩放倍率修正 FOV |
| Shoulder Surfing Reloaded | 编译 pin **26.3-5.2.0+fabric** | 第三人称肩视准星与举枪状态兼容 |
| Carry On | 建议 **>=2.12.0**（26.3 正式版） | A/B/C 多格工作台的搬运兼容 |
| Player Animation Library (PAL) | 编译 pin **1.2.7+26.3**（beta） | 第三人称四层动画兼容 |
| Yes Steve Model (YSM) | 客户端 mod id **`yes_steve_model`** | 玩家模型/动画；TaCZ 侧提供状态门面与第一人称渲染归属握手，见 [YSM_COMPAT.md](docs/YSM_COMPAT.md)（YSM 侧 compat 尚未恢复，装在一起暂无枪械动画） |

---

## 2. 新增 API 与功能

- [可替换弹药源 API](docs/AMMO_SOURCE_API.md)：下游可在不混入 TaCZ 内部背包代码的情况下，
  为特定实体/枪械提供只读查询和服务端消费弹药源；
- 稳定的具名 gameplay / Lua dispatch hooks，避免扩展依赖编译器生成的 `lambda$...` 名称；
- [Carry On 2.11+ 工作台兼容](docs/CARRYON_COMPAT.md)：从任一半格搬运、原子放下多格结构，
  并在 Carry On 的 `ItemStackTemplate` 渲染路径恢复枪包 `BlockId`；
- 内置 JEI/REI **Ammo Query**：从每一种已被加载枪械使用的弹药反查兼容枪械，排序、前 60 项
  固定显示和 overflow 轮换在两个 viewer 中共享同一份数据；
- 远程枪包同步完成后合并请求并刷新已安装的 recipe viewer，避免首轮注册早于网络 cache 时
  显示陈旧类别/查询数据；
- 同步 26.2 R3-hotfix4 的工作台、雕像与标靶方块修复，并按 26.3 的档案和皮肤 API 适配；
  同时修正标靶矿车的同类空 UUID 和皮肤解析问题。R1-hotfix3 让查得真实 UUID 的方块档案
  继续由客户端动态解析皮肤；隔离桩回归已通过，尚未实机验证，见下方变更清单。

**1.1.8 时期的 26.3 R1-hotfix3** 历史变更见 [`docs/CHANGELOG_26_3_R1.md`](docs/CHANGELOG_26_3_R1.md)：
渲染底层 renderpearl 迁移、第一人称拆分、shaderc 着色器、Iris 26.3 裁剪判定重做、26.3 战利品表/配方 codec/
配方同步行为修复、枪包同步后的 JEI 刷新改为捕获 JEI 生命周期 listener（不再伪造配方更新事件）、
弹孔朝向修复、YSM（Yes Steve Model）状态门面与第一人称渲染归属握手，
以及 REI / Zoomify / Shoulder Surfing Reloaded / Carry On 26.3 兼容恢复。以下为 26.2 线的历史 release 摘要
（26.2 R2 详情见 [`docs/archive/CHANGELOG_26_2_R2.md`](docs/archive/CHANGELOG_26_2_R2.md)）：

**26.2 R3-hotfix2**：在 R3-hotfix 基础上同步 1.21.11 线的第一人称手部错位
修复——中和 vanilla 1.21.9+ 写入手臂的 `zRot=±0.1`，恢复全枪械第一人称手部与枪身的
authored 对齐（实机验证待补）；其余内容不变。

**26.2 R3-hotfix**（已发布）包含 R3 主线增量及本次透明问题热修（除标注「待实测」的项外均实机 PASS）：

- **Mac + Iris 光影世界透明修复**：限制 scope-mask 注入到 HAND 程序，世界/地形 shader 保持原生字节内容；同时为 `tacz_ScopeMaskSampler` 选择不与 Sodium 地形 sampler 冲突的 unit。Mac 新构建已实机确认问题消失。
- **日志、配方和交互清理**：修复枪械工作台空 ingredients WARN、26.2 船实体 whitelist 整体加载失败、Glock 17 举枪幽灵音效，并移除 Iris 常见管线重复分配及空目镜几何误报。
- **内置 TML**（见第 3 节与 [`docs/MESH_LOADER.md`](docs/MESH_LOADER.md)）：`model_type: "mesh"`
  高模枪渲染 + 第一人称 GPU 静态烘焙;
- **世界语境 GPU 烘焙**：其他玩家手持、掉落物、展示框/展示台上的高模枪也走常驻 VBO 烘焙
  （每枪每帧只传骨骼矩阵），配光照量化档 LRU 缓存与每帧烘焙额度，多人场景帧数不再被
  逐顶点 CPU 变换吃掉（**光影下的世界枪照明仍待实测**，异常时游戏内关 `MeshGpuWorld` 即回退）;
- **镜内裁剪三件套**：光影下开镜时，第一人称手臂、瞄具挂载文字（如 MK5HD
  弹药计数）与准星一样被裁剪在目镜圆孔内，不再穿出镜筒;
- **瞄具文字内容修复**：枪包把显示串直接内联在 `text_key`（如 `%ammo_count%`）
  时不再出现 `Format error: ...` 前缀（26.2 移植期 `I18n.get` 误用回归）;
- **检视动画修复**：开镜时触发检视不再不可打断（开火/换弹可正常打断）;
- **跨包合成修复**：社区枪包被升级工具转成新 `tacz:nbt` 材料写法后「配方不显示也合不出来」
  的问题修好了（`TaczNbtIngredient` + JSON 归一化）;
- **开镜距离补偿**：开镜放大后，镜内的掉落物/第三人称高模枪不再因为「裸眼距离超阈值」
  退化成低模立方体（阈值按当前放大系数换算，整屏变焦与 PIP 都适用）——**待实测**;
- **二次渲染下的镜内高模枪修复**：开着 PIP 二次渲染时，视野内的高模枪在镜内也是未烘焙
  立方体的问题已修（与 1.21.11 / 26.1.2 姊妹线同因同修）——**根因由实机日志证明，
  修复效果待实测**;
- **配置持久化修复**：游戏内配置界面保存后**真的写回 TOML** 了（此前 FCAP 26.x 的保存
  断桥让保存只改内存、重启即「配置重置」）;
- **PIP 若干修复与新配置项**（倍率下限闸门、`ScopePipRerenderInterval`、
  `ScopePipShadowScale` 热应用等）。**全部 `ScopePip*` 玩家项现在都在游戏内配置界面里**
  （Mod Menu → Timeless and Classics Guns → 齿轮 → 「渲染」分类，见 §4.2），
  不再需要手动编辑 TOML。

### 玩家设置与普通合成

持枪交互默认用 **K**；26.3 原版的 **O** 会打开好友界面。沿用 `options.txt` 的玩家可在「按键绑定」里改键，无须删除配置。

**调整第一人称持枪位置和准星**：手持枪械，按 **Esc → 左下角「TaCZ 持枪与准星」**。也可在按键绑定里给编辑器设快捷键（默认未绑定）。这两项无需 Cloth Config。界面实图：[持枪位置](build-reports/visual/44464116067-tacz_view_tuning_moved.png) · [准星调色](build-reports/visual/44469134375-tacz_view_tuning_colors.png)。

- **持枪位置**：拖动 X/Y/Z 或输入三位小数，正数分别向右、向上、拉近。设置对本账号所有 TaCZ 枪生效；开镜、改装时回到枪包的位置，不改第三人称、世界 FOV 或弹道。
- **准星 → 样式**：默认仍是静态。切到「间距：动态」后，每发本地击发都会把准星逐渐撑开，连发可叠加，停火后收回；即使枪械的散布不变也有效。[零散布三连发实景对照](build-reports/visual/44475620919-hud-shot-comparison.png)。可分别调「单发扩张量」「回收时间」和「枪械散布」。最后一项设为 **0%** 就只看开火反馈；非零时还叠加姿态、配件／射击模式及热量的散布提示。「试播开火」只播放右侧预览，不消耗弹药。
- **[自定义圆环](build-reports/visual/44475620919-tacz_view_tuning_ring_editor.png)**：在「样式」选择「自定义图形」，点底形切到「圆环」。在「形状」调**圆环内半径、粗细、纵向比例、点径和描边**；纵向 100% 是正圆，关掉中心点就得到空心环。也可选十字、T 字、左右双线、方框或**四段弧**（四条斜向圆弧，弧长可调）。「更多」页可调**描边宽度、颜色和不透明度**，并可加一组**外线**（无畏契约式，仅十字／T 字／双线）：动态间距时可选两组线都张开、只张开外线、只张开内线或都不动。几何量可拖动或直接输入到 **0.01 个界面像素**；负间距会让线条向中心收拢。[全部数值范围、设计参考和验证方法](docs/investigations/HUD_RETICLE_26_3.md)。
- **准星 → 分配**：选「默认」「武器类别」或「指定单枪」。可定位到手中武器，用箭头切换，或按名称／ID 查找。选目标后编辑样式或导入 HUD 码；**单枪优先于类别，类别优先于账号默认**。「移除覆盖 · 恢复继承」会重新跟随上一级，不是恢复出厂样式。
- **榴弹阶梯**：在「样式 → 自定义图形」中选择「榴弹阶梯」。它是中心下方三道横线的游戏 HUD，不提供距离或弹道预测。默认包的 `tacz:m320` 和 `tacz:rpg7` 同属 `rpg`；只想给 M320 换阶梯，就分配给「指定单枪」，不要改整个类别。[同类两把枪的实景对照](build-reports/visual/44482591156-hud-rules.png) · [分配页实图](build-reports/visual/44482591156-tacz_view_tuning_m320_rule.png)。
- **内置预设／PNG**：都能改尺寸和纵横比例，保留原图中心、留空或换点。动态下，默认点和纯点设计固定点心，只移动四个外部刻度。资源包图片放在 `assets/tacz/textures/crosshair/custom.png`；此设置不替换镜内分划或命中标记。
- **颜色**：八个色块可一键选色，也可拖动色相、饱和度、明度，或输入 `#RRGGBB`；不透明度单独设置。右侧用深浅两种底色预览。
- **分享**：「准星 → 分享」导出 `TACZ-HUD3:`，也能导入旧的 `TACZ-HUD2:`、`TACZ-HUD1:`（旧码导入后外观不变：1 像素黑描边、无外线）；「持枪位置」仍只处理 `TACZ-POS1:`。码不含 PNG 文件。导入先到预览；错页、未知版本或越界值不会覆盖设置。
  - **动态圆环示例**（带中心点，仅开火时张开）：`TACZ-HUD3:DESIGNER,DOT_1,RING,ORIGINAL,5,FF00FF,16.00,4.00,2.00,1.75,100,2.99,255,0,9.37,7.25,1500,1.00,000000,255,35,2.00,10.00,1.00,90`。想收得快些，可把「回收时间」调回默认 300 ms。同一准星的 HUD2 写法 `TACZ-HUD2:DESIGNER,DOT_1,RING,ORIGINAL,5,FF00FF,16.00,4.00,2.00,1.75,100,2.99,255,0,9.37,7.25,1500` 仍可导入。
  - 旧方框码仍可用：`TACZ-HUD1:DESIGNER,DOT_1,BOX,ORIGINAL,5,FF00FF,16,4,2,3,150,5,255,100`。
- **从 CS2 / 无畏契约导入**（[#139](https://github.com/q14433686-arch/TaCZ_Refabricated_Unofficial/issues/139)）：在「准星 → 分享」直接粘贴 CS2 分享码（`CS…`，旧的 `CSGO-…` 也认）、CS2 控制台指令（`cl_crosshair…`，可多行）或无畏契约准星代码（`0;P;…`），会自动识别。导入时按**当前窗口高度和界面缩放换算一次**，变成普通的自画准星，之后改窗口大小不会再跟着变；状态栏写明「近似导入」并列出没能转换的设置（如分离线、跟随后坐、开镜圆点、无畏契约的开镜／狙击准星）。反过来，「复制为 CS2」「复制为无畏契约」导出近似代码（仅自画准星）。目标是看起来相近，不复刻对方游戏的散布算法。例：TenZ 的无畏契约准星 `0;P;c;5;h;0;0l;4;0o;2;0a;1;0f;0;1b;0`。[换算规则与限制](docs/investigations/HUD_RETICLE_26_3.md#导入-cs2--无畏契约准星)。
- **按账号保存**：本机 `config/tacz/view-profiles/<启动器账号 UUID>.json`，不经过服务器。首次没有个人文件时，沿用旧 `config/tacz-client.toml` 的持枪和准星值；点保存后分开，不回写共享值。旧文件没有记录数值原本属于谁，无法还原以前被盖掉的设置。同一 UUID 仍是同一份档案。「重置」只改当前目标或持枪位置；取消／Esc 丢弃本次全部草稿。

**进服后查不到普通合成？** 原版 3×3 工作台制作的枪械制造台、弹药箱等，不是枪包专用工作台里的配方。此版不再让晚到的枪包同步重载整个 REI；内置的普通合成也增加了配方书解锁条件（例如取得铁块可解锁 `tacz:gun_smith_table`）。客户端更新可修正 REI 的刷新；配方书解锁需要服务器也装新版。[分清 REI、配方书与服务器匹配](docs/investigations/ORDINARY_CRAFTING_26_3.md)。

---

## 3. 项目范围

本仓库包含：

- TaCZ 的 Fabric 26.3 端口及随上游带来的默认枪包；
- 为 26.x API 改写的网络、资源加载、GUI 和渲染接线；
- 一套内置的 **LRTactical 兼容框架**；
- 内置的 **TacZ Mesh Loader [TML]**（`model_type: "mesh"` 高模 poly_mesh 渲染，
  移植自 VellEagle 的 [TacZMeshLoader](https://github.com/VellEagle/TacZMeshLoader)，GPL-3.0。
  符合条件的枪体网格可复用常驻 GPU 缓冲；不等于给挂板上的每件普通枪或散装配件烘了一份整模。
  世界语境有近距全模豁免与顶点预算保护。依赖外置 TML 的枪包在本 mod 下
  视为依赖满足（`provides: ["taczmeshloader"]`）。范围、配置与已知边界见
  [`docs/MESH_LOADER.md`](docs/MESH_LOADER.md)）；
- **实验性近场光效（默认关闭）**：客户端「渲染」中可分别开启枪口墙地补光、旧枪包击发曝光和爆点墙地补光；RPG 发射和远处爆点分开。除不透明整面地形外，附近的盔甲架、装备、普通展品和架体也可受光；原本全亮的内容保持原样。不放光源方块，不额外绘制镭射落点或全屏闪白。[配置、公式与多人预算](docs/investigations/SURFACE_LIGHT_26_3.md)。
- **无 LOD 的掉落枪**：默认从 8 格起用该枪包的 `slot` 图标，不隐藏掉落物。有作者低模时沿用原选模，没有图标则保留 3D。近处堆枪也卡可把客户端 `DroppedGunSpriteDistance` 设为 `0`；`-1` 关闭图标回退。见[选路、实测方法与取舍](docs/investigations/DROPPED_GUN_LOD_26_3.md)；
- 若干可选模组的兼容接线。

这不代表本项目是 TaCZ 或 LRTactical 的官方版本，也不代表所有第三方枪包、
战术装备包或 shader pack 都已经兼容。

### LRTactical 的准确范围

本分支的 `fabric.mod.json` 通过 `provides: ["lrtactical"]` 提供依赖标识；源码中已接入
melee、consumable、detonator，以及 explode / sticky / smoke / stun / effect-cloud
五类 throwable 的数据加载和基础运行路径。

**原作内容（开发中，26.3 线）**：经 LRTactical 作者非正式许可
（[原作 #28](https://github.com/LesRaisins-Studios/LesRaisins-Tactical-Equipements/issues/28)，仅限移植版、不得拿去卖），
本分支开始附带原作的模型、贴图、动画、音效和内容数据：
M67、RGN、烟雾弹、闪光弹、C4、燃烧瓶，三把近战武器，十种消耗品，闪光盾，以及 LR 锻造台的原作外观。
背刺附魔、易燃效果（火焰伤害 ×2）、投掷物/近战的 display 音效与手雷弹跳声也已接上；
近战武器的第三人称动画需要另装 [Player Animation Library](https://modrinth.com/mod/player-animation-library)
（与 TaCZ 枪械第三人称动画用的是同一个可选依赖），没装时退回原版持握姿势。

和原作一致的玩法细节：

- 近战：左键轻击、右键重击，可连击；持近战武器时左右键不会挖方块、放方块或开门，
  要和方块交互请按住 TaCZ 交互键（默认 K）；
- 闪光盾：主手持着就会挡住正面伤害（含子弹）并消耗耐久，被斧子打中会暂时失效；
  左键是推击（不会挖方块），按住右键约半秒放出闪光，致盲前方的生物；
- 消耗品：右键一次开始使用，松开也会继续，再按一次右键取消；
- 手雷爆炸时，附近玩家的画面会震动；闪光弹致盲并耳鸣；
- 铁砧不能把两个不同的 LR 物品合在一起（例如拿棒球棍修匕首）；
- LR 的创造栏分页也有枪包筛选侧栏；在工作台里选中 LR 物品时，同样显示所属包的信息和链接按钮。

仍未实现：投掷物 JSON 的 `destroy_multiplier`（爆炸破坏力倍率）不生效，原版 `explode` 没有这个参数。

同时必须说明：

- 这**不是正式授权**。原作美术由多位作者完成，任一作者提出异议，相关文件会在下一个版本移除；
- 这些美术资源仍是 **All Rights Reserved**，不因放进本模组而变成 GPL，请勿单独提取或转发；
- 原作资源已全部附带（清单里没有 `defer` 项）；个别玩法细节与原作的差异见 `docs/PORTING_NOTES.md`；
- 已附带资源的物品是否在游戏内表现正常，以发布说明中的实测结论为准；
- `provides` 只能满足 Fabric 的依赖 ID 检查，不等于任意 LRTactical 内容包都能直接运行；
- 本移植产生的问题请反馈到本仓库，不要要求原作者为本端口提供支持。

逐文件来源见 [`LRTACTICAL_ASSETS.tsv`](LRTACTICAL_ASSETS.tsv)，许可依据与移除流程见
[`LICENSES/LRTactical-Assets.NOTICE.md`](LICENSES/LRTactical-Assets.NOTICE.md)。

---

## 4. 瞄具渲染：默认与上游一致，实验性画中画（PIP）可选

### 4.1 默认路径：目镜掩码

**TaCZ 直接上游的瞄具不是 Picture-in-Picture，也不会为镜片再渲染一次世界。这一事实没有变化。**

人工核对直接上游 1.21.1 的提交
[`d290355`](https://github.com/Sh1roCu/TACZ-Refabricated/commit/d2903554da039d2355920953a81447784a3f2be2)
中 `BedrockAttachmentModel` 与 `BedrockGunModel` 后，可以确认：上游在当前第一人称场景中
使用 stencil 值控制目镜、镜身、准星和枪体片元；镜片后看到的
仍是同一次世界渲染。它没有第二台相机，也没有第二次 `renderLevel`。

26.3 沿用 26.2 的**离屏目镜掩码**，无法沿用上游的即时 stencil 调用与绘制时序，因此改为：

1. 把目镜几何写入一张离屏**掩码纹理**；
2. 枪身、相关配件、枪口火光和准星的 shader 采样该掩码并按区域丢弃片元；
3. 世界场景本身仍只渲染一次。

这张目镜掩码本身**不是第二份世界画面**。默认配置下「镜内放大」依旧来自
整屏 FOV 变焦，镜筒周围的画面会跟着放大——与上游行为一致。代码中的
`PictureInPictureRenderer` 仅用于枪械工作台的 GUI 模型预览，与瞄具实现无关（本节的
画中画是 `ScopePipRenderer`，二者是两套东西）。

**26.3 的枪包镜片与 PIP 是两个独立选项。** `EnableExperimentalScopeLens`（默认开）按当前筒镜 display 的 `scope_lens` 在目镜内处理世界画面的拷贝；关掉可恢复无镜片处理的画面，不改变倍率。`EnableScopeThermal`（默认开）只控制热源采集，关掉后热成像镜回到其光学偏色。白热模式下，符合条件且未被方块遮住的实体模型显示为亮色；类型标签 `tacz:thermal_imaging/blacklist` 优先于 `whitelist`。纯红点通道不应用该镜片。XL50 已在普通客户端和固定 Iris 测试光影中验证可见热源、遮挡与经典/PIP 恢复；[验证环境与边界](docs/investigations/PORT_GAPS_26_3_VALIDATION.md)不代表所有光影包。

Iris 有单独的 HAND shader 接线；其他 shader pack 仍可能改写自定义管线的最终效果。
Sulkan 目前没有等价接线，检测到时会回退到不启用镜内掩码裁剪的普通瞄具几何。

### 4.2 实验性镜内画中画（Scope PIP）：默认关闭，按需开启

26.2 在历史版本中（[PR #66](https://github.com/q14433686-arch/TaCZ_Refabricated_Unofficial/pull/66)）
新增了可选的镜内画中画：**镜筒外保持 1×，只有镜片内按瞄具倍率放大**。这是对上游行为的
刻意偏离，属于**实验性功能**：

- **PIP 默认关闭**（`ScopePipEnable=false`）：使用整屏 FOV 变焦，枪包镜片效果另行控制；
- 两种镜内成像方式：**重投影**（默认；复用已渲染好的主画面，代价小，但高倍镜下镜内偏软）
  与**二次渲染**（`ScopePipRerender=true`；用窄 FOV 把世界真画一遍，镜内原生分辨率，
  代价是每帧多一遍完整世界渲染）；
- 光影包（Iris）下也可用：光影开启时镜内走独立的第二世界渲染通道，需额外开关放行（见下）；
- 对 Sodium、Voxy、Physics Mod 的投影同步做了专门处理，但兼容面仍在扩大中。

#### 开启教程

**这些项都在游戏内配置界面里**，正常情况下不需要手动改文件。

1. 装 [Mod Menu](https://modrinth.com/mod/modmenu) 与匹配的 Cloth Config API（配置齿轮的界面）；
   要在光影下开 PIP 再装 [Iris](https://modrinth.com/mod/iris)。
2. **Mod 列表 → Timeless and Classics Guns → 齿轮（配置）→「渲染」分类**
   （界面是一个全局列表，可直接搜条目名；没有「客户端」这一层），
   在「瞄具画中画（PIP）」一组里改：

   | 界面里的名字 | 对应 TOML 键 | 什么时候要开 |
   |---|---|---|
   | 瞄具画中画（PIP） | `ScopePipEnable` | 主开关，先开它 |
   | PIP 二次渲染模式 | `ScopePipRerender` | 想「镜内真能瞄准」就开它（高倍镜强烈建议） |
   | 允许在光影下开启 PIP | `ScopePipAllowShaderPacks` | 用光影时额外开它 |
   | 最低倍率 / 分辨率比例 / 重渲染频率 / 共享变焦 / 锐化 / 独立管线 / 阴影缩放 | 同名 `ScopePip*` | 按需微调，不动也能用 |

3. 界面里保存后**立即生效，不需要重启**；唯一的例外是 `ScopePipShadowScale`
   （镜内阴影贴图比例）—— 它在瞄具管线构建时读取，改完需**重启游戏或切换维度**。
4. 界面保存会**真的写回** `.minecraft/config/tacz-client.toml`（R3-hotfix 修好了 FCAP 26.x
   的保存断桥），重启后配置仍在。**注意**：修复前 TOML 里已经写死旧值的字段不会
   自动更新，需要在界面里改一次并保存，才会被新值覆盖。

不装 Mod Menu、或习惯直接改文件也可以：编辑 `.minecraft/config/tacz-client.toml`
的 `[render]` 段，**改完重启游戏**生效。TOML 同时是**唯一**能改到「没进界面」那几项的
地方：`ScopePipDebug*`（诊断输出）、`ScopePipMinAimingProgress`、
`ScopePipReleaseIdlePipeline` / `ScopePipIdleReleaseDelayFrames`（空闲释放策略），
以及与 PIP 无关的 `AimingSwayIntensity`（开镜持枪晃动倍率）。

最小开启（无光影环境）等价于：

```toml
[render]
ScopePipEnable = true        # 总开关，默认 false
# ScopeMaskEnable = true     # PIP 依赖目镜掩码定位镜片；该项默认即 true，勿关
```

高倍镜（6×/8×）建议同时开二次渲染，镜内不再受「屏幕分辨率 ÷ 倍率」的上限约束：

```toml
ScopePipRerender = true      # 镜内原生分辨率；每帧多一遍完整世界渲染
```

光影包（Iris）环境还需显式放行；二次渲染 + 光影时建议保持管线隔离默认开启：

```toml
ScopePipAllowShaderPacks = true   # 默认 false 是保守默认，不是已知不兼容
# ScopePipIsolatePipeline = true  # 默认 true：镜内那一遍用独立 Iris 管线，避免时域效果污染主画面
# ScopePipShadowScale = 0.5       # 镜内阴影贴图比例，默认值可省约 3/4 的镜内阴影开销
```

可选微调（前两项界面上都有）：`ScopePipSharpness`（重投影模式镜内锐化，默认 0.5）、
`ScopePipWorldZoomShare`（把多少倍率还给世界画面：0 = 纯 PIP、1 = 等同关闭，默认 0）；
`AimingSwayIntensity`（开镜持枪晃动倍率，默认 1.5，高倍镜下可适当调高）**只能在 TOML 里改**。

注意两点：Sulkan 渲染器下目镜掩码本身会回退，PIP 随之无条件停用；若 PIP 运行中出现渲染
故障，它会在日志报错后自动停用当次会话，在界面里关掉「瞄具画中画（PIP）」（或把 TOML 里的
`ScopePipEnable` 改回 `false`）即完整回到默认行为。

#### 实验性声明

**PIP 是实验性功能，出 bug 完全正常。** 可能出现的问题包括但不限于：高倍镜画质不及预期、
光影下镜内外色调差异、帧率大幅下降（尤其二次渲染 + 光影，帧率约减半）、以及个别渲染模组
组合下的画面异常。遇到问题先把 `ScopePipEnable` 改回 `false` 复测，确认与 PIP 相关后再反馈，
并附上：全部 `ScopePip*` 配置取值（配置界面里能看到全部名字与当前值）、光影包名称、
以及 Sodium / Iris / Voxy 等渲染模组版本。
不打算尝鲜的玩家无需任何操作，默认路径不受该功能影响。

---

## 5. 安装

> 选已发布版或本页开头的开发测试包，二者只装一个。测试包要先解压 Actions ZIP；联机测试枪包同步和配方书时请让客户端、服务端使用同一构建。

1. 安装 Minecraft 26.3、Fabric Loader 0.19.5+ 与 Java 25+；
2. 安装 Fabric API 和 Forge Config API Port 26.3.0+；
3. 从 [Releases](https://github.com/q14433686-arch/TaCZ_Refabricated_Unofficial/releases)
   下载明确标注为 **26.3 / Fabric** 的构建；
4. 把三个 mod 的 `.jar` 放入 `.minecraft/mods/`；
5. 启动游戏。第三方枪包按下一节安装。

不要只看文件名中的 `1.2.0`：还必须核对 Minecraft 版本与加载器。

---

## 6. 第三方枪包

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

现代布局的 1.20.1 枪包如果需要导出新版覆盖层，另见[先检查、后导出](docs/GUNPACK_CONVERSION_26_3.md)。这不是上面的遗留目录转换。

### 版本约束

枪包的 `gunpack.meta.json` 通过 `dependencies.tacz` 检查模组版本。本线按 `1.2.0` 比较，`+fabric.26.3.R2-hotfix2` 是构建元数据，不参与排序。要求 `>=1.2.0` 或 `>=1.1.8` 的包可以通过这项检查；锁定 `=1.1.8` 或要求 `<1.2.0` 的包则不会通过。通过版本检查不等于枪包的所有功能都已兼容。

### 枪包 lang 文件写错时的表现（26.3）

Minecraft 26.3 收紧了翻译加载：**任意一个**资源包里的 `assets/<ns>/lang/<code>.json` 解析失败
（少逗号、多逗号、根不是对象等），vanilla 会放弃加载**全部**翻译，整局游戏静默退回内置英文、
所有 mod 文本显示为 `item.xxx` 一类的原始键；没有弹窗，只在 `latest.log` 里留下一行
`WARN ... Unable to load languages: [...] (com.google.gson.JsonSyntaxException: ...)`。
26.2 及更早版本只会跳过那一个文件（`Skipped language file`）。本仓库把 `tacz/` 下所有枪包合并成一个
资源包，所以一个第三方枪包的一个坏文件就能触发（已知实例：Enlisted Gun Pack v1.2.1.3 的
`assets/ww/lang/en_us.json`）。

本分支在枪包资源层加了一道保底（`GunPackLangCompat`）：合法文件原样放行；不合法的文件会被就地
修补成合法 JSON（能救回的 `"key": "value"` 条目保留，其余丢弃），并在日志里以 `[GunPackLang]`
开头的 WARN 指出是哪个枪包的哪个文件、原始错误是什么。这是**绕过**而非根治；截至写入时
仅 CI 编译通过，**尚未经 26.3 实机验证**（见 [`docs/CHANGELOG_26_3_R1.md`](docs/CHANGELOG_26_3_R1.md) §3）；
请把 WARN 里的文件与错误转告枪包作者修正。

### 依赖 TacZ:Arcana 的内容

本仓库不提供 Arcana，也没有实现 Arcana 的 API 或资产保护/加载流程。
截至 **2026-08-12** 核对，[Arcana 的官方发布页](https://www.curseforge.com/minecraft/mc-mods/tacz-arcana-timeless-and-classics-guns)
提供的是 **Minecraft 1.20.1 Forge** 文件；因此明确要求 Arcana 的内容不能视为本 Fabric
26.x 端口的受支持内容。

请先查看内容包作者列出的前置依赖。紫黑贴图或模型缺失本身不能证明“这个包一定依赖 Arcana”，
也可能是目录层级、资源路径、版本谓词或包本身不完整造成的。

---

## 7. 当前已知边界

- LRTactical 是部分兼容框架（26.3 线：近战第三人称动画需要 Player Animation Library）；第三方包兼容性需要逐包验证。
- 26.3 的瞄具裁剪默认仍是本分支的掩码实现，不应描述成上游行为；镜内画中画（PIP）
  是实验性可选开关（见第 4 节），不保证每个 shader pack 与渲染模组组合都得到完全相同的结果。
- 26.2 的现有实测记录中，Player Animation Library 在经历 TaCZ 趴姿再站起后，下一次切枪的
  短暂第三人称 crossfade 仍可能带入旧姿态；切换完成后的稳态持枪不是该问题。
- 明确依赖 Arcana 的内容不受支持；其他枪包也不能仅凭“能被扫描到”就视为完全兼容。
- 镜内文字裁剪对 ttf/unihex 灰度字体（第三方资源包替换默认字体时）回退 vanilla
  管线：文字照常显示但不参与镜内裁剪，属可接受降级。
- 对仍按 3D 渲染的 TML 高模（poly_mesh）：世界语境（第三人称/掉落物/展示台）在
  `MeshWorldFullDetailDistance`（默认 16 格）内始终画全模，超出后受
  `MeshWorldMaxVertices` 顶点预算保护（超预算只画立方体）；这是刻意的
  远近取舍，不是渲染缺失。mesh 目镜不支持（与外置 TML 一致）。
- TML 高模的**世界语境贴图**解析走的是枪包原始贴图路径，与第一人称的 `…/gun/uv/…`
  变体不同源；把贴图放在 `uv/` 子目录下的枪包，世界里的高模枪会报
  `Missing resource` 并显示缺材质贴图（第一人称正常）。**已知未修**，遇到时可游戏内
  关 `MeshGpuWorld` 或把该枪包贴图同时放一份到不带 `uv/` 的路径。
- 「二次渲染下的镜内高模枪」修复、「开镜距离补偿」与「高模枪身镜内裁剪」三项
  **尚未经实机验证**，措辞与验收清单见 [`docs/MESH_LOADER.md`](docs/MESH_LOADER.md) §5.2。

提交兼容问题时请给出实际包名与版本、完整日志和最小复现环境，不要只给缺失贴图截图。

---

## 8. 许可与来源

本仓库**不只有一套资产许可，也不应把整个仓库简单概括为“两套许可”**：

- TaCZ 与本端口对应代码使用 GPL-3.0；
- 移入的 LRTactical 代码部分沿用其 GPL-3.0；
- 移入的 TacZ Mesh Loader（TML）代码部分沿用其 GPL-3.0，来源为
  [VellEagle/TacZMeshLoader](https://github.com/VellEagle/TacZMeshLoader) 的
  `1.21.1_fabric` v0.1.7（作者已在 `fabric.mod.json` 的 `contributors` 中署名）；
  本仓在其之上另写的第一人称 / 世界语境 GPU 烘焙层、光照量化缓存与瞄具相关适配
  为本仓原创，同样以 GPL-3.0 释出；
- 默认枪包的 `gunpack_info.json` 声明其资源为 CC BY-NC-ND 4.0；
- 随 26.3 开发版打包的 Mayday Animation Engine 1.1.4 使用 MIT；从 SimpleBedrockModel 移入的粒子／Molang 代码为 [LGPL-3.0](LICENSES/SimpleBedrockModel.NOTICE.md)；
- 其他第三方库、资源和外部内容包可能有各自许可。

详见 [`LICENSE`](LICENSE) 与 [`LICENSES.md`](LICENSES.md)。代码许可不会自动覆盖美术资源，
本仓库兼容某个第三方内容包也不代表取得、转授或改变了该内容包的许可。

本项目按“原样”提供，不附带担保。请勿把本移植的问题提交给 TaCZ 或 LRTactical 原作者。

---

## 9. 从源码构建

需要 Java 25：

```bash
./gradlew build
```

产物位于 `build/libs/`。

---

## 10. 反馈

请在[本仓库 Issues](https://github.com/q14433686-arch/TaCZ_Refabricated_Unofficial/issues)提交：

1. 完整 `latest.log` 或崩溃报告；
2. Minecraft、Fabric Loader、Fabric API、Forge Config API Port 与本 mod 的完整版本；
3. 第三方枪包和可选模组的名称与版本；
4. 是否能在“本 mod + 两项硬依赖”的最小环境复现；
5. 使用 shader pack 时，注明 Iris/Sodium 与 shader pack 的具体版本。
