# 更新日志（1.21.11 / Fabric）

## 1.2.0+fabric.1.21.11.R2-hotfix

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
- 版本更新为 `1.2.0+fabric.1.21.11.R2-hotfix`，显示名同步为 `[UNOFFICIAL] TaCZ Refabricated (1.21.11 R2-hotfix)`。

### 适用环境

- Minecraft 1.21.11 / Fabric（仅 Fabric 加载器，不可与 Forge / NeoForge 版混装）
- Fabric Loader 0.19.3+
- Java 21+
- Fabric API 0.141.6+（构建使用 0.141.6+1.21.11）
- Forge Config API Port 21.11.1+
- 枪包 `dependencies.tacz` 按 1.2.0 核心版本比较，`+fabric...` 构建元数据不影响 `>=1.1.8` / `>=1.2.0` 匹配。

### 验证与边界

- 本地版本一致性门禁 `scripts/check_release_consistency.sh --strict`（取自默认分支 26.2(main) 同版脚本）通过；`tests/test_audit_12111_jar.py` 5 项单元测试通过。
- 发布包取自对应提交的 GitHub Actions `build` 工作流产物；CI 自动测试结果以 Actions 运行记录为准。
- 本次未新做游戏内手动测试、专用服务器联机测试或 GPU 光影实机人工测试。

历史版本与移植记录见 `docs/CHANGELOG_1_21_11.md`。
