# Changelog

All notable changes to romagram. Versions are ordered newest first.

## [0.3.8] - 2027-01-02

### Fixed - ResponseBuffer thread safety and timeline buffer headroom

- **Fix `ResponseBuffer` lock ordering and visibility** (`RomagramRuntime.kt`):
  - Marked `accounted`, `passthrough`, and `lastActivityAt` as `@Volatile`.
  - Moved the `buf.passthrough` guard and `overBody` calculation inside `synchronized(responseLock)` in `onTigonChunk`, and moved `buf.passthrough = true` inside `synchronized(responseLock)` in `flushResponseBuffer` before releasing buffered bytes.
- **Raise Tigon response buffer headroom** (`RomagramRuntime.kt`):
  - Increased `MAX_BUFFERED_BODY` from `8 MB` to `12 MB` and `MAX_RESPONSE_TOTAL_BYTES` from `24 MB` to `32 MB` after observing `6.53-6.56 MB` real `/api/v1/feed/timeline` pages on the emulator.
- Bumped module `versionCode` to 17 and `versionName` to `0.3.8`.

## [0.3.7] - 2026-12-29

### Fixed - Crash hardening, BackgroundSaver JobService safety, Clone metadata SHA-1s, and review fixes

- **Prevent `BackgroundSaver` `JobScheduler` crashes** (`BackgroundSaver.kt`, `InstagramPatches.kt`, `PatchAnchors.kt`, `RomagramRuntime.kt`):
  - Split the 24 background entries into 16 disableable receivers/services (`BACKGROUND_SAVER_DISABLEABLE_COMPONENTS`) and 8 `BIND_JOB_SERVICE` services (`BACKGROUND_SAVER_JOB_SERVICES`).
  - Stopped disabling `JobService` components in `PackageManager` because AOSP `JobScheduler.schedule()` throws `IllegalArgumentException: No such service` and Instagram's `X.06h4.A04` only catches `IllegalStateException`.
  - Upgrades via `adb install -r` automatically reset those 8 `JobService` components to `COMPONENT_ENABLED_STATE_DEFAULT`.
  - Added bytecode hook `X.06h4.A04` (`JobSchedulerCompat`, 81/81 hooks across 66 classes, `65/65 EXACT_UNIQUE` anchors) to skip scheduling those 8 jobs when `Background Saver` is enabled, with a `jobs blocked` diagnostics counter.
- **Fix stale DEX SHA-1 hashes in Clone builds** (`ApkPatcher.kt`, `ApkPatcherMetadataTest.kt`):
  - `ApkPatcher.updateMetadata` now refreshes SHA-1 hashes for every host DEX in `assets/secondary-program-dex-jars/metadata.txt` (fixing stale hashes on `classes6.dex`, `classes8.dex`, `classes17.dex`, and `classes29.dex` in `romagram-clone`), avoids duplicating `classes33.dex`, and fails the build if any metadata entry lacks a computed hash.
- **Harden Tigon response pipeline** (`RomagramRuntime.kt`):
  - Fixed `onTigonChunk` exception recovery to release reserved/accounted bytes, flush any previously suppressed buffered bytes in order, and mark the request as passthrough before returning `false`.
  - Resolved the `A09$romagram` dispatch method before suppressing the first chunk so responses cannot be silently dropped.
  - Restricted stale buffer eviction (`STALE_RESPONSE_BUFFER_MS`) to index-only buffers so suppressed HTTP responses are never truncated on stalled mobile connections.
- **Harden UI, Direct, and lifecycle hooks** (`RomagramRuntime.kt`, `Bounds.kt`, `InstagramPatches.kt`):
  - Wrapped remaining unprotected `@JvmStatic` hooks and UI callbacks (`onActionBarInit`, `onSwipeTouch`, `onBrowserLiteCreate`, `filterIgTextViewText`, `onIgTextViewSetText`, `onIgTextLayoutViewSetLayout`, `onIgImageViewSetUrl`, `onProfileAvatarBound`, `openHdAvatarViewer`, `formatExactTimestamp`, `filterSearchHint`/`filterSearchHints`, `onDirectCallStart`, `onFeedDoubleTapLike`, `onFeedUfiLike`, `onDownloadButtonClick`, and view-once long-press) in `try/catch` with safe fallbacks.
  - Added a `ThreadLocal` re-entrancy guard around `Linkify.addLinks`.
  - Added a null guard on `r5` in `onDirectVisualMessageBound` for view-once photo messages and switched the long-press listener to `WeakReference(controller)`.
  - Fixed the `X.05kt.A0H` fast path to include `cachedDirectViewOnce`.
  - Added `WeakIdentitySet` and replaced strong `BoundedIdentitySet` View tracking maps (`copyListenerAttached`, `avatarListenerAttached`, `visualViewerListenerAttached`) to avoid retaining Activities on low-RAM devices.
