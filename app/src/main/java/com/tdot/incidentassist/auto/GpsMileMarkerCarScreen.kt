package com.tdot.incidentassist.auto

import android.Manifest
import android.content.pm.PackageManager
import androidx.car.app.CarContext
import androidx.car.app.Screen
import androidx.car.app.model.Action
import androidx.car.app.model.ActionStrip
import androidx.car.app.model.Pane
import androidx.car.app.model.PaneTemplate
import androidx.car.app.model.Row
import androidx.car.app.model.Template
import androidx.core.content.ContextCompat
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import com.tdot.incidentassist.data.GpsSuggestion
import com.tdot.incidentassist.data.LocationHelper
import com.tdot.incidentassist.data.MilepostMath
import com.tdot.incidentassist.data.TdotApiClient
import com.tdot.incidentassist.data.TurnaroundStore
import com.tdot.incidentassist.data.WeatherAlertSummary
import com.tdot.incidentassist.data.WindSummary
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.util.Locale

class GpsMileMarkerCarScreen(carContext: CarContext) : Screen(carContext) {
    private val apiClient = TdotApiClient()
    private val turnaroundStore = TurnaroundStore(carContext)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    private var isLoading = true
    private var errorMessage: String? = null
    private var suggestion: GpsSuggestion? = null
    private var windSummary: WindSummary? = null
    private var weatherAlert: WeatherAlertSummary? = null
    private var speedMph: Int? = null
    private var nearestTurnaroundText: String? = null
    private var startedOnce = false

    init {
        lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onStart(owner: LifecycleOwner) {
                if (!startedOnce) {
                    startedOnce = true
                    lookupLocation()
                }
            }

            override fun onDestroy(owner: LifecycleOwner) {
                scope.cancel()
            }
        })
    }

    private fun hasLocationPermission(): Boolean {
        val fine = ContextCompat.checkSelfPermission(
            carContext, Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(
            carContext, Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    private fun lookupLocation() {
        if (!hasLocationPermission()) {
            isLoading = false
            suggestion = null
            errorMessage = "Grant Location permission on your phone to look up your GPS mile marker."
            invalidate()
            return
        }

        isLoading = true
        errorMessage = null
        invalidate()
        scope.launch {
            val locResult = LocationHelper.getCurrentLocation(carContext)
            locResult.fold(
                onSuccess = { loc ->
                    speedMph = if (loc.hasSpeed()) (loc.speed * 2.23694).toInt() else null
                    val mmResult = apiClient.suggestFromGps(
                        latitude = loc.latitude,
                        longitude = loc.longitude,
                        bearingDeg = LocationHelper.effectiveBearing(loc)
                    )
                    windSummary = apiClient.fetchCurrentWind(loc.latitude, loc.longitude)
                    weatherAlert = apiClient.fetchTopWeatherAlert(loc.latitude, loc.longitude)
                    nearestTurnaroundText = runCatching {
                        turnaroundStore.loadAll()
                            .map { t ->
                                t to (MilepostMath.haversineMeters(loc.latitude, loc.longitude, t.latitude, t.longitude) / 1609.344)
                            }
                            .minByOrNull { it.second }
                            ?.let { (t, mi) ->
                                String.format(
                                    Locale.US,
                                    "%.1f mi • %s%s",
                                    mi,
                                    t.route.ifBlank { "Interstate" },
                                    if (t.mileMarker.isNotBlank()) " MM ${t.mileMarker}" else ""
                                )
                            }
                    }.getOrNull()

                    isLoading = false
                    mmResult.fold(
                        onSuccess = { suggestion = it },
                        onFailure = { errorMessage = it.message ?: "No TDOT milepost matched." }
                    )
                },
                onFailure = {
                    isLoading = false
                    errorMessage = it.message ?: "GPS fix unavailable."
                }
            )
            invalidate()
        }
    }

    override fun onGetTemplate(): Template {
        if (isLoading) {
            return PaneTemplate.Builder(
                Pane.Builder().setLoading(true).build()
            )
                .setTitle("GPS Mile Marker")
                .setHeaderAction(Action.BACK)
                .build()
        }

        val refreshStrip = ActionStrip.Builder()
            .addAction(
                Action.Builder()
                    .setTitle("Refresh")
                    .setOnClickListener { lookupLocation() }
                    .build()
            )
            .build()

        val err = errorMessage
        val s = suggestion
        if (err != null || s == null) {
            val pane = Pane.Builder()
                .addRow(
                    Row.Builder()
                        .setTitle("Mile Marker Unavailable")
                        .addText((err ?: "Unable to determine mile marker.").take(100))
                        .build()
                )
                .addAction(
                    Action.Builder()
                        .setTitle("Retry")
                        .setOnClickListener { lookupLocation() }
                        .build()
                )
                .build()
            return PaneTemplate.Builder(pane)
                .setTitle("GPS Mile Marker")
                .setHeaderAction(Action.BACK)
                .setActionStrip(refreshStrip)
                .build()
        }

        val offHighway = s.distanceMeters > 240.0
        val routeLine = buildString {
            append(s.routeName)
            if (s.direction.isNotBlank()) append(" ${s.direction}")
            append(" • MM ${s.mileMarker}")
        }
        val statusText = buildString {
            append(if (offHighway) "Off highway" else "On highway")
            speedMph?.let { append(" • $it mph") }
            append(" • ${s.note}")
        }.take(90)

        val paneBuilder = Pane.Builder()
            .addRow(
                Row.Builder()
                    .setTitle(routeLine.take(60))
                    .addText(statusText)
                    .build()
            )

        nearestTurnaroundText?.let { ta ->
            paneBuilder.addRow(
                Row.Builder()
                    .setTitle("Nearest Turnaround")
                    .addText(ta.take(80))
                    .build()
            )
        }

        val wxLine = listOfNotNull(
            windSummary?.let { w ->
                buildString {
                    w.tempF?.let { append("${it}°F • ") }
                    append("Wind ${w.speedMph} mph")
                    if (w.gustsMph > w.speedMph) append(" (gusts ${w.gustsMph})")
                }
            },
            weatherAlert?.let { "ALERT: ${it.event}" }
        ).joinToString(" • ").take(90)

        if (wxLine.isNotBlank()) {
            paneBuilder.addRow(
                Row.Builder()
                    .setTitle("Weather & Wind")
                    .addText(wxLine)
                    .build()
            )
        } else {
            paneBuilder.addRow(
                Row.Builder()
                    .setTitle("Coordinates")
                    .addText(String.format(Locale.US, "%.5f, %.5f", s.latitude, s.longitude))
                    .build()
            )
        }

        paneBuilder.addAction(
            Action.Builder()
                .setTitle("Refresh")
                .setOnClickListener { lookupLocation() }
                .build()
        )

        return PaneTemplate.Builder(paneBuilder.build())
            .setTitle("Patrol HUD")
            .setHeaderAction(Action.BACK)
            .setActionStrip(refreshStrip)
            .build()
    }
}
