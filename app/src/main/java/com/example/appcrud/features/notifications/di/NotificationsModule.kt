package com.example.appcrud.features.notifications.di

import com.example.appcrud.features.notifications.data.DeviceRepositoryImpl
import com.example.appcrud.features.notifications.data.FirebaseDeviceTokenProvider
import com.example.appcrud.features.notifications.data.NotificationApi
import com.example.appcrud.features.notifications.domain.repository.DeviceRepository
import com.example.appcrud.features.notifications.domain.repository.DeviceTokenProvider
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import retrofit2.Retrofit
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class NotificationsModule {
    @Binds
    @Singleton
    abstract fun bindDeviceRepository(impl: DeviceRepositoryImpl): DeviceRepository

    @Binds
    @Singleton
    abstract fun bindDeviceTokenProvider(
        impl: FirebaseDeviceTokenProvider,
    ): DeviceTokenProvider

    companion object {
        @Provides
        @Singleton
        fun provideNotificationApi(retrofit: Retrofit): NotificationApi =
            retrofit.create(NotificationApi::class.java)
    }
}
