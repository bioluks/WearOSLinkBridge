#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
# Supply JDK 17 via JAVA_HOME or PATH and the Android SDK via ANDROID_HOME
# or local.properties. The checksum-pinned wrapper supplies Gradle 8.13.
exec ./gradlew "$@"
