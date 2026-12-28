package com.tdot.incidentassist.data

import com.tdot.incidentassist.domain.ReferenceData
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.round
import kotlin.math.sin
import kotlin.math.sqrt

data class MilepostRecord(
    val routeId: String,
    val routeCode: String,
    val routeName: String,
    val milepost: Double,
    val measureMile: Double,
    val latitude: Double,
    val longitude: Double
)

data class GpsSuggestion(
    val routeName: String,
    val routeCode: String,
    val direction: String,
    val mileMarker: String,
    val nearestPostLow: Double,
    val nearestPostHigh: Double,
    val distanceMeters: Double,
    val latitude: Double,
    val longitude: Double,
    val note: String
)

sealed class MileMarkerLookupResult {
    data class Found(
        val latitude: Double,
        val longitude: Double,
        val routeName: String,
        val mileMarker: Double,
        val lowPost: Double,
        val highPost: Double,
        val interpolated: Boolean
    ) : MileMarkerLookupResult()

    data class UnsupportedRoute(val message: String) : MileMarkerLookupResult()
    data class NotFound(val message: String) : MileMarkerLookupResult()
    data class Error(val message: String) : MileMarkerLookupResult()
}

data class SmartWayEvent(
    val objectId: Long,
    val eventType: String,
    val eventSubtype: String,
    val description: String,
    val direction: String,
    val vehicleImpact: String,
    val hasClosure: Boolean,
    val countyName: String,
    val latitude: Double,
    val longitude: Double,
    val startDateMillis: Long?
)

data class WazeAlert(
    val objectId: Long,
    val type: String,
    val subtype: String,
    val description: String,
    val street: String,
    val city: String,
    val reliability: Int,
    val reportRating: Int,
    val latitude: Double,
    val longitude: Double
)

data class WeatherAlertSummary(
    val event: String,
    val headline: String,
    val severity: String
)

data class WindSummary(
    val speedMph: Int,
    val gustsMph: Int,
    val directionDeg: Int,
    val tempF: Int? = null,
    val highF: Int? = null,
    val lowF: Int? = null,
    val condition: String = "",
    val sunriseIso: String = "",
    val sunsetIso: String = ""
)

/**
 * Pure interpolation math kept open for unit testing without network calls.
 */
object MilepostMath {
    private const val EARTH_RADIUS_M = 6_371_000.0

