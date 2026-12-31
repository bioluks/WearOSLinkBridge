#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
if [[ $# != 1 ]]; then echo 'Usage: scripts/export-source.sh NEW_DESTINATION' >&2; exit 2; fi
# A new directory only: never overwrite an existing checkout or copy history.
destination=$1
if [[ -e "$destination" ]]; then echo 'Destination must not exist.' >&2; exit 2; fi
mkdir -p "$(dirname "$destination")"
parent=$(cd "$(dirname "$destination")" && pwd)
destination="$parent/$(basename "$destination")"
case "$destination/" in
  "$PWD/"*) echo 'Destination must be outside this repository.' >&2; exit 2 ;;
esac
mkdir "$destination"
for file in README.md AGENTS.md HANDOFF.md CONTRIBUTING.md SECURITY.md THIRD_PARTY_NOTICES.md PUBLICATION.md RELEASE.md COMPATIBILITY.md REBUILDING.md JAVA-BRIDGE.md FRIDA-SOURCE.md NOTICE LICENSE .gitignore build.gradle settings.gradle gradle.properties build.sh gradlew gradlew.bat; do
  cp "$file" "$destination/"
done
mkdir -p "$destination/app"
cp app/build.gradle "$destination/app/"
cp -R scripts licenses gradle .github artwork "$destination/"
if [[ -f DEPENDENCIES.md ]]; then cp DEPENDENCIES.md "$destination/"; fi
# Explicitly copy original source; never include build outputs or downloaded code.
(cd app/src && find main test -type f ! -name java-bridge.js ! -name '*.xz' -print) | while IFS= read -r relative; do
  mkdir -p "$destination/app/src/$(dirname "$relative")"
  cp "app/src/$relative" "$destination/app/src/$relative"
done
printf 'Source-only export created: %s\n' "$destination"
printf '%s\n' 'No Git history, remote, application/runtime binaries, account data, commit, or push was created. The official Gradle wrapper JAR is included.'
