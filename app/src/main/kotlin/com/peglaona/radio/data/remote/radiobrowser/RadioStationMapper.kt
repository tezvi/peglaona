package com.peglaona.radio.data.remote.radiobrowser

import com.peglaona.radio.domain.model.Station
import com.peglaona.radio.domain.model.normalizeStationName
import java.net.URI
import java.net.URISyntaxException
import java.time.Instant
import java.time.format.DateTimeParseException

object RadioStationMapper {
    fun map(dto: RadioStationDto): Station? {
        val streamUrl = dto.url.trim()
        val stationName = normalizeStationName(dto.name)
        if (dto.stationuuid.isBlank() || stationName.isBlank() || !isSupportedUrl(streamUrl)) {
            return null
        }
        val updatedAt = try {
            dto.lastChangeTime?.let(Instant::parse)?.toEpochMilli() ?: 0L
        } catch (_: DateTimeParseException) {
            0
        }

        return Station(
            id = dto.stationuuid.trim(),
            changeId = dto.changeuuid.trim().takeIf(String::isNotEmpty),
            name = stationName,
            streamUrl = streamUrl,
            resolvedStreamUrl = dto.resolvedUrl.trim().takeIf(::isSupportedUrl),
            homepageUrl = dto.homepage.trim().takeIf(::isSupportedUrl),
            faviconUrl = dto.favicon.trim().takeIf(::isSupportedUrl),
            country = dto.country.trim(),
            countryCode = dto.countrycode.trim().uppercase(),
            subdivision = dto.subdivision?.trim()?.takeIf(String::isNotEmpty),
            state = dto.state.trim().takeIf(String::isNotEmpty),
            language = dto.language.trim(),
            tags = dto.tags.split(',')
                .map { it.trim().lowercase() }
                .filter(String::isNotBlank)
                .distinct()
                .take(12),
            codec = dto.codec.trim().takeIf(String::isNotEmpty),
            bitrateKbps = dto.bitrate.takeIf { it > 0 },
            isHls = dto.hls == 1,
            isOnline = dto.lastCheckOk == 1,
            lastCheckAtEpochMs = parseTimestamp(dto.lastCheckTime),
            votes = dto.votes.coerceAtLeast(0),
            clickCount = dto.clickcount.coerceAtLeast(0),
            clickTrend = dto.clicktrend,
            hasSslError = dto.sslError != 0,
            latitude = dto.latitude,
            longitude = dto.longitude,
            updatedAtEpochMs = updatedAt,
        )
    }

    private fun parseTimestamp(value: String?): Long? = if (value.isNullOrBlank()) {
        null
    } else {
        try {
            Instant.parse(value).toEpochMilli()
        } catch (_: DateTimeParseException) {
            null
        }
    }

    private fun isSupportedUrl(value: String): Boolean {
        if (value.isBlank()) return false
        return try {
            val uri = URI(value)
            !uri.host.isNullOrBlank() && uri.scheme?.lowercase() in setOf("http", "https")
        } catch (_: URISyntaxException) {
            false
        } catch (_: IllegalArgumentException) {
            false
        }
    }
}
