# Vodhuk

Vodhuk (Belarusian «водгук», echo) — formerly SD_Sound.

Android audio player for audiobooks, podcasts and music, with bookmarks.

- Folders and files are opened through the system picker (no storage permission).
- Remembers the position in every file; bookmarks with title and note.
- Speed 0.5–3×, ±10/30 s, sleep timer with fade-out, end-of-track timer.
- Background playback, lock screen and headset controls (Media3).
- Languages: English, Беларуская, Deutsch, Español, Lietuvių, Polski, Русский, Українська. Light and dark themes.
- In-app updates from GitHub Releases of this repository.

## Install

Download the latest `Vodhuk-*.apk` from [Releases](https://github.com/sanddogfx/SD_Sound/releases/latest)
and open it on the phone. Later updates: Settings → Check for updates.

## Structure

- `core/` – pure Kotlin logic (positions, bookmarks, library, settings, sleep timer, update check).
  No Android dependencies, so it can move to Kotlin Multiplatform for iOS later.
- `app/` – Android app: Jetpack Compose UI, Media3 playback service, SAF folder browsing, updater.

## CI

Every push builds the APK and renders screenshots of the main screens (light and dark, Robolectric + Roborazzi).
Pushes to `main` publish a signed release `v0.1.<build>`; the app updates itself from it.
