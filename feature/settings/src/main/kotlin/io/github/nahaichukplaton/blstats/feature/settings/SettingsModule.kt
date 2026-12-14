package io.github.nahaichukplaton.blstats.feature.settings

import android.content.Context
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.Dispatchers

@Module
@InstallIn(SingletonComponent::class)
internal object SettingsModule {
    @Provides
    fun provideMediaCacheStore(@ApplicationContext context: Context): MediaCacheStore =
        AndroidMediaCacheStore(context, ioDispatcher = Dispatchers.IO, mainDispatcher = Dispatchers.Main)
}
