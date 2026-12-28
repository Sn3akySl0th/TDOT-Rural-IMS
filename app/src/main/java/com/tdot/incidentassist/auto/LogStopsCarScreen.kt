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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class LogStopsCarScreen(carContext: CarContext) : Screen(carContext) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var isLoading = true
    private var stops: List<StopLogEntity> = emptyList()
    private var startedOnce = false

    init {
        lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onStart(owner: LifecycleOwner) {
                if (!startedOnce) {
                    startedOnce = true
                    loadStops()
                }
            }

            override fun onDestroy(owner: LifecycleOwner) {
                scope.cancel()
            }
        })
    }

    private fun loadStops() {
        isLoading = true
        invalidate()
        scope.launch {
            stops = withContext(Dispatchers.IO) {
                try {
                    AppDatabase.getInstance(carContext).stopLogDao().observeAll().first()
                } catch (_: Exception) {
                    emptyList()
                }
            }
            isLoading = false
            invalidate()
        }
    }

    private fun maxItems(): Int {
        return try {
            carContext.getCarService(ConstraintManager::class.java)
                .getContentLimit(ConstraintManager.CONTENT_LIMIT_TYPE_LIST)
                .coerceIn(1, 6)
        } catch (_: Exception) {
            6
        }
    }

    override fun onGetTemplate(): Template {
        if (isLoading) {
            return ListTemplate.Builder()
                .setTitle("Saved Stops")
                .setHeaderAction(Action.BACK)
                .setLoading(true)
                .build()
        }

        val refreshStrip = ActionStrip.Builder()
            .addAction(
                Action.Builder()
                    .setTitle("Refresh")
                    .setOnClickListener { loadStops() }
                    .build()
            )
            .build()

        val listBuilder = ItemList.Builder()
        if (stops.isEmpty()) {
            listBuilder.setNoItemsMessage("No saved incident stops yet.")
        } else {
            stops.take(maxItems()).forEach { entry ->
                val title = buildString {
                    append(entry.route.ifBlank { "Route" })
                    if (entry.direction.isNotBlank()) append(" ${entry.direction}")
                    if (entry.mileMarker.isNotBlank()) append(" • MM ${entry.mileMarker}")
                }.take(60).ifBlank { "Saved Stop" }

                val details = listOf(entry.sceneType, entry.vehicleColor, entry.vehicleMake, entry.plateNumber)
                    .filter { it.isNotBlank() }
                    .joinToString(" • ")
                    .ifBlank { "Incident stop" }
                    .take(80)

                listBuilder.addItem(
                    Row.Builder()
                        .setTitle(title)
                        .addText(details)
                        .setBrowsable(true)
                        .setOnClickListener {
                            screenManager.push(
                                IncidentDetailCarScreen(
                                    carContext = carContext,
                                    title = title,
                                    primaryLine = details,
                                    secondaryLine = entry.sceneDetails.takeIf { it.isNotBlank() }?.take(120),
                                    latitude = entry.latitude,
                                    longitude = entry.longitude
                                )
                            )
                        }
                        .build()
                )
            }
        }

        return ListTemplate.Builder()
            .setTitle("Saved Stops (${stops.size})")
            .setHeaderAction(Action.BACK)
            .setActionStrip(refreshStrip)
            .setSingleList(listBuilder.build())
            .build()
    }
}
