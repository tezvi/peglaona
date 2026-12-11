package com.peglaona.radio.service.playback

import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class StreamMetadataStoreTest {
    @Test
    fun updatesAndClearsMetadata() {
        val store = StreamMetadataStore()

        store.update("station-1", "Song title")
        assertEquals(StreamMetadata("station-1", "Song title"), store.state.value)

        store.clear()
        assertNull(store.state.value)
    }

    @Test
    fun blankUpdateClearsMetadata() {
        val store = StreamMetadataStore()
        store.update("station-1", "Song title")

        store.update("station-1", " ")

        assertNull(store.state.value)
    }

    @Test
    @OptIn(ExperimentalCoroutinesApi::class)
    fun duplicateUpdatesDoNotEmit() = runTest {
        val store = StreamMetadataStore()
        val emissions = mutableListOf<StreamMetadata?>()
        val collector = launch {
            store.state.drop(1).collect(emissions::add)
        }
        runCurrent()

        store.update("station-1", "Song title")
        runCurrent()
        store.update("station-1", "Song title")
        runCurrent()

        assertEquals(listOf(StreamMetadata("station-1", "Song title")), emissions)
        collector.cancelAndJoin()
    }
}
