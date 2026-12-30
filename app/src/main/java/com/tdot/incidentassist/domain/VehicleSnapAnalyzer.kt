package com.tdot.incidentassist.domain

import android.graphics.Bitmap
import android.graphics.Color
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.label.ImageLabeling
import com.google.mlkit.vision.label.defaults.ImageLabelerOptions
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.tasks.await

data class VehicleSnapSuggestion(
    val detectedPlate: String?,       // Requires explicit operator confirmation before use!
    val suggestedColor: String?,
    val suggestedMake: String?,
    val suggestedModel: String?,
    val suggestedBodyType: String?,
    val rawNotes: String
)

/**
 * On-device ML Kit analyzer for a REAR vehicle photo.
 * Operates strictly on an in-memory Bitmap; temporary camera captures are deleted immediately.
 * Fields that cannot be read with reasonable confidence remain null (never invented).
 */
object VehicleSnapAnalyzer {
    private val ignoredPlateWords = setOf(
        "TENNESSEE", "KENTUCKY", "GEORGIA", "ALABAMA", "VIRGINIA", "CAROLINA",
        "NORTH", "SOUTH", "MISSISSIPPI", "ARKANSAS", "MISSOURI", "INDIANA",
        "OHIO", "FLORIDA", "TEXAS", "VOLUNTEER", "STATE", "TNGOV", "TNCOM",
        "INGOD", "TRUST", "GOD", "COUNTY", "COMMERCIAL", "APPORTIONED",
        "TRUCK", "AUTO", "DEALER", "FLEET", "TEMP", "TAG", "EXEMPT",
        "KNOX", "BLOUNT", "DAVIDSON", "SHELBY", "HAMILTON", "RUTHERFORD",
        "WILLIAMSON", "SEVIER", "ANDERSON", "LOUDON", "BRADLEY", "SULLIVAN",
        "WASHINGTON", "SUMNER", "MONTGOMERY", "ROANE", "JEFFERSON", "MONROE",
        "MCMINN", "COCKE", "GREENE", "HAWKINS", "CARTER", "MAURY", "WILSON",
        "JAN", "FEB", "MAR", "APR", "MAY", "JUN", "JUL", "AUG", "SEP", "OCT", "NOV", "DEC"
    )

    private val bodyTypeKeywords = mapOf(
        "suv" to "SUV",
        "truck" to "Pickup / Truck",
        "pickup" to "Pickup",
        "van" to "Van",
        "minivan" to "Minivan",
        "sedan" to "Sedan",
        "coupe" to "Coupe",
        "hatchback" to "Hatchback",
        "bus" to "Bus",
        "motorcycle" to "Motorcycle",
        "trailer" to "Semi / Trailer"
    )

    // Pre-computed normalized model -> (Make, Model) for models that are distinctive even
    // when only a logo emblem (no make text) is on the rear of the car.
    private val uniqueModelLookup: List<Triple<String, String, String>> by lazy {
        val counts = mutableMapOf<String, Int>()
        ReferenceData.makesAndModels.forEach { (_, models) ->
            models.forEach { model ->
                val norm = normalizeBadge(model)
                if (norm.length >= 3) counts[norm] = (counts[norm] ?: 0) + 1
            }
        }
        buildList {
            ReferenceData.makesAndModels.forEach { (make, models) ->
                models.forEach { model ->
                    val norm = normalizeBadge(model)
                    // Avoid short ambiguous numeric-only model badges like "300" or "200" or "1500"
                    val isNumericOnly = norm.all { it.isDigit() }
                    if (norm.length >= 3 && !isNumericOnly && counts[norm] == 1) {
                        add(Triple(norm, make, model))
                    }
                }
            }
        }.sortedByDescending { it.first.length }
    }