    fun haversineMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val rLat1 = Math.toRadians(lat1)
        val rLat2 = Math.toRadians(lat2)
        val a = sin(dLat / 2) * sin(dLat / 2) +
            cos(rLat1) * cos(rLat2) * sin(dLon / 2) * sin(dLon / 2)
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))
        return EARTH_RADIUS_M * c
    }

    /**
     * Given a GPS point and posted mile markers on a single route, finds the two nearest
     * posts and projects the GPS position onto the segment between them to interpolate
     * the mile marker (rounded to 0.1 mile).
     */
    fun interpolateMileMarkerFromGps(
        lat: Double,
        lon: Double,
        posts: List<MilepostRecord>
    ): GpsSuggestion? {
        if (posts.isEmpty()) return null
        val sortedByDist = posts
            .map { it to haversineMeters(lat, lon, it.latitude, it.longitude) }
            .sortedBy { it.second }

        val first = sortedByDist[0]
        if (sortedByDist.size == 1) {
            val mp = round(first.first.milepost * 10.0) / 10.0
            return GpsSuggestion(
                routeName = first.first.routeName,
                routeCode = first.first.routeCode,
                direction = "",
                mileMarker = formatTenth(mp),
                nearestPostLow = first.first.milepost,
                nearestPostHigh = first.first.milepost,
                distanceMeters = first.second,
                latitude = lat,
                longitude = lon,
                note = "Nearest posted marker is MM ${formatPost(first.first.milepost)}"
            )
        }

        // Prefer a second post that brackets or is adjacent along the route (within 5 miles)
        val p1 = first.first
        val p2 = sortedByDist
            .drop(1)
            .firstOrNull { abs(it.first.milepost - p1.milepost) in 0.1..5.0 }
            ?.first ?: sortedByDist[1].first

        val low = if (p1.milepost <= p2.milepost) p1 else p2
        val high = if (p1.milepost <= p2.milepost) p2 else p1

        // Local flat-earth projection onto segment (low -> high)
        val cosLat = cos(Math.toRadians(lat))
        val dx = (high.longitude - low.longitude) * cosLat
        val dy = high.latitude - low.latitude
        val segLenSq = dx * dx + dy * dy

        val rawMm: Double
        val distToRoadMeters: Double
        if (segLenSq > 1e-12) {
            val px = (lon - low.longitude) * cosLat
            val py = lat - low.latitude
            val t = ((px * dx + py * dy) / segLenSq).coerceIn(0.0, 1.0)
            rawMm = low.milepost + t * (high.milepost - low.milepost)
            val projLat = low.latitude + t * (high.latitude - low.latitude)
            val projLon = low.longitude + t * (high.longitude - low.longitude)
            distToRoadMeters = haversineMeters(lat, lon, projLat, projLon)
        } else {
            rawMm = p1.milepost
            distToRoadMeters = first.second
        }

        val roundedMm = round(rawMm * 10.0) / 10.0
        val note = if (abs(high.milepost - low.milepost) > 0.01) {
            "Interpolated between MM ${formatPost(low.milepost)} & MM ${formatPost(high.milepost)}"
        } else {
            "Nearest posted marker is MM ${formatPost(low.milepost)}"
        }

        return GpsSuggestion(
            routeName = p1.routeName,
            routeCode = p1.routeCode,
            direction = "",
            mileMarker = formatTenth(roundedMm),
            nearestPostLow = low.milepost,
            nearestPostHigh = high.milepost,
            distanceMeters = distToRoadMeters,
            latitude = lat,
            longitude = lon,
            note = note
        )
    }

    /**
     * Given a target mile marker and posted mile markers along a route, interpolates
     * latitude and longitude between the bracketing posts.
     */
    fun interpolateCoordsForMileMarker(
        targetMm: Double,
        routeName: String,
        posts: List<MilepostRecord>
    ): MileMarkerLookupResult {
        if (posts.isEmpty()) {
            return MileMarkerLookupResult.NotFound("No milepost records returned for $routeName.")
        }

        val deduped = posts
            .sortedBy { it.milepost }
            .distinctBy { round(it.milepost * 100.0) / 100.0 }

        val exact = deduped.firstOrNull { abs(it.milepost - targetMm) < 0.02 }
        if (exact != null) {
            return MileMarkerLookupResult.Found(
                latitude = exact.latitude,
                longitude = exact.longitude,
                routeName = routeName,
                mileMarker = targetMm,
                lowPost = exact.milepost,
                highPost = exact.milepost,
                interpolated = false
            )
        }

        val lower = deduped.lastOrNull { it.milepost < targetMm }
        val upper = deduped.firstOrNull { it.milepost > targetMm }

        if (lower != null && upper != null) {
            val span = upper.milepost - lower.milepost
            val fraction = if (span > 0.0) (targetMm - lower.milepost) / span else 0.0
            val lat = lower.latitude + fraction * (upper.latitude - lower.latitude)
            val lon = lower.longitude + fraction * (upper.longitude - lower.longitude)
            return MileMarkerLookupResult.Found(
                latitude = lat,
                longitude = lon,
                routeName = routeName,
                mileMarker = targetMm,
                lowPost = lower.milepost,
                highPost = upper.milepost,
                interpolated = true
            )
        }

        val nearest = deduped.minByOrNull { abs(it.milepost - targetMm) }!!
        val minMm = deduped.first().milepost
        val maxMm = deduped.last().milepost
        return if (abs(nearest.milepost - targetMm) <= 1.5) {
            MileMarkerLookupResult.Found(
                latitude = nearest.latitude,
                longitude = nearest.longitude,
                routeName = routeName,
                mileMarker = targetMm,
                lowPost = nearest.milepost,
                highPost = nearest.milepost,
                interpolated = false
            )
        } else {
            MileMarkerLookupResult.NotFound(
                "MM ${formatTenth(targetMm)} is outside TDOT's posted range for $routeName (MM ${formatPost(minMm)}–${formatPost(maxMm)})."
            )
        }
    }

    /**
     * Suggests highway travel direction from GPS bearing (degrees 0–360) and route orientation.
     * Odd-numbered interstates & SR-386 run N/S; even-numbered interstates & SR-385 run E/W.
     */
    fun suggestDirection(bearingDeg: Float?, routeCode: String): String {
        if (bearingDeg == null || bearingDeg.isNaN()) return ""
        val b = ((bearingDeg % 360f) + 360f) % 360f
        val isNorthSouth = ReferenceData.isNorthSouthRoute(routeCode)
        return if (isNorthSouth) {
            if (b in 90f..270f) "Southbound" else "Northbound"
        } else {
            if (b in 0f..180f) "Eastbound" else "Westbound"
        }
    }

    fun formatTenth(value: Double): String {
        val rounded = round(value * 10.0) / 10.0
        return if (rounded == floor(rounded)) rounded.toInt().toString()
        else String.format(java.util.Locale.US, "%.1f", rounded)
    }

    private fun formatPost(value: Double): String {
        return if (value == floor(value)) value.toInt().toString()
        else String.format(java.util.Locale.US, "%.1f", value)
    }
}

