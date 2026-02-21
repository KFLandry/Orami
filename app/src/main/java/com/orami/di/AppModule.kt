package com.orami.di

import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/**
 * Module DI principal de l'application.
 * Fournit les dépendances globales : Context applicatif,
 * dispatchers coroutines, configurations partagées.
 */
@Module
@InstallIn(SingletonComponent::class)
object AppModule {
    // Les @Provides seront ajoutés au fur et à mesure des implémentations
}

