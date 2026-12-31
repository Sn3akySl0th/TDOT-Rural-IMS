package com.tdot.incidentassist.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.view.View
import android.widget.RemoteViews
import android.widget.Toast
import com.tdot.incidentassist.R
import com.tdot.incidentassist.data.RegionAssignmentStore
import com.tdot.incidentassist.data.SmartWayEvent
import com.tdot.incidentassist.data.TdotApiClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class SmartWayWidgetProvider : AppWidgetProvider() {

    companion object {
        const val ACTION_REFRESH = "com.tdot.incidentassist.widget.SMARTWAY_REFRESH"

        private const val PREFS_NAME = "tdot_smartway_widget"
        private const val KEY_CACHE_JSON = "events_json"
        private const val KEY_UPDATED_AT = "updated_at"

        private const val REQ_ROOT = 3001
        private const val REQ_REFRESH = 3002
        private const val REQ_EVENT_BASE = 3010

        fun refreshAllFromCache(context: Context) {
            val mgr = AppWidgetManager.getInstance(context)
            val ids = mgr.getAppWidgetIds(ComponentName(context, SmartWayWidgetProvider::class.java))
            if (ids.isEmpty()) return
            val views = buildViewsFromCache(context)
            ids.forEach { mgr.updateAppWidget(it, views) }
        }

        fun fetchAndRefresh(context: Context, showToast: Boolean = false, onDone: (() -> Unit)? = null) {
            val appCtx = context.applicationContext
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    val result = TdotApiClient().fetchSmartWayEvents(maxRecords = 80)
                    result.fold(
                        onSuccess = { events ->
                            val assignment = RegionAssignmentStore(appCtx).load()
                            val region = assignment.region
                            val ranked = events.sortedWith(
                                compareByDescending<SmartWayEvent> {
                                    region?.contains(it.latitude, it.longitude) == true
                                }.thenByDescending { it.hasClosure }
                            ).take(3)
                            saveCache(appCtx, ranked)
                            withContext(Dispatchers.Main) {
                                refreshAllFromCache(appCtx)
                                if (showToast) {
                                    Toast.makeText(
                                        appCtx,
                                        "SmartWay updated (${events.size} active)",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            }
                        },
                        onFailure = { err ->
                            withContext(Dispatchers.Main) {
                                refreshAllFromCache(appCtx)
                                if (showToast) {
                                    Toast.makeText(
                                        appCtx,
                                        "SmartWay refresh failed: ${err.message}",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            }
                        }
                    )
                } finally {
                    onDone?.invoke()
                }
            }
        }

        private fun saveCache(context: Context, events: List<SmartWayEvent>) {
            val arr = JSONArray()
            events.forEach { ev ->
                val obj = JSONObject().apply {
                    put("title", buildEventLine(ev))
                    put("lat", ev.latitude)
                    put("lon", ev.longitude)
                    put("closure", ev.hasClosure)
                }
                arr.put(obj)
            }
            val updated = SimpleDateFormat("h:mm a", Locale.US).format(Date())
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
                .putString(KEY_CACHE_JSON, arr.toString())
                .putString(KEY_UPDATED_AT, updated)
                .apply()
        }

        private fun buildEventLine(ev: SmartWayEvent): String {
            val prefix = if (ev.hasClosure) "CLOSED" else ev.eventType.uppercase(Locale.US)
            val detail = ev.eventSubtype.ifBlank { ev.description }.trim()
            val county = if (ev.countyName.isNotBlank()) "${ev.countyName} Co." else ""
            return listOf(prefix, county, detail)
                .filter { it.isNotBlank() }
                .joinToString(" • ")
        }

        private fun buildViewsFromCache(context: Context): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_smartway)
            val assignment = RegionAssignmentStore(context).load()
            views.setTextViewText(R.id.sw_badge, "SMARTWAY • ${assignment.shortBadge.uppercase(Locale.US)}")

            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val updated = prefs.getString(KEY_UPDATED_AT, "").orEmpty()
            views.setTextViewText(R.id.sw_updated, if (updated.isNotBlank()) updated else "")

            val openMapPi = WidgetIntents.buildMainActivityPendingIntent(
                context, REQ_ROOT, openTab = "MAP"
            )
            views.setOnClickPendingIntent(R.id.sw_root, openMapPi)

            val refreshIntent = Intent(context, SmartWayWidgetProvider::class.java).apply {
                action = ACTION_REFRESH
            }
            val refreshPi = PendingIntent.getBroadcast(
                context, REQ_REFRESH, refreshIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.sw_btn_refresh, refreshPi)

            val rowIds = listOf(R.id.sw_event_1, R.id.sw_event_2, R.id.sw_event_3)
            val raw = prefs.getString(KEY_CACHE_JSON, null)
            val arr = runCatching { if (raw != null) JSONArray(raw) else JSONArray() }.getOrDefault(JSONArray())

            if (arr.length() == 0) {
                views.setViewVisibility(R.id.sw_event_1, View.VISIBLE)
                views.setTextViewText(R.id.sw_event_1, "No alerts loaded — tap REFRESH")
                views.setTextColor(R.id.sw_event_1, 0xFFCBD5E1.toInt())
                views.setOnClickPendingIntent(R.id.sw_event_1, openMapPi)
                views.setViewVisibility(R.id.sw_event_2, View.GONE)
                views.setViewVisibility(R.id.sw_event_3, View.GONE)
                return views
            }

            rowIds.forEachIndexed { idx, viewId ->
                if (idx < arr.length()) {
                    val obj = arr.getJSONObject(idx)
                    val title = obj.optString("title", "TDOT Event")
                    val lat = obj.optDouble("lat", Double.NaN)
                    val lon = obj.optDouble("lon", Double.NaN)
                    val isClosure = obj.optBoolean("closure", false)

                    views.setViewVisibility(viewId, View.VISIBLE)
                    views.setTextViewText(viewId, title)
                    views.setTextColor(viewId, if (isClosure) 0xFFFCA5A5.toInt() else 0xFFF8FAFC.toInt())

                    val clickPi = if (!lat.isNaN() && !lon.isNaN()) {
                        val navUri = Uri.parse(String.format(Locale.US, "google.navigation:q=%.6f,%.6f", lat, lon))
                        val navIntent = Intent(Intent.ACTION_VIEW, navUri).apply {
                            setPackage("com.google.android.apps.maps")
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK
                        }
                        PendingIntent.getActivity(
                            context,
                            REQ_EVENT_BASE + idx,
                            navIntent,
                            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                        )
                    } else {
                        openMapPi
                    }
                    views.setOnClickPendingIntent(viewId, clickPi)
                } else {
                    views.setViewVisibility(viewId, View.GONE)
                }
            }

            return views
        }
    }

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        refreshAllFromCache(context)
        val pending = goAsync()
        fetchAndRefresh(context, showToast = false) { pending.finish() }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_REFRESH) {
            val pending = goAsync()
            fetchAndRefresh(context, showToast = true) { pending.finish() }
        }
    }
}
