#!/usr/bin/env bash
# Same app, with the emulator's network switched off: the map cannot load, and the app has to say so
# while the GPS and the saved places keep working.
set -uo pipefail

PKG=com.pointtracker.online
adb shell settings put global hide_error_dialogs 1 || true
adb shell settings put global anr_show_background 0 || true

adb emu geo fix 31.2357 30.0444 || echo "could not set an emulated position"
# Three ways, because the broadcast alone is refused on some emulator images and the network
# then stays up while the test believes it is off.
adb shell cmd connectivity airplane-mode enable || true
adb shell svc wifi disable || true
adb shell svc data disable || true
adb shell settings put global airplane_mode_on 1 || true
adb shell am broadcast -a android.intent.action.AIRPLANE_MODE || true
sleep 5
echo "network check (a failure here means the app is still online):"
adb shell ping -c 1 -W 2 8.8.8.8 || true
adb shell dumpsys connectivity | grep -m3 -E 'Active default network|NetworkAgentInfo' || true

./gradlew :app:assembleDebug :app:assembleDebugAndroidTest --console=plain
build=$?
if [ "$build" -ne 0 ]; then
  echo "The test build failed."
  exit "$build"
fi

adb install -r app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk

adb shell am instrument -w -e offline true -e class "$PKG".OfflineModeTest \
  "$PKG".test/androidx.test.runner.AndroidJUnitRunner | tee instrument-offline.log
status=0
if grep -q 'FAILURES' instrument-offline.log; then
  status=1
fi
if ! grep -q '^OK (' instrument-offline.log; then
  echo "The offline instrumentation run did not finish cleanly."
  status=1
fi

mkdir -p shots-offline
for name in $(adb shell run-as "$PKG" ls files/shots 2>/dev/null | tr -d '\r'); do
  adb exec-out run-as "$PKG" cat "files/shots/$name" > "shots-offline/$name" || true
done
ls -l shots-offline || true
exit "$status"
