# Paths - Mountain Trail Safety App (Android)

> **Project Repositories:** [Backend (Java / Spring Boot + PostGIS)](https://github.com/Skrilex19/Paths) | **Android App (Kotlin / Jetpack Compose)** *(this repo)*

**Offline-First** Android application for reporting, verifying, and discussing hazards on mountain hiking trails in real time.

## Screenshots

| Trail Map | Report Details | Trail Forum | User Profile |
| :---: | :---: | :---: | :---: |
| <img src="screenshots/map.png" width="200"/> | <img src="screenshots/details.png" width="200"/> | <img src="screenshots/forum.png" width="200"/> | <img src="screenshots/profile.png" width="200"/> |

## Key Features

- **Interactive Map (Mapbox SDK v11.2):** Custom trail style, 11 color-coded vector hazard categories, dynamic clustering with smooth `easeTo` zoom-in, hazard radius circles (`PolygonAnnotation`), multi-select category filter, and place search (`Geocoder`).
- **Offline-First Architecture (Room SQLite + WorkManager):** Caches active reports locally for offline browsing and GPS alerts; queues offline reports with temporary negative IDs and syncs them automatically via `SyncWorker` once internet returns.
- **Background GPS Alerts (`HazardMonitorService`):** Foreground service sending push notifications within 500 m of a hazard and showing an in-app verification prompt within 150 m, with periodic 60s sync and local expiration filtering.
- **Reporting & Photos:** GPS or custom map crosshair location picker, auto-suggested + editable place name, compressed Base64 camera/gallery photos, and a full-screen photo viewer.
- **Trail Forum:** General and report-linked threads with live search, category filters, chat-style replies, and bidirectional navigation between Map and Forum.
- **Account & Security:** Hardware-encrypted JWT storage (`EncryptedSharedPreferences`), email verification, optional 2FA, password change/reset, account deletion, nearby active hikers counter (10 km), and an Admin moderation tab.

## Tech Stack

- **Language & UI:** Kotlin, Jetpack Compose, Material3
- **Maps & Location:** Mapbox Maps SDK v11.2, Google Play Services Location
- **Offline & Background:** Room SQLite (v4), WorkManager, Foreground Location Service
- **Networking & Security:** Retrofit2, OkHttp3 (JWT interceptor), Coroutines, `EncryptedSharedPreferences`

## Local Setup

1. Run the [Paths Backend API](https://github.com/Skrilex19/Paths).
2. Add your Mapbox secret downloads token to `local.properties`:
   ```properties
   MAPBOX_DOWNLOADS_TOKEN=sk.YOUR_MAPBOX_DOWNLOADS_TOKEN
   ```
3. Set your public Mapbox token (`pk....`) in `app/src/main/res/values/strings.xml`.
4. Set `BASE_URL` in `app/src/main/java/io/github/skrilex19/paths/network/RetrofitClient.kt` (`http://10.0.2.2:8080/` for emulator or your PC's LAN IP for a physical phone).
5. Open in Android Studio, sync Gradle, and run (`minSdk 26`).
