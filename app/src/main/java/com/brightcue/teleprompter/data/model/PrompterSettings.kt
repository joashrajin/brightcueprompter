package com.brightcue.teleprompter.data.model

import kotlinx.serialization.Serializable

@Serializable
enum class TrackingMode {
    VOICE_AI,
    TIMED_SCROLL
}

@Serializable
data class PrompterSettings(
    val fontSizeSp: Float = 38f,
    val lineHeightMultiplier: Float = 1.42f,
    val horizontalMarginDp: Float = 28f,
    val scrollWpm: Int = 145,
    val eyeLineFraction: Float = 0.32f,
    val mirrorHorizontal: Boolean = false,
    val countdownSeconds: Int = 3,
    val useSerifFont: Boolean = false,
    val trackingMode: TrackingMode = TrackingMode.VOICE_AI
) {
    companion object {
        const val MIN_FONT_SIZE_SP = 24f
        const val MAX_FONT_SIZE_SP = 64f
        const val MIN_LINE_HEIGHT = 1.2f
        const val MAX_LINE_HEIGHT = 1.8f
        const val MIN_MARGIN_DP = 12f
        const val MAX_MARGIN_DP = 72f
        const val MIN_WPM = 80
        const val MAX_WPM = 240

        val EYE_LINE_PRESETS = listOf(
            "Top" to 0.22f,
            "Upper" to 0.32f,
            "Center" to 0.48f
        )

        val COUNTDOWN_PRESETS = listOf(0, 3, 5)
    }
}
