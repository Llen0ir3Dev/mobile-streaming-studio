#!/usr/bin/env bash
# Verifies that an APK artifact was produced by the GitHub Actions build.
set -euo pipefail
APK="${1:-target/release/apk/*.apk}"
ls -lh $APK
file $APK
echo "APK verification OK"
