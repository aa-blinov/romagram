# Build and patch

Romagram targets Instagram 459.1.0.56.68 (versionCode 386514807, arm64-v8a). The build has two artifacts: the Romagram module APK produced from this repository, and a locally patched Instagram APK produced with your own copy of the app. The repository never ships the patched Instagram APK.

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

The debug-signed module APK is written to `app/build/outputs/apk/debug/app-debug.apk`. Copy it to a release asset named `romagram-module.apk` when publishing; the landing page links to `releases/latest/download/romagram-module.apk`.

## Merge the Instagram APK

Merge the base APK with the `config.mdpi` split using APKEditor:

```bash
java -Xmx4g -jar APKEditor.jar m -i splits -o work/instagram-459-merged.apk
```

## Brand the host APK (optional)

The repository's identity work changes the host APK label and icon and hides the stock top wordmark:

1. Decode the merged APK with APKEditor in XML mode.
2. Set the manifest application label to `Romagram` and replace the string resource `string_0x7f130009` with `Romagram`.
3. Replace `mipmap-*/icon.png` with the Romagram app icon at 48, 72, 96, 144 and 192 px and replace `mipmap-*/ig_launcher_background.png` / `ig_launcher_foreground.png` with the adaptive background and foreground at 108, 162, 216, 324 and 432 px. Remove the old monochrome reference from `mipmap-anydpi/icon.xml`.
4. Replace both `drawable-mdpi/instagram_wordmark_ig_wordmark_r3_finalize_v1.webp` and `drawable-night-mdpi/...` with a 1x1 transparent WebP. Replace `drawable-mdpi/ig_logo.png` with the Romagram icon at 96 px.
5. Rebuild with `java -Xmx4g -jar APKEditor.jar b -i decoded -o work/instagram-459-romagram.apk`.

Brand source assets live in `work/romagram_brand/` locally; committed copies used by the site and module are under `site/assets/` and `app/src/main/res/drawable-nodpi/`.

## Patch with LSPatch

`--injectdex` is required. Without it Instagram switches to `MultiDexClassLoaderLight` and crashes with `VerifyError`.

```bash
java -Xmx4g -jar lspatch.jar work/instagram-459-romagram.apk \
  -m app/build/outputs/apk/debug/app-debug.apk \
  -l 2 --injectdex -f -o out
```

The patched APK is written to `out/instagram-459-romagram-487-lspatched.apk`.

## Install and verify

```bash
# Fresh install: remove stock Instagram first (this deletes local app data)
adb uninstall com.instagram.android
adb install out/instagram-459-romagram-487-lspatched.apk

# Updating an existing patched build: keep the login session
adb install -r out/instagram-459-romagram-487-lspatched.apk

adb logcat -s Romagram:* DexKit:* LSPatch:*
```

Open Instagram, sign in, then go to Settings and activity and tap Romagram. The settings dialog can also be opened with:

```bash
adb shell am broadcast -a dev.romagram.mod.OPEN_SETTINGS -p com.instagram.android
```

Preferences are stored inside Instagram's data directory at `/data/data/com.instagram.android/shared_prefs/romagram_prefs.xml` and are readable on an emulator or with root.

## Release checklist

1. Run `python3 -m unittest discover -s tests -v`.
2. Run the golden-repo house-style check.
3. Build the module APK and confirm it is signed with the local debug certificate, not an official signature.
4. Create a GitHub release and upload `romagram-module.apk`.
5. Update `CHANGELOG.md` before tagging.
