# Modrinth 发布文案

> 复制粘贴用。`[[ ]]` 里的内容**需你自己替换**，发布前搜 `[[` 全部处理掉。
> 所有规则依据均为 Modrinth 官方 [Content Rules](https://modrinth.com/legal/rules) 原文。

---

## ⚠️ 会导致驳回的硬性规则（务必先读）

| 规则原文 | 对我们的影响 |
|---|---|
| §5.2 **"Project titles are only the name of the project, without any other unnecessary filler data."** | **标题只能是项目名**，不能塞 `26.2`、`(Unofficial Port)` 这类附加信息 |
| §5.3 **"Project summaries contain a small summary... without any formatting and without repeating the project title."** | Summary **不能带 Markdown 格式**，**不能重复标题里的词** |
| §1.9 不得 **"Give the impression that they emanate from or are endorsed by... any other person or entity, if this is not the case."** | 必须明确「非官方、未获 TACZ 团队背书」，否则可能被判**冒充/误导** |
| §4 **"...it is a license-abiding 'fork'... We define 'forks' as modified copies of a project which have diverged substantially"** | 我们靠 **GPL-3.0 合规 fork** 这一条立足，描述里必须写明许可与来源 |
| §2.1 描述须回答：做什么 / 为何下载 / 下载前必须知道的关键信息 | 三点都要覆盖（下面文案已覆盖） |
| §5.6 **"All dependencies must be specified in the Dependencies section"** | 依赖必须填在 Dependencies 字段，**不能只写在描述里** |
| §5.1 metadata 须与别处**一致** | License / 环境 / 标签要和 GitHub、CurseForge 对得上 |

> **另注**：默认枪包资源是 `CC BY-NC-ND 4.0`（NC = 非商业），
> **[[ 必须到 Settings → Monetization 关闭货币化 ]]**。

---

## ① Project Title

```
[UNOFFICIAL]TaCZ Refabricated
```

> ✅ **无版本号** —— 这是 §5.2 真正要规避的 filler data。
>
> ✅ **`[UNOFFICIAL]` 前缀是有意保留的**，理由有三：
> 1. §5 前言原文写明这些条目 *"will not necessarily always be enforced"*
>    —— §5.2 属**软规则**（影响审核速度，不构成驳回理由）；
> 2. 它正面服务于 §1.9 这条**硬规则** —— 不得
>    *"give the impression that they... are endorsed by any other person or
>    entity, if this is not the case"*。标注 UNOFFICIAL 恰恰是在履行该条；
> 3. **实证先例**：Modrinth 线上项目
>    `[UNOFFICIAL] TaCZ 1.21.1 NeoForge Port`（49 万次下载）连版本号都带着，
>    至今正常在线。
>
> ❌ 不要加 `26.2` 或 `(Unofficial Port)` 这类后缀 —— 前者是版本号，
> 后者与前缀语义重复，都属真正意义上的 filler data。

---

## ② Summary（≤256 字符，纯文本无格式）

```
A community port of the Timeless and Classics Guns mod to the Fabric loader, with customizable firearms, attachments, and a gun-smithing workbench.
```

> 148 字符。无 Markdown、不重复标题里的 "TaCZ Refabricated" —— 符合 §5.3。

---

## ③ Description

```markdown
# Unofficial Fabric port

> **This is an unofficial community port. It is not an official TACZ release and
> is not affiliated with, reviewed by, or endorsed by the TACZ Dev Team.**

## What this project does

**Timeless and Classics Guns: Zero (TaCZ)** is a modern firearms mod: deeply
customizable guns with attachments, optics and ammo types, plus a gun-smithing
workbench for building and modifying weapons. It also supports third-party
"gun packs" that add entirely new weapon sets.

This project **ports that mod to the Fabric loader on a newer Minecraft version**.
It deliberately adds no new guns or gameplay — the aim is to let the existing mod,
and the existing ecosystem of gun packs, keep working.

## Maintenance status

**Updates are irregular.** The author only continuously updates the newest and
oldest Minecraft version lines (currently `26.4.1` and `1.21.11`) and any other
versions the author deems necessary to maintain; no further updates are promised
for the rest. Always check the Releases page to verify the current update status
of each version. The `26.1.2` and `26.2` branches are **archived** — existing
files keep working and the issue tracker stays open, but no further updates are
planned for them. If you want to take the port over, forking is explicitly
welcome: the code is GPL-3.0, and the bundled default gun pack's assets are
CC BY-NC-ND 4.0 (see `LICENSES.md` in the repository for what that means for
redistribution).

## Why you might want it

If you want TaCZ's gun system on Fabric and on a game version the original does
not target, this port provides it, including compatibility fixes so that
third-party gun packs — including older ones — still load.

## Credits and licensing

| | |
|---|---|
| Original mod | **Timeless and Classics Guns: Zero**, by the **TACZ Dev Team** |
| Upstream Fabric port | [`Sh1roCu/TACZ-Refabricated`](https://github.com/Sh1roCu/TACZ-Refabricated) |
| 26.2 baseline | **1.2.0**, with features and default resources backported from the upstream Fabric project |
| Bundled mesh renderer | **TacZ Mesh Loader [TML]** by **VellEagle** — ported into this build and extended here (GPL-3.0) |
| Source of this port | [[ 填你的 GitHub 仓库地址 ]] |

The original mod is licensed **GPL-3.0**, which permits this port; this project is
released under GPL-3.0 as well.

**Note:** the repository is not covered by one license. Ported third-party code
(TacZ Mesh Loader by VellEagle, LRTactical by LesRaisins) stays **GPL-3.0** under
each upstream project's license, the bundled Mayday Animation Engine runtime is
**MIT**, and the bundled default gun pack's *assets* are licensed
**CC BY-NC-ND 4.0** (NonCommercial, NoDerivatives) — separate from the code
license. Don't sell those assets, and don't modify-then-redistribute them. To make
your own pack, create a separate pack instead of editing the default. A full
notice lives in `LICENSES.md` in the source repository.

## What was changed from the original

The target game version removed or reworked a number of APIs, so this is more than
a recompile:

- **Scope rendering rewritten** — the stencil buffer that upstream used for
  through-the-optic rendering no longer exists. **Some visual effects therefore
  differ from the original.**
- **Networking** migrated to the current packet/codec system.
- **Resource and data-pack loading** updated for the new formats.
- **Gun pack compatibility fixes** so older third-party packs keep loading.
- **High-poly `mesh` guns render out of the box.** The community *TacZ Mesh Loader*
  addon (by VellEagle, GPL-3.0) is built in, so packs using that format no longer
  need it installed separately. Vertex work is baked on the GPU, both in first
  person and for guns held by other players or dropped on the ground.
- **In-game config saves again.** Settings changed in the config screen are written
  back to `config/tacz-client.toml`; a Forge Config API Port 26.x regression had
  made saves in-memory only, so every setting reset on restart.

## Configuring

Almost every option is available **in game**: open the mod list (Mod Menu), pick
**Timeless and Classics Guns**, then the gear icon, and pick the **Render**
category (the screen is one searchable list; the other categories are alongside). Saving there takes effect immediately and is written back to
`config/tacz-client.toml`, so hand-editing that file is normally unnecessary — it
is only needed for the handful of debug keys with no in-game entry, and it requires
a game restart.

One notable option is **Scope Picture-in-Picture (PIP)**, an experimental in-lens
world renderer for high-magnification scopes. It is **off by default** and is
turned on in that same Render page (plus "Allow PIP with Shader Packs" if you use
Iris). Only `ScopePipShadowScale` needs a restart or a dimension change; everything
else applies live. Turning the option back off returns the game to the default
rendering path.

## Before you download — important

**This is a test build, not a polished release. It is playable, but expect bugs.**
The exact build identity is in each file's name and version field — check the
release notes there for what that build contains.

Requirements: **Fabric**, **Fabric API**, **Forge Config API Port**, and
**Java 25+**. Exact game and dependency versions are listed per file.
There is no Forge or NeoForge build.

## Installing gun packs

Gun packs go in **`.minecraft/tacz/`** — *not* `tacz_backup`.

```
.minecraft/
├── tacz/                  ← put gun packs HERE (created on first launch)
│   ├── some_pack.zip      ← .zip works directly, no need to extract
│   └── another_pack/      ← extracted folders also work
└── tacz_backup/           ← input directory for the legacy pack converter only
```

A folder or zip is only recognised if **`gunpack.meta.json` exists at its root**:

```json
{ "namespace": "your_pack_namespace" }
```

Without it the pack is **silently skipped**.

**If a pack doesn't load, check in order:**

1. Is it in `tacz/` rather than `tacz_backup/`?
2. Does `gunpack.meta.json` exist?
3. Is the zip nesting right? That file must be at the zip **root**, not inside
   `zip/packname/`.
4. Check the log for `mod dependency mismatch` and verify the pack author’s requirements.

**On the reported version:** `1.2.0+fabric.26.2.R1` compares as `1.2.0`.
A pack declaring `>=1.1.8` passes this check; exact `1.1.8` or `[1.1.8,1.2.0)`
does not. Other requirements, scripts and assets still need to be compatible.

## Known limitation: packs requiring TacZ:Arcana

Some gun packs **cannot load on any TACZ build without TacZ:Arcana**. Symptom:
**purple/black missing textures and no models**, while gun entries, names and
recipes appear correctly.

To identify one, extract it and look for:

- `recursion/taczpack.dat` (often tens of MB — most of the pack), or
- `data/<namespace>/expansions/taczexpands.data`, and
- **no `.png` / `.ogg` / `geo_models/` / `textures/` anywhere**

Such packs ship models, textures, animations and sounds **encrypted** inside that
`.dat`, leaving only JSON indexes. Decryption is handled by the separate
Forge-only, closed-source mod **TacZ:Arcana**.

No TACZ build includes that decryption — not the original Forge mod, not the
upstream Fabric port, and not this one. **This is not a defect in this port and
cannot be fixed here.**

## FAQ: REI/JEI cheating on a dedicated server gives purple/black items with `item.tacz.*` names

**Symptom:** on a dedicated server, items cheated / picked up from REI or JEI
(and sometimes from `/give tacz:modern_kinetic_gun` without components) show
**missing textures and raw keys** such as `item.tacz.modern_kinetic_gun` or
`item.tacz.attachment`, while the same items render fine inside the REI/JEI
list, and single-player / LAN works.

**Cause:** TACZ items are not vanilla self-contained items: the gun, ammo,
attachment and workbench ids live in the `minecraft:custom_data` component
(`GunId` / `AmmoId` / `AttachmentId` / `BlockId`). When REI is **not installed
on the server**, REI's cheat-give falls back to a client-built `/give` command
that carries only the item's registry id and an *empty* component tag
(`ClientHelperImpl#tryCheatingEntry`, `tagMessage = /* TODO 24w09a ... */ ""`).
The server therefore receives a **bare item**; TACZ reads `tacz:empty` as the
content id and falls back to the vanilla `item.*` key with no model. The same
happens on the original mod — this is REI behaviour, not a port defect. (The
iron ammo box still shows a real name because its key ships inside the mod jar;
that is exactly the bare-item fallback at work.)

**Fix:**
- **Install the same REI version on the dedicated server** — REI then uses its
  network packet, which serialises the full item components.
- or take items from **TACZ's own creative tabs** or the built-in **Ammo /
  Attachment / Gun Smith Table** recipe categories (their entries are built
  with the required id components).
- For `/give`, always append the components, e.g.
  `/give @p tacz:modern_kinetic_gun[minecraft:custom_data={GunId:"tacz:ak47"}]`.

JEI's client-side fallback uses the vanilla creative-slot packet, which does
carry components; if you see the same symptom with JEI alone, please report it
with the exact viewer and server versions.

## Reporting issues

Report issues to this project's issue tracker, not to the original authors — they
have no obligation to support this port.

## Disclaimer

Provided **"as is", without warranty of any kind**. You assume all risk, including
world corruption, crashes, data loss and mod conflicts. Non-commercial project.
```

---

## ④ 版本上传（Create version）

| 字段 | 填什么 |
|---|---|
| **Version name** | `1.2.0` |
| **Version number** | `1.2.0+fabric.26.2.R1` |
| **Release channel** | **Release** |
| **Loaders** | `Fabric` |
| **Game versions** | `26.2` |

### Dependencies（§5.6 强制要求填在此处）

| 项目 | 类型 |
|---|---|
| **Fabric API** | `Required` |
| **Forge Config API Port** | `Required` |

---

## ⑤ Changelog

26.2 的 1.2.0 版请以[本线变更记录](../CHANGELOG_26_2_1_2_0.md)为准。以下 Beta / 旧 R 系列文案保留原文，不用于描述 1.2.0。

```markdown
Beta 3 Hotfix – public test build of this Fabric port.

Ported from the upstream Fabric project (`Sh1roCu/TACZ-Refabricated`),
based on TACZ `1.1.8-hotfix`.

### Highlights
- Fixed a long-standing viewmodel bug: while aiming-down-sights, firing or reloading
  made the whole gun body slide sideways by several degrees when facing the four
  diagonal headings (SE/NW drifted left, NE/SW right; vanilla renderer only — Iris
  shader packs were not affected). Root cause: the 26.2 vanilla hand pass premultiplies
  a per-facing camera base rotation that the ported ADS-constraint math did not
  neutralize; the anisotropic constraint coefficients were therefore rotated by that
  facing (R·diag·R leakage, ~sin(2·yaw)). The fix conjugates against the inverse base
  (Bᵀ·diag·Bᵀ), restoring exact 1.21.1 behavior in all 8 headings. Hip-fire and
  shader-pack rendering are unchanged.
- See-through scopes (offscreen-mask path): the gun body, non-scope attachments and
  both muzzle-flash layers (the main quad and the additive glow swirl) are now
  discarded inside the sight picture, so the world shows through the scope lens
  correctly (vanilla renderer). The glow layer replicates vanilla's 26.2
  energy_swirl setup (shared entity shader + APPLY_TEXTURE_MATRIX + additive
  blending) with the mask discard added on top, so its look is unchanged.
- Third-person gun animation: fixed a long-standing failure where switching guns
  once with Player Animation Library installed permanently killed all third-person
  gun animations for the session (a full world reload was required). Root cause is in
  PAL itself: its FADE_OUT modifier is never removed from the controller chain and
  zeroes out everything below it once finished; our stop path now uses a
  FADE_IN-to-null fade, which PAL removes correctly after completion. Gun switching,
  holstering and re-equipping now re-play animations as expected.
- Scope mask shape upgraded with an opt-out: the ocular mask is now the filled
  convex hull of the ocular projection (`ScopeMaskHullFill=true`), fixing sparse
  sliver-glass oculars (AUG built-in sight, Elcan slats) leaving scope-body
  fragments inside the lens. Set to false to instantly fall back to the legacy
  geometric projection.
### Notes
- Requires Java 25 and Forge Config API Port.
- Gun packs requiring TacZ:Arcana (encrypted assets) will show missing textures.

### Known issues
- Laser-sight recoloring works via vertex color on a vanilla emissive render type.
  Under an active Iris shader pack the pack decides whether that color is applied:
  minimal packs without colored-emissive support will keep the laser at its default
  color. This is a shader-pack limitation, not a GPU or driver issue.
- The ocular mask is now the filled convex hull of the ocular projection
  (ScopeMaskHullFill=true). On some scopes the hull can be slightly larger than
  the true aperture, nibbling the scope body's inner rim; if you see that, set
  ScopeMaskHullFill=false to fall back instantly and send us a screenshot with
  ScopeMaskDebug=true.
- PIP / second-world scope rendering is not enabled by default and remains paused.
- Under active Iris shader packs the in-lens masking stays in its safe fallback
  (scope tube interior visible inside the ocular).
- LRTactical is partially integrated; flash shield and some add-on systems are
  incomplete.

```

> **⚠️ 上面这块是已发布原文（留档勿动），但其中一条已经过时**：
> `PIP / second-world scope rendering is not enabled by default and remains paused.`
> —— PIP 早已实现，只是**默认关闭**、且现在是**游戏内配置界面里的开关**
> （Mod Menu → Timeless and Classics Guns → 齿轮 →「渲染」分类）。
> 下次发布**不要**把这句抄进新 changelog，用下面 ⑤-ter 的措辞。

---

## ⑤-bis 次回发布用 Changelog 草稿（案例⑧ 正式修复 · 2026-08-12）

> **2026-08-31 注**：版本号已前进到 R3（GitHub/CurseForge 线上已到 R2-hotfix2）。
> 实际发布时以 `docs/CHANGELOG_26_2_R2.md` 的 R3 段为准重写本块；
> 下方 R1 草稿保留为当时的行文范式参考。

> R1 发布时用本块替换线上 changelog；§⑤ 里的 Beta 3 Hotfix 块是已发布原文，留档勿动。

```markdown
R1 – first release build of this Fabric port.

### Fixes
- First-person ADS viewmodel: the diagonal-heading recoil fix shipped in
  Beta-3-Hotfix (2026-08-10) turned out to be defective. Its B^T*diag*B^T
  sandwich conjugated only the raw coefficient D = (ICAx-1, ICAy-1, 1-ICAz)
  and left the write-back sign flip Q = diag(-1,-1,+1) outside the frame
  transform; since Q does not commute with rotations, aiming down sights while
  reloading or firing made the whole arm+gun assembly rotate with the player's
  heading (north drifted left, west right, the gun ran backward when looking
  up/down, recoil over-pressed downward — everything normal only under Iris
  shader packs). The constraint translation now conjugates the true authored
  coefficient C = Q*D inside the live pose frame (v = (Q*W*Q)*D*Wᵀ*v0, W = the
  write-time pose rotation), matching 1.21.1 behavior in all eight headings:
  no heading-locked rotation, no diagonal-direction lateral leak, natural
  muzzle feel. Verified in-body on both 26.1.2 and 26.2. Instant fallback:
  ConstraintCompensateMode=0 restores the pre-fix plain form.
- See-through scopes: the physical ocular_ring (the black eyepiece rim present on all
  14 mid/high-magnification scopes of the default pack) is now drawn unclipped while
  aiming, mirroring upstream 1.21.1 stencil-ALWAYS handling — previously it rode the
  mask-clipped body batch, so the oculus mask nibbled its inner rim. Adapted for the
  26.2 mask architecture from the sibling 26.1.2 port's verified fix. Instant
  fallback: ScopeOcularRingFix=false.
- Low-power / red-dot sights (including the low-power side of combo scopes) no longer
  mask-clip the sight body, restoring upstream 1.21.1 renderSight semantics (the sight
  body is drawn unconditionally there). Our clip had been nibbling the sight's own
  inner frame since the scope-mask architecture landed. Instant fallback:
  ScopeSightClipFix=false.
- Player Animation Library, prone-dive exit: this build carries the sibling 26.1.2
  port's controller reset at the prone-to-standing edge (ported 1:1; it passed
  in-body verification on 26.1.2). On 26.2 the following remains a KNOWN ISSUE:
  in third person with PAL installed, after a prone cycle the arms can show a
  stale pose until the camera view is toggled; a prone cycle is required to
  trigger it, standing gun-switches alone do not. Cause not established —
  recorded as phenomenon only.
