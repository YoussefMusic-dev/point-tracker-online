#!/usr/bin/env bash
# The app on a slow connection. The emulator's own throttling is not applied by this image, so the
# delay is put on the device's default interface with netem, and the app has to say the connection is
# slow instead of looking broken or empty.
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

echo "--- putting a delay on the device network"
adb root || true
sleep 5
adb wait-for-device
DELAYED="$(adb shell ls /sys/class/net 2>/dev/null | tr -d '\r' | grep -v '^lo$' | tr '\n' ' ')"
echo "interfaces: $DELAYED"

set_delay() {
  for cand in $DELAYED; do
    adb shell tc qdisc del dev "$cand" root 2>/dev/null || true
    adb shell tc qdisc add dev "$cand" root netem delay "$1" 2>/dev/null || true
  done
  echo "delay now: $1"
}

slow=0
# The probe counts a connection that is already open, so one delay is not enough for every launch
# state. Try a few, and stop at the first one that puts the notice on screen.
for d in 1200ms 1800ms 2400ms 3000ms; do
  set_delay "$d"
  adb shell am force-stop "$PKG"
  sleep 1
  adb shell am start -n "$PKG"/.MainActivity
  for i in 1 2 3 4 5 6; do
    sleep 5
    tag="${d}-${i}"
    adb exec-out screencap -p > "shots-slow/40-slow-${tag}.png"
    adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1 || true
    adb shell cat /sdcard/ui.xml > "shots-slow/ui-${tag}.xml" 2>/dev/null || true
    echo "--- delay $d at $((i * 5)) seconds:"
    grep -o 'text="[^"]\+"' "shots-slow/ui-${tag}.xml" 2>/dev/null | grep -v 'text=""' | head -8 || true
    if grep -q 'Slow connection\|الاتصال بطيء' "shots-slow/ui-${tag}.xml" 2>/dev/null; then
      slow=1
      echo "the slow connection notice is on screen with a $d delay"
      cp "shots-slow/40-slow-${tag}.png" "shots-slow/41-slow-notice.png"
      break 2
    fi
  done
done

for cand in $DELAYED; do adb shell tc qdisc del dev "$cand" root 2>/dev/null || true; done
kill $GPS_LOOP 2>/dev/null || true
ls -l shots-slow || true
if [ "$slow" -ne 1 ]; then
  echo "the app never said the connection was slow"
  exit 1
fi
exit 0
