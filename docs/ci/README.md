# 26.4：如何复测、找日志和截图

[调用点](../CALLS_26_4.md) · [查源与反编译](../DEBUG_26_4.md) · [已验证基线](../CHANGELOG_26_4_R1.md)

以 [`.github/workflows/`](../../.github/workflows) 为准。`docs/ci/` 内旧 YAML、`pending/` 与部署矩阵仅供历史查阅，不要用它们覆盖正式流程。

| 工作流 | 能证明什么 | 易误读处 |
|---|---|---|
| [build](../../.github/workflows/build.yml) | Mixin 配置与索引、语言键、版本、完整构建、查类示例、服务端和两种客户端后端 | 忽略纯 `docs/**`、根 Markdown、`build-reports/**` 变更；有手动入口。编译成功不代表完成客户端验证 |
| [compile-check](../../.github/workflows/compile-check.yml) | Java 25 `compileJava` | 只有 `arena/**` push 回写 `build-reports/compile-java.log`，看首行 `commit:`，不是回写提交的 SHA |
| [consistency](../../.github/workflows/consistency.yml) | 部分路径变化时运行版本一致性脚本 | 默认不是 `--strict --links`；以各工作流 `on` 为准，后两份 push 名单未单列 `26.4` |

## 本地最短路径

仓库根目录，JDK 25、Python 3。测试入口 [PackServerSmoke](../../src/gametest/java/com/tacz/guns/test/PackServerSmoke.java) 与 [PackClientSmoke](../../src/gametest/java/com/tacz/guns/test/PackClientSmoke.java) 由[测试模组](../../src/gametest/resources/fabric.mod.json)注册，不打进正式包。

```bash
python3 docs/tools/mixin_index.py --check  # 过期时去掉 --check 重新生成并看 diff
python3 scripts/verify_120_resources.py
bash scripts/check_release_consistency.sh --strict
./gradlew build --stacktrace            # 含服务端 GameTest；只重跑时用 runGameTest --rerun-tasks
./gradlew -PtaczClientSmoke -PtaczSmokeBackend=vulkan runClientGameTest
# 另一次可将 vulkan 换成 opengl。先备份本次日志和截图；偏好可能被回退逻辑覆盖。
```

Ubuntu 24.04 临时测试机复现 CI（安装脚本使用 sudo 和 apt，不是玩家安装步骤）：

```bash
bash scripts/install_client_smoke_deps.sh
xvfb-run -a bash scripts/run_client_smoke.sh Vulkan
xvfb-run -a -s '-screen 0 1280x1024x24 +extension GLX +render -noreset' bash scripts/run_client_smoke.sh OpenGL
```

[脚本](../../scripts/run_client_smoke.sh)用 Mesa 软件渲染。Vulkan 需要 Lavapipe ICD；OpenGL 刻意隐藏 Vulkan ICD，强制 SDL 使用 EGL。若失败发生在创建窗口前，先查 `libEGL.so.1`、`libGL.so.1`、Xvfb 与 Mesa，不要把驱动初始化错误当成材质故障。

## 哪份证据对应哪种故障

- `build/run/gameTest/logs/latest.log`：`PORT_CATALOG: server loaded 229 indexes`、202 typed recipes，见 [DefaultCatalogSmoke](../../src/gametest/java/com/tacz/guns/test/DefaultCatalogSmoke.java)。世界创建失败先看命令注册和资源解析。
- `build/run/clientGameTest/logs/latest.log`：先核对 `Using graphics backend Vulkan` 或 `OpenGL`，再查 `PORT_CATALOG: client loaded`、`PORT_SMOKE_CLIENT: refit input contexts passed`。前者对应 [DefaultClientCatalogSmoke](../../src/gametest/java/com/tacz/guns/test/DefaultClientCatalogSmoke.java)，后者对应界面与改绑。
- [ScopeDepthSmoke](../../src/gametest/java/com/tacz/guns/test/ScopeDepthSmoke.java)：查 `PORT_DEPTH:`，以及 `Pipeline prewarm:` 是否有 `FAILED (`。`idle lens occlusion passed` 是指定场景的颜色检查，不是每个模型面都正确的证明。
- [ScopeUserRegressionSmoke](../../src/gametest/java/com/tacz/guns/test/ScopeUserRegressionSmoke.java) 查 `PORT_AMG10:`；[ScopeLensSmoke](../../src/gametest/java/com/tacz/guns/test/ScopeLensSmoke.java) 查 `PORT_LENS_SCALE:`、`PORT_THERMAL_`、`PORT_LENS:`。
- `build/run/clientGameTest/screenshots/`：对比 `*held_default_gun.png`、`*refit.png`、`*scope_idle.png`、`*scope_ads.png`。查 `released old mask` 和 `world closed and reopened with fresh mask`，区分资源重载与重进世界。
- 下一次 Loom 测试可能清空客户端目录。脚本通过后分别复制到 `build/smoke/Vulkan/` 与 `build/smoke/OpenGL/`。失败时查原始目录、`build/run/*/crash-reports/` 和 Actions 失败步骤，注意排除上一次残留。

## GitHub Actions

```bash
gh run list --workflow build.yml --branch "$(git branch --show-current)" --limit 5
RUN=49060760882  # 历史基线，换成待查 run ID
gh run view "$RUN" --json headSha,conclusion,jobs
gh run download "$RUN" --pattern 'smoke-*' --dir "build/evidence/$RUN"
```

`smoke-<SHA>` 即使失败也会尝试上传已有材料；`TACZ-Refabricated-<SHA>` 是成功构建的非 sources JAR。两种工件保留 14 天。下载不了时先看运行页、失败步骤和注释；过期后按同一源码重跑。报告问题时附 SHA、后端、配置差异、首个异常和对照截图，日志先去除令牌与个人信息。
