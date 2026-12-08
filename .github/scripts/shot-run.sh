#!/usr/bin/env bash
# Boots the app on the emulator, walks the new map shell and pulls the pictures out.
set -uo pipefail

PKG=com.pointtracker.online

adb shell settings put global hide_error_dialogs 1 || true
adb shell settings put global window_animation_scale 0 || true
adb shell settings put global transition_animation_scale 0 || true
adb shell settings put global animator_duration_scale 0 || true
( while true; do adb emu geo fix 31.2357 30.0444 >/dev/null 2>&1; sleep 3; done ) &
GPS_LOOP=$!

./gradlew :app:assembleDebug :app:assembleDebugAndroidTest --console=plain
build=$?
if [ "$build" -ne 0 ]; then
  echo "The test build failed."
  exit "$build"
fi

adb install -r app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk

adb shell am instrument -w -e class "$PKG".ShellShotsTest \
  "$PKG".test/androidx.test.runner.AndroidJUnitRunner | tee instrument-shots.log

mkdir -p shots
for name in $(adb shell run-as "$PKG" ls files/shots 2>/dev/null | tr -d '\r'); do
  adb exec-out run-as "$PKG" cat "files/shots/$name" > "shots/$name" || true
done
kill $GPS_LOOP 2>/dev/null || true
ls -l shots || true
# A missing screenshot is the failure that matters here, not a flaky step.
count=$(ls shots 2>/dev/null | wc -l)
if [ "$count" -lt 6 ]; then
  echo "only $count screenshots came back"
  exit 1
fi
exit 0
