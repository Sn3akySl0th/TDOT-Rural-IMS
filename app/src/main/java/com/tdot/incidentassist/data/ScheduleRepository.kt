package com.tdot.incidentassist.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.concurrent.TimeUnit

data class ScheduleEntry(
    val shift: String,
    val route: String,
    val driversByDay: List<String> // index 0 = Sun ... 6 = Sat
) {
    val isOnCall: Boolean get() = shift.equals("on call", ignoreCase = true)
}

data class Region1Schedule(
    val weekTab: String,
    val dayHeaders: List<String>,
    val entries: List<ScheduleEntry>,
    val fetchedAtMillis: Long = System.currentTimeMillis()
) {
    val onCallEntries: List<ScheduleEntry> get() = entries.filter { it.isOnCall }
    val shiftEntries: List<ScheduleEntry> get() = entries.filter { !it.isOnCall }

    fun findTodayRouteForDriver(driverName: String, dayIndex: Int = todayDayIndex()): ScheduleEntry? {
        val needle = driverName.trim().lowercase().substringAfterLast(" ")
        if (needle.length < 2) return null
        return shiftEntries.firstOrNull { e ->
            e.driversByDay.getOrNull(dayIndex).orEmpty().lowercase().contains(needle)
        }
    }

    companion object {
        fun todayDayIndex(): Int {
            return (Calendar.getInstance().get(Calendar.DAY_OF_WEEK) - 1).coerceIn(0, 6)
        }

        /**
         * Generates Sun-Sat week tab names like "12/20-12/26", "12/27-01/02", "01/03-01/09".
         */
        fun weekTabNameForOffset(weekOffset: Int): String {
            val fmt = SimpleDateFormat("MM/dd", Locale.US)
            val cal = Calendar.getInstance()
            cal.set(Calendar.DAY_OF_WEEK, Calendar.SUNDAY)
            cal.add(Calendar.WEEK_OF_YEAR, weekOffset)
            val start = fmt.format(cal.time)
            cal.add(Calendar.DAY_OF_YEAR, 6)
            val end = fmt.format(cal.time)
            return "$start-$end"
        }

        fun nearbyWeekTabs(): List<String> = (-1..4).map { weekTabNameForOffset(it) }
    }
}

object ScheduleRepository {
    const val SHEET_VIEW_URL =
        "https://docs.google.com/spreadsheets/d/1yAUdYmA6xP4x-laedpdGPz95rP170VIKvyruIlek7IM/edit?usp=sharing"
    private const val SHEET_CSV_BASE =
        "https://docs.google.com/spreadsheets/d/1yAUdYmA6xP4x-laedpdGPz95rP170VIKvyruIlek7IM/gviz/tq?tqx=out:csv"

    private const val PREFS_NAME = "tdot_schedule_cache"

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .build()

    fun loadCached(context: Context, weekTab: String = Region1Schedule.weekTabNameForOffset(0)): Region1Schedule? {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val csv = prefs.getString("csv_$weekTab", null) ?: return null
        val time = prefs.getLong("time_$weekTab", 0L)
        return parseCsv(csv, weekTab, time)
    }

    suspend fun fetchLive(
        context: Context,
        weekTab: String = Region1Schedule.weekTabNameForOffset(0)
    ): Result<Region1Schedule> = withContext(Dispatchers.IO) {
        try {
            // Try exact MM/dd-MM/dd tab name first; fall back to unpadded M/d-M/d if needed
            val candidates = listOf(weekTab, unpadTabName(weekTab)).distinct()
            var lastError = "Schedule tab not found"
            for (tab in candidates) {
                val url = "$SHEET_CSV_BASE&sheet=${URLEncoder.encode(tab, "UTF-8")}"
                val req = Request.Builder().url(url).get().build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        lastError = "Schedule HTTP ${resp.code}"
                        return@use
                    }
                    val csv = resp.body?.string().orEmpty()
                    if (csv.isBlank()) {
                        lastError = "Empty schedule response"
                        return@use
                    }
                    val parsed = parseCsv(csv, weekTab, System.currentTimeMillis())
                    // Google returns the FIRST sheet tab silently when &sheet= doesn't match;
                    // verify the date header actually matches this week!
                    if (parsed.entries.isNotEmpty() && tabMatchesHeader(weekTab, parsed.dayHeaders)) {
                        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                            .edit()
                            .putString("csv_$weekTab", csv)
                            .putLong("time_$weekTab", parsed.fetchedAtMillis)
                            .apply()
                        return@withContext Result.success(parsed)
                    } else if (parsed.entries.isNotEmpty()) {
                        lastError = "Tab \"$weekTab\" not found (got ${parsed.dayHeaders.firstOrNull().orEmpty()})"
                    }
                }
            }
            Result.failure(Exception(lastError))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun unpadTabName(tab: String): String {
        return tab.split("-").joinToString("-") { part ->
            part.split("/").joinToString("/") { n -> n.trimStart('0').ifEmpty { "0" } }
        }
    }

