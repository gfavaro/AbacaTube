# Changelog

All notable changes to this project will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [Unreleased]

### Changed
- **TV navigation pass (1.2.1)**: kid home starts focused on the first card
  and Back from a show returns focus/scroll to the same card; the Séries
  shelf moved up right after Continue watching. Parent catalog gained a
  name filter for categories/series, the whole series card adds/removes
  with OK, and focus returns to the opened category. Series page lands on
  the first episode, PIN keypad starts focused and accepts remote number
  keys, parent dashboard starts on "Séries do servidor", and the main
  parent/series labels are now in Portuguese

### Changed
- **Rebranded to AbacaTube**: app name, sign-in and About screens, this
  repository, and now its own application id / package name
  (`io.github.gfavaro.abacatube`). AbacaTube is a fork of YouTubeWhitelist
  by Péter Dégi (GPLv3), credited in the About screen. The new id installs
  clean, side by side with the old app; profiles, PIN, whitelists, and
  credentials do not migrate automatically
- About screen now shows the real installed version, links to the AbacaTube
  repository, and credits the upstream project and author

### Added
- **TV kiosk sync**: the app pulls the allowlist (profiles, YouTube channels, curated
  playlists such as Retro Kids) from the home server at launch in TV mode, with a Leanback
  launcher entry for Android TV
- **Curated shows on kid home**: Pi-synced playlists appear as one card per show; the show
  page has a hero header, episode list, shuffle toggle and watched marks
- **Playback options**: autoplay-next toggle, explicit play queue, shuffle episodes,
  random-show card, up-next card with countdown, continue-watching row
- **Xtream series source (sideload flavor only)**: parent can connect an Xtream Codes server
  and whitelist series for the kids; kid home gets a Series section with an ExoPlayer player.
  Store builds exclude the Xtream and Media3 code entirely
- **Local-only sign-in** so TVs without a browser can onboard

### Fixed
- **Next-video playback**: switching videos (autoplay, next/previous, up-next list) now
  creates a fresh player view per video instead of reusing a destroyed one
- **Xtream cleartext regression**: series failed to load once the TV allowlist added a
  network security config; the sideload flavor now overrides that config
- **Home screen jank**: curated-playlist grouping runs off the main thread with precompiled
  patterns, resolved titles are cached in one batch, and failed title lookups are remembered
  instead of retried on every home visit

## [1.1.0] - 2026-02-11

### Added
- **Hybrid API Strategy**: oEmbed + RSS free endpoints reduce YouTube API quota usage by ~95%
- **Invidious Fallback**: Automatic failover to Invidious instances when YouTube API is unavailable
- **Built-in API Key**: F-Droid builds now work out of the box without `local.properties`
- **Channel Lazy Loading**: Infinite scroll for channel videos (50 per page, Room cache as single source of truth)
- **In-Channel Search**: Search within cached channel videos (Room SQL LIKE, 0 API quota)
- **Channel Video Cache**: New `CachedChannelVideoEntity` with Room DB persistence

### Changed
- **Kid Search**: Now local-only (Room DB) — removed YouTube Search API dependency (0 quota vs 100-300 units/query)
- **Network Architecture**: `HybridYouTubeRepositoryImpl` replaces direct YouTube API calls with fallback chain
- **Room Database**: Version 2 → 3 (5 entities, fallbackToDestructiveMigration)
- **OkHttp**: Dual client setup — `@PlainOkHttp` (oEmbed/RSS) and `@YouTubeApiOkHttp` (YouTube API with key)

### Security
- XXE protection in RSS feed parser (6 security features disabled in DocumentBuilderFactory)
- ProGuard rules for oEmbed + Invidious DTOs

## [1.0.0] - 2026-02-09

### Added
- **Parent Mode**: Full YouTube browsing via WebView with whitelist management
- **Kid Mode**: Clean, distraction-free interface showing only whitelisted content
- **PIN Protection**: Secure parent mode access with PIN code and brute-force protection
- **Multiple Profiles**: Create separate kid profiles with individual whitelists
- **Whitelist Management**: Add YouTube channels, videos, and playlists to per-profile whitelists
- **YouTube URL Parsing**: Automatic detection of channels, videos, and playlists from URLs
- **YouTube Data API Integration**: Channel/video/playlist metadata fetching via YouTube Data API v3
- **Daily Time Limits**: Per-profile configurable daily watch time limits (15-180 minutes)
- **Sleep Mode**: Timer-based playback (15/30/45/60 min) with gradual volume fade-out
- **Watch Statistics**: Daily, weekly, and monthly watch time tracking with visual charts
- **Kiosk Mode**: Android screen pinning to keep kids inside the app
- **Search**: In-app search within whitelisted content with debounced results
- **Playlist Support**: Full playlist browsing with video list from YouTube API
- **Export/Import**: JSON-based backup and restore of profiles and whitelists
- **About Screen**: App info, license (GPLv3), GitHub link, Ko-fi donation support
- **WebView OAuth 2.0**: F-Droid compatible Google Sign-In (no Google Play Services SDK)
- **Image Loading**: Coil-based thumbnail loading with disk and memory caching
- **Room Database**: Local SQLite storage with composite indices for performance
- **Material Design 3**: Modern Android UI with Jetpack Compose
