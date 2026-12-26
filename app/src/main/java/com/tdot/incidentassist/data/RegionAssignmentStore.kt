package com.tdot.incidentassist.data

import android.content.Context

data class TdotRegion(
    val number: Int,
    val name: String,
    val centerLat: Double,
    val centerLon: Double,
    val defaultZoom: Double,
    val minLat: Double,
    val maxLat: Double,
    val minLon: Double,
    val maxLon: Double
) {
    val label: String get() = "Region $number — $name"

    fun contains(lat: Double, lon: Double): Boolean =
        lat in minLat..maxLat && lon in minLon..maxLon
}

object TdotRegions {
    val all: List<TdotRegion> = listOf(
        TdotRegion(
            number = 1,
            name = "East TN (Knoxville)",
            centerLat = 35.9606,
            centerLon = -83.9207,
            defaultZoom = 9.0,
            minLat = 35.40,
            maxLat = 36.70,
            minLon = -85.10,
            maxLon = -81.65
        ),
        TdotRegion(
            number = 2,
            name = "SE TN (Chattanooga)",
            centerLat = 35.0456,
            centerLon = -85.3097,
            defaultZoom = 9.0,
            minLat = 34.95,
            maxLat = 36.60,
            minLon = -86.40,
            maxLon = -84.20
        ),
        TdotRegion(
            number = 3,
            name = "Middle TN (Nashville)",
            centerLat = 36.1627,
            centerLon = -86.7816,
            defaultZoom = 9.0,
            minLat = 34.98,
            maxLat = 36.70,
            minLon = -88.10,
            maxLon = -85.75
        ),
        TdotRegion(
            number = 4,
            name = "West TN (Memphis)",
            centerLat = 35.1495,
            centerLon = -90.0490,
            defaultZoom = 9.0,
            minLat = 34.98,
            maxLat = 36.60,
            minLon = -90.35,
            maxLon = -87.80
        )
    )

    fun byNumber(number: Int?): TdotRegion? = all.firstOrNull { it.number == number }

    // Official TDOT Rural HELP coverage corridors by region (exact TDOT order)
    val ruralHelpCorridorsByRegion: Map<Int, List<String>> = mapOf(
        1 to listOf(
            "I-40: Exit 340 – Exit 364",
            "I-40: Exit 407 – North Carolina state line",
            "I-75: Exit 56 – Exit 81",
            "I-75: Exit 117 – Kentucky state line",
            "I-81: Exit 1 – Virginia state line",
            "I-26: Exit 1 – North Carolina state line",
            "I-140: Exit 5 – Exit 11"
        ),
        2 to listOf(
            "I-40: Exit 254 – Exit 340",
            "I-75: Exit 11 – Exit 56",
            "I-24: Exit 84 – Georgia state line"
        ),
        3 to listOf(
            "I-40: Exit 137 – Exit 188",
            "I-40: Exit 226 – Exit 254",
            "I-24: Kentucky state line – Exit 31",
            "I-65: Exit 1 – Exit 59",
            "I-65: Exit 98 – Kentucky state line",
            "I-840: Exit 1 – Exit 30",
            "I-840: Exit 34 – Exit 50",
            "I-840: Exit 55 – Exit 76"
        ),
        4 to listOf(
            "I-40: Exit 28 – Exit 137",
            "I-269: Mississippi state line – Exit 19"
        )
    )

    fun corridorsForRegion(regionNumber: Int): List<String> =
        ruralHelpCorridorsByRegion[regionNumber].orEmpty()

    // Known patrol corridor presets built from TDOT's live ArcGIS Milepost coordinates
    val knownCorridors: List<TdotRegion> = listOf(
        // I-140 MM 5 (35.858575, -84.065623) to MM 11 (35.837272, -83.973867)
        // Buffered ~1.5 mi so nearby interchange/ramp alerts still show
        TdotRegion(
            number = 1,
            name = "I-140: Exit 5 – Exit 11",
            centerLat = 35.8510,
            centerLon = -84.0197,
            defaultZoom = 13.0,
            minLat = 35.815,
            maxLat = 35.888,
            minLon = -84.090,
            maxLon = -83.950
        )
    )

    fun matchCorridor(regionNumber: Int, routeLabel: String): TdotRegion? {
        if (regionNumber == 1) {
            val normalized = routeLabel.trim().lowercase()
            if (normalized.contains("140")) {
                return knownCorridors.firstOrNull()
            }
        }
        return null
    }
}

data class RegionAssignment(
    val regionNumber: Int = 0, // 0 = All Tennessee
    val routeLabel: String = ""
) {
    val corridor: TdotRegion? get() = TdotRegions.matchCorridor(regionNumber, routeLabel)
    val region: TdotRegion? get() = corridor ?: TdotRegions.byNumber(regionNumber)

    val shortBadge: String
        get() = when {
            corridor != null -> "R1 • I-140 (Exit 5–11)"
            regionNumber > 0 && routeLabel.isNotBlank() -> "R$regionNumber • $routeLabel"
            regionNumber > 0 -> "Region $regionNumber"
            else -> "All TN"
        }
}

class RegionAssignmentStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    companion object {
        private const val PREFS_NAME = "tdot_region_assignment"
        private const val KEY_REGION_NUMBER = "region_number"
        private const val KEY_ROUTE_LABEL = "route_label"
    }

    fun load(): RegionAssignment = RegionAssignment(
        regionNumber = prefs.getInt(KEY_REGION_NUMBER, 0),
        routeLabel = prefs.getString(KEY_ROUTE_LABEL, "").orEmpty()
    )

    fun save(assignment: RegionAssignment) {
        prefs.edit()
            .putInt(KEY_REGION_NUMBER, assignment.regionNumber)
            .putString(KEY_ROUTE_LABEL, assignment.routeLabel.trim())
            .apply()
    }
}
