# 用 GitHub Actions 跑真实游戏、截图、做回归：给其他移植者的参考

> 写于 2026-12-02，26.3 线。本文说明这个仓库怎样在 CI 里**真的启动 Minecraft 客户端**：进世界、拿枪、开镜、开火、截图、按像素判定，并把挑选过的截图提交回仓库。
> 适合想在自己的移植线或别的模组上做同样事情的人参考。
> workflow 现状清单见 [docs/ci/README.md](README.md)，截图成果见 [SCREENSHOTS_26_3.md](../SCREENSHOTS_26_3.md) 和 [build-reports/visual/](../../build-reports/visual/README.md)。

---

## 1. 整体结构

```
push 到分支
  └─ GitHub Actions（ubuntu-24.04，没有 GPU）
       ├─ xvfb-run 开一个虚拟 X 屏
       ├─ Mesa 软件渲染：Lavapipe（Vulkan）或 llvmpipe（GL）
       ├─ ./gradlew -PtaczClientSmoke runClientGameTest
       │     └─ Fabric 的 client gametest 框架启动真实客户端
       │           ├─ 建单人世界 / 起专服 → 执行 src/gametest/java/com/tacz/guns/test/*Smoke.java
       │           ├─ ctx.takeScreenshot("tacz_xxx") → build/run/clientGameTest/screenshots/
       │           └─ 读 PNG 像素做断言，失败就抛 AssertionError
       ├─ run_client_smoke.sh：grep latest.log 里约定的 PORT_* 标记，确认每段测试都真的跑到了
       └─ upload-artifact：截图 + 日志
  └─ （可选）review-frames.yml：把指定的截图以 ci-log: 提交写回 build-reports/visual/
```

关键点：**这不是 mock，也不是 headless 渲染器**。CI 跑的是和玩家完全相同的 Minecraft 客户端、Fabric Loader 和本模组 JAR，只是显卡换成了 CPU 软件实现。

## 2. 需要的零件

