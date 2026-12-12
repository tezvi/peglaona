package com.peglaona.radio.data.local

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface StationDao {
    @Query(
        """
        SELECT * FROM stations
        WHERE (:query = '' OR name_normalized LIKE '%' || :query || '%')
          AND (:countryCount = 0 OR country IN (:countries))
          AND (:stateCount = 0 OR region IN (:states))
          AND (
            :languageCount = 0
            OR EXISTS (
              WITH RECURSIVE selected(value, rest) AS (
                SELECT '', :languages || char(31)
                UNION ALL
                SELECT
                  substr(rest, 1, instr(rest, char(31)) - 1),
                  substr(rest, instr(rest, char(31)) + 1)
                FROM selected
                WHERE rest != ''
              )
              SELECT 1
              FROM selected
              WHERE value != ''
                AND instr(
                  char(31) || replace(lower(language), ',', char(31)) || char(31),
                  char(31) || lower(value) || char(31)
                ) > 0
            )
          )
          AND (:codecCount = 0 OR codec IN (:codecs))
          AND (:minBitrate IS NULL OR bitrate_kbps >= :minBitrate)
          AND (:maxBitrate IS NULL OR bitrate_kbps <= :maxBitrate)
          AND is_available = 1
          AND (:onlyHealthy = 0 OR is_online = 1)
          AND (:hlsMode = 'Any' OR (:hlsMode = 'Hls' AND is_hls = 1)
              OR (:hlsMode = 'Progressive' AND is_hls = 0))
          AND (:httpsOnly = 0 OR COALESCE(resolved_stream_url, stream_url) LIKE 'https://%')
          AND (:hasArtwork = 0 OR favicon_url IS NOT NULL AND favicon_url != '')
          AND (:hasHomepage = 0 OR homepage_url IS NOT NULL AND homepage_url != '')
          AND (:hasGeoInfo = 0 OR latitude IS NOT NULL AND longitude IS NOT NULL)
          AND (:excludeSslErrors = 0 OR has_ssl_error = 0)
          AND (:minVotes IS NULL OR votes >= :minVotes)
          AND (:minClicks IS NULL OR click_count >= :minClicks)
          AND (
            :tagCount = 0
            OR EXISTS (
              WITH RECURSIVE selected(value, rest) AS (
                SELECT '', :tags || char(31)
                UNION ALL
                SELECT
                  substr(rest, 1, instr(rest, char(31)) - 1),
                  substr(rest, instr(rest, char(31)) + 1)
                FROM selected
                WHERE rest != ''
              )
              SELECT 1
              FROM selected
              WHERE value != ''
                AND instr(
                  char(31) || tags || char(31),
                  char(31) || lower(value) || char(31)
                ) > 0
            )
          )
        ORDER BY
          CASE WHEN :sort = 'Name' THEN name_normalized END ASC,
          CASE WHEN :sort = 'Votes' THEN votes END DESC,
          CASE WHEN :sort = 'Trending' THEN click_trend END DESC,
          CASE WHEN :sort = 'Quality' THEN COALESCE(bitrate_kbps, 0) END DESC,
          CASE WHEN :sort = 'RecentCheck' THEN COALESCE(last_check_at, 0) END DESC,
          CASE WHEN :sort = 'Popular' THEN click_count END DESC,
          name_normalized ASC
        LIMIT :limit
        """,
    )
    fun observeStations(
        query: String,
        countries: List<String>,
        countryCount: Int,
        states: List<String>,
        stateCount: Int,
        languages: String,
        languageCount: Int,
        codecs: List<String>,
        codecCount: Int,
        minBitrate: Int?,
        maxBitrate: Int?,
        onlyHealthy: Boolean,
        hlsMode: String,
        httpsOnly: Boolean,
        hasArtwork: Boolean,
        hasHomepage: Boolean,
        hasGeoInfo: Boolean,
        excludeSslErrors: Boolean,
        minVotes: Long?,
        minClicks: Long?,
        sort: String,
        tags: String,
        tagCount: Int,
        limit: Int,
    ): Flow<List<StationEntity>>

    @Query(
        """
        SELECT * FROM stations
        WHERE (:query = '' OR name_normalized LIKE '%' || :query || '%')
          AND (:countryCount = 0 OR country IN (:countries))
          AND (:stateCount = 0 OR region IN (:states))
          AND (
            :languageCount = 0
            OR EXISTS (
              WITH RECURSIVE selected(value, rest) AS (
                SELECT '', :languages || char(31)
                UNION ALL
                SELECT substr(rest, 1, instr(rest, char(31)) - 1),
                       substr(rest, instr(rest, char(31)) + 1)
                FROM selected WHERE rest != ''
              )
              SELECT 1 FROM selected
              WHERE value != ''
                AND instr(char(31) || replace(lower(language), ',', char(31)) || char(31),
                          char(31) || lower(value) || char(31)) > 0
            )
          )
          AND (:codecCount = 0 OR codec IN (:codecs))
          AND (:minBitrate IS NULL OR bitrate_kbps >= :minBitrate)
          AND (:maxBitrate IS NULL OR bitrate_kbps <= :maxBitrate)
          AND is_available = 1
          AND (:onlyHealthy = 0 OR is_online = 1)
          AND (:hlsMode = 'Any' OR (:hlsMode = 'Hls' AND is_hls = 1)
              OR (:hlsMode = 'Progressive' AND is_hls = 0))
          AND (:httpsOnly = 0 OR COALESCE(resolved_stream_url, stream_url) LIKE 'https://%')
          AND (:hasArtwork = 0 OR favicon_url IS NOT NULL AND favicon_url != '')
          AND (:hasHomepage = 0 OR homepage_url IS NOT NULL AND homepage_url != '')
          AND (:hasGeoInfo = 0 OR latitude IS NOT NULL AND longitude IS NOT NULL)
          AND (:excludeSslErrors = 0 OR has_ssl_error = 0)
          AND (:minVotes IS NULL OR votes >= :minVotes)
          AND (:minClicks IS NULL OR click_count >= :minClicks)
          AND (
            :tagCount = 0
            OR EXISTS (
              WITH RECURSIVE selected(value, rest) AS (
                SELECT '', :tags || char(31)
                UNION ALL
                SELECT substr(rest, 1, instr(rest, char(31)) - 1),
                       substr(rest, instr(rest, char(31)) + 1)
                FROM selected WHERE rest != ''
              )
              SELECT 1 FROM selected
              WHERE value != ''
                AND instr(char(31) || tags || char(31),
                          char(31) || lower(value) || char(31)) > 0
            )
          )
          AND (
            :initial IS NULL
            OR (
              :initial = '#'
              AND substr(
                upper(ltrim(trim(name), '-#~^`|._*+=()[]{}!@$%&?/\\:;,\" ')),
                1,
                1
              ) NOT GLOB '[A-Z]'
            )
            OR substr(
              upper(ltrim(trim(name), '-#~^`|._*+=()[]{}!@$%&?/\\:;,\" ')),
              1,
              1
            ) = upper(:initial)
          )
        ORDER BY lower(ltrim(trim(name), '-#~^`|._*+=()[]{}!@$%&?/\\:;,\" ')) ASC, name ASC, id ASC
        LIMIT :limit OFFSET :offset
        """,
    )
    suspend fun pageStations(
        query: String,
        countries: List<String>,
        countryCount: Int,
        states: List<String>,
        stateCount: Int,
        languages: String,
        languageCount: Int,
        codecs: List<String>,
        codecCount: Int,
        minBitrate: Int?,
        maxBitrate: Int?,
        onlyHealthy: Boolean,
        hlsMode: String,
        httpsOnly: Boolean,
        hasArtwork: Boolean,
        hasHomepage: Boolean,
        hasGeoInfo: Boolean,
        excludeSslErrors: Boolean,
        minVotes: Long?,
        minClicks: Long?,
        tags: String,
        tagCount: Int,
        initial: String?,
        limit: Int,
        offset: Int,
    ): List<StationEntity>

    @Query(
        """
        SELECT * FROM stations
        WHERE is_available = 1
          AND (:excludedStationId IS NULL OR id != :excludedStationId)
          AND (:query = '' OR name_normalized LIKE '%' || :query || '%')
          AND (:countryCount = 0 OR country IN (:countries))
          AND (:stateCount = 0 OR region IN (:states))
          AND (
            :languageCount = 0
            OR EXISTS (
              WITH RECURSIVE selected(value, rest) AS (
                SELECT '', :languages || char(31)
                UNION ALL
                SELECT substr(rest, 1, instr(rest, char(31)) - 1),
                       substr(rest, instr(rest, char(31)) + 1)
                FROM selected WHERE rest != ''
              )
              SELECT 1 FROM selected
              WHERE value != ''
                AND instr(char(31) || replace(lower(language), ',', char(31)) || char(31),
                          char(31) || lower(value) || char(31)) > 0
            )
          )
          AND (:codecCount = 0 OR codec IN (:codecs))
          AND (:minBitrate IS NULL OR bitrate_kbps >= :minBitrate)
          AND (:maxBitrate IS NULL OR bitrate_kbps <= :maxBitrate)
          AND (:onlyHealthy = 0 OR is_online = 1)
          AND (:hlsMode = 'Any' OR (:hlsMode = 'Hls' AND is_hls = 1)
              OR (:hlsMode = 'Progressive' AND is_hls = 0))
          AND (:httpsOnly = 0 OR COALESCE(resolved_stream_url, stream_url) LIKE 'https://%')
          AND (:hasArtwork = 0 OR favicon_url IS NOT NULL AND favicon_url != '')
          AND (:hasHomepage = 0 OR homepage_url IS NOT NULL AND homepage_url != '')
          AND (:hasGeoInfo = 0 OR latitude IS NOT NULL AND longitude IS NOT NULL)
          AND (:excludeSslErrors = 0 OR has_ssl_error = 0)
          AND (:minVotes IS NULL OR votes >= :minVotes)
          AND (:minClicks IS NULL OR click_count >= :minClicks)
          AND (
            :tagCount = 0
            OR EXISTS (
              WITH RECURSIVE selected(value, rest) AS (
                SELECT '', :tags || char(31)
                UNION ALL
                SELECT substr(rest, 1, instr(rest, char(31)) - 1),
                       substr(rest, instr(rest, char(31)) + 1)
                FROM selected WHERE rest != ''
              )
              SELECT 1 FROM selected
              WHERE value != ''
                AND instr(char(31) || tags || char(31),
                          char(31) || lower(value) || char(31)) > 0
            )
          )
        ORDER BY RANDOM()
        LIMIT 1
        """,
    )
    suspend fun randomStation(
        query: String,
        countries: List<String>,
        countryCount: Int,
        states: List<String>,
        stateCount: Int,
        languages: String,
        languageCount: Int,
        codecs: List<String>,
        codecCount: Int,
        minBitrate: Int?,
        maxBitrate: Int?,
        onlyHealthy: Boolean,
        hlsMode: String,
        httpsOnly: Boolean,
        hasArtwork: Boolean,
        hasHomepage: Boolean,
        hasGeoInfo: Boolean,
        excludeSslErrors: Boolean,
        minVotes: Long?,
        minClicks: Long?,
        tags: String,
        tagCount: Int,
        excludedStationId: String?,
    ): StationEntity?

    @Query(
        """
        SELECT COUNT(*) FROM stations
        WHERE is_available = 1
          AND (:query = '' OR name_normalized LIKE '%' || :query || '%')
          AND (:countryCount = 0 OR country IN (:countries))
          AND (:stateCount = 0 OR region IN (:states))
          AND (
            :languageCount = 0
            OR EXISTS (
              WITH RECURSIVE selected(value, rest) AS (
                SELECT '', :languages || char(31)
                UNION ALL
                SELECT substr(rest, 1, instr(rest, char(31)) - 1),
                       substr(rest, instr(rest, char(31)) + 1)
                FROM selected WHERE rest != ''
              )
              SELECT 1 FROM selected
              WHERE value != ''
                AND instr(char(31) || replace(lower(language), ',', char(31)) || char(31),
                          char(31) || lower(value) || char(31)) > 0
            )
          )
          AND (:codecCount = 0 OR codec IN (:codecs))
          AND (:minBitrate IS NULL OR bitrate_kbps >= :minBitrate)
          AND (:maxBitrate IS NULL OR bitrate_kbps <= :maxBitrate)
          AND (:onlyHealthy = 0 OR is_online = 1)
          AND (:hlsMode = 'Any' OR (:hlsMode = 'Hls' AND is_hls = 1)
              OR (:hlsMode = 'Progressive' AND is_hls = 0))
          AND (:httpsOnly = 0 OR COALESCE(resolved_stream_url, stream_url) LIKE 'https://%')
          AND (:hasArtwork = 0 OR favicon_url IS NOT NULL AND favicon_url != '')
          AND (:hasHomepage = 0 OR homepage_url IS NOT NULL AND homepage_url != '')
          AND (:hasGeoInfo = 0 OR latitude IS NOT NULL AND longitude IS NOT NULL)
          AND (:excludeSslErrors = 0 OR has_ssl_error = 0)
          AND (:minVotes IS NULL OR votes >= :minVotes)
          AND (:minClicks IS NULL OR click_count >= :minClicks)
          AND (
            :tagCount = 0
            OR instr(char(31) || tags || char(31),
                    char(31) || lower(:tags) || char(31)) > 0
          )
        """,
    )
    suspend fun countStations(
        query: String,
        countries: List<String>,
        countryCount: Int,
        states: List<String>,
        stateCount: Int,
        languages: String,
        languageCount: Int,
        codecs: List<String>,
        codecCount: Int,
        minBitrate: Int?,
        maxBitrate: Int?,
        onlyHealthy: Boolean,
        hlsMode: String,
        httpsOnly: Boolean,
        hasArtwork: Boolean,
        hasHomepage: Boolean,
        hasGeoInfo: Boolean,
        excludeSslErrors: Boolean,
        minVotes: Long?,
        minClicks: Long?,
        tags: String,
        tagCount: Int,
    ): Int

    @Query(
        """
        SELECT COUNT(*) FROM stations
        WHERE is_available = 1
          AND (:query = '' OR name_normalized LIKE '%' || :query || '%')
          AND (:countryCount = 0 OR country IN (:countries))
          AND (:stateCount = 0 OR region IN (:states))
          AND (
            :languageCount = 0
            OR EXISTS (
              WITH RECURSIVE selected(value, rest) AS (
                SELECT '', :languages || char(31)
                UNION ALL
                SELECT substr(rest, 1, instr(rest, char(31)) - 1),
                       substr(rest, instr(rest, char(31)) + 1)
                FROM selected WHERE rest != ''
              )
              SELECT 1 FROM selected
              WHERE value != ''
                AND instr(char(31) || replace(lower(language), ',', char(31)) || char(31),
                          char(31) || lower(value) || char(31)) > 0
            )
          )
          AND (:codecCount = 0 OR codec IN (:codecs))
          AND (:minBitrate IS NULL OR bitrate_kbps >= :minBitrate)
          AND (:maxBitrate IS NULL OR bitrate_kbps <= :maxBitrate)
          AND (:onlyHealthy = 0 OR is_online = 1)
          AND (:hlsMode = 'Any' OR (:hlsMode = 'Hls' AND is_hls = 1)
              OR (:hlsMode = 'Progressive' AND is_hls = 0))
          AND (:httpsOnly = 0 OR COALESCE(resolved_stream_url, stream_url) LIKE 'https://%')
          AND (:hasArtwork = 0 OR favicon_url IS NOT NULL AND favicon_url != '')
          AND (:hasHomepage = 0 OR homepage_url IS NOT NULL AND homepage_url != '')
          AND (:hasGeoInfo = 0 OR latitude IS NOT NULL AND longitude IS NOT NULL)
          AND (:excludeSslErrors = 0 OR has_ssl_error = 0)
          AND (:minVotes IS NULL OR votes >= :minVotes)
          AND (:minClicks IS NULL OR click_count >= :minClicks)
          AND (
            :tagCount = 0
            OR EXISTS (
              WITH RECURSIVE selected(value, rest) AS (
                SELECT '', :tags || char(31)
                UNION ALL
                SELECT substr(rest, 1, instr(rest, char(31)) - 1),
                       substr(rest, instr(rest, char(31)) + 1)
                FROM selected WHERE rest != ''
              )
              SELECT 1 FROM selected
              WHERE value != ''
                AND instr(char(31) || tags || char(31),
                          char(31) || lower(value) || char(31)) > 0
            )
          )
          AND (
            :initial IS NULL
            OR lower(ltrim(trim(name), '-#~^`|._*+=()[]{}!@$%&?/\\:;,\" '))
               < lower(:initial)
          )
        """,
    )
    suspend fun countStationsBefore(
        query: String,
        countries: List<String>,
        countryCount: Int,
        states: List<String>,
        stateCount: Int,
        codecs: List<String>,
        codecCount: Int,
        minBitrate: Int?,
        maxBitrate: Int?,
        onlyHealthy: Boolean,
        hlsMode: String,
        httpsOnly: Boolean,
        hasArtwork: Boolean,
        hasHomepage: Boolean,
        hasGeoInfo: Boolean,
        excludeSslErrors: Boolean,
        minVotes: Long?,
        minClicks: Long?,
        languages: String,
        languageCount: Int,
        tags: String,
        tagCount: Int,
        initial: String?,
    ): Int

    @Query(
        """
        SELECT DISTINCT CASE
          WHEN upper(substr(ltrim(trim(name), '-#~^`|._*+=()[]{}!@$%&?/\\:;,\" '), 1, 1)) GLOB '[A-Z]'
            THEN upper(substr(ltrim(trim(name), '-#~^`|._*+=()[]{}!@$%&?/\\:;,\" '), 1, 1))
          ELSE '#'
        END AS initial
        FROM stations
        WHERE (:query = '' OR name_normalized LIKE '%' || :query || '%')
          AND (:countryCount = 0 OR country IN (:countries))
          AND (:stateCount = 0 OR region IN (:states))
          AND (
            :languageCount = 0
            OR EXISTS (
              WITH RECURSIVE selected(value, rest) AS (
                SELECT '', :languages || char(31)
                UNION ALL
                SELECT substr(rest, 1, instr(rest, char(31)) - 1),
                       substr(rest, instr(rest, char(31)) + 1)
                FROM selected WHERE rest != ''
              )
              SELECT 1 FROM selected
              WHERE value != ''
                AND instr(char(31) || replace(lower(language), ',', char(31)) || char(31),
                          char(31) || lower(value) || char(31)) > 0
            )
          )
          AND (:codecCount = 0 OR codec IN (:codecs))
          AND (:minBitrate IS NULL OR bitrate_kbps >= :minBitrate)
          AND (:maxBitrate IS NULL OR bitrate_kbps <= :maxBitrate)
          AND is_available = 1
          AND (:onlyHealthy = 0 OR is_online = 1)
          AND (:hlsMode = 'Any' OR (:hlsMode = 'Hls' AND is_hls = 1)
              OR (:hlsMode = 'Progressive' AND is_hls = 0))
          AND (:httpsOnly = 0 OR COALESCE(resolved_stream_url, stream_url) LIKE 'https://%')
          AND (:hasArtwork = 0 OR favicon_url IS NOT NULL AND favicon_url != '')
          AND (:hasHomepage = 0 OR homepage_url IS NOT NULL AND homepage_url != '')
          AND (:hasGeoInfo = 0 OR latitude IS NOT NULL AND longitude IS NOT NULL)
          AND (:excludeSslErrors = 0 OR has_ssl_error = 0)
          AND (:minVotes IS NULL OR votes >= :minVotes)
          AND (:minClicks IS NULL OR click_count >= :minClicks)
          AND (
            :tagCount = 0
            OR EXISTS (
              WITH RECURSIVE selected(value, rest) AS (
                SELECT '', :tags || char(31)
                UNION ALL
                SELECT substr(rest, 1, instr(rest, char(31)) - 1),
                       substr(rest, instr(rest, char(31)) + 1)
                FROM selected WHERE rest != ''
              )
              SELECT 1 FROM selected
              WHERE value != ''
                AND instr(char(31) || tags || char(31),
                          char(31) || lower(value) || char(31)) > 0
            )
          )
        ORDER BY initial
        """,
    )
    fun observeStationInitials(
        query: String,
        countries: List<String>,
        countryCount: Int,
        states: List<String>,
        stateCount: Int,
        languages: String,
        languageCount: Int,
        codecs: List<String>,
        codecCount: Int,
        minBitrate: Int?,
        maxBitrate: Int?,
        onlyHealthy: Boolean,
        hlsMode: String,
        httpsOnly: Boolean,
        hasArtwork: Boolean,
        hasHomepage: Boolean,
        hasGeoInfo: Boolean,
        excludeSslErrors: Boolean,
        minVotes: Long?,
        minClicks: Long?,
        tags: String,
        tagCount: Int,
    ): Flow<List<String>>

    @Query(
        "UPDATE stations SET is_available = 0 " +
            "WHERE (is_favorite = 1 OR play_count > 0) " +
            "AND id NOT IN (SELECT stationId FROM station_sources WHERE lastSeenAt >= :seenAfter)",
    )
    suspend fun markOwnedStationsUnavailable(seenAfter: Long): Int

    @Query("UPDATE stations SET is_available = 1 WHERE id = :id")
    suspend fun markAvailable(id: String)

    @Query("SELECT DISTINCT country FROM stations WHERE country != '' ORDER BY country")
    fun observeCountries(): Flow<List<String>>

    @Query("SELECT DISTINCT country FROM stations WHERE country != '' ORDER BY country")
    suspend fun catalogCountries(): List<String>

    @Query("SELECT DISTINCT region FROM stations WHERE region IS NOT NULL AND region != '' ORDER BY region")
    suspend fun catalogStates(): List<String>

    @Query("SELECT DISTINCT language FROM stations WHERE language != '' ORDER BY language")
    suspend fun catalogLanguages(): List<String>

    @Query("SELECT DISTINCT codec FROM stations WHERE codec IS NOT NULL AND codec != '' ORDER BY codec")
    suspend fun catalogCodecs(): List<String>

    @Query("SELECT DISTINCT tags FROM stations WHERE tags != ''")
    suspend fun catalogTags(): List<String>

    @Query("SELECT * FROM stations WHERE is_favorite = 1 ORDER BY favorited_at DESC")
    fun observeFavorites(): Flow<List<StationEntity>>

    @Query(
        "SELECT * FROM stations WHERE play_count > 0 " +
            "ORDER BY last_played_at DESC, play_count DESC LIMIT 100",
    )
    fun observeHistory(): Flow<List<StationEntity>>

    @Query(
        "SELECT * FROM stations WHERE play_count > 0 " +
            "ORDER BY play_count DESC, last_played_at DESC LIMIT 100",
    )
    fun observeMostPlayed(): Flow<List<StationEntity>>

    @Query("SELECT * FROM stations WHERE id = :stationId LIMIT 1")
    suspend fun get(stationId: String): StationEntity?

    @Query("SELECT * FROM stations WHERE canonical_key = :canonicalKey LIMIT 1")
    suspend fun getByCanonicalKey(canonicalKey: String): StationEntity?

    @Query("SELECT * FROM stations WHERE is_favorite = 1 OR play_count > 0")
    suspend fun getOwned(): List<StationEntity>

    @Query("SELECT * FROM stations WHERE id = :stationId LIMIT 1")
    fun observe(stationId: String): Flow<StationEntity?>

    @Query("UPDATE stations SET is_favorite = :isFavorite, favorited_at = :favoritedAt WHERE id = :id")
    suspend fun updateFavorite(id: String, isFavorite: Boolean, favoritedAt: Long?)

    @Query(
        """
        UPDATE stations SET
          play_count = play_count + 1,
          active_playback_ms = active_playback_ms + :activeMs,
          last_played_at = :playedAt
        WHERE id = :id
        """,
    )
    suspend fun incrementPlay(id: String, activeMs: Long, playedAt: Long)

    @Query("UPDATE stations SET play_count = 0, active_playback_ms = 0, last_played_at = NULL")
    suspend fun clearHistory()

    @Query("SELECT COUNT(*) FROM stations")
    suspend fun count(): Int

    @Query("SELECT COUNT(*) FROM stations")
    fun observeCount(): Flow<Int>

    @Upsert
    suspend fun upsert(stations: List<StationEntity>)

    @Query("SELECT COUNT(*) FROM stations")
    suspend fun stationCount(): Int

    @Query(
        """
        DELETE FROM stations
        WHERE is_favorite = 0
          AND play_count = 0
          AND id NOT IN (SELECT stationId FROM station_sources)
        """,
    )
    suspend fun deleteUnownedStations()

    @Transaction
    suspend fun replaceCatalog(stations: List<StationEntity>) {
        val ownedById = getOwned().associateBy { it.id }
        deleteUnownedStations()
        upsert(
            stations.map { fresh ->
                ownedById[fresh.id]?.let { existing ->
                    fresh.copy(
                        isFavorite = existing.isFavorite,
                        favoritedAt = existing.favoritedAt,
                        playCount = existing.playCount,
                        activePlaybackMs = existing.activePlaybackMs,
                        lastPlayedAt = existing.lastPlayedAt,
                    )
                } ?: fresh
            },
        )
    }
}
