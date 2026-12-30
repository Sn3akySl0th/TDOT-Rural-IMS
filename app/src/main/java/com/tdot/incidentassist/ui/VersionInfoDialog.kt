package com.tdot.incidentassist.ui

import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.tdot.incidentassist.ui.theme.TdotAmber
import com.tdot.incidentassist.ui.theme.TdotBlue
import com.tdot.incidentassist.ui.theme.TdotBorder
import com.tdot.incidentassist.ui.theme.TdotCard
import com.tdot.incidentassist.ui.theme.TdotGreen
import com.tdot.incidentassist.ui.theme.TdotNavy
import com.tdot.incidentassist.ui.theme.TdotText
import com.tdot.incidentassist.ui.theme.TdotTextMuted

data class AppReleaseNote(
    val version: String,
    val build: Int,
    val date: String,
    val headline: String,
    val items: List<String>
)

object AppChangelog {
    val releases: List<AppReleaseNote> = listOf(
        AppReleaseNote(
            version = "0.0.4",
            build = 4,
            date = "Dec 29, 2026",
            headline = "Offline ERG 2024 & Snap Rear Upgrade",
            items = listOf(
                "Added bundled offline ERG 2024 Hazmat Guidebook (2,767 UN/NA IDs, 63 Orange Guides, 272 Green Table 1 TIH links)",
                "Added Snap Placard camera OCR to scan 4-digit UN/NA numbers off hazmat diamonds",
                "Added Placards & Charts quick jumps (including EV/Lithium Battery Fires) & pinch-zoom offline PDF viewer",
                "Upgraded Snap Rear to full-res temporary capture (deleted immediately) for sharper plate & badge OCR",
                "Fixed white cars reading as Silver using HSV tailgate histogram sampling",
                "Added model-badge inference (e.g. CAMRY, F-150, CIVIC) even when only a logo emblem is visible",
                "Added Version Info & in-app changelog inside Field Tools"
            )
        ),
        AppReleaseNote(
            version = "0.0.3",
            build = 3,
            date = "Dec 28, 2026",
            headline = "Accuracy & Android Auto Fixes",
            items = listOf(
                "Fixed false \"OFF HIGHWAY\" alerts by measuring perpendicular distance to the interstate centerline",
                "Fixed \"Unknown\" direction on GPS Suggest by retaining your last moving driving bearing when stopped",
                "Fixed Android Auto crashes on SmartWay, Saved Stops, and Tagged Vehicles screens",
                "Upgraded Android Auto GPS screen to Patrol HUD (route, direction, MM, speed, turnaround, weather)",
                "Tightened compact landscape side rail so the Log label fits cleanly"
            )
        ),
        AppReleaseNote(
            version = "0.0.2",
            build = 2,
            date = "Dec 26, 2026",
            headline = "Free In-App Routing",
            items = listOf(
                "Added free OSRM in-app routing with \"Route In-App\" buttons on Mile Marker Lookup and Saved Stops",
                "Draws a road-following route line, destination pin, ETA, distance, and next-turn banner inside the Map & Dashboard",
                "Keeps SmartWay, Waze, mileposts, tagged vehicles, and turnarounds visible while routing",
                "Added Privacy Policy and release signing setup"
            )
        ),
        AppReleaseNote(
            version = "1.0.0",
            build = 1,
            date = "Dec 25–26, 2026",
            headline = "Initial Internal Testing Release",
            items = listOf(
                "Live Patrol Dashboard with highway shields, mile marker sign, speed compliance (65 / 5-under & Emergency 75), weather/wind/NWS alerts, and 250-mi shift tracking",
                "Guided 3-stage radio call-in scripts with automatic timestamps & persistent custom vehicle options",
                "OSMDroid Street/Satellite map with corridor spotlight, SmartWay/Waze alerts, mileposts, cameras, tagged vehicles & turnarounds",
                "Offline Room stop log with CSV export & 48-hour tagged vehicle alerts",
                "Field Tools, Region 1 schedule sync, adaptive foldable/landscape layouts, and Android Auto support"
            )
        )
    )
}

