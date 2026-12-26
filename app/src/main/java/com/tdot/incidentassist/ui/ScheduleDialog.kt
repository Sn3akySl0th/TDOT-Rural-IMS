package com.tdot.incidentassist.ui

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.tdot.incidentassist.data.Region1Schedule
import com.tdot.incidentassist.data.ScheduleEntry
import com.tdot.incidentassist.data.ScheduleRepository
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
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ScheduleDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val weekTabs = remember { Region1Schedule.nearbyWeekTabs() }
    val currentWeekTab = remember { Region1Schedule.weekTabNameForOffset(0) }
    var selectedWeek by remember { mutableStateOf(currentWeekTab) }
    var schedule by remember(selectedWeek) { mutableStateOf(ScheduleRepository.loadCached(context, selectedWeek)) }
    var isLoading by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var selectedDay by remember { mutableIntStateOf(Region1Schedule.todayDayIndex()) }
    var search by remember { mutableStateOf("") }

    fun refresh(tab: String = selectedWeek) {
        isLoading = true
        errorMsg = null
        scope.launch {
            ScheduleRepository.fetchLive(context, tab).fold(
                onSuccess = { schedule = it },
                onFailure = { errorMsg = it.message ?: "Unable to load schedule" }
            )
            isLoading = false
        }
    }

    LaunchedEffect(selectedWeek) { refresh(selectedWeek) }

    val shortDays = listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")
    val updatedFmt = remember { SimpleDateFormat("MMM d, h:mm a", Locale.US) }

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
                                    text = "Region 1 Schedule",
                                    color = TdotAmber,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 18.sp
                                )
                                val selDate = schedule?.dayHeaders?.getOrNull(selectedDay)
                                    ?.let { Regex("\\d{1,2}/\\d{1,2}").find(it)?.value }
                                val selLabel = "${shortDays[selectedDay]}${if (!selDate.isNullOrBlank()) " $selDate" else ""}"
                                Text(
                                    text = schedule?.let { "Showing $selLabel • Week $selectedWeek" }
                                        ?: "Week $selectedWeek",
                                    color = TdotBlue,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp
                                )
                            }
                            IconButton(onClick = { refresh() }) {
                                if (isLoading) {
                                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = TdotAmber)
                                } else {
                                    Icon(Icons.Default.Refresh, contentDescription = "Refresh schedule", tint = TdotAmber)
                                }
                            }
                            IconButton(
                                onClick = {
                                    try {
                                        context.startActivity(
                                            Intent(Intent.ACTION_VIEW, Uri.parse(ScheduleRepository.SHEET_VIEW_URL))
                                        )
                                    } catch (_: Exception) {
                                        Toast.makeText(context, "Could not open sheet", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            ) {
                                Icon(Icons.Default.OpenInBrowser, contentDescription = "Open Google Sheet", tint = TdotBlue)
                            }
                            IconButton(onClick = onDismiss) {
                                Icon(Icons.Default.Close, contentDescription = "Close schedule", tint = TdotText)
                            }
                        }

                        // Side-by-side Week & Day dropdowns (no horizontal scrolling)
                        val weekOptions = weekTabs.map { tab ->
                            if (tab == currentWeekTab) "$tab (Now)" else tab
                        }
                        val selectedWeekLabel = if (selectedWeek == currentWeekTab) "$selectedWeek (Now)" else selectedWeek

                        val qDrop = search.trim().lowercase(Locale.US)
                        val dayOptions = shortDays.mapIndexed { idx, fallback ->
                            val isToday = selectedWeek == currentWeekTab && idx == Region1Schedule.todayDayIndex()
                            val datePart = schedule?.dayHeaders?.getOrNull(idx)
                                ?.let { Regex("\\d{1,2}/\\d{1,2}").find(it)?.value }
                            val hasMatch = qDrop.length >= 2 && schedule?.entries?.any { e ->
                                e.driversByDay.getOrNull(idx).orEmpty().lowercase(Locale.US).contains(qDrop)
                            } == true
                            buildString {
                                append(fallback)
                                if (!datePart.isNullOrBlank()) append(" $datePart")
                                if (hasMatch) append(" ✓")
                                else if (isToday) append(" (Today)")
                            }
                        }
                        val selectedDayOption = dayOptions.getOrElse(selectedDay) { shortDays[selectedDay] }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            BigDropdownField(
                                label = "Week",
                                selectedValue = selectedWeekLabel,
                                options = weekOptions,
                                onSelected = { chosen ->
                                    selectedWeek = chosen.removeSuffix(" (Now)")
                                },
                                modifier = Modifier.weight(1f)
                            )
                            BigDropdownField(
                                label = "Day",
                                selectedValue = selectedDayOption,
                                options = dayOptions,
                                onSelected = { chosen ->
                                    val idx = dayOptions.indexOf(chosen)
                                    if (idx >= 0) selectedDay = idx
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }

                        OutlinedTextField(
                            value = search,
                            onValueChange = { search = it },
                            placeholder = { Text("Search driver or route…", color = TdotTextMuted, fontSize = 13.sp) },
                            colors = fieldColors(),
                            singleLine = true,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                val activeSchedule = schedule
                if (activeSchedule == null) {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(24.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        if (isLoading) {
                            CircularProgressIndicator(color = TdotAmber)
                        } else {
                            Text(
                                text = errorMsg ?: "No schedule loaded yet.",
                                color = TdotRed,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                } else {
                    val q = search.trim().lowercase(Locale.US)
                    val matches: (ScheduleEntry) -> Boolean = { e ->
                        val drv = e.driversByDay.getOrNull(selectedDay).orEmpty()
                        q.isEmpty() || drv.lowercase(Locale.US).contains(q) || e.route.lowercase(Locale.US).contains(q)
                    }
                    val selDate = activeSchedule.dayHeaders.getOrNull(selectedDay)
                        ?.let { Regex("\\d{1,2}/\\d{1,2}").find(it)?.value }
                    val selDayLabel = "${shortDays[selectedDay]}${if (!selDate.isNullOrBlank()) " $selDate" else ""}"
                    val amShifts = activeSchedule.shiftEntries.filter { it.shift.contains("0600") && matches(it) }
                    val pmShifts = activeSchedule.shiftEntries.filter { it.shift.contains("1400") && matches(it) }
                    val onCall = activeSchedule.onCallEntries.filter(matches)

                    // Weekly summary when searching a specific driver
                    val weeklyMatches = if (q.length >= 2) {
                        buildList {
                            shortDays.forEachIndexed { idx, dName ->
                                val dDate = activeSchedule.dayHeaders.getOrNull(idx)
                                    ?.let { Regex("\\d{1,2}/\\d{1,2}").find(it)?.value }
                                val hits = activeSchedule.entries.filter { e ->
                                    e.driversByDay.getOrNull(idx).orEmpty().lowercase(Locale.US).contains(q)
                                }
                                if (hits.isNotEmpty()) {
                                    val label = "$dName${if (!dDate.isNullOrBlank()) " $dDate" else ""}"
                                    val detail = hits.joinToString(", ") { "${it.route} (${it.shift})" }
                                    add("$label: $detail")
                                }
                            }
                        }
                    } else emptyList()

                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (weeklyMatches.isNotEmpty()) {
                            item {
                                Surface(
                                    color = TdotBlue.copy(alpha = 0.14f),
                                    border = BorderStroke(1.dp, TdotBlue),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Text(
                                            text = "SCHEDULED THIS WEEK (${weeklyMatches.size} day${if (weeklyMatches.size == 1) "" else "s"})",
                                            color = TdotBlue,
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = 11.sp
                                        )
                                        weeklyMatches.forEach { line ->
                                            Text(line, color = TdotText, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                        }
                                    }
                                }
                            }
                        }

                        if (onCall.isNotEmpty()) {
                            item {
                                Text(
                                    text = "ON CALL • $selDayLabel (${onCall.size})",
                                    color = TdotRed,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 12.sp,
                                    letterSpacing = 0.8.sp
                                )
                            }
                            items(onCall) { e ->
                                ScheduleEntryCard(
                                    entry = e,
                                    driver = e.driversByDay.getOrNull(selectedDay).orEmpty(),
                                    dayLabel = selDayLabel,
                                    accent = TdotRed
                                )
                            }
                        }

                        if (amShifts.isNotEmpty()) {
                            item {
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "0600–1430 SHIFT • $selDayLabel (${amShifts.size})",
                                    color = TdotGreen,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 12.sp,
                                    letterSpacing = 0.8.sp
                                )
                            }
                            items(amShifts) { e ->
                                ScheduleEntryCard(
                                    entry = e,
                                    driver = e.driversByDay.getOrNull(selectedDay).orEmpty(),
                                    dayLabel = selDayLabel,
                                    accent = TdotGreen
                                )
                            }
                        }

                        if (pmShifts.isNotEmpty()) {
                            item {
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "1400–2230 SHIFT • $selDayLabel (${pmShifts.size})",
                                    color = TdotAmber,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 12.sp,
                                    letterSpacing = 0.8.sp
                                )
                            }
                            items(pmShifts) { e ->
                                ScheduleEntryCard(
                                    entry = e,
                                    driver = e.driversByDay.getOrNull(selectedDay).orEmpty(),
                                    dayLabel = selDayLabel,
                                    accent = TdotAmber
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ScheduleEntryCard(
    entry: ScheduleEntry,
    driver: String,
    dayLabel: String,
    accent: androidx.compose.ui.graphics.Color
) {
    Surface(
        color = TdotCard,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.6f)),
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = entry.route,
                    color = TdotText,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )
                Text(
                    text = "$dayLabel • ${entry.shift}",
                    color = TdotTextMuted,
                    fontSize = 11.sp
                )
            }
            Text(
                text = driver.ifBlank { "Open" },
                color = if (driver.isNotBlank()) accent else TdotTextMuted,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 14.sp
            )
        }
    }
}