class TdotApiClient {
    companion object {
        // Verified live TDOT ArcGIS Online Milepost FeatureServer (layer 2)
        // Fields: OBJECTID, EVENT_ID, ROUTE_ID, MEASURE_MILE, MILEPOST_MI, DESCRIPTION, LATITUDE_DD, LONGITUDE_DD
        const val MILEPOST_QUERY_URL =
            "https://services2.arcgis.com/nf3p7v7Zy4fTOh6M/arcgis/rest/services/Milepost/FeatureServer/2/query"

        // Verified live TDOT SmartWay Active Events FeatureServer (layer 0)
        // Fields: OBJECTID, EVENT_TYPE, EVENT_SUBTYPE, DESCRIPTION, CD_DIRECTION, VEHICLE_IMPACT, HAS_CLOSURE, COUNTY_NAME, START_DATE
        const val SMARTWAY_EVENTS_QUERY_URL =
            "https://spatial.tdot.tn.gov/arcgis/rest/services/Smartway/Smartway_Events/FeatureServer/0/query"

        // Verified live TDOT + Waze Smartway partnership MapServer (layer 0)
        // Fields: OBJECTID, TYPE, SUBTYPE, REPORT_DESC, STREET, CITY, REPORT_RATING, RELIABILITY
        const val WAZE_SMARTWAY_QUERY_URL =
            "https://spatial.tdot.tn.gov/arcgis/rest/services/WAZE/Waze_Smartway/MapServer/0/query"
    }

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .build()

    /**
     * Extracts the 5-character TDOT route code from a ROUTE_ID like "01I007501P00000" -> "I0075".
     */
    private fun extractRouteCode(routeId: String): String {
        return if (routeId.length >= 7) routeId.substring(2, 7) else routeId
    }

