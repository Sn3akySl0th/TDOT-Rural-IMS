package com.tdot.incidentassist

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.ListAlt
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import androidx.lifecycle.viewmodel.compose.viewModel
import com.tdot.incidentassist.ui.ErgDialog
import com.tdot.incidentassist.ui.IncidentMapScreen
import com.tdot.incidentassist.ui.IncidentViewModel
import com.tdot.incidentassist.ui.LogScreen
import com.tdot.incidentassist.ui.PatrolDashboardScreen
import com.tdot.incidentassist.ui.RoadsideSafetyDialog
import com.tdot.incidentassist.ui.Stage1ArrivalScreen
import com.tdot.incidentassist.ui.Stage2SceneScreen
import com.tdot.incidentassist.ui.Stage3ClosingScreen
import com.tdot.incidentassist.ui.StopType
import com.tdot.incidentassist.widget.WidgetIntents
import com.tdot.incidentassist.ui.components.StickyScriptPanel
import com.tdot.incidentassist.ui.theme.TdotAmber
import com.tdot.incidentassist.ui.theme.TdotRuralImsTheme
import com.tdot.incidentassist.ui.theme.TdotNavy
import com.tdot.incidentassist.ui.theme.TdotSurface
import com.tdot.incidentassist.ui.theme.TdotTextMuted

private enum class AppTab(val label: String, val icon: ImageVector) {
    PATROL("Patrol", Icons.Default.Speed),
    STAGE_1("Arrival", Icons.Default.DirectionsCar),
    STAGE_2("Scene", Icons.Default.Build),
    STAGE_3("Closing", Icons.Default.CheckCircle),
    MAP("Map", Icons.Default.Map),
    LOG("Log", Icons.Default.ListAlt)
}

private data class WidgetNavCommand(
    val openTab: String? = null,
    val startMode: String? = null,
    val openErg: Boolean = false,
    val openSchedule: Boolean = false,
    val nonce: Long = System.nanoTime()
)

class MainActivity : ComponentActivity() {
    private val widgetCommand = mutableStateOf<WidgetNavCommand?>(null)

    private fun handleWidgetIntent(intent: Intent?) {
        if (intent == null) return
        val tab = intent.getStringExtra(WidgetIntents.EXTRA_OPEN_TAB)
        val startMode = intent.getStringExtra(WidgetIntents.EXTRA_START_MODE)
        val openErg = intent.getBooleanExtra(WidgetIntents.EXTRA_OPEN_ERG, false)
        val openSchedule = intent.getBooleanExtra(WidgetIntents.EXTRA_OPEN_SCHEDULE, false)
        if (tab != null || startMode != null || openErg || openSchedule) {
            widgetCommand.value = WidgetNavCommand(
                openTab = tab,
                startMode = startMode,
                openErg = openErg,
                openSchedule = openSchedule
            )
            intent.removeExtra(WidgetIntents.EXTRA_OPEN_TAB)
            intent.removeExtra(WidgetIntents.EXTRA_START_MODE)
            intent.removeExtra(WidgetIntents.EXTRA_OPEN_ERG)
            intent.removeExtra(WidgetIntents.EXTRA_OPEN_SCHEDULE)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleWidgetIntent(intent)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val skipSplash = intent?.getBooleanExtra(WidgetIntents.EXTRA_SKIP_SPLASH, false) == true
        handleWidgetIntent(intent)
        setContent {
            TdotRuralImsTheme {
                var showSplash by rememberSaveable { mutableStateOf(!skipSplash) }
                if (showSplash) {
                    RuralHelpSplashScreen(onFinished = { showSplash = false })
                } else {
                    TdotRuralImsApp(
                        pendingWidgetCommand = widgetCommand.value,
                        onWidgetCommandHandled = { widgetCommand.value = null }
                    )
                }
            }
        }
    }
}

@Composable
private fun RuralHelpSplashScreen(onFinished: () -> Unit) {
    val contentAlpha = remember { Animatable(0f) }
    val logoScale = remember { Animatable(0.85f) }
    val barProgress = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        contentAlpha.animateTo(1f, tween(500, easing = FastOutSlowInEasing))
        logoScale.animateTo(1f, tween(450, easing = FastOutSlowInEasing))
        barProgress.animateTo(1f, tween(1350, easing = FastOutSlowInEasing))
        delay(200)
        onFinished()
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF071426),
                        TdotNavy,
                        TdotSurface
                    )
                )
            )
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() }
            ) { onFinished() }
            .padding(horizontal = 24.dp, vertical = 18.dp),
        contentAlignment = Alignment.Center
    ) {
        val isLandscape = maxWidth > maxHeight
        val logoSize = if (isLandscape) 82.dp else 104.dp

        val logoAndTitle: @Composable () -> Unit = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(if (isLandscape) 10.dp else 16.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color(0xFF0B1F3A),
                    border = BorderStroke(2.dp, TdotAmber),
                    shadowElevation = 12.dp,
                    modifier = Modifier
                        .size(logoSize)
                        .scale(logoScale.value)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_launcher_foreground_img),
                        contentDescription = "TDOT Rural IMS logo",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "TDOT RURAL IMS",
                        color = TdotAmber,
                        fontSize = if (isLandscape) 24.sp else 28.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.6.sp,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Rural Incident Management System",
                        color = Color(0xFFE2E8F0),
                        fontSize = if (isLandscape) 13.sp else 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }

        val truckCard: @Composable (Modifier) -> Unit = { cardModifier ->
            Surface(
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(2.dp, TdotAmber),
                shadowElevation = 16.dp,
                color = Color(0xFF0B1F3A),
                modifier = cardModifier.aspectRatio(16f / 9f)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.rural_help_truck),
                    contentDescription = "TDOT Rural HELP patrol truck",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(16.dp))
                )
            }
        }

        val progressFooter: @Composable () -> Unit = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LinearProgressIndicator(
                    progress = { barProgress.value },
                    modifier = Modifier
                        .fillMaxWidth(if (isLandscape) 0.85f else 0.65f)
                        .height(5.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    color = TdotAmber,
                    trackColor = Color.White.copy(alpha = 0.14f)
                )

                Text(
                    text = "Tap anywhere to continue",
                    color = TdotTextMuted,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }

        if (isLandscape) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .alpha(contentAlpha.value),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(24.dp)
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    logoAndTitle()
                    progressFooter()
                }
                truckCard(Modifier.weight(1.25f))
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .alpha(contentAlpha.value),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                logoAndTitle()
                truckCard(Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                progressFooter()
            }
        }
    }
}

