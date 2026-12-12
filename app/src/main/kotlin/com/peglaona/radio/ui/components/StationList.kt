package com.peglaona.radio.ui.components

import android.graphics.Rect
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import androidx.core.view.ViewCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.peglaona.radio.R
import com.peglaona.radio.domain.model.Station
import com.peglaona.radio.domain.model.normalizeStationName
import com.peglaona.radio.service.playback.PlaybackStatus
import com.peglaona.radio.ui.player.PlayerViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

data class StationScrollRequest(
    val stationId: String,
    val requestId: Long,
)

@Composable
fun StationList(
    stations: List<Station>,
    onPlay: (Station) -> Unit,
    onToggleFavorite: (Station) -> Unit,
    onOpenDetails: (Station) -> Unit,
    modifier: Modifier = Modifier,
    showPlayCount: Boolean = false,
    alphabetNavigation: Boolean = false,
    preserveOrder: Boolean = false,
    availableAlphabet: Set<Char>? = null,
    onAlphabetRequest: (Char) -> Unit = {},
    onLoadMore: () -> Unit = {},
    onLoadPrevious: () -> Unit = {},
    isLoadingMore: Boolean = false,
    totalStationCount: Int = stations.size,
    loadedOffset: Int = 0,
    seekToken: Int = 0,
    initialScrollIndex: Int = 0,
    initialScrollOffset: Int = 0,
    onScrollPositionChanged: (Int, Int) -> Unit = { _, _ -> },
    onSeekOffset: (Int) -> Unit = {},
    scrollRequest: StationScrollRequest? = null,
    playerViewModel: PlayerViewModel = hiltViewModel(),
) {
    val playbackState by playerViewModel.state.collectAsStateWithLifecycle()
    val visibleStations = remember(stations, alphabetNavigation) {
        if (alphabetNavigation && !preserveOrder) {
            stations.sortedWith(
                compareBy<Station> { it.name.stationInitial() }
                    .thenBy(String.CASE_INSENSITIVE_ORDER) { it.name },
            )
        } else {
            stations
        }
    }
    val listState = remember(seekToken) {
        LazyListState(initialScrollIndex, initialScrollOffset)
    }
    val scope = rememberCoroutineScope()
    var railExpanded by remember { mutableStateOf(false) }
    var scrollHandleVisible by remember { mutableStateOf(false) }
    var handleRevealedByUser by remember { mutableStateOf(false) }
    var handleDragging by remember { mutableStateOf(false) }
    var scrollHandleY by remember { mutableStateOf(0f) }
    var previewOffset by remember { mutableStateOf(loadedOffset) }
    var listHeight by remember { mutableStateOf(0) }
    var listTop by remember { mutableStateOf(0) }
    val density = LocalDensity.current
    val localView = LocalView.current
    BackHandler(enabled = alphabetNavigation && !scrollHandleVisible) {
        handleRevealedByUser = true
        scrollHandleVisible = true
        scrollHandleY = (listHeight / 2f) - 24.dpToPx(density)
    }
    LaunchedEffect(
        listState.firstVisibleItemIndex,
        listState.firstVisibleItemScrollOffset,
        listState.isScrollInProgress,
        loadedOffset,
    ) {
        onScrollPositionChanged(
            listState.firstVisibleItemIndex,
            listState.firstVisibleItemScrollOffset,
        )
        if (listState.isScrollInProgress) {
            scrollHandleVisible = true
            if (!handleDragging) {
                previewOffset = loadedOffset + listState.firstVisibleItemIndex
            }
        } else {
            if (!handleDragging) {
                previewOffset = loadedOffset + listState.firstVisibleItemIndex
            }
            delay(1_500)
            if (!listState.isScrollInProgress && !handleRevealedByUser && !handleDragging) {
                scrollHandleVisible = false
            }
        }
    }
    DisposableEffect(localView) {
        val previousRects = ViewCompat.getSystemGestureExclusionRects(localView)
        onDispose { ViewCompat.setSystemGestureExclusionRects(localView, previousRects) }
    }
    val letterIndexes = remember(visibleStations) {
        buildMap<Char, Int> {
            visibleStations.forEachIndexed { index, station ->
                putIfAbsent(station.name.stationInitial(), index)
            }
        }
    }
    val currentLetter by remember(letterIndexes) {
        derivedStateOf {
            visibleStations.getOrNull(listState.firstVisibleItemIndex)?.name?.stationInitial()
        }
    }
    LaunchedEffect(scrollRequest, visibleStations) {
        val index = scrollRequest?.let { request ->
            visibleStations.indexOfFirst { it.id == request.stationId }
        } ?: -1
        if (index >= 0) {
            listState.animateScrollToItem(index)
        }
    }
    LaunchedEffect(
        listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index,
        listState.firstVisibleItemIndex,
        listState.isScrollInProgress,
        visibleStations.size,
        isLoadingMore,
    ) {
        val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1
        if (!isLoadingMore && visibleStations.size - lastVisible <= 15) {
            onLoadMore()
        }
        if (!isLoadingMore &&
            listState.isScrollInProgress &&
            listState.firstVisibleItemIndex <= 2 &&
            listState.firstVisibleItemScrollOffset <= 4 &&
            loadedOffset > 0
        ) {
            onLoadPrevious()
        }
    }

    Box(
        modifier = modifier
            .onGloballyPositioned { coordinates ->
                listHeight = coordinates.size.height
                listTop = coordinates.positionInWindow().y.toInt()
                val width = with(density) { 48.dp.roundToPx() }
                ViewCompat.setSystemGestureExclusionRects(
                    localView,
                    listOf(Rect(0, listTop, width, listTop + listHeight)),
                )
            }
            .pointerInput(alphabetNavigation) {
                if (!alphabetNavigation) return@pointerInput
                var startX = 0f
                var dragged = 0f
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        startX = offset.x
                        dragged = 0f
                    },
                    onHorizontalDrag = { _, dragAmount ->
                        dragged += dragAmount
                        if (railExpanded && startX > size.width / 2f && dragged >= 36f) {
                            railExpanded = false
                        }
                        if (scrollHandleVisible && startX < size.width * 0.6f && dragged <= -36f) {
                            handleRevealedByUser = false
                            scrollHandleVisible = false
                        }
                    },
                )
            },
    ) {
        key(seekToken) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(
                    end = if (alphabetNavigation) 28.dp else 0.dp,
                ),
            ) {
                items(visibleStations, key = { it.id }) { station ->
                    StationRow(
                        station = station,
                        onPlay = { onPlay(station) },
                        onToggleFavorite = { onToggleFavorite(station) },
                        onOpenDetails = { onOpenDetails(station) },
                        showPlayCount = showPlayCount,
                        isCurrent = playbackState.station?.id == station.id,
                        playbackStatus = if (playbackState.station?.id == station.id) {
                            playbackState.status
                        } else {
                            PlaybackStatus.Idle
                        },
                    )
                    HorizontalDivider()
                }
            }
        }
        if (alphabetNavigation && visibleStations.isNotEmpty()) {
            if (!scrollHandleVisible) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .fillMaxHeight()
                        .width(48.dp)
                        .pointerInput(Unit) {
                            var draggedRight = 0f
                            detectHorizontalDragGestures(
                                onDragStart = { offset ->
                                    draggedRight = 0f
                                    scrollHandleY = (offset.y - 24.dp.toPx())
                                        .coerceAtLeast(0f)
                                },
                                onHorizontalDrag = { change, dragAmount ->
                                    draggedRight += dragAmount
                                    if (draggedRight >= 36f) {
                                        change.consume()
                                        handleRevealedByUser = true
                                        scrollHandleVisible = true
                                    }
                                },
                            )
                        },
                )
            }
            if (!railExpanded) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .fillMaxHeight()
                        .width(20.dp)
                        .pointerInput(Unit) {
                            var draggedLeft = 0f
                            detectHorizontalDragGestures(
                                onDragStart = { draggedLeft = 0f },
                                onHorizontalDrag = { change, dragAmount ->
                                    draggedLeft += dragAmount
                                    if (draggedLeft <= -24f) {
                                        change.consume()
                                        railExpanded = true
                                    }
                                },
                            )
                        },
                )
            }
            AlphabetRail(
                modifier = Modifier
                    .align(Alignment.CenterEnd),
                currentLetter = currentLetter,
                availableLetters = availableAlphabet ?: letterIndexes.keys,
                expanded = railExpanded,
                onExpandedChange = { railExpanded = it },
                onLetterSelected = { letter ->
                    if (availableAlphabet != null) {
                        onAlphabetRequest(letter)
                    } else {
                        letterIndexes[letter]?.let { index ->
                            scope.launch { listState.animateScrollToItem(index) }
                        }
                    }
                },
            )
            AnimatedVisibility(
                visible = scrollHandleVisible,
                enter = fadeIn(),
                exit = fadeOut(),
            ) {
                val maxHandleY = (listHeight - with(density) { 48.dp.toPx() }).coerceAtLeast(0f)
                LaunchedEffect(previewOffset, totalStationCount, maxHandleY, handleDragging) {
                    if (!handleDragging && totalStationCount > 1) {
                        scrollHandleY =
                            (previewOffset.coerceIn(0, totalStationCount - 1).toFloat() /
                                (totalStationCount - 1)) * maxHandleY
                    }
                }
                Surface(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .offset(
                            x = 6.dp,
                            y = with(density) {
                                scrollHandleY.coerceIn(0f, maxHandleY).toDp()
                            },
                        )
                        .size(48.dp)
                        .pointerInput(visibleStations.size, listHeight) {
                            detectVerticalDragGestures(
                                onDragStart = {
                                    handleDragging = true
                                    handleRevealedByUser = true
                                    scrollHandleVisible = true
                                    previewOffset = loadedOffset + listState.firstVisibleItemIndex
                                },
                                onDragEnd = {
                                    handleDragging = false
                                    onSeekOffset(previewOffset)
                                },
                                onDragCancel = {
                                    handleDragging = false
                                    previewOffset = loadedOffset
                                },
                                onVerticalDrag = { change, dragAmount ->
                                    change.consume()
                                    scrollHandleY = (scrollHandleY + dragAmount)
                                        .coerceIn(0f, maxHandleY)
                                    val fraction = if (maxHandleY > 0f) {
                                        scrollHandleY / maxHandleY
                                    } else {
                                        0f
                                    }
                                    previewOffset =
                                        (fraction * (totalStationCount.coerceAtLeast(1) - 1))
                                            .toInt()
                                            .coerceIn(0, (totalStationCount - 1).coerceAtLeast(0))
                                },
                            )
                        },
                    shape = RoundedCornerShape(24.dp),
                    tonalElevation = 6.dp,
                    shadowElevation = 4.dp,
                    color = MaterialTheme.colorScheme.primaryContainer,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            Icons.Filled.KeyboardArrowUp,
                            contentDescription = null,
                            modifier = Modifier.size(12.dp),
                        )
                        Text(
                            "${previewOffset + 1}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                        Icon(
                            Icons.Filled.KeyboardArrowDown,
                            contentDescription = null,
                            modifier = Modifier.size(12.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AlphabetRail(
    modifier: Modifier = Modifier,
    currentLetter: Char?,
    availableLetters: Set<Char>,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    onLetterSelected: (Char) -> Unit,
) {
    val railWidth by animateDpAsState(
        targetValue = if (expanded) 44.dp else 28.dp,
        label = "alphabetRailWidth",
    )
    val labelSize by animateFloatAsState(
        targetValue = if (expanded) 14f else 9f,
        label = "alphabetRailLabelSize",
    )

    Column(
        modifier = modifier
            .fillMaxHeight()
            .width(railWidth)
            .padding(vertical = 4.dp)
            .background(
                if (expanded) {
                    MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.96f)
                } else {
                    MaterialTheme.colorScheme.surface.copy(alpha = 0f)
                },
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        ALPHABET.forEach { letter ->
            val enabled = letter in availableLetters
            val emphasized = letter == currentLetter
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clickable(enabled = enabled) {
                        onExpandedChange(true)
                        onLetterSelected(letter)
                    },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = letter.toString(),
                    fontSize = labelSize.sp,
                    style = MaterialTheme.typography.labelSmall,
                    color = when {
                        emphasized -> MaterialTheme.colorScheme.primary
                        enabled -> MaterialTheme.colorScheme.onSurfaceVariant
                        else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f)
                    },
                    fontWeight = if (emphasized) {
                        androidx.compose.ui.text.font.FontWeight.Bold
                    } else {
                        androidx.compose.ui.text.font.FontWeight.Normal
                    },
                    maxLines = 1,
                )
            }
        }
    }
}

