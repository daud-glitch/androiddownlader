#!/usr/bin/env bash
set -euo pipefail
APK="$(find source -path '*/outputs/apk/debug/*.apk' -print -quit)"
PKG=tech.ddowloader.www
mkdir -p visual-results
adb install --abi arm64-v8a -r "$APK" 
adb shell pm grant "$PKG" android.permission.POST_NOTIFICATIONS || true
adb shell settings put system accelerometer_rotation 0
capture(){
 local name="$1" size="$2" density="$3" rotation="$4"
 adb shell wm size "$size"
 adb shell wm density "$density"
 adb shell settings put system user_rotation "$rotation"
 adb shell am force-stop "$PKG"
 adb shell am start -W -n "$PKG/com.ddownloader.app.MainActivity" > "visual-results/$name-start.txt"
 sleep 4
 adb shell pidof "$PKG" > "visual-results/$name-pid.txt"
 adb shell uiautomator dump /sdcard/dd-ui.xml >/dev/null
 adb pull /sdcard/dd-ui.xml "visual-results/$name.xml" >/dev/null
 adb exec-out screencap -p > "visual-results/$name.png"
 grep -q 'DDownloader' "visual-results/$name.xml"
 grep -q 'Open navigation' "visual-results/$name.xml"
}
trap 'adb shell wm size reset; adb shell wm density reset; adb shell settings put system accelerometer_rotation 1' EXIT
capture phone-portrait 1080x1920 440 0
capture phone-landscape 1080x1920 440 1
capture tablet-portrait 1600x2560 240 0
capture tablet-landscape 1600x2560 240 1
adb logcat -d -s AndroidRuntime:E > visual-results/runtime-errors.txt
python3 - <<'PY'
from pathlib import Path
import struct
for p in Path('visual-results').glob('*.png'):
 b=p.read_bytes()
 assert b[:8]==b'\x89PNG\r\n\x1a\n' and len(b)>1000,p
 w,h=struct.unpack('>II',b[16:24])
 assert (w>h)==('landscape' in p.name),(p,w,h)
print('Screenshot integrity, orientation and UI smoke assertions passed')
PY
