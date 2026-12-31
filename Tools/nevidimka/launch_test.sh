#!/usr/bin/env bash
# Installs the APK on the running emulator, starts it several times and fails if the app crashes.
#   launch_test.sh signed.apk report-dir
# The emulator is offline, so the made-up API keys of the test never reach Telegram.
set -uo pipefail

apk="$1"
report="$2"
package=app.nevidimka.client
mkdir -p "$report"
failed=0

timeout 120 adb wait-for-device || { echo 'The emulator did not start'; exit 1; }
for _ in $(seq 1 120); do
  [ "$(adb shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" = 1 ] && break
  sleep 2
done
adb shell getprop ro.build.version.release
adb shell getprop ro.product.cpu.abilist
adb shell svc wifi disable
adb shell svc data disable
adb shell input keyevent 82

installed=0
for _ in 1 2 3; do
  timeout 90 adb install -r "$apk" && installed=1 && break
  sleep 10
done
[ "$installed" = 1 ] || { echo "The APK was not installed"; exit 1; }

for attempt in 1 2; do
  adb logcat -c
  adb shell am force-stop "$package"
  adb shell monkey -p "$package" -c android.intent.category.LAUNCHER 1 > /dev/null 2>&1
  sleep 25
  adb logcat -d -v threadtime > "$report/logcat-$attempt.txt"
  adb exec-out screencap -p > "$report/screen-$attempt.png"
  adb shell dumpsys activity activities | grep -m3 -E 'ResumedActivity' | tee "$report/activity-$attempt.txt"
  pid="$(adb shell pidof "$package" | tr -d '\r')"
  if [ -z "$pid" ] || grep -qE "Process: $package|>>> $package" "$report/logcat-$attempt.txt"; then
    failed=1
    echo "::error::Start $attempt: the app crashed"
    grep -E 'AndroidRuntime|DEBUG   |libc    |linker  ' "$report/logcat-$attempt.txt" | head -n 120
  else
    echo "Start $attempt: the app is running, pid $pid"
  fi
done
exit "$failed"
