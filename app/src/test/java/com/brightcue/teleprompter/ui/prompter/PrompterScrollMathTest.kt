package com.brightcue.teleprompter.ui.prompter

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PrompterScrollMathTest {

    @Test
    fun `scrollTargetForLine centers line onto eye-line band and clamps within bounds`() {
        val target0 = PrompterScrollMath.scrollTargetForLine(
            lineTop = 0f,
            lineBottom = 100f,
            lineHeightPx = 100f,
            maxScrollPx = 1000f
        )
        assertEquals(0f, target0, 0.01f)

        val targetLine3 = PrompterScrollMath.scrollTargetForLine(
            lineTop = 300f,
            lineBottom = 400f,
            lineHeightPx = 100f,
            maxScrollPx = 1000f
        )
        assertEquals(300f, targetLine3, 0.01f)

        val clamped = PrompterScrollMath.scrollTargetForLine(
            lineTop = 1200f,
            lineBottom = 1300f,
            lineHeightPx = 100f,
            maxScrollPx = 1000f
        )
        assertEquals(1000f, clamped, 0.01f)
    }

    @Test
    fun `blendSubLineTarget holds steady early on line and glides toward next line near wrap`() {
        val early = PrompterScrollMath.blendSubLineTarget(
            currentLineTarget = 100f,
            nextLineTarget = 200f,
            wordIndex = 0,
            firstWordOnLine = 0,
            lastWordOnLine = 10
        )
        assertEquals(100f, early, 0.01f)

        val late = PrompterScrollMath.blendSubLineTarget(
            currentLineTarget = 100f,
            nextLineTarget = 200f,
            wordIndex = 10,
            firstWordOnLine = 0,
            lastWordOnLine = 10
        )
        assertEquals(162f, late, 0.01f)
    }

    @Test
    fun `timedPixelsPerSecond scales proportionally with WPM and slows on cue lines`() {
        val normal150 = PrompterScrollMath.timedPixelsPerSecond(
            totalTextHeightPx = 2100f,
            lineHeightPx = 100f,
            wordCount = 150,
            wpm = 150,
            onCueLine = false
        )
        // 150 words at 150 WPM = 60s -> 2000px / 60s = 33.33 px/s
        assertEquals(2000f / 60f, normal150, 0.05f)

        val cueSpeed = PrompterScrollMath.timedPixelsPerSecond(
            totalTextHeightPx = 2100f,
            lineHeightPx = 100f,
            wordCount = 150,
            wpm = 150,
            onCueLine = true
        )
        assertEquals(normal150 * 0.45f, cueSpeed, 0.05f)
    }

    @Test
    fun `pauseCreepPixelsPerSecond stays very slow and bounded`() {
        assertEquals(10f, PrompterScrollMath.pauseCreepPixelsPerSecond(30f), 0.01f)
        assertEquals(24f, PrompterScrollMath.pauseCreepPixelsPerSecond(160f), 0.01f)
        assertEquals(18f, PrompterScrollMath.pauseCreepPixelsPerSecond(75f), 0.01f)
    }

    @Test
    fun `voiceActivityLeadPixelsPerSecond returns gentle bounded lead speed`() {
        val lead = PrompterScrollMath.voiceActivityLeadPixelsPerSecond(
            totalTextHeightPx = 2100f,
            lineHeightPx = 100f,
            wordCount = 150,
            wpm = 150
        )
        assertEquals((2000f / 60f) * 0.50f, lead, 0.05f)
    }

    @Test
    fun `findFirstWordAtOrAfterOffset anchors cleanly to line start`() {
        val offsets = intArrayOf(0, 6, 12, 20, 26)
        assertEquals(2, PrompterScrollMath.findFirstWordAtOrAfterOffset(offsets, 10))
        assertEquals(2, PrompterScrollMath.findFirstWordAtOrAfterOffset(offsets, 12))
        assertEquals(4, PrompterScrollMath.findFirstWordAtOrAfterOffset(offsets, 30))
    }

    @Test
    fun `dampedStep converges monotonically toward target`() {
        var pos = 0f
        repeat(60) {
            pos = PrompterScrollMath.dampedStep(pos, 500f, dtSeconds = 1f / 60f)
        }
        assertTrue(pos > 499f)
        assertEquals(500f, PrompterScrollMath.dampedStep(499.5f, 500f, dtSeconds = 1f / 60f), 0.001f)
    }
}
