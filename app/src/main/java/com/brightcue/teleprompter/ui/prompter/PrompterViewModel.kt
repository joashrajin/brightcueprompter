package com.brightcue.teleprompter.ui.prompter

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.brightcue.teleprompter.data.ScriptRepository
import com.brightcue.teleprompter.data.SettingsRepository
import com.brightcue.teleprompter.data.model.PrompterSettings
import com.brightcue.teleprompter.data.model.TrackingMode
import com.brightcue.teleprompter.speech.alignment.AlignmentUpdate
import com.brightcue.teleprompter.speech.alignment.ScriptAligner
import com.brightcue.teleprompter.speech.alignment.ScriptToken
import com.brightcue.teleprompter.speech.engine.EngineAvailability
import com.brightcue.teleprompter.speech.engine.SpeechEngineKind
import com.brightcue.teleprompter.speech.engine.SpeechEngineManager
import com.brightcue.teleprompter.speech.engine.SpeechEvent
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class PrompterUiState(
    val scriptTitle: String = "",
    val scriptBody: String = "",
    val tokens: List<ScriptToken> = emptyList(),
    val wordCount: Int = 0,
    val settings: PrompterSettings = PrompterSettings(),
    val engineAvailability: EngineAvailability = EngineAvailability.Checking,
    val activeEngineKind: SpeechEngineKind? = null,
    val isRunning: Boolean = false,
    val countdownRemaining: Int? = null,
    val currentWordIndex: Int = -1,
    val progressFraction: Float = 0f,
    val elapsedSeconds: Int = 0,
    val audioLevel: Float = 0f,
    val isFinished: Boolean = false,
    val isAtPauseCue: Boolean = false,
    val lastVoiceActivityMs: Long = 0L,
    val statusMessage: String? = null,
    val hudBannerMessage: String? = null,
    val showControls: Boolean = true,
    val resetGeneration: Int = 0
)

