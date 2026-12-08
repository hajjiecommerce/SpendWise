package com.example.data.remote

import com.example.domain.model.ApiProviderMode
import com.example.domain.model.UserPreferences
import com.example.util.ApiSecurityValidator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.URL
import java.net.URLEncoder
import javax.net.ssl.HttpsURLConnection

/**
 * Executes HTTPS requests for user-configured Gemini or OpenAI-compatible API keys
 * without embedding or logging any API credentials.
 */
object CustomAiApiClient {

    private const val CONNECT_TIMEOUT_MS = 15_000
    private const val READ_TIMEOUT_MS = 30_000
    private const val GEMINI_ENDPOINT_BASE = "https://generativelanguage.googleapis.com/v1beta/models"

    suspend fun generateSpendingTips(
        mode: ApiProviderMode,
        apiKey: String,
        baseUrl: String,
        model: String,
        summaryPrompt: String
    ): Result<List<String>> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanKey = apiKey.trim()
            require(cleanKey.isNotEmpty()) { "API key is required." }

            val rawContent = when (mode) {
                ApiProviderMode.CUSTOM_GEMINI -> callGeminiRest(
                    apiKey = cleanKey,
                    model = model.trim().ifBlank { UserPreferences.DEFAULT_GEMINI_MODEL },
                    prompt = summaryPrompt
                )
                ApiProviderMode.CUSTOM_OPENAI -> callOpenAiCompatible(
                    apiKey = cleanKey,
                    baseUrl = ApiSecurityValidator.normalizeBaseUrl(
                        baseUrl,
                        UserPreferences.DEFAULT_OPENAI_BASE_URL
                    ),
                    model = model.trim().ifBlank { UserPreferences.DEFAULT_OPENAI_MODEL },
                    prompt = summaryPrompt
                )
                ApiProviderMode.BUILT_IN_AI -> {
                    throw IllegalStateException("Built-in AI should be handled by Firebase AI Logic.")
                }
            }

