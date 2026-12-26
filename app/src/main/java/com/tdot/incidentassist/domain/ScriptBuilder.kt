package com.tdot.incidentassist.domain

object ScriptBuilder {
    private val natoLetters = mapOf(
        'A' to "Alpha", 'B' to "Bravo", 'C' to "Charlie", 'D' to "Delta",
        'E' to "Echo", 'F' to "Foxtrot", 'G' to "Golf", 'H' to "Hotel",
        'I' to "India", 'J' to "Juliett", 'K' to "Kilo", 'L' to "Lima",
        'M' to "Mike", 'N' to "November", 'O' to "Oscar", 'P' to "Papa",
        'Q' to "Quebec", 'R' to "Romeo", 'S' to "Sierra", 'T' to "Tango",
        'U' to "Uniform", 'V' to "Victor", 'W' to "Whiskey", 'X' to "X-ray",
        'Y' to "Yankee", 'Z' to "Zulu"
    )

    private val digitWords = mapOf(
        '0' to "Zero", '1' to "One", '2' to "Two", '3' to "Three", '4' to "Four",
        '5' to "Five", '6' to "Six", '7' to "Seven", '8' to "Eight", '9' to "Nine"
    )

    /**
     * Converts a license plate like "ABC1275" or "ABC-1275" into:
     * "Alpha Bravo Charlie One Two Seven Five"
     */
    fun toPhoneticPlate(plate: String): String {
        val tokens = mutableListOf<String>()
        for (raw in plate.uppercase()) {
            when {
                raw in natoLetters -> tokens.add(natoLetters.getValue(raw))
                raw in digitWords -> tokens.add(digitWords.getValue(raw))
            }
        }
        return tokens.joinToString(" ")
    }

    fun formatDuration(totalSeconds: Long): String {
        val sec = totalSeconds.coerceAtLeast(0L)
        val hours = sec / 3600
        val minutes = (sec % 3600) / 60
        val seconds = sec % 60
        return if (hours > 0) {
            String.format(java.util.Locale.US, "%dh %02dm %02ds", hours, minutes, seconds)
        } else {
            String.format(java.util.Locale.US, "%02dm %02ds", minutes, seconds)
        }
    }

    fun formatDurationSpoken(totalSeconds: Long): String {
        val sec = totalSeconds.coerceAtLeast(0L)
        val hours = sec / 3600
        val minutes = (sec % 3600) / 60
        return when {
            hours > 0 && minutes > 0 -> "$hours hour${if (hours == 1L) "" else "s"} $minutes minute${if (minutes == 1L) "" else "s"}"
            hours > 0 -> "$hours hour${if (hours == 1L) "" else "s"}"
            minutes > 0 -> "$minutes minute${if (minutes == 1L) "" else "s"}"
            else -> "under 1 minute"
        }
    }

    fun formatLocation(route: String, direction: String, mileMarker: String): String {
        val parts = mutableListOf<String>()
        if (route.isNotBlank()) parts.add(route.trim())
        if (direction.isNotBlank()) parts.add(direction.trim())
        if (mileMarker.isNotBlank()) parts.add("Mile marker ${mileMarker.trim()}")
        return parts.joinToString(", ")
    }

    fun formatLanesPhrase(lanes: Set<String>): String {
        if (lanes.isEmpty()) return ""
        val ordered = ReferenceData.lanePositions.filter { it in lanes }
        if ("All lanes" in ordered) return "All lanes blocked"
        val numberedLanes = ordered.filter { it.startsWith("Lane ") }
        val otherPositions = ordered.filter { !it.startsWith("Lane ") }

        val phrases = mutableListOf<String>()
        if (numberedLanes.isNotEmpty()) {
            val joined = joinWithAnd(numberedLanes)
            phrases.add("$joined blocked")
        }
        otherPositions.forEach { pos ->
            phrases.add(pos)
        }
        return phrases.joinToString(", ")
    }

    fun formatServicesPhrase(services: Set<String>): String {
        if (services.isEmpty()) return ""
        val ordered = ReferenceData.services.filter { it in services }
        return "Requesting ${joinWithAnd(ordered)}"
    }

    private fun joinWithAnd(items: List<String>): String = when (items.size) {
        0 -> ""
        1 -> items[0]
        2 -> "${items[0]} and ${items[1]}"
        else -> items.dropLast(1).joinToString(", ") + ", and " + items.last()
    }

