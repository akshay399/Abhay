package com.example.data.local

import android.content.Context
import com.example.R
import com.example.data.model.GuideArticle
import com.example.data.model.GuideCategory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray

class FarmGuideRepository(private val context: Context) {

    suspend fun loadGuideArticles(): List<GuideArticle> = withContext(Dispatchers.IO) {
        val rawText = context.resources.openRawResource(R.raw.farm_guide_db)
            .bufferedReader()
            .use { it.readText() }
        val array = JSONArray(rawText)
        (0 until array.length()).mapNotNull { index ->
            val obj = array.optJSONObject(index) ?: return@mapNotNull null
            val cat = runCatching {
                GuideCategory.valueOf(obj.optString("category", "DISEASE"))
            }.getOrDefault(GuideCategory.DISEASE)
            GuideArticle(
                id = obj.optString("id", "guide_$index"),
                category = cat,
                titleEn = obj.optString("titleEn"),
                titleHi = obj.optString("titleHi"),
                titleMr = obj.optString("titleMr"),
                summaryEn = obj.optString("summaryEn"),
                summaryHi = obj.optString("summaryHi"),
                summaryMr = obj.optString("summaryMr"),
                pointsEn = parseStringArray(obj.optJSONArray("pointsEn")),
                pointsHi = parseStringArray(obj.optJSONArray("pointsHi")),
                pointsMr = parseStringArray(obj.optJSONArray("pointsMr"))
            )
        }
    }

    private fun parseStringArray(array: JSONArray?): List<String> {
        if (array == null) return emptyList()
        return (0 until array.length()).mapNotNull { i ->
            array.optString(i).takeIf { it.isNotBlank() }
        }
    }
}
