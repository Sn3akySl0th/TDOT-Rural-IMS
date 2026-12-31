package com.tdot.incidentassist.ui

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import android.graphics.drawable.BitmapDrawable
import android.location.Location
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.view.MotionEvent
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Air
import androidx.compose.material.icons.filled.Brightness4
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.UTurnRight
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.tdot.incidentassist.data.FieldToolsStore
import com.tdot.incidentassist.data.GpsSuggestion
import com.tdot.incidentassist.data.MilepostMath
import com.tdot.incidentassist.data.StopLogEntity
import com.tdot.incidentassist.data.TdotApiClient
import com.tdot.incidentassist.data.TurnaroundPoint
import com.tdot.incidentassist.data.TurnaroundStore
import com.tdot.incidentassist.data.WeatherAlertSummary
import com.tdot.incidentassist.data.WindSummary
import com.tdot.incidentassist.domain.ScriptBuilder
import com.tdot.incidentassist.ui.components.HighwayShield
import com.tdot.incidentassist.ui.components.fieldColors
import com.tdot.incidentassist.ui.theme.TdotAmber
import com.tdot.incidentassist.ui.theme.TdotBlue
import com.tdot.incidentassist.ui.theme.TdotBorder
import com.tdot.incidentassist.ui.theme.TdotCard
import com.tdot.incidentassist.ui.theme.TdotGreen
import com.tdot.incidentassist.ui.theme.TdotNavy
import com.tdot.incidentassist.ui.theme.TdotRed
import com.tdot.incidentassist.ui.theme.TdotText
import com.tdot.incidentassist.ui.theme.TdotTextMuted
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polygon
import org.osmdroid.views.overlay.Polyline
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val METERS_TO_MILES = 0.000621371
private const val MPS_TO_MPH = 2.23694

private fun createPatrolPinDrawable(context: Context, label: String, bgColor: Int, textColor: Int): BitmapDrawable {
    val size = 76
    val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = AndroidColor.WHITE }
    val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = bgColor }
    canvas.drawCircle(size / 2f, size / 2f, size / 2f - 2f, borderPaint)
    canvas.drawCircle(size / 2f, size / 2f, size / 2f - 7f, fillPaint)
    val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = textColor
        textSize = if (label.length > 2) 22f else 30f
        textAlign = Paint.Align.CENTER
        isFakeBoldText = true
    }
    val y = size / 2f - (textPaint.descent() + textPaint.ascent()) / 2f
    canvas.drawText(label, size / 2f, y, textPaint)
    return BitmapDrawable(context.resources, bmp)
}

private fun bearingToCardinal(bearing: Float?): String {
    if (bearing == null || bearing.isNaN()) return "--"
    val b = ((bearing % 360f) + 360f) % 360f
    return when {
        b < 22.5f || b >= 337.5f -> "NB"
        b < 67.5f -> "NE"
        b < 112.5f -> "EB"
        b < 157.5f -> "SE"
        b < 202.5f -> "SB"
        b < 247.5f -> "SW"
        b < 292.5f -> "WB"
        else -> "NW"
    }
}

