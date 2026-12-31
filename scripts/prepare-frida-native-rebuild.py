#!/usr/bin/env python3
"""Prepare preserved SDK source archives for upstream Frida's source builder.

Does not compile, fetch, sign, or publish. Works in an assembled source tree;
uses archive revision markers instead of requiring private Git metadata.
"""
import argparse
import json
from pathlib import Path
import shutil


def prepare(frida, sdk, inventory):
    records = json.loads(inventory.read_text())
    roots = {e['path']: e for e in records if '/' not in e['path'] and e['path'] != '.'}
    output = frida / 'deps/src'
    output.mkdir(parents=True, exist_ok=True)
    for name, entry in roots.items():
        destination = output / name
        if destination.exists():
            raise ValueError('Refusing to overwrite existing SDK source: ' + str(destination))
        shutil.copytree(sdk / name, destination, symlinks=True)
        (destination / '.wearlink-source-revision').write_text(entry['commit'] + '\n')
    script = frida / 'releng/deps.py'
    text = script.read_text()
    original = '            current_rev = git("rev-parse", "FETCH_HEAD", cwd=sourcedir, check=True).stdout.strip()'
    replacement = '''            # Wear Link source-archive rebuild adaptation: retain immutable
            # archive provenance without fabricating a Git checkout.
            marker = sourcedir / ".wearlink-source-revision"
            current_rev = marker.read_text().strip() if marker.exists() else git("rev-parse", "FETCH_HEAD", cwd=sourcedir, check=True).stdout.strip()'''
    if text.count(original) != 1:
        raise ValueError('Pinned upstream builder changed; adaptation requires review')
    script.write_text(text.replace(original, replacement))
    print(f'Prepared {len(roots)} SDK source roots; upstream deps.py has one documented archive-metadata adaptation. No build executed.')


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('frida', type=Path)
    parser.add_argument('sdk', type=Path)
    parser.add_argument('inventory', type=Path)
    args = parser.parse_args()
    prepare(args.frida, args.sdk, args.inventory)
