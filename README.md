# GMaps Route

An Android app for planning and navigating walking routes from Google Maps shared lists using Valhalla routing, MapLibre Compose maps, and local Room persistence.

## Core Features

1. **Google Maps List Import**: Import shared lists via the Android Share Sheet (`ACTION_SEND`) or paste a shared URL. Uses `OkHttp` + JSON parsing to extract places cleanly without WebViews.
2. **GPS Distance & Auto-Selection**: Automatically calculates live GPS distance to each place using `FusedLocationProviderClient` and auto-selects places within your configured radius (adjustable in **Settings**, default 5 km).
3. **Valhalla Route Optimization**: Optimizes walking routes using the public Valhalla Optimized Route API (`https://valhalla1.openstreetmap.de/optimized_route`, `pedestrian` costing). Includes an optional **"Return to current position"** toggle for round trips (defaulting to open routes).
4. **Interactive Map Preview**: Visualizes your current location, selected/skipped pins, and walking route lines/arrows using MapLibre Compose with layer click handling and `animateCameraToBounds`.
5. **Editable Route Names**: Easily edit route titles directly in the TopAppBar on both the planning and optimized route screens before or after saving.
6. **Saved Routes Management**: Save optimized routes to a local Room database with support for updates and alphabetical sorting (`ORDER BY title COLLATE NOCASE ASC`).
7. **Persistent Navigation Notification**: Provides a persistent notification with **Previous**, **Next**, **Finish** controls and a **Navigate** action that opens the Google Maps directions planning view with walking mode preselected.

## Tech Stack & Architecture

- **Language & Runtime:** Kotlin 2.4+ with KSP, Coroutines & Flows.
- **Android SDK:** Min SDK 26, Target SDK 37, Compile SDK 37.
- **UI Framework:** Jetpack Compose + Material 3 (Single-Activity architecture via `MainActivity` and Jetpack Navigation 3).
- **Dependency Injection:** Hilt (`@HiltAndroidApp`, `@AndroidEntryPoint`, `@HiltViewModel`).
- **Database:** Room + KSP (`exportSchema = true`).
- **Key-Value Storage:** Jetpack DataStore Preferences.
- **Networking:** Retrofit + OkHttp + Moshi codegen.
- **Mapping:** MapLibre Compose (`org.maplibre.compose`).
- **Logging:** Timber.

## Setup & Building

1. Open `gmapsroute/` in Android Studio (AGP 9.4.1+, Gradle 9.6.1+, JDK 17, Android SDK 37).
2. Build and run using Gradle wrapper:
   ```bash
   ./gradlew assembleDebug
   ./gradlew test
   ```
