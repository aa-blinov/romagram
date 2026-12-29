# AGENTS.md — agent context for `romagram`

Romagram is an Xposed/LSPatch module for Instagram 459.1.0.56.68 plus a static bilingual landing page. This file is the quick re-entry surface: commands first, file map second, traps third.

## Run / build / test

```bash
# Repository and site tests (Python 3 standard library only)
python3 -m unittest discover -s tests -v

# Build the Kotlin module (debug-signed local APK)
export JAVA_HOME="/opt/homebrew/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home"
export ANDROID_HOME="/opt/homebrew/share/android-commandlinetools"
./gradlew :app:assembleDebug

# Preview the bilingual landing page
python3 -m http.server -d site 8000

# House-style check (run from a sibling checkout of golden-repo)
python3 ../golden-repo/scripts/housecheck.py --strict .
```

Patching a host APK is intentionally manual and documented in `docs/build.md`; it requires the user's own Instagram APK and LSPatch.

## Where things live

| Path | What it is |
| --- | --- |
| `app/src/main/java/dev/romagram/mod/` | Kotlin module: `RomagramHook.kt`, `RomagramPrefs.kt`, `SettingsDialog.kt`, `BrandAssets.kt`, `DexTargets.kt` |
| `app/src/main/res/` | Module manifest resources, including `drawable-nodpi/romagram_app_icon.png` |
| `site/` | Static bilingual landing page: `index.html`, `style.css`, `site.js`, `assets/` |
| `tests/` | Stdlib Python tests for the site, translations, assets and repository metadata |
| `scripts/` | Packaging and local preview helpers |
| `docs/` | Architecture, build, disclaimer and screenshot notes |
| `work/` | Ignored local workspace: merged/branded host APKs, brand sources and captured screenshots |
| `out/` | Ignored patched APK output directory |
| `tools/` | Ignored local toolchain: LSPatch, APKEditor, JADX, Gradle |

## Traps

