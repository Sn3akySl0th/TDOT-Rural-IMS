package com.tdot.incidentassist.domain

data class UsState(val name: String, val code: String) {
    val display: String get() = "$name ($code)"
}

data class SceneTemplate(
    val label: String,
    val detailPrompt: String,
    val defaultServices: Set<String>
)

object ReferenceData {
    // All 17 routes confirmed in TDOT's live ArcGIS Online Milepost layer:
    // I0024, I0026, I0040, I0055, I0065, I0075, I0081, I0140, I0155, I0240, I0269, I0275, I0440, I0640, I0840, S0385, S0386
    private val tdotRouteCodeMap: Map<String, String> = linkedMapOf(
        "Interstate 75" to "I0075",
        "Interstate 40" to "I0040",
        "Interstate 24" to "I0024",
        "Interstate 65" to "I0065",
        "Interstate 81" to "I0081",
        "Interstate 55" to "I0055",
        "Interstate 26" to "I0026",
        "Interstate 140" to "I0140",
        "Interstate 155" to "I0155",
        "Interstate 240" to "I0240",
        "Interstate 269" to "I0269",
        "Interstate 275" to "I0275",
        "Interstate 440" to "I0440",
        "Interstate 640" to "I0640",
        "Interstate 840" to "I0840",
        "State Route 385" to "S0385",
        "State Route 386" to "S0386"
    )

    private val codeToRouteName: Map<String, String> =
        tdotRouteCodeMap.entries.associate { (name, code) -> code to name }

    // Additional common rural TN US highways and state routes (honestly reported as not in TDOT Milepost layer for nav lookup)
    val routes: List<String> = tdotRouteCodeMap.keys.toList() + listOf(
        "US 11",
        "US 23",
        "US 27",
        "US 41",
        "US 64",
        "US 70",
        "US 72",
        "US 127",
        "US 231",
        "US 321",
        "US 411",
        "US 431",
        "State Route 1",
        "State Route 15",
        "State Route 22",
        "State Route 52",
        "State Route 66",
        "State Route 95",
        "State Route 111",
        "State Route 153",
        "State Route 321"
    )

    val directions: List<String> = listOf("Northbound", "Southbound", "Eastbound", "Westbound")

    private val northSouthCodes = setOf("I0055", "I0065", "I0075", "I0155", "I0275", "S0386")

    fun isNorthSouthRoute(routeCode: String): Boolean = routeCode in northSouthCodes

    fun routeNameToTdotCode(routeName: String): String? {
        val trimmed = routeName.trim()
        tdotRouteCodeMap[trimmed]?.let { return it }
        // Support shorthand like "I-75", "I 75", "SR-385", "SR 385"
        val normalized = trimmed.uppercase().replace("-", "").replace(" ", "")
        return when (normalized) {
            "I24" -> "I0024"
            "I26" -> "I0026"
            "I40" -> "I0040"
            "I55" -> "I0055"
            "I65" -> "I0065"
            "I75" -> "I0075"
            "I81" -> "I0081"
            "I140" -> "I0140"
            "I155" -> "I0155"
            "I240" -> "I0240"
            "I269" -> "I0269"
            "I275" -> "I0275"
            "I440" -> "I0440"
            "I640" -> "I0640"
            "I840" -> "I0840"
            "SR385", "S385" -> "S0385"
            "SR386", "S386" -> "S0386"
            else -> null
        }
    }

    fun tdotCodeToRouteName(code: String): String = codeToRouteName[code] ?: code

    const val CUSTOM_COLOR_OPTION = "Custom color…"
    val colors: List<String> = listOf(
        "White", "Black", "Silver", "Gray", "Red", "Blue", "Dark Blue",
        "Green", "Dark Green", "Gold", "Tan", "Brown", "Maroon",
        "Orange", "Yellow", "Purple", "Burgundy", "Charcoal",
        CUSTOM_COLOR_OPTION
    )

