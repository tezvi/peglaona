package com.peglaona.radio.ui.settings

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.peglaona.radio.BuildConfig
import com.peglaona.radio.R
import com.peglaona.radio.data.local.CatalogProviderSyncStatus
import com.peglaona.radio.domain.catalog.CatalogProviderId
import com.peglaona.radio.domain.model.ThemeMode
import java.time.LocalDate

@Composable
fun SettingsScreen(
    onOpenSyncProgress: () -> Unit,
    onOpenSoundSettings: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var providerLimitText by remember(state.settings.providerStationLimit) {
        mutableStateOf(state.settings.providerStationLimit.toString())
    }
    var radioBrowserUrl by remember(state.settings.radioBrowserBaseUrl) {
        mutableStateOf(state.settings.radioBrowserBaseUrl)
    }
    var pendingImport by remember { mutableStateOf<Uri?>(null) }
    var showAbout by remember { mutableStateOf(false) }
    var showBluetoothPermissionDenied by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val uriHandler = androidx.compose.ui.platform.LocalUriHandler.current
    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip"),
    ) { uri -> uri?.let(viewModel::export) }
    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri -> pendingImport = uri }
    val bluetoothPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            viewModel.setResumeOnBluetoothReconnect(true)
        } else {
            showBluetoothPermissionDenied = true
        }
    }
    val hasBluetoothPermission =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.BLUETOOTH_CONNECT,
            ) == PackageManager.PERMISSION_GRANTED
    LaunchedEffect(state.settings.resumeOnBluetoothReconnect, hasBluetoothPermission) {
        if (state.settings.resumeOnBluetoothReconnect && !hasBluetoothPermission) {
            viewModel.setResumeOnBluetoothReconnect(false)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(stringResource(R.string.settings), style = MaterialTheme.typography.headlineMedium)
        SettingsSection(R.string.registry_pooling)
        Text(
            stringResource(R.string.registry_pooling_description),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        SettingSwitch(
            title = stringResource(R.string.auto_refresh_catalog),
            description = stringResource(R.string.auto_refresh_catalog_description),
            checked = state.settings.autoRefreshCatalog,
            onCheckedChange = viewModel::setAutoRefresh,
        )
        SettingSwitch(
            title = stringResource(R.string.provider_radio_browser),
            description = stringResource(R.string.provider_radio_browser_description),
            checked = state.settings.radioBrowserEnabled,
            onCheckedChange = {
                viewModel.setProviderEnabled(CatalogProviderId.RadioBrowser, it)
            },
        )
        OutlinedTextField(
            value = radioBrowserUrl,
            onValueChange = {
                radioBrowserUrl = it
                viewModel.setRadioBrowserBaseUrl(it)
            },
            label = { Text(stringResource(R.string.radio_browser_url)) },
            supportingText = { Text(stringResource(R.string.radio_browser_url_hint)) },
            singleLine = true,
            trailingIcon = {
                IconButton(onClick = {
                    radioBrowserUrl =
                        com.peglaona.radio.domain.model.DEFAULT_RADIO_BROWSER_BASE_URL
                    viewModel.resetRadioBrowserBaseUrl()
                }) {
                    Icon(
                        Icons.Filled.RestartAlt,
                        contentDescription = stringResource(R.string.reset_radio_browser_url),
                    )
                }
            },
            modifier = Modifier.fillMaxWidth(),
        )
        SettingSwitch(
            title = stringResource(R.string.provider_iprd),
            description = stringResource(R.string.provider_iprd_description),
            checked = state.settings.iprdEnabled,
            onCheckedChange = {
                viewModel.setProviderEnabled(CatalogProviderId.Iprd, it)
            },
        )
        OutlinedTextField(
            value = providerLimitText,
            onValueChange = { text ->
                val digits = text.filter(Char::isDigit)
                providerLimitText = digits
                digits.toIntOrNull()
                    ?.takeIf { it >= 100 }
                    ?.let(viewModel::setProviderLimit)
            },
            label = { Text(stringResource(R.string.provider_limit_label)) },
            supportingText = { Text(stringResource(R.string.provider_limit_hint)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth(),
        )
        val syncRunning = state.isSyncing
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = {
                    if (syncRunning) {
                        onOpenSyncProgress()
                    } else {
                        viewModel.poolCatalogs()
                        onOpenSyncProgress()
                    }
                },
            ) {
                if (syncRunning) {
                    CircularProgressIndicator(
                        modifier = Modifier
                            .padding(end = 8.dp)
                            .then(Modifier.size(20.dp)),
                        strokeWidth = 2.dp,
                    )
                }
                Text(
                    if (syncRunning) {
                        stringResource(R.string.syncing_catalog)
                    } else {
                        stringResource(R.string.pool_catalogs_now)
                    },
                )
            }
            if (syncRunning) {
                OutlinedButton(onClick = viewModel::cancelPool) {
                    Text(stringResource(R.string.cancel))
                }
            }
        }
        if (syncRunning) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }
        state.latestSync?.let { job ->
            Text(
                stringResource(
                    R.string.sync_status,
                    job.status,
                    job.processedStations,
                    job.mergedStations,
                    job.failedProviders,
                ),
                style = MaterialTheme.typography.bodySmall,
            )
            job.errorMessage?.let {
                Text(it, color = MaterialTheme.colorScheme.error)
            }
            state.providerProgress.forEach { provider ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            providerDisplayName(provider.provider),
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Text(
                            stringResource(
                                R.string.provider_progress_count,
                                provider.processedStations,
                                provider.targetStations,
                                provider.status,
                            ),
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    val fraction =
                        if (provider.status == CatalogProviderSyncStatus.Succeeded.name) {
                            1f
                        } else {
                            (provider.processedStations.toFloat() /
                                provider.targetStations.coerceAtLeast(1)).coerceIn(0f, 1f)
                        }
                    if (fraction > 0f) {
                        LinearProgressIndicator(
                            progress = { fraction },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    } else {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                    provider.errorMessage?.let {
                        Text(
                            it,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }
        }

        HorizontalDivider()
        SettingsSection(R.string.appearance)
        Button(onClick = onOpenSoundSettings, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.sound_effects))
        }
        SettingSwitch(
            title = stringResource(R.string.resume_on_bluetooth_reconnect),
            description = stringResource(R.string.resume_on_bluetooth_reconnect_description),
            checked = state.settings.resumeOnBluetoothReconnect,
            onCheckedChange = { enabled ->
                if (
                    enabled &&
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                    !hasBluetoothPermission
                ) {
                    bluetoothPermissionLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT)
                } else {
                    viewModel.setResumeOnBluetoothReconnect(enabled)
                }
            },
        )
        SettingSwitch(
            title = stringResource(R.string.keep_screen_on),
            description = stringResource(R.string.keep_screen_on_description),
            checked = state.settings.keepScreenOn,
            onCheckedChange = viewModel::setKeepScreenOn,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ThemeMode.entries.forEach { themeMode ->
                FilterChip(
                    selected = state.settings.themeMode == themeMode,
                    onClick = { viewModel.setTheme(themeMode) },
                    label = {
                        Text(
                            stringResource(
                                when (themeMode) {
                                    ThemeMode.System -> R.string.theme_system
                                    ThemeMode.Light -> R.string.theme_light
                                    ThemeMode.Dark -> R.string.theme_dark
                                },
                            ),
                        )
                    },
                )
            }
        }

        HorizontalDivider()
        SettingsSection(R.string.backup_and_restore)
        Text(
            stringResource(R.string.backup_description),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = {
                    exportLauncher.launch("peglaona-backup-${LocalDate.now()}.zip")
                },
                enabled = !state.isWorking,
            ) {
                Text(stringResource(R.string.export_backup))
            }
            OutlinedButton(
                onClick = { importLauncher.launch(arrayOf("application/zip")) },
                enabled = !state.isWorking,
            ) {
                Text(stringResource(R.string.import_backup))
            }
        }
        if (state.isWorking) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(modifier = Modifier.padding(4.dp))
                Text(stringResource(R.string.working), modifier = Modifier.padding(start = 8.dp))
            }
        }
        state.message?.let { Text(it, modifier = Modifier.padding(top = 4.dp)) }

        HorizontalDivider()
        SettingsSection(R.string.privacy)
        Text(
            stringResource(R.string.privacy_description),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            stringResource(R.string.background_playback_description),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(12.dp))
        OutlinedButton(onClick = { showAbout = true }) {
            Text(stringResource(R.string.about))
        }
    }

    pendingImport?.let { uri ->
        AlertDialog(
            onDismissRequest = { pendingImport = null },
            title = { Text(stringResource(R.string.import_backup_title)) },
            text = { Text(stringResource(R.string.import_backup_message)) },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.import(uri)
                    pendingImport = null
                }) {
                    Text(stringResource(R.string.import_backup))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingImport = null }) {
                    Text(stringResource(android.R.string.cancel))
                }
            },
        )
    }

    if (showBluetoothPermissionDenied) {
        AlertDialog(
            onDismissRequest = { showBluetoothPermissionDenied = false },
            title = { Text(stringResource(R.string.bluetooth_permission_title)) },
            text = { Text(stringResource(R.string.bluetooth_permission_message)) },
            confirmButton = {
                TextButton(onClick = { showBluetoothPermissionDenied = false }) {
                    Text(stringResource(R.string.close))
                }
            },
        )
    }

    if (showAbout) {
        AlertDialog(
            onDismissRequest = { showAbout = false },
            title = { Text(stringResource(R.string.about_peglaona)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        stringResource(R.string.about_description),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Text(
                        stringResource(
                            R.string.app_version,
                            BuildConfig.VERSION_NAME,
                            BuildConfig.BUILD_TIMESTAMP,
                        ),
                        style = MaterialTheme.typography.bodySmall,
                    )
                    HorizontalDivider()
                    Text(
                        stringResource(R.string.about_author),
                        style = MaterialTheme.typography.titleSmall,
                    )
                    TextButton(
                        onClick = { uriHandler.openUri("https://github.com/tezvi") },
                    ) {
                        Text(stringResource(R.string.about_author_link))
                    }
                    Text(
                        stringResource(R.string.about_thanks),
                        style = MaterialTheme.typography.titleSmall,
                    )
                    Text(stringResource(R.string.about_radio_browser))
                    TextButton(
                        onClick = {
                            uriHandler.openUri("https://github.com/segler-alex/radiobrowser-api-rust")
                        },
                    ) {
                        Text(stringResource(R.string.about_radio_browser_link))
                    }
                    Text(stringResource(R.string.about_iprd))
                    TextButton(
                        onClick = { uriHandler.openUri("https://github.com/iprd-org/iprd") },
                    ) {
                        Text(stringResource(R.string.about_iprd_link))
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showAbout = false }) {
                    Text(stringResource(R.string.close))
                }
            },
        )
    }
}

@Composable
private fun SettingsSection(titleRes: Int) {
    Text(stringResource(titleRes), style = MaterialTheme.typography.titleMedium)
}

@Composable
private fun providerDisplayName(provider: String): String = when (provider) {
    CatalogProviderId.RadioBrowser.name -> stringResource(R.string.provider_radio_browser)
    CatalogProviderId.Iprd.name -> stringResource(R.string.provider_iprd)
    else -> provider
}

@Composable
private fun SettingSwitch(
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title)
            Text(
                description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
