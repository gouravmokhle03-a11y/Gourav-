package com.example.data

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout

private const val TAG = "CallSummaryAiRepo"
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
    "deadline exceeded",
)

class CallSummaryAiRepository {

    private fun createModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                maxOutputTokens = 512
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = content {
                text(
                    "आप एक भारतीय विद्यालय के प्रधानाचार्य की सहायता करने वाले संवाद सहायक हैं। " +
                        "हमेशा केवल शुद्ध, संक्षिप्त और सम्मानजनक हिंदी (देवनागरी) में 1 से 2 वाक्यों का सारांश लिखें। " +
                        "कोई बुलेट पॉइंट, हेडिंग या अंग्रेज़ी शब्द न जोड़ें।"
                )
            }
        )

    private val primaryModel by lazy {
        createModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW)
    }

    private val fallbackModel by lazy {
        createModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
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
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    suspend fun generateHindiCallSummary(
        studentName: String,
        classSection: String,
        guardianName: String,
        callStatus: CallStatus,
        absenceReason: String,
        recordingConsent: RecordingConsentStatus
    ): Result<String> {
        val prompt = """
            छात्र का नाम: $studentName
            कक्षा: $classSection
            अभिभावक का नाम: $guardianName
            कॉल स्थिति: ${callStatus.hindiLabel}
            अनुपस्थिति का कारण: $absenceReason
            रिकॉर्डिंग सहमति स्थिति: ${recordingConsent.hindiLabel}

            कृपया दैनिक रिपोर्ट के लिए इस अभिभावक संवाद का 1 से 2 वाक्यों में सटीक हिंदी सारांश लिखें।
        """.trimIndent()

        return try {
            val text = runWithFallback { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        buffer.append(delta)
                    }
                }
                buffer.toString().trim()
            }
            if (text.isNotBlank()) {
                Result.success(text.take(780))
            } else {
                Result.failure(IllegalStateException("AI मॉडल से खाली सारांश प्राप्त हुआ।"))
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "AI summary generation timed out after fallback attempt", e)
            Result.failure(Exception("AI सारांश बनाने में समय समाप्त हो गया। कृपया पुनः प्रयास करें।", e))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "AI summary generation failed", e)
            Result.failure(e)
        }
    }
}
