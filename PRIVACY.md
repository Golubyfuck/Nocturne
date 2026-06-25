# Nocturne — Privacy Policy

_Last updated: 2026-06-25._

Nocturne is a local-first Android music player. It is built and maintained by a single
developer with no commercial backing.

## Data we collect

**None on our servers.** Nocturne does not operate any backend service, does not track
users, does not show ads, and contains no third-party analytics, attribution, or
advertising SDKs.

## Data stored on your device

The following lives only in your phone's per-app private storage and is never transmitted:

- Your music library index (built from Android's MediaStore).
- Your playlists, liked tracks, listening stats, custom EQ presets, theme and language
  preferences.
- Cached album covers, artist photos, lyrics, and genre tags when you've opted into "online
  enrichment" in the Account tab.
- A local profile name and (optionally) avatar image you select from your gallery.

You can erase all of the above at any time from **Account → Data → Clear all**, or by
uninstalling the app.

## Network requests

Nocturne talks to three open services and only when you've enabled enrichment:

| Service | Purpose | What we send |
| --- | --- | --- |
| `api.deezer.com` | Cover art, artist photos, genre tags. | Artist + album names (text), no identifiers. |
| `en.wikipedia.org` | Artist bios, album descriptions. | Artist + album names. |
| `lrclib.net` | Synced lyrics. | Track title + artist + duration. |

All requests are anonymous HTTPS. Nocturne does not include user IDs, device IDs, or any
account information in those requests.

If you use **Listen with me**, the app opens a local TCP socket on port 7777 to a peer you
explicitly choose. No remote server is involved.

## Permissions

| Permission | Why we ask |
| --- | --- |
| Music access (`READ_MEDIA_AUDIO`) | List your tracks. |
| Internet | Optional enrichment. |
| Bluetooth (read codec) | Show active Bluetooth codec on the Sound tab. |
| Vibrate | Tactile haptics. |
| Foreground service + notifications | Keep music playing in background. |
| Wi-Fi state + nearby devices | "Listen with me" hotspot. |

## Crash reports

If the app crashes, the next launch shows a banner with the stack trace. Reports are sent
**only when you tap "Send"** — that opens your own email client pre-filled with the trace
addressed to `customerserviceatarc@gmail.com`. Nothing is sent automatically.

## Children

Nocturne is not directed at children under 13 and does not knowingly collect their data.

## Changes

If this policy changes we will update the `Last updated` date and ship the new text in the
next app release.

## Contact

Email: `customerserviceatarc@gmail.com`
