package com.tdot.incidentassist.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import android.view.View
import android.widget.RemoteViews
import android.widget.Toast
import com.tdot.incidentassist.R
import com.tdot.incidentassist.TdotApp
import com.tdot.incidentassist.data.IncidentDraftEntity
import com.tdot.incidentassist.domain.ReferenceData
import com.tdot.incidentassist.domain.ScriptBuilder
import com.tdot.incidentassist.ui.StopType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class ActiveStopWidgetProvider : AppWidgetProvider() {

    companion object {
        const val ACTION_COPY_SCRIPT = "com.tdot.incidentassist.widget.ACTION_COPY_SCRIPT"
        const val ACTION_CLEAR_NOW = "com.tdot.incidentassist.widget.ACTION_CLEAR_NOW"

        private const val REQ_OPEN = 1001
        private const val REQ_COPY = 1002
        private const val REQ_CLEAR = 1003
        private const val REQ_NEW_ARRIVAL = 1004
        private const val REQ_DISPATCHED = 1005
        private const val REQ_ROOT = 1006

        fun refreshAll(context: Context) {
            val mgr = AppWidgetManager.getInstance(context)
            val ids = mgr.getAppWidgetIds(
                ComponentName(context, ActiveStopWidgetProvider::class.java)
            )
            if (ids.isEmpty()) return
            val scope = CoroutineScope(Dispatchers.IO)
            scope.launch {
                val draft = runCatching {
                    (context.applicationContext as TdotApp).database.incidentDraftDao().getActiveDraft()
                }.getOrNull()
                withContext(Dispatchers.Main) {
                    ids.forEach { id ->
                        mgr.updateAppWidget(id, buildRemoteViews(context, draft))
                    }
                }
            }
        }

        private fun buildRemoteViews(context: Context, draft: IncidentDraftEntity?): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_active_stop)

            if (draft == null) {
                views.setTextViewText(R.id.widget_status_badge, "TDOT RURAL HELP")
                views.setInt(R.id.widget_status_badge, "setBackgroundResource", R.drawable.widget_badge_draft)
                views.setTextColor(R.id.widget_status_badge, 0xFFF59E0B.toInt())
                views.setViewVisibility(R.id.widget_chronometer, View.GONE)
                views.setViewVisibility(R.id.widget_timer_static, View.GONE)

                views.setViewVisibility(R.id.widget_active_container, View.GONE)
                views.setViewVisibility(R.id.widget_active_buttons, View.GONE)
                views.setViewVisibility(R.id.widget_idle_container, View.VISIBLE)
                views.setViewVisibility(R.id.widget_idle_buttons, View.VISIBLE)

                views.setOnClickPendingIntent(
                    R.id.widget_root,
                    WidgetIntents.buildMainActivityPendingIntent(context, REQ_ROOT, openTab = "PATROL")
                )
                views.setOnClickPendingIntent(
                    R.id.widget_btn_new_arrival,
                    WidgetIntents.buildMainActivityPendingIntent(
                        context, REQ_NEW_ARRIVAL, openTab = "STAGE_1", startMode = "PULLED_UP"
                    )
                )
                views.setOnClickPendingIntent(
                    R.id.widget_btn_dispatched,
                    WidgetIntents.buildMainActivityPendingIntent(
                        context, REQ_DISPATCHED, openTab = "STAGE_1", startMode = "DISPATCHED"
                    )
                )
                return views
            }

            // Active stop draft present
            views.setViewVisibility(R.id.widget_idle_container, View.GONE)
            views.setViewVisibility(R.id.widget_idle_buttons, View.GONE)
            views.setViewVisibility(R.id.widget_active_container, View.VISIBLE)
            views.setViewVisibility(R.id.widget_active_buttons, View.VISIBLE)

            val isRunning = draft.isTimerRunning && draft.arrivalCalledAtMillis != null
            val isCleared = draft.clearTime.isNotBlank()

            when {
                isRunning -> {
                    views.setTextViewText(R.id.widget_status_badge, "ON SCENE")
                    views.setInt(R.id.widget_status_badge, "setBackgroundResource", R.drawable.widget_badge_active)
                    views.setTextColor(R.id.widget_status_badge, 0xFF22C55E.toInt())
                    val elapsedMillis = (System.currentTimeMillis() - draft.arrivalCalledAtMillis!!).coerceAtLeast(0L)
                    views.setViewVisibility(R.id.widget_chronometer, View.VISIBLE)
                    views.setViewVisibility(R.id.widget_timer_static, View.GONE)
                    views.setChronometer(
                        R.id.widget_chronometer,
                        SystemClock.elapsedRealtime() - elapsedMillis,
                        null,
                        true
                    )
                }
                isCleared -> {
                    views.setTextViewText(R.id.widget_status_badge, "CLEARED ${draft.clearTime}")
                    views.setInt(R.id.widget_status_badge, "setBackgroundResource", R.drawable.widget_badge_draft)
                    views.setTextColor(R.id.widget_status_badge, 0xFFF59E0B.toInt())
                    views.setViewVisibility(R.id.widget_chronometer, View.GONE)
                    views.setViewVisibility(R.id.widget_timer_static, View.VISIBLE)
                    views.setTextViewText(
                        R.id.widget_timer_static,
                        ScriptBuilder.formatDuration(draft.elapsedSeconds)
                    )
                }
                else -> {
                    views.setTextViewText(R.id.widget_status_badge, "ACTIVE DRAFT")
                    views.setInt(R.id.widget_status_badge, "setBackgroundResource", R.drawable.widget_badge_draft)
                    views.setTextColor(R.id.widget_status_badge, 0xFFF59E0B.toInt())
                    views.setViewVisibility(R.id.widget_chronometer, View.GONE)
                    views.setViewVisibility(R.id.widget_timer_static, View.GONE)
                }
            }

            val dirAbbr = when (draft.direction) {
                "Northbound" -> "NB"
                "Southbound" -> "SB"
                "Eastbound" -> "EB"
                "Westbound" -> "WB"
                else -> draft.direction
            }
            val locationLine = buildString {
                append(draft.route.ifBlank { "TDOT Stop" })
                if (dirAbbr.isNotBlank()) append(" $dirAbbr")
                if (draft.mileMarker.isNotBlank()) append(" • MM ${draft.mileMarker}")
            }
            views.setTextViewText(R.id.widget_location, locationLine)

            val color = if (draft.selectedColorOption == ReferenceData.CUSTOM_COLOR_OPTION) draft.customColor else draft.selectedColorOption
            val make = if (draft.selectedMakeOption == ReferenceData.OTHER_MAKE_OPTION) draft.customMake else draft.selectedMakeOption
            val model = if (draft.selectedModelOption == ReferenceData.CUSTOM_MODEL_OPTION) draft.customModel else draft.selectedModelOption
            val vehicle = listOf(color, make, model).filter { it.isNotBlank() }.joinToString(" ")
            val detailParts = listOf(
                vehicle,
                draft.plateNumber.takeIf { it.isNotBlank() }?.let { "Tag $it" } ?: "",
                draft.sceneType
            ).filter { it.isNotBlank() }
            views.setTextViewText(
                R.id.widget_details,
                detailParts.joinToString(" • ").ifBlank { "Tap OPEN to enter vehicle & scene details" }
            )

            // Pick the most relevant stage tab to open
            val targetTab = when {
                isCleared -> "STAGE_3"
                isRunning -> "STAGE_2"
                else -> "STAGE_1"
            }

            val openPi = WidgetIntents.buildMainActivityPendingIntent(context, REQ_OPEN, openTab = targetTab)
            views.setOnClickPendingIntent(R.id.widget_root, openPi)
            views.setOnClickPendingIntent(R.id.widget_btn_open, openPi)

            val copyIntent = Intent(context, ActiveStopWidgetProvider::class.java).apply {
                action = ACTION_COPY_SCRIPT
            }
            val copyPi = PendingIntent.getBroadcast(
                context, REQ_COPY, copyIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_btn_copy, copyPi)

            val clearIntent = Intent(context, ActiveStopWidgetProvider::class.java).apply {
                action = ACTION_CLEAR_NOW
            }
            val clearPi = PendingIntent.getBroadcast(
                context, REQ_CLEAR, clearIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_btn_clear, clearPi)

            return views
        }

        private fun buildCurrentScript(draft: IncidentDraftEntity): Pair<String, String> {
            val color = if (draft.selectedColorOption == ReferenceData.CUSTOM_COLOR_OPTION) draft.customColor else draft.selectedColorOption
            val make = if (draft.selectedMakeOption == ReferenceData.OTHER_MAKE_OPTION) draft.customMake else draft.selectedMakeOption
            val model = if (draft.selectedModelOption == ReferenceData.CUSTOM_MODEL_OPTION) draft.customModel else draft.selectedModelOption
            val plateStateName = draft.plateStateDisplay.substringBefore(" (").trim()
            val lanes = draft.lanesCsv.split(",").filter { it.isNotBlank() }.toSet()
            val services = draft.servicesCsv.split(",").filter { it.isNotBlank() }.toSet()
            val elapsed = if (draft.isTimerRunning && draft.arrivalCalledAtMillis != null) {
                ((System.currentTimeMillis() - draft.arrivalCalledAtMillis) / 1000L).coerceAtLeast(0L)
            } else {
                draft.elapsedSeconds
            }

            return when {
                draft.clearTime.isNotBlank() -> {
                    "Closing call" to ScriptBuilder.buildClosingScript(
                        route = draft.route,
                        direction = draft.direction,
                        mileMarker = draft.mileMarker,
                        sceneType = draft.sceneType,
                        clearTime = draft.clearTime,
                        outcome = draft.outcome,
                        workDone = draft.workDone,
                        elapsedSeconds = elapsed
                    )
                }
                draft.isTimerRunning && draft.sceneType.isNotBlank() -> {
                    "Scene update" to ScriptBuilder.buildSceneUpdateScript(
                        route = draft.route,
                        direction = draft.direction,
                        mileMarker = draft.mileMarker,
                        sceneType = draft.sceneType,
                        sceneDetails = draft.sceneDetails,
                        lanes = lanes,
                        services = services
                    )
                }
                else -> {
                    "Arrival call" to ScriptBuilder.buildArrivalScript(
                        route = draft.route,
                        direction = draft.direction,
                        mileMarker = draft.mileMarker,
                        color = color,
                        make = make,
                        model = model,
                        plateStateName = plateStateName,
                        plateNumber = draft.plateNumber,
                        occupancy = draft.occupancy,
                        isDispatched = draft.stopType == StopType.DISPATCHED.name,
                        sceneType = draft.sceneType,
                        sceneDetails = draft.sceneDetails,
                        lanes = lanes,
                        services = services
                    )
                }
            }
        }
    }

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        refreshAll(context)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            ACTION_COPY_SCRIPT -> {
                val pending = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        val draft = (context.applicationContext as TdotApp)
                            .database.incidentDraftDao().getActiveDraft()
                        withContext(Dispatchers.Main) {
                            if (draft == null) {
                                Toast.makeText(context, "No active stop to copy", Toast.LENGTH_SHORT).show()
                            } else {
                                val (label, script) = buildCurrentScript(draft)
                                val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cb.setPrimaryClip(ClipData.newPlainText(label, script))
                                Toast.makeText(context, "$label copied", Toast.LENGTH_SHORT).show()
                            }
                        }
                    } finally {
                        pending.finish()
                    }
                }
            }
            ACTION_CLEAR_NOW -> {
                val pending = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        val dao = (context.applicationContext as TdotApp).database.incidentDraftDao()
                        val draft = dao.getActiveDraft()
                        if (draft != null) {
                            val clearStr = SimpleDateFormat("h:mm a", Locale.US).format(Date())
                            val finalSecs = if (draft.isTimerRunning && draft.arrivalCalledAtMillis != null) {
                                ((System.currentTimeMillis() - draft.arrivalCalledAtMillis) / 1000L).coerceAtLeast(0L)
                            } else {
                                draft.elapsedSeconds
                            }
                            dao.upsert(
                                draft.copy(
                                    clearTime = clearStr,
                                    isTimerRunning = false,
                                    elapsedSeconds = finalSecs,
                                    updatedAtMillis = System.currentTimeMillis()
                                )
                            )
                            refreshAll(context)
                            withContext(Dispatchers.Main) {
                                Toast.makeText(context, "Scene cleared at $clearStr", Toast.LENGTH_SHORT).show()
                            }
                        }
                    } finally {
                        pending.finish()
                    }
                }
            }
        }
    }
}
