package com.peglaona.radio

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.disk.DiskCache
import dagger.hilt.android.HiltAndroidApp
import okio.Path.Companion.toOkioPath
import javax.inject.Inject

@HiltAndroidApp
class PeglaonaApplication :
    Application(),
    Configuration.Provider,
    SingletonImageLoader.Factory {
    @Inject
    lateinit var workerFactory: HiltWorkerFactory

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(workerFactory)
            .build()

    override fun newImageLoader(context: PlatformContext): ImageLoader =
        ImageLoader.Builder(context)
            .diskCache {
                DiskCache.Builder()
                    .directory(context.cacheDir.resolve(ARTWORK_CACHE_DIRECTORY).toOkioPath())
                    .maxSizeBytes(ARTWORK_CACHE_SIZE_BYTES)
                    .build()
            }
            .build()

    private companion object {
        const val ARTWORK_CACHE_DIRECTORY = "station_artwork"
        const val ARTWORK_CACHE_SIZE_BYTES = 25L * 1024 * 1024
    }
}
