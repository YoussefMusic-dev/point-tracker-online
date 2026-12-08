#!/usr/bin/env bash
# The app on a slow connection. The emulator is booted with -netdelay, so every request to the map
# server is late; the app has to say the connection is slow instead of looking broken or empty.
set -uo pipefail

PKG=com.pointtracker.online
mkdir -p shots-slow

adb shell settings put global hide_error_dialogs 1 || true
adb shell settings put global window_animation_scale 0 || true
adb shell settings put global transition_animation_scale 0 || true
adb shell settings put global animator_duration_scale 0 || true
( while true; do adb emu geo fix 31.2357 30.0444 >/dev/null 2>&1; sleep 3; done ) &
GPS_LOOP=$!

./gradlew :app:assembleDebug --console=plain
build=$?
if [ "$build" -ne 0 ]; then
  echo "The build failed."
  exit "$build"
fi

adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell pm grant "$PKG" android.permission.ACCESS_FINE_LOCATION || true
adb shell pm grant "$PKG" android.permission.ACCESS_COARSE_LOCATION || true
adb shell am force-stop "$PKG"
adb shell am start -n "$PKG"/.MainActivity

slow=0
for i in 1 2 3 4 5 6 7 8; do
  sleep 6
  adb exec-out screencap -p > "shots-slow/40-slow-${i}.png"
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1 || true
  adb shell cat /sdcard/ui.xml > "shots-slow/ui-${i}.xml" 2>/dev/null || true
  echo "--- at $((i * 6)) seconds:"
  grep -o 'text="[^"]*"' "shots-slow/ui-${i}.xml" 2>/dev/null | head -12 || true
  if grep -q 'Slow connection\|الاتصال بطيء' "shots-slow/ui-${i}.xml" 2>/dev/null; then
    slow=1
    echo "the slow connection notice is on screen at $((i * 6)) seconds"
    cp "shots-slow/40-slow-${i}.png" "shots-slow/41-slow-notice.png"
    break
  fi
done

kill $GPS_LOOP 2>/dev/null || true
ls -l shots-slow || true
if [ "$slow" -ne 1 ]; then
  echo "the app never said the connection was slow"
  exit 1
fi
exit 0
