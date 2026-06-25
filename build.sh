#!/usr/bin/env bash
# Builds the Nocturne Android debug APK with the local Linux toolchain.
# JDK 17 + Android SDK (compileSdk 35) + Gradle 8.9.
# APK -> app/build/outputs/apk/debug/app-debug.apk
set -euo pipefail

root=$(cd "$(dirname "$0")" && pwd)
cd "$root"

export JAVA_HOME="${JAVA_HOME:-$HOME/.sdkman/candidates/java/current}"
export ANDROID_HOME="${ANDROID_HOME:-$HOME/Android/Sdk}"
export ANDROID_SDK_ROOT="${ANDROID_SDK_ROOT:-$ANDROID_HOME}"

if [[ -x "$root/gradlew" ]]; then
    "$root/gradlew" assembleDebug --no-daemon --console=plain "$@"
else
    gradle assembleDebug --no-daemon --console=plain "$@"
fi

apk="$root/app/build/outputs/apk/debug/app-debug.apk"
if [[ -f "$apk" ]]; then
    size_mb=$(awk "BEGIN { printf \"%.1f\", $(stat -c %s "$apk") / 1048576 }")
    printf '\033[32mAPK: %s (%s MB)\033[0m\n' "$apk" "$size_mb"
fi
