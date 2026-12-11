package com.peglaona.radio.ui.details

import android.content.ClipData
import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.peglaona.radio.R
import com.peglaona.radio.domain.model.Station
import com.peglaona.radio.service.playback.PlaybackStatus
import com.peglaona.radio.ui.player.StreamTitleText
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@Composable
fun StationDetailsScreen(
    onBack: () -> Unit,
    snackbarHostState: SnackbarHostState,
    modifier: Modifier = Modifier,
    viewModel: StationDetailsViewModel = hiltViewModel(),
) {
    val station by viewModel.station.collectAsStateWithLifecycle()
    val playbackState by viewModel.playbackState.collectAsStateWithLifecycle()
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    val copiedMessage = stringResource(R.string.song_information_copied)
    val copyLongClickLabel = stringResource(R.string.copy_song_information)
    Column(modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.back),
                )
            }
            Text(
                text = stringResource(R.string.station_details),
                style = MaterialTheme.typography.titleLarge,
            )
        }
        station?.let {
            StationDetails(
                station = it,
                onPlay = viewModel::play,
                onToggleFavorite = viewModel::toggleFavorite,
                isCurrent = playbackState.station?.id == it.id,
                playbackStatus = playbackState.status,
                streamTitle = playbackState.streamTitle,
                onCopyStreamTitle = { title ->
                    scope.launch {
                        clipboard.setClipEntry(
                            ClipEntry(ClipData.newPlainText(copyLongClickLabel, title)),
                        )
                        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                            snackbarHostState.showSnackbar(copiedMessage)
                        }
                    }
                },
                copyLongClickLabel = copyLongClickLabel,
                onTogglePlayback = viewModel::togglePlayback,
                onStop = viewModel::stop,
            )
        }
    }
}

