package com.example.data

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import android.util.Base64
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

data class RecordedVoiceClip(
    val audioBase64: String,
    val durationMs: Long
)

class VoiceAudioManager(
    private val appContext: Context,
    private val scope: CoroutineScope
) {
    private var recorder: MediaRecorder? = null
    private var recordFile: File? = null
    private var recordStartMs: Long = 0L
    private var recordTickerJob: Job? = null

    private var player: MediaPlayer? = null
    private var playbackTickerJob: Job? = null

    private val _isRecording = MutableStateFlow(false)
    val isRecording: StateFlow<Boolean> = _isRecording.asStateFlow()

    private val _recordingElapsedMs = MutableStateFlow(0L)
    val recordingElapsedMs: StateFlow<Long> = _recordingElapsedMs.asStateFlow()

    private val _recordingAmplitude = MutableStateFlow(0f)
    val recordingAmplitude: StateFlow<Float> = _recordingAmplitude.asStateFlow()

    private val _playingMessageId = MutableStateFlow<String?>(null)
    val playingMessageId: StateFlow<String?> = _playingMessageId.asStateFlow()

    private val _playbackProgress = MutableStateFlow(0f)
    val playbackProgress: StateFlow<Float> = _playbackProgress.asStateFlow()

    private val _playbackPositionMs = MutableStateFlow(0L)
    val playbackPositionMs: StateFlow<Long> = _playbackPositionMs.asStateFlow()

    fun startRecording(): Result<Unit> {
        if (_isRecording.value) return Result.success(Unit)
        stopPlayback()
        return try {
            val dir = File(appContext.cacheDir, "voice_rec").apply { mkdirs() }
            val outFile = File(dir, "rec_${System.currentTimeMillis()}.m4a")
            val mediaRecorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(appContext)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            mediaRecorder.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioChannels(1)
                setAudioSamplingRate(16_000)
                setAudioEncodingBitRate(24_000)
                setMaxDuration(60_000) // Max 60s keeps payload safely under Firestore limits
                setOutputFile(outFile.absolutePath)
                prepare()
                start()
            }
            recorder = mediaRecorder
            recordFile = outFile
            recordStartMs = System.currentTimeMillis()
            _recordingElapsedMs.value = 0L
            _recordingAmplitude.value = 0f
            _isRecording.value = true

            recordTickerJob?.cancel()
            recordTickerJob = scope.launch(Dispatchers.Main) {
                while (isActive && _isRecording.value) {
                    _recordingElapsedMs.value = (System.currentTimeMillis() - recordStartMs).coerceAtLeast(0L)
                    val amp = try {
                        (recorder?.maxAmplitude ?: 0) / 32767f
                    } catch (_: Exception) {
                        0f
                    }
                    _recordingAmplitude.value = amp.coerceIn(0f, 1f)
                    delay(80L)
                }
            }
            Result.success(Unit)
        } catch (e: Exception) {
            cleanupRecorder(deleteFile = true)
            Result.failure(
                IllegalStateException(
                    e.localizedMessage ?: "Microphone could not start recording."
                )
            )
        }
    }

    suspend fun stopRecordingAndEncode(): Result<RecordedVoiceClip> {
        if (!_isRecording.value) {
            return Result.failure(IllegalStateException("Not currently recording."))
        }
        val elapsed = (System.currentTimeMillis() - recordStartMs).coerceAtLeast(400L)
        val file = recordFile
        try {
            recorder?.stop()
        } catch (_: Exception) {
            cleanupRecorder(deleteFile = true)
            return Result.failure(IllegalStateException("Recording was too short. Hold a bit longer."))
        } finally {
            cleanupRecorder(deleteFile = false)
        }

        if (file == null || !file.exists() || file.length() == 0L) {
            file?.delete()
            return Result.failure(IllegalStateException("Voice recording was empty."))
        }

        return withContext(Dispatchers.IO) {
            try {
                val bytes = file.readBytes()
                file.delete()
                val base64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
                if (base64.length > 440_000) {
                    Result.failure(IllegalStateException("Voice note is too long. Please keep under 60 seconds."))
                } else {
                    Result.success(RecordedVoiceClip(audioBase64 = base64, durationMs = elapsed))
                }
            } catch (e: Exception) {
                file.delete()
                Result.failure(IllegalStateException(e.localizedMessage ?: "Failed to encode voice clip."))
            }
        }
    }

    fun cancelRecording() {
        try {
            recorder?.stop()
        } catch (_: Exception) {
        }
        cleanupRecorder(deleteFile = true)
    }

    private fun cleanupRecorder(deleteFile: Boolean) {
        recordTickerJob?.cancel()
        recordTickerJob = null
        try {
            recorder?.reset()
            recorder?.release()
        } catch (_: Exception) {
        }
        recorder = null
        if (deleteFile) {
            recordFile?.delete()
        }
        recordFile = null
        _isRecording.value = false
        _recordingAmplitude.value = 0f
    }

    fun togglePlayVoiceMessage(messageId: String, audioBase64: String, onError: (String) -> Unit = {}) {
        if (_playingMessageId.value == messageId) {
            stopPlayback()
            return
        }
        if (audioBase64.isBlank()) {
            onError("Audio data unavailable for this voice message.")
            return
        }
        stopPlayback()
        scope.launch {
            val cachedFile = withContext(Dispatchers.IO) {
                try {
                    val dir = File(appContext.cacheDir, "voice_notes").apply { mkdirs() }
                    val file = File(dir, "$messageId.m4a")
                    if (!file.exists() || file.length() == 0L) {
                        val bytes = Base64.decode(audioBase64, Base64.DEFAULT)
                        file.writeBytes(bytes)
                    }
                    file
                } catch (_: Exception) {
                    null
                }
            }
            if (cachedFile == null || !cachedFile.exists()) {
                onError("Unable to decode voice clip.")
                return@launch
            }
            try {
                val mp = MediaPlayer().apply {
                    setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build()
                    )
                    setDataSource(cachedFile.absolutePath)
                    setOnCompletionListener {
                        stopPlayback()
                    }
                    setOnErrorListener { _, _, _ ->
                        stopPlayback()
                        onError("Unable to play voice message.")
                        true
                    }
                    prepare()
                    start()
                }
                player = mp
                _playingMessageId.value = messageId
                _playbackProgress.value = 0f
                _playbackPositionMs.value = 0L

                playbackTickerJob?.cancel()
                playbackTickerJob = scope.launch(Dispatchers.Main) {
                    while (isActive && player?.isPlaying == true) {
                        val pos = player?.currentPosition?.toLong() ?: 0L
                        val dur = (player?.duration ?: 1).coerceAtLeast(1)
                        _playbackPositionMs.value = pos
                        _playbackProgress.value = (pos.toFloat() / dur.toFloat()).coerceIn(0f, 1f)
                        delay(100L)
                    }
                }
            } catch (e: Exception) {
                stopPlayback()
                onError(e.localizedMessage ?: "Audio playback failed.")
            }
        }
    }

    fun stopPlayback() {
        playbackTickerJob?.cancel()
        playbackTickerJob = null
        try {
            if (player?.isPlaying == true) {
                player?.stop()
            }
            player?.release()
        } catch (_: Exception) {
        }
        player = null
        _playingMessageId.value = null
        _playbackProgress.value = 0f
        _playbackPositionMs.value = 0L
    }

    fun releaseAll() {
        cancelRecording()
        stopPlayback()
    }
}

