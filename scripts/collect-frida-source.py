#!/usr/bin/env python3
"""Preserve pinned GitHub source and gitlinks; never execute downloaded code.

Creates a NEW inventory directory. Archives stay in ignored dependency cache.
GitHub API rate/network failures are errors, not permission to skip submodules.
"""
import argparse
import configparser
import hashlib
import json
from pathlib import Path, PurePosixPath
import re
import tarfile
import subprocess
import urllib.request

ROOT = Path(__file__).resolve().parent.parent
CACHE = ROOT / '.dependencies/compliance/frida-recursive'


def download(url, path):
    if path.exists():
        return path.read_bytes()
    if url.startswith('https://api.github.com/'):
        # gh reads its own configured authentication; credentials never enter
        # this script, files, subprocess arguments, or the manifest.
        data = subprocess.run(['gh', 'api', url.removeprefix('https://api.github.com/')], check=True, stdout=subprocess.PIPE, timeout=120).stdout
    else:
        request = urllib.request.Request(url, headers={'User-Agent': 'WearLink-source-preservation'})
        with urllib.request.urlopen(request, timeout=120) as response:
            data = response.read()
    temporary = path.with_suffix(path.suffix + '.partial')
    temporary.write_bytes(data)
    temporary.replace(path)
    return data


def github_repo(url, parent=None):
    if url.startswith('../') and parent:
        url = 'https://github.com/' + str(PurePosixPath(parent) / url)
        parts = []
        for p in url.removeprefix('https://github.com/').split('/'):
            if p == '..':
                parts.pop()
            elif p != '.':
                parts.append(p)
        url = 'https://github.com/' + '/'.join(parts)
    match = re.fullmatch(r'https://github\.com/([\w.-]+/[\w.-]+?)(?:\.git)?/?', url)
    if not match:
        raise ValueError('Unsupported submodule URL (must be reviewed): ' + url)
    return match.group(1)


def collect(repo, commit, location, records, active):
    if not re.fullmatch(r'[0-9a-f]{40}', commit):
        raise ValueError('Commit must be immutable SHA-1: ' + commit)
    key = (repo, commit)
    if key in active:
        raise ValueError('Recursive submodule cycle: ' + repo)
    active.add(key)
    archive = CACHE / (repo.replace('/', '--') + '--' + commit + '.tar.gz')
    url = f'https://codeload.github.com/{repo}/tar.gz/{commit}'
    data = download(url, archive)
    records.append({'repository': repo, 'commit': commit, 'path': location,
                    'url': url, 'archive': archive.name, 'sha256': hashlib.sha256(data).hexdigest()})
    with tarfile.open(archive) as tf:
        files = tf.getmembers()
        top = files[0].name.split('/')[0]
        modules = next((m for m in files if m.name == top + '/.gitmodules'), None)
        if modules:
            cfg = configparser.ConfigParser(interpolation=None)
            cfg.read_string(tf.extractfile(modules).read().decode())
            tree_path = CACHE / (repo.replace('/', '--') + '--' + commit + '.tree.json')
            tree = json.loads(download(f'https://api.github.com/repos/{repo}/git/trees/{commit}?recursive=1', tree_path))
            if tree.get('truncated'):
                raise ValueError('Truncated upstream tree: ' + repo)
            gitlinks = {e['path']: e['sha'] for e in tree['tree'] if e['mode'] == '160000'}
            for section in cfg.sections():
                subpath = cfg.get(section, 'path')
                if PurePosixPath(subpath).is_absolute() or '..' in PurePosixPath(subpath).parts:
                    raise ValueError('Unsafe submodule path: ' + subpath)
                if subpath not in gitlinks:
                    # Upstreams sometimes retain obsolete .gitmodules entries;
                    # only an actual commit-tree gitlink contributes source.
                    continue
                child_url = cfg.get(section, 'url')
                child_location = str(PurePosixPath(location) / subpath)
                if child_url.startswith('https://chromium.googlesource.com/'):
                    collect_gitiles(child_url, gitlinks[subpath], child_location, records)
                else:
                    child = github_repo(child_url, repo)
                    collect(child, gitlinks[subpath], child_location, records, active)
    active.remove(key)


def collect_gitiles(repo_url, commit, location, records):
    if not re.fullmatch(r'[0-9a-f]{40}', commit):
        raise ValueError('Unpinned Gitiles commit')
    repo_url = repo_url.removesuffix('.git')
    name = repo_url.removeprefix('https://chromium.googlesource.com/').replace('/', '--')
    archive = CACHE / ('chromium--' + name + '--' + commit + '.tar.gz')
    url = repo_url + '/+archive/' + commit + '.tar.gz'
    data = download(url, archive)
    with tarfile.open(archive) as tf:
        if any(m.name.lstrip('./') == '.gitmodules' for m in tf.getmembers()):
            raise ValueError('Nested Gitiles submodules need explicit review: ' + repo_url)
    records.append({'repository': repo_url, 'commit': commit, 'path': location,
                    'url': url, 'archive': archive.name, 'sha256': hashlib.sha256(data).hexdigest(),
                    'archive_root': '.'})


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('destination', type=Path)
    parser.add_argument('--repository', default='frida/frida')
    parser.add_argument('--commit')
    parser.add_argument('--sdk-inventory', type=Path)
    args = parser.parse_args()
    if args.destination.exists():
        parser.error('Destination must not exist')
    CACHE.mkdir(parents=True, exist_ok=True)
    records = []
    if args.sdk_inventory:
        for entry in json.loads(args.sdk_inventory.read_text()):
            match = re.fullmatch(r'https://codeload.github.com/([^/]+/[^/]+)/tar.gz/([0-9a-f]{40})', entry['source'])
            if not match:
                raise ValueError('Unpinned SDK source: ' + entry['source'])
            repo, commit = match.groups()
            cached = ROOT / entry['destination']
            if hashlib.sha256(cached.read_bytes()).hexdigest() != entry['sha256']:
                raise ValueError('SDK archive checksum mismatch: ' + str(cached))
            canonical = CACHE / (repo.replace('/', '--') + '--' + commit + '.tar.gz')
            if not canonical.exists():
                import shutil
                shutil.copyfile(cached, canonical)
            collect(repo, commit, entry['component'], records, set())
    elif args.commit:
        collect(github_repo('https://github.com/' + args.repository), args.commit, '.', records, set())
    else:
        parser.error('--commit or --sdk-inventory is required')
    args.destination.mkdir(parents=True)
    (args.destination / 'source-inventory.json').write_text(json.dumps(records, indent=2) + '\n')
    import shutil
    for name in {r['archive'] for r in records}:
        shutil.copyfile(CACHE / name, args.destination / name)
    print(f'Preserved {len(records)} pinned source trees including recursive submodules; no code executed.')


if __name__ == '__main__':
    main()
