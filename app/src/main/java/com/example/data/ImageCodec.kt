package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.math.max

object ImageCodec {
    private const val MAX_DIMENSION = 720
    private const val MAX_BASE64_LENGTH = 260_000

    suspend fun encodeUriToBase64(context: Context, uri: Uri): String? = withContext(Dispatchers.IO) {
        try {
            val boundsOptions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { input ->
                BitmapFactory.decodeStream(input, null, boundsOptions)
            }
            val largestSide = max(boundsOptions.outWidth, boundsOptions.outHeight)
            val sampleSize = if (largestSide > MAX_DIMENSION) {
                (largestSide / MAX_DIMENSION).coerceAtLeast(1)
            } else {
                1
            }

            val decodeOptions = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val rawBitmap = context.contentResolver.openInputStream(uri)?.use { input ->
                BitmapFactory.decodeStream(input, null, decodeOptions)
            } ?: return@withContext null

            val scaled = scaleDownIfNeeded(rawBitmap, MAX_DIMENSION)
            if (scaled != rawBitmap) {
                rawBitmap.recycle()
            }

            var quality = 76
            var encoded: String
            do {
                val out = ByteArrayOutputStream()
                scaled.compress(Bitmap.CompressFormat.JPEG, quality, out)
                encoded = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
                quality -= 12
            } while (encoded.length > MAX_BASE64_LENGTH && quality >= 28)

            scaled.recycle()
            if (encoded.length <= 295_000) encoded else null
        } catch (_: Exception) {
            null
        }
    }

    suspend fun decodeUriToBitmap(context: Context, uri: Uri, maxDim: Int = 1024): Bitmap? =
        withContext(Dispatchers.IO) {
            try {
                val boundsOptions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.contentResolver.openInputStream(uri)?.use { input ->
                    BitmapFactory.decodeStream(input, null, boundsOptions)
                }
                val largestSide = max(boundsOptions.outWidth, boundsOptions.outHeight)
                val sampleSize = if (largestSide > maxDim) {
                    (largestSide / maxDim).coerceAtLeast(1)
                } else {
                    1
                }
                val decodeOptions = BitmapFactory.Options().apply { inSampleSize = sampleSize }
                val raw = context.contentResolver.openInputStream(uri)?.use { input ->
                    BitmapFactory.decodeStream(input, null, decodeOptions)
                } ?: return@withContext null
                val scaled = scaleDownIfNeeded(raw, maxDim)
                if (scaled != raw) raw.recycle()
                scaled
            } catch (_: Exception) {
                null
            }
        }

    suspend fun encodeBitmapToBase64(bitmap: Bitmap): String? = withContext(Dispatchers.IO) {
        try {
            val scaled = scaleDownIfNeeded(bitmap, MAX_DIMENSION)
            var quality = 78
            var encoded: String
            do {
                val out = ByteArrayOutputStream()
                scaled.compress(Bitmap.CompressFormat.JPEG, quality, out)
                encoded = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
                quality -= 12
            } while (encoded.length > MAX_BASE64_LENGTH && quality >= 28)
            if (scaled != bitmap) scaled.recycle()
            if (encoded.length <= 295_000) encoded else null
        } catch (_: Exception) {
            null
        }
    }

    fun decodeBase64ToImageBitmap(base64: String): ImageBitmap? {
        return decodeBase64ToBitmap(base64)?.asImageBitmap()
    }

    fun decodeBase64ToBitmap(base64: String): Bitmap? {
        if (base64.isBlank()) return null
        return try {
            val bytes = Base64.decode(base64, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        } catch (_: Exception) {
            null
        }
    }

    private fun scaleDownIfNeeded(bitmap: Bitmap, maxDim: Int): Bitmap {
        val width = bitmap.width
        val height = bitmap.height
        if (width <= maxDim && height <= maxDim) return bitmap
        val ratio = maxDim.toFloat() / max(width, height).toFloat()
        val newWidth = (width * ratio).toInt().coerceAtLeast(1)
        val newHeight = (height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, newWidth, newHeight, true)
    }

    data class PreparedShotVideo(
        val playableUri: String,
        val thumbnailBase64: String
    )

    suspend fun prepareLocalShotVideo(context: Context, uri: Uri): PreparedShotVideo? =
        withContext(Dispatchers.IO) {
            try {
                val shotsDir = java.io.File(context.filesDir, "shots").apply { mkdirs() }
                val destFile = java.io.File(shotsDir, "shot_${System.currentTimeMillis()}.mp4")
                context.contentResolver.openInputStream(uri)?.use { input ->
                    destFile.outputStream().use { output ->
                        input.copyTo(output)
                    }
                } ?: return@withContext null

                if (destFile.length() == 0L) {
                    destFile.delete()
                    return@withContext null
                }

                var thumbnailBase64 = ""
                val retriever = android.media.MediaMetadataRetriever()
                try {
                    retriever.setDataSource(destFile.absolutePath)
                    val frame = retriever.getFrameAtTime(
                        0L,
                        android.media.MediaMetadataRetriever.OPTION_CLOSEST_SYNC
                    )
                    if (frame != null) {
                        val scaled = scaleDownIfNeeded(frame, 480)
                        if (scaled != frame) frame.recycle()
                        val out = ByteArrayOutputStream()
                        scaled.compress(Bitmap.CompressFormat.JPEG, 70, out)
                        scaled.recycle()
                        val encoded = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
                        if (encoded.length <= 295_000) {
                            thumbnailBase64 = encoded
                        }
                    }
                } catch (_: Exception) {
                    // Thumbnail optional if codec unsupported on device
                } finally {
                    retriever.release()
                }

                PreparedShotVideo(
                    playableUri = Uri.fromFile(destFile).toString(),
                    thumbnailBase64 = thumbnailBase64
                )
            } catch (_: Exception) {
                null
            }
        }

    suspend fun extractVideoFramesForModeration(videoUriOrUrl: String): List<Bitmap> =
        withContext(Dispatchers.IO) {
            val frames = mutableListOf<Bitmap>()
            val retriever = android.media.MediaMetadataRetriever()
            try {
                if (videoUriOrUrl.startsWith("file://")) {
                    val filePath = Uri.parse(videoUriOrUrl).path ?: return@withContext emptyList()
                    retriever.setDataSource(filePath)
                } else if (videoUriOrUrl.startsWith("http://") || videoUriOrUrl.startsWith("https://")) {
                    retriever.setDataSource(videoUriOrUrl, emptyMap())
                } else {
                    return@withContext emptyList()
                }

                val durationMs = retriever.extractMetadata(
                    android.media.MediaMetadataRetriever.METADATA_KEY_DURATION
                )?.toLongOrNull() ?: 0L

                val sampleTimesUs = if (durationMs > 1500L) {
                    listOf(
                        500_000L,
                        (durationMs * 1000L) / 2L,
                        ((durationMs - 500L) * 1000L).coerceAtLeast(1_000_000L)
                    )
                } else {
                    listOf(0L)
                }

                for (timeUs in sampleTimesUs) {
                    val raw = retriever.getFrameAtTime(
                        timeUs,
                        android.media.MediaMetadataRetriever.OPTION_CLOSEST_SYNC
                    )
                    if (raw != null) {
                        val scaled = scaleDownIfNeeded(raw, 480)
                        if (scaled != raw) raw.recycle()
                        frames.add(scaled)
                    }
                }
            } catch (_: Exception) {
                // Handled by caller
            } finally {
                try {
                    retriever.release()
                } catch (_: Exception) {
                }
            }
            frames
        }
}