    /**
     * Builds the Stage 1 Arrival radio script.
     * In DISPATCHED mode, Stage 2 scene fields ride inside the arrival call.
     */
    fun buildArrivalScript(
        route: String,
        direction: String,
        mileMarker: String,
        color: String,
        make: String,
        model: String,
        plateStateName: String,
        plateNumber: String,
        occupancy: String,
        isDispatched: Boolean,
        sceneType: String = "",
        sceneDetails: String = "",
        lanes: Set<String> = emptySet(),
        services: Set<String> = emptySet()
    ): String {
        val parts = mutableListOf<String>()
        val loc = formatLocation(route, direction, mileMarker)
        if (loc.isNotBlank()) parts.add(loc)

        if (isDispatched && sceneType.isNotBlank()) {
            parts.add("on scene at $sceneType")
            if (sceneDetails.isNotBlank()) parts.add(sceneDetails.trim())
            val lanePhrase = formatLanesPhrase(lanes)
            if (lanePhrase.isNotBlank()) parts.add(lanePhrase)
            val svcPhrase = formatServicesPhrase(services)
            if (svcPhrase.isNotBlank()) parts.add(svcPhrase)
        }

        val vehicle = listOf(color.trim(), make.trim(), model.trim())
            .filter { it.isNotBlank() }
            .joinToString(" ")
        if (vehicle.isNotBlank()) parts.add(vehicle)

        val phonetic = toPhoneticPlate(plateNumber)
        if (plateStateName.isNotBlank() && phonetic.isNotBlank()) {
            parts.add("$plateStateName tag, $phonetic")
        } else if (plateStateName.isNotBlank()) {
            parts.add("$plateStateName tag, pending")
        } else if (phonetic.isNotBlank()) {
            parts.add("Tag $phonetic")
        }

        if (occupancy.isNotBlank()) parts.add(occupancy)

        return if (parts.isEmpty()) "Enter route, direction, mile marker, and vehicle details…"
        else parts.joinToString(", ") + "."
    }

    /**
     * Builds the Stage 2 Scene Update radio script.
     * Example: "Interstate 75, Northbound, Mile marker 33.5, update: Disabled vehicle, Lane 2 blocked, Requesting Tow."
     */
    fun buildSceneUpdateScript(
        route: String,
        direction: String,
        mileMarker: String,
        sceneType: String,
        sceneDetails: String,
        lanes: Set<String>,
        services: Set<String>
    ): String {
        val loc = formatLocation(route, direction, mileMarker)
        val details = mutableListOf<String>()
        if (sceneType.isNotBlank()) details.add(sceneType)
        if (sceneDetails.isNotBlank()) details.add(sceneDetails.trim())
        val lanePhrase = formatLanesPhrase(lanes)
        if (lanePhrase.isNotBlank()) details.add(lanePhrase)
        val svcPhrase = formatServicesPhrase(services)
        if (svcPhrase.isNotBlank()) details.add(svcPhrase)

        return when {
            loc.isBlank() && details.isEmpty() -> "Select a scene type, lanes/position, and services…"
            loc.isBlank() -> "Update: ${details.joinToString(", ")}."
            details.isEmpty() -> "$loc, update: pending scene details."
            else -> "$loc, update: ${details.joinToString(", ")}."
        }
    }

    /**
     * Builds the Stage 3 Closing radio script.
     */
    fun buildClosingScript(
        route: String,
        direction: String,
        mileMarker: String,
        sceneType: String,
        clearTime: String,
        outcome: String,
        workDone: String,
        elapsedSeconds: Long
    ): String {
        val parts = mutableListOf<String>()
        val loc = formatLocation(route, direction, mileMarker)
        if (loc.isNotBlank()) parts.add(loc)
        parts.add("closing")
        if (sceneType.isNotBlank()) parts.add(sceneType)
        if (clearTime.isNotBlank()) parts.add("cleared at $clearTime")
        if (outcome.isNotBlank()) parts.add(outcome)
        if (workDone.isNotBlank()) parts.add("Work done: $workDone")
        parts.add("Total time on scene: ${formatDurationSpoken(elapsedSeconds)}")
        return parts.joinToString(", ") + "."
    }
}
