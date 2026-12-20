# MPVRB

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
- Subtitles: track select, second subtitle, delay, size/position/color/outline/bold/italic, ASS override modes, load file, **Wyzie Subs search** (free key, title lookup with season/episode for series), site subtitles from yt-dlp
- Playback: speed 0.1x-4x, A-B loop (mpv native), loop file, frame step both ways, chapters, precise seek, configurable skip step, auto-next queue, sleep timer (minutes or end of video), 2x speed on long-press, horizontal swipe scrub, brightness/volume swipe, double-tap seek, lock controls, picture-in-picture, rotate
- mpv tools: live stats overlay, full media info, screenshots (with or without subtitles, saved to Pictures/VidHub), console for any mpv command, live log, mpv.conf editor, "Save as defaults" buttons
- Material You or custom accent, light/dark/AMOLED, glass UI in the library and sheets

## Build
1. Open the folder in Android Studio and let Gradle sync.
2. Run on a phone (Android 8.0+). The first yt-dlp use unpacks its Python runtime, which takes a few seconds.
3. From a terminal, `./gradlew assembleDebug` builds a debug APK and `./gradlew assembleRelease` the release APK (the wrapper is in the repo).

## Player chrome
The player overlay is deliberately flat, in the style of VLC and mpv: soft black gradients at the top and bottom edges, 36 dp icons, a 3 dp seek bar, and a single row of tools (lock, speed, aspect, A-B loop, screenshot, rotate). The lock button moved into that row.

## Playback troubleshooting
- The decoder choice in the Playback sheet has three options: **Hardware (copy)**, the default and the
  safest; **Software**; and **Hardware (direct)**, the fastest but able to show a black picture on
  some phones. mpv reports the decoder actually in use underneath the choice.
- If a file loads with sound but no picture, the app waits 2.5 s, switches to software decoding,
  seeks back to where you were and says so. If there is still no picture, the error panel lists the
  matching lines from mpv's own log.
- mpv writes its log to the app cache, so Console > Log shows the tail even when the in-app buffer
  is empty, and Copy log copies the last 400 lines.
- The seek handle stays where you drop it until playback actually arrives there, instead of jumping
  back for a moment.

## Subtitles
Search needs a free Wyzie Subs key: open sub.wyzie.io/redeem, get a key (1,000 requests a day) and paste it in Settings, or straight from the search sheet. Titles are looked up through Stremio's public Cinemeta catalog, because Wyzie works from an IMDb id; series then ask for season and episode.

## Which app is which
This branch is the **libmpv variant**. It installs as `com.rahul.vidhub.mpv` with the launcher name
"MPVRB", so it sits next to the Media3 build (`com.rahul.vidhub`, branch `main`) on the same
phone. Both are signed with the same key but they are separate apps with separate watch history.
Because this branch kept its package id, each release here installs over the previous one.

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
- [libmpv](https://github.com/mpv-player/mpv) via `dev.jdtech.mpv:libmpv` `0.1.4` (the mpv-android
  JNI library, static `MPVLib` API). mpv and its FFmpeg build are GPL-2.0-or-later by default.
  The source's `io.github.abdallahmehiz:mpv-android-lib` is not used: 0.2.x on Maven Central
  publishes no Android artifact at all, and 0.1.x ships the instance-based `is.xyz.mpv.MPV` API,
  not `MPVLib`.
- [youtubedl-android](https://github.com/yausername/youtubedl-android) `0.18.1` (GPL-3.0),
  including its FFmpeg build.
- Wyzie Subs (`sub.wyzie.io`) for subtitle search, and Stremio's Cinemeta catalog for the IMDb id
  lookup. Both are called over HTTPS with the user's own key.
- [NextLib](https://github.com/anilbeesetti/nextlib) is **not** used on this branch: the FFmpeg
  decoders come from libmpv itself, not from Media3.

## Release naming
Releases step up by one each time: `v1`, `v1.1`, `v1.2`, `v1.3`, `v1.4`, `v1.5` and so on, no other words. The
app's `versionName` matches the tag and `versionCode` goes up by one each time.
