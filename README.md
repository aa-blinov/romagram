# Romagram

A privacy-first mod for Instagram 459.1.0.56.68 (versionCode 386514807, arm64-v8a) that adds ghost mode, ad filtering, native media downloads, telemetry blocking and higher-quality uploads, without root. Release full and clone APKs are natively bytecode-patched directly into Instagram DEX files (no LSPatch runtime); the repository also ships the standalone module/payload APK, a bilingual English/Russian landing page and a single Romagram visual identity from launcher icon to in-app settings.

[![License: MIT](https://img.shields.io/badge/License-MIT-0866ff.svg)](LICENSE)
[![Latest release](https://img.shields.io/github/v/release/aa-blinov/romagram?color=0866ff)](https://github.com/aa-blinov/romagram/releases/latest)
[![House style](https://github.com/aa-blinov/romagram/actions/workflows/house-style.yml/badge.svg)](https://github.com/aa-blinov/romagram/actions/workflows/house-style.yml)
[![CI](https://github.com/aa-blinov/romagram/actions/workflows/ci.yml/badge.svg)](https://github.com/aa-blinov/romagram/actions/workflows/ci.yml)

[![Romagram landing page in English](docs/screenshots/landing-en.png)](https://aa-blinov.github.io/romagram/)

## Quick start

Available downloads include the self-signed Romagram module/payload APK ([`romagram-0.3.8.apk`](https://github.com/aa-blinov/romagram/releases/download/v0.3.8/romagram-0.3.8.apk)), the natively bytecode-patched full build ([`romagram-full-0.3.8.apk`](https://github.com/aa-blinov/romagram/releases/download/v0.3.8/romagram-full-0.3.8.apk)) and the clone-package build ([`romagram-clone-0.3.8.apk`](https://github.com/aa-blinov/romagram/releases/download/v0.3.8/romagram-clone-0.3.8.apk)) for Instagram 459.1.0.56.68 arm64-v8a. All release assets include the version number in their filenames. The full build is the ready-to-install option for package `com.instagram.android`; the clone build uses package `com.romagram.clone` and label `Romagram Clone` so it can be installed alongside the original-package build. Starting with 0.3.0, both full and clone builds embed Romagram directly via `:patcher` with no LSPatch, `liblspatch.so` or `assets/lspatch/origin.apk`. Since 0.3.1, the embedded `classes33.dex` payload is R8-shrunk and untouched DEX entries in `assets/dexopt/baseline.prof` are preserved. Starting with 0.3.2, `Disable Analytics` filters per event so Quick Promotion/NDX/NUX/consent state updates reach the server, own-APK signing info reports Meta's original certificate, and `assets/graphics/**` entries are stored compressed (`DEFLATED`). Starting with 0.3.3, `:patcher` remaps patched DEX entries in `assets/dexopt/baseline.prof` (preserving all 32/32 DEX profiles on the full build), short-circuits native Falco uploads (`FFSamplingBridgeJava.doUpload`), eliminates reflection on hot-path stubs (`X.06ot`, `X.04ol`, `X.07yx`), avoids redundant response buffer copies on the zero-parse fast path, and packs `DEFLATED` APK entries with `Deflater.BEST_COMPRESSION`. Starting with 0.3.4, `Background Saver` disables background components by default, prevents Instagram from re-enabling them, escalates `onTrimMemory(UI_HIDDEN -> MODERATE)`, disables `ProfiloClassLoadTracer`, and adds an opt-in `Disable FBNS / MQTT` toggle for GMS/FCM devices (53/53 hooks). Starting with 0.3.5, Romagram adds `Clean Feed`, `Hide Meta AI`, `Confirm Like`, `Confirm Direct Call`, full Ghost Mode (`Ghost: Screenshot`, `Ghost: Online`, Direct visual/voice/replay mutations, Live preview seen), UX/QOL tools (`Copy Captions & Bio`, `HD Profile Picture`, `Disable Video Autoplay`, `Exact Post Dates`), Direct enhancements (`Direct: Keep Deleted`, `Direct: Unlimited View Once`), and a structural anchor auto-resolver in `:patcher` (`--verify-anchors` / `--resolve-anchors`, 76/76 hooks across 61 classes). Starting with 0.3.6, Romagram adds `Lock High Refresh Rate` (`X.0GbJ.A00`, `X.0HkN.A00`), `Smooth Scroll` (`X.06eO.A02` fling-deferred autoplay and `LottieAnimationView.setRepeatCount` clamping), surgical zero-DOM JSON array splicing in `ResponsePipeline`, cached resource entry name lookups on the UI thread, and full `33/33` `baseline.prof` profiles (including `classes33.dex`) for both full and clone builds (80/80 hooks across 65 classes). Starting with 0.3.7, `Background Saver` keeps `JobService` components enabled and blocks scheduling safely in `X.06h4.A04` (81/81 hooks across 66 classes) to prevent `JobScheduler` `IllegalArgumentException` crashes, `ApkPatcher` refreshes and validates all `metadata.txt` DEX SHA-1s (fixing Clone stale hashes), runtime UI/Tigon hooks are hardened with weak View tracking and safe fallback flushing, and `X.05kt.A0H` checks `cachedDirectViewOnce`. Starting with 0.3.8, `ResponseBuffer` lock ordering and `@Volatile` visibility are tightened and Tigon response buffer caps are raised (`12 MB` per body / `32 MB` total) for large `timeline` pages. The module APK is not a standalone app: it has no launcher activity, cannot be installed or opened on its own, and contains no Instagram code. To build the full patch yourself, you need your own arm64-v8a Instagram 459.1.0.56.68 APK and Java 21 (the `:patcher` subproject produces native builds; [LSPatch](https://github.com/JingMatrix/LSPatch) remains supported for `romagram-0.3.8.apk`).

```bash
# 1. Download romagram-full-0.3.8.apk for a ready natively patched build,
#    or patch your own branded Instagram APK with :patcher (no LSPatch)
./gradlew :app:assembleNativePayload
./gradlew :patcher:run --args="--verify-anchors $PWD/work/instagram-459-romagram.apk"
./gradlew :patcher:run --args="$PWD/work/instagram-459-romagram.apk $PWD/app/build/outputs/apk/nativePayload/app-nativePayload.apk $PWD/out/romagram-full-raw.apk"

# 2. Optional LSPatch fallback using romagram-0.3.8.apk
java -Xmx4g -jar lspatch.jar instagram-459-merged.apk \
  -m romagram-0.3.8.apk -l 2 --injectdex -f -o out

# 3a. Install the full build, or step 2 output, over an existing patched build
adb install -r romagram-full-0.3.8.apk

# 3b. First install from stock Instagram: remove stock once, then install
adb uninstall com.instagram.android
adb install romagram-full-0.3.8.apk
```

### Updating and removing old installs

- **Already have a Romagram-patched Instagram installed?** Do not uninstall it. Install the new patched APK over it with `adb install -r out/instagram-459-merged-493-lspatched.apk`. Uninstalling or clearing app storage deletes the Instagram login session and local app data. You may delete the old patched APK file from your computer after the update succeeds.
- **Coming from stock Instagram?** Android rejects the patched APK because its signature differs from the store build. Remove stock Instagram once with `adb uninstall com.instagram.android`, then install the patched APK. This erases local Instagram data on the device, so back up anything you need first.
- **Never uninstall the patched app just to update it.** Delete the old APK file if you want, but keep the installed app and use `adb install -r`.

Open Instagram, sign in, then go to **Settings and activity** and tap **Romagram**. The settings dialog also opens by holding the top bar title, or from adb:

```bash
adb shell am broadcast -a dev.romagram.mod.OPEN_SETTINGS -p com.instagram.android
```

Full prerequisites, host rebranding notes and a clean build walkthrough live in [docs/build.md](docs/build.md).

## What it does

- **Ghost mode.** Independently hides Story views (`media/seen`), typing indicators (`indicate_activity`), Direct read receipts (`mark_thread_seen`) and live viewer heartbeats (`heartbeat_and_get_viewer_count`).
- **Remove Ads.** Filters ad payloads in `feed/timeline`, `feed/reels_tray`, `feed/reels_media_stream`, `feed/injected_reels_media`, `clips/discover/*`, `discover/topical_explore` and `ads/async_ads`. Response bodies keep their original byte length and are re-dispatched in 4096-byte chunks.
- **Native Download.** Adds a Download item to post/Reel overflow menus and the Story mimicry bottom sheet, with the Romagram icon and localized label. Files are saved through `MediaStore.Downloads` into `Downloads/Romagram` as `<username>_<yyyyMMdd_HHmmss>[_N].jpg|mp4`.
- **Disable Analytics.** Redirects Graph analytics URLs (`logging_client_events`, `pigeon_nest`), MQTT analytics config, aggressive Tigon telemetry paths and early crash pings to a closed localhost sink or skips them.
- **High Quality Upload.** Forces Instagram's high-quality media upload path and raises client video transcode bitrate to 12 Mbps from the 9 Mbps default observed on build 459. Instagram may still re-encode the published output.
- **Romagram identity.** Replaces the launcher label and adaptive/legacy icons, hides the stock top wordmark, unifies the in-app logo and download icon, and adds a dedicated Romagram row in Settings and activity with a bilingual header.
- **Quality-of-life hooks.** External browser redirect for in-app links, clickable URL links in text views, and an optional swipe-navigation lock.
- **Feed post quality.** A selector in Romagram settings keeps one suitable image/video candidate per feed post: Auto (untouched), Data saver (up to 480p), Balanced (up to 720p) or High quality (up to 1080p), reducing mobile-data stalls.
- **Clean restart on settings change.** Closing the settings dialog after changing a toggle or feed quality refreshes the in-memory preference snapshot, clears and recreates the Instagram task, and lets UI reload with the new values on each hook's next call. The Android 15/17 background activity launch restriction applies to killed-process relaunches, so the task is restarted in place instead.

## Screenshots

The committed landing screenshots are full-page captures generated from `site/`. The product showcase shows a real emulator capture of the Romagram settings dialog (`site/assets/app-settings.png`) flanked by miniature HTML/CSS previews of Clean Feed and Direct safety confirmation; private feed and account content is cropped out and not committed.

| English landing page | Russian landing page |
| :---: | :---: |
| ![Romagram landing page in English](docs/screenshots/landing-en.png) | ![Romagram landing page in Russian](docs/screenshots/landing-ru.png) |

## Configuration

Settings are stored in Instagram's shared preferences at `/data/data/com.instagram.android/shared_prefs/romagram_prefs.xml` (or `/data/data/com.romagram.clone/shared_prefs/romagram_prefs.xml` for the clone build; readable on an emulator or with root). The defaults are compiled into `RomagramPrefs.kt`; toggles can be changed in the Romagram settings dialog. Closing the dialog after a change restarts Instagram automatically so all hooks reload; unchanged dialogs do not restart.

| Toggle | Preference key | Default | What it does |
| --- | --- | --- | --- |
| Ghost: Live | `pref_ghost_live` | `false` | Neutralizes `heartbeat_and_get_viewer_count` |
| Ghost: Stories | `pref_ghost_stories` | `false` | Forces the stories seen gate and neutralizes `media/seen` |
| Ghost: Typing | `pref_ghost_typing` | `false` | Suppresses `indicate_activity` |
| Ghost: Direct | `pref_ghost_direct` | `false` | Skips `mark_thread_seen` |
| Disable Analytics | `pref_disable_analytics` | `true` | Blocks telemetry endpoints, MQTT analytics and crash pings |
| Remove Ads | `pref_remove_ads` | `true` | Filters ad payloads in feed, Stories, Reels and Explore |
| High Quality Upload | `pref_high_quality_upload` | `true` | Raises video transcode bitrate to 12 Mbps |
| Carousel Start First | `pref_carousel_start` | `false` | Forces feed carousels to open on slide 1 by clearing `main_feed_carousel_starting_media_id` |
| Disable Swipe Nav | `pref_disable_swipe` | `false` | Locks horizontal swipes between main tabs |
| External Browser | `pref_external_browser` | `false` | Opens links in the system browser |
| Clickable Links | `pref_linkify_comments` | `false` | Linkifies URLs in TextViews |
| Feed post quality | `pref_feed_quality` | `auto` | One candidate per post: `auto`, `saver` (480p), `balanced` (720p), `high` (1080p) |

## How it works

Starting with 0.3.0, full and clone builds are produced by the `:patcher` Gradle subproject (`patcher/src/main/kotlin/dev/romagram/patcher/`), which rewrites Instagram's DEX files directly with `dexlib2` to call `@JvmStatic` bridge methods in `app/src/main/java/dev/romagram/mod/RomagramRuntime.kt`. The reachability-pruned `classes33.dex` payload contains zero Xposed or DexKit references, and the resulting APKs contain no LSPatch runtime, `liblspatch.so`, LSPlant or `assets/lspatch/origin.apk`. Preference keys and toggle metadata live in `RomagramPrefs.kt`; brand PNGs are embedded as base64 in `BrandAssets.kt`. `RomagramHook.kt` remains in the module APK for users who prefer injecting `romagram.apk` via LSPatch `--injectdex`.

```
Instagram app process (native embedded build)
  └─ Patched DEX call sites (39 sites across 34 classes) → RomagramRuntime (R8 classes33.dex, 373 KiB)
       ├─ Application lifecycle & ComponentCallbacks2 → settings entry, memory trimming
       ├─ Native bytecode hooks → ghost mode, carousel start first, browser redirect, swipe lock, linkify, menu injection
       ├─ X.04ol response pipeline → ad filtering + media index
       ├─ X.04fl request constructor → telemetry URL rewrite to 127.0.0.1:9
       └─ Romagram settings dialog → romagram_prefs.xml
```

The host APK in `work/instagram-459-romagram.apk` is rebuilt with APKEditor from the decoded base to apply the Romagram label, adaptive/legacy icons and hidden top wordmark before patching. Detailed module boundaries, the Tigon chunking trap and upload bitrate logic are documented in [docs/architecture.md](docs/architecture.md).

## Development

The landing page is plain HTML, CSS and JavaScript with no build step. The Android module uses Gradle and the Android SDK; Java 17+ (Java 21 recommended) and Android SDK 35 are required.

```bash
# Run the repository and site tests
python3 -m unittest discover -s tests -v

# Build the module APK (debug-signed local build)
./gradlew :app:assembleDebug

# Preview the bilingual landing page locally
python3 -m http.server -d site 8000
```

`AGENTS.md` records the traps, commands and file map for future sessions. `docs/` holds the architecture, build and disclaimer documents. The landing page is published from `site/` through GitHub Pages by `.github/workflows/pages.yml`.

## Field notes

Verified on a logged-in Android 15 Pixel 7 arm64-v8a emulator with Instagram 459.1.0.56.68:

- Feed, Reels and Stories still load after ad filtering and telemetry blocking; logs contain `Ads filtered [timeline]`, `Ads filtered [async_ads]` and `Telemetry blocked [analytics-url]` lines without crashes.
- Native Download produced valid files for a 16-slide post carousel (16 valid JPEG files), a Reel mp4 and a Story photo JPEG, inspected with `file` and `ffprobe`.
- Client upload transcode logged `High Quality Upload: video bitrate 9000000/9000000 -> 12000000/12000000 bps`.
- Published test Reels were re-encoded by Instagram to 720x1280 30 fps at roughly 1 Mbps for both baseline and boosted runs; the server-side re-encode remains the limiting factor after upload.

Known limitation: if a Story video comes from an old on-disk cache and is missing from the network media index, Download falls back to the recent-media chooser instead of saving directly.

## Disclaimer

Romagram is an independent community project. It is not affiliated with, endorsed by, or sponsored by Meta Platforms, Inc., Instagram, or Google. Romagram APKs are self-signed with local developer/test certificates (the Android debug certificate for the module, the project's `CN=Romagram Release` key for the full build), not an official Meta or Google Play signature, and Android or Play Protect may warn about an unknown developer. You can also supply your own legally obtained APK and patch it yourself. Modifying Instagram may violate its Terms of Service and can lead to account restrictions or a permanent ban. Use a secondary account and keep backups. The software is provided as-is under the MIT License without warranty. Read the full text in [docs/disclaimer.md](docs/disclaimer.md).

## License

MIT, 2025-2026 Alexander Blinov. See [LICENSE](LICENSE).
