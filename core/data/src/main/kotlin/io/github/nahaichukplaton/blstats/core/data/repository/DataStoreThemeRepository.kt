package io.github.nahaichukplaton.blstats.core.data.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import javax.inject.Inject

internal class DataStoreThemeRepository @Inject constructor(
    private val dataStore: DataStore<Preferences>,
    private val log: DataLog,
) : ThemeRepository {
    override val appearance: Flow<Appearance> = dataStore.data
        .map { preferences ->
            val theme = preferences.storedTheme()
            Appearance(theme, preferences.storedButtonShape(theme))
        }
        .distinctUntilChanged()

    override suspend fun setTheme(theme: ThemeChoice) {
        dataStore.editOrLog(log, "store the theme") { preferences ->
            // Смена цветов не должна менять кнопки: фиксируем форму, выведенную из текущей темы.
            val storedShape = ButtonShapeChoice.entries.firstOrNull { it.name == preferences[ButtonShapeKey] }
            if (storedShape == null) {
                preferences[ButtonShapeKey] = preferences.storedButtonShape(preferences.storedTheme()).name
            }
            preferences[ThemeKey] = theme.name
        }
    }

    override suspend fun setButtonShape(shape: ButtonShapeChoice) {
        dataStore.editOrLog(log, "store the button shape") { it[ButtonShapeKey] = shape.name }
    }

    private fun Preferences.storedTheme(): ThemeChoice =
        ThemeChoice.entries.firstOrNull { it.name == this[ThemeKey] } ?: ThemeChoice.Saber

    private fun Preferences.storedButtonShape(theme: ThemeChoice): ButtonShapeChoice =
        ButtonShapeChoice.entries.firstOrNull { it.name == this[ButtonShapeKey] }
            ?: if (theme == ThemeChoice.Dusk) ButtonShapeChoice.Rounded else ButtonShapeChoice.Skewed

    private companion object {
        val ThemeKey = stringPreferencesKey("theme")
        val ButtonShapeKey = stringPreferencesKey("button_shape")
    }
}
