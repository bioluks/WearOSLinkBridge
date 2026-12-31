#!/usr/bin/env python3
"""Deliver pinned Java bridge/build sources; never execute downloaded code."""
import argparse
import hashlib
import json
from pathlib import Path
import shutil
import urllib.request

ROOT = Path(__file__).resolve().parent.parent


def prepare(destination):
    if destination.exists():
        raise ValueError('Destination must not exist')
    manifest = json.loads((ROOT / 'scripts/frida-compliance.json').read_text())
    entries = [e for e in manifest['files'] if e.get('destination', '').startswith('.dependencies/compliance/frida/')
               and any(x in Path(e['destination']).name for x in ('frida-java-bridge', 'frida-tools', 'node-polyfills'))]
    if not entries:
        raise ValueError('Missing Java source inventory')
    for e in entries:
        p = ROOT / e['destination']
        if not p.exists() or hashlib.sha256(p.read_bytes()).hexdigest() != e['sha256']:
            p.parent.mkdir(parents=True, exist_ok=True)
            with urllib.request.urlopen(e['source'], timeout=120) as response:
                data = response.read()
            if hashlib.sha256(data).hexdigest() != e['sha256']:
                raise ValueError('Source checksum mismatch: ' + e['source'])
            tmp = p.with_suffix(p.suffix + '.partial')
            tmp.write_bytes(data)
            tmp.replace(p)
    destination.mkdir(parents=True)
    for e in entries:
        p = ROOT / e['destination']
        shutil.copyfile(p, destination / p.name)
    (destination / 'source-inventory.json').write_text(json.dumps(entries, indent=2) + '\n')
    print('Pinned Java bridge source/build archives delivered; no code executed.')


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('destination', type=Path)
    args = parser.parse_args()
    prepare(args.destination)
