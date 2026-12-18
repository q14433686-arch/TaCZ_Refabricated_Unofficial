# LRTactical 对齐包：从 26.3 移植到 26.4 与 1.21.11

**状态：两条线都是 OPEN。** 本文写给接手移植的人或代理。

26.3 线已经把 LesRaisins Tactical Equipements（上游 1.21.1 `cd7a39c`）的原作资源和玩法细节补齐了。26.4 和 1.21.11 都有 LR 的基础框架（约 110 个类），但还没有这一轮的内容：原作美术、闪光盾、背刺、燃烧瓶、近战第三人称动画、切换式消耗品、铁砧保护等。

本文说明要移植哪些内容、到哪里找参照、目标版上要注意什么，以及**怎样才算完成**。

---

## 0. 执行规则（先读，不可跳过）

1. **你负责把移植推进到完成，不是推进到「能编译」。**
   - 每完成一批，就编译、实机验证、修问题、记录证据，然后开始下一批。
   - 不要在中途停下来等维护者确认，能从源码、字节码或测试里查到的答案自己去查。
   - 遇到阻塞时：先读目标版的反编译源码，换个实现方式，再写一个最小复现测试。
   - 真正需要人的事（许可、凭据、只有特定硬件才能测的项目）写进状态表，然后**继续做其他行**。
2. **完成的定义：** §3 状态表里每一行都满足下面两种情况之一。
   - 第一种：代码已在目标分支上，且至少有**两种不同的验证方式**，其中**至少一种是真实游戏客户端**（§4 的方式 A、C 或 D）。每种验证都附证据链接（CI 运行、日志里的 `PORT_*` 行、截图或录像）。
   - 第二种：标为「不适用」或「放弃」，并写明原因。
3. **以下这些都不算通过：**
   - 编译绿灯；
   - 26.3 的 CI 结果；
   - 只在 Loom `runClient` 开发环境里跑过；
   - 只看日志没有报错。
4. **每个自动检查都要有反例对照。** 反例应当在功能缺失时让检查失败，例如：没有 `third_person_animation` 的匕首、半径外的爆炸、原版药水松键即停。没有反例的检查，证明不了功能存在。
5. **状态要保持诚实。** 没测到的就写「未验证」，测试失败就写失败和原因，不要改宽阈值来凑通过。如果有意放宽阈值，要写出理由（例如 1.21.11 的震屏幅度本来就更小，见 §2.2）。
6. **每一轮结束都要更新两处：** 本文 §3 的状态表，以及[交接账本](../HANDOFF_LEDGER.md)里对应那一行（目标 SHA / JAR 与 CI 链接 / 验证方式 / 剩余项）。

---

## 1. 参照

