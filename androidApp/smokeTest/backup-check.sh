#!/usr/bin/env bash
# Checks on an emulator that a new phone gets the person's lists back, but not their flashies.
# Usage: backup-check.sh path/to/flashmember.apk
# Needs one running emulator with a system image that allows "adb root". The ids in library.json are random,
# so the same file after reinstalling can only have come from the backup and not from the example content.
set -euo pipefail

apk=$1
app=io.github.oliverjuhasz.flashmember.test
files=/data/data/$app/files

fail() { echo "FAILED: $1"; exit 1; }
open_app() { adb shell am start -W -n "$app/flashmember.android.MainActivity" "$@" > /dev/null; sleep 3; }

adb root > /dev/null; adb wait-for-device
adb uninstall "$app" > /dev/null 2>&1 || true
adb install "$apk" > /dev/null
open_app
before=$(adb shell cat $files/library.json)
list=$(grep -oE '"lists":\[\{"id":"[^"]+' <<< "$before" | grep -oE '[^"]+$')
open_app -d "flashmember://start/$list"
adb shell ls $files | grep -q flashies.json || fail "no flashy was started"
adb shell input keyevent HOME

adb shell bmgr enable true
adb shell bmgr transport com.android.localtransport/.LocalTransport
adb shell settings put secure backup_local_transport_parameters "is_encrypted=true"
adb shell bmgr backupnow "$app" | tee /dev/stderr | grep -q "Package $app with result: Success" || fail "nothing was backed up"

adb uninstall "$app" > /dev/null
adb install "$apk" > /dev/null
sleep 3
adb shell ls $files | grep -q library.json || fail "nothing was restored"
if adb shell ls $files | grep -q flashies.json; then fail "a flashy was restored"; fi
open_app
[ "$(adb shell cat $files/library.json)" = "$before" ] || fail "the lists are not the same after restoring"
echo "Restored the same lists, and no flashies."
