package com.peglaona.radio.service.playback

object StreamTitleSanitizer {
    fun sanitize(value: String?): String? {
        if (value == null) return null
        val normalized = buildString {
            value.forEach { character ->
                append(if (character.isWhitespace() || character.isISOControl()) ' ' else character)
            }
        }
            .replace(WHITESPACE, " ")
            .trim()
        if (normalized.isBlank() ||
            normalized.all { it.isWhitespace() || isPunctuation(it) }
        ) {
            return null
        }

        var endIndex = 0
        var codePointCount = 0
        while (endIndex < normalized.length && codePointCount < MAX_CODE_POINTS) {
            endIndex += Character.charCount(normalized.codePointAt(endIndex))
            codePointCount++
        }
        return normalized.substring(0, endIndex).trimEnd()
    }

    private fun isPunctuation(character: Char): Boolean =
        character.category in PUNCTUATION_CATEGORIES

    private val PUNCTUATION_CATEGORIES = setOf(
        CharCategory.CONNECTOR_PUNCTUATION,
        CharCategory.DASH_PUNCTUATION,
        CharCategory.START_PUNCTUATION,
        CharCategory.END_PUNCTUATION,
        CharCategory.INITIAL_QUOTE_PUNCTUATION,
        CharCategory.FINAL_QUOTE_PUNCTUATION,
        CharCategory.OTHER_PUNCTUATION,
    )
    private val WHITESPACE = Regex("\\s+")
    private const val MAX_CODE_POINTS = 200
}
