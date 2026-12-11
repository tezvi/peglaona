package com.peglaona.radio.ui

import android.Manifest
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.peglaona.radio.R
import com.peglaona.radio.ui.browse.BrowseScreen
import com.peglaona.radio.ui.collections.FavoritesScreen
import com.peglaona.radio.ui.collections.HistoryScreen
import com.peglaona.radio.ui.player.MiniPlayer
import com.peglaona.radio.ui.player.NowPlayingScreen
import com.peglaona.radio.ui.player.PlayerViewModel
import com.peglaona.radio.ui.settings.SettingsScreen
import com.peglaona.radio.ui.settings.AppSettingsViewModel
import com.peglaona.radio.ui.settings.SoundSettingsScreen
import com.peglaona.radio.ui.theme.PeglaonaTheme
import com.peglaona.radio.ui.details.StationDetailsScreen
import com.peglaona.radio.ui.sync.SyncProgressScreen
import com.peglaona.radio.data.local.CatalogSyncStatus

@Composable
fun PeglaonaApp(
    openNowPlaying: Boolean = false,
    openSettings: Boolean = false,
    onNowPlayingOpened: () -> Unit = {},
    onSettingsOpened: () -> Unit = {},
) {
    val appSettingsViewModel: AppSettingsViewModel = hiltViewModel()
    val appSettings by appSettingsViewModel.settings.collectAsStateWithLifecycle()
    val latestSync by appSettingsViewModel.latestSync.collectAsStateWithLifecycle()
    PeglaonaTheme(themeMode = appSettings.themeMode) {
        val navController = rememberNavController()
        val backStackEntry by navController.currentBackStackEntryAsState()
        val currentDestination = backStackEntry?.destination
        val snackbarHostState = remember { SnackbarHostState() }
        val playerViewModel: PlayerViewModel = hiltViewModel()
        val playbackState by playerViewModel.state.collectAsStateWithLifecycle()
        val isSyncing = latestSync?.status in setOf(
            CatalogSyncStatus.Queued.name,
            CatalogSyncStatus.Running.name,
        )
        val initialDestination = AppDestination.entries
            .firstOrNull { it.route == appSettingsViewModel.initialRoute }
            ?: AppDestination.Browse
        val openStationDetails: (String) -> Unit = { stationId ->
            navController.navigate("$STATION_DETAILS_PREFIX${Uri.encode(stationId)}") {
                launchSingleTop = true
            }
        }

        LaunchedEffect(openNowPlaying, playbackState.station?.id) {
            if (openNowPlaying) {
                playbackState.station?.id?.let { stationId ->
                    openStationDetails(stationId)
                    onNowPlayingOpened()
                }
            }
        }

        LaunchedEffect(openSettings) {
            if (openSettings) {
                navController.navigate(AppDestination.Settings.route) {
                    popUpTo(navController.graph.startDestinationId) { saveState = true }
                    launchSingleTop = true
                    restoreState = true
                }
                onSettingsOpened()
            }
        }

        LaunchedEffect(currentDestination?.route) {
            val route = currentDestination?.route
            if (route != null && AppDestination.entries.any { it.route == route }) {
                appSettingsViewModel.rememberRoute(route)
            }
        }

        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (currentDestination?.route !in setOf(SyncProgressRoute) &&
                    currentDestination?.route?.startsWith(STATION_DETAILS_PREFIX) != true
                ) NavigationBar {
                    AppDestination.entries.forEach { destination ->
                        NavigationBarItem(
                            selected = currentDestination.isOnRoute(destination.route),
                            onClick = {
                                appSettingsViewModel.rememberRoute(destination.route)
                                navController.navigate(destination.route) {
                                    popUpTo(navController.graph.startDestinationId) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = {
                                Icon(
                                    imageVector = destination.icon,
                                    contentDescription = null,
                                )
                            },
                            label = { Text(stringResource(destination.labelRes)) },
                        )
                    }
                }
            },
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (isSyncing && currentDestination?.route != SyncProgressRoute) {
                    SyncTopSweep(
                        onClick = {
                            navController.navigate(SyncProgressRoute) {
                                launchSingleTop = true
                            }
                        },
                    )
                }
                NavHost(
                    navController = navController,
                    startDestination = initialDestination.route,
                    modifier = Modifier.weight(1f),
                ) {
                    composable(AppDestination.Browse.route) {
                        BrowseScreen(
                            snackbarHostState,
                            openStationDetails,
                        )
                    }
                    composable(AppDestination.Favorites.route) {
                        FavoritesScreen(snackbarHostState, openStationDetails)
                    }
                    composable(AppDestination.MostPlayed.route) {
                        HistoryScreen(snackbarHostState, openStationDetails)
                    }
                    composable(AppDestination.Settings.route) {
                        SettingsScreen(
                            onOpenSyncProgress = {
                                navController.navigate(SyncProgressRoute) {
                                    launchSingleTop = true
                                }
                            },
                            onOpenSoundSettings = {
                                navController.navigate(SoundSettingsRoute) {
                                    launchSingleTop = true
                                }
                            },
                        )
                    }
                    composable(NowPlayingRoute) {
                        NowPlayingScreen()
                    }
                    composable(
                        route = StationDetailsRoute,
                        arguments = listOf(navArgument(STATION_ID_ARGUMENT) {
                            type = NavType.StringType
                        }),
                    ) {
                        StationDetailsScreen(
                            onBack = navController::popBackStack,
                            snackbarHostState = snackbarHostState,
                        )
                    }
                    composable(SyncProgressRoute) {
                        SyncProgressScreen(onBack = navController::popBackStack)
                    }
                    composable(SoundSettingsRoute) {
                        SoundSettingsScreen(onBack = navController::popBackStack)
                    }
                }

                NotificationPermissionPrompt()
                if (currentDestination?.route?.startsWith(STATION_DETAILS_PREFIX) != true) {
                    MiniPlayer(
                        viewModel = playerViewModel,
                        onOpen = {
                            playerViewModel.state.value.station?.id?.let(openStationDetails)
                        },
                    )
                }
            }

        }
    }
}

