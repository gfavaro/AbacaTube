# AbacaTube

A free, open-source Android app for phones and Android TV that lets parents
whitelist specific YouTube channels, videos, and playlists. Kids only see
what's approved — nothing else.

AbacaTube is a fork of
[YouTubeWhitelist](https://github.com/degipe/YouTubeWhitelist) by
[Péter Dégi](https://github.com/degipe), extended for family TV use:
TV kiosk sync from a home allowlist server, curated shows grouped on the
kid home screen, and an optional sideload-only series source.
All credit for the original app goes to the upstream author; this fork
keeps the same GPLv3 license.

## Features

- **Parent Mode** — Browse YouTube freely, add channels/videos/playlists to your kid's whitelist
- **Kid Mode** — Kids only see whitelisted content in a clean, distraction-free interface
- **TV Kiosk Mode** — Leanback launcher entry for Android TV; the app can pull
  the allowlist (profiles, channels, curated playlists) from a home server at launch
- **Curated Shows** — Synced playlists appear as one card per show, with a show
  page, episode list, shuffle, autoplay-next, continue watching, and watched marks
- **PIN Protection** — Parent mode is locked behind a secure PIN
- **Multiple Profiles** — Create separate whitelists for each child
- **Daily Time Limits** — Set per-profile daily watch time limits
- **Sleep Mode** — Timer-based playback with gradual volume fade-out for bedtime
- **Watch Statistics** — Track daily, weekly, and monthly watch time per profile
- **Kiosk Mode** — Screen pinning keeps kids inside the app
- **Export / Import** — Backup and restore profiles and whitelists as JSON
- **Search** — Kids can search within their whitelisted content
- **Playlist Support** — Whitelist entire playlists with automatic video listing
- **Local-Only Sign-In** — TVs without a browser can onboard without a Google account
- **100% Client-Side** — No backend server required; your data stays on your device
- **No Ads, No Tracking** — Completely free and open source

## Building

### Prerequisites

- JDK 17 + Android SDK (or Android Studio)
- Optional: a YouTube Data API v3 key from
  [Google Cloud Console](https://console.cloud.google.com/).
  Without one, the app falls back to RSS/oEmbed/Invidious sources.

### Setup

1. Clone the repository:
   ```bash
   git clone https://github.com/gfavaro/AbacaTube.git
   cd AbacaTube
   ```

2. Create `local.properties` in the project root with your SDK path and any
   optional keys:
   ```properties
   sdk.dir=/path/to/android/sdk
   # Optional: YouTube Data API v3 key
   YOUTUBE_API_KEY=
   # Optional: TV mode allowlist JSON served from your home network
   TV_LIST_URL=
   # Optional: Google OAuth client for sign-in (see GOOGLE_SETUP.md)
   GOOGLE_CLIENT_ID=
   GOOGLE_CLIENT_SECRET=
   # Optional: release signing (see app/build.gradle.kts)
   RELEASE_KEYSTORE_PATH=
   RELEASE_KEYSTORE_PASSWORD=
   RELEASE_KEY_ALIAS=
   ```
   `local.properties` is git-ignored — never commit real keys or passwords.

3. Build the project:
   ```bash
   ./gradlew assembleStoreDebug
   ./gradlew test
   ```

### Build flavors

| Flavor | Use | Command |
|--------|-----|---------|
| `store` | Regular builds. No Xtream code, no cleartext HTTP. | `./gradlew assembleStoreRelease` |
| `sideload` | Personal builds only. Adds an optional "Series source" that plays series from an Xtream Codes server you supply yourself (application id suffix `.sideload`). | `./gradlew assembleSideloadDebug` |

Do not publish `sideload` builds. If you submit the `store` flavor anywhere
(e.g. F-Droid), its build recipe must use `gradle: store`.

For detailed Google Cloud Console setup instructions (OAuth client, API key
restrictions), see [GOOGLE_SETUP.md](GOOGLE_SETUP.md).

### A note on the application id

AbacaTube deliberately keeps the upstream application id
(`io.github.degipe.youtubewhitelist`, plus `.sideload` / `.debug` suffixes)
and Kotlin package name. Changing the application id would make Android
treat AbacaTube as a brand-new app: existing installs could not upgrade in
place and would lose profiles, PIN, whitelists, and saved credentials.
The visible name is AbacaTube; the id stays for upgrade continuity.

## Tech Stack

- Kotlin + Jetpack Compose
- Material Design 3
- MVVM + Clean Architecture (multi-module)
- Hilt (DI), Room (database), Retrofit (network)
- YouTube Data API v3 + IFrame Player API
- Media3/ExoPlayer (sideload flavor only)

## License

This project is licensed under the **GNU General Public License v3.0** —
see the [LICENSE](LICENSE) file for details. AbacaTube is a modified
version of YouTubeWhitelist; the upstream project and its author are
credited above and in the app's About screen.

## Support Development

AbacaTube stands on Péter Dégi's work. If you find this app useful,
consider supporting the upstream author:

<a href='https://ko-fi.com/peterdegi' target='_blank'><img height='36' style='border:0px;height:36px;' src='https://storage.ko-fi.com/cdn/kofi6.png?v=6' border='0' alt='Buy Me a Coffee at ko-fi.com' /></a>
