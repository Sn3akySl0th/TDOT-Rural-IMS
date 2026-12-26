package com.tdot.incidentassist.auto

import android.Manifest
import android.content.pm.PackageManager
import androidx.car.app.CarContext
import androidx.car.app.Screen
import androidx.car.app.model.Action
import androidx.car.app.model.ActionStrip
import androidx.car.app.model.MessageTemplate
import androidx.car.app.model.Pane
import androidx.car.app.model.PaneTemplate
import androidx.car.app.model.Row
import androidx.car.app.model.Template
import androidx.core.content.ContextCompat
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import com.tdot.incidentassist.data.GpsSuggestion
import com.tdot.incidentassist.data.LocationHelper
import com.tdot.incidentassist.data.TdotApiClient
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
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var isLoading = true
    private var errorMessage: String? = null
    private var suggestion: GpsSuggestion? = null
    private var windSummary: WindSummary? = null
    private var weatherAlert: WeatherAlertSummary? = null

    init {
        lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onDestroy(owner: LifecycleOwner) {
                scope.cancel()
            }
        })
        lookupLocation()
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
                    val mmResult = apiClient.suggestFromGps(
                        latitude = loc.latitude,
                        longitude = loc.longitude,
                        bearingDeg = if (loc.hasBearing()) loc.bearing else null
                    )
                    windSummary = apiClient.fetchCurrentWind(loc.latitude, loc.longitude)
                    weatherAlert = apiClient.fetchTopWeatherAlert(loc.latitude, loc.longitude)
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
        val refreshStrip = ActionStrip.Builder()
            .addAction(
                Action.Builder()
                    .setTitle("Refresh")
                    .setOnClickListener { lookupLocation() }
                    .build()
            )
            .build()

        if (isLoading) {
            return PaneTemplate.Builder(
                Pane.Builder().setLoading(true).build()
            )
                .setTitle("GPS Mile Marker")
                .setHeaderAction(Action.BACK)
                .build()
        }

        val err = errorMessage
        val s = suggestion
        if (err != null || s == null) {
            return MessageTemplate.Builder(err ?: "Unable to determine mile marker.")
                .setTitle("GPS Mile Marker")
                .setHeaderAction(Action.BACK)
                .addAction(
                    Action.Builder()
                        .setTitle("Retry")
                        .setOnClickListener { lookupLocation() }
                        .build()
                )
                .build()
        }

        val routeLine = buildString {
            append(s.routeName)
            if (s.direction.isNotBlank()) append(" ${s.direction}")
            append(" • MM ${s.mileMarker}")
        }
        val paneBuilder = Pane.Builder()
            .addRow(
                Row.Builder()
                    .setTitle(routeLine)
                    .addText(s.note)
                    .build()
            )
        windSummary?.let { w ->
            paneBuilder.addRow(
                Row.Builder()
                    .setTitle("Wind: ${w.speedMph} mph (gusts ${w.gustsMph} mph)")
                    .apply {
                        weatherAlert?.let { wx -> addText("ALERT: ${wx.event}") }
                    }
                    .build()
            )
        } ?: weatherAlert?.let { wx ->
            paneBuilder.addRow(
                Row.Builder()
                    .setTitle("Weather: ${wx.event}")
                    .addText(wx.headline.take(80))
                    .build()
            )
        }
        paneBuilder
            .addRow(
                Row.Builder()
                    .setTitle("Coordinates")
                    .addText(String.format(Locale.US, "%.5f, %.5f", s.latitude, s.longitude))
                    .build()
            )
            .addAction(
                Action.Builder()
                    .setTitle("Refresh")
                    .setOnClickListener { lookupLocation() }
                    .build()
            )

        return PaneTemplate.Builder(paneBuilder.build())
            .setTitle("GPS Mile Marker")
            .setHeaderAction(Action.BACK)
            .setActionStrip(refreshStrip)
            .build()
    }
}
