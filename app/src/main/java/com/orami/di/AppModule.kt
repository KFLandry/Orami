package com.orami.di

import com.orami.domain.model.UserPreferences
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/**
 * Module DI principal de l'application.
 * Fournit les dépendances globales : Context applicatif,
 * dispatchers coroutines, configurations partagées.
 */
@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun provideUserPreferences(): UserPreferences = UserPreferences()
}
