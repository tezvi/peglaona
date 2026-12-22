package com.peglaona.radio.data.local

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.peglaona.radio.data.backup.BackupStation
import com.peglaona.radio.data.backup.BackupXmlCodec
import com.peglaona.radio.data.backup.PortableBackup
import com.peglaona.radio.domain.model.AppSettings
import com.peglaona.radio.domain.model.ThemeMode
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.flow.first
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class StationDaoTest {
    private lateinit var database: PeglaonaDatabase
    private lateinit var dao: StationDao

    @Before
    fun createDatabase() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, PeglaonaDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        dao = database.stationDao()
    }

    @After
    fun closeDatabase() {
        database.close()
    }

    @Test
    fun catalogRefreshPreservesFavoriteAndHistory() = runBlocking {
        val original = station("station-1", isFavorite = true, playCount = 3)
        dao.upsert(listOf(original))

        dao.replaceCatalog(listOf(station("station-1", name = "Updated name")))

        val saved = requireNotNull(dao.get("station-1"))
        assertEquals("Updated name", saved.name)
        assertTrue(saved.isFavorite)
        assertEquals(3, saved.playCount)
    }

    @Test
    fun clearingHistoryDoesNotRemoveFavorites() = runBlocking {
        dao.upsert(listOf(station("station-1", isFavorite = true, playCount = 4)))

        dao.clearHistory()

        val saved = requireNotNull(dao.get("station-1"))
        assertTrue(saved.isFavorite)
        assertEquals(0, saved.playCount)
    }

    @Test
    fun catalogReplacementRemovesOnlyUnownedStations() = runBlocking {
        dao.upsert(
            listOf(
                station("favorite", isFavorite = true),
                station("history", playCount = 1),
                station("cache-only"),
            ),
        )

        dao.replaceCatalog(listOf(station("fresh")))

        assertTrue(dao.get("favorite")?.isFavorite == true)
        assertEquals(1, dao.get("history")?.playCount)
        assertEquals(null, dao.get("cache-only"))
        assertEquals("Example", dao.get("fresh")?.name)
    }

    @Test
    fun advancedQueryUsesMetadataAndSorts() = runBlocking {
        dao.upsert(
            listOf(
                station("less", codec = "AAC", bitrateKbps = 64, clickCount = 1),
                station("more", codec = "AAC", bitrateKbps = 192, clickCount = 50),
                station("mp3", codec = "MP3", bitrateKbps = 320, clickCount = 500),
            ),
        )

        val result = dao.observeStations(
            query = "",
            countries = emptyList(),
            countryCount = 0,
            states = emptyList(),
            stateCount = 0,
            languages = "English",
            languageCount = 1,
            codecs = listOf("AAC"),
            codecCount = 1,
            minBitrate = 100,
            maxBitrate = null,
            onlyHealthy = true,
            hlsMode = "Any",
            httpsOnly = true,
            hasArtwork = false,
            hasHomepage = false,
            hasGeoInfo = false,
            excludeSslErrors = false,
            minVotes = null,
            minClicks = null,
            sort = "Popular",
            tags = "",
            tagCount = 0,
            limit = 250,
        ).first()

        assertEquals(listOf("more"), result.map { it.id })
    }

    @Test
    fun advancedQueryMatchesAnySelectedValuePerCategory() = runBlocking {
        dao.upsert(
            listOf(
                station(
                    "matching-country-and-language",
                    country = "Serbia",
                    language = "Serbian,English",
                    tags = "rock\u001fpop",
                ),
                station(
                    "matching-alternate",
                    country = "Croatia",
                    language = "Croatian",
                    tags = "talk",
                ),
                station(
                    "wrong-country",
                    country = "Canada",
                    language = "English",
                    tags = "rock",
                ),
                station(
                    "wrong-tag",
                    country = "Serbia",
                    language = "English",
                    tags = "jazz",
                ),
            ),
        )

        val result = dao.observeStations(
            query = "",
            countries = listOf("Serbia", "Croatia"),
            countryCount = 2,
            states = emptyList(),
            stateCount = 0,
            languages = "English\u001fCroatian",
            languageCount = 2,
            codecs = emptyList(),
            codecCount = 0,
            minBitrate = null,
            maxBitrate = null,
            onlyHealthy = true,
            hlsMode = "Any",
            httpsOnly = false,
            hasArtwork = false,
            hasHomepage = false,
            hasGeoInfo = false,
            excludeSslErrors = false,
            minVotes = null,
            minClicks = null,
            sort = "Popular",
            tags = "rock\u001ftalk",
            tagCount = 2,
            limit = 250,
        ).first()

        assertEquals(
            setOf("matching-country-and-language", "matching-alternate"),
            result.map { it.id }.toSet(),
        )
    }

    @Test
    fun backupXmlRoundTripsStationsAndSettings() {
        val backup = PortableBackup(
            createdAtEpochMs = 1234,
            settings = AppSettings(
                autoRefreshCatalog = false,
                resumeOnBluetoothReconnect = true,
                themeMode = ThemeMode.Dark,
            ),
            stations = listOf(
                BackupStation(
                    id = "station-1",
                    changeId = "change-1",
                    name = "Rock & Pop <FM>",
                    streamUrl = "https://stream.example.test/radio?a=1&b=2",
                    resolvedStreamUrl = null,
                    homepageUrl = "https://example.test",
                    faviconUrl = null,
                    country = "Test Country",
                    countryCode = "TC",
                    subdivision = "TC-X",
                    state = "Region",
                    language = "English",
                    tags = listOf("rock", "pop"),
                    codec = "MP3",
                    bitrateKbps = 128,
                    isHls = false,
                    isOnline = true,
                    lastCheckAtEpochMs = 900,
                    votes = 10,
                    clickCount = 20,
                    clickTrend = 2,
                    hasSslError = false,
                    latitude = 1.0,
                    longitude = 2.0,
                    updatedAtEpochMs = 1000,
                    isFavorite = true,
                    favoritedAtEpochMs = 1000,
                    playCount = 4,
                    activePlaybackMs = 120_000,
                    lastPlayedAtEpochMs = 1234,
                ),
            ),
        )

        val decoded = BackupXmlCodec().decode(BackupXmlCodec().encode(backup))

        assertEquals(backup, decoded)
    }

    @Test
    fun legacyBackupDefaultsBluetoothReconnectToDisabled() {
        val backup = PortableBackup(
            createdAtEpochMs = 1234,
            settings = AppSettings(resumeOnBluetoothReconnect = true),
            stations = emptyList(),
        )
        val legacyXml = BackupXmlCodec()
            .encode(backup)
            .replace(Regex(""" resumeOnBluetoothReconnect="[^"]+""""), "")

        assertFalse(BackupXmlCodec().decode(legacyXml).settings.resumeOnBluetoothReconnect)
    }

    private fun station(
        id: String,
        name: String = "Example",
        isFavorite: Boolean = false,
        playCount: Long = 0,
        codec: String = "MP3",
        bitrateKbps: Int = 128,
        clickCount: Long = 0,
        country: String = "Example Country",
        language: String = "English",
        tags: String = "jazz",
    ) = StationEntity(
        id = id,
        name = name,
        nameNormalized = name.lowercase(),
        streamUrl = "https://stream.example.test/radio",
        resolvedStreamUrl = null,
        homepageUrl = null,
        faviconUrl = null,
        country = country,
        countryCode = "EX",
        tags = tags,
        language = language,
        codec = codec,
        bitrateKbps = bitrateKbps,
        isOnline = true,
        updatedAtEpochMs = 1,
        isFavorite = isFavorite,
        favoritedAt = if (isFavorite) 1 else null,
        playCount = playCount,
        activePlaybackMs = if (playCount > 0) 30_000 else 0,
        lastPlayedAt = if (playCount > 0) 1 else null,
        clickCount = clickCount,
    )
}
