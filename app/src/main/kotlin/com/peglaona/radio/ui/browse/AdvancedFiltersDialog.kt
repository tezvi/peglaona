package com.peglaona.radio.ui.browse

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.peglaona.radio.R
import com.peglaona.radio.domain.model.HlsMode
import com.peglaona.radio.domain.model.StationFilter
import com.peglaona.radio.domain.model.StationSort

@Composable
fun AdvancedFiltersDialog(
    current: StationFilter,
    states: List<String>,
    languages: List<String>,
    codecs: List<String>,
    onApply: (StationFilter) -> Unit,
    onDismiss: () -> Unit,
) {
    var draft by remember(current) { mutableStateOf(current) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.advanced_filters)) },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 520.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                SelectField(
                    label = stringResource(R.string.region),
                    selected = draft.states,
                    values = states,
                    onSelect = { draft = draft.copy(states = it) },
                )
                SelectField(
                    label = stringResource(R.string.language),
                    selected = draft.languages,
                    values = languages,
                    onSelect = { draft = draft.copy(languages = it) },
                )
                SelectField(
                    label = stringResource(R.string.codec),
                    selected = draft.codecs,
                    values = codecs,
                    onSelect = { draft = draft.copy(codecs = it) },
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NumberField(
                        value = draft.minBitrateKbps,
                        label = stringResource(R.string.min_kbps),
                        modifier = Modifier.weight(1f),
                        onValue = { draft = draft.copy(minBitrateKbps = it) },
                    )
                    NumberField(
                        value = draft.maxBitrateKbps,
                        label = stringResource(R.string.max_kbps),
                        modifier = Modifier.weight(1f),
                        onValue = { draft = draft.copy(maxBitrateKbps = it) },
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NumberField(
                        value = draft.minVotes?.toInt(),
                        label = stringResource(R.string.min_votes),
                        modifier = Modifier.weight(1f),
                        onValue = { draft = draft.copy(minVotes = it?.toLong()) },
                    )
                    NumberField(
                        value = draft.minClicks?.toInt(),
                        label = stringResource(R.string.min_clicks),
                        modifier = Modifier.weight(1f),
                        onValue = { draft = draft.copy(minClicks = it?.toLong()) },
                    )
                }
                Text(stringResource(R.string.stream_type))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    HlsMode.entries.forEach { mode ->
                        FilterChip(
                            selected = draft.hlsMode == mode,
                            onClick = { draft = draft.copy(hlsMode = mode) },
                            label = {
                                Text(
                                    stringResource(
                                        when (mode) {
                                            HlsMode.Any -> R.string.all
                                            HlsMode.Hls -> R.string.hls
                                            HlsMode.Progressive -> R.string.progressive
                                        },
                                    ),
                                )
                            },
                        )
                    }
                }
                SettingToggle(
                    label = stringResource(R.string.working_streams_only),
                    checked = draft.onlyHealthy,
                    onChange = { draft = draft.copy(onlyHealthy = it) },
                )
                SettingToggle(
                    label = stringResource(R.string.https_only),
                    checked = draft.httpsOnly,
                    onChange = { draft = draft.copy(httpsOnly = it) },
                )
                SettingToggle(
                    label = stringResource(R.string.with_artwork),
                    checked = draft.hasArtwork,
                    onChange = { draft = draft.copy(hasArtwork = it) },
                )
                SettingToggle(
                    label = stringResource(R.string.with_homepage),
                    checked = draft.hasHomepage,
                    onChange = { draft = draft.copy(hasHomepage = it) },
                )
                SettingToggle(
                    label = stringResource(R.string.with_coordinates),
                    checked = draft.hasGeoInfo,
                    onChange = { draft = draft.copy(hasGeoInfo = it) },
                )
                SettingToggle(
                    label = stringResource(R.string.no_ssl_errors),
                    checked = draft.excludeSslErrors,
                    onChange = { draft = draft.copy(excludeSslErrors = it) },
                )
                Text(stringResource(R.string.sort_by))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StationSort.entries.chunked(3).forEach { group ->
                        Column(Modifier.weight(1f)) {
                            group.forEach { sort ->
                                FilterChip(
                                    selected = draft.sort == sort,
                                    onClick = { draft = draft.copy(sort = sort) },
                                    label = { Text(sortLabel(sort)) },
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onApply(draft) }) {
                Text(stringResource(R.string.apply))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(android.R.string.cancel))
            }
        },
    )
}

@Composable
private fun SelectField(
    label: String,
    selected: List<String>,
    values: List<String>,
    onSelect: (List<String>) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(onClick = { expanded = true }, modifier = Modifier.fillMaxWidth()) {
            Text(
                when (selected.size) {
                    0 -> "$label: ${stringResource(R.string.all)}"
                    1 -> "$label: ${selected.single()}"
                    else -> "$label: ${selected.first()} +${selected.size - 1}"
                },
            )
        }
        if (expanded) {
            MultiSelectDialog(
                title = label,
                values = values,
                selectedValues = selected,
                onApply = {
                    onSelect(it)
                    expanded = false
                },
                onDismiss = { expanded = false },
            )
        }
    }
}

@Composable
private fun MultiSelectDialog(
    title: String,
    values: List<String>,
    selectedValues: List<String>,
    onApply: (List<String>) -> Unit,
    onDismiss: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    var selected by remember(selectedValues) { mutableStateOf(selectedValues.toSet()) }
    val filteredValues = remember(values, query) {
        values.filter { it.contains(query, ignoreCase = true) }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = { Text(stringResource(R.string.search)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                LazyColumn(modifier = Modifier.heightIn(max = 360.dp)) {
                    items(filteredValues, key = { it }) { value ->
                        val isSelected = value in selected
                        ListItem(
                            headlineContent = { Text(value) },
                            leadingContent = {
                                Checkbox(
                                    checked = isSelected,
                                    onCheckedChange = {
                                        selected =
                                            if (isSelected) selected - value else selected + value
                                    },
                                )
                            },
                            colors = ListItemDefaults.colors(
                                containerColor = androidx.compose.ui.graphics.Color.Transparent,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 40.dp, max = 44.dp)
                                .clickable {
                                    selected =
                                        if (isSelected) selected - value else selected + value
                                },
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onApply(values.filter(selected::contains)) }) {
                Text(stringResource(R.string.apply))
            }
        },
        dismissButton = {
            TextButton(onClick = { selected = emptySet() }) {
                Text(stringResource(R.string.clear_filters))
            }
        },
    )
}

@Composable
private fun NumberField(
    value: Int?,
    label: String,
    modifier: Modifier,
    onValue: (Int?) -> Unit,
) {
    OutlinedTextField(
        value = value?.toString().orEmpty(),
        onValueChange = { text ->
            onValue(text.takeIf(String::isNotBlank)?.toIntOrNull()?.coerceAtLeast(0))
        },
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = modifier,
    )
}

@Composable
private fun SettingToggle(
    label: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun sortLabel(sort: StationSort): String = stringResource(
    when (sort) {
        StationSort.Popular -> R.string.sort_popular
        StationSort.Votes -> R.string.sort_votes
        StationSort.Trending -> R.string.sort_trending
        StationSort.Quality -> R.string.sort_quality
        StationSort.RecentCheck -> R.string.sort_recent
        StationSort.Name -> R.string.sort_name
    },
)
