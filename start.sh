#!/usr/bin/env bash
# Build the TodoApp debug APK.
set -euo pipefail
cd "$(dirname "$0")"
./gradlew :app:assembleDebug --console=plain
# Clear app data/cache (non-fatal if permission denied on device).
# adb shell pm clear com.gthrepwood.allday || true
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell am start -n com.gthrepwood.allday/.MainActivity
# adb logcat -s ApiWS TodoVM -d

echo "APK: app/build/outputs/apk/debug/app-debug.apk"