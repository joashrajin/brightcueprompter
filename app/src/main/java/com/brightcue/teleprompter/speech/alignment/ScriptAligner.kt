package com.brightcue.teleprompter.speech.alignment

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

data class AlignmentUpdate(
    val currentWordIndex: Int,
    val matched: Boolean,
    val progressFraction: Float,
    val isFinished: Boolean
)

/**
 * Stateful, fuzzy sliding-window aligner that maps live ASR transcripts (partial and final)
 * onto tokenized script words while ignoring cues like [PAUSE], filtering verbal fillers,
 * and holding steady during ad-libs.
 */
class ScriptAligner(scriptBody: String) {

    val tokens: List<ScriptToken> = ScriptTokenizer.tokenize(scriptBody)
    val wordTokens: List<ScriptToken> = tokens.filter { it.kind == TokenKind.WORD }

    var currentWordIndex: Int = -1
        private set

    var confirmedWordIndex: Int = -1
        private set

    val isFinished: Boolean
        get() = wordTokens.isNotEmpty() && currentWordIndex >= wordTokens.lastIndex

    val progressFraction: Float
        get() {
            if (wordTokens.isEmpty()) return 0f
            if (currentWordIndex < 0) return 0f
            return ((currentWordIndex + 1).toFloat() / wordTokens.size.toFloat()).coerceIn(0f, 1f)
        }

    fun reset() {
        currentWordIndex = -1
        confirmedWordIndex = -1
    }

    fun jumpToWord(wordIndex: Int): AlignmentUpdate {
        if (wordTokens.isEmpty()) {
            currentWordIndex = -1
            confirmedWordIndex = -1
            return AlignmentUpdate(-1, matched = false, progressFraction = 0f, isFinished = false)
        }
        val clamped = wordIndex.coerceIn(-1, wordTokens.lastIndex)
        currentWordIndex = clamped
        confirmedWordIndex = clamped
        return AlignmentUpdate(
            currentWordIndex = currentWordIndex,
            matched = true,
            progressFraction = progressFraction,
            isFinished = isFinished
        )
    }

    fun onTranscript(text: String, isFinal: Boolean): AlignmentUpdate {
        if (wordTokens.isEmpty()) {
            return AlignmentUpdate(-1, matched = false, progressFraction = 0f, isFinished = false)
        }

        val spoken = ScriptTokenizer.tokenizeSpokenText(text)
            .filterNot { it in FILLER_WORDS }
        if (spoken.isEmpty()) {
            return AlignmentUpdate(currentWordIndex, matched = false, progressFraction, isFinished)
        }

        val anchor = currentWordIndex
        val searchStart = max(0, anchor)
        val searchEnd = min(wordTokens.lastIndex, searchStart + MAX_LOOKAHEAD_WORDS)

        if (searchStart > searchEnd) {
            if (isFinal) confirmedWordIndex = currentWordIndex
            return AlignmentUpdate(currentWordIndex, matched = false, progressFraction, isFinished)
        }

        var bestEndIndex = findBestMatchEnd(
            spoken = spoken,
            spokenEndExclusive = spoken.size,
            anchor = anchor,
            searchStart = searchStart,
            searchEnd = searchEnd,
            minN = 1
        )

        // Fallback: tolerate 1 trailing misheard ASR word if a strong 2+ word match ends right before it
        if (bestEndIndex < 0 && spoken.size >= 3) {
            bestEndIndex = findBestMatchEnd(
                spoken = spoken,
                spokenEndExclusive = spoken.size - 1,
                anchor = anchor,
                searchStart = searchStart,
                searchEnd = searchEnd,
                minN = 2
            )
        }

        val matched = bestEndIndex > currentWordIndex
        if (matched) {
            currentWordIndex = bestEndIndex
        }
        if (isFinal) {
            confirmedWordIndex = max(confirmedWordIndex, currentWordIndex)
        }

        return AlignmentUpdate(
            currentWordIndex = currentWordIndex,
            matched = matched,
            progressFraction = progressFraction,
            isFinished = isFinished
        )
    }

    private fun findBestMatchEnd(
        spoken: List<String>,
        spokenEndExclusive: Int,
        anchor: Int,
        searchStart: Int,
        searchEnd: Int,
        minN: Int
    ): Int {
        val maxN = min(4, spokenEndExclusive)
        if (maxN < minN) return -1

        var bestEndIndex = -1
        var bestScore = Int.MIN_VALUE

        for (endIdx in searchStart..searchEnd) {
            val step = endIdx - anchor
            if (step <= 0) continue

            val requiredMinN = max(
                minN,
                when {
                    step <= SINGLE_WORD_MAX_STEP -> 1
                    step <= BIGRAM_MAX_STEP -> 2
                    else -> 3
                }
            )

            for (n in maxN downTo requiredMinN) {
                if (endIdx - n + 1 < 0) continue

                val spokenStart = spokenEndExclusive - n
                val scriptStart = endIdx - n + 1
                var allMatched = true
                var totalSimilarity = 0

                for (offset in 0 until n) {
                    val sim = wordSimilarity(
                        spoken = spoken[spokenStart + offset],
                        target = wordTokens[scriptStart + offset].normalized
                    )
                    if (sim <= 0) {
                        allMatched = false
                        break
                    }
                    totalSimilarity += sim
                }

                if (allMatched) {
                    val score = (n * 100) + totalSimilarity - (step * 4)
                    if (score > bestScore) {
                        bestScore = score
                        bestEndIndex = endIdx
                    }
                    break
                }
            }
        }
        return bestEndIndex
    }

    private fun wordSimilarity(spoken: String, target: String): Int {
        if (spoken == target) return 20
        val maxLen = max(spoken.length, target.length)
        val allowedDist = when {
            maxLen <= 3 -> 0
            maxLen <= 6 -> 1
            else -> 2
        }
        if (allowedDist == 0 || abs(spoken.length - target.length) > allowedDist) {
            return 0
        }
        val dist = levenshtein(spoken, target)
        return if (dist <= allowedDist) (14 - dist * 4).coerceAtLeast(4) else 0
    }

    private fun levenshtein(a: String, b: String): Int {
        val m = a.length
        val n = b.length
        var prev = IntArray(n + 1) { it }
        var curr = IntArray(n + 1)
        for (i in 1..m) {
            curr[0] = i
            val ca = a[i - 1]
            for (j in 1..n) {
                val cost = if (ca == b[j - 1]) 0 else 1
                curr[j] = min(
                    min(curr[j - 1] + 1, prev[j] + 1),
                    prev[j - 1] + cost
                )
            }
            val tmp = prev
            prev = curr
            curr = tmp
        }
        return prev[n]
    }

    companion object {
        private const val SINGLE_WORD_MAX_STEP = 3
        private const val BIGRAM_MAX_STEP = 12
        private const val MAX_LOOKAHEAD_WORDS = 24
        private val FILLER_WORDS = setOf("um", "uh", "uhh", "umm", "er", "ah")
    }
}
