# Build and patch

Romagram targets Instagram 459.1.0.56.68 (versionCode 386514807, arm64-v8a). The build has three artifacts, always published with versioned filenames: the Romagram module APK produced from this repository (`romagram-<version>.apk`), a full patched Instagram APK with package `com.instagram.android` (`romagram-full-<version>.apk`), and a clone patched APK with package `com.romagram.clone` and label `Romagram Clone` (`romagram-clone-<version>.apk`), each with a matching `.sha256` checksum file.

`romagram-<version>.apk` is only the Romagram module/payload APK (package `dev.romagram.mod`, version 0.3.7, label `Romagram`). It has no launcher activity and cannot be installed or opened as a standalone app. It contains no Instagram code. Starting with 0.3.0, `romagram-full-0.3.7.apk` and `romagram-clone-0.3.7.apk` are built natively with the `:patcher` Gradle subproject (no LSPatch, no `liblspatch.so`, no `assets/lspatch/origin.apk`). Since 0.3.1, the patcher consumes the R8-minified `nativePayload` APK (`app/build/outputs/apk/nativePayload/app-nativePayload.apk`) so `classes33.dex` shrinks to ~429 KiB while keeping `kotlin.*` names compatible with the host DEXs. Since 0.3.2, `ApkPatcher` also recompresses `STORED` entries under `assets/graphics/**` as `DEFLATED` to recover ~20 MiB of APKEditor bloat. Starting with 0.3.3, `BaselineProfileFilter` remaps patched DEX entries in `assets/dexopt/baseline.prof` and `ZipOutputStream` uses `Deflater.BEST_COMPRESSION`. Starting with 0.3.4, `BackgroundSaver` disables background components by default (plus optional `Disable FBNS / MQTT` for GMS devices), blocks Instagram from re-enabling them, escalates `onTrimMemory(UI_HIDDEN -> MODERATE)`, and disables `ProfiloClassLoadTracer`. Starting with 0.3.5, `:patcher` includes a structural anchor verifier/resolver (`--verify-anchors` / `--resolve-anchors`). Starting with 0.3.6, `:patcher` applies 80/80 hooks across 65 classes, adds refresh-rate lock, scroll-gated autoplay, Lottie loop clamping, surgical zero-DOM JSON splicing, and emits `33/33` `baseline.prof` + `baseline.profm` (`M002`) profiles (including `classes33.dex` hot methods) for both full and clone builds. Starting with 0.3.7, `:patcher` applies 81/81 hooks across 66 classes (adding `X.06h4.A04` to block `JobService` scheduling without disabling them in `PackageManager`), refreshes and validates all `metadata.txt` DEX SHA-1 entries (fixing Clone stale hashes), and ships hardened runtime hooks. `romagram-0.3.7.apk` remains available for optional LSPatch injection.

## Requirements

