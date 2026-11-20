package com.example.data.media

import android.content.Context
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
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.min

data class RecordedVoiceNote(
    val base64: String,
    val durationMs: Long,
    val waveform: List<Long>,
)

data class PlaybackState(
    val playingMessageId: String? = null,
    val isPlaying: Boolean = false,
    val progress: Float = 0f,
    val positionMs: Long = 0L,
)

class VoiceNoteManager(private val context: Context) {
    private var recorder: MediaRecorder? = null
    private var outputFile: File? = null
    private var startTimeMs: Long = 0L
    private var amplitudeJob: Job? = null
    private val collectedAmplitudes = mutableListOf<Long>()

    private val _isRecording = MutableStateFlow(false)
    val isRecording: StateFlow<Boolean> = _isRecording.asStateFlow()

    private val _recordingDurationMs = MutableStateFlow(0L)
    val recordingDurationMs: StateFlow<Long> = _recordingDurationMs.asStateFlow()

    private val _liveAmplitudes = MutableStateFlow<List<Long>>(emptyList())
    val liveAmplitudes: StateFlow<List<Long>> = _liveAmplitudes.asStateFlow()

    private var player: MediaPlayer? = null
    private var playbackJob: Job? = null
    private val _playbackState = MutableStateFlow(PlaybackState())
    val playbackState: StateFlow<PlaybackState> = _playbackState.asStateFlow()

    fun startRecording(scope: CoroutineScope): Result<Unit> {
        return try {
            stopPlayback()
            cancelRecording()

            val file = File(context.cacheDir, "voice_${System.currentTimeMillis()}.m4a")
            val mediaRecorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }

            mediaRecorder.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioEncodingBitRate(24000)
                setAudioSamplingRate(16000)
                setMaxDuration(60_000)
                setOutputFile(file.absolutePath)
                prepare()
                start()
            }

            recorder = mediaRecorder
            outputFile = file
            startTimeMs = System.currentTimeMillis()
            collectedAmplitudes.clear()
            _isRecording.value = true
            _recordingDurationMs.value = 0L
            _liveAmplitudes.value = emptyList()

            amplitudeJob = scope.launch(Dispatchers.Main) {
                while (_isRecording.value) {
                    val elapsed = System.currentTimeMillis() - startTimeMs
                    _recordingDurationMs.value = elapsed
                    val amp = try {
                        val raw = recorder?.maxAmplitude ?: 0
                        min(100L, (raw / 327L).coerceIn(8L, 100L))
                    } catch (_: Exception) {
                        12L
                    }
                    collectedAmplitudes.add(amp)
                    _liveAmplitudes.value = collectedAmplitudes.takeLast(30)
                    if (elapsed >= 58_000L) {
                        break
                    }
                    delay(120L)
                }
            }
            Result.success(Unit)
        } catch (e: Exception) {
            cancelRecording()
            Result.failure(e)
        }
    }

    fun stopAndBuildRecording(): Result<RecordedVoiceNote> {
        val file = outputFile ?: return Result.failure(IllegalStateException("لا يوجد تسجيل نشط"))
        val duration = (System.currentTimeMillis() - startTimeMs).coerceAtLeast(500L)
        return try {
            amplitudeJob?.cancel()
            amplitudeJob = null
            recorder?.apply {
                try {
                    stop()
                } catch (_: Exception) {
                }
                release()
            }
            recorder = null
            _isRecording.value = false
            _recordingDurationMs.value = 0L

            val bytes = if (file.exists()) file.readBytes() else ByteArray(0)
            file.delete()
            outputFile = null

            if (bytes.isEmpty()) {
                return Result.failure(IllegalStateException("التسجيل الصوتي فارغ"))
            }
            if (bytes.size > 400 * 1024) {
                return Result.failure(IllegalArgumentException("التسجيل الصوتي طويل جداً للمزامنة السحابية"))
            }

            val base64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
            val normalizedWave = downsampleWaveform(collectedAmplitudes, 28)
            Result.success(
                RecordedVoiceNote(
                    base64 = base64,
                    durationMs = duration.coerceAtMost(120_000L),
                    waveform = normalizedWave,
                )
            )
        } catch (e: Exception) {
            cancelRecording()
            Result.failure(e)
        }
    }

    fun cancelRecording() {
        amplitudeJob?.cancel()
        amplitudeJob = null
        try {
            recorder?.stop()
        } catch (_: Exception) {
        }
        try {
            recorder?.release()
        } catch (_: Exception) {
        }
        recorder = null
        outputFile?.delete()
        outputFile = null
        _isRecording.value = false
        _recordingDurationMs.value = 0L
        _liveAmplitudes.value = emptyList()
    }

    fun togglePlayback(messageId: String, base64: String, scope: CoroutineScope) {
        val current = _playbackState.value
        if (current.playingMessageId == messageId && player != null) {
            if (current.isPlaying) {
                player?.pause()
                _playbackState.value = current.copy(isPlaying = false)
            } else {
                player?.start()
                _playbackState.value = current.copy(isPlaying = true)
            }
            return
        }

        stopPlayback()
        try {
            val bytes = Base64.decode(base64, Base64.DEFAULT)
            val tempFile = File(context.cacheDir, "play_${messageId.hashCode()}.m4a")
            tempFile.writeBytes(bytes)

            val mp = MediaPlayer().apply {
                setDataSource(tempFile.absolutePath)
                prepare()
                setOnCompletionListener {
                    stopPlayback()
                    tempFile.delete()
                }
                start()
            }
            player = mp
            _playbackState.value = PlaybackState(
                playingMessageId = messageId,
                isPlaying = true,
                progress = 0f,
                positionMs = 0L,
            )

            playbackJob = scope.launch(Dispatchers.Main) {
                while (player != null) {
                    val activePlayer = player ?: break
                    val total = activePlayer.duration.coerceAtLeast(1)
                    val pos = activePlayer.currentPosition.coerceAtLeast(0)
                    _playbackState.value = _playbackState.value.copy(
                        isPlaying = activePlayer.isPlaying,
                        progress = (pos.toFloat() / total.toFloat()).coerceIn(0f, 1f),
                        positionMs = pos.toLong(),
                    )
                    delay(100L)
                }
            }
        } catch (_: Exception) {
            stopPlayback()
        }
    }

    fun stopPlayback() {
        playbackJob?.cancel()
        playbackJob = null
        try {
            player?.stop()
        } catch (_: Exception) {
        }
        try {
            player?.release()
        } catch (_: Exception) {
        }
        player = null
        _playbackState.value = PlaybackState()
    }

    fun release() {
        cancelRecording()
        stopPlayback()
    }

    private fun downsampleWaveform(raw: List<Long>, targetBars: Int): List<Long> {
        if (raw.isEmpty()) {
            return List(targetBars) { idx -> 20L + ((idx * 17) % 55) }
        }
        if (raw.size <= targetBars) {
            val padded = raw.toMutableList()
            while (padded.size < targetBars) {
                padded.add(16L)
            }
            return padded
        }
        val step = raw.size.toFloat() / targetBars.toFloat()
        return List(targetBars) { idx ->
            val pos = (idx * step).toInt().coerceIn(0, raw.lastIndex)
            raw[pos].coerceIn(10L, 100L)
        }
    }
}