- Bumped module `versionCode` to 16 and `versionName` to `0.3.7`.

## [0.3.6] - 2026-12-29

### Added - Smoothness pack, surgical zero-DOM JSON splicing, and 33/33 ART baseline profiles

- **High refresh-rate lock** (`SmoothnessRules.kt`, `InstagramPatches.kt`):
  - Added **`Lock High Refresh Rate`** toggle (default `true`, `pref_high_refresh_rate`).
  - Hooks `X.0GbJ.A00` and `X.0HkN.A00` (`VideoFrameReleaseHelper`) to block low `Surface.setFrameRate` hints (`< 89.5 Hz`, e.g. 24/30/60 Hz) from dropping 90/120 Hz LTPO displays during feed and Reels video playback, while still allowing `0f` resets and high refresh hints.
- **Smooth scroll and decorative animation control** (`SmoothnessRules.kt`, `InstagramPatches.kt`):
  - Added **`Smooth Scroll`** toggle (default `true`, `pref_smooth_scroll`).
  - Hooks `X.06eO.A02` (`FeedVideoScrollVelocityGate`) to defer automatic feed video startup while scrolling faster than `450 px/s`; explicit/forced playback (manual tap) is untouched.
  - Hooks `LottieAnimationView.setRepeatCount` to clamp infinite (`-1`) and excessive (`> 1`) decorative loops to a single play.
- **Surgical zero-DOM JSON array splicing** (`ResponsePipeline.kt`, `HotPathRules.kt`, `JsonArraySplicerTest.kt`):
  - Refactored `ResponseRewriteRules.mayChange` onto range-based `mayChangeRange`.
  - Added `JsonArraySplicer` for `timeline` (`feed_items`) and `clips` (`items`, `items_with_ads`) when `FeedQuality.AUTO` is selected: scans raw UTF-8 byte spans directly, skips untouched organic posts without allocating `String` or `JSONObject` instances, only decodes candidate ad/junk objects, splices kept slices in a single pre-sized `ByteArray(length)`, and preserves exact original byte length and trailing newline padding.
- **UI-thread resource name caching** (`RomagramRuntime.kt`):
  - Added bounded `resEntryNameCache` (`ConcurrentHashMap`, max 512) inside `safeResEntryName` and `shouldHideSearchCustomAction` to avoid repeated `Resources.getResourceEntryName` JNI lookups during scrolling.
- **33/33 ART baseline profiles + metadata (`M002`) for both Full and Clone builds** (`BaselineProfileFilter.kt`, `ApkPatcher.kt`, `BaselineProfileFilterTest.kt`):
  - Added `buildSyntheticEntry` and `ApkPatcher.buildPayloadBaselineProfile` (using `fullMethodKey`) to append a valid P010 entry for `classes33.dex` covering Romagram's hot runtime classes and methods (65 classes, 339 hot methods).
  - Added `buildProfmM002` to emit a matching `33/33` `assets/dexopt/baseline.profm` (`METADATA_V002`) instead of dropping it, fixing `profman: Error when reading profile: Invalid type index` on Android 12–17 fresh installs so `androidx.profileinstaller` transcodes `P010 -> P015` cleanly for instant `speed-profile` compilation.
  - Added `rechecksumAndStripInlineCaches` for untouched host DEXs whose ZIP CRC32 changed without altering method ID tables (clone authority-string rewrites), raising `romagram-clone` from `25/32` to `33/33` DEX entries alongside `romagram-full` (`33/33`).
- **Anchors and tests**:
  - Updated `PatchAnchors.kt` and `AnchorResolver.kt` to support multi-class anchors (`additionalKnownDescriptors` / `additionalSiteIds`); verified `64/64 EXACT_UNIQUE` anchors covering 65 classes and 80 patch sites.
  - Added `SmoothnessRulesTest`, `JsonArraySplicerTest`, `BaselineProfileFilterTest`, and multi-class anchor tests.
