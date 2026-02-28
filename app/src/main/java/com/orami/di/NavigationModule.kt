package com.orami.di

import com.orami.data.navigation.IntentNavigationLauncher
import com.orami.domain.repository.NavigationLauncher
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/**
 * Module DI pour le lancement de navigation.
 *
 * V1 : [IntentNavigationLauncher] — Intent google.navigation: + fallback web
 */
@Module
@InstallIn(SingletonComponent::class)
abstract class NavigationModule {

    @Binds
    @Singleton
    abstract fun bindNavigationLauncher(impl: IntentNavigationLauncher): NavigationLauncher
}