| 参照 | 位置 |
|---|---|
| 26.3 实现（按批次的提交） | 都在本仓库分支 `arena/9b192f04-tacz-refabricated-unofficial` 上，合入 `26.3` 后 SHA 不变：<br>`a464b17` 原作资源（独立资源根 + 清单）<br>`f8c97bb` 闪光盾、背刺、display 音效，删除 test_* 物品<br>`397976c` 燃烧瓶、易燃效果、粒子参数反序列化<br>`0a686d1` 近战对齐、第三人称 PAL 动画、左右键屏蔽、交互键<br>`6267877` 切换式消耗品、铁砧保护、爆炸震屏、创造栏筛选与包信息、手臂与副手<br>`86f4150` 客户端测试（`LrTacticalSmoke`、`PalRuntimeSmoke` 的 LR 段）、文档 |
| 行为说明和有意的差异 | `docs/PORTING_NOTES.md` §2.5 与 §2.5.1。**必读**：其中写明了哪些地方故意和上游不同，以及原因 |
| 上游 | [LesRaisins-Tactical-Equipements `cd7a39c`](https://github.com/LesRaisins-Studios/LesRaisins-Tactical-Equipements/tree/cd7a39c)（NeoForge 1.21.1） |
| 资源许可 | `LICENSES/LRTactical-Assets.NOTICE.md`：作者非正式许可，仅限本移植，不得售卖，任一作者可撤回。资源必须留在独立资源根 `src/lrtactical_assets/resources/`，保证能一步移除 |
| CI 实机测试做法 | [docs/ci/REAL_GAME_TESTING.md](../../ci/REAL_GAME_TESTING.md) |

查看某一批的完整改动：

```sh
git show --stat 0a686d1
git diff 31ebae5 86f4150 -- src/main/java/me/xjqsh/lrtactical
```

**用 git 取得参照的方法是 `show` 或 `diff`，不要直接 cherry-pick。** 26.3 的写法依赖 26.3 的 API（如 `GuiGraphicsExtractor`、`mc.gui.screen()`、`applyItemBlocking`）。要搬走的是行为和测试，平台调用要按目标版重写。

---

## 2. 两条接收线的现状

核对时间 2026-12。动手前先 `git fetch`，重新核对一次。

| | 26.4 | 1.21.11 |
|---|---|---|
| 核对时的 HEAD | `89d243ea` | `ec18ca44` |
| 平台 | MC 26.4，Java 25，Loader 0.20.1，Fabric API `0.169.3+26.4`，无 remap | MC 1.21.11，**Java 21**，Loader 0.19.3，Fabric API `0.141.6+1.21.11`，**Loom remap + refmap** |
| PAL | 1.2.7（与 26.3 相同） | **1.1.9**，API 有差异，见该分支的 `compat/playeranimator/pal/**` |
| 已有 LR 类 | 111 | 113 |
| 实机 CI | `build.yml` 已经在 xvfb 下跑 `run_client_smoke.sh`（Vulkan 和 OpenGL 各一次） | `build.yml` 里有 `runGameTest`（服务端）和 `-PtaczClientSmoke runClientGameTest` |
| 现有测试类 | 7 个（Catalog / PackClient / PackServer / Scope*） | 4 个（PackClient / Conversion* / ExportUpgrade） |

### 2.1 26.4 缺的类（与 26.3 相比，共 28 个，路径相对 `me/xjqsh/lrtactical/`）

```
api/animation/FlashShieldAnimationStateContext  client/animation/LrThirdPersonAnimation
client/animation/ThirdPersonAnimationConfig     client/camera/ScreenShake
client/input/ConsumableToggleUse                client/input/LrClickBlocker
client/input/LrInteractKey                      client/renderer/item/FlashShieldItemRenderer
client/resource/display/ShieldDisplayInstance   client/resource/manager/ShieldDisplayManager
compat/pal/LrPalAnimations                      compat/pal/LrPalRotationAdjustment
effect/BurnedEffect  enchantment/Backstab  init/ModSounds  item/FlashShieldItem
mixin/client/AvatarRendererArmPoseMixin         mixin/client/MinecraftToggleUseMixin
mixin/common/AnvilMenuMixin                     mixin/common/LivingEntityFlammableMixin
mixin/common/LivingEntityFlashShieldMixin       mixin/common/PlayerAttackBackstabMixin
mixin/common/PlayerFlammableMixin               network/ServerMessageCustomSound
network/ServerMessageMeleeAnimation             network/ServerMessageScreenShake
network/ServerMessageShieldFeedback             resource/serializer/ParticleOptionsDeserializer
```

26.4 和 26.3 相差一个小版本，大部分代码应当可以直接对照。但每个 mixin 目标和每个原版方法签名，都要在 26.4 的源码里重新确认，不能假设没有变化。

### 2.2 1.21.11 的情况

1.21.11 缺上面同一组类，但其中三项**已有自己的实现，不要覆盖**：

- **爆炸震屏：已有 `client/camera/ScreenShakeState` + `network/ServerMessageScreenShake`。**
  - 包 ID 同样是 `lrtactical:s2c_screen_shake`。
  - 这一版是有意重新设计的：按客户端 tick 衰减，幅度 ×0.04 换算成角度，最大 12°。26.3 是照搬上游、按渲染帧衰减。
  - 保留 1.21.11 的设计，只检查 `GrenadeEntity` 确实会发出这个包。
  - 移植 `LrTacticalSmoke` 的震屏段时，「近处必须偏转 ≥1°」这个阈值要按本线的公式重新计算。1.8 格外的距离系数约为 0.55，峰值约 1.1°，阈值建议 ≥0.3°。远处反例（偏转 0）保持不变。
  - **测试期间把玩家的 `EXPLOSION_KNOCKBACK_RESISTANCE` 设为 1，结束后还原**（1.21.11 若没有该属性，则在爆炸后把玩家传回原位，再读取镜头角度），并断言玩家位移 < 0.5 格。客户端按玩家**当前**到爆心的距离计算衰减，被炸飞到半径 ×2 以外，震屏就归零了。26.3 的 CI 曾因此抖动失败：同一份代码，一次通过，另一次近处只有 0.25°。
- **耳鸣消声：** 已有 `mixin/client/SoundEngineMixin`。26.3 对应的是 `SoundInstanceVolumeMixin`。
- **闪光致盲层：** 已有 `mixin/client/GuiGraphicsMixin`。26.3 对应的是 `GuiGraphicsExtractorMixin`，因为 26.x 把 `GuiGraphics` 改名了。

这三项要按 26.3 的验收方式实测，**确认行为对齐即可，不需要重写**。

1.21.11 上还要额外注意：

- **用 Java 21 编译。** 不要使用 Java 22 以后才有的语法和 API。
- **mixin 要对照 1.21.11 的真实方法描述符。** 跑 `python3 docs/verify_mixin_targets.py`。发行 JAR 必须是 remap 之后的版本，并且要用这个 JAR 测试。
- **`Minecraft#screen` 在 1.21.11 仍是字段。** 26.2 之后才移到 `mc.gui.screen()`。
- **HUD 用 `GuiGraphics`，不是 `GuiGraphicsExtractor`。**
- **格挡接口要按本版实现。** 1.21.11 已有 `BLOCKS_ATTACKS` 组件（1.21.5 引入）。确认 `applyItemBlocking`、`blockUsingItem` 在本版的名字和参数后，再写 `LivingEntityFlashShieldMixin`。
- **PAL 1.1.9 先核对四件事：**
  - 有没有 `replaceAnimationWithFade`；
  - 有没有 `getCurrentAnimationInstance`；
  - 有没有 `isActive`；
  - `fadeOut` 会不会让控制器永久静音（26.x 上用的 1.2.5+ 会）。
  
  核对方法是写一个测试：停止 → 重新装备 → 层恢复播放（26.3 的 `PalRuntimeSmoke#lrMelee` 就是这样测的）。
- **sounds.json 顶层不能混入非对象值**，例如 `_comment` 字符串。

---

## 3. 批次与状态表

同一条线内按批次顺序做，每批完成后立刻验证。下表每一格都要回填。

| # | 批次（26.3 提交 → 主要文件） | 目标版要接的东西 | 26.4 状态 / 证据 | 1.21.11 状态 / 证据 |
|---|---|---|---|---|
| B0 | 原作资源 `a464b17`：`src/lrtactical_assets/**`、`scripts/port_lrtactical_assets.py`、`LRTACTICAL_ASSETS.tsv`、`build.gradle` 资源根、NOTICE | 独立资源根接进本线的 `processResources`；删除 test_* 物品与配方；按本线的物品模型、item definition 格式生成 `items/*.json` | OPEN | OPEN |
| B1 | 闪光盾 / 背刺 / 音效 `f8c97bb`：`FlashShieldItem`、`LivingEntityFlashShieldMixin`、`ServerMessageShieldFeedback`、`Backstab`、`PlayerAttackBackstabMixin`、`ModSounds`、`ServerMessageCustomSound`、`FlashShieldItemRenderer`、`Shield*Display*` | 本版的格挡入口；攻击者 `WEAPON` 组件的破盾时间；附魔数据包格式 | OPEN | OPEN |
| B2 | 燃烧瓶 / 易燃 `397976c`：`BurnedEffect`、`LivingEntityFlammableMixin`、`PlayerFlammableMixin`、`ParticleOptionsDeserializer` | 本版粒子参数 codec；着火 tick 的接口 | OPEN | OPEN |
| B3 | 近战对齐 + PAL `0a686d1`：`LrClickBlocker`、`LrInteractKey`、`LrThirdPersonAnimation`、`ThirdPersonAnimationConfig`、`compat/pal/*`、`ServerMessageMeleeAnimation`、`AvatarRendererArmPoseMixin`、TACZ 侧的 `InteractKey`、`InteractKeyTextOverlay`、`SafeAdjustmentModifier` | 本版 PAL API。PAL 层只在装了 PAL 时加载，没装时退回原版姿势，并且不能崩溃 | OPEN | OPEN |
| B4 | 小功能 `6267877`：`MinecraftToggleUseMixin`、`ConsumableToggleUse`、`UsePressGate#consumeCurrentPress`、`AnvilMenuMixin`、`ScreenShake`、`CreativePackFilters`、`GunSmithTableScreen`、`PlayerModelMixin`、`FirstPersonHandsAndItemsRendererMixin` | 26.4 全部移植；1.21.11 震屏按 §2.2 保留原实现 | OPEN | OPEN |
| B5 | 测试 `86f4150`：`LrTacticalSmoke`、`PalRuntimeSmoke` 的 `lrMelee` 段、`run_client_smoke.sh` 的 `PORT_LR_*` / `PORT_PAL_LR` 标记 | 本线的测试入口与 CI。1.21.11 没有 `run_client_smoke.sh`，标记检查要加进 `build.yml` 的 client 步骤 | OPEN | OPEN |
| B6 | 近战连击修复 `573989bf`：`CombatData#getAttackInfo`（循环取段）、`CombatProperties`（服务端 5 tick 输入缓冲）、`MeleeAttackKeys`（按住连击、客户端 3 tick 提前缓冲、Pre 记录按键、`ensureHasSentCarriedItem`）、`TaCZFabricClient` 注册、`LrTacticalSmoke.melee` 与 `PORT_LR_MELEE` 标记 | `CombatData` 那一行是最小修复，单独就能解决「只有动画没伤害」，先做它；其余按本线的输入事件接 | OPEN | OPEN |

**刻意不移植的内容**（理由见 PORTING_NOTES §2.5.1）。照着做，不要「补回去」：

- 上游的客户端索敌包 `CMeleeAttackRequest`、`SResetMeleeSyncMessage` 和 `preparingAttack` 超时。本移植的命中判定在服务端。
- `destroy_multiplier`：原版 `explode` 不支持这个参数。
- `ConsumableUseEvent`：NeoForge 事件总线 API，本仓库没有调用方。

---

## 4. 实机测试：必须用多种方式

单一的测试方式各有盲区：

- 自动测试会漏掉「看起来不对」的问题；
- 手动测试会漏掉回归；
- 单人世界会漏掉网络同步问题。

因此**每个功能至少要用两种方式验证，其中至少一种是真实客户端**。

### 方式 A：CI 里的真实客户端 GameTest（必做）

移植 `LrTacticalSmoke` 和 `PalRuntimeSmoke#lrMelee`，接进本线的 `PackClientSmoke` 分派流程，再把标记检查加进 CI 脚本。写法参照 [REAL_GAME_TESTING.md](../../ci/REAL_GAME_TESTING.md) §4 与 §6：

- **输入：** 用 `ctx.getInput()` 走真实的输入处理器（`MouseHandler.onButton` / `KeyboardHandler.keyPress`），不要直接调用功能方法来代替按键。切换式消耗品要分别在**鼠标绑定**和**键盘绑定**两种情况下测试。键盘事件不可取消，这时要靠 `UsePressGate` 挡住重新开始。
- **服务端和客户端状态都要断言。** 例如 `isUsingItem` 两端都要检查。
- **截图要能读出结论。** 例如切换式消耗品的进度条：视角朝天，统计绿色像素，取消后应当归零。
- **每段测试结束都要打一行 `PORT_*:`，并在 CI 脚本里用 `grep -Fq` 强制检查**，防止测试静默跳过。
- **把状态复原。** 震屏测试结束要调用 `ScreenShake.stop()`（1.21.11 用对应方法），并复原按键绑定、无敌状态和位置，否则后面的截图会歪。

26.3 的参照标记：

```
PORT_LR_TOGGLE: potion control released; ai2 kept using after mouse/key release, ...
PORT_LR_ANVIL: bat+bat repaired to damage 0, bat+dagger empty
PORT_LR_SHAKE: baseline … deg, explosion outside radius x2 … deg, LR grenade 1.8 blocks away … deg
PORT_PAL_LR: bat idle arm Δrot=… vs dagger, attack_right Δrot=… vs idle; one-shot ended alone, replay, stop and re-equip passed
```

### 方式 B：服务端 GameTest（适合纯逻辑）

用 `fabric-gametest` 和 `helper.makeMockPlayer(GameType.SURVIVAL)` 测不依赖画面的结算：

- 闪光盾正面挡伤害、背面不挡、穿透箭和 `bypasses_shield` 不挡、耐久按 `min(伤害, 剩余耐久)` 扣减、被斧子攻击后禁用 30 tick；
- 背刺附魔的伤害倍率；
- 燃烧瓶火区让实体着火，易燃效果下火焰伤害 ×2；
- 消耗品读完后的效果、冷却和扣除数量；
- 铁砧：同款可以修复，不同款不能合并。

这一层的结果**不能代替**方式 A、C、D。

### 方式 C：发行 JAR 手动进游戏（必做，至少一次完整走查）

把**发行 JAR** 装进干净的启动器实例。1.21.11 用 remap 之后的 JAR，不要用 dev 或 sources JAR。按下表逐项操作，每项留一张截图或一段录像，失败的项写出现象。

| 功能 | 操作 | 应当看到 |
|---|---|---|
| 资源 | 打开创造栏的 LR 分页 | 3 把近战武器、6 种投掷物、10 种消耗品和闪光盾都有模型和图标，没有紫黑方块或 `item.lrtactical.*` 原始键名 |
| 闪光盾·格挡 | 主手持盾，面对僵尸，让它攻击 | 不掉血，盾耐久下降，听到格挡声，第一人称盾牌有一次受击晃动（`normal_shake`） |
| 闪光盾·背面 | 背对僵尸 | 正常掉血 |
| 闪光盾·破盾 | 让另一名玩家或卫道士用斧子攻击 | 盾失效约 1.5 秒（30 tick），第一人称盾牌剧烈晃动（`hard_shake`） |
| 闪光盾·闪光 | 按住右键约半秒 | 前方的生物被致盲，自己也短暂致盲并耳鸣 |
| 近战 | 持棒球棍左键、右键，连续点击 | 轻击、重击、连击动画和音效正常；对着门点击不会开门，对着方块点击不会挖掘 |
| 交互键 | 持近战武器，按住 K 对着门 | 门打开，HUD 显示交互提示 |
| 背刺 | 给近战武器附上背刺，从背后攻击 | 伤害明显高于正面攻击 |
| 燃烧瓶 | 投掷到地面 | 形成火区，实体着火；有易燃效果的实体受到的火焰伤害更高 |
| 切换式消耗品 | 点一下右键，然后松开 | 继续读条，HUD 显示绿条和「按右键取消」 |
| 取消使用 | 读条中再点一下右键 | 停止读条，物品不消耗，也不进入冷却 |
| 读完使用 | 松开后等待读条结束 | 效果生效并进入冷却。把使用键改绑到键盘后重复一遍 |
| 铁砧 | 放入损坏的棒球棍 + 棒球棍，再试损坏的棒球棍 + 匕首 | 前者可以修复，后者没有结果 |
| 震屏 | 手雷在身边爆炸，再在 20 格外爆炸 | 前者镜头晃动，后者不晃 |
| 创造栏 / 工作台 | 在 LR 分页使用枪包筛选；在工作台里选中 LR 产物 | 能按包筛选；显示包信息，并有链接按钮 |
| 副手 | 副手拿火把，主手拿 LR 物品 | 第一人称下不渲染副手（物品声明了 `blockOffhandRendering`） |
| 没有 PAL | 卸掉 PAL 后持棒球棍进入游戏 | 不崩溃，第三人称退回原版持握姿势 |

### 方式 D：专用服务器 + 两个客户端（网络相关的功能必做）

单人世界的集成服务器会掩盖同步问题。用专用服务器配两个客户端测试：

- **B 看 A 的第三人称近战动作：**
  - A 持棒球棍时，B 看到待机动作；
  - A 攻击时，B 看到攻击动作（`ServerMessageMeleeAnimation` 不会发给 A 自己）；
  - A 持匕首时，B 看到原版姿势。
- **震屏只发给爆炸半径 ×2 内的玩家：** A 在爆点旁，B 在 30 格外。
- **闪光盾格挡反馈只发给持盾者本人。**
- **切换式消耗品：** 读条中取消时，服务端也停止读条，不出现客户端停了、服务端还在读的分叉。
- **两个客户端各自记录日志：** 不能出现未知 payload、解码失败或断线。

### 方式 E：可选组合（逐一单独测试）

- 有 PAL 和没有 PAL；
- 光影开和关（闪光致盲层、进度条等 HUD）；
- 使用键绑定在鼠标和键盘上；
- 装了 Controllable 时用手柄操作；
- 与 JEI、REI 分别一起安装，检查 LR 配方显示。

### 功能 × 验证方式的最低要求

| 功能 | 至少要做 |
|---|---|
| 资源加载与模型 | A（截图）+ C |
| 闪光盾 | B + C，第三人称与反馈再加 D |
| 近战 / 左右键屏蔽 / 交互键 | A 或 C，加上 D |
| 第三人称 PAL 动画 | A（`lrMelee`）+ D + E（没有 PAL） |
| 燃烧瓶 / 易燃 | B + C |
| 切换式消耗品 | A（鼠标与键盘）+ C，再加 D |
| 铁砧 | A 或 B，加上 C |
| 震屏 | A + D |
| 创造栏 / 工作台 / 副手 | C（截图），能自动化的再加 A |

---

## 5. 26.3 踩过的坑

- **26.x 的 GUI 在 alpha=0 时会跳过整段绘制。** 动态 alpha 至少夹到 1，否则淡出会变成突然消失。1.21.11 没有这条限制，但保留下限也没有坏处。
- **PAL 1.2.x 不能用 `fadeOut` 停止动画**，否则控制器会永久静音。要用 `replaceAnimationWithFade(standardFadeIn(n, …), null)`。`AdjustmentModifier.get3DTransform` 在第一个 tick 之前会抛空指针，要用 `SafeAdjustmentModifier` 包一层。
- **mixin 的辅助代码不要放在 mixin 包里**，也不要把 mixin 嵌套在别的类里。
- **LR 物品共用注册物品**，所有近战武器都是 `MeleeItem`，靠 `CUSTOM_DATA` 里的 id 区分。凡是只看注册物品的原版逻辑都要检查，包括铁砧、创造栏分组和配方显示。
- **远端玩家在客户端上的 `getDeltaMovement()` 基本不更新。** 判断移动状态要用位置差。
- **进度条像素检查要选干净的背景。** 视角朝天时，天空的蓝色大于绿色，绿色进度条才能被准确识别。
- **gametest 的帧按真实时间渲染，partialTick 是真实值。** 截图会额外渲染一帧，deltaTicks=1。按帧衰减的效果（例如 26.3 的震屏）会被截图推进一帧。
- **PAL 工作流对每个 `Avatar` 都调用工厂**，包括 Mannequin（1.21.9 起就有）和单人存档里服务端的玩家。`LrPalAnimations` 和 TACZ 的 `PalAnimationManager` 都必须在开头写 `if (!(avatar instanceof AbstractClientPlayer)) return null;`。这两条线目前的 `PalAnimationManager` 还没加这个判断。另外要一并移植 `MannequinSmoke`（真实 `/summon` → 空手/拿枪/拿棒球棍渲染 → PAL 层断言），默认流程和 PAL 流程各跑一次。详见 [#145](https://github.com/q14433686-arch/TaCZ_Refabricated_Unofficial/issues/145)。
- **连击序号要循环，不能越界返回 null。** `CombatData#getAttackInfo(action, index)` 的 `index` 是该动作累计已执行的次数，必须 `list.get(Math.floorMod(index, size))`（上游 `index % size`）。26.3 曾写成越界返回 null：第二击起只有动画、没有伤害、没有冷却。**26.4（`89d243ea`）、1.21.11（`ec18ca44`）、26.2(main)（`ed0b807a`）、26.1.2（`97dc3e40`）截至 2026-12-02 都还是旧写法**，见 B6。后两条线已封存；若重新开放，`CombatData` 这一行同样适用。
- **gametest 里测近战一定要断言「第二下」。** 第一下永远正常，只测一下的测试抓不到上面的 bug。`LrTacticalSmoke.melee` 每次点击都记录 `getActionCount` 和客户端冷却的前后值，失败信息里会带上，看一眼就知道点击有没有进到攻击逻辑。

---

## 6. 交接格式

每条线完成或暂停时：

1. 更新 §3 状态表，每一格写成「状态 / 目标提交 / 证据链接」。状态取值：`OPEN` / `CLAIMED(分支)` / `DONE(commit)` / `DECLINED(原因)` / `未验证`。
2. 在[交接账本](../HANDOFF_LEDGER.md)新增或更新对应的行，内容包括：
   - 目标 SHA；
   - 该线 JAR 和 CI 运行链接；
   - 方式 A–E 分别做了哪些；
   - 剩余项及原因。
3. 截图提交回 `build-reports/visual/`（流程见 REAL_GAME_TESTING §5），并在该线的截图文档里加图题。
4. 更新该线 README 的 LRTactical 段落和发布文案（`docs/publish/`）。只写已经实测的内容，没测到的写「未验证」。

---

## 7. 可以直接交给代理的任务说明

> 你在 `q14433686-arch/TaCZ_Refabricated_Unofficial` 的 `<26.4 或 1.21.11>` 线上工作。目标是把 `docs/lineage/26.3-backports/LR_TACTICAL.md` 列出的 LRTactical 对齐包（26.3 提交 `a464b17`…`86f4150`）完整移植到这条线。
>
> 请按以下方式工作：
>
> - 按 B0→B5 的顺序推进。每完成一批就编译，并按 §4 至少用两种方式实机验证，其中一种必须是真实客户端。然后修复问题、记录证据，再开始下一批。
> - 不要停在编译通过，也不要在中途等待确认。能从目标版源码、字节码或测试里查到的答案，自己去查。
> - 遇到阻塞时，换一种实现方式，或者先写最小复现测试。确实需要人处理的事项写进状态表，然后继续做其他批次。
> - 每个自动检查都要带反例对照，并输出 `PORT_*` 日志标记，在 CI 里强制检查。
> - CI 失败时，读注解和日志，修好后重新推送，直到 CI 通过。
> - 不要为了通过而放宽阈值。有意调整阈值时，要在文档里写明理由。
> - 遵守 §3 的「刻意不移植」清单，以及 §2.2 中 1.21.11 已有实现的保留规则。
> - 每一轮结束更新 §3 状态表和交接账本。全部行都满足 §0 第 2 条之后，才算完成。
