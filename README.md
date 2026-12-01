# BwStatsMap — Android Google Maps CSV Data Layer App

Native Android app built with **Kotlin**, **Jetpack Compose**, **Google Maps SDK for Android**, and **Google Maps Android Utility Library** for visualizing CSV-based registry datasets on Google Maps with **clustered markers** and **weighted heatmap overlays**.

## Features Included in Starter Scaffold

- **Google Maps Compose (`maps-compose` + `maps-compose-utils`)**:
  - Toggleable **Clustered Markers** layer (`Clustering`) with tap-to-zoom and marker attribute inspection.
  - Toggleable **Weighted Heatmap** density overlay (`HeatmapTileProvider` + `TileOverlay`).
- **Flexible CSV Importer (`CsvParser`)**:
  - Imports `.csv` files directly from device storage using Android's Storage Access Framework (`OpenDocument`).
  - Auto-detects comma (`,`), semicolon (`;`), and tab (`\t`) delimiters, strips UTF-8 BOM, and supports decimal commas in semicolon-delimited CSVs.
  - Auto-maps common English & German header aliases (`lat`/`latitude`/`breitengrad`, `lng`/`lon`/`longitude`/`laengengrad`, `label`/`name`/`ort`, `category`/`type`/`kategorie`, `region`/`city`/`kreis`/`plz`, `count`/`weight`/`anzahl`).
  - Bundled synthetic demo dataset (`app/src/main/assets/sample_registry_data.csv`) so layers work out of the box.
- **Secure API Key Handling**:
  - Uses Google's `secrets-gradle-plugin` so `MAPS_API_KEY` stays in gitignored `local.properties` and is never committed.

## Prerequisites & Local Setup

1. **Android SDK** (`compileSdk = 35`, `minSdk = 26`) and **JDK 17+**.
2. **Google Maps API Key**:
   - Enable **Maps SDK for Android** in Google Cloud Console.
   - Add your key to `local.properties` in the project root (gitignored):
     ```properties
     sdk.dir=/opt/android-sdk
     MAPS_API_KEY=YOUR_GOOGLE_MAPS_API_KEY
     ```
   - Without a key in `local.properties`, builds still succeed using `local.defaults.properties` (`DEFAULT_API_KEY`) and the app displays an in-app setup banner.

## Build & Test Commands

```bash
# Run unit tests (CSV parser & column mapping)
./gradlew testDebugUnitTest

# Build debug APK
./gradlew assembleDebug

# Output APK path:
# app/build/outputs/apk/debug/app-debug.apk
```

## Expected CSV Format

Any header row containing coordinate columns works automatically. Example:

```csv
id,label,category,region,postal_code,latitude,longitude,count
SAMPLE-001,Stuttgart Mitte,Sporting,Stuttgart,70173,48.7758,9.1829,14
```

Rows missing coordinates are safely skipped and counted in the header summary.
