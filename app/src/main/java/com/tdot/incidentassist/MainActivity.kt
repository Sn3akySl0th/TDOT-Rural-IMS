package com.tdot.incidentassist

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
import androidx.compose.material.icons.filled.Speed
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
import com.tdot.incidentassist.ui.IncidentMapScreen
import com.tdot.incidentassist.ui.IncidentViewModel
import com.tdot.incidentassist.ui.LogScreen
import com.tdot.incidentassist.ui.PatrolDashboardScreen
import com.tdot.incidentassist.ui.Stage1ArrivalScreen
import com.tdot.incidentassist.ui.Stage2SceneScreen
import com.tdot.incidentassist.ui.Stage3ClosingScreen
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

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            TdotRuralImsTheme {
                var showSplash by rememberSaveable { mutableStateOf(true) }
                if (showSplash) {
                    RuralHelpSplashScreen(onFinished = { showSplash = false })
                } else {
                    TdotRuralImsApp()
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

    Box(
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
            .padding(horizontal = 24.dp, vertical = 36.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .alpha(contentAlpha.value),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // Custom shield logo
            Surface(
                shape = CircleShape,
                color = Color(0xFF0B1F3A),
                border = BorderStroke(2.dp, TdotAmber),
                shadowElevation = 12.dp,
                modifier = Modifier
                    .size(104.dp)
                    .scale(logoScale.value)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_launcher_foreground_img),
                    contentDescription = "TDOT Rural IMS logo",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }

            // Titles
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "TDOT RURAL IMS",
                    color = TdotAmber,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.6.sp,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Rural Incident Management System",
                    color = Color(0xFFE2E8F0),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center
                )
            }

            // Rural HELP truck hero photo
            Surface(
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(2.dp, TdotAmber),
                shadowElevation = 16.dp,
                color = Color(0xFF0B1F3A),
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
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

            Spacer(Modifier.height(8.dp))

            LinearProgressIndicator(
                progress = { barProgress.value },
                modifier = Modifier
                    .fillMaxWidth(0.65f)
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
}

@Composable
private fun TdotRuralImsApp(vm: IncidentViewModel = viewModel()) {
    val state by vm.uiState.collectAsState()
    val logs by vm.stopLogs.collectAsState()
    var activeTab by rememberSaveable { mutableStateOf(AppTab.PATROL) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.statusMessage) {
        state.statusMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            vm.clearStatusMessage()
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp
        val isCompactHeight = maxHeight < 500.dp

        Scaffold(
            containerColor = TdotSurface,
            snackbarHost = { SnackbarHost(snackbarHostState) },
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
                            vm = vm,
                            onEditStop = { entry ->
                                vm.loadLogEntryIntoEditor(entry)
                                activeTab = AppTab.STAGE_1
                            }
                        )
                    }
                }
            }

            if (useNavRail) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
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
                    screenContent(
                        Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    )
                }
            } else {
                screenContent(
                    Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                )
            }
        }
    }
}
