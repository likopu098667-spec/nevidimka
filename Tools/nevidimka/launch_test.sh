#!/usr/bin/env bash
# Installs the APK on the running emulator, starts it several times and fails if the app crashes.
#   launch_test.sh signed.apk report-dir [screens|chat]
# "screens" is the start of the app, its menu and settings, "chat" is a chat, the search and the Russian texts:
# the emulators on GitHub often stop by themselves in one long test.
# The emulator is offline, so the made-up API keys of the test never reach Telegram.
set -uo pipefail

apk="$1"
report="$2"
part="${3:-screens}"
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
# "... isn't responding" of another app would cover the screen
adb shell settings put global hide_error_dialogs 1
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

# no command may wait forever for an emulator that has stopped
adb() { timeout 60 adb "$@"; }

# check NAME: saves the log and the screen, fails if the app is not running or has crashed
check() {
  local log="$report/logcat-$1.txt" pid
  if [ "$(adb get-state 2> /dev/null)" != device ]; then
    echo "::error::$1: the emulator itself has stopped"
    exit 1
  fi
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

if [ "$part" = screens ]; then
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
fi

# --- the screens after the login, with a made-up account and made-up chats
here="$(dirname "$0")"
data="/data/data/$package"
ui() { python3 "$here/ui.py" "$@"; }

# must NAME COMMAND...: a failed command fails the test, the other screens are still visited
must() {
  local name="$1"
  shift
  "$@" || { failed=1; echo "::error::$name failed"; }
}

adb shell cmd uimode night no
adb shell am force-stop "$package"
timeout 60 adb root
sleep 5
timeout 60 adb wait-for-device
# without this newer emulators are online again, and the server ends the made-up session
adb shell cmd connectivity airplane-mode enable
sleep 3
for permission in POST_NOTIFICATIONS READ_CONTACTS WRITE_CONTACTS GET_ACCOUNTS READ_PHONE_STATE READ_CALL_LOG; do
  adb shell pm grant "$package" "android.permission.$permission" > /dev/null 2>&1
done
adb shell dumpsys deviceidle whitelist "+$package" > /dev/null
rm -rf account && mkdir account
adb shell "ls $data/files" | tr -d '\r' | grep '^cache4\.db' | while read -r name; do
  adb pull "$data/files/$name" "account/$name" < /dev/null > /dev/null
done
adb pull "$data/shared_prefs/userconfing.xml" account/userconfing.xml > /dev/null
must 'the made-up account' python3 "$here/fake_account.py" account/cache4.db account/userconfing.xml
owner="$(adb shell stat -c %u "$data" | tr -d '\r')"
# with a saved connection but no key of the account the app logs out at once
adb shell "rm -f $data/files/cache4.db* $data/files/tgnet.dat*"
adb push account/cache4.db "$data/files/cache4.db" > /dev/null
adb push account/userconfing.xml "$data/shared_prefs/userconfing.xml" > /dev/null
adb shell "chown $owner:$owner $data/files/cache4.db $data/shared_prefs/userconfing.xml && chmod 660 $data/files/cache4.db $data/shared_prefs/userconfing.xml && restorecon -R $data"

adb logcat -c
launch
sleep 15
check 10-groups
if [ "$part" = screens ]; then
for name in 11-private 12-channels 13-bots; do
  adb shell input swipe $((width * 8 / 10)) $((height / 2)) $((width / 10)) $((height / 2)) 200
  sleep 3
  check "$name"
done

must 'opening the menu' ui tap 'More options'
sleep 2
check 14-menu
ui texts > "$report/texts-menu.txt"
must 'the menu' ui expect 'My Profile' 'New Group' 'New Channel' 'Contacts' 'Settings'
must 'the menu' ui absent 'Saved Messages' 'Archived Chats' 'Calls' 'Ghost'
must 'opening the settings' ui tap 'Settings'
sleep 4
check 15-settings
ui texts > "$report/texts-settings.txt"
must 'the settings' ui expect 'Ghost Mode' 'Save Deleted Messages' 'Save Edits History'
must 'opening the ghost mode' ui tap 'Ghost Mode'
sleep 3
check 16-ghost-mode
ui texts > "$report/texts-ghost.txt"
adb shell input tap $((width * 94 / 100)) $((height * 22 / 100))
sleep 2
check 16-ghost-mode-on
must 'the switch of the ghost mode' ui expect '5/5'
adb shell input keyevent BACK
sleep 2
must 'opening the archive' ui tap 'Archived Chats'
sleep 3
must 'closing the hint of the archive' ui tap 'Got it'
sleep 2
check 17-archive
adb shell input keyevent BACK
sleep 2
adb shell input swipe $((width / 2)) $((height * 8 / 10)) $((width / 2)) $((height * 2 / 10)) 300
sleep 2
check 18-settings-end
ui texts > "$report/texts-settings-end.txt"
must 'the version line' ui expect 'Невидимка 12'
must 'the end of the settings' ui expect 'Language'
must 'the end of the settings' ui absent 'Premium' 'Stars' 'My TON' 'Business' 'Send a Gift' 'Chat Folders'
adb shell input keyevent BACK
sleep 3

must 'opening the menu again' ui tap 'More options'
sleep 2
must 'opening the contacts' ui tap 'Contacts'
sleep 3
check 18-contacts
adb shell input keyevent BACK
sleep 3
exit "$failed"
fi

chat() {
  adb shell input tap $((width / 2)) $((height * 30 / 100))
  sleep 6
  if adb logcat -d | grep -q 'ndk_translation.*CHECK failed'; then
    echo "25-chat: not checked, the ARM translation of this emulator has failed"
    return
  fi
  check 25-chat
  ui texts > "$report/texts-chat.txt"
  must 'the chat' ui expect 'Go back'
  must 'the chat' ui absent 'Private'
  adb shell input keyevent BACK
  sleep 3
  check 26-back-from-chat
  must 'the way back from the chat' ui expect 'Private'
}

# The language detection of the app runs a neural network in a chat, and the ARM translation of the
# Android 12 emulator does not know one of its instructions (there is no translation on a phone):
# there the chat comes last.
sdk="$(adb shell getprop ro.build.version.sdk | tr -d '\r')"
[ "$sdk" -ge 33 ] && chat

adb shell input swipe $((width / 2)) $((height * 30 / 100)) $((width / 2)) $((height * 30 / 100)) 900
sleep 2
check 20-selected-chat
adb shell input keyevent BACK
sleep 2
must 'opening the search' ui tap 'Search'
sleep 3
check 21-search
adb shell input keyevent BACK
sleep 1
adb shell input keyevent BACK
sleep 2
adb shell cmd uimode night yes
sleep 4
check 22-dark-chats

# the same in Russian (the language of one app can be set since Android 13)
if [ "$(adb shell getprop ro.build.version.sdk | tr -d '\r')" -ge 33 ]; then
  adb shell cmd uimode night no
  adb shell cmd locale set-app-locales "$package" --user 0 --locales ru-RU
  sleep 4
  check 23-russian-chats
fi

if [ "$(adb shell getprop ro.build.version.sdk | tr -d '\r')" -ge 33 ]; then
  adb shell pm clear "$package" > /dev/null
  adb shell cmd locale set-app-locales "$package" --user 0 --locales ru-RU
  launch
  sleep 10
  check 24-russian-first-start
fi
[ "$sdk" -lt 33 ] && adb shell cmd uimode night no && sleep 3 && chat
exit "$failed"
