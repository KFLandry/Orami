package com.orami.di

import com.orami.data.nlp.RegexNlpProcessor
import com.orami.domain.repository.NlpProcessor
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/**
 * Module DI pour la couche NLP.
 *
 * V1 : [RegexNlpProcessor] — patterns Regex, 100% offline, ~0ms latence.
 * V2 : GeminiNlpProcessor  — swap ici, zéro impact sur les UseCases.
 */
@Module
@InstallIn(SingletonComponent::class)
abstract class NlpModule {

    @Binds
    @Singleton
    abstract fun bindNlpProcessor(impl: RegexNlpProcessor): NlpProcessor
}

