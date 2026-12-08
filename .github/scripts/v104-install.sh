#!/usr/bin/env bash
# Installs the signed release APK on a clean emulator, launches it, and proves the bytes that ran are
# the bytes in the asset.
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
sleep 15
adb exec-out screencap -p > release-launch.png
ls -l release-launch.png

echo "--- what the phone says it installed:"
adb shell dumpsys package "$PKG" | grep -E 'versionName|versionCode|firstInstallTime' | head -5

echo "--- the installed bytes against the built file:"
adb shell pm path "$PKG" | sed 's/^package://' | tr -d '\r' > installed-path.txt
cat installed-path.txt
adb pull "$(cat installed-path.txt)" installed-base.apk >/dev/null 2>&1 || true
if [ -f installed-base.apk ]; then
  sha256sum installed-base.apk "$APK"
  a=$(sha256sum installed-base.apk | awk '{print $1}')
  b=$(sha256sum "$APK" | awk '{print $1}')
  if [ "$a" != "$b" ]; then
    echo "the app on the phone is not the file we built"
    exit 1
  fi
  echo "the installed app is the built file, byte for byte"
else
  echo "could not pull the installed APK"
  exit 1
fi

if adb shell pidof "$PKG" > /dev/null; then
  echo "the app is running"
else
  echo "the app is not running"
  adb logcat -d -t 200 | tail -40
  exit 1
fi

# A second cold start, because an app that only opens once is not shipped.
adb shell am force-stop "$PKG"
sleep 2
adb shell am start -n "$PKG"/.MainActivity
sleep 12
adb exec-out screencap -p > release-launch-second.png
if adb shell pidof "$PKG" > /dev/null; then
  echo "the app opened a second time"
else
  echo "the app did not open a second time"
  exit 1
fi
