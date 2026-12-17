#!/bin/bash
# Shoot the documentation set on a booted emulator started with -writable-system.
# Usage: capture.sh APK OUTDIR
set -euo pipefail

apk=${1:?usage: capture.sh APK OUTDIR}
out=${2:?usage: capture.sh APK OUTDIR}
here=$(cd "$(dirname "$0")" && pwd)
pkg=com.httrack.android
port=8099

wait_boot() {
    adb wait-for-device
    until [ "$(adb shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" = 1 ]; do
        sleep 2
    done
}

# walk.py writes /etc/hosts, and verity blocks the remount until one reboot.
wait_boot
adb root >/dev/null
wait_boot
if adb remount 2>&1 | grep -qi reboot; then
    adb reboot
    wait_boot
    adb root >/dev/null
    wait_boot
    adb remount
fi

# A fixed clock, battery and signal, so the frames differ only by what the app draws.
adb shell settings put global sysui_demo_allowed 1
for c in "command enter" "command clock -e hhmm 1200" \
    "command battery -e level 100 -e plugged false" \
    "command network -e wifi show -e level 4 -e fully true" \
    "command network -e mobile hide" \
    "command notifications -e visible false"; do
    # shellcheck disable=SC2086 # each entry is several broadcast arguments
    adb shell am broadcast -a com.android.systemui.demo -e $c >/dev/null
done

# A clean install, so the option pages show their defaults.
adb uninstall "$pkg" >/dev/null 2>&1 || true
adb install "$apk"

python3 "$here/serve.py" "$port" &
server=$!
trap 'kill "$server" 2>/dev/null || true' EXIT

rm -rf "$out"
mkdir -p "$out"
SHOTS_DIR=$(cd "$out" && pwd) python3 "$here/walk.py"
