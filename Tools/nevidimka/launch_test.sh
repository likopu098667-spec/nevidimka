#!/usr/bin/env bash
# Installs the APK on the running emulator, starts it several times and fails if the app crashes.
#   launch_test.sh signed.apk report-dir [start|home|look|chat] [clearfeed-stubs-dir]
# "start" is the first start and the login, "home" the main screen, its buttons and the settings, "look" the search,
# the selection of chats, narrow screens, the dark theme and Russian, "chat" a group with its menu and links.
# The emulator is offline, so the made-up API keys of the test never reach Telegram.
set -uo pipefail

apk="$1"
report="$2"
part="${3:-start}"
stubs="${4:-stubs}"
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

# check NAME [anywhere]: saves the log and the screen, fails if the app is not running or has crashed,
# or, without "anywhere", if another app is on the screen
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
  elif [ "${2:-}" != anywhere ] && ! adb shell dumpsys activity activities | grep -E 'ResumedActivity' | grep -q "$package"; then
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

if [ "$part" = start ]; then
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

# the same in Russian (the language of one app can be set since Android 13)
if [ "$(adb shell getprop ro.build.version.sdk | tr -d '\r')" -ge 33 ]; then
  adb shell cmd uimode night no
  adb shell pm clear "$package" > /dev/null
  # Android removes the old task a little later and would stop a new process together with it
  sleep 5
  adb shell cmd locale set-app-locales "$package" --user 0 --locales ru-RU
  launch
  sleep 10
  check 7-russian-first-start
fi
exit "$failed"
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
header=('My Profile' 'New Group' 'New Channel' 'Contacts' 'Settings')

# back_to TEXT: goes back until TEXT is on the screen
back_to() {
  for _ in 1 2 3 4; do
    ui expect "$1" 2> /dev/null && return 0
    adb shell input keyevent BACK
    sleep 2
  done
  ui expect "$1"
}

# opens NAME CHECK-NAME: the button of the main screen
opens() {
  must "opening '$1'" ui tap "$1"
  sleep 4
  check "$2"
  ui texts > "$report/texts-$2.txt"
}

if [ "$part" = home ]; then
ui texts > "$report/texts-home.txt"
must 'the main screen' ui expect "${header[@]}" 'Search' 'Private'
must 'the main screen' ui absent 'More options' 'Невидимка'
must 'the state of the connection' ui any 'Waiting for network' 'Connecting'
for name in 11-private 12-channels 13-bots; do
  adb shell input swipe $((width * 8 / 10)) $((height / 2)) $((width / 10)) $((height / 2)) 200
  sleep 3
  check "$name"
done

opens 'My Profile' 14-my-profile
must 'the profile' ui expect 'Test Account'
must 'the way back from the profile' back_to 'New Channel'
opens 'New Group' 14-new-group
must 'the way back from the new group' back_to 'New Channel'
opens 'New Channel' 14-new-channel
must 'the way back from the new channel' back_to 'Contacts'
opens 'Contacts' 14-contacts
must 'the contacts' ui expect 'Friend'
must 'the way back from the contacts' back_to 'New Channel'

opens 'Settings' 15-settings
must 'the settings' ui expect 'Ghost Mode' 'Save Deleted Messages' 'Save Edits History'
must 'opening the ghost mode' ui tap 'Ghost Mode'
sleep 3
check 16-ghost-mode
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
ui texts > "$report/texts-archive.txt"
must 'the menu of the archive' ui expect 'More options'
must 'the title of the archive' ui expect 'Archived'
adb shell input keyevent BACK
sleep 2
for _ in 1 2; do
  adb shell input swipe $((width / 2)) $((height * 8 / 10)) $((width / 2)) $((height * 2 / 10)) 300
  sleep 2
done
check 18-settings-end
ui texts > "$report/texts-settings-end.txt"
must 'the version line' ui expect 'Невидимка 12'
must 'the end of the settings' ui expect 'Language'
must 'the end of the settings' ui absent 'Premium' 'Stars' 'My TON' 'Business' 'Send a Gift' 'Chat Folders'
must 'the way back from the settings' back_to 'New Channel'
# the ghost mode is on: still no title and no ghost
check 19-home-with-ghost
must 'the main screen in the ghost mode' ui absent 'Невидимка'
exit "$failed"
fi

