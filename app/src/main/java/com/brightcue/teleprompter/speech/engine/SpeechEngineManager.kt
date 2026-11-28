package com.brightcue.teleprompter.speech.engine

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer as PlatformSpeechRecognizer
import com.google.mlkit.genai.common.DownloadStatus
import com.google.mlkit.genai.common.FeatureStatus
import com.google.mlkit.genai.common.GenAiException
import com.google.mlkit.genai.common.audio.AudioSource
import com.google.mlkit.genai.speechrecognition.SpeechRecognition
import com.google.mlkit.genai.speechrecognition.SpeechRecognizer as MlKitSpeechRecognizer
import com.google.mlkit.genai.speechrecognition.SpeechRecognizerOptions
import com.google.mlkit.genai.speechrecognition.SpeechRecognizerResponse
import com.google.mlkit.genai.speechrecognition.speechRecognizerOptions
import com.google.mlkit.genai.speechrecognition.speechRecognizerRequest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

class SpeechEngineManager(private val context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _availability = MutableStateFlow<EngineAvailability>(EngineAvailability.Checking)
    val availability: StateFlow<EngineAvailability> = _availability.asStateFlow()

    @Volatile
    private var cachedTierOrder: List<SpeechEngineKind>? = null

    private var downloadJob: Job? = null

    init {
        scope.launch {
            refreshAvailability()
        }
    }

    suspend fun refreshAvailability(force: Boolean = false) {
        if (!force && _availability.value is EngineAvailability.Downloading) return
        _availability.value = EngineAvailability.Checking

        val mlKitSupported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
        val advancedStatus = if (mlKitSupported) {
            checkMlKitStatus(SpeechRecognizerOptions.Mode.MODE_ADVANCED)
        } else {
            FeatureStatus.UNAVAILABLE
        }
        val basicStatus = if (mlKitSupported) {
            checkMlKitStatus(SpeechRecognizerOptions.Mode.MODE_BASIC)
        } else {
            FeatureStatus.UNAVAILABLE
        }
        val platformFallback = detectPlatformFallback()

        val tiers = mutableListOf<SpeechEngineKind>()
        if (mlKitSupported) {
            if (advancedStatus == FeatureStatus.AVAILABLE) {
                tiers += SpeechEngineKind.MLKIT_GENAI_ADVANCED
            }
            if (basicStatus == FeatureStatus.AVAILABLE) {
                tiers += SpeechEngineKind.MLKIT_ON_DEVICE_BASIC
            }
        }
        if (platformFallback == SpeechEngineKind.ANDROID_ON_DEVICE) {
            tiers += SpeechEngineKind.ANDROID_ON_DEVICE
            if (runCatching { PlatformSpeechRecognizer.isRecognitionAvailable(context) }.getOrDefault(false)) {
                tiers += SpeechEngineKind.ANDROID_STANDARD
            }
        } else if (platformFallback != null) {
            tiers += platformFallback
        }
        cachedTierOrder = tiers

        _availability.value = when {
            advancedStatus == FeatureStatus.AVAILABLE ->
                EngineAvailability.Ready(SpeechEngineKind.MLKIT_GENAI_ADVANCED)

            basicStatus == FeatureStatus.AVAILABLE ->
                EngineAvailability.Ready(SpeechEngineKind.MLKIT_ON_DEVICE_BASIC)

            advancedStatus == FeatureStatus.DOWNLOADING ->
                EngineAvailability.Downloading(SpeechEngineKind.MLKIT_GENAI_ADVANCED, progress = null)

            basicStatus == FeatureStatus.DOWNLOADING ->
                EngineAvailability.Downloading(SpeechEngineKind.MLKIT_ON_DEVICE_BASIC, progress = null)

            advancedStatus == FeatureStatus.DOWNLOADABLE ->
                EngineAvailability.Downloadable(
                    kind = SpeechEngineKind.MLKIT_GENAI_ADVANCED,
                    fallbackKind = platformFallback
                )

            basicStatus == FeatureStatus.DOWNLOADABLE ->
                EngineAvailability.Downloadable(
                    kind = SpeechEngineKind.MLKIT_ON_DEVICE_BASIC,
                    fallbackKind = platformFallback
                )

            platformFallback != null ->
                EngineAvailability.Ready(platformFallback)

            else ->
                EngineAvailability.Unavailable(
                    "No on-device or system speech recognition service is available. Timed Scroll mode is ready."
                )
        }
    }

    fun downloadOnDeviceModel() {
        val current = _availability.value
        val targetKind = when (current) {
            is EngineAvailability.Downloadable -> current.kind
            else -> return
        }
        val mode = when (targetKind) {
            SpeechEngineKind.MLKIT_GENAI_ADVANCED -> SpeechRecognizerOptions.Mode.MODE_ADVANCED
            SpeechEngineKind.MLKIT_ON_DEVICE_BASIC -> SpeechRecognizerOptions.Mode.MODE_BASIC
            else -> return
        }

        if (downloadJob?.isActive == true) return
        downloadJob = scope.launch {
            var totalBytes = 0L
            var client: MlKitSpeechRecognizer? = null
            try {
                _availability.value = EngineAvailability.Downloading(targetKind, progress = null)
                client = createMlKitClient(mode)
                client.download().collect { status ->
                    when (status) {
                        is DownloadStatus.DownloadStarted -> {
                            totalBytes = status.bytesToDownload
                            _availability.value = EngineAvailability.Downloading(targetKind, progress = 0f)
                        }

                        is DownloadStatus.DownloadProgress -> {
                            val pct = if (totalBytes > 0L) {
                                (status.totalBytesDownloaded.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
                            } else {
                                null
                            }
                            _availability.value = EngineAvailability.Downloading(targetKind, progress = pct)
                        }

                        DownloadStatus.DownloadCompleted -> {
                            _availability.value = EngineAvailability.Ready(targetKind)
                        }

                        is DownloadStatus.DownloadFailed -> {
                            // Finally block will force-refresh availability out of Downloading state
                        }
                    }
                }
            } catch (_: Throwable) {
                // Handled in finally via forced refresh
            } finally {
                runCatching { client?.close() }
                refreshAvailability(force = true)
            }
        }
    }

    fun startListening(): Flow<SpeechEvent> = flow {
        val tierOrder = cachedTierOrder ?: buildEngineTierOrder().also { cachedTierOrder = it }
        if (tierOrder.isEmpty()) {
            emit(
                SpeechEvent.Error(
                    message = "Speech tracking is unavailable on this device. Switch to Timed Scroll.",
                    recoverable = false
                )
            )
            emit(SpeechEvent.Stopped)
            return@flow
        }

        var lastError: String? = null
        for (kind in tierOrder) {
            var shouldFallback = false
            val subFlow = when (kind) {
                SpeechEngineKind.MLKIT_GENAI_ADVANCED ->
                    listenWithMlKit(SpeechRecognizerOptions.Mode.MODE_ADVANCED, kind)

                SpeechEngineKind.MLKIT_ON_DEVICE_BASIC ->
                    listenWithMlKit(SpeechRecognizerOptions.Mode.MODE_BASIC, kind)

                SpeechEngineKind.ANDROID_ON_DEVICE ->
                    listenWithPlatformRecognizer(preferOnDevice = true, kind = kind)

                SpeechEngineKind.ANDROID_STANDARD ->
                    listenWithPlatformRecognizer(preferOnDevice = false, kind = kind)

                SpeechEngineKind.UNAVAILABLE -> continue
            }

            subFlow.collect { event ->
                when (event) {
                    is FallbackTriggerEvent -> {
                        lastError = event.reason
                        shouldFallback = true
                    }

                    is SpeechEvent -> emit(event)
                }
            }

            if (!shouldFallback) {
                return@flow
            }
        }

        emit(
            SpeechEvent.Error(
                message = lastError ?: "Speech recognition could not be started.",
                recoverable = false
            )
        )
        emit(SpeechEvent.Stopped)
    }

    private suspend fun buildEngineTierOrder(): List<SpeechEngineKind> {
        val tiers = mutableListOf<SpeechEngineKind>()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (checkMlKitStatus(SpeechRecognizerOptions.Mode.MODE_ADVANCED) == FeatureStatus.AVAILABLE) {
                tiers += SpeechEngineKind.MLKIT_GENAI_ADVANCED
            }
            if (checkMlKitStatus(SpeechRecognizerOptions.Mode.MODE_BASIC) == FeatureStatus.AVAILABLE) {
                tiers += SpeechEngineKind.MLKIT_ON_DEVICE_BASIC
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            runCatching { PlatformSpeechRecognizer.isOnDeviceRecognitionAvailable(context) }.getOrDefault(false)
        ) {
            tiers += SpeechEngineKind.ANDROID_ON_DEVICE
        }
        if (runCatching { PlatformSpeechRecognizer.isRecognitionAvailable(context) }.getOrDefault(false)) {
            tiers += SpeechEngineKind.ANDROID_STANDARD
        }
        return tiers
    }

    private suspend fun checkMlKitStatus(mode: Int): Int {
        var client: MlKitSpeechRecognizer? = null
        return try {
            client = createMlKitClient(mode)
            client.checkStatus()
        } catch (_: Throwable) {
            FeatureStatus.UNAVAILABLE
        } finally {
            runCatching { client?.close() }
        }
    }

    private fun detectPlatformFallback(): SpeechEngineKind? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            runCatching { PlatformSpeechRecognizer.isOnDeviceRecognitionAvailable(context) }.getOrDefault(false)
        ) {
            return SpeechEngineKind.ANDROID_ON_DEVICE
        }
        if (runCatching { PlatformSpeechRecognizer.isRecognitionAvailable(context) }.getOrDefault(false)) {
            return SpeechEngineKind.ANDROID_STANDARD
        }
        return null
    }

    private fun createMlKitClient(mode: Int): MlKitSpeechRecognizer {
        val options = speechRecognizerOptions {
            locale = Locale.getDefault()
            preferredMode = mode
        }
        return SpeechRecognition.getClient(options)
    }

    private fun listenWithMlKit(mode: Int, kind: SpeechEngineKind): Flow<Any> = flow {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            emit(FallbackTriggerEvent("ML Kit microphone streaming requires Android 12+"))
            return@flow
        }
        var rapidCompletions = 0

        while (currentCoroutineContext().isActive) {
            var client: MlKitSpeechRecognizer? = null
            var micSource: AudioSource? = null
            var emittedListening = false
            val sessionStartMs = System.currentTimeMillis()
            var shouldContinueSession = false

            try {
                client = createMlKitClient(mode)
                micSource = AudioSource.fromMic()
                val request = speechRecognizerRequest {
                    audioSource = micSource
                    recognitionOptions {
                        enableWordTiming = true
                    }
                }

                emit(SpeechEvent.Listening(kind))
                emittedListening = true

                client.startRecognition(request).collect { response ->
                    when (response) {
                        is SpeechRecognizerResponse.PartialTextResponse -> {
                            if (response.text.isNotBlank()) {
                                rapidCompletions = 0
                                emit(SpeechEvent.PartialTranscript(response.text))
                            }
                        }

                        is SpeechRecognizerResponse.FinalTextResponse -> {
                            if (response.text.isNotBlank()) {
                                rapidCompletions = 0
                                emit(SpeechEvent.FinalTranscript(response.text))
                            }
                        }

                        is SpeechRecognizerResponse.AudioLevelResponse -> {
                            emit(SpeechEvent.AudioLevel(normalizeMlKitAudioLevel(response.audioLevel)))
                        }

                        is SpeechRecognizerResponse.ErrorResponse -> {
                            val ex = response.e
                            if (isFallbackError(ex)) {
                                throw FallbackAbortException(ex.message ?: "Switching speech engine")
                            } else {
                                emit(
                                    SpeechEvent.Error(
                                        message = humanizeGenAiError(ex),
                                        recoverable = ex.errorCode == GenAiException.ErrorCode.BUSY
                                    )
                                )
                            }
                        }

                        SpeechRecognizerResponse.CompletedResponse -> {
                            val elapsedMs = System.currentTimeMillis() - sessionStartMs
                            if (elapsedMs < 500L) {
                                rapidCompletions += 1
                            } else {
                                rapidCompletions = 0
                            }
                            if (rapidCompletions >= 3) {
                                throw FallbackAbortException("On-device speech session ended unexpectedly")
                            }
                            shouldContinueSession = true
                        }
                    }
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (fa: FallbackAbortException) {
                emit(FallbackTriggerEvent(fa.reason))
                return@flow
            } catch (ex: GenAiException) {
                if (!emittedListening || isFallbackError(ex)) {
                    emit(FallbackTriggerEvent(ex.message ?: "ML Kit speech unavailable"))
                } else {
                    emit(SpeechEvent.Error(humanizeGenAiError(ex), recoverable = false))
                    emit(SpeechEvent.Stopped)
                }
                return@flow
            } catch (t: Throwable) {
                if (!emittedListening) {
                    emit(FallbackTriggerEvent(t.message ?: "Unable to open on-device speech"))
                } else {
                    emit(SpeechEvent.Error(t.message ?: "Speech recognition interrupted", recoverable = true))
                    emit(SpeechEvent.Stopped)
                }
                return@flow
            } finally {
                withContext(NonCancellable) {
                    runCatching { client?.stopRecognition() }
                    runCatching { micSource?.close() }
                    runCatching { client?.close() }
                }
            }

            if (!shouldContinueSession) {
                emit(SpeechEvent.Stopped)
                return@flow
            }
            delay(60L)
        }
    }.flowOn(Dispatchers.IO)

    private fun listenWithPlatformRecognizer(
        preferOnDevice: Boolean,
        kind: SpeechEngineKind
    ): Flow<Any> = callbackFlow {
        var active = true
        var recognizer: PlatformSpeechRecognizer? = null
        var restartJob: Job? = null
        var consecutiveErrors = 0

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault().toLanguageTag())
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, preferOnDevice)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }

        fun scheduleRestart(delayMs: Long = 160L) {
            if (!active) return
            restartJob?.cancel()
            restartJob = launch(Dispatchers.Main) {
                delay(delayMs)
                if (active) {
                    runCatching { recognizer?.startListening(intent) }
                }
            }
        }

        try {
            val activeRecognizer = if (preferOnDevice && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                PlatformSpeechRecognizer.createOnDeviceSpeechRecognizer(context)
            } else {
                PlatformSpeechRecognizer.createSpeechRecognizer(context)
            }
            recognizer = activeRecognizer

            activeRecognizer.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    trySend(SpeechEvent.Listening(kind))
                }

                override fun onBeginningOfSpeech() {
                    consecutiveErrors = 0
                }

                override fun onRmsChanged(rmsdB: Float) {
                    val normalized = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
                    trySend(SpeechEvent.AudioLevel(normalized))
                }

                override fun onBufferReceived(buffer: ByteArray?) = Unit
                override fun onEndOfSpeech() = Unit

                override fun onError(error: Int) {
                    if (!active) return
                    when (error) {
                        PlatformSpeechRecognizer.ERROR_NO_MATCH,
                        PlatformSpeechRecognizer.ERROR_SPEECH_TIMEOUT -> {
                            consecutiveErrors = 0
                            scheduleRestart(60L)
                        }

                        PlatformSpeechRecognizer.ERROR_RECOGNIZER_BUSY -> {
                            consecutiveErrors += 1
                            runCatching { recognizer?.cancel() }
                            if (consecutiveErrors >= MAX_PLATFORM_ERRORS) {
                                active = false
                                if (preferOnDevice) {
                                    trySend(FallbackTriggerEvent("Platform recognizer stayed busy"))
                                } else {
                                    trySend(
                                        SpeechEvent.Error(
                                            message = "Speech recognizer is busy. Try Timed Scroll or restart.",
                                            recoverable = false
                                        )
                                    )
                                }
                                close()
                            } else {
                                scheduleRestart(380L)
                            }
                        }

                        PlatformSpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> {
                            active = false
                            trySend(
                                SpeechEvent.Error(
                                    message = "Microphone permission is required for Voice AI.",
                                    recoverable = false
                                )
                            )
                            close()
                        }

                        else -> {
                            consecutiveErrors += 1
                            if (preferOnDevice) {
                                active = false
                                trySend(FallbackTriggerEvent("Platform on-device recognizer error $error"))
                                close()
                            } else if (consecutiveErrors >= MAX_PLATFORM_ERRORS) {
                                active = false
                                trySend(
                                    SpeechEvent.Error(
                                        message = "Speech recognition error ($error). Switch to Timed Scroll.",
                                        recoverable = false
                                    )
                                )
                                close()
                            } else {
                                scheduleRestart(400L)
                            }
                        }
                    }
                }

                override fun onResults(results: Bundle?) {
                    consecutiveErrors = 0
                    val text = results
                        ?.getStringArrayList(PlatformSpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                    if (!text.isNullOrBlank()) {
                        trySend(SpeechEvent.FinalTranscript(text))
                    }
                    scheduleRestart(50L)
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    consecutiveErrors = 0
                    val text = partialResults
                        ?.getStringArrayList(PlatformSpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                    if (!text.isNullOrBlank()) {
                        trySend(SpeechEvent.PartialTranscript(text))
                    }
                }

                override fun onEvent(eventType: Int, params: Bundle?) = Unit
            })

            activeRecognizer.startListening(intent)
            trySend(SpeechEvent.Listening(kind))
        } catch (t: Throwable) {
            trySend(FallbackTriggerEvent(t.message ?: "Platform speech failed"))
            close()
        }

        awaitClose {
            active = false
            restartJob?.cancel()
            runCatching { recognizer?.stopListening() }
            runCatching { recognizer?.cancel() }
            runCatching { recognizer?.destroy() }
        }
    }.flowOn(Dispatchers.Main)

    private fun normalizeMlKitAudioLevel(level: Int): Float {
        return when {
            level < 0 -> ((level + 60f) / 60f).coerceIn(0f, 1f)
            level <= 12 -> (level / 12f).coerceIn(0f, 1f)
            else -> (level / 100f).coerceIn(0f, 1f)
        }
    }

    private fun isFallbackError(ex: GenAiException): Boolean {
        return when (ex.errorCode) {
            GenAiException.ErrorCode.NOT_AVAILABLE,
            GenAiException.ErrorCode.NOT_SUPPORTED,
            GenAiException.ErrorCode.AICORE_INCOMPATIBLE,
            GenAiException.ErrorCode.NEEDS_SYSTEM_UPDATE -> true
            else -> false
        }
    }

    private fun humanizeGenAiError(ex: GenAiException): String {
        return when (ex.errorCode) {
            GenAiException.ErrorCode.BUSY -> "On-device AI engine is busy. Try again in a moment."
            GenAiException.ErrorCode.PER_APP_BATTERY_USE_QUOTA_EXCEEDED ->
                "On-device AI battery quota reached. Switching to Timed Scroll is recommended."
            GenAiException.ErrorCode.NOT_ENOUGH_DISK_SPACE ->
                "Not enough storage to run on-device speech AI."
            else -> ex.message ?: "Speech recognition error (${ex.errorCode})"
        }
    }

    private data class FallbackTriggerEvent(val reason: String)
    private class FallbackAbortException(val reason: String) : RuntimeException(reason)

    companion object {
        private const val MAX_PLATFORM_ERRORS = 5
    }
}
