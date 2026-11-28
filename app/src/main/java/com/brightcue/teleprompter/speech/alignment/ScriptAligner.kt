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
 * onto tokenized script words while detecting upcoming [PAUSE]/[BEAT] cues, filtering
 * verbal fillers, and supporting mid-word partial prefix matching for low-latency tracking.
 */
class ScriptAligner(scriptBody: String) {

    val tokens: List<ScriptToken> = ScriptTokenizer.tokenize(scriptBody)
    val wordTokens: List<ScriptToken> = tokens.filter { it.kind == TokenKind.WORD }

    private val wordToTokenPos: IntArray = IntArray(wordTokens.size).also { map ->
        for ((tokenIdx, token) in tokens.withIndex()) {
            if (token.kind == TokenKind.WORD && token.wordIndex in map.indices) {
                map[token.wordIndex] = tokenIdx
            }
        }
    }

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

    fun isPauseCueImmediatelyAfter(wordIndex: Int): Boolean {
        if (wordIndex < 0 || wordIndex >= wordTokens.lastIndex) return false
        val tokenPos = wordToTokenPos.getOrNull(wordIndex) ?: return false
        val nextToken = tokens.getOrNull(tokenPos + 1) ?: return false
        return nextToken.kind == TokenKind.CUE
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
            minN = 1,
            allowLastWordPrefix = !isFinal
        )

        // Fallback: tolerate 1 trailing misheard ASR word if a strong 2+ word match ends right before it
        if (bestEndIndex < 0 && spoken.size >= 3) {
            bestEndIndex = findBestMatchEnd(
                spoken = spoken,
                spokenEndExclusive = spoken.size - 1,
                anchor = anchor,
                searchStart = searchStart,
                searchEnd = searchEnd,
                minN = 2,
                allowLastWordPrefix = false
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
        minN: Int,
        allowLastWordPrefix: Boolean
    ): Int {
        val maxN = min(4, spokenEndExclusive)
        if (maxN < minN) return -1

        var bestEndIndex = -1
        var bestScore = Int.MIN_VALUE

        for (endIdx in searchStart..searchEnd) {
            val step = endIdx - anchor
            if (step <= 0) continue

            val targetEndWord = wordTokens[endIdx].normalized
            val singleWordMaxStep = if (targetEndWord.length >= 4 && targetEndWord !in STOP_WORDS) {
                DISTINCTIVE_SINGLE_WORD_MAX_STEP
            } else {
                STOP_WORD_MAX_STEP
            }

            val requiredMinN = max(
                minN,
                when {
                    step <= singleWordMaxStep -> 1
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
                    val isTrailingPartialWord = allowLastWordPrefix && offset == n - 1
                    val sim = wordSimilarity(
                        spoken = spoken[spokenStart + offset],
                        target = wordTokens[scriptStart + offset].normalized,
                        allowPrefix = isTrailingPartialWord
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

    private fun wordSimilarity(
        spoken: String,
        target: String,
        allowPrefix: Boolean
    ): Int {
        if (spoken == target) return 20
        if (allowPrefix && spoken.length >= 3 && target.startsWith(spoken)) {
            return 16
        }
        val maxLen = max(spoken.length, target.length)
        val allowedDist = when {
            maxLen <= 3 -> 0
            maxLen <= 5 -> 1
            maxLen <= 8 -> 2
            else -> 3
        }
        if (allowedDist == 0 || abs(spoken.length - target.length) > allowedDist) {
            return 0
        }
        val dist = levenshtein(spoken, target)
        return if (dist <= allowedDist) (14 - dist * 3).coerceAtLeast(4) else 0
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
        private const val STOP_WORD_MAX_STEP = 2
        private const val DISTINCTIVE_SINGLE_WORD_MAX_STEP = 5
        private const val BIGRAM_MAX_STEP = 12
        private const val MAX_LOOKAHEAD_WORDS = 24
        private val FILLER_WORDS = setOf("um", "uh", "uhh", "umm", "er", "ah")
        private val STOP_WORDS = setOf(
            "the", "and", "for", "that", "with", "this", "from",
            "have", "your", "you", "are", "was", "not", "but"
        )
    }
}
