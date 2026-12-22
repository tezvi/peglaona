package com.peglaona.radio.ui.player

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.peglaona.radio.R
import com.peglaona.radio.service.playback.PlaybackStatus
import com.peglaona.radio.ui.components.EmptyState

@Composable
fun NowPlayingScreen(
    modifier: Modifier = Modifier,
    viewModel: PlayerViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val station = state.station
    if (station == null) {
        EmptyState(stringResource(R.string.no_station_selected), modifier)
        return
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterVertically),
    ) {
        Box(
            modifier = Modifier.size(240.dp),
            contentAlignment = Alignment.Center,
        ) {
            if (!station.faviconUrl.isNullOrBlank()) {
                AsyncImage(
                    model = station.faviconUrl,
                    contentDescription = stringResource(R.string.station_artwork, station.name),
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Text(
                    text = station.name.take(2).uppercase(),
                    style = MaterialTheme.typography.displayLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
        Text(
            text = station.name,
            style = MaterialTheme.typography.headlineMedium,
            textAlign = TextAlign.Center,
        )
        Text(
            text = station.country.ifBlank { station.countryCode },
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (state.status == PlaybackStatus.Error) {
            Text(
                text = state.errorMessage ?: stringResource(R.string.playback_failed),
                color = MaterialTheme.colorScheme.error,
                textAlign = TextAlign.Center,
            )
            TextButton(onClick = viewModel::retry) {
                Text(stringResource(R.string.retry))
            }
        } else {
            Text(
                text = statusLabel(state.status),
                style = MaterialTheme.typography.labelLarge,
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = viewModel::toggleFavorite) {
                Icon(
                    imageVector = if (station.isFavorite) Icons.Filled.Favorite
                    else Icons.Filled.FavoriteBorder,
                    contentDescription = if (station.isFavorite) {
                        stringResource(R.string.remove_favorite, station.name)
                    } else {
                        stringResource(R.string.add_favorite, station.name)
                    },
                )
            }
            FilledIconButton(
                onClick = viewModel::togglePlayback,
                modifier = Modifier.size(72.dp),
            ) {
                when (state.status) {
                    PlaybackStatus.Loading,
                    PlaybackStatus.Buffering,
                    PlaybackStatus.Reconnecting,
                        -> CircularProgressIndicator(modifier = Modifier.size(32.dp))

                    PlaybackStatus.Playing -> Icon(
                        Icons.Filled.Pause,
                        contentDescription = stringResource(R.string.pause),
                        modifier = Modifier.size(36.dp),
                    )

                    else -> Icon(
                        Icons.Filled.PlayArrow,
                        contentDescription = stringResource(R.string.play),
                        modifier = Modifier.size(36.dp),
                    )
                }
            }
            IconButton(onClick = viewModel::stop) {
                Icon(Icons.Filled.Stop, contentDescription = stringResource(R.string.stop))
            }
        }
    }
}

@Composable
internal fun statusLabel(status: PlaybackStatus): String = when (status) {
    PlaybackStatus.Idle -> stringResource(R.string.live)
    PlaybackStatus.Loading -> stringResource(R.string.loading)
    PlaybackStatus.Playing -> stringResource(R.string.live)
    PlaybackStatus.Paused -> stringResource(R.string.paused)
    PlaybackStatus.Buffering -> stringResource(R.string.buffering)
    PlaybackStatus.Reconnecting -> stringResource(R.string.reconnecting)
    PlaybackStatus.Error -> stringResource(R.string.playback_failed)
}
