package com.peglaona.radio.ui.collections

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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

@Composable
fun FavoritesScreen(
    snackbarHostState: SnackbarHostState,
    onOpenStation: (String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: CollectionViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var searchExpanded by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    val searchFocusRequester = remember { FocusRequester() }
    var shuffleScrollRequest by remember {
        mutableStateOf<StationScrollRequest?>(null)
    }
    val favorites = remember(state.favorites, query) {
        val normalizedQuery = query.trim()
        if (normalizedQuery.isEmpty()) {
            state.favorites
        } else {
            state.favorites.filter { station ->
                station.name.contains(normalizedQuery, ignoreCase = true) ||
                    station.country.contains(normalizedQuery, ignoreCase = true) ||
                    station.language.contains(normalizedQuery, ignoreCase = true) ||
                    station.tags.any { it.contains(normalizedQuery, ignoreCase = true) }
            }
        }
    }
    state.errorMessage?.let { error ->
        LaunchedEffect(error) { snackbarHostState.showSnackbar(error) }
    }

    Column(modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = if (query.isBlank()) {
                    stringResource(R.string.favorite_count, state.favorites.size)
                } else {
                    stringResource(R.string.favorite_count, favorites.size)
                },
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = { searchExpanded = true }) {
                Icon(
                    Icons.Filled.Search,
                    contentDescription = stringResource(R.string.search_favorites),
                )
            }
            IconButton(
                onClick = {
                    viewModel.playRandomFavorite(favorites)?.let { station ->
                        shuffleScrollRequest = StationScrollRequest(
                            station.id,
                            System.nanoTime(),
                        )
                    }
                },
                enabled = favorites.size > 1,
            ) {
                Icon(
                    Icons.Filled.Shuffle,
                    contentDescription = stringResource(R.string.shuffle_favorites),
                )
            }
        }
        AnimatedVisibility(
            visible = searchExpanded,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut(),
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                label = { Text(stringResource(R.string.search_favorites)) },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                trailingIcon = {
                    IconButton(
                        onClick = {
                            query = ""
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
        if (favorites.isEmpty()) {
            EmptyState(
                if (state.favorites.isEmpty()) {
                    stringResource(R.string.no_favorites)
                } else {
                    stringResource(R.string.no_matching_favorites)
                },
            )
        } else {
            StationList(
                stations = favorites,
                onPlay = viewModel::play,
                onToggleFavorite = viewModel::toggleFavorite,
                onOpenDetails = { onOpenStation(it.id) },
                alphabetNavigation = true,
                scrollResetKey = query,
                scrollRequest = shuffleScrollRequest,
            )
        }
    }
}
