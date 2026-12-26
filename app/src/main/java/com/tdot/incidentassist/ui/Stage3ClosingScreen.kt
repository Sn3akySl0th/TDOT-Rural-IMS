package com.tdot.incidentassist.ui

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.foundation.clickable
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tdot.incidentassist.domain.ReferenceData
import com.tdot.incidentassist.domain.ScriptBuilder
import com.tdot.incidentassist.ui.components.BigDropdownField
import com.tdot.incidentassist.ui.components.copyToClipboard
import com.tdot.incidentassist.ui.theme.TdotAmber
import com.tdot.incidentassist.ui.theme.TdotBlue
import com.tdot.incidentassist.ui.theme.TdotBorder
import com.tdot.incidentassist.ui.theme.TdotCard
import com.tdot.incidentassist.ui.theme.TdotGreen
import com.tdot.incidentassist.ui.theme.TdotText
import com.tdot.incidentassist.ui.theme.TdotTextMuted

internal fun formatCallInTimesSummary(
    dispatchTime: String,
    arrivalTime: String,
    sceneUpdateTime: String,
    clearTime: String,
    durationSeconds: Long
): String = listOfNotNull(
    dispatchTime.takeIf { it.isNotBlank() }?.let { "Dispatch: $it" },
    arrivalTime.takeIf { it.isNotBlank() }?.let { "Arrival: $it" },
    sceneUpdateTime.takeIf { it.isNotBlank() }?.let { "Scene: $it" },
    clearTime.takeIf { it.isNotBlank() }?.let { "Clear: $it" },
    if (durationSeconds > 0L) "Duration: ${ScriptBuilder.formatDuration(durationSeconds)}" else null
).joinToString(" | ").ifBlank { "No call-in times recorded yet" }

@Composable
fun Stage3ClosingScreen(
    state: IncidentUiState,
    vm: IncidentViewModel,
    onStartNewStop: () -> Unit
) {
    val context = LocalContext.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // On-scene timer card
        Surface(
            color = TdotCard,
            border = BorderStroke(1.5.dp, if (state.isTimerRunning) TdotGreen else TdotBorder),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = if (state.isTimerRunning) "ON-SCENE TIMER (RUNNING)" else "TOTAL TIME ON SCENE",
                        color = if (state.isTimerRunning) TdotGreen else TdotTextMuted,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = ScriptBuilder.formatDuration(state.elapsedSeconds),
                        color = TdotText,
                        fontSize = 30.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    if (state.clearTime.isNotBlank()) {
                        Text("Cleared at: ${state.clearTime}", color = TdotAmber, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
                Icon(
                    Icons.Default.Timer,
                    contentDescription = null,
                    tint = if (state.isTimerRunning) TdotGreen else TdotAmber,
                    modifier = Modifier.size(40.dp)
                )
            }
        }

        // Recorded call-in times (for pasting into work app)
        Surface(
            color = TdotCard,
            border = BorderStroke(1.dp, TdotBorder),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "CALL-IN TIMES",
                        color = TdotAmber,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 12.sp
                    )
                    TextButton(
                        onClick = {
                            copyToClipboard(
                                context,
                                "Call-in times",
                                formatCallInTimesSummary(
                                    state.dispatchTime,
                                    state.arrivalTime,
                                    state.sceneUpdateTime,
                                    state.clearTime,
                                    state.elapsedSeconds
                                )
                            )
                        }
                    ) {
                        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(14.dp), tint = TdotBlue)
                        Spacer(Modifier.width(4.dp))
                        Text("Copy Times", color = TdotBlue, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TimeStampChip("Dispatch", state.dispatchTime, Modifier.weight(1f)) { vm.recordDispatchTime() }
                    TimeStampChip("Arrival", state.arrivalTime, Modifier.weight(1f)) { vm.recordArrivalTime() }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TimeStampChip("Scene", state.sceneUpdateTime, Modifier.weight(1f)) { vm.recordSceneUpdateTime() }
                    TimeStampChip("Clear", state.clearTime, Modifier.weight(1f)) { vm.setClearTimeToNow() }
                }
            }
        }

        // "Scene cleared — set time to now" button
        Button(
            onClick = vm::setClearTimeToNow,
            modifier = Modifier
                .fillMaxWidth()
                .height(58.dp),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = TdotGreen, contentColor = Color(0xFF052E16))
        ) {
            Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(8.dp))
            Text("Scene cleared — set time to now", fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
        }

        // Outcome selector
        BigDropdownField(
            label = "Outcome",
            selectedValue = state.outcome,
            options = ReferenceData.outcomes,
            onSelected = vm::setOutcome
        )

        // Work done selector
        BigDropdownField(
            label = "Work done",
            selectedValue = state.workDone,
            options = ReferenceData.workDoneOptions,
            onSelected = vm::setWorkDone
        )

        // Postage-paid comment card reminder
        Surface(
            color = TdotCard,
            border = BorderStroke(1.dp, if (state.commentCardGiven) TdotAmber else TdotBorder),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .clickable { vm.setCommentCardGiven(!state.commentCardGiven) }
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(
                    checked = state.commentCardGiven,
                    onCheckedChange = vm::setCommentCardGiven,
                    colors = CheckboxDefaults.colors(
                        checkedColor = TdotAmber,
                        checkmarkColor = Color(0xFF0B1120)
                    )
                )
                Spacer(Modifier.width(6.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Comment card given to motorist",
                        color = TdotText,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                    Text(
                        text = "HELP services are free — no tips. Offer postage-paid card.",
                        color = TdotTextMuted,
                        fontSize = 12.sp
                    )
                }
            }
        }

        Spacer(Modifier.height(6.dp))

        // Save stop to persistent Room log
        Button(
            onClick = vm::saveCurrentStop,
            modifier = Modifier
                .fillMaxWidth()
                .height(58.dp),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = TdotAmber, contentColor = Color(0xFF0B1120))
        ) {
            Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(8.dp))
            Text(
                text = if (state.editingLogId == null) "SAVE STOP TO LOG" else "UPDATE SAVED STOP #${state.editingLogId}",
                fontWeight = FontWeight.ExtraBold,
                fontSize = 16.sp
            )
        }

        OutlinedButton(
            onClick = {
                vm.startNewStop()
                onStartNewStop()
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.5.dp, TdotBorder)
        ) {
            Icon(Icons.Default.Add, contentDescription = null, tint = TdotText)
            Spacer(Modifier.width(8.dp))
            Text("START NEW STOP", color = TdotText, fontWeight = FontWeight.Bold)
        }

        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun TimeStampChip(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    onStampNow: () -> Unit
) {
    Surface(
        onClick = onStampNow,
        color = if (value.isNotBlank()) TdotBlue.copy(alpha = 0.14f) else Color.Transparent,
        border = BorderStroke(1.dp, if (value.isNotBlank()) TdotBlue else TdotBorder),
        shape = RoundedCornerShape(8.dp),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            Text(
                text = label.uppercase(),
                color = TdotTextMuted,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = value.ifBlank { "Tap to stamp" },
                color = if (value.isNotBlank()) TdotText else TdotTextMuted,
                fontSize = 14.sp,
                fontWeight = FontWeight.ExtraBold
            )
        }
    }
}
