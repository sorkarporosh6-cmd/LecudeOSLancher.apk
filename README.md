# LiquidOS Launcher

Native Android launcher concept built with Kotlin and Jetpack Compose. This is an evolving starter project, not a verified production release.

## Implemented in this source snapshot
- HOME/DEFAULT launcher intent filters and default-home request flow
- Installed launcher app discovery through PackageManager
- Launch apps, app info, hide/unhide, remove home shortcut, add to dock
- Home pages with horizontal pager and page controls in edit mode
- App drawer grid and name filtering
- Basic folder creation by dropping one app onto another (interaction is still rudimentary); folder rename/delete and preview
- Dark/light appearance, accent palette, column and icon-size sliders
- Motion preset selector (currently preference UI; not all motion presets drive every animation)
- Wallpaper document picker, URI persistence attempt, and wallpaper rendering with dim overlay
- Settings backup JSON export and import through Android document picker
- Local SharedPreferences persistence

## Not complete / not verified
- Native Android AppWidgetHost/picker/resize/lifecycle integration
- Reliable coordinate-based drag/drop and complete home layout editor
- Full launcher layout persistence for every placement and collision behavior
- Complete Spotlight/gesture mapping engine; current vertical swipe opens app drawer
- Icon pack/custom icon mapping, adaptive wallpaper colors, built-in wallpapers
- Advanced glass blur/effects and per-surface controls
- Notification badges
- Complete accessibility audit, automated tests, performance testing
- Gradle wrapper and verified APK build/release signing

## Build
Open this folder in Android Studio, allow Gradle sync, then run the app on an Android device/emulator. No APK build has been verified in the generation environment.
