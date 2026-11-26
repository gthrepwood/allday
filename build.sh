#!/usr/bin/env bash
# Build the TodoApp debug APK.
set -euo pipefail
cd "$(dirname "$0")"
./gradlew :app:assembleDebug --console=plain
echo "APK: app/build/outputs/apk/debug/app-debug.apk"