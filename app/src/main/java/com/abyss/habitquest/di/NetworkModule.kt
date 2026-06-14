package com.abyss.habitquest.di

import android.content.Context
import com.abyss.habitquest.data.api.OpenAIPredictor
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
    fun provideOpenAIPredictor(@ApplicationContext context: Context): OpenAIPredictor {
        return OpenAIPredictor(context)
    }
}
