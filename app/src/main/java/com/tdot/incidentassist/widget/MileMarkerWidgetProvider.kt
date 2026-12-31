package com.tdot.incidentassist.widget

import android.Manifest
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.widget.RemoteViews
import android.widget.Toast
import androidx.core.content.ContextCompat
import com.tdot.incidentassist.R
import com.tdot.incidentassist.data.LocationHelper
import com.tdot.incidentassist.data.TdotApiClient
import com.tdot.incidentassist.domain.ScriptBuilder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MileMarkerWidgetProvider : AppWidgetProvider() {

    companion object {
        const val ACTION_REFRESH_GPS = "com.tdot.incidentassist.widget.MM_REFRESH_GPS"
        const val ACTION_COPY_LOCATION = "com.tdot.incidentassist.widget.MM_COPY_LOCATION"

        private const val PREFS_NAME = "tdot_mile_marker_widget"
        private const val KEY_ROUTE = "route"
        private const val KEY_DIR = "direction"
        private const val KEY_MM = "mile_marker"
        private const val KEY_TIME = "updated_time"

        private const val REQ_ROOT = 4001
        private const val REQ_REFRESH = 4002
        private const val REQ_COPY = 4003

        fun refreshAllFromCache(context: Context) {
            val mgr = AppWidgetManager.getInstance(context)
            val ids = mgr.getAppWidgetIds(ComponentName(context, MileMarkerWidgetProvider::class.java))
            if (ids.isEmpty()) return
            val views = buildViews(context)
            ids.forEach { mgr.updateAppWidget(it, views) }
        }

        private fun buildViews(context: Context): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_mile_marker)
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val route = prefs.getString(KEY_ROUTE, "").orEmpty()
            val dir = prefs.getString(KEY_DIR, "").orEmpty()
            val mm = prefs.getString(KEY_MM, "").orEmpty()
            val updated = prefs.getString(KEY_TIME, "").orEmpty()

            if (mm.isNotBlank() && route.isNotBlank()) {
                val dirAbbr = when (dir) {
                    "Northbound" -> "NB"
                    "Southbound" -> "SB"
                    "Eastbound" -> "EB"
                    "Westbound" -> "WB"
                    else -> dir
                }
                views.setTextViewText(R.id.mm_value, "MM $mm")
                views.setTextViewText(R.id.mm_route, listOf(route, dirAbbr).filter { it.isNotBlank() }.joinToString(" "))
                views.setTextViewText(
                    R.id.mm_note,
                    if (updated.isNotBlank()) "Verify sign • $updated" else "Verify green sign"
                )
            } else {
                views.setTextViewText(R.id.mm_value, "MM --")
                views.setTextViewText(R.id.mm_route, "Tap GPS to locate")
                views.setTextViewText(R.id.mm_note, "Verify green sign")
            }

            views.setOnClickPendingIntent(
                R.id.mm_root,
                WidgetIntents.buildMainActivityPendingIntent(context, REQ_ROOT, openTab = "STAGE_1")
            )

            val refreshIntent = Intent(context, MileMarkerWidgetProvider::class.java).apply {
                action = ACTION_REFRESH_GPS
            }
            val refreshPi = PendingIntent.getBroadcast(
                context, REQ_REFRESH, refreshIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.mm_btn_refresh, refreshPi)

            val copyIntent = Intent(context, MileMarkerWidgetProvider::class.java).apply {
                action = ACTION_COPY_LOCATION
            }
            val copyPi = PendingIntent.getBroadcast(
                context, REQ_COPY, copyIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.mm_btn_copy, copyPi)

            return views
        }
    }

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        refreshAllFromCache(context)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            ACTION_REFRESH_GPS -> {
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
                        val bearing = if (loc.hasBearing()) loc.bearing else null
                        TdotApiClient().suggestFromGps(loc.latitude, loc.longitude, bearing).fold(
                            onSuccess = { s ->
                                val now = SimpleDateFormat("h:mm a", Locale.US).format(Date())
                                appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
                                    .putString(KEY_ROUTE, s.routeName)
                                    .putString(KEY_DIR, s.direction)
                                    .putString(KEY_MM, s.mileMarker)
                                    .putString(KEY_TIME, now)
                                    .apply()
                                withContext(Dispatchers.Main) {
                                    refreshAllFromCache(appCtx)
                                    Toast.makeText(
                                        appCtx,
                                        "${s.routeName} MM ${s.mileMarker} — verify sign",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            },
                            onFailure = { err ->
                                withContext(Dispatchers.Main) {
                                    Toast.makeText(
                                        appCtx,
                                        err.message ?: "No TDOT milepost nearby",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            }
                        )
                    } finally {
                        pending.finish()
                    }
                }
            }
            ACTION_COPY_LOCATION -> {
                val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                val route = prefs.getString(KEY_ROUTE, "").orEmpty()
                val dir = prefs.getString(KEY_DIR, "").orEmpty()
                val mm = prefs.getString(KEY_MM, "").orEmpty()
                val text = ScriptBuilder.formatLocation(route, dir, mm)
                if (text.isBlank()) {
                    Toast.makeText(context, "Tap GPS first to locate mile marker", Toast.LENGTH_SHORT).show()
                } else {
                    val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cb.setPrimaryClip(ClipData.newPlainText("Location", text))
                    Toast.makeText(context, "Copied: $text", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }
}
