#!/usr/bin/env python3
"""Import the LRTactical (LesRaisins Tactical Equipements) art/content set into an isolated resource root.

Permission basis
----------------
Informal, non-commercial, revocable per author. See LICENSES/LRTactical-Assets.NOTICE.md.
The art is All Rights Reserved; it is NOT relicensed as GPL by being bundled here.

Layout
------
* Every upstream file that this port does not already have lives under ISO_ROOT
  (src/lrtactical_assets/resources), wired into the jar by a single `srcDir` line in build.gradle.
  Removing the art = `--remove` + deleting that line.
* A few files must replace a placeholder in src/main/resources (same jar path, Gradle forbids
  duplicates). They are listed in OVERRIDE_MAIN and restored from PRE_IMPORT by `--remove`.
* sounds.json and lang files are merged (only missing keys are added; our own keys win).
* Files that need code this port does not have yet are recorded as `defer` and not written.

Modes
-----
    python3 scripts/port_lrtactical_assets.py                       # offline check: ledger <-> disk
    python3 scripts/port_lrtactical_assets.py --upstream DIR        # full check against the pinned commit
    python3 scripts/port_lrtactical_assets.py --upstream DIR --write
    python3 scripts/port_lrtactical_assets.py --remove              # take the LRTactical art out again

DIR is a clone of https://github.com/LesRaisins-Studios/LesRaisins-Tactical-Equipements that
contains PIN. Blobs are read with `git show PIN:path`, the working tree of DIR is never used.
"""
from __future__ import annotations

import argparse
import hashlib
import json
import shutil
import subprocess
import sys
from collections import OrderedDict
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
MAIN_ROOT = ROOT / 'src/main/resources'
ISO_REL = Path('src/lrtactical_assets/resources')
ISO_ROOT = ROOT / ISO_REL
LEDGER = ROOT / 'LRTACTICAL_ASSETS.tsv'

UPSTREAM_URL = 'https://github.com/LesRaisins-Studios/LesRaisins-Tactical-Equipements'
PIN = 'cd7a39ccd681f15c5953f1b76d108458fc983e7c'  # branch 1.21.1, "版本号 -> 0.4.4", 2026-11-11
SRC_PREFIX = 'src/main/resources/'
# Last commit of this repo before any LRTactical art was imported; placeholders are restored from it.
PRE_IMPORT = '31ebae52ee49eabb89d0934503f70aa5e6caabba'

# Loader / build metadata of the NeoForge mod. Not assets.
SKIP = {
    'META-INF/accesstransformer.cfg': 'NeoForge access transformer (code, not an asset)',
    'META-INF/neoforge.mods.toml': 'NeoForge mod metadata',
    'pack.mcmeta': 'NeoForge mod resource pack metadata; the jar has its own',
    'lrtactical.mixins.json': 'mixin config (code); this port keeps its own',
}

# Upstream files whose jar path this port already ships in an adapted form. Ours stay.
MAIN_ADAPTED = {
    'assets/lrtactical/models/item/consumable.json': '26.3 item model, kept',
    'assets/lrtactical/models/item/melee.json': '26.3 item model, kept',
    'assets/lrtactical/models/item/throwable.json': '26.3 item model, kept',
    'data/lrtactical/data/blocks/smith_table.json': '26.3 workbench data, kept',
    'data/lrtactical/index/blocks/smith_table.json': '26.3 workbench index, kept',
    'data/lrtactical/recipe/smith_table.json': '26.3 recipe, kept',
    'data/lrtactical/recipe_filters/default.json': '26.3 recipe filter, kept',
}