- Bumped module `versionCode` to 15 and `versionName` to `0.3.6`.

## [0.3.5] - 2026-12-29

### Added - Full Ghost Mode, Clean Feed, Hide Meta AI, UX/QOL suite, Direct enhancements, and anchor auto-resolver

- **UX / QOL suite** (`UxFeatureRules.kt`, `UxFeatureRulesTest.kt`):
  - **`Copy Captions & Bio`** (`pref_copy_text`): long-press captions (`IgTextLayoutView.setTextLayout`), comments, and profile bios (`IgTextView.setText`) to copy text to clipboard with haptic feedback and localized toast.
  - **`HD Profile Picture`** (`pref_hd_avatar`): adds `AvatarDirectory` in `MediaIndexer` indexing `hd_profile_pic_url_info` / `hd_profile_pic_versions` by username, user ID, and thumbnail path; long-press profile avatars (`ReelAvatarWithBadgeView` / `CircularImageView`) to open a full HD viewer with Download.
  - **`Disable Video Autoplay`** (`pref_disable_autoplay`): suppresses feed video and Reels autoplay on `X.03kU.A0K` and `X.03kU.A0A`.
  - **`Exact Post Dates`** (`pref_exact_timestamps`): replaces relative timestamps in `X.03ea.A0A` with locale-aware exact date and time (`dd.MM.yyyy HH:mm` / `MMM d, yyyy, HH:mm`).
- **Direct enhancements** (`DirectFeatureRules.kt`, `DirectFeatureRulesTest.kt`):
  - **`Direct: Keep Deleted`** (`pref_direct_anti_delete`): intercepts `DirectThreadStoreImpl.Gtl` for incoming messages unsent by others, marks them `[Deleted]` / `[Удалено]`, refreshes the thread UI via `X.04sp.Ghh`, and persists metadata in a bounded LRU store (`filesDir/romagram_direct_deleted.json`).
  - **`Direct: Unlimited View Once`** (`pref_direct_view_once`): disables local expiry (`X.01ZB.A01`), rewrites `once`/`replayable` modes to `permanent` (`X.02Qa.A0u`), blocks visual seen/replay mutations via `GhostModeRules`, indexes `/api/v1/direct_v2/{inbox,threads}/` media, and adds long-press download on `DirectVisualMessageViewerController.A09`.
- **Previously committed feature pack and Ghost Mode completion included in `0.3.5`**:
  - `Clean Feed`, `Hide Meta AI`, `Confirm Like`, `Confirm Direct Call`, `Ghost: Screenshot`, `Ghost: Online`, Direct visual/voice/replay mutation blocking (`X.05kt.A0H`), REST/Tigon Ghost blocking (`X.08e6.A0G`, `X.04fl`), and live preview seen blocking (`X.0Rja.A00`).
  - Redesigned bilingual landing page (`site/`) in Meta / Instagram Prism Editorial style with dynamic GitHub Releases version sync.
- **Anchor auto-resolver** (`PatchAnchors.kt`, `AnchorResolver.kt`, `AnchorResolverTest.kt`):
  - Declarative structural anchors (strings, external refs, constants, field counts, method signatures) covering all 61 hooked classes and 76 patch sites without relying on obfuscated names.
  - Added `--verify-anchors <host-apk>` and `--resolve-anchors <host-apk>` CLI modes to `:patcher`; verified `61/61 EXACT_UNIQUE` across 258,995 classes / 32 DEXs in ~3.5s.
- Bumped module `versionCode` to 14 and `versionName` to `0.3.5`.

## [0.3.4] — 2026-12-29

### Added — Background Saver, optional FBNS/MQTT disable, re-enable guards and background memory trim

