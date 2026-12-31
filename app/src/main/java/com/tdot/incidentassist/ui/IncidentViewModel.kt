package com.tdot.incidentassist.ui

import android.app.Application
import android.graphics.Bitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.tdot.incidentassist.TdotApp
import com.tdot.incidentassist.data.CustomOptionsStore
import com.tdot.incidentassist.data.GpsSuggestion
import com.tdot.incidentassist.data.IncidentDraftEntity
import com.tdot.incidentassist.data.LocationHelper
import com.tdot.incidentassist.data.MileMarkerLookupResult
import com.tdot.incidentassist.data.RegionAssignment
import com.tdot.incidentassist.data.RegionAssignmentStore
import com.tdot.incidentassist.data.RoutePlan
import com.tdot.incidentassist.data.RoutingClient
import com.tdot.incidentassist.data.SmartWayEvent
import com.tdot.incidentassist.data.StopLogEntity
import com.tdot.incidentassist.data.TaggedVehicleEntity
import com.tdot.incidentassist.data.TdotApiClient
import com.tdot.incidentassist.data.WazeAlert
import com.tdot.incidentassist.domain.ReferenceData
import com.tdot.incidentassist.domain.ScriptBuilder
import com.tdot.incidentassist.domain.VehicleSnapAnalyzer
import com.tdot.incidentassist.domain.VehicleSnapSuggestion
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class StopType(val label: String) {
    PULLED_UP("Pulled up on it"),
    DISPATCHED("Dispatched to it")
}

data class IncidentUiState(
    val stopType: StopType = StopType.PULLED_UP,
    val editingLogId: Long? = null,

    // Stage 1 exact field order
    val route: String = "Interstate 75",
    val direction: String = "Northbound",
    val mileMarker: String = "",
    val selectedColorOption: String = "",
    val customColor: String = "",
    val selectedMakeOption: String = "",
    val customMake: String = "",
    val selectedModelOption: String = "",
    val customModel: String = "",
    val savedCustomColors: List<String> = emptyList(),
    val savedCustomMakes: List<String> = emptyList(),
    val savedCustomModelsByMake: Map<String, List<String>> = emptyMap(),
    val plateStateDisplay: String = "Tennessee (TN)",
    val plateNumber: String = "",
    val occupancy: String = "Occupied",

    // Stage 2 scene update
    val sceneType: String = "",
    val sceneDetails: String = "",
    val selectedLanes: Set<String> = emptySet(),
    val selectedServices: Set<String> = emptySet(),

    // Stage 3 closing call
    val outcome: String = "",
    val workDone: String = "",
    val commentCardGiven: Boolean = false,
    val dispatchTime: String = "",
    val arrivalTime: String = "",
    val sceneUpdateTime: String = "",
    val clearTime: String = "",

    // On-scene timer
    val arrivalCalledAtMillis: Long? = null,
    val isTimerRunning: Boolean = false,
    val elapsedSeconds: Long = 0L,

    // Current stop coordinates (from GPS assist or milepost lookup)
    val currentLat: Double? = null,
    val currentLon: Double? = null,

    // GPS suggestion banner (never auto-submitted!)
    val isFetchingGps: Boolean = false,
    val gpsSuggestion: GpsSuggestion? = null,
    val gpsError: String? = null,
    val gpsAccuracyFeet: Float? = null,
    val gpsUpdatedAtMillis: Long? = null,

    // Unfinished incident draft recovery
    val pendingDraft: IncidentDraftEntity? = null,
    val draftLastSavedMillis: Long? = null,

    // Snap the vehicle (on-device ML Kit, photo NEVER saved)
    val isAnalyzingSnap: Boolean = false,
    val snapSuggestion: VehicleSnapSuggestion? = null,
    val snapBodyTypeNote: String? = null,

    // Mile marker navigation lookup
    val navRoute: String = "Interstate 75",
    val navMileMarker: String = "",
    val isLookingUpNav: Boolean = false,
    val navLookupResult: MileMarkerLookupResult? = null,

    // Live TDOT SmartWay events & Waze alerts for map overlay
    val smartWayEvents: List<SmartWayEvent> = emptyList(),
    val wazeAlerts: List<WazeAlert> = emptyList(),
    val isLoadingSmartWay: Boolean = false,
    val smartWayStatus: String? = null,
    val smartWayLastSuccessMillis: Long? = null,
    val wazeLastSuccessMillis: Long? = null,
    val smartWayLastError: String? = null,
    val wazeLastError: String? = null,
    val showSmartWayLayer: Boolean = true,
    val showWazeLayer: Boolean = true,

    // Assigned region/route filter
    val regionAssignment: RegionAssignment = RegionAssignment(),
    val filterToMyArea: Boolean = false,

    // In-app routing (Option 1: OSRM; swappable for Mapbox SDK later)
    val activeRoute: RoutePlan? = null,
    val isRouting: Boolean = false,

    // Feedback toast/status
    val statusMessage: String? = null
) {
    val gpsConfidenceLabel: String?
        get() = when (val acc = gpsAccuracyFeet) {
            null -> null
            in 0f..50f -> "HIGH"
            in 50f..150f -> "MEDIUM"
            else -> "LOW"
        }
    val effectiveColor: String
        get() = if (selectedColorOption == ReferenceData.CUSTOM_COLOR_OPTION) customColor.trim() else selectedColorOption

    val effectiveMake: String
        get() = if (selectedMakeOption == ReferenceData.OTHER_MAKE_OPTION) customMake.trim() else selectedMakeOption

    val effectiveModel: String
        get() = if (selectedModelOption == ReferenceData.CUSTOM_MODEL_OPTION) customModel.trim() else selectedModelOption

    val filteredSmartWayEvents: List<SmartWayEvent>
        get() {
            val region = regionAssignment.region
            return if (filterToMyArea && region != null) {
                smartWayEvents.filter { region.contains(it.latitude, it.longitude) }
            } else {
                smartWayEvents
            }
        }

    val filteredWazeAlerts: List<WazeAlert>
        get() {
            val region = regionAssignment.region
            return if (filterToMyArea && region != null) {
                wazeAlerts.filter { region.contains(it.latitude, it.longitude) }
            } else {
                wazeAlerts
            }
        }

    val plateStateName: String
        get() = plateStateDisplay.substringBefore(" (").trim()

    val availableColors: List<String>
        get() {
            val base = ReferenceData.colors.filter { it != ReferenceData.CUSTOM_COLOR_OPTION }
            val extras = savedCustomColors.filter { c -> base.none { it.equals(c, ignoreCase = true) } }
            return base + extras + ReferenceData.CUSTOM_COLOR_OPTION
        }

    val availableMakes: List<String>
        get() {
            val base = ReferenceData.makes.filter { it != ReferenceData.OTHER_MAKE_OPTION }
            val extras = savedCustomMakes.filter { m -> base.none { it.equals(m, ignoreCase = true) } }
            return base + extras + ReferenceData.OTHER_MAKE_OPTION
        }

    val availableModels: List<String>
        get() {
            val make = effectiveMake
            val base = if (selectedMakeOption == ReferenceData.OTHER_MAKE_OPTION || selectedMakeOption.isBlank()) {
                emptyList()
            } else {
                ReferenceData.modelsForMake(selectedMakeOption).filter { it != ReferenceData.CUSTOM_MODEL_OPTION }
            }
            val extras = savedCustomModelsByMake[make.trim().lowercase()].orEmpty()
                .filter { model -> base.none { it.equals(model, ignoreCase = true) } }
            return base + extras + ReferenceData.CUSTOM_MODEL_OPTION
        }

    val arrivalScript: String
        get() = ScriptBuilder.buildArrivalScript(
            route = route,
            direction = direction,
            mileMarker = mileMarker,
            color = effectiveColor,
            make = effectiveMake,
            model = effectiveModel,
            plateStateName = plateStateName,
            plateNumber = plateNumber,
            occupancy = occupancy,
            isDispatched = stopType == StopType.DISPATCHED,
            sceneType = sceneType,
            sceneDetails = sceneDetails,
            lanes = selectedLanes,
            services = selectedServices
        )

    val sceneScript: String
        get() = ScriptBuilder.buildSceneUpdateScript(
            route = route,
            direction = direction,
            mileMarker = mileMarker,
            sceneType = sceneType,
            sceneDetails = sceneDetails,
            lanes = selectedLanes,
            services = selectedServices
        )

    val closingScript: String
        get() = ScriptBuilder.buildClosingScript(
            route = route,
            direction = direction,
            mileMarker = mileMarker,
            sceneType = sceneType,
            clearTime = clearTime,
            outcome = outcome,
            workDone = workDone,
            elapsedSeconds = elapsedSeconds
        )
}

