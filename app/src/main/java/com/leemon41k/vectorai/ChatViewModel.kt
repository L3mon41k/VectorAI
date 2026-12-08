package com.leemon41k.vectorai

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets
import java.util.Calendar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

data class ChatMessage(
    val isUser: Boolean,
    val text: String
)

data class ChatUiState(
    val modelReady: Boolean = false,
    val isLoading: Boolean = true,
    val isBusy: Boolean = false,
    val error: String? = null,
    val requestsUsed: Int = 0,
    val requestsRemaining: Int = 150,
    val limitReached: Boolean = false
)

class ChatViewModel(application: Application) : AndroidViewModel(application) {
    companion object {
        // Replace this with the URL assigned to your deployed Cloudflare Worker.
        private const val API_URL = "https://vectorai-api.lemon09062010.workers.dev/chat"
        private const val REQUEST_LIMIT = 150
        private const val QUOTA_PREFS = "vectorai_request_quota"
    }

    private val quotaPrefs = application.getSharedPreferences(QUOTA_PREFS, Context.MODE_PRIVATE)

    private val _state = MutableStateFlow(ChatUiState())
    val state: StateFlow<ChatUiState> = _state.asStateFlow()

    private val _messages = MutableStateFlow<List<ChatMessage>>(emptyList())
    val messages: StateFlow<List<ChatMessage>> = _messages.asStateFlow()

    fun prepare() {
        refreshQuota()
        _state.update { it.copy(modelReady = true, isLoading = false, error = null) }
        // Remove model artifacts left by older Qwen/LiteRT versions to reclaim storage.
        viewModelScope.launch(Dispatchers.IO) {
            listOf(
                "vectorai-local-model.litertlm",
                "vectorai-local-model.litertlm.part",
                "vectorai-gemma3-1b-it-int4.litertlm"
            ).forEach { name ->
                java.io.File(getApplication<Application>().filesDir, name).delete()
            }
        }
    }

    fun send(text: String) {
        val cleaned = text.trim()
        if (cleaned.isEmpty()) return

        viewModelScope.launch {
            if (!_state.value.modelReady || _state.value.isBusy) return@launch
            if (!consumeRequest()) {
                _messages.update { it + ChatMessage(isUser = false, text = "Достигнут лимит запросов, попробуйте позже") }
                return@launch
            }

            val deepMode = cleaned.startsWith("@deep", ignoreCase = true)
            val question = if (deepMode) cleaned.removePrefix("@deep").trim() else cleaned
            if (question.isBlank()) {
                _messages.update { it + ChatMessage(isUser = false, text = "После @deep напиши вопрос.") }
                return@launch
            }

            _messages.update { it + ChatMessage(isUser = true, text = question) + ChatMessage(isUser = false, text = "") }
            _state.update { it.copy(isBusy = true, error = null) }

            try {
                val knowledge = LocalKnowledgeBase.findRelevant(question)
                val modelInput = if (knowledge.isBlank()) question else
                    "Дополнительные сведения из локальной базы VectorAI. Используй их, если они относятся к вопросу; не выдумывай недостающие факты.\n$knowledge\n\nВопрос пользователя: $question"

                val history = _messages.value.dropLast(1).takeLast(20)
                val requestMessages = JSONArray()
                history.forEachIndexed { index, message ->
                    val content = if (index == history.lastIndex && message.isUser) modelInput else message.text
                    if (content.isNotBlank()) {
                        requestMessages.put(JSONObject().put("role", if (message.isUser) "user" else "model").put("content", content))
                    }
                }

                val responseLanguage = getApplication<Application>()
                    .getSharedPreferences("vectorai_settings", Context.MODE_PRIVATE)
                    .getString("response_language", "ru")
                val systemInstruction = buildString {
                    append(VECTORAI_SYSTEM_PROMPT)
                    append(
                        if (responseLanguage == "en") {
                            "\\n\\nОтвечай пользователю на английском языке."
                        } else {
                            "\\n\\nОтвечай пользователю на русском языке."
                        }
                    )
                    if (deepMode) {
                        append("\n\nРЕЖИМ @deep: дай более подробный, структурированный ответ. Объясняй ход решения на понятном уровне, раскрывай важные нюансы и приводи примеры, если они полезны. Не добавляй лишнюю воду.")
                    }
                }

                val payload = JSONObject()
                    .put("messages", requestMessages)
                    .put("systemInstruction", systemInstruction)
                    .put("temperature", 0.7)
                    .put("maxOutputTokens", 2048)

                val answer = withContext(Dispatchers.IO) { requestGemini(payload) }
                updateLastAssistant(answer.ifBlank { "Не удалось получить ответ. Попробуй ещё раз." })
            } catch (error: Exception) {
                val message = error.localizedMessage?.takeIf { it.isNotBlank() } ?: "Неизвестная ошибка"
                updateLastAssistant("Не удалось получить ответ: $message")
            } finally {
                _state.update { it.copy(isBusy = false) }
            }
        }
    }

