# VidHub

Material 3 video player for Android. Kotlin, Jetpack Compose, **libmpv** (the mpv engine), **yt-dlp**, Room.

## Features
- Every video on the device in one screen (MediaStore), with thumbnails, search, sort, folder chips; the visible list becomes the play queue
- Grid / list layouts, "Continue watching", watched badge and progress bar
- Three-dots menu: play / resume / from start, watched toggle, share, rename, **delete**, copy path, reset progress, media info
- Watch progress saved (Room), resumes where you stopped (also for streamed links)
- **Play from link / search**: paste a YouTube (or any yt-dlp supported site) page, a playlist, a direct file, HLS or DASH. Type words instead of a link to search YouTube.
- **yt-dlp**: quality cap (or best), H.264 preference, separate audio+video streams joined by mpv, site subtitles, chapters, playlists/search results, in-app "Update yt-dlp"
- **mpv engine**: hardware decoding (MediaCodec) with software fallback, nearly every container/codec, ASS subtitles
- Video: brightness / contrast / saturation / gamma / hue, aspect (fit, crop, stretch, 16:9, 4:3, 21:9, 1:1), zoom, pan, rotate, mirror/flip, scalers (lanczos, ewa_lanczossharp...), debanding, deinterlace, interpolation, video sync, frame dropping, HDR tone mapping, output levels, GLSL shader files (Anime4K etc.), quality presets
- Audio: track select, external audio, volume boost to 200%, delay, pitch correction, channel layout, presets (bass, treble, voice, night mode, normalize) and a 5-band equalizer
- Subtitles: track select, second subtitle, delay, size/position/color/outline/bold/italic, ASS override modes, load file, OpenSubtitles search, site subtitles from yt-dlp
- Playback: speed 0.1x-4x, A-B loop (mpv native), loop file, frame step both ways, chapters, precise seek, configurable skip step, auto-next queue, sleep timer (minutes or end of video), 2x speed on long-press, horizontal swipe scrub, brightness/volume swipe, double-tap seek, lock controls, picture-in-picture, rotate
- mpv tools: live stats overlay, full media info, screenshots (with or without subtitles, saved to Pictures/VidHub), console for any mpv command, live log, mpv.conf editor, "Save as defaults" buttons
- Material You or custom accent, light/dark/AMOLED, glass UI with opacity and blur

## Build
1. Open the folder in Android Studio and let Gradle sync (it creates the wrapper on first sync).
2. Run on a phone (Android 8.0+). The first yt-dlp use unpacks its Python runtime, which takes a few seconds.

## Things to verify on first sync (nothing has been compiled yet)
- libmpv comes from `io.github.abdallahmehiz:mpv-android-lib:0.2.2` and is imported as ``is`.xyz.mpv.MPVLib``. All libmpv calls are in `mpv/MpvEngine.kt`. If the package or an observer signature differs in that AAR, that is the only file to adjust. Alternative artifact: `dev.jdtech.mpv:libmpv`.
- The mpv option values in `MpvEngine.start()` (vo=gpu, gpu-context=android, hwdec=mediacodec...) follow upstream mpv-android from memory. If you only get a black screen, check the Log tab in Console and `hwdec`/`vo` first.
- yt-dlp comes from `io.github.junkfood02.youtubedl-android` 0.18.1 (`com.yausername.*` packages).
- Mirror/Flip use mpv video filters, which need software decoding or MediaCodec copy.

## Notes
- Licence: youtubedl-android and libmpv are GPL/LGPL-licensed. If you distribute the APK, publish the app under GPL-3.0 as well.
- APK size grows a lot (mpv, FFmpeg and a Python runtime for each CPU type). Remove unused ABIs in `app/build.gradle.kts`.
- Glass: mpv draws on its own surface, so panels over the video use tint, sheen and edge light but cannot blur the live picture. The library and sheets still blur (Android 12+).
- YouTube changes its protection often. When a link stops working, use Stream quality and info > Update yt-dlp.
- Not included: downloading videos for offline use, background audio playback with a notification, Chromecast.

## Which app is which
This branch is the **libmpv variant**. It installs as `com.rahul.vidhub.mpv` with the launcher name
"VidHub mpv", so it sits next to the Media3 build (`com.rahul.vidhub`, branch `main`) on the same
phone. Both are signed with the same key but they are separate apps with separate watch history.

## Releases and CI
`.github/workflows/build.yml` builds on every push to `main` and on `v*` tags:

- **build** - `assembleRelease` and `assembleDebug`. The release APK contains arm64-v8a and
  armeabi-v7a only, because libmpv, FFmpeg and yt-dlp's Python runtime are large per ABI; the
  debug APK keeps all four. Debug installs as `com.rahul.vidhub.mpv.debug`. The release APK is
  signed with the keystore in the repository secrets (`VIDHUB_KEYSTORE_BASE64`,
  `VIDHUB_STORE_PASSWORD`, `VIDHUB_KEY_ALIAS`, `VIDHUB_KEY_PASSWORD`).
- **emulator** - installs the debug APK on an Android 10 (API 29) emulator and checks it opens,
  plays the sample clip and does not crash. Skipped when the repository variable
  `VIDHUB_SKIP_EMULATOR` is `true`.
- **release** - on a `v*` tag, publishes the signed APK (and the debug APK) as a GitHub release.

## Third-party
- [libmpv](https://github.com/mpv-player/mpv) via `dev.jdtech.mpv:libmpv` (mpv-android JNI
  library, GPL/LGPL). mpv and its FFmpeg build are GPL-2.0-or-later by default.
- [youtubedl-android](https://github.com/yausername/youtubedl-android) `0.18.1` (GPL-3.0),
  including its FFmpeg build.
- [NextLib](https://github.com/anilbeesetti/nextlib) is **not** used on this branch: the FFmpeg
  decoders come from libmpv itself, not from Media3.

## Release naming
Releases step up by one each time: `v1`, `v1.1`, `v1.2`, `v1.3` and so on, no other words. The
app's `versionName` matches the tag and `versionCode` goes up by one each time.
