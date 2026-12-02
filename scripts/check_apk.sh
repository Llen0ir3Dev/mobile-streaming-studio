#!/usr/bin/env bash
# Verifies an Android APK produced by the Gradle build.
set -euo pipefail
APK_DIR="${1:-android/app/build/outputs/apk/debug}"
APK=$(find "$APK_DIR" -name '*.apk' -print -quit)
test -n "$APK"
ls -lh "$APK"
file "$APK"
echo "APK verification OK: $APK"