private const val STATION_DETAILS_PREFIX = "station_details/"
private const val STATION_ID_ARGUMENT = "stationId"
private const val StationDetailsRoute = "$STATION_DETAILS_PREFIX{$STATION_ID_ARGUMENT}"
private const val SyncProgressRoute = "sync_progress"
private const val SoundSettingsRoute = "sound_settings"

@Composable
private fun SyncTopSweep(onClick: () -> Unit) {
    val progress by rememberInfiniteTransition(label = "syncTopSweep")
        .animateFloat(
            initialValue = -1f,
            targetValue = 2f,
            animationSpec = infiniteRepeatable(
                animation = tween(1_400, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "syncTopSweepProgress",
        )
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(3.dp)
            .pointerInput(onClick) {
                detectTapGestures { onClick() }
            }
            .background(
                Brush.horizontalGradient(
                    0f to MaterialTheme.colorScheme.primary.copy(alpha = 0f),
                    progress.coerceIn(0f, 1f) to MaterialTheme.colorScheme.primary,
                    (progress + 0.2f).coerceIn(0f, 1f) to
                        MaterialTheme.colorScheme.primary.copy(alpha = 0f),
                ),
            ),
    )
}

@Composable
private fun NotificationPermissionPrompt() {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
    val context = LocalContext.current
    var granted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == android.content.pm.PackageManager.PERMISSION_GRANTED,
        )
    }
    var dismissed by remember { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { isGranted -> granted = isGranted }

    if (!granted && !dismissed) {
        Card(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        ) {
            Column(Modifier.padding(12.dp)) {
                Text(
                    stringResource(R.string.notification_permission_title),
                    style = MaterialTheme.typography.titleSmall,
                )
                Text(
                    stringResource(R.string.notification_permission_message),
                    style = MaterialTheme.typography.bodySmall,
                )
                TextButton(onClick = { launcher.launch(Manifest.permission.POST_NOTIFICATIONS) }) {
                    Text(stringResource(R.string.enable_notifications))
                }
                TextButton(onClick = { dismissed = true }) {
                    Text(stringResource(R.string.not_now))
                }
            }
        }
    }
}

private fun NavDestination?.isOnRoute(route: String): Boolean =
    this?.hierarchy?.any { it.route == route } == true

private const val NowPlayingRoute = "now_playing"

private enum class AppDestination(
    val route: String,
    @StringRes val labelRes: Int,
    val icon: ImageVector,
) {
    Browse("browse", R.string.browse, Icons.Filled.Radio),
    Favorites("favorites", R.string.favorites, Icons.Filled.Favorite),
    MostPlayed("history", R.string.history, Icons.Filled.History),
    Settings("settings", R.string.settings, Icons.Filled.Settings),
}
