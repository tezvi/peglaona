package com.peglaona.radio.domain.model

import kotlinx.serialization.Serializable

@Serializable
data class StationFilter(
    val query: String = "",
    val countries: List<String> = emptyList(),
    val tags: List<String> = emptyList(),
    val states: List<String> = emptyList(),
    val languages: List<String> = emptyList(),
    val codecs: List<String> = emptyList(),
    val minBitrateKbps: Int? = null,
    val maxBitrateKbps: Int? = null,
    val onlyHealthy: Boolean = true,
    val hlsMode: HlsMode = HlsMode.Any,
    val httpsOnly: Boolean = false,
    val hasArtwork: Boolean = false,
    val hasHomepage: Boolean = false,
    val hasGeoInfo: Boolean = false,
    val excludeSslErrors: Boolean = false,
    val minVotes: Long? = null,
    val minClicks: Long? = null,
    val sort: StationSort = StationSort.Name,
)

@Serializable
enum class HlsMode {
    Any,
    Hls,
    Progressive,
}

@Serializable
enum class StationSort {
    Popular,
    Votes,
    Trending,
    Quality,
    RecentCheck,
    Name,
}