    const val OTHER_MAKE_OPTION = "Other / type…"
    val makesAndModels: Map<String, List<String>> = linkedMapOf(
        "Chevrolet" to listOf("Silverado", "Equinox", "Malibu", "Tahoe", "Suburban", "Traverse", "Colorado", "Camaro", "Impala", "Cruze", "Blazer", "Trax"),
        "Ford" to listOf("F-150", "F-250", "F-350", "Explorer", "Escape", "Edge", "Fusion", "Focus", "Mustang", "Expedition", "Ranger", "Bronco", "Transit"),
        "Toyota" to listOf("Camry", "Corolla", "RAV4", "Tacoma", "Tundra", "Highlander", "4Runner", "Sienna", "Prius", "Avalon", "Sequoia"),
        "Honda" to listOf("CR-V", "Civic", "Accord", "Pilot", "Odyssey", "HR-V", "Ridgeline", "Passport", "Fit"),
        "Nissan" to listOf("Altima", "Rogue", "Sentra", "Frontier", "Titan", "Pathfinder", "Murano", "Maxima", "Versa", "Armada"),
        "GMC" to listOf("Sierra", "Acadia", "Terrain", "Yukon", "Canyon", "Savana"),
        "Ram" to listOf("1500", "2500", "3500", "ProMaster"),
        "Dodge" to listOf("Charger", "Challenger", "Durango", "Journey", "Grand Caravan", "Dart"),
        "Jeep" to listOf("Grand Cherokee", "Wrangler", "Cherokee", "Compass", "Renegade", "Gladiator"),
        "Hyundai" to listOf("Elantra", "Sonata", "Tucson", "Santa Fe", "Palisade", "Kona", "Accent", "Venue"),
        "Kia" to listOf("Forte", "Optima", "K5", "Sportage", "Sorento", "Telluride", "Soul", "Seltos", "Carnival"),
        "Subaru" to listOf("Outback", "Forester", "Crosstrek", "Impreza", "Legacy", "Ascent", "WRX"),
        "Volkswagen" to listOf("Jetta", "Passat", "Tiguan", "Atlas", "Golf", "Taos"),
        "Mazda" to listOf("CX-5", "CX-9", "CX-30", "Mazda3", "Mazda6", "CX-50"),
        "Buick" to listOf("Encore", "Enclave", "Envision", "LaCrosse", "Regal"),
        "Chrysler" to listOf("300", "Pacifica", "Town & Country", "200"),
        "BMW" to listOf("3 Series", "5 Series", "X3", "X5", "X1", "4 Series"),
        "Mercedes-Benz" to listOf("C-Class", "E-Class", "GLC", "GLE", "Sprinter", "S-Class"),
        "Lexus" to listOf("RX", "ES", "NX", "IS", "GX"),
        "Audi" to listOf("A4", "A6", "Q5", "Q7", "Q3"),
        "Tesla" to listOf("Model 3", "Model Y", "Model S", "Model X", "Cybertruck"),
        // Commercial truck makes
        "Freightliner" to listOf("Cascadia", "M2 106", "M2 112", "Coronado", "Columbia", "Classic"),
        "Peterbilt" to listOf("579", "389", "567", "379", "337", "520"),
        "Kenworth" to listOf("T680", "T880", "W900", "T370", "T270", "T800"),
        "International" to listOf("LT Series", "LoneStar", "ProStar", "MV Series", "HV Series", "DuraStar")
    )

    val makes: List<String> = makesAndModels.keys.toList() + OTHER_MAKE_OPTION

    const val CUSTOM_MODEL_OPTION = "Custom model…"

    fun modelsForMake(make: String): List<String> {
        val list = makesAndModels[make] ?: emptyList()
        return list + CUSTOM_MODEL_OPTION
    }

    val states: List<UsState> = listOf(
        UsState("Tennessee", "TN"),
        UsState("Alabama", "AL"),
        UsState("Alaska", "AK"),
        UsState("Arizona", "AZ"),
        UsState("Arkansas", "AR"),
        UsState("California", "CA"),
        UsState("Colorado", "CO"),
        UsState("Connecticut", "CT"),
        UsState("Delaware", "DE"),
        UsState("District of Columbia", "DC"),
        UsState("Florida", "FL"),
        UsState("Georgia", "GA"),
        UsState("Hawaii", "HI"),
        UsState("Idaho", "ID"),
        UsState("Illinois", "IL"),
        UsState("Indiana", "IN"),
        UsState("Iowa", "IA"),
        UsState("Kansas", "KS"),
        UsState("Kentucky", "KY"),
        UsState("Louisiana", "LA"),
        UsState("Maine", "ME"),
        UsState("Maryland", "MD"),
        UsState("Massachusetts", "MA"),
        UsState("Michigan", "MI"),
        UsState("Minnesota", "MN"),
        UsState("Mississippi", "MS"),
        UsState("Missouri", "MO"),
        UsState("Montana", "MT"),
        UsState("Nebraska", "NE"),
        UsState("Nevada", "NV"),
        UsState("New Hampshire", "NH"),
        UsState("New Jersey", "NJ"),
        UsState("New Mexico", "NM"),
        UsState("New York", "NY"),
        UsState("North Carolina", "NC"),
        UsState("North Dakota", "ND"),
        UsState("Ohio", "OH"),
        UsState("Oklahoma", "OK"),
        UsState("Oregon", "OR"),
        UsState("Pennsylvania", "PA"),
        UsState("Rhode Island", "RI"),
        UsState("South Carolina", "SC"),
        UsState("South Dakota", "SD"),
        UsState("Texas", "TX"),
        UsState("Utah", "UT"),
        UsState("Vermont", "VT"),
        UsState("Virginia", "VA"),
        UsState("Washington", "WA"),
        UsState("West Virginia", "WV"),
        UsState("Wisconsin", "WI"),
        UsState("Wyoming", "WY")
    )

