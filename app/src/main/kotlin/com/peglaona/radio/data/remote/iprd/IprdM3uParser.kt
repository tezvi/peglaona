package com.peglaona.radio.data.remote.iprd

import com.peglaona.radio.domain.catalog.CatalogProviderId
import com.peglaona.radio.domain.catalog.ProviderStation
import com.peglaona.radio.domain.model.Station
import com.peglaona.radio.domain.model.normalizeStationName
import java.net.URI
import java.security.MessageDigest
import javax.inject.Inject

class IprdM3uParser @Inject constructor() {
    fun parse(content: String, countryCode: String, sourcePath: String): List<ProviderStation> {
        return parseLines(
            content.lineSequence(),
            countryCode,
            sourcePath,
        )
    }

    fun parseLines(
        lines: Sequence<String>,
        countryCode: String,
        sourcePath: String,
    ): List<ProviderStation> {
        val result = mutableListOf<ProviderStation>()
        var pending: ParsedExtension? = null
        lines.forEach { rawLine ->
            val line = rawLine.trim()
            when {
                line.startsWith("#EXTINF:") -> pending = parseExtension(line)
                line.isNotBlank() && !line.startsWith('#') -> {
                    val metadata = pending
                    val url = line.takeIf(::isWebUrl) ?: return@forEach
                    val stationName = normalizeStationName(
                        metadata?.name ?: stationNameFromUrl(url),
                    )
                    if (stationName.isBlank()) return@forEach
                    val station = Station(
                        id = stableId(url),
                        changeId = null,
                        name = stationName,
                        streamUrl = url,
                        resolvedStreamUrl = null,
                        homepageUrl = null,
                        faviconUrl = metadata?.logoUrl?.takeIf(::isWebUrl),
                        country = countryCode,
                        countryCode = countryCode.uppercase(),
                        subdivision = null,
                        state = null,
                        language = "",
                        tags = metadata?.tags.orEmpty(),
                        codec = codecFromUrl(url),
                        bitrateKbps = bitrateFromUrl(url),
                        isHls = url.substringBefore('?').endsWith(".m3u8", true),
                        isOnline = true,
                        lastCheckAtEpochMs = null,
                        votes = 0,
                        clickCount = 0,
                        clickTrend = 0,
                        hasSslError = false,
                        latitude = null,
                        longitude = null,
                        updatedAtEpochMs = System.currentTimeMillis(),
                    )
                    result += ProviderStation(
                        provider = CatalogProviderId.Iprd,
                        providerStationId = "$sourcePath#${station.id}",
                        station = station,
                    )
                    pending = null
                }
            }
        }
        return result
    }

    private fun parseExtension(line: String): ParsedExtension? {
        val logo = attribute(line, "tvg-logo")
        val groups = attribute(line, "group-title")
            ?.split(';')
            ?.map { it.trim().lowercase() }
            ?.filter(String::isNotBlank)
            .orEmpty()
        val comma = line.indexOf(',')
        if (comma < 0) return null
        return ParsedExtension(
            name = line.substring(comma + 1).trim(),
            tags = groups.distinct(),
            logoUrl = logo,
        )
    }

    private fun attribute(line: String, name: String): String? {
        val marker = "$name=\""
        val start = line.indexOf(marker)
        if (start < 0) return null
        val valueStart = start + marker.length
        val end = line.indexOf('"', valueStart)
        return line.substring(valueStart, end.takeIf { it >= 0 } ?: line.length)
    }

    private fun stableId(url: String): String =
        MessageDigest.getInstance("SHA-256")
            .digest(url.toByteArray())
            .joinToString("") { "%02x".format(it) }

    private fun stationNameFromUrl(url: String): String = try {
        URI(url).host ?: "IPRD station"
    } catch (_: IllegalArgumentException) {
        "IPRD station"
    }

    private fun codecFromUrl(url: String): String? = when {
        url.contains("aac", ignoreCase = true) -> "AAC"
        url.contains("ogg", ignoreCase = true) -> "OGG"
        url.contains("mp3", ignoreCase = true) -> "MP3"
        url.substringBefore('?').endsWith(".m3u8", true) -> "HLS"
        else -> null
    }

    private fun bitrateFromUrl(url: String): Int? =
        Regex("(?<!\\d)(32|48|64|96|128|160|192|256|320)(?!\\d)")
            .find(url)
            ?.value
            ?.toInt()

    private fun isWebUrl(value: String): Boolean = try {
        val uri = URI(value)
        !uri.host.isNullOrBlank() && uri.scheme.lowercase() in setOf("http", "https")
    } catch (_: Exception) {
        false
    }

    private data class ParsedExtension(
        val name: String,
        val tags: List<String>,
        val logoUrl: String?,
    )
}
