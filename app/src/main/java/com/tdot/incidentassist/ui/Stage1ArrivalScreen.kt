package com.tdot.incidentassist.ui

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.FileProvider
import java.io.File
import kotlin.math.max
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.tdot.incidentassist.domain.ReferenceData
import com.tdot.incidentassist.domain.ScriptBuilder
import com.tdot.incidentassist.ui.components.BigDropdownField
import com.tdot.incidentassist.ui.components.BigDropdownWithCustom
import com.tdot.incidentassist.ui.components.fieldColors
import com.tdot.incidentassist.ui.theme.TdotAmber
import com.tdot.incidentassist.ui.theme.TdotBlue
import com.tdot.incidentassist.ui.theme.TdotBorder
import com.tdot.incidentassist.ui.theme.TdotCard
import com.tdot.incidentassist.ui.theme.TdotGreen
import com.tdot.incidentassist.ui.theme.TdotNavyLight
import com.tdot.incidentassist.ui.theme.TdotRed
import com.tdot.incidentassist.ui.theme.TdotText
import com.tdot.incidentassist.ui.theme.TdotTextMuted

@Composable
fun Stage1ArrivalScreen(
    state: IncidentUiState,
    vm: IncidentViewModel,
    onAdvanceToStage2: () -> Unit
) {
    val context = LocalContext.current

    // Location permission launcher for GPS / Mile Marker Assist
    val locationPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { granted ->
        if (granted.values.any { it }) {
            vm.fetchGpsSuggestion()
        }
    }

    var pendingPhotoPath by rememberSaveable { mutableStateOf<String?>(null) }

    // Full-resolution camera capture into app cache — analyzed at crisp resolution for plates/badges,
    // then immediately deleted from disk in finally {}.
    val cameraLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { success: Boolean ->
        val path = pendingPhotoPath
        pendingPhotoPath = null
        if (path != null) {
            val file = File(path)
            try {
                if (success && file.exists()) {
                    val bmp = decodeScaledBitmapFromFile(file, maxDimension = 1920)
                    if (bmp != null) {
                        vm.analyzeVehiclePhoto(bmp)
                    }
                }
            } finally {
                runCatching { file.delete() }
            }
        }
    }

    fun launchFullResCamera() {
        val snapDir = File(context.cacheDir, "snap").apply { mkdirs() }
        val file = File(snapDir, "snap_rear_${System.currentTimeMillis()}.jpg")
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        pendingPhotoPath = file.absolutePath
        cameraLauncher.launch(uri)
    }

    val cameraPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            launchFullResCamera()
        }
    }

    // Photo picker launcher — decoded strictly in memory, NEVER copied/saved!
    val photoPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            runCatching {
                val bmp = decodeScaledBitmapFromUri(context, uri, maxDimension = 1920)
                if (bmp != null) {
                    vm.analyzeVehiclePhoto(bmp)
                }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Stop-type toggle: "Pulled up on it" vs "Dispatched to it"
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            StopType.entries.forEach { type ->
                val selected = state.stopType == type
                Surface(
                    onClick = { vm.setStopType(type) },
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp),
                    shape = RoundedCornerShape(10.dp),
                    color = if (selected) TdotAmber else TdotCard,
                    border = BorderStroke(1.5.dp, if (selected) TdotAmber else TdotBorder)
                ) {
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = type.label,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 15.sp,
                            color = if (selected) Color(0xFF0B1120) else TdotText
                        )
                    }
                }
            }
        }

        // Quick Assist one-tap shortcuts
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = "QUICK ASSIST",
                color = TdotTextMuted,
                fontSize = 11.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 0.8.sp
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val quickPresets = listOf(
                    Triple("Flat tire", emptySet(), "Changed tire"),
                    Triple("Out of fuel", emptySet(), "Provided fuel (gas / diesel)"),
                    Triple("Jump start", emptySet(), "Jump start"),
                    Triple("Debris in roadway", emptySet(), "Removed debris"),
                    Triple("Disabled vehicle", setOf("Tow"), null),
                    Triple("Crash", setOf("THP", "EMS"), null)
                )
                quickPresets.forEach { (label, services, work) ->
                    val isSelected = state.sceneType == label
                    Surface(
                        onClick = {
                            vm.applyQuickAssist(
                                sceneLabel = label,
                                defaultServices = services,
                                defaultWorkDone = work
                            )
                        },
                        shape = RoundedCornerShape(8.dp),
                        color = if (isSelected) TdotAmber.copy(alpha = 0.22f) else TdotCard,
                        border = BorderStroke(1.dp, if (isSelected) TdotAmber else TdotBorder)
                    ) {
                        Text(
                            text = label,
                            color = if (isSelected) TdotAmber else TdotText,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                        )
                    }
                }
            }
        }

        // Critical TDOT tag rule banner
        Surface(
            color = TdotRed.copy(alpha = 0.16f),
            border = BorderStroke(1.5.dp, TdotRed),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.Warning, contentDescription = null, tint = TdotRed, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(10.dp))
                Text(
                    text = "If the tag is NOT visible on arrival, obtain it and radio it in BEFORE the assist.",
                    color = TdotText,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    lineHeight = 19.sp
                )
            }
        }

        // Quick assist actions: GPS suggest + Snap the Vehicle
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = {
                    val hasFine = ContextCompat.checkSelfPermission(
                        context, Manifest.permission.ACCESS_FINE_LOCATION
                    ) == PackageManager.PERMISSION_GRANTED
                    if (hasFine) {
                        vm.fetchGpsSuggestion()
                    } else {
                        locationPermLauncher.launch(
                            arrayOf(
                                Manifest.permission.ACCESS_FINE_LOCATION,
                                Manifest.permission.ACCESS_COARSE_LOCATION
                            )
                        )
                    }
                },
                modifier = Modifier
                    .weight(1f)
                    .height(52.dp),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.5.dp, TdotBlue),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = TdotBlue)
            ) {
                if (state.isFetchingGps) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = TdotBlue)
                } else {
                    Icon(Icons.Default.MyLocation, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("GPS Suggest", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                }
            }

            OutlinedButton(
                onClick = {
                    val hasCam = ContextCompat.checkSelfPermission(
                        context, Manifest.permission.CAMERA
                    ) == PackageManager.PERMISSION_GRANTED
                    if (hasCam) launchFullResCamera()
                    else cameraPermLauncher.launch(Manifest.permission.CAMERA)
                },
                modifier = Modifier
                    .weight(1f)
                    .height(52.dp),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.5.dp, TdotAmber),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = TdotAmber)
            ) {
                if (state.isAnalyzingSnap) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = TdotAmber)
                } else {
                    Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Snap Rear", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                }
            }
        }

        TextButton(
            onClick = {
                photoPickerLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            },
            modifier = Modifier.align(Alignment.End)
        ) {
            Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp), tint = TdotTextMuted)
            Spacer(Modifier.width(6.dp))
            Text("Pick rear photo (not saved)", color = TdotTextMuted, fontSize = 13.sp)
        }

        // GPS Suggestion Card (never auto-submitted!)
        state.gpsSuggestion?.let { s ->
            Surface(
                color = TdotBlue.copy(alpha = 0.14f),
                border = BorderStroke(1.5.dp, TdotBlue),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        "GPS Suggestion — verify against the green mile marker sign",
                        color = TdotBlue,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 14.sp
                    )
                    Text(
                        "${s.routeName} • ${s.direction.ifBlank { "Direction unknown" }} • MM ${s.mileMarker}",
                        color = TdotText,
                        fontWeight = FontWeight.Bold,
                        fontSize = 17.sp
                    )
                    state.gpsConfidenceLabel?.let { conf ->
                        val accFt = state.gpsAccuracyFeet?.toInt()
                        val badgeColor = when (conf) {
                            "HIGH" -> TdotGreen
                            "MEDIUM" -> TdotAmber
                            else -> TdotRed
                        }
                        Surface(
                            color = badgeColor.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, badgeColor),
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            val accText = if (accFt != null) "±$accFt ft" else "unknown"
                            val warnSuffix = if (conf == "LOW") " — verify location!" else ""
                            Text(
                                text = "GPS $conf ($accText)$warnSuffix",
                                color = badgeColor,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                    Text(s.note, color = TdotTextMuted, fontSize = 13.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { vm.applyGpsSuggestion(s) },
                            colors = ButtonDefaults.buttonColors(containerColor = TdotBlue, contentColor = Color(0xFF0B1120)),
                            modifier = Modifier.weight(1f).height(46.dp)
                        ) {
                            Text("Use suggestion", fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = { vm.dismissGpsSuggestion() },
                            modifier = Modifier.height(46.dp)
                        ) {
                            Text("Dismiss")
                        }
                    }
                }
            }
        }

        state.gpsError?.let { err ->
            Surface(
                color = TdotCard,
                border = BorderStroke(1.dp, TdotRed),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(err, color = TdotRed, fontSize = 14.sp, modifier = Modifier.padding(10.dp))
            }
        }

        // Snap Vehicle ML Kit plate confirmation box — ONLY enters script after tapping "Plate matches — use it."
        state.snapSuggestion?.let { snap ->
            Surface(
                color = TdotCard,
                border = BorderStroke(1.5.dp, TdotAmber),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Snap Results (photo discarded, not saved)",
                        color = TdotAmber,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                    Text(snap.rawNotes, color = TdotTextMuted, fontSize = 13.sp)
                    if (!snap.detectedPlate.isNullOrBlank()) {
                        Surface(
                            color = TdotNavyLight,
                            border = BorderStroke(2.dp, TdotAmber),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text("READ LICENSE PLATE", color = TdotTextMuted, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                Text(
                                    text = snap.detectedPlate,
                                    color = TdotAmber,
                                    fontSize = 30.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = 3.sp
                                )
                                Text(
                                    text = ScriptBuilder.toPhoneticPlate(snap.detectedPlate),
                                    color = TdotText,
                                    fontSize = 14.sp
                                )
                                Spacer(Modifier.height(10.dp))
                                Button(
                                    onClick = { vm.confirmDetectedPlate() },
                                    modifier = Modifier.fillMaxWidth().height(50.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = TdotGreen, contentColor = Color(0xFF052E16))
                                ) {
                                    Icon(Icons.Default.CheckCircle, contentDescription = null)
                                    Spacer(Modifier.width(8.dp))
                                    Text("Plate matches — use it.", fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
                                }
                                TextButton(onClick = { vm.dismissDetectedPlate() }) {
                                    Text("Ignore plate", color = TdotTextMuted)
                                }
                            }
                        }
                    }
                }
            }
        }

        // ====== EXACT 9-FIELD ORDER FOR STAGE 1 ======

        // 1. Route
        BigDropdownField(
            label = "1. Route",
            selectedValue = state.route,
            options = ReferenceData.routes,
            onSelected = vm::setRoute
        )

        // 2. Direction
        BigDropdownField(
            label = "2. Direction",
            selectedValue = state.direction,
            options = ReferenceData.directions,
            onSelected = vm::setDirection
        )

        // 3. Mile marker (decimals allowed)
        OutlinedTextField(
            value = state.mileMarker,
            onValueChange = vm::setMileMarker,
            label = { Text("3. Mile marker", fontWeight = FontWeight.SemiBold) },
            placeholder = { Text("e.g. 33.5", color = TdotTextMuted) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            colors = fieldColors(),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 58.dp),
            singleLine = true
        )

        // 4. Vehicle color
        BigDropdownWithCustom(
            label = "4. Vehicle color",
            selectedOption = state.selectedColorOption,
            customValue = state.customColor,
            customOptionLabel = ReferenceData.CUSTOM_COLOR_OPTION,
            options = state.availableColors,
            onOptionSelected = vm::setColorOption,
            onCustomValueChanged = vm::setCustomColor,
            customPlaceholder = "e.g. Champagne, Teal",
            onSaveCustomOption = vm::saveCustomColorOption
        )

        // 5. Vehicle make (changing make clears model)
        BigDropdownWithCustom(
            label = "5. Vehicle make",
            selectedOption = state.selectedMakeOption,
            customValue = state.customMake,
            customOptionLabel = ReferenceData.OTHER_MAKE_OPTION,
            options = state.availableMakes,
            onOptionSelected = vm::setMakeOption,
            onCustomValueChanged = vm::setCustomMake,
            customPlaceholder = "e.g. Mack, Volvo, Isuzu",
            onSaveCustomOption = vm::saveCustomMakeOption
        )

        // 6. Vehicle model (depends on selected make)
        BigDropdownWithCustom(
            label = "6. Vehicle model",
            selectedOption = state.selectedModelOption,
            customValue = state.customModel,
            customOptionLabel = ReferenceData.CUSTOM_MODEL_OPTION,
            options = state.availableModels,
            onOptionSelected = vm::setModelOption,
            onCustomValueChanged = vm::setCustomModel,
            customPlaceholder = if (state.snapBodyTypeNote != null) "e.g. ${state.snapBodyTypeNote}" else "Type model",
            onSaveCustomOption = vm::saveCustomModelOption
        )

        // 7. License plate state (50 US states + DC)
        BigDropdownField(
            label = "7. License plate state",
            selectedValue = state.plateStateDisplay,
            options = ReferenceData.states.map { it.display },
            onSelected = vm::setPlateState
        )

        // 8. License plate number
        OutlinedTextField(
            value = state.plateNumber,
            onValueChange = vm::setPlateNumber,
            label = { Text("8. License plate number", fontWeight = FontWeight.SemiBold) },
            placeholder = { Text("e.g. ABC1275", color = TdotTextMuted) },
            supportingText = {
                val phonetic = ScriptBuilder.toPhoneticPlate(state.plateNumber)
                if (phonetic.isNotBlank()) {
                    Text(phonetic, color = TdotAmber, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                }
            },
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Characters,
                autoCorrectEnabled = false
            ),
            colors = fieldColors(),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 58.dp),
            singleLine = true
        )

        // 9. Occupied or Abandoned toggle
        Text("9. Occupancy", color = TdotTextMuted, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf("Occupied", "Abandoned").forEach { option ->
                val selected = state.occupancy == option
                Surface(
                    onClick = { vm.setOccupancy(option) },
                    modifier = Modifier
                        .weight(1f)
                        .height(54.dp),
                    shape = RoundedCornerShape(10.dp),
                    color = if (selected) TdotAmber else TdotCard,
                    border = BorderStroke(1.5.dp, if (selected) TdotAmber else TdotBorder)
                ) {
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = option,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 16.sp,
                            color = if (selected) Color(0xFF0B1120) else TdotText
                        )
                    }
                }
            }
        }

        // In "Dispatched to it" mode, Stage 2 scene fields move INTO Stage 1 and ride in the arrival call
        if (state.stopType == StopType.DISPATCHED) {
            HorizontalDivider(color = TdotAmber.copy(alpha = 0.5f), thickness = 1.5.dp, modifier = Modifier.padding(vertical = 4.dp))
            Text(
                "DISPATCHED SCENE DETAILS (included in arrival call)",
                color = TdotAmber,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 14.sp
            )
            SceneFieldsContent(state = state, vm = vm)
        }

        Spacer(Modifier.height(4.dp))

        // Big "Arrival called in" button — starts the on-scene timer
        Button(
            onClick = {
                vm.startArrivalTimer()
                if (state.stopType == StopType.PULLED_UP) onAdvanceToStage2()
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(60.dp),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = TdotGreen,
                contentColor = Color(0xFF052E16)
            )
        ) {
            Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(26.dp))
            Spacer(Modifier.width(8.dp))
            Text(
                text = if (state.isTimerRunning) "RESTART ARRIVAL TIMER" else "ARRIVAL CALLED IN",
                fontWeight = FontWeight.ExtraBold,
                fontSize = 17.sp
            )
        }

        Spacer(Modifier.height(24.dp))
    }
}