# Upstream art replacing a placeholder in src/main/resources. `--remove` restores PRE_IMPORT.
OVERRIDE_MAIN = {
    'assets/lrtactical/models/item/detonator.json': 'replaces the redstone placeholder model',
    'assets/lrtactical/display/blocks/smith_table.json': 'replaces the TaCZ-table placeholder display',
    'assets/lrtactical/particles/smoke_cloud.json': 'replaces the vanilla generic_* sprite placeholder',
    'assets/lrtactical/textures/mob_effect/blinded.png': 'replaces the generated placeholder icon',
    'assets/lrtactical/textures/mob_effect/deafened.png': 'replaces the generated placeholder icon',
}

MERGE_JSON = {
    'assets/lrtactical/sounds.json',
    'assets/lrtactical/lang/en_us.json',
    'assets/lrtactical/lang/zh_cn.json',
}

# (substring, reason). First match wins. Each entry names the code that is still missing.
DEFER = [
    ('flash_shield', 'needs FlashShieldItem + renderer/animation/block handling'),
    ('/shield/', 'needs FlashShieldItem + renderer/animation/block handling'),
    ('molotov', "needs effect lrtactical:flammable (BurnedEffect)"),
    ('textures/mob_effect/flammable.png', "needs effect lrtactical:flammable (BurnedEffect)"),
    ('backstab', 'needs the backstab enchantment hook'),
    ('data/minecraft/tags/', 'enchantable tags; only meaningful with backstab'),
    ('player_animator/', 'needs third-person melee animation via PAL'),
    ('textures/gui/arrow.png', 'needs InteractKeyTextOverlay'),
]

# 1.21.1 NeoForge tag ids that do not exist on 26.3 Fabric.
TAG_RENAMES = {'c:leather': 'c:leathers'}
# Files loaded by vanilla's strict JSON reader (recipes). Everything else is read leniently.
STRICT_PREFIXES = ('data/lrtactical/recipe/',)

COLUMNS = ['path', 'status', 'source', 'source_blob', 'sha256', 'adaptation', 'upstream_committers', 'note']


def sha(data: bytes) -> str:
    return hashlib.sha256(data).hexdigest()


def git(repo, *args) -> bytes:
    return subprocess.check_output(['git', '-C', str(repo), *args])


def encode(obj) -> bytes:
    return (json.dumps(obj, indent=2, ensure_ascii=False) + '\n').encode()


def upstream_tree(repo):
    out = git(repo, 'ls-tree', '-rz', PIN, '--', SRC_PREFIX)
    files = {}
    for row in out.rstrip(b'\0').split(b'\0'):
        attr, name = row.decode().split('\t', 1)
        files[name[len(SRC_PREFIX):]] = attr.split()[2]
    return files


def upstream_committers(repo):
    """Commit author names per file. A provenance hint, NOT a statement of who drew the art."""
    out = git(repo, 'log', '--no-renames', '--format=@%an', '--name-only', PIN, '--', SRC_PREFIX).decode()
    names, current = {}, None
    for line in out.splitlines():
        if line.startswith('@'):
            current = line[1:]
        elif line.startswith(SRC_PREFIX):
            names.setdefault(line[len(SRC_PREFIX):], set()).add(current)
    return {k: ','.join(sorted(v)) for k, v in names.items()}


def defer_reason(path):
    for needle, reason in DEFER:
        if needle in path:
            return reason
    return None


def rename_tags(node):
    changed = []
    if isinstance(node, dict):
        for k, v in node.items():
            if k == 'tag' and isinstance(v, str) and v in TAG_RENAMES:
                changed.append(f'{v}->{TAG_RENAMES[v]}')
                node[k] = TAG_RENAMES[v]
            else:
                changed += rename_tags(v)
    elif isinstance(node, list):
        for v in node:
            changed += rename_tags(v)
    return changed


def adapt(path, data):
    """Return (bytes, adaptation). Art (models, textures, animations, audio) is never touched."""
    if path.startswith(STRICT_PREFIXES) and path.endswith('.json'):
        obj = json.loads(data)  # strict: vanilla's recipe reader rejects comments
        changed = rename_tags(obj)
        if changed:
            return encode(obj), 'tag ' + ' '.join(sorted(set(changed)))
    return data, 'verbatim'