```

---

## ⑤-ter 次回发布用 Changelog 草稿（R3 · 2026-09-02）

> 依据 `docs/CHANGELOG_26_2_R2.md` 的 R3 段撰写，替换 ⑤-bis 的 R1 草稿。
> 标 *(Pending in-game verification)* 的两项**尚未实机验证**，发布前若已验证请
> 按 `AGENTS.md` §2 的措辞纪律改写或删掉；不要把它们写成已验证。

```markdown
R3 – test build of this Fabric port.

### Highlights
- **High-poly `mesh` guns now render in the world, not just in hand.** Guns from
  packs using the TacZ Mesh Loader format are baked on the GPU when held by other
  players, dropped, or displayed on item frames and pedestals, with a quantized
  lighting cache and a per-frame bake budget, so multiplayer scenes stop paying a
  per-vertex CPU transform cost. The baked detail gates are now scaled by the
  current aiming magnification, so a zoomed sight no longer drops a nearby mesh gun
  to a bare cube. *(Pending in-game verification; turning `MeshGpuWorld` off in the
  config screen returns to the previous behaviour.)*
- **In-game config saves again.** Settings changed in the config screen are written
  back to `config/tacz-client.toml`; a Forge Config API Port 26.x regression had
  left saves in memory only, so every setting reset on restart. Values already
  written into an older TOML file need to be changed and saved once to refresh.
