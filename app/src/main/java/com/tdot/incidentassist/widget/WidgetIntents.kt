package com.tdot.incidentassist.widget

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.tdot.incidentassist.MainActivity

object WidgetIntents {
    const val EXTRA_OPEN_TAB = "com.tdot.incidentassist.extra.OPEN_TAB"
    const val EXTRA_START_MODE = "com.tdot.incidentassist.extra.START_MODE" // "PULLED_UP" or "DISPATCHED"
    const val EXTRA_OPEN_ERG = "com.tdot.incidentassist.extra.OPEN_ERG"
    const val EXTRA_OPEN_SCHEDULE = "com.tdot.incidentassist.extra.OPEN_SCHEDULE"
    const val EXTRA_SKIP_SPLASH = "com.tdot.incidentassist.extra.SKIP_SPLASH"

    fun buildMainActivityPendingIntent(
        context: Context,
        requestCode: Int,
        openTab: String? = null,
        startMode: String? = null,
        openErg: Boolean = false,
        openSchedule: Boolean = false
    ): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_SKIP_SPLASH, true)
            if (openTab != null) putExtra(EXTRA_OPEN_TAB, openTab)
            if (startMode != null) putExtra(EXTRA_START_MODE, startMode)
            if (openErg) putExtra(EXTRA_OPEN_ERG, true)
            if (openSchedule) putExtra(EXTRA_OPEN_SCHEDULE, true)
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun refreshAllWidgets(context: Context) {
        ActiveStopWidgetProvider.refreshAll(context)
        QuickLaunchWidgetProvider.refreshAll(context)
        SmartWayWidgetProvider.refreshAllFromCache(context)
        MileMarkerWidgetProvider.refreshAllFromCache(context)
        ShiftSummaryWidgetProvider.refreshAll(context)
        TurnaroundWidgetProvider.refreshAllFromCache(context)
        WeeklyScheduleWidgetProvider.refreshAllFromCache(context)
    }
}
