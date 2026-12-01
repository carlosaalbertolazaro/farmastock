package com.example.appcrud.core.hardware.audio.di

import com.example.appcrud.core.hardware.audio.data.AudioRepositoryImpl
import com.example.appcrud.core.hardware.audio.domain.repository.AudioRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class AudioModule {
    @Binds
    @Singleton
    abstract fun bindAudioRepository(impl: AudioRepositoryImpl): AudioRepository
}
