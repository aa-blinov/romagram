# Architecture

Romagram ships as a native embedded bytecode-patched Instagram build (via the `:patcher` Gradle subproject and `RomagramRuntime.kt`) plus an Xposed/LSPatch-compatible module APK (`RomagramHook.kt`), a static landing page and host-APK branding templates. Everything that ships in the module lives under `app/src/main/java/dev/romagram/mod/`; the patcher lives under `patcher/src/main/kotlin/dev/romagram/patcher/`; the host APK is a build input produced locally and never committed.

## The shape

| Module | Responsibility |
| --- | --- |
| `app/.../RomagramRuntime.kt` | Xposed-free, DexKit-free native embedded runtime invoked directly by bytecode patches in `romagram-full.apk` and `romagram-clone.apk`: `Application.registerActivityLifecycleCallbacks`, `ComponentCallbacks2` trimming, cached reflection, ghost/carousel/UI/menu/network handlers and low-power executors |
| `app/.../RomagramHook.kt` | Entry point for the Xposed/LSPatch fallback module (`romagram.apk`): conditional hook activation, main-process gating, activity lifecycle, bounded Tigon response pipeline, telemetry blocking, single-pass download snapshots, native menu injection, upload quality, settings restart and `ComponentCallbacks2` memory trimming |
| `patcher/.../ApkPatcher.kt` | Direct APK/DEX patcher using `dexlib2`: patches affected host DEXs, builds reachability-pruned `classes33.dex` with `Lsecondary/dex32/Canary;`, forbids reachable Xposed/DexKit references, filters `assets/dexopt/baseline.prof` for untouched DEXs, updates `dextricks` `metadata.txt` SHA-1s and `dex_manifest.txt`, and strips stale signatures/profm |
| `patcher/.../BaselineProfileFilter.kt` | Remaps/rechecksums ART `P010` baseline profiles, appends a synthetic `classes33.dex` profile entry, and emits matching `M002` `baseline.profm` metadata (`33/33` on both full and clone) |
| `patcher/.../DexPatchPrimitives.kt` | Bytecode rewriting helpers: `renameAndStub`, `injectBeforeConstructorReturn`, `addOrWrapSetImageResource` (with inlined resource-ID guard) and `buildCanaryClass` |
| `patcher/.../InstagramPatches.kt` | All 81 verified bytecode patch sites across 66 classes for Instagram 459.1.0.56.68 (versionCode 386514807), including `Carousel Start First`, Analytics2 batch drop, Tigon QPL short-circuit, full Ghost Mode, Clean Feed, Hide Meta AI, Like/Call confirmation, UX/QOL hooks, Direct Anti-Delete / View Once, refresh-rate lock, scroll-gated autoplay, Lottie loop clamping, and safe `JobScheduler` gating |
| `patcher/.../PatchAnchors.kt` | Declarative structural anchor specifications (strings, external refs, constants, field counts, method signatures) covering all 65 hooked classes and 80 patch sites without relying on obfuscated names |
| `patcher/.../AnchorResolver.kt` | Single-pass multi-DEX anchor matcher powering `--verify-anchors` and `--resolve-anchors` for porting Romagram to newer Instagram builds |
| `app/.../SmoothnessRules.kt` | Pure-JVM rules for high refresh-rate protection, scroll-velocity autoplay deferral, and decorative Lottie repeat clamping |
| `app/.../UxFeatureRules.kt` | Pure-JVM rules for long-press caption/comment/bio copying, profile avatar view detection, and locale-aware exact post date formatting |
| `app/.../DirectFeatureRules.kt` | Pure-JVM rules and bounded persistent LRU store (`DirectAntiDeleteStore`) for Direct Anti-Delete and View Once mode rewriting |
| `app/.../GhostModeRules.kt` | Pure-JVM matcher for Ghost Mode Direct mutation types (`X.05kt.A0H`) and REST/Tigon Ghost paths |
| `app/.../TelemetryUrlFilter.kt` | Pure-JVM zero-allocation telemetry host and path classifier used on `X.04fl` |
| `app/.../EndpointClassifier.kt` | Pure-JVM zero-allocation `/api/v1/` classifier with pre-allocated singleton results for ad and indexable endpoints |
| `app/.../ResponsePipeline.kt` | Pure-JVM `ExposedByteArrayOutputStream` (with `Adler32`), lazy `AdFilter`, `ResponseTransformer` (single-line fast path, ASCII marker prefilter and parsed-doc reuse), and `TransformDedupCache` |
| `app/.../MediaIndexer.kt` | Pure-JVM single-pass user/media indexer, LRU `MediaCache`, `UserDirectory` and `AvatarDirectory`, and pre-normalized download scoring |
| `app/.../FeedQuality.kt` | Feed post quality levels, `Arrays.fill` padding and allocation-free JSON candidate rewriter |
| `app/.../Bounds.kt` | `BoundedIdentitySet` identity-keyed guard set and lock-free `IdentityRingCache` for hot passthrough checks |
| `app/.../RomagramPrefs.kt` | Toggle keys, defaults, metadata, hot-path immutable snapshot plus lock-free typed flags and SharedPreferences access inside Instagram's data directory |
| `app/.../HotPathRules.kt` | Pure unit-tested single-pass quote-indexed prefilter (`ResponseRewriteRules.mayChange`) and telemetry URL matcher (`TelemetryUrlMatcher`) used on hot hook paths |
| `app/.../SettingsDialog.kt` | Native Android AlertDialog with the Romagram wordmark header, version label, toggles, feed quality selector, diagnostics and MobileConfig viewer; restarts the app when values changed |
| `app/.../BrandAssets.kt` | Compile-time const base64 PNG bitmaps decoded lazily (`SoftReference` wide banner with `trimMemory()`) because LSPatch `--injectdex` does not merge module resources into the host |
| `app/.../DexTargets.kt` | On-demand DexKit diagnostics helper (cache-only lookup without loading `libdexkit.so`, thread-capped manual rescans) |
| `app/src/main/res/` | Module manifest and the module's own launcher icon resource |
| `site/` | Bilingual static landing page (editorial warm-paper HTML, CSS and JS, self-hosted Onest font, layered Aster landscape assets and brand images) |
| `tests/` | Stdlib Python tests for site structure, translations, assets, download links and disclaimer copy |
| `scripts/` | Packaging and local preview helpers |

