package com.tdot.incidentassist.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * Persists user-entered custom vehicle colors, makes, and models per make
 * so they remain selectable across future stops.
 */
class CustomOptionsStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    companion object {
        private const val PREFS_NAME = "tdot_custom_vehicle_options"
        private const val KEY_COLORS = "custom_colors"
        private const val KEY_MAKES = "custom_makes"
        private const val KEY_MODELS_BY_MAKE = "custom_models_by_make"
    }

    fun loadColors(): List<String> = readList(KEY_COLORS)

    fun loadMakes(): List<String> = readList(KEY_MAKES)

    fun loadModelsByMake(): Map<String, List<String>> {
        val raw = prefs.getString(KEY_MODELS_BY_MAKE, null) ?: return emptyMap()
        return try {
            val obj = JSONObject(raw)
            val result = mutableMapOf<String, List<String>>()
            obj.keys().forEach { key ->
                val arr = obj.optJSONArray(key) ?: return@forEach
                val models = mutableListOf<String>()
                for (i in 0 until arr.length()) {
                    val value = arr.optString(i, "").trim()
                    if (value.isNotEmpty()) models.add(value)
                }
                if (models.isNotEmpty()) result[key] = models
            }
            result
        } catch (_: Exception) {
            emptyMap()
        }
    }

    fun addColor(color: String): List<String> {
        val cleaned = normalizeLabel(color)
        if (cleaned.isEmpty()) return loadColors()
        val updated = mergeUnique(loadColors(), cleaned)
        writeList(KEY_COLORS, updated)
        return updated
    }

    fun addMake(make: String): List<String> {
        val cleaned = normalizeLabel(make)
        if (cleaned.isEmpty()) return loadMakes()
        val updated = mergeUnique(loadMakes(), cleaned)
        writeList(KEY_MAKES, updated)
        return updated
    }

    fun addModel(make: String, model: String): Map<String, List<String>> {
        val makeKey = make.trim().lowercase()
        val cleanedModel = normalizeLabel(model)
        if (makeKey.isEmpty() || cleanedModel.isEmpty()) return loadModelsByMake()
        val current = loadModelsByMake().toMutableMap()
        val updatedForMake = mergeUnique(current[makeKey].orEmpty(), cleanedModel)
        current[makeKey] = updatedForMake

        val obj = JSONObject()
        current.forEach { (k, list) ->
            obj.put(k, JSONArray(list))
        }
        prefs.edit().putString(KEY_MODELS_BY_MAKE, obj.toString()).apply()
        return current
    }

    private fun readList(key: String): List<String> {
        val raw = prefs.getString(key, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val value = arr.optString(i, "").trim()
                    if (value.isNotEmpty()) add(value)
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun writeList(key: String, values: List<String>) {
        prefs.edit().putString(key, JSONArray(values).toString()).apply()
    }

    private fun mergeUnique(existing: List<String>, candidate: String): List<String> {
        if (existing.any { it.equals(candidate, ignoreCase = true) }) return existing
        return (existing + candidate).sortedBy { it.lowercase() }
    }

    private fun normalizeLabel(raw: String): String =
        raw.trim().split(Regex("\\s+")).filter { it.isNotBlank() }.joinToString(" ")
}
