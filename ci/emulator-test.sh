#!/usr/bin/env bash
# Installs VidHub on the running emulator, puts one video in its storage,
# launches it and keeps a screenshot plus the log as evidence.
set -uo pipefail

PKG=com.rahul.vidhub
APK=${APK:-apks/release/app-release.apk}
OUT=${OUT:-emulator-evidence}
mkdir -p "$OUT"

echo "== device"
adb shell getprop ro.build.version.release | tee "$OUT/device.txt"
adb shell getprop ro.build.version.sdk | tee -a "$OUT/device.txt"
adb shell getprop ro.product.cpu.abi | tee -a "$OUT/device.txt"

echo "== install"
adb install -r "$APK" 2>&1 | tee "$OUT/install.txt"

echo "== sample video into the emulator's Movies folder"
adb push ci/vidhub-sample.mp4 /sdcard/Movies/VidHub_sample.mp4 2>&1 | tee "$OUT/push.txt"
adb shell am broadcast -a android.intent.action.MEDIA_SCANNER_SCAN_FILE \
  -d file:///sdcard/Movies/VidHub_sample.mp4 2>&1 | tee -a "$OUT/push.txt"
sleep 4
adb shell content query --uri content://media/external/video/media \
  --projection _display_name:duration 2>&1 | tee "$OUT/mediastore.txt"

echo "== grant media permission so the library loads without a dialog"
adb shell pm grant "$PKG" android.permission.READ_MEDIA_VIDEO 2>&1 | tee "$OUT/permission.txt" || true

echo "== launch"
adb logcat -c
adb shell am start -W -n "$PKG/.MainActivity" 2>&1 | tee "$OUT/launch.txt"
sleep 15

echo "== state"
adb shell pidof "$PKG" | tee "$OUT/pid.txt"
adb shell dumpsys activity activities 2>/dev/null | grep -E "mResumedActivity|topResumedActivity" | head -3 | tee "$OUT/top-activity.txt"

echo "== screenshot"
adb exec-out screencap -p > "$OUT/library.png"
ls -l "$OUT/library.png"

echo "== log"
adb logcat -d > "$OUT/logcat.txt"
grep -E "AndroidRuntime|FATAL|$PKG" "$OUT/logcat.txt" | tail -40 | tee "$OUT/app-log-tail.txt"

echo "== crash check"
if grep -qE "FATAL EXCEPTION|ANR in $PKG" "$OUT/logcat.txt"; then
  echo "CRASH: the app died on launch"
  exit 1
fi
if [ ! -s "$OUT/pid.txt" ]; then
  echo "CRASH: the app process is not running after launch"
  exit 1
fi
if [ ! -s "$OUT/library.png" ]; then
  echo "No screenshot was captured"
  exit 1
fi
echo "OK: app is running with no crash in the log"
