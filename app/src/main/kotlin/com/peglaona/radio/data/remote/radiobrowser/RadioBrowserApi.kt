package com.peglaona.radio.data.remote.radiobrowser

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Url

interface RadioBrowserApi {
    @POST
    suspend fun searchStations(
        @Url url: String,
        @Body request: StationSearchRequest,
    ): Response<List<RadioStationDto>>

    @GET
    suspend fun countries(@Url url: String): Response<List<RadioCountryDto>>

    @GET
    suspend fun tags(@Url url: String): Response<List<RadioTagDto>>

    @GET
    suspend fun states(@Url url: String): Response<List<RadioOptionDto>>

    @GET
    suspend fun languages(@Url url: String): Response<List<RadioOptionDto>>

    @GET
    suspend fun codecs(@Url url: String): Response<List<RadioOptionDto>>

    @GET
    suspend fun clickStation(@Url url: String): Response<Unit>
}

@Serializable
data class StationSearchRequest(
    val name: String? = null,
    val country: String? = null,
    val tag: String? = null,
    val state: String? = null,
    val language: String? = null,
    val codec: String? = null,
    val bitrateMin: Int? = null,
    val bitrateMax: Int? = null,
    val limit: Int = 250,
    val offset: Int = 0,
    val order: String = "clickcount",
    val hidebroken: Boolean = true,
    val reverse: Boolean = true,
)

@Serializable
data class RadioStationDto(
    val changeuuid: String = "",
    val stationuuid: String,
    val name: String,
    @SerialName("url") val url: String,
    @SerialName("url_resolved") val resolvedUrl: String = "",
    val homepage: String = "",
    val favicon: String = "",
    val country: String = "",
    val countrycode: String = "",
    @SerialName("iso_3166_2") val subdivision: String? = null,
    val state: String = "",
    val language: String = "",
    val tags: String = "",
    val codec: String = "",
    val bitrate: Int = 0,
    val hls: Int = 0,
    @SerialName("lastcheckok") val lastCheckOk: Int = 0,
    @SerialName("lastchecktime_iso8601") val lastCheckTime: String? = null,
    val votes: Long = 0,
    val clickcount: Long = 0,
    val clicktrend: Long = 0,
    @SerialName("ssl_error") val sslError: Int = 0,
    @SerialName("geo_lat") val latitude: Double? = null,
    @SerialName("geo_long") val longitude: Double? = null,
    @SerialName("lastchangetime_iso8601") val lastChangeTime: String? = null,
)

@Serializable
data class RadioCountryDto(
    val name: String,
    @SerialName("stationcount") val stationCount: Int = 0,
)

@Serializable
data class RadioTagDto(
    val name: String,
    @SerialName("stationcount") val stationCount: Int = 0,
)

@Serializable
data class RadioOptionDto(
    val name: String,
    @SerialName("stationcount") val stationCount: Int = 0,
)
