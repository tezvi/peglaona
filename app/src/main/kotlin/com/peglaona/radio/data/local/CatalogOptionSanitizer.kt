package com.peglaona.radio.data.local

object CatalogOptionSanitizer {
    fun sanitize(value: String): String? {
        val normalized = value.trim().replace(WHITESPACE, " ")
        if (normalized.length < 2) return null
        if (normalized.none(Char::isLetter)) return null
        if (normalized.filter(Char::isLetter).length < 2) return null
        if (normalized.lowercase() in PLACEHOLDERS) return null
        return normalized
    }

    private val WHITESPACE = Regex("\\s+")
    private val PLACEHOLDERS = setOf(
        "n/a",
        "na",
        "none",
        "null",
        "unknown",
        "undefined",
        "various",
    )
}
