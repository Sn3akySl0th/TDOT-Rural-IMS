package com.tdot.incidentassist.auto

import androidx.car.app.CarContext
import androidx.car.app.Screen
import androidx.car.app.constraints.ConstraintManager
import androidx.car.app.model.Action
import androidx.car.app.model.ActionStrip
import androidx.car.app.model.ItemList
import androidx.car.app.model.ListTemplate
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
import kotlinx.coroutines.withContext

class TaggedVehiclesCarScreen(carContext: CarContext) : Screen(carContext) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var isLoading = true
    private var tagged: List<StopLogEntity> = emptyList()
    private var startedOnce = false

    init {
        lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onStart(owner: LifecycleOwner) {
                if (!startedOnce) {
                    startedOnce = true
                    loadTagged()
                }
            }

            override fun onDestroy(owner: LifecycleOwner) {
                scope.cancel()
            }
        })
    }

    private fun loadTagged() {
        isLoading = true
        invalidate()
        scope.launch {
            tagged = withContext(Dispatchers.IO) {
                try {
                    AppDatabase.getInstance(carContext)
                        .stopLogDao()
                        .observeAll()
                        .first()
                        .filter { isTaggedAbandoned(it) }
                        .sortedBy { it.createdAtMillis }
                } catch (_: Exception) {
                    emptyList()
                }
            }
            isLoading = false
            invalidate()
        }
    }

    private fun maxItems(): Int = try {
        carContext.getCarService(ConstraintManager::class.java)
            .getContentLimit(ConstraintManager.CONTENT_LIMIT_TYPE_LIST)
            .coerceIn(1, 6)
    } catch (_: Exception) {
        6
    }

    override fun onGetTemplate(): Template {
        if (isLoading) {
            return ListTemplate.Builder()
                .setTitle("Tagged Vehicles")
                .setHeaderAction(Action.BACK)
                .setLoading(true)
                .build()
        }

        val refreshStrip = ActionStrip.Builder()
            .addAction(
                Action.Builder()
                    .setTitle("Refresh")
                    .setOnClickListener { loadTagged() }
                    .build()
            )
            .build()

        val listBuilder = ItemList.Builder()
        if (tagged.isEmpty()) {
            listBuilder.setNoItemsMessage("No tagged abandoned vehicles on file.")
        } else {
            tagged.take(maxItems()).forEach { entry ->
                val hrs = hoursSince(entry.createdAtMillis)
                val overdue = hrs >= 48
                val status = if (overdue) "OVERDUE TOW (${hrs}h)" else "Tagged ${hrs}h (${48 - hrs}h left)"
                val title = "$status • ${entry.route.ifBlank { "Route" }} MM ${entry.mileMarker.ifBlank { "?" }}"
                    .take(60)
                val vehicle = listOf(entry.vehicleColor, entry.vehicleMake, entry.vehicleModel, entry.plateNumber)
                    .filter { it.isNotBlank() }
                    .joinToString(" • ")
                    .ifBlank { "Abandoned vehicle" }
                    .take(80)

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
                                    primaryLine = "$status • ${entry.route} ${entry.direction} MM ${entry.mileMarker}".take(80),
                                    secondaryLine = vehicle,
                                    latitude = entry.latitude,
                                    longitude = entry.longitude
                                )
                            )
                        }
                        .build()
                )
            }
        }

        val overdueCount = tagged.count { hoursSince(it.createdAtMillis) >= 48 }
        val headerTitle = if (overdueCount > 0) "Tagged ($overdueCount Overdue!)" else "Tagged (${tagged.size})"
        return ListTemplate.Builder()
            .setTitle(headerTitle)
            .setHeaderAction(Action.BACK)
            .setActionStrip(refreshStrip)
            .setSingleList(listBuilder.build())
            .build()
    }
}
