package com.sargam.player.data.di

import com.sargam.player.data.remote.source.YouTubeMusicSource
import com.sargam.player.data.repository.CoverArtLookupRepositoryImpl
import com.sargam.player.data.repository.HomeRepositoryImpl
import com.sargam.player.data.repository.InstrumentRepositoryImpl
import com.sargam.player.data.repository.LyricsRepositoryImpl
import com.sargam.player.data.repository.MetadataRepositoryImpl
import com.sargam.player.data.repository.PlaylistRepositoryImpl
import com.sargam.player.data.repository.SettingsRepositoryImpl
import com.sargam.player.data.repository.SongRepositoryImpl
import com.sargam.player.domain.repository.CoverArtLookupRepository
import com.sargam.player.domain.repository.HomeRepository
import com.sargam.player.domain.repository.InstrumentRepository
import com.sargam.player.domain.repository.LyricsRepository
import com.sargam.player.domain.repository.MetadataRepository
import com.sargam.player.domain.repository.PlaylistRepository
import com.sargam.player.domain.repository.SettingsRepository
import com.sargam.player.domain.repository.SongRepository
import com.sargam.player.domain.source.MusicSource
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {

    @Binds
    @Singleton
    abstract fun bindSongRepository(
        impl: SongRepositoryImpl
    ): SongRepository

    @Binds
    @Singleton
    abstract fun bindPlaylistRepository(
        impl: PlaylistRepositoryImpl
    ): PlaylistRepository

    @Binds
    @Singleton
    abstract fun bindLyricsRepository(
        impl: LyricsRepositoryImpl
    ): LyricsRepository

    @Binds
    @Singleton
    abstract fun bindMetadataRepository(
        impl: MetadataRepositoryImpl
    ): MetadataRepository

    @Binds
    @Singleton
    abstract fun bindSettingsRepository(
        impl: SettingsRepositoryImpl
    ): SettingsRepository

    @Binds
    @Singleton
    abstract fun bindCoverArtLookupRepository(
        impl: CoverArtLookupRepositoryImpl
    ): CoverArtLookupRepository

    @Binds
    @Singleton
    abstract fun bindHomeRepository(
        impl: HomeRepositoryImpl
    ): HomeRepository

    @Binds
    @Singleton
    abstract fun bindMusicSource(
        impl: YouTubeMusicSource
    ): MusicSource

    @Binds
    @Singleton
    abstract fun bindInstrumentRepository(
        impl: InstrumentRepositoryImpl
    ): InstrumentRepository
}
