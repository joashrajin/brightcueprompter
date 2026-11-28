package com.brightcue.teleprompter.ui.prompter

import kotlin.math.abs
import kotlin.math.exp

/**
 * Pure geometry and smoothing calculations for teleprompter auto-scrolling,
 * manual drag re-anchoring, voice-activity micro-lead, slow pause-cue glide,
 * and WPM-calibrated continuous scrolling.
 */
object PrompterScrollMath {

    /**
     * Given the top/bottom Y bounds of a line in the text layout and the nominal [lineHeightPx],
     * computes the scroll offset (within `0f..maxScrollPx`) that centers that line inside the
     * eye-line band (whose center sits at `topSpacerPx + lineHeightPx / 2f`).
     */
    fun scrollTargetForLine(
        lineTop: Float,
        lineBottom: Float,
        lineHeightPx: Float,
        maxScrollPx: Float
    ): Float {
        if (maxScrollPx <= 0f) return 0f
        val lineCenterY = (lineTop + lineBottom) / 2f
        return (lineCenterY - (lineHeightPx / 2f)).coerceIn(0f, maxScrollPx)
    }

    /**
     * Gently looks ahead toward the next line once the speaker passes the first 15% of the
     * current line, keeping upcoming text gliding smoothly into view ahead of the voice.
     */
    fun blendSubLineTarget(
        currentLineTarget: Float,
        nextLineTarget: Float,
        wordIndex: Int,
        firstWordOnLine: Int,
        lastWordOnLine: Int
    ): Float {
        if (nextLineTarget <= currentLineTarget) return currentLineTarget
        val span = (lastWordOnLine - firstWordOnLine).coerceAtLeast(1)
        val lineProgress = ((wordIndex - firstWordOnLine).toFloat() / span.toFloat()).coerceIn(0f, 1f)
        if (lineProgress <= 0.15f) return currentLineTarget
        val lookaheadFactor = ((lineProgress - 0.15f) / 0.85f) * 0.62f
        return currentLineTarget + (nextLineTarget - currentLineTarget) * lookaheadFactor
    }

    /**
     * Computes continuous scroll velocity in pixels per second from WPM and total rendered
     * text height, slowing gently while crossing [PAUSE]/[BEAT] cue lines.
     */
    fun timedPixelsPerSecond(
        totalTextHeightPx: Float,
        lineHeightPx: Float,
        wordCount: Int,
        wpm: Int,
        onCueLine: Boolean
    ): Float {
        if (wordCount <= 0 || totalTextHeightPx <= 0f) return 0f
        val effectiveWords = wordCount.coerceAtLeast(1)
        val wordsPerSecond = wpm.coerceIn(40, 300).toFloat() / 60f
        val estimatedDurationSec = (effectiveWords.toFloat() / wordsPerSecond).coerceAtLeast(1f)
        val scrollableTextHeight = (totalTextHeightPx - lineHeightPx).coerceAtLeast(lineHeightPx)
        val basePxPerSec = scrollableTextHeight / estimatedDurationSec
        return if (onCueLine) basePxPerSec * 0.45f else basePxPerSec
    }

    /**
     * Very slow, calm glide speed (10–24 px/s) used when Voice AI reaches a [PAUSE] / [BEAT]
     * cue so the stage creeps smoothly across the gap without freezing or lurching.
     */
    fun pauseCreepPixelsPerSecond(lineHeightPx: Float): Float {
        if (lineHeightPx <= 0f) return 12f
        return (lineHeightPx * 0.24f).coerceIn(10f, 24f)
    }

    /**
     * Gentle bounded micro-lead speed while live voice audio is detected between ASR partials.
     */
    fun voiceActivityLeadPixelsPerSecond(
        totalTextHeightPx: Float,
        lineHeightPx: Float,
        wordCount: Int,
        wpm: Int
    ): Float {
        val base = timedPixelsPerSecond(
            totalTextHeightPx = totalTextHeightPx,
            lineHeightPx = lineHeightPx,
            wordCount = wordCount,
            wpm = wpm,
            onCueLine = false
        )
        if (base <= 0f) return 0f
        return (base * 0.50f).coerceIn(10f, 90f)
    }

    /**
     * Returns the first word index whose rendered start offset is at or after [lineStartOffset].
     * Falls back to the last word before [lineStartOffset] when a line contains only cues.
     */
    fun findFirstWordAtOrAfterOffset(wordOffsets: IntArray, lineStartOffset: Int): Int {
        if (wordOffsets.isEmpty()) return -1
        var lo = 0
        var hi = wordOffsets.lastIndex
        var firstOnOrAfter = -1
        while (lo <= hi) {
            val mid = (lo + hi) ushr 1
            if (wordOffsets[mid] >= lineStartOffset) {
                firstOnOrAfter = mid
                hi = mid - 1
            } else {
                lo = mid + 1
            }
        }
        return if (firstOnOrAfter >= 0) firstOnOrAfter else wordOffsets.lastIndex
    }

    /**
     * Binary search for the latest word whose rendered start offset is <= [offset].
     */
    fun findWordIndexAtOffset(wordOffsets: IntArray, offset: Int): Int {
        if (wordOffsets.isEmpty()) return -1
        var lo = 0
        var hi = wordOffsets.lastIndex
        var best = 0
        while (lo <= hi) {
            val mid = (lo + hi) ushr 1
            if (wordOffsets[mid] <= offset) {
                best = mid
                lo = mid + 1
            } else {
                hi = mid - 1
            }
        }
        return best
    }

    /**
     * Frame-rate-independent exponential smoothing step toward [target].
     */
    fun dampedStep(
        current: Float,
        target: Float,
        dtSeconds: Float,
        speed: Float = 13.5f
    ): Float {
        val diff = target - current
        if (abs(diff) < 0.75f) return target
        val dt = dtSeconds.coerceIn(0f, 0.06f)
        if (dt <= 0f) return current
        val alpha = 1f - exp(-speed * dt)
        return current + diff * alpha
    }
}
