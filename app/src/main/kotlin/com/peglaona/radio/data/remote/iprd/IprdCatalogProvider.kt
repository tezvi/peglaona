package com.peglaona.radio.data.remote.iprd

import android.util.Log
import com.peglaona.radio.domain.catalog.CatalogProgress
import com.peglaona.radio.domain.catalog.CatalogProvider
import com.peglaona.radio.domain.catalog.CatalogProviderId
import com.peglaona.radio.domain.catalog.ProviderStation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import javax.inject.Inject
import java.io.InputStream

class IprdCatalogProvider @Inject constructor(
    private val client: OkHttpClient,
    private val parser: IprdM3uParser,
    private val json: Json,
) : CatalogProvider {
    override val id = CatalogProviderId.Iprd

    override suspend fun fetch(
        maxStations: Int,
        progress: CatalogProgress,
    ): List<ProviderStation> = withContext(Dispatchers.IO) {
        val tree = requestJson(TREE_URL, GitTreeResponse.serializer()).tree
        val playlists = tree.asSequence()
            .filter { it.type == "blob" && it.path.matches(PLAYLIST_PATH) }
            .map { it.path }
            .take(MAX_PLAYLISTS)
            .toList()
        val stations = linkedMapOf<String, ProviderStation>()
        var processed = 0
        val warnings = mutableListOf<String>()

        for ((index, path) in playlists.withIndex()) {
            try {
                val country = path.removePrefix("streams/").substringBefore('/')
                parsePlaylist("$RAW_ROOT/$path", country, path).forEach { station ->
                    stations.putIfAbsent(station.station.streamUrl.lowercase(), station)
                }
            } catch (failure: PlaylistTooLargeException) {
                val warning = "$path exceeded ${failure.maxBytes / 1024} KB and was skipped"
                warnings += warning
                Log.w(TAG, warning)
            } catch (failure: IprdRequestException) {
                val warning = "$path failed with HTTP ${failure.code} and was skipped"
                warnings += warning
                Log.w(TAG, warning)
            }
            processed = stations.size
            progress.onProgress(id, processed)
            if (stations.size >= maxStations) break
            if (index % 20 == 19) {
                Thread.yield()
            }
        }
        if (warnings.isNotEmpty()) {
            Log.w(TAG, "IPRD skipped ${warnings.size} playlist(s): ${warnings.take(3)}")
        }
        stations.values.take(maxStations)
    }

    private fun parsePlaylist(
        url: String,
        countryCode: String,
        sourcePath: String,
    ): List<ProviderStation> {
        val request = Request.Builder()
            .url(url)
            .header("Accept", "text/plain")
            .build()
        return client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IprdRequestException(response.code)
            val body = response.body ?: error("Empty IPRD response")
            val input = CountingInputStream(body.byteStream(), MAX_PLAYLIST_BYTES)
            input.bufferedReader(Charsets.UTF_8).useLines { lines ->
                parser.parseLines(lines, countryCode, sourcePath)
            }
        }
    }

    private fun requestText(url: String, accept: String): String =
        client.newCall(
            Request.Builder()
                .url(url)
                .header("Accept", accept)
                .build(),
        ).execute().use { response ->
            if (!response.isSuccessful) error("IPRD request failed: ${response.code}")
            val bytes = response.body?.bytes() ?: error("Empty IPRD response")
            require(bytes.size <= MAX_PLAYLIST_BYTES) { "IPRD playlist exceeds size limit" }
            bytes.toString(Charsets.UTF_8)
        }

    private fun <T> requestJson(
        url: String,
        serializer: kotlinx.serialization.KSerializer<T>,
    ): T = json.decodeFromString(
        serializer,
        requestText(url, "application/vnd.github+json"),
    )

    private companion object {
        const val TAG = "IprdCatalogProvider"
        const val TREE_URL =
            "https://api.github.com/repos/iprd-org/iprd/git/trees/main?recursive=1"
        const val RAW_ROOT =
            "https://raw.githubusercontent.com/iprd-org/iprd/main"
        const val MAX_PLAYLISTS = 120
        const val MAX_PLAYLIST_BYTES = 512 * 1024
        val PLAYLIST_PATH = Regex("""streams/[a-z]{2}/[^/]+\.m3u""")
    }
}

private class IprdRequestException(val code: Int) : Exception()
private class PlaylistTooLargeException(val maxBytes: Int) : Exception()

private class CountingInputStream(
    private val delegate: InputStream,
    private val maxBytes: Int,
) : InputStream() {
    private var count = 0

    override fun read(): Int {
        val value = delegate.read()
        if (value >= 0) increment(1)
        return value
    }

    override fun read(bytes: ByteArray, offset: Int, length: Int): Int {
        val read = delegate.read(bytes, offset, length)
        if (read > 0) increment(read)
        return read
    }

    private fun increment(bytes: Int) {
        count += bytes
        if (count > maxBytes) throw PlaylistTooLargeException(maxBytes)
    }
}

@Serializable
private data class GitTreeResponse(
    val truncated: Boolean = false,
    val tree: List<GitTreeEntry>,
)

@Serializable
private data class GitTreeEntry(
    val path: String,
    val type: String,
)
