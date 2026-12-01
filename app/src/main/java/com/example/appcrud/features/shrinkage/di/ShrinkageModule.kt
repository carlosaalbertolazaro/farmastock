package com.example.appcrud.features.shrinkage.di

import com.example.appcrud.features.shrinkage.data.ShrinkageApi
import com.example.appcrud.features.shrinkage.data.ShrinkageRepositoryImpl
import com.example.appcrud.features.shrinkage.domain.repository.ShrinkageRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import retrofit2.Retrofit
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class ShrinkageModule {
    @Binds
    @Singleton
    abstract fun bindShrinkageRepository(impl: ShrinkageRepositoryImpl): ShrinkageRepository

    companion object {
        @Provides
        @Singleton
        fun provideShrinkageApi(retrofit: Retrofit): ShrinkageApi =
            retrofit.create(ShrinkageApi::class.java)
    }
}
