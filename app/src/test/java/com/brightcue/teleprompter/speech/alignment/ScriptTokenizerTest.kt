package com.brightcue.teleprompter.speech.alignment

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ScriptTokenizerTest {

    @Test
    fun `tokenize separates spoken words and uppercase cues with accurate offsets`() {
        val body = "Hello, world!\n\n[PAUSE]\n\nWe're ready for 3 takes."
        val tokens = ScriptTokenizer.tokenize(body)

        val words = tokens.filter { it.kind == TokenKind.WORD }
        val cues = tokens.filter { it.kind == TokenKind.CUE }

        assertEquals(1, cues.size)
        assertEquals("PAUSE", cues.first().normalized)
        assertEquals(-1, cues.first().wordIndex)

        assertEquals(listOf("hello", "world", "were", "ready", "for", "three", "takes"), words.map { it.normalized })
        assertEquals(listOf(0, 1, 2, 3, 4, 5, 6), words.map { it.wordIndex })

        for (token in tokens) {
            assertEquals(token.rawText, body.substring(token.startChar, token.endChar))
        }
    }

    @Test
    fun `tokenize skips standalone punctuation without breaking word indexing`() {
        val body = "First — second ... third!"
        val words = ScriptTokenizer.tokenize(body).filter { it.kind == TokenKind.WORD }

        assertEquals(listOf("first", "second", "third"), words.map { it.normalized })
        assertEquals(listOf(0, 1, 2), words.map { it.wordIndex })
    }
}
