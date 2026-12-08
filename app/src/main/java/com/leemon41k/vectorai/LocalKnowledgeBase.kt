package com.leemon41k.vectorai

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * Bundled bilingual offline reference libraries.
 * Matching excerpts are supplied to Gemini as supporting context; they do not
 * replace the cloud model or guarantee that a fact is current.
 */
internal object LocalKnowledgeBase {
    private val ASSET_PATHS = listOf(
        "knowledge/knowledge_ru.json",
        "knowledge/knowledge_ru_extra.json",
        "knowledge/knowledge_en.json"
    )
    private const val MAX_CONTEXT_CHARS = 9_000

    private data class Entry(
        val language: String,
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

        val preferredLanguage = detectLanguage(question)
        val ranked = loadEntries(context.applicationContext).map { entry ->
            val score = entry.keywords.sumOf { keyword ->
                when {
                    normalized.contains(keyword) -> 4
                    words.any { word -> word == keyword || word.startsWith(keyword) || keyword.startsWith(word) } -> 2
                    else -> 0
                }
            }
            val languageBonus = if (entry.language == preferredLanguage) 3 else 0
            entry to (score + languageBonus)
        }.filter { it.second > 3 }
            .sortedByDescending { it.second }
            .take(4)

        if (ranked.isEmpty()) return ""
        val languageHint = if (preferredLanguage == "en") {
            "The user's question is in English. Prefer English excerpts and answer in English unless asked otherwise."
        } else {
            "Вопрос пользователя на русском. Предпочитай русскоязычные фрагменты и отвечай по-русски, если не попросили иначе."
        }
        val result = StringBuilder(
            "VECTORAI OFFLINE REFERENCE LIBRARIES. $languageHint " +
                "Use excerpts as supporting reference only. If information may be outdated or is insufficient, say so.\n"
        )
        for ((entry, _) in ranked) {
            val block = "\n[${entry.category}]\n${entry.content}\n"
            if (result.length + block.length > MAX_CONTEXT_CHARS) break
            result.append(block)
        }
        return result.toString().takeIf { it.isNotBlank() } ?: ""
    }

    private fun loadEntries(context: Context): List<Entry> {
        cachedEntries?.let { return it }
        return synchronized(this) {
            cachedEntries?.let { return@synchronized it }
            val loaded = ASSET_PATHS.flatMap { path ->
                try {
                    val root = JSONObject(
                        context.assets.open(path).bufferedReader(Charsets.UTF_8).use { it.readText() }
                    )
                    val language = root.optString("language", "ru")
                    val array = root.optJSONArray("entries") ?: JSONArray()
                    (0 until array.length()).mapNotNull { index ->
                        val item = array.optJSONObject(index) ?: return@mapNotNull null
                        val keywordsArray = item.optJSONArray("keywords") ?: JSONArray()
                        val keywords = (0 until keywordsArray.length())
                            .mapNotNull { keywordsArray.optString(it).takeIf(String::isNotBlank) }
                            .map(::normalize)
                        val content = item.optString("content").trim()
                        if (content.isBlank() || keywords.isEmpty()) null
                        else Entry(language, item.optString("category", "Reference"), keywords, content)
                    }
                } catch (_: Exception) {
                    emptyList()
                }
            }
            cachedEntries = loaded
            loaded
        }
    }

    private fun detectLanguage(value: String): String {
        val cyrillic = value.count { it in '\u0400'..'\u04FF' }
        val latin = value.count { it in 'A'..'Z' || it in 'a'..'z' }
        return if (latin > cyrillic) "en" else "ru"
    }

    private fun normalize(value: String): String =
        value.lowercase()
            .replace('ё', 'е')
            .replace(Regex("[^\\p{L}\\p{N} ]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
}
