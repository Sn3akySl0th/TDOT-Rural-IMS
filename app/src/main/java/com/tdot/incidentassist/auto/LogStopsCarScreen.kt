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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class LogStopsCarScreen(carContext: CarContext) : Screen(carContext) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var isLoading = true
    private var stops: List<StopLogEntity> = emptyList()

    init {
        lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onDestroy(owner: LifecycleOwner) {
                scope.cancel()
            }
        })
        loadStops()
    }

    private fun loadStops() {
        isLoading = true
        invalidate()
        scope.launch {
            stops = try {
                AppDatabase.getInstance(carContext).stopLogDao().observeAll().first()
            } catch (_: Exception) {
                emptyList()
            }
            isLoading = false
            invalidate()
        }
    }

    private fun maxItems(): Int {
        return try {
            carContext.getCarService(ConstraintManager::class.java)
                .getContentLimit(ConstraintManager.CONTENT_LIMIT_TYPE_LIST)
                .coerceAtLeast(1)
        } catch (_: Exception) {
            6
        }
    }

    override fun onGetTemplate(): Template {
        val refreshStrip = ActionStrip.Builder()
            .addAction(
                Action.Builder()
                    .setTitle("Refresh")
                    .setOnClickListener { loadStops() }
                    .build()
            )
            .build()

        if (isLoading) {
            return ListTemplate.Builder()
                .setTitle("Saved Stops")
                .setHeaderAction(Action.BACK)
                .setLoading(true)
                .build()
        }

        if (stops.isEmpty()) {
            return MessageTemplate.Builder("No saved incident stops yet.")
                .setTitle("Saved Stops")
                .setHeaderAction(Action.BACK)
                .setActionStrip(refreshStrip)
                .build()
        }

        val listBuilder = ItemList.Builder()
        stops.take(maxItems()).forEach { entry ->
            val title = buildString {
                append(entry.route.ifBlank { "Route" })
                if (entry.direction.isNotBlank()) append(" ${entry.direction}")
                if (entry.mileMarker.isNotBlank()) append(" • MM ${entry.mileMarker}")
            }
            val details = listOf(entry.sceneType, entry.vehicleColor, entry.vehicleMake, entry.plateNumber)
                .filter { it.isNotBlank() }
                .joinToString(" • ")
                .ifBlank { "Incident stop" }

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
                                secondaryLine = entry.sceneDetails.takeIf { it.isNotBlank() },
                                latitude = entry.latitude,
                                longitude = entry.longitude
                            )
                        )
                    }
                    .build()
            )
        }

        return ListTemplate.Builder()
            .setTitle("Saved Stops (${stops.size})")
            .setHeaderAction(Action.BACK)
            .setActionStrip(refreshStrip)
            .setSingleList(listBuilder.build())
            .build()
    }
}