The original host APK inputs (`work/`), patched APK outputs (`out/`), downloaded tools (`tools/`) and compressed APKs are excluded by `.gitignore`.

## The data flow

```
build input: stock Instagram 459.1.0.56.68 base + config.mdpi
   └─ APKEditor merge → work/instagram-459-merged.apk
        └─ APKEditor decode + brand replacements → work/instagram-459-romagram.apk
             └─ :patcher (native embedded DEX rewrite, no LSPatch)
                  └─ 16 KiB zipalign + apksigner (v2/v3, CN=Romagram Release)
                       └─ patched APK installed on device

   (optional fallback: LSPatch --injectdex with romagram.apk)

runtime inside Instagram process:
   Activity.onResume / ActionBarTitleViewSwitcher
     └─ SettingsDialog + Romagram settings row in Settings and activity

   Tigon request (X.04fl constructor)
     └─ telemetry URL check → rewrite to http://127.0.0.1:9/blocked

   Tigon response (X.04ol.A09 chunks → A03 completion)
     ├─ bounded per-dispatcher buffers (8 bodies, 8 MB each, 24 MB total, 20 s stale)
     │  with pass-through marker when the budget is exhausted
     ├─ ad endpoints/feed quality: rewrite JSON, pad with spaces to original byte
     │  length, re-dispatch in 4096-byte 0-based ByteBuffers
     └─ content endpoints: index media JSON once per request on indexExecutor
          (bounded 4-item queue) into a 300-entry media cache; users capped at 4000
          └─ Download menu item → score visible URL/text → MediaStore.Downloads
             on a separate downloadExecutor

   Settings dialog (on dismiss, if any toggle or quality changed):
     └─ clear and recreate the Instagram task (same process)
          └─ UI reloads; settings writes refresh the in-memory preferences snapshot before the task restarts

   Instagram upload pipeline:
     X.0BW4.A00 → forced true
     X.0gNr.A07 → override 0KEb baseline/mainHigh bitrate to at least 12 Mbps
```

## Decisions worth knowing about

### The ad filter preserves exact byte length and trailing newlines

Downstream Tigon listeners size their buffers from `Content-Length`. Shortening the response body causes truncation or JSON parse errors. `transformResponse` serializes the filtered JSON and pads the body with ASCII spaces to the exact original byte count, then re-dispatches it in chunks no larger than 4096 bytes. Padding is inserted before any trailing newline/whitespace suffix: spaces appended after a final newline would be parsed as a separate blank JSON line and fail with `Empty response body with status code 200`, which showed up as `Couldn't refresh feed` on logged-in feeds until fixed in 0.2.1.

### Each response chunk is a separate 0-based ByteBuffer

A sliced buffer whose `position` is non-zero breaks listeners that read `ByteBuffer.array()` from index 0. The module allocates a fresh buffer per chunk and flips it before calling `X.04ol.A09`, which fixed `FEED_NOT_LOADING` errors seen when dispatching one large buffer.

### Telemetry blocking lives at multiple layers

`X.06ju.A01` and `X.06jv.A00` build Graph logging URLs; `X.04fl` construction catches any other Tigon request whose URL matches telemetry paths; `X.06BQ` fixes the MQTT analytics endpoint; and `X.00Zl` / `X.0LAb` early crash pings are skipped before they open an `HttpsURLConnection`. Functional GraphQL and media traffic are not matched.

### Feed quality and response buffering are bounded