- Added `BackgroundSaver` (`app/src/main/java/dev/romagram/mod/BackgroundSaver.kt`) with unit tests (`BackgroundSaverTest`) managing OS-level component enablement (`PackageManager.setComponentEnabledSetting(..., DONT_KILL_APP)`), pending `JobScheduler` cancellation and `stopService` cleanup for both `com.instagram.android` and `com.romagram.clone` (native and LSPatch modes).
- Added **`Background Saver`** toggle (default `true`): disables 24 verified background components (feed/reels prefetch, `IgBgFetch`, `BackgroundSync`, `SchedulerNetworkChangeReceiver`, `Papaya` on-device ML training, `DumperUploadService`, background gallery scanner, `CCUJobService`, Lacrima `SCREEN_ON/OFF` receivers, analytics upload alarms, GMS Analytics, `AppZygoteWarmerService`, Ray-Ban/ACDC services and preloads receivers).
- Added **`Disable FBNS / MQTT`** toggle (opt-in, default `false` so non-GMS devices keep push delivery): disables 4 `:mqtt`/`:fbns` daemon components (`FbnsService`, `InappFbnsService`, `FbnsInitBroadcastReceiver`, `IgPushSdkFbnsReceiverShim`) and eliminates the extra `:fbns` process (~163–171 MB RSS saved when enabled on GMS/FCM devices).
- Added 8 new native bytecode patches in `classes3.dex` (total **53/53** sites across 43 classes, still 11 patched DEXs / 32/32 `baseline.prof` on full):
  - `X.025z.A04` and `X.08n2.A0L`: block Instagram from re-enabling components currently disabled by `BackgroundSaver`.
  - `X.01x5.A03`, `X.01x5.E9X`, `X.01x5.GpE`, `X.01xZ.A00`: early-return when `Disable FBNS / MQTT` is active.
  - `InstagramAppShell.onTrimMemory`: escalates `TRIM_MEMORY_UI_HIDDEN` to `TRIM_MEMORY_MODERATE` when `Background Saver` is active so backgrounded memory trims proactively.
  - `ProfiloClassLoadTracer.setInstance`: no-op when `Disable Analytics` is active.
- Diagnostics now reports `bg disabled`, `jobs cancelled`, `bg trims` and `reenable blocked` counters.
- Bumped module `versionCode` to 13 and `versionName` to `0.3.4`.

## [0.3.3] — 2026-12-29

### Changed — Full baseline profile remapping, Falco short-circuit, zero-reflection stubs and level-9 compression

- Upgraded `BaselineProfileFilter` (`P010`) in `:patcher` with `remapAndFilterP010` and `DexRemap` so patched DEX entries keep their ART profile metadata instead of being dropped: method IDs (hot region + startup/post-startup bitmap bits) and delta-encoded class type IDs are remapped onto the rewritten DEX tables, inline caches are stripped to count 0, `<name>$romagram` companion methods inherit their original hot/startup/post-startup flags, and ZIP CRC32 + `numMethodIds` headers are updated. Added unit tests covering shifted IDs, inline caches (normal and megamorphic), companion propagation and CRC mismatches.
- Added native Falco upload short-circuit (`FFSamplingBridgeJava.doUpload`, total **45/45** patch sites across 38 classes): when `Disable Analytics` is active outside the essential-event window, the bridge calls `sUploadCallback.GLW(null)` directly without copying the native `ByteBuffer` to `byte[]` or constructing Tigon requests. Diagnostics now reports `falco native dropped`.
- Eliminated `Field.get` reflection on hot-path stubs by emitting direct `iget-object` reads in `InstagramPatches`: `X.06ot.EIz/Gw9/Gxg` pass `LX/02vt;.A05` (`String`), `X.07yx.A00` passes `LX/07yx;.A02` (`String`), and `X.04ol.A09/A03` pass `LX/04fl;.A08` (`URI`).
- Removed the redundant `originalBuf.copyOf(originalLen)` allocation on the `onTigonComplete` zero-parse fast path (indexing reads `originalBuf` after synchronous `dispatchResponseBuffer` finishes and the buffer leaves `responseBuffers`).
- Enabled `Deflater.BEST_COMPRESSION` (level 9) in `ApkPatcher` `ZipOutputStream` for `DEFLATED` APK entries (`STORED` entries remain `STORED`).
- Ignored `__pycache__/` and `*.pyc` in `.gitignore`.
- Bumped module `versionCode` to 12 and `versionName` to `0.3.3`.

## [0.3.2] — 2026-12-29

### Fixed — NDX/Quick Promotion persistence, native signature spoofing and APK size

