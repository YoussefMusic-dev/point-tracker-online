#!/usr/bin/env bash
# Builds and installs the app and its test APK, gives the emulator a real Cairo position, runs the
# instrumented tests, and pulls the screenshots out of the app's files dir before uninstalling.
set -uo pipefail

PKG=com.pointtracker.online

adb shell settings put global hide_error_dialogs 1 || true
adb shell settings put global anr_show_background 0 || true
adb shell settings put global window_animation_scale 0 || true
adb shell settings put global transition_animation_scale 0 || true
adb shell settings put global animator_duration_scale 0 || true
# The emulator's GPS: Cairo, so the app has a real fix to work from.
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

adb shell am instrument -w -e offline false "$PKG".test/androidx.test.runner.AndroidJUnitRunner | tee instrument.log
status=0
if grep -q 'FAILURES' instrument.log; then
  status=1
fi
if ! grep -q '^OK (' instrument.log; then
  echo "The instrumentation run did not finish cleanly."
  status=1
fi

mkdir -p shots
for name in $(adb shell run-as "$PKG" ls files/shots 2>/dev/null | tr -d '\r'); do
  adb exec-out run-as "$PKG" cat "files/shots/$name" > "shots/$name" || true
done
kill $GPS_LOOP 2>/dev/null || true
ls -l shots || true
exit "$status"
