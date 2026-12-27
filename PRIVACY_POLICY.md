# Privacy Policy — TDOT Rural IMS

**Effective Date:** December 26, 2026  
**App Name:** TDOT Rural IMS (`com.tdot.incidentassist`)  
**Developer Contact:** Chris Lefebvre (clefebvre81@gmail.com)

TDOT Rural IMS is a field utility built for Tennessee DOT Rural HELP patrol workflows. This policy explains what data the app accesses, how it is used, and where it is stored.

---

## 1. Data We Collect & Store

**No developer-hosted servers, user accounts, ads, or tracking SDKs are used.**

All app data you enter or record is stored **locally on your device** (using Android Room database and SharedPreferences):
- Incident logs and call-in timestamps
- Shift details (driver name, truck number, assigned region/route, starting odometer, GPS shift mileage)
- Custom vehicle colors, makes, and models
- Saved emergency turnaround points
- Pre-trip checklist status and quick-dial contacts

This data stays on your device unless **you** explicitly choose to share or export it (for example, via Android's share sheet or CSV export).

---

## 2. Permissions & How They Are Used

- **Precise & Approximate Location (`ACCESS_FINE_LOCATION`, `ACCESS_COARSE_LOCATION`):**
  Used while the app is open (and when connected to Android Auto) to:
  - Look up the nearest TDOT mile marker and posted speed limit
  - Display your position on the map and patrol dashboard
  - Track shift mileage during an active shift
  - Calculate driving routes inside the app
  - Fetch local weather alerts, wind conditions, and corridor incidents
  Location data is **not** sold, shared for advertising, or sent to any developer-owned server.

- **Camera (`CAMERA` — Optional):**
  Used only when you choose the on-device vehicle/plate helper feature. Images are processed **entirely on your device** using Google ML Kit. **Photos are never saved to disk or uploaded to any server.**

- **Internet & Network State (`INTERNET`, `ACCESS_NETWORK_STATE`):**
  Used to retrieve live roadway, map, weather, routing, and schedule data from the third-party services listed below.

---

## 3. Third-Party Services & APIs

When you use corresponding features, the app sends standard HTTPS requests (including approximate or current coordinates when required for the lookup) to the following public services:

| Service | Purpose |
| --- | --- |
| **TDOT ArcGIS / SmartWay** | Milepost lookups, `Smartway_Events`, and `Waze_Smartway` incident feeds |
| **OpenStreetMap / Esri ArcGIS** | Street maps, satellite imagery, and road/place label tiles |
| **OSRM (`router.project-osrm.org`)** | In-app driving route geometry, distance, ETA, and turn steps |
| **National Weather Service (`api.weather.gov`)** | Active weather alerts for your area |
| **Open-Meteo (`api.open-meteo.com`)** | Current wind, gusts, temperature, H/L, and sunrise/sunset times |
| **OpenStreetMap Overpass API** | Posted speed limit lookups |
| **Google Sheets (CSV export)** | Read-only Region 1 crew schedule sync |

The app also provides optional links to open external services (**SmartWay Cameras** via Chrome Custom Tabs, **Google Maps**, and **Waze**). Those services are governed by their own privacy policies.

---

## 4. Data Retention & Deletion

Because all user data is stored locally on your device, you can delete it at any time by:
- Deleting individual entries inside the app, **or**
- Clearing the app's storage in **Android Settings → Apps → TDOT Rural IMS → Storage**, or uninstalling the app.

---

## 5. Children's Privacy

TDOT Rural IMS is a professional roadway-assistance utility intended for adult drivers and is not directed to children under 13.

---

## 6. Changes to This Policy

Updates to this policy will be posted in this repository with a revised **Effective Date**.

---

## 7. Contact

If you have questions about this privacy policy, contact:  
**Chris Lefebvre** — `clefebvre81@gmail.com`
