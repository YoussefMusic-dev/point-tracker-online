#!/usr/bin/env bash
# Installs the signed release APK on a clean emulator, launches it, and proves it is running.
set -uo pipefail

PKG=com.pointtracker.online
adb shell settings put global hide_error_dialogs 1 || true
adb shell settings put global anr_show_background 0 || true
APK=app/build/outputs/apk/release/app-release.apk

adb emu geo fix 31.2357 30.0444 || true
adb install -r "$APK" || { echo "the signed APK did not install"; exit 1; }
adb shell pm grant "$PKG" android.permission.ACCESS_FINE_LOCATION || true
adb shell pm grant "$PKG" android.permission.ACCESS_COARSE_LOCATION || true
adb shell am start -n "$PKG"/.MainActivity
sleep 12
adb exec-out screencap -p > release-launch.png
ls -l release-launch.png
if adb shell pidof "$PKG" > /dev/null; then
  echo "the app is running"
else
  echo "the app is not running"
  adb logcat -d -t 200 | tail -40
  exit 1
fi
adb shell dumpsys activity activities | grep -i "$PKG" | head -5 || true
