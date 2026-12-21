# 发布检查单（Release Checklist）

> `AGENTS.md` §4 与 `.github/workflows/consistency.yml` 引用的正式清单。
> 首刊 2026-08-31（此前该文件名被引用但从未写出——本文补上这笔账）。
> 逐条打勾后再点 "Publish release"，顺序即建议执行顺序。

## 0. 版本号（最容易错，先做）

- [ ] `gradle.properties` 的 `mod_version` 已是目标版本
      （形如 `1.2.0+fabric.26.4.1.R1-hotfix`；规矩见该文件注释块——SemVer 核心
      `1.2.0` 对应本线枪包基线，发布身份只放 build metadata，hotfix 序号不加分隔符）。
- [ ] `fabric.mod.json` 的 `name` 括号里与 `description` 末尾的版本表述一致。
- [ ] README 五处一致：顶部版本句 /「已使用 R? 版本号」提示行 / 支持环境表两行 /
      SemVer 说明段。
- [ ] 机器校验通过：
      ```bash
      bash scripts/check_release_consistency.sh --strict --links
      python3 scripts/verify_120_resources.py
      python3 docs/tools/mixin_index.py --check
      ```
      `--all` 的默认分支列表未包含 26.4，不能代替当前分支检查。

## 1. 代码状态

- [ ] 核对目标源码 SHA 的 [build 工作流](../../.github/workflows/build.yml)、JAR 和 `smoke-<SHA>` 工件。回写日志的机器人提交不等于被测 SHA。
- [ ] 按 [CI 复测步骤](../ci/README.md) 确认服务端、Vulkan、OpenGL 三组日志和截图；只看 `compileJava` 不够。
- [ ] [26.4 变更记录](../CHANGELOG_26_4_R1.md) 区分自动化、实机和未验证环境。
- [ ] 已知边界（README §7）没有因本版本改动而失真。

## 2. 构建与冒烟

- [ ] 用发布 jar（不是 IDE 运行）在干净实例冒烟：主菜单 → 进世界 →
      默认枪包加载 → 开枪/开镜各一次。
- [ ] 有光影环境的话：开一个主流 pack 开镜看一眼（掩码桥日志行
      `[TACZ Scope] Iris scope-mask bridge active` 只证明桥接激活，仍须检查画面）。
- [ ] 服务端保险（可选，2 分钟）：`java -jar server.jar nogui` 到
      `Done!`，无 mixin/ClassNotFound 报错。

## 3. GitHub Release

- [ ] tag 与文件名含完整版本（`TACZ-Refabricated-26.4.1-1.2.0+fabric.26.4.1.R1-hotfix.jar`）。
- [ ] **Release 正文首行必须是环境行**（MC + 加载器 + Java + Fabric API +
      Forge Config API Port 的版本要求）——`AGENTS.md` §4 的硬规定。
- [ ] 正文的修复/特性声明全部有实测或 commit 依据，无「顺嘴写上」的项。

## 4. 三站同步（如本次要发）

- [ ] `docs/publish/CurseForge.md` / `Modrinth.md` / `MCMOD.md` 的版本号、
      changelog 块已刷到本版本；`[[ ]]` 占位符全部替换（发布前搜 `[[`）。
- [ ] 三站红线复核（项目名不带版本号、NC 许可、非官方声明）见
      `docs/publish/README.md`。

## 5. 发完之后

- [ ] README 的「未随发布打包的主线增量」清单清空或改写（增量已随本版本发出）。
- [ ] `docs/lineage/HANDOFF_LEDGER.md` 如有因本版本状态变化的行（如某 handoff
      随发布 DONE），顺手更新。
- [ ] 姊妹分支（26.1.2 / 1.21.11）若需要同版本节奏，往对应 SYNC_GUIDE 里记一笔。