            parseTipsJson(rawContent)
        }
    }

    suspend fun testConnection(
        mode: ApiProviderMode,
        apiKey: String,
        baseUrl: String,
        model: String
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanKey = apiKey.trim()
            require(cleanKey.isNotEmpty()) { "API key is empty." }

            val prompt = "Return JSON {\"tips\":[\"Connection verified\"]}"
            when (mode) {
                ApiProviderMode.CUSTOM_GEMINI -> {
                    val activeModel = model.trim().ifBlank { UserPreferences.DEFAULT_GEMINI_MODEL }
                    callGeminiRest(cleanKey, activeModel, prompt)
                    "Gemini ($activeModel)"
                }
                ApiProviderMode.CUSTOM_OPENAI -> {
                    val cleanBase = ApiSecurityValidator.normalizeBaseUrl(
                        baseUrl,
                        UserPreferences.DEFAULT_OPENAI_BASE_URL
                    )
                    val activeModel = model.trim().ifBlank { UserPreferences.DEFAULT_OPENAI_MODEL }
                    callOpenAiCompatible(cleanKey, cleanBase, activeModel, prompt)
                    "OpenAI ($activeModel)"
                }
                ApiProviderMode.BUILT_IN_AI -> "Built-in Firebase AI"
            }
        }
    }

    private fun callGeminiRest(apiKey: String, model: String, prompt: String): String {
        val safeModel = URLEncoder.encode(model, Charsets.UTF_8.name())
        val endpoint = "$GEMINI_ENDPOINT_BASE/$safeModel:generateContent"
        require(ApiSecurityValidator.isSafeHttpsEndpoint(endpoint)) { "Invalid Gemini endpoint." }

        val bodyJson = JSONObject().apply {
            put(
                "contents",
                JSONArray().put(
                    JSONObject().put(
                        "parts",
                        JSONArray().put(JSONObject().put("text", prompt))
                    )
                )
            )
            put(
                "generationConfig",
                JSONObject().apply {
                    put("responseMimeType", "application/json")
                    put("temperature", 0.3)
                }
            )
        }

        val responseStr = executeHttpsPost(
            endpoint = endpoint,
            headers = mapOf(
                "Content-Type" to "application/json",
                "x-goog-api-key" to apiKey
            ),
            body = bodyJson.toString()
        )

        val root = JSONObject(responseStr)
        val candidates = root.optJSONArray("candidates")
            ?: throw IllegalStateException("No candidates returned by Gemini API.")
        val first = candidates.optJSONObject(0)
            ?: throw IllegalStateException("Empty Gemini response.")
        val parts = first.optJSONObject("content")?.optJSONArray("parts")
            ?: throw IllegalStateException("Missing response parts.")
        return (0 until parts.length())
            .joinToString("") { idx -> parts.optJSONObject(idx)?.optString("text").orEmpty() }
    }

    private fun callOpenAiCompatible(
        apiKey: String,
        baseUrl: String,
        model: String,
        prompt: String
    ): String {
        val endpoint = "${baseUrl.trimEnd('/')}/chat/completions"
        require(ApiSecurityValidator.isSafeHttpsEndpoint(endpoint)) {
            "Custom endpoint must be a valid public HTTPS URL."
        }

        val bodyJson = JSONObject().apply {
            put("model", model)
            put("temperature", 0.3)
            put("response_format", JSONObject().put("type", "json_object"))
            put(
                "messages",
                JSONArray()
                    .put(
                        JSONObject()
                            .put("role", "system")
                            .put("content", "Return strictly valid JSON with a \"tips\" array of 3 concise tips.")
                    )
                    .put(
                        JSONObject()
                            .put("role", "user")
                            .put("content", prompt)
                    )
            )
        }

        val responseStr = executeHttpsPost(
            endpoint = endpoint,
            headers = mapOf(
                "Content-Type" to "application/json",
                "Authorization" to "Bearer $apiKey"
            ),
            body = bodyJson.toString()
        )

        val root = JSONObject(responseStr)
        val choices = root.optJSONArray("choices")
            ?: throw IllegalStateException("No choices returned by API.")
        return choices.optJSONObject(0)
            ?.optJSONObject("message")
            ?.optString("content")
            .orEmpty()
    }

    private fun executeHttpsPost(
        endpoint: String,
        headers: Map<String, String>,
        body: String
    ): String {
        val conn = (URL(endpoint).openConnection() as? HttpsURLConnection)
            ?: throw IllegalStateException("Only HTTPS connections are permitted.")
        return try {
            conn.requestMethod = "POST"
            conn.connectTimeout = CONNECT_TIMEOUT_MS
            conn.readTimeout = READ_TIMEOUT_MS
            conn.doOutput = true
            headers.forEach { (k, v) -> conn.setRequestProperty(k, v) }
            conn.outputStream.use { os ->
                os.write(body.toByteArray(Charsets.UTF_8))
            }

            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.use { input ->
                BufferedReader(InputStreamReader(input, Charsets.UTF_8)).readText()
            }.orEmpty()

            if (code !in 200..299) {
                val errMsg = runCatching {
                    JSONObject(text).optJSONObject("error")?.optString("message")
                }.getOrNull()?.takeIf { it.isNotBlank() } ?: "HTTP $code"
                throw IllegalStateException("API error ($code): $errMsg")
            }
            text
        } finally {
            conn.disconnect()
        }
    }

    private fun parseTipsJson(rawContent: String): List<String> {
        val cleaned = rawContent.trim()
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        val json = JSONObject(cleaned)
        val tipsArray = json.optJSONArray("tips")
            ?: throw IllegalStateException("Response JSON missing 'tips' array.")
        val tips = (0 until tipsArray.length())
            .map { tipsArray.optString(it).trim() }
            .filter { it.isNotEmpty() }
        if (tips.isEmpty()) {
            throw IllegalStateException("No insights were returned.")
        }
        return tips
    }
}
