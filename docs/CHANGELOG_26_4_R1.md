# 26.4 / 26.4.1 维护记录

## 1.2.0 R1-hotfix（26.4.1，开发中，未发布）

**Minecraft 26.4.1 正式版** · Fabric Loader 0.20.1+ · Java 25+ · Fabric API 0.170.0+26.4.1 · Forge Config API Port 26.4.2（Fabric，mc26.4.x 谓词覆盖 26.4.1）。构建元数据为 `1.2.0+fabric.26.4.1.R1-hotfix`；SemVer 核心仍为 `1.2.0`。已发布文件仍为 R1，本节不代表新的 Release 或 tag。本节跟进 26.4 线 R2-hotfix（[PR #150](https://github.com/q14433686-arch/TaCZ_Refabricated_Unofficial/pull/150)，针对 `26.4` 分支，尚未合并）移植到 26.4.1 线：三处代码修复与 PR #150 逐项一致，仅注释中的版本表述按 26.4.1 适配。

| 玩家的变化 | 范围与验证 |
|---|---|
| **闪光盾格挡箭矢时崩溃（#149）**：26.4.1 的 `LivingEntity.applyItemBlocking` 返回 `Optional<Float>`，原 Mixin 仍以 `Float` 取消注入，挡下箭矢时触发 `ClassCastException`（#149 报告于本线 1.2.0 R1、必现）。现在在 Mixin 边界使用 `Optional<Float>`，由闪光盾处理时返回 `Optional.of(blocked)`；内部仍使用 nullable `Float` 表示是否拦截。 | 代码与 PR #150 一致；PR #150 载明 26.4 侧维护者实机测试、CI 编译／构建通过。**26.4.1 侧实机（盾挡箭、光影开／关）本次未复测，待补**，不以 26.4 侧结论代替本线实测。 |
| **退弹数量与展示柜锁定**：按弹药栈实际数量循环退弹，直到剩余数量为零，避免原循环公式产生多余槽位或数量异常；空主手潜行与展示柜锁定改按 hotfix2 的交互规则处理，其他手持／潜行组合保持 vanilla 行为。 | 同上游 hotfix2 的 ammo/display 修复，与 PR #150 一致；26.4.1 侧实机待补（见上行）。 |

范围仅包含上述修复及版本标记；未移入无关的 Lua 加载器重写或 Forge 专用依赖变更（与 PR #150 同口径）。26.4 R2 的半透明玻璃两处修复（闪光盾玻璃走 `itemTranslucent`、展示柜玻璃 `force_translucent`）已包含在 R1 中，不在本热修重复列入。

## R1 历史维护记录（未发布）

Minecraft **26.4 正式版** · Fabric Loader 0.20.1 · Java 25 · Fabric API 0.169.3+26.4 · Forge Config API Port 26.4.2（Fabric）。模组版本 `1.2.0+fabric.26.4.R1`，Loom 1.19.7，Gradle 9.9.2。以 [gradle.properties](../gradle.properties)、[构建脚本](../build.gradle) 与 [wrapper](../gradle/wrapper/gradle-wrapper.properties) 为准。

[调用大纲](CALLS_26_4.md) · [Mixin 索引](MIXINS_26_4.md) · [反编译](DEBUG_26_4.md) · [CI 复测](ci/README.md)

## 从哪里开始比对

- `31ebae5`：26.3 的 1.2.0 R1-hotfix2 参考基线，包含上游部分 hotfix，不保证所有第三方包兼容。[26.3 旧记录](CHANGELOG_26_3_R1.md)描述的是更早的历史，不是本版验收单。
- `c910915`：[正式版首次完整构建](https://github.com/q14433686-arch/TaCZ_Refabricated_Unofficial/actions/runs/49048115172)。迁移客户端注册表、GUI 提取、配置类型、命令、粒子解析、RenderPass 布局和 OIT。**仅编译通过时仍有建世界故障**，不能把它当成当前推荐构建。Snapshot 3/4 的依赖覆盖不适用。
- `4604789`：[命令树修正及首次双端 GameTest](https://github.com/q14433686-arch/TaCZ_Refabricated_Unofficial/actions/runs/49049934114)。`/tacz` 使用 Fabric 权限谓词、原版可序列化参数、服务端建议提供器。
- `8cfd40a`：[双后端验证](https://github.com/q14433686-arch/TaCZ_Refabricated_Unofficial/actions/runs/49052967022)。按键上下文、界面按下事件不向游戏重放、鼠标改绑、颜色同步边界校验、流体 ID 迁移。双后端是 Mesa 软件渲染，不是显卡厂商矩阵。
- `37d8a2b` / `6e3434b`：[深度回归](https://github.com/q14433686-arch/TaCZ_Refabricated_Unofficial/actions/runs/49058145724)。共享实体材质恢复深度比较和写入；补遮罩与异常像素检查。不是删除模型面或改默认资源。
- `d1378b6` / `0c478f3` / `6ec46ef`：[扩展验证基线](https://github.com/q14433686-arch/TaCZ_Refabricated_Unofficial/actions/runs/49060760882)。普通镜内文字恢复深度，最终覆盖层保持只写颜色；补合成管线预热、退出和重载时的 GPU 资源与字体缓存清理。

## 已验证与未验证

| 证据 | 覆盖 | 不代表 |
|---|---|---|
| `verify_120_resources.py` | [清单](../DEFAULT_PACK_120.tsv) 4,176 个文件、229 个索引；[246 条已记录的上游引用缺口](investigations/DEFAULT_PACK_120_SOURCE_GAPS.tsv) | 缺口已消除或第三方资源都能加载 |
| 服务端 GameTest | 70 + 25 + 126 + 3 + 5 个默认索引，202 个工作台配方、脚本、进度与普通合成 | 独立服长时间运行或真实多人联机 |
| Mesa Vulkan 与 OpenGL 各一次客户端套件 | 单人世界同步、70 套模型与动画状态机、界面与改绑、8 种普通材质与 4 种覆盖层、镜片颜色、三视图、粒子、经典与 PIP 重投影、动态实体与遮挡、标签重载、资源重载、重进存档 | 全模型逐帧画质、二次世界渲染、Iris/Sodium、物理显卡、第三方字体或长时间压力测试 |

复测优先用 **运行 ID + 源码 SHA**。Actions 工件只保留 14 天；过期时按 [CI 指南](ci/README.md) 重建。上述为开发环境测试，不替代[正式发布检查](publish/RELEASE_CHECKLIST.md)。