- Added `AnalyticsEventFilter` (`app/src/main/java/dev/romagram/mod/AnalyticsEventFilter.kt`) with unit tests (`AnalyticsEventFilterTest`) allowlisting only server-state-mutating Quick Promotion, NDX, NUX, contact-import and consent events (`qp_action`, `qp_impression`, `qp_exposure`, `qp_click`, `qp_dismiss`, `ig_qp_*`, `ndx_*`, `ig_ndx_*`, `nux_*`, `ig_nux_*`, `ig_dynamic_onboarding*`, `contact_import_*`, `consent_*`, `ig_consent_*`, `privacy_flow_*`). Tracking, performance and ad-impression telemetry remain dropped.
- Updated `RomagramRuntime` and added 4 native bytecode patch sites (`X.06ot.EIz`, `X.06ot.Gw9`, `X.06ot.Gxg`, `X.08e1.A02`) so `Disable Analytics` filters per event instead of dropping every batch: Instagram's "Set up on a new device" (`NDX`) dismissal now reaches Meta's server and no longer repeats on every launch. Non-essential batches stay blocked, `pigeon_nest` stays redirected to `127.0.0.1:9`, and Diagnostics now reports `events dropped` and `essential allowed` counters.
- Added native pure-Java signature spoofing on `X.07yx.A00` (`RomagramRuntime.onSigningInfoResolved`, with explicit `check-cast LX/021A;`) returning Meta's original Instagram signing certificate (`CN=Kevin Systrom`, SHA-256 `Xz5Q9DVYPJrmJjAqcfc0AEQIen4sYK2s_CVCBamT4wU`) for the app's own package, restoring LSPatch `-l 2` parity for `AppIdentity`, `TrustedApp` and `PhoneId` checks. Total native patch sites: **44/44** across 37 classes.
- Recompressed `STORED` entries under `assets/graphics/**` as `DEFLATED` in `ApkPatcher`, recovering ~20 MiB of APK size introduced by APKEditor.
- Bumped module `versionCode` to 11 and `versionName` to `0.3.2`.

## [0.3.1] — 2026-12-28

### Changed — R8 native payload, ART baseline profile and hot-path optimization

- Added the `nativePayload` R8-minified buildType (`app/proguard-native-payload.pro`, without `initWith(release)` so `dexkit` is never retained) with `-keep,allowshrinking class kotlin.** { *; }` so host-provided `kotlin.*` members (such as `kotlin.Unit.INSTANCE`) are never renamed. Shrunk `classes33.dex` from 751 classes / 2175 KiB (1099 / 2571 KiB originally) down to **158 classes / 373 KiB**.
- Added `BaselineProfileFilter` (`P010`) in `:patcher` to preserve `assets/dexopt/baseline.prof` (`STORED`) for all untouched DEX files whose ZIP CRC32 matches the host APK (`21/32` DEXs / 66 KiB on `romagram-full`, `17/32` DEXs / 46 KiB on `romagram-clone`); `cmd package compile -m speed-profile -f` succeeds on both packages.
- Replaced the 12-pass `containsAscii` scan in `ResponseRewriteRules` with a single-pass quote-indexed byte scanner (`mayChange`) and replaced the false-positive `"product_type"` ad marker with `"ad_preview"` so organic feed payloads hit the zero-parse fast path.
- Added lock-free `IdentityRingCache(64)` for hot Tigon passthrough checks and throttled stale buffer cleanup to at most once every 5 seconds in both `RomagramRuntime` and `RomagramHook`.
- Added zero-parse network fast path in `onTigonComplete` (dispatches unmodified bytes immediately and indexes a copy off the network thread); Diagnostics now reports `prefilter fast-path` and `analytics2 dropped` counters.
- Inlined hot bytecode guards directly into patched DEX stubs: `resId == 2131234847` before `RomagramRuntime.onSetImageResource` and `sget-boolean RomagramPrefs.cachedLinkifyComments` before `RomagramRuntime.onIgTextViewSetText`.
- Added 3 new native bytecode patches (total **39/39** sites across 34 classes): `IgAnalytics2TaskBasedUploader.HxZ` and `IGAnalytics2SimpleUploader.HxZ` (dropping Analytics2 batches via `RomagramRuntime.onAnalytics2Upload`) and `IGTigonQuickPerformanceLogger.withMarkers` (no-op when `Disable Analytics` is enabled).
- Updated `.github/workflows/ci.yml` to build `:app:assembleNativePayload` in CI alongside `:app:testDebugUnitTest`, `:app:assembleDebug` and `:patcher:test`.
- Bumped module `versionCode` to 10 and `versionName` to `0.3.1`.

### Verified

