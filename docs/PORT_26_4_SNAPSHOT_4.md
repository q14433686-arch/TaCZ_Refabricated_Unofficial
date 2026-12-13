> **Historical only.** For Minecraft 26.4 release, use the [current installation instructions](../README.md#5-安装). Do not apply the snapshot FCAP override.

# Experimental Minecraft 26.4 Snapshot 4 update

Target: Minecraft `26.4-snapshot-4`, Fabric Loader `0.19.5`, Java 25,
Fabric API `0.162.3+26.4`, Loom `1.18-SNAPSHOT`, Gradle `9.7.0`.
Historical Snapshot 4 source: `1.2.0+fabric.26.4.R1` (unpublished). Applied the 26.3 main-source,
resource and unit-test delta from `047fe17` to `31ebae5` on top of PR #108.
Keep the snapshot client registries, borrowed texture handles and sound selection API.
The built-in pack and converter use Loader's normalized `26.4-alpha.4`, not `26.3`.
The 26.3 GameTest environment and runtime overrides were not imported.
[Java 25 CI at `64373a2`](https://github.com/q14433686-arch/TaCZ_Refabricated_Unofficial/actions/runs/49019444321)
passed `./gradlew build` including unit tests, mixin class inventory and language key parity.
`python3 scripts/verify_120_resources.py` verified 4,176 bundled files and 229 indexes;
246 known upstream reference gaps match the checked-in baseline. No client, dedicated
server or shader runtime validation has been performed for this build.
Upstream target is the existing `26.4` branch. Original Snapshot 3 port notes and
historical verification remain in [PORT_26_4_SNAPSHOT_3.md](PORT_26_4_SNAPSHOT_3.md).

## Dependency setup

Fabric Loader normalizes this snapshot to `26.4-alpha.4` in dependency predicates.
As checked on 2026-10-14, Modrinth still lists FCAP 26.3.1/26.3.0 for Minecraft 26.3,
with no 26.4 release. The port keeps FCAP **26.3.0** as the previously tested baseline.
Install Fabric API **0.162.3+26.4** and FCAP **26.3.0** alongside the distributable jar.
Merge [the override example](examples/26.4-snapshot-4/fabric_loader_dependencies.json)
into the instance's `config/fabric_loader_dependencies.json`, preserving other overrides.
This is an experimental version-check workaround, not a port of FCAP.
Development runs use the same override in `run/config/`.

## Snapshot 4 API changes

- Register entity, block-entity and menu factories in BuiltInClientRegistries; the
  old Fabric renderer registry helpers were removed in Fabric rendering API 28.
- Remove the second registration of the three TACZ block-entity renderers from
  TaCZFabricClient; ModEntitiesRender retains their registration. The new registry
  rejects duplicate keys instead of replacing the previously registered factory.
- Adapt gun-pack sound redirection to SoundInstance.resolveAndSelectSound, retaining
  the selected sound's settings and replacing its resource path after successful selection.

## Historical verification (1.1.8 only)

Local checks on 2026-10-14, Java 25 / macOS / Apple M5 / Vulkan:

- Full Gradle build, access-widener validation, strict README version consistency,
  mixin class integrity and packaged nested-library checks passed.
- Client passed mod initialization after removing duplicate renderer registration;
  sound engine and texture atlases loaded with FCAP 26.3.0 and the override.
- The contributor confirmed successful world entry and stable operation in their
  Snapshot 4 client on 2026-10-14.

Snapshot 3 results are historical and must not be treated as verification of
Snapshot 4. Detailed gameplay coverage, custom pipeline compilation, dedicated servers,
OpenGL and optional integrations require further coverage.

```sh
./gradlew build
bash scripts/check_release_consistency.sh --strict
./gradlew runClient
```

Use at least 2 GiB of client heap. Distributable jars are in `build/libs/`;
`-sources.jar` files are for source inspection. No local client-specific keybinding
changes are included in this upstream update.
