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
            version = "0.0.13",
            build = 13,
            date = "Dec 30, 2026",
            headline = "One-Tap Tagged Vehicle Updates",
            items = listOf(
                "Map: tap any active tagged vehicle pin (T / T!) to mark it Still Here or Gone right from the map",
                "Patrol: automatic Tagged Ahead banner when within 0.5 miles of an active tagged vehicle with Still Here, Gone, and Dismiss",
                "Android Auto: added Still Here and Gone quick actions on the Tagged Vehicle detail screen (with Navigate in the top bar)"
            )
        ),
        AppReleaseNote(
            version = "0.0.12",
            build = 12,
            date = "Dec 30, 2026",
            headline = "7 Home-Screen Widgets for Field Ops",
            items = listOf(
                "Added Active Stop & Timer widget (live status, elapsed timer, copy script, clear scene)",
                "Added Quick Field Launch widget (one-tap Arrival, Snap Tag, SmartWay Map, and ERG 2024)",
                "Added TDOT SmartWay Alerts widget (top 3 regional incidents & closures with navigation)",
                "Added Nearest Mile Marker widget (GPS lookup with one-tap location copy)",
                "Added Shift Summary widget (today's stop count, scene time, active tagged vehicles, schedule)",
                "Added Nearest Turnaround widget (closest saved median turnaround with Maps & Waze nav)",
                "Added Weekly Schedule widget (Sun–Sat Region 1 shift schedule)"
            )
        ),
        AppReleaseNote(
            version = "0.0.11",
            build = 11,
            date = "Dec 30, 2026",
            headline = "Narrow-Phone & RedMagic Layout Polish",
            items = listOf(
                "Tightened Patrol top toolbar (compact icon buttons, single-line pills, horizontal scroll safety net) so ERG badge and Refresh button fit cleanly on narrow phones (360-374dp incl. RedMagic)",
                "Prevented Log header text from crowding the Field Tools button on narrow screens"
            )
        ),
        AppReleaseNote(
            version = "0.0.10",
            build = 10,
            date = "Dec 30, 2026",
            headline = "Landscape, ERG Table 3 & Contrast Fixes",
            items = listOf(
                "Fixed unreadable snackbar notifications with high-contrast dark navy/amber styling and Material 3 typography inheritance",
                "Added Table 3 (Large Spills for 6 common TIH gases, incl. Chlorine UN 1017) on chemical cards, quick charts, and PDF viewer top bar",
                "Fixed screen rotation resetting open dialogs & ERG PDF tables by unifying layout composition identity and using rememberSaveable",
                "Auto-rotated sideways ERG Table 1 & Table 3 pages upright in landscape, added a 90° manual Rotate button, and enabled full-width scrolling",
                "Added a responsive side-by-side splash screen layout for landscape orientation"
            )
        ),
        AppReleaseNote(
            version = "0.0.9",
            build = 9,
            date = "Dec 29, 2026",
            headline = "End-of-Shift Report & Digital Shift Handoff",
            items = listOf(
                "Upgraded Shift Report with operator, truck, route, mileage, activity breakdown, average scene time, and outstanding tagged vehicles",
                "Added Digital Shift Handoff dialog in Log with editable fuel/supplies/hazard notes and one-tap Copy or Share for the incoming operator",
                "Streamlined Log export toolbar into Report, Handoff, and CSV actions"
            )
        ),
        AppReleaseNote(
            version = "0.0.8",
            build = 8,
            date = "Dec 29, 2026",
            headline = "Predictive Shift Mileage Assistant",
            items = listOf(
                "Saved shift starting base GPS coordinates automatically when starting a shift",
                "Added live remaining shift mileage, estimated return-to-base distance, and usable patrol miles calculation",
                "Added proactive color-coded head-back warning when remaining patrol margin drops below 15 mi / 5 mi"
            )
        ),
        AppReleaseNote(
            version = "0.0.7",
            build = 7,
            date = "Dec 29, 2026",
            headline = "Roadside Safety Mode & Check-In Timer",
            items = listOf(
                "Added full-screen Roadside Safety Mode with oversized gloved-hand buttons and live scene timer",
                "Added configurable Lone Worker safety check-in timer (Off / 5 / 10 / 15 / 20 min) with audible & vibration alert and \"I'm OK\" confirmation",
                "Added high-contrast sunlight/nighttime toggle inside Roadside Safety Mode",
                "Added one-tap Share Exact Location (with Google Maps link), Copy Dispatch Status, ERG 2024 quick jump, and Clear Scene",
                "Added one-tap Safety Mode launch bar across Arrival, Scene, and Closing tabs (and whenever a scene timer is running)"
            )
        ),
        AppReleaseNote(
            version = "0.0.6",
            build = 6,
            date = "Dec 29, 2026",
            headline = "Intelligent Tagged Vehicle Tracking",
            items = listOf(
                "Added dedicated tagged_vehicles Room table (v4 migration) with automatic import of legacy tagged stops",
                "Added lifecycle statuses: Newly Tagged (<24h), Follow-Up (24-42h), Due Soon (42-48h), Overdue (48h+), Tow Requested, Removed, Closed",
                "Added exact countdown timer (hours & minutes remaining or overdue) and recheck history counter",
                "Added one-tap Still Here, Tow Req, Gone, Close, and Reopen actions inside the new Tagged tab on Log",
                "Added duplicate active license plate detection when saving a tagged vehicle",
                "Upgraded Android Auto Tagged Vehicles screen to read directly from the new tagged_vehicles table"
            )
        ),
        AppReleaseNote(
            version = "0.0.5",
            build = 5,
            date = "Dec 29, 2026",
            headline = "Draft Recovery, Quick Assist & Freshness",
            items = listOf(
                "Added automatic incident draft saving in Room (v3 migration) with crash/restart recovery prompt",
                "Added Resume / Discard dialog when an unfinished incident draft is detected on launch",
                "Added Quick Assist one-tap shortcuts on Arrival (Flat tire, Out of fuel, Jump start, Debris, Disabled vehicle, Crash)",
                "Added GPS accuracy & confidence badge (HIGH / MEDIUM / LOW) inside the GPS Suggestion card",
                "Upgraded SmartWay & Waze feeds to refresh concurrently with per-feed freshness timestamps and cached-age warnings"
            )
        ),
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
