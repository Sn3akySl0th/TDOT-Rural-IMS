# TDOT Rural IMS

**TDOT Rural Incident Management System** is an Android and Android Auto field companion app built for Tennessee DOT Rural HELP patrol drivers. It combines a live patrol dashboard, guided 3-stage radio call-in scripts with automatic timestamps, interactive corridor mapping, SmartWay/Waze alerts, shift tracking, tagged-vehicle 48-hour tow monitoring, and crew schedule lookup.

> **Disclaimer:** This is an independent field utility built for Rural HELP workflows and is not an official TDOT software release.

---

## Features

### Patrol Dashboard
- **Live Mile Marker HUD:** Highway-shield hero sign (`Interstate` / `US` / `TN`) with real-time GPS mile marker lookup, direction/heading, and off-highway warning.
- **Speed Compliance Monitor:** Live speed readout with OSM posted speed limit lookup, `65 MPH / 5-under` normal target, and a one-tap toggle to **`EMERG • MAX 75`** for emergency response.
- **Shift Management:** Start/end shifts directly from the dashboard with driver name, truck number, truck switching, starting odometer, and live GPS mileage tracking against the **250-mile shift limit**.
- **Dynamic Region & Route Selection:** Official TDOT Rural HELP coverage corridors for Regions 1–4 (Knoxville, Chattanooga, Nashville, Memphis).
- **Weather & Context Strip:** Local time, sunrise/sunset countdown, Open-Meteo temperature/wind/gusts, freezing banner (`≤ 34°F`), and NWS active weather alerts.
- **Live Alerts & TTS:** Collapsible, ranked corridor alerts (SmartWay + Waze + Weather) filtered to your assigned area or all of Tennessee, with optional spoken alerts, night dim mode, and one-tap **Share Location** / **Turnaround** logging.

### Guided Incident Workflow (Stages 1–3)
- **Sticky Radio Script Panel:** Always visible across **Arrival**, **Scene**, and **Closing** tabs with a live incident timer.
- **Automatic Call-In Timestamps:** Records `dispatchTime`, `arrivalTime`, `sceneUpdateTime`, and `clearTime` automatically as you copy scripts, with a one-tap copy-all-times summary.
- **Custom Options Memory:** User-entered vehicle colors, makes, and models persist for future stops.
- **Field Helpers:** Quick Clearance reminder (`T.C.A. 55-10-117`), voice dictation, comment card tracking, and ML Kit vehicle plate/photo scanning support.

### Interactive Map & SmartWay
- **OSMDroid Map with Street & Satellite Views:** Esri World Imagery (up to zoom `19`) with transparent road and place-label overlays (`EsriWorldTransportation` & `EsriWorldBoundariesAndPlaces`).
- **Patrol Zone Spotlight:** Darkened mask outside your assigned region/corridor plus a road-following highlight polyline for `I-140: Exit 5 – Exit 11`.
- **Map Layers:** SmartWay events, Waze alerts, posted mileposts, tagged vehicles (highlighting overdue `>48h` tows), and crew-mapped emergency turnarounds (`U` pins).
- **SmartWay Cameras:** Opens live `smartway.tn.gov` camera feeds in Chrome Custom Tabs.
- **Mile Marker Lookup:** Search any route/mile marker and jump straight to it on the map or hand off to Google Maps / Waze navigation.

### Stop Log & Tagged Vehicles
- **Local Room Database:** Offline-first incident history with daily stats, **Share Summary**, and **CSV Export**.
- **48-Hour Abandoned Vehicle Tracking:** Flags tagged vehicles past the 48-hour tow window on the Log, Patrol Dashboard, Map, and Android Auto.

### Field Tools & Region 1 Schedule
- **Daily Pre-Trip Checklist**, quick-dial numbers (`911`, `511`, editable contacts), and follow-up radio templates.
- **Live Schedule Sync:** Read-only sync from the Region 1 Google Sheet with Week and Day dropdowns, driver/route search, weekly match summary, and one-tap route fill when starting a shift.

### Android Auto
- Car App Library screens for **GPS Mile Marker** (with weather/wind), **SmartWay Events** (filtered to assigned region), **Stop Log**, **Tagged Vehicles** (48h overdue tracking), and **Incident Details**.

