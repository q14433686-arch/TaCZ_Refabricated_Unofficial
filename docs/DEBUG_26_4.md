# 26.4 查源、反编译和 Mixin 核查手册

[症状 → 调用点](CALLS_26_4.md) · [Mixin 反查](MIXINS_26_4.md) · [测试与日志](ci/README.md)

遇到崩溃先记下 **Minecraft 完整版本、加载器、实际模组 JAR、提交 SHA、客户端或服务端、后端、首个异常及其原因链**。同一 `1.2.0+fabric.26.4.R1` 可能对应多次构建，文件名不够。以下在仓库根目录执行，使用 JDK 25（含 `jar`、`javap`），示例为 Bash；Windows 可用 Git Bash 或按下文 PowerShell 示例操作。

## 1. 到哪里查

| 问题 | 先查哪里 | 不能据此推断什么 |
|---|---|---|
| 正式版改动、资源格式、渲染后端 | [Mojang 26.4 更新说明](https://www.minecraft.net/en-us/article/minecraft-java-edition-26-4)、[Fabric 26.4 移植说明](https://fabricmc.net/2026/12/08/264.html) | 更新说明不包含所有私有方法和默认状态 |
| API 事件何时触发 | [Fabric API 对应 tag](https://github.com/FabricMC/fabric/tree/0.169.3%2B26.4) 的 API 接口、`impl`、`mixin`、`testmod`；[Forge Config API Port 26.4.2](https://github.com/Fuzss/forgeconfigapiport/releases/tag/v26.4.2-mc26.4.x) | 不要用上游默认分支替代本项目锁定版本 |
| Minecraft 私有方法、嵌套类、常量、着色器 | 下文定位 Loom 当前编译依赖；IDE 看源码，`javap` 定描述符与次序，`jar tf` 核对资源 | 源码反编译器可能重排条件、隐藏桥接方法和 lambda；不要移植旧偏移量 |
| 本模组接哪一层 | [fabric.mod.json](../src/main/resources/fabric.mod.json)、[Mixin 表](MIXINS_26_4.md)、Fabric 事件 `.register(...)`、`@Mixin` 配置插件 | 类文件存在不等于注册；注册不等于插件放行；放行不等于实际走到 |
| 多个模组改同一个调用点 | 复现环境的 `latest.log`、`debug.log`（如有）、`.mixin.out`、对应版本依赖 JAR | Loom 编译路径没有玩家全部运行时模组；线上 JAR 不一定等于仓库 HEAD |

## 2. 精确定位 JAR，不猜缓存文件名

```bash
git rev-parse HEAD
java -version
javap -version
./gradlew --version
./gradlew tasks --all | grep -Ei 'genSources|decompile|runClient|runGameTest'
```

确认 Gradle 运行 JVM 与命令行 JDK 都是 25。版本取自 [gradle.properties](../gradle.properties) 与 [wrapper](../gradle/wrapper/gradle-wrapper.properties)。26.4 使用可读类名；不要套用旧 Yarn/intermediary 名称。IDE 用 Gradle 导入项目；若任务清单中有 `genSources`，运行 `./gradlew genSources` 后刷新 Gradle，在 External Libraries 跳转目标。没有源码附件时，打开 `.class` 即可用 IDE 的反编译视图。**看源码是为了理解控制流，最终定位用同版字节码。**

本仓提供只在 `-I` 时加载的 [Gradle 初始化脚本](tools/locate-class.init.gradle)。它在 `main.compileClasspath` 查精确 class 条目，不改构建或游戏文件。首次解析可能下载依赖。以 `GameRenderer` 为例：

```bash
set -e
./gradlew --no-configuration-cache -I docs/tools/locate-class.init.gradle locateTaczClass \
  -PinspectClass=net.minecraft.client.renderer.GameRenderer
MC=$(cat build/inspect/classpath-entry.txt)
printf '本次编译使用：%s\n' "$MC"
javap -classpath "$MC" -p -s -c -l net.minecraft.client.renderer.GameRenderer \
  > build/inspect/GameRenderer.txt
```

```powershell
.\gradlew.bat --no-configuration-cache -I docs/tools/locate-class.init.gradle locateTaczClass '-PinspectClass=net.minecraft.client.renderer.GameRenderer'
if ($LASTEXITCODE -ne 0) { throw '未唯一定位目标类' }
$mcJar = Get-Content -Raw build/inspect/classpath-entry.txt
javap -classpath $mcJar -p -s -c -l net.minecraft.client.renderer.GameRenderer > build/inspect/GameRenderer.txt
Select-String -Path build/inspect/GameRenderer.txt -Pattern 'renderLevel|LevelRenderer.render:|renderItemInHand' -Context 4,6
```

- 每次成功查询都会覆盖 `classpath-entry.txt`，只在返回成功后读取。0 个结果：检查拼写、侧别、依赖是否仅运行时存在；多个结果：先排查重复依赖。内部类使用二进制名，如 `'-PinspectClass=net.minecraft.client.renderer.feature.FeatureRenderDispatcher$PreparedFrame'`。
- 另查分拆的库要**重新定位**，例如 `com.mojang.renderpearl.api.pipeline.DepthStencilState`。本仓自己的字节码用 `./gradlew classes` 后的 `build/classes/java/main`，不是 `main.compileClasspath`。可选模组以复现实例 `mods/` 的准确 JAR 为准，必要时查看 `fabric.mod.json` 的 `jars` 嵌套依赖。
- 无法解析 Gradle 时，检查 `GRADLE_USER_HOME`（默认 `~/.gradle`）下的 `caches/fabric-loom`、`caches/modules-2/files-2.1`、项目 `.gradle/loom-cache/`，或启动器版本目录。**不要选搜索到的第一份 JAR**。本分支甚至留有 `.gradle/loom-cache/minecraftMaven/` 下的 **26.2** 旧 JAR，不是本次编译的 26.4。先 `jar tf "$MC" | grep -F 'net/minecraft/client/renderer/GameRenderer.class'`，再查 `version.json`（如有）。排除旧分支、快照、服务端外层 bundler 和 `-sources.jar`。缺失客户端类的纯服务端包无法用于查渲染。

## 3. 两个常见的反编译问题

### A. Mixin 找不到目标：同时查调用方和被调用方

```bash
# 延续上一步 MC 变量。-p 包括 private，-s 显示描述符，-c 指令，-l 调试表（若存在）。
rg -n -C 6 'LevelRenderer\.render:|renderItemInHand\(|renderLevel\(' build/inspect/GameRenderer.txt
javap -classpath "$MC" -p -s -c net.minecraft.client.renderer.LevelRenderer > build/inspect/LevelRenderer.txt
rg -n -A 3 'void (render|executeSolid)\(' build/inspect/LevelRenderer.txt
javap -classpath "$MC" -p -s -c 'net.minecraft.client.renderer.feature.FeatureRenderDispatcher$PreparedFrame' \
  > build/inspect/PreparedFrame.txt
rg -n 'method =|target =|ordinal|shift =|require =' src/main/java/com/tacz/guns/mixin/client/GameRendererMixin.java
```

**例：** `GameRendererMixin` 的 `method = "renderLevel"` 指包含调用的外层方法；`@At(target = "Lnet/minecraft/client/renderer/LevelRenderer;render(...)V")` 指内层调用。先在外层字节码中找 `invoke… LevelRenderer.render:`，再逐字对内层描述符。26.4 这里的参数顺序是 `GraphicsResourceAllocator, boolean, CameraRenderState, GpuBufferSlice, boolean`，返回 `void`。不要把旧版的雾色和天空开关再传回去。

- `L包/类;` 是对象，`[` 是数组，`Z/I/F/J/V` 分别是 boolean/int/float/long/void。内部类写 `$`，Shell 用单引号避免展开。实例调用的接收者不是描述符第一个参数；`@WrapOperation` 的处理器签名还要考虑接收者和 `Operation`。
- `ordinal` 从 0 开始数**符合该注入点条件的指令**，不是源码行号。检查 `slice`、`shift`、多处 `RETURN`、静态性、`@Local`、`require=0`。`lambda$loadResources$2` 等名字可能漂移；用 `javap -p -v` 查 `BootstrapMethods` 和方法体，不凭数字猜。
- 若仍难读，可使用 [Vineflower](https://github.com/Vineflower/vineflower/releases) 的本地 CLI。先看对应版本 `--help`；将输出留在忽略目录，不提交或再分发反编译源码。下面只取一个类（`MC` 必须是绝对 JAR 路径）：

```bash
mkdir -p build/inspect/input build/inspect/source
(cd build/inspect/input && jar xf "$MC" net/minecraft/client/renderer/GameRenderer.class)
# 若需内类，在同一目录按 jar tf 列出的完整条目名逐个提取；名字含 $ 时加单引号。
java -jar "$VINEFLOWER_JAR" build/inspect/input build/inspect/source
```

### B. 能启动但画面不对：查管线工厂而非只看枚举名

```bash
javap -classpath "$MC" -p -s -c net.minecraft.client.renderer.pipeline.RenderPipelines > build/inspect/RenderPipelines.txt
rg -n -C 3 'MATRICES_FOG_SNIPPET|nonOitDepthStencilState|withDepthStencilState|lambda\$text|lambda\$entity' build/inspect/RenderPipelines.txt
jar tf "$MC" | grep -E '^assets/minecraft/shaders/(core/(entity|text|screentriangle)\.|include/oit)'
rg -n 'withDepthStencilState|RenderPassLayouts\.|activeSubpass\(' src/main/java
```

若 Loom 编译 JAR 不含资源，换同一正式版的客户端 JAR 查 `assets/`。`unzip -p "$MC" assets/minecraft/shaders/core/text.vsh` 可直接读单文件。对照本仓 `scope_text.vsh` 的 `layout(location=…)`、Java `DefaultVertexFormat`、绑定布局与 GLSL 宏，不能只看变量名。查看实际运行的 `RenderSetup.pipelineProvider`，分别验证普通 `null` 阶段与 OIT 阶段；[深度状态表](CALLS_26_4.md)说明哪些层**不应该**写深度。

## 4. 区分注入前和注入后

在 IDE 的 **Minecraft 客户端或服务端运行配置**的 VM options 中临时添加（不是 Gradle daemon 的 `org.gradle.jvmargs`）：

```text
-Dmixin.debug.verbose=true
-Dmixin.debug.export=true
-Dmixin.debug.export.filter=net.minecraft.client.renderer.GameRenderer
-Dmixin.dumpTargetOnFailure=true
```

复现一次，记录实例目录与时间。到**游戏进程工作目录**下的 `.mixin.out/class/` 找导出；`runClient` 常在 `run/`，GameTest 在 `build/run/clientGameTest/`。若目标是其他类就换过滤器。服务端不要过滤客户端类。导出的是 Mixin 处理阶段的结果，不保证包含后续其他转换器。目标类未加载、过滤器不符或注入过早失败都可能没有文件。

```bash
GAME=run  # 按运行配置替换
javap -classpath "$GAME/.mixin.out/class" -p -s -c -l net.minecraft.client.renderer.GameRenderer \
  > build/inspect/GameRenderer.transformed.txt
diff -u build/inspect/GameRenderer.txt build/inspect/GameRenderer.transformed.txt | less
rg -n 'tacz\$|handler\$|wrapOperation\$|LevelRenderer\.render:' build/inspect/GameRenderer.transformed.txt
```

对照 `latest.log` 里的注入日志与实际断点命中次数。原版没目标 → 查版本；原版有、导出无 → 查声明、插件和注入条件；导出有、断点不进 → 查实际渲染路径与早退；断点进了但画面错 → 查状态、执行顺序和资源生命周期。查完移除调试参数，别把 `.mixin.out`、整包客户端或含本机路径的原始日志提交进仓库。

## 5. 跨版本定位与留证

```bash
# 不切分支。若浅克隆中没有历史对象，先从对应分支补历史。
git log --oneline -- src/main/java/com/tacz/guns/client/render/OitMaterials.java
git log -G 'withDepthStencilState|ENTITY_SNIPPET' -p -- src/main/java/com/tacz/guns/client/render/OitMaterials.java
git diff 31ebae5 6ec46ef -- src/main/java/com/tacz/guns/client/render/scope/ScopeTextRenderTypes.java
git show 5888eef:build-reports/compile-java.log | rg 'TextParameters|EntityParameters'
```

`31ebae5` 是参考的 26.3 基线，不是要合入的分支；拿不到它时用 `git fetch --depth=1 origin 26.3` 后记录 `git rev-parse FETCH_HEAD`，标明这是新抓的版本。历史诊断提交 `5888eef` 是管线工厂摘要、`b1979a9` 是着色器输入摘要，仅作线索。当前 `build-reports/compile-java.log` 会被覆写；以首行 SHA 和 [CI 运行记录](ci/README.md) 为准。

修复记录至少包含：现象、最小复现、实际后端、最先不符合预期的调用点、修改前后状态、能区分两者的断言、运行链接和未测环境。改了注入点要重跑 `python3 docs/tools/mixin_index.py` 并检查差异。
