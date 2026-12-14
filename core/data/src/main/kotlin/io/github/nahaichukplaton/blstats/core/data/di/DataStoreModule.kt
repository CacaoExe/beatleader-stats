package io.github.nahaichukplaton.blstats.core.data.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.preferencesDataStoreFile
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
internal object DataStoreModule {
    private const val SETTINGS_FILE = "settings"

    /**
     * Единственный на приложение экземпляр: два DataStore на одном файле падают при записи.
     * Повреждённый файл настроек заменяется пустыми настройками: чтение даёт значения по умолчанию, а следующая
     * запись проходит.
     *
     * В этом же файле `settings` лежат закреплённый профиль, тема, закреплённое сравнение, настройки уведомлений,
     * выбор в списках (сортировка и фильтры), настройки виджетов и времена фоновых проверок и обновлений, поэтому
     * сброс повреждённого файла стирает всё это сразу (поставленные виджеты возвращаются к настройке по умолчанию).
     */
    @Provides
    @Singleton
    fun providePreferencesDataStore(@ApplicationContext context: Context): DataStore<Preferences> =
        PreferenceDataStoreFactory.create(
            corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
        ) { context.preferencesDataStoreFile(SETTINGS_FILE) }
}
