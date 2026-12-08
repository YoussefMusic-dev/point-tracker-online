#!/usr/bin/env bash
# Looks at the app with the emulator's network switched off, and photographs what it says.
set -uo pipefail
PKG=com.pointtracker.online
mkdir -p shots-offline

adb shell settings put global hide_error_dialogs 1 || true
adb emu geo fix 31.2357 30.0444 || true
adb shell svc wifi disable || true
adb shell svc data disable || true
adb shell settings put global airplane_mode_on 1 || true
sleep 3

./gradlew :app:assembleDebug --console=plain || exit 1
adb install -r app/build/outputs/apk/debug/app-debug.apk || exit 1
adb shell pm grant "$PKG" android.permission.ACCESS_FINE_LOCATION || true
adb shell pm grant "$PKG" android.permission.ACCESS_COARSE_LOCATION || true
adb shell am start -n "$PKG"/.MainActivity || true
sleep 20
adb exec-out screencap -p > shots-offline/08-offline-look.png || true
sleep 15
adb exec-out screencap -p > shots-offline/09-offline-later.png || true
adb logcat -d > shots-offline/logcat.txt || true
ls -l shots-offline || true
