package com.example.ai

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import androidx.core.content.FileProvider
import com.example.data.TrueAiChatMessage
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.PromptBlockedException
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.ResponseStoppedException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.io.File

class TrueAiService(
    private val moderationService: ContentModerationService = ContentModerationService()
) {

    private val assistantSystemInstruction = content {
        text(
            "You are True AI, the helpful, respectful, intelligent companion built into TrueBond (Alaka Ta Gaskiya). " +
                "Give clear, accurate, concise, well-structured answers to any question, explain concepts clearly, help write posts/messages, " +
                "and analyze photos attached by the user. Respond in the user's language whenever they ask in another language. " +
                "Strictly refuse requests for pornography, explicit content, weapons, or violence."
        )
    }

    private fun buildQaModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = assistantSystemInstruction,
            generationConfig = generationConfig {
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryQaModel by lazy {
        buildQaModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW)
    }

    private val fallbackQaModel by lazy {
        buildQaModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
    }

    private val imageModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-nano-banana-2.1",
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.IMAGE)
            }
        )
    }

    fun askQuestionStream(
        question: String,
        attachedBitmap: Bitmap?,
        historyMessages: List<TrueAiChatMessage>
    ): Flow<String> = flow {
        val cleanQuestion = question.trim()
        require(cleanQuestion.isNotEmpty() || attachedBitmap != null) {
            "Type a question or attach an image to ask True AI."
        }

        val modDecision = moderationService.moderatePost(
            text = cleanQuestion.ifBlank { "Describe this photo" },
            imageBitmap = attachedBitmap
        ).getOrElse { error ->
            throw IllegalStateException(
                error.localizedMessage ?: "Unable to verify request safety right now."
            )
        }
        if (modDecision is ModerationDecision.Rejected) {
            throw IllegalStateException("Blocked by TrueBond Safety: ${modDecision.reason}")
        }

        val chatHistory: List<Content> = historyMessages
            .filter { !it.streaming && it.errorMessage == null && it.text.isNotBlank() }
            .takeLast(12)
            .map { msg ->
                content(role = if (msg.role == "user") "user" else "model") {
                    text(msg.text)
                }
            }

        val userPrompt = content(role = "user") {
            if (attachedBitmap != null) {
                image(attachedBitmap)
            }
            text(cleanQuestion.ifBlank { "Please explain and answer questions about this photo." })
        }

        var emittedAny = false
        try {
            withTimeout(PRIMARY_TIMEOUT_MS) {
                val chat = primaryQaModel.startChat(history = chatHistory)
                chat.sendMessageStream(userPrompt).collect { chunk ->
                    val piece = chunk.text.orEmpty()
                    if (piece.isNotEmpty()) {
                        emittedAny = true
                        emit(piece)
                    }
                }
            }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            if (emittedAny) throw e
            Log.w(TAG, "Primary True AI Q&A timed out; falling back", e)
            withTimeout(FALLBACK_TIMEOUT_MS) {
                val chat = fallbackQaModel.startChat(history = chatHistory)
                chat.sendMessageStream(userPrompt).collect { chunk ->
                    val piece = chunk.text.orEmpty()
                    if (piece.isNotEmpty()) emit(piece)
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (emittedAny || !isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary True AI Q&A hit transient failure; falling back", e)
            withTimeout(FALLBACK_TIMEOUT_MS) {
                val chat = fallbackQaModel.startChat(history = chatHistory)
                chat.sendMessageStream(userPrompt).collect { chunk ->
                    val piece = chunk.text.orEmpty()
                    if (piece.isNotEmpty()) emit(piece)
                }
            }
        }
    }

    suspend fun generateImage(prompt: String): Result<Bitmap> {
        val cleanPrompt = prompt.trim()
        if (cleanPrompt.isBlank()) {
            return Result.failure(IllegalArgumentException("Describe the image you want to create."))
        }
        return try {
            val modDecision = moderationService.moderateText("AI Image Generation Prompt", cleanPrompt)
                .getOrElse { error ->
                    return Result.failure(
                        IllegalStateException(error.localizedMessage ?: "Safety check failed.")
                    )
                }
            if (modDecision is ModerationDecision.Rejected) {
                return Result.failure(
                    IllegalStateException("Blocked by TrueBond Safety: ${modDecision.reason}")
                )
            }

            val response = withTimeout(IMAGE_TIMEOUT_MS) {
                imageModel.generateContent(cleanPrompt)
            }
            val bitmap = response.candidates.firstOrNull()
                ?.content
                ?.parts
                ?.filterIsInstance<ImagePart>()
                ?.firstOrNull()
                ?.image
                ?: return Result.failure(
                    IllegalStateException("True AI did not return an image for this prompt. Please try a clearer description.")
                )
            Result.success(bitmap)
        } catch (_: PromptBlockedException) {
            Result.failure(IllegalStateException("Prompt blocked by TrueBond safety policy."))
        } catch (_: ResponseStoppedException) {
            Result.failure(IllegalStateException("Image generation stopped by safety filters."))
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Image generation timed out", e)
            Result.failure(IllegalStateException("Image generation timed out. Please try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Image generation failed", e)
            Result.failure(IllegalStateException(e.localizedMessage ?: "Failed to generate image."))
        }
    }

    suspend fun editImage(sourceBitmap: Bitmap, instruction: String): Result<Bitmap> {
        val cleanInstruction = instruction.trim()
        if (cleanInstruction.isBlank()) {
            return Result.failure(IllegalArgumentException("Describe how to edit the image."))
        }
        return try {
            val modDecision = moderationService.moderatePost(
                text = "Image Edit Instruction: $cleanInstruction",
                imageBitmap = sourceBitmap
            ).getOrElse { error ->
                return Result.failure(
                    IllegalStateException(error.localizedMessage ?: "Safety check failed.")
                )
            }
            if (modDecision is ModerationDecision.Rejected) {
                return Result.failure(
                    IllegalStateException("Blocked by TrueBond Safety: ${modDecision.reason}")
                )
            }

            val editPrompt = content {
                image(sourceBitmap)
                text(cleanInstruction)
            }
            val response = withTimeout(IMAGE_TIMEOUT_MS) {
                imageModel.generateContent(editPrompt)
            }
            val editedBitmap = response.candidates.firstOrNull()
                ?.content
                ?.parts
                ?.filterIsInstance<ImagePart>()
                ?.firstOrNull()
                ?.image
                ?: return Result.failure(
                    IllegalStateException("True AI could not return an edited image. Try rewording your edit instruction.")
                )
            Result.success(editedBitmap)
        } catch (_: PromptBlockedException) {
            Result.failure(IllegalStateException("Edit blocked by TrueBond safety policy."))
        } catch (_: ResponseStoppedException) {
            Result.failure(IllegalStateException("Image editing stopped by safety filters."))
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Image edit timed out", e)
            Result.failure(IllegalStateException("Image editing timed out. Please try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Image edit failed", e)
            Result.failure(IllegalStateException(e.localizedMessage ?: "Failed to edit image."))
        }
    }

    suspend fun saveBitmapToGallery(context: Context, bitmap: Bitmap): Result<String> =
        withContext(Dispatchers.IO) {
            try {
                val filename = "TrueBond_AI_${System.currentTimeMillis()}.png"
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val values = ContentValues().apply {
                        put(MediaStore.Images.Media.DISPLAY_NAME, filename)
                        put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                        put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/TrueBond")
                        put(MediaStore.Images.Media.IS_PENDING, 1)
                    }
                    val resolver = context.contentResolver
                    val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                        ?: return@withContext Result.failure(IllegalStateException("Could not create MediaStore entry."))
                    resolver.openOutputStream(uri)?.use { out ->
                        bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                    } ?: return@withContext Result.failure(IllegalStateException("Could not open image output stream."))
                    values.clear()
                    values.put(MediaStore.Images.Media.IS_PENDING, 0)
                    resolver.update(uri, values, null, null)
                    Result.success("Saved to Pictures/TrueBond")
                } else {
                    val uri = exportShareUri(context, bitmap)
                    if (uri != null) {
                        Result.success("Image ready to share or post")
                    } else {
                        Result.failure(IllegalStateException("Could not save image on this Android version."))
                    }
                }
            } catch (e: Exception) {
                Result.failure(IllegalStateException(e.localizedMessage ?: "Could not save image."))
            }
        }

    suspend fun shareBitmap(context: Context, bitmap: Bitmap): Result<Unit> =
        withContext(Dispatchers.IO) {
            try {
                val uri = exportShareUri(context, bitmap)
                    ?: return@withContext Result.failure(IllegalStateException("Could not prepare image for sharing."))
                withContext(Dispatchers.Main) {
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = "image/png"
                        putExtra(Intent.EXTRA_STREAM, uri)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    context.startActivity(Intent.createChooser(intent, "Share True AI Image"))
                }
                Result.success(Unit)
            } catch (e: Exception) {
                Result.failure(IllegalStateException(e.localizedMessage ?: "Share failed."))
            }
        }

    private fun exportShareUri(context: Context, bitmap: Bitmap): Uri? {
        return try {
            val dir = File(context.cacheDir, "truebond_ai").apply { mkdirs() }
            val outFile = File(dir, "true_ai_${System.currentTimeMillis()}.png")
            outFile.outputStream().use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
        } catch (_: Exception) {
            null
        }
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in message }
        }
        return false
    }

    private companion object {
        const val TAG = "TrueAiService"
        const val PRIMARY_TIMEOUT_MS = 25_000L
        const val FALLBACK_TIMEOUT_MS = 35_000L
        const val IMAGE_TIMEOUT_MS = 60_000L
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