fun readInstalledVersionLabel(context: android.content.Context): Pair<String, Long> {
    return runCatching {
        val pm = context.packageManager
        val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getPackageInfo(context.packageName, PackageManager.PackageInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            pm.getPackageInfo(context.packageName, 0)
        }
        val code = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            info.longVersionCode
        } else {
            @Suppress("DEPRECATION")
            info.versionCode.toLong()
        }
        (info.versionName ?: "Unknown") to code
    }.getOrDefault("Unknown" to 0L)
}

@Composable
fun VersionInfoDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val (versionName, versionCode) = remember(context) { readInstalledVersionLabel(context) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(color = TdotNavy, modifier = Modifier.fillMaxSize()) {
            Column(modifier = Modifier.fillMaxSize()) {
                Surface(color = TdotCard, border = BorderStroke(1.dp, TdotBorder)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Version Info & Changelog",
                                color = TdotAmber,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 18.sp
                            )
                            Text(
                                text = "TDOT Rural IMS • v$versionName (Build $versionCode)",
                                color = TdotTextMuted,
                                fontSize = 12.sp
                            )
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Default.Close, contentDescription = "Close", tint = TdotText)
                        }
                    }
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Installed app info card
                    item {
                        Surface(
                            color = TdotCard,
                            border = BorderStroke(1.5.dp, TdotBlue),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "INSTALLED BUILD",
                                    color = TdotBlue,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 11.sp,
                                    letterSpacing = 0.8.sp
                                )
                                Text(
                                    text = "TDOT Rural IMS v$versionName",
                                    color = TdotText,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 18.sp
                                )
                                Text(
                                    text = "Build number: $versionCode  •  Package: ${context.packageName}",
                                    color = TdotTextMuted,
                                    fontSize = 12.sp
                                )
                                Text(
                                    text = "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})  •  ERG 2024 bundled offline",
                                    color = TdotTextMuted,
                                    fontSize = 11.sp
                                )
                            }
                        }
                    }

                    item {
                        Text(
                            text = "VERSION HISTORY",
                            color = TdotTextMuted,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.8.sp,
                            modifier = Modifier.padding(top = 4.dp, start = 2.dp)
                        )
                    }

                    items(AppChangelog.releases, key = { it.build }) { rel ->
                        val isCurrent = rel.version == versionName
                        Surface(
                            color = TdotCard,
                            border = BorderStroke(1.dp, if (isCurrent) TdotAmber else TdotBorder),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Surface(
                                            color = if (isCurrent) TdotAmber else TdotBlue.copy(alpha = 0.22f),
                                            shape = RoundedCornerShape(6.dp)
                                        ) {
                                            Text(
                                                text = "v${rel.version} (${rel.build})",
                                                color = if (isCurrent) Color(0xFF0B1120) else TdotBlue,
                                                fontWeight = FontWeight.ExtraBold,
                                                fontSize = 12.sp,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                            )
                                        }
                                        if (isCurrent) {
                                            Surface(
                                                color = TdotGreen.copy(alpha = 0.2f),
                                                shape = RoundedCornerShape(6.dp)
                                            ) {
                                                Text(
                                                    text = "CURRENT",
                                                    color = TdotGreen,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    fontSize = 9.sp,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                    }
                                    Text(
                                        text = rel.date,
                                        color = TdotTextMuted,
                                        fontSize = 11.sp
                                    )
                                }

                                Text(
                                    text = rel.headline,
                                    color = TdotText,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp
                                )

                                rel.items.forEach { bullet ->
                                    Text(
                                        text = "• $bullet",
                                        color = TdotTextMuted,
                                        fontSize = 12.sp,
                                        lineHeight = 16.sp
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
