package com.tdot.incidentassist.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.widget.RemoteViews
import com.tdot.incidentassist.R
import com.tdot.incidentassist.TdotApp
import com.tdot.incidentassist.data.ScheduleRepository
import com.tdot.incidentassist.domain.ScriptBuilder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Calendar

class ShiftSummaryWidgetProvider : AppWidgetProvider() {

    companion object {
        private const val REQ_ROOT = 5001

        fun refreshAll(context: Context) {
            val mgr = AppWidgetManager.getInstance(context)
            val ids = mgr.getAppWidgetIds(ComponentName(context, ShiftSummaryWidgetProvider::class.java))
            if (ids.isEmpty()) return
            val appCtx = context.applicationContext
            CoroutineScope(Dispatchers.IO).launch {
                val db = (appCtx as TdotApp).database
                val startOfDay = Calendar.getInstance().apply {
                    set(Calendar.HOUR_OF_DAY, 0)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }.timeInMillis

                val todayStops = runCatching { db.stopLogDao().getSince(startOfDay) }.getOrDefault(emptyList())
                val activeTagged = runCatching { db.taggedVehicleDao().countActive() }.getOrDefault(0)
                val totalSeconds = todayStops.sumOf { it.durationSeconds.coerceAtLeast(0L) }
                val cachedSched = runCatching { ScheduleRepository.loadCached(appCtx) }.getOrNull()

                val views = RemoteViews(appCtx.packageName, R.layout.widget_shift_summary).apply {
                    setTextViewText(R.id.ss_stops_count, todayStops.size.toString())
                    setTextViewText(R.id.ss_scene_time, "On scene: ${ScriptBuilder.formatDuration(totalSeconds)}")
                    setTextViewText(R.id.ss_tagged, "Tagged active: $activeTagged")
                    setTextViewText(
                        R.id.ss_schedule,
                        if (cachedSched != null) "Sched: ${cachedSched.weekTab}" else "Tap to view Log"
                    )
                    setOnClickPendingIntent(
                        R.id.ss_root,
                        WidgetIntents.buildMainActivityPendingIntent(appCtx, REQ_ROOT, openTab = "LOG")
                    )
                }

                withContext(Dispatchers.Main) {
                    ids.forEach { mgr.updateAppWidget(it, views) }
                }
            }
        }
    }

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        refreshAll(context)
    }
}
