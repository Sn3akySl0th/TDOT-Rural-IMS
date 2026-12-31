package com.tdot.incidentassist.ui

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tdot.incidentassist.data.FieldToolsStore
import com.tdot.incidentassist.data.StopLogEntity
import com.tdot.incidentassist.data.TaggedVehicleEntity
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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun LogScreen(
    logs: List<StopLogEntity>,
    taggedVehicles: List<TaggedVehicleEntity> = emptyList(),
    vm: IncidentViewModel,
    onEditStop: (StopLogEntity) -> Unit
) {
    val context = LocalContext.current
    val fieldStore = remember(context) { FieldToolsStore(context) }
    val dateFmt = remember { SimpleDateFormat("MMM d, h:mm a", Locale.US) }
    val dayFmt = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US) }
    var showTools by rememberSaveable { mutableStateOf(false) }
    var showTaggedTab by remember { mutableStateOf(false) }
    var showClosedTagged by remember { mutableStateOf(false) }
    var showHandoffDialog by remember { mutableStateOf(false) }
    var handoffNotes by remember { mutableStateOf("") }

    if (showTools) {
        FieldToolsDialog(onDismiss = { showTools = false })
    }

    val nowMs = System.currentTimeMillis()
    val todayKey = dayFmt.format(Date(nowMs))
    val todayStops = logs.filter { dayFmt.format(Date(it.createdAtMillis)) == todayKey }
    val todaySeconds = todayStops.sumOf { it.durationSeconds }
    val activeTagged = taggedVehicles.filter { it.isActive }
    val overdueTaggedCount = activeTagged.count {
        it.status == TaggedVehicleEntity.STATUS_TAGGED &&
            (nowMs - it.taggedAtMillis) >= TaggedVehicleEntity.TOW_LIMIT_HOURS * 3_600_000L
    }
    val visibleTagged = if (showClosedTagged) taggedVehicles else activeTagged

    if (showHandoffDialog) {
        AlertDialog(
            onDismissRequest = { showHandoffDialog = false },
            containerColor = TdotNavy,
            title = {
                Text("Digital Shift Handoff", color = TdotAmber, fontWeight = FontWeight.ExtraBold)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Generates a summary for the incoming operator including active tagged vehicles (${activeTagged.size}), truck info, shift mileage, and your notes.",
                        color = TdotTextMuted,
                        fontSize = 12.sp
                    )
                    OutlinedTextField(
                        value = handoffNotes,
                        onValueChange = { handoffNotes = it },
                        label = { Text("Fuel, supplies low, hazards, notes") },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val doc = buildShiftHandoff(fieldStore, activeTagged, todayStops, handoffNotes, dateFmt, nowMs)
                        shareText(context, "TDOT Rural HELP — Shift Handoff", doc)
                        showHandoffDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = TdotAmber, contentColor = Color(0xFF0B1120))
                ) {
                    Text("Share Handoff", fontWeight = FontWeight.ExtraBold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        val doc = buildShiftHandoff(fieldStore, activeTagged, todayStops, handoffNotes, dateFmt, nowMs)
                        copyToClipboard(context, "Shift handoff", doc)
                        showHandoffDialog = false
                    }
                ) {
                    Text("Copy", color = TdotBlue, fontWeight = FontWeight.Bold)
                }
            }
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(
                            text = "STOP LOG (${logs.size})",
                            color = TdotAmber,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 16.sp,
                            maxLines = 1
                        )
                        Text(
                            text = "Today: ${todayStops.size} stops • ${ScriptBuilder.formatDuration(todaySeconds)} on scene",
                            color = TdotTextMuted,
                            fontSize = 12.sp,
                            maxLines = 1
                        )
                    }
                    OutlinedButton(
                        onClick = { showTools = true },
                        border = BorderStroke(1.dp, TdotAmber),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.height(36.dp)
                    ) {
                        Icon(Icons.Default.Build, contentDescription = null, modifier = Modifier.size(15.dp), tint = TdotAmber)
                        Spacer(Modifier.width(4.dp))
                        Text("Field Tools", color = TdotAmber, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                }

                // Segmented view toggle: Stop Log vs Tagged Vehicles
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        onClick = { showTaggedTab = false },
                        modifier = Modifier.weight(1f).height(40.dp),
                        shape = RoundedCornerShape(8.dp),
                        color = if (!showTaggedTab) TdotAmber else TdotCard,
                        border = BorderStroke(1.dp, if (!showTaggedTab) TdotAmber else TdotBorder)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxSize(),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Stop Log (${logs.size})",
                                color = if (!showTaggedTab) Color(0xFF0B1120) else TdotText,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 13.sp
                            )
                        }
                    }
                    Surface(
                        onClick = { showTaggedTab = true },
                        modifier = Modifier.weight(1f).height(40.dp),
                        shape = RoundedCornerShape(8.dp),
                        color = if (showTaggedTab) TdotAmber else TdotCard,
                        border = BorderStroke(1.dp, if (showTaggedTab) TdotAmber else if (overdueTaggedCount > 0) TdotRed else TdotBorder)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxSize(),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val badge = if (overdueTaggedCount > 0) " ⚠$overdueTaggedCount" else ""
                            Text(
                                text = "Tagged (${activeTagged.size})$badge",
                                color = if (showTaggedTab) Color(0xFF0B1120) else if (overdueTaggedCount > 0) TdotRed else TdotText,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 13.sp
                            )
                        }
                    }
                }

                if (!showTaggedTab && (logs.isNotEmpty() || activeTagged.isNotEmpty())) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                shareText(
                                    context,
                                    "TDOT Rural IMS End-of-Shift Report",
                                    buildShiftSummary(logs, activeTagged, fieldStore, dateFmt, nowMs)
                                )
                            },
                            modifier = Modifier.weight(1f).height(40.dp),
                            border = BorderStroke(1.dp, TdotBlue),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text("Report", color = TdotBlue, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                        OutlinedButton(
                            onClick = { showHandoffDialog = true },
                            modifier = Modifier.weight(1f).height(40.dp),
                            border = BorderStroke(1.dp, TdotAmber),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text("Handoff", color = TdotAmber, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                        OutlinedButton(
                            onClick = { shareText(context, "TDOT Rural IMS CSV", buildStopsCsv(logs, dateFmt)) },
                            modifier = Modifier.weight(1f).height(40.dp),
                            border = BorderStroke(1.dp, TdotGreen),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(14.dp), tint = TdotGreen)
                            Spacer(Modifier.width(3.dp))
                            Text("CSV", color = TdotGreen, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    }
                }

                if (showTaggedTab) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (overdueTaggedCount > 0) "$overdueTaggedCount overdue (>48h)" else "${activeTagged.size} active tagged",
                            color = if (overdueTaggedCount > 0) TdotRed else TdotTextMuted,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                        FilterChip(
                            selected = showClosedTagged,
                            onClick = { showClosedTagged = !showClosedTagged },
                            label = {
                                Text("Show history", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        )
                    }
                }

                if (!showTaggedTab && activeTagged.isNotEmpty()) {
                    val hasOverdue = overdueTaggedCount > 0
                    Surface(
                        onClick = { showTaggedTab = true },
                        color = if (hasOverdue) TdotRed.copy(alpha = 0.16f) else TdotAmber.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, if (hasOverdue) TdotRed else TdotAmber),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = if (hasOverdue) {
                                "⚠ $overdueTaggedCount tagged vehicle(s) OVERDUE (>48 hrs) • Tap to manage"
                            } else {
                                "Tagged vehicles: ${activeTagged.size} active • Tap to manage"
                            },
                            color = if (hasOverdue) TdotRed else TdotAmber,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }
            }
        }

        if (showTaggedTab) {
            if (visibleTagged.isEmpty()) {
                item {
                    Surface(
                        color = TdotCard,
                        border = BorderStroke(1.dp, TdotBorder),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = if (showClosedTagged) {
                                "No tagged vehicle records yet."
                            } else {
                                "No active tagged vehicles. Save a stop with outcome \"Tagged as abandoned\" to start tracking the 48-hour clock."
                            },
                            color = TdotTextMuted,
                            fontSize = 14.sp,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            }

            items(visibleTagged, key = { "tagged_${it.id}" }) { tv ->
                val statusLabel = taggedVehicleStatusLabel(tv, nowMs)
                val statusColor = taggedVehicleStatusColor(tv, nowMs)
                val countdown = formatTaggedCountdown(tv, nowMs)
                val vehicleLine = listOf(tv.vehicleColor, tv.vehicleMake, tv.vehicleModel)
                    .filter { it.isNotBlank() }.joinToString(" ").ifBlank { "Vehicle details not entered" }

                Surface(
                    color = TdotCard,
                    border = BorderStroke(1.5.dp, if (tv.isActive) statusColor.copy(alpha = 0.7f) else TdotBorder),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${tv.route} ${tv.direction} • MM ${tv.mileMarker.ifBlank { "?" }}",
                                    color = TdotAmber,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 16.sp
                                )
                                Text(
                                    text = "$vehicleLine${if (tv.plateNumber.isNotBlank()) " • ${tv.plateNumber}" else ""}",
                                    color = TdotText,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            Surface(
                                color = statusColor.copy(alpha = 0.16f),
                                border = BorderStroke(1.dp, statusColor),
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    text = statusLabel,
                                    color = statusColor,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                )
                            }
                        }

                        Text(
                            text = "Tagged: ${dateFmt.format(Date(tv.taggedAtMillis))} • $countdown",
                            color = if (tv.isActive) statusColor else TdotTextMuted,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )

                        if (tv.recheckCount > 0 || tv.lastCheckedAtMillis != null) {
                            val checkedStr = tv.lastCheckedAtMillis?.let { dateFmt.format(Date(it)) } ?: "—"
                            Text(
                                text = "Rechecks: ${tv.recheckCount} • Last checked: $checkedStr",
                                color = TdotTextMuted,
                                fontSize = 12.sp
                            )
                        }

                        HorizontalDivider(color = TdotBorder)

                        if (tv.isActive) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { vm.markTaggedStillPresent(tv) },
                                    modifier = Modifier.weight(1f).height(38.dp),
                                    border = BorderStroke(1.dp, TdotAmber),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text("Still Here", color = TdotAmber, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                                OutlinedButton(
                                    onClick = { vm.markTaggedTowRequested(tv) },
                                    modifier = Modifier.weight(1f).height(38.dp),
                                    border = BorderStroke(1.dp, TdotBlue),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text("Tow Req", color = TdotBlue, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                                OutlinedButton(
                                    onClick = { vm.markTaggedRemoved(tv) },
                                    modifier = Modifier.weight(1f).height(38.dp),
                                    border = BorderStroke(1.dp, TdotGreen),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text("Gone", color = TdotGreen, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                TextButton(onClick = { vm.markTaggedClosed(tv) }) {
                                    Text("Close record", color = TdotTextMuted, fontSize = 12.sp)
                                }
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TextButton(onClick = { vm.reopenTaggedVehicle(tv) }) {
                                    Text("Reopen", color = TdotAmber, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                                IconButton(onClick = { vm.deleteTaggedVehicle(tv) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete", tint = TdotRed)
                                }
                            }
                        }
                    }
                }
            }
        } else {

        if (logs.isEmpty()) {
            item {
                Surface(
                    color = TdotCard,
                    border = BorderStroke(1.dp, TdotBorder),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "No stops saved yet. Complete a stop and tap \"SAVE STOP TO LOG\" in Stage 3.",
                        color = TdotTextMuted,
                        fontSize = 15.sp,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        }

        items(logs, key = { it.id }) { entry ->
            Surface(
                color = TdotCard,
                border = BorderStroke(1.5.dp, TdotBorder),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "#${entry.id} • ${entry.route} ${entry.direction} MM ${entry.mileMarker.ifBlank { "?" }}",
                                color = TdotAmber,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 16.sp
                            )
                            Text(
                                text = "${dateFmt.format(Date(entry.createdAtMillis))} • ${ScriptBuilder.formatDuration(entry.durationSeconds)}",
                                color = TdotTextMuted,
                                fontSize = 13.sp
                            )
                        }
                        IconButton(onClick = { onEditStop(entry) }) {
                            Icon(Icons.Default.Edit, contentDescription = "Edit", tint = TdotBlue)
                        }
                        IconButton(onClick = { vm.deleteLogEntry(entry) }) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete", tint = TdotRed)
                        }
                    }

                    HorizontalDivider(color = TdotBorder)

                    if (isTaggedAbandoned(entry)) {
                        val hrs = hoursSince(entry.createdAtMillis)
                        val overdue = hrs >= 48
                        Surface(
                            color = if (overdue) TdotRed.copy(alpha = 0.18f) else TdotAmber.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, if (overdue) TdotRed else TdotAmber),
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = if (overdue) {
                                    "OVERDUE TOW • Tagged ${hrs}h ago (>48h limit)"
                                } else {
                                    "TAGGED • ${hrs}h ago (${48 - hrs}h left to tow)"
                                },
                                color = if (overdue) TdotRed else TdotAmber,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 12.sp,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    val hasTimes = entry.dispatchTime.isNotBlank() ||
                        entry.arrivalTime.isNotBlank() ||
                        entry.sceneUpdateTime.isNotBlank() ||
                        entry.clearTime.isNotBlank()
                    if (hasTimes) {
                        val timesSummary = formatCallInTimesSummary(
                            entry.dispatchTime,
                            entry.arrivalTime,
                            entry.sceneUpdateTime,
                            entry.clearTime,
                            entry.durationSeconds
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = timesSummary,
                                color = TdotBlue,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = { copyToClipboard(context, "Call-in times", timesSummary) }) {
                                Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(14.dp), tint = TdotBlue)
                                Spacer(Modifier.width(4.dp))
                                Text("Copy", color = TdotBlue, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    ScriptLogRow("ARRIVAL", entry.arrivalScript) {
                        copyToClipboard(context, "Arrival script", entry.arrivalScript)
                    }
                    ScriptLogRow("SCENE UPDATE", entry.sceneScript) {
                        copyToClipboard(context, "Scene script", entry.sceneScript)
                    }
                    ScriptLogRow("CLOSING", entry.closingScript) {
                        copyToClipboard(context, "Closing script", entry.closingScript)
                    }

                    if (entry.latitude != null && entry.longitude != null) {
                        Text(
                            text = String.format(Locale.US, "On map: %.5f, %.5f", entry.latitude, entry.longitude),
                            color = TdotGreen,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    } else {
                        OutlinedButton(
                            onClick = { vm.putLogEntryOnMap(entry) },
                            modifier = Modifier.fillMaxWidth().height(44.dp),
                            border = BorderStroke(1.dp, TdotBlue),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = TdotBlue)
                        ) {
                            Icon(Icons.Default.LocationOn, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Put on map", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        } // end else (!showTaggedTab)

        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
private fun ScriptLogRow(label: String, script: String, onCopy: () -> Unit) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(label, color = TdotTextMuted, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
            TextButton(onClick = onCopy) {
                Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(14.dp), tint = TdotAmber)
                Spacer(Modifier.width(4.dp))
                Text("Copy", color = TdotAmber, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }
        Text(script, color = TdotText, fontSize = 14.sp, lineHeight = 19.sp)
    }
}

internal fun isTaggedAbandoned(entry: StopLogEntity): Boolean =
    entry.outcome.contains("tagged", ignoreCase = true) &&
        entry.outcome.contains("abandoned", ignoreCase = true)

internal fun hoursSince(millis: Long): Long =
    ((System.currentTimeMillis() - millis) / 3_600_000L).coerceAtLeast(0L)

internal fun taggedVehicleStatusLabel(tv: TaggedVehicleEntity, nowMs: Long = System.currentTimeMillis()): String {
    return when (tv.status) {
        TaggedVehicleEntity.STATUS_TOW_REQUESTED -> "Tow Requested"
        TaggedVehicleEntity.STATUS_REMOVED -> "Removed"
        TaggedVehicleEntity.STATUS_CLOSED -> "Closed"
        else -> {
            val hrs = ((nowMs - tv.taggedAtMillis) / 3_600_000L).coerceAtLeast(0L)
            when {
                hrs >= TaggedVehicleEntity.TOW_LIMIT_HOURS -> "OVERDUE"
                hrs >= 42L -> "Due Soon"
                hrs >= 24L -> "Follow-Up"
                else -> "Newly Tagged"
            }
        }
    }
}

private fun taggedVehicleStatusColor(tv: TaggedVehicleEntity, nowMs: Long): Color {
    return when (tv.status) {
        TaggedVehicleEntity.STATUS_TOW_REQUESTED -> TdotBlue
        TaggedVehicleEntity.STATUS_REMOVED, TaggedVehicleEntity.STATUS_CLOSED -> TdotTextMuted
        else -> {
            val hrs = ((nowMs - tv.taggedAtMillis) / 3_600_000L).coerceAtLeast(0L)
            when {
                hrs >= TaggedVehicleEntity.TOW_LIMIT_HOURS -> TdotRed
                hrs >= 42L -> Color(0xFFFB923C)
                hrs >= 24L -> TdotAmber
                else -> TdotGreen
            }
        }
    }
}

internal fun formatTaggedCountdown(tv: TaggedVehicleEntity, nowMs: Long = System.currentTimeMillis()): String {
    if (!tv.isActive) return tv.status.lowercase().replaceFirstChar { it.uppercase() }
    val limitMs = TaggedVehicleEntity.TOW_LIMIT_HOURS * 3_600_000L
    val elapsedMs = (nowMs - tv.taggedAtMillis).coerceAtLeast(0L)
    val diffMs = limitMs - elapsedMs
    val absMin = kotlin.math.abs(diffMs) / 60_000L
    val hrs = absMin / 60L
    val mins = absMin % 60L
    return if (diffMs >= 0L) {
        "${hrs}h ${mins}m left"
    } else {
        "OVERDUE by ${hrs}h ${mins}m"
    }
}

private fun shareText(context: Context, subject: String, body: String) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, subject)
        putExtra(Intent.EXTRA_TEXT, body)
    }
    context.startActivity(Intent.createChooser(intent, subject))
}

private fun buildShiftSummary(
    logs: List<StopLogEntity>,
    activeTagged: List<TaggedVehicleEntity>,
    fieldStore: FieldToolsStore,
    dateFmt: SimpleDateFormat,
    nowMs: Long
): String = buildString {
    val totalSec = logs.sumOf { it.durationSeconds }
    val avgSec = if (logs.isNotEmpty()) totalSec / logs.size else 0L
    val driver = fieldStore.getDriverName().ifBlank { "—" }
    val truck = fieldStore.getTruckNumber().ifBlank { "—" }
    val route = fieldStore.getShiftRoute().ifBlank { "—" }
    val miles = fieldStore.getGpsMilesDriven()

    appendLine("TDOT RURAL HELP — END OF SHIFT REPORT")
    appendLine("========================================")
    appendLine("Generated:  ${dateFmt.format(Date(nowMs))}")
    appendLine("Operator:   $driver")
    appendLine("Truck:      $truck")
    appendLine("Route:      $route")
    appendLine(String.format(Locale.US, "Mileage:    %.1f / 250 mi", miles))
    appendLine()
    appendLine("ACTIVITY SUMMARY (${logs.size} total stops)")
    appendLine("  Disabled Vehicles: ${logs.count { it.sceneType.equals("Disabled vehicle", ignoreCase = true) }}")
    appendLine("  Flat Tires:        ${logs.count { it.sceneType.equals("Flat tire", ignoreCase = true) }}")
    appendLine("  Fuel Assists:      ${logs.count { it.sceneType.equals("Out of fuel", ignoreCase = true) }}")
    appendLine("  Jump Starts:       ${logs.count { it.sceneType.equals("Jump start", ignoreCase = true) }}")
    appendLine("  Debris Removals:   ${logs.count { it.sceneType.equals("Debris in roadway", ignoreCase = true) }}")
    appendLine("  Crash Responses:   ${logs.count { it.sceneType.equals("Crash", ignoreCase = true) }}")
    appendLine("  Tagged Vehicles:   ${logs.count { isTaggedAbandoned(it) }}")
    appendLine()
    appendLine("TIME SUMMARY")
    appendLine("  Total On Scene:    ${ScriptBuilder.formatDuration(totalSec)}")
    appendLine("  Avg Scene Time:    ${ScriptBuilder.formatDuration(avgSec)}")
    appendLine()
    if (activeTagged.isNotEmpty()) {
        val overdue = activeTagged.count {
            it.status == TaggedVehicleEntity.STATUS_TAGGED &&
                (nowMs - it.taggedAtMillis) >= TaggedVehicleEntity.TOW_LIMIT_HOURS * 3_600_000L
        }
        appendLine("OUTSTANDING TAGGED VEHICLES (${activeTagged.size} active, $overdue overdue)")
        activeTagged.forEach { tv ->
            appendLine("  • ${tv.route} ${tv.direction} MM ${tv.mileMarker.ifBlank { "?" }} — ${taggedVehicleStatusLabel(tv, nowMs)} (${formatTaggedCountdown(tv, nowMs)})")
        }
        appendLine()
    }
    appendLine("STOP LOG DETAILS")
    appendLine("----------------------------------------")
    logs.forEach { e ->
        appendLine("#${e.id} ${e.route} ${e.direction} MM ${e.mileMarker.ifBlank { "?" }} (${dateFmt.format(Date(e.createdAtMillis))})")
        val times = formatCallInTimesSummary(e.dispatchTime, e.arrivalTime, e.sceneUpdateTime, e.clearTime, e.durationSeconds)
        appendLine("  Times: $times")
        val details = listOf(e.sceneType, e.vehicleColor, e.vehicleMake, e.vehicleModel, e.plateNumber)
            .filter { it.isNotBlank() }.joinToString(" • ")
        if (details.isNotBlank()) appendLine("  Details: $details")
        if (e.outcome.isNotBlank() || e.workDone.isNotBlank()) {
            appendLine("  Outcome: ${e.outcome} | Work: ${e.workDone}")
        }
        appendLine()
    }
}

private fun buildShiftHandoff(
    fieldStore: FieldToolsStore,
    activeTagged: List<TaggedVehicleEntity>,
    todayStops: List<StopLogEntity>,
    notes: String,
    dateFmt: SimpleDateFormat,
    nowMs: Long
): String = buildString {
    val driver = fieldStore.getDriverName().ifBlank { "—" }
    val truck = fieldStore.getTruckNumber().ifBlank { "—" }
    val route = fieldStore.getShiftRoute().ifBlank { "—" }
    val miles = fieldStore.getGpsMilesDriven()

    appendLine("TDOT RURAL HELP — DIGITAL SHIFT HANDOFF")
    appendLine("========================================")
    appendLine("Date:      ${dateFmt.format(Date(nowMs))}")
    appendLine("Outgoing:  $driver • Truck $truck • $route")
    appendLine(String.format(Locale.US, "Shift:     %d stops today • %.1f / 250 mi", todayStops.size, miles))
    appendLine()
    appendLine("ACTIVE TAGGED VEHICLES (${activeTagged.size})")
    if (activeTagged.isEmpty()) {
        appendLine("  None active.")
    } else {
        activeTagged.forEach { tv ->
            val veh = listOf(tv.vehicleColor, tv.vehicleMake, tv.vehicleModel, tv.plateNumber)
                .filter { it.isNotBlank() }.joinToString(" ")
            appendLine("  • ${tv.route} ${tv.direction} MM ${tv.mileMarker.ifBlank { "?" }} | $veh")
            appendLine("    Status: ${taggedVehicleStatusLabel(tv, nowMs)} (${formatTaggedCountdown(tv, nowMs)}) • Rechecks: ${tv.recheckCount}")
        }
    }
    if (notes.isNotBlank()) {
        appendLine()
        appendLine("NOTES FOR NEXT OPERATOR")
        appendLine(notes.trim())
    }
}

private fun csvEscape(value: String): String = "\"${value.replace("\"", "\"\"")}\""

private fun buildStopsCsv(logs: List<StopLogEntity>, dateFmt: SimpleDateFormat): String = buildString {
    appendLine("ID,Date,StopType,Route,Direction,MileMarker,Color,Make,Model,PlateState,Plate,Occupancy,Scene,Lanes,Services,Outcome,WorkDone,DispatchTime,ArrivalTime,SceneTime,ClearTime,DurationSec,Lat,Lon")
    logs.forEach { e ->
        val cols = listOf(
            e.id.toString(),
            dateFmt.format(Date(e.createdAtMillis)),
            e.stopType,
            e.route,
            e.direction,
            e.mileMarker,
            e.vehicleColor,
            e.vehicleMake,
            e.vehicleModel,
            e.plateState,
            e.plateNumber,
            e.occupancy,
            e.sceneType,
            e.lanesCsv,
            e.servicesCsv,
            e.outcome,
            e.workDone,
            e.dispatchTime,
            e.arrivalTime,
            e.sceneUpdateTime,
            e.clearTime,
            e.durationSeconds.toString(),
            e.latitude?.toString().orEmpty(),
            e.longitude?.toString().orEmpty()
        )
        appendLine(cols.joinToString(",") { csvEscape(it) })
    }
}
