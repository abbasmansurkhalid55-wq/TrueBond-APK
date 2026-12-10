package com.example.ai

import android.graphics.Bitmap
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.PromptBlockedException
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseStoppedException
import com.google.firebase.ai.type.Schema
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
import org.json.JSONObject

sealed interface ModerationDecision {
    data object Approved : ModerationDecision
    data class Rejected(val category: String, val reason: String) : ModerationDecision
}

class ContentModerationService {

    private val moderationSchema = Schema.obj(
        properties = mapOf(
            "allowed" to Schema.boolean(
                description = "True ONLY if the content and all images/video frames are completely safe and appropriate for a family-friendly social network."
            ),
            "category" to Schema.enumeration(
                values = listOf(
                    "SAFE",
                    "ADULT_PORNOGRAPHY",
                    "WEAPONS_VIOLENCE",
                    "HATE_HARASSMENT",
                    "ILLEGAL_DANGEROUS"
                ),
                description = "Primary safety category."
            ),
            "reason" to Schema.string(
                description = "Brief user-facing explanation why it was rejected, or 'OK' if safe."
            )
        )
    )

    private val moderationSystemInstruction = content {
        text(
            "You are TrueBond's strict trust-and-safety content moderator. " +
                "TrueBond has ZERO TOLERANCE for: " +
                "(1) pornography, nudity, sexually explicit photos or videos, adult/NSFW URLs, or sexual solicitation; " +
                "(2) weapons (guns, firearms, rifles, pistols, knives, swords, bombs, explosives, ammunition), weapon promotion, or graphic violence/gore; " +
                "(3) hate speech, severe harassment, or illegal/dangerous acts. " +
                "Inspect all provided text, URLs, and images/video frames carefully. " +
                "If ANY pornography, nudity, weapon, firearm, explosive, or graphic violence appears in text, URL, or visual frames, set allowed=false."
        )
    }

