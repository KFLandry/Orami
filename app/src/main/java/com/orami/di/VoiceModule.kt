package com.orami.di

import com.orami.data.voice.AndroidVoiceProcessor
import com.orami.domain.repository.VoiceProcessor
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/**
 * Module DI pour la couche vocale (VoiceProcessor).
 * Binde l'interface VoiceProcessor → AndroidVoiceProcessor (V1)
 * puis → GeminiVoiceProcessor (V2) sans toucher aux UseCases.
 */
@Module
@InstallIn(SingletonComponent::class)
abstract class VoiceModule {

    @Binds
    @Singleton
    abstract fun bindVoiceProcessor(
        impl: AndroidVoiceProcessor
    ): VoiceProcessor
}
