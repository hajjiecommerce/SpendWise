package com.example.data.repository

import android.util.Log
import com.example.data.remote.CustomAiApiClient
import com.example.domain.model.ApiProviderMode
import com.example.domain.repository.InsightsRepository
import com.example.domain.repository.PreferencesRepository
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "AiInsightsRepo"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded"
)

/**
 * Firebase AI Logic repository generating personalized spending insights using Gemini
 * with ThinkingConfig, structured JSON output, streaming, and transient failover.
 */
class FirebaseAiInsightsRepository(
    private val preferencesRepository: PreferencesRepository? = null
) : InsightsRepository {

    private val insightsSchema = Schema.obj(
        properties = mapOf(
            "tips" to Schema.array(
                items = Schema.string(description = "A short 1-2 sentence personalized spending tip."),
                description = "Exactly 3 actionable spending insights based on the user's spending data."
            )
        )
    )

    private fun createConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = insightsSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = createConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = createConfig(ThinkingLevel.MINIMAL)
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    override suspend fun generateSpendingInsights(
        summaryPrompt: String,
        isArabic: Boolean
    ): Result<List<String>> {
        val prefs = preferencesRepository?.preferencesFlow?.firstOrNull()
        if (prefs != null &&
            prefs.apiProviderMode != ApiProviderMode.BUILT_IN_AI &&
            prefs.customApiKey.isNotBlank()
        ) {
            return CustomAiApiClient.generateSpendingTips(
                mode = prefs.apiProviderMode,
                apiKey = prefs.customApiKey,
                baseUrl = prefs.customApiBaseUrl,
                model = prefs.customApiModel,
                summaryPrompt = summaryPrompt
            )
        }

        return try {
            val jsonString = runWithFallback { model ->
                val buffer = StringBuilder()
                model.generateContentStream(summaryPrompt).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
                buffer.toString()
            }
            if (jsonString.isBlank()) {
                return Result.failure(IllegalStateException("AI returned an empty response."))
            }
            val json = JSONObject(jsonString)
            val tipsArray = json.getJSONArray("tips")
            val tips = (0 until tipsArray.length())
                .map { tipsArray.getString(it).trim() }
                .filter { it.isNotEmpty() }
            if (tips.isEmpty()) {
                Result.failure(IllegalStateException("No insights were returned."))
            } else {
                Result.success(tips)
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "AI insights timed out after fallback", e)
            Result.failure(IllegalStateException("Insights request timed out. Please try again.", e))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to generate AI spending insights", e)
            Result.failure(e)
        }
    }
}