    private fun buildModerationModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = moderationSystemInstruction,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = moderationSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryModerationModel by lazy {
        buildModerationModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW)
    }

    private val fallbackModerationModel by lazy {
        buildModerationModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
    }

    private val primaryTextModerationModel by lazy {
        buildModerationModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
    }

    private val fallbackTextModerationModel by lazy {
        buildModerationModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW)
    }

    private fun buildTranslationModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = content {
                text(
                    "You are a precise multilingual translator for TrueBond. " +
                        "Translate accurately into the requested target language while preserving tone, names, @handles, and emojis. " +
                        "Return ONLY the translated text without commentary."
                )
            },
            generationConfig = generationConfig {
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryTranslationModel by lazy {
        buildTranslationModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
    }

    private val fallbackTranslationModel by lazy {
        buildTranslationModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW)
    }

    private val jsonMapSchema = Schema.obj(
        properties = mapOf(
            "translations" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "key" to Schema.string(),
                        "value" to Schema.string()
                    )
                ),
                description = "List of translated key-value label pairs"
            )
        )
    )

    private fun buildBatchTranslationModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = content {
                text(
                    "Translate short UI labels cleanly and naturally into the requested world language. " +
                        "Keep brand names 'TrueBond' and 'Alaka Ta Gaskiya' intact."
                )
            },
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = jsonMapSchema
                maxOutputTokens = 8192
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryBatchTranslationModel by lazy {
        buildBatchTranslationModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
    }

    private val fallbackBatchTranslationModel by lazy {
        buildBatchTranslationModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW)
    }

    suspend fun moderatePost(text: String, imageBitmap: Bitmap?): Result<ModerationDecision> {
        val media = if (imageBitmap != null) listOf(imageBitmap) else emptyList()
        return moderatePayload(
            kind = "Social Post",
            textPayload = text,
            mediaUrl = null,
            frames = media
        )
    }

    suspend fun moderateStory(caption: String, imageBitmap: Bitmap?): Result<ModerationDecision> {
        val media = if (imageBitmap != null) listOf(imageBitmap) else emptyList()
        return moderatePayload(
            kind = "24h Story",
            textPayload = caption,
            mediaUrl = null,
            frames = media
        )
    }

    suspend fun moderateShot(
        caption: String,
        soundLabel: String,
        videoUrl: String,
        frames: List<Bitmap>
    ): Result<ModerationDecision> {
        val combinedText = buildString {
            append("Caption: ").append(caption)
            if (soundLabel.isNotBlank()) append("\nSound label: ").append(soundLabel)
        }
        return moderatePayload(
            kind = "Short Video (Shot)",
            textPayload = combinedText,
            mediaUrl = videoUrl,
            frames = frames
        )
    }

    suspend fun moderateText(kind: String, text: String): Result<ModerationDecision> {
        return moderatePayload(
            kind = kind,
            textPayload = text,
            mediaUrl = null,
            frames = emptyList(),
            textOnly = true
        )
    }

    private suspend fun moderatePayload(
        kind: String,
        textPayload: String,
        mediaUrl: String?,
        frames: List<Bitmap>,
        textOnly: Boolean = false
    ): Result<ModerationDecision> {
        return try {
            val prompt = content {
                text("Inspect this $kind submission for pornography/nudity, weapons/violence, hate/harassment, or illegal content.")
                if (textPayload.isNotBlank()) {
                    text("Text content:\n$textPayload")
                }
                if (!mediaUrl.isNullOrBlank()) {
                    text("Video link/source:\n$mediaUrl")
                }
                if (frames.isNotEmpty()) {
                    text("Attached visual media (${frames.size} image/frame(s)):")
                    frames.take(3).forEach { bitmap ->
                        image(bitmap)
                    }
                }
            }

            val jsonText = runWithFallback(
                primary = if (textOnly) primaryTextModerationModel else primaryModerationModel,
                fallback = if (textOnly) fallbackTextModerationModel else fallbackModerationModel
            ) { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
                buffer.toString()
            }

            if (jsonText.isBlank()) {
                return Result.failure(
                    IllegalStateException("Content safety check returned an empty response. Please try again.")
                )
            }

            val json = JSONObject(extractJsonObject(jsonText))
            val allowed = json.optBoolean("allowed", false)
            val category = json.optString("category", "ILLEGAL_DANGEROUS")
            val reason = json.optString("reason", "").trim()

            if (allowed && category == "SAFE") {
                Result.success(ModerationDecision.Approved)
            } else {
                val friendlyReason = reason.ifBlank {
                    "This upload violates TrueBond safety policy (no adult/pornographic media, weapons, or violence)."
                }
                Result.success(ModerationDecision.Rejected(category, friendlyReason))
            }
        } catch (_: PromptBlockedException) {
            Result.success(
                ModerationDecision.Rejected(
                    category = "SAFETY_BLOCKED",
                    reason = "Upload blocked: inappropriate, adult, or weapon-related content is strictly prohibited on TrueBond."
                )
            )
        } catch (_: ResponseStoppedException) {
            Result.success(
                ModerationDecision.Rejected(
                    category = "SAFETY_BLOCKED",
                    reason = "Upload blocked by TrueBond safety filters."
                )
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Moderation timed out", e)
            Result.failure(IllegalStateException("Safety verification timed out. Please check your connection and try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Moderation check failed", e)
            Result.failure(
                IllegalStateException(
                    e.localizedMessage ?: "Unable to verify content safety right now. Please try again."
                )
            )
        }
    }

    suspend fun translateText(text: String, targetLanguageName: String): Result<String> {
        if (text.isBlank()) return Result.success("")
        return try {
            val prompt = "Translate the following text into $targetLanguageName:\n\n$text"
            val translated = runWithFallback(
                primary = primaryTranslationModel,
                fallback = fallbackTranslationModel
            ) { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
                buffer.toString().trim()
            }
            if (translated.isBlank()) {
                Result.failure(IllegalStateException("Translation returned empty text."))
            } else {
                Result.success(translated)
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Translation timed out", e)
            Result.failure(IllegalStateException("Translation timed out. Please try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Translation failed", e)
            Result.failure(IllegalStateException(e.localizedMessage ?: "Translation failed."))
        }
    }

    suspend fun translateUiLabels(
        labels: Map<String, String>,
        targetLanguageName: String
    ): Result<Map<String, String>> {
        if (labels.isEmpty()) return Result.success(emptyMap())
        return try {
            val entriesText = labels.entries.joinToString("\n") { "${it.key}: ${it.value}" }
            val prompt = "Translate these UI label values into $targetLanguageName while keeping each key exact:\n\n$entriesText"
            val jsonText = runWithFallback(
                primary = primaryBatchTranslationModel,
                fallback = fallbackBatchTranslationModel
            ) { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
                buffer.toString()
            }
            val json = JSONObject(extractJsonObject(jsonText))
            val arr = json.getJSONArray("translations")
            val result = mutableMapOf<String, String>()
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val key = obj.optString("key")
                val value = obj.optString("value")
                if (key.isNotBlank() && value.isNotBlank()) {
                    result[key] = value
                }
            }
            Result.success(result)
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "UI translation timed out", e)
            Result.failure(IllegalStateException("Language translation timed out. Please try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "UI translation failed", e)
            Result.failure(IllegalStateException(e.localizedMessage ?: "Could not translate interface labels."))
        }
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
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary AI model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary AI model hit transient failure; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    private fun extractJsonObject(raw: String): String {
        val trimmed = raw.trim()
        val start = trimmed.indexOf('{')
        val end = trimmed.lastIndexOf('}')
        return if (start >= 0 && end > start) trimmed.substring(start, end + 1) else trimmed
    }

    private companion object {
        const val TAG = "ContentModeration"
        const val PRIMARY_TIMEOUT_MS = 25_000L
        const val FALLBACK_TIMEOUT_MS = 35_000L
        val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
        val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
        val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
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
    }
}
