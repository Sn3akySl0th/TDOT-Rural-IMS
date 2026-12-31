package com.tdot.incidentassist.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.widget.RemoteViews
import com.tdot.incidentassist.R

class QuickLaunchWidgetProvider : AppWidgetProvider() {

    companion object {
        private const val REQ_ARRIVAL = 2001
        private const val REQ_SNAP = 2002
        private const val REQ_MAP = 2003
        private const val REQ_ERG = 2004

        fun refreshAll(context: Context) {
            val mgr = AppWidgetManager.getInstance(context)
            val ids = mgr.getAppWidgetIds(
                ComponentName(context, QuickLaunchWidgetProvider::class.java)
            )
            ids.forEach { id ->
                mgr.updateAppWidget(id, buildRemoteViews(context))
            }
        }

        private fun buildRemoteViews(context: Context): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_quick_launch)

            views.setOnClickPendingIntent(
                R.id.ql_btn_arrival,
                WidgetIntents.buildMainActivityPendingIntent(
                    context, REQ_ARRIVAL, openTab = "STAGE_1", startMode = "PULLED_UP"
                )
            )
            views.setOnClickPendingIntent(
                R.id.ql_btn_snap,
                WidgetIntents.buildMainActivityPendingIntent(
                    context, REQ_SNAP, openTab = "STAGE_1"
                )
            )
            views.setOnClickPendingIntent(
                R.id.ql_btn_map,
                WidgetIntents.buildMainActivityPendingIntent(
                    context, REQ_MAP, openTab = "MAP"
                )
            )
            views.setOnClickPendingIntent(
                R.id.ql_btn_erg,
                WidgetIntents.buildMainActivityPendingIntent(
                    context, REQ_ERG, openTab = "PATROL", openErg = true
                )
            )
            return views
        }
    }

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        appWidgetIds.forEach { id ->
            appWidgetManager.updateAppWidget(id, buildRemoteViews(context))
        }
    }
}
