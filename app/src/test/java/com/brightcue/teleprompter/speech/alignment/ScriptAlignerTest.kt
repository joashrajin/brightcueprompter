package com.brightcue.teleprompter.speech.alignment

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScriptAlignerTest {

    private val sampleScript =
        "Good morning everyone and thank you for being here today. " +
            "[PAUSE] " +
            "Today we introduce BrightCue, a calm teleprompter powered by on-device intelligence."

    @Test
    fun `partial and final streaming transcripts advance monotonically through script`() {
        val aligner = ScriptAligner(sampleScript)

        val u1 = aligner.onTranscript("good", isFinal = false)
        assertTrue(u1.matched)
        assertEquals(0, u1.currentWordIndex)

        val u2 = aligner.onTranscript("good morning everyone", isFinal = false)
        assertTrue(u2.matched)
        assertEquals(2, u2.currentWordIndex)

        val u3 = aligner.onTranscript("good morning everyone and thank you", isFinal = true)
        assertTrue(u3.matched)
        assertEquals(5, u3.currentWordIndex)

        // Next utterance starts fresh after a pause
        val u4 = aligner.onTranscript("for being here today", isFinal = true)
        assertTrue(u4.matched)
        assertEquals(9, u4.currentWordIndex)
    }

    @Test
    fun `partial mid-word prefix matches immediately without waiting for whole word`() {
        val aligner = ScriptAligner(sampleScript)

        val prefix1 = aligner.onTranscript("good morning every", isFinal = false)
        assertTrue(prefix1.matched)
        assertEquals(2, prefix1.currentWordIndex)

        aligner.onTranscript("and thank you for being here today", isFinal = true)
        val prefix2 = aligner.onTranscript("today we introduc", isFinal = false)
        assertTrue(prefix2.matched)
        assertEquals(12, prefix2.currentWordIndex)
    }

    @Test
    fun `isPauseCueImmediatelyAfter detects pause cue before next paragraph`() {
        val aligner = ScriptAligner(sampleScript)
        // Word 9 is "today." right before [PAUSE]
        assertFalse(aligner.isPauseCueImmediatelyAfter(8))
        assertTrue(aligner.isPauseCueImmediatelyAfter(9))
        assertFalse(aligner.isPauseCueImmediatelyAfter(10))
    }

    @Test
    fun `ad-lib speech holds position steady without false jumps`() {
        val aligner = ScriptAligner(sampleScript)
        aligner.onTranscript("good morning everyone", isFinal = true)
        val anchorBeforeAdLib = aligner.currentWordIndex

        val adLib = aligner.onTranscript("uh sorry let me adjust the microphone real quick", isFinal = true)
        assertFalse(adLib.matched)
        assertEquals(anchorBeforeAdLib, aligner.currentWordIndex)

        // Resumes cleanly on script
        val resume = aligner.onTranscript("and thank you for being here", isFinal = true)
        assertTrue(resume.matched)
        assertEquals(8, resume.currentWordIndex)
    }

    @Test
    fun `filler words and trailing misheard ASR word do not stall alignment`() {
        val aligner = ScriptAligner(sampleScript)
        aligner.onTranscript("um good morning uh everyone", isFinal = true)
        assertEquals(2, aligner.currentWordIndex)

        // Trailing garbled word "zork" after valid phrase "and thank you"
        val resilient = aligner.onTranscript("and thank you zork", isFinal = false)
        assertTrue(resilient.matched)
        assertEquals(5, resilient.currentWordIndex)
    }

    @Test
    fun `hyphenated compounds match space-separated ASR transcripts`() {
        val aligner = ScriptAligner(sampleScript)
        aligner.onTranscript("powered by on device intelligence", isFinal = true)
        assertTrue(aligner.isFinished)
    }

    @Test
    fun `fuzzy matching handles slight ASR spelling variance`() {
        val aligner = ScriptAligner(sampleScript)
        aligner.onTranscript("good morning everyon and thank you for being here today", isFinal = true)
        assertEquals(9, aligner.currentWordIndex)

        val fuzzy = aligner.onTranscript("today we introduce brightque", isFinal = true)
        assertTrue(fuzzy.matched)
        assertEquals(13, fuzzy.currentWordIndex)
    }

    @Test
    fun `distinctive single word catches up within 5 words while stray stop word does not jump`() {
        val aligner = ScriptAligner(
            "We start with the main idea and move into the second chapter of our story today."
        )
        aligner.onTranscript("we start with", isFinal = true)
        assertEquals(2, aligner.currentWordIndex)

        // Single stray "the" far ahead (>2 words away) matches nearby index 3, never index 9
        val stray = aligner.onTranscript("the", isFinal = false)
        assertTrue(stray.currentWordIndex <= 3)

        // Distinctive word "idea" (step 2 -> within 5) catches up cleanly
        val distinctive = aligner.onTranscript("idea", isFinal = true)
        assertTrue(distinctive.matched)
        assertEquals(5, distinctive.currentWordIndex)

        // Explicit 2+ word skip lands accurately on "second chapter"
        val skip = aligner.onTranscript("second chapter", isFinal = true)
        assertTrue(skip.matched)
        assertEquals(11, skip.currentWordIndex)
        assertEquals("chapter", aligner.wordTokens[skip.currentWordIndex].normalized)
    }

    @Test
    fun `long skip over 12 words requires trigram match`() {
        val aligner = ScriptAligner(
            "One two three four five six seven eight nine ten eleven twelve thirteen fourteen fifteen sixteen seventeen eighteen."
        )
        aligner.onTranscript("one two", isFinal = true)
        assertEquals(1, aligner.currentWordIndex)

        // Bigram 15 words ahead is rejected (>12 step requires trigram)
        val rejectedBigram = aligner.onTranscript("sixteen seventeen", isFinal = true)
        assertFalse(rejectedBigram.matched)
        assertEquals(1, aligner.currentWordIndex)

        // Trigram 15 words ahead snaps cleanly
        val acceptedTrigram = aligner.onTranscript("fifteen sixteen seventeen", isFinal = true)
        assertTrue(acceptedTrigram.matched)
        assertEquals(16, acceptedTrigram.currentWordIndex)
    }

    @Test
    fun `manual jumpToWord and completion work cleanly`() {
        val aligner = ScriptAligner("One two three four.")
        val jumped = aligner.jumpToWord(2)
        assertEquals(2, jumped.currentWordIndex)
        assertFalse(jumped.isFinished)

        val finished = aligner.onTranscript("four", isFinal = true)
        assertTrue(finished.isFinished)
        assertEquals(1f, finished.progressFraction, 0.001f)
    }
}
