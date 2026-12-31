package com.tdot.incidentassist.widget

import android.Manifest
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.widget.RemoteViews
import android.widget.Toast
import androidx.core.content.ContextCompat
import com.tdot.incidentassist.R
import com.tdot.incidentassist.data.LocationHelper
import com.tdot.incidentassist.data.MilepostMath
import com.tdot.incidentassist.data.TurnaroundStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

class TurnaroundWidgetProvider : AppWidgetProvider() {

    companion object {
        const val ACTION_FIND_NEAREST = "com.tdot.incidentassist.widget.TA_FIND_NEAREST"

        private const val PREFS_NAME = "tdot_turnaround_widget"
        private const val KEY_TITLE = "title"
        private const val KEY_SUBTITLE = "subtitle"
        private const val KEY_LAT = "lat"
        private const val KEY_LON = "lon"

        private const val REQ_ROOT = 6001
        private const val REQ_GPS = 6002
        private const val REQ_MAPS = 6003
        private const val REQ_WAZE = 6004

        fun refreshAllFromCache(context: Context) {
            val mgr = AppWidgetManager.getInstance(context)
            val ids = mgr.getAppWidgetIds(ComponentName(context, TurnaroundWidgetProvider::class.java))
            if (ids.isEmpty()) return
            val views = buildViews(context)
            ids.forEach { mgr.updateAppWidget(it, views) }
        }

        private fun buildViews(context: Context): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_turnaround)
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val title = prefs.getString(KEY_TITLE, "").orEmpty()
            val subtitle = prefs.getString(KEY_SUBTITLE, "").orEmpty()
            val hasCoords = prefs.contains(KEY_LAT) && prefs.contains(KEY_LON)
            val lat = prefs.getFloat(KEY_LAT, 0f).toDouble()
            val lon = prefs.getFloat(KEY_LON, 0f).toDouble()

            val openMapPi = WidgetIntents.buildMainActivityPendingIntent(
                context, REQ_ROOT, openTab = "MAP"
            )
            views.setOnClickPendingIntent(R.id.ta_root, openMapPi)

            val gpsIntent = Intent(context, TurnaroundWidgetProvider::class.java).apply {
                action = ACTION_FIND_NEAREST
            }
            val gpsPi = PendingIntent.getBroadcast(
                context, REQ_GPS, gpsIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.ta_btn_gps, gpsPi)

            if (title.isNotBlank() && hasCoords) {
                views.setTextViewText(R.id.ta_title, title)
                views.setTextViewText(R.id.ta_subtitle, subtitle)

                val mapsUri = Uri.parse(String.format(Locale.US, "google.navigation:q=%.6f,%.6f", lat, lon))
                val mapsIntent = Intent(Intent.ACTION_VIEW, mapsUri).apply {
                    setPackage("com.google.android.apps.maps")
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                }
                views.setOnClickPendingIntent(
                    R.id.ta_btn_maps,
                    PendingIntent.getActivity(
                        context, REQ_MAPS, mapsIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                )

                val wazeUri = Uri.parse(String.format(Locale.US, "https://waze.com/ul?ll=%.6f,%.6f&navigate=yes", lat, lon))
                val wazeIntent = Intent(Intent.ACTION_VIEW, wazeUri).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                }
                views.setOnClickPendingIntent(
                    R.id.ta_btn_waze,
                    PendingIntent.getActivity(
                        context, REQ_WAZE, wazeIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                )
            } else {
                val count = TurnaroundStore(context).loadAll().size
                views.setTextViewText(
                    R.id.ta_title,
                    if (count == 0) "No turnarounds" else "$count saved"
                )
                views.setTextViewText(
                    R.id.ta_subtitle,
                    if (count == 0) "Save turnarounds on Map tab" else "Tap GPS to find closest"
                )
                views.setOnClickPendingIntent(R.id.ta_btn_maps, openMapPi)
                views.setOnClickPendingIntent(R.id.ta_btn_waze, openMapPi)
            }

            return views
        }
    }

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        refreshAllFromCache(context)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_FIND_NEAREST) {
            val points = TurnaroundStore(context).loadAll()
            if (points.isEmpty()) {
                Toast.makeText(context, "No saved turnarounds yet — add them on Map tab", Toast.LENGTH_SHORT).show()
                return
            }

            val hasPerm = ContextCompat.checkSelfPermission(
                context, Manifest.permission.ACCESS_FINE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(
                    context, Manifest.permission.ACCESS_COARSE_LOCATION
                ) == PackageManager.PERMISSION_GRANTED

            if (!hasPerm) {
                Toast.makeText(context, "Open app to grant Location permission", Toast.LENGTH_SHORT).show()
                return
            }

            val pending = goAsync()
            val appCtx = context.applicationContext
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    val loc = LocationHelper.getCurrentLocation(appCtx).getOrElse { err ->
                        withContext(Dispatchers.Main) {
                            Toast.makeText(appCtx, err.message ?: "GPS unavailable", Toast.LENGTH_SHORT).show()
                        }
                        return@launch
                    }

                    val closest = points.minByOrNull {
                        MilepostMath.haversineMeters(loc.latitude, loc.longitude, it.latitude, it.longitude)
                    } ?: return@launch
                    val distMiles = MilepostMath.haversineMeters(
                        loc.latitude, loc.longitude, closest.latitude, closest.longitude
                    ) / 1609.344

                    val title = buildString {
                        append(closest.route.ifBlank { "Turnaround" })
                        if (closest.mileMarker.isNotBlank()) append(" MM ${closest.mileMarker}")
                    }
                    val subtitle = buildString {
                        append(String.format(Locale.US, "%.1f mi away", distMiles))
                        if (closest.note.isNotBlank()) append(" • ${closest.note}")
                    }

                    appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
                        .putString(KEY_TITLE, title)
                        .putString(KEY_SUBTITLE, subtitle)
                        .putFloat(KEY_LAT, closest.latitude.toFloat())
                        .putFloat(KEY_LON, closest.longitude.toFloat())
                        .apply()

                    withContext(Dispatchers.Main) {
                        refreshAllFromCache(appCtx)
                        Toast.makeText(appCtx, "Closest: $title (${String.format(Locale.US, "%.1f mi", distMiles)})", Toast.LENGTH_SHORT).show()
                    }
                } finally {
                    pending.finish()
                }
            }
        }
    }
}