private fun decodeScaledBitmapFromFile(file: File, maxDimension: Int): Bitmap? {
    return runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val src = ImageDecoder.createSource(file)
            ImageDecoder.decodeBitmap(src) { decoder, info, _ ->
                val largest = max(info.size.width, info.size.height)
                if (largest > maxDimension) {
                    val scale = maxDimension.toFloat() / largest.toFloat()
                    decoder.setTargetSize(
                        (info.size.width * scale).toInt().coerceAtLeast(1),
                        (info.size.height * scale).toInt().coerceAtLeast(1)
                    )
                }
                decoder.isMutableRequired = true
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            }
        } else {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, bounds)
            var sampleSize = 1
            while (max(bounds.outWidth / sampleSize, bounds.outHeight / sampleSize) > maxDimension) {
                sampleSize *= 2
            }
            val opts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            BitmapFactory.decodeFile(file.absolutePath, opts)
        }
    }.getOrNull()
}

private fun decodeScaledBitmapFromUri(context: Context, uri: Uri, maxDimension: Int): Bitmap? {
    return runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val src = ImageDecoder.createSource(context.contentResolver, uri)
            ImageDecoder.decodeBitmap(src) { decoder, info, _ ->
                val largest = max(info.size.width, info.size.height)
                if (largest > maxDimension) {
                    val scale = maxDimension.toFloat() / largest.toFloat()
                    decoder.setTargetSize(
                        (info.size.width * scale).toInt().coerceAtLeast(1),
                        (info.size.height * scale).toInt().coerceAtLeast(1)
                    )
                }
                decoder.isMutableRequired = true
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            }
        } else {
            @Suppress("DEPRECATION")
            MediaStore.Images.Media.getBitmap(context.contentResolver, uri)
        }
    }.getOrNull()
}
