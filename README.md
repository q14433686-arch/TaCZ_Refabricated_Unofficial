<!-- 此文件按 1.21.11 分支根目录 README.md 的位置和用途编写，可直接复制替换。 -->

# [UNOFFICIAL] TaCZ Refabricated — Minecraft 1.21.11 / Fabric
[![CurseForge Downloads](https://cf.way2muchnoise.eu/full_1627909_downloads.svg)](https://www.curseforge.com/minecraft/mc-mods/unofficial-tacz-refabricated)
[![CurseForge Versions](https://cf.way2muchnoise.eu/versions/1627909.svg)](https://www.curseforge.com/minecraft/mc-mods/unofficial-tacz-refabricated/files)
[![GitHub Downloads](https://img.shields.io/github/downloads/q14433686-arch/TaCZ_Refabricated_Unofficial/total?logo=github&label=GitHub%20Downloads)](https://github.com/q14433686-arch/TaCZ_Refabricated_Unofficial/releases)

> **Unofficial Fabric port of TaCZ (Timeless & Classics Guns: Zero) for Minecraft 26.4.1,
> 26.4, 26.3, 26.2, 26.1.2 and 1.21.11, with an LRTactical compatibility framework. Not an official TaCZ
> release; not reviewed or endorsed by the TACZ Dev Team. GPL-3.0.**

这是一款把 TaCZ 带到新版 Minecraft 的**非官方 Fabric 移植**，基于 [TACZ Dev Team 的原作](https://github.com/MCModderAnchor/TACZ)和 [Sh1roCu 的 Fabric 移植](https://github.com/Sh1roCu/TACZ-Refabricated)。随包提供默认枪包、内置 TML 高模加载和部分 LRTactical 兼容；代码与美术的[许可不同](LICENSES.md)。本项目未获原作者审核或背书，遇到移植问题请到[本仓库反馈](https://github.com/q14433686-arch/TaCZ_Refabricated_Unofficial/issues)。

本分支把 [Sh1roCu/TACZ-Refabricated](https://github.com/Sh1roCu/TACZ-Refabricated)
的 Minecraft 1.21.1 Fabric 分支移植到 **Minecraft 1.21.11 Fabric**（经由本仓库的 26.1.2 分支）。
内容基线为 TaCZ 1.2（与本仓库 26.1.2 / 26.3 分支同线；直接上游 1.21.1 分支当前为 `1.0.1-neo1.2.0-hotfix+mc1.21.1`）；本分支当前源码版本为 **`1.2.0+fabric.1.21.11.R2-hotfix`**（1.21.11 曾从 R1 重新计数；R2 加入 26.3 R2 的准星系统与 LRTactical 全量对齐；R2-hotfix 对齐 Neo 1.2.0 R1-hotfix 的 Lua 沙箱加固、低帧率连射渲染帧轮询与 ClothConfig 背景去重，并同步上游 1.2.0-hotfix2 的默认枪包与展示柜 / 退弹修复，见[变更说明](CHANGELOG.md)）。直接上游在 1.2 之后新增的部分功能（Sable/Simulated、EMI、外部枪模型、第三人称枪口粒子等）尚未移入，26.3 同样没有；清单见[剩余计划](docs/lineage/REMAINING_PORT_PLAN_12111.md)。

> **维护状态公告 / Maintenance status（2026-12-19 更新）**：本项目为**不定时更新**（updates are irregular）。
>
> - 作者**仅持续更新最新与最旧的 Minecraft 版本线**（当前为 **`26.4.1`** 与 **`1.21.11`**），**以及作者认为有必要维护的版本**；其余版本不承诺后续更新；
> - **每个版本是否仍有更新，请以 [Releases 页面](https://github.com/q14433686-arch/TaCZ_Refabricated_Unofficial/releases) 为准核对**：已发布的 Release 继续可用，Issue 仍可提交，但不承诺修复；
> - 有意接手维护的开发者**可随意 fork**：代码为 GPL-3.0；默认枪包资源为 CC BY-NC-ND 4.0，fork 后再分发仍受其约束（见 [`LICENSES.md`](LICENSES.md)）。
>
> 本分支（1.21.11）为当前**最旧版本线**，持续更新（不定时）。

[下载构建](https://github.com/q14433686-arch/TaCZ_Refabricated_Unofficial/releases)
· [问题反馈](https://github.com/q14433686-arch/TaCZ_Refabricated_Unofficial/issues)
· [1.21.11 源码](https://github.com/q14433686-arch/TaCZ_Refabricated_Unofficial/tree/1.21.11)
· [26.1.2 源码](https://github.com/q14433686-arch/TaCZ_Refabricated_Unofficial/tree/26.1.2)
· [直接上游](https://github.com/Sh1roCu/TACZ-Refabricated/tree/1.21.1)
· [原始 TaCZ 项目](https://github.com/MCModderAnchor/TACZ)

> 仓库源码已使用 R2-hotfix 版本号；实际可下载版本及其发布日期以 Releases 页面为准。源码版本不是 Release 公告。

> **1.2 功能回移进行中（2026-11-26，非全量完成/非发布）**：已接入枪包覆盖层、分片同步和转换基础，并整合同基线的 1.21.11 玩法、弹药库/展示、默认资源、查看器与账号 HUD 实现；这些整合已通过本分支编译、全构建及 10 组发行物验收；热像等画面缺口仍为 OPEN，不代表全量等价。
> 目标是保留 Java 21 / Loom remap，对齐 26.1.2 的功能，而不是把游戏升级到 26.x。
> 逐批状态、命令与本线 CI 证据见[执行账本](docs/lineage/PORT_1_2_TO_1_21_11_20261126.md)。剩余工作按[单项闭环计划](docs/lineage/REMAINING_PORT_PLAN_12111.md)推进，R1 混合镜内分划已通过原版/Iris 暂停实帧对照与完整矩阵。
> 测试新增 JUnit **5.12.2**，仅供开发/CI，不是玩家依赖，也不打入发行包。

### 选择你的 Minecraft 版本 / Pick your Minecraft version

| Minecraft | 状态 | Java | 源码分支 | 已发布的文件 |
|---|---|---|---|---|
| **26.4.1** | 持续更新 · 最新版本线 | 25 | [`26.4.1`](https://github.com/q14433686-arch/TaCZ_Refabricated_Unofficial/tree/26.4.1) | [1.2.0 R1-hotfix2](https://github.com/q14433686-arch/TaCZ_Refabricated_Unofficial/releases/tag/26.4.1%E7%9A%84mod%E6%96%87%E4%BB%B6_1.2.0_R1_HOTFIX-2) |
| **26.4** | 视作者需要维护（不定时） | 25 | [`26.4`](https://github.com/q14433686-arch/TaCZ_Refabricated_Unofficial/tree/26.4) | [1.2.0 R2-hotfix2](https://github.com/q14433686-arch/TaCZ_Refabricated_Unofficial/releases/tag/26.4%E7%9A%84mod%E6%96%87%E4%BB%B6_1.2.0_R2_HOTFIX-2) |
| **26.3** | 视作者需要维护（不定时） | 25 | [`26.3`](https://github.com/q14433686-arch/TaCZ_Refabricated_Unofficial/tree/26.3) | [1.2.0 R2-hotfix2](https://github.com/q14433686-arch/TaCZ_Refabricated_Unofficial/releases/tag/26.3%E7%9A%84mod%E6%96%87%E4%BB%B6_1.2.0_R2_HOTFIX-2) |
| **26.2** | 视作者需要维护（不定时） | 25 | [`26.2(main)`](https://github.com/q14433686-arch/TaCZ_Refabricated_Unofficial/tree/26.2%28main%29) | [1.2.0 R2](https://github.com/q14433686-arch/TaCZ_Refabricated_Unofficial/releases/tag/26.2%E7%9A%84mod%E6%96%87%E4%BB%B6_1.2.0_R2) |
| **26.1.2** | 视作者需要维护（不定时） | 25 | [`26.1.2`](https://github.com/q14433686-arch/TaCZ_Refabricated_Unofficial/tree/26.1.2) | [1.2.0 R2](https://github.com/q14433686-arch/TaCZ_Refabricated_Unofficial/releases/tag/26.1.2%E7%9A%84mod%E6%96%87%E4%BB%B6_1.2.0_R2) |
| **1.21.11** | 持续更新 · 最旧版本线 | 21 | [`1.21.11`](https://github.com/q14433686-arch/TaCZ_Refabricated_Unofficial/tree/1.21.11) | [1.2.0 R2-hotfix](https://github.com/q14433686-arch/TaCZ_Refabricated_Unofficial/releases/tag/1.21.11%E7%9A%84mod%E6%96%87%E4%BB%B6_1.2.0_R2_HOTFIX) |

本页面对应 **1.21.11** 分支。注意本分支要求 **Java 21**，而 26.x 分支要求 Java 25。

---

## 1. 支持环境

| 项目 | 1.21.11 分支要求 |
|---|---|
| Minecraft | **1.21.11** |
| 加载器 | **Fabric Loader 0.19.3+** |
| Java | **21+**（注意：26.x 分支要求 Java 25，本分支是 21） |
| Fabric API | **0.141.6+**；R2-hotfix 构建使用 **0.141.6+1.21.11** |
| Forge Config API Port | **21.11.1+，硬依赖** |
| 本 mod | **`1.2.0+fabric.1.21.11.R2-hotfix`** |

> 1.21.11 是**混淆**版本，构建使用 Loom 的 remap 模式（`net.fabricmc.fabric-loom-remap`）
> 与官方 Mojang 映射；26.x 分支则是非混淆的。这个差异是本分支绝大多数移植工作的来源。

这里只提供 Fabric 构建，不能与 Forge / NeoForge 版 TaCZ 或 LRTactical 混装。

---

## 2. 项目范围

本仓库包含：

- TaCZ 的 Fabric 1.21.11 端口及随上游带来的默认枪包；
- 为 1.21.11 API 改写的网络、资源加载、GUI 和渲染接线；
- 一套内置的 **LRTactical 兼容框架**；
- 内置的 **TacZ Mesh Loader [TML] 安全子集**（`model_type: "mesh"` poly_mesh 渲染，
  移植自 VellEagle/TacZMeshLoader，GPL-3.0；范围与已知性能边界见
  [`docs/MESH_LOADER.md`](docs/MESH_LOADER.md)）。四个 mesh GPU 开关默认全开：
  `MeshGpuBaking` / `MeshGpuWorld` / `MeshGpuUnderShaders` / `MeshGpuWorldUnderShaders`
  （**2026-09-02 起**，含光影下常驻显存两条）；若个别 shader pack 仍出现旧的
  「高模枪挡住太阳/月亮那部分继承天体亮度」，把 `MeshGpuUnderShaders` 与
  `MeshGpuWorldUnderShaders` 一起关掉即回到 collector（可作 A/B，不影响其他的默认开）。
- 若干可选模组的兼容接线。

这不代表本项目是 TaCZ 或 LRTactical 的官方版本，也不代表所有第三方枪包、
战术装备包或 shader pack 都已经兼容。

### LRTactical 的准确范围

本分支的 `fabric.mod.json` 通过 `provides: ["lrtactical"]` 提供依赖标识；源码中已接入
melee、consumable、detonator，以及 explode / sticky / smoke / stun / effect-cloud
五类 throwable 的数据加载和基础运行路径。

**原作内容（经非正式许可随本分支打包）**：经 LRTactical 作者非正式许可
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

## 3. 瞄具渲染：默认路径不是 PIP，且另有可选的 PIP 二次渲染

**TaCZ 直接上游 1.21.1 的瞄具不是 Picture-in-Picture，也不会为镜片再渲染一次世界。**

人工核对直接上游 1.21.1 的提交
[`d290355`](https://github.com/Sh1roCu/TACZ-Refabricated/commit/d2903554da039d2355920953a81447784a3f2be2)
中 `BedrockAttachmentModel` 与 `BedrockGunModel` 后，可以确认：上游在当前第一人称场景中
使用 stencil 值控制目镜、镜身、准星和枪体片元；镜片后看到的
仍是同一次世界渲染。它没有第二台相机，也没有第二次 `renderLevel`。

1.21.11 端口无法沿用上游的即时 stencil 调用与绘制时序（1.21.11 的 `RenderPipeline`
没有模板缓冲状态），因此沿用 26.1.2 分支引入的 **深度孔径 / 屏幕空间重投影**默认路径：

1. 用不可见目镜几何写入孔径深度；
2. 在镜身绘制前保存并复制所需的世界/孔径深度；
3. 枪身、相关配件、枪口火光和准星按孔径关系过滤；
4. 完成后恢复对应的世界深度。

这套默认路径仍然只使用同一次世界渲染，镜片画面是**已渲染成品帧的屏幕空间重投影**，
**不是第二份世界画面**。代码中的 vanilla `PictureInPictureRenderer` 仅用于枪械工作台的
GUI 模型预览，与瞄具实现无关。

**但本分支额外提供可选的真正 PIP 二次渲染**（默认全部关闭，开启后才会出现第二台相机 /
第二次 `renderLevel`）：

- `ScopePipEnable`（默认关）：开启第一人称镜内画中画。
- `ScopePipRerender`（默认关，实验性）：在 PIP 开启时，用窄 FOV 把世界**真画第二遍**作为
  镜内画面（默认每帧真渲一次；`ScopePipRerenderInterval` 可改为每 N 帧一次并在中间帧复用）。
  这个分支目前把第二遍画进主目标，所以 `ScopePipResolutionScale`（默认 0.75）是**只读未生效**
  的配置位；真正降采样要等离屏 target 重定向（`docs/SCOPE_PIP_RERENDER_1211_PORT_PLAN`
  的 B5），届时再按 0.75 缩放。
- Iris 光影下需要 `ScopePipAllowShaderPacks`（默认关）先放行，再由
  `ScopePipIsolatePipeline`（默认 true）给镜内那遍独立管线；Sodium/Voxy 由本分支就地补丁。
- 详见 [`docs/SCOPE_PIP_RERENDER_1211_PORT_PLAN_20260830.md`](docs/SCOPE_PIP_RERENDER_1211_PORT_PLAN_20260830.md)
  与 `RenderConfig` 中相应键的注释。

所以“本端口永远只渲染一次世界”这句话只在默认路径下成立；装包后若开镜仍用屏幕空间重投影，
就是上面两个 PIP 键都还没开。

Iris 有专门的 HAND/depth 接线；其他 shader pack 没有因此自动获得兼容保证。

---

## 4. 安装

1. 安装 Minecraft 1.21.11、Fabric Loader 0.19.3+ 与 Java 21+；
2. 安装 Fabric API 0.141.6+ 和 Forge Config API Port 21.11.1+；
3. 从 [Releases](https://github.com/q14433686-arch/TaCZ_Refabricated_Unofficial/releases)
   下载明确标注为 **1.21.11 / Fabric** 的构建；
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

### 旧式自制工作台配方

不少 1.20.6 及以前的枪包把自制工作台的原版合成配方放在
`data/<命名空间>/recipes/`（复数），且用旧结果格式：

```json
"result": {
  "item": "tacz:workbench_b",
  "nbt": { "BlockId": "your_pack:smith_table" }
}
```

自 R1 起会在**枪包加载时**把该目录映射到 1.21.11 所需的 `recipe/`，并将该结果转换为
`id` + `components.minecraft:custom_data`。同时会把旧的 `{ "tag": ... }` /
`{ "item": ... }` 材料对象与 `forge:nbt` / `forge:partial_nbt` 条件材料转换为
1.21.11/Fabric 可解析的形式。这会保留 `BlockId`，让枪械、弹药和配件重新按该枪包自己的
工作台 filter 与页签处理，而不是因丢失身份而误落到同一外形的默认工作台或 LRTactical
工作台中。

这项兼容只处理标准原版配方的旧目录与结果数据；不会猜测或修复已经在旧版本中合成、
但缺少 `BlockId` 的工作台物品/方块——物理工作台外形不足以唯一确定它原本属于哪个枪包。
更新后请重新合成一次受影响的自制工作台。

安装 JEI 或 REI 时，TaCZ 会内置“弹药查询”分类：选择一类 TACZ 弹药即可查看当前枪包中
所有使用该弹药的枪械，无需另装 TaCZ Ammo Query。客户端收到服务端枪包缓存后会自动刷新
工作台分类、催化剂、配方以及弹药查询结果；不需要手动重载资源包。日志会出现：

```text
[TACZ Recipe Viewer] Refreshing after gun-pack sync (... table(s), ... recipe(s)).
[TACZ Recipe Viewer] JEI/REI refresh completed.
```

### 版本约束

枪包可以在 `gunpack.meta.json` 的 `dependencies` 中声明版本谓词。本分支用 `1.2.0`
作为 SemVer 核心，`+fabric.1.21.11.R2-hotfix` 是构建元数据，不参与 Fabric 的版本先后比较。
一个枪包最终是否通过检查，仍取决于它写下的完整谓词，不能笼统理解为“所有旧包都兼容”。

### 依赖 TacZ:Arcana 的内容

本仓库不提供 Arcana，也没有实现 Arcana 的 API 或资产保护/加载流程。
截至 **2026-08-12** 核对，[Arcana 的官方发布页](https://www.curseforge.com/minecraft/mc-mods/tacz-arcana-timeless-and-classics-guns)
提供的是 **Minecraft 1.20.1 Forge** 文件；因此明确要求 Arcana 的内容不能视为本 Fabric
1.21.11 端口的受支持内容。

请先查看内容包作者列出的前置依赖。紫黑贴图或模型缺失本身不能证明“这个包一定依赖 Arcana”，
也可能是目录层级、资源路径、版本谓词或包本身不完整造成的。

---

## 6. 当前已知边界

- LRTactical 原作内容与美术已随本分支打包（许可见 `LICENSES.md` 与 `LICENSES/LRTactical-Assets.NOTICE.md`）；第三方包兼容性需要逐包验证。
- 1.21.11 的瞄具裁剪是 branch-specific 的深度孔径实现，不应描述成上游 PIP，也不保证每个
  shader pack 都得到完全相同的结果。
- 明确依赖 Arcana 的内容不受支持；其他枪包也不能仅凭“能被扫描到”就视为完全兼容。
- 与 **Hold My Items 5.x** 同装时，HMI 给 luaj 的 `JavaMethod#invokeMethod` 挂了一个全局“Lua 安全层”，
  把没有它私有 `@Safe` 注解的 Java 方法返回值一律改写成 `nil`；Knot 全 JVM 只有一份 `JavaMethod`，
  于是 TaCZ 的 `context:xxx()` / `api:xxx()` 全部拿到 `nil`，手持枪械即崩
  （`attempt to compare __le on nil and number`）。本分支已加定向旁路：只接管 TaCZ/LRTactical 自己的
  脚本 API，且需运行时探针确认桥确实被改写才生效，HMI 自身的沙箱与其它 mod 不受影响。
  定位证据、边界与验证矩阵见 [`docs/HOLD_MY_ITEMS_COMPAT.md`](docs/HOLD_MY_ITEMS_COMPAT.md)。
  **2026-09-12 已实机通过**（与 HMI 5.1 同装、手持枪械不再崩溃）；矩阵其余各项（逻辑脚本逐项、
  专用服务器、不装 HMI 的回归、HMI 自身脚本表现）仍待逐条确认。刻意未覆盖的情形：脚本对
  `api:getItemStack()` 这类 Minecraft 对象做链式调用仍会被 HMI 打成 nil。

提交兼容问题时请给出实际包名与版本、完整日志和最小复现环境，不要只给缺失贴图截图。

---

## 7. 许可与来源

本仓库**不只有一套资产许可，也不应把整个仓库简单概括为“两套许可”**：

- TaCZ 与本端口对应代码使用 GPL-3.0；
- 移入的 LRTactical 代码部分沿用其 GPL-3.0；
- 移入的 TacZ Mesh Loader 代码部分沿用其 GPL-3.0（来源 VellEagle/TacZMeshLoader）；
- 默认枪包的 `gunpack_info.json` 声明其资源为 CC BY-NC-ND 4.0；
- 随 26.3 开发版打包的 Mayday Animation Engine 1.1.4 使用 MIT；从 SimpleBedrockModel 移入的粒子／Molang 代码为 [LGPL-3.0](LICENSES/SimpleBedrockModel.NOTICE.md)；
- 其他第三方库、资源和外部内容包可能有各自许可。

详见该分支的
[`LICENSE`](https://github.com/q14433686-arch/TaCZ_Refabricated_Unofficial/blob/1.21.11/LICENSE)
与 [`LICENSES.md`](https://github.com/q14433686-arch/TaCZ_Refabricated_Unofficial/blob/1.21.11/LICENSES.md)。
代码许可不会自动覆盖美术资源，本仓库兼容某个第三方内容包也不代表取得、转授或改变了
该内容包的许可。

本项目按“原样”提供，不附带担保。请勿把本移植的问题提交给 TaCZ 或 LRTactical 原作者。

---

## 8. 从源码构建

需要 Java 21：

```bash
./gradlew build
```

产物位于 `build/libs/`。

若要使用分支内的 Iris/Sodium 开发运行配置：

```bash
./gradlew runClient -PwithIris
```

---

## 9. 1.21.11 移植说明

本分支从 26.1.2 分支移植而来。两者最大的差别是：**1.21.11 是混淆版本，26.x 不是**。
由此产生的坑贯穿整个移植过程，详见 `docs/`：

| 文档 | 内容 |
|---|---|
| `docs/PORT_1_21_11_PHASE1.md` | 构建文件迁移（Loom remap 模式、依赖版本、mixin 配置） |
| `docs/PORT_1_21_11_PHASE2.md` | 编译错误族、逐次启动崩溃与渲染问题的完整定位记录 |
| `docs/PORT_R2_TO_26_1_2.md` | 将当前 R2 功能移植到 26.1.2 的独立执行手册 |
| `docs/PORT_R2_TO_26_2_MAIN.md` | 将当前 R2 功能移植到 26.2(main) 的独立执行手册 |
| `docs/AMMO_SOURCE_API.md` | 下游模组替换实体弹药源的公共 API、示例与兼容约定 |
| `docs/verify_mixin_targets.py` | 校验所有 mixin 目标与 `@Inject` 处理函数签名 |
| `docs/verify_shader_imports.py` | 校验所有自定义 shader 的 `#moj_import` 目标真实存在 |

### 两个校验脚本

编译通过 **不等于** 运行期安全。本移植过程中崩了 5 次，每一次都能编译通过：

```bash
./gradlew help --no-daemon          # 先填充 Loom 缓存（脚本依赖它反查真实签名）
python3 docs/verify_mixin_targets.py    # 102 项 / 44 个原版类
python3 docs/verify_shader_imports.py   # 16 条 #moj_import
```

`verify_mixin_targets.py` 覆盖四类检查：目标方法名（含继承）、精确描述符、
`@At(target=...)` 的成员归属、以及 `@Inject` 处理函数的参数列表。
**`lambda$xxx$N` 形式的目标会直接判错** —— 那是非混淆版本的 javac 合成名，
在 1.21.11 上必须写成 intermediary 的 `method_NNNNN`。

`verify_shader_imports.py` 用于捕获悬空的 `#moj_import`。这类问题编译期查不出
（GLSL 不过 javac），mixin 校验也查不出（不是 mixin），但会让 `ShaderManager`
抛 NPE、整个资源重载失败、客户端**黑屏**。

### 低内存环境构建注意

`./gradlew build` 会在 `remapSourcesJar` 阶段占用大量内存。内存紧张时（约 2 GB 以下）
用下面这条只产出可用 jar：

```bash
./gradlew remapJar -x sourcesJar -x remapSourcesJar
```

`remapJar` 本身也是内存峰值所在。若日志出现
`Gradle build daemon disappeared unexpectedly`，先确认 `build/libs/` 下是否已生成
完整 jar（用 `unzip -t` 校验），并删除残留的 `*.jar.tmp` 后重试。
`gradle.properties` 里的 `org.gradle.jvmargs` 是按 2 GB 沙箱调过的，
在正常开发机上可以调大。

---

## 10. 下游弹药源 API

需要让女仆、载具或其他自定义实体库存为枪械供弹的模组，不再需要 mixin
`AbstractGunItem`、`LivingEntityShoot`、`ModernKineticGunScriptAPI` 或客户端动画 lambda。
请在 common 初始化阶段向 `AmmoSourceRegistry.EVENT` 注册 `AmmoSourceProvider`；首个返回
非 `null` 的 provider 接管该实体/枪械组合，否则自动回退到 TaCZ 的标准实体库存。

`hasAmmo` 会同时用于客户端预测/动画与服务端判断，所以注册必须覆盖物理客户端和服务端，
并且查询不能修改库存；实际 `consumeAmmo` 仍由权威游戏逻辑调用。假弹、创造模式和无限弹药
规则仍由 TaCZ 原调用点处理，不应在 provider 中重复实现。

完整契约、示例及迁移范围见
[`docs/AMMO_SOURCE_API.md`](docs/AMMO_SOURCE_API.md)。今后若修改该 API 或文档列出的旧弹药
调用点，会在 1.21.11 changelog / release notes 中明确说明；javac 生成的 `lambda$...` 名称
不属于兼容 API。

---

## 11. 反馈

请在[本仓库 Issues](https://github.com/q14433686-arch/TaCZ_Refabricated_Unofficial/issues)提交：

1. 完整 `latest.log` 或崩溃报告；
2. Minecraft、Fabric Loader、Fabric API、Forge Config API Port 与本 mod 的完整版本；
3. 第三方枪包和可选模组的名称与版本；
4. 是否能在“本 mod + 两项硬依赖”的最小环境复现；
5. 使用 shader pack 时，注明 Iris/Sodium 与 shader pack 的具体版本。
