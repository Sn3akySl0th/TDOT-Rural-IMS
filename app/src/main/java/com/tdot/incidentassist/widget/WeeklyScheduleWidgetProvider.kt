package com.tdot.incidentassist.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import android.widget.Toast
import com.tdot.incidentassist.R
import com.tdot.incidentassist.data.FieldToolsStore
import com.tdot.incidentassist.data.Region1Schedule
import com.tdot.incidentassist.data.ScheduleRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

class WeeklyScheduleWidgetProvider : AppWidgetProvider() {

    companion object {
        const val ACTION_REFRESH = "com.tdot.incidentassist.widget.WEEKLY_SCHEDULE_REFRESH"

        private const val REQ_ROOT = 7001
        private const val REQ_REFRESH = 7002

        private val dayLabels = listOf("SUN", "MON", "TUE", "WED", "THU", "FRI", "SAT")
        private val rowIds = listOf(
            R.id.ws_row_0, R.id.ws_row_1, R.id.ws_row_2, R.id.ws_row_3,
            R.id.ws_row_4, R.id.ws_row_5, R.id.ws_row_6
        )
        private val dayTextIds = listOf(
            R.id.ws_day_0, R.id.ws_day_1, R.id.ws_day_2, R.id.ws_day_3,
            R.id.ws_day_4, R.id.ws_day_5, R.id.ws_day_6
        )
        private val shiftTextIds = listOf(
            R.id.ws_shift_0, R.id.ws_shift_1, R.id.ws_shift_2, R.id.ws_shift_3,
            R.id.ws_shift_4, R.id.ws_shift_5, R.id.ws_shift_6
        )

        fun refreshAllFromCache(context: Context) {
            val mgr = AppWidgetManager.getInstance(context)
            val ids = mgr.getAppWidgetIds(ComponentName(context, WeeklyScheduleWidgetProvider::class.java))
            if (ids.isEmpty()) return
            val views = buildViews(context)
            ids.forEach { mgr.updateAppWidget(it, views) }
        }

        fun fetchAndRefresh(context: Context, showToast: Boolean = false, onDone: (() -> Unit)? = null) {
            val appCtx = context.applicationContext
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    val weekTab = Region1Schedule.weekTabNameForOffset(0)
                    ScheduleRepository.fetchLive(appCtx, weekTab).fold(
                        onSuccess = {
                            withContext(Dispatchers.Main) {
                                refreshAllFromCache(appCtx)
                                if (showToast) {
                                    Toast.makeText(appCtx, "Schedule updated ($weekTab)", Toast.LENGTH_SHORT).show()
                                }
                            }
                        },
                        onFailure = { err ->
                            withContext(Dispatchers.Main) {
                                refreshAllFromCache(appCtx)
                                if (showToast) {
                                    Toast.makeText(
                                        appCtx,
                                        "Schedule refresh failed: ${err.message}",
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

        private fun buildViews(context: Context): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_weekly_schedule)
            val weekTab = Region1Schedule.weekTabNameForOffset(0)
            val driverName = FieldToolsStore(context).getDriverName().trim()
            val schedule = ScheduleRepository.loadCached(context, weekTab)

            views.setTextViewText(R.id.ws_badge, "SCHED $weekTab")
            views.setTextViewText(
                R.id.ws_driver,
                if (driverName.isNotBlank()) driverName else "No driver set"
            )

            val openPi = WidgetIntents.buildMainActivityPendingIntent(
                context, REQ_ROOT, openTab = "PATROL", openSchedule = true
            )
            views.setOnClickPendingIntent(R.id.ws_root, openPi)

            val refreshIntent = Intent(context, WeeklyScheduleWidgetProvider::class.java).apply {
                action = ACTION_REFRESH
            }
            val refreshPi = PendingIntent.getBroadcast(
                context, REQ_REFRESH, refreshIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.ws_btn_refresh, refreshPi)

            if (schedule == null) {
                views.setViewVisibility(R.id.ws_days_container, View.GONE)
                views.setViewVisibility(R.id.ws_empty, View.VISIBLE)
                views.setTextViewText(R.id.ws_empty, "Tap REFRESH to load $weekTab schedule")
                return views
            }

            if (driverName.isBlank()) {
                views.setViewVisibility(R.id.ws_days_container, View.GONE)
                views.setViewVisibility(R.id.ws_empty, View.VISIBLE)
                views.setTextViewText(
                    R.id.ws_empty,
                    "Set your driver name in Field Tools to highlight your shifts"
                )
                return views
            }

            views.setViewVisibility(R.id.ws_empty, View.GONE)
            views.setViewVisibility(R.id.ws_days_container, View.VISIBLE)

            val needle = driverName.lowercase(Locale.US).substringAfterLast(" ")
            val today = Region1Schedule.todayDayIndex()

            for (dayIdx in 0..6) {
                val isToday = dayIdx == today
                views.setInt(
                    rowIds[dayIdx],
                    "setBackgroundResource",
                    if (isToday) R.drawable.widget_row_today else R.drawable.widget_row_normal
                )

                val dayLabel = if (isToday) "${dayLabels[dayIdx]}•" else dayLabels[dayIdx]
                views.setTextViewText(dayTextIds[dayIdx], dayLabel)
                views.setTextColor(dayTextIds[dayIdx], if (isToday) 0xFFF59E0B.toInt() else 0xFFCBD5E1.toInt())

                val matches = schedule.entries.filter { entry ->
                    needle.length >= 2 &&
                        entry.driversByDay.getOrNull(dayIdx).orEmpty().lowercase(Locale.US).contains(needle)
                }

                if (matches.isEmpty()) {
                    views.setTextViewText(shiftTextIds[dayIdx], "OFF")
                    views.setTextColor(shiftTextIds[dayIdx], if (isToday) 0xFFCBD5E1.toInt() else 0xFF64748B.toInt())
                } else {
                    val summary = matches.joinToString(" / ") { entry ->
                        if (entry.isOnCall) "ON CALL" else "${entry.shift} • ${entry.route}"
                    }
                    val hasOnlyOnCall = matches.all { it.isOnCall }
                    views.setTextViewText(shiftTextIds[dayIdx], summary)
                    views.setTextColor(
                        shiftTextIds[dayIdx],
                        when {
                            isToday -> 0xFFFCD34D.toInt()
                            hasOnlyOnCall -> 0xFF38BDF8.toInt()
                            else -> 0xFFF8FAFC.toInt()
                        }
                    )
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
