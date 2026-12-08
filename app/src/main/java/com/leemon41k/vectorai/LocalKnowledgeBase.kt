package com.leemon41k.vectorai

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * Offline reference library bundled in app/src/main/assets/knowledge.
 * Matching entries are passed to Gemini as supporting context; they do not
 * replace the cloud model and are not presented as guaranteed answers.
 */
internal object LocalKnowledgeBase {
    private const val ASSET_PATH = "knowledge/knowledge_ru.json"
    private const val MAX_CONTEXT_CHARS = 7_000

    private data class Entry(
        val category: String,
        val keywords: List<String>,
        val content: String
    )

    @Volatile
    private var cachedEntries: List<Entry>? = null

    fun findRelevant(context: Context, question: String): String {
        val normalized = normalize(question)
        val words = normalized.split(Regex("\\s+")).filter { it.length >= 3 }.toSet()
        if (words.isEmpty()) return ""

        val entries = loadEntries(context.applicationContext)
        val ranked = entries.map { entry ->
            val score = entry.keywords.sumOf { keyword ->
                when {
                    normalized.contains(keyword) -> 4
                    words.any { word -> word == keyword || word.startsWith(keyword) || keyword.startsWith(word) } -> 2
                    else -> 0
                }
            }
            entry to score
        }.filter { it.second > 0 }
            .sortedByDescending { it.second }
            .take(3)

        if (ranked.isEmpty()) return ""
        val result = StringBuilder("ЛОКАЛЬНАЯ СПРАВОЧНАЯ БИБЛИОТЕКА VECTORAI. Используй только релевантные сведения; если контекста недостаточно или он может быть устаревшим, прямо сообщи об этом.\\n")
        for ((entry, _) in ranked) {
            val block = "\\n[${entry.category}]\\n${entry.content}\\n"
            if (result.length + block.length > MAX_CONTEXT_CHARS) break
            result.append(block)
        }
        return result.toString().takeIf { it.isNotBlank() } ?: ""
    }

    private fun loadEntries(context: Context): List<Entry> {
        cachedEntries?.let { return it }
        return synchronized(this) {
            cachedEntries?.let { return@synchronized it }
            val loaded = try {
                val root = JSONObject(
                    context.assets.open(ASSET_PATH).bufferedReader(Charsets.UTF_8).use { it.readText() }
                )
                val array = root.optJSONArray("entries") ?: JSONArray()
                (0 until array.length()).mapNotNull { index ->
                    val item = array.optJSONObject(index) ?: return@mapNotNull null
                    val keywordsArray = item.optJSONArray("keywords") ?: JSONArray()
                    val keywords = (0 until keywordsArray.length())
                        .mapNotNull { keywordsArray.optString(it).takeIf(String::isNotBlank) }
                        .map(::normalize)
                    val content = item.optString("content").trim()
                    if (content.isBlank() || keywords.isEmpty()) null
                    else Entry(item.optString("category", "Справка"), keywords, content)
                }
            } catch (_: Exception) {
                emptyList()
            }
            cachedEntries = loaded
            loaded
        }
    }

    private fun normalize(value: String): String =
        value.lowercase()
            .replace('ё', 'е')
            .replace(Regex("[^\\p{L}\\p{N} ]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
}