    val sceneTemplates: List<SceneTemplate> = listOf(
        SceneTemplate(
            label = "Disabled vehicle",
            detailPrompt = "Mechanical issue, overheating, or hazard lights? Note details:",
            defaultServices = setOf("Tow")
        ),
        SceneTemplate(
            label = "Flat tire",
            detailPrompt = "Which tire, spare available, lug lock issue?",
            defaultServices = emptySet()
        ),
        SceneTemplate(
            label = "Out of fuel",
            detailPrompt = "Gas or diesel? Any safety concern?",
            defaultServices = emptySet()
        ),
        SceneTemplate(
            label = "Crash",
            detailPrompt = "How many vehicles? Any injuries or entrapment? Fluid leaking?",
            defaultServices = setOf("THP", "EMS")
        ),
        SceneTemplate(
            label = "Debris in roadway",
            detailPrompt = "What is the debris (tire tread, lumber, metal, furniture) and which lane?",
            defaultServices = emptySet()
        ),
        SceneTemplate(
            label = "Jump start",
            detailPrompt = "Dead battery — note if vehicle cranks or needs tow:",
            defaultServices = emptySet()
        )
    )

    val lanePositions: List<String> = listOf(
        "Lane 1", "Lane 2", "Lane 3", "Lane 4",
        "All lanes", "Left shoulder", "Right shoulder", "Median", "Ramp"
    )

    val services: List<String> = listOf("Tow", "THP", "EMS", "Fire", "Hazmat")

    val outcomes: List<String> = listOf(
        "Vehicle drove away",
        "Towed off highway",
        "Turned over to THP",
        "Turned over to EMS / Fire",
        "Debris cleared from roadway",
        "Tagged as abandoned",
        "Unable to locate",
        "Motorist refused assistance"
    )

    val workDoneOptions: List<String> = listOf(
        "Changed tire",
        "Provided fuel (gas / diesel)",
        "Provided water / coolant",
        "Jump start",
        "Removed debris",
        "Absorbent / spill cleanup",
        "Traffic control / arrow board",
        "Cones / traffic signs",
        "Relocated off traveled way",
        "Standby for tow",
        "Minor mechanical assist",
        "Emergency medical assist",
        "Scene check only"
    )

    const val QUICK_CLEARANCE_LAW = "T.C.A. 55-10-117"
    const val QUICK_CLEARANCE_NOTE =
        "When there is no apparent serious injury and the vehicle is drivable, drivers should move vehicles off the roadway to reduce secondary crashes."

    const val ROADSIDE_ASSISTANCE_URL = "https://mytdot.tn.gov/public/travel/roadside-assistance/"
    const val HELP_STATS_PDF_URL = "https://mytdot.tn.gov/wp-content/uploads/2026/12/HELP-Statistics-1999-2025.pdf"

    val helpRouteMaps: List<Pair<String, String>> = listOf(
        "Region 1 — Knoxville (JPG)" to
            "https://mytdot.tn.gov/wp-content/uploads/tdot-docs/tdot/traffic-operations/freeway-operations/help/help-route-maps/help-routes-r1.jpg",
        "Region 2 — Chattanooga (JPG)" to
            "https://mytdot.tn.gov/wp-content/uploads/tdot-docs/tdot/traffic-operations/freeway-operations/help/help-route-maps/help-routes-r2.jpg",
        "Region 3 — Nashville (JPG)" to
            "https://mytdot.tn.gov/wp-content/uploads/tdot-docs/tdot/traffic-operations/freeway-operations/help/help-route-maps/help-routes-r3.jpg",
        "Region 4 — Memphis (PDF)" to
            "https://mytdot.tn.gov/wp-content/uploads/tdot-docs/tdot/traffic-operations/freeway-operations/help/help-route-maps/pdf/help-routes-r4.pdf"
    )
}