    suspend fun analyzeBitmap(bitmap: Bitmap): VehicleSnapSuggestion {
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        val labeler = ImageLabeling.getClient(
            ImageLabelerOptions.Builder().setConfidenceThreshold(0.55f).build()
        )

        val fullImage = InputImage.fromBitmap(bitmap, 0)
        val textResult = runCatching { recognizer.process(fullImage).await() }.getOrNull()
        val labelResult = runCatching { labeler.process(fullImage).await() }.getOrNull()

        val allLines = mutableListOf<String>()
        textResult?.textBlocks?.forEach { block ->
            block.lines.forEach { line ->
                allLines.add(line.text.trim())
                // Also capture contiguous element pairs in case a plate splits across spaces
                val elems = line.elements.map { it.text.trim() }
                if (elems.size >= 2) {
                    for (i in 0 until elems.size - 1) {
                        allLines.add("${elems[i]}${elems[i + 1]}")
                    }
                }
            }
        }

        // Second pass: zoomed lower-center crop helps catch small license plates & rear badges
        var cropLines: List<String> = emptyList()
        if (bitmap.width >= 600 && bitmap.height >= 400) {
            val cropBitmap = runCatching {
                val cx = (bitmap.width * 0.18f).toInt()
                val cy = (bitmap.height * 0.35f).toInt()
                val cw = (bitmap.width * 0.64f).toInt().coerceAtMost(bitmap.width - cx)
                val ch = (bitmap.height * 0.45f).toInt().coerceAtMost(bitmap.height - cy)
                Bitmap.createBitmap(bitmap, cx, cy, cw, ch)
            }.getOrNull()

            if (cropBitmap != null) {
                try {
                    val cropText = runCatching {
                        recognizer.process(InputImage.fromBitmap(cropBitmap, 0)).await()
                    }.getOrNull()
                    cropLines = buildList {
                        cropText?.textBlocks?.forEach { block ->
                            block.lines.forEach { line ->
                                add(line.text.trim())
                                val elems = line.elements.map { it.text.trim() }
                                if (elems.size >= 2) {
                                    for (i in 0 until elems.size - 1) {
                                        add("${elems[i]}${elems[i + 1]}")
                                    }
                                }
                            }
                        }
                    }
                } finally {
                    if (cropBitmap !== bitmap) cropBitmap.recycle()
                }
            }
        }

        val combinedLines = (allLines + cropLines).distinct()
        val fullTextUpper = combinedLines.joinToString(" ").uppercase()
        val compactTokens = combinedLines
            .flatMap { it.split(Regex("\\s+")) }
            .map { normalizeBadge(it) }
            .filter { it.length >= 2 }
            .toSet()

        val detectedPlate = extractPlateCandidate(combinedLines)

        var suggestedMake = detectMake(fullTextUpper)
        var suggestedModel = if (suggestedMake != null) {
            detectModel(suggestedMake, fullTextUpper, compactTokens)
        } else {
            null
        }

        // If Make emblem had no text (e.g., Ford oval / Toyota oval / Chevy bowtie),
        // infer BOTH make and model from a distinctive rear model badge (e.g. CAMRY, F-150, CIVIC).
        if (suggestedModel == null) {
            val inferred = inferMakeAndModelFromBadge(fullTextUpper, compactTokens)
            if (inferred != null) {
                if (suggestedMake == null) suggestedMake = inferred.first
                if (suggestedMake == inferred.first) suggestedModel = inferred.second
            }
        }

        // Exclude detected plate text from re-matching as model/make noise
        val suggestedBodyType = detectBodyType(labelResult?.map { it.text } ?: emptyList())
        val suggestedColor = estimateDominantVehicleColor(bitmap)

        val notes = buildList {
            if (detectedPlate != null) add("Plate read ($detectedPlate) — confirm below")
            if (suggestedMake != null) add("Make: $suggestedMake")
            if (suggestedModel != null) add("Model: $suggestedModel")
            if (suggestedColor != null) add("Color: $suggestedColor")
            if (suggestedBodyType != null) add("Body: $suggestedBodyType")
            if (detectedPlate == null && suggestedMake == null && suggestedModel == null) {
                add("No text badges/plate read clearly — get closer with good lighting (logos without text aren't read).")
            }
        }.joinToString(" • ")

        return VehicleSnapSuggestion(
            detectedPlate = detectedPlate,
            suggestedColor = suggestedColor,
            suggestedMake = suggestedMake,
            suggestedModel = suggestedModel,
            suggestedBodyType = suggestedBodyType,
            rawNotes = notes
        )
    }