    /**
     * Uses a WGS84 bounding box (~0.06 deg, ~4 miles) around the phone GPS position to fetch
     * nearby TDOT mileposts, picks the nearest route, and interpolates the mile marker.
     */
    suspend fun suggestFromGps(
        latitude: Double,
        longitude: Double,
        bearingDeg: Float?
    ): Result<GpsSuggestion> = withContext(Dispatchers.IO) {
        try {
            val delta = 0.065
            val minLon = longitude - delta
            val minLat = latitude - delta
            val maxLon = longitude + delta
            val maxLat = latitude + delta

            val geometryJson = URLEncoder.encode(
                "$minLon,$minLat,$maxLon,$maxLat",
                "UTF-8"
            )
            val url = buildString {
                append(MILEPOST_QUERY_URL)
                append("?where=1%3D1")
                append("&geometry=").append(geometryJson)
                append("&geometryType=esriGeometryEnvelope")
                append("&inSR=4326")
                append("&spatialRel=esriSpatialRelIntersects")
                append("&outFields=ROUTE_ID,MILEPOST_MI,MEASURE_MILE,LATITUDE_DD,LONGITUDE_DD")
                append("&returnGeometry=false")
                append("&resultRecordCount=100")
                append("&f=json")
            }

            val records = fetchMileposts(url)
            if (records.isEmpty()) {
                return@withContext Result.failure(
                    Exception("No TDOT interstate/SR-385/SR-386 mileposts found within ~4 miles of your GPS position.")
                )
            }

            // Pick the route whose closest milepost is nearest to the GPS position
            val grouped = records.groupBy { it.routeCode }
            val bestRoutePosts = grouped.values.minByOrNull { posts ->
                posts.minOf { MilepostMath.haversineMeters(latitude, longitude, it.latitude, it.longitude) }
            } ?: return@withContext Result.failure(Exception("No nearby milepost route matched."))

            val suggestion = MilepostMath.interpolateMileMarkerFromGps(
                latitude, longitude, bestRoutePosts
            ) ?: return@withContext Result.failure(Exception("Unable to interpolate mile marker."))

            val dir = MilepostMath.suggestDirection(bearingDeg, suggestion.routeCode)
            Result.success(suggestion.copy(direction = dir))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Converts a route name + mile marker into interpolated WGS84 lat/lng using TDOT's
     * Milepost layer. Returns UnsupportedRoute honestly for routes not in TDOT's layer.
     */
    suspend fun geocodeMileMarker(
        routeName: String,
        mileMarker: Double
    ): MileMarkerLookupResult = withContext(Dispatchers.IO) {
        val routeCode = ReferenceData.routeNameToTdotCode(routeName)
            ?: return@withContext MileMarkerLookupResult.UnsupportedRoute(
                "\"$routeName\" is not covered by TDOT's online Milepost layer (covers I-24, I-26, I-40, I-55, I-65, I-75, I-81, I-140, I-155, I-240, I-269, I-275, I-440, I-640, I-840, SR-385, and SR-386). Enter coordinates manually or use a nearby interstate mile marker."
            )

        try {
            val lowBound = (mileMarker - 6.0).coerceAtLeast(0.0)
            val highBound = mileMarker + 6.0
            val where = URLEncoder.encode(
                "ROUTE_ID LIKE '__${routeCode}%' AND MILEPOST_MI >= $lowBound AND MILEPOST_MI <= $highBound",
                "UTF-8"
            )
            val url = buildString {
                append(MILEPOST_QUERY_URL)
                append("?where=").append(where)
                append("&outFields=ROUTE_ID,MILEPOST_MI,MEASURE_MILE,LATITUDE_DD,LONGITUDE_DD")
                append("&orderByFields=MILEPOST_MI")
                append("&returnGeometry=false")
                append("&resultRecordCount=100")
                append("&f=json")
            }

            var records = fetchMileposts(url)
            if (records.isEmpty()) {
                // Retry without range constraint so we can report the valid milepost range honestly
                val fallbackWhere = URLEncoder.encode("ROUTE_ID LIKE '__${routeCode}%'", "UTF-8")
                val fallbackUrl = "$MILEPOST_QUERY_URL?where=$fallbackWhere&outFields=ROUTE_ID,MILEPOST_MI,MEASURE_MILE,LATITUDE_DD,LONGITUDE_DD&orderByFields=MILEPOST_MI&returnGeometry=false&resultRecordCount=500&f=json"
                records = fetchMileposts(fallbackUrl)
            }

            MilepostMath.interpolateCoordsForMileMarker(mileMarker, routeName, records)
        } catch (e: Exception) {
            MileMarkerLookupResult.Error("TDOT Milepost lookup failed: ${e.message ?: "network error"}")
        }
    }

    /**
     * Fetches active live incidents/events from TDOT SmartWay's public ArcGIS REST layer.
     */
    suspend fun fetchSmartWayEvents(maxRecords: Int = 80): Result<List<SmartWayEvent>> =
        withContext(Dispatchers.IO) {
            try {
                val url = buildString {
                    append(SMARTWAY_EVENTS_QUERY_URL)
                    append("?where=1%3D1")
                    append("&outFields=OBJECTID,EVENT_TYPE,EVENT_SUBTYPE,DESCRIPTION,CD_DIRECTION,VEHICLE_IMPACT,HAS_CLOSURE,COUNTY_NAME,START_DATE")
                    append("&outSR=4326")
                    append("&resultRecordCount=").append(maxRecords)
                    append("&f=json")
                }

                val request = Request.Builder().url(url).get().build()
                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        return@withContext Result.failure(Exception("SmartWay HTTP ${response.code}"))
                    }
                    val body = response.body?.string() ?: ""
                    val root = JSONObject(body)
                    if (root.has("error")) {
                        val msg = root.getJSONObject("error").optString("message", "ArcGIS error")
                        return@withContext Result.failure(Exception(msg))
                    }
                    val features = root.optJSONArray("features") ?: return@withContext Result.success(emptyList())
                    val out = mutableListOf<SmartWayEvent>()
                    for (i in 0 until features.length()) {
                        val f = features.getJSONObject(i)
                        val attrs = f.optJSONObject("attributes") ?: continue
                        val geom = f.optJSONObject("geometry") ?: continue
                        val lat = geom.optDouble("y", Double.NaN)
                        val lon = geom.optDouble("x", Double.NaN)
                        if (lat.isNaN() || lon.isNaN()) continue
                        out.add(
                            SmartWayEvent(
                                objectId = attrs.optLong("OBJECTID", i.toLong()),
                                eventType = attrs.optString("EVENT_TYPE", "Incident").ifBlank { "Incident" },
                                eventSubtype = attrs.optString("EVENT_SUBTYPE", "").takeUnless { it == "null" } ?: "",
                                description = attrs.optString("DESCRIPTION", "").takeUnless { it == "null" } ?: "",
                                direction = attrs.optString("CD_DIRECTION", "").takeUnless { it == "null" } ?: "",
                                vehicleImpact = attrs.optString("VEHICLE_IMPACT", "").takeUnless { it == "null" } ?: "",
                                hasClosure = attrs.optInt("HAS_CLOSURE", 0) == 1,
                                countyName = attrs.optString("COUNTY_NAME", "").takeUnless { it == "null" } ?: "",
                                latitude = lat,
                                longitude = lon,
                                startDateMillis = if (attrs.isNull("START_DATE")) null else attrs.optLong("START_DATE")
                            )
                        )
                    }
                    Result.success(out)
                }
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    /**
     * Fetches live Waze alerts shared via TDOT's public Waze_Smartway ArcGIS MapServer.
     */
    suspend fun fetchWazeAlerts(maxRecords: Int = 80): Result<List<WazeAlert>> =
        withContext(Dispatchers.IO) {
            try {
                val url = buildString {
                    append(WAZE_SMARTWAY_QUERY_URL)
                    append("?where=1%3D1")
                    append("&outFields=OBJECTID,TYPE,SUBTYPE,REPORT_DESC,STREET,CITY,REPORT_RATING,RELIABILITY")
                    append("&outSR=4326")
                    append("&resultRecordCount=").append(maxRecords)
                    append("&f=json")
                }

                val request = Request.Builder().url(url).get().build()
                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        return@withContext Result.failure(Exception("Waze SmartWay HTTP ${response.code}"))
                    }
                    val body = response.body?.string() ?: ""
                    val root = JSONObject(body)
                    if (root.has("error")) {
                        val msg = root.getJSONObject("error").optString("message", "ArcGIS error")
                        return@withContext Result.failure(Exception(msg))
                    }
                    val features = root.optJSONArray("features") ?: return@withContext Result.success(emptyList())
                    val out = mutableListOf<WazeAlert>()
                    for (i in 0 until features.length()) {
                        val f = features.getJSONObject(i)
                        val attrs = f.optJSONObject("attributes") ?: continue
                        val geom = f.optJSONObject("geometry") ?: continue
                        val lat = geom.optDouble("y", Double.NaN)
                        val lon = geom.optDouble("x", Double.NaN)
                        if (lat.isNaN() || lon.isNaN()) continue
                        out.add(
                            WazeAlert(
                                objectId = attrs.optLong("OBJECTID", i.toLong()),
                                type = attrs.optString("TYPE", "ALERT").takeUnless { it == "null" } ?: "ALERT",
                                subtype = attrs.optString("SUBTYPE", "").takeUnless { it == "null" } ?: "",
                                description = attrs.optString("REPORT_DESC", "").takeUnless { it == "null" } ?: "",
                                street = attrs.optString("STREET", "").takeUnless { it == "null" } ?: "",
                                city = attrs.optString("CITY", "").takeUnless { it == "null" } ?: "",
                                reliability = attrs.optInt("RELIABILITY", 0),
                                reportRating = attrs.optInt("REPORT_RATING", 0),
                                latitude = lat,
                                longitude = lon
                            )
                        )
                    }
                    Result.success(out)
                }
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    /**
     * Fetches the top active National Weather Service alert at the given coordinates (no API key required).
     */
    suspend fun fetchTopWeatherAlert(lat: Double, lon: Double): WeatherAlertSummary? =
        withContext(Dispatchers.IO) {
            try {
                val url = String.format(
                    java.util.Locale.US,
                    "https://api.weather.gov/alerts/active?point=%.4f,%.4f",
                    lat,
                    lon
                )
                val request = Request.Builder()
                    .url(url)
                    .header("User-Agent", "TDOTRuralIMS/1.0 (TDOT Rural HELP field tool)")
                    .header("Accept", "application/geo+json")
                    .get()
                    .build()
                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) return@withContext null
                    val body = response.body?.string() ?: return@withContext null
                    val features = JSONObject(body).optJSONArray("features") ?: return@withContext null
                    if (features.length() == 0) return@withContext null
                    val props = features.getJSONObject(0).optJSONObject("properties") ?: return@withContext null
                    val event = props.optString("event", "").takeUnless { it == "null" } ?: return@withContext null
                    WeatherAlertSummary(
                        event = event,
                        headline = props.optString("headline", "").takeUnless { it == "null" } ?: "",
                        severity = props.optString("severity", "").takeUnless { it == "null" } ?: ""
                    )
                }
            } catch (_: Exception) {
                null
            }
        }

