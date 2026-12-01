package com.example.appcrud.features.staff.di

import com.example.appcrud.features.staff.data.StaffApi
import com.example.appcrud.features.staff.data.StaffRepositoryImpl
import com.example.appcrud.features.staff.domain.repository.StaffRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import retrofit2.Retrofit
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class StaffModule {
    @Binds
    @Singleton
    abstract fun bindStaffRepository(impl: StaffRepositoryImpl): StaffRepository

    companion object {
        @Provides
        @Singleton
        fun provideStaffApi(retrofit: Retrofit): StaffApi = retrofit.create(StaffApi::class.java)
    }
}
