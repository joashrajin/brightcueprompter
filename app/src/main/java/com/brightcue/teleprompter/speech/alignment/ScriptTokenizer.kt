package com.brightcue.teleprompter.speech.alignment

enum class TokenKind {
    WORD,
    CUE
}

data class ScriptToken(
    val index: Int,
    val wordIndex: Int,
    val rawText: String,
    val normalized: String,
    val startChar: Int,
    val endChar: Int,
    val kind: TokenKind
)

object ScriptTokenizer {

    private val tokenRegex = Regex("\\[[A-Z][A-Z0-9_\\s-]*\\]|\\S+")
    private val cueRegex = Regex("^\\[[A-Z][A-Z0-9_\\s-]*\\]$")
    private val subWordSeparatorRegex = Regex("[^-–—/]+")

    private val numberWords = mapOf(
        "0" to "zero",
        "1" to "one",
        "2" to "two",
        "3" to "three",
        "4" to "four",
        "5" to "five",
        "6" to "six",
        "7" to "seven",
        "8" to "eight",
        "9" to "nine",
        "10" to "ten",
        "11" to "eleven",
        "12" to "twelve",
        "13" to "thirteen",
        "14" to "fourteen",
        "15" to "fifteen",
        "16" to "sixteen",
        "17" to "seventeen",
        "18" to "eighteen",
        "19" to "nineteen",
        "20" to "twenty",
        "30" to "thirty",
        "40" to "forty",
        "50" to "fifty",
        "60" to "sixty",
        "70" to "seventy",
        "80" to "eighty",
        "90" to "ninety",
        "100" to "hundred"
    )

    fun tokenize(text: String): List<ScriptToken> {
        if (text.isEmpty()) return emptyList()
        val result = mutableListOf<ScriptToken>()
        var tokenIndex = 0
        var wordIndex = 0

        for (match in tokenRegex.findAll(text)) {
            val raw = match.value
            val start = match.range.first
            val end = match.range.last + 1

            if (cueRegex.matches(raw)) {
                val cueLabel = raw.removePrefix("[").removeSuffix("]").trim()
                result += ScriptToken(
                    index = tokenIndex++,
                    wordIndex = -1,
                    rawText = raw,
                    normalized = cueLabel,
                    startChar = start,
                    endChar = end,
                    kind = TokenKind.CUE
                )
            } else {
                for (sub in subWordSeparatorRegex.findAll(raw)) {
                    val subRaw = sub.value
                    val normalized = normalizeWord(subRaw)
                    if (normalized.isNotEmpty()) {
                        result += ScriptToken(
                            index = tokenIndex++,
                            wordIndex = wordIndex++,
                            rawText = subRaw,
                            normalized = normalized,
                            startChar = start + sub.range.first,
                            endChar = start + sub.range.last + 1,
                            kind = TokenKind.WORD
                        )
                    }
                }
            }
        }
        return result
    }

    fun tokenizeSpokenText(text: String): List<String> {
        if (text.isBlank()) return emptyList()
        return text
            .split(Regex("[\\s\\-–—/]+"))
            .map { normalizeWord(it) }
            .filter { it.isNotEmpty() }
    }

    fun normalizeWord(raw: String): String {
        val sb = StringBuilder(raw.length)
        for (ch in raw) {
            val lower = ch.lowercaseChar()
            if (lower in 'a'..'z' || lower in '0'..'9') {
                sb.append(lower)
            }
        }
        val cleaned = sb.toString()
        if (cleaned.isEmpty()) return ""
        return numberWords[cleaned] ?: cleaned
    }
}
