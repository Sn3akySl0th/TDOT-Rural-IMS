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
import com.tdot.incidentassist.data.RegionAssignmentStore
import com.tdot.incidentassist.data.SmartWayEvent
import com.tdot.incidentassist.data.TdotApiClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class SmartWayEventsCarScreen(carContext: CarContext) : Screen(carContext) {
    private val apiClient = TdotApiClient()
    private val regionStore = RegionAssignmentStore(carContext)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var isLoading = true
    private var errorMessage: String? = null
    private var events: List<SmartWayEvent> = emptyList()
    private var filterToMyArea = regionStore.load().region != null

    init {
        lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onDestroy(owner: LifecycleOwner) {
                scope.cancel()
            }
        })
        loadEvents()
    }

    private fun loadEvents() {
        isLoading = true
        errorMessage = null
        invalidate()
        scope.launch {
            val result = apiClient.fetchSmartWayEvents(maxRecords = 50)
            isLoading = false
            result.fold(
                onSuccess = { events = it },
                onFailure = { errorMessage = it.message ?: "Unable to reach TDOT SmartWay" }
            )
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
        val assignment = regionStore.load()
        val activeZone = if (filterToMyArea) assignment.region else null
        val visibleEvents = if (activeZone != null) {
            events.filter { activeZone.contains(it.latitude, it.longitude) }
        } else {
            events
        }

        val stripBuilder = ActionStrip.Builder()
        if (assignment.region != null) {
            stripBuilder.addAction(
                Action.Builder()
                    .setTitle(if (filterToMyArea) "All TN" else "My Area")
                    .setOnClickListener {
                        filterToMyArea = !filterToMyArea
                        invalidate()
                    }
                    .build()
            )
        }
        stripBuilder.addAction(
            Action.Builder()
                .setTitle("Refresh")
                .setOnClickListener { loadEvents() }
                .build()
        )
        val refreshStrip = stripBuilder.build()

        if (isLoading) {
            return ListTemplate.Builder()
                .setTitle("SmartWay Incidents")
                .setHeaderAction(Action.BACK)
                .setLoading(true)
                .build()
        }

        val err = errorMessage
        if (err != null) {
            return MessageTemplate.Builder(err)
                .setTitle("SmartWay Incidents")
                .setHeaderAction(Action.BACK)
                .addAction(
                    Action.Builder()
                        .setTitle("Retry")
                        .setOnClickListener { loadEvents() }
                        .build()
                )
                .build()
        }

        if (visibleEvents.isEmpty()) {
            val msg = if (activeZone != null) {
                "No active SmartWay incidents in ${assignment.shortBadge}."
            } else {
                "No active SmartWay incidents reported right now."
            }
            return MessageTemplate.Builder(msg)
                .setTitle("SmartWay (${if (activeZone != null) assignment.shortBadge else "All TN"})")
                .setHeaderAction(Action.BACK)
                .setActionStrip(refreshStrip)
                .build()
        }

        val listBuilder = ItemList.Builder()
        visibleEvents.take(maxItems()).forEach { ev ->
            val title = buildString {
                append(ev.eventType)
                if (ev.eventSubtype.isNotBlank()) append(" — ${ev.eventSubtype}")
            }
            val subtitle = listOfNotNull(
                if (ev.hasClosure) "CLOSURE" else null,
                ev.countyName.takeIf { it.isNotBlank() }?.let { "$it Co." },
                ev.direction.takeIf { it.isNotBlank() },
                ev.vehicleImpact.takeIf { it.isNotBlank() }
            ).joinToString(" • ").ifBlank { ev.description.ifBlank { "Active event" } }

            listBuilder.addItem(
                Row.Builder()
                    .setTitle(title)
                    .addText(subtitle)
                    .setBrowsable(true)
                    .setOnClickListener {
                        screenManager.push(
                            IncidentDetailCarScreen(
                                carContext = carContext,
                                title = title,
                                primaryLine = subtitle,
                                secondaryLine = ev.description.takeIf { it.isNotBlank() },
                                latitude = ev.latitude,
                                longitude = ev.longitude
                            )
                        )
                    }
                    .build()
            )
        }

        val areaLabel = if (activeZone != null) assignment.shortBadge else "All TN"
        return ListTemplate.Builder()
            .setTitle("$areaLabel (${visibleEvents.size})")
            .setHeaderAction(Action.BACK)
            .setActionStrip(refreshStrip)
            .setSingleList(listBuilder.build())
            .build()
    }
}