- **`--injectdex` is mandatory for LSPatch.** Without it Instagram switches to `MultiDexClassLoaderLight` and crashes with `VerifyError`. The module was built and tested against JingMatrix LSPatch with `-l 2 --injectdex`.
- **The full patched APK must be 16 KiB page-aligned.** Stock LSPatch 1.2 aligns `assets/lspatch/so/*/liblspatch.so` and `assets/lspatch/origin.apk` to 4 KiB only; on 16 KiB page Android builds the dynamic loader rejects `liblspatch.so` and the app crashes at launch. Patch the CLI jar with `scripts/lspatch-align-16k.py` before patching and verify with `zipalign -c -P 16 -v 4`.
- **Android 17 needs LSPatch core `c4a701a` or later.** Stock LSPatch 1.2 (core `e00c5c5`) crashes at launch on Android 17 with `SIGSEGV in liblspatch.so` (`makeFieldWritable` reads a tagged `jfieldID` without decoding it). Build the CLI jar from LSPatch PR #133 / branch `bump-core-android17`; a compatible local jar is `tools/lspatch-v1.2-493-android17-fixed.jar`.
- **The host application label must stay a string resource reference.** Use `@string/string_0x7f130009` set to `Romagram`, never a literal `android:label="Romagram"`. A literal makes `ApplicationInfo.labelRes` 0 and Instagram's `WaitingForStringsActivity` crashes on Android 17 with `String resource ID #0x0`.
- **Sign full builds with the Romagram release key, not LSPatch's test key.** The PKCS12 keystore and password live locally under ignored `work/keystore/` and must be backed up: losing the key means future builds cannot update existing installs with `adb install -r`. Pass `-k work/keystore/romagram-release.p12 "$ROMAGRAM_KEYSTORE_PASSWORD" romagram "$ROMAGRAM_KEYSTORE_PASSWORD"` to the patched LSPatch jar and verify signer `CN=Romagram Release`. Builds signed with the old bundled test key require one uninstall before switching.
- **Do not use `adb uninstall` to update a patched build.** Use `adb install -r` to preserve the logged-in Instagram session. Fresh installations need stock Instagram removed first.
- **Telemetry responses are length-sensitive.** `X.04ol` response chunks must be dispatched as independent 0-based `ByteBuffer` instances. Reusing a sliced buffer with a non-zero position causes `FEED_NOT_LOADING` and JSON errors near byte 4099.
- **Module resources are not merged into the host by LSPatch.** Runtime brand bitmaps are embedded as base64 in `BrandAssets.kt`. Host resources such as the launcher icon and wordmark are changed in the decoded host APK with APKEditor.
- **The top wordmark is intentionally transparent.** The host resource `instagram_wordmark_ig_wordmark_r3_finalize_v1` is replaced with a 1x1 transparent WebP so the feed top bar has no black-and-white label. The launcher label is set to `Romagram` in the host manifest.
- **Every hook is version-specific.** Class names such as `X.0nel`, `X.0nqg`, `X.0Bmj`, `X.0R5p`, `X.0W5Z`, `X.04ol`, `X.04fl`, `X.0BW4` and `X.0gNr` are tied to Instagram 459.1.0.56.68 (versionCode 386514807). Re-verify DexKit anchors after any Instagram update.
- **`X.04ol` response chunks are also buffered for indexing.** Feed efficiency regressions were caused by duplicate dispatcher copies being parsed twice, a shared executor, and unbounded buffers. Keep indexing on `indexExecutor`, deduplicate by request object, and preserve the 4096-byte 0-based dispatch chunks.
- **High Quality Upload has a server limit.** The module logs a 9 to 12 Mbps client transcode increase, but Instagram may still re-encode the published Reel to 720p near 1 Mbps. Do not promise improved server-delivered quality without a fresh measurement.
- **Do not commit APKs, `work/`, `out/` or `tools/`.** They contain large proprietary binaries and local state; `.gitignore` excludes them.
- **Settings changes restart the Instagram task.** `SettingsDialog` compares values on dismiss and calls `restartInstagram`, which clears and recreates the task in place (`FLAG_ACTIVITY_NEW_TASK | FLAG_ACTIVITY_CLEAR_TASK`). Do not go back to killing the process plus AlarmManager relaunch: Android 15/17 blocks that background activity launch with `BAL_BLOCK`. Do not switch the dialog back to "applies immediately" copy or remove the restart path without re-testing task recreation and preference persistence on the emulator.
- **Two package variants share one module.** `com.instagram.android` is the original-package full build; `com.romagram.clone` is the side-by-side clone (label `Romagram Clone`). Clone hosts must rename all provider authorities, app permissions and matching smali authority literals; `xposed_scope` lists both packages and resource lookups try both package names.
- **Response buffering and cache limits are intentional.** `responseBuffers` is capped at 8 bodies / 24 MB total / 8 MB per body with stale eviction and pass-through on overflow; media cache holds 300 entries, the user directory 4000, and identity guard sets are bounded (`BoundedIdentitySet`). Buffer expiry slides on every chunk (`lastActivityAt`) so slow active responses are never evicted mid-body. Do not replace them with unbounded maps.
- **Hot-path fast paths must stay in sync with their full matchers.** `ResponseRewriteRules` prefilter markers must cover every condition in `filter*Doc`/`isAdEntry`; tray/reels streams always take the full parse. `TelemetryUrlMatcher` hints must cover every branch of `isTelemetryUrl`. `RomagramPrefs` writes must update its in-memory snapshot; changes made directly to SharedPreferences would bypass hooks. `HotPathRulesTest` covers these rules.
- **Default toggle values must match between UI and hooks.** `SettingsDialog` reads each `ToggleSpec.defaultValue`; hook call sites must pass the same default to `RomagramPrefs.isEnabled`. `Disable Analytics`, `Remove Ads` and `High Quality Upload` default to `true`. SharedPreferences are initialized in the before-hook of `InstagramAppShell.onCreate` so a disabled default-on toggle also affects first cold-start requests.
- **Feed post quality rewrites media candidates.** `FeedQuality.kt` collapses `image_versions2.candidates` and `video_versions` to one candidate per media object for `saver` (480p), `balanced` (720p) and `high` (1080p); `auto` leaves payloads untouched. Unit tests live in `app/src/test/` and require `org.json:json` and JUnit test dependencies.

## Style / safety rails

- **Always include the version in release asset filenames.** Publish `romagram-<version>.apk`, `romagram-full-<version>.apk`, `romagram-clone-<version>.apk` and matching `.sha256` checksum files, and update `site/index.html` / `site/site.js` download links to `releases/download/v<version>/...` on each release.
- **No emojis** in any tracked file; the house-style checker rejects them.
- **English repository docs, bilingual landing.** README, docs, PRODUCT, DESIGN and AGENTS are English. The landing page keeps every visible string in both `en` and `ru` dictionaries in `site/site.js`.
- **Keep disclaimer visible.** Any public-facing copy that mentions the download must say the APK is self-signed, not affiliated with Meta/Instagram, and carries account-risk warnings.
- **Never silently remove working functionality.** Hooks are anchored to exact build IDs; ask before changing scope.
- **No new runtime dependency without a reason.** The module uses Xposed API 82 and DexKit 2.3.1 only; the landing page uses no external runtime dependencies or CDNs.
- **Landing visual base.** `site/` uses the flat Meta / Instagram Prism Editorial layout (Variant B): white and `#f6f7f9` surfaces, `#0b0d10` ink, `#0064e0` / `#0866ff` actions, self-hosted Onest font, a single frosted prism gradient framing three phone previews (Clean Feed, real `app-settings.png`, Direct safety), and a complete bilingual advantage list. Avoid em dashes, dot separators, decorative badges, and `backdrop-filter`. Keep all visible copy in both `en` and `ru` dictionaries in `site/site.js`.
