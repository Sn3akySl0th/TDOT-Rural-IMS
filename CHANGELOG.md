# Changelog — TDOT Rural IMS

All notable changes to **TDOT Rural IMS** (`com.tdot.incidentassist`) are documented here.

---

## [0.0.13] (13) — 2026-12-30
### Added
- **One-Tap Tagged Vehicle Updates:**
  - **Map:** Tap any active tagged vehicle pin (`T` / `T!`) to mark it **Still Here** or **Gone** right from the map.
  - **Patrol:** Automatic **TAGGED AHEAD** banner when within 0.5 miles of an active tagged vehicle with **Still Here**, **Gone**, and **Dismiss**.
  - **Android Auto:** Added **Still Here** and **Gone** quick actions on the Tagged Vehicle detail screen (with **Navigate** in the top bar).

---

## [0.0.12] (12) — 2026-12-30
### Added
- **7 Home-Screen Widgets for Field Ops:**
  - Active Stop & Timer, Quick Field Launch, TDOT SmartWay Alerts, Nearest Mile Marker, Shift Summary, Nearest Turnaround, and Weekly Schedule.

---

## [0.0.11] (11) — 2026-12-30
### Improved
- Tightened Patrol top toolbar (compact icons, single-line pills, horizontal scroll safety net) and Log header for narrow phones (360–374dp incl. RedMagic).

---

## [0.0.10] (10) — 2026-12-30
### Fixed & Improved
- Fixed unreadable snackbar notifications with high-contrast dark navy/amber styling and Material 3 typography inheritance.
- Added ERG **Table 3** (Large Spills for 6 common TIH gases, incl. Chlorine UN 1017) on chemical cards, quick charts, and PDF viewer top bar.
- Fixed screen rotation resetting open dialogs & ERG tables by unifying layout composition identity and using `rememberSaveable`.
- Auto-rotated sideways ERG **Table 1 & Table 3** pages upright and full-width in landscape, with a manual 90° rotate button.
- Added responsive side-by-side splash screen layout in landscape orientation.

---

## [0.0.9] (9) — 2026-12-29
### Added
- Enhanced **End-of-Shift Report** (operator, truck, route, mileage, activity breakdown, average scene time, outstanding tagged vehicles).
- **Digital Shift Handoff** dialog with editable notes and one-tap Copy / Share for the incoming operator.

---

## [0.0.8] (8) — 2026-12-29
### Added
- **Predictive Shift Mileage Assistant:** Saves shift base GPS coordinates, calculates estimated return-to-base distance and usable patrol miles, and shows color-coded head-back warnings.

---

## [0.0.7] (7) — 2026-12-29
### Added
- Full-screen **Roadside Safety Mode** with live scene timer, oversized gloved-hand buttons, high-contrast toggle, location sharing, ERG quick jump, and configurable **Safety Check-In Timer** (audible + vibration alert).

---

## [0.0.6] (6) — 2026-12-29
### Added
- Dedicated `tagged_vehicles` Room table (v4 migration) with legacy import, lifecycle statuses, exact 48-hour countdown, recheck counter, duplicate active plate check, **Tagged** tab in Log, and Android Auto integration.

---

## [0.0.5] (5) — 2026-12-29
### Added
- Automatic incident draft saving in Room (`incident_drafts`, v3 migration) with launch **Resume / Discard** recovery dialog.
- **Quick Assist** one-tap shortcuts on Stage 1.
- GPS accuracy & confidence badge (`HIGH` / `MEDIUM` / `LOW`).
- Concurrent SmartWay/Waze refresh with per-feed freshness timestamps.

---

