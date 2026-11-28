package com.brightcue.teleprompter.speech.engine

enum class SpeechEngineKind(val displayName: String, val badgeLabel: String, val isOnDevice: Boolean) {
    MLKIT_GENAI_ADVANCED(
        displayName = "Gemini Nano On-Device AI",
        badgeLabel = "Gemini Nano",
        isOnDevice = true
    ),
    MLKIT_ON_DEVICE_BASIC(
        displayName = "ML Kit On-Device Speech",
        badgeLabel = "On-Device AI",
        isOnDevice = true
    ),
    ANDROID_ON_DEVICE(
        displayName = "Android On-Device Speech",
        badgeLabel = "On-Device",
        isOnDevice = true
    ),
    ANDROID_STANDARD(
        displayName = "System Speech Recognition",
        badgeLabel = "System Speech",
        isOnDevice = false
    ),
    UNAVAILABLE(
        displayName = "Speech Unavailable",
        badgeLabel = "Timed Only",
        isOnDevice = false
    )
}

sealed interface EngineAvailability {
    data object Checking : EngineAvailability
    data class Ready(val kind: SpeechEngineKind) : EngineAvailability
    data class Downloadable(
        val kind: SpeechEngineKind,
        val fallbackKind: SpeechEngineKind? = null
    ) : EngineAvailability

    data class Downloading(
        val kind: SpeechEngineKind,
        val progress: Float?
    ) : EngineAvailability

    data class Unavailable(val reason: String) : EngineAvailability
}

sealed interface SpeechEvent {
    data class Listening(val engineKind: SpeechEngineKind) : SpeechEvent
    data class PartialTranscript(val text: String) : SpeechEvent
    data class FinalTranscript(val text: String) : SpeechEvent
    data class AudioLevel(val normalizedLevel: Float) : SpeechEvent
    data class Error(val message: String, val recoverable: Boolean) : SpeechEvent
    data object Stopped : SpeechEvent
}
