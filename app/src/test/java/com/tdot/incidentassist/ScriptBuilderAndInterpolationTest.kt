package com.tdot.incidentassist

import com.tdot.incidentassist.data.MileMarkerLookupResult
import com.tdot.incidentassist.data.MilepostMath
import com.tdot.incidentassist.data.MilepostRecord
import com.tdot.incidentassist.domain.ReferenceData
import com.tdot.incidentassist.domain.ScriptBuilder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ScriptBuilderAndInterpolationTest {

    @Test
    fun natoPhoneticPlate_convertsLettersAndDigits() {
        val result = ScriptBuilder.toPhoneticPlate("ABC-1275")
        assertEquals("Alpha Bravo Charlie One Two Seven Five", result)
    }

    @Test
    fun arrivalScript_matchesExpectedFormat() {
        val script = ScriptBuilder.buildArrivalScript(
            route = "Interstate 75",
            direction = "Northbound",
            mileMarker = "33.5",
            color = "Red",
            make = "Honda",
            model = "CR-V",
            plateStateName = "Tennessee",
            plateNumber = "ABC1275",
            occupancy = "Occupied",
            isDispatched = false
        )
        assertEquals(
            "Interstate 75, Northbound, Mile marker 33.5, Red Honda CR-V, Tennessee tag, Alpha Bravo Charlie One Two Seven Five, Occupied.",
            script
        )
    }

    @Test
    fun arrivalScript_dispatchedIncludesSceneInfo() {
        val script = ScriptBuilder.buildArrivalScript(
            route = "Interstate 40",
            direction = "Westbound",
            mileMarker = "210",
            color = "White",
            make = "Freightliner",
            model = "Cascadia",
            plateStateName = "Georgia",
            plateNumber = "TR9",
            occupancy = "Occupied",
            isDispatched = true,
            sceneType = "Crash",
            sceneDetails = "2 vehicles, no injuries",
            lanes = setOf("Lane 1", "Lane 2"),
            services = setOf("THP", "EMS")
        )
        assertTrue(script.contains("on scene at Crash"))
        assertTrue(script.contains("Lane 1 and Lane 2 blocked"))
        assertTrue(script.contains("Requesting THP and EMS"))
    }

    @Test
    fun sceneUpdateScript_matchesExpectedFormat() {
        val script = ScriptBuilder.buildSceneUpdateScript(
            route = "Interstate 75",
            direction = "Northbound",
            mileMarker = "33.5",
            sceneType = "Disabled vehicle",
            sceneDetails = "",
            lanes = setOf("Lane 2"),
            services = setOf("Tow")
        )
        assertEquals(
            "Interstate 75, Northbound, Mile marker 33.5, update: Disabled vehicle, Lane 2 blocked, Requesting Tow.",
            script
        )
    }

    @Test
    fun gpsMilepostInterpolation_midpointBetween33And34() {
        val posts = listOf(
            MilepostRecord("06I007501P00000", "I0075", "Interstate 75", 33.0, 33.0, 35.1000, -84.9000),
            MilepostRecord("06I007501P00000", "I0075", "Interstate 75", 34.0, 34.0, 35.1100, -84.9000)
        )
        val suggestion = MilepostMath.interpolateMileMarkerFromGps(35.1050, -84.9000, posts)
        assertNotNull(suggestion)
        assertEquals("33.5", suggestion!!.mileMarker)
    }

    @Test
    fun mileMarkerToCoords_interpolatesBetweenBracketingPosts() {
        val posts = listOf(
            MilepostRecord("06I007501P00000", "I0075", "Interstate 75", 33.0, 33.0, 35.1000, -84.9000),
            MilepostRecord("06I007501P00000", "I0075", "Interstate 75", 34.0, 34.0, 35.1200, -84.8800)
        )
        val res = MilepostMath.interpolateCoordsForMileMarker(33.5, "Interstate 75", posts)
        assertTrue(res is MileMarkerLookupResult.Found)
        val found = res as MileMarkerLookupResult.Found
        assertEquals(35.1100, found.latitude, 0.0001)
        assertEquals(-84.8900, found.longitude, 0.0001)
        assertTrue(found.interpolated)
    }

    @Test
    fun routeCodeMapping_handlesCoveredAndUnsupportedRoutes() {
        assertEquals("I0075", ReferenceData.routeNameToTdotCode("Interstate 75"))
        assertEquals("S0385", ReferenceData.routeNameToTdotCode("State Route 385"))
        assertEquals("S0386", ReferenceData.routeNameToTdotCode("SR-386"))
        assertNull(ReferenceData.routeNameToTdotCode("US 127"))
    }
}
