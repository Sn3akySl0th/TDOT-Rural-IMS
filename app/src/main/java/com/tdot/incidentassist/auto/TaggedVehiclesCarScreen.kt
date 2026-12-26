package com.tdot.incidentassist.auto

import androidx.car.app.CarContext
import androidx.car.app.Screen
import androidx.car.app.constraints.ConstraintManager
import androidx.car.app.model.Action
import androidx.car.app.model.ActionStrip
import androidx.car.app.model.ItemList
import androidx.car.app.model.ListTemplate
import androidx.car.app.model.MessageTemplate
import androidx.car.app.model.Row
import androidx.car.app.model.Template
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import com.tdot.incidentassist.data.AppDatabase
import com.tdot.incidentassist.data.StopLogEntity
import com.tdot.incidentassist.ui.hoursSince
import com.tdot.incidentassist.ui.isTaggedAbandoned
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class TaggedVehiclesCarScreen(carContext: CarContext) : Screen(carContext) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var isLoading = true
    private var tagged: List<StopLogEntity> = emptyList()

    init {
        lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onDestroy(owner: LifecycleOwner) {
                scope.cancel()
            }
        })
        loadTagged()
    }

    private fun loadTagged() {
        isLoading = true
        invalidate()
        scope.launch {
            tagged = try {
                AppDatabase.getInstance(carContext)
                    .stopLogDao()
                    .observeAll()
                    .first()
                    .filter { isTaggedAbandoned(it) }
                    .sortedBy { it.createdAtMillis } // oldest / most overdue first
            } catch (_: Exception) {
                emptyList()
            }
            isLoading = false
            invalidate()
        }
    }

    private fun maxItems(): Int = try {
        carContext.getCarService(ConstraintManager::class.java)
            .getContentLimit(ConstraintManager.CONTENT_LIMIT_TYPE_LIST)
            .coerceAtLeast(1)
    } catch (_: Exception) {
        6
    }

    override fun onGetTemplate(): Template {
        val refreshStrip = ActionStrip.Builder()
            .addAction(
                Action.Builder()
                    .setTitle("Refresh")
                    .setOnClickListener { loadTagged() }
                    .build()
            )
            .build()

        if (isLoading) {
            return ListTemplate.Builder()
                .setTitle("Tagged Vehicles")
                .setHeaderAction(Action.BACK)
                .setLoading(true)
                .build()
        }

        if (tagged.isEmpty()) {
            return MessageTemplate.Builder("No tagged abandoned vehicles on file.")
                .setTitle("Tagged Vehicles")
                .setHeaderAction(Action.BACK)
                .setActionStrip(refreshStrip)
                .build()
        }

        val overdueCount = tagged.count { hoursSince(it.createdAtMillis) >= 48 }
        val listBuilder = ItemList.Builder()
        tagged.take(maxItems()).forEach { entry ->
            val hrs = hoursSince(entry.createdAtMillis)
            val overdue = hrs >= 48
            val status = if (overdue) "OVERDUE TOW (${hrs}h)" else "Tagged ${hrs}h ago (${48 - hrs}h left)"
            val title = "$status • ${entry.route} MM ${entry.mileMarker.ifBlank { "?" }}"
            val vehicle = listOf(entry.vehicleColor, entry.vehicleMake, entry.vehicleModel, entry.plateNumber)
                .filter { it.isNotBlank() }
                .joinToString(" • ")
                .ifBlank { "Abandoned vehicle" }

            listBuilder.addItem(
                Row.Builder()
                    .setTitle(title)
                    .addText(vehicle)
                    .setBrowsable(true)
                    .setOnClickListener {
                        screenManager.push(
                            IncidentDetailCarScreen(
                                carContext = carContext,
                                title = if (overdue) "OVERDUE TOW" else "Tagged Vehicle",
                                primaryLine = "$status • ${entry.route} ${entry.direction} MM ${entry.mileMarker}",
                                secondaryLine = vehicle,
                                latitude = entry.latitude,
                                longitude = entry.longitude
                            )
                        )
                    }
                    .build()
            )
        }

        val headerTitle = if (overdueCount > 0) "Tagged ($overdueCount Overdue!)" else "Tagged (${tagged.size})"
        return ListTemplate.Builder()
            .setTitle(headerTitle)
            .setHeaderAction(Action.BACK)
            .setActionStrip(refreshStrip)
            .setSingleList(listBuilder.build())
            .build()
    }
}
