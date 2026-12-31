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

read -r width height < <(adb shell wm size | tr -d '\r' | sed -nE 's/.*: ([0-9]+)x([0-9]+).*/\1 \2/p' | tail -n 1)

# check NAME: saves the log and the screen, fails if the app is not running or has crashed
check() {
  local log="$report/logcat-$1.txt" pid
  adb logcat -d -v threadtime > "$log"
  adb exec-out screencap -p > "$report/screen-$1.png"
  pid="$(adb shell pidof "$package" | tr -d '\r')"
  if [ -z "$pid" ] || grep -qE "Process: $package|>>> $package" "$log"; then
    failed=1
    echo "::error::$1: the app crashed"
    grep -E 'AndroidRuntime|DEBUG   |libc    |linker  ' "$log" | head -n 120
  elif ! adb shell dumpsys activity activities | grep -E 'ResumedActivity' | grep -q "$package"; then
    failed=1
    echo "::error::$1: the app is not on the screen"
  else
    echo "$1: the app is running, pid $pid"
  fi
}

launch() {
  adb shell monkey -p "$package" -c android.intent.category.LAUNCHER 1 > /dev/null 2>&1
}

adb logcat -c
launch
sleep 25
check 1-first-start

for page in 2 3 4 5 6; do
  adb shell input swipe $((width * 8 / 10)) $((height / 2)) $((width / 10)) $((height / 2)) 250
  sleep 1
done
check 2-intro-pages

adb shell cmd uimode night yes
sleep 4
check 3-dark-theme

adb shell input keyevent HOME
sleep 3
launch
sleep 4
check 4-back-from-home

adb shell am force-stop "$package"
launch
sleep 12
check 5-second-start

adb shell input tap $((width / 2)) $((height * ${START_BUTTON_PERCENT:-85} / 100))
sleep 6
check 6-login-screen
exit "$failed"
