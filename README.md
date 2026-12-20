# VidHub

Material 3 video player for Android. Kotlin, Jetpack Compose, Media3 (ExoPlayer), Room.

## Features
- Every video on the device in one screen (MediaStore), with thumbnails, search, sort, folder filter chips
- Grid / list layouts, "Continue watching" row, watched badge and progress bar on each card
- Three-dots menu: play / resume / play from start, watched toggle, share, rename, delete, copy path, reset progress, media info (codecs and tracks)
- Watch progress saved automatically (Room); resumes where you stopped
- **Play from link**: paste a direct video URL (MP4/MKV/WebM) or HLS (.m3u8) / DASH (.mpd) stream, with recent links
- Player uses the same `VidHubTheme` as the library (Material You or custom accent color, light/dark/AMOLED)
- Glass UI: real backdrop blur over the video and the library, with adjustable opacity and blur, edge light, and a live preview in Settings
- mpv-style tools: live stats overlay (codec, decoder hardware/software, fps, dropped frames, bitrate, color), full media info sheet, A-B loop, screenshot, brightness/contrast/saturation, speed 0.25x-4x, subtitle size
- Gestures: tap to show controls, double-tap to seek 10 s, drag left side for brightness, right side for volume
- FFmpeg fallback decoders (NextLib): DTS, TrueHD, AC3/E-AC3, FLAC, Opus, and H.264/HEVC/VP9/AV1 in software when the phone can't decode them
- Audio track and subtitle track selection, playback speed, fit/crop/stretch, rotate
- Subtitle downloader (OpenSubtitles.com), plus load a subtitle file from the device

## Build
1. Open the folder in Android Studio (Otter or newer) and let it sync.
2. Run on a device or emulator (Android 8.0+).
3. From a terminal, `./gradlew assembleDebug` builds a debug APK and `./gradlew assembleRelease` the release APK (the wrapper is in the repo).

## Subtitles setup
Create a free account at opensubtitles.com, add an API consumer in your profile to get an API key,
then enter key, username and password in Settings (or the first time you search in the player).

## Notes
- Glass blur needs Android 12+. Older phones get tint and edge light only.
- Not implemented (Media3 can't do them): subtitle/audio delay, shaders, full ASS styling, chapters. These need libmpv.
- FFmpeg decoders come from the NextLib package (io.github.anilbeesetti:nextlib-media3ext). It must keep the same Media3 version number as the other media3 dependencies. Check NextLib's license (FFmpeg is LGPL) before distributing the app.
- Containers like AVI, WMV and RealMedia are still limited by Media3's own extractors; FFmpeg only adds decoders.
- Page links (YouTube etc.) are not direct video files and will not play.
- `ci/vidhub-sample.mp4` is a 6-second generated test clip used only by the emulator job.

## Releases and CI
`.github/workflows/build.yml` builds on every push to `main`:

- **build** - `assembleRelease` and `assembleDebug`. The release APK contains arm64-v8a and
  armeabi-v7a only (phones, about 40 MB); the debug APK keeps all four ABIs and installs as
  `com.rahul.vidhub.debug`, so it never clashes with the release app. The release APK is signed
  with the keystore held in the repository secrets (`VIDHUB_KEYSTORE_BASE64`,
  `VIDHUB_STORE_PASSWORD`, `VIDHUB_KEY_ALIAS`, `VIDHUB_KEY_PASSWORD`), so every release updates
  the same installed app.
- **emulator** - installs the debug APK on an Android 10 (API 29) emulator, puts one sample video
  in its storage, launches the app, opens the player on that video, takes screenshots and fails
  the run if the app crashes. Skipped when the repository variable `VIDHUB_SKIP_EMULATOR` is
  `true`.
- **release** - on a `v*` tag, publishes the signed APK (and the debug APK) as a GitHub release.

Without the signing secrets the release APK is built unsigned; nothing else changes.

## Third-party
- [NextLib](https://github.com/anilbeesetti/nextlib) `nextlib-media3ext` (GPL-3.0) for the FFmpeg
  decoders and extractors used through Media3.

## Release naming
Releases step up by one each time: `v1`, `v1.1`, `v1.2`, `v1.3` and so on, no other words.
`v1.0` and `v1.1` are already published and stay as they are so their download links keep
working. The app's `versionName` matches the tag and `versionCode` goes up by one each time.
