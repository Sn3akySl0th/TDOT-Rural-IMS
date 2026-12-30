package com.tdot.incidentassist.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream

data class ErgGuideInfo(
    val guideNumber: String,
    val pageIndex: Int, // 0-based index in erg2024.pdf
    val title: String
)

data class ErgEntry(
    val id: String,
    val guide: String,
    val polymerizes: Boolean,
    val name: String,
    val isGreenHighlight: Boolean,
    val table1PageIndex: Int // 0-based page in erg2024.pdf, or -1 if not in Table 1
)

data class ErgQuickChart(
    val label: String,
    val subtitle: String,
    val pageIndex: Int // 0-based index in erg2024.pdf
)

/**
 * Offline repository for the bundled 2024 Emergency Response Guidebook (ERG 2024).
 * Searches 2,767 UN/NA entries and opens the exact official printed pages via Android's PdfRenderer.
 */
object ErgRepository {
    const val PDF_ASSET_NAME = "erg2024.pdf"
    private const val INDEX_ASSET_NAME = "erg2024_index.json"

    // Exact 0-based page indices verified against ERG2024-Eng-Web-a.pdf (printed page + 1)
    val quickCharts: List<ErgQuickChart> = listOf(
        ErgQuickChart("How to Use", "Flowchart & guide selection", 2),
        ErgQuickChart("Placards & Labels", "Diamond symbols → Guide #", 9),
        ErgQuickChart("Rail Car Chart", "Tank & hopper silhouettes", 11),
        ErgQuickChart("Road Trailer Chart", "Highway cargo tank IDs", 14),
        ErgQuickChart("General First Aid", "Initial exposure care", 151),
        ErgQuickChart("Table 1 Intro", "Isolation & downwind zones", 289),
        ErgQuickChart("Table 2 (Water)", "Water-reactive toxic gases", 335),
        ErgQuickChart("EV / Lithium Fires", "Electric vehicle battery fires", 357),
        ErgQuickChart("BLEVE Safety", "Tank explosion precautions", 358),
        ErgQuickChart("Emergency #s", "24-hour response centers", 389)
    )

    @Volatile
    private var cachedGuides: Map<String, ErgGuideInfo>? = null

    @Volatile
    private var cachedEntries: List<ErgEntry>? = null

    suspend fun ensureLoaded(context: Context): Pair<Map<String, ErgGuideInfo>, List<ErgEntry>> =
        withContext(Dispatchers.IO) {
            val g = cachedGuides
            val e = cachedEntries
            if (g != null && e != null) return@withContext g to e

            val raw = context.assets.open(INDEX_ASSET_NAME).bufferedReader().use { it.readText() }
            val root = JSONObject(raw)

            val guidesJson = root.getJSONObject("guides")
            val guidesMap = mutableMapOf<String, ErgGuideInfo>()
            val keys = guidesJson.keys()
            while (keys.hasNext()) {
                val num = keys.next()
                val obj = guidesJson.getJSONObject(num)
                guidesMap[num] = ErgGuideInfo(
                    guideNumber = num,
                    pageIndex = obj.getInt("page"),
                    title = obj.optString("title", "Emergency Guide $num")
                )
            }

            val entriesJson = root.getJSONArray("entries")
            val entriesList = ArrayList<ErgEntry>(entriesJson.length())
            for (i in 0 until entriesJson.length()) {
                val obj = entriesJson.getJSONObject(i)
                entriesList.add(
                    ErgEntry(
                        id = obj.getString("id"),
                        guide = obj.getString("guide"),
                        polymerizes = obj.optBoolean("p", false),
                        name = obj.getString("name"),
                        isGreenHighlight = obj.optBoolean("green", false),
                        table1PageIndex = obj.optInt("t1", -1)
                    )
                )
            }

            cachedGuides = guidesMap
            cachedEntries = entriesList
            guidesMap to entriesList
        }

    fun search(entries: List<ErgEntry>, query: String, limit: Int = 60): List<ErgEntry> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) {
            // Show the most common highway hazmat IDs right away for fast access
            val commonIds = listOf("1203", "1202", "1075", "1993", "1005", "1017", "1789", "1830", "1977", "3480")
            val seen = mutableSetOf<String>()
            return commonIds.mapNotNull { id ->
                entries.firstOrNull { it.id == id && seen.add(it.id) }
            }
        }
        // Strip optional "UN" / "NA" prefix when searching numeric placard IDs
        val idQuery = q.removePrefix("un").removePrefix("na").trim()
        val isNumeric = idQuery.isNotEmpty() && idQuery.all { it.isDigit() }
        return if (isNumeric) {
            entries.filter { it.id.startsWith(idQuery) || it.guide.startsWith(idQuery) }
                .sortedWith(compareBy({ !it.id.startsWith(idQuery) }, { it.id }, { it.name }))
                .take(limit)
        } else {
            entries.filter {
                it.name.lowercase().contains(q) || it.id.contains(q)
            }.sortedWith(compareBy({ !it.name.lowercase().startsWith(q) }, { it.name }))
                .take(limit)
        }
    }

    /**
     * Copies the bundled PDF once to cacheDir so Android's PdfRenderer can open a ParcelFileDescriptor.
     */
    suspend fun ensurePdfFile(context: Context): File = withContext(Dispatchers.IO) {
        val outFile = File(context.cacheDir, PDF_ASSET_NAME)
        if (outFile.exists() && outFile.length() > 1_000_000L) return@withContext outFile
        context.assets.open(PDF_ASSET_NAME).use { input ->
            FileOutputStream(outFile).use { output ->
                input.copyTo(output)
            }
        }
        outFile
    }
}