private fun String.stationInitial(): Char =
    normalizeStationName(this)
        .firstOrNull()
        ?.uppercaseChar()
        ?.takeIf { it in 'A'..'Z' } ?: '#'

private val ALPHABET = listOf('#') + ('A'..'Z')

private fun Int.dpToPx(density: androidx.compose.ui.unit.Density): Float =
    with(density) { this@dpToPx.dp.toPx() }

@Composable
private fun StationRow(
    station: Station,
    onPlay: () -> Unit,
    onToggleFavorite: () -> Unit,
    onOpenDetails: () -> Unit,
    showPlayCount: Boolean,
    isCurrent: Boolean,
    playbackStatus: PlaybackStatus,
) {
    var showOptions by remember { mutableStateOf(false) }
    var menuAnchor by remember { mutableStateOf(IntOffset.Zero) }
    var rowOrigin by remember { mutableStateOf(Offset.Zero) }

    Box {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .playingBackground(
                    isCurrent = isCurrent && station.isAvailable,
                    playbackStatus = playbackStatus,
                )
                .graphicsLayer(alpha = if (station.isAvailable) 1f else 0.42f)
                .pointerInput(onPlay, onOpenDetails) {
                    detectTapGestures(
                        onTap = { if (station.isAvailable) onPlay() },
                        onDoubleTap = { onOpenDetails() },
                        onLongPress = { position ->
                            menuAnchor = IntOffset(
                                (rowOrigin.x + position.x).toInt(),
                                (rowOrigin.y + position.y).toInt(),
                            )
                            showOptions = true
                        },
                    )
                }
                .onGloballyPositioned { coordinates ->
                    rowOrigin = coordinates.positionInWindow()
                }
                .padding(start = 16.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StationThumbnail(station)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = station.name,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    text = stationDetails(station, showPlayCount),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(
                onClick = onToggleFavorite,
                modifier = Modifier.size(40.dp),
            ) {
                Icon(
                    imageVector = if (station.isFavorite) Icons.Filled.Favorite
                    else Icons.Filled.FavoriteBorder,
                    contentDescription = if (station.isFavorite) {
                        stringResource(R.string.remove_favorite, station.name)
                    } else {
                        stringResource(R.string.add_favorite, station.name)
                    },
                    tint = if (station.isFavorite) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (showOptions) {
            Popup(
                popupPositionProvider = StationMenuPositionProvider(menuAnchor),
                properties = PopupProperties(focusable = true),
                onDismissRequest = { showOptions = false },
            ) {
                Surface(
                    shape = MenuDefaults.shape,
                    tonalElevation = MenuDefaults.TonalElevation,
                    shadowElevation = MenuDefaults.ShadowElevation,
                    modifier = Modifier.width(240.dp),
                ) {
                    Column {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.play)) },
                            leadingIcon = { Icon(Icons.Filled.PlayArrow, null) },
                            enabled = station.isAvailable,
                            onClick = {
                                showOptions = false
                                onPlay()
                            },
                        )
                        DropdownMenuItem(
                            text = {
                                Text(
                                    stringResource(
                                        if (station.isFavorite) R.string.remove_from_favorites
                                        else R.string.add_to_favorites,
                                    ),
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    if (station.isFavorite) Icons.Filled.Favorite
                                    else Icons.Filled.FavoriteBorder,
                                    null,
                                )
                            },
                            onClick = {
                                showOptions = false
                                onToggleFavorite()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.station_details)) },
                            leadingIcon = { Icon(Icons.Filled.Info, null) },
                            onClick = {
                                showOptions = false
                                onOpenDetails()
                            },
                        )
                    }
                }
            }
        }
    }
}

