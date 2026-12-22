package com.peglaona.radio.data.backup

import android.util.Xml
import com.peglaona.radio.domain.model.AppSettings
import com.peglaona.radio.domain.model.ThemeMode
import org.xmlpull.v1.XmlPullParser
import java.io.StringReader
import java.io.StringWriter
import javax.inject.Inject

class BackupXmlCodec @Inject constructor() {
    fun encode(backup: PortableBackup): String {
        val writer = StringWriter()
        val xml = Xml.newSerializer().apply {
            setOutput(writer)
            startDocument("UTF-8", true)
            startTag(null, ROOT)
            attribute(null, ATTR_SCHEMA, backup.schemaVersion.toString())
            attribute(null, ATTR_CREATED, backup.createdAtEpochMs.toString())

            startTag(null, SETTINGS)
            attribute(null, "autoRefreshCatalog", backup.settings.autoRefreshCatalog.toString())
            attribute(null, "keepScreenOn", backup.settings.keepScreenOn.toString())
            attribute(
                null,
                "resumeOnBluetoothReconnect",
                backup.settings.resumeOnBluetoothReconnect.toString(),
            )
            attribute(null, "themeMode", backup.settings.themeMode.name)
            attribute(null, "radioBrowserEnabled", backup.settings.radioBrowserEnabled.toString())
            attribute(null, "iprdEnabled", backup.settings.iprdEnabled.toString())
            attribute(null, "providerStationLimit", backup.settings.providerStationLimit.toString())
            attribute(null, "radioBrowserBaseUrl", backup.settings.radioBrowserBaseUrl)
            endTag(null, SETTINGS)

            startTag(null, STATIONS)
            backup.stations.forEach { station -> writeStation(station) }
            endTag(null, STATIONS)
            endTag(null, ROOT)
            endDocument()
        }
        return writer.toString()
    }

    fun decode(xml: String): PortableBackup {
        require(!xml.contains("<!DOCTYPE", ignoreCase = true)) {
            "XML document types are not supported"
        }
        val parser = Xml.newPullParser().apply { setInput(StringReader(xml)) }
        var schemaVersion = 0
        var createdAt = 0L
        var settings = AppSettings()
        val stations = mutableListOf<BackupStation>()

        while (true) {
            when (parser.next()) {
                XmlPullParser.END_DOCUMENT -> break
                XmlPullParser.START_TAG -> when (parser.name) {
                    ROOT -> {
                        schemaVersion = parser.getAttributeValue(null, ATTR_SCHEMA).toIntStrict()
                        createdAt = parser.getAttributeValue(null, ATTR_CREATED).toLongStrict()
                    }

                    SETTINGS -> {
                        val autoRefresh = parser.required("autoRefreshCatalog").toBooleanStrict()
                        val keepScreenOn =
                            parser.optional("keepScreenOn")?.toBooleanStrict() ?: false
                        val resumeOnBluetoothReconnect =
                            parser.optional("resumeOnBluetoothReconnect")
                                ?.toBooleanStrict()
                                ?: false
                        val theme = parser.required("themeMode").let { value ->
                            ThemeMode.entries.firstOrNull { it.name == value }
                                ?: throw IllegalArgumentException("Invalid theme setting: $value")
                        }
                        val radioBrowserEnabled =
                            parser.optional("radioBrowserEnabled")?.toBooleanStrict() ?: true
                        val iprdEnabled = parser.optional("iprdEnabled")?.toBooleanStrict() ?: true
                        val providerLimit = parser.optional("providerStationLimit")
                            ?.toIntStrict()
                            ?.coerceAtLeast(100)
                            ?: 5_000
                        val radioBrowserBaseUrl =
                            parser.optional("radioBrowserBaseUrl")
                                ?: com.peglaona.radio.domain.model.DEFAULT_RADIO_BROWSER_BASE_URL
                        settings = AppSettings(
                            autoRefreshCatalog = autoRefresh,
                            keepScreenOn = keepScreenOn,
                            resumeOnBluetoothReconnect = resumeOnBluetoothReconnect,
                            themeMode = theme,
                            radioBrowserEnabled = radioBrowserEnabled,
                            iprdEnabled = iprdEnabled,
                            providerStationLimit = providerLimit,
                            radioBrowserBaseUrl = radioBrowserBaseUrl,
                        )
                    }

                    STATION -> stations += readStation(parser)
                }
            }
        }

        require(schemaVersion == PortableBackup.SCHEMA_VERSION) {
            "Unsupported backup schema: $schemaVersion"
        }
        require(stations.size <= MAX_IMPORTED_STATIONS) {
            "Backup contains too many stations"
        }
        return PortableBackup(schemaVersion, createdAt, settings, stations)
    }

