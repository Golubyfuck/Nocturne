# Nocturne (Android)

A native, audiophile music player for Android — a black, liquid-glass take on a local-library player,
with a per-ear hearing compensator as its headline feature.

## Features

- **Local library** — browse by **List** (all songs), **Albums**, **Artists**, and **Genres** (drill-down),
  with an animated now-playing indicator on the current track.
- **Per-ear hearing compensator** — per-channel EQ that boosts your specific dB-of-loss per ear
  (half-gain rule, clamped + limited), injected straight into the audio pipeline.
- **Equalizer** — preamp + graphic bands, all live.
- **Now Playing** — blurred album-art backdrop, gapless playback, queue model, shuffle/repeat.
- **Synced lyrics** — line-level timed lyrics from [LRCLIB](https://lrclib.net) with click-to-seek and
  a plain-text fallback.
- **Artist & album pages** — photo (Deezer) + bio/description (Wikipedia), cached locally for offline use;
  missing covers are fetched automatically.
- **Apple-style animations** throughout (sine easing).

## Tech

- Kotlin + Jetpack Compose (Material 3)
- Media3 / ExoPlayer with a custom `BaseAudioProcessor` (per-channel biquad EQ + hearing compensation)
- Coil (images), MediaStore (library), keyless metadata: LRCLIB, Wikipedia, Deezer
- minSdk 26, compileSdk 35

## Build

This project uses a standalone Gradle 8.9 + JDK 17 toolchain (see `build.ps1`). The debug APK lands at
`app/build/outputs/apk/debug/app-debug.apk`.

```powershell
./build.ps1
```
