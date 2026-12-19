# VidHub

Material 3 video player for Android. Kotlin, Jetpack Compose, Media3 (ExoPlayer), Room.

## Features
- Every video on the device in one screen (MediaStore), with thumbnails, search, sort, folder filter chips
- Grid / list layouts, "Continue watching" row, watched badge and progress bar on each card
- Details sheet: duration, resolution, size, format, folder, path, date added, progress
- Watch progress saved automatically (Room); resumes where you stopped
- **Play from link**: paste a direct video URL (MP4/MKV/WebM) or HLS (.m3u8) / DASH (.mpd) stream, with recent links
- Player uses the same `VidHubTheme` as the library (dynamic color, light/dark/AMOLED)
- Gestures: tap to show controls, double-tap to seek 10 s, drag left side for brightness, right side for volume
- Audio track and subtitle track selection, playback speed, fit/crop/stretch, rotate
- Subtitle downloader (OpenSubtitles.com), plus load a subtitle file from the device
- Software (FFmpeg) decoders after the hardware ones, so AC3, EAC3, DTS and TrueHD audio in MKVs plays

## Build
1. Open the folder in Android Studio (Otter or newer) and let it sync.
2. Run on a device or emulator (Android 8.0+).
3. From a terminal, `./gradlew assembleDebug` builds a debug APK; `./gradlew assembleRelease` builds the release APK.

## Releases and CI
`.github/workflows/build.yml` builds on every push to `main`:

- **build** - `assembleRelease` and `assembleDebug`. The release APK contains arm64-v8a and
  armeabi-v7a only (phones, about 30 MB); the debug APK keeps all four ABIs and installs as
  `com.rahul.vidhub.debug`, so it never clashes with the release app. The release APK is signed with the keystore
  held in the repository secrets (`VIDHUB_KEYSTORE_BASE64`, `VIDHUB_STORE_PASSWORD`,
  `VIDHUB_KEY_ALIAS`, `VIDHUB_KEY_PASSWORD`), so every release updates the same installed app.
- **emulator** - installs the debug APK (same code, and the only build with x86_64 libs) on an
  Android 10 (API 29) emulator, puts one sample video in its storage, launches the app, opens the
  player on that video, takes screenshots and fails the run if the app crashes. The screenshots
  and logs are uploaded as the `emulator-evidence` artifact.
- **release** - on a `v*` tag, publishes the signed APK (and the debug APK) as a GitHub release.

Without the signing secrets the release APK is built unsigned; nothing else changes.

## Third-party
- [NextLib](https://github.com/anilbeesetti/nextlib) `nextlib-media3ext` (GPL-3.0) for the FFmpeg
  decoders and extractors used through Media3.

## Release naming
Releases are numbered with plain integers in order: `v3`, `v4`, `v5`. No decimals and no other
words. `v1.0` and `v1.1` were published before this rule and stay as they are so their download
links keep working; the next release is `v3`. The app's `versionName` matches the tag and
`versionCode` goes up by one each time.

## Subtitles setup
Create a free account at opensubtitles.com, add an API consumer in your profile to get an API key,
then enter key, username and password in Settings (or the first time you search in the player).

## Notes
- Page links (YouTube etc.) are not direct video files and will not play.
- `ci/vidhub-sample.mp4` is a 6-second generated test clip used only by the emulator job.
