#!/usr/bin/env bash
set -euo pipefail
adb install releases/Yellow-Assistant-v0.1.0.apk
adb shell am start -W -n fr.jour.assistant/.Main
adb shell input keyevent KEYCODE_WAKEUP
adb shell wm dismiss-keyguard
for attempt in $(seq 1 25); do
  adb shell uiautomator dump /sdcard/jour.xml >/dev/null || true
  if adb shell cat /sdcard/jour.xml | grep -q 'Nouveau à traiter'; then exit 0; fi
  sleep 2
done
adb logcat -d -s AndroidRuntime:E chromium:E
exit 1
