package com.tdot.incidentassist.ui

import android.Manifest
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color as AndroidColor
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.graphics.pdf.PdfRenderer
import android.os.Build
import android.os.ParcelFileDescriptor
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.tdot.incidentassist.data.ErgEntry
import com.tdot.incidentassist.data.ErgGuideInfo
import com.tdot.incidentassist.data.ErgRepository
import com.tdot.incidentassist.ui.components.fieldColors
import com.tdot.incidentassist.ui.theme.TdotAmber
import com.tdot.incidentassist.ui.theme.TdotBorder
import com.tdot.incidentassist.ui.theme.TdotCard
import com.tdot.incidentassist.ui.theme.TdotGreen
import com.tdot.incidentassist.ui.theme.TdotNavy
import com.tdot.incidentassist.ui.theme.TdotRed
import com.tdot.incidentassist.ui.theme.TdotText
import com.tdot.incidentassist.ui.theme.TdotTextMuted
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.max

private val ErgYellow = Color(0xFFFACC15)
private val ErgOrange = Color(0xFFEA580C)
private val ErgGreen = Color(0xFF16A34A)

@Composable
fun ErgDialog(
    initialQuery: String = "",
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var guides by remember { mutableStateOf<Map<String, ErgGuideInfo>>(emptyMap()) }
    var entries by remember { mutableStateOf<List<ErgEntry>>(emptyList()) }
    var isLoadingIndex by remember { mutableStateOf(true) }
    var loadError by remember { mutableStateOf<String?>(null) }

    var searchQuery by rememberSaveable { mutableStateOf(initialQuery) }
    var activeSection by rememberSaveable { mutableIntStateOf(0) } // 0 = Search, 1 = Charts
    var viewerPageIndex by rememberSaveable { mutableIntStateOf(-1) }
    var viewerTitle by rememberSaveable { mutableStateOf("") }
    var viewerTable1Page by rememberSaveable { mutableIntStateOf(-1) }
    var viewerTable3Page by rememberSaveable { mutableIntStateOf(-1) }

    // Snap Placard OCR (temporary full-res capture, deleted immediately in finally {})
    var isScanningPlacard by remember { mutableStateOf(false) }
    var pendingPlacardPath by rememberSaveable { mutableStateOf<String?>(null) }

    val placardCameraLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { success ->
        val path = pendingPlacardPath
        pendingPlacardPath = null
        if (path != null) {
            val file = File(path)
            scope.launch {
                try {
                    if (success && file.exists()) {
                        isScanningPlacard = true
                        val foundId = scanFourDigitUnId(file)
                        if (foundId != null) {
                            searchQuery = foundId
                            activeSection = 0
                            Toast.makeText(context, "Placard ID detected: $foundId", Toast.LENGTH_SHORT).show()
                        } else {
                            Toast.makeText(context, "No 4-digit UN/NA ID read clearly", Toast.LENGTH_SHORT).show()
                        }
                    }
                } finally {
                    isScanningPlacard = false
                    runCatching { file.delete() }
                }
            }
        }
    }

    fun launchPlacardScan() {
        val dir = File(context.cacheDir, "snap").apply { mkdirs() }
        val file = File(dir, "erg_placard_${System.currentTimeMillis()}.jpg")
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        pendingPlacardPath = file.absolutePath
        placardCameraLauncher.launch(uri)
    }

    val camPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) launchPlacardScan()
    }

    LaunchedEffect(Unit) {
        try {
            val (g, e) = ErgRepository.ensureLoaded(context)
            guides = g
            entries = e
        } catch (err: Exception) {
            loadError = err.message ?: "Failed to load offline ERG 2024 index"
        } finally {
            isLoadingIndex = false
        }
    }

    val filtered = remember(entries, searchQuery) {
        ErgRepository.search(entries, searchQuery)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(color = TdotNavy, modifier = Modifier.fillMaxSize()) {
            if (viewerPageIndex >= 0) {
                ErgPdfViewerPane(
                    initialPageIndex = viewerPageIndex,
                    title = viewerTitle,
                    table1PageIndex = viewerTable1Page,
                    table3PageIndex = viewerTable3Page,
                    onBack = { viewerPageIndex = -1 },
                    onClose = onDismiss
                )
            } else {
                Column(modifier = Modifier.fillMaxSize()) {
                    // Header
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
                                        text = "ERG 2024 Hazmat Guide",
                                        color = ErgOrange,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 19.sp
                                    )
                                    Text(
                                        text = if (isLoadingIndex) "Loading offline index…" else "${entries.size} UN/NA IDs • 100% offline",
                                        color = TdotTextMuted,
                                        fontSize = 11.sp
                                    )
                                }
                                IconButton(onClick = onDismiss) {
                                    Icon(Icons.Default.Close, contentDescription = "Close ERG", tint = TdotText)
                                }
                            }

                            // Safety reminder strip
                            Surface(
                                color = TdotRed.copy(alpha = 0.16f),
                                border = BorderStroke(1.dp, TdotRed.copy(alpha = 0.7f)),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(Icons.Default.Warning, contentDescription = null, tint = TdotRed, modifier = Modifier.size(16.dp))
                                    Text(
                                        text = "RESIST RUSHING IN • Approach UPWIND, UPHILL & UPSTREAM",
                                        color = Color(0xFFFCA5A5),
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                            }

                            // Tabs
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(
                                    selected = activeSection == 0,
                                    onClick = { activeSection = 0 },
                                    label = { Text("Search ID / Name", fontWeight = FontWeight.Bold, fontSize = 12.sp) }
                                )
                                FilterChip(
                                    selected = activeSection == 1,
                                    onClick = { activeSection = 1 },
                                    label = { Text("Placards & Charts", fontWeight = FontWeight.Bold, fontSize = 12.sp) }
                                )
                            }

                            if (activeSection == 0) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    OutlinedTextField(
                                        value = searchQuery,
                                        onValueChange = { searchQuery = it },
                                        placeholder = {
                                            Text(
                                                "UN/NA # (e.g. 1203) or material…",
                                                color = TdotTextMuted,
                                                fontSize = 13.sp
                                            )
                                        },
                                        leadingIcon = {
                                            Icon(Icons.Default.Search, contentDescription = null, tint = TdotAmber)
                                        },
                                        trailingIcon = {
                                            if (searchQuery.isNotEmpty()) {
                                                IconButton(onClick = { searchQuery = "" }) {
                                                    Icon(Icons.Default.Close, contentDescription = "Clear", tint = TdotTextMuted)
                                                }
                                            }
                                        },
                                        colors = fieldColors(),
                                        singleLine = true,
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.weight(1f)
                                    )
                                    Button(
                                        onClick = {
                                            val hasCam = ContextCompat.checkSelfPermission(
                                                context, Manifest.permission.CAMERA
                                            ) == PackageManager.PERMISSION_GRANTED
                                            if (hasCam) launchPlacardScan()
                                            else camPermLauncher.launch(Manifest.permission.CAMERA)
                                        },
                                        enabled = !isScanningPlacard,
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = ErgYellow,
                                            contentColor = Color(0xFF0B1120)
                                        ),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.height(54.dp)
                                    ) {
                                        if (isScanningPlacard) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(18.dp),
                                                strokeWidth = 2.dp,
                                                color = Color(0xFF0B1120)
                                            )
                                        } else {
                                            Icon(Icons.Default.CameraAlt, contentDescription = "Scan placard", modifier = Modifier.size(20.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }

                    when {
                        isLoadingIndex -> {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(color = ErgOrange)
                            }
                        }
                        loadError != null -> {
                            Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                                Text(loadError!!, color = TdotRed, fontSize = 14.sp)
                            }
                        }
                        activeSection == 0 -> {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (searchQuery.isBlank()) {
                                    item {
                                        Text(
                                            text = "COMMON HIGHWAY MATERIALS",
                                            color = TdotTextMuted,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            letterSpacing = 0.8.sp,
                                            modifier = Modifier.padding(horizontal = 2.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                if (filtered.isEmpty()) {
                                    item {
                                        Surface(
                                            color = TdotCard,
                                            border = BorderStroke(1.dp, TdotBorder),
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text(
                                                text = "No match for \"$searchQuery\". Try the 4-digit UN/NA placard number or check the Placards & Charts tab.",
                                                color = TdotTextMuted,
                                                fontSize = 13.sp,
                                                modifier = Modifier.padding(14.dp)
                                            )
                                        }
                                    }
                                }
                                items(filtered, key = { "${it.id}_${it.guide}_${it.name}" }) { entry ->
                                    val guideInfo = guides[entry.guide]
                                    val t3Page = remember(entry.id) { ErgRepository.table3PageIndexFor(entry.id) }
                                    Surface(
                                        color = if (entry.isGreenHighlight) Color(0xFF052E16) else TdotCard,
                                        border = BorderStroke(
                                            1.dp,
                                            if (entry.isGreenHighlight) ErgGreen else TdotBorder
                                        ),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                val targetPage = guideInfo?.pageIndex ?: 153
                                                viewerPageIndex = targetPage
                                                viewerTitle = "UN ${entry.id} • Guide ${entry.guide}${if (entry.polymerizes) "P" else ""}"
                                                viewerTable1Page = entry.table1PageIndex
                                                viewerTable3Page = t3Page
                                            }
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(12.dp),
                                            verticalArrangement = Arrangement.spacedBy(5.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Surface(
                                                    color = ErgYellow,
                                                    shape = RoundedCornerShape(6.dp)
                                                ) {
                                                    Text(
                                                        text = entry.id,
                                                        color = Color(0xFF0B1120),
                                                        fontWeight = FontWeight.ExtraBold,
                                                        fontSize = 13.sp,
                                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                                    )
                                                }
                                                Surface(
                                                    color = ErgOrange,
                                                    shape = RoundedCornerShape(6.dp)
                                                ) {
                                                    Text(
                                                        text = "GUIDE ${entry.guide}${if (entry.polymerizes) "P" else ""}",
                                                        color = Color.White,
                                                        fontWeight = FontWeight.ExtraBold,
                                                        fontSize = 11.sp,
                                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                                    )
                                                }
                                                if (entry.isGreenHighlight) {
                                                    Surface(
                                                        color = ErgGreen,
                                                        shape = RoundedCornerShape(6.dp)
                                                    ) {
                                                        Text(
                                                            text = "TIH • TABLE 1",
                                                            color = Color.White,
                                                            fontWeight = FontWeight.ExtraBold,
                                                            fontSize = 10.sp,
                                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                                                        )
                                                    }
                                                }
                                            }
                                            Text(
                                                text = entry.name,
                                                color = TdotText,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 14.sp
                                            )
                                            if (guideInfo != null && guideInfo.title.isNotBlank()) {
                                                Text(
                                                    text = guideInfo.title,
                                                    color = TdotTextMuted,
                                                    fontSize = 11.sp,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            if ((entry.isGreenHighlight && entry.table1PageIndex >= 0) || t3Page >= 0) {
                                                Row(
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                    modifier = Modifier.padding(top = 2.dp)
                                                ) {
                                                    if (entry.isGreenHighlight && entry.table1PageIndex >= 0) {
                                                        OutlinedButton(
                                                            onClick = {
                                                                viewerPageIndex = entry.table1PageIndex
                                                                viewerTitle = "Table 1 • UN ${entry.id}"
                                                                viewerTable1Page = -1
                                                                viewerTable3Page = t3Page
                                                            },
                                                            border = BorderStroke(1.dp, TdotGreen),
                                                            shape = RoundedCornerShape(8.dp),
                                                            modifier = Modifier.height(34.dp)
                                                        ) {
                                                            Text(
                                                                "Table 1 (Evacuation)",
                                                                color = TdotGreen,
                                                                fontWeight = FontWeight.Bold,
                                                                fontSize = 11.sp
                                                            )
                                                        }
                                                    }
                                                    if (t3Page >= 0) {
                                                        OutlinedButton(
                                                            onClick = {
                                                                viewerPageIndex = t3Page
                                                                viewerTitle = "Table 3 • UN ${entry.id}"
                                                                viewerTable1Page = entry.table1PageIndex
                                                                viewerTable3Page = -1
                                                            },
                                                            border = BorderStroke(1.dp, TdotAmber),
                                                            shape = RoundedCornerShape(8.dp),
                                                            modifier = Modifier.height(34.dp)
                                                        ) {
                                                            Text(
                                                                "Table 3 (Large Spill)",
                                                                color = TdotAmber,
                                                                fontWeight = FontWeight.Bold,
                                                                fontSize = 11.sp
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        else -> {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(ErgRepository.quickCharts) { chart ->
                                    Surface(
                                        color = TdotCard,
                                        border = BorderStroke(1.dp, TdotBorder),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                viewerPageIndex = chart.pageIndex
                                                viewerTitle = chart.label
                                                viewerTable1Page = -1
                                                viewerTable3Page = -1
                                            }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(14.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = chart.label,
                                                    color = TdotAmber,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    fontSize = 15.sp
                                                )
                                                Text(
                                                    text = chart.subtitle,
                                                    color = TdotTextMuted,
                                                    fontSize = 12.sp
                                                )
                                            }
                                            Text(
                                                text = "p. ${(chart.pageIndex - 1).coerceAtLeast(1)} →",
                                                color = TdotText,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 12.sp
                                            )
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
private fun ErgPdfViewerPane(
    initialPageIndex: Int,
    title: String,
    table1PageIndex: Int,
    table3PageIndex: Int,
    onBack: () -> Unit,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    var pdfRenderer by remember { mutableStateOf<PdfRenderer?>(null) }
    var pfd by remember { mutableStateOf<ParcelFileDescriptor?>(null) }
    var pageCount by remember { mutableIntStateOf(0) }
    var currentPage by rememberSaveable(initialPageIndex) { mutableIntStateOf(initialPageIndex) }
    var bitmap by remember { mutableStateOf<Bitmap?>(null) }
    var loadError by remember { mutableStateOf<String?>(null) }

    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    var manualRotationOffset by rememberSaveable(currentPage) { mutableIntStateOf(0) }
    val autoRotation = if (isLandscape && isSidewaysErgTablePage(currentPage)) 90 else 0
    val totalRotationDeg = (autoRotation + manualRotationOffset) % 360

    var scale by remember(currentPage, totalRotationDeg) { mutableFloatStateOf(1f) }
    var offsetX by remember(currentPage, totalRotationDeg) { mutableFloatStateOf(0f) }
    var offsetY by remember(currentPage, totalRotationDeg) { mutableFloatStateOf(0f) }

    LaunchedEffect(Unit) {
        try {
            val file = ErgRepository.ensurePdfFile(context)
            val descriptor = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
            val renderer = PdfRenderer(descriptor)
            pfd = descriptor
            pdfRenderer = renderer
            pageCount = renderer.pageCount
        } catch (e: Exception) {
            loadError = e.message ?: "Unable to open ERG 2024 PDF"
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { pdfRenderer?.close() }
            runCatching { pfd?.close() }
        }
    }

    LaunchedEffect(pdfRenderer, currentPage, totalRotationDeg) {
        val renderer = pdfRenderer ?: return@LaunchedEffect
        val safeIdx = currentPage.coerceIn(0, (renderer.pageCount - 1).coerceAtLeast(0))
        val rendered = withContext(Dispatchers.IO) {
            runCatching {
                renderer.openPage(safeIdx).use { page ->
                    val factor = 3.0f
                    val w = (page.width * factor).toInt().coerceAtMost(2200)
                    val h = (page.height * factor).toInt().coerceAtMost(2800)
                    val rawBmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                    rawBmp.eraseColor(AndroidColor.WHITE)
                    page.render(rawBmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    if (totalRotationDeg != 0) {
                        val matrix = Matrix().apply { postRotate(totalRotationDeg.toFloat()) }
                        val rotated = Bitmap.createBitmap(rawBmp, 0, 0, rawBmp.width, rawBmp.height, matrix, true)
                        if (rotated != rawBmp) rawBmp.recycle()
                        rotated
                    } else {
                        rawBmp
                    }
                }
            }.getOrNull()
        }
        if (rendered != null) bitmap = rendered
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Viewer top bar (compact in landscape so tables get maximum vertical room)
        Surface(color = TdotCard, border = BorderStroke(1.dp, TdotBorder)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = if (isLandscape) 2.dp else 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.size(if (isLandscape) 36.dp else 44.dp)
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = TdotAmber)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        color = TdotText,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = if (isLandscape) 13.sp else 14.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!isLandscape) {
                        Text(
                            text = if (pageCount > 0) "PDF p. ${currentPage + 1} / $pageCount • Pinch to zoom" else "Opening PDF…",
                            color = TdotTextMuted,
                            fontSize = 11.sp
                        )
                    }
                }
                if (table1PageIndex >= 0 && currentPage != table1PageIndex) {
                    Button(
                        onClick = { currentPage = table1PageIndex },
                        colors = ButtonDefaults.buttonColors(containerColor = ErgGreen, contentColor = Color.White),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.height(if (isLandscape) 30.dp else 34.dp)
                    ) {
                        Text("Table 1", fontWeight = FontWeight.ExtraBold, fontSize = 11.sp)
                    }
                    Spacer(Modifier.width(4.dp))
                }
                if (table3PageIndex >= 0 && currentPage != table3PageIndex) {
                    Button(
                        onClick = { currentPage = table3PageIndex },
                        colors = ButtonDefaults.buttonColors(containerColor = TdotAmber, contentColor = Color(0xFF0B1120)),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.height(if (isLandscape) 30.dp else 34.dp)
                    ) {
                        Text("Table 3", fontWeight = FontWeight.ExtraBold, fontSize = 11.sp)
                    }
                    Spacer(Modifier.width(4.dp))
                }
                IconButton(
                    onClick = { manualRotationOffset = (manualRotationOffset + 90) % 360 },
                    modifier = Modifier.size(if (isLandscape) 36.dp else 44.dp)
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.RotateRight,
                        contentDescription = "Rotate page 90°",
                        tint = if (totalRotationDeg != 0) TdotAmber else TdotText
                    )
                }
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.size(if (isLandscape) 36.dp else 44.dp)
                ) {
                    Icon(Icons.Default.Close, contentDescription = "Close", tint = TdotText)
                }
            }
        }

        val fillWidthMode = isLandscape && totalRotationDeg % 180 != 0

        // Pinch-to-zoom page canvas (in landscape rotated table mode, fill full width & scroll vertically!)
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(Color(0xFF0F172A))
                .clipToBounds()
                .pointerInput(currentPage, totalRotationDeg) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        val newScale = (scale * zoom).coerceIn(1f, 4f)
                        scale = newScale
                        if (newScale > 1f) {
                            offsetX += pan.x
                            offsetY += pan.y
                        } else {
                            offsetX = 0f
                            offsetY = 0f
                        }
                    }
                },
            contentAlignment = if (fillWidthMode) Alignment.TopCenter else Alignment.Center
        ) {
            when {
                loadError != null -> Text(loadError!!, color = TdotRed, fontSize = 14.sp)
                bitmap == null -> CircularProgressIndicator(color = ErgOrange)
                fillWidthMode -> Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState(), enabled = scale <= 1.05f)
                ) {
                    Image(
                        bitmap = bitmap!!.asImageBitmap(),
                        contentDescription = title,
                        contentScale = ContentScale.FillWidth,
                        modifier = Modifier
                            .fillMaxWidth()
                            .graphicsLayer(
                                scaleX = scale,
                                scaleY = scale,
                                translationX = offsetX,
                                translationY = offsetY
                            )
                    )
                }
                else -> Image(
                    bitmap = bitmap!!.asImageBitmap(),
                    contentDescription = title,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer(
                            scaleX = scale,
                            scaleY = scale,
                            translationX = offsetX,
                            translationY = offsetY
                        )
                )
            }
        }

        // Bottom Prev / Next page bar
        Surface(color = TdotCard, border = BorderStroke(1.dp, TdotBorder)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = if (isLandscape) 4.dp else 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = { if (currentPage > 0) currentPage-- },
                    enabled = currentPage > 0,
                    border = BorderStroke(1.dp, TdotBorder),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.height(if (isLandscape) 34.dp else 40.dp)
                ) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = null, tint = TdotText)
                    Text("Prev", color = TdotText, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
                Text(
                    text = if (scale > 1.05f) "Zoom ${(scale * 100).toInt()}%" else "Printed p. ${(currentPage - 1).coerceAtLeast(1)} • PDF ${currentPage + 1}/$pageCount",
                    color = TdotAmber,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp
                )
                OutlinedButton(
                    onClick = { if (currentPage < pageCount - 1) currentPage++ },
                    enabled = pageCount > 0 && currentPage < pageCount - 1,
                    border = BorderStroke(1.dp, TdotBorder),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.height(if (isLandscape) 34.dp else 40.dp)
                ) {
                    Text("Next", color = TdotText, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = TdotText)
                }
            }
        }
    }
}

private fun isSidewaysErgTablePage(pageIndex: Int): Boolean {
    // Official DOT ERG 2024 PDF prints Table 1 (0-based 291..334) and Table 3 (342..344) sideways.
    return pageIndex in 291..334 || pageIndex in 342..344
}

private suspend fun scanFourDigitUnId(file: File): String? = withContext(Dispatchers.IO) {
    val bmp = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val src = ImageDecoder.createSource(file)
            ImageDecoder.decodeBitmap(src) { decoder, info, _ ->
                val largest = max(info.size.width, info.size.height)
                if (largest > 1600) {
                    val s = 1600f / largest.toFloat()
                    decoder.setTargetSize(
                        (info.size.width * s).toInt().coerceAtLeast(1),
                        (info.size.height * s).toInt().coerceAtLeast(1)
                    )
                }
                decoder.isMutableRequired = true
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            }
        } else {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, bounds)
            var sample = 1
            while (max(bounds.outWidth / sample, bounds.outHeight / sample) > 1600) sample *= 2
            BitmapFactory.decodeFile(file.absolutePath, BitmapFactory.Options().apply { inSampleSize = sample })
        }
    }.getOrNull() ?: return@withContext null

    try {
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        val result = recognizer.process(InputImage.fromBitmap(bmp, 0)).await()
        val unRegex = Regex("\\b(?:UN|NA)?\\s*(\\d{4})\\b")
        result.textBlocks.flatMap { it.lines }.forEach { line ->
            val m = unRegex.find(line.text.uppercase())
            if (m != null) return@withContext m.groupValues[1]
        }
        null
    } catch (_: Exception) {
        null
    } finally {
        bmp.recycle()
    }
}