private class StationMenuPositionProvider(
    private val anchor: IntOffset,
) : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: androidx.compose.ui.unit.IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize,
    ): IntOffset {
        val margin = 16
        val x = anchor.x.coerceIn(
            margin,
            (windowSize.width - popupContentSize.width - margin).coerceAtLeast(margin),
        )
        val belowY = anchor.y + margin
        val y = if (belowY + popupContentSize.height <= windowSize.height - margin) {
            belowY
        } else {
            anchor.y - popupContentSize.height - margin
        }.coerceIn(
            margin,
            (windowSize.height - popupContentSize.height - margin).coerceAtLeast(margin),
        )
        return IntOffset(x, y)
    }
}

@Composable
private fun Modifier.playingBackground(
    isCurrent: Boolean,
    playbackStatus: PlaybackStatus,
): Modifier {
    if (!isCurrent) return this
    if (playbackStatus !in setOf(
            PlaybackStatus.Loading,
            PlaybackStatus.Buffering,
            PlaybackStatus.Reconnecting,
        )
    ) {
        return background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f))
    }

    val transition = rememberInfiniteTransition(label = "playingStation")
    val shift by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1_800),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "playingStationShift",
    )
    return background(
        Brush.linearGradient(
            colors = listOf(
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.22f),
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.68f),
                MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.28f),
            ),
            start = Offset(x = 320f * shift, y = 0f),
            end = Offset(x = 1_200f + 400f * shift, y = 0f),
        ),
    )
}

@Composable
private fun StationThumbnail(station: Station) {
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Filled.Radio,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(22.dp),
        )
        if (!station.faviconUrl.isNullOrBlank()) {
            AsyncImage(
                model = station.faviconUrl,
                contentDescription = stringResource(R.string.station_artwork, station.name),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Composable
private fun stationDetails(station: Station, showPlayCount: Boolean): String {
    val location = station.country.ifBlank { station.countryCode }
    return if (showPlayCount) {
        stringResource(R.string.play_count_and_country, station.playCount, location)
    } else {
        listOf(
            location,
            station.language.takeIf(String::isNotBlank),
            station.tags.firstOrNull(),
            station.codec,
            station.bitrateKbps?.let { "$it kbps" },
        )
            .filterNotNull()
            .filter(String::isNotBlank)
            .joinToString(" · ")
    }
}
