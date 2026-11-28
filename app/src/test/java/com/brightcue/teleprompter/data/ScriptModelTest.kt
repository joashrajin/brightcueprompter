package com.brightcue.teleprompter.data

import com.brightcue.teleprompter.data.model.Script
import org.junit.Assert.assertEquals
import org.junit.Test

class ScriptModelTest {

    @Test
    fun `word count ignores cues and estimates duration accurately`() {
        val script = Script(
            id = "test",
            title = "Test",
            body = "One two three [PAUSE] four five six [BEAT] seven eight nine ten.",
            updatedAtEpochMs = 0L
        )
        assertEquals(10, script.wordCount)
        assertEquals(4, script.estimatedDurationSeconds(wpm = 150))
        assertEquals("4s", script.formattedDuration(wpm = 150))
    }
}
