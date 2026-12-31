package com.tdot.incidentassist.ui

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import android.graphics.drawable.BitmapDrawable
import android.net.Uri
import android.util.Log
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.webkit.ConsoleMessage
import android.webkit.CookieManager
import android.webkit.GeolocationPermissions
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.browser.customtabs.CustomTabColorSchemeParams
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.tdot.incidentassist.data.MileMarkerLookupResult
import com.tdot.incidentassist.data.MilepostRecord
import com.tdot.incidentassist.data.StopLogEntity
import com.tdot.incidentassist.data.TaggedVehicleEntity
import com.tdot.incidentassist.data.TdotApiClient
import com.tdot.incidentassist.data.TdotRegions
import com.tdot.incidentassist.data.TurnaroundStore
import com.tdot.incidentassist.domain.ReferenceData
import com.tdot.incidentassist.ui.components.BigDropdownField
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
import org.osmdroid.tileprovider.MapTileProviderBasic
import org.osmdroid.tileprovider.tilesource.OnlineTileSourceBase
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint
import org.osmdroid.util.MapTileIndex
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polygon
import org.osmdroid.views.overlay.Polyline
import org.osmdroid.views.overlay.TilesOverlay
import java.util.Locale

fun launchGoogleMapsNavigation(context: Context, lat: Double, lon: Double) {
    val uri = Uri.parse(String.format(Locale.US, "google.navigation:q=%.6f,%.6f", lat, lon))
    val intent = Intent(Intent.ACTION_VIEW, uri).apply {
        setPackage("com.google.android.apps.maps")
    }
    try {
        context.startActivity(intent)
    } catch (_: Exception) {
        val fallback = Intent(Intent.ACTION_VIEW, uri)
        try {
            context.startActivity(fallback)
        } catch (_: Exception) {
            Toast.makeText(context, "Google Maps app not installed", Toast.LENGTH_SHORT).show()
        }
    }
}

fun launchWazeNavigation(context: Context, lat: Double, lon: Double) {
    val uri = Uri.parse(String.format(Locale.US, "https://waze.com/ul?ll=%.6f,%.6f&navigate=yes", lat, lon))
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, uri))
    } catch (_: Exception) {
        Toast.makeText(context, "Could not open Waze", Toast.LENGTH_SHORT).show()
    }
}

private fun createNumberedPinDrawable(context: Context, label: String, bgColor: Int, textColor: Int): BitmapDrawable {
    val size = 84
    val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = AndroidColor.WHITE }
    val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = bgColor }
    canvas.drawCircle(size / 2f, size / 2f, size / 2f - 2f, borderPaint)
    canvas.drawCircle(size / 2f, size / 2f, size / 2f - 7f, fillPaint)
    val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = textColor
        textSize = if (label.length > 2) 26f else 34f
        textAlign = Paint.Align.CENTER
        isFakeBoldText = true
    }
    val y = size / 2f - (textPaint.descent() + textPaint.ascent()) / 2f
    canvas.drawText(label, size / 2f, y, textPaint)
    return BitmapDrawable(context.resources, bmp)
}

