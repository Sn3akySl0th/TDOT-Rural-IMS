package com.tdot.incidentassist.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class TurnaroundPoint(
    val id: Long,
    val route: String,
    val mileMarker: String,
    val note: String,
    val latitude: Double,
    val longitude: Double,
    val createdAtMillis: Long = System.currentTimeMillis()
)

/**
 * Persists driver-mapped emergency median turnaround / crossover points locally.
 * Structured so an official TDOT/E-TRIMS CSV import or Firebase crew sync can plug in later.
 */
class TurnaroundStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    companion object {
        private const val PREFS_NAME = "tdot_turnarounds"
        private const val KEY_POINTS = "turnaround_points"
    }

    fun loadAll(): List<TurnaroundPoint> {
        val raw = prefs.getString(KEY_POINTS, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val lat = o.optDouble("lat", Double.NaN)
                    val lon = o.optDouble("lon", Double.NaN)
                    if (lat.isNaN() || lon.isNaN()) continue
                    add(
                        TurnaroundPoint(
                            id = o.optLong("id", System.currentTimeMillis() + i),
                            route = o.optString("route", ""),
                            mileMarker = o.optString("mm", ""),
                            note = o.optString("note", ""),
                            latitude = lat,
                            longitude = lon,
                            createdAtMillis = o.optLong("createdAt", System.currentTimeMillis())
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun add(point: TurnaroundPoint): List<TurnaroundPoint> {
        val updated = loadAll() + point
        saveAll(updated)
        return updated
    }

    fun delete(id: Long): List<TurnaroundPoint> {
        val updated = loadAll().filterNot { it.id == id }
        saveAll(updated)
        return updated
    }

    private fun saveAll(points: List<TurnaroundPoint>) {
        val arr = JSONArray()
        points.forEach { p ->
            arr.put(
                JSONObject().apply {
                    put("id", p.id)
                    put("route", p.route)
                    put("mm", p.mileMarker)
                    put("note", p.note)
                    put("lat", p.latitude)
                    put("lon", p.longitude)
                    put("createdAt", p.createdAtMillis)
                }
            )
        }
        prefs.edit().putString(KEY_POINTS, arr.toString()).apply()
    }
}
