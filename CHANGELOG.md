# Changelog

All notable changes to romagram. Versions are ordered newest first.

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