class PrompterViewModel(
    private val scriptId: String,
    private val scriptRepository: ScriptRepository,
    private val settingsRepository: SettingsRepository,
    private val speechEngineManager: SpeechEngineManager
) : ViewModel() {

    private var aligner = ScriptAligner("")
    private var playbackJob: Job? = null
    private var timerJob: Job? = null
    private var countdownJob: Job? = null
    private var finishStopJob: Job? = null

    private val _uiState = MutableStateFlow(PrompterUiState())
    val uiState: StateFlow<PrompterUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val script = scriptRepository.getScript(scriptId)
            val body = script?.body.orEmpty()
            aligner = ScriptAligner(body)
            val initialSettings = settingsRepository.settings.first()
            _uiState.update {
                it.copy(
                    scriptTitle = script?.title.orEmpty().ifBlank { "Untitled Script" },
                    scriptBody = body,
                    tokens = aligner.tokens,
                    wordCount = aligner.wordTokens.size,
                    settings = initialSettings
                )
            }
        }

        viewModelScope.launch {
            settingsRepository.settings.collect { updated ->
                _uiState.update { it.copy(settings = updated) }
            }
        }

        viewModelScope.launch {
            speechEngineManager.availability.collect { availability ->
                _uiState.update { it.copy(engineAvailability = availability) }
            }
        }
    }

    fun toggleControlsVisibility() {
        _uiState.update { it.copy(showControls = !it.showControls) }
    }

    fun setControlsVisible(visible: Boolean) {
        _uiState.update { it.copy(showControls = visible) }
    }

    fun clearStatusMessage() {
        _uiState.update { it.copy(statusMessage = null) }
    }

    fun clearHudBannerMessage() {
        _uiState.update { it.copy(hudBannerMessage = null) }
    }

    fun nudgeScrollWpm(delta: Int) {
        val current = _uiState.value.settings.scrollWpm
        val next = (current + delta).coerceIn(PrompterSettings.MIN_WPM, PrompterSettings.MAX_WPM)
        viewModelScope.launch {
            settingsRepository.updateScrollWpm(next)
        }
        _uiState.update { it.copy(hudBannerMessage = "$next WPM") }
    }

    fun startPlayback() {
        val state = _uiState.value
        if (state.isRunning || state.countdownRemaining != null) return
        if (state.wordCount == 0) return

        if (state.isFinished) {
            resetSession()
        }

        val currentState = _uiState.value
        val shouldCountdown = currentState.currentWordIndex < 0 && currentState.settings.countdownSeconds > 0
        if (shouldCountdown) {
            countdownJob?.cancel()
            countdownJob = viewModelScope.launch {
                for (sec in currentState.settings.countdownSeconds downTo 1) {
                    _uiState.update { it.copy(countdownRemaining = sec, showControls = false) }
                    delay(1_000L)
                }
                _uiState.update { it.copy(countdownRemaining = null) }
                launchActiveMode()
            }
        } else {
            launchActiveMode()
        }
    }

    fun pausePlayback() {
        countdownJob?.cancel()
        countdownJob = null
        finishStopJob?.cancel()
        finishStopJob = null
        playbackJob?.cancel()
        playbackJob = null
        timerJob?.cancel()
        timerJob = null
        _uiState.update {
            it.copy(
                isRunning = false,
                countdownRemaining = null,
                audioLevel = 0f,
                showControls = true
            )
        }
    }

    fun resetSession() {
        pausePlayback()
        aligner.reset()
        _uiState.update {
            it.copy(
                currentWordIndex = -1,
                progressFraction = 0f,
                elapsedSeconds = 0,
                isFinished = false,
                isAtPauseCue = false,
                lastVoiceActivityMs = 0L,
                statusMessage = null,
                showControls = true,
                resetGeneration = it.resetGeneration + 1
            )
        }
    }

    fun switchTrackingMode(mode: TrackingMode) {
        val wasRunning = _uiState.value.isRunning
        viewModelScope.launch {
            settingsRepository.updateTrackingMode(mode)
            if (wasRunning) {
                finishStopJob?.cancel()
                finishStopJob = null
                playbackJob?.cancel()
                playbackJob = null
                timerJob?.cancel()
                timerJob = null
                _uiState.update { it.copy(audioLevel = 0f) }
                launchActiveMode(modeOverride = mode)
            }
        }
    }

    fun onManualWordAnchor(wordIndex: Int) {
        val update = aligner.jumpToWord(wordIndex)
        val atCue = aligner.isPauseCueImmediatelyAfter(update.currentWordIndex)
        _uiState.update {
            it.copy(
                currentWordIndex = update.currentWordIndex,
                progressFraction = update.progressFraction,
                isFinished = update.isFinished,
                isAtPauseCue = atCue
            )
        }
    }

    fun onTimedScrollSync(wordIndex: Int, progressFraction: Float, reachedEnd: Boolean) {
        val update = aligner.jumpToWord(wordIndex)
        val atCue = aligner.isPauseCueImmediatelyAfter(update.currentWordIndex)
        _uiState.update {
            it.copy(
                currentWordIndex = update.currentWordIndex,
                progressFraction = progressFraction.coerceIn(0f, 1f),
                isFinished = reachedEnd || update.isFinished,
                isAtPauseCue = atCue
            )
        }
        if (reachedEnd) {
            pausePlayback()
        }
    }

    fun toggleMirror() {
        val next = !_uiState.value.settings.mirrorHorizontal
        viewModelScope.launch {
            settingsRepository.updateMirrorHorizontal(next)
        }
    }

    fun updateMirrorHorizontal(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.updateMirrorHorizontal(enabled) }
    }

    fun updateFontSize(sp: Float) {
        viewModelScope.launch { settingsRepository.updateFontSize(sp) }
    }

    fun updateLineHeight(multiplier: Float) {
        viewModelScope.launch { settingsRepository.updateLineHeight(multiplier) }
    }

    fun updateHorizontalMargin(dp: Float) {
        viewModelScope.launch { settingsRepository.updateHorizontalMargin(dp) }
    }

    fun updateScrollWpm(wpm: Int) {
        viewModelScope.launch { settingsRepository.updateScrollWpm(wpm) }
    }

    fun updateEyeLineFraction(fraction: Float) {
        viewModelScope.launch { settingsRepository.updateEyeLineFraction(fraction) }
    }

    fun updateCountdownSeconds(seconds: Int) {
        viewModelScope.launch { settingsRepository.updateCountdownSeconds(seconds) }
    }

    fun updateUseSerifFont(useSerif: Boolean) {
        viewModelScope.launch { settingsRepository.updateUseSerifFont(useSerif) }
    }

    fun downloadAiModel() {
        speechEngineManager.downloadOnDeviceModel()
    }

    fun refreshAiAvailability() {
        viewModelScope.launch { speechEngineManager.refreshAvailability(force = true) }
    }

    private fun launchActiveMode(modeOverride: TrackingMode? = null) {
        val mode = modeOverride ?: _uiState.value.settings.trackingMode
        _uiState.update {
            it.copy(
                isRunning = true,
                statusMessage = null
            )
        }
        startElapsedTimer()

        playbackJob?.cancel()
        playbackJob = when (mode) {
            TrackingMode.VOICE_AI -> launchVoiceTracking()
            TrackingMode.TIMED_SCROLL -> {
                _uiState.update { it.copy(activeEngineKind = null, audioLevel = 0f) }
                null
            }
        }
    }

    private fun startElapsedTimer() {
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            while (isActive) {
                delay(1_000L)
                _uiState.update { it.copy(elapsedSeconds = it.elapsedSeconds + 1) }
            }
        }
    }

    private fun launchVoiceTracking(): Job = viewModelScope.launch {
        speechEngineManager.startListening().collect { event ->
            when (event) {
                is SpeechEvent.Listening -> {
                    _uiState.update { it.copy(activeEngineKind = event.engineKind) }
                }

                is SpeechEvent.PartialTranscript -> {
                    _uiState.update { it.copy(lastVoiceActivityMs = System.currentTimeMillis()) }
                    val update = aligner.onTranscript(event.text, isFinal = false)
                    applyAlignmentUpdate(update)
                }

                is SpeechEvent.FinalTranscript -> {
                    _uiState.update { it.copy(lastVoiceActivityMs = System.currentTimeMillis()) }
                    val update = aligner.onTranscript(event.text, isFinal = true)
                    applyAlignmentUpdate(update)
                }

                is SpeechEvent.AudioLevel -> {
                    _uiState.update {
                        val smoothed = (it.audioLevel * 0.35f) + (event.normalizedLevel * 0.65f)
                        val voiceTime = if (event.normalizedLevel >= 0.14f) {
                            System.currentTimeMillis()
                        } else {
                            it.lastVoiceActivityMs
                        }
                        it.copy(audioLevel = smoothed, lastVoiceActivityMs = voiceTime)
                    }
                }

                is SpeechEvent.Error -> {
                    _uiState.update { it.copy(statusMessage = event.message) }
                    if (!event.recoverable) {
                        pausePlayback()
                    }
                }

                SpeechEvent.Stopped -> {
                    pausePlayback()
                }
            }
        }
    }

    private fun applyAlignmentUpdate(update: AlignmentUpdate) {
        if (!update.matched && _uiState.value.currentWordIndex == update.currentWordIndex) return
        val atCue = aligner.isPauseCueImmediatelyAfter(update.currentWordIndex)
        _uiState.update {
            it.copy(
                currentWordIndex = update.currentWordIndex,
                progressFraction = update.progressFraction,
                isFinished = update.isFinished,
                isAtPauseCue = atCue
            )
        }
        if (update.isFinished && finishStopJob == null) {
            finishStopJob = viewModelScope.launch {
                delay(650L)
                if (_uiState.value.isRunning && _uiState.value.isFinished) {
                    pausePlayback()
                }
            }
        }
    }

    override fun onCleared() {
        countdownJob?.cancel()
        finishStopJob?.cancel()
        playbackJob?.cancel()
        timerJob?.cancel()
    }

    class Factory(
        private val scriptId: String,
        private val scriptRepository: ScriptRepository,
        private val settingsRepository: SettingsRepository,
        private val speechEngineManager: SpeechEngineManager
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return PrompterViewModel(
                scriptId = scriptId,
                scriptRepository = scriptRepository,
                settingsRepository = settingsRepository,
                speechEngineManager = speechEngineManager
            ) as T
        }
    }
}
