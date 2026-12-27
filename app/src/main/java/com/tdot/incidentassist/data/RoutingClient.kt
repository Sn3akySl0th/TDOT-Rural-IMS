package com.tdot.incidentassist.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.Locale
import java.util.concurrent.TimeUnit

data class RoutePoint(
    val latitude: Double,
    val longitude: Double
)

data class RouteStep(
    val instruction: String,
    val roadName: String,
    val distanceMeters: Double,
    val maneuverType: String,
    val maneuverModifier: String
)

data class RoutePlan(
    val destinationLabel: String,
    val destLat: Double,
    val destLon: Double,
    val distanceMeters: Double,
    val durationSeconds: Double,
    val points: List<RoutePoint>,
    val steps: List<RouteStep>
) {
    val distanceMiles: Double get() = distanceMeters / 1609.344

    val formattedDistance: String
        get() = if (distanceMiles < 0.2) {
            "${(distanceMeters * 3.28084).toInt()} ft"
        } else {
            String.format(Locale.US, "%.1f mi", distanceMiles)
        }

    val formattedDuration: String
        get() {
            val totalMins = (durationSeconds / 60.0).toInt().coerceAtLeast(1)
            val hrs = totalMins / 60
            val mins = totalMins % 60
            return if (hrs > 0) "${hrs}h ${mins}m" else "$mins min"
        }

    val nextStep: RouteStep?
        get() = steps.firstOrNull { it.maneuverType != "depart" } ?: steps.firstOrNull()
}

/**
 * Free in-app driving route client backed by OSRM (router.project-osrm.org).
 * Designed around neutral [RoutePlan] models so a full SDK (e.g. Mapbox Navigation)
 * can be swapped in later without rewriting map/dashboard UI.
 */
class RoutingClient(
    private val http: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()
) {
    suspend fun fetchRoute(
        originLat: Double,
        originLon: Double,
        destLat: Double,
        destLon: Double,
        destinationLabel: String
    ): Result<RoutePlan> = withContext(Dispatchers.IO) {
        runCatching {
            val url = String.format(
                Locale.US,
                "https://router.project-osrm.org/route/v1/driving/%.6f,%.6f;%.6f,%.6f?overview=full&geometries=geojson&steps=true",
                originLon, originLat, destLon, destLat
            )
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "TDOTRuralIMS/1.0 (Android)")
                .build()

            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    error("Routing service returned HTTP ${resp.code}")
                }
                val body = resp.body?.string().orEmpty()
                val root = JSONObject(body)
                if (root.optString("code") != "Ok") {
                    error(root.optString("message", "No drivable route found"))
                }
                val routes = root.optJSONArray("routes")
                    ?: error("No routes returned")
                if (routes.length() == 0) error("No route found")

                val route = routes.getJSONObject(0)
                val distance = route.optDouble("distance", 0.0)
                val duration = route.optDouble("duration", 0.0)

                val coords = route.getJSONObject("geometry").getJSONArray("coordinates")
                val points = ArrayList<RoutePoint>(coords.length())
                for (i in 0 until coords.length()) {
                    val pair = coords.getJSONArray(i)
                    points.add(RoutePoint(latitude = pair.getDouble(1), longitude = pair.getDouble(0)))
                }

                val steps = mutableListOf<RouteStep>()
                val legs = route.optJSONArray("legs")
                if (legs != null && legs.length() > 0) {
                    val legSteps = legs.getJSONObject(0).optJSONArray("steps")
                    if (legSteps != null) {
                        for (i in 0 until legSteps.length()) {
                            val s = legSteps.getJSONObject(i)
                            val road = s.optString("name", "").trim()
                            val dist = s.optDouble("distance", 0.0)
                            val maneuver = s.optJSONObject("maneuver")
                            val type = maneuver?.optString("type", "").orEmpty()
                            val modifier = maneuver?.optString("modifier", "").orEmpty()
                            val exitNum = maneuver?.optInt("exit", -1) ?: -1
                            steps.add(
                                RouteStep(
                                    instruction = formatInstruction(type, modifier, road, exitNum),
                                    roadName = road,
                                    distanceMeters = dist,
                                    maneuverType = type,
                                    maneuverModifier = modifier
                                )
                            )
                        }
                    }
                }

                RoutePlan(
                    destinationLabel = destinationLabel.ifBlank { "Destination" },
                    destLat = destLat,
                    destLon = destLon,
                    distanceMeters = distance,
                    durationSeconds = duration,
                    points = points,
                    steps = steps
                )
            }
        }
    }

    private fun formatInstruction(
        type: String,
        modifier: String,
        roadName: String,
        exitNum: Int
    ): String {
        val roadSuffix = if (roadName.isNotBlank()) " onto $roadName" else ""
        val mod = modifier.replace('-', ' ').trim()
        return when (type) {
            "depart" -> if (roadName.isNotBlank()) "Head $mod on $roadName".replace("  ", " ") else "Start route"
            "arrive" -> "Arrive at destination"
            "off ramp" -> if (exitNum > 0) "Take exit $exitNum$roadSuffix" else "Take exit$roadSuffix"
            "on ramp" -> "Take ramp$roadSuffix"
            "merge" -> "Merge $mod$roadSuffix".replace("  ", " ")
            "fork" -> "Keep $mod$roadSuffix".replace("  ", " ")
            "roundabout", "rotary" -> if (exitNum > 0) "Roundabout exit $exitNum$roadSuffix" else "Enter roundabout$roadSuffix"
            "turn", "end of road" -> if (mod.isNotBlank()) "Turn $mod$roadSuffix" else "Turn$roadSuffix"
            "continue", "new name" -> if (roadName.isNotBlank()) "Continue on $roadName" else "Continue straight"
            else -> if (roadName.isNotBlank()) "Head toward $roadName" else "Continue ahead"
        }.trim()
    }
}
