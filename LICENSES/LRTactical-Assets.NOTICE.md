# LRTactical 美术资源：使用依据与范围

本文件记录本仓库为什么可以附带 LesRaisins Tactical Equipements（LRTactical）的美术资源、
附带了哪些、有什么条件，以及作者提出异议时如何移除。

## 1. 原作与许可

- 原作：[LesRaisins-Studios/LesRaisins-Tactical-Equipements](https://github.com/LesRaisins-Studios/LesRaisins-Tactical-Equipements)
- 原作声明：**Code: GNU GPL 3.0; Art Assets: All Rights Reserved**
- 原作内置包 `gunpack_info.json`：`"license": "All Right Reserved"`，`"authors": ["LesRaisins Studio"]`
- 本仓库此前只移植了 GPL-3.0 的代码部分，没有附带美术资源。

## 2. 使用依据（原文照录）

2026-12-16，本项目维护者在原作仓库提出请求：
[LesRaisins-Tactical-Equipements#28](https://github.com/LesRaisins-Studios/LesRaisins-Tactical-Equipements/issues/28)。
请求中的承诺：资源不修改（仅做运行所需的格式适配并逐文件记录）、写明作者与原链接、保留
All Rights Reserved、不当作 GPL 重新授权、写明非官方移植、作者撤回或改条件时在下一个版本照办。

2026-12-17 01:51 UTC，LRTactical 程序作者 **xjqsh** 回复，随后关闭该 issue：

> 如果只是移植版（虽然你把它和tacz本体揉一块了，但是我姑且还是认为它是某种移植版），只要不拿去卖，你要用的话就用吧，不是特别所谓
>
> 但是，得说明一下，这不是正式授权（我也没法给你开这种东西），因为lrt的美术资产由多位作者完成，我无法代替所有人做决定，一个个去问也不现实，所以如果哪天有作者有异议，我们还是会尊重他的想法

## 3. 由此得出的条件

| 条件 | 本项目的做法 |
|---|---|
| 仅限移植版使用 | 只随本移植的发行文件分发，不拆出来单独作为资源包发布 |
| **不拿去卖** | 模组免费下载，不设付费门槛，不单独出售 LRTactical 内容。若任一 LRTactical 作者认为发布平台按下载量给作者的激励也属于“卖”，则关闭该平台的分成，或在该平台的发行文件中移除这些资源 |
| **不是正式授权** | 对外一律表述为“经作者非正式许可附带”，不写成“已获授权” |
| **按作者可撤回** | 任一作者提出异议时，在下一个版本移除其相关文件；全部撤回时整体移除（见 §5） |
| All Rights Reserved | 保留原声明；这些文件**不**因进入 GPL 模组的 jar 而改为 GPL |

LRTactical 美术作者 LeComte（[@LeComte909](https://github.com/LeComte909)）在 #28 中被提及，截至本文件写入时没有单独表态。

## 4. 附带了什么

- 固定来源：上游 `1.21.1` 分支提交
  [`cd7a39c`](https://github.com/LesRaisins-Studios/LesRaisins-Tactical-Equipements/tree/cd7a39ccd681f15c5953f1b76d108458fc983e7c)（0.4.4）。
- 逐文件清单：仓库根目录 [`LRTACTICAL_ASSETS.tsv`](../LRTACTICAL_ASSETS.tsv)，列出上游路径、源 blob、发行文件里的
  SHA-256、做过的适配，以及该文件在上游的提交者。
  **提交者不等于美术作者**：上游没有逐文件的作者名单，某位作者提出异议时，需要请对方说明涉及哪些文件。
- 存放位置：独立资源根 `src/lrtactical_assets/resources/`，由 `build.gradle` 中的一行 `srcDir` 打进 jar。
  只有 5 个文件替换了 `src/main/resources` 里的占位文件（清单中状态为 `override-main`），
  另有 `sounds.json` 与两个语言文件只追加了缺少的键（`merge-main`）。
- 适配：模型、贴图、动画、音效**一律原样**。唯一的内容改动是 7 个配方里的物品标签
  `c:leather` → `c:leathers`（1.21.1 NeoForge 的标签名在 26.3 Fabric 上不存在）。
- 暂缓（`defer`，未写入）：目前没有。第三人称近战动画（`player_animator/`）与低抛提示箭头
  （`textures/gui/arrow.png`）的代码已移植，两者都已随包附带。
- 放在 `src/main/resources` 而不是隔离目录的上游文件：背刺附魔 `data/lrtactical/enchantment/backstab.json`
  与 `data/minecraft/tags/` 下的 6 个附魔标签。它们是程序数据、不是美术；放进隔离目录的话，
  移除美术时会留下引用不存在附魔的标签，导致标签加载报错。清单中状态为 `skip`（与上游逐字节相同）。

重新生成与校验：

```bash
git clone https://github.com/LesRaisins-Studios/LesRaisins-Tactical-Equipements /tmp/lr
python3 scripts/port_lrtactical_assets.py --upstream /tmp/lr          # 校验
python3 scripts/port_lrtactical_assets.py --upstream /tmp/lr --write  # 重新导入
python3 scripts/port_lrtactical_assets.py                             # 离线校验：清单 <-> 磁盘
```

## 5. 移除流程

```bash
python3 scripts/port_lrtactical_assets.py --remove
```

它会删除 `src/lrtactical_assets/resources/`，从导入前的提交 `31ebae52` 恢复 5 个占位文件，
并从 `sounds.json` 中删掉导入的音效键（语言键无害，保留）。然后手动：

1. 删除 `build.gradle` 里的 `srcDir 'src/lrtactical_assets/resources'`；
2. 更新 `LICENSES.md`、README 与本文件，注明移除日期和原因；
3. 在下一个发行版的更新日志里写明。

只撤回部分作者的作品时，从清单中删掉对应条目、在脚本 `DEFER` 中加入相应路径后重新 `--write`。
