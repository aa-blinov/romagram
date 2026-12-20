# Architecture

Romagram is one Xposed module injected into the Instagram process, plus a static landing page and host-APK branding templates. Everything that ships in the module lives under `app/src/main/java/dev/romagram/mod/`; the host APK is a build input produced locally and never committed.

## The shape

| Module | Responsibility |
| --- | --- |
| `app/.../RomagramHook.kt` | Entry point for every Xposed hook: activity lifecycle, Instagram feature hooks, Tigon ad/telemetry pipeline, download indexing, native menu injection, upload quality and host branding |
| `app/.../RomagramPrefs.kt` | Toggle keys, defaults, metadata and SharedPreferences access inside Instagram's data directory |
| `app/.../SettingsDialog.kt` | Native Android AlertDialog with the Romagram wordmark header, toggles, diagnostics and MobileConfig viewer |
| `app/.../BrandAssets.kt` | Base64-embedded PNG bitmaps for in-app logos and download icons because LSPatch `--injectdex` does not merge module resources into the host |
| `app/.../DexTargets.kt` | DexKit diagnostics helpers used to locate obfuscated classes and report scan results |
| `app/src/main/res/` | Module manifest and the module's own launcher icon resource |
| `site/` | Bilingual static landing page (HTML, CSS, JS, self-hosted Onest font and brand images) |
| `tests/` | Stdlib Python tests for site structure, translations, assets, download links and disclaimer copy |
| `scripts/` | Packaging and local preview helpers |

The original host APK inputs (`work/`), patched APK outputs (`out/`), downloaded tools (`tools/`) and compressed APKs are excluded by `.gitignore`.

## The data flow

```
build input: stock Instagram 459.1.0.56.68 base + config.mdpi
   └─ APKEditor merge → work/instagram-459-merged.apk
        └─ APKEditor decode + brand replacements → work/instagram-459-romagram.apk
             └─ LSPatch --injectdex with romagram-module.apk
                  └─ patched APK installed on device

runtime inside Instagram process:
   Activity.onResume / ActionBarTitleViewSwitcher
     └─ SettingsDialog + Romagram settings row in Settings and activity

   Tigon request (X.04fl constructor)
     └─ telemetry URL check → rewrite to http://127.0.0.1:9/blocked

   Tigon response (X.04ol.A09 chunks → A03 completion)
     ├─ buffer by dispatcher instance while suppress/index enabled
     ├─ ad endpoints: rewrite JSON, pad with spaces to original byte length,
     │  re-dispatch in 4096-byte 0-based ByteBuffers
     └─ content endpoints: index media JSON into a bounded in-memory cache
          └─ Download menu item → score visible URL/text → MediaStore.Downloads

   Instagram upload pipeline:
     X.0BW4.A00 → forced true
     X.0gNr.A07 → override 0KEb baseline/mainHigh bitrate to at least 12 Mbps
```

## Decisions worth knowing about

### The ad filter preserves exact byte length

Downstream Tigon listeners size their buffers from `Content-Length`. Shortening the response body causes truncation or JSON parse errors. `transformAdResponse` serializes the filtered JSON and pads the body with ASCII spaces to the exact original byte count, then re-dispatches it in chunks no larger than 4096 bytes.

### Each response chunk is a separate 0-based ByteBuffer

A sliced buffer whose `position` is non-zero breaks listeners that read `ByteBuffer.array()` from index 0. The module allocates a fresh buffer per chunk and flips it before calling `X.04ol.A09`, which fixed `FEED_NOT_LOADING` errors seen when dispatching one large buffer.

### Telemetry blocking lives at multiple layers

`X.06ju.A01` and `X.06jv.A00` build Graph logging URLs; `X.04fl` construction catches any other Tigon request whose URL matches telemetry paths; `X.06BQ` fixes the MQTT analytics endpoint; and `X.00Zl` / `X.0LAb` early crash pings are skipped before they open an `HttpsURLConnection`. Functional GraphQL and media traffic are not matched.

### Download indexing is deliberately bounded

`indexMediaAsync` parses content responses off the main thread with a single background executor, stores at most 400 media entries, and extracts image/video URLs, aliases, captions and owner IDs. Menu download scoring prioritizes the rendered image URL over visible text, then falls back to recent media when no confident match exists.

### Brand assets are embedded as base64 in code

LSPatch `--injectdex` injects DEX only; module resources such as `@drawable/...` are not available in the host process. `BrandAssets.kt` embeds resized PNGs and decodes them once into cached bitmaps. Host-level identity (launcher label, adaptive/legacy icon, hidden top wordmark) is changed by rebuilding the host APK before patching.

### Remote icon overrides are scoped by resource ID

`ImageView.setImageResource` is hooked for one host drawable ID, the native download icon (`2131234847`), and replaced with the Romagram download bitmap. The Story mimicry sheet also sets the bitmap directly for the injected row.

## Boundaries

- Module code may reference Xposed API and DexKit from the host classloader, but must not assume module resources or a standalone app process exist.
- Host APK edits belong in the decoded host workflow and must never be committed.
- Landing page code must stay dependency-free and work from `file://` and GitHub Pages.
- The repository and release artifacts never contain a patched Instagram APK; only the Romagram module, source and documentation are distributed.
