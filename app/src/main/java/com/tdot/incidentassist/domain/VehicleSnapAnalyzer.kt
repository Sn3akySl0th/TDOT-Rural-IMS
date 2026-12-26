package com.tdot.incidentassist.domain

import android.graphics.Bitmap
import android.graphics.Color
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.label.ImageLabeling
import com.google.mlkit.vision.label.defaults.ImageLabelerOptions
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.tasks.await
import kotlin.math.abs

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
 * Strictly operates on an in-memory Bitmap and NEVER writes or saves the image to disk.
 * Fields that cannot be read with reasonable confidence remain null (never invented).
 */
object VehicleSnapAnalyzer {
    private val ignoredPlateWords = setOf(
        "TENNESSEE", "KENTUCKY", "GEORGIA", "ALABAMA", "VIRGINIA", "CAROLINA",
        "NORTH", "SOUTH", "MISSISSIPPI", "ARKANSAS", "MISSOURI", "INDIANA",
        "OHIO", "FLORIDA", "TEXAS", "VOLUNTEER", "STATE", "TNGOV", "IN GOD",
        "TRUST", "WE", "COUNTY", "COMMERCIAL", "APPORTIONED", "TRUCK", "AUTO"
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

    suspend fun analyzeBitmap(bitmap: Bitmap): VehicleSnapSuggestion {
        val image = InputImage.fromBitmap(bitmap, 0)

        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        val labeler = ImageLabeling.getClient(
            ImageLabelerOptions.Builder().setConfidenceThreshold(0.55f).build()
        )

        val textResult = runCatching { recognizer.process(image).await() }.getOrNull()
        val labelResult = runCatching { labeler.process(image).await() }.getOrNull()

        val allLines = textResult?.textBlocks
            ?.flatMap { it.lines }
            ?.map { it.text.trim() }
            ?: emptyList()

        val fullTextUpper = allLines.joinToString(" ").uppercase()

        val detectedPlate = extractPlateCandidate(allLines)
        val suggestedMake = detectMake(fullTextUpper)
        val suggestedModel = if (suggestedMake != null) detectModel(suggestedMake, fullTextUpper) else null
        val suggestedBodyType = detectBodyType(labelResult?.map { it.text } ?: emptyList())
        val suggestedColor = estimateDominantVehicleColor(bitmap)

        val notes = buildList {
            if (detectedPlate != null) add("Plate read — confirm below")
            if (suggestedMake != null) add("Make text matched: $suggestedMake")
            if (suggestedModel != null) add("Model text matched: $suggestedModel")
            if (suggestedColor != null) add("Color estimate: $suggestedColor")
            if (suggestedBodyType != null) add("Body type: $suggestedBodyType")
            if (isEmpty()) add("No fields read clearly — enter manually.")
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
        val plateRegex = Regex("^[A-Z0-9][A-Z0-9\\-\\s]{3,8}[A-Z0-9]$")
        val candidates = mutableListOf<Pair<String, Int>>()

        for (raw in lines) {
            val upper = raw.uppercase().trim()
            if (ignoredPlateWords.any { upper == it || upper.contains(it) && upper.length > 8 }) continue
            if (!plateRegex.matches(upper)) continue
            val compact = upper.replace(" ", "").replace("-", "")
            if (compact.length !in 5..8) continue
            val hasLetter = compact.any { it.isLetter() }
            val hasDigit = compact.any { it.isDigit() }
            // Score higher when both letters and digits appear (typical plate format)
            val score = when {
                hasLetter && hasDigit && compact.length in 6..7 -> 10
                hasLetter && hasDigit -> 8
                compact.length == 7 -> 3
                else -> 1
            }
            if (score >= 3) {
                candidates.add(compact to score)
            }
        }
        return candidates.maxByOrNull { it.second }?.first
    }

    private fun detectMake(fullTextUpper: String): String? {
        val aliases = mapOf(
            "CHEVY" to "Chevrolet",
            "MERCEDES" to "Mercedes-Benz",
            "VW" to "Volkswagen"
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

    private fun detectModel(make: String, fullTextUpper: String): String? {
        val models = ReferenceData.makesAndModels[make] ?: return null
        return models.firstOrNull { model ->
            val key = model.uppercase()
            key.length >= 3 && Regex("\\b${Regex.escape(key)}\\b").containsMatchIn(fullTextUpper)
        }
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

    /**
     * Samples the center band of the photo (where the rear tailgate/trunk usually sits)
     * and maps average HSV to a coarse common vehicle color. Returns null if ambiguous.
     */
    private fun estimateDominantVehicleColor(bitmap: Bitmap): String? {
        val w = bitmap.width
        val h = bitmap.height
        if (w < 20 || h < 20) return null

        val xStart = (w * 0.25).toInt()
        val xEnd = (w * 0.75).toInt()
        val yStart = (h * 0.25).toInt()
        val yEnd = (h * 0.65).toInt()
        val stepX = ((xEnd - xStart) / 24).coerceAtLeast(1)
        val stepY = ((yEnd - yStart) / 24).coerceAtLeast(1)

        var rSum = 0L
        var gSum = 0L
        var bSum = 0L
        var count = 0

        var y = yStart
        while (y < yEnd) {
            var x = xStart
            while (x < xEnd) {
                val px = bitmap.getPixel(x, y)
                rSum += Color.red(px)
                gSum += Color.green(px)
                bSum += Color.blue(px)
                count++
                x += stepX
            }
            y += stepY
        }
        if (count == 0) return null

        val r = (rSum / count).toInt()
        val g = (gSum / count).toInt()
        val b = (bSum / count).toInt()
        val hsv = FloatArray(3)
        Color.RGBToHSV(r, g, b, hsv)
        val hue = hsv[0]
        val sat = hsv[1]
        val valB = hsv[2]

        return when {
            sat < 0.14f && valB > 0.78f -> "White"
            sat < 0.14f && valB > 0.56f -> "Silver"
            sat < 0.14f && valB > 0.28f -> "Gray"
            sat < 0.18f && valB <= 0.28f -> "Black"
            hue < 18f || hue >= 340f -> if (valB < 0.45f) "Maroon" else "Red"
            hue in 18f..45f -> if (sat > 0.5f && valB > 0.55f) "Orange" else "Tan"
            hue in 45f..70f -> if (valB > 0.65f) "Yellow" else "Gold"
            hue in 70f..165f -> if (valB < 0.45f) "Dark Green" else "Green"
            hue in 165f..255f -> if (valB < 0.45f) "Dark Blue" else "Blue"
            hue in 255f..340f -> "Purple"
            else -> null
        }
    }
}