- A/B emulator benchmark (`v0.3.0` vs optimized): first cold start `941 ms -> 667 ms` (-29%), 3-run cold-start mean `723 ms -> 636 ms` (-12%), 30 s scroll `p99` `53 ms -> 31 ms` (-41.5%), legacy janky frames `18.03% -> 8.09%`, `Code PSS` `151.8 MiB -> 142.4 MiB` (-9.4 MiB), `prefilter fast-path: 9` (up from `0`).
- `simpleperf` (`task-clock`, 1000 Hz, 11 660 samples, 0 lost) measured total Romagram CPU overhead at `0.09%` (`ResponseRewriteRules.containsAscii`), subsequently replaced with the single-pass scanner in this release.
- Final `0.3.1` APKs verified on Android 15 emulator with unit tests, Python site tests, emoji scan, `zipalign -c -P 16 -v 4`, `apksigner verify`, `speed-profile` compilation and clean clone launch.

## [0.3.0] — 2026-12-28

### Changed — native embedded bytecode patching (no LSPatch)

- Added the `:patcher` Kotlin/dexlib2 CLI subproject (`ApkPatcher`, `DexPatchPrimitives`, `InstagramPatches`, `Main`) that rewrites Instagram 459.1.0.56.68 DEX bytecode directly and ships `romagram-full.apk` and `romagram-clone.apk` without LSPatch, `liblspatch.so`, LSPlant or `assets/lspatch/origin.apk`.
- Added `RomagramRuntime.kt`, a 100% Xposed-free and DexKit-free native runtime invoked directly from 36 patched bytecode sites across 31 classes, using `Application.registerActivityLifecycleCallbacks`, `ComponentCallbacks2` memory trimming, cached Java reflection, and low-power 15 s idle spin-down background executors.
- Decoupled `SettingsDialog` from `RomagramHook` and `DexTargets` via `statsProvider`, `diagnosticsProvider` and `nativeMode = RomagramRuntime.isActive`; native builds report `Mode: native-embedded (no LSPatch)` and omit the DexKit `Rescan` button.
- Added transitive reachability-based pruning of `classes33.dex` in `ApkPatcher.selectReachablePayloadClasses` (with a strict guard forbidding any reachable `de.robv.android.xposed` or `org.luckypray.dexkit` reference), shrinking the payload DEX by keeping only `Ldev/romagram/mod/*` and reachable `Lkotlin/*` classes missing from the host APK.
- Updated `dextricks` `assets/secondary-program-dex-jars/metadata.txt` SHA-1 hashes and appended `Lsecondary/dex32/Canary;` to `dex_manifest.txt`, while stripping stale signatures and baseline profiles.
- Updated `.github/workflows/ci.yml` to run `:app:testDebugUnitTest`, `:app:assembleDebug` and `:patcher:test`.
- Bumped module `versionCode` to 9 and `versionName` to `0.3.0`.

### Added

- Implemented `Carousel Start First` (`KEY_CAROUSEL_START`) natively by patching `X.06ym.A00` and `X.09am.A00` (returning `null` for Pando hash `0x321be811`, `main_feed_carousel_starting_media_id`, when enabled) and `X.01u0.A0f`, plus Xposed fallback parity on `X.01u0.A0f`.

### Verified

- 39 `:app` JUnit tests, 4 `:patcher` JUnit tests and 22 site/repository Python tests pass with zero Kotlin compiler warnings.
- Native `romagram-full.apk` and `romagram-clone.apk` pass `zipalign -c -P 16 -v 4`, `apksigner verify` (`CN=Romagram Release`, v2/v3), contain zero `lspatch`/`origin.apk` entries and zero Xposed/DexKit references in `classes33.dex`.
- Android 15 emulator in-place upgrades (`adb install -r`) verified for both packages: clean boot, telemetry blocking, media indexing, native Download, Diagnostics `Romagram 0.3.0 (9)` / `Mode: native-embedded (no LSPatch)`, toggle restart persistence and clean default restore.

## [0.2.6] — 2026-12-27

### Changed — runtime efficiency, memory and battery

