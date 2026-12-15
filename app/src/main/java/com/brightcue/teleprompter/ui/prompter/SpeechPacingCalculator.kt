package com.brightcue.teleprompter.ui.prompter

import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

enum class PacingAlertState {
    NORMAL,
    WARNING,
    OVERTIME
}

enum class PaceDelta {
    ON_PACE,
    AHEAD,
    BEHIND
}

data class SpeechTimerSnapshot(
    val elapsedSeconds: Int,
    val estimatedRemainingSeconds: Int,
    val targetDurationSeconds: Int,
    val targetRemainingSeconds: Int?,
    val alertState: PacingAlertState,
    val paceDelta: PaceDelta?
)

object SpeechPacingCalculator {

    fun compute(
        elapsedSeconds: Int,
        totalWords: Int,
        currentWordIndex: Int,
        progressFraction: Float,
        configuredWpm: Int,
        targetDurationMinutes: Int
    ): SpeechTimerSnapshot {
        val safeElapsed = elapsedSeconds.coerceAtLeast(0)
        val safeTotal = totalWords.coerceAtLeast(0)
        val safeWpm = configuredWpm.coerceIn(40, 300).toFloat()

        val wordsSpoken = if (currentWordIndex < 0) 0 else (currentWordIndex + 1).coerceIn(0, safeTotal)
        val wordsRemaining = (safeTotal - wordsSpoken).coerceAtLeast(0)

        val effectiveWpm = if (safeElapsed >= 8 && wordsSpoken >= 12) {
            val liveWpm = ((wordsSpoken.toFloat() / safeElapsed.toFloat()) * 60f).coerceIn(75f, 240f)
            val blendWeight = ((safeElapsed - 8) / 22f).coerceIn(0.25f, 0.85f)
            safeWpm + (liveWpm - safeWpm) * blendWeight
        } else {
            safeWpm
        }

        val estimatedRemainingSeconds = if (wordsRemaining == 0) {
            0
        } else {
            ((wordsRemaining.toFloat() / effectiveWpm) * 60f).roundToInt().coerceAtLeast(1)
        }

        val targetDurationSeconds = targetDurationMinutes.coerceAtLeast(0) * 60
        if (targetDurationSeconds <= 0) {
            return SpeechTimerSnapshot(
                elapsedSeconds = safeElapsed,
                estimatedRemainingSeconds = estimatedRemainingSeconds,
                targetDurationSeconds = 0,
                targetRemainingSeconds = null,
                alertState = PacingAlertState.NORMAL,
                paceDelta = null
            )
        }

        val targetRemaining = targetDurationSeconds - safeElapsed
        val warningThreshold = minOf(60, maxOf(15, (targetDurationSeconds * 0.15f).roundToInt()))
        val alertState = when {
            targetRemaining < 0 -> PacingAlertState.OVERTIME
            targetRemaining <= warningThreshold -> PacingAlertState.WARNING
            else -> PacingAlertState.NORMAL
        }

        val paceDelta = if (safeElapsed >= 10 && safeTotal > 0) {
            val expectedFraction = (safeElapsed.toFloat() / targetDurationSeconds.toFloat()).coerceIn(0f, 1.5f)
            val actualFraction = progressFraction.coerceIn(0f, 1f)
            val diff = actualFraction - expectedFraction
            when {
                diff > 0.10f -> PaceDelta.AHEAD
                diff < -0.10f -> PaceDelta.BEHIND
                else -> PaceDelta.ON_PACE
            }
        } else {
            null
        }

        return SpeechTimerSnapshot(
            elapsedSeconds = safeElapsed,
            estimatedRemainingSeconds = estimatedRemainingSeconds,
            targetDurationSeconds = targetDurationSeconds,
            targetRemainingSeconds = targetRemaining,
            alertState = alertState,
            paceDelta = paceDelta
        )
    }

    fun formatClock(totalSeconds: Int): String {
        val safe = abs(totalSeconds)
        val hours = safe / 3600
        val mins = (safe % 3600) / 60
        val secs = safe % 60
        return if (hours > 0) {
            String.format(Locale.US, "%d:%02d:%02d", hours, mins, secs)
        } else {
            String.format(Locale.US, "%02d:%02d", mins, secs)
        }
    }

    fun formatRemainingShort(seconds: Int): String {
        return if (seconds >= 0) {
            "${formatClock(seconds)} left"
        } else {
            "+${formatClock(-seconds)} over"
        }
    }
}
