#!/usr/bin/env bash
set -euo pipefail
# Run locally, never in untrusted PR jobs. Passwords are entered by apksigner;
# do not pass them on the command line or put them in this repository.
if [[ $# != 4 ]]; then
  echo 'Usage: scripts/sign-apk.sh UNSIGNED_APK NEW_OUTPUT_APK KEYSTORE KEY_ALIAS' >&2
  exit 2
fi
input=$1
output=$2
keystore=$3
alias=$4
[[ -f "$input" && -f "$keystore" && -n "$alias" ]] || { echo 'Input APK, keystore, and alias are required.' >&2; exit 2; }
[[ ! -e "$output" && ! -e "$output.idsig" ]] || { echo 'Output must not already exist.' >&2; exit 2; }
sdk=${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}
[[ -n "$sdk" ]] || { echo 'Set ANDROID_HOME or ANDROID_SDK_ROOT.' >&2; exit 2; }
tools="$sdk/build-tools/35.0.0"
[[ -x "$tools/zipalign" && -x "$tools/apksigner" ]] || { echo 'Android build-tools 35.0.0 are required.' >&2; exit 2; }
parent=$(cd "$(dirname "$output")" && pwd)
output="$parent/$(basename "$output")"
work=$(mktemp -d "$parent/.wearlink-sign.XXXXXX")
trap 'rm -rf "$work"' EXIT
# Refuse debug/already-signed inputs instead of silently replacing their signer.
if "$tools/apksigner" verify "$input" >/dev/null 2>&1; then
  echo 'Input is already signed. Build an unsigned release APK first.' >&2
  exit 2
fi
"$tools/zipalign" -p -f 4 "$input" "$work/aligned.apk"
"$tools/apksigner" sign --ks "$keystore" --ks-key-alias "$alias" \
  --v4-signing-enabled false --out "$work/signed.apk" "$work/aligned.apk"
"$tools/apksigner" verify --verbose --print-certs "$work/signed.apk"
"$tools/zipalign" -c -p 4 "$work/signed.apk"
# Hard-link publication is atomic and refuses an output created since validation.
ln "$work/signed.apk" "$output"
if command -v sha256sum >/dev/null 2>&1; then
  sha256sum "$output"
else
  shasum -a 256 "$output"
fi
