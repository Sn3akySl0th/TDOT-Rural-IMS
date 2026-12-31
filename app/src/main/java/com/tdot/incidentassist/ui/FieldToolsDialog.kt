package com.tdot.incidentassist.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.tdot.incidentassist.data.FieldToolsStore
import com.tdot.incidentassist.data.ScheduleRepository
import com.tdot.incidentassist.data.TdotRegions
import com.tdot.incidentassist.ui.components.BigDropdownField
import com.tdot.incidentassist.ui.components.copyToClipboard
import kotlinx.coroutines.launch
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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private fun dialNumber(context: Context, number: String) {
    val cleaned = number.trim()
    if (cleaned.isEmpty()) {
        Toast.makeText(context, "Enter a phone number first", Toast.LENGTH_SHORT).show()
        return
    }
    try {
        context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$cleaned")))
    } catch (_: Exception) {
        Toast.makeText(context, "Could not open dialer", Toast.LENGTH_SHORT).show()
    }
}

@Composable
fun FieldToolsDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val store = remember(context) { FieldToolsStore(context) }

    var shiftStartMillis by remember { mutableStateOf(store.getShiftStartMillis()) }
    var driverName by remember { mutableStateOf(store.getDriverName()) }
    var truckNumber by remember { mutableStateOf(store.getTruckNumber()) }
    var shiftRoute by remember { mutableStateOf(store.getShiftRoute()) }
    var startMileage by remember { mutableStateOf(store.getStartMileage()) }
    val gpsMilesDriven = remember(shiftStartMillis) { store.getGpsMilesDriven() }
    var showStartShiftDialog by remember { mutableStateOf(false) }
    var showSwitchTruckDialog by remember { mutableStateOf(false) }
    var showScheduleDialog by remember { mutableStateOf(false) }
    var showErgDialog by rememberSaveable { mutableStateOf(false) }
    var showVersionInfo by remember { mutableStateOf(false) }
    val (installedVersion, installedCode) = remember(context) { readInstalledVersionLabel(context) }

    if (showScheduleDialog) {
        ScheduleDialog(onDismiss = { showScheduleDialog = false })
    }
    if (showErgDialog) {
        ErgDialog(onDismiss = { showErgDialog = false })
    }
    if (showVersionInfo) {
        VersionInfoDialog(onDismiss = { showVersionInfo = false })
    }

    var checkedItems by remember { mutableStateOf(store.loadCheckedItems()) }
    var tmcPhone by remember { mutableStateOf(store.getTmcPhone()) }
    var thpPhone by remember { mutableStateOf(store.getThpPhone()) }
    var countyPhone by remember { mutableStateOf(store.getCountyPhone()) }

    val timeFmt = remember { SimpleDateFormat("h:mm a", Locale.US) }

    if (showStartShiftDialog) {
        ShiftAssignmentDialog(
            title = "Start Shift",
            initialDriver = driverName,
            initialTruck = truckNumber,
            initialRegion = 1,
            initialRoute = shiftRoute,
            initialMileage = startMileage?.let { String.format(Locale.US, "%.0f", it) }.orEmpty(),
            onConfirm = { driver, truck, _, route, mileage ->
                driverName = driver.trim()
                truckNumber = truck.trim()
                shiftRoute = route.trim()
                startMileage = mileage
                shiftStartMillis = store.startShift(driverName, truckNumber, shiftRoute, mileage)
                showStartShiftDialog = false
            },
            onDismiss = { showStartShiftDialog = false }
        )
    }

    if (showSwitchTruckDialog) {
        SwitchTruckDialog(
            currentTruck = truckNumber,
            onConfirm = { newTruck ->
                truckNumber = newTruck.trim()
                store.switchTruck(truckNumber)
                showSwitchTruckDialog = false
                Toast.makeText(context, "Switched to Truck $truckNumber", Toast.LENGTH_SHORT).show()
            },
            onDismiss = { showSwitchTruckDialog = false }
        )
    }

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
                                text = "Field Tools",
                                color = TdotAmber,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 18.sp
                            )
                            Text(
                                text = "Shift, Pre-Trip Checklist, Quick Dial & Templates",
                                color = TdotTextMuted,
                                fontSize = 11.sp
                            )
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Default.Close, contentDescription = "Close Field Tools", tint = TdotText)
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // 1. Shift Start / End & Truck Assignment
                    Surface(
                        color = TdotCard,
                        border = BorderStroke(1.dp, if (shiftStartMillis != null) TdotGreen else TdotBorder),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("SHIFT STATUS", color = TdotAmber, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp)
                                    Text(
                                        text = if (shiftStartMillis != null) {
                                            "On shift since ${timeFmt.format(Date(shiftStartMillis!!))}"
                                        } else {
                                            "Off shift"
                                        },
                                        color = if (shiftStartMillis != null) TdotGreen else TdotTextMuted,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.sp
                                    )
                                }
                                if (shiftStartMillis == null) {
                                    Button(
                                        onClick = { showStartShiftDialog = true },
                                        colors = ButtonDefaults.buttonColors(containerColor = TdotGreen, contentColor = Color(0xFF052E16)),
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Start Shift", fontWeight = FontWeight.Bold)
                                    }
                                } else {
                                    Button(
                                        onClick = {
                                            store.endShift()
                                            shiftStartMillis = null
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = TdotRed, contentColor = Color.White),
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        Icon(Icons.Default.Stop, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("End Shift", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }

                            if (shiftStartMillis != null) {
                                val unitLine = listOfNotNull(
                                    truckNumber.takeIf { it.isNotBlank() }?.let { "Truck $it" },
                                    driverName.takeIf { it.isNotBlank() },
                                    shiftRoute.takeIf { it.isNotBlank() }
                                ).joinToString(" • ").ifBlank { "No truck/route assigned" }
                                val overLimit = gpsMilesDriven >= FieldToolsStore.MAX_SHIFT_MILES
                                val nearLimit = gpsMilesDriven >= 200.0
                                val mileageColor = when {
                                    overLimit -> TdotRed
                                    nearLimit -> TdotAmber
                                    else -> TdotTextMuted
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = unitLine,
                                            color = TdotBlue,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 13.sp
                                        )
                                        Text(
                                            text = buildString {
                                                startMileage?.let { append(String.format(Locale.US, "Start: %.0f mi • ", it)) }
                                                append(String.format(Locale.US, "Driven: %.1f / 250 mi", gpsMilesDriven))
                                                if (overLimit) append(" (LIMIT)")
                                            },
                                            color = mileageColor,
                                            fontSize = 12.sp,
                                            fontWeight = if (nearLimit) FontWeight.Bold else FontWeight.Normal
                                        )
                                    }
                                    OutlinedButton(
                                        onClick = { showSwitchTruckDialog = true },
                                        border = BorderStroke(1.dp, TdotAmber),
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier.height(34.dp)
                                    ) {
                                        Text("Switch Truck", color = TdotAmber, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                    }
                                }
                            }
                        }
                    }

                    // 1b. Live Region 1 Schedule & On-Call viewer + Offline ERG 2024
                    Button(
                        onClick = { showScheduleDialog = true },
                        colors = ButtonDefaults.buttonColors(containerColor = TdotBlue, contentColor = Color(0xFF0B1120)),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth().height(46.dp)
                    ) {
                        Text("VIEW REGION 1 SCHEDULE & ON CALL", fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
                    }

                    Button(
                        onClick = { showErgDialog = true },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEA580C), contentColor = Color.White),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth().height(46.dp)
                    ) {
                        Text("ERG 2024 HAZMAT GUIDEBOOK (OFFLINE)", fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
                    }

                    // 2. Quick Dial Contacts
                    Surface(
                        color = TdotCard,
                        border = BorderStroke(1.dp, TdotBorder),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("QUICK DIAL CONTACTS", color = TdotBlue, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = { dialNumber(context, "911") },
                                    modifier = Modifier.weight(1f).height(44.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = TdotRed, contentColor = Color.White),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Icon(Icons.Default.Call, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("911", fontWeight = FontWeight.ExtraBold)
                                }
                                Button(
                                    onClick = { dialNumber(context, "511") },
                                    modifier = Modifier.weight(1f).height(44.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = TdotAmber, contentColor = Color(0xFF0B1120)),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Icon(Icons.Default.Call, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("TN 511", fontWeight = FontWeight.ExtraBold)
                                }
                            }

                            EditablePhoneRow("TMC Dispatch", tmcPhone, { tmcPhone = it }) {
                                dialNumber(context, tmcPhone)
                            }
                            EditablePhoneRow("THP Post", thpPhone, { thpPhone = it }) {
                                dialNumber(context, thpPhone)
                            }
                            EditablePhoneRow("County Non-Emergency", countyPhone, { countyPhone = it }) {
                                dialNumber(context, countyPhone)
                            }
                            OutlinedButton(
                                onClick = {
                                    store.saveContacts(tmcPhone, thpPhone, countyPhone)
                                    Toast.makeText(context, "Contacts saved", Toast.LENGTH_SHORT).show()
                                },
                                modifier = Modifier.fillMaxWidth(),
                                border = BorderStroke(1.dp, TdotBlue),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text("Save Numbers", color = TdotBlue, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    // 3. Pre-Trip Truck Checklist (resets daily)
                    Surface(
                        color = TdotCard,
                        border = BorderStroke(1.dp, TdotBorder),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "DAILY PRE-TRIP CHECKLIST (${checkedItems.size}/${FieldToolsStore.preTripItems.size})",
                                color = TdotAmber,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 12.sp
                            )
                            Spacer(Modifier.height(4.dp))
                            FieldToolsStore.preTripItems.forEach { item ->
                                val isChecked = item in checkedItems
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            val next = if (isChecked) checkedItems - item else checkedItems + item
                                            checkedItems = next
                                            store.saveCheckedItems(next)
                                        }
                                        .padding(vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Checkbox(
                                        checked = isChecked,
                                        onCheckedChange = { checked ->
                                            val next = if (checked) checkedItems + item else checkedItems - item
                                            checkedItems = next
                                            store.saveCheckedItems(next)
                                        },
                                        colors = CheckboxDefaults.colors(
                                            checkedColor = TdotGreen,
                                            checkmarkColor = Color(0xFF052E16)
                                        )
                                    )
                                    Text(
                                        text = item,
                                        color = if (isChecked) TdotGreen else TdotText,
                                        fontSize = 14.sp,
                                        fontWeight = if (isChecked) FontWeight.Bold else FontWeight.Normal
                                    )
                                }
                            }
                        }
                    }

                    // 4. Quick Follow-Up Call Templates
                    Surface(
                        color = TdotCard,
                        border = BorderStroke(1.dp, TdotBorder),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "FOLLOW-UP RADIO TEMPLATES",
                                color = TdotAmber,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 12.sp
                            )
                            FieldToolsStore.quickCallTemplates.forEach { (title, text) ->
                                Surface(
                                    onClick = { copyToClipboard(context, title, text) },
                                    color = TdotNavy,
                                    border = BorderStroke(1.dp, TdotBorder),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(title, color = TdotAmber, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                            Text(text, color = TdotText, fontSize = 13.sp)
                                        }
                                        Icon(
                                            Icons.Default.ContentCopy,
                                            contentDescription = "Copy $title",
                                            tint = TdotBlue,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // 5. Version Info & Changelog footer
                    Surface(
                        onClick = { showVersionInfo = true },
                        color = TdotCard,
                        border = BorderStroke(1.dp, TdotBorder),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "TDOT Rural IMS v$installedVersion (Build $installedCode)",
                                    color = TdotText,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                )
                                Text(
                                    text = "Tap to view version info & full changelog",
                                    color = TdotTextMuted,
                                    fontSize = 11.sp
                                )
                            }
                            Text(
                                text = "History →",
                                color = TdotAmber,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 12.sp
                            )
                        }
                    }

                    Spacer(Modifier.height(16.dp))
                }
            }
        }
    }
}