@Composable
private fun StationDetails(
    station: Station,
    onPlay: () -> Unit,
    onToggleFavorite: () -> Unit,
    isCurrent: Boolean,
    playbackStatus: PlaybackStatus,
    streamTitle: String?,
    onCopyStreamTitle: (String) -> Unit,
    copyLongClickLabel: String,
    onTogglePlayback: () -> Unit,
    onStop: () -> Unit,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val uriHandler = LocalUriHandler.current

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(220.dp)
                .background(MaterialTheme.colorScheme.surfaceContainer),
            contentAlignment = Alignment.Center,
        ) {
            if (station.faviconUrl.isNullOrBlank()) {
                Text(
                    text = station.name.take(2).uppercase(),
                    style = MaterialTheme.typography.displayLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
            } else {
                AsyncImage(
                    model = station.faviconUrl,
                    contentDescription = stringResource(R.string.station_artwork, station.name),
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }

        Text(
            text = station.name,
            style = MaterialTheme.typography.headlineMedium,
            textAlign = TextAlign.Center,
        )
        if (isCurrent) {
            StreamTitleText(
                title = streamTitle,
                modifier = Modifier.fillMaxWidth(),
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center,
                onLongClick = streamTitle?.let { title -> { onCopyStreamTitle(title) } },
                onLongClickLabel = copyLongClickLabel,
            )
        }
        Text(
            text = listOfNotNull(
                station.country.takeIf(String::isNotBlank)
                    ?: station.countryCode.takeIf(String::isNotBlank),
                station.state,
                station.language.takeIf(String::isNotBlank),
            ).joinToString(" · "),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        if (station.tags.isNotEmpty()) {
            Text(
                text = station.tags.joinToString(" · "),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.Center,
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(
                onClick = if (isCurrent) onTogglePlayback else onPlay,
                enabled = station.isAvailable,
            ) {
                Icon(
                    if (isCurrent && playbackStatus == PlaybackStatus.Playing) {
                        Icons.Filled.Pause
                    } else {
                        Icons.Filled.PlayArrow
                    },
                    null,
                )
                Text(
                    stringResource(
                        if (isCurrent && playbackStatus == PlaybackStatus.Playing) {
                            R.string.pause
                        } else {
                            R.string.play
                        },
                    ),
                )
            }
            if (isCurrent) {
                OutlinedButton(onClick = onStop) {
                    Icon(Icons.Filled.Stop, null)
                    Text(stringResource(R.string.stop))
                }
            }
            OutlinedButton(
                onClick = onToggleFavorite,
                modifier = Modifier.size(48.dp),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp),
            ) {
                Icon(
                    if (station.isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                    contentDescription = stringResource(
                        if (station.isFavorite) R.string.remove_from_favorites
                        else R.string.add_to_favorites,
                    ),
                )
            }
        }

        Card(Modifier.fillMaxWidth()) {
            Column {
                TextButton(
                    onClick = { expanded = !expanded },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = stringResource(
                            if (expanded) R.string.show_basic_info else R.string.show_all_info,
                        ),
                        modifier = Modifier.weight(1f),
                        textAlign = TextAlign.Start,
                    )
                    Icon(
                        if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                        contentDescription = null,
                    )
                }
                AnimatedVisibility(visible = expanded) {
                    Column {
                        StationInfoSection(
                            title = stringResource(R.string.registry_information),
                            items = listOf(
                                stringResource(R.string.station_id) to station.id,
                                stringResource(R.string.change_id) to station.changeId,
                                stringResource(R.string.country_code) to station.countryCode,
                                stringResource(R.string.subdivision) to station.subdivision,
                                stringResource(R.string.updated) to station.updatedAtEpochMs.formatTime(),
                            ),
                        )
                        StationInfoSection(
                            title = stringResource(R.string.stream_information),
                            items = listOf(
                                stringResource(R.string.stream_url) to station.streamUrl,
                                stringResource(R.string.resolved_stream_url) to station.resolvedStreamUrl,
                                stringResource(R.string.codec) to station.codec,
                                stringResource(R.string.bitrate) to
                                    station.bitrateKbps?.let { "$it kbps" },
                                stringResource(R.string.stream_type) to stringResource(
                                    if (station.isHls) R.string.hls else R.string.progressive,
                                ),
                                stringResource(R.string.last_checked) to
                                    station.lastCheckAtEpochMs.formatTime(),
                            ),
                        )
                        StationInfoSection(
                            title = stringResource(R.string.health_and_popularity),
                            items = listOf(
                                stringResource(R.string.working_stream) to
                                    yesNo(station.isOnline),
                                stringResource(R.string.tls_certificate_error) to
                                    yesNo(station.hasSslError),
                                stringResource(R.string.votes) to station.votes.toString(),
                                stringResource(R.string.clicks) to station.clickCount.toString(),
                                stringResource(R.string.click_trend) to station.clickTrend.toString(),
                            ),
                        )
                        StationInfoSection(
                            title = stringResource(R.string.local_activity),
                            items = listOf(
                                stringResource(R.string.favorite) to yesNo(station.isFavorite),
                                stringResource(R.string.play_count) to station.playCount.toString(),
                                stringResource(R.string.listening_time) to
                                    station.activePlaybackMs.formatDuration(),
                                stringResource(R.string.last_played) to
                                    station.lastPlayedAtEpochMs.formatTime(),
                            ),
                        )
                        StationInfoSection(
                            title = stringResource(R.string.location),
                            items = listOf(
                                stringResource(R.string.latitude) to station.latitude?.toString(),
                                stringResource(R.string.longitude) to station.longitude?.toString(),
                            ),
                        )
                        if (!station.homepageUrl.isNullOrBlank()) {
                            OutlinedButton(
                                onClick = { uriHandler.openUri(requireNotNull(station.homepageUrl)) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                            ) {
                                Icon(Icons.AutoMirrored.Filled.OpenInNew, null)
                                Text(stringResource(R.string.open_station_website))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StationInfoSection(
    title: String,
    items: List<Pair<String, String?>>,
) {
    Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        items.forEach { (label, value) ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text(
                    text = label,
                    modifier = Modifier.weight(1f),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = value?.takeIf(String::isNotBlank)
                        ?: stringResource(R.string.not_available),
                    modifier = Modifier.weight(1.5f),
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.End,
                )
            }
        }
        HorizontalDivider(Modifier.padding(top = 8.dp))
    }
}

@Composable
private fun yesNo(value: Boolean): String =
    stringResource(if (value) R.string.yes else R.string.no)

private fun Long?.formatTime(): String? {
    if (this == null || this <= 0) return null
    return DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM)
        .withZone(ZoneId.systemDefault())
        .format(Instant.ofEpochMilli(this))
}

private fun Long.formatDuration(): String {
    val totalSeconds = this / 1_000
    val hours = totalSeconds / 3_600
    val minutes = totalSeconds % 3_600 / 60
    return if (hours > 0) "${hours}h ${minutes}m" else "${minutes}m"
}