`FeedQualityPatcher` walks content JSON and keeps the largest image/video candidate whose short edge fits the selected tier (`saver` 480, `balanced` 720, `high` 1080), falling back to the smallest candidate if all are larger; `auto` skips the walk. Rewritten bodies keep their original byte length through `ResponsePadding`, which inserts padding spaces before trailing newlines so no blank JSON line is created. `responseBuffers` is capped by count, total bytes, per-body bytes and stale age. Expiry uses the last chunk time (`lastActivityAt`) so an active slow response is not evicted mid-body; stale evictions are marked pass-through so a resumed dispatcher cannot start a partial rewrite. `indexMediaAsync` runs on its own `ThreadPoolExecutor` with a 4-item queue and `DiscardOldestPolicy`, and deduplicates the two dispatcher copies of one response by request object (`X.04fl`). SharedPreferences are loaded in the before-hook of `InstagramAppShell.onCreate`, ahead of startup telemetry, and cached in an immutable in-memory snapshot refreshed on every settings write.

### Hot paths avoid per-chunk reflection, parsing and idle battery drain

`EndpointClassifier` rejects non-API traffic after a single `/api/v1/` check so CDN media and GraphQL chunks pass through immediately with zero allocations. For index-only endpoints, only the first of the two `X.04ol` dispatchers buffers the body (`claimedIndexRequests`). For rewritten endpoints, chunks write directly into `ExposedByteArrayOutputStream` (heap and direct `ByteBuffer`s) with an on-the-fly `Adler32` checksum; `TransformDedupCache` lets the twin dispatcher skip JSON parsing, filtering and padding altogether and immediately removes the entry on hit. `ResponseTransformer` checks `ResponseRewriteRules` ASCII byte markers when parsed docs are not needed, takes a single-line JSON fast path and forwards parsed `JSONObject`s directly to `MediaIndexer.indexParsedDocs` (avoiding a second UTF-8 decode and JSON parse). `TelemetryUrlFilter.isTelemetryUri` matches `URI.host` and `URI.rawPath` directly without allocations; `syncFeatureHooks` installs all 10 optional hooks on demand (UI hooks stay main-process only); DexKit runs strictly on-demand via Diagnostics -> Rescan (capped to at most 2 native threads); executors run at `Process.THREAD_PRIORITY_BACKGROUND` and terminate idle threads after 15 seconds (`allowCoreThreadTimeOut(true)`); and `ComponentCallbacks2` trims `MediaCache`, `UserDirectory`, `TransformDedupCache`, stale buffers and `BrandAssets.trimMemory()` on background/memory pressure.

### Download indexing is deliberately bounded

`indexMediaAsync` parses content responses off the main thread on `indexExecutor`, stores at most 300 media entries, and extracts image/video URLs, aliases, captions and owner IDs. The user alias directory is synchronized and capped at 4000 entries. Menu download scoring prioritizes the rendered image URL over visible text, then falls back to recent media when no confident match exists. Downloads run on a separate `downloadExecutor`; DexKit scans run on `bgExecutor`.

### Settings restart and clone package

`SettingsDialog` snapshots toggles and feed quality on open and compares them on dismiss. Only actual changes trigger `restartInstagram`, which starts the launcher intent with `FLAG_ACTIVITY_NEW_TASK | FLAG_ACTIVITY_CLEAR_TASK | FLAG_ACTIVITY_CLEAR_TOP` to clear and recreate the Instagram task in place. Earlier versions killed the process and relied on an `AlarmManager` `PendingIntent`; Android 15/17 blocks that launch with background activity launch restrictions once the app is no longer foreground. The module registers for both `com.instagram.android` and `com.romagram.clone`; the clone host renames declared authorities, permissions and matching smali authority literals while keeping component class names from the Instagram DEX, and resource lookups try both package names.

### Brand assets are embedded as base64 in code

LSPatch `--injectdex` injects DEX only; module resources such as `@drawable/...` are not available in the host process. `BrandAssets.kt` embeds resized PNGs and decodes them once into cached bitmaps. Host-level identity (launcher label, adaptive/legacy icon, hidden top wordmark) is changed by rebuilding the host APK before patching.

### Remote icon overrides are scoped by resource ID

`ImageView.setImageResource` is hooked for one host drawable ID, the native download icon (`2131234847`), and replaced with the Romagram download bitmap. The Story mimicry sheet also sets the bitmap directly for the injected row.

## Boundaries

- Native embedded builds must contain zero `lspatch`/`origin.apk` entries and zero reachable references to `de.robv.android.xposed.*` or `org.luckypray.dexkit.*` in `classes33.dex`.
- `RomagramHook.kt` (LSPatch fallback) may reference Xposed API and DexKit from the host classloader, but must not assume module resources or a standalone app process exist.
- Host APK edits belong in the decoded host workflow and must never be committed.
- Landing page code must stay dependency-free and work from `file://` and GitHub Pages.
- Release artifacts may include the Romagram module APK and a full patched APK; source and documentation remain in the repository.
