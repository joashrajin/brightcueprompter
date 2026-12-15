package com.brightcue.teleprompter.data.model

import kotlinx.serialization.Serializable

@Serializable
enum class TrackingMode {
    VOICE_AI,
    TIMED_SCROLL
}

@Serializable
enum class StageMode(
    val displayName: String,
    val shortLabel: String,
    val description: String
) {
    AUTO("Auto", "Auto", "Handheld on phones, Lectern on tablets"),
    HANDHELD("Handheld", "Phone", "Compact phone speech layout with instant start"),
    LECTERN("Lectern", "Lectern", "Large podium text, centered column, and clear speech clock"),
    CAMERA_RIG("Camera Rig", "Camera", "Top lens eye-line, countdown, and beam-splitter mirror")
}

@Serializable
data class ModeStageProfile(
    val fontSizeSp: Float,
    val lineHeightMultiplier: Float,
    val horizontalMarginDp: Float,
    val eyeLineFraction: Float,
    val countdownSeconds: Int,
    val mirrorHorizontal: Boolean = false
)

object StageModeDefaults {
    const val TABLET_BREAKPOINT_DP = 600

    val handheld = ModeStageProfile(
        fontSizeSp = 34f,
        lineHeightMultiplier = 1.38f,
        horizontalMarginDp = 20f,
        eyeLineFraction = 0.38f,
        countdownSeconds = 0,
        mirrorHorizontal = false
    )

    val lectern = ModeStageProfile(
        fontSizeSp = 54f,
        lineHeightMultiplier = 1.50f,
        horizontalMarginDp = 48f,
        eyeLineFraction = 0.34f,
        countdownSeconds = 0,
        mirrorHorizontal = false
    )

    val cameraRig = ModeStageProfile(
        fontSizeSp = 40f,
        lineHeightMultiplier = 1.42f,
        horizontalMarginDp = 28f,
        eyeLineFraction = 0.22f,
        countdownSeconds = 3,
        mirrorHorizontal = false
    )

    fun forMode(mode: StageMode): ModeStageProfile = when (mode) {
        StageMode.HANDHELD, StageMode.AUTO -> handheld
        StageMode.LECTERN -> lectern
        StageMode.CAMERA_RIG -> cameraRig
    }

    fun resolveMode(
        preferred: StageMode,
        smallestWidthDp: Int,
        viewportMinSideDp: Float = smallestWidthDp.toFloat()
    ): StageMode {
        if (preferred != StageMode.AUTO) return preferred
        return if (smallestWidthDp >= TABLET_BREAKPOINT_DP || viewportMinSideDp >= TABLET_BREAKPOINT_DP) {
            StageMode.LECTERN
        } else {
            StageMode.HANDHELD
        }
    }

    fun maxReadingWidthDp(resolvedMode: StageMode): Float = when (resolvedMode) {
        StageMode.LECTERN -> 760f
        StageMode.CAMERA_RIG -> 620f
        StageMode.HANDHELD, StageMode.AUTO -> 560f
    }
}

@Serializable
data class PrompterSettings(
    val stageMode: StageMode = StageMode.AUTO,
    val handheldProfile: ModeStageProfile = StageModeDefaults.handheld,
    val lecternProfile: ModeStageProfile = StageModeDefaults.lectern,
    val cameraRigProfile: ModeStageProfile = StageModeDefaults.cameraRig,
    val scrollWpm: Int = 145,
    val useSerifFont: Boolean = false,
    val trackingMode: TrackingMode = TrackingMode.VOICE_AI,
    val targetDurationMinutes: Int = 0
) {
    fun profileFor(resolvedMode: StageMode): ModeStageProfile = when (resolvedMode) {
        StageMode.HANDHELD, StageMode.AUTO -> handheldProfile
        StageMode.LECTERN -> lecternProfile
        StageMode.CAMERA_RIG -> cameraRigProfile
    }

    companion object {
        const val MIN_FONT_SIZE_SP = 22f
        const val MAX_FONT_SIZE_SP = 88f
        const val MIN_LINE_HEIGHT = 1.2f
        const val MAX_LINE_HEIGHT = 1.8f
        const val MIN_MARGIN_DP = 12f
        const val MAX_MARGIN_DP = 80f
        const val MIN_WPM = 80
        const val MAX_WPM = 240
        const val MAX_TARGET_MINUTES = 60

        val TARGET_DURATION_PRESETS = listOf(0, 3, 5, 10, 15, 20)

        val EYE_LINE_PRESETS = listOf(
            "Top" to 0.22f,
            "Upper" to 0.34f,
            "Center" to 0.48f
        )

        val COUNTDOWN_PRESETS = listOf(0, 3, 5)
    }
}
