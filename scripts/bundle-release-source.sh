#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
if [[ $# != 1 || -e "$1" ]]; then echo 'Usage: scripts/bundle-release-source.sh NEW_DIRECTORY' >&2; exit 2; fi
./scripts/prepare-corresponding-source.sh
./scripts/export-source.sh "$1"
destination=$(cd "$1" && pwd)
mkdir "$destination/corresponding-source"
for archive in spake2-java spake2-c libadb-android; do
  cp ".dependencies/compliance/$archive.tar.gz" "$destination/corresponding-source/"
done
python3 scripts/prepare-java-source.py "$destination/corresponding-source/frida-java"
python3 scripts/prepare-frida-source.py "$destination/corresponding-source/frida-native"
cp REBUILDING.md "$destination/"
printf '%s\n' 'Companion source tree prepared with frozen recursive native sources. Native end-to-end rebuild validation is recorded separately in FRIDA-SOURCE.md.'