def previously_merged(path):
    if not LEDGER.exists():
        return set()
    for r in read_ledger():
        if r['path'] == path and r['status'] == 'merge-main':
            return {k for k in r['note'].removeprefix('keys=').split(',') if k}
    return set()


def merge_json(path, ours: bytes, theirs: bytes):
    """Add upstream keys we lack. Keys imported by an earlier run are stripped first (if still equal
    to upstream), so re-running is idempotent and the ledger always lists every imported key."""
    mine = json.loads(ours, object_pairs_hook=OrderedDict)
    up = json.loads(theirs, object_pairs_hook=OrderedDict)
    for k in previously_merged(path):
        if k in mine and mine[k] == up.get(k):
            del mine[k]
    added = [k for k in up if k not in mine]
    for k in added:
        mine[k] = up[k]
    return encode(mine), added


def plan(repo):
    """Compute every target file and ledger row from the pinned upstream commit."""
    files = upstream_tree(repo)
    who = upstream_committers(repo)
    iso, main, rows = {}, {}, []
    for path in sorted(files):
        blob = files[path]
        row = dict.fromkeys(COLUMNS, '')
        row.update(path=path, source=SRC_PREFIX + path, source_blob=blob, upstream_committers=who.get(path, ''))
        rows.append(row)
        if path in SKIP:
            row.update(status='skip', note=SKIP[path])
            continue
        reason = defer_reason(path)
        if reason:
            row.update(status='defer', note=reason)
            continue
        data = git(repo, 'cat-file', 'blob', blob)
        in_main = (MAIN_ROOT / path).exists()
        if path in MERGE_JSON:
            merged, added = merge_json(path, (MAIN_ROOT / path).read_bytes(), data)
            main[path] = merged
            row.update(status='merge-main', sha256=sha(merged), adaptation='added missing keys only',
                       note='keys=' + ','.join(added))
        elif path in OVERRIDE_MAIN:
            main[path] = data
            row.update(status='override-main', sha256=sha(data), adaptation='verbatim', note=OVERRIDE_MAIN[path])
        elif path in MAIN_ADAPTED:
            row.update(status='skip', note=MAIN_ADAPTED[path])
        elif in_main:
            if (MAIN_ROOT / path).read_bytes() == data:
                row.update(status='skip', note='already shipped identically in src/main/resources')
            else:
                sys.exit(f'unclassified collision with src/main/resources: {path}')
        else:
            out, how = adapt(path, data)
            iso[path] = out
            row.update(status='ship', sha256=sha(out), adaptation=how)
    for path in iso:
        if not (path.startswith('assets/lrtactical/') or path.startswith('data/lrtactical/')):
            sys.exit(f'refusing to ship outside the lrtactical namespace: {path}')
    return iso, main, rows


def write_ledger(rows):
    lines = ['\t'.join(COLUMNS)] + ['\t'.join(r[c] for c in COLUMNS) for r in rows]
    LEDGER.write_text('\n'.join(lines) + '\n', encoding='utf-8')


def read_ledger():
    lines = LEDGER.read_text(encoding='utf-8').splitlines()
    head = lines[0].split('\t')
    return [dict(zip(head, line.split('\t'))) for line in lines[1:]]


def iso_files():
    if not ISO_ROOT.exists():
        return set()
    return {p.relative_to(ISO_ROOT).as_posix() for p in ISO_ROOT.rglob('*') if p.is_file()}


