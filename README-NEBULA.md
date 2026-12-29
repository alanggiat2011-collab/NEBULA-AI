# NEBULA AI – source update

## Changes in this update
- Refreshed the application palette for a consistent premium dark/light appearance.
- Rebuilt the bottom navigation as a rounded floating navigation bar with a clear active state.
- Added consistent system status/navigation bar colors for light and dark themes.
- Preserved the existing Activities, AI client, ChatStore, reminder/calendar storage, backup and history implementations.
- Kept HomeActivity and all manifest Activity references intact.

## Project notes
- Android application module: `app`
- Application ID: `com.example.aihomework`
- Compile SDK: 33
- Minimum SDK: 19
- Android Gradle Plugin: 7.0.2

## Build
Open this folder in Android Studio, configure a local Android SDK (API 33 / Build Tools 33.0.0), then sync and build the `app` module.

The uploaded archive did not include a configured Android SDK path or a complete Gradle wrapper distribution. Therefore this environment could perform source/resource consistency checks, but could not produce or verify a new APK. No APK is claimed as built.