class CallAudioController(context: Context) {
    private val audioManager = context.applicationContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private var previousMode: Int = AudioManager.MODE_NORMAL
    private var previousSpeaker: Boolean = false
    private var previousMute: Boolean = false
    private var active: Boolean = false

    fun configureForCall(isVideoCall: Boolean) {
        val am = audioManager ?: return
        if (!active) {
            previousMode = am.mode
            @Suppress("DEPRECATION")
            previousSpeaker = am.isSpeakerphoneOn
            previousMute = am.isMicrophoneMute
            active = true
        }
        try {
            am.mode = AudioManager.MODE_IN_COMMUNICATION
            @Suppress("DEPRECATION")
            am.isSpeakerphoneOn = isVideoCall
            am.isMicrophoneMute = false
        } catch (_: Exception) {
        }
    }

    fun setSpeakerphone(enabled: Boolean) {
        try {
            @Suppress("DEPRECATION")
            audioManager?.isSpeakerphoneOn = enabled
        } catch (_: Exception) {
        }
    }

    fun setMicMuted(muted: Boolean) {
        try {
            audioManager?.isMicrophoneMute = muted
        } catch (_: Exception) {
        }
    }

    fun restoreAudioState() {
        if (!active) return
        val am = audioManager ?: return
        try {
            am.isMicrophoneMute = previousMute
            @Suppress("DEPRECATION")
            am.isSpeakerphoneOn = previousSpeaker
            am.mode = previousMode
        } catch (_: Exception) {
        }
        active = false
    }
}

fun formatDurationSeconds(durationMs: Long): String {
    val totalSeconds = (durationMs / 1000L).coerceAtLeast(0L)
    val mins = totalSeconds / 60L
    val secs = totalSeconds % 60L
    return String.format(Locale.US, "%d:%02d", mins, secs)
}
