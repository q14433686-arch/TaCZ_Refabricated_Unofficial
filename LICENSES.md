# Licensing and source notice

This is an unofficial Fabric port. Code is GPL-3.0 unless a component's own notice says otherwise; see the root `LICENSE`. Existing upstream attribution is retained.

## Reused porting work

This receiver integrates the already Java-21/remap-adapted 1.21.11 work at
[`bb12ad2b3b81ec893bba932fd8d902b55f3e1dae`](https://github.com/q14433686-arch/TaCZ_Refabricated_Unofficial/tree/bb12ad2b3b81ec893bba932fd8d902b55f3e1dae),
which shares baseline `aac343a`. The original functionality comes from Sh1roCu/TACZ-Refabricated and the repository's 26.3/26.1.2 porting lines. Integration, lifecycle corrections and additional acceptance tests in this branch are derivative work under the same license. Prior CI receipts are not receipts for this integration.

## Default gun-pack assets

Default textures, models, sounds, animations and related gun-pack resources retain **TACZ Dev Team** attribution and the pack's **CC BY-NC-ND 4.0** declaration. The code license does not relicense these assets. In particular, it does not grant permission to redistribute modified assets contrary to the NoDerivatives restriction.

See [`docs/DEFAULT_PACK_120_LICENSE.md`](docs/DEFAULT_PACK_120_LICENSE.md), [`DEFAULT_PACK_120.tsv`](DEFAULT_PACK_120.tsv), [`RESOURCE_IMPORT_120.tsv`](RESOURCE_IMPORT_120.tsv) and the embedded `gunpack_info.json` for provenance, adaptations and original notices. The immutable historical resource bundle is not replaced or unpacked wholesale into Git.

## Libraries and other code

- Mayday Animation Engine **1.1.1**, `com.maydaymemory:mae`, is bundled under MIT, not under the assets' license.
- Existing LRTactical and TacZ Mesh Loader port code retain their original authorship and GPL notices.
- Other nested dependencies retain the licenses/notices distributed in their own JARs.

This repository does not claim ownership of upstream assets.

Some assets may be licensed under terms such as CC BY-NC-ND 4.0 or other licenses specified by their original projects or authors.

If you are redistributing, modifying, or reusing assets from this repository, please check the original license and attribution requirements for those assets.

The bundled default pack credits **TACZ Dev Team** and specifies **CC BY-NC-ND 4.0**
(see its `assets/tacz/gunpack_info.json`). The incremental 1.2.0 resources are tracked
in [`RESOURCE_IMPORT_120.tsv`](RESOURCE_IMPORT_120.tsv), pinned to
[Sh1roCu/TACZ-Refabricated `356bdf9`](https://github.com/Sh1roCu/TACZ-Refabricated/tree/356bdf9d48f2225bac6ceb56adc5576a418517a8).
The full effective built-in pack is tracked in [`DEFAULT_PACK_120.tsv`](DEFAULT_PACK_120.tsv):
source blob for every file, shipped SHA-256, source/overlay path and adaptation. Models,
textures, animations and audio are not redrawn, transcoded or relicensed. The adaptation
column identifies 26.3 metadata, recipes, advancements, loot and script changes. See
[`scripts/port_default_pack_120.py`](scripts/port_default_pack_120.py) to reproduce it.
These resources are not relicensed as GPL; this port is not a new distribution permission.

### LRTactical art assets

LesRaisins Tactical Equipements declares **Art Assets: All Rights Reserved**. This port bundles
its models, textures, animations, sounds and content data under an **informal, non-commercial
permission** from the LRTactical programmer (xjqsh) in
[LesRaisins-Tactical-Equipements#28](https://github.com/LesRaisins-Studios/LesRaisins-Tactical-Equipements/issues/28).
It is explicitly *not* a formal license, and any of the several LRTactical artists may object, in
which case the affected files are removed in the next release. The assets stay All Rights Reserved
by their authors (LesRaisins Studio); they are **not** relicensed as GPL by being in this jar, and
must not be extracted or redistributed separately from this port.

They live in their own resource root `src/lrtactical_assets/resources/`, pinned to upstream
[`cd7a39c`](https://github.com/LesRaisins-Studios/LesRaisins-Tactical-Equipements/tree/cd7a39ccd681f15c5953f1b76d108458fc983e7c)
and tracked file by file in [`LRTACTICAL_ASSETS.tsv`](LRTACTICAL_ASSETS.tsv). The quoted permission,
conditions and removal procedure are in
[`LICENSES/LRTactical-Assets.NOTICE.md`](LICENSES/LRTactical-Assets.NOTICE.md).

## Third-party Content Packs

Gun packs, resource packs, data packs, and addon content may have their own licenses.

Compatibility with such content does not imply that this repository owns or relicenses that content.

## Disclaimer

This project is not affiliated with, endorsed by, or officially maintained by the original TaCZ development team or the LRTactical authors.

If any license notice or attribution is missing or incorrect, please open an issue with details so it can be corrected.

## SimpleBedrockModel particle/Molang source port

The relocated particle data/runtime and Molang compiler derive from SimpleBedrockModel
71ad526 (LGPL-3.0). See [source notice](LICENSES/SimpleBedrockModel.NOTICE.md) and
[license text](LICENSES/SimpleBedrockModel-LGPL-3.0.txt). Default gun-pack artwork is not part of this port.