- JDK 17 or newer (JDK 21 tested).
- Android SDK with platform 35 and build-tools 35.0.0.
- [LSPatch](https://github.com/JingMatrix/LSPatch) JAR.
- Your own legally obtained Instagram 459.1.0.56.68 arm64-v8a base APK and config.mdpi split APK.
- `adb` for installing and capturing logs.

## Build the module

```bash
export JAVA_HOME="/opt/homebrew/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home"
export ANDROID_HOME="/opt/homebrew/share/android-commandlinetools"
export PATH="$JAVA_HOME/bin:$ANDROID_HOME/platform-tools:$PATH"
./gradlew :app:assembleDebug
```

The debug-signed module APK is written to `app/build/outputs/apk/debug/app-debug.apk`. Copy it to a release asset named `romagram.apk` when publishing; the public landing page offers only `romagram-full.apk` and `romagram-clone.apk`, not the module APK.

## Merge the Instagram APK

Merge the base APK with the `config.mdpi` split using APKEditor:

```bash
java -Xmx4g -jar APKEditor.jar m -i splits -o work/instagram-459-merged.apk
```

## Brand the host APK

The repository's identity work changes the host APK label and icon and hides the stock top wordmark. Do not skip this before building the full APK: the module carries the in-app settings dialog and download icon, while the launcher name, launcher icon and hidden top wordmark come from the branded host.

1. Decode the merged APK with APKEditor in XML mode.
2. Point the manifest application label to `@string/string_0x7f130009` and replace that string resource with `Romagram`. Do not set a literal `Romagram` label: a literal leaves `ApplicationInfo.labelRes` at 0, and Instagram's `WaitingForStringsActivity` crashes with `Resources$NotFoundException: String resource ID #0x0` on Android 17 when it calls `getString(labelRes)`.
3. Replace `mipmap-*/icon.png` with the Romagram app icon at 48, 72, 96, 144 and 192 px and replace `mipmap-*/ig_launcher_background.png` / `ig_launcher_foreground.png` with the adaptive background and foreground at 108, 162, 216, 324 and 432 px. Remove the old monochrome reference from `mipmap-anydpi/icon.xml`.
4. Replace both `drawable-mdpi/instagram_wordmark_ig_wordmark_r3_finalize_v1.webp` and `drawable-night-mdpi/...` with a 1x1 transparent WebP. Replace `drawable-mdpi/ig_logo.png` with the Romagram icon at 96 px.
5. Rebuild with `java -Xmx4g -jar APKEditor.jar b -i decoded -o work/instagram-459-romagram.apk`.

Brand source assets live in `work/romagram_brand/` locally; committed copies used by the site and module are under `site/assets/` and `app/src/main/res/drawable-nodpi/`.

## Patch natively with `:patcher` (default since 0.3.0)

Build the R8-shrunk payload APK first (`./gradlew :app:assembleNativePayload`), then run `:patcher` to rewrite Instagram 459.1.0.56.68 DEX bytecode directly, attach a reachability-pruned `classes33.dex`, and preserve `assets/dexopt/baseline.prof` for untouched DEXs:

```bash
# Verify structural anchors against a host APK (fails if any target is missing or ambiguous)
./gradlew :patcher:run --args="--verify-anchors $PWD/work/instagram-459-romagram.apk"

# Print resolved descriptor mapping for porting to a newer Instagram APK
./gradlew :patcher:run --args="--resolve-anchors $PWD/work/instagram-459-romagram.apk"

# Full build (com.instagram.android)
./gradlew :patcher:run --args="../work/instagram-459-romagram.apk ../app/build/outputs/apk/nativePayload/app-nativePayload.apk ../out/romagram-full-raw.apk"
"$ANDROID_HOME/build-tools/35.0.0/zipalign" -f -P 16 4 out/romagram-full-raw.apk out/romagram-full-aligned.apk
"$ANDROID_HOME/build-tools/35.0.0/apksigner" sign \
  --ks work/keystore/romagram-release.p12 --ks-key-alias romagram \
  --ks-pass file:work/keystore/romagram-release.password \
  --v2-signing-enabled true --v3-signing-enabled true \
  --out out/romagram-full-0.3.5.apk out/romagram-full-aligned.apk

# Clone build (com.romagram.clone)
./gradlew :patcher:run --args="../work/instagram-459-clone-host.apk ../app/build/outputs/apk/nativePayload/app-nativePayload.apk ../out/romagram-clone-raw.apk"
"$ANDROID_HOME/build-tools/35.0.0/zipalign" -f -P 16 4 out/romagram-clone-raw.apk out/romagram-clone-aligned.apk
"$ANDROID_HOME/build-tools/35.0.0/apksigner" sign \
  --ks work/keystore/romagram-release.p12 --ks-key-alias romagram \
  --ks-pass file:work/keystore/romagram-release.password \
  --v2-signing-enabled true --v3-signing-enabled true \
  --out out/romagram-clone-0.3.5.apk out/romagram-clone-aligned.apk
```

Omit `--key-pass` when using a single-line password file with `apksigner` (passing both `--ks-pass file:...` and `--key-pass file:...` causes it to read past EOF). Verify both APKs with `zipalign -c -P 16 -v 4` and `apksigner verify --verbose --print-certs`.

## Patch with LSPatch (optional fallback)

`--injectdex` is required. Without it Instagram switches to `MultiDexClassLoaderLight` and crashes with `VerifyError`.

Stock LSPatch 1.2 has two launch crashes on current Android builds. First, on devices with 16 KiB memory pages (Android 16/17 builds and newer flagship phones), the patched app dies at launch because `liblspatch.so` is only 4 KiB-aligned inside the zip; patch the CLI jar so it aligns native libraries and `assets/lspatch/origin.apk` to 16 KiB (4096-byte devices are unaffected). Second, on Android 17 every stock LSPatch 1.2 build crashes in `liblspatch.so` (`makeFieldWritable`) because core `e00c5c5` does not decode tagged `jfieldID`s; build LSPatch with core `c4a701a` or later (PR #133; a compatible jar is kept locally at `tools/lspatch-v1.2-493-android17-fixed.jar`). Then sign the output with the project release keystore (kept privately outside the repository, e.g. `work/keystore/romagram-release.p12`, alias `romagram`):

```bash
python3 scripts/lspatch-align-16k.py tools/lspatch-v1.2-493-android17-fixed.jar tools/lspatch-16k.jar

java -Xmx4g -jar tools/lspatch-16k.jar work/instagram-459-romagram.apk \
  -m dist/romagram-module.apk \
  -l 2 --injectdex -f \
  -k work/keystore/romagram-release.p12 "$ROMAGRAM_KEYSTORE_PASSWORD" romagram "$ROMAGRAM_KEYSTORE_PASSWORD" \
  -o out
```

The patched APK is written to `out/instagram-459-romagram-493-lspatched.apk`.

## Build the clone variant

The clone build keeps the same Instagram 459 code and module but changes the host package to `com.romagram.clone` and the label to `Romagram Clone` so it can be installed alongside an original-package build. Start from the label-fixed branded host APK, decode it with APKEditor in XML mode (this also produces smali), then run:

```bash
python3 scripts/prepare-clone.py /tmp/clone-decoded --label "Romagram Clone"
java -Xmx4g -jar APKEditor.jar b -i /tmp/clone-decoded -o work/instagram-459-clone-host.apk -f
java -Xmx4g -jar tools/lspatch-16k.jar work/instagram-459-clone-host.apk \
  -m app/build/outputs/apk/debug/app-debug.apk \
  -l 2 --injectdex -f \
  -k work/keystore/romagram-release.p12 "$ROMAGRAM_KEYSTORE_PASSWORD" romagram "$ROMAGRAM_KEYSTORE_PASSWORD" \
  -o out
```

The script rewrites the manifest package, all declared provider authorities, app-defined permissions, task affinities and matching hardcoded authority literals in smali while leaving component class names untouched. It never edits `work/` inputs or the keystore. The clone output is written next to the original patched APK in `out/`; copy the clone patched APK to the release asset name `romagram-clone.apk` and verify `zipalign -c -P 16 -v 4` and the `CN=Romagram Release` signer before publishing. Both packages are listed in `xposed_scope`, and runtime resource lookups try both `com.instagram.android` and the current package name. Never publish the keystore or its password. Back the keystore up: every future full build must use the same key or existing installs cannot update with `adb install -r`. The 16 KiB rebuild of v0.1.0 was the first build signed with this key; earlier full builds used LSPatch's bundled test key, so switching from those requires uninstalling the old app once.

Verify the zip alignment and signer before publishing:

```bash
JAVA_HOME="/opt/homebrew/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home"
"$ANDROID_HOME/build-tools/35.0.0/zipalign" -c -P 16 -v 4 out/instagram-459-romagram-493-lspatched.apk
"$ANDROID_HOME/build-tools/35.0.0/apksigner" verify --verbose --print-certs out/instagram-459-romagram-493-lspatched.apk
```

`zipalign` must end with `Verification succesful` and show every `assets/lspatch/so/.../liblspatch.so` entry as `(OK)`. `apksigner` must report signer `CN=Romagram Release`, not `CN=xiawanli`.

## Install and verify

### What to do with the old app

- **Updating an existing Romagram-patched Instagram:** do not uninstall the old app. Install the new patched APK over it with `adb install -r out/instagram-459-romagram-493-lspatched.apk`. The update keeps the Instagram login session and app data. Do not run `adb uninstall` or clear app storage.
- **Switching from an early full build signed with LSPatch's test key:** the release-key signature differs, so Android rejects an in-place update (`INSTALL_FAILED_UPDATE_INCOMPATIBLE`). Uninstall the old Romagram build once, then install the release-key build; future builds signed with the same release key update normally with `adb install -r`.
- **First install over stock Instagram:** Android will reject the patched APK because the signature differs from the store version. Remove stock Instagram once with `adb uninstall com.instagram.android`, then install the patched APK. Uninstalling erases local Instagram data and signs you out, so back up anything you need first.
- **Old APK files:** after a successful update you can delete the old patched APK from your computer. Do not delete the installed app through `adb uninstall` just to update it, and do not try to install a patched build over stock Instagram without removing stock first.
- **Module APK:** `romagram.apk` is the module only. Installing it directly on Android does nothing useful because it has no launcher activity; apply it during the LSPatch step above.

```bash
# First install on a device with stock Instagram (erases local Instagram data)
adb uninstall com.instagram.android
adb install out/instagram-459-romagram-493-lspatched.apk

# Updating an existing patched build (keeps login and app data)
adb install -r out/instagram-459-romagram-493-lspatched.apk

adb logcat -s Romagram:* DexKit:* LSPatch:*
```

Open Instagram, sign in, then go to Settings and activity and tap Romagram. The settings dialog can also be opened with:

```bash
adb shell am broadcast -a dev.romagram.mod.OPEN_SETTINGS -p com.instagram.android
```

Preferences are stored inside Instagram's data directory at `/data/data/com.instagram.android/shared_prefs/romagram_prefs.xml` (or `/data/data/com.romagram.clone/shared_prefs/romagram_prefs.xml` for the clone build) and are readable on an emulator or with root. Closing the Romagram settings dialog after changing a toggle or feed quality updates the in-memory snapshot and clears and recreates the Instagram task so the UI reloads; hooks read the new snapshot values on launch without per-call SharedPreferences IO. Killing the process and relaunching through an alarm is blocked by Android 15/17 background activity launch rules, so the restart happens in place.

## Release checklist

1. Run `python3 -m unittest discover -s tests -v`.
2. Run the golden-repo house-style check.
3. Build the module APK and confirm it is signed with the local debug certificate, not an official signature.
4. Patch the branded host APK with the 16 KiB-aligned LSPatch jar, sign it with the Romagram release keystore (`CN=Romagram Release`), and confirm `zipalign -c -P 16 -v 4` passes.
5. Create a GitHub release and publish all three APKs with versioned filenames: `romagram-<version>.apk`, `romagram-full-<version>.apk`, `romagram-clone-<version>.apk`, and a matching `.sha256` checksum file next to each APK. Keep `site/index.html` and `site/site.js` download URLs pinned to `releases/download/v<version>/...`.
6. Update `CHANGELOG.md` before tagging.
7. On the emulator, install both variants, open Romagram settings through the broadcast opener, change a toggle and feed quality, then confirm dismissing the dialog recreates the Instagram task and the values persist and apply.
