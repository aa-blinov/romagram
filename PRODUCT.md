# Product

<!-- impeccable:product-schema 1 -->

## Platform

android

The deliverable is an Android Xposed/LSPatch module and a bilingual static web landing page in `site/` that explains and distributes the project's APK builds.

## Users

Instagram power users on Android who want more control over their feed without root: hiding story views and read receipts, removing ads, downloading media, cutting telemetry, and improving upload quality. They are comfortable installing an APK and following adb or LSPatch instructions. A second audience is developers who want to audit or extend the hooks.

## Product Purpose

Romagram packages a set of focused tweaks for Instagram 459.1.0.56.68 (versionCode 386514807, arm64-v8a) as a single LSPatch module. It replaces the stock app label, icon and selected menus with a consistent Romagram identity, adds a settings entry inside Instagram, and keeps the original login and app data when the patched APK is installed with `adb install -r`. Success means the recipient can install a published full build or patch their own Instagram APK with the module, open Settings and activity, and recognize which switches are active without reading logs.

## Positioning

Every tweak is anchored to the exact Instagram 459 build and tested on a logged-in Android 15 arm64-v8a emulator. The module rewrites Tigon response bodies in place while preserving exact byte length, embeds its typography and brand assets in code because LSPatch `--injectdex` does not merge module resources, and exposes a native-looking settings surface instead of a separate companion app. The module and source code remain open for audit, and the full patched build is reproducible from the documented steps.

## Operating Context

A user downloads the published full patched APK, or downloads or builds `romagram.apk`, prepares an arm64-v8a Instagram 459.1.0.56.68 APK, and patches it with LSPatch in `--injectdex` mode. The patched client is installed with `adb install -r` over an existing patched build, or as a fresh install after removing stock Instagram. Inside the app, the user opens Settings and activity and taps the Romagram row, or holds the top bar title. Toggles write to `romagram_prefs.xml` in Instagram's shared preferences. Closing the settings dialog after a change recreates the Instagram task so hooks re-read the new values.

## Capabilities and Constraints

- Ghost mode: stories seen, typing indicator, Direct read receipts, and live viewer heartbeat can be independently suppressed.
- Remove Ads: timeline, Stories, Reels, Explore and async ad payloads are filtered in `X.04ol` response chunks; the body is padded with spaces to the original `Content-Length`.
- Download: a native Download item is injected into post/Reel overflow menus and the Story mimicry sheet; files are saved through `MediaStore.Downloads` to `Downloads/Romagram`.
- Disable Analytics: known analytics URLs, MQTT analytics config, Tigon telemetry paths and early crash pings are redirected to `127.0.0.1:9` or skipped.
- High Quality Upload: forces Instagram's high-quality media upload flag and raises client video transcode bitrate from 9 Mbps to 12 Mbps; Instagram may still re-encode the published output server-side.
- Identity: Romagram label, adaptive and legacy launcher icons, hidden top wordmark, unified in-app icons, localized settings dialog describing the entry as Mod settings / Настройки мода.
- Other hooks: external browser redirect, clickable links in text views, swipe navigation lock.
- Feed post quality: a settings selector (Auto, Data saver 480p, Balanced 720p, High 1080p) collapses image and video candidate lists per post; default Auto leaves responses untouched.
- Reliability: bounded response buffers, bounded media/user/identity caches, separate indexing and download executors, exact-length response padding that preserves trailing newlines, and automatic Instagram task restart after any setting change.
- Clone build: `romagram-clone.apk` ships the same patched app under package `com.romagram.clone` with label `Romagram Clone` for side-by-side installation.
- Supported environment: Android 15 emulator testing, arm64-v8a, Instagram 459.1.0.56.68, LSPatch with `--injectdex`. Other versions are unsupported and may fail to hook.
- Distributed APKs, including the module, original-package full build and clone build, are self-signed: the module uses the Android debug certificate and both patched builds use the project's own `CN=Romagram Release` key.
- Known limitation: Story videos missing from the network media index fall back to a recent-media chooser instead of direct download.

## Brand Commitments

The name is Romagram everywhere. Visual identity uses the generated gradient squircle icon with a white R/camera/download glyph, Onest for UI and body copy, editorial serif display headings paired with warm paper canvas, forest ink, rose-coral accents and wine-dark love-letter surfaces on the landing page, and an Instagram/Meta-inspired palette anchored by `#0866ff` blue inside the Android settings dialog. The layered hero landscape and editorial layout follow the MIT-licensed Aster template (`site/assets/LICENSE-aster.txt`). The Russian and English landing versions are both first-class and stay in sync through `site/site.js`. The product must not present itself as an official Meta or Instagram app, and must carry the self-signed package and account-risk disclaimer on the landing page, README and docs.

## Evidence on Hand

- `work/romagram_brand/` holds generated logo, wordmark, adaptive icon and app icon assets; the committed runtime copies live in `site/assets/` and `app/src/main/res/drawable-nodpi/`.
- `app/src/main/java/dev/romagram/mod/RomagramHook.kt` contains the hook implementations.
- Verified on an Android 15 Pixel 7 emulator with a logged-in account: feed, Reels and Stories load after ad filtering and telemetry blocking; post carousels, Reels and Story photos download as valid files; analytics and MQTT telemetry logs show blocked endpoints; client upload transcode logs show 9,000,000 to 12,000,000 bps.
- Measured caveat: the published test Reel was re-encoded by Instagram to 720x1280 near 1 Mbps even with the 12 Mbps client bitrate.
- Absent: no user testimonials, no install-count claims, no benchmarks beyond the recorded emulator checks.

## Product Principles

1. **Preserve the native experience.** Tweaks should appear where Instagram already puts its controls and must not break login, feeds, or scrolling.
2. **Prove changes with logs and files.** A feature is finished only when the repository records what was verified on a real session.
3. **Be explicit about limits.** Server re-encoding, self-signed warnings, build-specific hooks and account risk are stated in plain language.
4. **Keep the source auditable.** Hooks target named classes and methods with comments explaining why each anchor exists.
5. **One identity, both languages.** English and Russian surfaces describe the same facts and carry the same disclaimer.

## Accessibility & Inclusion

The landing page targets WCAG 2.2 AA: semantic landmarks, skip link, browser-locale language selection, visible focus rings, 44px minimum action heights, reduced-motion support, contrast-checked colors, and bilingual English/Russian content with `lang` updates. The Android settings dialog uses native Android widgets and system font scaling. Full screen-reader testing of Instagram itself is outside this project's scope.
