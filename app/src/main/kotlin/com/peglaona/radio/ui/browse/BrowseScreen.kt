package com.peglaona.radio.ui.browse

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.peglaona.radio.R
import com.peglaona.radio.ui.components.EmptyState
import com.peglaona.radio.ui.components.StationList
import com.peglaona.radio.ui.components.StationScrollRequest
import com.peglaona.radio.ui.dialog.FilterDialog
import kotlinx.coroutines.launch

@Composable
fun BrowseScreen(
    snackbarHostState: SnackbarHostState,
    onOpenStation: (String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: BrowseViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showCountryDialog by remember { mutableStateOf(false) }
    var showTagDialog by remember { mutableStateOf(false) }
    var showAdvancedDialog by remember { mutableStateOf(false) }
    var searchExpanded by remember { mutableStateOf(state.query.isNotEmpty()) }
    val searchFocusRequester = remember { FocusRequester() }
    val scope = rememberCoroutineScope()
    val hasAdvancedFilters =
        state.filter.copy(
            query = "",
            countries = emptyList(),
            tags = emptyList(),
        ) != com.peglaona.radio.domain.model.StationFilter()
    var shuffleScrollRequest by remember {
        mutableStateOf<StationScrollRequest?>(null)
    }

    state.errorMessage?.let { error ->
        LaunchedEffect(error) { snackbarHostState.showSnackbar(error) }
    }

    Column(modifier = modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.station_count, state.stationCount),
                style = androidx.compose.material3.MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = { showCountryDialog = true }) {
                Icon(
                    Icons.Filled.Language,
                    contentDescription = stringResource(R.string.choose_country),
                    tint = if (state.countries.isNotEmpty()) {
                        androidx.compose.material3.MaterialTheme.colorScheme.primary
                    } else {
                        androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }
            IconButton(onClick = { showTagDialog = true }) {
                Icon(
                    Icons.Filled.MusicNote,
                    contentDescription = stringResource(R.string.choose_genre),
                    tint = if (state.tags.isNotEmpty()) {
                        androidx.compose.material3.MaterialTheme.colorScheme.primary
                    } else {
                        androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }
            IconButton(onClick = { showAdvancedDialog = true }) {
                Icon(
                    Icons.Filled.Tune,
                    contentDescription = stringResource(R.string.advanced_filters),
                    tint = if (hasAdvancedFilters) {
                        androidx.compose.material3.MaterialTheme.colorScheme.primary
                    } else {
                        androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }
            IconButton(onClick = { searchExpanded = true }) {
                Icon(
                    Icons.Filled.Search,
                    contentDescription = stringResource(R.string.search_stations)
                )
            }
            IconButton(
                onClick = {
                    scope.launch {
                        viewModel.surpriseMe()?.let { station ->
                            shuffleScrollRequest = StationScrollRequest(
                                station.id,
                                System.nanoTime(),
                            )
                        }
                    }
                },
            ) {
                Icon(
                    Icons.Filled.Shuffle,
                    contentDescription = stringResource(R.string.surprise_me)
                )
            }
        }
        AnimatedVisibility(
            visible = searchExpanded,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut(),
        ) {
            OutlinedTextField(
                value = state.query,
                onValueChange = viewModel::updateQuery,
                label = { Text(stringResource(R.string.search_stations)) },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                trailingIcon = {
                    IconButton(
                        onClick = {
                            viewModel.updateQuery("")
                            searchExpanded = false
                        },
                    ) {
                        Icon(
                            Icons.Filled.Close,
                            contentDescription = stringResource(R.string.close_search),
                        )
                    }
                },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
                    .focusRequester(searchFocusRequester),
            )
            LaunchedEffect(Unit) { searchFocusRequester.requestFocus() }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (state.filter.copy(query = "") != com.peglaona.radio.domain.model.StationFilter()) {
                FilterChip(
                    selected = false,
                    onClick = viewModel::clearFilters,
                    label = { Text(stringResource(R.string.clear_filters)) },
                    leadingIcon = { Icon(Icons.Filled.Clear, null) },
                )
            }
        }

        if (state.stations.isEmpty()) {
            EmptyState(
                message = stringResource(R.string.no_stations_found),
            )
        } else {
            StationList(
                stations = state.stations,
                onPlay = viewModel::play,
                onToggleFavorite = viewModel::toggleFavorite,
                onOpenDetails = { onOpenStation(it.id) },
                alphabetNavigation = true,
                availableAlphabet = state.availableInitials,
                onAlphabetRequest = viewModel::seekToInitial,
                onLoadMore = viewModel::loadMoreStations,
                onLoadPrevious = viewModel::loadPreviousStations,
                isLoadingMore = state.isLoadingMore,
                totalStationCount = state.filteredStationCount,
                loadedOffset = state.loadedOffset,
                seekToken = state.seekToken,
                scrollResetKey = state.filter,
                initialScrollIndex = state.savedScrollIndex,
                initialScrollOffset = state.savedScrollOffset,
                onScrollPositionChanged = viewModel::saveScrollPosition,
                preserveOrder = true,
                onSeekOffset = viewModel::seekToOffset,
                scrollRequest = shuffleScrollRequest,
                modifier = Modifier.weight(1f),
            )
        }
    }

    if (showCountryDialog) {
        FilterDialog(
            title = stringResource(R.string.choose_country),
            values = state.countryOptions,
            selectedValues = state.countries,
            onApply = {
                viewModel.selectCountries(it)
                showCountryDialog = false
            },
            onDismiss = { showCountryDialog = false },
        )
    }
    if (showTagDialog) {
        FilterDialog(
            title = stringResource(R.string.choose_genre),
            values = state.tagOptions,
            selectedValues = state.tags,
            onApply = {
                viewModel.selectTags(it)
                showTagDialog = false
            },
            onDismiss = { showTagDialog = false },
        )
    }
    if (showAdvancedDialog) {
        AdvancedFiltersDialog(
            current = state.filter,
            states = state.states,
            languages = state.languages,
            codecs = state.codecs,
            onApply = {
                viewModel.updateFilter { _ -> it }
                showAdvancedDialog = false
            },
            onDismiss = { showAdvancedDialog = false },
        )
    }
}