    private fun org.xmlpull.v1.XmlSerializer.writeStation(station: BackupStation) {
        startTag(null, STATION)
        attribute(null, "id", station.id)
        station.changeId?.let { attribute(null, "changeId", it) }
        attribute(null, "name", station.name)
        attribute(null, "streamUrl", station.streamUrl)
        station.resolvedStreamUrl?.let { attribute(null, "resolvedStreamUrl", it) }
        station.homepageUrl?.let { attribute(null, "homepageUrl", it) }
        station.faviconUrl?.let { attribute(null, "faviconUrl", it) }
        attribute(null, "country", station.country)
        attribute(null, "countryCode", station.countryCode)
        station.subdivision?.let { attribute(null, "subdivision", it) }
        station.state?.let { attribute(null, "state", it) }
        attribute(null, "language", station.language)
        attribute(null, "tags", station.tags.joinToString(","))
        station.codec?.let { attribute(null, "codec", it) }
        station.bitrateKbps?.let { attribute(null, "bitrateKbps", it.toString()) }
        attribute(null, "isHls", station.isHls.toString())
        attribute(null, "isOnline", station.isOnline.toString())
        station.lastCheckAtEpochMs?.let {
            attribute(null, "lastCheckAtEpochMs", it.toString())
        }
        attribute(null, "votes", station.votes.toString())
        attribute(null, "clickCount", station.clickCount.toString())
        attribute(null, "clickTrend", station.clickTrend.toString())
        attribute(null, "hasSslError", station.hasSslError.toString())
        station.latitude?.let { attribute(null, "latitude", it.toString()) }
        station.longitude?.let { attribute(null, "longitude", it.toString()) }
        attribute(null, "updatedAtEpochMs", station.updatedAtEpochMs.toString())
        attribute(null, "isFavorite", station.isFavorite.toString())
        station.favoritedAtEpochMs?.let {
            attribute(null, "favoritedAtEpochMs", it.toString())
        }
        attribute(null, "playCount", station.playCount.toString())
        attribute(null, "activePlaybackMs", station.activePlaybackMs.toString())
        station.lastPlayedAtEpochMs?.let {
            attribute(null, "lastPlayedAtEpochMs", it.toString())
        }
        endTag(null, STATION)
    }

    private fun readStation(parser: XmlPullParser): BackupStation = BackupStation(
        id = parser.required("id"),
        changeId = parser.optional("changeId"),
        name = parser.required("name"),
        streamUrl = parser.required("streamUrl"),
        resolvedStreamUrl = parser.optional("resolvedStreamUrl"),
        homepageUrl = parser.optional("homepageUrl"),
        faviconUrl = parser.optional("faviconUrl"),
        country = parser.optional("country").orEmpty(),
        countryCode = parser.optional("countryCode").orEmpty(),
        subdivision = parser.optional("subdivision"),
        state = parser.optional("state"),
        language = parser.optional("language").orEmpty(),
        tags = parser.optional("tags").orEmpty()
            .split(',')
            .filter(String::isNotBlank),
        codec = parser.optional("codec"),
        bitrateKbps = parser.optional("bitrateKbps")?.toIntStrict(),
        isHls = parser.optional("isHls")?.toBooleanStrict() ?: false,
        isOnline = parser.required("isOnline").toBooleanStrict(),
        lastCheckAtEpochMs = parser.optional("lastCheckAtEpochMs")?.toLongStrict(),
        votes = parser.optional("votes")?.toLongStrict() ?: 0,
        clickCount = parser.optional("clickCount")?.toLongStrict() ?: 0,
        clickTrend = parser.optional("clickTrend")?.toLongStrict() ?: 0,
        hasSslError = parser.optional("hasSslError")?.toBooleanStrict() ?: false,
        latitude = parser.optional("latitude")?.toDoubleStrict(),
        longitude = parser.optional("longitude")?.toDoubleStrict(),
        updatedAtEpochMs = parser.required("updatedAtEpochMs").toLongStrict(),
        isFavorite = parser.required("isFavorite").toBooleanStrict(),
        favoritedAtEpochMs = parser.optional("favoritedAtEpochMs")?.toLongStrict(),
        playCount = parser.required("playCount").toLongStrict(),
        activePlaybackMs = parser.required("activePlaybackMs").toLongStrict(),
        lastPlayedAtEpochMs = parser.optional("lastPlayedAtEpochMs")?.toLongStrict(),
    )

    private fun XmlPullParser.required(name: String): String =
        requireNotNull(optional(name)) { "Missing backup attribute: $name" }

    private fun XmlPullParser.optional(name: String): String? =
        getAttributeValue(null, name)

    private fun String.toIntStrict(): Int =
        toIntOrNull() ?: throw IllegalArgumentException("Invalid integer: $this")

    private fun String.toLongStrict(): Long =
        toLongOrNull() ?: throw IllegalArgumentException("Invalid long: $this")

    private fun String.toDoubleStrict(): Double =
        toDoubleOrNull()?.takeIf { it.isFinite() }
            ?: throw IllegalArgumentException("Invalid number: $this")

    private companion object {
        const val ROOT = "peglaonaBackup"
        const val ATTR_SCHEMA = "schemaVersion"
        const val ATTR_CREATED = "createdAtEpochMs"
        const val SETTINGS = "settings"
        const val STATIONS = "stations"
        const val STATION = "station"
        const val MAX_IMPORTED_STATIONS = 10_000
    }
}
