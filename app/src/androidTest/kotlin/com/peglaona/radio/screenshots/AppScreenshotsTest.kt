package com.peglaona.radio.screenshots

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.provider.MediaStore
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.room.Room
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.UiSelector
import com.peglaona.radio.MainActivity
import com.peglaona.radio.data.local.CatalogProviderProgressEntity
import com.peglaona.radio.data.local.CatalogProviderSyncStatus
import com.peglaona.radio.data.local.CatalogSyncJobEntity
import com.peglaona.radio.data.local.CatalogSyncStatus
import com.peglaona.radio.data.local.PeglaonaDatabase
import com.peglaona.radio.data.local.StationEntity
import com.peglaona.radio.data.local.SyncMetadataEntity
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AppScreenshotsTest {
    @get:Rule
    val composeRule = createEmptyComposeRule()

    private lateinit var scenario: ActivityScenario<MainActivity>

    @Before
    fun seed() {
        runBlocking {
            val context = ApplicationProvider.getApplicationContext<Context>()
            context.deleteDatabase("peglaona.db")
            val database = Room.databaseBuilder(
                context,
                PeglaonaDatabase::class.java,
                "peglaona.db",
            ).build()
            try {
                database.stationDao().upsert(stations())
                database.syncMetadataDao().upsert(
                    SyncMetadataEntity(
                        lastSuccessfulSync = System.currentTimeMillis(),
                        filterSignature = "",
                    ),
                )
                val jobId = "screenshot-sync"
                val now = System.currentTimeMillis()
                database.catalogSyncDao().upsert(
                    CatalogSyncJobEntity(
                        id = jobId,
                        providers = "RadioBrowser,Iprd",
                        status = CatalogSyncStatus.Running.name,
                        createdAt = now - 60_000,
                        startedAt = now - 55_000,
                        finishedAt = null,
                        processedStations = 2_436,
                        mergedStations = 1_982,
                        addedStations = 614,
                        updatedStations = 318,
                        deletedStations = 42,
                        currentStation = "Jazz24",
                        failedProviders = 0,
                        errorMessage = null,
                    ),
                )
                database.catalogProviderProgressDao().upsert(
                    CatalogProviderProgressEntity(
                        jobId = jobId,
                        provider = "RadioBrowser",
                        status = CatalogProviderSyncStatus.Succeeded.name,
                        processedStations = 2_000,
                        targetStations = 2_000,
                        updatedAt = now - 10_000,
                        errorMessage = null,
                    ),
                )
                database.catalogProviderProgressDao().upsert(
                    CatalogProviderProgressEntity(
                        jobId = jobId,
                        provider = "Iprd",
                        status = CatalogProviderSyncStatus.Merging.name,
                        processedStations = 436,
                        targetStations = 2_000,
                        updatedAt = now - 10_000,
                        currentStation = "Jazz24",
                        errorMessage = null,
                    ),
                )
            } finally {
                database.close()
            }
        }
        scenario = ActivityScenario.launch(MainActivity::class.java)
        composeRule.waitForIdle()
        runCatching {
            composeRule.onNodeWithText("Not now").performClick()
            composeRule.waitForIdle()
        }
    }

    @After
    fun close() {
        scenario.close()
    }

    @Test
    fun captureMainScreens() {
        capture("browse-stations.png")

        composeRule.onNodeWithContentDescription("Advanced filters").performClick()
        composeRule.waitForIdle()
        dismissSystemUiAnr()
        capture("browse-advanced-filters.png")
        composeRule.onNodeWithText("Cancel").performClick()

        composeRule.onNodeWithText("FM1 Nord").performTouchInput { longClick() }
        composeRule.onNodeWithText("Station details").performClick()
        composeRule.waitForIdle()
        capture("station-details.png")
        composeRule.onNodeWithContentDescription("Back").performClick()

        composeRule.onNodeWithText("Favorites").performClick()
        composeRule.waitForIdle()
        capture("favorites.png")

        composeRule.onNodeWithText("History").performClick()
        composeRule.waitForIdle()
        capture("history.png")
        composeRule.onNodeWithText("Most Played").performClick()
        composeRule.waitForIdle()
        capture("most-played.png")

        composeRule.onNodeWithText("Settings").performClick()
        composeRule.waitForIdle()
        capture("settings-overview.png")
        composeRule.onNodeWithText("Syncing stations…").performClick()
        composeRule.waitForIdle()
        capture("catalog-sync-progress.png")
        composeRule.onNodeWithContentDescription("Back").performClick()

        composeRule.onNodeWithText("Equalizer & sound effects").performScrollTo().performClick()
        composeRule.waitForIdle()
        capture("equalizer-sound-settings.png")
        composeRule.onNodeWithContentDescription("Back").performClick()

        composeRule.onNodeWithText("About").performScrollTo().performClick()
        composeRule.waitForIdle()
        capture("about-peglaona.png")
        composeRule.onNodeWithText("Close").performClick()
        composeRule.onNodeWithText("Status: Running", substring = true).performScrollTo()
        composeRule.waitForIdle()
        capture("settings-sync-status.png")
    }

    private fun capture(name: String) {
        dismissSystemUiAnr()
        composeRule.waitForIdle()
        val screenshot = InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot()
            ?: error("Screenshot was not available")
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val collection = MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        context.contentResolver.query(
            collection,
            arrayOf(MediaStore.Images.Media._ID),
            "${MediaStore.Images.Media.DISPLAY_NAME} = ? AND " +
                "${MediaStore.Images.Media.RELATIVE_PATH} = ?",
            arrayOf(name, "Pictures/Peglaona/"),
            null,
        )?.use { cursor ->
            val idColumn = cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
            while (cursor.moveToNext()) {
                context.contentResolver.delete(
                    ContentUris.withAppendedId(collection, cursor.getLong(idColumn)),
                    null,
                    null,
                )
            }
        }
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, name)
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/Peglaona")
        }
        val uri = requireNotNull(
            context.contentResolver.insert(collection, values),
        )
        context.contentResolver.openOutputStream(uri).use { output ->
            requireNotNull(output)
            check(screenshot.compress(Bitmap.CompressFormat.PNG, 100, output))
        }
        screenshot.recycle()
    }

    private fun dismissSystemUiAnr() {
        repeat(2) {
            val waitButton = UiDevice.getInstance(
                InstrumentationRegistry.getInstrumentation(),
            ).findObject(UiSelector().text("Wait"))
            if (waitButton.exists()) {
                waitButton.clickAndWaitForNewWindow(2_000)
            }
        }
    }

    private fun stations() = listOf(
        station(
            id = "fm1-nord",
            name = "FM1 Nord",
            country = "Switzerland",
            countryCode = "CH",
            tags = "hits\u001fpop",
            codec = "MP3",
            bitrate = 128,
            clicks = 82_400,
            favorite = true,
        ),
        station(
            id = "soma-groove",
            name = "SomaFM Groove Salad",
            country = "United States",
            countryCode = "US",
            tags = "ambient\u001fdowntempo",
            codec = "AAC",
            bitrate = 128,
            clicks = 164_220,
            favorite = true,
        ),
        station(
            id = "jazz24",
            name = "Jazz24",
            country = "United States",
            countryCode = "US",
            tags = "jazz",
            codec = "MP3",
            bitrate = 192,
            clicks = 38_900,
            favorite = false,
        ),
        station(
            id = "chill-hop",
            name = "Chillhop Radio",
            country = "Netherlands",
            countryCode = "NL",
            tags = "chillhop\u001flofi",
            codec = "AAC",
            bitrate = 96,
            clicks = 51_240,
            favorite = false,
        ),
    )

    private fun station(
        id: String,
        name: String,
        country: String,
        countryCode: String,
        tags: String,
        codec: String,
        bitrate: Int,
        clicks: Long,
        favorite: Boolean,
    ) = StationEntity(
        id = id,
        canonicalKey = id,
        changeId = "change-$id",
        name = name,
        nameNormalized = name.lowercase(),
        streamUrl = "https://stream.example.test/$id",
        resolvedStreamUrl = "https://stream.example.test/$id",
        homepageUrl = "https://example.test/$id",
        faviconUrl = null,
        country = country,
        countryCode = countryCode,
        state = null,
        language = "English",
        tags = tags,
        codec = codec,
        bitrateKbps = bitrate,
        isHls = false,
        isOnline = true,
        lastCheckAtEpochMs = System.currentTimeMillis(),
        votes = clicks / 10,
        clickCount = clicks,
        clickTrend = 25,
        updatedAtEpochMs = System.currentTimeMillis(),
        isFavorite = favorite,
        favoritedAt = if (favorite) System.currentTimeMillis() else null,
        playCount = 12,
        activePlaybackMs = 360_000,
        lastPlayedAt = System.currentTimeMillis() - 30_000,
    )
}
