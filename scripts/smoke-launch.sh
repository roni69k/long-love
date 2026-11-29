#!/usr/bin/env bash
set -euo pipefail

apk="$1"
mkdir -p startup-results
adb install -r "$apk"
adb shell am force-stop com.longlove.app
adb logcat -c
adb shell am start -W -n com.longlove.app/.MainActivity | tee startup-results/launch.txt
sleep 15
adb logcat -d > startup-results/logcat.txt
# Some Android 16 emulator images do not expose the optional crash buffer.
# The complete logcat captured above remains the source of truth.
adb logcat -b crash -d > startup-results/crash.txt 2>&1 || true
adb exec-out screencap -p > startup-results/screen.png
adb shell uiautomator dump /sdcard/longlove-window.xml >/dev/null 2>&1 || true
adb pull /sdcard/longlove-window.xml startup-results/window.xml || true
if ! adb shell pidof com.longlove.app; then
  echo 'LongLove exited during startup.'
  exit 1
fi
if grep -q 'FATAL EXCEPTION' startup-results/crash.txt; then
  echo 'Android recorded a fatal exception.'
  exit 1
fi
echo 'LongLove stayed running after launch.'
