package com.peglaona.radio.di

import android.content.Context
import androidx.room.Room
import com.peglaona.radio.data.local.PeglaonaDatabase
import com.peglaona.radio.data.local.MIGRATION_1_2
import com.peglaona.radio.data.local.MIGRATION_2_3
import com.peglaona.radio.data.local.MIGRATION_3_4
import com.peglaona.radio.data.local.MIGRATION_4_5
import com.peglaona.radio.data.local.MIGRATION_5_6
import com.peglaona.radio.data.repository.RoomStationRepository
import com.peglaona.radio.data.repository.RoomPersonalStationRepository
import com.peglaona.radio.domain.repository.PersonalStationRepository
import com.peglaona.radio.domain.repository.StationRepository
import com.peglaona.radio.data.settings.SharedPreferencesSettingsRepository
import com.peglaona.radio.domain.repository.SettingsRepository
import com.peglaona.radio.domain.catalog.CatalogProvider
import com.peglaona.radio.data.remote.iprd.IprdCatalogProvider
import com.peglaona.radio.data.remote.radiobrowser.RadioBrowserCatalogProvider
import com.peglaona.radio.domain.repository.CatalogSyncRepository
import com.peglaona.radio.data.catalog.RoomCatalogSyncRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class DataModule {
    @Binds
    @Singleton
    abstract fun bindStationRepository(repository: RoomStationRepository): StationRepository

    @Binds
    @Singleton
    abstract fun bindPersonalStationRepository(
        repository: RoomPersonalStationRepository,
    ): PersonalStationRepository

    @Binds
    @Singleton
    abstract fun bindSettingsRepository(
        repository: SharedPreferencesSettingsRepository,
    ): SettingsRepository

    @Binds
    @Singleton
    abstract fun bindCatalogSyncRepository(
        repository: RoomCatalogSyncRepository,
    ): CatalogSyncRepository

    companion object {
        @Provides
        @Singleton
        fun provideDatabase(@ApplicationContext context: Context): PeglaonaDatabase =
            Room.databaseBuilder(context, PeglaonaDatabase::class.java, "peglaona.db")
                .addMigrations(MIGRATION_1_2)
                .addMigrations(MIGRATION_2_3)
                .addMigrations(MIGRATION_3_4)
                .addMigrations(MIGRATION_4_5)
                .addMigrations(MIGRATION_5_6)
                .build()

        @Provides
        @Singleton
        fun provideCatalogProviders(
            radioBrowser: RadioBrowserCatalogProvider,
            iprd: IprdCatalogProvider,
        ): List<CatalogProvider> = listOf(radioBrowser, iprd)
    }
}
