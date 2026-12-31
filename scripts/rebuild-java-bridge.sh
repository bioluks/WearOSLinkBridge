#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
# This executes reviewed upstream Rollup/plugins after a frozen install with
# lifecycle scripts disabled. It never installs Python packages or Frida itself.
command -v node >/dev/null
command -v npm >/dev/null
node_version=$(node --version)
[[ "$node_version" == v26.12.1 ]] || { echo 'Use Node.js 26.12.1 for the verified byte-identical build.' >&2; exit 2; }
[[ $(npm --version) == 11.20.0 ]] || { echo 'Use npm 11.20.0 for the verified frozen install.' >&2; exit 2; }
cache="$PWD/.dependencies/compliance/frida"
mkdir -p "$cache"
archive="$cache/frida-tools-14.13.2-git.tar.gz"
if command -v sha256sum >/dev/null 2>&1; then
  digest() { sha256sum "$1" | awk '{print $1}'; }
else
  digest() { shasum -a 256 "$1" | awk '{print $1}'; }
fi
expected=31a8367794df722a168b7c14a63deb01a9c75098d8ae04fe2472e7bac3a96445
if [[ ! -f "$archive" || $(digest "$archive") != "$expected" ]]; then
  temporary=$(mktemp "$cache/download.XXXXXX")
  if ! curl --fail --location --silent --show-error --proto '=https' --tlsv1.2 https://codeload.github.com/frida/frida-tools/tar.gz/refs/tags/14.13.2 -o "$temporary"; then rm -f "$temporary"; exit 1; fi
  if [[ $(digest "$temporary") != "$expected" ]]; then rm -f "$temporary"; echo 'Source checksum mismatch.' >&2; exit 1; fi
  mv "$temporary" "$archive"
fi
work=$(mktemp -d "$cache/java-rebuild.XXXXXX")
trap 'rm -rf "$work"' EXIT
tar -xzf "$archive" -C "$work"
cd "$work/frida-tools-14.13.2/bridges"
npm ci --ignore-scripts --no-audit --no-fund
# Use upstream configuration unchanged, emitting a separate inventory through a
# wrapper config which only adds a reporting plugin (no transform/minification).
cat > inventory.config.mjs <<'CONFIG'
import { loadConfigFile } from 'rollup/loadConfigFile';
import { writeFileSync } from 'node:fs';
const { options } = await loadConfigFile(new URL('./rollup.config.ts', import.meta.url).pathname, {configPlugin: 'typescript'});
export default options.filter(o => o.input === 'java.ts').map(o => ({...o, plugins: [...o.plugins, {
  name: 'record-emitted-module-inventory',
  generateBundle() {
    writeFileSync('java-modules.json', JSON.stringify([...this.getModuleIds()].map(id => ({id: id.startsWith(process.cwd() + '/') ? id.slice(process.cwd().length + 1) : id, rendered: this.getModuleInfo(id)?.isIncluded ?? false})).sort((a,b) => a.id.localeCompare(b.id)), null, 2) + '\n');
  }
}]}));
CONFIG
node node_modules/rollup/dist/bin/rollup --config inventory.config.mjs
if [[ $(digest java.js) != b3e38898cfb44f0ceab6d6b6e03ac94620bcff3c7dfef73b0953bbc95ac0e4ee ]]; then
  echo 'Rebuilt Java bridge differs from pinned official asset. Do not substitute it.' >&2; exit 1
fi
cp java.js "$cache/java-rebuilt.js"
cp java-modules.json "$cache/java-modules.json"
printf '%s\n' 'PASS: byte-identical Java bridge rebuilt; emitted module inventory saved in .dependencies/compliance/frida/java-modules.json.'