@OptIn(FlowPreview::class)
class IncidentViewModel(application: Application) : AndroidViewModel(application) {
    private val dao = (application as TdotApp).database.stopLogDao()
    private val draftDao = (application as TdotApp).database.incidentDraftDao()
    private val taggedDao = (application as TdotApp).database.taggedVehicleDao()
    private val customOptionsStore = CustomOptionsStore(application)
    private val regionStore = RegionAssignmentStore(application)
    private val api = TdotApiClient()
    private val routingClient = RoutingClient()

    private val initialRegion = regionStore.load()
    private val _uiState = MutableStateFlow(
        IncidentUiState(
            savedCustomColors = customOptionsStore.loadColors(),
            savedCustomMakes = customOptionsStore.loadMakes(),
            savedCustomModelsByMake = customOptionsStore.loadModelsByMake(),
            regionAssignment = initialRegion,
            filterToMyArea = initialRegion.regionNumber > 0
        )
    )
    val uiState: StateFlow<IncidentUiState> = _uiState.asStateFlow()

    val stopLogs: StateFlow<List<StopLogEntity>> = dao.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val taggedVehicles: StateFlow<List<TaggedVehicleEntity>> = taggedDao.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private var timerJob: Job? = null
    private var isDraftRecoveryResolved = false

    init {
        refreshSmartWayEvents()
        viewModelScope.launch {
            syncLegacyTaggedStops()
            val savedDraft = runCatching { draftDao.getActiveDraft() }.getOrNull()
            if (savedDraft != null && hasMeaningfulDraftContent(savedDraft)) {
                _uiState.update { it.copy(pendingDraft = savedDraft) }
            } else {
                isDraftRecoveryResolved = true
            }
            observeAndAutoSaveDraft()
        }
    }

    private suspend fun syncLegacyTaggedStops() {
        runCatching {
            val allLogs = dao.observeAll().first()
            allLogs.filter { isTaggedAbandoned(it) }.forEach { log ->
                if (taggedDao.getByStopLogId(log.id) == null) {
                    taggedDao.insert(
                        TaggedVehicleEntity(
                            stopLogId = log.id,
                            taggedAtMillis = log.createdAtMillis,
                            status = TaggedVehicleEntity.STATUS_TAGGED,
                            route = log.route,
                            direction = log.direction,
                            mileMarker = log.mileMarker,
                            vehicleColor = log.vehicleColor,
                            vehicleMake = log.vehicleMake,
                            vehicleModel = log.vehicleModel,
                            plateState = log.plateState,
                            plateNumber = log.plateNumber,
                            latitude = log.latitude,
                            longitude = log.longitude
                        )
                    )
                }
            }
        }
    }

