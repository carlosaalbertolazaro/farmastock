package com.example.appcrud.features.fefo.di

import com.example.appcrud.features.fefo.data.FefoApi
import com.example.appcrud.features.fefo.data.FefoRepositoryImpl
import com.example.appcrud.features.fefo.domain.repository.FefoRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import retrofit2.Retrofit
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class FefoModule {
    @Binds
    @Singleton
    abstract fun bindFefoRepository(impl: FefoRepositoryImpl): FefoRepository

    companion object {
        @Provides
        @Singleton
        fun provideFefoApi(retrofit: Retrofit): FefoApi = retrofit.create(FefoApi::class.java)
    }
}
