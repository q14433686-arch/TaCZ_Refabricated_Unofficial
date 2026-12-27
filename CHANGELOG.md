# 更新日志（26.1.2 / Fabric）

## 1.2.0+fabric.26.1.2.R2

发布时间：2026-12-28

### 本次更新

- 修复与 TaCZTweaks 2.14.2 的启动兼容性：`IMeleeWeapon` 恢复上游唯一的五参 `performAttack(ServerPlayer, ItemStack, MeleeAction, Vec3, Vec3)` 签名，连招六参逻辑改为内部 `performAttackWithCombo(...)` 并通过线程上下文传入 combo，避免 TaCZTweaks 的 `@Inject(method = "performAttack")` 同时匹配到六参重载而触发 Mixin 描述符错误。

- 对齐 Neo 1.2.0 R1-hotfix 修复：
  - Lua 脚本沙箱安全加固：禁止脚本通过 `require` 等入口任意加载 Java 类，屏蔽 `load` / `loadfile` / `dofile` / `package`，单个脚本异常不再拖垮整体加载；补充 `ScriptManagerTest` 并更新 `ClientActionTasksTest`。
  - 低帧率连射：渲染帧 START 主动轮询待发射请求（`pollPendingShot()`），避免低帧率下扣扳机响应延迟。
  - ClothConfig 警告页背景只绘制一次，避免重复模糊。
  - 默认枪包同步上游 1.2.0-hotfix2 的 66 个文件：FMP13 热成像瞄具、PSG 枪托 / HM50B 原厂枪托模型数据调整、手枪中增高架、配件排序 / 标签、`es_es.json` 等。
- 对齐上游 1.2.0-hotfix2 Java 修复：
  - 展示柜锁定 / 解锁手势改为潜行 + 主手空手（`GunDisplayCaseBlock`、`DisplayRackInteractions`），主手持物与副手交互保持原版行为。
  - 退弹改为按剩余弹量循环扣减（`AbstractGunItem.dropAllAmmo` 的 `while (remaining > 0)`），修正退弹多发 / 少发。
- 追平 26.3 R2 功能：
  - LRTactical 全量：近战连击 / 输入缓冲 / 背刺 / 屏震、消耗品切换使用、铁砧守卫、可燃与燃烧瓶、手臂动作；`flash_shield` 闪光盾（含 `blockUsingItem` 本线签名适配与 `ShieldDisplayManager`）；新增 `src/lrtactical_assets` 独立美术资源根（274 个文件）、`LRTACTICAL_ASSETS.tsv` 账本与许可 NOTICE；删除 18 个 `test_*` 残留索引 / 配方与测试物品兜底；LR 创造栏改为上游三页排序。
  - HUD3 准星系统与 CS2 / 无畏契约准星码导入导出（新增 67 个中英 `view_tuning` 语言键）。
  - PAL 第三人称动画（非玩家假人过滤）。
  - 近战交互键、创造栏枪包过滤与工作台展示适配；`DamageCooldownUtil` 使用本线兼容写法；`SecondOrderDynamics` 仅最小化增加 `reset(float)`。
  - 明确保留本线原有热成像与瞄准镜 / PIP 渲染管线，未套用 26.3 的 OIT / ScopePip 渲染重构。
- 版本更新为 `1.2.0+fabric.26.1.2.R2`，显示名同步为 `[UNOFFICIAL] TaCZ Refabricated (26.1.2 R2)`。

### 适用环境

- Minecraft 26.1.2 / Fabric（仅 Fabric 加载器，不可与 Forge / NeoForge 版混装）
- Fabric Loader 0.19.3+
- Java 25+
- Fabric API 0.155.2+（构建使用 0.155.2+26.1.2）
- Forge Config API Port 26.1.5+
- 枪包 `dependencies.tacz` 按 1.2.0 核心版本比较，`+fabric...` 构建元数据不影响 `>=1.1.8` / `>=1.2.0` 匹配。

### 验证与边界

- 本地版本一致性门禁 `scripts/check_release_consistency.sh --strict`、`scripts/verify_lr_assets.py --strict` 等静态门禁通过；合并前后源码树已做离线 `javac` 差集核验（1290 个源文件），新增真实编译错误 0。
- 发布包取自对应提交的 GitHub Actions `build` 工作流产物；CI 自动测试结果以 Actions 运行记录为准。
- 本次未新做游戏内手动测试、专用服务器联机测试或 GPU 光影实机人工测试。

历史版本与移植记录见 `docs/CHANGELOG_26_1_2_R3.md、docs/PORT_1_2_26_1_2.md`。