@SuppressLint("MissingPermission")
@Composable
fun PatrolDashboardScreen(
    state: IncidentUiState,
    logs: List<StopLogEntity>,
    vm: IncidentViewModel,
    onStartStop: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val apiClient = remember { TdotApiClient() }
    val fieldStore = remember(context) { FieldToolsStore(context) }
    val turnaroundStore = remember(context) { TurnaroundStore(context) }
    var turnarounds by remember { mutableStateOf(turnaroundStore.loadAll()) }
    var showMarkTurnaroundDialog by remember { mutableStateOf(false) }

    var hasLocationPerm by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        )
    }

    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        hasLocationPerm = grants.values.any { it }
    }

    var currentLoc by remember { mutableStateOf<Location?>(null) }
    var liveMm by remember { mutableStateOf<GpsSuggestion?>(null) }
    var weatherAlert by remember { mutableStateOf<WeatherAlertSummary?>(null) }
    var windSummary by remember { mutableStateOf<WindSummary?>(null) }
    var postedSpeedLimit by remember { mutableStateOf<Int?>(null) }
    var emergencyResponse by remember { mutableStateOf(false) }
    var lastSpeedLookupMillis by remember { mutableLongStateOf(0L) }
    var lastSpeedLookupLoc by remember { mutableStateOf<Location?>(null) }
    var lastMmLookupMillis by remember { mutableLongStateOf(0L) }
    var lastMmLookupLoc by remember { mutableStateOf<Location?>(null) }
    var weatherChecked by remember { mutableStateOf(false) }
    var showAlertsSheet by remember { mutableStateOf(false) }
    var showFieldTools by rememberSaveable { mutableStateOf(false) }
    var showErgDialog by rememberSaveable { mutableStateOf(false) }
    val allTaggedVehicles by vm.taggedVehicles.collectAsState()
    var dismissedTaggedIds by remember { mutableStateOf(setOf<Long>()) }

    if (showFieldTools) {
        FieldToolsDialog(onDismiss = { showFieldTools = false })
    }
    if (showErgDialog) {
        ErgDialog(onDismiss = { showErgDialog = false })
    }

    var followMe by remember { mutableStateOf(true) }
    var dimMode by remember { mutableStateOf(false) }
    var voiceAlertsEnabled by remember { mutableStateOf(false) }
    var announcedEventIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var shiftElapsedSec by remember { mutableLongStateOf(0L) }
    var shiftStartMillis by remember { mutableStateOf(fieldStore.getShiftStartMillis()) }
    var driverName by remember { mutableStateOf(fieldStore.getDriverName()) }
    var truckNumber by remember { mutableStateOf(fieldStore.getTruckNumber()) }
    var shiftRoute by remember {
        mutableStateOf(fieldStore.getShiftRoute().ifBlank { state.regionAssignment.shortBadge })
    }
    var startMileage by remember { mutableStateOf(fieldStore.getStartMileage()) }
    var gpsMilesDriven by remember { mutableStateOf(fieldStore.getGpsMilesDriven()) }
    var lastMileageLoc by remember { mutableStateOf<Location?>(null) }
    var showStartShiftDialog by remember { mutableStateOf(false) }
    var showSwitchTruckDialog by remember { mutableStateOf(false) }

    if (showStartShiftDialog) {
        ShiftAssignmentDialog(
            title = "Start Shift",
            initialDriver = driverName,
            initialTruck = truckNumber,
            initialRegion = state.regionAssignment.regionNumber,
            initialRoute = shiftRoute,
            initialMileage = startMileage?.let { String.format(Locale.US, "%.0f", it) }.orEmpty(),
            onConfirm = { driver, truck, regionNum, route, mileage ->
                driverName = driver.trim()
                truckNumber = truck.trim()
                shiftRoute = route.trim()
                startMileage = mileage
                gpsMilesDriven = 0.0
                lastMileageLoc = currentLoc
                vm.setRegionAssignment(regionNum, shiftRoute)
                shiftStartMillis = fieldStore.startShift(driverName, truckNumber, shiftRoute, mileage)
                currentLoc?.let { loc ->
                    fieldStore.saveShiftBaseLocation(loc.latitude, loc.longitude)
                }
                showStartShiftDialog = false
            },
            onDismiss = { showStartShiftDialog = false }
        )
    }

    if (showSwitchTruckDialog) {
        SwitchTruckDialog(
            currentTruck = truckNumber,
            onConfirm = { newTruck ->
                truckNumber = newTruck.trim()
                fieldStore.switchTruck(truckNumber)
                showSwitchTruckDialog = false
            },
            onDismiss = { showSwitchTruckDialog = false }
        )
    }

    // Keep screen awake while Patrol Dashboard is active
    DisposableEffect(context) {
        val window = (context as? Activity)?.window
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    // Optional TextToSpeech for hands-free new incident announcements
    var tts by remember { mutableStateOf<TextToSpeech?>(null) }
    DisposableEffect(context) {
        val engine = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                tts?.language = Locale.US
            }
        }
        tts = engine
        onDispose {
            engine.stop()
            engine.shutdown()
            tts = null
        }
    }

    // Live shift clock ticker
    LaunchedEffect(Unit) {
        while (true) {
            val start = fieldStore.getShiftStartMillis()
            shiftElapsedSec = if (start != null) ((System.currentTimeMillis() - start) / 1000L).coerceAtLeast(0L) else 0L
            delay(1000L)
        }
    }

    // Live GPS updates while on Patrol Dashboard
    DisposableEffect(hasLocationPerm) {
        if (!hasLocationPerm) return@DisposableEffect onDispose {}
        val client = LocationServices.getFusedLocationProviderClient(context)
        val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 4000L)
            .setMinUpdateIntervalMillis(2500L)
            .build()
        val callback = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                val loc = result.lastLocation ?: return
                currentLoc = loc
                com.tdot.incidentassist.data.LocationHelper.recordMovingBearing(loc)

                // Accumulate shift mileage while on shift (filter GPS jitter <8m and spikes >2km)
                if (fieldStore.getShiftStartMillis() != null) {
                    if (fieldStore.getShiftBaseLat() == null || fieldStore.getShiftBaseLon() == null) {
                        fieldStore.saveShiftBaseLocation(loc.latitude, loc.longitude)
                    }
                    val prevMileLoc = lastMileageLoc
                    if (prevMileLoc != null) {
                        val deltaMeters = prevMileLoc.distanceTo(loc)
                        if (deltaMeters in 8f..2000f) {
                            gpsMilesDriven = fieldStore.addGpsMiles(deltaMeters * METERS_TO_MILES)
                            lastMileageLoc = loc
                        }
                    } else {
                        lastMileageLoc = loc
                    }
                }

                // Throttle TDOT Milepost lookup (~15s or >120m moved)
                val now = System.currentTimeMillis()
                val prev = lastMmLookupLoc
                val movedMeters = if (prev != null) prev.distanceTo(loc) else Float.MAX_VALUE
                if (now - lastMmLookupMillis >= 15_000L || movedMeters >= 120f) {
                    lastMmLookupMillis = now
                    lastMmLookupLoc = loc
                    scope.launch {
                        com.tdot.incidentassist.data.LocationHelper.recordMovingBearing(loc)
                        apiClient.suggestFromGps(
                            latitude = loc.latitude,
                            longitude = loc.longitude,
                            bearingDeg = com.tdot.incidentassist.data.LocationHelper.effectiveBearing(loc)
                        ).onSuccess { liveMm = it }
                    }
                }

                // Throttle OSM Overpass speed limit lookup (~30s or >200m moved)
                val prevSpeedLoc = lastSpeedLookupLoc
                val movedForSpeed = if (prevSpeedLoc != null) prevSpeedLoc.distanceTo(loc) else Float.MAX_VALUE
                if (now - lastSpeedLookupMillis >= 30_000L || movedForSpeed >= 200f) {
                    lastSpeedLookupMillis = now
                    lastSpeedLookupLoc = loc
                    scope.launch {
                        apiClient.fetchPostedSpeedLimitMph(loc.latitude, loc.longitude)?.let {
                            postedSpeedLimit = it
                        }
                    }
                }

                // Fetch NWS active weather alert + Open-Meteo wind/gusts once per session on first fix
                if (!weatherChecked) {
                    weatherChecked = true
                    scope.launch {
                        weatherAlert = apiClient.fetchTopWeatherAlert(loc.latitude, loc.longitude)
                        windSummary = apiClient.fetchCurrentWind(loc.latitude, loc.longitude)
                    }
                }
            }
        }
        client.lastLocation.addOnSuccessListener { loc ->
            if (loc != null && currentLoc == null) currentLoc = loc
        }
        client.requestLocationUpdates(request, callback, Looper.getMainLooper())
        onDispose { client.removeLocationUpdates(callback) }
    }

    val visibleSmartWay = state.filteredSmartWayEvents
    val visibleWaze = state.filteredWazeAlerts
    val taggedStops = logs.filter { isTaggedAbandoned(it) }
    val overdueTaggedCount = taggedStops.count { hoursSince(it.createdAtMillis) >= 48 }

    // Speak new SmartWay incidents when voice alerts are enabled
    LaunchedEffect(visibleSmartWay, voiceAlertsEnabled) {
        if (!voiceAlertsEnabled) {
            announcedEventIds = visibleSmartWay.map { it.objectId }.toSet()
            return@LaunchedEffect
        }
        val fresh = visibleSmartWay.filter { it.objectId !in announcedEventIds }
        if (fresh.isNotEmpty() && announcedEventIds.isNotEmpty()) {
            val ev = fresh.first()
            val msg = "New alert: ${ev.eventType}${if (ev.countyName.isNotBlank()) " in ${ev.countyName} county" else ""}"
            tts?.speak(msg, TextToSpeech.QUEUE_ADD, null, "patrol_${ev.objectId}")
        }
        announcedEventIds = visibleSmartWay.map { it.objectId }.toSet()
    }

    val dayFmt = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US) }
    val todayCount = logs.count { dayFmt.format(Date(it.createdAtMillis)) == dayFmt.format(Date()) }

    val speedMph = currentLoc?.takeIf { it.hasSpeed() }?.let { (it.speed * MPS_TO_MPH).toInt() }
    val cardinal = bearingToCardinal(currentLoc?.takeIf { it.hasBearing() }?.bearing)

    // Nearest tagged vehicle within ~1 mile
    val nearbyTagged = currentLoc?.let { loc ->
        taggedStops.mapNotNull { entry ->
            val lat = entry.latitude ?: return@mapNotNull null
            val lon = entry.longitude ?: return@mapNotNull null
            val distMi = MilepostMath.haversineMeters(loc.latitude, loc.longitude, lat, lon) * METERS_TO_MILES
            if (distMi <= 1.0) entry to distMi else null
        }.minByOrNull { it.second }
    }

    // Distance to I-140 MM 5 and MM 11 corridor ends when R1 Rt 12 is active
    val corridorDistances = currentLoc?.takeIf { state.regionAssignment.corridor != null }?.let { loc ->
        val d5 = MilepostMath.haversineMeters(loc.latitude, loc.longitude, 35.858575, -84.065623) * METERS_TO_MILES
        val d11 = MilepostMath.haversineMeters(loc.latitude, loc.longitude, 35.837272, -83.973867) * METERS_TO_MILES
        d5 to d11
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWide = maxWidth >= 600.dp

        val mapPane: @Composable (Modifier) -> Unit = { mapModifier ->
            Surface(
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, TdotBorder),
                color = TdotNavy,
                modifier = mapModifier
                    .clip(RoundedCornerShape(12.dp))
                    .clipToBounds()
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    AndroidView(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(12.dp))
                        .clipToBounds(),
                    factory = { ctx ->
                        val mapView = MapView(ctx).apply {
                            setTileSource(TileSourceFactory.MAPNIK)
                            setMultiTouchControls(true)
                            clipChildren = true
                            clipToPadding = true
                            val zone = state.regionAssignment.region
                            if (zone != null) {
                                controller.setZoom(zone.defaultZoom)
                                controller.setCenter(GeoPoint(zone.centerLat, zone.centerLon))
                            } else {
                                controller.setZoom(11.5)
                                controller.setCenter(GeoPoint(35.8510, -84.0197))
                            }
                            setOnTouchListener { v, event ->
                                when (event.actionMasked) {
                                    MotionEvent.ACTION_DOWN,
                                    MotionEvent.ACTION_POINTER_DOWN,
                                    MotionEvent.ACTION_MOVE -> v.parent?.requestDisallowInterceptTouchEvent(true)
                                    MotionEvent.ACTION_UP,
                                    MotionEvent.ACTION_CANCEL -> v.parent?.requestDisallowInterceptTouchEvent(false)
                                }
                                false
                            }
                        }
                        FrameLayout(ctx).apply {
                            clipChildren = true
                            clipToPadding = true
                            clipToOutline = true
                            addView(
                                mapView,
                                FrameLayout.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT
                                )
                            )
                        }
                    },
                    update = { container ->
                        val map = container.getChildAt(0) as MapView
                        map.overlays.clear()

                        // Spotlight mask outside active zone
                        val activeZone = if (state.filterToMyArea) state.regionAssignment.region else null
                        if (activeZone != null) {
                            val outer = listOf(
                                GeoPoint(40.0, -95.0),
                                GeoPoint(40.0, -78.0),
                                GeoPoint(32.0, -78.0),
                                GeoPoint(32.0, -95.0)
                            )
                            val hole = listOf(
                                GeoPoint(activeZone.maxLat, activeZone.minLon),
                                GeoPoint(activeZone.maxLat, activeZone.maxLon),
                                GeoPoint(activeZone.minLat, activeZone.maxLon),
                                GeoPoint(activeZone.minLat, activeZone.minLon)
                            )
                            map.overlays.add(
                                Polygon(map).apply {
                                    points = outer
                                    holes = listOf(hole)
                                    fillPaint.color = AndroidColor.argb(120, 11, 20, 38)
                                    outlinePaint.color = AndroidColor.TRANSPARENT
                                    outlinePaint.strokeWidth = 0f
                                }
                            )
                            map.overlays.add(
                                Polygon(map).apply {
                                    points = hole
                                    fillPaint.color = AndroidColor.TRANSPARENT
                                    outlinePaint.color = AndroidColor.argb(210, 245, 158, 11)
                                    outlinePaint.strokeWidth = 4f
                                }
                            )
                        }

                        // Exact I-140 MM 5-11 highlight polyline
                        if (state.regionAssignment.corridor != null) {
                            map.overlays.add(
                                Polyline(map).apply {
                                    setPoints(I140_MM5_11_ROAD_POINTS)
                                    outlinePaint.color = AndroidColor.parseColor("#0B1F3A")
                                    outlinePaint.strokeWidth = 18f
                                    outlinePaint.strokeCap = Paint.Cap.ROUND
                                    outlinePaint.strokeJoin = Paint.Join.ROUND
                                }
                            )
                            map.overlays.add(
                                Polyline(map).apply {
                                    setPoints(I140_MM5_11_ROAD_POINTS)
                                    outlinePaint.color = AndroidColor.parseColor("#F59E0B")
                                    outlinePaint.strokeWidth = 10f
                                    outlinePaint.strokeCap = Paint.Cap.ROUND
                                    outlinePaint.strokeJoin = Paint.Join.ROUND
                                }
                            )
                        }

                        // SmartWay & Waze pins
                        val swIcon = createPatrolPinDrawable(context, "!", AndroidColor.parseColor("#EA580C"), AndroidColor.WHITE)
                        visibleSmartWay.forEach { ev ->
                            map.overlays.add(
                                Marker(map).apply {
                                    position = GeoPoint(ev.latitude, ev.longitude)
                                    title = ev.eventType
                                    icon = swIcon
                                    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                                }
                            )
                        }
                        val wazeIcon = createPatrolPinDrawable(context, "W", AndroidColor.parseColor("#0284C7"), AndroidColor.WHITE)
                        visibleWaze.forEach { alert ->
                            map.overlays.add(
                                Marker(map).apply {
                                    position = GeoPoint(alert.latitude, alert.longitude)
                                    title = alert.type
                                    icon = wazeIcon
                                    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                                }
                            )
                        }

                        // Emergency turnaround pins (yellow U)
                        val uIcon = createPatrolPinDrawable(context, "U", AndroidColor.parseColor("#EAB308"), AndroidColor.parseColor("#0B1120"))
                        turnarounds.forEach { t ->
                            map.overlays.add(
                                Marker(map).apply {
                                    position = GeoPoint(t.latitude, t.longitude)
                                    title = "Turnaround: ${t.route}${if (t.mileMarker.isNotBlank()) " MM ${t.mileMarker}" else ""}"
                                    snippet = t.note.ifBlank { "Authorized emergency crossover" }
                                    icon = uIcon
                                    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                                }
                            )
                        }

                        // Tagged vehicle pins
                        taggedStops.forEach { entry ->
                            if (entry.latitude != null && entry.longitude != null) {
                                val overdue = hoursSince(entry.createdAtMillis) >= 48
                                map.overlays.add(
                                    Marker(map).apply {
                                        position = GeoPoint(entry.latitude, entry.longitude)
                                        title = if (overdue) "OVERDUE TOW (>48h)" else "Tagged"
                                        icon = createPatrolPinDrawable(
                                            context,
                                            if (overdue) "T!" else "T",
                                            if (overdue) AndroidColor.parseColor("#DC2626") else AndroidColor.parseColor("#9333EA"),
                                            AndroidColor.WHITE
                                        )
                                        setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                                    }
                                )
                            }
                        }

                        // Live truck marker with driver/truck/route info
                        val loc = currentLoc
                        if (loc != null) {
                            val truckPt = GeoPoint(loc.latitude, loc.longitude)
                            val driver = fieldStore.getDriverName()
                            val truck = fieldStore.getTruckNumber()
                            val shiftRoute = fieldStore.getShiftRoute().ifBlank { state.regionAssignment.shortBadge }
                            val onShift = fieldStore.getShiftStartMillis() != null
                            val pinTitle = listOfNotNull(
                                truck.takeIf { it.isNotBlank() }?.let { "Truck $it" },
                                driver.takeIf { it.isNotBlank() }
                            ).joinToString(" • ").ifBlank { "My Truck" }
                            val pinSnippet = buildString {
                                append(if (state.isTimerRunning) "On Scene" else if (onShift) "Patrolling" else "Off shift")
                                if (shiftRoute.isNotBlank()) append(" • $shiftRoute")
                                if (speedMph != null) append(" • $speedMph mph $cardinal")
                                liveMm?.let { append(" • MM ${it.mileMarker}") }
                                if (onShift) {
                                    startMileage?.let {
                                        append(String.format(Locale.US, " • Odo ~%.0f (%.1f/250 mi)", it + gpsMilesDriven, gpsMilesDriven))
                                    } ?: append(String.format(Locale.US, " • %.1f/250 mi", gpsMilesDriven))
                                }
                            }
                            map.overlays.add(
                                Marker(map).apply {
                                    position = truckPt
                                    title = pinTitle
                                    snippet = pinSnippet
                                    icon = createPatrolPinDrawable(
                                        context,
                                        truck.take(3).ifBlank { "ME" },
                                        AndroidColor.parseColor("#22C55E"),
                                        AndroidColor.parseColor("#052E16")
                                    )
                                    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                                }
                            )
                            if (followMe) {
                                map.controller.animateTo(truckPt)
                            }
                        }

                        // Active in-app route polyline + destination pin
                        val activeRoute = state.activeRoute
                        if (activeRoute != null && activeRoute.points.isNotEmpty()) {
                            val routeGeoPoints = activeRoute.points.map { GeoPoint(it.latitude, it.longitude) }
                            map.overlays.add(
                                Polyline(map).apply {
                                    setPoints(routeGeoPoints)
                                    outlinePaint.color = AndroidColor.parseColor("#0B1F3A")
                                    outlinePaint.strokeWidth = 18f
                                    outlinePaint.strokeCap = Paint.Cap.ROUND
                                    outlinePaint.strokeJoin = Paint.Join.ROUND
                                }
                            )
                            map.overlays.add(
                                Polyline(map).apply {
                                    setPoints(routeGeoPoints)
                                    outlinePaint.color = AndroidColor.parseColor("#38BDF8")
                                    outlinePaint.strokeWidth = 10f
                                    outlinePaint.strokeCap = Paint.Cap.ROUND
                                    outlinePaint.strokeJoin = Paint.Join.ROUND
                                }
                            )
                            map.overlays.add(
                                Marker(map).apply {
                                    position = GeoPoint(activeRoute.destLat, activeRoute.destLon)
                                    title = activeRoute.destinationLabel
                                    snippet = "${activeRoute.formattedDuration} • ${activeRoute.formattedDistance}"
                                    icon = createPatrolPinDrawable(
                                        context,
                                        "D",
                                        AndroidColor.parseColor("#0284C7"),
                                        AndroidColor.WHITE
                                    )
                                    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                                }
                            )
                        }
                        map.invalidate()
                    }
                )

                val routeOverlay = state.activeRoute
                if (routeOverlay != null) {
                    Surface(
                        color = TdotNavy.copy(alpha = 0.94f),
                        border = BorderStroke(1.5.dp, TdotBlue),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .fillMaxWidth()
                            .padding(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Default.Navigation,
                                contentDescription = null,
                                tint = TdotBlue,
                                modifier = Modifier.size(18.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = routeOverlay.nextStep?.instruction ?: routeOverlay.destinationLabel,
                                    color = TdotText,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${routeOverlay.formattedDuration} • ${routeOverlay.formattedDistance} • ${routeOverlay.destinationLabel}",
                                    color = TdotAmber,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(
                                onClick = { vm.clearInAppRoute() },
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(
                                    Icons.Default.Close,
                                    contentDescription = "Clear route",
                                    tint = TdotTextMuted,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
                }
            }
        }

        val hudContent: @Composable (Modifier) -> Unit = { hudModifier ->
            Column(
                modifier = hudModifier
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
            // Top bar: adaptive single-row toolbar that fits cleanly on narrow phones (360-374dp RedMagic)
            // without wrapping "ERG" or clipping the Refresh button off-screen.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Surface(
                    color = if (state.isTimerRunning) TdotAmber.copy(alpha = 0.2f) else TdotGreen.copy(alpha = 0.18f),
                    border = BorderStroke(1.dp, if (state.isTimerRunning) TdotAmber else TdotGreen),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Text(
                        text = if (state.isTimerRunning) "ON SCENE" else "PATROLLING",
                        color = if (state.isTimerRunning) TdotAmber else TdotGreen,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 11.sp,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                    )
                }
                Spacer(Modifier.width(2.dp))
                FilterChip(
                    selected = followMe,
                    onClick = { followMe = !followMe },
                    label = {
                        Text(
                            if (followMe) "Follow" else "Free",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false
                        )
                    },
                    leadingIcon = { Icon(Icons.Default.MyLocation, contentDescription = null, modifier = Modifier.size(14.dp)) },
                    modifier = Modifier.height(34.dp)
                )
                IconButton(
                    onClick = { voiceAlertsEnabled = !voiceAlertsEnabled },
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        if (voiceAlertsEnabled) Icons.Default.VolumeUp else Icons.Default.VolumeOff,
                        contentDescription = "Toggle spoken incident alerts",
                        tint = if (voiceAlertsEnabled) TdotAmber else TdotTextMuted,
                        modifier = Modifier.size(20.dp)
                    )
                }
                IconButton(
                    onClick = { dimMode = !dimMode },
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        Icons.Default.Brightness4,
                        contentDescription = "Toggle night dim mode",
                        tint = if (dimMode) TdotAmber else TdotTextMuted,
                        modifier = Modifier.size(20.dp)
                    )
                }
                IconButton(
                    onClick = { showFieldTools = true },
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        Icons.Default.Build,
                        contentDescription = "Open Field Tools & Schedule",
                        tint = TdotBlue,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Surface(
                    onClick = { showErgDialog = true },
                    color = Color(0xFFEA580C),
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = "ERG",
                        color = Color.White,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 10.sp,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 5.dp)
                    )
                }
                IconButton(
                    onClick = vm::refreshSmartWayEvents,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        Icons.Default.Refresh,
                        contentDescription = "Refresh alerts",
                        tint = TdotAmber,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            // Shift control bar (Start Shift / Switch Truck / End) right on the dashboard
            Surface(
                color = TdotCard,
                border = BorderStroke(1.dp, if (shiftStartMillis != null) TdotGreen else TdotBorder),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    if (shiftStartMillis == null) {
                        Text(
                            text = "Off shift — tap to assign truck & route",
                            color = TdotTextMuted,
                            fontSize = 13.sp,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(8.dp))
                        Button(
                            onClick = { showStartShiftDialog = true },
                            colors = ButtonDefaults.buttonColors(containerColor = TdotGreen, contentColor = Color(0xFF052E16)),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.height(36.dp)
                        ) {
                            Text("Start Shift", fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
                        }
                    } else {
                        val unitSummary = listOfNotNull(
                            truckNumber.takeIf { it.isNotBlank() }?.let { "Truck $it" },
                            driverName.takeIf { it.isNotBlank() },
                            shiftRoute.takeIf { it.isNotBlank() }
                        ).joinToString(" • ").ifBlank { "On shift" }
                        val remainingMiles = (FieldToolsStore.MAX_SHIFT_MILES - gpsMilesDriven).coerceAtLeast(0.0)
                        val baseLat = fieldStore.getShiftBaseLat()
                        val baseLon = fieldStore.getShiftBaseLon()
                        val estReturnMiles: Double? = if (baseLat != null && baseLon != null && currentLoc != null) {
                            val res = FloatArray(1)
                            android.location.Location.distanceBetween(
                                currentLoc!!.latitude,
                                currentLoc!!.longitude,
                                baseLat,
                                baseLon,
                                res
                            )
                            (res[0] * METERS_TO_MILES * 1.22).takeIf { it >= 0.3 }
                        } else null
                        val usablePatrolMiles = estReturnMiles?.let { (remainingMiles - it).coerceAtLeast(0.0) }
                        val overMiles = gpsMilesDriven >= FieldToolsStore.MAX_SHIFT_MILES
                        val nearMiles = gpsMilesDriven >= 200.0 || (usablePatrolMiles != null && usablePatrolMiles <= 15.0)
                        val mileColor = when {
                            overMiles || (usablePatrolMiles != null && usablePatrolMiles <= 5.0) -> TdotRed
                            nearMiles -> TdotAmber
                            else -> TdotTextMuted
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = unitSummary,
                                color = TdotGreen,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                            Text(
                                text = buildString {
                                    startMileage?.let { append(String.format(Locale.US, "Start: %.0f • ", it)) }
                                    append(String.format(Locale.US, "%.1f / 250 mi (%.1f left)", gpsMilesDriven, remainingMiles))
                                    if (overMiles) append(" LIMIT!")
                                },
                                color = mileColor,
                                fontSize = 11.sp,
                                fontWeight = if (nearMiles) FontWeight.ExtraBold else FontWeight.SemiBold
                            )
                            if (estReturnMiles != null && usablePatrolMiles != null) {
                                val advice = when {
                                    overMiles -> "Shift limit reached — return to base"
                                    usablePatrolMiles <= 5.0 -> String.format(Locale.US, "Return ~%.1f mi — head back now", estReturnMiles)
                                    usablePatrolMiles <= 15.0 -> String.format(Locale.US, "Return ~%.1f mi • %.1f mi patrol left", estReturnMiles, usablePatrolMiles)
                                    else -> String.format(Locale.US, "Return ~%.1f mi • ~%.1f mi usable patrol", estReturnMiles, usablePatrolMiles)
                                }
                                Text(
                                    text = advice,
                                    color = if (usablePatrolMiles <= 15.0) mileColor else TdotBlue,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                        Spacer(Modifier.width(6.dp))
                        OutlinedButton(
                            onClick = { showSwitchTruckDialog = true },
                            border = BorderStroke(1.dp, TdotAmber),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.height(32.dp)
                        ) {
                            Text("Switch", color = TdotAmber, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                        }
                        Spacer(Modifier.width(6.dp))
                        OutlinedButton(
                            onClick = {
                                fieldStore.endShift()
                                shiftStartMillis = null
                                gpsMilesDriven = 0.0
                                lastMileageLoc = null
                            },
                            border = BorderStroke(1.dp, TdotRed),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.height(32.dp)
                        ) {
                            Text("End", color = TdotRed, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                        }
                    }
                }
            }

            // Proximity banner when driving within 0.5 miles of an active tagged vehicle
            val nearbyTaggedPair = remember(currentLoc, allTaggedVehicles, dismissedTaggedIds) {
                val loc = currentLoc ?: return@remember null
                allTaggedVehicles
                    .filter { it.isActive && it.id !in dismissedTaggedIds && it.latitude != null && it.longitude != null }
                    .map { tv ->
                        val res = FloatArray(1)
                        Location.distanceBetween(loc.latitude, loc.longitude, tv.latitude!!, tv.longitude!!, res)
                        tv to (res[0] * METERS_TO_MILES)
                    }
                    .filter { it.second <= 0.5 }
                    .minByOrNull { it.second }
            }
            if (nearbyTaggedPair != null) {
                val (nearTv, distMi) = nearbyTaggedPair
                val nowNearMs = System.currentTimeMillis()
                val nearOverdue = nearTv.status == com.tdot.incidentassist.data.TaggedVehicleEntity.STATUS_TAGGED &&
                    (nowNearMs - nearTv.taggedAtMillis) >= 48L * 3_600_000L
                val nearBorder = if (nearOverdue) TdotRed else TdotAmber
                val vehDesc = listOf(nearTv.vehicleColor, nearTv.vehicleMake, nearTv.vehicleModel, nearTv.plateNumber)
                    .filter { it.isNotBlank() }.joinToString(" ").ifBlank { "Abandoned vehicle" }
                Surface(
                    color = nearBorder.copy(alpha = 0.16f),
                    border = BorderStroke(1.5.dp, nearBorder),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = String.format(Locale.US, "TAGGED AHEAD (%.2f mi) • %s MM %s", distMi, nearTv.route, nearTv.mileMarker.ifBlank { "?" }),
                                color = nearBorder,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 11.5.sp,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "Dismiss",
                                color = TdotTextMuted,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier
                                    .clickable { dismissedTaggedIds = dismissedTaggedIds + nearTv.id }
                                    .padding(horizontal = 4.dp)
                            )
                        }
                        Text(
                            text = "$vehDesc • ${formatTaggedCountdown(nearTv, nowNearMs)}",
                            color = TdotText,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    vm.markTaggedStillPresent(nearTv)
                                    dismissedTaggedIds = dismissedTaggedIds + nearTv.id
                                },
                                border = BorderStroke(1.dp, TdotAmber),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.weight(1f).height(36.dp)
                            ) {
                                Text("Still Here", color = TdotAmber, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp)
                            }
                            Button(
                                onClick = { vm.markTaggedRemoved(nearTv) },
                                colors = ButtonDefaults.buttonColors(containerColor = TdotGreen, contentColor = Color(0xFF052E16)),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.weight(1f).height(36.dp)
                            ) {
                                Text("Gone", fontWeight = FontWeight.ExtraBold, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }

            if (!hasLocationPerm) {
                Surface(
                    color = TdotCard,
                    border = BorderStroke(1.dp, TdotAmber),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Enable Location for live Mile Marker, speed & follow-me map.",
                            color = TdotText,
                            fontSize = 13.sp,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(8.dp))
                        Button(
                            onClick = {
                                permLauncher.launch(
                                    arrayOf(
                                        Manifest.permission.ACCESS_FINE_LOCATION,
                                        Manifest.permission.ACCESS_COARSE_LOCATION
                                    )
                                )
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = TdotAmber, contentColor = Color(0xFF0B1120))
                        ) {
                            Text("Enable", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            val shareLocText = run {
                val loc = currentLoc
                val mmLabel = liveMm?.let { "${it.routeName} ${it.direction.ifBlank { cardinal }} MM ${it.mileMarker}" }
                    ?: "Location"
                if (loc != null) {
                    String.format(
                        Locale.US,
                        "%s (%.5f, %.5f) https://maps.google.com/?q=%.5f,%.5f",
                        mmLabel, loc.latitude, loc.longitude, loc.latitude, loc.longitude
                    )
                } else {
                    mmLabel
                }
            }
            if (showAlertsSheet) {
                CorridorAlertsDialog(
                    allSmartWayEvents = state.smartWayEvents,
                    allWazeAlerts = state.wazeAlerts,
                    weatherAlert = weatherAlert,
                    currentLoc = currentLoc,
                    region = if (state.filterToMyArea) state.regionAssignment.region else null,
                    areaBadge = state.regionAssignment.shortBadge,
                    onDismiss = { showAlertsSheet = false }
                )
            }

            // 1. 3-Column Context Strip: Local Time | Sunrise/Sunset | Weather
            val clockFmt = remember { SimpleDateFormat("h:mm a", Locale.US) }
            val dateLineFmt = remember { SimpleDateFormat("EEE, MMM d", Locale.US) }
            val nowDate = Date()
            val tzAbbr = remember { java.util.TimeZone.getDefault().getDisplayName(false, java.util.TimeZone.SHORT, Locale.US) }
            val wx = windSummary
            val sunLabelAndTime = remember(wx?.sunriseIso, wx?.sunsetIso) {
                val isoFmt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm", Locale.US)
                val outFmt = SimpleDateFormat("h:mm a", Locale.US)
                fun parseIso(s: String): Date? = try { if (s.isNotBlank()) isoFmt.parse(s) else null } catch (_: Exception) { null }
                val sr = wx?.sunriseIso?.let(::parseIso)
                val ss = wx?.sunsetIso?.let(::parseIso)
                val now = System.currentTimeMillis()
                when {
                    sr != null && sr.time > now -> {
                        val mins = ((sr.time - now) / 60_000L).coerceAtLeast(0L)
                        Triple("SUNRISE", outFmt.format(sr), "in ${mins / 60}h ${mins % 60}m")
                    }
                    ss != null && ss.time > now -> {
                        val mins = ((ss.time - now) / 60_000L).coerceAtLeast(0L)
                        Triple("SUNSET", outFmt.format(ss), "in ${mins / 60}h ${mins % 60}m")
                    }
                    ss != null -> Triple("SUNSET", outFmt.format(ss), "passed")
                    else -> Triple("SUN", "--", "")
                }
            }
            Surface(
                color = TdotCard,
                border = BorderStroke(1.dp, TdotBorder),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 10.dp, horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("LOCAL TIME", color = TdotTextMuted, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.6.sp)
                        Text(clockFmt.format(nowDate), color = TdotText, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold)
                        Text("${dateLineFmt.format(nowDate)} $tzAbbr", color = TdotTextMuted, fontSize = 10.sp)
                    }
                    Box(modifier = Modifier.width(1.dp).height(34.dp).background(TdotBorder))
                    Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(sunLabelAndTime.first, color = TdotTextMuted, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.6.sp)
                        Text(sunLabelAndTime.second, color = TdotAmber, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold)
                        Text(sunLabelAndTime.third.ifBlank { " " }, color = TdotTextMuted, fontSize = 10.sp)
                    }
                    Box(modifier = Modifier.width(1.dp).height(34.dp).background(TdotBorder))
                    Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("WEATHER", color = TdotTextMuted, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.6.sp)
                        Text(
                            text = wx?.tempF?.let { "$it°F" } ?: "--",
                            color = if ((wx?.tempF ?: 99) <= 34) TdotBlue else TdotText,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        val hl = if (wx?.highF != null && wx.lowF != null) "H ${wx.highF}° L ${wx.lowF}°" else wx?.condition.orEmpty()
                        Text(hl.ifBlank { " " }, color = TdotTextMuted, fontSize = 10.sp, maxLines = 1)
                    }
                }
            }

            // 2. Freezing / Bridge-Ice Safety Banner (auto-shown when temp <= 34°F)
            val tempF = wx?.tempF
            if (tempF != null && tempF <= 34) {
                Surface(
                    color = Color(0xFF1D4ED8),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "It's freezing, $tempF°F. Watch for ice, bridges first.",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }

            // 3. Stale GPS indicator
            val isStaleGps = currentLoc != null && (System.currentTimeMillis() - currentLoc!!.time) > 15_000L
            if (isStaleGps) {
                Text(
                    text = "REACQUIRING POSITION — MARKER MAY UPDATE",
                    color = TdotAmber,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.6.sp,
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                )
            }

            // 4. Hero Mile Marker Sign (Interstate Green on-highway / Maroon off-highway)
            val offHighway = liveMm != null && liveMm!!.distanceMeters > 240.0
            val signBg = if (offHighway) Color(0xFF881337) else Color(0xFF006B3C)
            val mmDistMi = liveMm?.let { it.distanceMeters * METERS_TO_MILES }
            Surface(
                color = signBg,
                border = BorderStroke(3.dp, Color.White),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (liveMm != null) {
                            HighwayShield(routeName = liveMm!!.routeName, size = 54.dp)
                        }
                        Text(
                            text = when {
                                offHighway -> "OFF HIGHWAY • NEAREST MARKER"
                                liveMm != null -> "MILE • ${liveMm!!.direction.ifBlank { cardinal }}"
                                currentLoc != null -> "LOCATING MILE MARKER…"
                                else -> "WAITING FOR GPS…"
                            },
                            color = Color.White,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 13.sp,
                            letterSpacing = 1.0.sp
                        )
                    }
                    Text(
                        text = liveMm?.mileMarker ?: "--",
                        color = Color.White,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 68.sp,
                        lineHeight = 72.sp,
                        maxLines = 1
                    )
                    val bottomLine = when {
                        offHighway && mmDistMi != null ->
                            String.format(Locale.US, "NEAREST: %s • %.1f MI", liveMm!!.routeName, mmDistMi)
                        corridorDistances != null ->
                            String.format(Locale.US, "EXIT 5 ← %.1f MI   |   %.1f MI → EXIT 11", corridorDistances.first, corridorDistances.second)
                        liveMm != null -> liveMm!!.note.uppercase(Locale.US)
                        else -> ""
                    }
                    if (bottomLine.isNotBlank()) {
                        Text(
                            text = bottomLine,
                            color = Color.White.copy(alpha = 0.88f),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp
                        )
                    }
                }
            }

            // 5. Clean 3-Column Telemetry Strip: Speed (+ Limit/Target + tap for Emergency 75) | Heading | Wind From
            val hardCapSpeed = if (emergencyResponse) 75 else 65
            val maxAllowedSpeed = if (emergencyResponse) 75 else (postedSpeedLimit?.let { minOf(65, it - 5) } ?: 65)
            val curSpeed = speedMph ?: 0
            val overHardCap = curSpeed > hardCapSpeed
            val overTarget = !emergencyResponse && curSpeed > maxAllowedSpeed
            val speedColor = when {
                overHardCap -> TdotRed
                overTarget -> TdotAmber
                else -> TdotGreen
            }
            if (overHardCap || overTarget) {
                Surface(
                    color = if (overHardCap) TdotRed.copy(alpha = 0.22f) else TdotAmber.copy(alpha = 0.18f),
                    border = BorderStroke(1.5.dp, if (overHardCap) TdotRed else TdotAmber),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (overHardCap) {
                            "⚠ OVER $hardCapSpeed MPH${if (emergencyResponse) " EMERGENCY" else ""} LIMIT ($curSpeed MPH) — Slow down"
                        } else {
                            "Above 5-under target ($curSpeed MPH • Max $maxAllowedSpeed MPH)"
                        },
                        color = if (overHardCap) TdotRed else TdotAmber,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }

            val gustColor = when {
                (wx?.gustsMph ?: 0) >= 40 -> TdotRed
                (wx?.gustsMph ?: 0) >= 25 -> TdotAmber
                else -> TdotText
            }
            Surface(
                color = TdotCard,
                border = BorderStroke(1.dp, if (overHardCap) TdotRed else if (overTarget) TdotAmber else if (emergencyResponse) TdotRed.copy(alpha = 0.6f) else TdotBorder),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 10.dp, horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1.15f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("SPEED", color = TdotTextMuted, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.6.sp)
                        Text("$curSpeed MPH", color = speedColor, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold)
                        Spacer(Modifier.height(2.dp))
                        // Tappable badge: Normal (65 / 5-under) <-> Emergency Response (75 MPH max)
                        Surface(
                            onClick = { emergencyResponse = !emergencyResponse },
                            color = if (emergencyResponse) TdotRed else Color.White,
                            border = BorderStroke(1.5.dp, if (emergencyResponse) Color.White else Color.Black),
                            shape = RoundedCornerShape(4.dp)
                        ) {
                            Text(
                                text = when {
                                    emergencyResponse -> "EMERG • MAX 75"
                                    postedSpeedLimit != null -> "LIMIT $postedSpeedLimit • MAX $maxAllowedSpeed"
                                    else -> "MAX 65 (TAP: 75)"
                                },
                                color = if (emergencyResponse) Color.White else Color.Black,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                            )
                        }
                    }
                    Box(modifier = Modifier.width(1.dp).height(38.dp).background(TdotBorder))
                    Column(modifier = Modifier.weight(0.85f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("HEADING", color = TdotTextMuted, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.6.sp)
                        Text(cardinal, color = TdotText, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold)
                    }
                    Box(modifier = Modifier.width(1.dp).height(38.dp).background(TdotBorder))
                    Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("WIND FROM", color = TdotTextMuted, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.6.sp)
                        Text(
                            text = wx?.let { "${it.speedMph} ${bearingToCardinal(it.directionDeg.toFloat())}" } ?: "--",
                            color = gustColor,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        if (wx != null && wx.gustsMph > wx.speedMph) {
                            Text("gusts ${wx.gustsMph}", color = gustColor, fontSize = 10.sp)
                        }
                    }
                }
            }

            if (showMarkTurnaroundDialog) {
                MarkTurnaroundDialog(
                    route = liveMm?.routeName ?: state.route,
                    mileMarker = liveMm?.mileMarker ?: state.mileMarker,
                    onSave = { route, mm, note ->
                        val loc = currentLoc
                        if (loc == null) {
                            Toast.makeText(context, "Waiting for GPS fix…", Toast.LENGTH_SHORT).show()
                        } else {
                            turnarounds = turnaroundStore.add(
                                TurnaroundPoint(
                                    id = System.currentTimeMillis(),
                                    route = route.trim(),
                                    mileMarker = mm.trim(),
                                    note = note.trim(),
                                    latitude = loc.latitude,
                                    longitude = loc.longitude
                                )
                            )
                            Toast.makeText(context, "Emergency turnaround saved!", Toast.LENGTH_SHORT).show()
                            showMarkTurnaroundDialog = false
                        }
                    },
                    onDismiss = { showMarkTurnaroundDialog = false }
                )
            }

            // 6. Glove-Friendly Share My Location + Mark Turnaround Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_SUBJECT, "My TDOT Location")
                            putExtra(Intent.EXTRA_TEXT, shareLocText)
                        }
                        context.startActivity(Intent.createChooser(shareIntent, "Share My Location / MM"))
                    },
                    border = BorderStroke(1.dp, TdotBlue),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f).height(46.dp)
                ) {
                    Icon(Icons.Default.Share, contentDescription = null, tint = TdotBlue, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("SHARE LOCATION", color = TdotBlue, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp)
                }
                OutlinedButton(
                    onClick = {
                        if (currentLoc == null) {
                            Toast.makeText(context, "Waiting for GPS fix…", Toast.LENGTH_SHORT).show()
                        } else {
                            showMarkTurnaroundDialog = true
                        }
                    },
                    border = BorderStroke(1.dp, TdotAmber),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f).height(46.dp)
                ) {
                    Icon(Icons.Default.UTurnRight, contentDescription = null, tint = TdotAmber, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("TURNAROUND", color = TdotAmber, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp, maxLines = 1)
                }
            }

            // Nearest saved turnaround readout
            val nearestTurnaround = currentLoc?.let { loc ->
                turnarounds.map { t ->
                    t to (MilepostMath.haversineMeters(loc.latitude, loc.longitude, t.latitude, t.longitude) * METERS_TO_MILES)
                }.minByOrNull { it.second }
            }
            if (nearestTurnaround != null) {
                val (tp, distMi) = nearestTurnaround
                Text(
                    text = String.format(
                        Locale.US,
                        "Nearest turnaround: %.1f mi • %s%s",
                        distMi,
                        tp.route.ifBlank { "Interstate" },
                        if (tp.mileMarker.isNotBlank()) " MM ${tp.mileMarker}" else ""
                    ),
                    color = TdotAmber,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            // 7. Compact Live Alerts Ticker Row
            val totalAlerts = visibleSmartWay.size + visibleWaze.size
            Surface(
                color = TdotCard,
                border = BorderStroke(1.dp, if (totalAlerts > 0) TdotAmber.copy(alpha = 0.7f) else TdotBorder),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showAlertsSheet = true }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "● $totalAlerts active alert${if (totalAlerts == 1) "" else "s"} in ${if (state.filterToMyArea) state.regionAssignment.shortBadge else "TN"}",
                        color = if (totalAlerts > 0) TdotAmber else TdotGreen,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("VIEW →", color = TdotBlue, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp, maxLines = 1)
                }
            }

            // Active NWS weather alert banner (only shown when active)
            if (weatherAlert != null) {
                Surface(
                    color = TdotRed.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, TdotRed),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Warning, contentDescription = null, tint = TdotRed, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "WEATHER: ${weatherAlert!!.event}",
                                color = TdotRed,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 12.sp
                            )
                            if (weatherAlert!!.headline.isNotBlank()) {
                                Text(weatherAlert!!.headline, color = TdotText, fontSize = 12.sp, maxLines = 2)
                            }
                        }
                    }
                }
            }

            // Tagged vehicle proximity alert
            if (nearbyTagged != null) {
                val (entry, distMi) = nearbyTagged
                val hrs = hoursSince(entry.createdAtMillis)
                val overdue = hrs >= 48
                Surface(
                    color = if (overdue) TdotRed.copy(alpha = 0.2f) else TdotAmber.copy(alpha = 0.16f),
                    border = BorderStroke(1.5.dp, if (overdue) TdotRed else TdotAmber),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = String.format(
                            Locale.US,
                            "%s: Tagged %s %s (%.1f mi away • %dh ago)",
                            if (overdue) "OVERDUE TOW (>48h)" else "TAGGED VEHICLE NEARBY",
                            entry.vehicleColor,
                            entry.vehicleMake.ifBlank { "vehicle" },
                            distMi,
                            hrs
                        ),
                        color = if (overdue) TdotRed else TdotAmber,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            // Follow-me OSMDroid Map (inline only on narrow/portrait screens)
            if (!isWide) {
                mapPane(Modifier.fillMaxWidth().height(270.dp))
            }

            // Quick stats row: Alerts (tappable!), Tagged, Shift, Assists
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PatrolStatCard(
                    label = "ALERTS",
                    value = "${visibleSmartWay.size + visibleWaze.size}",
                    accent = TdotAmber,
                    modifier = Modifier.weight(1f).clickable { showAlertsSheet = true }
                )
                PatrolStatCard(
                    "TAGGED",
                    if (overdueTaggedCount > 0) "${taggedStops.size} ($overdueTaggedCount!)" else "${taggedStops.size}",
                    if (overdueTaggedCount > 0) TdotRed else TdotBlue,
                    Modifier.weight(1f)
                )
                PatrolStatCard(
                    "SHIFT",
                    if (shiftElapsedSec > 0L) ScriptBuilder.formatDuration(shiftElapsedSec) else "Off",
                    if (shiftElapsedSec > 0L) TdotGreen else TdotTextMuted,
                    Modifier.weight(1f)
                )
                PatrolStatCard("TODAY", "$todayCount", TdotText, Modifier.weight(1f))
            }

            // Top active alert in patrol zone (tap to open full ranked Alerts sheet)
            val topEvent = visibleSmartWay.minByOrNull { ev ->
                currentLoc?.let { MilepostMath.haversineMeters(it.latitude, it.longitude, ev.latitude, ev.longitude) } ?: 0.0
            }
            if (topEvent != null) {
                val distLabel = currentLoc?.let { loc ->
                    val mi = MilepostMath.haversineMeters(loc.latitude, loc.longitude, topEvent.latitude, topEvent.longitude) * METERS_TO_MILES
                    String.format(Locale.US, " • %.1f mi away", mi)
                }.orEmpty()
                Surface(
                    color = TdotCard,
                    border = BorderStroke(1.dp, if (topEvent.hasClosure) TdotRed else TdotBorder),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showAlertsSheet = true }
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "NEAREST ALERT$distLabel",
                                color = if (topEvent.hasClosure) TdotRed else TdotAmber,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 11.sp
                            )
                            Text("View all →", color = TdotBlue, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                        Text(
                            text = "${topEvent.eventType}${if (topEvent.eventSubtype.isNotBlank()) " — ${topEvent.eventSubtype}" else ""}",
                            color = TdotText,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                        if (topEvent.description.isNotBlank()) {
                            Text(topEvent.description, color = TdotTextMuted, fontSize = 12.sp, maxLines = 2)
                        }
                    }
                }
            }

            // Big one-tap "I'M ON A STOP" button
            Button(
                onClick = {
                    vm.startStopFromPatrol(liveMm, currentLoc?.latitude, currentLoc?.longitude)
                    onStartStop()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = TdotAmber, contentColor = Color(0xFF0B1120))
            ) {
                Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(26.dp))
                Spacer(Modifier.width(8.dp))
                Text("I'M ON A STOP", fontWeight = FontWeight.ExtraBold, fontSize = 19.sp)
            }

                Spacer(Modifier.height(10.dp))
            }
        }

        if (isWide) {
            Row(modifier = Modifier.fillMaxSize()) {
                hudContent(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                )
                Box(
                    modifier = Modifier
                        .weight(1.1f)
                        .fillMaxHeight()
                        .padding(top = 10.dp, end = 14.dp, bottom = 10.dp)
                ) {
                    mapPane(Modifier.fillMaxSize())
                }
            }
        } else {
            hudContent(Modifier.fillMaxSize())
        }

        // Subtle dim overlay for night driving
        if (dimMode) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.42f))
            )
        }
    }
}

