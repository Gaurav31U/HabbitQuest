package com.abyss.habitquest.di

import android.content.Context
import com.abyss.habitquest.data.api.AiCoachClient
import com.abyss.habitquest.data.api.AiSettings
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {

    @Provides
    @Singleton
    fun provideAiSettings(@ApplicationContext context: Context): AiSettings = AiSettings(context)

    @Provides
    @Singleton
    fun provideAiCoachClient(settings: AiSettings): AiCoachClient = AiCoachClient(settings)
}
