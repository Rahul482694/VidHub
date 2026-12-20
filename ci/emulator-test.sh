#!/usr/bin/env bash
# Installs VidHub on the running emulator, puts one video in its storage,
# launches it and keeps a screenshot plus the log as evidence.
set -uo pipefail

PKG=${PKG:-com.rahul.vidhub.mpv.debug}
APK=${APK:-apks/debug/app-debug.apk}
OUT=${OUT:-emulator-evidence}
mkdir -p "$OUT"

echo "== device"
adb shell getprop ro.build.version.release | tee "$OUT/device.txt"
adb shell getprop ro.build.version.sdk | tee -a "$OUT/device.txt"
adb shell getprop ro.product.cpu.abi | tee -a "$OUT/device.txt"

# The launcher likes to throw an "isn't responding" dialog while the emulator is
# still settling after boot; that dialog would sit on top of our screenshot.
adb shell input keyevent KEYCODE_WAKEUP >/dev/null 2>&1
adb shell wm dismiss-keyguard >/dev/null 2>&1
sleep 10

echo "== install"
echo "APK: $APK  package: $PKG" | tee "$OUT/install.txt"
adb install -r "$APK" 2>&1 | tee -a "$OUT/install.txt"
adb shell pm list packages | grep vidhub | tee -a "$OUT/install.txt"

echo "== sample video into the emulator's Movies folder"
adb push ci/vidhub-sample.mp4 /sdcard/Movies/VidHub_sample.mp4 2>&1 | tee "$OUT/push.txt"
adb shell am broadcast -a android.intent.action.MEDIA_SCANNER_SCAN_FILE \
  -d file:///sdcard/Movies/VidHub_sample.mp4 2>&1 | tee -a "$OUT/push.txt"

# Wait until MediaStore shows the row as fully indexed (is_pending = 0), otherwise
# the app cannot see it even though the shell can.
echo "== wait for the media row"
for i in $(seq 1 15); do
  adb shell content query --uri content://media/external/video/media \
    --projection _id:_display_name:is_pending:duration:_size:relative_path \
    2>&1 | tee "$OUT/mediastore.txt"
  if grep -q "is_pending=0" "$OUT/mediastore.txt"; then
    echo "row indexed"
    break
  fi
  adb shell am broadcast -a android.intent.action.MEDIA_SCANNER_SCAN_FILE \
    -d file:///sdcard/Movies/VidHub_sample.mp4 >/dev/null 2>&1
  sleep 2
done

echo "== grant media permission so the library loads without a dialog"
adb shell pm grant "$PKG" android.permission.READ_MEDIA_VIDEO 2>&1 | tee "$OUT/permission.txt" || true
adb shell pm grant "$PKG" android.permission.READ_EXTERNAL_STORAGE 2>&1 | tee -a "$OUT/permission.txt" || true
adb shell dumpsys package "$PKG" 2>/dev/null | grep -E "READ_MEDIA_VIDEO|READ_EXTERNAL_STORAGE" \
  | head -6 | tee -a "$OUT/permission.txt"

echo "== launch"
adb logcat -c
adb shell am start -W -n "$PKG/com.rahul.vidhub.MainActivity" 2>&1 | tee "$OUT/launch.txt"
sleep 18

echo "== state"
adb shell pidof "$PKG" | tee "$OUT/pid.txt"
adb shell dumpsys activity activities 2>/dev/null | grep -E "mResumedActivity|topResumedActivity" \
  | head -3 | tee "$OUT/top-activity.txt"

echo "== screenshot"
adb shell am broadcast -a android.intent.action.CLOSE_SYSTEM_DIALOGS >/dev/null 2>&1
adb exec-out screencap -p > "$OUT/library.png"
ls -l "$OUT/library.png"

echo "== open the player on that video"
ID=$(adb shell content query --uri content://media/external/video/media --projection _id 2>/dev/null | sed -nE 's/.*_id=([0-9]+).*/\1/p' | head -1)
echo "media id: $ID" | tee "$OUT/player-activity.txt"
# Tap the card first; if that misses, open the video through the app's VIEW intent.
adb shell input tap 187 510 >/dev/null 2>&1
sleep 8
adb shell dumpsys activity activities 2>/dev/null | grep -E "topResumedActivity" | head -2 | tee -a "$OUT/player-activity.txt"
if ! grep -q "PlayerActivity" "$OUT/player-activity.txt" && [ -n "$ID" ]; then
  echo "tap did not open the player, starting PlayerActivity directly"
  adb shell am start -W -n "$PKG/com.rahul.vidhub.player.PlayerActivity" \
    -d "content://media/external/video/media/$ID" -t video/mp4 2>&1 | tee -a "$OUT/player-activity.txt"
  sleep 12
  adb shell dumpsys activity activities 2>/dev/null | grep -E "topResumedActivity" | head -2 | tee -a "$OUT/player-activity.txt"
fi
adb exec-out screencap -p > "$OUT/player.png"
ls -l "$OUT/player.png"
adb logcat -d > "$OUT/logcat-player.txt"
grep -iE "ffmpeg|nextlib|ExoPlayer|MediaCodec" "$OUT/logcat-player.txt" | tail -15 | tee "$OUT/decoder-log.txt"
if grep -qE "FATAL EXCEPTION" "$OUT/logcat-player.txt"; then
  echo "CRASH: the player died"
  exit 1
fi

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