### Adaptive Layouts
- **Portrait phones (`< 600.dp`):** Bottom `NavigationBar` and single-column scrollable dashboard.
- **Landscape phones (`≥ 600.dp`, `< 500.dp` height):** Compact scrollable side rail so all 6 tabs fit cleanly without clipping.
- **Unfolded foldables & tablets (`≥ 600.dp`, `≥ 500.dp` height):** Full Material 3 `NavigationRail` and a side-by-side two-pane Patrol Dashboard (HUD on the left, full-height live map on the right).
- Preserves active tab and splash state across folding, unfolding, and rotation via `rememberSaveable`.

---

## Tech Stack

| Component | Library / Version |
| --- | --- |
| Language & UI | Kotlin `2.3.0`, Jetpack Compose (BOM `2025.05.00`), Material 3 |
| Build & SDK | AGP `9.5.3`, `minSdk 26`, `compileSdk / targetSdk 36`, Java `17` |
| Persistence | Room `2.7.1` (KSP `2.3.10`), SharedPreferences stores |
| Mapping | OSMDroid `6.1.20` (Street + Esri Satellite/Reference layers) |
| Networking & Location | OkHttp `4.12.0`, Coroutines `1.10.2`, Play Services Location `21.3.0` |
| Android Auto | `androidx.car.app:app` & `app-projected` `1.8.0` |
| Vision & Browser | ML Kit Text Recognition `16.0.1` / Image Labeling `17.0.9`, AndroidX Browser `1.10.0` |

---

## Project Structure

```text
app/src/main/java/com/tdot/incidentassist/
├── MainActivity.kt               # Splash screen, adaptive NavigationBar / Rail, tab host
├── TdotApp.kt                    # Application entry point, Room & OSMDroid cache setup
├── auto/                         # Android Auto CarAppService and car screens
├── data/                         # Room DB, TDOT/NWS/Open-Meteo/Overpass API client, stores, schedule sync
├── domain/                       # Radio script builder, reference data, vehicle snap analyzer
└── ui/                           # Patrol dashboard, Stages 1–3, map, log, schedule, field tools, theme
```

---

## Getting Started

1. **Prerequisites:** Android Studio (latest stable supporting AGP `9.5.3` and JDK `17`), Android SDK `36`.
2. **Clone the repository:**
   ```bash
   git clone https://github.com/Sn3akySl0th/TDOT-Rural-IMS.git
   ```
3. **Open in Android Studio:** Let Gradle sync dependencies automatically. (The app's offline assets, including `erg2024.pdf` and `erg2024_index.json`, are included in the repo.)
4. **Build & Run:**
   - Run directly from Android Studio on a connected device or emulator (`app` run configuration).
   - Debug APK output: `app/build/outputs/apk/debug/app-debug.apk`.

### Moving to Another PC (Release Signing & Secrets)
Git intentionally excludes local machine files and signing secrets via `.gitignore`. To build **signed Google Play releases (`.aab`)** on a new PC:
1. Copy your **release keystore** (`.jks` / `.keystore`) and **`keystore.properties`** from your old PC (or password manager / encrypted backup) to the new PC — **never commit them to Git**.
2. If recreating `keystore.properties`, copy `keystore.properties.example` to `keystore.properties` and fill in `storeFile`, `storePassword`, `keyAlias`, and `keyPassword`.
3. Note that local device/app data (Room stop logs, drafts, tagged vehicles, shift settings) lives on your Android phone, not in the repo.
4. Build the Play bundle in Android Studio via **Build → Generate Signed Bundle / APK...** (or `:app:bundleRelease`).

---

## Data Sources

- **TDOT ArcGIS / SmartWay:** Live mileposts, `Smartway_Events`, and `WAZE/Waze_Smartway` feeds
- **Esri ArcGIS Tiles:** `World_Imagery`, `World_Transportation`, and `World_Boundaries_and_Places`
- **National Weather Service (`api.weather.gov`):** Active weather alerts
- **Open-Meteo:** Current wind, gusts, temperature, daily H/L, and sunrise/sunset times
- **OpenStreetMap Overpass API:** Posted speed limit lookups (returns unavailable when unmapped rather than guessing)
- **Google Sheets (CSV export):** Read-only Region 1 schedule sync
- **ERG 2024:** Bundled offline in `app/src/main/assets/erg2024.pdf` & `erg2024_index.json`