    private fun extractPlateCandidate(lines: List<String>): String? {
        val candidates = mutableListOf<Pair<String, Int>>()

        for (raw in lines) {
            val cleaned = raw.uppercase()
                .replace(Regex("^[^A-Z0-9]+|[^A-Z0-9]+$"), "")
                .trim()
            if (cleaned.isEmpty()) continue
            val compact = cleaned.replace(Regex("[\\s\\-·•_.]"), "")
            if (compact.length !in 5..8) continue
            if (!compact.all { it.isLetterOrDigit() }) continue
            if (compact in ignoredPlateWords) continue
            if (ignoredPlateWords.any { word -> word.length >= 5 && compact.contains(word) }) continue
            // Reject pure model/make words masquerading as plates
            if (ReferenceData.makesAndModels.keys.any { normalizeBadge(it) == compact }) continue

            val hasLetter = compact.any { it.isLetter() }
            val hasDigit = compact.any { it.isDigit() }
            val digitCount = compact.count { it.isDigit() }
            val letterCount = compact.count { it.isLetter() }

            // Avoid matching years or phone numbers / pure numbers
            if (digitCount == compact.length) continue
            // Score real US/TN license plate shapes highest (e.g. ABC1234, 123ABCD, AB12345, B74-12C)
            val score = when {
                hasLetter && hasDigit && compact.length == 7 && digitCount in 2..5 && letterCount in 2..5 -> 12
                hasLetter && hasDigit && compact.length == 6 && digitCount in 2..4 -> 10
                hasLetter && hasDigit -> 8
                else -> 0
            }
            if (score > 0) {
                candidates.add(compact to score)
            }
        }
        return candidates.maxByOrNull { it.second }?.first
    }

    private fun detectMake(fullTextUpper: String): String? {
        val aliases = mapOf(
            "CHEVY" to "Chevrolet",
            "MERCEDES" to "Mercedes-Benz",
            "BENZ" to "Mercedes-Benz",
            "VW" to "Volkswagen",
            "INFINITI" to "Nissan"
        )
        for ((alias, make) in aliases) {
            if (Regex("\\b$alias\\b").containsMatchIn(fullTextUpper)) return make
        }
        for (make in ReferenceData.makesAndModels.keys) {
            val key = make.uppercase()
            if (Regex("\\b${Regex.escape(key)}\\b").containsMatchIn(fullTextUpper)) {
                return make
            }
        }
        return null
    }

    private fun detectModel(make: String, fullTextUpper: String, compactTokens: Set<String>): String? {
        val models = ReferenceData.makesAndModels[make] ?: return null
        val normalizedFull = normalizeBadge(fullTextUpper)
        return models.firstOrNull { model ->
            val key = model.uppercase()
            val norm = normalizeBadge(model)
            (key.length >= 3 && Regex("\\b${Regex.escape(key)}\\b").containsMatchIn(fullTextUpper)) ||
                (norm.length >= 3 && (norm in compactTokens || (norm.length >= 4 && normalizedFull.contains(norm))))
        }
    }

    private fun inferMakeAndModelFromBadge(
        fullTextUpper: String,
        compactTokens: Set<String>
    ): Pair<String, String>? {
        val normalizedFull = normalizeBadge(fullTextUpper)
        for ((normModel, make, model) in uniqueModelLookup) {
            val matched = when {
                normModel in compactTokens -> true
                normModel.length >= 5 && normalizedFull.contains(normModel) -> true
                Regex("\\b${Regex.escape(model.uppercase())}\\b").containsMatchIn(fullTextUpper) -> true
                else -> false
            }
            if (matched) return make to model
        }
        // Common shorthand badges where OCR drops hyphens/spaces
        val shorthand = listOf(
            "F150" to ("Ford" to "F-150"),
            "F250" to ("Ford" to "F-250"),
            "F350" to ("Ford" to "F-350"),
            "RAV4" to ("Toyota" to "RAV4"),
            "CRV" to ("Honda" to "CR-V"),
            "HRV" to ("Honda" to "HR-V"),
            "CX5" to ("Mazda" to "CX-5"),
            "CX9" to ("Mazda" to "CX-9"),
            "CX30" to ("Mazda" to "CX-30"),
            "CX50" to ("Mazda" to "CX-50"),
            "4RUNNER" to ("Toyota" to "4Runner")
        )
        for ((token, pair) in shorthand) {
            if (token in compactTokens || normalizedFull.contains(token)) return pair
        }
        return null
    }

