package com.peglaona.radio.domain.catalog

import com.peglaona.radio.domain.model.Station
import java.net.URI
import java.security.MessageDigest
import java.util.Locale

object StationIdentity {
    fun canonical(station: Station): String {
        val url = station.resolvedStreamUrl ?: station.streamUrl
        val normalizedUrl = normalizeUrl(url)
        val source = normalizedUrl.ifBlank {
            listOf(
                station.name.lowercase(Locale.ROOT).trim(),
                station.countryCode.lowercase(Locale.ROOT).trim(),
            ).joinToString("|")
        }
        return MessageDigest.getInstance("SHA-256")
            .digest(source.toByteArray())
            .joinToString("") { "%02x".format(it) }
    }

    private fun normalizeUrl(value: String): String = try {
        val uri = URI(value)
        val host = (uri.host ?: "").lowercase(Locale.ROOT)
        val path = uri.path.orEmpty().trimEnd('/').lowercase(Locale.ROOT)
        val usefulQuery = uri.rawQuery
            ?.split('&')
            ?.filterNot { parameter ->
                val key = parameter.substringBefore('=').lowercase(Locale.ROOT)
                key in TRACKING_KEYS
            }
            ?.sorted()
            ?.joinToString("&")
            .orEmpty()
        "$host$path${if (usefulQuery.isNotBlank()) "?$usefulQuery" else ""}"
    } catch (_: IllegalArgumentException) {
        value.trim().lowercase(Locale.ROOT)
    }

    private val TRACKING_KEYS = setOf(
        "utm_source",
        "utm_medium",
        "utm_campaign",
        "source",
        "ref",
    )
}
