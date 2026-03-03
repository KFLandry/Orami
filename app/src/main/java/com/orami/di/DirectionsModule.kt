package com.orami.di

import com.orami.data.directions.GoogleDirectionsRepository
import com.orami.domain.repository.DirectionsRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/**
 * Module DI pour le calcul d'itinéraires.
 *
 * V1 : [GoogleDirectionsRepository] — Google Directions API REST
 */
@Module
@InstallIn(SingletonComponent::class)
abstract class DirectionsModule {

    @Binds
    @Singleton
    abstract fun bindDirectionsRepository(impl: GoogleDirectionsRepository): DirectionsRepository
}
