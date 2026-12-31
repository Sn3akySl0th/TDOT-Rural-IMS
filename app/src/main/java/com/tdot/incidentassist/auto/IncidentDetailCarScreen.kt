package com.tdot.incidentassist.auto

import android.content.Intent
import android.net.Uri
import androidx.car.app.CarContext
import androidx.car.app.CarToast
import androidx.car.app.Screen
import androidx.car.app.model.Action
import androidx.car.app.model.ActionStrip
import androidx.car.app.model.CarColor
import androidx.car.app.model.Pane
import androidx.car.app.model.PaneTemplate
import androidx.car.app.model.Row
import androidx.car.app.model.Template
import java.util.Locale

class IncidentDetailCarScreen(
    carContext: CarContext,
    private val title: String,
    private val primaryLine: String,
    private val secondaryLine: String?,
    private val latitude: Double?,
    private val longitude: Double?,
    private val onMarkStillHere: (() -> Unit)? = null,
    private val onMarkGone: (() -> Unit)? = null
) : Screen(carContext) {

    override fun onGetTemplate(): Template {
        val paneBuilder = Pane.Builder()
            .addRow(
                Row.Builder()
                    .setTitle(primaryLine.ifBlank { "Details" })
                    .apply {
                        if (!secondaryLine.isNullOrBlank()) {
                            addText(secondaryLine)
                        }
                    }
                    .build()
            )

        if (latitude != null && longitude != null) {
            paneBuilder.addRow(
                Row.Builder()
                    .setTitle("Coordinates")
                    .addText(String.format(Locale.US, "%.5f, %.5f", latitude, longitude))
                    .build()
            )
        } else {
            paneBuilder.addRow(
                Row.Builder()
                    .setTitle("Navigation")
                    .addText("No GPS coordinates saved for this stop.")
                    .build()
            )
        }

        val hasTaggedActions = onMarkStillHere != null || onMarkGone != null

        if (hasTaggedActions) {
            if (onMarkStillHere != null) {
                paneBuilder.addAction(
                    Action.Builder()
                        .setTitle("Still Here")
                        .setOnClickListener { onMarkStillHere.invoke() }
                        .build()
                )
            }
            if (onMarkGone != null) {
                paneBuilder.addAction(
                    Action.Builder()
                        .setTitle("Gone")
                        .setBackgroundColor(CarColor.GREEN)
                        .setOnClickListener { onMarkGone.invoke() }
                        .build()
                )
            }
        } else if (latitude != null && longitude != null) {
            paneBuilder.addAction(
                Action.Builder()
                    .setTitle("Navigate")
                    .setBackgroundColor(CarColor.GREEN)
                    .setOnClickListener { startCarNavigation(latitude, longitude, title) }
                    .build()
            )
        }

        return PaneTemplate.Builder(paneBuilder.build())
            .setTitle(title.take(60))
            .setHeaderAction(Action.BACK)
            .apply {
                if (hasTaggedActions && latitude != null && longitude != null) {
                    @Suppress("DEPRECATION")
                    setActionStrip(
                        ActionStrip.Builder()
                            .addAction(
                                Action.Builder()
                                    .setTitle("Navigate")
                                    .setOnClickListener { startCarNavigation(latitude, longitude, title) }
                                    .build()
                            )
                            .build()
                    )
                }
            }
            .build()
    }

    private fun startCarNavigation(lat: Double, lon: Double, label: String) {
        val encodedLabel = Uri.encode(label)
        val uri = Uri.parse(String.format(Locale.US, "geo:%.6f,%.6f?q=%.6f,%.6f(%s)", lat, lon, lat, lon, encodedLabel))
        val navIntent = Intent(CarContext.ACTION_NAVIGATE, uri)
        try {
            carContext.startCarApp(navIntent)
        } catch (_: Exception) {
            CarToast.makeText(carContext, "No navigation app available on car", CarToast.LENGTH_SHORT).show()
        }
    }
}
