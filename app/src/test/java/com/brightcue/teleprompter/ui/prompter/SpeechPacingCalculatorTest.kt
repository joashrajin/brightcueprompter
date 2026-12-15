package com.brightcue.teleprompter.ui.prompter

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SpeechPacingCalculatorTest {

    @Test
    fun compute_beforeStartUsesConfiguredWpm() {
        val snapshot = SpeechPacingCalculator.compute(
            elapsedSeconds = 0,
            totalWords = 300,
            currentWordIndex = -1,
            progressFraction = 0f,
            configuredWpm = 150,
            targetDurationMinutes = 0
        )

        assertEquals(0, snapshot.elapsedSeconds)
        assertEquals(120, snapshot.estimatedRemainingSeconds)
        assertNull(snapshot.targetRemainingSeconds)
        assertEquals(PacingAlertState.NORMAL, snapshot.alertState)
        assertNull(snapshot.paceDelta)
    }

    @Test
    fun compute_midSpeechBlendsLiveSpeakingRateSmoothly() {
        // 30 words in 15s = 120 WPM live, configured = 180 WPM
        val snapshot = SpeechPacingCalculator.compute(
            elapsedSeconds = 15,
            totalWords = 180,
            currentWordIndex = 29,
            progressFraction = 30f / 180f,
            configuredWpm = 180,
            targetDurationMinutes = 0
        )

        // Blend should sit strictly between pure configured (50s at 180wpm) and pure live (75s at 120wpm)
        assertTrue(snapshot.estimatedRemainingSeconds in 51..74)
    }

    @Test
    fun compute_targetDurationNormalWarningAndOvertimeStates() {
        val normal = SpeechPacingCalculator.compute(
            elapsedSeconds = 60,
            totalWords = 600,
            currentWordIndex = 149,
            progressFraction = 0.25f,
            configuredWpm = 150,
            targetDurationMinutes = 5
        )
        assertEquals(240, normal.targetRemainingSeconds)
        assertEquals(PacingAlertState.NORMAL, normal.alertState)

        // 5 minutes = 300s, 15% warning threshold = 45s
        val warning = SpeechPacingCalculator.compute(
            elapsedSeconds = 265,
            totalWords = 600,
            currentWordIndex = 500,
            progressFraction = 0.84f,
            configuredWpm = 150,
            targetDurationMinutes = 5
        )
        assertEquals(35, warning.targetRemainingSeconds)
        assertEquals(PacingAlertState.WARNING, warning.alertState)

        val overtime = SpeechPacingCalculator.compute(
            elapsedSeconds = 315,
            totalWords = 600,
            currentWordIndex = 550,
            progressFraction = 0.92f,
            configuredWpm = 150,
            targetDurationMinutes = 5
        )
        assertEquals(-15, overtime.targetRemainingSeconds)
        assertEquals(PacingAlertState.OVERTIME, overtime.alertState)
    }

    @Test
    fun compute_paceDeltaDetectsOnPaceAheadAndBehind() {
        // Target 100s? Target 2 min = 120s. At 60s, expected progress is 0.50
        val onPace = SpeechPacingCalculator.compute(
            elapsedSeconds = 60,
            totalWords = 200,
            currentWordIndex = 99,
            progressFraction = 0.50f,
            configuredWpm = 150,
            targetDurationMinutes = 2
        )
        assertEquals(PaceDelta.ON_PACE, onPace.paceDelta)

        val ahead = SpeechPacingCalculator.compute(
            elapsedSeconds = 60,
            totalWords = 200,
            currentWordIndex = 139,
            progressFraction = 0.70f,
            configuredWpm = 150,
            targetDurationMinutes = 2
        )
        assertEquals(PaceDelta.AHEAD, ahead.paceDelta)

        val behind = SpeechPacingCalculator.compute(
            elapsedSeconds = 60,
            totalWords = 200,
            currentWordIndex = 59,
            progressFraction = 0.30f,
            configuredWpm = 150,
            targetDurationMinutes = 2
        )
        assertEquals(PaceDelta.BEHIND, behind.paceDelta)
    }

    @Test
    fun formattingHelpers_formatMinutesHoursAndSignedRemaining() {
        assertEquals("02:05", SpeechPacingCalculator.formatClock(125))
        assertEquals("1:01:05", SpeechPacingCalculator.formatClock(3665))
        assertEquals("02:05 left", SpeechPacingCalculator.formatRemainingShort(125))
        assertEquals("+00:15 over", SpeechPacingCalculator.formatRemainingShort(-15))
    }
}
