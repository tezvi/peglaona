package com.peglaona.radio.ui.sync

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.peglaona.radio.R
import com.peglaona.radio.data.local.CatalogSyncStatus
import java.text.NumberFormat

@Composable
fun SyncProgressScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SyncProgressViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val job = state.job
    val total = state.providers.sumOf { it.targetStations }.coerceAtLeast(1)
    val processed = state.providers.sumOf { it.processedStations }
    val progress = (processed.toFloat() / total).coerceIn(0f, 1f)
    val running = job?.status in setOf(
        CatalogSyncStatus.Queued.name,
        CatalogSyncStatus.Running.name,
    )

    Column(modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.back),
                )
            }
            Text(
                stringResource(R.string.catalog_sync_progress),
                style = MaterialTheme.typography.titleLarge,
            )
        }
        if (job == null) {
            Text(
                stringResource(R.string.no_catalog_sync),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                textAlign = TextAlign.Center,
            )
            return
        }

        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Card(Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (running) CircularProgressIndicator(modifier = Modifier.padding(end = 12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                job.status,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Clip,
                            )
                            Text(
                                if (running) "${(progress * 100).toInt()}%" else
                                    stringResource(R.string.sync_finished),
                                style = MaterialTheme.typography.displaySmall,
                            )
                        }
                    }
                    if (progress > 0f) {
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    } else {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                    Text(
                        stringResource(
                            R.string.sync_total_progress,
                            job.processedStations.formatNumber(),
                            total.formatNumber(),
                        ),
                        style = MaterialTheme.typography.bodyLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    job.currentStation?.let {
                        Text(
                            stringResource(R.string.current_station, it),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }

            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(20.dp)) {
                    SyncStat(R.string.sync_added, job.addedStations)
                    SyncStat(R.string.sync_updated, job.updatedStations)
                    SyncStat(R.string.sync_deleted, job.deletedStations)
                    SyncStat(R.string.sync_merged, job.mergedStations)
                    SyncStat(R.string.sync_failed_registries, job.failedProviders)
                }
            }

            state.providers.forEach { provider ->
                Card(Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row {
                            Text(
                                provider.provider.take(24),
                                modifier = Modifier.weight(1f),
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                provider.status.take(10),
                                maxLines = 1,
                                overflow = TextOverflow.Clip,
                            )
                        }
                        val providerProgress =
                            (provider.processedStations.toFloat() /
                                provider.targetStations.coerceAtLeast(1)).coerceIn(0f, 1f)
                        if (providerProgress > 0f) {
                            LinearProgressIndicator(
                                progress = { providerProgress },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        } else {
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        }
                        Text(
                            stringResource(
                                R.string.sync_provider_progress,
                                provider.processedStations.formatCompact(),
                                provider.targetStations.formatCompact(),
                                (providerProgress * 100).toInt(),
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        provider.currentStation?.let {
                            Text(
                                stringResource(R.string.current_station, it),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        provider.errorMessage?.let {
                            Text(
                                it.take(180),
                                color = MaterialTheme.colorScheme.error,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            if (running) {
                Button(onClick = viewModel::cancel, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.cancel_sync))
                }
            }
            job.errorMessage?.let {
                Text(
                    it.take(240),
                    color = MaterialTheme.colorScheme.error,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun SyncStat(label: Int, value: Int) {
    Row(Modifier
        .fillMaxWidth()
        .padding(vertical = 4.dp)) {
        Text(stringResource(label), Modifier.weight(1f))
        Text(
            value.formatCompact(),
            style = MaterialTheme.typography.titleMedium,
            maxLines = 1,
            overflow = TextOverflow.Clip,
        )
    }

    HorizontalDivider()
}

private fun Int.formatNumber(): String = NumberFormat.getIntegerInstance().format(this)

private fun Int.formatCompact(): String = when {
    this < 10_000 -> formatNumber()
    this < 1_000_000 -> "${this / 1_000}k"
    else -> "${this / 1_000_000}m"
}