    private fun detectBodyType(labels: List<String>): String? {
        val lower = labels.map { it.lowercase() }
        for (label in lower) {
            for ((keyword, display) in bodyTypeKeywords) {
                if (label.contains(keyword)) return display
            }
        }
        return null
    }

    private fun normalizeBadge(text: String): String =
        text.uppercase().replace(Regex("[^A-Z0-9]"), "")

    /**
     * Estimates paint color using an HSV histogram over the lower-mid rear body panels
     * (below the dark rear window glass, avoiding average-RGB muddying that turns
     * white cars with dark windows/shadows into "Silver").
     */
    private fun estimateDominantVehicleColor(bitmap: Bitmap): String? {
        val w = bitmap.width
        val h = bitmap.height
        if (w < 40 || h < 40) return null

        // Sample the painted tailgate/trunk/bumper-side bands rather than the dark rear windshield
        val bands = listOf(
            // Mid-lower painted tailgate left & right of license plate
            intArrayOf((w * 0.22).toInt(), (w * 0.42).toInt(), (h * 0.44).toInt(), (h * 0.68).toInt()),
            intArrayOf((w * 0.58).toInt(), (w * 0.78).toInt(), (h * 0.44).toInt(), (h * 0.68).toInt()),
            // Center trunk lid strip above plate
            intArrayOf((w * 0.32).toInt(), (w * 0.68).toInt(), (h * 0.38).toInt(), (h * 0.50).toInt())
        )

        val buckets = mutableMapOf<String, Int>()
        val hsv = FloatArray(3)
        var totalSamples = 0
        var darkSamples = 0

        for (b in bands) {
            val xStart = b[0]
            val xEnd = b[1]
            val yStart = b[2]
            val yEnd = b[3]
            val stepX = ((xEnd - xStart) / 14).coerceAtLeast(1)
            val stepY = ((yEnd - yStart) / 12).coerceAtLeast(1)

            var y = yStart
            while (y < yEnd) {
                var x = xStart
                while (x < xEnd) {
                    val px = bitmap.getPixel(x, y)
                    Color.RGBToHSV(Color.red(px), Color.green(px), Color.blue(px), hsv)
                    val bucket = classifyPixelColor(hsv[0], hsv[1], hsv[2])
                    if (bucket != null) {
                        totalSamples++
                        if (bucket == "Black") darkSamples++
                        buckets[bucket] = (buckets[bucket] ?: 0) + 1
                    }
                    x += stepX
                }
                y += stepY
            }
        }

        if (totalSamples == 0) return null

        // Only return Black if it's genuinely dominant (>55%), otherwise suppress dark trim/shadow
        val filtered = if (darkSamples < totalSamples * 0.55) {
            buckets.filterKeys { it != "Black" }.ifEmpty { buckets }
        } else {
            buckets
        }

        // Ignore small taillight red flecks if a neutral paint clearly dominates
        val topEntry = filtered.entries.maxByOrNull { it.value } ?: return null
        val denom = filtered.values.sum().coerceAtLeast(1)
        val confidence = topEntry.value.toFloat() / denom
        return if (confidence >= 0.24f) topEntry.key else null
    }

    private fun classifyPixelColor(hue: Float, sat: Float, valB: Float): String? {
        return when {
            // Very low-contrast white/silver/gray/black neutral paint
            // Outdoor shaded white paint commonly reads V = 0.72–0.98 with slight cool sky tint (sat up to 0.16)
            sat < 0.17f && valB >= 0.72f -> "White"
            sat < 0.16f && valB >= 0.50f -> "Silver"
            sat < 0.16f && valB >= 0.25f -> "Gray"
            sat < 0.20f && valB < 0.25f -> "Black"
            // Drop ultra-dark tinted shadows for chromatic checks
            valB < 0.20f -> "Black"
            hue < 18f || hue >= 340f -> if (valB < 0.48f) "Maroon" else "Red"
            hue in 18f..45f -> if (sat > 0.48f && valB > 0.55f) "Orange" else "Tan"
            hue in 45f..70f -> if (valB > 0.65f) "Yellow" else "Gold"
            hue in 70f..165f -> if (valB < 0.45f) "Dark Green" else "Green"
            hue in 165f..255f -> if (valB < 0.45f) "Dark Blue" else "Blue"
            hue in 255f..340f -> "Purple"
            else -> null
        }
    }
}
