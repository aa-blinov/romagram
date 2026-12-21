# Disclaimer and third-party notice

Romagram is an independent community project created as a personal tool and shared so other people can try it. Read this page before downloading or installing anything.

## No affiliation

Romagram is not affiliated with, endorsed by, sponsored by, or approved by Meta Platforms, Inc., Instagram, Google, or any other platform vendor. Instagram and Meta are trademarks of their respective owners. All product names are used only to describe compatibility with a specific app build.

## Self-signed package

The downloadable Romagram builds, including `romagram.apk`, `romagram-full.apk` and `romagram-clone.apk`, are self-signed community builds: the module uses the Android debug certificate and the full and clone patched builds use the project's own self-signed release key (`CN=Romagram Release`). They are not signed by Meta, Google Play, or any recognized store authority. Android and Google Play Protect may display a warning about an unknown developer, and some devices may require enabling installation from an unknown source or disabling Play Protect scanning for the install to complete.

`romagram.apk` is only the module. It is not a standalone app and has no launcher activity, so it cannot be installed or opened on its own. It is also not the Instagram app: it must be injected into a patched copy of Instagram on your own device. When updating an existing patched build, install over it with `adb install -r` and do not uninstall it; uninstalling removes the app and its login data. Removing stock Instagram is only for the first switch to a patched build.

`romagram-full.apk` is the complete patched build for Instagram 459.1.0.56.68 (arm64-v8a) under package `com.instagram.android`. Install it with `adb install -r` over an existing patched build, or remove stock Instagram first when switching from the store version. Builds from before the release-key switch were signed with LSPatch's bundled test key and must be uninstalled once before installing the release-key build; later updates signed with the same release key install over the top and keep data.

`romagram-clone.apk` is the same patched build under package `com.romagram.clone` with label `Romagram Clone` and separate provider authorities and permissions. It can be installed alongside `romagram-full.apk` or stock Instagram on devices that allow it. It carries the same self-signed warning and account-risk warnings; installing a second patched client does not reduce the risk of using your main account.

## Patched builds

Release assets can include the self-signed Romagram module (`romagram.apk`), the original-package full patched build (`romagram-full.apk`) and the clone-package build (`romagram-clone.apk`) prepared for Instagram 459.1.0.56.68 (arm64-v8a). To patch your own copy instead, obtain Instagram 459.1.0.56.68 from a legitimate source and apply LSPatch in `--injectdex` mode. Redistribution of third-party binaries may be subject to copyright and platform terms.

## Account and terms-of-service risk

Modifying or patching Instagram may violate Instagram's Terms of Service and community guidelines. Consequences can include temporary restrictions, feature limitations, or permanent account suspension. Use a secondary account for testing, keep backups of content you care about, and do not install Romagram on an account you cannot afford to lose. The maintainer does not accept responsibility for account actions taken by Instagram.

## Compatibility and warranty

Every hook is anchored to Instagram 459.1.0.56.68 (versionCode 386514807, arm64-v8a). Other versions, other ABIs, or future updates may crash, silently skip hooks, or behave differently. The project is provided as-is under the MIT License without warranties of fitness, stability, security, or compatibility. Some features have known limits, including server-side Reel re-encoding and Story video cache fallback; these are documented in the README and docs.

## Download safety

Download releases only from the official repository `https://github.com/aa-blinov/romagram` and its GitHub Releases page. A signed or re-uploaded APK from a third-party mirror can be modified with malware or unwanted analytics. Verify the checksum published with the release and the repository source before installing.

## Privacy

Romagram runs inside the Instagram process. It changes network requests locally and stores toggle values in Instagram's own shared preferences file. It does not operate a server, collect accounts, or send telemetry to the maintainer. Third-party dependencies are limited to Xposed API and DexKit as listed in `app/build.gradle.kts`, plus the Onest font under SIL OFL 1.1 for the landing page.
