# Parkraum Bad Cannstatt — Android Parking Analytics App

Native Android urban-planning and parking-analytics app (**Kotlin**, **Jetpack Compose**, **Google Maps SDK**) that overlays and spatially matches Bad Cannstatt off-street parking garages (*Parkbauten*) with 22:00 on-street parking utilization segments (*Streckenabschnitte*).

## Bundled GeoJSON Datasets

- `app/src/main/assets/Parkbauten.geojson` — 6 off-street parking garages (`Point`, **EPSG:3857** automatically reprojected to **WGS84** at runtime; 1,549 total spaces).
- `app/src/main/assets/Streckenabschnitte_BadCannstatt_Daten.geojson` — 762 on-street road segments (`MultiLineString`, **CRS84/WGS84**) across zones `Ca1`–`Ca8` (422 surveyed segments with 22:00 capacity & occupancy; 340 unsurveyed segments in `Ca5`–`Ca8`).

## Key Capabilities

- **Automatic CRS Normalization (`CrsReprojector`)**: Detects Web Mercator (`EPSG:3857`) coordinates via CRS header or coordinate bounds and converts them to WGS84 (`EPSG:4326`).
- **Spatial Matching Engine (`SpatialMatchingEngine`)**:
  - Computes exact geodesic **point-to-polyline** distance from every street segment to the nearest parking garage.
  - Configurable walking catchment radius (**200 m / 300 m / 500 m / 750 m**) with walking-time estimate (`1.25×` detour factor).
  - Flags **underserved high-demand hotspots** (`≥ 85%` occupancy outside catchment radius) and aggregates overflow demand per garage and per zone (`Ca1`–`Ca8`).
- **Interactive Google Maps Layers**:
  - Color-coded street segment `Polyline`s (`<70%`, `70–84%`, `85–100%`, `>100%`, `No Data`).
  - Parking garage `Marker`s + translucent catchment `Circle` rings.
  - Dashed nearest-garage match connector lines for overloaded or tapped street segments.
  - Optional demand `HeatmapTileProvider` overlay.
- **Analytics Sheet & Runtime GeoJSON Import**:
  - Overview KPIs, interactive `Ca1`–`Ca8` zone table, and garage catchment summary.
  - Import additional or updated GeoJSON files at runtime via Android Storage Access Framework (`OpenDocument`).

## Setup & Build

1. Enable **Maps SDK for Android** in Google Cloud Console.
2. Add your key to gitignored `local.properties` in the project root:
   ```properties
   sdk.dir=/opt/android-sdk
   MAPS_API_KEY=YOUR_GOOGLE_MAPS_API_KEY
   ```
   (Builds still succeed without a key using `local.defaults.properties`.)
3. Run unit tests & build the debug APK:
   ```bash
   ./gradlew testDebugUnitTest assembleDebug
   ```
   Output APK: `app/build/outputs/apk/debug/app-debug.apk`
