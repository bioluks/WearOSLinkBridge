#!/usr/bin/env python3
"""Assemble a preserved source inventory into a NEW directory without execution."""
import argparse
import hashlib
import json
from pathlib import Path, PurePosixPath
import tarfile


def assemble(inventory, destination):
    if destination.exists():
        raise ValueError('Destination must not exist')
    records = json.loads(inventory.read_text())
    # Validate all archives before creating a partial source tree.
    for entry in records:
        archive = inventory.parent / entry['archive']
        if hashlib.sha256(archive.read_bytes()).hexdigest() != entry['sha256']:
            raise ValueError('Archive checksum mismatch: ' + entry['archive'])
        path = PurePosixPath(entry['path'])
        if path.is_absolute() or '..' in path.parts:
            raise ValueError('Unsafe source location')
    destination.mkdir(parents=True)
    for entry in records:
        target = destination / entry['path']
        target.mkdir(parents=True, exist_ok=True)
        with tarfile.open(inventory.parent / entry['archive']) as tf:
            for member in tf.getmembers():
                parts = PurePosixPath(member.name).parts
                relative = PurePosixPath(*parts) if entry.get('archive_root') == '.' else PurePosixPath(*parts[1:])
                if not relative.parts:
                    continue
                if relative.is_absolute() or '..' in relative.parts:
                    raise ValueError('Unsafe archive member')
                # Python's data filter confines symlinks/hardlinks and rejects
                # special files. Python 3.12+ is required for this tool.
                member.name = str(relative)
                if member.islnk() and entry.get('archive_root') != '.':
                    member.linkname = str(PurePosixPath(*PurePosixPath(member.linkname).parts[1:]))
                tf.extract(member, target, filter='data')
    print(f'Assembled {len(records)} source trees into {destination}; no code executed.')


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('inventory', type=Path)
    parser.add_argument('destination', type=Path)
    args = parser.parse_args()
    assemble(args.inventory, args.destination)