@Composable
private fun EditablePhoneRow(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    onDial: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            label = { Text(label, fontSize = 12.sp) },
            colors = fieldColors(),
            shape = RoundedCornerShape(8.dp),
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
            modifier = Modifier.weight(1f)
        )
        Spacer(Modifier.width(8.dp))
        IconButton(onClick = onDial) {
            Icon(Icons.Default.Call, contentDescription = "Call $label", tint = TdotGreen)
        }
    }
}

@Composable
internal fun ShiftAssignmentDialog(
    title: String,
    initialDriver: String,
    initialTruck: String,
    initialRegion: Int = 0,
    initialRoute: String,
    initialMileage: String = "",
    onConfirm: (driver: String, truck: String, regionNumber: Int, route: String, startingMileage: Double?) -> Unit,
    onDismiss: () -> Unit
) {
    var driver by remember { mutableStateOf(initialDriver) }
    var truck by remember { mutableStateOf(initialTruck) }
    var selectedRegion by remember { mutableStateOf(if (initialRegion in 1..4) initialRegion else 1) }
    var route by remember { mutableStateOf(initialRoute) }
    var mileageText by remember { mutableStateOf(initialMileage) }

    val regionLabels = TdotRegions.all.map { it.label }
    val selectedRegionLabel = TdotRegions.byNumber(selectedRegion)?.label ?: regionLabels.first()
    val corridorOptions = TdotRegions.corridorsForRegion(selectedRegion)
    val selectedCorridorDisplay = route.takeIf { it in corridorOptions }.orEmpty()

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            color = TdotCard,
            border = BorderStroke(1.dp, TdotBorder),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(title, color = TdotAmber, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
                Text(
                    "Shown on your truck pin and focuses your map/alerts while tracking the 250-mile limit.",
                    color = TdotTextMuted,
                    fontSize = 12.sp
                )
                OutlinedTextField(
                    value = driver,
                    onValueChange = { driver = it },
                    label = { Text("Your name") },
                    placeholder = { Text("e.g. J. Smith", color = TdotTextMuted) },
                    colors = fieldColors(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                val shiftContext = LocalContext.current
                val shiftScope = rememberCoroutineScope()
                OutlinedButton(
                    onClick = {
                        shiftScope.launch {
                            val sched = ScheduleRepository.fetchLive(shiftContext).getOrNull()
                                ?: ScheduleRepository.loadCached(shiftContext)
                            val match = sched?.findTodayRouteForDriver(driver)
                            if (match != null) {
                                selectedRegion = 1
                                val matchedCorridor = TdotRegions.corridorsForRegion(1).firstOrNull {
                                    val normalized = match.route.replace("Exits", "Exit").replace("-", "–")
                                    it.replace(" ", "").contains(normalized.replace(" ", ""), ignoreCase = true) ||
                                        (match.route.contains("140") && it.contains("140"))
                                }
                                route = matchedCorridor ?: match.route
                                Toast.makeText(
                                    shiftContext,
                                    "Matched today's ${match.shift} shift: ${match.route}",
                                    Toast.LENGTH_SHORT
                                ).show()
                            } else {
                                Toast.makeText(
                                    shiftContext,
                                    "No shift found today for \"$driver\"",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        }
                    },
                    enabled = driver.trim().length >= 2,
                    border = BorderStroke(1.dp, TdotBlue),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth().height(38.dp)
                ) {
                    Text("Fill Route from Today's Schedule", color = TdotBlue, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
                OutlinedTextField(
                    value = truck,
                    onValueChange = { truck = it.uppercase(Locale.US) },
                    label = { Text("Truck / unit number") },
                    placeholder = { Text("e.g. R1-12", color = TdotTextMuted) },
                    colors = fieldColors(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                BigDropdownField(
                    label = "Region",
                    selectedValue = selectedRegionLabel,
                    options = regionLabels,
                    onSelected = { label ->
                        val nextNum = TdotRegions.all.firstOrNull { it.label == label }?.number ?: 1
                        if (nextNum != selectedRegion) {
                            selectedRegion = nextNum
                            route = ""
                        }
                    }
                )
                BigDropdownField(
                    label = "Rural HELP Route (Region $selectedRegion)",
                    selectedValue = selectedCorridorDisplay,
                    options = corridorOptions,
                    onSelected = { chosen ->
                        route = chosen
                    }
                )
                OutlinedTextField(
                    value = mileageText,
                    onValueChange = { raw -> mileageText = raw.filter { it.isDigit() || it == '.' } },
                    label = { Text("Starting odometer / mileage") },
                    placeholder = { Text("e.g. 124500", color = TdotTextMuted) },
                    colors = fieldColors(),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f),
                        border = BorderStroke(1.dp, TdotBorder),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text("Cancel", color = TdotText)
                    }
                    Button(
                        onClick = { onConfirm(driver, truck, selectedRegion, route, mileageText.toDoubleOrNull()) },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = TdotGreen, contentColor = Color(0xFF052E16)),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text("Start", fontWeight = FontWeight.ExtraBold)
                    }
                }
            }
        }
    }
}

@Composable
internal fun SwitchTruckDialog(
    currentTruck: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var truck by remember { mutableStateOf(currentTruck) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            color = TdotCard,
            border = BorderStroke(1.dp, TdotBorder),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Switch Truck", color = TdotAmber, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
                Text(
                    "Updates your unit number immediately without ending your shift.",
                    color = TdotTextMuted,
                    fontSize = 12.sp
                )
                OutlinedTextField(
                    value = truck,
                    onValueChange = { truck = it.uppercase(Locale.US) },
                    label = { Text("New truck / unit number") },
                    placeholder = { Text("e.g. R1-15", color = TdotTextMuted) },
                    colors = fieldColors(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f),
                        border = BorderStroke(1.dp, TdotBorder),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text("Cancel", color = TdotText)
                    }
                    Button(
                        onClick = { onConfirm(truck) },
                        enabled = truck.isNotBlank(),
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = TdotAmber, contentColor = Color(0xFF0B1120)),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text("Update", fontWeight = FontWeight.ExtraBold)
                    }
                }
            }
        }
    }
}
