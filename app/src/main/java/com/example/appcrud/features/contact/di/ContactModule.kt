package com.example.appcrud.features.contact.di

import com.example.appcrud.features.contact.data.ContactApi
import com.example.appcrud.features.contact.data.ContactRepositoryImpl
import com.example.appcrud.features.contact.domain.repository.ContactRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import retrofit2.Retrofit
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class ContactModule {
    @Binds
    @Singleton
    abstract fun bindContactRepository(impl: ContactRepositoryImpl): ContactRepository

    companion object {
        @Provides
        @Singleton
        fun provideContactApi(retrofit: Retrofit): ContactApi = retrofit.create(ContactApi::class.java)
    }
}
