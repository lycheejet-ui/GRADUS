package com.gradus.app.data

import android.content.Context
import org.json.JSONObject

data class ExerciseHelp(
    val imageFile: String? = null,
    val summary: String? = null,
    val setup: String? = null,
    val concentric: String? = null,
    val eccentric: String? = null,
    val peak: String? = null,
    val technique: String? = null,
    val breathing: String? = null,
    val tempo: String? = null,
    val mistakes: List<String> = emptyList(),
)

object ExerciseHelpCatalog {
    fun load(context: Context): Map<String, ExerciseHelp> = runCatching {
        val json = context.assets.open("exercise_details.json").bufferedReader().use { it.readText() }
        val root = JSONObject(json)
        buildMap {
            val keys = root.keys()
            while (keys.hasNext()) {
                val id = keys.next()
                val item = root.getJSONObject(id)
                val mistakes = item.optJSONArray("mistakes")?.let { list ->
                    (0 until list.length()).mapNotNull { index -> list.optString(index).takeIf(String::isNotBlank) }
                }.orEmpty()
                put(id, ExerciseHelp(
                    imageFile = item.optString("image").takeIf(String::isNotBlank),
                    summary = item.optString("summary").takeIf(String::isNotBlank),
                    setup = item.optString("setup").takeIf(String::isNotBlank),
                    concentric = item.optString("concentric").takeIf(String::isNotBlank),
                    eccentric = item.optString("eccentric").takeIf(String::isNotBlank),
                    peak = item.optString("peak").takeIf(String::isNotBlank),
                    technique = item.optString("technique").takeIf(String::isNotBlank),
                    breathing = item.optString("breathing").takeIf(String::isNotBlank),
                    tempo = item.optString("tempo").takeIf(String::isNotBlank),
                    mistakes = mistakes,
                ))
            }
        }
    }.getOrDefault(emptyMap())
}
