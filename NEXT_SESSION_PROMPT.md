# Next Session Starting Prompt

Updated 2026-12-13. Read this file and the git log for context. **Push is blocked**:
`main` is 16 commits ahead of `origin/main` (the 15 from 2026-12-12 plus `baebbd8`),
but pushing fails with 403 — the machine's GitHub token belongs to account `gfavaro`
while the repo is owned by `degipe`. Fix by adding `gfavaro` as a collaborator on
`degipe/YouTubeWhitelist`, or by authenticating as `degipe` (`gh auth login`), then
run `git push origin main` (fast-forward). CLAUDE.md session logs still end at
Session 24 (2026-02-12); the December work below is recorded in git history and in
CHANGELOG.md under [Unreleased].

## What happened since Session 24

**2026-12-12 (15 commits, now pushed): TV kiosk + Xtream + kid-home redesign**

- TV kiosk sync merged back in: the app pulls the allowlist (profiles, YouTube channels,
  curated playlists such as Retro Kids) from the home server (`TV_LIST_URL`) at launch in
  TV mode; Leanback launcher entry/banner; cleartext allowed only for the Pi host.
- Xtream series source as a **sideload-only product flavor**: encrypted credentials store,
  parent catalog browser + settings, kid home Series section, ExoPlayer player.
  Store builds contain no Xtream/Media3 code (verified in the dex).
- Local-only sign-in for TVs without a browser/Custom Tabs.
- Kid home: curated playlists as one card per show (grouped by title prefix), curated show
  page with hero header, shuffle, watched marks; continue-watching row; no horizontal
  scrolling (fixed 4-column TV grids); autoplay toggle, explicit play queue, random-show
  card, up-next card with 5s countdown.

**2026-12-13: fixes from the Dec 12 performance/UI review**

- **Next-video playback fixed**: `YouTubePlayer` now creates one WebView per video id
  (`key(youtubeId)` + `onRelease` destroys it). Before, the view was destroyed on video
  change and never recreated, so autoplay/next showed nothing. Covered by Robolectric
  Compose tests (`YouTubePlayerTest`, 6 tests incl. the ended-cover overlay position).
- **Xtream cleartext regression fixed**: the TV-sync merge added
  `src/main/res/xml/network_security_config.xml` (HTTPS-only except the Pi), which silently
  overrode the sideload manifest's `usesCleartextTraffic` flag — Xtream series failed with
  "CLEARTEXT communication ... not permitted". The sideload flavor now ships its own
  `network_security_config.xml` permitting cleartext everywhere (the Xtream server is
  user-entered at runtime). Guarded by `NetworkSecurityConfigTest` in :app, which parses
  the actual XML files.
- **Home jank fixed**: curated-playlist grouping (regexes now precompiled constants) runs
  off the main thread via `flowOn(ioDispatcher)`; resolved titles are persisted in one
  batch instead of one Room write + regroup per title; failed title lookups are remembered
  for 24h instead of retried on every home visit. Same off-main/batch treatment on the
  curated show page.
- Release signing config now falls back to the store password for the key password.
- All unit tests green: 1,128 test executions across variants, 0 failures
  (`./gradlew test`). `:app:lintSideloadRelease` + `:feature:kid:lintRelease` run clean
  (see session notes).
- Signed release APKs built and signature-verified:
  `~/Downloads/YouTubeWhitelist-sideload-release.apk` (3.4 MB) and
  `~/Downloads/YouTubeWhitelist-store-release.apk` (2.5 MB).

## Signing keystore — BACK UP THIS

No release keystore existed in the project, so a personal one was created on 2026-12-13:

- Keystore: `~/.config/youtubewhitelist/upload-keystore.jks` (alias `upload`)
- Credentials: `RELEASE_KEYSTORE_PATH/PASSWORD`, `RELEASE_KEY_ALIAS` in the git-ignored
  `local.properties`

Future sideload/store updates **must** be signed with this key, or existing installs
cannot be upgraded in place. Copy the keystore somewhere safe.

## Next steps

1. **Install the sideload release on the TV.** The release app id
   (`io.github.degipe.youtubewhitelist.sideload`) differs from the debug build
   (`...sideload.debug`) used so far — uninstall the debug app first to avoid two
   identical icons. Xtream credentials must be re-entered once (parent mode → Series
   source); the Pi allowlist re-syncs by itself. TV adb address when on:
   `192.168.87.126:5555`. On 2026-12-13 the TV was on and in use (Netflix), so the
   install was deliberately left to the user.
2. **Manual TV checks** (unit tests cannot cover these):
   - Let an episode play to its end → the next episode starts after the up-next card.
     Also try next/previous and shuffle order.
   - Open a whitelisted Xtream series and play an episode (cleartext fix).
   - Scroll smoothness and text readability from the sofa.
3. **Optional follow-ups from the Dec 12 review** (full table in the Dec 12 OpenCode
   session `ses_d959f2445ffea88exqBXgxQyjv`):
   - Continue watching stores only total watched seconds — store stop position and
     resume, or rename the row.
   - Portuguese strings for Xtream screens and the "Series" heading; ≥14sp secondary
     text on TV; focus rings on episode rows like the home cards.
   - `TvListSync`: 2–3s timeout (today a dead Pi stalls launch ~10s) and skip the
     cache rewrite when the list is unchanged.
   - Kid home builds every card eagerly (~50); consider lazy rows.
   - Hide the parent lock button until a PIN exists; landscape backdrop for series
     cards; make time-limit/sleep overlays consume taps.
4. **Still pending from February**: Play Store device verification (needs a physical
   phone with Google Play Services), then Play submission. F-Droid RFP #3586
   (gitlab.com/fdroid/rfp) is awaiting maintainer response.
5. **Docs**: backfill CLAUDE.md session logs for December when convenient (latest-5
   rule + archive surgery), or keep relying on git log + CHANGELOG.

## Build & test commands

```bash
export JAVA_HOME=/opt/homebrew/opt/openjdk@17/libexec/openjdk.jdk/Contents/Home
./gradlew test                                      # all unit tests, every variant
./gradlew :app:assembleSideloadRelease              # signed sideload APK (TV)
./gradlew :app:assembleStoreRelease                 # signed store APK (no Xtream/Media3)
./gradlew :app:bundleStoreRelease                   # AAB for Play
```

APK outputs: `app/build/outputs/apk/<flavor>/release/app-<flavor>-release.apk`.
Adb: `/opt/homebrew/share/android-commandlinetools/platform-tools/adb`.
Google Cloud project: `youtubewhitelist-486917`. Play Console account ID:
4768413512690805008. Communication in English; documentation in English.