- **Cross-pack crafting recipes load again.** Recipes converted to the newer
  `tacz:nbt` ingredient form (as produced by the community pack upgrader) were
  dropped outright, which showed up as "the addon pack's recipes neither appear nor
  craft". A dedicated ingredient type plus JSON normalisation fixes them, including
  the legacy `{item, nbt}` form whose NBT was silently discarded.
- **In-lens clipping now covers the arm, scope-mounted text and the crosshair**
  under shader packs, so mounted readouts (e.g. the MK5HD ammo counter) stay inside
  the ocular instead of drawing over the scope body.
- **Scope text content fixed:** packs that inline the display string into
  `text_key` (e.g. `%ammo_count%`) no longer show a `Format error:` prefix.
- **Inspect animations are interruptible again while aiming** (firing or reloading
  cancels them as expected).

### Notes
- Requires Java 25 and Forge Config API Port.
- Nearly every option lives in the in-game config screen (Mod Menu → Timeless and
  Classics Guns → gear icon). Only the debug keys and a few idle-release settings
  are TOML-only; `ScopePipShadowScale` additionally needs a restart or a dimension
  change, everything else applies on save.
- Gun packs requiring TacZ:Arcana (encrypted assets) will show missing textures.

### Known issues
- The optional **Scope PIP** in-lens renderer is **experimental and off by
  default**. It is switched on in the in-game config screen — not by editing files —
  and switching it off returns the game to the default rendering path.
- With `ScopePipRerender` on plus an active shader pack, expect roughly half the
  frame rate: the in-lens pass renders the world a second time.
- Mesh guns whose textures live in a `uv/` subfolder show a missing-texture sprite
  in the world (first person is unaffected). Known, not yet fixed; turning
  `MeshGpuWorld` off avoids it.
- Under active Iris shader packs the in-lens masking stays in its safe fallback
  (scope tube interior visible inside the ocular).
- LRTactical is partially integrated; flash shield and some add-on systems are
  incomplete.
```

---

## ⑥ 其他设置

- **Categories**：`Adventure`、`Equipment`
- **Environments**：`Client: Required`、`Server: Required`
- **License**：`GPL-3.0-only`
- **Links**：Source / Issues 填 `[[ 你的 GitHub 仓库 ]]`（§5.4 要求链接指向公开且相关的资源）
- **Gallery**：§5.5 要求每张图**都要有标题**
- **Monetization**：**必须关闭**
