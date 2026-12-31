#!/usr/bin/env python3
"""Fetch the frozen recursive Frida/SDK source inventories without executing code."""
import argparse
import hashlib
import json
from pathlib import Path
import shutil
import urllib.request

ROOT = Path(__file__).resolve().parent.parent
CACHE = ROOT / '.dependencies/compliance/frida-recursive'


def prepare(destination):
    if destination.exists():
        raise ValueError('Destination must not exist')
    CACHE.mkdir(parents=True, exist_ok=True)
    inventories = {}
    for group in ('root', 'sdk'):
        records = json.loads((ROOT / f'scripts/frida-source-{group}.json').read_text())
        for entry in records:
            name = entry['archive']
            if Path(name).name != name:
                raise ValueError('Unsafe archive name')
            cached = CACHE / name
            if not cached.exists() or hashlib.sha256(cached.read_bytes()).hexdigest() != entry['sha256']:
                request = urllib.request.Request(entry['url'], headers={'User-Agent': 'WearLink-corresponding-source'})
                with urllib.request.urlopen(request, timeout=120) as response:
                    data = response.read()
                if hashlib.sha256(data).hexdigest() != entry['sha256']:
                    raise ValueError('Source checksum mismatch: ' + name)
                temporary = cached.with_suffix('.partial')
                temporary.write_bytes(data)
                temporary.replace(cached)
        inventories[group] = records
    destination.mkdir(parents=True)
    for group, records in inventories.items():
        folder = destination / group
        folder.mkdir()
        (folder / 'source-inventory.json').write_text(json.dumps(records, indent=2) + '\n')
        for name in {r['archive'] for r in records}:
            shutil.copyfile(CACHE / name, folder / name)
    print('Preserved frozen Frida/SDK source archives and recursive inventories; no code executed.')


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('destination', type=Path)
    args = parser.parse_args()
    prepare(args.destination)