def check_offline():
    problems = []
    rows = read_ledger()
    shipped = set()
    for r in rows:
        if r['status'] not in ('ship', 'override-main', 'merge-main'):
            continue
        base = ISO_ROOT if r['status'] == 'ship' else MAIN_ROOT
        f = base / r['path']
        if r['status'] == 'ship':
            shipped.add(r['path'])
        if not f.exists():
            problems.append(f'missing {f.relative_to(ROOT)}')
        elif r['status'] != 'merge-main' and sha(f.read_bytes()) != r['sha256']:
            problems.append(f'sha256 drift {f.relative_to(ROOT)}')
        elif r['status'] == 'merge-main':
            have = json.loads(f.read_bytes())
            keys = [k for k in r['note'].removeprefix('keys=').split(',') if k]
            problems += [f'{r["path"]} lost merged key {k}' for k in keys if k not in have]
    problems += [f'unledgered file {ISO_REL}/{p}' for p in sorted(iso_files() - shipped)]
    counts = {}
    for r in rows:
        counts[r['status']] = counts.get(r['status'], 0) + 1
    return problems, counts


def check_full(repo):
    iso, main, rows = plan(repo)
    problems = []
    for path, data in iso.items():
        f = ISO_ROOT / path
        if not f.exists() or f.read_bytes() != data:
            problems.append(f'stale {ISO_REL}/{path}')
    for path, data in main.items():
        if (MAIN_ROOT / path).read_bytes() != data:
            problems.append(f'stale src/main/resources/{path}')
    problems += [f'unexpected {ISO_REL}/{p}' for p in sorted(iso_files() - set(iso))]
    if read_ledger() != rows:
        problems.append(f'{LEDGER.name} differs from a fresh plan')
    return problems


def do_write(repo):
    iso, main, rows = plan(repo)
    if ISO_ROOT.exists():
        shutil.rmtree(ISO_ROOT)
    for path, data in iso.items():
        f = ISO_ROOT / path
        f.parent.mkdir(parents=True, exist_ok=True)
        f.write_bytes(data)
    for path, data in main.items():
        (MAIN_ROOT / path).write_bytes(data)
    write_ledger(rows)
    print(f'wrote {len(iso)} files to {ISO_REL}, updated {len(main)} files in src/main/resources, ledger {LEDGER.name}')


def do_remove():
    rows = read_ledger()
    if ISO_ROOT.exists():
        shutil.rmtree(ISO_ROOT)
        print(f'deleted {ISO_REL}')
    for r in rows:
        f = MAIN_ROOT / r['path']
        if r['status'] == 'override-main':
            f.write_bytes(git(ROOT, 'show', f'{PRE_IMPORT}:src/main/resources/{r["path"]}'))
            print(f'restored placeholder {r["path"]}')
        elif r['status'] == 'merge-main' and r['path'].endswith('sounds.json'):
            data = json.loads(f.read_bytes(), object_pairs_hook=OrderedDict)
            for k in r['note'].removeprefix('keys=').split(','):
                data.pop(k, None)
            f.write_bytes(encode(data))
            print('removed imported sound events from sounds.json')
    print('Lang keys are left in place (harmless). Still to do by hand:\n'
          f'  1. delete the `{ISO_REL}` srcDir line in build.gradle\n'
          '  2. mark the art section in LICENSES.md / README / LICENSES/LRTactical-Assets.NOTICE.md as removed\n'
          f'  3. keep {LEDGER.name} as the record of what was removed, or delete it')


def main():
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument('--upstream', help='local clone of LesRaisins-Tactical-Equipements containing PIN')
    g = ap.add_mutually_exclusive_group()
    g.add_argument('--write', action='store_true')
    g.add_argument('--remove', action='store_true')
    a = ap.parse_args()
    if a.remove:
        return do_remove()
    if a.write:
        if not a.upstream:
            sys.exit('--write needs --upstream')
        return do_write(a.upstream)
    problems, counts = check_offline()
    if a.upstream:
        problems += check_full(a.upstream)
    for p in problems:
        print('FAIL', p)
    print('ledger:', ', '.join(f'{k}={v}' for k, v in sorted(counts.items())))
    print('OK' if not problems else f'{len(problems)} problem(s)')
    sys.exit(1 if problems else 0)


if __name__ == '__main__':
    main()