if [ "$part" = look ]; then
adb shell input swipe $((width / 2)) $((height * 30 / 100)) $((width / 2)) $((height * 30 / 100)) 900
sleep 2
check 20-selected-chat
ui texts > "$report/texts-selected.txt"
must 'the selection' ui absent 'New Channel'
adb shell input keyevent BACK
sleep 2
must 'the end of the selection' ui expect "${header[@]}"
opens 'Search' 21-search
must 'the search' ui absent 'New Channel'
must 'the end of the search' back_to 'New Channel'
must 'the buttons after the search' ui expect "${header[@]}"

# 360 dp and 320 dp instead of the 392 dp of this phone
for dp in 360 320; do
  density=$((width * 160 / dp))
  adb shell wm density "$density"
  sleep 6
  check "22-width-$dp"
  must "the header, $dp dp" ui row $((44 * density / 160)) "${header[@]}" 'Search'
done
adb shell wm density reset
sleep 5
adb shell settings put system accelerometer_rotation 0
adb shell settings put system user_rotation 1
sleep 5
check 22-landscape
adb shell settings put system user_rotation 0
sleep 5
adb shell cmd uimode night yes
sleep 4
check 22-dark-chats
# the language of one app can be set since Android 13
if [ "$(adb shell getprop ro.build.version.sdk | tr -d '\r')" -ge 33 ]; then
  adb shell cmd uimode night no
  adb shell cmd locale set-app-locales "$package" --user 0 --locales ru-RU
  sleep 4
  check 23-russian-chats
fi
exit "$failed"
fi

link='https://www.instagram.com/reel/TestLink1/'
on_screen() { adb shell dumpsys activity activities | grep -E 'ResumedActivity' | head -n 1; }

adb shell input tap $((width / 2)) $((height * 30 / 100))
sleep 6
if adb logcat -d | grep -q 'ndk_translation.*CHECK failed'; then
  # not a crash on a phone, which needs no translation
  echo "::warning::25-chat: not checked, the ARM translation of this emulator has failed"
  exit "$failed"
fi
check 25-chat
ui texts > "$report/texts-chat.txt"
must 'the chat' ui expect 'Go back' 'More options'
must 'the chat' ui absent 'Private' 'Translate to' 'Transcription'

opens 'More options' 26-group-menu
must 'the menu of the group' ui expect 'Search' "Member's messages" 'My messages' 'Delete My Messages' 'Clear'
must 'the menu of the group' ui absent 'Translate'
opens 'My messages' 27-my-messages
must 'my messages' ui expect 'Test'
must 'the way back from my messages' back_to 'More options'

must 'opening the menu again' ui tap 'More options'
sleep 2
opens "Member's messages" 28-members
# the first rows are visible, the others above them after scrolling; Friend 5 has written nothing,
# so this name can be only in the list of the members
must 'the members' ui expect 'Friend 3' 'Test Account'
adb shell input swipe $((width / 2)) $((height * 15 / 100)) $((width / 2)) $((height * 45 / 100)) 500
sleep 2
check 28-members-scrolled
must 'all members' ui expect 'Friend 4' 'Friend 5'
opens 'Friend 5' 29-member-messages
must 'the messages of a member' ui expect 'from: Friend 5' 'Show as Chat'
must 'the way back from the messages of a member' back_to 'More options'

# the same by typing the name
must 'opening the menu once more' ui tap 'More options'
sleep 2
must 'opening the members once more' ui tap "Member's messages"
sleep 3
adb shell input text 'Friend%s4'
sleep 4
check 29-typed-name
opens 'Friend 4' 29-typed-member
must 'the messages of the typed member' ui expect 'from: Friend 4' 'Show as Chat'
must 'the way back from the messages of a member' back_to 'More options'
check 30-chat-again

# a link to Instagram: without ClearFeed, with a ClearFeed that knows no links, and with one that does
must 'tapping the link' ui link "$link"
sleep 6
check 31-link-without-clearfeed anywhere
on_screen
for version in 12 13; do
  adb shell am force-stop com.android.chrome
  adb install -r "$stubs/clearfeed-$version.apk" || failed=1
  launch
  sleep 3
  must "the way back to the chat, $version" back_to 'More options'
  must 'tapping the link' ui link "$link"
  sleep 6
  check "32-link-clearfeed-$version" anywhere
  on_screen
  if [ "$version" = 13 ]; then
    must 'the link in ClearFeed' ui expect "opened $link"
  else
    must 'the old ClearFeed' ui absent 'opened '
  fi
done
launch
sleep 3
must 'the way back to the chat' back_to 'More options'
must 'the way back from the chat' back_to 'Private'
check 33-back-from-chat
exit "$failed"
