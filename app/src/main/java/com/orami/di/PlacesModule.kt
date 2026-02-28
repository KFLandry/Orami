package com.orami.di

import android.content.Context
import com.google.android.libraries.places.api.Places
import com.google.android.libraries.places.api.net.PlacesClient
import com.orami.data.places.GooglePlacesRepository
import com.orami.domain.repository.PlacesRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/**
 * Module DI pour la couche Places.
 *
 * Fournit :
 * - [PlacesClient]       → initialisé une seule fois avec la clé du Manifest
 * - [PlacesRepository]   → bindé sur [GooglePlacesRepository]
 */
@Module
@InstallIn(SingletonComponent::class)
abstract class PlacesModule {

    @Binds
    @Singleton
    abstract fun bindPlacesRepository(impl: GooglePlacesRepository): PlacesRepository

    companion object {

        @Provides
        @Singleton
        fun providePlacesClient(@ApplicationContext context: Context): PlacesClient {
            if (!Places.isInitialized()) {
                Places.initializeWithNewPlacesApiEnabled(context,
                    // La clé est lue depuis le Manifest (meta-data PLACES_API_KEY)
                    context.packageManager
                        .getApplicationInfo(context.packageName,
                            android.content.pm.PackageManager.GET_META_DATA)
                        .metaData
                        ?.getString("com.google.android.geo.API_KEY") ?: ""
                )
            }
            return Places.createClient(context)
        }
    }
}

