#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
# Download only pinned public upstream artifacts. Never execute downloaded code.
command -v curl >/dev/null
command -v unzip >/dev/null
if command -v sha256sum >/dev/null; then
  digest() { sha256sum "$1" | awk '{print $1}'; }
else
  digest() { shasum -a 256 "$1" | awk '{print $1}'; }
fi
cache=.dependencies
mkdir -p "$cache" app/src/main/assets/injectors app/src/main/assets
fetch() {
  local url=$1 expected=$2 destination=$3
  if [[ -f "$destination" && $(digest "$destination") == "$expected" ]]; then return; fi
  local temporary
  temporary=$(mktemp "$cache/download.XXXXXX")
  if ! curl --fail --location --silent --show-error --proto '=https' --tlsv1.2 "$url" -o "$temporary"; then
    rm -f "$temporary"; return 1
  fi
  if [[ $(digest "$temporary") != "$expected" ]]; then
    echo "Checksum mismatch: $destination" >&2; rm -f "$temporary"; return 1
  fi
  mv "$temporary" "$destination"
}
fetch https://github.com/frida/frida/releases/download/17.31.0/frida-inject-17.31.0-android-arm64.xz \
  f5ecdc62b4574628a6bf9e0a3c567ff4deb2077f6e427043c36753da79d9ca37 app/src/main/assets/injectors/arm64-v8a.xz
fetch https://github.com/frida/frida/releases/download/17.31.0/frida-inject-17.31.0-android-x86_64.xz \
  66160c91b642f05370074f9737045bd1c9c03e36cf3ac143e744f1837329181e app/src/main/assets/injectors/x86_64.xz
fetch https://files.pythonhosted.org/packages/8d/06/bec2d4c51fbe3c2770f2fb68411368815fa0e8bb30173759d189bb6a0c36/frida_tools-14.13.2-py3-none-any.whl \
  98c43665a08702c2d100bd942ab0356602481f99767fe9fa398aa423f5814db6 "$cache/frida_tools-14.13.2.whl"
bridge=$(mktemp "$cache/java-bridge.XXXXXX")
trap 'rm -f "$bridge"' EXIT
unzip -p "$cache/frida_tools-14.13.2.whl" frida_tools/bridges/java.js > "$bridge"
if [[ $(digest "$bridge") != b3e38898cfb44f0ceab6d6b6e03ac94620bcff3c7dfef73b0953bbc95ac0e4ee ]]; then
  echo 'Java bridge checksum mismatch' >&2; exit 1
fi
mv "$bridge" app/src/main/assets/java-bridge.js
printf '%s\n' 'Pinned injector and Java bridge dependencies are ready.'
