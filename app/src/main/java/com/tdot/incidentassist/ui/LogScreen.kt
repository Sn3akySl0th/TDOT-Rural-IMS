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
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tdot.incidentassist.data.StopLogEntity
import com.tdot.incidentassist.domain.ScriptBuilder
import com.tdot.incidentassist.ui.components.copyToClipboard
import com.tdot.incidentassist.ui.theme.TdotAmber
import com.tdot.incidentassist.ui.theme.TdotBlue
import com.tdot.incidentassist.ui.theme.TdotBorder
import com.tdot.incidentassist.ui.theme.TdotCard
import com.tdot.incidentassist.ui.theme.TdotGreen
import com.tdot.incidentassist.ui.theme.TdotRed
import com.tdot.incidentassist.ui.theme.TdotText
import com.tdot.incidentassist.ui.theme.TdotTextMuted
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun LogScreen(
    logs: List<StopLogEntity>,
    vm: IncidentViewModel,
    onEditStop: (StopLogEntity) -> Unit
) {
    val context = LocalContext.current
    val dateFmt = remember { SimpleDateFormat("MMM d, h:mm a", Locale.US) }
    val dayFmt = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US) }
    var showTools by remember { mutableStateOf(false) }

    if (showTools) {
        FieldToolsDialog(onDismiss = { showTools = false })
    }

    val todayKey = dayFmt.format(Date())
    val todayStops = logs.filter { dayFmt.format(Date(it.createdAtMillis)) == todayKey }
    val todaySeconds = todayStops.sumOf { it.durationSeconds }
    val taggedStops = logs.filter { isTaggedAbandoned(it) }
    val overdueTaggedCount = taggedStops.count { hoursSince(it.createdAtMillis) >= 48 }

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
                    Column {
                        Text(
                            text = "STOP LOG (${logs.size})",
                            color = TdotAmber,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 16.sp
                        )
                        Text(
                            text = "Today: ${todayStops.size} stops • ${ScriptBuilder.formatDuration(todaySeconds)} on scene",
                            color = TdotTextMuted,
                            fontSize = 12.sp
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

                if (logs.isNotEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { shareText(context, "TDOT Rural IMS Shift Summary", buildShiftSummary(logs, dateFmt)) },
                            modifier = Modifier.weight(1f).height(40.dp),
                            border = BorderStroke(1.dp, TdotBlue),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(15.dp), tint = TdotBlue)
                            Spacer(Modifier.width(4.dp))
                            Text("Share Summary", color = TdotBlue, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                        OutlinedButton(
                            onClick = { shareText(context, "TDOT Rural IMS CSV", buildStopsCsv(logs, dateFmt)) },
                            modifier = Modifier.weight(1f).height(40.dp),
                            border = BorderStroke(1.dp, TdotGreen),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(15.dp), tint = TdotGreen)
                            Spacer(Modifier.width(4.dp))
                            Text("Share CSV", color = TdotGreen, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    }
                }

                if (taggedStops.isNotEmpty()) {
                    val hasOverdue = overdueTaggedCount > 0
                    Surface(
                        color = if (hasOverdue) TdotRed.copy(alpha = 0.16f) else TdotAmber.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, if (hasOverdue) TdotRed else TdotAmber),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = if (hasOverdue) {
                                "⚠ $overdueTaggedCount tagged vehicle(s) OVERDUE for tow (>48 hrs) • ${taggedStops.size} tagged total"
                            } else {
                                "Tagged abandoned vehicles: ${taggedStops.size} active (tow due within 48 hrs)"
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

private fun shareText(context: Context, subject: String, body: String) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, subject)
        putExtra(Intent.EXTRA_TEXT, body)
    }
    context.startActivity(Intent.createChooser(intent, subject))
}

private fun buildShiftSummary(logs: List<StopLogEntity>, dateFmt: SimpleDateFormat): String = buildString {
    appendLine("TDOT Rural IMS — Stop Summary (${logs.size} stops)")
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
