#!/usr/bin/env python3
"""Build the 26.4 Mixin source navigation table. No Java, network or Gradle required."""
import argparse
import json
from pathlib import Path
import re
import sys

DOCS = Path(__file__).resolve().parents[1]
MAIN = DOCS.parent / 'src/main'
RES = MAIN / 'resources'
OUT = DOCS / 'MIXINS_26_4.md'


STRING = r'"(?:\\.|[^"\\])*"'
TOKEN = re.compile(STRING + r"|'(?:\\.|[^'\\])*'|//[^\n]*|/\*.*?\*/", re.S)


def annotations(src):
    # Ignore comments and string contents when balancing nested @At(...) arguments.
    masked = TOKEN.sub(lambda m: ' ' * len(m[0]), src)
    for match in re.finditer(r'@(?:[\w.]+\.)?(\w+)\s*\(', masked):
        depth = 1
        for paren in re.finditer(r'[()]', masked[match.end():]):
            depth += 1 if paren[0] == '(' else -1
            if not depth:
                yield match[1], src[match.end():match.end() + paren.start()], src.count('\n', 0, match.start()) + 1
                break
        else:
            raise ValueError(f'Unclosed @{match[1]}')


def describe(path, link):
    def strip_comment(match):
        return '\n' * match[0].count('\n') if match[0].startswith('/') else match[0]

    src = TOKEN.sub(strip_comment, path.read_text(encoding='utf-8'))
    imports = re.findall(r'^import ([\w.$]+);', src, re.M)
    targets, members = [], []
    for kind, args, line in annotations(src):
        if kind == 'Mixin':
            targets.extend(re.findall(r'"([\w.$]+)"', args))
            for name in re.findall(r'([\w.$]+)\.class', args):
                outer, _, inner = name.partition('.')
                fq = next((i for i in imports if i.endswith('.' + outer)), outer)
                targets.append(fq + ('$' + inner.replace('.', '$') if inner else ''))
            continue
        selector = re.search(r'\bmethod\s*=\s*(\{[^}]*\}|"[^"]*")', args)
        if kind in ('Accessor', 'Invoker'):
            names = re.findall(r'"([^"]+)"', args)
        elif selector:
            names = [v.split('(')[0] for v in re.findall(r'"([^"]+)"', selector[1])]
        else:
            continue
        points = []
        for at, body, _ in annotations(args):
            if at != 'At':
                continue
            point = re.search(r'(?:^\s*|\bvalue\s*=\s*)"([^"]+)"', body)
            shift = re.search(r'\bshift\s*=\s*[\w.]+\.(\w+)', body)
            target = re.search(r'\btarget\s*=\s*"([^"]+)"', body)
            label = point[1] if point else '?'
            if target:
                label += ' ' + target[1].split('(')[0].split(':')[0].split(';')[-1]
            if shift:
                label += ' ' + shift[1]
            points.append(label)
        detail = ', '.join(names) + (' → ' + ', '.join(points) if points else '')
        members.append(f'[`{detail}`]({link}#L{line}) · {kind}')
    if not targets:
        raise ValueError(f'Cannot parse target: {path}')
    return targets, members


def codes(items):
    return '<br>'.join(f'`{item}`' for item in items) or '见源码'


def generate():
    def load(name):
        return json.loads((RES / name).read_text(encoding='utf-8'))

    configs = load('fabric.mod.json')['mixins']
    sections = []
    count = 0
    for name in configs:
        config = load(name)
        plugin = f"插件：`{config['plugin']}`" if 'plugin' in config else '无配置插件'
        required = config.get('injectors', {}).get('defaultRequire', '未指定')
        sections.extend([f'## [{name}](../src/main/resources/{name})', '',
                         f'{plugin}；defaultRequire：`{required}`。',
                         '', '| 侧 | 注入类（源码） | 目标类 | 方法 / 访问器 |', '|---|---|---|---|'])
        for side in ('mixins', 'client', 'server'):
            for entry in config.get(side, []):
                path = MAIN / 'java' / (config['package'] + '.' + entry).replace('.', '/')
                path = path.with_suffix('.java')
                count += 1
                link = '../' + path.relative_to(DOCS.parent).as_posix()
                targets, members = describe(path, link)
                calls = "<br>".join(members) or "无字面注入点，见源码"
                sections.append(f'| {side} | [{entry}]({link}) | {codes(targets)} | {calls} |')
        sections.append('')
    unlisted = sorted(p.name for p in RES.glob('*mixins*.json') if p.name not in configs)
    return '\n'.join(['# 26.4 Mixin 调用点索引', '',
                      '[维护大纲](CALLS_26_4.md) · [反编译与字节码核查](DEBUG_26_4.md)', '',
                      f'按 [fabric.mod.json](../src/main/resources/fabric.mod.json) 声明顺序：{len(configs)} 份配置、{count} 条类注册。',
                      '`mixins` 为公共侧。右栏链接直达注解行，箭头后为 `@At` 与简写目标。只提取字面量；重载描述符、`require`、`ordinal` 和插件条件请看源码。注册不代表运行时命中。',
                      '资源目录中未列入上述清单的配置：' + codes(unlisted) + '。', '',
                      '由 `python3 docs/tools/mixin_index.py` 生成，不要手改；加 `--check` 检查是否过期。', '', *sections])


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--check', action='store_true')
    args = parser.parse_args()
    result = generate()
    if args.check:
        if not OUT.exists() or OUT.read_text(encoding='utf-8') != result:
            sys.exit('Stale Mixin index; run python3 docs/tools/mixin_index.py')
    else:
        OUT.write_text(result, encoding='utf-8')