## [0.0.4] (4) — 2026-12-29
### Added
- **Offline ERG 2024 Hazmat Guidebook:**
  - Bundled the complete 392-page **2024 Emergency Response Guidebook** (`erg2024.pdf`) 100% offline.
  - Added fast offline JSON index (`2,767` UN/NA IDs, `63` Orange Guides, `272` Green Table 1 TIH/PIH page links).
  - Added color-coded search results (Yellow UN/NA ID, Orange Guide #, Green `TIH • TABLE 1` badge) with direct Table 1 jump.
  - Added **Snap Placard** camera OCR to scan 4-digit UN/NA numbers straight off hazmat diamonds (temp photo deleted immediately).
  - Added **Placards & Charts** quick-jump tab (How to Use, Placards & Labels, Rail Car Chart, Road Trailer Chart, First Aid, Table 1/2, EV & Lithium Battery Fires, BLEVE Safety, Emergency #s).
  - Built-in pinch-to-zoom offline PDF viewer (`PdfRenderer`) with Prev/Next navigation.
  - One-tap **ERG** access from the **Patrol Dashboard**, **Stage 2 (Scene)**, and **Field Tools**.
- **Version Info & In-App Changelog:**
  - Added `VersionInfoDialog` showing live app version, build number, and full release history inside **Field Tools**.

### Improved
- **Snap Rear Vehicle Scanner:**
  - Switched from low-res `TakePicturePreview` thumbnails to full-resolution temporary `FileProvider` captures (capped at `1920 px`, EXIF-aware, deleted immediately in `finally {}`).
  - Replaced RGB averaging with an **HSV histogram** over lower-mid painted tailgate panels so white vehicles with dark glass/shadows aren't misread as Silver.
  - Added zoomed lower-center OCR pass for small plates, adjacent token merging, and broader TN county/slogan filtering.
  - Now infers **both Make and Model** from distinctive rear model badges (`CAMRY`, `F-150`, `CIVIC`, `RAV4`, `CR-V`, etc.) even when only a logo emblem is shown.

---

## [0.0.3] (3) — 2026-12-28
### Fixed
- **False "OFF HIGHWAY" alerts:** Changed GPS proximity check from nearest single milepost marker to perpendicular distance from the road centerline segment (`low → high`).
- **"Unknown" direction on GPS Suggest:** Retained the last moving GPS bearing (`speed ≥ 3.4 mph`, up to 10 min) so stopping on the shoulder preserves travel direction.
- **Android Auto stability:** Fixed lifecycle/dispatcher and `MessageTemplate.setActionStrip` crashes on `SmartWayEventsCarScreen`, `LogStopsCarScreen`, and `TaggedVehiclesCarScreen`.
- **Compact landscape side rail:** Tightened vertical spacing so the bottom `Log` label fits cleanly on shorter landscape phones.

### Improved
- **Android Auto Patrol HUD:** Upgraded the GPS screen to show route, direction, mile marker, on/off highway status, speed, nearest emergency turnaround, temperature/wind/gusts, and NWS weather alert.

---

## [0.0.2] (2) — 2026-12-26
### Added
- **Free In-App OSRM Routing:** Added neutral `RoutingClient` / `RoutePlan` engine with **Route In-App** buttons on Mile Marker Lookup and Saved Stops.
- Renders a road-following route polyline, destination pin, ETA, remaining distance, and next-turn banner on both the **Map** and **Patrol Dashboard** while keeping all alert/reference layers visible.
- Added [PRIVACY_POLICY.md](PRIVACY_POLICY.md) and optional `keystore.properties` release signing config in `app/build.gradle.kts`.

---

## [1.0.0] (1) — 2026-12-25 / 2026-12-26
### Added
- **Initial Internal Testing Release:**
  - Live Patrol Dashboard with highway shields, mile marker sign, speed limit compliance (`65 / 5-under` & `EMERG • MAX 75`), shift mileage tracking (250-mi limit), weather/wind/NWS alerts, TTS alerts, and night dim mode.
  - Guided 3-stage radio call-in scripts with automatic timestamps (`dispatch`, `arrival`, `scene update`, `clear`) and persistent custom vehicle colors/makes/models.
  - Interactive OSMDroid Street/Satellite map with patrol zone spotlight mask, SmartWay/Waze feeds, posted mileposts, Chrome Custom Tabs cameras, tagged vehicles, and emergency turnarounds.
  - Offline Room stop log with daily stats, CSV export, shareable summaries, and 48-hour tagged vehicle tow alerts.
  - Field Tools (pre-trip checklist, quick dial, radio templates) and read-only Region 1 Google Sheets schedule sync.
  - Adaptive layouts for portrait phones, landscape phones, and unfolded foldables/tablets (`rememberSaveable` state preservation).
  - Android Auto `CarAppService` (`POI`) support.
