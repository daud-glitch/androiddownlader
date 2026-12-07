#!/usr/bin/env bash
set -euo pipefail
PKG=tech.ddowloader.tech
APK="${1:?Pass the compiled APK path}"
OUT="${2:-benchmark-results}"
mkdir -p "$OUT"
adb wait-for-device
adb install -r "$APK"
adb shell getprop > "$OUT/device-properties.txt"
adb shell cat /proc/meminfo > "$OUT/device-memory.txt"
adb shell am force-stop "$PKG"
adb shell dumpsys batterystats --reset > "$OUT/battery-reset.txt"
adb logcat -c
adb shell am start -W -n "$PKG/com.ddownloader.app.MainActivity" > "$OUT/cold-launch.txt"
sleep 10
adb shell pidof "$PKG" > "$OUT/pid.txt"
adb shell dumpsys meminfo "$PKG" > "$OUT/memory-idle.txt"
adb shell dumpsys gfxinfo "$PKG" > "$OUT/graphics.txt"
adb shell dumpsys battery > "$OUT/battery-state.txt"
adb shell dumpsys batterystats "$PKG" > "$OUT/battery-stats.txt"
adb logcat -d -s AndroidRuntime:E > "$OUT/runtime-errors.txt"
adb shell screencap -p /sdcard/dd-smoke.png
adb pull /sdcard/dd-smoke.png "$OUT/launch.png"
if grep -q 'FATAL EXCEPTION' "$OUT/runtime-errors.txt"; then exit 1; fi
echo "Launch smoke test passed; memory and graphics snapshots collected. Battery and throughput require controlled workload measurements."
