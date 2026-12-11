package com.peglaona.radio.service.playback

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

data class StreamMetadata(
    val stationId: String,
    val title: String,
)

@Singleton
class StreamMetadataStore @Inject constructor() {
    private val mutableState = MutableStateFlow<StreamMetadata?>(null)
    val state: StateFlow<StreamMetadata?> = mutableState.asStateFlow()

    fun update(stationId: String, rawTitle: String?) {
        val title = StreamTitleSanitizer.sanitize(rawTitle)
        mutableState.value = if (title == null) null else StreamMetadata(stationId, title)
    }

    fun clear() {
        mutableState.value = null
    }
}