    /**
     * Fetches current surface wind, gusts, temp (°F), H/L, condition, and sunrise/sunset
     * from Open-Meteo in a single free request (no API key required).
     */
    suspend fun fetchCurrentWind(lat: Double, lon: Double): WindSummary? =
        withContext(Dispatchers.IO) {
            try {
                val url = String.format(
                    java.util.Locale.US,
                    "https://api.open-meteo.com/v1/forecast?latitude=%.4f&longitude=%.4f&current=temperature_2m,weather_code,wind_speed_10m,wind_gusts_10m,wind_direction_10m&daily=temperature_2m_max,temperature_2m_min,sunrise,sunset&temperature_unit=fahrenheit&wind_speed_unit=mph&timezone=auto&forecast_days=1",
                    lat,
                    lon
                )
                val request = Request.Builder().url(url).get().build()
                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) return@withContext null
                    val body = response.body?.string() ?: return@withContext null
                    val root = JSONObject(body)
                    val current = root.optJSONObject("current") ?: return@withContext null
                    val daily = root.optJSONObject("daily")
                    val high = daily?.optJSONArray("temperature_2m_max")?.optDouble(0, Double.NaN)
                        ?.takeIf { !it.isNaN() }?.roundToIntSafe()
                    val low = daily?.optJSONArray("temperature_2m_min")?.optDouble(0, Double.NaN)
                        ?.takeIf { !it.isNaN() }?.roundToIntSafe()
                    val sunrise = daily?.optJSONArray("sunrise")?.optString(0, "").orEmpty()
                    val sunset = daily?.optJSONArray("sunset")?.optString(0, "").orEmpty()
                    val temp = current.optDouble("temperature_2m", Double.NaN)
                        .takeIf { !it.isNaN() }?.roundToIntSafe()
                    val code = current.optInt("weather_code", -1)
                    WindSummary(
                        speedMph = current.optDouble("wind_speed_10m", 0.0).roundToIntSafe(),
                        gustsMph = current.optDouble("wind_gusts_10m", 0.0).roundToIntSafe(),
                        directionDeg = current.optDouble("wind_direction_10m", 0.0).roundToIntSafe(),
                        tempF = temp,
                        highF = high,
                        lowF = low,
                        condition = wmoWeatherLabel(code),
                        sunriseIso = sunrise,
                        sunsetIso = sunset
                    )
                }
            } catch (_: Exception) {
                null
            }
        }

    private fun wmoWeatherLabel(code: Int): String = when (code) {
        0 -> "Clear"
        1, 2 -> "Partly cloudy"
        3 -> "Overcast"
        45, 48 -> "Fog"
        51, 53, 55, 56, 57 -> "Drizzle"
        61, 63, 65, 66, 67, 80, 81, 82 -> "Rain"
        71, 73, 75, 77, 85, 86 -> "Snow"
        95, 96, 99 -> "Thunderstorm"
        else -> ""
    }

    private fun Double.roundToIntSafe(): Int =
        if (isNaN() || isInfinite()) 0 else kotlin.math.round(this).toInt()

    /**
     * Fetches posted TDOT milepost markers inside the given WGS84 bounding box.
     */
    suspend fun fetchMilepostsInBounds(
        minLat: Double,
        minLon: Double,
        maxLat: Double,
        maxLon: Double,
        maxRecords: Int = 80
    ): Result<List<MilepostRecord>> = withContext(Dispatchers.IO) {
        try {
            val geometryJson = URLEncoder.encode("$minLon,$minLat,$maxLon,$maxLat", "UTF-8")
            val url = buildString {
                append(MILEPOST_QUERY_URL)
                append("?where=1%3D1")
                append("&geometry=").append(geometryJson)
                append("&geometryType=esriGeometryEnvelope")
                append("&inSR=4326")
                append("&spatialRel=esriSpatialRelIntersects")
                append("&outFields=ROUTE_ID,MILEPOST_MI,MEASURE_MILE,LATITUDE_DD,LONGITUDE_DD")
                append("&returnGeometry=false")
                append("&resultRecordCount=").append(maxRecords)
                append("&f=json")
            }
            Result.success(fetchMileposts(url))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Looks up the posted speed limit (mph) at the given coordinates from OpenStreetMap Overpass.
     * Returns null honestly when no maxspeed tag is available or the lookup times out.
     */
    suspend fun fetchPostedSpeedLimitMph(lat: Double, lon: Double): Int? =
        withContext(Dispatchers.IO) {
            try {
                val query = String.format(
                    java.util.Locale.US,
                    "[out:json][timeout:6];way(around:45,%.5f,%.5f)[\"highway\"][\"maxspeed\"];out tags 3;",
                    lat,
                    lon
                )
                val url = "https://overpass-api.de/api/interpreter?data=" + URLEncoder.encode(query, "UTF-8")
                val request = Request.Builder()
                    .url(url)
                    .header("User-Agent", "TDOTRuralIMS/1.0 (TDOT Rural HELP field tool)")
                    .get()
                    .build()
                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) return@withContext null
                    val body = response.body?.string() ?: return@withContext null
                    val elements = JSONObject(body).optJSONArray("elements") ?: return@withContext null
                    for (i in 0 until elements.length()) {
                        val raw = elements.getJSONObject(i)
                            .optJSONObject("tags")
                            ?.optString("maxspeed", "")
                            ?.trim()
                            .orEmpty()
                        val num = Regex("\\d+").find(raw)?.value?.toIntOrNull() ?: continue
                        val mph = if (raw.contains("km", ignoreCase = true)) (num * 0.621371).toInt() else num
                        if (mph in 15..85) return@withContext mph
                    }
                    null
                }
            } catch (_: Exception) {
                null
            }
        }

    private fun fetchMileposts(url: String): List<MilepostRecord> {
        val request = Request.Builder().url(url).get().build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw Exception("HTTP ${response.code} from TDOT Milepost service")
            }
            val body = response.body?.string() ?: ""
            val root = JSONObject(body)
            if (root.has("error")) {
                val msg = root.getJSONObject("error").optString("message", "ArcGIS query error")
                throw Exception(msg)
            }
            val features = root.optJSONArray("features") ?: return emptyList()
            val list = mutableListOf<MilepostRecord>()
            for (i in 0 until features.length()) {
                val attrs = features.getJSONObject(i).optJSONObject("attributes") ?: continue
                val routeId = attrs.optString("ROUTE_ID", "")
                val mp = attrs.optDouble("MILEPOST_MI", Double.NaN)
                val measure = attrs.optDouble("MEASURE_MILE", Double.NaN)
                val lat = attrs.optDouble("LATITUDE_DD", Double.NaN)
                val lon = attrs.optDouble("LONGITUDE_DD", Double.NaN)
                if (routeId.isBlank() || mp.isNaN() || lat.isNaN() || lon.isNaN()) continue
                val code = extractRouteCode(routeId)
                list.add(
                    MilepostRecord(
                        routeId = routeId,
                        routeCode = code,
                        routeName = ReferenceData.tdotCodeToRouteName(code),
                        milepost = mp,
                        measureMile = if (measure.isNaN()) 0.0 else measure,
                        latitude = lat,
                        longitude = lon
                    )
                )
            }
            return list
        }
    }
}
