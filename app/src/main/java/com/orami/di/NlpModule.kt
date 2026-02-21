package com.orami.di

import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/**
 * Module DI pour la couche NLP (NlpProcessor).
 * Bindera l'interface NlpProcessor → RegexNlpProcessor (V1)
 * puis → GeminiNlpProcessor (V2) sans toucher aux UseCases.
 */
@Module
@InstallIn(SingletonComponent::class)
abstract class NlpModule {
    // Les @Binds interface → implémentation seront ajoutés ici
}