| 零件 | 本仓库的位置 | 说明 |
|---|---|---|
| 客户端 gametest 框架 | `build.gradle` 里 `enableClientGameTests = project.hasProperty('taczClientSmoke')` 和 `fabric-client-gametest-api-v1` | 驱动固定在 `0.164.0+26.3`，绕开 [FabricMC/fabric-api#5656](https://github.com/FabricMC/fabric-api/issues/5656)：关闭单人测试世界时，`IntegratedServer.halt` 可能死锁。**只替换测试驱动，不动模组本身的 Fabric API 版本** |
| 测试入口 | `src/gametest/resources/fabric.mod.json` | `fabric-gametest` 放服务端测试，`fabric-client-gametest` 放 `PackClientSmoke`（客户端测试总入口，再按系统属性分派到各个 `*Smoke`） |
| 测试代码 | `src/gametest/java/com/tacz/guns/test/`（68 个文件） | 一个功能一个类，见 §4 |
| 测试专用的客户端设置 | `src/gametest/clientConfig/options.txt` | 里面有 `preferredGraphicsBackend:"vulkan"`。只拷进 `build/run/clientGameTest`，**绝不改玩家的设置**；Iris 那组测试会把它排除掉 |
| 测试枪包 | `src/gametest/fixtures/overlay` + `tools/player-acceptance-pack` | 由 `zipSmokePack` 打成外部 ZIP，**不进发行 JAR** |
| 启动脚本 | `scripts/run_client_smoke.sh` | 检查 Lavapipe ICD；启动 gradle；120 s 和 180 s 时各抓一次线程栈（客户端卡在原生错误对话框时直接杀掉，免得空等到超时）；最后 grep 必需的日志标记 |
| 可选依赖 | `scripts/install_client_smoke_deps.sh`、`scripts/prepare_iris_smoke.py` | Iris、Sodium 和光影包**按固定版本 + 哈希**下载，拿不到就失败，**绝不退回 latest** |

### 软件渲染的环境变量

```yaml
# 原版 / 一般客户端测试（build.yml、viewer-smoke、animation-smoke、controller-smoke）
SDL_VIDEO_DRIVER: x11
LIBGL_ALWAYS_SOFTWARE: 'true'
ALSOFT_DRIVERS: 'null'          # 没有声卡
run: xvfb-run -a bash scripts/run_client_smoke.sh
# run_client_smoke.sh 内部：VK_DRIVER_FILES=/usr/share/vulkan/icd.d/lvp_icd*.json，
# 并用 vulkaninfo 确认有 VK_KHR_xlib/xcb_surface 和 PHYSICAL_DEVICE_TYPE_CPU

# Iris（iris-smoke.yml）：Iris 1.11.6 只能跑 GL，所以强制使用 llvmpipe 并把版本号报高
LIBGL_ALWAYS_SOFTWARE: 'true'
MESA_GL_VERSION_OVERRIDE: '4.6'
MESA_GLSL_VERSION_OVERRIDE: '460'
SDL_VIDEO_FORCE_EGL: '1'
run: xvfb-run -a -s '-screen 0 1280x1024x24 +extension GLX +render -noreset' bash -c 'glxinfo -B; bash scripts/run_client_smoke.sh'
```

## 3. 现有的 workflow（26.3）

| workflow | 名称 | 什么时候跑 | 跑什么 |
|---|---|---|---|
| `compile-check.yml` | compile-check | 所有 push，`build-reports/**` 除外 | 只编译。在 `arena/**` 分支上会把编译日志以 `ci-log: compile result …` 提交到 `build-reports/compile-java.log`，**下载不了 artifact 时就看这个文件** |
| `build.yml` | build | 改动不只是 `docs/**`、`*.md`、`build-reports/**` 时 | 构建 JAR、服务端 gametest、**原版客户端冒烟**（Lavapipe Vulkan）。产出 `TACZ-Refabricated-<sha>`（JAR）和 `smoke-<sha>`（截图）两个 artifact |
| `iris-smoke.yml` | Iris thermal regression | `src/**`、`build.gradle`、Iris 脚本 | 矩阵三格：`iris`（不下载外部光影包）、`reimagined-off` / `reimagined-act`（Complementary r5.9.3，按固定提交和 sha256 校验下载，`COLORED_LIGHTING` 分别为 0 和 128）。光影源码和生成的光影包**不进仓库，也不进 artifact** |
| `viewer-smoke.yml` | recipe viewer runtimes | JEI/REI 相关路径 | JEI 和 REI **分开**各装一次 |
| `animation-smoke.yml` | PAL third-person runtime | PAL 相关路径 | 第三人称动画库 |
| `controller-smoke.yml` | Controllable runtime | 手柄相关路径 | Controllable + Framework |
| `review-frames.yml` | Selected game frames for review | `docs/investigations/review-frames.tsv` 有改动 | 把指定截图写回仓库，见 §5 |
| `inspect-iris.yml` | Inspect shader failure evidence | 只在它自己有改动时 | 下载某次 iris 运行的 artifact，把关键报错打成 annotation |
| `consistency.yml` | Version consistency | 见该文件 | 版本号和 README 一致性（`scripts/check_release_consistency.sh`） |

**paths 过滤是一把双刃剑**：

- 空提交或者只改文档的提交，**不会**触发 Iris 测试。
- 想重跑某个测试，就改一下它 paths 里的文件，比如在 workflow 文件里加一行注释；或者提交一个真实的小改动。
- 在本仓库的配置下，`gh run rerun` 和 `gh workflow run` 都会被拒（403）。

## 4. 写一个测试：拍照 + 按像素判定

一般模式（摘自 `ScopeLensSmoke` 的热成像史莱姆测试，有简化）：

```java
// 1. 在服务端线程摆场景：生成实体，关掉 AI 和重力，固定位置与朝向
var id = world.getServer().computeOnServer(s -> {
    var slime = EntityTypes.SLIME.create(level, EntitySpawnReason.COMMAND);
    slime.setSize(3, true); slime.setNoAi(true); slime.setNoGravity(true);
    slime.snapTo(Vec3.atBottomCenterOf(aim)); level.addFreshEntity(slime);
    return slime.getUUID();
});
// 2. 等客户端同步到
ctx.waitFor(mc -> mc.level.getEntity(id) != null);
// 3. 截图并读像素
BufferedImage image = ImageIO.read(ctx.takeScreenshot("tacz_lens_slime_hot").toFile());
// 4. 判定：数“热”像素的面积，以及准星附近（也就是正对镜头那一面）的覆盖率
if (hotArea(image) < 100) throw new AssertionError("Translucent slime missing thermal coverage");
// 5. 反向对照：加一堵墙再拍一次，确认不会透墙
```

经验：

- **每个判定都要有反向对照**：开/关、有遮挡/无遮挡、前/后。只断言“有像素”抓不到透墙、残影这类问题。
- **像素阈值用比例，不用绝对值**，比如 `min < max * 0.65`。软件渲染和光影都会带来抖动。
- **准星、HUD 这些固定笔画要从统计里扣掉**，但不要连目标本身一起扣掉。上面代码里 `Math.abs(x - w/2) < 3` 那一句就是这个用途。
- **每段测试都在日志里打一条 `PORT_*: …` 标记**，`run_client_smoke.sh` 会 grep 它们。这样“测试被跳过”就不会被误当成“测试通过”。
- **测量数据打成 `::notice::`**。GitHub 对每个 step 的 annotation 条数有上限，所以把同类数据合成一行（`paste -sd ';'`）。
- 运动测试**不要冻结游戏时间**，要的是真实渲染出来的帧。
- `SnowstormMaterialSmoke.read(path)` 是现成的 PNG 读取工具；`hotArea`、`bright` 之类的统计函数在各个 `*Smoke` 里。

## 5. 把截图提交回仓库（review-frames）

artifact 保留得很短：截图 7 天，JAR 14 天，Iris 那组没设置所以是仓库默认值。而且在某些环境下（包括本项目的 AI 协作环境）**根本下载不了**。所以值得留档的截图要写回仓库：

1. 在 `docs/investigations/review-frames.tsv` 里加行：`<运行ID>\t<类别>\t<截图名>`。
   - 类别取 `smoke`、`viewer-jei`、`viewer-rei`、`iris`、`reimagined-off`、`reimagined-act`、`pal` 之一，对应各 workflow 的 artifact；
   - 截图名必须匹配 `tacz_[a-z0-9_]+`。
2. push 之后，`review-frames.yml` 会做这些事：
   - 用 `gh run download` 取出对应 artifact；
   - 校验 workflow 路径和分支、PNG 文件头和大小上限（普通截图 512 KiB，Reimagined 1700 KiB）；
   - 拷到 `build-reports/visual/<运行ID>-<截图名>.png`；
   - 以 `ci-log: selected original in-game review frames` 提交，`pull --rebase` 后 push。
3. 在 [SCREENSHOTS_26_3.md](../SCREENSHOTS_26_3.md) 或 `build-reports/visual/README.md` 里给截图配上说明。**图下面要写清是哪次运行、什么环境、能证明什么**，不要拿测试夹具画面当宣传图。

> **注意**：CI 机器人会往分支推 `ci-log:` 提交。所以你自己每次 push 之前都要先 `git fetch && git rebase`，否则 push 会被拒。

## 6. CI 证明不了什么

- **CI 没有真显卡。**
  - 原版冒烟跑在 Lavapipe（Vulkan，CPU）上；
  - Iris 冒烟跑在 llvmpipe（GL）+ **Iris 1.11.6** 上。
  - 驱动的精度、深度格式、厂商专有行为都和玩家机器不同。
- **CI 没测过 Iris 1.12 + Vulkan。** 2026-12 玩家遇到的热成像问题 6/7（Windows、AMD、Vulkan、Iris 1.12.3、Complementary + Euphoria），CI 全绿也复现不出来。原因有两个：
  - 默认的 `iris` 那格不加载 Complementary，自然不会有 `FLICKERING_FIX` 的实体深度偏移；
  - 就算加载了，GL 和 Vulkan 的深度换算也不一样，见 [移植单 §5](../lineage/26.3-backports/R1_HOTFIX_IRIS_VULKAN.md#5-深度换算热成像问题-67-的根因)。
- **改进方向**（❓ 未尝试）：让 `iris-smoke` 多一格 “Iris 1.12.x + Lavapipe Vulkan + Complementary”。
  - 需要先确认 Iris 1.12 能在 Lavapipe 上跑起来。
  - 还要确认 `prepare_iris_smoke.py` 能按哈希固定一个 1.12 版本。
- **绿灯只说明测到的那几条通过了。** 没有对应测试的功能，要写“未验证”，不能写“已通过”（见 AGENTS.md）。

已知的噪声（看到时不要误判）：

- `AccountHudSmoke` 的 401 annotation：不影响结果；
- Reimagined 偶发 `energy_swirl` 少几个像素（59 px 量级）；
- `ObjectLightSmoke` 的 “case item (fullbright)”；
- iris 那格偶尔撞上 10 分钟超时（exit 124）。重跑办法见 §3。

## 7. 在 26.2(main) 和其他线上

- **26.2(main)** 的 CI 更全，多出三个 workflow：
  - `client-suites.yml`（“26.2 gameplay and renderer”，按 `-PtaczClientSuite` 分组跑）；
  - `distribution-smoke.yml`（“26.2 distribution TCP join”，用打包好的 JAR 真实地 TCP 进服）；
  - `shader-optics.yml`（“ADS on Complementary r5.8.1”）。它的 suite 有 `scopes`、`sights`、`pip`、`thermal-reap`、`thermal-xl50`、`report-size`、`report-marks`，屏幕是 2600×1500，跑的是**真的 Complementary**。
- 要往别的线搬 CI，按这个顺序：
  1. 先确认目标版本的 Fabric client gametest API 存在，以及版本号；
  2. 搬 `run_client_smoke.sh`，ICD 路径和后端按目标版调整（Iris 1.11 及更早只能用 GL）；
  3. 搬测试枪包和 `clientConfig/options.txt`。`preferredGraphicsBackend` 这个选项只有带 Vulkan 后端的版本才有；
  4. 最后再逐个搬 `*Smoke`。所有 API 名都要按目标版核对，**不要整目录复制**。
- 1.21.11 用的是 Java 21 + Loom remap，测试代码里的 Minecraft 类名要按 remap 后的名字写。

## 8. 提交着色器之前：本地用 glslang 编译

注入到光影包里的 GLSL 只要错一个字，**整个光影包都会失效**，玩家看到的就是“开了光影什么都没了”。没有 JDK 和显卡也能先查一遍：

本项目用的是 npm 包 `@webgpu/glslang`（WASM 版的 glslang，不需要装系统包）。思路：

1. 把 `#include <minecraft:dynamictransforms.glsl>`、`#include <minecraft:projection.glsl>` 手动替换成原版对应文件的内容；
2. `#version 330` 改成 `450`，UBO 加上 `set/binding`，满足 SPIR-V 的要求；
3. **每一种 define 组合**都编译一次。

```js
// npm i @webgpu/glslang
const fs = require('fs');
let s = fs.readFileSync('src/main/resources/assets/tacz/shaders/core/thermal_coverage.vsh', 'utf8');
s = s.replace('#include <minecraft:dynamictransforms.glsl>', fs.readFileSync('dynamictransforms.glsl', 'utf8'))
     .replace('#include <minecraft:projection.glsl>', fs.readFileSync('projection.glsl', 'utf8'))
     .replace('#version 330', '#version 450')
     .replace('layout(std140) uniform DynamicTransforms', 'layout(std140,set=0,binding=0) uniform DynamicTransforms')
     .replace('layout(std140) uniform Projection', 'layout(std140,set=0,binding=1) uniform Projection');
const variants = ['', '#define THERMAL_DEPTH_NUDGE\n#define THERMAL_FACE_SHIFT\n',
                  '#define THERMAL_DEPTH_NUDGE\n#define THERMAL_FACE_SHIFT\n#define THERMAL_Z_ZERO_TO_ONE\n'];
require('@webgpu/glslang/dist/node-devel/glslang.js')().then(g => {
  for (const def of variants) {
    try { g.compileGLSL(s.replace('#version 450', '#version 450\n' + def), 'vertex', false); console.log('OK  ', JSON.stringify(def)); }
    catch (e) { console.log('FAIL', JSON.stringify(def), e.message || e); process.exitCode = 1; }
  }
});
```

Iris 注入的片段也要按 Iris 拼接后的样子测，变量名冲突（比如 `de3b7a1` 修的那个 `tacz_bIn`）只有拼起来才看得出来。

---

**相关文档**：[docs/ci/README.md](README.md)（workflow 上线状态） · [INSTALL_MATRIX_20260902.md](INSTALL_MATRIX_20260902.md)（可选模组安装矩阵） · [移植单：R1-hotfix 的 Iris 1.12 / Vulkan](../lineage/26.3-backports/R1_HOTFIX_IRIS_VULKAN.md) · [SCREENSHOTS_26_3.md](../SCREENSHOTS_26_3.md)