- Extracted pure-JVM hot-path modules: `TelemetryUrlFilter` (zero-allocation `regionMatches` on `URI.host` and `URI.rawPath`), `EndpointClassifier` (O(1) `/api/v1/` check with singleton results), `ResponsePipeline` (`ExposedByteArrayOutputStream` with `Adler32` for heap and direct `ByteBuffer`s, lazy `AdFilter`, `ResponseTransformer` with single-line fast path and parsed-doc reuse, `TransformDedupCache` with immediate hit eviction), and `MediaIndexer` (single-pass user/media indexing, LRU `MediaCache` and `UserDirectory`, pre-normalized download scoring).
- Extended conditional on-demand hook installation (`syncFeatureHooks`) to all 10 optional hooks while keeping UI hooks restricted to the main process; `RomagramPrefs` adds lock-free typed volatile flags alongside the snapshot map.
- Deferred DexKit scanning strictly to Diagnostics -> Rescan (removed cold-start scan from `InstagramAppShell.onCreate`), added cache-only `DexTargets.loadCachedIfAvailable`, and capped manual scan threads to `minOf(2, availableProcessors)`.
- Configured `bgExecutor`, `indexExecutor` and `downloadExecutor` with `allowCoreThreadTimeOut(true)` (15 s idle spin-down) at `Process.THREAD_PRIORITY_BACKGROUND`.
- Registered `ComponentCallbacks2` (`onTrimMemory` / `onLowMemory`) to purge stale response buffers, clear `TransformDedupCache`, trim `MediaCache` and `UserDirectory`, and release the wide Settings banner (`SoftReference` + `BrandAssets.trimMemory()`).
- Stored `BrandAssets` base64 strings as compile-time constants with lazy double-checked decoding; `preload()` decodes `logo` and `downloadIcon` only, leaving `logoWide` lazy until Settings opens.
- Cached reflection lookups for `X.04fl`, `X.04ol`, `X.06BQ`, `X.0fde`, menu hooks, `sun.misc.Unsafe`, `Function0` proxy, icon IDs, localized labels and `ViewPager2`; combined Download view scanning into one `collectScreenSnapshot` pass with a reused `Rect`.
- Diagnostics now shows active optional hooks, dedup hits, passthrough skips and memory trim counts.
- `ResponseTransformer` preserves `ResponseRewriteRules` ASCII marker prefiltering when parsed docs are not needed, exact `Content-Length` padding before trailing newlines, and 0-based 4096-byte chunk dispatch.
- Bumped module `versionCode` to 8 and `versionName` to `0.2.6`.

### Verified

- 39 module JVM tests pass (`BoundedIdentitySetTest`, `EndpointClassifierTest`, `FeedQualityPatcherTest`, `HotPathRulesTest`, `MediaIndexerTest`, `ResponsePaddingTest`, `ResponsePipelineTest`, `TelemetryUrlFilterTest`) with zero Kotlin compiler warnings.
- Site and repository tests pass.

## [0.2.5] — 2026-12-22

### Added

- Romagram version is now visible in the custom settings dialog header (`v0.2.5`) and in Diagnostics (`Romagram 0.2.5 (7)`), read from the module's generated `BuildConfig`, so users can confirm which embedded module version is active without inspecting the APK.

### Verified

- 19 module JVM tests, 22 site/repository tests and house-style check pass. Android 15 emulator upgrades of both full and clone builds show `v0.2.5` in the settings dialog header and `Romagram 0.2.5 (7)` in Diagnostics; telemetry blocking, ad filtering and settings persistence remain intact.

## [0.2.4] — 2026-12-22

### Changed — UI smoothness and reactive overhead removal

- Optional UI hooks now attach only when their toggle is enabled: swipe navigation (`ViewPager2` touch path), external browser (`Activity.startActivity`) and clickable comment links (`TextView.setText`) are no longer hooked on default installs. Enabling a toggle in the settings dialog installs its hook immediately; already-enabled toggles attach after prefs load on app start.
- UI-only hooks (settings row, brand download icon, action bar long press, native download menus, activity lifecycle) are installed only in the main app process, keeping worker processes limited to network/response hooks they can actually use. The diagnostic DexKit scan and brand-asset preload also run only in the main process instead of every worker process at cold start.
- Brand bitmaps (`logoWide`, `logo`, download icon) preload once on the background executor during startup so the first Settings dialog or overflow menu no longer decodes Base64/PNG on the UI thread; decoding is double-checked and thread-safe.
- Download tap view scan replaced three full decor-view traversals with one depth-first pass and a reused `Rect`, and skips irrelevant view class/content-description lookups.
- Response rewriting checks ASCII ad/quality markers directly on the response bytes before UTF-8 decoding, and takes a direct JSON path for single-line bodies; media indexing collects users in the same traversal as media entries instead of walking the parsed tree twice.
- Landing page removed pointer-driven hero parallax, magnetic buttons, phone tilt/glare tracking and their unused CSS variables/layers, so scroll and pointer frames never run JS lerp updates or 3D transforms.
- Landing page scroll progress bar uses a CSS scroll-driven animation where supported (compositor-only, JS skips per-frame style writes), and touch/small screens keep the feature illustrations static while scrolling by disabling continuous SVG paint loops.
- Verified: 19 module JVM tests, 22 site/repository tests and house-style check pass. Desktop/mobile Playwright smoke checks show no console errors or horizontal overflow, compositor-driven progress bar, and static touch SVG vignettes. Android 15 emulator upgrades over v0.2.3 preserve login/settings; default startup installs no swipe/external-browser/linkify hooks, enabling each toggle attaches its hook immediately, swipe lock applies and defaults restore cleanly; Download menu scans in one pass and saves a Reel MP4; the clone build boots without UI hooks or DexKit scans in `:mqtt`.