@Composable
private fun TdotRuralImsApp(
    vm: IncidentViewModel = viewModel(),
    pendingWidgetCommand: WidgetNavCommand? = null,
    onWidgetCommandHandled: () -> Unit = {}
) {
    val state by vm.uiState.collectAsState()
    val logs by vm.stopLogs.collectAsState()
    val taggedVehicles by vm.taggedVehicles.collectAsState()
    var activeTab by rememberSaveable { mutableStateOf(AppTab.PATROL) }
    var showSafetyMode by rememberSaveable { mutableStateOf(false) }
    var showWidgetErg by rememberSaveable { mutableStateOf(false) }
    var showWidgetSchedule by rememberSaveable { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(pendingWidgetCommand) {
        val cmd = pendingWidgetCommand ?: return@LaunchedEffect
        cmd.openTab?.let { tabName ->
            AppTab.entries.firstOrNull { it.name == tabName }?.let { activeTab = it }
        }
        when (cmd.startMode) {
            "PULLED_UP" -> vm.setStopType(StopType.PULLED_UP)
            "DISPATCHED" -> vm.setStopType(StopType.DISPATCHED)
        }
        if (cmd.openErg) {
            showWidgetErg = true
        }
        if (cmd.openSchedule) {
            showWidgetSchedule = true
        }
        onWidgetCommandHandled()
    }

    if (showWidgetErg) {
        com.tdot.incidentassist.ui.ErgDialog(onDismiss = { showWidgetErg = false })
    }
    if (showWidgetSchedule) {
        com.tdot.incidentassist.ui.ScheduleDialog(onDismiss = { showWidgetSchedule = false })
    }

    if (showSafetyMode) {
        RoadsideSafetyDialog(
            state = state,
            vm = vm,
            onDismiss = { showSafetyMode = false },
            onClearScene = {
                showSafetyMode = false
                activeTab = AppTab.STAGE_3
            }
        )
    }

    LaunchedEffect(state.statusMessage) {
        state.statusMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            vm.clearStatusMessage()
        }
    }

    state.pendingDraft?.let { draft ->
        val timeFmt = remember { java.text.SimpleDateFormat("h:mm a", java.util.Locale.US) }
        val savedAt = timeFmt.format(java.util.Date(draft.updatedAtMillis))
        val locationLine = buildString {
            append(draft.route)
            if (draft.direction.isNotBlank()) append(" • ${draft.direction}")
            if (draft.mileMarker.isNotBlank()) append(" • MM ${draft.mileMarker}")
        }
        val vehicleSummary = listOf(
            draft.selectedColorOption.takeIf { it.isNotBlank() && it != com.tdot.incidentassist.domain.ReferenceData.CUSTOM_COLOR_OPTION }
                ?: draft.customColor,
            draft.selectedMakeOption.takeIf { it.isNotBlank() && it != com.tdot.incidentassist.domain.ReferenceData.OTHER_MAKE_OPTION }
                ?: draft.customMake,
            draft.selectedModelOption.takeIf { it.isNotBlank() && it != com.tdot.incidentassist.domain.ReferenceData.CUSTOM_MODEL_OPTION }
                ?: draft.customModel
        ).filter { it.isNotBlank() }.joinToString(" ")

        AlertDialog(
            onDismissRequest = { /* Require explicit Resume or Discard */ },
            containerColor = TdotNavy,
            title = {
                Text(
                    text = "Unfinished Incident Found",
                    color = TdotAmber,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 19.sp
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(locationLine, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    if (vehicleSummary.isNotBlank()) {
                        Text(vehicleSummary, color = Color(0xFFE2E8F0), fontSize = 14.sp)
                    }
                    if (draft.plateNumber.isNotBlank()) {
                        Text("Plate: ${draft.plateNumber}", color = Color(0xFFE2E8F0), fontSize = 13.sp)
                    }
                    if (draft.sceneType.isNotBlank()) {
                        Text("Scene: ${draft.sceneType}", color = Color(0xFFE2E8F0), fontSize = 13.sp)
                    }
                    if (draft.arrivalTime.isNotBlank()) {
                        Text("Arrived: ${draft.arrivalTime}", color = TdotTextMuted, fontSize = 12.sp)
                    }
                    Text("Last auto-saved: $savedAt", color = TdotTextMuted, fontSize = 12.sp)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        vm.resumePendingDraft()
                        activeTab = AppTab.STAGE_1
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = TdotAmber,
                        contentColor = Color(0xFF0B1120)
                    )
                ) {
                    Text("Resume Incident", fontWeight = FontWeight.ExtraBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { vm.discardPendingDraft() }) {
                    Text("Discard", color = TdotTextMuted, fontWeight = FontWeight.SemiBold)
                }
            }
        )
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp
        val isCompactHeight = maxHeight < 500.dp

        Scaffold(
            containerColor = TdotSurface,
            snackbarHost = {
                SnackbarHost(snackbarHostState) { data ->
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        shape = RoundedCornerShape(10.dp),
                        color = Color(0xFF0F2942),
                        border = BorderStroke(1.5.dp, TdotAmber),
                        shadowElevation = 6.dp
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(TdotAmber)
                            )
                            Text(
                                text = data.visuals.message,
                                color = Color.White,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f)
                            )
                            data.visuals.actionLabel?.let { label ->
                                TextButton(onClick = { data.performAction() }) {
                                    Text(label, color = TdotAmber, fontWeight = FontWeight.ExtraBold)
                                }
                            }
                        }
                    }
                }
            },
            bottomBar = {
                if (!useNavRail) {
                    NavigationBar(containerColor = TdotNavy) {
                        AppTab.entries.forEach { tab ->
                            val selected = tab == activeTab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { activeTab = tab },
                                icon = { Icon(tab.icon, contentDescription = tab.label) },
                                label = {
                                    Text(
                                        text = tab.label,
                                        fontSize = 11.sp,
                                        fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = Color(0xFF0B1120),
                                    selectedTextColor = TdotAmber,
                                    indicatorColor = TdotAmber,
                                    unselectedIconColor = TdotTextMuted,
                                    unselectedTextColor = TdotTextMuted
                                )
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            val screenContent: @Composable (Modifier) -> Unit = { contentModifier ->
                Column(modifier = contentModifier) {
                    val showSafetyBar = activeTab == AppTab.STAGE_1 ||
                        activeTab == AppTab.STAGE_2 ||
                        activeTab == AppTab.STAGE_3 ||
                        state.isTimerRunning
                    if (showSafetyBar) {
                        Surface(
                            onClick = { showSafetyMode = true },
                            color = if (state.isTimerRunning) Color(0xFF7C2D12) else Color(0xFF0F2942),
                            border = BorderStroke(1.dp, TdotAmber),
                            shape = RoundedCornerShape(0.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        Icons.Default.Shield,
                                        contentDescription = null,
                                        tint = TdotAmber,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = if (state.isTimerRunning) {
                                            "ON SCENE • ${com.tdot.incidentassist.domain.ScriptBuilder.formatDuration(state.elapsedSeconds)}"
                                        } else {
                                            "Roadside Safety Mode"
                                        },
                                        color = Color.White,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                                Text(
                                    text = "OPEN SAFETY ›",
                                    color = TdotAmber,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                        }
                    }

                    // Sticky live radio script panel always visible at the top of Stages 1, 2, and 3
                    when (activeTab) {
                        AppTab.STAGE_1 -> StickyScriptPanel(
                            stageLabel = "Stage 1 — Arrival Call",
                            script = state.arrivalScript,
                            isTimerRunning = state.isTimerRunning,
                            elapsedSeconds = state.elapsedSeconds,
                            onCopied = vm::onStage1ScriptCopied
                        )
                        AppTab.STAGE_2 -> StickyScriptPanel(
                            stageLabel = "Stage 2 — Scene Update",
                            script = state.sceneScript,
                            isTimerRunning = state.isTimerRunning,
                            elapsedSeconds = state.elapsedSeconds,
                            onCopied = vm::onStage2ScriptCopied
                        )
                        AppTab.STAGE_3 -> StickyScriptPanel(
                            stageLabel = "Stage 3 — Closing Call",
                            script = state.closingScript,
                            isTimerRunning = state.isTimerRunning,
                            elapsedSeconds = state.elapsedSeconds,
                            onCopied = vm::onStage3ScriptCopied
                        )
                        AppTab.PATROL, AppTab.MAP, AppTab.LOG -> Unit
                    }

                    when (activeTab) {
                        AppTab.PATROL -> PatrolDashboardScreen(
                            state = state,
                            logs = logs,
                            vm = vm,
                            onStartStop = { activeTab = AppTab.STAGE_1 }
                        )
                        AppTab.STAGE_1 -> Stage1ArrivalScreen(
                            state = state,
                            vm = vm,
                            onAdvanceToStage2 = { activeTab = AppTab.STAGE_2 }
                        )
                        AppTab.STAGE_2 -> Stage2SceneScreen(
                            state = state,
                            vm = vm,
                            onAdvanceToStage3 = { activeTab = AppTab.STAGE_3 }
                        )
                        AppTab.STAGE_3 -> Stage3ClosingScreen(
                            state = state,
                            vm = vm,
                            onStartNewStop = { activeTab = AppTab.STAGE_1 }
                        )
                        AppTab.MAP -> IncidentMapScreen(
                            state = state,
                            logs = logs,
                            vm = vm
                        )
                        AppTab.LOG -> LogScreen(
                            logs = logs,
                            taggedVehicles = taggedVehicles,
                            vm = vm,
                            onEditStop = { entry ->
                                vm.loadLogEntryIntoEditor(entry)
                                activeTab = AppTab.STAGE_1
                            }
                        )
                    }
                }
            }

            // Keep a single unconditional Row slot so screenContent (and all open dialogs /
            // rememberSaveable state like ErgDialog & Table 1/3) preserves its exact composition
            // identity when rotating across the 600dp portrait/landscape breakpoint.
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavRail) {
                    if (isCompactHeight) {
                        // Compact vertical rail for short landscape phones (e.g. ~374dp tall) so all 6 tabs fit without clipping
                        Surface(
                            color = TdotNavy,
                            modifier = Modifier
                                .fillMaxHeight()
                                .width(68.dp)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .verticalScroll(rememberScrollState())
                                    .padding(vertical = 4.dp, horizontal = 4.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.SpaceEvenly
                            ) {
                                AppTab.entries.forEach { tab ->
                                    val selected = tab == activeTab
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable { activeTab = tab }
                                            .padding(vertical = 2.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(1.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(width = 42.dp, height = 22.dp)
                                                .clip(RoundedCornerShape(11.dp))
                                                .background(if (selected) TdotAmber else Color.Transparent),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = tab.icon,
                                                contentDescription = tab.label,
                                                tint = if (selected) Color(0xFF0B1120) else TdotTextMuted,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                        Text(
                                            text = tab.label,
                                            fontSize = 9.5.sp,
                                            lineHeight = 11.sp,
                                            maxLines = 1,
                                            color = if (selected) TdotAmber else TdotTextMuted,
                                            fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        NavigationRail(
                            containerColor = TdotNavy,
                            modifier = Modifier.fillMaxHeight()
                        ) {
                            Spacer(Modifier.height(8.dp))
                            AppTab.entries.forEach { tab ->
                                val selected = tab == activeTab
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { activeTab = tab },
                                    icon = { Icon(tab.icon, contentDescription = tab.label) },
                                    label = {
                                        Text(
                                            text = tab.label,
                                            fontSize = 11.sp,
                                            fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium
                                        )
                                    },
                                    colors = NavigationRailItemDefaults.colors(
                                        selectedIconColor = Color(0xFF0B1120),
                                        selectedTextColor = TdotAmber,
                                        indicatorColor = TdotAmber,
                                        unselectedIconColor = TdotTextMuted,
                                        unselectedTextColor = TdotTextMuted
                                    )
                                )
                            }
                        }
                    }
                    VerticalDivider(
                        thickness = 1.dp,
                        color = Color.White.copy(alpha = 0.08f),
                        modifier = Modifier.fillMaxHeight()
                    )
                }
                screenContent(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                )
            }
        }
    }
}
