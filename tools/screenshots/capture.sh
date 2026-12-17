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
case $(adb remount 2>&1) in
*[Rr]eboot*)
    adb reboot
    wait_boot
    adb root >/dev/null
    wait_boot
    adb remount
    ;;
esac

# A fixed clock, battery and signal, so the frames differ only by what the app draws.
adb shell settings put global sysui_demo_allowed 1
in_demo() {
    case $(adb shell dumpsys activity service com.android.systemui) in
    *isInDemoMode=true*) return 0 ;;
    *) return 1 ;;
    esac
}
demo() {
    adb shell am broadcast -a com.android.systemui.demo -e command "$@" >/dev/null
}
# SystemUI drops the broadcast until it is up, a while after boot_completed.
for _ in $(seq 60); do
    demo enter
    in_demo && break
    sleep 2
done
in_demo ||
    {
        echo "SystemUI never entered demo mode" >&2
        exit 1
    }
demo clock -e hhmm 1200
demo battery -e level 100 -e plugged false
demo network -e wifi show -e level 4 -e fully true
demo network -e mobile hide
demo notifications -e visible false

# A clean install, so the option pages show their defaults.
adb uninstall "$pkg" >/dev/null 2>&1 || true
adb install "$apk"

python3 "$here/serve.py" "$port" &
server=$!
trap 'kill "$server" 2>/dev/null || true' EXIT
for _ in $(seq 20); do
    curl -fs -o /dev/null "http://127.0.0.1:$port/" && break
    sleep 1
done
curl -fs -o /dev/null "http://127.0.0.1:$port/" ||
    {
        echo "serve.py does not answer on port $port" >&2
        exit 1
    }

rm -rf "$out"
mkdir -p "$out"
SHOTS_DIR=$(cd "$out" && pwd) python3 "$here/walk.py"
adb shell dumpsys package "$pkg" |
    awk '/versionName=/ && !n++ { gsub(/[ \r]/, ""); print }' >"$out/BUILD.txt"
grep -q '^versionName=' "$out/BUILD.txt" || {
    echo "dumpsys package named no versionName" >&2
    exit 1
}