## [0.2.3] — 2026-12-22

### Changed — performance and battery

- Hot-path preferences snapshot: `isEnabled()` and `getFeedQuality()` read an immutable in-memory snapshot updated by `RomagramPrefs.init` and settings writes instead of querying `SharedPreferences` on every request chunk, touch event and hooked method call.
- Response pipeline plan cache: the request URL, endpoint kind and preference decisions are resolved once per response on the first `X.04ol.A09` chunk instead of reflecting the URL and scanning it again on every 4 KiB chunk; non-rewritten/non-indexable responses now exit after one cached map lookup.
- Response buffering no longer allocates and copies each chunk through a temporary `ByteArray`/duplicate when the `ByteBuffer` has a backing array; `ResponseBuffer` seeds its stream with a bounded chunk-sized capacity.
- Response rewrites prefilter ad and media markers before JSON parsing. Timeline, clips and explore responses without ad markers, and quality rewrites without `image_versions*`/`video_versions`, skip `JSONObject` parsing and serialization entirely; tray/reels streams keep the full parse because they also drop entries with missing users or filtered reel types.
- Twin `X.04ol` dispatchers sharing one `X.04fl` request reuse the transformed response through a bounded identity cache (4 entries / 8 MB, 20-second expiry), so ads and feed-quality JSON is parsed and serialized once per request instead of twice.
- Re-dispatched 4 KiB chunks invoke a cached `Method` for `X.04ol.A09` rather than resolving the overload through `XposedHelpers.callMethod` on every chunk; falls back to `XposedHelpers.callMethod` if reflection is unavailable.
- Telemetry URL matching fast-path: normal API/media/CDN URLs are rejected by case-insensitive marker hints before lowercasing, URI parsing and host/path checks; the complete telemetry match table is preserved in `TelemetryUrlMatcher` and unit tested.
- Swipe navigation sync caches the `ViewPager2` child and applied input state per container, skipping tree walks and reflective `setUserInputEnabled` calls on default gestures and calling it only when the lock state changes.
- Media indexing scans lines without `String.split`, precomputes the directory endpoint, reuses ID-key arrays and checks `media_type` before scanning image/video candidates.
- Romagram indexing, DexKit scan and download threads run at `Process.THREAD_PRIORITY_BACKGROUND`, keeping CPU-heavy work out of the UI/network priority band.

### Verified

- Module JVM tests: 19 tests pass (`BoundedIdentitySetTest`, `FeedQualityPatcherTest`, `ResponsePaddingTest`, `HotPathRulesTest`).
- Android 15 emulator upgrade over v0.2.2 (same release key, login preserved): hooks load, ads filtered, media indexed, Balanced feed quality applied to timeline and Explore, Disable Swipe persisted and logged once across repeated swipes, defaults restored to Auto/off, native Download menu injected and matched the visible post from media cache, MQTT telemetry blocked, zero feed/rewrite/dispatch errors.
- Scripted 25-second Home/Reels scroll stress on the emulator: all runs completed with zero feed/rewrite/dispatch errors. Early network-active runs spent 17.3–20.8 s process CPU vs 23.3–28.6 s before the change (janky frames 35.8–41.4% vs 41.7–61.6%, p99 81–97 ms vs 101–150 ms). The shared emulator is noisy and later loaded runs overlapped, so these are directional observations rather than a controlled power benchmark.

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