    fun markTaggedStillPresent(vehicle: TaggedVehicleEntity) {
        viewModelScope.launch {
            taggedDao.update(
                vehicle.copy(
                    lastCheckedAtMillis = System.currentTimeMillis(),
                    recheckCount = vehicle.recheckCount + 1
                )
            )
            _uiState.update { it.copy(statusMessage = "Recheck logged for ${vehicle.plateNumber.ifBlank { "vehicle #${vehicle.id}" }}") }
        }
    }

    fun markTaggedTowRequested(vehicle: TaggedVehicleEntity) {
        viewModelScope.launch {
            taggedDao.update(
                vehicle.copy(
                    status = TaggedVehicleEntity.STATUS_TOW_REQUESTED,
                    lastCheckedAtMillis = System.currentTimeMillis()
                )
            )
            _uiState.update { it.copy(statusMessage = "Marked Tow Requested") }
        }
    }

    fun markTaggedRemoved(vehicle: TaggedVehicleEntity) {
        viewModelScope.launch {
            taggedDao.update(
                vehicle.copy(
                    status = TaggedVehicleEntity.STATUS_REMOVED,
                    closedAtMillis = System.currentTimeMillis()
                )
            )
            _uiState.update { it.copy(statusMessage = "Vehicle marked Removed / Gone") }
        }
    }

    fun markTaggedClosed(vehicle: TaggedVehicleEntity) {
        viewModelScope.launch {
            taggedDao.update(
                vehicle.copy(
                    status = TaggedVehicleEntity.STATUS_CLOSED,
                    closedAtMillis = System.currentTimeMillis()
                )
            )
            _uiState.update { it.copy(statusMessage = "Tagged vehicle closed") }
        }
    }

    fun reopenTaggedVehicle(vehicle: TaggedVehicleEntity) {
        viewModelScope.launch {
            taggedDao.update(
                vehicle.copy(
                    status = TaggedVehicleEntity.STATUS_TAGGED,
                    closedAtMillis = null
                )
            )
            _uiState.update { it.copy(statusMessage = "Reopened tagged vehicle") }
        }
    }

    fun deleteTaggedVehicle(vehicle: TaggedVehicleEntity) {
        viewModelScope.launch {
            taggedDao.delete(vehicle)
            _uiState.update { it.copy(statusMessage = "Deleted tagged vehicle #${vehicle.id}") }
        }
    }

    private fun observeAndAutoSaveDraft() {
        viewModelScope.launch {
            _uiState
                .map { it.toDraftSnapshot() }
                .distinctUntilChanged()
                .debounce(400L)
                .collect { draft ->
                    if (!isDraftRecoveryResolved) return@collect
                    if (draft == null) return@collect
                    if (hasMeaningfulDraftContent(draft)) {
                        val now = System.currentTimeMillis()
                        runCatching { draftDao.upsert(draft.copy(updatedAtMillis = now)) }
                        com.tdot.incidentassist.widget.WidgetIntents.refreshAllWidgets(getApplication())
                        _uiState.update { it.copy(draftLastSavedMillis = now) }
                    }
                }
        }
    }

    private fun hasMeaningfulDraftContent(d: IncidentDraftEntity): Boolean {
        return d.mileMarker.isNotBlank() ||
            d.selectedColorOption.isNotBlank() ||
            d.customColor.isNotBlank() ||
            d.selectedMakeOption.isNotBlank() ||
            d.customMake.isNotBlank() ||
            d.plateNumber.isNotBlank() ||
            d.sceneType.isNotBlank() ||
            d.sceneDetails.isNotBlank() ||
            d.lanesCsv.isNotBlank() ||
            d.servicesCsv.isNotBlank() ||
            d.outcome.isNotBlank() ||
            d.workDone.isNotBlank() ||
            d.arrivalCalledAtMillis != null
    }

    private fun IncidentUiState.toDraftSnapshot(): IncidentDraftEntity? {
        if (editingLogId != null) return null
        return IncidentDraftEntity(
            id = IncidentDraftEntity.SINGLE_DRAFT_ID,
            updatedAtMillis = 0L,
            editingLogId = null,
            stopType = stopType.name,
            route = route,
            direction = direction,
            mileMarker = mileMarker,
            selectedColorOption = selectedColorOption,
            customColor = customColor,
            selectedMakeOption = selectedMakeOption,
            customMake = customMake,
            selectedModelOption = selectedModelOption,
            customModel = customModel,
            plateStateDisplay = plateStateDisplay,
            plateNumber = plateNumber,
            occupancy = occupancy,
            sceneType = sceneType,
            sceneDetails = sceneDetails,
            lanesCsv = selectedLanes.joinToString(","),
            servicesCsv = selectedServices.joinToString(","),
            outcome = outcome,
            workDone = workDone,
            commentCardGiven = commentCardGiven,
            dispatchTime = dispatchTime,
            arrivalTime = arrivalTime,
            sceneUpdateTime = sceneUpdateTime,
            clearTime = clearTime,
            arrivalCalledAtMillis = arrivalCalledAtMillis,
            isTimerRunning = isTimerRunning,
            elapsedSeconds = elapsedSeconds,
            currentLat = currentLat,
            currentLon = currentLon
        )
    }

    fun resumePendingDraft() {
        val draft = _uiState.value.pendingDraft ?: return
        val restoredElapsed = if (draft.isTimerRunning && draft.arrivalCalledAtMillis != null) {
            ((System.currentTimeMillis() - draft.arrivalCalledAtMillis) / 1000L).coerceAtLeast(draft.elapsedSeconds)
        } else {
            draft.elapsedSeconds
        }
        isDraftRecoveryResolved = true
        _uiState.update { state ->
            state.copy(
                pendingDraft = null,
                draftLastSavedMillis = draft.updatedAtMillis,
                editingLogId = draft.editingLogId,
                stopType = if (draft.stopType == StopType.DISPATCHED.name) StopType.DISPATCHED else StopType.PULLED_UP,
                route = draft.route,
                navRoute = draft.route,
                direction = draft.direction,
                mileMarker = draft.mileMarker,
                navMileMarker = draft.mileMarker,
                selectedColorOption = draft.selectedColorOption,
                customColor = draft.customColor,
                selectedMakeOption = draft.selectedMakeOption,
                customMake = draft.customMake,
                selectedModelOption = draft.selectedModelOption,
                customModel = draft.customModel,
                plateStateDisplay = draft.plateStateDisplay,
                plateNumber = draft.plateNumber,
                occupancy = draft.occupancy,
                sceneType = draft.sceneType,
                sceneDetails = draft.sceneDetails,
                selectedLanes = draft.lanesCsv.split(",").filter { it.isNotBlank() }.toSet(),
                selectedServices = draft.servicesCsv.split(",").filter { it.isNotBlank() }.toSet(),
                outcome = draft.outcome,
                workDone = draft.workDone,
                commentCardGiven = draft.commentCardGiven,
                dispatchTime = draft.dispatchTime,
                arrivalTime = draft.arrivalTime,
                sceneUpdateTime = draft.sceneUpdateTime,
                clearTime = draft.clearTime,
                arrivalCalledAtMillis = draft.arrivalCalledAtMillis,
                isTimerRunning = draft.isTimerRunning,
                elapsedSeconds = restoredElapsed,
                currentLat = draft.currentLat,
                currentLon = draft.currentLon,
                statusMessage = "Resumed unfinished incident draft"
            )
        }
        if (draft.isTimerRunning && draft.arrivalCalledAtMillis != null) {
            startTicker(draft.arrivalCalledAtMillis)
        }
    }

    fun discardPendingDraft() {
        isDraftRecoveryResolved = true
        viewModelScope.launch {
            runCatching { draftDao.clear() }
            com.tdot.incidentassist.widget.WidgetIntents.refreshAllWidgets(getApplication())
        }
        _uiState.update {
            it.copy(
                pendingDraft = null,
                draftLastSavedMillis = null,
                statusMessage = "Discarded unfinished draft"
            )
        }
    }

    fun applyQuickAssist(
        sceneLabel: String,
        defaultServices: Set<String> = emptySet(),
        defaultOutcome: String? = null,
        defaultWorkDone: String? = null
    ) {
        val now = System.currentTimeMillis()
        val formatted = formatNow()
        val shouldStartTimer = !_uiState.value.isTimerRunning && _uiState.value.arrivalCalledAtMillis == null
        _uiState.update { state ->
            state.copy(
                sceneType = sceneLabel,
                selectedServices = if (defaultServices.isNotEmpty()) defaultServices else state.selectedServices,
                outcome = defaultOutcome ?: state.outcome,
                workDone = defaultWorkDone ?: state.workDone,
                arrivalCalledAtMillis = state.arrivalCalledAtMillis ?: now,
                arrivalTime = state.arrivalTime.ifBlank { formatted },
                isTimerRunning = if (shouldStartTimer) true else state.isTimerRunning,
                statusMessage = "Quick Assist: $sceneLabel selected"
            )
        }
        if (shouldStartTimer) startTicker(now)
    }

    fun saveCustomColorOption() {
        val raw = _uiState.value.customColor.trim()
        if (raw.isEmpty()) return
        val updated = customOptionsStore.addColor(raw)
        val canonical = updated.firstOrNull { it.equals(raw, ignoreCase = true) } ?: raw
        _uiState.update {
            it.copy(
                savedCustomColors = updated,
                selectedColorOption = canonical,
                customColor = "",
                statusMessage = "Saved color \"$canonical\" for future use"
            )
        }
    }

    fun saveCustomMakeOption() {
        val raw = _uiState.value.customMake.trim()
        if (raw.isEmpty()) return
        val updated = customOptionsStore.addMake(raw)
        val canonical = updated.firstOrNull { it.equals(raw, ignoreCase = true) } ?: raw
        _uiState.update {
            it.copy(
                savedCustomMakes = updated,
                selectedMakeOption = canonical,
                customMake = "",
                statusMessage = "Saved make \"$canonical\" for future use"
            )
        }
    }

    fun saveCustomModelOption() {
        val state = _uiState.value
        val make = state.effectiveMake.trim()
        val raw = state.customModel.trim()
        if (make.isEmpty() || raw.isEmpty()) {
            _uiState.update { it.copy(statusMessage = "Select or enter a make first to save a custom model.") }
            return
        }
        val updated = customOptionsStore.addModel(make, raw)
        val canonical = updated[make.lowercase()]?.firstOrNull { it.equals(raw, ignoreCase = true) } ?: raw
        _uiState.update {
            it.copy(
                savedCustomModelsByMake = updated,
                selectedModelOption = canonical,
                customModel = "",
                statusMessage = "Saved model \"$canonical\" under $make"
            )
        }
    }

    private fun persistPendingCustomOptions(state: IncidentUiState) {
        if (state.selectedColorOption == ReferenceData.CUSTOM_COLOR_OPTION && state.customColor.isNotBlank()) {
            val colors = customOptionsStore.addColor(state.customColor)
            _uiState.update { it.copy(savedCustomColors = colors) }
        }
        if (state.selectedMakeOption == ReferenceData.OTHER_MAKE_OPTION && state.customMake.isNotBlank()) {
            val makes = customOptionsStore.addMake(state.customMake)
            _uiState.update { it.copy(savedCustomMakes = makes) }
        }
        if (state.selectedModelOption == ReferenceData.CUSTOM_MODEL_OPTION &&
            state.customModel.isNotBlank() &&
            state.effectiveMake.isNotBlank()
        ) {
            val models = customOptionsStore.addModel(state.effectiveMake, state.customModel)
            _uiState.update { it.copy(savedCustomModelsByMake = models) }
        }
    }

    private fun formatNow(): String = SimpleDateFormat("h:mm a", Locale.US).format(Date())

    fun setStopType(type: StopType) = _uiState.update { state ->
        val dispatch = if (type == StopType.DISPATCHED && state.dispatchTime.isBlank()) {
            formatNow()
        } else {
            state.dispatchTime
        }
        state.copy(stopType = type, dispatchTime = dispatch)
    }
    fun setRoute(value: String) = _uiState.update { it.copy(route = value, navRoute = value) }
    fun setDirection(value: String) = _uiState.update { it.copy(direction = value) }
    fun setMileMarker(value: String) {
        val cleaned = value.filter { it.isDigit() || it == '.' }
        _uiState.update { it.copy(mileMarker = cleaned) }
    }

    fun setColorOption(option: String) = _uiState.update { it.copy(selectedColorOption = option) }
    fun setCustomColor(value: String) = _uiState.update { it.copy(customColor = value) }

    // Changing the make MUST clear the model
    fun setMakeOption(option: String) = _uiState.update {
        val resetModel = if (option == ReferenceData.OTHER_MAKE_OPTION) ReferenceData.CUSTOM_MODEL_OPTION else ""
        it.copy(
            selectedMakeOption = option,
            customMake = if (option == ReferenceData.OTHER_MAKE_OPTION) it.customMake else "",
            selectedModelOption = resetModel,
            customModel = ""
        )
    }

    fun setCustomMake(value: String) = _uiState.update { it.copy(customMake = value) }
    fun setModelOption(option: String) = _uiState.update { it.copy(selectedModelOption = option) }
    fun setCustomModel(value: String) = _uiState.update { it.copy(customModel = value) }
    fun setPlateState(display: String) = _uiState.update { it.copy(plateStateDisplay = display) }
    fun setPlateNumber(value: String) = _uiState.update { it.copy(plateNumber = value.uppercase()) }
    fun setOccupancy(value: String) = _uiState.update { it.copy(occupancy = value) }

    // Stage 2 scene template pre-checks default services
    fun selectSceneTemplate(label: String) = _uiState.update { state ->
        val template = ReferenceData.sceneTemplates.firstOrNull { it.label == label }
        val newServices = template?.defaultServices ?: state.selectedServices
        state.copy(sceneType = label, selectedServices = newServices)
    }

    fun setSceneDetails(value: String) = _uiState.update { it.copy(sceneDetails = value) }

    fun toggleLane(lane: String) = _uiState.update { state ->
        val next = state.selectedLanes.toMutableSet()
        if (lane == "All lanes") {
            if ("All lanes" in next) next.remove("All lanes") else {
                next.clear()
                next.add("All lanes")
            }
        } else {
            next.remove("All lanes")
            if (lane in next) next.remove(lane) else next.add(lane)
        }
        state.copy(selectedLanes = next)
    }

    fun toggleService(service: String) = _uiState.update { state ->
        val next = state.selectedServices.toMutableSet()
        if (service in next) next.remove(service) else next.add(service)
        state.copy(selectedServices = next)
    }

    // Stage 3
    fun setOutcome(value: String) = _uiState.update { it.copy(outcome = value) }
    fun setWorkDone(value: String) = _uiState.update { it.copy(workDone = value) }
    fun setCommentCardGiven(given: Boolean) = _uiState.update { it.copy(commentCardGiven = given) }

    fun recordDispatchTime() = _uiState.update { it.copy(dispatchTime = formatNow()) }
    fun recordArrivalTime() = _uiState.update { it.copy(arrivalTime = formatNow()) }
    fun recordSceneUpdateTime() = _uiState.update { it.copy(sceneUpdateTime = formatNow()) }

    fun onStage1ScriptCopied() {
        val state = _uiState.value
        val nowMillis = System.currentTimeMillis()
        val shouldStartTimer = !state.isTimerRunning && state.arrivalCalledAtMillis == null
        _uiState.update {
            it.copy(
                arrivalTime = it.arrivalTime.ifBlank { formatNow() },
                arrivalCalledAtMillis = it.arrivalCalledAtMillis ?: nowMillis,
                isTimerRunning = if (shouldStartTimer) true else it.isTimerRunning
            )
        }
        if (shouldStartTimer) startTicker(nowMillis)
    }

    fun onStage2ScriptCopied() {
        _uiState.update { it.copy(sceneUpdateTime = it.sceneUpdateTime.ifBlank { formatNow() }) }
    }

    fun onStage3ScriptCopied() {
        timerJob?.cancel()
        _uiState.update {
            it.copy(
                clearTime = it.clearTime.ifBlank { formatNow() },
                isTimerRunning = false
            )
        }
    }

    fun setClearTimeToNow() {
        val formatted = formatNow()
        timerJob?.cancel()
        _uiState.update { it.copy(clearTime = formatted, isTimerRunning = false) }
    }

    fun startArrivalTimer() {
        val now = System.currentTimeMillis()
        val formatted = formatNow()
        _uiState.update {
            it.copy(
                arrivalCalledAtMillis = now,
                arrivalTime = it.arrivalTime.ifBlank { formatted },
                isTimerRunning = true,
                elapsedSeconds = 0L,
                statusMessage = "On-scene timer started ($formatted)"
            )
        }
        startTicker(now)
    }

    private fun startTicker(startMillis: Long) {
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            while (true) {
                val secs = ((System.currentTimeMillis() - startMillis) / 1000L).coerceAtLeast(0L)
                _uiState.update { it.copy(elapsedSeconds = secs) }
                delay(1000L)
            }
        }
    }

    // GPS / Mile Marker Assist — SUGGESTION ONLY, never auto-submitted
    fun fetchGpsSuggestion() {
        viewModelScope.launch {
            _uiState.update { it.copy(isFetchingGps = true, gpsError = null, gpsSuggestion = null) }
            val locResult = LocationHelper.getCurrentLocation(getApplication())
            val loc = locResult.getOrElse { err ->
                _uiState.update { it.copy(isFetchingGps = false, gpsError = err.message) }
                return@launch
            }
            val accFeet = if (loc.hasAccuracy()) loc.accuracy * 3.28084f else null
            val fixTime = System.currentTimeMillis()
            val bearing = LocationHelper.effectiveBearing(loc)
            val suggestionResult = api.suggestFromGps(loc.latitude, loc.longitude, bearing)
            suggestionResult.fold(
                onSuccess = { suggestion ->
                    _uiState.update {
                        it.copy(
                            isFetchingGps = false,
                            gpsSuggestion = suggestion,
                            currentLat = loc.latitude,
                            currentLon = loc.longitude,
                            gpsAccuracyFeet = accFeet,
                            gpsUpdatedAtMillis = fixTime
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isFetchingGps = false,
                            currentLat = loc.latitude,
                            currentLon = loc.longitude,
                            gpsAccuracyFeet = accFeet,
                            gpsUpdatedAtMillis = fixTime,
                            gpsError = err.message ?: "TDOT Milepost lookup failed"
                        )
                    }
                }
            )
        }
    }

    fun applyGpsSuggestion(suggestion: GpsSuggestion) {
        _uiState.update { state ->
            state.copy(
                route = suggestion.routeName,
                navRoute = suggestion.routeName,
                direction = suggestion.direction.ifBlank { state.direction },
                mileMarker = suggestion.mileMarker,
                navMileMarker = suggestion.mileMarker,
                currentLat = suggestion.latitude,
                currentLon = suggestion.longitude,
                gpsSuggestion = null,
                statusMessage = "Applied suggestion — verify against the green mile marker sign"
            )
        }
    }

    fun dismissGpsSuggestion() = _uiState.update { it.copy(gpsSuggestion = null, gpsError = null) }

    fun startStopFromPatrol(suggestion: GpsSuggestion?, lat: Double?, lon: Double?) {
        val now = System.currentTimeMillis()
        val formatted = formatNow()
        _uiState.update { state ->
            state.copy(
                editingLogId = null,
                stopType = StopType.PULLED_UP,
                route = suggestion?.routeName ?: state.route,
                navRoute = suggestion?.routeName ?: state.navRoute,
                direction = suggestion?.direction?.ifBlank { state.direction } ?: state.direction,
                mileMarker = suggestion?.mileMarker ?: state.mileMarker,
                navMileMarker = suggestion?.mileMarker ?: state.navMileMarker,
                currentLat = lat ?: suggestion?.latitude ?: state.currentLat,
                currentLon = lon ?: suggestion?.longitude ?: state.currentLon,
                arrivalCalledAtMillis = now,
                arrivalTime = formatted,
                isTimerRunning = true,
                elapsedSeconds = 0L,
                statusMessage = "Started stop from Patrol ($formatted)"
            )
        }
        startTicker(now)
    }

    // Snap the Vehicle — on-device ML Kit, photo NEVER saved
    fun analyzeVehiclePhoto(bitmap: Bitmap) {
        viewModelScope.launch {
            _uiState.update { it.copy(isAnalyzingSnap = true, snapSuggestion = null) }
            val suggestion = VehicleSnapAnalyzer.analyzeBitmap(bitmap)
            // Apply non-plate suggestions into editable dropdowns (leave unreadable fields untouched!)
            _uiState.update { state ->
                val colorOpt = suggestion.suggestedColor?.takeIf { it in ReferenceData.colors }
                    ?: state.selectedColorOption
                val makeOpt = suggestion.suggestedMake?.takeIf { it in ReferenceData.makes }
                    ?: state.selectedMakeOption
                val modelList = if (makeOpt.isNotBlank()) ReferenceData.modelsForMake(makeOpt) else emptyList()
                val modelOpt = suggestion.suggestedModel?.takeIf { it in modelList }
                    ?: if (makeOpt != state.selectedMakeOption) "" else state.selectedModelOption

                state.copy(
                    isAnalyzingSnap = false,
                    snapSuggestion = suggestion,
                    selectedColorOption = colorOpt,
                    selectedMakeOption = makeOpt,
                    selectedModelOption = modelOpt,
                    snapBodyTypeNote = suggestion.suggestedBodyType
                )
            }
        }
    }

    fun confirmDetectedPlate() {
        val plate = _uiState.value.snapSuggestion?.detectedPlate ?: return
        _uiState.update {
            it.copy(
                plateNumber = plate,
                snapSuggestion = it.snapSuggestion?.copy(detectedPlate = null),
                statusMessage = "Plate confirmed and added to Stage 1 script"
            )
        }
    }

    fun dismissDetectedPlate() {
        _uiState.update {
            it.copy(snapSuggestion = it.snapSuggestion?.copy(detectedPlate = null))
        }
    }

    // Mile Marker Navigation lookup
    fun setNavRoute(value: String) = _uiState.update { it.copy(navRoute = value) }
    fun setNavMileMarker(value: String) = _uiState.update {
        it.copy(navMileMarker = value.filter { ch -> ch.isDigit() || ch == '.' })
    }

    fun lookupNavCoordinates() {
        val route = _uiState.value.navRoute
        val mm = _uiState.value.navMileMarker.toDoubleOrNull()
        if (mm == null) {
            _uiState.update {
                it.copy(navLookupResult = MileMarkerLookupResult.Error("Enter a valid mile marker number (e.g. 33.5)."))
            }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLookingUpNav = true, navLookupResult = null) }
            val result = api.geocodeMileMarker(route, mm)
            _uiState.update {
                it.copy(
                    isLookingUpNav = false,
                    navLookupResult = result
                )
            }
        }
    }

    // Live TDOT SmartWay Events & Waze Alerts overlay
    fun toggleSmartWayLayer() = _uiState.update { it.copy(showSmartWayLayer = !it.showSmartWayLayer) }
    fun toggleWazeLayer() = _uiState.update { it.copy(showWazeLayer = !it.showWazeLayer) }
    fun toggleFilterToMyArea() = _uiState.update { it.copy(filterToMyArea = !it.filterToMyArea) }

    fun startInAppRoute(
        destLat: Double,
        destLon: Double,
        destinationLabel: String
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isRouting = true, statusMessage = "Calculating in-app route…") }
            val state = _uiState.value
            val gpsLoc = try {
                LocationHelper.getCurrentLocation(getApplication()).getOrNull()
            } catch (_: SecurityException) {
                null
            } catch (_: Exception) {
                null
            }
            val originLat = gpsLoc?.latitude ?: state.currentLat ?: state.regionAssignment.region?.centerLat
            val originLon = gpsLoc?.longitude ?: state.currentLon ?: state.regionAssignment.region?.centerLon
            if (originLat == null || originLon == null) {
                _uiState.update {
                    it.copy(
                        isRouting = false,
                        statusMessage = "Location unavailable — enable GPS to route in-app"
                    )
                }
                return@launch
            }
            routingClient.fetchRoute(
                originLat = originLat,
                originLon = originLon,
                destLat = destLat,
                destLon = destLon,
                destinationLabel = destinationLabel
            ).onSuccess { plan ->
                _uiState.update {
                    it.copy(
                        isRouting = false,
                        activeRoute = plan,
                        statusMessage = "Route ready: ${plan.formattedDuration} (${plan.formattedDistance})"
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isRouting = false,
                        statusMessage = "Route failed: ${err.message ?: "check internet"}"
                    )
                }
            }
        }
    }

    fun clearInAppRoute() = _uiState.update { it.copy(activeRoute = null, isRouting = false) }

    fun setRegionAssignment(regionNumber: Int, routeLabel: String) {
        val updated = RegionAssignment(regionNumber = regionNumber, routeLabel = routeLabel.trim())
        regionStore.save(updated)
        _uiState.update {
            it.copy(
                regionAssignment = updated,
                filterToMyArea = regionNumber > 0,
                statusMessage = if (regionNumber > 0) "Map & alerts focused on ${updated.shortBadge}" else "Showing all Tennessee"
            )
        }
    }

    fun refreshSmartWayEvents() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingSmartWay = true) }
            val (smartWayResult, wazeResult) = coroutineScope {
                val smartWayDeferred = async { api.fetchSmartWayEvents(maxRecords = 250) }
                val wazeDeferred = async { api.fetchWazeAlerts(maxRecords = 250) }
                smartWayDeferred.await() to wazeDeferred.await()
            }
            val now = System.currentTimeMillis()
            _uiState.update { state ->
                val events = smartWayResult.getOrElse { state.smartWayEvents }
                val waze = wazeResult.getOrElse { state.wazeAlerts }
                val swTime = if (smartWayResult.isSuccess) now else state.smartWayLastSuccessMillis
                val wzTime = if (wazeResult.isSuccess) now else state.wazeLastSuccessMillis
                val swErr = smartWayResult.exceptionOrNull()?.message
                val wzErr = wazeResult.exceptionOrNull()?.message
                val status = when {
                    smartWayResult.isFailure && wazeResult.isFailure -> "SmartWay & Waze offline"
                    smartWayResult.isFailure -> "SmartWay offline • ${waze.size} Waze"
                    wazeResult.isFailure -> "${events.size} SmartWay • Waze offline"
                    else -> "${events.size} SmartWay • ${waze.size} Waze"
                }
                state.copy(
                    isLoadingSmartWay = false,
                    smartWayEvents = events,
                    wazeAlerts = waze,
                    smartWayStatus = status,
                    smartWayLastSuccessMillis = swTime,
                    wazeLastSuccessMillis = wzTime,
                    smartWayLastError = swErr,
                    wazeLastError = wzErr
                )
            }
        }
    }

    // Room log persistence
    fun saveCurrentStop() {
        val state = _uiState.value
        persistPendingCustomOptions(state)
        viewModelScope.launch {
            // If we don't have coordinates yet and route/MM are filled, try quick TDOT Milepost lookup
            var lat = state.currentLat
            var lon = state.currentLon
            val mmDouble = state.mileMarker.toDoubleOrNull()
            if ((lat == null || lon == null) && mmDouble != null) {
                val res = api.geocodeMileMarker(state.route, mmDouble)
                if (res is MileMarkerLookupResult.Found) {
                    lat = res.latitude
                    lon = res.longitude
                }
            }

            val entity = StopLogEntity(
                id = state.editingLogId ?: 0L,
                stopType = state.stopType.name,
                route = state.route,
                direction = state.direction,
                mileMarker = state.mileMarker,
                vehicleColor = state.effectiveColor,
                vehicleMake = state.effectiveMake,
                vehicleModel = state.effectiveModel,
                plateState = state.plateStateDisplay,
                plateNumber = state.plateNumber,
                occupancy = state.occupancy,
                sceneType = state.sceneType,
                sceneDetails = state.sceneDetails,
                lanesCsv = state.selectedLanes.joinToString(","),
                servicesCsv = state.selectedServices.joinToString(","),
                outcome = state.outcome,
                workDone = if (state.commentCardGiven && !state.workDone.contains("comment card", ignoreCase = true)) {
                    if (state.workDone.isBlank()) "Comment card given" else "${state.workDone} (comment card given)"
                } else {
                    state.workDone
                },
                clearTime = state.clearTime,
                arrivalCalledAtMillis = state.arrivalCalledAtMillis,
                durationSeconds = state.elapsedSeconds,
                arrivalScript = state.arrivalScript,
                sceneScript = state.sceneScript,
                closingScript = state.closingScript,
                latitude = lat,
                longitude = lon,
                dispatchTime = state.dispatchTime,
                arrivalTime = state.arrivalTime,
                sceneUpdateTime = state.sceneUpdateTime
            )
            val savedId = if (state.editingLogId == null) dao.insert(entity) else {
                dao.update(entity); state.editingLogId
            }
            var statusNote = "Stop saved to log (#$savedId)"
            if (isTaggedAbandoned(entity)) {
                val existingForStop = taggedDao.getByStopLogId(savedId)
                if (existingForStop != null) {
                    taggedDao.update(
                        existingForStop.copy(
                            route = entity.route,
                            direction = entity.direction,
                            mileMarker = entity.mileMarker,
                            vehicleColor = entity.vehicleColor,
                            vehicleMake = entity.vehicleMake,
                            vehicleModel = entity.vehicleModel,
                            plateState = entity.plateState,
                            plateNumber = entity.plateNumber,
                            latitude = lat,
                            longitude = lon
                        )
                    )
                    statusNote = "Stop #$savedId updated & tagged record synced"
                } else {
                    val dup = if (entity.plateNumber.isNotBlank()) {
                        taggedDao.findActiveByPlateNumber(entity.plateNumber)
                    } else null
                    taggedDao.insert(
                        TaggedVehicleEntity(
                            stopLogId = savedId,
                            taggedAtMillis = entity.createdAtMillis,
                            status = TaggedVehicleEntity.STATUS_TAGGED,
                            route = entity.route,
                            direction = entity.direction,
                            mileMarker = entity.mileMarker,
                            vehicleColor = entity.vehicleColor,
                            vehicleMake = entity.vehicleMake,
                            vehicleModel = entity.vehicleModel,
                            plateState = entity.plateState,
                            plateNumber = entity.plateNumber,
                            latitude = lat,
                            longitude = lon
                        )
                    )
                    statusNote = if (dup != null) {
                        "Stop #$savedId saved & tagged (duplicate plate ${entity.plateNumber} already active!)"
                    } else {
                        "Stop #$savedId saved & added to Tagged Vehicles (48h clock started)"
                    }
                }
            }
            if (state.editingLogId == null) {
                runCatching { draftDao.clear() }
                com.tdot.incidentassist.widget.WidgetIntents.refreshAllWidgets(getApplication())
            }
            _uiState.update {
                it.copy(
                    editingLogId = savedId,
                    currentLat = lat,
                    currentLon = lon,
                    draftLastSavedMillis = null,
                    statusMessage = statusNote
                )
            }
        }
    }

    fun startNewStop() {
        timerJob?.cancel()
        viewModelScope.launch {
            runCatching { draftDao.clear() }
            com.tdot.incidentassist.widget.WidgetIntents.refreshAllWidgets(getApplication())
        }
        val prev = _uiState.value
        _uiState.value = IncidentUiState(
            route = prev.route,
            direction = prev.direction,
            navRoute = prev.route,
            savedCustomColors = prev.savedCustomColors,
            savedCustomMakes = prev.savedCustomMakes,
            savedCustomModelsByMake = prev.savedCustomModelsByMake,
            regionAssignment = prev.regionAssignment,
            filterToMyArea = prev.filterToMyArea,
            smartWayEvents = prev.smartWayEvents,
            wazeAlerts = prev.wazeAlerts,
            smartWayStatus = prev.smartWayStatus,
            smartWayLastSuccessMillis = prev.smartWayLastSuccessMillis,
            wazeLastSuccessMillis = prev.wazeLastSuccessMillis,
            smartWayLastError = prev.smartWayLastError,
            wazeLastError = prev.wazeLastError,
            showSmartWayLayer = prev.showSmartWayLayer,
            showWazeLayer = prev.showWazeLayer,
            statusMessage = "Ready for new stop"
        )
    }

    fun putLogEntryOnMap(entry: StopLogEntity) {
        val mm = entry.mileMarker.toDoubleOrNull()
        if (mm == null) {
            _uiState.update { it.copy(statusMessage = "Log #${entry.id} has no numeric mile marker to locate.") }
            return
        }
        viewModelScope.launch {
            when (val res = api.geocodeMileMarker(entry.route, mm)) {
                is MileMarkerLookupResult.Found -> {
                    dao.updateCoordinates(entry.id, res.latitude, res.longitude)
                    _uiState.update { it.copy(statusMessage = "Stop #${entry.id} placed on map (${entry.route} MM ${entry.mileMarker})") }
                }
                is MileMarkerLookupResult.UnsupportedRoute -> _uiState.update { it.copy(statusMessage = res.message) }
                is MileMarkerLookupResult.NotFound -> _uiState.update { it.copy(statusMessage = res.message) }
                is MileMarkerLookupResult.Error -> _uiState.update { it.copy(statusMessage = res.message) }
            }
        }
    }

    fun deleteLogEntry(entry: StopLogEntity) {
        viewModelScope.launch {
            dao.delete(entry)
            _uiState.update { it.copy(statusMessage = "Deleted stop #${entry.id}") }
        }
    }

    fun loadLogEntryIntoEditor(entry: StopLogEntity) {
        timerJob?.cancel()
        val colorInList = entry.vehicleColor in ReferenceData.colors
        val makeInList = entry.vehicleMake in ReferenceData.makes
        val modelList = if (makeInList) ReferenceData.modelsForMake(entry.vehicleMake) else emptyList()
        val modelInList = entry.vehicleModel in modelList

        _uiState.update {
            it.copy(
                editingLogId = entry.id,
                stopType = if (entry.stopType == StopType.DISPATCHED.name) StopType.DISPATCHED else StopType.PULLED_UP,
                route = entry.route,
                direction = entry.direction,
                mileMarker = entry.mileMarker,
                selectedColorOption = if (entry.vehicleColor.isBlank()) "" else if (colorInList) entry.vehicleColor else ReferenceData.CUSTOM_COLOR_OPTION,
                customColor = if (!colorInList) entry.vehicleColor else "",
                selectedMakeOption = if (entry.vehicleMake.isBlank()) "" else if (makeInList) entry.vehicleMake else ReferenceData.OTHER_MAKE_OPTION,
                customMake = if (!makeInList) entry.vehicleMake else "",
                selectedModelOption = if (entry.vehicleModel.isBlank()) "" else if (modelInList) entry.vehicleModel else ReferenceData.CUSTOM_MODEL_OPTION,
                customModel = if (!modelInList) entry.vehicleModel else "",
                plateStateDisplay = entry.plateState,
                plateNumber = entry.plateNumber,
                occupancy = entry.occupancy,
                sceneType = entry.sceneType,
                sceneDetails = entry.sceneDetails,
                selectedLanes = entry.lanesCsv.split(",").filter { s -> s.isNotBlank() }.toSet(),
                selectedServices = entry.servicesCsv.split(",").filter { s -> s.isNotBlank() }.toSet(),
                outcome = entry.outcome,
                workDone = entry.workDone,
                clearTime = entry.clearTime,
                dispatchTime = entry.dispatchTime,
                arrivalTime = entry.arrivalTime,
                sceneUpdateTime = entry.sceneUpdateTime,
                arrivalCalledAtMillis = entry.arrivalCalledAtMillis,
                isTimerRunning = false,
                elapsedSeconds = entry.durationSeconds,
                currentLat = entry.latitude,
                currentLon = entry.longitude,
                statusMessage = "Loaded stop #${entry.id}"
            )
        }
    }

    fun clearStatusMessage() = _uiState.update { it.copy(statusMessage = null) }
}
