# 准星 HUD3 与 CS2 / 无畏契约准星码：从 26.3 移植到 26.4 与 1.21.11

**状态：两条线都是 OPEN。** 本文写给接手移植的人或代理。

26.3 线完成了 [#139](https://github.com/q14433686-arch/TaCZ_Refabricated_Unofficial/issues/139)：准星编辑器能粘贴 CS2 分享码、CS2 控制台指令和无畏契约准星代码，按当前窗口换算一次，变成普通的自画准星；也能反向导出近似代码。为此准星码升级为 `TACZ-HUD3:`（可调描边、四段弧底形、无畏契约式外线），编辑器多了「更多」页。

本文说明要搬哪些文件、目标版上要改哪些 API、必须保持哪些行为，以及**怎样才算完成**。玩家视角的说明和换算细节见 [HUD_RETICLE_26_3.md 的「导入 CS2 / 无畏契约准星」](../../investigations/HUD_RETICLE_26_3.md#导入-cs2--无畏契约准星)。

| 26.3 提交 | 内容 |
|---|---|
| `0f224b74` | 功能本体：`client/tuning/foreign/` 七个类、`ForeignCrosshairs`、HUD3、描边／四段弧／外线、「更多」页、62 个新语言键（另改写 `share_hint`）、JUnit 与 gametest |
| `1dd4b823` | 文档（不用移植，按本线文档的写法改写） |
| `84f74dd3` | 指令没写 `cl_crosshair_screen_height` 时按当前窗口像素；没写的尺寸在状态栏注明；按玩家真实 CS2 截图做的逐像素测试 |

移植前的 26.3 基线是 `2d1bc5f4`。`git diff 2d1bc5f4 84f74dd3 -- src scripts` 就是要搬的全部代码（22 个文件，+2163 / −74）。

---

## 0. 执行规则（先读，不可跳过）

1. **你负责把移植推进到完成，不是推进到「能编译」。**
   - 每完成一步（§3），就编译、跑测试、实机验证、修问题、记录证据，然后开始下一步。
   - 不要在中途停下来等维护者确认。能从源码、反编译代码或测试里查到的答案，自己去查。
   - 遇到阻塞时：先读目标版的反编译源码，换个实现方式，再写一个最小复现测试。
   - 真正需要人的事（例如只有玩家本人能提供的游戏截图）写进 §5 的状态表，然后**继续做其他行**。
2. **完成的定义：** §5 状态表里每一行都满足下面两种情况之一。
   - 第一种：代码已在目标分支上，且至少有**两种不同的验证方式**，其中**至少一种是真实游戏客户端**（§4 的方式 B、C 或 D）。每种验证都附证据链接（CI 运行、日志里的 `PORT_*` 行、截图）。
   - 第二种：标为「不适用」或「放弃」，并写明原因。
3. **以下这些都不算通过：**
   - 编译绿灯；
   - 26.3 的 CI 结果；
   - 只在 Loom `runClient` 开发环境里点过；
   - 只看日志没有报错。
4. **每个自动检查都要有反例。** 例如：错误的分享码（校验和不对、HUD4、HUD2 里出现 `QUAD`）必须被拒绝且不改草稿；没写 `cl_crosshair_screen_height` 和写了 `1080` 的同一条指令，在 1440 高的窗口里必须得到不同大小。没有反例的检查，证明不了功能存在。
5. **状态要保持诚实。** 没测到的就写「未验证」，测试失败就写失败和原因。**不要为了通过而改宽像素阈值或改测试夹具里的期望值**；逐像素测试的期望值来自真实 CS2 截图，不能改。
6. **每一轮结束都要更新两处：** 本文 §5 的状态表，以及[交接账本](../HANDOFF_LEDGER.md)第 26、27 行（目标 SHA / JAR 与 CI 链接 / 验证方式 / 剩余项）。

---

## 1. 接收线现状（2026-12-02 核对）

| 接收线（HEAD） | 平台 | 准星相关代码与 26.3 `2d1bc5f4` 的差别 | 已有的测试 |
|---|---|---|---|
| `26.4` · `89d243ea` | MC 26.4，Java 25，PAL 1.2.7 | `TuningShare`、`ViewTuningConfig`、`TuningValues` **完全相同**。`ViewTuningScreen` ±3 行、`GunCrosshair` ±2、`RingBand` ±3、`RenderCrosshairEvent` ±5，全是 API 改名（§2） | JUnit 约 30 个文件；gametest 有 `PackClientSmoke`，**没有** `ViewTuningSmoke`、`HudPrecisionSmoke`、`AccountHudSmoke` |
| `1.21.11` · `ec18ca44` | MC 1.21.11，Java 21，Loom remap，PAL 1.1.9 | `TuningShare`、`ViewTuningConfig` 完全相同；`TuningValues` ±1。`ViewTuningScreen` ±17、`GunCrosshair` ±12、`RingBand` ±5、`RenderCrosshairEvent` ±9，全是 API 改名（§2） | JUnit 约 21 个文件；gametest 只有转换／重载类，**没有**准星相关 smoke，也没有 `run_client_smoke.sh` |

两条线都已有 `TACZ-HUD1/2`、账号档案、`RingBand` 和完整的准星编辑器，所以这次是**在同一份代码上加增量**，不是重写。

**封存线**：`26.2(main)` 与 `26.1.2` 已封存（见根 README），不在本次移植范围。若日后重新开放：它们的准星代码与 `2d1bc5f4` 几乎相同（26.2 只差 `RingBand` 的 `RenderPipeline` 包名一行；26.1.2 另差 `mc.setScreen` / `mc.screen` 两处），而且 `26.2(main)` 已经有 `ViewTuningSmoke` 与 `HudPrecisionSmoke#setTarget`，可以直接套用本文。

---

## 2. 目标版上要改的 API

下表来自 `git diff 2d1bc5f4 origin/<线> -- <文件>`。26.3 新增代码里用到的同类调用，按同样方式改。

| 26.3 写法 | 26.4 | 1.21.11 |
|---|---|---|
| `GuiGraphicsExtractor` | 同名 | `GuiGraphics` |
| `extractRenderState(gui, mouseX, mouseY, delta)` / `extractBackground(...)` | `extractRenderState(gui)` / `extractBackground(gui)`（没有鼠标参数） | `render(...)` / `renderBackground(...)` |
| `gui.text(font, …)` / `gui.centeredText(…)` | 同名 | `gui.drawString(…)` / `gui.drawCenteredString(…)` |
| `mc.gui.setScreen(…)` / `mc.gui.screen()` | 同 26.3 | `mc.setScreen(…)` / `mc.screen`（字段） |
| `Screens.getWidgets(screen)` | 同 26.3 | `Screens.getButtons(screen)` |
| `RenderPipelines.GUI` / `GUI_TEXTURED`（`com.mojang.renderpearl` 的 `RenderPipeline`） | `GuiPipeline.DEFAULT` / `GuiPipeline.TEXTURED` | `com.mojang.blaze3d.pipeline.RenderPipeline` |
| `guiRenderState.addGuiElement(…)` | 同 26.3 | `guiRenderState.submitGuiElement(…)`；`GuiElementRenderState` 在 `net.minecraft.client.gui.render.state` |
| `options.hideGui` 已移除 | 同 26.3 | `RenderCrosshairEvent` 里本线仍检查 `options.hideGui`，保留 |

**本次新增、需要特别留意的调用：**

- `ViewTuningScreen#detail` 用 `gui.text(…)` 画黄色说明行；1.21.11 改 `drawString`。
- `RingBand#arc` 新加的分段四边形用 `vertices.addVertexWith2DPose(pose, x, y).setColor(color)`，和本线已有的整环写法一样；1.21.11 的 `RingBand` 若用别的顶点 API，照本线整环那段改。
- `ForeignCrosshairs` 只读 `Minecraft.getInstance().getWindow()` 的 `getHeight()` 与 `getGuiScale()`，两条线都有。
- `client/tuning/foreign/` 七个类和两个测试类**不依赖 Minecraft**，原样复制。已在 26.3 用 Java 21 语言级别编译并跑过全部 12 个测试，1.21.11 可直接用。

---

## 3. 步骤

每一步都要编译、跑测试，再进行下一步。

1. **纯代码先行。** 复制 `src/main/java/com/tacz/guns/client/tuning/foreign/*.java` 与 `src/test/java/com/tacz/guns/client/tuning/foreign/*.java`。`HudStyle` 引用 `ViewTuningConfig.Shape`，所以同时套用 `ViewTuningConfig` 的改动（新形状 `QUAD` 放在枚举**最后**；新增 `OUTLINE_WIDTH`、`OUTER_LENGTH`、`OUTER_GAP`、`OUTER_THICKNESS`、`OUTLINE_OPACITY`、`QUAD_SPAN`、`OUTER_OPACITY`、`OUTLINE_RGB`、`OUTER`、`OUTER_FIXED`、`INNER_FIXED`）。跑 `./gradlew test`，12 个测试必须全过。
2. **分享码。** 套用 `TuningShare`（HUD3 编码，HUD1/HUD2 仍能解码）。**HUD1/HUD2 必须继续可读**：账号档案 JSON 里存的就是 HUD 码，读不了等于丢玩家设置。
3. **渲染。** `RingBand#arc`，`GunCrosshair#designer`（描边宽度与颜色、`QUAD`、外线及其独立移动）。
4. **编辑器与语言。** `ViewTuningScreen`（「更多」页、分享页第二排「复制为 CS2 / 无畏契约」、黄色说明行、`foreignDetail` 的「未写，按 CS2 默认」段），`ForeignCrosshairs`，三个语言文件的 67 个新键（`gui.tacz.view_tuning.foreign.*`、`outline_*`、`outer*`、`quad*`、`more*`、`page.more`、`shape.quad`、`share_hint` 改写）。用 `python3 -c "import json;json.load(open(...))"` 检查三份 JSON。
5. **测试。** 按 §4 搬或补。
6. **文档。** 本线 README 的准星分享说明改成 HUD3 并加外部代码一节；changelog 写本线自己的验证结果，不抄 26.3 的。

---

## 4. 验证方式（每行至少两种，其中至少一种是 B、C 或 D）

### 方式 A：JUnit（不需要游戏）

`Cs2CodesTest`（6 个）和 `ForeignCodesTest`（6 个）原样跑。覆盖：CS2 新码与旧 `CSGO-` v1/v3/v4 的解码、校验和、钳制、往返，控制台指令新旧两套名字，无畏契约解析与导出，以及：

- `commandsWithoutScreenHeightArePixelsOfThisWindow`：玩家指令在 1440 高窗口、GUI 缩放 4 下得到粗 1.00、长 1.50、间距 1.25；补 `cl_crosshair_screen_height 1080` 后长度变成 2（**反例**）；`assumed()` 列出 `screen_height`、`length:8`。
- `playerCrossLandsOnTheScreenshotPixels`：GUI 缩放 1–6 下，按设计器几何（像素中心采样）算出的像素集合等于 CS2 截图的 96 个像素。

### 方式 B：真实客户端 gametest（CI）

26.3 的做法（照搬到本线的 gametest 入口）：

- `ViewTuningSmoke#profileRoundTrips`：坏码列表（HUD4、HUD3 标成 HUD2、HUD2 里的 `QUAD`、描边颜色 `00000G`、标志位 64）都不能改草稿；HUD1→HUD3、HUD2→HUD3 迁移结果逐字比对；粘贴 TenZ 的无畏契约码 `0;P;c;5;h;0;0l;4;0o;2;0a;1;0f;0;1b;0` 得到 `,00FFFF,`；粘贴 CS2 夹具码 `CSvbPubOq37zTGqtsPTP5QTrp5CB4xFXiKRLfzJsm49ZRe` 得到 `,FF0000,`；「复制为 CS2」得到 `CS` + 44 字符且再粘贴回来 HUD3 码完全相同；「复制为无畏契约」以 `0;P;` 开头。日志 `PORT_HUD3: foreign crosshair import/export ok`。
- `HudPrecisionSmoke#cs2PlayerScreenshot`：渲染目标设为 2560×1440，GUI 缩放 2/3/4/6 各粘贴一次玩家指令（补 `cl_crosshair_length 6`）、保存、截取游戏画面，要求中心 60×60 区域的纯绿像素集合**完全等于**截图的 96 个像素。日志 `PORT_HUD3_CS2`。
- `HudPrecisionSmoke` / `AccountHudSmoke` 里逐字比对的 HUD 码要加上 HUD3 尾巴 `,1.00,000000,<不透明度>,35,2.00,10.00,1.00,90`。

**两条线都没有这些 smoke。** 选一种做法，在状态表里写明：

1. **推荐：** 把 26.3 的 `ViewTuningSmoke`、`HudPrecisionSmoke`、`AccountHudSmoke` 整体搬进本线的 gametest（它们还覆盖 HUD1/HUD2 已有功能，本线本来就缺），再加上 #139 的段落。
2. **最少：** 新写一个 `ForeignCrosshairSmoke`：打开编辑器 → 粘贴玩家指令 → 保存 → 2560×1440 截图逐像素比对；再粘贴一条坏码确认草稿不变（反例）。日志打印 `PORT_HUD3_CS2`。

1.21.11 没有 `run_client_smoke.sh`，标记检查加进 `build.yml` 的客户端步骤（`grep -Fq 'PORT_HUD3_CS2:' run/logs/latest.log`）。注意 GitHub 每步的 notice 数量有上限，不要每个标记单独打一条 notice。

### 方式 C：手动实机

用**本线构建出的 JAR**，在普通启动器（不是 `runClient`）里：

1. 手持枪 → Esc →「TaCZ 持枪与准星」→ 准星 → 分享。依次粘贴：
   - 玩家指令 `cl_crosshairdot 0;cl_crosshairstyle 4;cl_crosshair_drawoutline 0;cl_crosshaircolor_g 255;cl_crosshair_gap 7;cl_crosshair_thickness 4;cl_crosshaircolor_b 0;cl_crosshaircolor_r 0`：状态栏应显示「近似导入自 CS2 控制台指令」和「未写，按 CS2 默认：屏幕高度（尺寸按当前窗口像素）、线长 8」；
   - 同一条加 `;cl_crosshair_length 6`：提示里只剩屏幕高度；
   - TenZ 的无畏契约码：青色十字；
   - 乱码、旧 `TACZ-HUD2:` 码：前者「无效」且预览不变，后者照常导入。
2. 「更多」页：改描边宽度／颜色、开外线、切「移动：两组／外线／内线／无」，预览与游戏 HUD 一致；设动态间距后开火，看对应那组线张开。
3. 保存 → 退出游戏 → 重开，设置还在；「复制」得到 `TACZ-HUD3:`。
4. 至少换两个 GUI 缩放（如 2 和 4）各做一次第 1 步，HUD 像素大小不变（指令没写 screen_height）。
5. F1 隐藏界面、开镜、F5 第三人称时 HUD 准星的显示规则和改动前一样。

### 方式 D：与真实游戏截图逐像素对照

把 2560×1440（或任意分辨率）的游戏截图用下面的脚本量中心的纯色像素，和 CS2 截图的结果比较。CS2 截图那份是：横臂 x 1267–1272 / 1287–1292（行 718–721），竖臂 y 707–712 / 727–732（列 1278–1281），共 96 个像素。

```python
from PIL import Image; import numpy as np
im = np.array(Image.open('screenshot.png').convert('RGB')).astype(int)
r, g, b = im[..., 0], im[..., 1], im[..., 2]
mask = (g > 200) & (r < 60) & (b < 60)          # 纯绿；其他颜色改阈值
h, w = mask.shape; cy, cx = h // 2, w // 2
ys, xs = np.nonzero(mask[cy-40:cy+40, cx-40:cx+40]); ys += cy-40; xs += cx-40
print(len(xs), xs.min(), xs.max(), ys.min(), ys.max())
```

注意：截图若被窗口边框裁过，中心不在 `w/2, h/2`，先按 CS2 规则（中心在像素 `floor(W/2)` 与 `floor(H/2)` 的左上角）找回原始画面尺寸。**截图里有缩放模糊就不能用**。

---

## 5. 状态表（每一格都要回填）

| # | 内容（26.3 文件） | 26.4 状态 / 证据 | 1.21.11 状态 / 证据 |
|---|---|---|---|
| C1 | 纯代码与 JUnit：`client/tuning/foreign/*`、两个测试类、`ViewTuningConfig` 新选项 | OPEN | OPEN |
| C2 | HUD3：`TuningShare`；HUD1/HUD2 迁移；坏码反例 | OPEN | OPEN |
| C3 | 渲染：`RingBand#arc`、`GunCrosshair#designer`（描边、`QUAD`、外线） | OPEN | OPEN |
| C4 | 编辑器：「更多」页、导入导出按钮、说明行、`ForeignCrosshairs`、语言键 | OPEN | OPEN |
| C5 | 指令规则（`84f74dd3`）：没写 screen_height 按窗口像素；没写的尺寸提示 | OPEN | OPEN |
| C6 | gametest 与 CI 标记：`PORT_HUD3`、`PORT_HUD3_CS2`（§4 方式 B 选了哪种） | OPEN | OPEN |
| C7 | 本线文档 | OPEN | OPEN |

---

## 6. 已经踩过的坑

- **HUD3 的尾巴会改变逐字比对的期望值。** 26.3 的 `HudPrecisionSmoke`、`AccountHudSmoke` 里写死的 HUD 码都要补 `,1.00,000000,<不透明度>,35,2.00,10.00,1.00,90`（旧码导入后的默认尾巴：描边 1 GUI 像素黑色、描边不透明度等于准星不透明度、外线关）。
- **`QUAD` 只能出现在 HUD3。** HUD2 码里出现 `QUAD` 要拒绝，否则旧客户端会读到不认识的形状。新形状必须放在枚举最后，不能改变旧序号。
- **`TuningShare#decode` 对超过 256 字符的输入直接返回 false**，外部代码在它失败后才尝试（`ForeignCodes.MAX_TEXT` = 16384），多行控制台配置就是靠这个顺序才能粘贴。不要把外部代码塞进 `TuningShare`，也不要在粘贴入口提前截断。
- **`Imported#assumed` 的顺序要保留。** 用 `Set.copyOf` 会打乱顺序，提示就变成「线长 8、屏幕高度」这种随机排列；26.3 用 `Collections.unmodifiableSet` 包原来的 `LinkedHashSet`。
- **不要把「没写 screen_height」改回 1080。** 依据是一位玩家的 CS2 指令和 2560×1440 截图：截图是粗 4、长 6、间距 7、不缩放；按 1080 基准在 1440 下任何整数线长都画不出 6 像素。CS2 在控制台执行这类指令时沿用玩家本机已有的 screen_height，设置菜单会把它记成调准星时的分辨率。
- **奇数粗细可能差半个像素。** CS2 把奇数粗细的中线放在中心前一个像素；TaCZ 的设计器以中心对称绘制。还没有截图对照，不要为此改渲染器，除非拿到截图证据。
- **gametest 里改窗口尺寸要恢复。** `HudPrecisionSmoke#setTarget` 在 `finally` 里把宽、高、GUI 缩放改回去，否则后面的 smoke 全部换了分辨率。
- **CS2 在 2026-09-23 重做了准星，2026-10-01 又改了分享码格式**，游戏本身拒绝更早的码；这里仍能导入旧码（按旧格式换算）。不要因为游戏拒绝就删掉旧格式解析。
- **26.3 的 Iris 光照测试（`ObjectLightSmoke` 的 case item）偶尔差 1 个色阶失败**，与本功能无关，重跑即过。看到它失败先看是不是这一项。

---

## 7. 交接

每条线完成后在[交接账本](../HANDOFF_LEDGER.md)第 26（26.4）、27（1.21.11）行回填：**目标 SHA / 本线 JAR 与 CI 链接 / 用了哪几种验证方式及证据 / 剩余或不适用项及原因**。状态表有任何一格还是 OPEN 或「未验证」，就不能把账本那一行改成 DONE。