@Composable
fun IncidentMapScreen(
    state: IncidentUiState,
    logs: List<StopLogEntity>,
    vm: IncidentViewModel
) {
    val context = LocalContext.current
    var focusPoint by remember { mutableStateOf<GeoPoint?>(null) }
    var lastCameraKey by remember { mutableStateOf<String?>(null) }
    var showSmartWayCameras by remember { mutableStateOf(false) }
    var showHelpInfo by remember { mutableStateOf(false) }
    var showRegionPicker by remember { mutableStateOf(false) }
    var showTaggedLayer by remember { mutableStateOf(true) }
    var selectedTaggedPin by remember { mutableStateOf<TaggedVehicleEntity?>(null) }
    val allTagged by vm.taggedVehicles.collectAsState()
    val activeTagged = remember(allTagged) { allTagged.filter { it.isActive } }
    var showTurnaroundsLayer by remember { mutableStateOf(true) }
    var useSatellite by remember { mutableStateOf(false) }
    var showMilepostsLayer by remember { mutableStateOf(true) }
    var mapPosts by remember { mutableStateOf<List<MilepostRecord>>(emptyList()) }
    var mapViewRef by remember { mutableStateOf<MapView?>(null) }
    val apiClient = remember { TdotApiClient() }
    val turnaroundStore = remember(context) { TurnaroundStore(context) }
    val turnarounds = remember(showTurnaroundsLayer) { turnaroundStore.loadAll() }

    val satelliteSource = remember {
        object : OnlineTileSourceBase(
            "EsriWorldImagery",
            0,
            19,
            256,
            ".jpg",
            arrayOf("https://server.arcgisonline.com/ArcGIS/rest/services/World_Imagery/MapServer/tile/")
        ) {
            override fun getTileURLString(pMapTileIndex: Long): String {
                val z = MapTileIndex.getZoom(pMapTileIndex)
                val y = MapTileIndex.getY(pMapTileIndex)
                val x = MapTileIndex.getX(pMapTileIndex)
                return "$baseUrl$z/$y/$x"
            }
        }
    }

    val satelliteRoadsOverlay = remember(context) {
        val roadsSource = object : OnlineTileSourceBase(
            "EsriWorldTransportation",
            0,
            19,
            256,
            ".png",
            arrayOf("https://server.arcgisonline.com/ArcGIS/rest/services/Reference/World_Transportation/MapServer/tile/")
        ) {
            override fun getTileURLString(pMapTileIndex: Long): String {
                val z = MapTileIndex.getZoom(pMapTileIndex)
                val y = MapTileIndex.getY(pMapTileIndex)
                val x = MapTileIndex.getX(pMapTileIndex)
                return "$baseUrl$z/$y/$x"
            }
        }
        TilesOverlay(MapTileProviderBasic(context, roadsSource), context).apply {
            loadingBackgroundColor = AndroidColor.TRANSPARENT
            loadingLineColor = AndroidColor.TRANSPARENT
        }
    }

    val satellitePlacesOverlay = remember(context) {
        val placesSource = object : OnlineTileSourceBase(
            "EsriWorldBoundariesAndPlaces",
            0,
            19,
            256,
            ".png",
            arrayOf("https://server.arcgisonline.com/ArcGIS/rest/services/Reference/World_Boundaries_and_Places/MapServer/tile/")
        ) {
            override fun getTileURLString(pMapTileIndex: Long): String {
                val z = MapTileIndex.getZoom(pMapTileIndex)
                val y = MapTileIndex.getY(pMapTileIndex)
                val x = MapTileIndex.getX(pMapTileIndex)
                return "$baseUrl$z/$y/$x"
            }
        }
        TilesOverlay(MapTileProviderBasic(context, placesSource), context).apply {
            loadingBackgroundColor = AndroidColor.TRANSPARENT
            loadingLineColor = AndroidColor.TRANSPARENT
        }
    }

    LaunchedEffect(showMilepostsLayer, state.regionAssignment, state.filterToMyArea, state.navLookupResult) {
        if (!showMilepostsLayer) {
            mapPosts = emptyList()
            return@LaunchedEffect
        }
        val found = state.navLookupResult as? MileMarkerLookupResult.Found
        val zone = if (state.filterToMyArea) state.regionAssignment.region else null
        val (minLat, minLon, maxLat, maxLon) = when {
            found != null -> listOf(
                found.latitude - 0.10,
                found.longitude - 0.14,
                found.latitude + 0.10,
                found.longitude + 0.14
            )
            zone != null -> listOf(zone.minLat, zone.minLon, zone.maxLat, zone.maxLon)
            else -> listOf(35.80, -84.10, 35.92, -83.90)
        }
        apiClient.fetchMilepostsInBounds(minLat, minLon, maxLat, maxLon, maxRecords = 400)
            .onSuccess { list ->
                mapPosts = list
                    .filter { it.milepost == kotlin.math.floor(it.milepost) }
                    .distinctBy { "${it.routeCode}_${it.milepost.toInt()}" }
            }
    }

    if (showSmartWayCameras) {
        SmartWayCameraMapDialog(
            onDismiss = { showSmartWayCameras = false }
        )
    }

    if (showHelpInfo) {
        HelpReferenceDialog(
            onDismiss = { showHelpInfo = false }
        )
    }

    if (showRegionPicker) {
        RegionAssignmentDialog(
            currentRegion = state.regionAssignment.regionNumber,
            currentRouteLabel = state.regionAssignment.routeLabel,
            onSave = { regionNum, routeLabel ->
                vm.setRegionAssignment(regionNum, routeLabel)
                focusPoint = null
                showRegionPicker = false
            },
            onDismiss = { showRegionPicker = false }
        )
    }

    val visibleSmartWay = state.filteredSmartWayEvents
    val visibleWaze = state.filteredWazeAlerts
    val taggedCount = activeTagged.size

    selectedTaggedPin?.let { tv ->
        val nowMs = System.currentTimeMillis()
        val statusLabel = taggedVehicleStatusLabel(tv, nowMs)
        val countdown = formatTaggedCountdown(tv, nowMs)
        val vehicleLine = listOf(tv.vehicleColor, tv.vehicleMake, tv.vehicleModel)
            .filter { it.isNotBlank() }.joinToString(" ").ifBlank { "Abandoned vehicle" }
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { selectedTaggedPin = null },
            containerColor = TdotNavy,
            title = {
                Text(
                    text = "$statusLabel • ${tv.route} ${tv.direction} MM ${tv.mileMarker.ifBlank { "?" }}",
                    color = TdotAmber,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 16.sp
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(vehicleLine, color = TdotText, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    if (tv.plateNumber.isNotBlank()) {
                        Text("Plate: ${tv.plateNumber}", color = TdotText, fontSize = 13.sp)
                    }
                    Text(countdown, color = TdotAmber, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    if (tv.recheckCount > 0) {
                        Text("Rechecks logged: ${tv.recheckCount}", color = TdotTextMuted, fontSize = 12.sp)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                vm.markTaggedStillPresent(tv)
                                selectedTaggedPin = null
                            },
                            border = BorderStroke(1.dp, TdotAmber),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.weight(1f).height(44.dp)
                        ) {
                            Text("Still Here", color = TdotAmber, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
                        }
                        Button(
                            onClick = {
                                vm.markTaggedRemoved(tv)
                                selectedTaggedPin = null
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = TdotGreen, contentColor = Color(0xFF052E16)),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.weight(1f).height(44.dp)
                        ) {
                            Text("Gone", fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { selectedTaggedPin = null }) {
                    Text("Close", color = TdotTextMuted)
                }
            }
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Top action row: Cameras, HELP Info, Refresh
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterChip(
                        selected = state.filterToMyArea && state.regionAssignment.region != null,
                        onClick = {
                            if (state.regionAssignment.region == null) {
                                showRegionPicker = true
                            } else {
                                vm.toggleFilterToMyArea()
                                focusPoint = null
                            }
                        },
                        modifier = Modifier.weight(1f),
                        label = {
                            Text(
                                text = if (state.filterToMyArea && state.regionAssignment.region != null)
                                    state.regionAssignment.shortBadge
                                else "All TN",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        OutlinedButton(
                            onClick = { launchSmartWayCustomTab(context, SMARTWAY_TRAFFIC_URL) },
                            border = BorderStroke(1.dp, TdotAmber),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = TdotAmber),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.height(34.dp)
                        ) {
                            Icon(Icons.Default.Videocam, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Cameras", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                        IconButton(onClick = { showHelpInfo = true }) {
                            Icon(Icons.Default.Info, contentDescription = "HELP quick reference & route maps", tint = TdotBlue)
                        }
                        IconButton(onClick = vm::refreshSmartWayEvents) {
                            if (state.isLoadingSmartWay) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = TdotAmber)
                            } else {
                                Icon(Icons.Default.Refresh, contentDescription = "Refresh SmartWay & Waze alerts", tint = TdotAmber)
                            }
                        }
                    }
                }

                // Layer toggle chips + Region/Route picker
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterChip(
                        selected = state.showSmartWayLayer,
                        onClick = vm::toggleSmartWayLayer,
                        label = {
                            Text(
                                text = "SmartWay (${visibleSmartWay.size})",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    )
                    FilterChip(
                        selected = state.showWazeLayer,
                        onClick = vm::toggleWazeLayer,
                        label = {
                            Text(
                                text = "Waze (${visibleWaze.size})",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    )
                    FilterChip(
                        selected = showTaggedLayer,
                        onClick = { showTaggedLayer = !showTaggedLayer },
                        label = {
                            Text(
                                text = "Tagged ($taggedCount)",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    )
                    FilterChip(
                        selected = showTurnaroundsLayer,
                        onClick = { showTurnaroundsLayer = !showTurnaroundsLayer },
                        label = {
                            Text(
                                text = "Turnarounds (${turnarounds.size})",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    )
                    FilterChip(
                        selected = showMilepostsLayer,
                        onClick = { showMilepostsLayer = !showMilepostsLayer },
                        label = {
                            Text(
                                text = "Mileposts (${mapPosts.size})",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    )
                    FilterChip(
                        selected = useSatellite,
                        onClick = { useSatellite = !useSatellite },
                        label = {
                            Text(
                                text = if (useSatellite) "Satellite" else "Street",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    )
                    OutlinedButton(
                        onClick = { showRegionPicker = true },
                        border = BorderStroke(1.dp, TdotBorder),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.height(32.dp)
                    ) {
                        Text("Set Route", color = TdotText, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }

                // Per-feed freshness status strip
                val nowMs = System.currentTimeMillis()
                fun formatFeedAge(lastOkMs: Long?, error: String?): Pair<String, Color> {
                    if (lastOkMs == null) {
                        return if (error != null) "offline" to TdotRed else "not loaded" to TdotTextMuted
                    }
                    val ageMin = ((nowMs - lastOkMs) / 60_000L).coerceAtLeast(0L)
                    val ageLabel = when {
                        ageMin == 0L -> "just now"
                        ageMin < 60L -> "${ageMin}m ago"
                        else -> "${ageMin / 60L}h ${ageMin % 60L}m ago"
                    }
                    return when {
                        error != null -> "cached ($ageLabel)" to TdotRed
                        ageMin >= 15L -> ageLabel to TdotAmber
                        else -> ageLabel to TdotGreen
                    }
                }
                val (swLabel, swColor) = formatFeedAge(state.smartWayLastSuccessMillis, state.smartWayLastError)
                val (wzLabel, wzColor) = formatFeedAge(state.wazeLastSuccessMillis, state.wazeLastError)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "● SmartWay: $swLabel",
                        color = swColor,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "● Waze: $wzLabel",
                        color = wzColor,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        // osmdroid MapView (strictly clipped + floating MM pill, Zoom +/-, Reset North)
        item {
            Surface(
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, TdotBorder),
                color = TdotNavy,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(340.dp)
                    .padding(horizontal = 14.dp)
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
                            setTileSource(if (useSatellite) satelliteSource else TileSourceFactory.MAPNIK)
                            setMultiTouchControls(true)
                            isTilesScaledToDpi = false
                            maxZoomLevel = 19.0
                            isVerticalMapRepetitionEnabled = false
                            clipChildren = true
                            clipToPadding = true
                            controller.setZoom(8.0)
                            // Center of Tennessee fallback
                            controller.setCenter(GeoPoint(35.85, -86.35))
                            // Prevent parent LazyColumn from fighting map pan/pinch-zoom
                            setOnTouchListener { v, event ->
                                when (event.actionMasked) {
                                    MotionEvent.ACTION_DOWN,
                                    MotionEvent.ACTION_POINTER_DOWN,
                                    MotionEvent.ACTION_MOVE -> {
                                        v.parent?.requestDisallowInterceptTouchEvent(true)
                                    }
                                    MotionEvent.ACTION_UP,
                                    MotionEvent.ACTION_CANCEL -> {
                                        v.parent?.requestDisallowInterceptTouchEvent(false)
                                    }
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

                        // Crisp transparent road lines + place labels layered directly on Satellite imagery
                        if (useSatellite) {
                            map.overlays.add(satelliteRoadsOverlay)
                            map.overlays.add(satellitePlacesOverlay)
                        }

                        // Darken map outside the active patrol zone using a spotlight mask polygon with a cutout hole
                        val activeZone = if (state.filterToMyArea) state.regionAssignment.region else null
                        if (activeZone != null) {
                            val outerWorld = listOf(
                                GeoPoint(40.0, -95.0),
                                GeoPoint(40.0, -78.0),
                                GeoPoint(32.0, -78.0),
                                GeoPoint(32.0, -95.0)
                            )
                            val zoneHole = listOf(
                                GeoPoint(activeZone.maxLat, activeZone.minLon),
                                GeoPoint(activeZone.maxLat, activeZone.maxLon),
                                GeoPoint(activeZone.minLat, activeZone.maxLon),
                                GeoPoint(activeZone.minLat, activeZone.minLon)
                            )
                            val mask = Polygon(map).apply {
                                points = outerWorld
                                holes = listOf(zoneHole)
                                fillPaint.color = AndroidColor.argb(120, 11, 20, 38)
                                outlinePaint.color = AndroidColor.TRANSPARENT
                                outlinePaint.strokeWidth = 0f
                            }
                            map.overlays.add(mask)

                            // Crisp amber border around the patrol zone cutout
                            val zoneBorder = Polygon(map).apply {
                                points = zoneHole
                                fillPaint.color = AndroidColor.TRANSPARENT
                                outlinePaint.color = AndroidColor.argb(210, 245, 158, 11)
                                outlinePaint.strokeWidth = 4f
                            }
                            map.overlays.add(zoneBorder)
                        }

                        // Draw exact road-following I-140 MM 5-11 highlight (dark casing + bright amber core)
                        if (state.filterToMyArea && state.regionAssignment.corridor != null) {
                            val casing = Polyline(map).apply {
                                setPoints(I140_MM5_11_ROAD_POINTS)
                                outlinePaint.color = AndroidColor.parseColor("#0B1F3A")
                                outlinePaint.strokeWidth = 20f
                                outlinePaint.strokeCap = Paint.Cap.ROUND
                                outlinePaint.strokeJoin = Paint.Join.ROUND
                            }
                            val core = Polyline(map).apply {
                                setPoints(I140_MM5_11_ROAD_POINTS)
                                outlinePaint.color = AndroidColor.parseColor("#F59E0B")
                                outlinePaint.strokeWidth = 11f
                                outlinePaint.strokeCap = Paint.Cap.ROUND
                                outlinePaint.strokeJoin = Paint.Join.ROUND
                                title = "I-140: Exit 5 – Exit 11"
                            }
                            map.overlays.add(casing)
                            map.overlays.add(core)
                        }

                        // Plot live TDOT SmartWay events (orange pins)
                        if (state.showSmartWayLayer) {
                            val eventIcon = createNumberedPinDrawable(
                                context, "!", AndroidColor.parseColor("#EA580C"), AndroidColor.WHITE
                            )
                            visibleSmartWay.forEach { ev ->
                                val m = Marker(map).apply {
                                    position = GeoPoint(ev.latitude, ev.longitude)
                                    title = "${ev.eventType}${if (ev.eventSubtype.isNotBlank()) " — ${ev.eventSubtype}" else ""}"
                                    snippet = buildString {
                                        if (ev.countyName.isNotBlank()) append("${ev.countyName} Co. ")
                                        if (ev.description.isNotBlank()) append(ev.description)
                                        else if (ev.vehicleImpact.isNotBlank()) append(ev.vehicleImpact)
                                    }
                                    icon = eventIcon
                                    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                                }
                                map.overlays.add(m)
                            }
                        }

                        // Plot live TDOT + Waze alerts (cyan/blue W pins)
                        if (state.showWazeLayer) {
                            val wazeIcon = createNumberedPinDrawable(
                                context, "W", AndroidColor.parseColor("#0284C7"), AndroidColor.WHITE
                            )
                            visibleWaze.forEach { alert ->
                                val m = Marker(map).apply {
                                    position = GeoPoint(alert.latitude, alert.longitude)
                                    title = formatWazeTitle(alert.type, alert.subtype)
                                    snippet = listOf(alert.street, alert.city, alert.description)
                                        .filter { it.isNotBlank() }
                                        .joinToString(" • ")
                                    icon = wazeIcon
                                    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                                }
                                map.overlays.add(m)
                            }
                        }

                        // Plot saved emergency median turnarounds (yellow U pins)
                        if (showTurnaroundsLayer) {
                            val uIcon = createNumberedPinDrawable(
                                context, "U", AndroidColor.parseColor("#EAB308"), AndroidColor.parseColor("#0B1120")
                            )
                            turnarounds.forEach { t ->
                                val m = Marker(map).apply {
                                    position = GeoPoint(t.latitude, t.longitude)
                                    title = "Turnaround: ${t.route.ifBlank { "Interstate" }}${if (t.mileMarker.isNotBlank()) " MM ${t.mileMarker}" else ""}"
                                    snippet = t.note.ifBlank { "Authorized emergency crossover" }
                                    icon = uIcon
                                    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                                }
                                map.overlays.add(m)
                            }
                        }

                        // Plot active tagged abandoned vehicles from dedicated table (tap pin to update!)
                        if (showTaggedLayer) {
                            val nowPinMs = System.currentTimeMillis()
                            activeTagged.forEach { tv ->
                                if (tv.latitude != null && tv.longitude != null) {
                                    val hrs = ((nowPinMs - tv.taggedAtMillis) / 3_600_000L).coerceAtLeast(0L)
                                    val overdue = tv.status == TaggedVehicleEntity.STATUS_TAGGED && hrs >= 48
                                    val pinLabel = if (overdue) "T!" else "T"
                                    val pinBg = if (overdue) AndroidColor.parseColor("#DC2626") else AndroidColor.parseColor("#9333EA")
                                    val m = Marker(map).apply {
                                        position = GeoPoint(tv.latitude, tv.longitude)
                                        title = "${taggedVehicleStatusLabel(tv, nowPinMs)} • ${tv.route} ${tv.direction} MM ${tv.mileMarker}"
                                        snippet = formatTaggedCountdown(tv, nowPinMs)
                                        icon = createNumberedPinDrawable(context, pinLabel, pinBg, AndroidColor.WHITE)
                                        setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                                        setOnMarkerClickListener { _, _ ->
                                            selectedTaggedPin = tv
                                            true
                                        }
                                    }
                                    map.overlays.add(m)
                                }
                            }
                        }

                        // Plot non-tagged saved log stops
                        logs.forEachIndexed { idx, entry ->
                            if (entry.latitude != null && entry.longitude != null) {
                                if (isTaggedAbandoned(entry)) return@forEachIndexed
                                val num = (idx + 1).toString()
                                val m = Marker(map).apply {
                                    position = GeoPoint(entry.latitude, entry.longitude)
                                    title = "#$num ${entry.route} ${entry.direction} MM ${entry.mileMarker}"
                                    snippet = listOf(entry.sceneType, entry.vehicleColor, entry.vehicleMake, entry.plateNumber)
                                        .filter { it.isNotBlank() }
                                        .joinToString(" • ")
                                    icon = createNumberedPinDrawable(
                                        context, num, AndroidColor.parseColor("#0B1F3A"), AndroidColor.parseColor("#F59E0B")
                                    )
                                    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                                }
                                map.overlays.add(m)
                            }
                        }

                        // Plot searched Mile Marker lookup pin (bright amber MM marker)
                        val foundPin = state.navLookupResult as? MileMarkerLookupResult.Found
                        if (foundPin != null) {
                            val mmLabel = if (foundPin.mileMarker == kotlin.math.floor(foundPin.mileMarker)) {
                                foundPin.mileMarker.toInt().toString()
                            } else {
                                String.format(Locale.US, "%.1f", foundPin.mileMarker)
                            }
                            val m = Marker(map).apply {
                                position = GeoPoint(foundPin.latitude, foundPin.longitude)
                                title = "${foundPin.routeName} • MM $mmLabel"
                                snippet = if (foundPin.interpolated) {
                                    "Interpolated between MM ${foundPin.lowPost.toInt()} and MM ${foundPin.highPost.toInt()}"
                                } else {
                                    "TDOT Posted Milepost"
                                }
                                icon = createNumberedPinDrawable(
                                    context, mmLabel, AndroidColor.parseColor("#F59E0B"), AndroidColor.parseColor("#0B1120")
                                )
                                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                            }
                            map.overlays.add(m)
                            m.showInfoWindow()
                        }

                        // Plot current active stop
                        if (state.currentLat != null && state.currentLon != null) {
                            val m = Marker(map).apply {
                                position = GeoPoint(state.currentLat, state.currentLon)
                                title = "Current Stop: ${state.route} MM ${state.mileMarker}"
                                snippet = state.sceneType.ifBlank { "Active stop" }
                                icon = createNumberedPinDrawable(
                                    context, "C", AndroidColor.parseColor("#F59E0B"), AndroidColor.parseColor("#0B1120")
                                )
                                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                            }
                            map.overlays.add(m)
                        }

                        // Swap tile source cleanly when Street / Satellite changes
                        mapViewRef = map
                        val desiredSource = if (useSatellite) satelliteSource else TileSourceFactory.MAPNIK
                        if (map.tileProvider.tileSource.name() != desiredSource.name()) {
                            map.setTileSource(desiredSource)
                        }

                        // Plot whole-mile posted mileposts when enabled
                        if (showMilepostsLayer) {
                            mapPosts.forEach { mp ->
                                val num = mp.milepost.toInt().toString()
                                val m = Marker(map).apply {
                                    position = GeoPoint(mp.latitude, mp.longitude)
                                    title = "${mp.routeName} • MM $num"
                                    snippet = "TDOT Posted Milepost"
                                    icon = createNumberedPinDrawable(
                                        context, num, AndroidColor.parseColor("#006B3C"), AndroidColor.WHITE
                                    )
                                    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                                }
                                map.overlays.add(m)
                            }
                        }

                        // Plot active in-app OSRM route (road-following polyline + destination pin)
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
                                    icon = createNumberedPinDrawable(
                                        context, "D", AndroidColor.parseColor("#0284C7"), AndroidColor.WHITE
                                    )
                                    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                                }
                            )
                        }

                        // Only move the camera when the target/region/route actually changes (never fight user zoom/pan)
                        val target = focusPoint ?: (state.navLookupResult as? MileMarkerLookupResult.Found)?.let {
                            GeoPoint(it.latitude, it.longitude)
                        }
                        val regionKey = if (state.filterToMyArea && state.regionAssignment.region != null) {
                            "region:${state.regionAssignment.regionNumber}:${state.regionAssignment.routeLabel}"
                        } else {
                            "region:all"
                        }
                        val cameraKey = when {
                            activeRoute != null && activeRoute.points.size >= 2 ->
                                "route:${activeRoute.destLat},${activeRoute.destLon},${activeRoute.points.size}"
                            target != null ->
                                "target:${target.latitude},${target.longitude}"
                            else ->
                                regionKey
                        }
                        if (cameraKey != lastCameraKey) {
                            lastCameraKey = cameraKey
                            if (activeRoute != null && activeRoute.points.size >= 2) {
                                val minLat = activeRoute.points.minOf { it.latitude }
                                val maxLat = activeRoute.points.maxOf { it.latitude }
                                val minLon = activeRoute.points.minOf { it.longitude }
                                val maxLon = activeRoute.points.maxOf { it.longitude }
                                val padLat = ((maxLat - minLat) * 0.18).coerceAtLeast(0.01)
                                val padLon = ((maxLon - minLon) * 0.18).coerceAtLeast(0.01)
                                map.zoomToBoundingBox(
                                    BoundingBox(maxLat + padLat, maxLon + padLon, minLat - padLat, minLon - padLon),
                                    true,
                                    48
                                )
                            } else if (target != null) {
                                map.controller.setZoom(13.5)
                                map.controller.animateTo(target)
                            } else if (state.filterToMyArea && state.regionAssignment.region != null) {
                                val reg = state.regionAssignment.region!!
                                map.controller.setZoom(reg.defaultZoom)
                                map.controller.setCenter(GeoPoint(reg.centerLat, reg.centerLon))
                            } else {
                                map.controller.setZoom(7.5)
                                map.controller.setCenter(GeoPoint(35.85, -86.35))
                            }
                        }
                        map.invalidate()
                    }
                )

                // Active in-app route banner (next turn + ETA + distance + clear)
                val activeRouteOverlay = state.activeRoute
                if (activeRouteOverlay != null) {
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
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Default.Navigation,
                                contentDescription = null,
                                tint = TdotBlue,
                                modifier = Modifier.size(20.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = activeRouteOverlay.nextStep?.instruction
                                        ?: activeRouteOverlay.destinationLabel,
                                    color = TdotText,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 13.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${activeRouteOverlay.formattedDuration} • ${activeRouteOverlay.formattedDistance} • ${activeRouteOverlay.destinationLabel}",
                                    color = TdotAmber,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(
                                onClick = { vm.clearInAppRoute() },
                                modifier = Modifier.size(30.dp)
                            ) {
                                Icon(
                                    Icons.Default.Close,
                                    contentDescription = "Clear route",
                                    tint = TdotTextMuted,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                } else {
                    // Floating top-left MM pill
                    val pillTitle = when {
                        state.navLookupResult is MileMarkerLookupResult.Found ->
                            "${(state.navLookupResult as MileMarkerLookupResult.Found).routeName}"
                        state.mileMarker.isNotBlank() -> state.route
                        else -> state.regionAssignment.shortBadge
                    }
                    val pillValue = when {
                        state.navLookupResult is MileMarkerLookupResult.Found ->
                            "MM ${(state.navLookupResult as MileMarkerLookupResult.Found).mileMarker}"
                        state.mileMarker.isNotBlank() -> "MM ${state.mileMarker}"
                        else -> if (useSatellite) "Satellite" else "Street"
                    }
                    Surface(
                        color = TdotNavy.copy(alpha = 0.88f),
                        border = BorderStroke(1.dp, TdotAmber),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.align(Alignment.TopStart).padding(10.dp)
                ) {
                    Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                        Text(pillTitle, color = TdotTextMuted, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                        Text(pillValue, color = TdotAmber, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold)
                    }
                }
                }

                // Floating right-side Zoom +/- and Reset North buttons (glove-friendly)
                Column(
                    modifier = Modifier.align(Alignment.BottomEnd).padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Surface(
                        onClick = { mapViewRef?.mapOrientation = 0f; mapViewRef?.invalidate() },
                        color = TdotNavy.copy(alpha = 0.9f),
                        border = BorderStroke(1.dp, TdotBorder),
                        shape = CircleShape,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text("N", color = TdotAmber, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
                        }
                    }
                    Surface(
                        onClick = { mapViewRef?.controller?.zoomIn() },
                        color = TdotNavy.copy(alpha = 0.9f),
                        border = BorderStroke(1.dp, TdotBorder),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.size(36.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text("+", color = TdotText, fontWeight = FontWeight.ExtraBold, fontSize = 20.sp)
                        }
                    }
                    Surface(
                        onClick = { mapViewRef?.controller?.zoomOut() },
                        color = TdotNavy.copy(alpha = 0.9f),
                        border = BorderStroke(1.dp, TdotBorder),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.size(36.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text("−", color = TdotText, fontWeight = FontWeight.ExtraBold, fontSize = 20.sp)
                        }
                    }
                }
                }
            }
        }

        // Mile Marker Navigation card ("Navigate to this spot")
        item {
            Surface(
                color = TdotCard,
                border = BorderStroke(1.5.dp, TdotAmber),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp)
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        "NAVIGATE TO A MILE MARKER",
                        color = TdotAmber,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 14.sp
                    )
                    BigDropdownField(
                        label = "Route",
                        selectedValue = state.navRoute,
                        options = ReferenceData.routes,
                        onSelected = vm::setNavRoute
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = state.navMileMarker,
                            onValueChange = vm::setNavMileMarker,
                            label = { Text("Mile marker") },
                            placeholder = { Text("e.g. 33.5") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            colors = fieldColors(),
                            shape = RoundedCornerShape(10.dp),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = vm::lookupNavCoordinates,
                            modifier = Modifier.height(54.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = TdotAmber, contentColor = Color(0xFF0B1120))
                        ) {
                            if (state.isLookingUpNav) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = Color(0xFF0B1120))
                            } else {
                                Icon(Icons.Default.Search, contentDescription = null)
                                Spacer(Modifier.width(4.dp))
                                Text("Find", fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    when (val res = state.navLookupResult) {
                        is MileMarkerLookupResult.Found -> {
                            Text(
                                text = String.format(
                                    Locale.US,
                                    "Found: %.5f, %.5f (%s)",
                                    res.latitude,
                                    res.longitude,
                                    if (res.interpolated) "interpolated MM ${res.lowPost}–${res.highPost}" else "posted MM ${res.lowPost}"
                                ),
                                color = TdotGreen,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            NavButtonsRow(
                                onInApp = {
                                    vm.startInAppRoute(
                                        destLat = res.latitude,
                                        destLon = res.longitude,
                                        destinationLabel = "${res.routeName} MM ${res.mileMarker}"
                                    )
                                },
                                isRouting = state.isRouting,
                                onMaps = { launchGoogleMapsNavigation(context, res.latitude, res.longitude) },
                                onWaze = { launchWazeNavigation(context, res.latitude, res.longitude) }
                            )
                        }
                        is MileMarkerLookupResult.UnsupportedRoute -> {
                            Text(res.message, color = TdotRed, fontSize = 13.sp)
                        }
                        is MileMarkerLookupResult.NotFound -> {
                            Text(res.message, color = TdotRed, fontSize = 13.sp)
                        }
                        is MileMarkerLookupResult.Error -> {
                            Text(res.message, color = TdotRed, fontSize = 13.sp)
                        }
                        null -> Unit
                    }
                }
            }
        }

        // Stop list heading
        item {
            Text(
                text = "SAVED STOPS (${logs.size})",
                color = TdotAmber,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 14.sp,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp)
            )
        }

        if (logs.isEmpty()) {
            item {
                Text(
                    "No saved stops yet. Save a stop in Stage 3 to plot it here.",
                    color = TdotTextMuted,
                    fontSize = 14.sp,
                    modifier = Modifier.padding(horizontal = 14.dp)
                )
            }
        }

        itemsIndexed(logs, key = { _, item -> item.id }) { idx, entry ->
            val hasCoords = entry.latitude != null && entry.longitude != null
            Surface(
                color = TdotCard,
                border = BorderStroke(1.dp, TdotBorder),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp)
                    .clickable(enabled = hasCoords) {
                        focusPoint = GeoPoint(entry.latitude!!, entry.longitude!!)
                    }
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            color = TdotNavy,
                            border = BorderStroke(1.5.dp, TdotAmber),
                            shape = CircleShape,
                            modifier = Modifier.size(34.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = "${idx + 1}",
                                    color = TdotAmber,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 15.sp
                                )
                            }
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${entry.route} ${entry.direction} • MM ${entry.mileMarker.ifBlank { "?" }}",
                                color = TdotText,
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp
                            )
                            Text(
                                text = listOf(entry.sceneType, entry.vehicleColor, entry.vehicleMake, entry.plateNumber)
                                    .filter { it.isNotBlank() }
                                    .joinToString(" • ")
                                    .ifBlank { "No vehicle/scene details" },
                                color = TdotTextMuted,
                                fontSize = 13.sp
                            )
                        }
                    }

                    if (hasCoords) {
                        NavButtonsRow(
                            onInApp = {
                                vm.startInAppRoute(
                                    destLat = entry.latitude!!,
                                    destLon = entry.longitude!!,
                                    destinationLabel = "${entry.route} MM ${entry.mileMarker}"
                                )
                            },
                            isRouting = state.isRouting,
                            onMaps = { launchGoogleMapsNavigation(context, entry.latitude!!, entry.longitude!!) },
                            onWaze = { launchWazeNavigation(context, entry.latitude!!, entry.longitude!!) }
                        )
                    } else {
                        OutlinedButton(
                            onClick = { vm.putLogEntryOnMap(entry) },
                            modifier = Modifier.fillMaxWidth().height(46.dp),
                            border = BorderStroke(1.dp, TdotBlue),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = TdotBlue)
                        ) {
                            Icon(Icons.Default.LocationOn, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Put on map", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
private fun NavButtonsRow(
    onInApp: (() -> Unit)? = null,
    isRouting: Boolean = false,
    onMaps: () -> Unit,
    onWaze: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (onInApp != null) {
            Button(
                onClick = onInApp,
                enabled = !isRouting,
                modifier = Modifier.fillMaxWidth().height(46.dp),
                colors = ButtonDefaults.buttonColors(containerColor = TdotAmber, contentColor = Color(0xFF0B1120)),
                shape = RoundedCornerShape(8.dp)
            ) {
                Icon(Icons.Default.Navigation, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    text = if (isRouting) "Calculating Route…" else "Route In-App (Keep Map & Alerts)",
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = onMaps,
                modifier = Modifier.weight(1f).height(42.dp),
                colors = ButtonDefaults.buttonColors(containerColor = TdotGreen, contentColor = Color(0xFF052E16)),
                shape = RoundedCornerShape(8.dp)
            ) {
                Icon(Icons.Default.Navigation, contentDescription = null, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(4.dp))
                Text("Google Maps", fontWeight = FontWeight.Bold, fontSize = 12.sp)
            }
            Button(
                onClick = onWaze,
                modifier = Modifier.weight(1f).height(42.dp),
                colors = ButtonDefaults.buttonColors(containerColor = TdotBlue, contentColor = Color(0xFF0B1120)),
                shape = RoundedCornerShape(8.dp)
            ) {
                Icon(Icons.Default.Navigation, contentDescription = null, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(4.dp))
                Text("Waze", fontWeight = FontWeight.Bold, fontSize = 12.sp)
            }
        }
    }
}

private const val SMARTWAY_TRAFFIC_URL = "https://smartway.tn.gov/traffic"
private const val SMARTWAY_TEXT_URL = "https://smartway.tn.gov/traffic/text"

private fun launchSmartWayCustomTab(context: Context, url: String) {
    try {
        val colorScheme = CustomTabColorSchemeParams.Builder()
            .setToolbarColor(AndroidColor.parseColor("#0B1F3A"))
            .setSecondaryToolbarColor(AndroidColor.parseColor("#111827"))
            .build()
        val intent = CustomTabsIntent.Builder()
            .setDefaultColorSchemeParams(colorScheme)
            .setShowTitle(true)
            .setUrlBarHidingEnabled(true)
            .build()
        intent.launchUrl(context, Uri.parse(url))
    } catch (_: Exception) {
        openUrlInBrowser(context, url)
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun SmartWayCameraMapDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    var loadProgress by remember { mutableIntStateOf(0) }
    var useTextMode by remember { mutableStateOf(false) }
    var currentUrl by remember { mutableStateOf(SMARTWAY_TRAFFIC_URL) }

    val webView = remember(context) {
        WebView(context).apply {
            val view = this
            setLayerType(View.LAYER_TYPE_HARDWARE, null)
            CookieManager.getInstance().apply {
                setAcceptCookie(true)
                setAcceptThirdPartyCookies(view, true)
            }
            settings.apply {
                javaScriptEnabled = true
                javaScriptCanOpenWindowsAutomatically = true
                domStorageEnabled = true
                loadWithOverviewMode = true
                useWideViewPort = true
                setSupportZoom(true)
                builtInZoomControls = true
                displayZoomControls = false
                mediaPlaybackRequiresUserGesture = false
                mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                setGeolocationEnabled(true)
                // Remove WebView marker so map libraries initialize normally
                userAgentString = userAgentString.replace("; wv", "")
            }

            webChromeClient = object : WebChromeClient() {
                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                    loadProgress = newProgress
                }

                override fun onGeolocationPermissionsShowPrompt(
                    origin: String?,
                    callback: GeolocationPermissions.Callback?
                ) {
                    callback?.invoke(origin, false, false)
                }

                override fun onConsoleMessage(consoleMessage: ConsoleMessage?): Boolean {
                    if (consoleMessage != null && consoleMessage.messageLevel() == ConsoleMessage.MessageLevel.ERROR) {
                        Log.w(
                            "SmartWayWebView",
                            "${consoleMessage.message()} (${consoleMessage.sourceId()}:${consoleMessage.lineNumber()})"
                        )
                    }
                    return true
                }
            }
            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(
                    view: WebView?,
                    request: WebResourceRequest?
                ): Boolean {
                    val uri = request?.url ?: return false
                    val host = uri.host?.lowercase(Locale.US).orEmpty()
                    return if (host.endsWith("smartway.tn.gov") || host.endsWith("tn.gov")) {
                        false
                    } else {
                        try {
                            context.startActivity(Intent(Intent.ACTION_VIEW, uri))
                        } catch (_: Exception) {
                            Toast.makeText(context, "Could not open link", Toast.LENGTH_SHORT).show()
                        }
                        true
                    }
                }

                override fun onPageFinished(view: WebView?, url: String?) {
                    if (!url.isNullOrBlank()) currentUrl = url
                }

                override fun onReceivedError(
                    view: WebView?,
                    request: WebResourceRequest?,
                    error: WebResourceError?
                ) {
                    if (request?.isForMainFrame == true) {
                        Log.w("SmartWayWebView", "Load error: ${error?.description}")
                    }
                }
            }
            loadUrl(SMARTWAY_TRAFFIC_URL)
        }
    }

    DisposableEffect(webView) {
        onDispose {
            webView.stopLoading()
            webView.destroy()
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = TdotNavy,
            modifier = Modifier.fillMaxSize()
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Surface(
                    color = TdotCard,
                    border = BorderStroke(1.dp, TdotBorder)
                ) {
                    Column {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Default.Videocam,
                                contentDescription = null,
                                tint = TdotAmber,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "SmartWay Cameras",
                                    color = TdotText,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 16.sp
                                )
                                Text(
                                    text = if (useTextMode) "smartway.tn.gov/traffic/text" else "smartway.tn.gov/traffic",
                                    color = TdotTextMuted,
                                    fontSize = 11.sp
                                )
                            }
                            IconButton(onClick = { webView.reload() }) {
                                Icon(
                                    Icons.Default.Refresh,
                                    contentDescription = "Reload SmartWay",
                                    tint = TdotAmber
                                )
                            }
                            IconButton(
                                onClick = {
                                    try {
                                        context.startActivity(
                                            Intent(Intent.ACTION_VIEW, Uri.parse(currentUrl))
                                        )
                                    } catch (_: Exception) {
                                        Toast.makeText(context, "No browser app found", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            ) {
                                Icon(
                                    Icons.Default.OpenInBrowser,
                                    contentDescription = "Open in browser",
                                    tint = TdotBlue
                                )
                            }
                            IconButton(onClick = onDismiss) {
                                Icon(
                                    Icons.Default.Close,
                                    contentDescription = "Close camera viewer",
                                    tint = TdotText
                                )
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FilterChip(
                                selected = !useTextMode,
                                onClick = {
                                    if (useTextMode) {
                                        useTextMode = false
                                        currentUrl = SMARTWAY_TRAFFIC_URL
                                        webView.loadUrl(SMARTWAY_TRAFFIC_URL)
                                    }
                                },
                                label = { Text("Map", fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                            )
                            FilterChip(
                                selected = useTextMode,
                                onClick = {
                                    if (!useTextMode) {
                                        useTextMode = true
                                        currentUrl = SMARTWAY_TEXT_URL
                                        webView.loadUrl(SMARTWAY_TEXT_URL)
                                    }
                                },
                                label = { Text("Low-Bandwidth", fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                            )
                            Spacer(Modifier.weight(1f))
                            Text(
                                text = "Blank map? Open in browser",
                                color = TdotTextMuted,
                                fontSize = 11.sp,
                                modifier = Modifier.clickable {
                                    try {
                                        context.startActivity(
                                            Intent(Intent.ACTION_VIEW, Uri.parse(currentUrl))
                                        )
                                    } catch (_: Exception) {
                                        Toast.makeText(context, "No browser app found", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            )
                        }
                    }
                }

                if (loadProgress in 1..99) {
                    LinearProgressIndicator(
                        progress = { loadProgress / 100f },
                        modifier = Modifier.fillMaxWidth().height(3.dp),
                        color = TdotAmber,
                        trackColor = TdotCard
                    )
                }

                AndroidView(
                    modifier = Modifier.fillMaxSize().weight(1f),
                    factory = { webView }
                )
            }
        }
    }
}

private fun openUrlInBrowser(context: Context, url: String) {
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    } catch (_: Exception) {
        Toast.makeText(context, "No browser app found", Toast.LENGTH_SHORT).show()
    }
}

@Composable
private fun HelpReferenceDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = TdotNavy,
            modifier = Modifier.fillMaxSize()
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Surface(
                    color = TdotCard,
                    border = BorderStroke(1.dp, TdotBorder)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Default.Info,
                            contentDescription = null,
                            tint = TdotBlue,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "TDOT HELP Reference",
                                color = TdotText,
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp
                            )
                            Text(
                                text = "Program rules, Quick Clearance & route maps",
                                color = TdotTextMuted,
                                fontSize = 11.sp
                            )
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(
                                Icons.Default.Close,
                                contentDescription = "Close HELP reference",
                                tint = TdotText
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Program overview
                    Surface(
                        color = TdotCard,
                        border = BorderStroke(1.dp, TdotBorder),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "RURAL HELP vs. URBAN HELP",
                                color = TdotAmber,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 13.sp
                            )
                            Text(
                                text = "• Rural HELP: 870+ interstate miles, 37 designated routes, 7 days/wk (16 hrs/day), on-call overnight/special events, 60-min arrival target.",
                                color = TdotText,
                                fontSize = 13.sp
                            )
                            Text(
                                text = "• Urban HELP: Knoxville, Chattanooga, Nashville & Memphis — 26 routes, 7 days/wk (12–17 hrs/day), 60-min arrival target.",
                                color = TdotText,
                                fontSize = 13.sp
                            )
                            Text(
                                text = "• Services are free — no tips. Offer motorists a postage-paid comment card.",
                                color = TdotTextMuted,
                                fontSize = 12.sp
                            )
                        }
                    }

                    // Quick Clearance law
                    Surface(
                        color = TdotAmber.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, TdotAmber),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "QUICK CLEARANCE (${ReferenceData.QUICK_CLEARANCE_LAW})",
                                color = TdotAmber,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 13.sp
                            )
                            Text(
                                text = ReferenceData.QUICK_CLEARANCE_NOTE,
                                color = TdotText,
                                fontSize = 13.sp
                            )
                            Text(
                                text = "60% of freeway congestion is non-recurring (incidents). ~20% of freeway crashes are secondary.",
                                color = TdotTextMuted,
                                fontSize = 12.sp
                            )
                        }
                    }

                    // Regional route maps
                    Surface(
                        color = TdotCard,
                        border = BorderStroke(1.dp, TdotBorder),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Default.Map,
                                    contentDescription = null,
                                    tint = TdotBlue,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "REGIONAL HELP ROUTE MAPS",
                                    color = TdotBlue,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 13.sp
                                )
                            }
                            ReferenceData.helpRouteMaps.forEach { (label, url) ->
                                OutlinedButton(
                                    onClick = { openUrlInBrowser(context, url) },
                                    modifier = Modifier.fillMaxWidth().height(44.dp),
                                    border = BorderStroke(1.dp, TdotBorder),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        text = label,
                                        color = TdotText,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 13.sp,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Icon(
                                        Icons.Default.OpenInBrowser,
                                        contentDescription = null,
                                        tint = TdotBlue,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Official links
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { openUrlInBrowser(context, ReferenceData.HELP_STATS_PDF_URL) },
                            modifier = Modifier.weight(1f).height(46.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = TdotBlue, contentColor = Color(0xFF0B1120)),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text("Stats PDF", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                        Button(
                            onClick = { openUrlInBrowser(context, ReferenceData.ROADSIDE_ASSISTANCE_URL) },
                            modifier = Modifier.weight(1f).height(46.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = TdotAmber, contentColor = Color(0xFF0B1120)),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text("TDOT Page", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RegionAssignmentDialog(
    currentRegion: Int,
    currentRouteLabel: String,
    onSave: (regionNumber: Int, routeLabel: String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var selectedRegion by remember { mutableStateOf(currentRegion) }
    var routeLabel by remember { mutableStateOf(currentRouteLabel) }
    val corridors = TdotRegions.corridorsForRegion(selectedRegion)
    val regionMapUrl = if (selectedRegion in 1..4) ReferenceData.helpRouteMaps.getOrNull(selectedRegion - 1)?.second else null

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            color = TdotCard,
            border = BorderStroke(1.dp, TdotBorder),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Rural HELP Route Assignment",
                    color = TdotAmber,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 17.sp
                )
                Text(
                    text = "Select your region and Rural HELP coverage corridor to focus the map and alerts.",
                    color = TdotTextMuted,
                    fontSize = 12.sp
                )

                // Region selector (All TN or Regions 1-4)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Surface(
                        onClick = { selectedRegion = 0 },
                        color = if (selectedRegion == 0) TdotAmber.copy(alpha = 0.2f) else TdotNavy,
                        border = BorderStroke(1.dp, if (selectedRegion == 0) TdotAmber else TdotBorder),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "All Tennessee",
                            color = if (selectedRegion == 0) TdotAmber else TdotText,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                        )
                    }
                    TdotRegions.all.forEach { reg ->
                        val isSelected = selectedRegion == reg.number
                        Surface(
                            onClick = { selectedRegion = reg.number },
                            color = if (isSelected) TdotAmber.copy(alpha = 0.2f) else TdotNavy,
                            border = BorderStroke(1.dp, if (isSelected) TdotAmber else TdotBorder),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = reg.label,
                                color = if (isSelected) TdotAmber else TdotText,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                            )
                        }
                    }
                }

                // Official Rural HELP coverage corridors for the selected region
                if (corridors.isNotEmpty()) {
                    BigDropdownField(
                        label = "Rural HELP Coverage Area (Region $selectedRegion)",
                        selectedValue = routeLabel.takeIf { it in corridors }.orEmpty(),
                        options = corridors,
                        onSelected = { chosen ->
                            routeLabel = chosen
                        }
                    )
                }

                // Optional route number / custom label
                OutlinedTextField(
                    value = routeLabel,
                    onValueChange = { routeLabel = it },
                    label = { Text("Route number / label") },
                    placeholder = { Text("e.g. I-140: Exit 5 – Exit 11", color = TdotTextMuted) },
                    colors = fieldColors(),
                    shape = RoundedCornerShape(8.dp),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                // Link to the official TDOT Rural HELP map for the selected region
                if (regionMapUrl != null) {
                    OutlinedButton(
                        onClick = { openUrlInBrowser(context, regionMapUrl) },
                        modifier = Modifier.fillMaxWidth().height(40.dp),
                        border = BorderStroke(1.dp, TdotBlue),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Icon(Icons.Default.Map, contentDescription = null, modifier = Modifier.size(16.dp), tint = TdotBlue)
                        Spacer(Modifier.width(6.dp))
                        Text("Open Region $selectedRegion Route Map", color = TdotBlue, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f).height(44.dp),
                        border = BorderStroke(1.dp, TdotBorder),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text("Cancel", color = TdotText)
                    }
                    Button(
                        onClick = { onSave(selectedRegion, routeLabel) },
                        modifier = Modifier.weight(1f).height(44.dp),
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

private fun formatWazeTitle(type: String, subtype: String): String {
    val prettyType = when (type.uppercase(Locale.US)) {
        "JAM" -> "Traffic Jam"
        "ACCIDENT" -> "Crash"
        "HAZARD" -> "Road Hazard"
        "ROAD_CLOSED" -> "Road Closed"
        "WEATHERHAZARD" -> "Weather Hazard"
        else -> type.replace('_', ' ').lowercase(Locale.US)
            .replaceFirstChar { it.uppercase(Locale.US) }
    }
    if (subtype.isBlank()) return "Waze: $prettyType"
    val stripped = subtype
        .removePrefix("${type.uppercase(Locale.US)}_")
        .removePrefix("HAZARD_ON_ROAD_")
        .removePrefix("HAZARD_ON_SHOULDER_")
        .removePrefix("HAZARD_")
        .replace("STAND_STILL", "Standstill")
        .replace('_', ' ')
        .lowercase(Locale.US)
        .split(' ')
        .filter { it.isNotBlank() }
        .joinToString(" ") { word -> word.replaceFirstChar { it.uppercase(Locale.US) } }
    return "Waze: $stripped"
}

// Road-following geometry for Region 1 Route 12 (I-140 MM 5-11, Pellissippi Pkwy) from OSRM
internal val I140_MM5_11_ROAD_POINTS: List<GeoPoint> = listOf(
    GeoPoint(35.85859, -84.065627),
    GeoPoint(35.859126, -84.063626),
    GeoPoint(35.860464, -84.059489),
    GeoPoint(35.863516, -84.049927),
    GeoPoint(35.866125, -84.041778),
    GeoPoint(35.866464, -84.039374),
    GeoPoint(35.866314, -84.037518),
    GeoPoint(35.865618, -84.035415),
    GeoPoint(35.864711, -84.033852),
    GeoPoint(35.863095, -84.031653),
    GeoPoint(35.860851, -84.028595),
    GeoPoint(35.860359, -84.027948),
    GeoPoint(35.859995, -84.02749),
    GeoPoint(35.859557, -84.026986),
    GeoPoint(35.859073, -84.02644),
    GeoPoint(35.858753, -84.0261),
    GeoPoint(35.858087, -84.025444),
    GeoPoint(35.857654, -84.025046),
    GeoPoint(35.857163, -84.024615),
    GeoPoint(35.856601, -84.024157),
    GeoPoint(35.855008, -84.022948),
    GeoPoint(35.854137, -84.02229),
    GeoPoint(35.853485, -84.021788),
    GeoPoint(35.853134, -84.021492),
    GeoPoint(35.852723, -84.021106),
    GeoPoint(35.85225, -84.02059),
    GeoPoint(35.851856, -84.020088),
    GeoPoint(35.851299, -84.019244),
    GeoPoint(35.850914, -84.018514),
    GeoPoint(35.850551, -84.017655),
    GeoPoint(35.850208, -84.016572),
    GeoPoint(35.850053, -84.015901),
    GeoPoint(35.849908, -84.015009),
    GeoPoint(35.849848, -84.014342),
    GeoPoint(35.84982, -84.013798),
    GeoPoint(35.849805, -84.01313),
    GeoPoint(35.849613, -84.006412),
    GeoPoint(35.849488, -84.002746),
    GeoPoint(35.8494, -84.001997),
    GeoPoint(35.849304, -84.001384),
    GeoPoint(35.84921, -84.000899),
    GeoPoint(35.849061, -84.000273),
    GeoPoint(35.848743, -83.999167),
    GeoPoint(35.84833, -83.998042),
    GeoPoint(35.847961, -83.997219),
    GeoPoint(35.846151, -83.993308),
    GeoPoint(35.845234, -83.991279),
    GeoPoint(35.843987, -83.988567),
    GeoPoint(35.842898, -83.986198),
    GeoPoint(35.841023, -83.982038),
    GeoPoint(35.840077, -83.980036),
    GeoPoint(35.839449, -83.978708),
    GeoPoint(35.838388, -83.976346),
    GeoPoint(35.838005, -83.975503),
    GeoPoint(35.837553, -83.974522),
    GeoPoint(35.837256, -83.973878)
)
