package com.tdot.incidentassist.ui

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tdot.incidentassist.domain.ReferenceData
import com.tdot.incidentassist.ui.components.fieldColors
import com.tdot.incidentassist.ui.theme.TdotAmber
import com.tdot.incidentassist.ui.theme.TdotBlue
import com.tdot.incidentassist.ui.theme.TdotBorder
import com.tdot.incidentassist.ui.theme.TdotCard
import com.tdot.incidentassist.ui.theme.TdotRed
import com.tdot.incidentassist.ui.theme.TdotText
import com.tdot.incidentassist.ui.theme.TdotTextMuted

@Composable
fun Stage2SceneScreen(
    state: IncidentUiState,
    vm: IncidentViewModel,
    onAdvanceToStage3: () -> Unit
) {
    var showErgDialog by rememberSaveable { mutableStateOf(false) }
    if (showErgDialog) {
        ErgDialog(onDismiss = { showErgDialog = false })
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            "After speaking with the motorist, select the scene, blocked lanes, and services needed.",
            color = TdotTextMuted,
            fontSize = 14.sp
        )

        OutlinedButton(
            onClick = { showErgDialog = true },
            border = BorderStroke(1.5.dp, Color(0xFFEA580C)),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth().height(46.dp)
        ) {
            Icon(Icons.Default.Warning, contentDescription = null, tint = Color(0xFFEA580C))
            Spacer(Modifier.height(0.dp))
            Text(
                "  ERG 2024 Hazmat Guide (UN/NA Placard Lookup)",
                color = Color(0xFFFB923C),
                fontWeight = FontWeight.ExtraBold,
                fontSize = 13.sp
            )
        }

        SceneFieldsContent(state = state, vm = vm)

        Spacer(Modifier.height(6.dp))

        Button(
            onClick = onAdvanceToStage3,
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = TdotAmber, contentColor = Color(0xFF0B1120))
        ) {
            Text("CONTINUE TO CLOSING CALL", fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
        }

        Spacer(Modifier.height(24.dp))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SceneFieldsContent(
    state: IncidentUiState,
    vm: IncidentViewModel
) {
    val activeTemplate = ReferenceData.sceneTemplates.firstOrNull { it.label == state.sceneType }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Scene type", color = TdotAmber, fontWeight = FontWeight.Bold, fontSize = 15.sp)

        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ReferenceData.sceneTemplates.forEach { template ->
                val selected = state.sceneType == template.label
                Surface(
                    onClick = { vm.selectSceneTemplate(template.label) },
                    shape = RoundedCornerShape(10.dp),
                    color = if (selected) TdotAmber else TdotCard,
                    border = BorderStroke(1.5.dp, if (selected) TdotAmber else TdotBorder),
                    modifier = Modifier.heightIn(min = 52.dp)
                ) {
                    Text(
                        text = template.label,
                        color = if (selected) Color(0xFF0B1120) else TdotText,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)
                    )
                }
            }
        }

        // Scene-specific detail prompt
        if (activeTemplate != null) {
            Surface(
                color = TdotBlue.copy(alpha = 0.12f),
                border = BorderStroke(1.dp, TdotBlue),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(10.dp)) {
                    Text(
                        text = activeTemplate.detailPrompt,
                        color = TdotBlue,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp
                    )
                    Spacer(Modifier.height(6.dp))
                    val context = LocalContext.current
                    val speechLauncher = rememberLauncherForActivityResult(
                        contract = ActivityResultContracts.StartActivityForResult()
                    ) { result ->
                        if (result.resultCode == Activity.RESULT_OK) {
                            val spoken = result.data
                                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                                ?.firstOrNull()
                                ?.trim()
                            if (!spoken.isNullOrEmpty()) {
                                val next = if (state.sceneDetails.isBlank()) spoken else "${state.sceneDetails.trim()} $spoken"
                                vm.setSceneDetails(next)
                            }
                        }
                    }
                    OutlinedTextField(
                        value = state.sceneDetails,
                        onValueChange = vm::setSceneDetails,
                        placeholder = { Text("Optional scene details…", color = TdotTextMuted) },
                        trailingIcon = {
                            IconButton(
                                onClick = {
                                    val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                                        putExtra(RecognizerIntent.EXTRA_PROMPT, "Dictate scene details")
                                    }
                                    try {
                                        speechLauncher.launch(intent)
                                    } catch (_: Exception) {
                                        Toast.makeText(context, "Voice input not available on this device", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            ) {
                                Icon(Icons.Default.Mic, contentDescription = "Dictate scene details", tint = TdotAmber)
                            }
                        },
                        colors = fieldColors(),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 2
                    )
                }
            }
        }

        if (state.sceneType == "Crash") {
            Surface(
                color = TdotAmber.copy(alpha = 0.12f),
                border = BorderStroke(1.dp, TdotAmber),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(10.dp)) {
                    Text(
                        text = "Quick Clearance (${ReferenceData.QUICK_CLEARANCE_LAW})",
                        color = TdotAmber,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = ReferenceData.QUICK_CLEARANCE_NOTE,
                        color = TdotText,
                        fontSize = 13.sp
                    )
                }
            }
        }

        // Lane / position multi-select
        Text("Lanes / position blocked (multi-select)", color = TdotAmber, fontWeight = FontWeight.Bold, fontSize = 15.sp)
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ReferenceData.lanePositions.forEach { lane ->
                val selected = lane in state.selectedLanes
                Surface(
                    onClick = { vm.toggleLane(lane) },
                    shape = RoundedCornerShape(10.dp),
                    color = if (selected) TdotRed else TdotCard,
                    border = BorderStroke(1.5.dp, if (selected) TdotRed else TdotBorder),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text(
                        text = lane,
                        color = if (selected) Color.White else TdotText,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                    )
                }
            }
        }

        // Services needed multi-select
        Text("Services needed (multi-select)", color = TdotAmber, fontWeight = FontWeight.Bold, fontSize = 15.sp)
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ReferenceData.services.forEach { svc ->
                val selected = svc in state.selectedServices
                Surface(
                    onClick = { vm.toggleService(svc) },
                    shape = RoundedCornerShape(10.dp),
                    color = if (selected) TdotBlue else TdotCard,
                    border = BorderStroke(1.5.dp, if (selected) TdotBlue else TdotBorder),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text(
                        text = svc,
                        color = if (selected) Color(0xFF0B1120) else TdotText,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 15.sp,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                    )
                }
            }
        }
    }
}
