# Suro Android Rebrand Guide (Zero-Breakage Patch)

This repository has already been cleanly rebranded from **Metrolist** to **Suro** (`app.suro.music`) with zero changes to core playback, InnerTube, database schemas, or Kotlin package namespaces.

## Summary of Applied Changes

1. **Gradle Application ID (`androidApp/build.gradle.kts`)**
   - Updated `applicationId = "app.suro.music"` (installs side-by-side with Metrolist).
   - Kept `namespace = "com.metrolist.android"` intact so all `R.*`, `BuildConfig.*`, and `IconUtils.MANIFEST_PACKAGE` references continue working with zero broken imports.
   - `AndroidManifest.xml` uses `${applicationId}.media-artwork`, `${applicationId}.fileprovider`, and `${applicationId}.shizuku`, which automatically resolve to `app.suro.music.*`.

2. **Root Project Name (`settings.gradle.kts`)**
   - Updated `rootProject.name = "Suro"`.

3. **Intent Actions (`AndroidManifest.xml`, `shortcuts.xml`, `MainActivity.kt`, `CrashHandler.kt`)**
   - Updated `com.metrolist.music.action.*` to `app.suro.music.action.*` in lockstep across all four files to prevent shortcut/intent collisions when both apps are installed.

4. **App Name & UI Strings (`shared/src/commonMain/composeResources/values/strings.xml`)**
   - Updated `app_name` to `Suro` and `app_name_debug` to `Suro Debug`.
   - Updated user-facing UI labels to `Suro` while keeping all XML `name="..."` resource keys, format placeholders (`%1$s`, `%1$d`), and upstream/path strings (`~/.config/metrolist/matugen.properties`) untouched.

5. **Launcher, Monochrome & Notification Icons (`androidApp/src/main/res/drawable/`)**
   - Replaced `ic_launcher_foreground.xml` with Suro's sculpted emerald 6-segment Bezier `"S"` (`#3BFF88` -> `#26E86E` -> `#1CD15D` -> `#13B34C`).
   - Replaced `app_icon_original_background.xml` with Suro's obsidian radial emerald background (`#040605` + inner emerald glow).
   - Replaced `ic_launcher_monochrome.xml` and `ic_notification.xml` with Suro's monochrome `"S"` silhouette.
   - Updated `values-night/colors.xml` `startup_background` to `#FF000000` (True OLED Black) and `values/colors.xml` `ic_launcher_glyph` to `#FF22E26A`.

## Untouched Core Systems (Guaranteed Zero Breakage)

- `shared/src/commonMain/kotlin/com/metrolist/shared/youtube/` & InnerTube clients (`com.github.MetrolistGroup.innertubex`, `quackjs`)
- `androidApp/src/main/kotlin/com/metrolist/android/playback/` (ExoPlayer, MusicService, SABR, DownloadService, AudioCacheManager)
- `shared/schemas/com.metrolist.shared.db.MusicDatabase/` (Room DB schemas & migrations)
- `listenTogetherProto/` & `com.metrolist.music.listentogether.proto.*`
- `metrolist-auth://discord/callback` Discord OAuth redirect & `metrolist://` deep links

## Build & Verify

```bash
./gradlew :androidApp:assembleFossDebug
# or release:
./gradlew :androidApp:assembleStandardRelease
```
