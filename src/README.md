# Source layout

The Android module keeps the standard Gradle project layout under `app/`:

- `app/src/main/java/dev/romagram/mod/` — Kotlin Xposed module source.
- `app/src/main/res/` — module manifest resources and launcher icon.

The bilingual static landing page lives in `site/`. Keeping the Android module in `app/` preserves the standard Android Gradle layout; this directory is a pointer for readers who expect a top-level `src/` folder.