@Composable
private fun PatrolStatCard(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = TdotCard,
        border = BorderStroke(1.dp, TdotBorder),
        shape = RoundedCornerShape(10.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(label, color = TdotTextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            Text(value, color = accent, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
        }
    }
}

private data class RankedAlertItem(
    val id: String,
    val badge: String,
    val badgeColor: Color,
    val title: String,
    val subtitle: String,
    val description: String,
    val distanceMiles: Double?,
    val lat: Double?,
    val lon: Double?
)

@Composable
private fun CorridorAlertsDialog(
    allSmartWayEvents: List<com.tdot.incidentassist.data.SmartWayEvent>,
    allWazeAlerts: List<com.tdot.incidentassist.data.WazeAlert>,
    weatherAlert: WeatherAlertSummary?,
    currentLoc: Location?,
    region: com.tdot.incidentassist.data.TdotRegion?,
    areaBadge: String,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var showAllTn by remember { mutableStateOf(region == null) }
    var searchQuery by remember { mutableStateOf("") }
    var maxDistanceMi by remember { mutableStateOf(250f) } // 250 = All distances
    var collapsedCategories by remember { mutableStateOf<Set<String>>(emptySet()) }

    val activeAreaLabel = if (showAllTn || region == null) "All TN" else areaBadge

    val ranked = remember(allSmartWayEvents, allWazeAlerts, weatherAlert, currentLoc, showAllTn, region, searchQuery, maxDistanceMi) {
        val q = searchQuery.trim().lowercase(Locale.US)
        val filteredSw = if (!showAllTn && region != null) {
            allSmartWayEvents.filter { region.contains(it.latitude, it.longitude) }
        } else allSmartWayEvents
        val filteredWz = if (!showAllTn && region != null) {
            allWazeAlerts.filter { region.contains(it.latitude, it.longitude) }
        } else allWazeAlerts

        val items = mutableListOf<RankedAlertItem>()
        if (weatherAlert != null) {
            items.add(
                RankedAlertItem(
                    id = "wx_${weatherAlert.event}",
                    badge = "WEATHER",
                    badgeColor = TdotRed,
                    title = weatherAlert.event,
                    subtitle = weatherAlert.severity.ifBlank { "Active NWS Alert" },
                    description = weatherAlert.headline,
                    distanceMiles = 0.0,
                    lat = null,
                    lon = null
                )
            )
        }
        filteredSw.forEach { ev ->
            val dist = currentLoc?.let {
                MilepostMath.haversineMeters(it.latitude, it.longitude, ev.latitude, ev.longitude) * METERS_TO_MILES
            }
            val (badge, color) = when {
                ev.hasClosure -> "CLOSURE" to TdotRed
                ev.eventType.contains("crash", ignoreCase = true) || ev.eventType.contains("accident", ignoreCase = true) ->
                    "CRASH" to TdotRed
                ev.eventType.contains("operation", ignoreCase = true) || ev.eventSubtype.contains("work", ignoreCase = true) ->
                    "WORK ZONE" to TdotAmber
                else -> "SMARTWAY" to TdotAmber
            }
            items.add(
                RankedAlertItem(
                    id = "sw_${ev.objectId}",
                    badge = badge,
                    badgeColor = color,
                    title = "${ev.eventType}${if (ev.eventSubtype.isNotBlank()) " — ${ev.eventSubtype}" else ""}",
                    subtitle = listOfNotNull(
                        ev.countyName.takeIf { it.isNotBlank() }?.let { "$it Co." },
                        ev.direction.takeIf { it.isNotBlank() },
                        ev.vehicleImpact.takeIf { it.isNotBlank() }
                    ).joinToString(" • "),
                    description = ev.description,
                    distanceMiles = dist,
                    lat = ev.latitude,
                    lon = ev.longitude
                )
            )
        }
        filteredWz.forEach { alert ->
            val dist = currentLoc?.let {
                MilepostMath.haversineMeters(it.latitude, it.longitude, alert.latitude, alert.longitude) * METERS_TO_MILES
            }
            val pretty = alert.subtype.ifBlank { alert.type }
                .replace("JAM_STAND_STILL_TRAFFIC", "Standstill Traffic")
                .replace('_', ' ')
                .lowercase(Locale.US)
                .split(' ')
                .filter { it.isNotBlank() }
                .joinToString(" ") { w -> w.replaceFirstChar { it.uppercase(Locale.US) } }
            items.add(
                RankedAlertItem(
                    id = "wz_${alert.objectId}",
                    badge = "WAZE",
                    badgeColor = TdotBlue,
                    title = pretty,
                    subtitle = listOf(alert.street, alert.city).filter { it.isNotBlank() }.joinToString(" • "),
                    description = alert.description,
                    distanceMiles = dist,
                    lat = alert.latitude,
                    lon = alert.longitude
                )
            )
        }
        items.filter { item ->
            val matchesDist = maxDistanceMi >= 250f || item.distanceMiles == null || item.distanceMiles <= maxDistanceMi
            val matchesQuery = q.isEmpty() ||
                item.title.lowercase(Locale.US).contains(q) ||
                item.subtitle.lowercase(Locale.US).contains(q) ||
                item.description.lowercase(Locale.US).contains(q) ||
                item.badge.lowercase(Locale.US).contains(q)
            matchesDist && matchesQuery
        }.sortedBy { it.distanceMiles ?: Double.MAX_VALUE }
    }

    val groupOrder = listOf("WEATHER", "CLOSURE", "CRASH", "WORK ZONE", "SMARTWAY", "WAZE")
    val grouped = ranked.groupBy { it.badge }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(color = TdotNavy, modifier = Modifier.fillMaxSize()) {
            Column(modifier = Modifier.fillMaxSize()) {
                Surface(color = TdotCard, border = BorderStroke(1.dp, TdotBorder)) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Active Alerts (${ranked.size})",
                                    color = TdotAmber,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 18.sp
                                )
                                Text(
                                    text = "$activeAreaLabel • Grouped by type, closest first",
                                    color = TdotTextMuted,
                                    fontSize = 11.sp
                                )
                            }
                            IconButton(onClick = onDismiss) {
                                Icon(Icons.Default.Close, contentDescription = "Close alerts", tint = TdotText)
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (region != null) {
                                FilterChip(
                                    selected = !showAllTn,
                                    onClick = { showAllTn = false },
                                    label = { Text("My Area", fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                                )
                            }
                            FilterChip(
                                selected = showAllTn || region == null,
                                onClick = { showAllTn = true },
                                label = { Text("All TN (${allSmartWayEvents.size + allWazeAlerts.size})", fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                            )
                        }

                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("Search road, county, or exit…", color = TdotTextMuted, fontSize = 13.sp) },
                            colors = fieldColors(),
                            singleLine = true,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        )

                        Column {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("DISTANCE", color = TdotTextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                Text(
                                    text = if (maxDistanceMi >= 250f) "All distances" else "Within ${maxDistanceMi.toInt()} mi",
                                    color = TdotAmber,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Slider(
                                value = maxDistanceMi,
                                onValueChange = { maxDistanceMi = it },
                                valueRange = 10f..250f,
                                colors = SliderDefaults.colors(
                                    thumbColor = TdotAmber,
                                    activeTrackColor = TdotAmber
                                )
                            )
                        }
                    }
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (ranked.isEmpty()) {
                        item {
                            Surface(
                                color = TdotCard,
                                border = BorderStroke(1.dp, TdotBorder),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "No matching alerts in $activeAreaLabel.",
                                    color = TdotGreen,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 14.sp,
                                    modifier = Modifier.padding(16.dp)
                                )
                            }
                        }
                    }

                    groupOrder.forEach { category ->
                        val catItems = grouped[category].orEmpty()
                        if (catItems.isNotEmpty()) {
                            val isCollapsed = category in collapsedCategories
                            val catColor = catItems.first().badgeColor
                            item(key = "hdr_$category") {
                                Surface(
                                    onClick = {
                                        collapsedCategories = if (isCollapsed) {
                                            collapsedCategories - category
                                        } else {
                                            collapsedCategories + category
                                        }
                                    },
                                    color = catColor.copy(alpha = 0.14f),
                                    border = BorderStroke(1.dp, catColor.copy(alpha = 0.5f)),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 8.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "$category (${catItems.size})",
                                            color = catColor,
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = 12.sp,
                                            letterSpacing = 0.8.sp
                                        )
                                        Icon(
                                            imageVector = if (isCollapsed) Icons.Default.ExpandMore else Icons.Default.ExpandLess,
                                            contentDescription = if (isCollapsed) "Expand $category" else "Collapse $category",
                                            tint = catColor,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                            if (!isCollapsed) {
                                items(catItems, key = { it.id }) { item ->
                                Surface(
                                    color = TdotCard,
                                    border = BorderStroke(1.dp, item.badgeColor.copy(alpha = 0.7f)),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Surface(
                                                color = item.badgeColor.copy(alpha = 0.2f),
                                                border = BorderStroke(1.dp, item.badgeColor),
                                                shape = RoundedCornerShape(6.dp)
                                            ) {
                                                Text(
                                                    text = item.badge,
                                                    color = item.badgeColor,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    fontSize = 10.sp,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                            if (item.distanceMiles != null && item.distanceMiles > 0.0) {
                                                Text(
                                                    text = String.format(Locale.US, "%.1f mi away", item.distanceMiles),
                                                    color = TdotTextMuted,
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }
                                        Text(
                                            text = item.title,
                                            color = TdotText,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 15.sp
                                        )
                                        if (item.subtitle.isNotBlank()) {
                                            Text(item.subtitle, color = TdotBlue, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                        }
                                        if (item.description.isNotBlank()) {
                                            Text(item.description, color = TdotTextMuted, fontSize = 12.sp)
                                        }
                                        if (item.lat != null && item.lon != null) {
                                            Button(
                                                onClick = { launchGoogleMapsNavigation(context, item.lat, item.lon) },
                                                colors = ButtonDefaults.buttonColors(containerColor = TdotGreen, contentColor = Color(0xFF052E16)),
                                                shape = RoundedCornerShape(8.dp),
                                                modifier = Modifier.fillMaxWidth().height(38.dp)
                                            ) {
                                                Icon(Icons.Default.Navigation, contentDescription = null, modifier = Modifier.size(15.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("Navigate", fontWeight = FontWeight.ExtraBold, fontSize = 12.sp)
                                            }
                                        }
                                    }
                                }
                            }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MarkTurnaroundDialog(
    route: String,
    mileMarker: String,
    onSave: (route: String, mileMarker: String, note: String) -> Unit,
    onDismiss: () -> Unit
) {
    var routeText by remember { mutableStateOf(route) }
    var mmText by remember { mutableStateOf(mileMarker) }
    var noteText by remember { mutableStateOf("") }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            color = TdotCard,
            border = BorderStroke(1.dp, TdotAmber),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Mark Emergency Turnaround", color = TdotAmber, fontWeight = FontWeight.ExtraBold, fontSize = 17.sp)
                Text(
                    "Saves your current GPS position as a yellow U pin on both maps.",
                    color = TdotTextMuted,
                    fontSize = 12.sp
                )
                OutlinedTextField(
                    value = routeText,
                    onValueChange = { routeText = it },
                    label = { Text("Route") },
                    colors = fieldColors(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = mmText,
                    onValueChange = { mmText = it.filter { ch -> ch.isDigit() || ch == '.' } },
                    label = { Text("Mile marker") },
                    colors = fieldColors(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = noteText,
                    onValueChange = { noteText = it },
                    label = { Text("Notes (optional)") },
                    placeholder = { Text("e.g. Paved, wide median, NB↔SB", color = TdotTextMuted) },
                    colors = fieldColors(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f),
                        border = BorderStroke(1.dp, TdotBorder),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text("Cancel", color = TdotText)
                    }
                    Button(
                        onClick = { onSave(routeText, mmText, noteText) },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = TdotAmber, contentColor = Color(0xFF0B1120)),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text("Save", fontWeight = FontWeight.ExtraBold)
                    }
                }
            }
        }
    }
}
