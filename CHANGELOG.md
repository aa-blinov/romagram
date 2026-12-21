# Changelog

All notable changes to romagram. Versions are ordered newest first.

## [0.2.2] — 2026-12-21

### Changed

- Landing page now offers only the full app and clone build downloads; all module links and mentions were removed from the site, dictionaries and site tests.
- Landing page rebuilt on an editorial warm-paper layout inspired by the MIT-licensed Aster template (attribution in `site/assets/LICENSE-aster.txt`): layered sunset landscape hero with parallax, pill navigation with mobile menu, serif display headings, rose-coral accents, real settings screenshot in a showcase phone, six tinted SVG feature illustrations, a wine-dark love-letter section for Roma, sticky-intro FAQ accordion, golden-hour closing CTA and refreshed footer. Both English and Russian dictionaries, OG cover and committed landing screenshots were updated; Russian copy addresses the reader informally as "ты". A final polish pass refines card depth, phone hover, stationery margin rules, the double letter border and a warm horizon glow.
- Documentation now describes the public landing as offering only the full and clone builds; site tests and the landing page itself keep the module download out of the public page.

### Fixed

- Remove Ads default: the toggle shows enabled by default and the response pipeline now also defaults to enabled, so fresh installs filter ads without visiting settings first.
- Disable Analytics cold start: SharedPreferences are loaded in the before-hook of `InstagramAppShell.onCreate`, before its startup telemetry runs. Disabling analytics now yields zero blocked-request logs even for the first cold-start requests.
- Response buffer expiry is now sliding per chunk (`lastActivityAt`), so active slow responses are not evicted mid-body after 20 seconds. Stale evictions are also added to the pass-through set to prevent a partial rewrite if a stalled dispatcher resumes.
- Extracted trailing-newline-safe padding into `ResponsePadding` with JVM regression tests for LF, CRLF, multi-line and growth-skip cases.

### Verified on the logged-in emulator

- Fresh-default launch: Remove Ads filters ads in timeline (`Ads filtered [timeline]`), analytics telemetry blocked while enabled, zero feed/UI errors.
- Analytics off + cold start: zero `Telemetry blocked` entries; re-enabled restored blocking.
- Six-cycle Home/Explore/Reels stress test with default Auto quality + Remove Ads: 9 ad filters, 15 media index updates, zero `Couldn't refresh feed` / `Empty response body` errors, zero module warnings.
- Downloads: 5-slide carousel (2 MP4 h264 + 3 JPEG), Reel MP4 (720x1280 h264/aac) and Story MP4 were saved to `Downloads/Romagram` and probed as valid media.
- Settings: swipe lock blocks horizontal tab swipe while vertical scrolling still works; unlock restores swipe switching; back-press dismissal restarts the task; Diagnostics reports bounded cache stats and DexKit Rescan completes with 26 cached matches.
- Clone build launches alongside the original package, settings persist with soft restart, and hooks load cleanly.

## [0.2.1] — 2026-12-21

### Fixed

- Feed refresh failures (`Couldn't refresh feed`, `Empty response body with status code 200`): response rewrites now insert length-padding spaces before trailing newlines instead of appending them after a final newline, which had created a blank whitespace-only JSON line. Verified on a logged-in Android 15 emulator with feed quality High/Balanced and Remove Ads enabled across refreshed feeds, Reels and Explore.
- Reliable settings restart on Android 15/17: instead of killing the process and relying on an AlarmManager PendingIntent (which Android 15 blocks with background activity launch restrictions), the Instagram task is cleared and recreated in place. Every hook reads its preference on each call, so changed toggles and feed quality take effect after the automatic restart.

## [0.2.0] — 2026-12-21

### Added

- Settings changes now restart Instagram automatically after the Romagram dialog closes, so preferences and hooks reload with the new values.
- Feed post quality selector (`pref_feed_quality`): Auto, Data saver (up to 480p), Balanced (up to 720p) and High quality (up to 1080p). It collapses `image_versions2.candidates` and `video_versions` in content responses to one mobile-friendly candidate.
- Side-by-side clone build `romagram-clone.apk` (package `com.romagram.clone`, label `Romagram Clone`) with renamed provider authorities, permissions and hardcoded authority literals; the module scope and resource lookups support both packages.

### Changed

- Media JSON indexing moved to its own single-thread executor with a bounded 4-item queue (oldest dropped); downloads and DexKit scans run on separate executors.
- Release version bumped to 0.2.0 and the landing page offers the full build, the clone build and the module with updated settings/quality FAQ.

### Fixed

- Feed loading efficiency: duplicate response bodies from the two `X.04ol` dispatchers are indexed only once per request, and background indexing no longer shares a serial executor with DexKit or downloads.
- Cache and buffer hardening: response buffers are capped at 8 bodies, 24 MB total and 8 MB per body with 20-second stale eviction and a pass-through marker on budget exhaustion; media cache capped at 300 entries; user directory capped at 4000 entries and synchronized; native menu guard sets bounded.

## [Unreleased]

### Added

- Published the full patched build as the `romagram-full.apk` release asset with a SHA-256 checksum, and linked both APKs from the landing page.

### Changed

- Rewrote the landing page in plain language and removed build-level details; the FAQ now keeps one answer open at a time.
- Reworked the mobile hero so the feature chips sit in one clean row below an unclipped phone, and replaced the CSS feed mockup with a real emulator screenshot of the Romagram settings dialog.
- Shortened the landing to hero, six compact features, three install steps, disclaimer, FAQ and download band; removed the facts strip, settings showcase, Good to know cards, bullet lists, dot separators and trailing periods in headings.
- Switched the full patched APK to the project release signing key (`CN=Romagram Release`) instead of LSPatch's bundled public test key; builds signed with the old test key need one uninstall before installing the release-signed APK.

### Fixed

- Rebuilt the full patched APK with 16 KiB page alignment, LSPatch core `c4a701a` and a resource-backed application label so it no longer crashes at launch on Android 17 or 16 KiB-page devices; the branded host, embedded module and release signature are unchanged.

## 0.1.0 — 2026-12-21

### Added

- LSPatch module for Instagram 459.1.0.56.68 (arm64-v8a) with ghost mode for Stories, Typing, Direct and Live.
- Remove Ads response filter for timeline, Stories, Reels, Explore and async ads with exact byte-length preservation.
- Native Download menu items for posts, Reels and Stories, saving valid media to `Downloads/Romagram`.
- Multi-layer telemetry blocking for Graph analytics, MQTT analytics and early crash pings.
- High Quality Upload toggle that forces the high-quality path and raises client video transcode bitrate to 12 Mbps.
- Romagram identity: launcher label, adaptive and legacy icons, hidden top wordmark, unified settings and download icons.
- Dedicated Romagram row in Settings and activity, long-press shortcut, adb broadcast opener and bilingual settings dialog header.
- Bilingual English/Russian static landing page in `site/` with download button and disclaimers.
- Repository house standard files, tests, CI, release workflow and GitHub Pages workflow.
