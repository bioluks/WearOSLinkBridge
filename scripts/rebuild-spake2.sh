#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
# Rebuild reviewed or user-modified upstream source without fetching or executing
# its Gradle wrapper. The exact native/Java library code remains LGPL.
if [[ $# != 1 ]]; then echo 'Usage: scripts/rebuild-spake2.sh SOURCE_ROOT' >&2; exit 2; fi
source_root=$(cd "$1" && pwd)
[[ -f "$source_root/android/src/main/cpp/spake2-c/spake2.c" && -d "$source_root/android/src/main/java" ]] || { echo 'SPAKE2 Java source and native submodule required.' >&2; exit 2; }
sdk=${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}
[[ -n "$sdk" ]] || { echo 'Set ANDROID_HOME or ANDROID_SDK_ROOT.' >&2; exit 2; }
[[ -n "${JAVA_HOME:-}" ]] || { echo 'Set JAVA_HOME to JDK 17.' >&2; exit 2; }
ndk="$sdk/ndk/28.2.13676358"
cmake="$sdk/cmake/3.22.1/bin/cmake"
[[ -f "$ndk/build/cmake/android.toolchain.cmake" && -x "$cmake" ]] || { echo 'Install NDK 28.2.13676358 and CMake 3.22.1 with sdkmanager.' >&2; exit 2; }
out="$PWD/build/spake2-rebuilt"
mkdir -p "$out/classes" "$out/aar"
./build.sh -Pspake2Source="$source_root" compileSpake2Replacement
"$JAVA_HOME/bin/jar" cf "$out/aar/classes.jar" -C "$PWD/app/build/spake2-rebuilt/classes" .
for abi in arm64-v8a armeabi-v7a x86 x86_64; do
  "$cmake" -S "$source_root/android/src/main/cpp" -B "$out/native-$abi" \
    -DCMAKE_TOOLCHAIN_FILE="$ndk/build/cmake/android.toolchain.cmake" \
    -DANDROID_ABI="$abi" -DANDROID_PLATFORM=android-21 -DCMAKE_BUILD_TYPE=Release \
    -DCMAKE_LIBRARY_OUTPUT_DIRECTORY="$out/native-$abi"
  "$cmake" --build "$out/native-$abi" --parallel 2
  mkdir -p "$out/aar/jni/$abi"
  cp "$out/native-$abi/libspake2.so" "$out/aar/jni/$abi/"
done
printf '%s\n' '<manifest xmlns:android="http://schemas.android.com/apk/res/android" package="io.github.muntashirakon.crypto.spake2" />' > "$out/aar/AndroidManifest.xml"
(cd "$out/aar" && "$JAVA_HOME/bin/jar" cf "$out/spake2-rebuilt.aar" .)
printf 'Rebuilt library: %s\nUse: ./build.sh -Pspake2Aar=%s assembleRelease\n' "$out/spake2-rebuilt.aar" "$out/spake2-rebuilt.aar"
