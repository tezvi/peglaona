package com.peglaona.radio.domain.model

private val LEADING_NON_ALPHANUMERIC =
    Regex("^[\\s\\p{P}\\p{S}~`^|]+")
private val TRAILING_NON_ALPHANUMERIC =
    Regex("[\\s\\p{P}\\p{S}~`^|]+$")

fun normalizeStationName(value: String): String =
    value.trim()
        .replace(LEADING_NON_ALPHANUMERIC, "")
        .replace(TRAILING_NON_ALPHANUMERIC, "")
        .replace(Regex("\\s+"), " ")
        .trim()

fun String.stationInitial(): Char =
    normalizeStationName(this)
        .firstOrNull()
        ?.uppercaseChar()
        ?.takeIf { it in 'A'..'Z' } ?: '#'