    private fun requestGemini(payload: JSONObject): String {
        if (API_URL.contains("YOUR-WORKER-NAME")) {
            throw IOException("Сначала укажи адрес опубликованного Cloudflare Worker в ChatViewModel.kt.")
        }

        val connection = (URL(API_URL).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 20_000
            readTimeout = 90_000
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
            setRequestProperty("Accept", "application/json")
        }

        try {
            connection.outputStream.use { output ->
                output.write(payload.toString().toByteArray(StandardCharsets.UTF_8))
            }

            val status = connection.responseCode
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            val responseText = stream?.bufferedReader(StandardCharsets.UTF_8)?.use { it.readText() }.orEmpty()
            val response = try {
                JSONObject(responseText)
            } catch (_: Exception) {
                throw IOException("Сервер вернул некорректный ответ (HTTP $status).")
            }

            if (status !in 200..299) {
                throw IOException(response.optString("error").ifBlank { "Ошибка сервера (HTTP $status)." })
            }

            return response.optString("text").ifBlank {
                throw IOException("Gemini вернул пустой ответ.")
            }
        } finally {
            connection.disconnect()
        }
    }

    private fun currentQuotaPeriodKey(): String {
        val calendar = Calendar.getInstance()
        val year = calendar.get(Calendar.YEAR)
        val day = calendar.get(Calendar.DAY_OF_YEAR)
        val periodStartHour = (calendar.get(Calendar.HOUR_OF_DAY) / 6) * 6
        return "$year-$day-$periodStartHour"
    }

    fun refreshQuotaState() = refreshQuota()

    private fun refreshQuota() {
        val key = currentQuotaPeriodKey()
        val storedKey = quotaPrefs.getString("period_key", null)
        var used = quotaPrefs.getInt("used", 0)
        if (storedKey != key) {
            used = 0
            quotaPrefs.edit().putString("period_key", key).putInt("used", 0).apply()
        }
        _state.update {
            it.copy(
                requestsUsed = used.coerceIn(0, REQUEST_LIMIT),
                requestsRemaining = (REQUEST_LIMIT - used).coerceIn(0, REQUEST_LIMIT),
                limitReached = used >= REQUEST_LIMIT
            )
        }
    }

    private fun consumeRequest(): Boolean {
        refreshQuota()
        val used = quotaPrefs.getInt("used", 0)
        if (used >= REQUEST_LIMIT) return false
        val next = used + 1
        quotaPrefs.edit().putString("period_key", currentQuotaPeriodKey()).putInt("used", next).commit()
        _state.update {
            it.copy(
                requestsUsed = next,
                requestsRemaining = REQUEST_LIMIT - next,
                limitReached = next >= REQUEST_LIMIT
            )
        }
        return true
    }

    private fun updateLastAssistant(text: String) {
        _messages.update { current ->
            if (current.isNotEmpty() && !current.last().isUser) {
                current.dropLast(1) + current.last().copy(text = text)
            } else {
                current + ChatMessage(isUser = false, text = text)
            }
        }
    }
}
