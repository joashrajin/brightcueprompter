package com.brightcue.teleprompter.speech.alignment

import org.junit.Assert.assertEquals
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
    fun `tokenize splits hyphenated compounds and skips standalone punctuation`() {
        val body = "First — on-device 60-Second ad-lib!"
        val tokens = ScriptTokenizer.tokenize(body)
        val words = tokens.filter { it.kind == TokenKind.WORD }

        assertEquals(
            listOf("first", "on", "device", "sixty", "second", "ad", "lib"),
            words.map { it.normalized }
        )
        assertEquals((0..6).toList(), words.map { it.wordIndex })

        for (token in tokens) {
            assertEquals(token.rawText, body.substring(token.startChar, token.endChar))
        }
    }
}
