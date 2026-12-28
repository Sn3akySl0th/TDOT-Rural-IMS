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
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    private var isLoading = true
    private var errorMessage: String? = null
    private var events: List<SmartWayEvent> = emptyList()
    private var filterToMyArea = runCatching { regionStore.load().region != null }.getOrDefault(false)
    private var startedOnce = false

    init {
        lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onStart(owner: LifecycleOwner) {
                if (!startedOnce) {
                    startedOnce = true
                    loadEvents()
                }
            }

            override fun onDestroy(owner: LifecycleOwner) {
                scope.cancel()
            }
        })
    }

    private fun loadEvents() {
        isLoading = true
        errorMessage = null
        invalidate()
        scope.launch {
            val result = try {
                apiClient.fetchSmartWayEvents(maxRecords = 50)
            } catch (e: Exception) {
                Result.failure(e)
            }
            isLoading = false
            result.fold(
                onSuccess = { events = it },
                onFailure = { errorMessage = it.message?.take(100) ?: "Unable to reach TDOT SmartWay" }
            )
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
        val assignment = runCatching { regionStore.load() }.getOrNull()
        val activeZone = if (filterToMyArea) assignment?.region else null
        val visibleEvents = if (activeZone != null) {
            events.filter { activeZone.contains(it.latitude, it.longitude) }
        } else {
            events
        }

        val stripBuilder = ActionStrip.Builder()
        if (assignment?.region != null) {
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
        val actionStrip = stripBuilder.build()

        val areaLabel = (if (activeZone != null) assignment?.shortBadge else "All TN")
            ?.take(28)
            .orEmpty()
            .ifBlank { "SmartWay" }

        if (isLoading) {
            return ListTemplate.Builder()
                .setTitle("SmartWay Incidents")
                .setHeaderAction(Action.BACK)
                .setLoading(true)
                .build()
        }

        val listBuilder = ItemList.Builder()
        val err = errorMessage
        when {
            err != null -> {
                listBuilder.setNoItemsMessage(err.ifBlank { "Unable to reach TDOT SmartWay." })
            }
            visibleEvents.isEmpty() -> {
                val msg = if (activeZone != null) {
                    "No active SmartWay incidents in $areaLabel."
                } else {
                    "No active SmartWay incidents reported right now."
                }
                listBuilder.setNoItemsMessage(msg)
            }
            else -> {
                visibleEvents.take(maxItems()).forEach { ev ->
                    val title = buildString {
                        append(ev.eventType.ifBlank { "Incident" })
                        if (ev.eventSubtype.isNotBlank()) append(" — ${ev.eventSubtype}")
                    }.take(60).ifBlank { "Incident" }

                    val subtitle = listOfNotNull(
                        if (ev.hasClosure) "CLOSURE" else null,
                        ev.countyName.takeIf { it.isNotBlank() }?.let { "$it Co." },
                        ev.direction.takeIf { it.isNotBlank() },
                        ev.vehicleImpact.takeIf { it.isNotBlank() }
                    ).joinToString(" • ")
                        .ifBlank { ev.description.ifBlank { "Active event" } }
                        .take(80)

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
                                        secondaryLine = ev.description.takeIf { it.isNotBlank() }?.take(120),
                                        latitude = ev.latitude,
                                        longitude = ev.longitude
                                    )
                                )
                            }
                            .build()
                    )
                }
            }
        }

        val headerTitle = if (err != null) "SmartWay Incidents" else "$areaLabel (${visibleEvents.size})"
        return ListTemplate.Builder()
            .setTitle(headerTitle)
            .setHeaderAction(Action.BACK)
            .setActionStrip(actionStrip)
            .setSingleList(listBuilder.build())
            .build()
    }
}
