package io.github.nahaichukplaton.blstats.core.data.repository

import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.io.IOException

class DataStoreThemeRepositoryTest {
    private val dataStore = InMemoryPreferences()
    private val repository = DataStoreThemeRepository(dataStore, RecordingDataLog())

    @Test
    fun `theme is Saber by default`() = runTest {
        assertEquals(ThemeChoice.Saber, repository.appearance.first().theme)
    }

    @Test
    fun `chosen theme is stored and can be switched back`() = runTest {
        repository.setTheme(ThemeChoice.Dusk)
        assertEquals(ThemeChoice.Dusk, repository.appearance.first().theme)

        repository.setTheme(ThemeChoice.Saber)
        assertEquals(ThemeChoice.Saber, repository.appearance.first().theme)
    }

    @Test
    fun `unknown stored value falls back to Saber`() = runTest {
        dataStore.edit { it[stringPreferencesKey("theme")] = "unknown" }

        assertEquals(ThemeChoice.Saber, repository.appearance.first().theme)
    }

    private val buttonKey = stringPreferencesKey("button_shape")
    private val themeKey = stringPreferencesKey("theme")

    @Test
    fun `nothing stored gives saber colours with slanted buttons`() = runTest {
        assertEquals(
            Appearance(ThemeChoice.Saber, ButtonShapeChoice.Skewed),
            repository.appearance.first(),
        )
    }

    @Test
    fun `stored dusk theme without a button choice keeps rounded buttons`() = runTest {
        dataStore.edit { it[themeKey] = "Dusk" }

        assertEquals(
            Appearance(ThemeChoice.Dusk, ButtonShapeChoice.Rounded),
            repository.appearance.first(),
        )
    }

    @Test
    fun `button shape is stored independently of the colours`() = runTest {
        repository.setTheme(ThemeChoice.Dusk)
        repository.setButtonShape(ButtonShapeChoice.Skewed)
        assertEquals(
            Appearance(ThemeChoice.Dusk, ButtonShapeChoice.Skewed),
            repository.appearance.first(),
        )

        repository.setTheme(ThemeChoice.Saber)
        assertEquals(
            Appearance(ThemeChoice.Saber, ButtonShapeChoice.Skewed),
            repository.appearance.first(),
        )
    }

    @Test
    fun `unknown stored button shape falls back to the theme default`() = runTest {
        dataStore.edit {
            it[themeKey] = "Dusk"
            it[buttonKey] = "Hexagon"
        }

        assertEquals(ButtonShapeChoice.Rounded, repository.appearance.first().buttonShape)
    }

    @Test
    fun `changing colours before ever choosing buttons keeps the buttons`() = runTest {
        dataStore.edit { it[themeKey] = "Dusk" }

        repository.setTheme(ThemeChoice.Saber)

        assertEquals(
            Appearance(ThemeChoice.Saber, ButtonShapeChoice.Rounded),
            repository.appearance.first(),
        )
    }

    @Test
    fun `choosing colours on a fresh install keeps slanted buttons`() = runTest {
        repository.setTheme(ThemeChoice.Dusk)

        assertEquals(
            Appearance(ThemeChoice.Dusk, ButtonShapeChoice.Skewed),
            repository.appearance.first(),
        )
    }

    @Test
    fun `changing colours with a corrupted button shape keeps the derived buttons`() = runTest {
        dataStore.edit {
            it[themeKey] = "Dusk"
            it[buttonKey] = "Hexagon"
        }

        repository.setTheme(ThemeChoice.Saber)

        assertEquals(
            Appearance(ThemeChoice.Saber, ButtonShapeChoice.Rounded),
            repository.appearance.first(),
        )
    }

    @Test
    fun `failed writes are logged and do not throw`() = runTest {
        val log = RecordingDataLog()
        val failing = DataStoreThemeRepository(WriteFailingPreferences(IOException("disk is full")), log)

        failing.setTheme(ThemeChoice.Dusk)
        failing.setButtonShape(ButtonShapeChoice.Rounded)

        assertEquals(2, log.warnings.size)
    }
}
