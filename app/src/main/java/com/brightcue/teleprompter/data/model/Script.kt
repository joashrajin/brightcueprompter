package com.brightcue.teleprompter.data.model

import com.brightcue.teleprompter.speech.alignment.ScriptTokenizer
import com.brightcue.teleprompter.speech.alignment.TokenKind
import kotlinx.serialization.Serializable
import kotlin.math.roundToInt

@Serializable
data class Script(
    val id: String,
    val title: String,
    val body: String,
    val updatedAtEpochMs: Long
) {
    val wordCount: Int
        get() = ScriptTokenizer.tokenize(body).count { it.kind == TokenKind.WORD }

    val previewExcerpt: String
        get() {
            val cleaned = body
                .replace(Regex("\\[[A-Z][A-Z0-9_\\s-]*\\]"), " ")
                .replace(Regex("\\s+"), " ")
                .trim()
            return cleaned.ifEmpty { "Empty script — tap to write or paste your lines." }
        }

    fun estimatedDurationSeconds(wpm: Int = 145): Int {
        val words = wordCount
        if (words == 0) return 0
        return ((words.toFloat() / wpm.coerceAtLeast(40)) * 60f).roundToInt().coerceAtLeast(1)
    }

    fun formattedDuration(wpm: Int = 145): String {
        val totalSeconds = estimatedDurationSeconds(wpm)
        if (totalSeconds <= 0) return "0s"
        val minutes = totalSeconds / 60
        val seconds = totalSeconds % 60
        return if (minutes > 0) "${minutes}m ${seconds}s" else "${seconds}s"
    }
}