    private fun tabMatchesHeader(tab: String, dayHeaders: List<String>): Boolean {
        val startPart = tab.substringBefore("-") // e.g. "12/27"
        val unpaddedStart = startPart.split("/").joinToString("/") { it.trimStart('0').ifEmpty { "0" } }
        val firstHdr = dayHeaders.firstOrNull().orEmpty()
        return firstHdr.contains(startPart) || firstHdr.contains(unpaddedStart)
    }

    private fun parseCsv(csv: String, weekTab: String, fetchedAt: Long): Region1Schedule {
        val rows = parseCsvRows(csv)
        val defaultHeaders = listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")
        val dayHeaders = rows.firstOrNull { r ->
            r.any { it.contains("Sunday", ignoreCase = true) }
        }?.let { hdr ->
            (3..9).mapIndexed { idx, col ->
                hdr.getOrNull(col)?.trim()?.takeIf { it.isNotBlank() } ?: defaultHeaders[idx]
            }
        } ?: defaultHeaders

        val entries = mutableListOf<ScheduleEntry>()
        for (row in rows) {
            val shiftRaw = row.getOrNull(0)?.trim().orEmpty()
            val col1 = row.getOrNull(1)?.trim().orEmpty()
            val col2 = row.getOrNull(2)?.trim().orEmpty()
            val isShiftRow = shiftRaw.contains("0600") || shiftRaw.contains("1400") ||
                shiftRaw.equals("on call", ignoreCase = true)
            if (!isShiftRow) continue

            val routeLabel = when {
                col2.isNotBlank() -> col2
                col1.isNotBlank() -> "I-$col1"
                else -> "On Call"
            }
            val drivers = (3..9).map { col -> row.getOrNull(col)?.trim().orEmpty() }
            if (drivers.any { it.isNotBlank() }) {
                entries.add(
                    ScheduleEntry(
                        shift = shiftRaw.ifBlank { "Shift" },
                        route = routeLabel,
                        driversByDay = drivers
                    )
                )
            }
        }
        return Region1Schedule(
            weekTab = weekTab,
            dayHeaders = dayHeaders,
            entries = entries,
            fetchedAtMillis = fetchedAt
        )
    }

    private fun parseCsvRows(csv: String): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        var currentRow = mutableListOf<String>()
        val field = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < csv.length) {
            val ch = csv[i]
            when {
                ch == '"' -> {
                    if (inQuotes && i + 1 < csv.length && csv[i + 1] == '"') {
                        field.append('"')
                        i++
                    } else {
                        inQuotes = !inQuotes
                    }
                }
                ch == ',' && !inQuotes -> {
                    currentRow.add(field.toString())
                    field.clear()
                }
                (ch == '\n' || ch == '\r') && !inQuotes -> {
                    if (ch == '\r' && i + 1 < csv.length && csv[i + 1] == '\n') i++
                    currentRow.add(field.toString())
                    field.clear()
                    if (currentRow.any { it.isNotBlank() }) rows.add(currentRow)
                    currentRow = mutableListOf()
                }
                else -> field.append(ch)
            }
            i++
        }
        if (field.isNotEmpty() || currentRow.isNotEmpty()) {
            currentRow.add(field.toString())
            if (currentRow.any { it.isNotBlank() }) rows.add(currentRow)
        }
        return rows
    }
}
