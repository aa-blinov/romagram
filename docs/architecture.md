# Architecture

Romagram is one Xposed module injected into the Instagram process, plus a static landing page and host-APK branding templates. Everything that ships in the module lives under `app/src/main/java/dev/romagram/mod/`; the host APK is a build input produced locally and never committed.

## The shape

| Module | Responsibility |
| --- | --- |
| `app/.../RomagramHook.kt` | Entry point for every Xposed hook: activity lifecycle, Instagram feature hooks, bounded Tigon response pipeline and telemetry blocking, media indexing/downloads, native menu injection, upload quality, settings restart and host branding |
| `app/.../FeedQuality.kt` | Feed post quality levels and pure JSON rewriter for `image_versions2.candidates` and `video_versions` |
| `app/.../Bounds.kt` | `BoundedIdentitySet` identity-keyed guard set with a hard size cap |
| `app/.../RomagramPrefs.kt` | Toggle keys, defaults, metadata, hot-path in-memory preference snapshot and SharedPreferences access inside Instagram's data directory |
| `app/.../HotPathRules.kt` | Pure unit-tested prefilters for telemetry URLs and response JSON markers used on hot hook paths |
| `app/.../SettingsDialog.kt` | Native Android AlertDialog with the Romagram wordmark header, toggles, feed quality selector, diagnostics and MobileConfig viewer; restarts the app when values changed |
| `app/.../BrandAssets.kt` | Base64-embedded PNG bitmaps for in-app logos and download icons because LSPatch `--injectdex` does not merge module resources into the host |
| `app/.../DexTargets.kt` | DexKit diagnostics helpers used to locate obfuscated classes and report scan results |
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
             └─ LSPatch --injectdex with romagram.apk
                  └─ patched APK installed on device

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

### Hot paths avoid per-chunk reflection and parsing

`X.04ol.A09` receives many 4 KiB chunks per response; resolving the `X.04fl` URL, endpoint kind and preferences on every chunk was wasted CPU. `responsePlans` caches a resolved plan per dispatcher owner, so no-op responses leave after a map lookup and chunk bytes are copied straight from the ByteBuffer backing array into the response buffer. For ads/feed-quality rewrites, `ResponseRewriteRules` checks for relevant JSON markers first: timeline/clips/explore bodies without ad markers and bodies without `image_versions*`/`video_versions` skip `JSONObject` parsing and serialization entirely, while tray/reels streams keep the full parse because they also drop userless or filtered reel entries. Twin dispatchers sharing one `X.04fl` reuse the transformed bytes through a bounded identity cache (4 entries / 8 MB / 20 s), and re-dispatched chunks invoke a cached `Method` instead of looking up the overload for every chunk. `TelemetryUrlMatcher` rejects normal API/media URLs with case-insensitive hints before parsing; `syncSwipePager` caches the `ViewPager2` and applied state per container; indexing, DexKit and download executors run at background thread priority.

### Download indexing is deliberately bounded

`indexMediaAsync` parses content responses off the main thread on `indexExecutor`, stores at most 300 media entries, and extracts image/video URLs, aliases, captions and owner IDs. The user alias directory is synchronized and capped at 4000 entries. Menu download scoring prioritizes the rendered image URL over visible text, then falls back to recent media when no confident match exists. Downloads run on a separate `downloadExecutor`; DexKit scans run on `bgExecutor`.

### Settings restart and clone package

`SettingsDialog` snapshots toggles and feed quality on open and compares them on dismiss. Only actual changes trigger `restartInstagram`, which starts the launcher intent with `FLAG_ACTIVITY_NEW_TASK | FLAG_ACTIVITY_CLEAR_TASK | FLAG_ACTIVITY_CLEAR_TOP` to clear and recreate the Instagram task in place. Earlier versions killed the process and relied on an `AlarmManager` `PendingIntent`; Android 15/17 blocks that launch with background activity launch restrictions once the app is no longer foreground. The module registers for both `com.instagram.android` and `com.romagram.clone`; the clone host renames declared authorities, permissions and matching smali authority literals while keeping component class names from the Instagram DEX, and resource lookups try both package names.

### Brand assets are embedded as base64 in code

LSPatch `--injectdex` injects DEX only; module resources such as `@drawable/...` are not available in the host process. `BrandAssets.kt` embeds resized PNGs and decodes them once into cached bitmaps. Host-level identity (launcher label, adaptive/legacy icon, hidden top wordmark) is changed by rebuilding the host APK before patching.

### Remote icon overrides are scoped by resource ID

`ImageView.setImageResource` is hooked for one host drawable ID, the native download icon (`2131234847`), and replaced with the Romagram download bitmap. The Story mimicry sheet also sets the bitmap directly for the injected row.

## Boundaries

- Module code may reference Xposed API and DexKit from the host classloader, but must not assume module resources or a standalone app process exist.
- Host APK edits belong in the decoded host workflow and must never be committed.
- Landing page code must stay dependency-free and work from `file://` and GitHub Pages.
- Release artifacts may include the Romagram module APK and a full patched APK; source and documentation remain in the repository.
