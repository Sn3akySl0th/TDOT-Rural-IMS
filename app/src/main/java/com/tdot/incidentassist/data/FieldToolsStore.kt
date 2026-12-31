package com.tdot.incidentassist.data

import android.content.Context
import org.json.JSONArray
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Stores daily pre-trip truck checklist state, shift start/end timestamps,
 * and editable regional dispatch/emergency phone numbers.
 */
class FieldToolsStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    companion object {
        private const val PREFS_NAME = "tdot_field_tools"
        private const val KEY_SHIFT_START = "shift_start_millis"
        private const val KEY_DRIVER_NAME = "shift_driver_name"
        private const val KEY_TRUCK_NUMBER = "shift_truck_number"
        private const val KEY_SHIFT_ROUTE = "shift_route"
        private const val KEY_START_MILEAGE = "shift_start_mileage"
        private const val KEY_GPS_MILES = "shift_gps_miles"
        private const val KEY_BASE_LAT = "shift_base_lat"
        private const val KEY_BASE_LON = "shift_base_lon"
        private const val KEY_CHECKLIST_DATE = "checklist_date"
        private const val KEY_CHECKLIST_ITEMS = "checklist_items"
        private const val KEY_TMC_PHONE = "tmc_phone"
        private const val KEY_THP_PHONE = "thp_phone"
        private const val KEY_COUNTY_PHONE = "county_phone"

        const val MAX_SHIFT_MILES = 250.0

        val preTripItems: List<String> = listOf(
            "Arrow board & emergency lights",
            "Traffic cones & warning signs",
            "Gasoline & diesel cans",
            "Water / coolant jugs",
            "Jump box & cables",
            "Tire jack, lug wrench & compressor",
            "Absorbent material / spill kit",
            "First aid / emergency medical kit",
            "Two-way radio check"
        )

        val quickCallTemplates: List<Pair<String, String>> = listOf(
            "Request THP / Tow ETA" to
                "TMC, can I get an ETA on THP / rotation tow for my current location?",
            "Abandoned Vehicle Tag" to
                "TMC, vehicle appears abandoned on the shoulder. Tag is on file — please confirm tow/tag status.",
            "Secondary Crash Warning" to
                "TMC, traffic is backing up quickly behind this scene. Requesting overhead sign / SmartWay alert for approaching motorists.",
            "Debris Cleared" to
                "TMC, roadway debris has been removed and all lanes are back open."
        )
    }

    private fun todayKey(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    // --- Shift start/end & operator/truck/mileage assignment ---
    fun getShiftStartMillis(): Long? {
        val v = prefs.getLong(KEY_SHIFT_START, -1L)
        return if (v > 0L) v else null
    }

    fun getDriverName(): String = prefs.getString(KEY_DRIVER_NAME, "").orEmpty()
    fun getTruckNumber(): String = prefs.getString(KEY_TRUCK_NUMBER, "").orEmpty()
    fun getShiftRoute(): String = prefs.getString(KEY_SHIFT_ROUTE, "").orEmpty()
    fun getStartMileage(): Double? = prefs.getString(KEY_START_MILEAGE, null)?.toDoubleOrNull()
    fun getGpsMilesDriven(): Double = prefs.getString(KEY_GPS_MILES, "0.0")?.toDoubleOrNull() ?: 0.0
    fun getShiftBaseLat(): Double? = prefs.getString(KEY_BASE_LAT, null)?.toDoubleOrNull()
    fun getShiftBaseLon(): Double? = prefs.getString(KEY_BASE_LON, null)?.toDoubleOrNull()

    fun saveShiftBaseLocation(lat: Double, lon: Double) {
        prefs.edit()
            .putString(KEY_BASE_LAT, lat.toString())
            .putString(KEY_BASE_LON, lon.toString())
            .apply()
    }

    fun addGpsMiles(deltaMiles: Double): Double {
        if (deltaMiles <= 0.0) return getGpsMilesDriven()
        val updated = getGpsMilesDriven() + deltaMiles
        prefs.edit().putString(KEY_GPS_MILES, String.format(Locale.US, "%.3f", updated)).apply()
        return updated
    }

    fun startShift(
        driverName: String = "",
        truckNumber: String = "",
        shiftRoute: String = "",
        startingMileage: Double? = null
    ): Long {
        val now = System.currentTimeMillis()
        prefs.edit()
            .putLong(KEY_SHIFT_START, now)
            .putString(KEY_DRIVER_NAME, driverName.trim())
            .putString(KEY_TRUCK_NUMBER, truckNumber.trim())
            .putString(KEY_SHIFT_ROUTE, shiftRoute.trim())
            .putString(KEY_START_MILEAGE, startingMileage?.let { String.format(Locale.US, "%.1f", it) } ?: "")
            .putString(KEY_GPS_MILES, "0.0")
            .remove(KEY_BASE_LAT)
            .remove(KEY_BASE_LON)
            .apply()
        return now
    }

    fun switchTruck(newTruckNumber: String) {
        prefs.edit().putString(KEY_TRUCK_NUMBER, newTruckNumber.trim()).apply()
    }

    fun endShift() {
        prefs.edit()
            .remove(KEY_SHIFT_START)
            .remove(KEY_GPS_MILES)
            .remove(KEY_BASE_LAT)
            .remove(KEY_BASE_LON)
            .apply()
    }

    // --- Daily pre-trip checklist (auto-resets each new day) ---
    fun loadCheckedItems(): Set<String> {
        val savedDate = prefs.getString(KEY_CHECKLIST_DATE, null)
        if (savedDate != todayKey()) return emptySet()
        val raw = prefs.getString(KEY_CHECKLIST_ITEMS, null) ?: return emptySet()
        return try {
            val arr = JSONArray(raw)
            buildSet {
                for (i in 0 until arr.length()) {
                    val s = arr.optString(i, "")
                    if (s.isNotBlank()) add(s)
                }
            }
        } catch (_: Exception) {
            emptySet()
        }
    }

    fun saveCheckedItems(items: Set<String>) {
        prefs.edit()
            .putString(KEY_CHECKLIST_DATE, todayKey())
            .putString(KEY_CHECKLIST_ITEMS, JSONArray(items.toList()).toString())
            .apply()
    }

    // --- Editable regional contacts ---
    fun getTmcPhone(): String = prefs.getString(KEY_TMC_PHONE, "").orEmpty()
    fun getThpPhone(): String = prefs.getString(KEY_THP_PHONE, "").orEmpty()
    fun getCountyPhone(): String = prefs.getString(KEY_COUNTY_PHONE, "").orEmpty()

    fun saveContacts(tmc: String, thp: String, county: String) {
        prefs.edit()
            .putString(KEY_TMC_PHONE, tmc.trim())
            .putString(KEY_THP_PHONE, thp.trim())
            .putString(KEY_COUNTY_PHONE, county.trim())
            .apply()
    }
}
