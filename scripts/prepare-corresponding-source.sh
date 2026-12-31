#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
mkdir -p .dependencies/compliance
if command -v sha256sum >/dev/null 2>&1; then
  digest() { sha256sum "$1" | awk '{print $1}'; }
else
  digest() { shasum -a 256 "$1" | awk '{print $1}'; }
fi
fetch() {
  local name=$1 url=$2 expected=$3 temporary
  if [[ -f ".dependencies/compliance/$name.tar.gz" && $(digest ".dependencies/compliance/$name.tar.gz") == "$expected" ]]; then return; fi
  temporary=$(mktemp .dependencies/compliance/download.XXXXXX)
  if ! curl --fail --location --silent --show-error --proto '=https' --tlsv1.2 "$url" -o "$temporary"; then rm -f "$temporary"; return 1; fi
  if [[ $(digest "$temporary") != "$expected" ]]; then echo "Source checksum mismatch: $name" >&2; rm -f "$temporary"; return 1; fi
  mv "$temporary" ".dependencies/compliance/$name.tar.gz"
}
fetch spake2-java https://codeload.github.com/MuntashirAkon/spake2-java/tar.gz/7615ddd680b990e14513ebb66eac4cb0dbf82464 003326438978b46316a22a8d742fbf3c0c5661b92106827198e0085473cdbcf3
fetch spake2-c https://codeload.github.com/MuntashirAkon/spake2-c/tar.gz/0d15933e5ba3e662cb01245a7ac0dc9fca3eac31 6be363cf9d746dc070dec14ed240adaeac8ef60285fcb633121d0a2cbd62700c
fetch libadb-android https://codeload.github.com/MuntashirAkon/libadb-android/tar.gz/c849886ebc6d48e7b46d967e78a6bb65c90c3b74 671849d0738c320d3cdf774c6d5a652df1ab139c9ef7d391ddd5e77aeeecd61b
printf '%s\n' 'Exact LGPL source and libadb archives acquired and checksum-verified.'
