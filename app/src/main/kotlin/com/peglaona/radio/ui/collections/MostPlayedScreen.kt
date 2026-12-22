package com.peglaona.radio.ui.collections

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.peglaona.radio.R
import com.peglaona.radio.ui.components.EmptyState
import com.peglaona.radio.ui.components.StationList

@Composable
fun HistoryScreen(
    snackbarHostState: SnackbarHostState,
    onOpenStation: (String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: CollectionViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var confirmClear by remember { mutableStateOf(false) }
    var showMostPlayed by remember { mutableStateOf(false) }
    val stations = if (showMostPlayed) state.mostPlayed else state.history
    state.errorMessage?.let { error ->
        LaunchedEffect(error) { snackbarHostState.showSnackbar(error) }
    }

    Column(modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.history),
                style = MaterialTheme.typography.headlineMedium,
                modifier = Modifier.weight(1f),
            )
            if (state.history.isNotEmpty()) {
                TextButton(onClick = { confirmClear = true }) {
                    Text(stringResource(R.string.clear))
                }
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
        ) {
            FilterChip(
                selected = !showMostPlayed,
                onClick = { showMostPlayed = false },
                label = { Text(stringResource(R.string.all_history)) },
            )
            FilterChip(
                selected = showMostPlayed,
                onClick = { showMostPlayed = true },
                label = { Text(stringResource(R.string.most_played)) },
                modifier = Modifier.padding(start = 8.dp),
            )
        }
        if (stations.isEmpty()) {
            EmptyState(stringResource(R.string.no_listening_history))
        } else {
            StationList(
                stations = stations,
                onPlay = viewModel::play,
                onToggleFavorite = viewModel::toggleFavorite,
                onOpenDetails = { onOpenStation(it.id) },
                showPlayCount = true,
                alphabetNavigation = true,
                preserveOrder = true,
            )
        }
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text(stringResource(R.string.clear_history_title)) },
            text = { Text(stringResource(R.string.clear_history_message)) },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.clearHistory()
                    confirmClear = false
                }) {
                    Text(stringResource(R.string.clear))
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) {
                    Text(stringResource(android.R.string.cancel))
                }
            },
        )
    }
}
