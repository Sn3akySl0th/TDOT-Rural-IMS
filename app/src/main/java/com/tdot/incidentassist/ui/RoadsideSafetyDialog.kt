package com.tdot.incidentassist.ui

import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Contrast
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.tdot.incidentassist.domain.ScriptBuilder
import com.tdot.incidentassist.ui.components.copyToClipboard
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
import java.util.Locale

@Composable
fun RoadsideSafetyDialog(
    state: IncidentUiState,
    vm: IncidentViewModel,
    onDismiss: () -> Unit,
    onClearScene: () -> Unit
) {
    val context = LocalContext.current
    var highContrast by rememberSaveable { mutableStateOf(false) }
    var showErg by rememberSaveable { mutableStateOf(false) }

    // Safety check-in interval in minutes (0 = Off)
    var checkInIntervalMin by rememberSaveable { mutableIntStateOf(10) }
    var lastCheckInMillis by rememberSaveable { mutableLongStateOf(System.currentTimeMillis()) }
    var checkInRemainingSec by remember { mutableLongStateOf(checkInIntervalMin * 60L) }
    var checkInAlertFired by rememberSaveable { mutableStateOf(false) }

    if (showErg) {
        ErgDialog(onDismiss = { showErg = false })
    }

    LaunchedEffect(checkInIntervalMin, lastCheckInMillis) {
        if (checkInIntervalMin <= 0) {
            checkInRemainingSec = 0L
            checkInAlertFired = false
            return@LaunchedEffect
        }
        while (true) {
            val totalSec = checkInIntervalMin * 60L
            val elapsedSec = ((System.currentTimeMillis() - lastCheckInMillis) / 1000L).coerceAtLeast(0L)
            val remaining = (totalSec - elapsedSec).coerceAtLeast(0L)
            checkInRemainingSec = remaining
            if (remaining == 0L && !checkInAlertFired) {
                checkInAlertFired = true
                triggerSafetyAlert(context)
            }
            delay(1000L)
        }
    }

    val bgColor = if (highContrast) Color.Black else Color(0xFF071426)
    val cardColor = if (highContrast) Color(0xFF141414) else TdotCard
    val primaryText = if (highContrast) Color.White else TdotText
    val secondaryText = if (highContrast) Color(0xFFE5E5E5) else TdotTextMuted
    val accent = if (highContrast) Color(0xFFFFD600) else TdotAmber
    val borderColor = if (highContrast) Color.White else TdotBorder

    val locationLine = buildString {
        append(state.route)
        if (state.direction.isNotBlank()) append(" ${state.direction}")
        if (state.mileMarker.isNotBlank()) append(" • MM ${state.mileMarker}")
    }

    val shareBody = remember(state.route, state.direction, state.mileMarker, state.currentLat, state.currentLon, state.sceneType, state.selectedLanes) {
        buildString {
            appendLine("TDOT Rural HELP — Roadside Safety Location")
            appendLine(locationLine)
            if (state.sceneType.isNotBlank()) appendLine("Scene: ${state.sceneType}")
            if (state.selectedLanes.isNotEmpty()) appendLine("Lanes: ${state.selectedLanes.joinToString(", ")}")
            appendLine("Time on scene: ${ScriptBuilder.formatDuration(state.elapsedSeconds)}")
            if (state.currentLat != null && state.currentLon != null) {
                appendLine(String.format(Locale.US, "GPS: %.6f, %.6f", state.currentLat, state.currentLon))
                appendLine(String.format(Locale.US, "Map: https://maps.google.com/?q=%.6f,%.6f", state.currentLat, state.currentLon))
            }
        }.trim()
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(bgColor)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Top bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.Shield, contentDescription = null, tint = accent, modifier = Modifier.size(24.dp))
                    Text(
                        text = "ROADSIDE SAFETY MODE",
                        color = accent,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 16.sp,
                        letterSpacing = 0.8.sp
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { highContrast = !highContrast }) {
                        Icon(
                            Icons.Default.Contrast,
                            contentDescription = "Toggle high contrast mode",
                            tint = if (highContrast) accent else primaryText
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Exit safety mode", tint = primaryText)
                    }
                }
            }

            // Location + Scene timer hero card
            Surface(
                color = cardColor,
                border = BorderStroke(2.dp, accent),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = locationLine,
                        color = primaryText,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 20.sp,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = ScriptBuilder.formatDuration(state.elapsedSeconds),
                        color = accent,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 46.sp
                    )
                    Text(
                        text = if (state.isTimerRunning) "TIME ON SCENE (RUNNING)" else "TIME ON SCENE (PAUSED)",
                        color = secondaryText,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    )
                    if (!state.isTimerRunning && state.arrivalCalledAtMillis == null) {
                        Spacer(Modifier.height(4.dp))
                        Button(
                            onClick = { vm.startArrivalTimer() },
                            colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color.Black),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.height(44.dp)
                        ) {
                            Text("START SCENE TIMER", fontWeight = FontWeight.ExtraBold)
                        }
                    }
                    state.gpsConfidenceLabel?.let { conf ->
                        val badgeColor = when (conf) {
                            "HIGH" -> TdotGreen
                            "MEDIUM" -> accent
                            else -> TdotRed
                        }
                        val ft = state.gpsAccuracyFeet?.toInt()?.let { "±$it ft" } ?: ""
                        Text(
                            text = "GPS Confidence: $conf $ft".trim(),
                            color = badgeColor,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // High-speed warning banner
            Surface(
                color = TdotRed.copy(alpha = if (highContrast) 0.35f else 0.18f),
                border = BorderStroke(1.5.dp, TdotRed),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Default.Warning, contentDescription = null, tint = TdotRed, modifier = Modifier.size(22.dp))
                    Column {
                        Text(
                            text = "HIGH-SPEED TRAFFIC AREA",
                            color = if (highContrast) Color.White else TdotRed,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 13.sp
                        )
                        val laneNote = if (state.selectedLanes.isNotEmpty()) {
                            "Blocked/Active: ${state.selectedLanes.joinToString(", ")}"
                        } else {
                            "Keep strobes/arrow board on • Face oncoming traffic"
                        }
                        Text(laneNote, color = primaryText, fontSize = 12.sp)
                    }
                }
            }

            // Lone worker safety check-in timer
            val checkInDue = checkInIntervalMin > 0 && checkInRemainingSec == 0L
            Surface(
                color = if (checkInDue) TdotRed.copy(alpha = 0.28f) else cardColor,
                border = BorderStroke(2.dp, if (checkInDue) TdotRed else borderColor),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "SAFETY CHECK-IN TIMER",
                            color = if (checkInDue) Color.White else accent,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 13.sp
                        )
                        if (checkInIntervalMin > 0) {
                            val mins = checkInRemainingSec / 60L
                            val secs = checkInRemainingSec % 60L
                            Text(
                                text = if (checkInDue) "CHECK-IN DUE!" else String.format(Locale.US, "%02d:%02d", mins, secs),
                                color = if (checkInDue) TdotRed else primaryText,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 16.sp
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(0, 5, 10, 15, 20).forEach { mins ->
                            val selected = checkInIntervalMin == mins
                            Surface(
                                onClick = {
                                    checkInIntervalMin = mins
                                    lastCheckInMillis = System.currentTimeMillis()
                                    checkInAlertFired = false
                                },
                                modifier = Modifier.weight(1f).height(38.dp),
                                shape = RoundedCornerShape(8.dp),
                                color = if (selected) accent else Color.Transparent,
                                border = BorderStroke(1.dp, if (selected) accent else borderColor)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxSize(),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = if (mins == 0) "Off" else "${mins}m",
                                        color = if (selected) Color.Black else primaryText,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 12.sp
                                    )
                                }
                            }
                        }
                    }

                    if (checkInIntervalMin > 0) {
                        Button(
                            onClick = {
                                lastCheckInMillis = System.currentTimeMillis()
                                checkInAlertFired = false
                            },
                            modifier = Modifier.fillMaxWidth().height(54.dp),
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (checkInDue) TdotRed else TdotGreen,
                                contentColor = Color(0xFF052E16).takeIf { !checkInDue } ?: Color.White
                            )
                        ) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(22.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (checkInDue) "I'M OK — ACKNOWLEDGE ALERT" else "I'M OK — RESET CHECK-IN",
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 15.sp
                            )
                        }
                    }
                }
            }

            // Gloved-hand action buttons
            Button(
                onClick = {
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_SUBJECT, "TDOT HELP Location — $locationLine")
                        putExtra(Intent.EXTRA_TEXT, shareBody)
                    }
                    context.startActivity(Intent.createChooser(intent, "Share Exact Location"))
                },
                modifier = Modifier.fillMaxWidth().height(58.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = TdotBlue, contentColor = Color(0xFF0B1120))
            ) {
                Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text("SHARE EXACT LOCATION", fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
            }

            OutlinedButton(
                onClick = { copyToClipboard(context, "Dispatch status", shareBody) },
                modifier = Modifier.fillMaxWidth().height(54.dp),
                border = BorderStroke(1.5.dp, accent),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Default.ContentCopy, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("COPY DISPATCH STATUS", color = accent, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
            }

            OutlinedButton(
                onClick = { showErg = true },
                modifier = Modifier.fillMaxWidth().height(54.dp),
                border = BorderStroke(1.5.dp, Color(0xFFEA580C)),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Default.Warning, contentDescription = null, tint = Color(0xFFFB923C), modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("ERG 2024 HAZMAT GUIDE", color = Color(0xFFFB923C), fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
            }

            Button(
                onClick = onClearScene,
                modifier = Modifier.fillMaxWidth().height(58.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = TdotNavy, contentColor = accent),
                border = BorderStroke(1.5.dp, accent)
            ) {
                Text("CLEAR SCENE / GO TO CLOSING", fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
            }

            Spacer(Modifier.height(12.dp))
        }
    }
}

private fun triggerSafetyAlert(context: Context) {
    runCatching {
        val tone = ToneGenerator(AudioManager.STREAM_ALARM, 90)
        tone.startTone(ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD, 600)
    }
    runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            vm?.defaultVibrator?.vibrate(
                VibrationEffect.createWaveform(longArrayOf(0, 350, 150, 350), -1)
            )
        } else {
            @Suppress("DEPRECATION")
            val vib = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            vib?.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 350, 150, 350), -1))
        }
    }
}
