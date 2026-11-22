package com.example.data.media

import android.content.BroadcastReceiver
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.media.PlaybackParams
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.MediaStore
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Base64
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.example.data.notifications.WesalNotificationHelper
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
    val durationMs: Long = 0L,
    val speed: Float = 1.0f,
    val title: String = "",
    val chatId: String? = null,
) {
    fun speedLabel(): String = when {
        speed >= 1.9f -> "2x"
        speed >= 1.4f -> "1.5x"
        else -> "1x"
    }
}

sealed interface VoiceExportResult {
    data class SavedToMusic(val fileName: String) : VoiceExportResult
    data class ShareReady(val uri: Uri, val fileName: String) : VoiceExportResult
}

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

    private val _previewRecording = MutableStateFlow<RecordedVoiceNote?>(null)
    val previewRecording: StateFlow<RecordedVoiceNote?> = _previewRecording.asStateFlow()

    private val _isPreviewPlaying = MutableStateFlow(false)
    val isPreviewPlaying: StateFlow<Boolean> = _isPreviewPlaying.asStateFlow()

    private val _previewProgress = MutableStateFlow(0f)
    val previewProgress: StateFlow<Float> = _previewProgress.asStateFlow()

    private var player: MediaPlayer? = null
    private var playbackJob: Job? = null
    private var previewPlayer: MediaPlayer? = null
    private var previewJob: Job? = null
    private var currentTempPlaybackFile: File? = null
    private val _playbackState = MutableStateFlow(PlaybackState())
    val playbackState: StateFlow<PlaybackState> = _playbackState.asStateFlow()

    private var speechRecognizer: SpeechRecognizer? = null
    private val _isTranscribing = MutableStateFlow(false)
    val isTranscribing: StateFlow<Boolean> = _isTranscribing.asStateFlow()

    private var receiverRegistered = false
    private val playbackActionReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            when (intent?.action) {
                WesalNotificationHelper.ACTION_VOICE_TOGGLE -> toggleActivePauseResume()
                WesalNotificationHelper.ACTION_VOICE_STOP -> stopPlayback()
            }
        }
    }

    init {
        registerActionReceiver()
    }

    private fun registerActionReceiver() {
        if (receiverRegistered) return
        val filter = IntentFilter().apply {
            addAction(WesalNotificationHelper.ACTION_VOICE_TOGGLE)
            addAction(WesalNotificationHelper.ACTION_VOICE_STOP)
        }
        runCatching {
            ContextCompat.registerReceiver(
                context.applicationContext,
                playbackActionReceiver,
                filter,
                ContextCompat.RECEIVER_NOT_EXPORTED,
            )
            receiverRegistered = true
        }
    }

    fun startRecording(scope: CoroutineScope): Result<Unit> {
        return try {
            stopPlayback()
            discardPreview()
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

    fun finishRecordingForPreview(): Result<RecordedVoiceNote> {
        return stopAndBuildRecording().onSuccess { rec ->
            _previewRecording.value = rec
            _previewProgress.value = 0f
            _isPreviewPlaying.value = false
        }
    }

    fun togglePreviewPlayback(scope: CoroutineScope) {
        val rec = _previewRecording.value ?: return
        val active = previewPlayer
        if (active != null) {
            if (_isPreviewPlaying.value) {
                runCatching { active.pause() }
                _isPreviewPlaying.value = false
            } else {
                runCatching { active.start() }
                _isPreviewPlaying.value = true
            }
            return
        }

        stopPreviewPlayer()
        runCatching {
            val bytes = Base64.decode(rec.base64, Base64.DEFAULT)
            val file = File(context.cacheDir, "voice_preview_temp.m4a")
            file.writeBytes(bytes)
            val mp = MediaPlayer().apply {
                setDataSource(file.absolutePath)
                prepare()
                setOnCompletionListener {
                    stopPreviewPlayer()
                    _previewProgress.value = 0f
                }
                start()
            }
            previewPlayer = mp
            _isPreviewPlaying.value = true
            previewJob = scope.launch(Dispatchers.Main) {
                while (previewPlayer != null) {
                    val cur = previewPlayer ?: break
                    val total = cur.duration.coerceAtLeast(1)
                    val pos = cur.currentPosition.coerceAtLeast(0)
                    _isPreviewPlaying.value = cur.isPlaying
                    _previewProgress.value = (pos.toFloat() / total.toFloat()).coerceIn(0f, 1f)
                    delay(80L)
                }
            }
        }.onFailure {
            stopPreviewPlayer()
        }
    }

    fun discardPreview() {
        stopPreviewPlayer()
        _previewRecording.value = null
        _previewProgress.value = 0f
    }

    fun consumePreviewForSend(): RecordedVoiceNote? {
        val rec = _previewRecording.value ?: return null
        discardPreview()
        return rec
    }

    private fun stopPreviewPlayer() {
        previewJob?.cancel()
        previewJob = null
        runCatching { previewPlayer?.stop() }
        runCatching { previewPlayer?.release() }
        previewPlayer = null
        _isPreviewPlaying.value = false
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

    fun togglePlayback(
        messageId: String,
        base64: String,
        scope: CoroutineScope,
        title: String = "رسالة صوتية",
        chatId: String? = null,
    ) {
        val current = _playbackState.value
        if (current.playingMessageId == messageId && player != null) {
            toggleActivePauseResume()
            return
        }

        val preservedSpeed = current.speed.takeIf { it in listOf(1.0f, 1.5f, 2.0f) } ?: 1.0f
        stopPlayback()
        try {
            val bytes = Base64.decode(base64, Base64.DEFAULT)
            val tempFile = File(context.cacheDir, "play_${messageId.hashCode()}.m4a")
            tempFile.writeBytes(bytes)
            currentTempPlaybackFile = tempFile

            val mp = MediaPlayer().apply {
                setDataSource(tempFile.absolutePath)
                prepare()
                if (preservedSpeed != 1.0f) {
                    runCatching {
                        playbackParams = PlaybackParams().setSpeed(preservedSpeed)
                    }
                }
                setOnCompletionListener {
                    stopPlayback()
                    tempFile.delete()
                }
                start()
            }
            player = mp
            val nextState = PlaybackState(
                playingMessageId = messageId,
                isPlaying = true,
                progress = 0f,
                positionMs = 0L,
                durationMs = mp.duration.coerceAtLeast(0).toLong(),
                speed = preservedSpeed,
                title = title,
                chatId = chatId,
            )
            _playbackState.value = nextState
            updatePlaybackNotification(nextState)

            playbackJob = scope.launch(Dispatchers.Main) {
                while (player != null) {
                    val activePlayer = player ?: break
                    val total = activePlayer.duration.coerceAtLeast(1)
                    val pos = activePlayer.currentPosition.coerceAtLeast(0)
                    _playbackState.value = _playbackState.value.copy(
                        isPlaying = activePlayer.isPlaying,
                        progress = (pos.toFloat() / total.toFloat()).coerceIn(0f, 1f),
                        positionMs = pos.toLong(),
                        durationMs = total.toLong(),
                    )
                    delay(100L)
                }
            }
        } catch (_: Exception) {
            stopPlayback()
        }
    }

    private fun toggleActivePauseResume() {
        val activePlayer = player ?: return
        val current = _playbackState.value
        if (current.isPlaying) {
            runCatching { activePlayer.pause() }
            val paused = current.copy(isPlaying = false)
            _playbackState.value = paused
            updatePlaybackNotification(paused)
        } else {
            runCatching {
                if (current.speed != 1.0f) {
                    activePlayer.playbackParams = PlaybackParams().setSpeed(current.speed)
                }
                activePlayer.start()
            }
            val playing = current.copy(isPlaying = true)
            _playbackState.value = playing
            updatePlaybackNotification(playing)
        }
    }

    fun cyclePlaybackSpeed() {
        val current = _playbackState.value
        val nextSpeed = when {
            current.speed < 1.3f -> 1.5f
            current.speed < 1.8f -> 2.0f
            else -> 1.0f
        }
        val activePlayer = player
        if (activePlayer != null) {
            val wasPlaying = activePlayer.isPlaying
            runCatching {
                activePlayer.playbackParams = PlaybackParams().setSpeed(nextSpeed)
                if (!wasPlaying && activePlayer.isPlaying) {
                    activePlayer.pause()
                }
            }
        }
        val updated = current.copy(speed = nextSpeed)
        _playbackState.value = updated
        if (updated.playingMessageId != null) {
            updatePlaybackNotification(updated)
        }
    }

    fun seekToFraction(messageId: String, fraction: Float) {
        val activePlayer = player ?: return
        val current = _playbackState.value
        if (current.playingMessageId != messageId) return
        val clamped = fraction.coerceIn(0f, 1f)
        val total = activePlayer.duration.coerceAtLeast(1)
        val targetMs = (total * clamped).toInt().coerceIn(0, total)
        runCatching {
            activePlayer.seekTo(targetMs)
            _playbackState.value = current.copy(
                progress = clamped,
                positionMs = targetMs.toLong(),
                durationMs = total.toLong(),
            )
        }
    }

    private fun updatePlaybackNotification(state: PlaybackState) {
        if (state.playingMessageId == null) return
        WesalNotificationHelper.showVoicePlaybackNotification(
            context = context.applicationContext,
            title = state.title,
            isPlaying = state.isPlaying,
            speedLabel = state.speedLabel(),
            chatId = state.chatId,
            messageId = state.playingMessageId,
        )
    }

    fun exportVoiceNoteToDevice(base64: String, fileNameHint: String): Result<VoiceExportResult> {
        return runCatching {
            val bytes = Base64.decode(base64, Base64.DEFAULT)
            val safeName = fileNameHint
                .replace(Regex("[^a-zA-Z0-9_-]"), "_")
                .ifBlank { "wesal_voice_${System.currentTimeMillis()}" }
                .let { if (it.endsWith(".m4a")) it else "$it.m4a" }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Audio.Media.DISPLAY_NAME, safeName)
                    put(MediaStore.Audio.Media.MIME_TYPE, "audio/mp4")
                    put(MediaStore.Audio.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MUSIC}/Wesal")
                    put(MediaStore.Audio.Media.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val itemUri = resolver.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, values)
                    ?: throw IllegalStateException("تعذر إنشاء ملف الصوت")
                try {
                    resolver.openOutputStream(itemUri)?.use { it.write(bytes) }
                        ?: throw IllegalStateException("تعذر الكتابة إلى وحدة التخزين")
                    values.clear()
                    values.put(MediaStore.Audio.Media.IS_PENDING, 0)
                    resolver.update(itemUri, values, null, null)
                    VoiceExportResult.SavedToMusic(safeName)
                } catch (e: Exception) {
                    resolver.delete(itemUri, null, null)
                    throw e
                }
            } else {
                val dir = File(context.cacheDir, "shared_files").apply { mkdirs() }
                val out = File(dir, safeName)
                out.writeBytes(bytes)
                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", out)
                VoiceExportResult.ShareReady(uri, safeName)
            }
        }
    }

    fun isSpeechRecognitionSupported(): Boolean =
        SpeechRecognizer.isRecognitionAvailable(context)

    fun startVoiceDictation(
        onPartialOrFinal: (String) -> Unit,
        onError: (String) -> Unit,
    ) {
        if (!isSpeechRecognitionSupported()) {
            onError("التفريغ الصوتي الفوري غير مدعوم على هذا الجهاز")
            return
        }
        stopVoiceDictation()
        runCatching {
            val recognizer = SpeechRecognizer.createSpeechRecognizer(context)
            speechRecognizer = recognizer
            recognizer.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    _isTranscribing.value = true
                }
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {
                    _isTranscribing.value = false
                }
                override fun onError(error: Int) {
                    _isTranscribing.value = false
                    onError("تعذر التعرف على الصوت، حاول مجدداً بوضوح")
                }
                override fun onResults(results: Bundle?) {
                    _isTranscribing.value = false
                    val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    val best = matches?.firstOrNull()?.trim().orEmpty()
                    if (best.isNotEmpty()) {
                        onPartialOrFinal(best)
                    } else {
                        onError("لم يتم التقاط نص واضح")
                    }
                }
                override fun onPartialResults(partialResults: Bundle?) {
                    val partial = partialResults
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        ?.trim()
                        .orEmpty()
                    if (partial.isNotEmpty()) {
                        onPartialOrFinal(partial)
                    }
                }
                override fun onEvent(eventType: Int, params: Bundle?) {}
            })
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ar")
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            }
            _isTranscribing.value = true
            recognizer.startListening(intent)
        }.onFailure {
            _isTranscribing.value = false
            onError("تعذر تشغيل خدمة التعرف على الكلام")
        }
    }

    fun stopVoiceDictation() {
        _isTranscribing.value = false
        runCatching { speechRecognizer?.stopListening() }
        runCatching { speechRecognizer?.destroy() }
        speechRecognizer = null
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
        currentTempPlaybackFile?.delete()
        currentTempPlaybackFile = null
        val keepSpeed = _playbackState.value.speed
        _playbackState.value = PlaybackState(speed = keepSpeed)
        WesalNotificationHelper.dismissVoicePlaybackNotification(context.applicationContext)
    }

    fun release() {
        cancelRecording()
        discardPreview()
        stopPlayback()
        stopVoiceDictation()
        if (receiverRegistered) {
            runCatching {
                context.applicationContext.unregisterReceiver(playbackActionReceiver)
            }
            receiverRegistered = false
        }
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
