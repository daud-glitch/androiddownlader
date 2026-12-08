#!/usr/bin/env bash
set -euo pipefail
PKG=tech.ddowloader.www
APK="${1:?Pass the compiled APK path}"
OUT="${2:-benchmark-results}"
mkdir -p "$OUT"
adb wait-for-device
adb install -r "$APK"
adb shell getprop ro.product.model > "$OUT/device-model.txt"
adb shell getprop ro.build.version.sdk > "$OUT/device-api.txt"
adb shell cat /proc/meminfo > "$OUT/device-memory.txt"
adb shell am force-stop "$PKG"
adb shell dumpsys batterystats "$PKG" > "$OUT/battery-before.txt"
START="$(adb shell date +%s | tr -d '\r')"
adb shell am start -W -n "$PKG/com.ddownloader.app.MainActivity" > "$OUT/cold-launch.txt"
sleep 10
adb shell pidof "$PKG" > "$OUT/pid.txt"
adb shell dumpsys meminfo "$PKG" > "$OUT/memory-idle.txt"
adb shell dumpsys gfxinfo "$PKG" > "$OUT/graphics.txt"
adb shell dumpsys battery > "$OUT/battery-state.txt"
adb shell dumpsys batterystats "$PKG" > "$OUT/battery-stats.txt"
adb logcat -d -v epoch -s AndroidRuntime:E | awk -v start="$START" '$1+0 >= start' > "$OUT/runtime-errors.txt"
adb exec-out screencap -p > "$OUT/launch.png"
adb shell top -b -n 3 -d 1 > "$OUT/cpu-samples.txt"
if grep -q 'FATAL EXCEPTION' "$OUT/runtime-errors.txt"; then exit 1; fi
echo "Launch smoke test passed; memory and graphics snapshots collected. Battery and throughput require controlled workload measurements."
