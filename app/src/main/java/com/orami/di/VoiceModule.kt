package com.orami.di

import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/**
 * Module DI pour la couche vocale (VoiceProcessor).
 * Les @Binds interface → implémentation seront ajoutés ici
 * Bindera l'interface VoiceProcessor → AndroidVoiceProcessor (V1)
 * puis → GeminiVoiceProcessor (V2) sans toucher aux UseCases.
*/
@InstallIn(SingletonComponent::class)
@Module
abstract class VoiceModule {
}
