# Nocturne

A local-first, audiophile-grade Android music player with per-ear hearing compensation,
graphic EQ, presets, themes, listening stats and a "listen with me" session feature.

Everything runs on device. No accounts, no analytics, no telemetry.

## Features

- 7-band graphic EQ + preamp + 7 built-in presets, save your own.
- Per-ear hearing compensator (half-gain rule with clipper-limiter).
- Bass + treble macro sliders, A/B compare against flat.
- Crossfade, sleep timer, headphone safety limiter, mono mix.
- Foreground playback service so music survives the activity dying.
- MediaStore content observer auto-picks up new tracks.
- Auto-fetched album covers, artist photos and genres (Deezer / Wikipedia) — opt-in.
- Cached lyrics from LRCLIB — opt-in.
- Listening stats: daily streak, top artists, top albums, year-so-far.
- Listen with me: sync playback to another phone over Wi-Fi or a local hotspot.
- Home-screen widget tinted to the current album.
- Themes (Mono / Aurora / Sunset / Midnight), accent picker, font picker.
- Russian and English UI.
- Landscape layout with side rail.
- Crash reporter with one-tap "send to developer" email.

## Building

```bash
./build.sh                # debug APK -> app/build/outputs/apk/debug/app-debug.apk
./gradlew assembleRelease # release APK (currently unsigned; add a signing config first)
```

## Permissions

| Permission | Why |
| --- | --- |
| `READ_MEDIA_AUDIO` / `READ_EXTERNAL_STORAGE` | Read your music library. |
| `INTERNET` | Optional cover / lyric / genre / artist enrichment. |
| `BLUETOOTH_CONNECT` | Read the active A2DP codec for the Audio Check tab. |
| `VIBRATE` | Tactile haptics on transport controls. |
| `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_MEDIA_PLAYBACK` | Keep audio playing in the background. |
| `POST_NOTIFICATIONS` | Foreground playback + download progress notifications. |
| `CHANGE_WIFI_STATE`, `NEARBY_WIFI_DEVICES` | "Listen with me" hotspot. |
| `MODIFY_AUDIO_SETTINGS` | Required by the audio focus / DSP plumbing. |

## Privacy

- No data leaves your device except:
  - Anonymous HTTPS requests to **Deezer**, **Wikipedia** and **LRCLIB** when online enrichment is enabled by you.
  - Crash reports — only if **you** tap "Send" on the crash banner; they're sent via your own email client to `customerserviceatarc@gmail.com`.
- No analytics, no ads, no third-party SDKs.

## License

GPL-3.0-or-later. See [`LICENSE`](LICENSE).
