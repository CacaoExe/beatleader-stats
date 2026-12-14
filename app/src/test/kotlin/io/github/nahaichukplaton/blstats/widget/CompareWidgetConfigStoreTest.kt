package io.github.nahaichukplaton.blstats.widget

import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.Duration

class CompareWidgetConfigStoreTest {
    private val clock = MutableTestClock()
    private val preferences = InMemoryPreferences()
    private val store = DataStoreCompareWidgetConfigStore(preferences, clock)
    private val profileStore = DataStoreWidgetConfigStore(preferences, clock)

    private val custom = CompareWidgetConfig(
        background = WidgetBackground.Transparent,
        backgroundOpacity = 0.4f,
        transparentText = WidgetTransparentText.Dark,
        textSize = WidgetTextSize.Large,
        showAvatars = false,
        showNames = false,
        showPp = false,
        showRanks = false,
        showPpDifference = false,
        showWins = false,
        showLastScore = false,
        showUpdatedAt = false,
        tapAction = CompareTapAction.OpenOpponentScore,
    )

    @Test
    fun `a saved config round trips`() = runBlocking {
        store.save(3, custom)

        assertEquals(custom, store.get(3))
        assertEquals(custom, store.observe(3).first())
        assertNull(store.get(4))
    }

    @Test
    fun `json saved before the weekly change toggle keeps it on`() = runBlocking {
        preferences.edit {
            it[stringPreferencesKey("compare_widget_config_7")] =
                """{"background":"Dark","showRanks":false,"tapAction":"OpenComparison"}"""
        }

        val config = checkNotNull(store.get(7))
        assertEquals(true, config.showWeeklyChange)
        assertEquals(false, config.showRanks)
    }

    @Test
    fun `json saved by 1_2_0 reads as the same config`() = runBlocking {
        preferences.edit {
            it[stringPreferencesKey("compare_widget_config_6")] =
                """{"background":"Dark","backgroundOpacity":0.3,"transparentText":"Dark",""" +
                """"textSize":"Small","showAvatars":false,"showNames":false,"showPp":false,""" +
                """"showRanks":false,"showPpDifference":false,"showWins":false,""" +
                """"showLastScore":false,"showUpdatedAt":false,"tapAction":"OpenOpponentScore"}"""
        }

        assertEquals(
            CompareWidgetConfig(
                background = WidgetBackground.Dark,
                backgroundOpacity = 0.3f,
                transparentText = WidgetTransparentText.Dark,
                textSize = WidgetTextSize.Small,
                showAvatars = false,
                showNames = false,
                showPp = false,
                showRanks = false,
                showPpDifference = false,
                showWins = false,
                showLastScore = false,
                showUpdatedAt = false,
                tapAction = CompareTapAction.OpenOpponentScore,
            ),
            store.get(6),
        )
    }

    @Test
    fun `a stored opacity outside the range is clamped`() = runBlocking {
        store.save(3, CompareWidgetConfig(backgroundOpacity = 7f))

        assertEquals(1f, store.get(3)?.backgroundOpacity)
    }

    @Test
    fun `all lists compare configs only, never the profile ones`() = runBlocking {
        store.save(3, custom)
        profileStore.save(9, WidgetConfig())

        assertEquals(mapOf(3 to custom), store.all())
        assertEquals(setOf(9), profileStore.all().keys)
    }

    @Test
    fun `delete removes the config`() = runBlocking {
        store.save(3, custom)

        store.delete(3)

        assertNull(store.get(3))
    }

    @Test
    fun `a new widget adopts the pending config once`() = runBlocking {
        store.savePending(custom)

        assertEquals(custom, store.pending())
        assertTrue(store.adoptPending(3))
        assertEquals(custom, store.get(3))
        assertFalse(store.adoptPending(4))
        assertNull(store.pending())
    }

    @Test
    fun `clearing the pending config leaves a saved one alone`() = runBlocking {
        store.save(3, custom)
        store.savePending(custom.copy(showPp = true))

        store.clearPending()

        assertNull(store.pending())
        assertEquals(custom, store.get(3))
    }

    @Test
    fun `a pending config expires`() = runBlocking {
        store.savePending(custom)
        clock.now = clock.now.plus(WidgetConfigStore.PENDING_TTL).plus(Duration.ofSeconds(1))

        assertNull(store.pending())
        assertFalse(store.adoptPending(3))
    }

    @Test
    fun `the first draw takes the pending config or saves the default`() = runBlocking {
        store.savePending(custom)

        val first = store.configFor(3)
        val second = store.configFor(4)

        assertEquals(custom, first.config)
        assertTrue(first.adoptedPending)
        assertEquals(CompareWidgetConfig(), second.config)
        assertFalse(second.adoptedPending)
        assertEquals(CompareWidgetConfig(), store.get(4))
    }

    @Test
    fun `a pending compare config is never taken by a profile widget`() = runBlocking {
        store.savePending(custom)

        val profile = profileStore.configFor(9)

        assertFalse(profile.adoptedPending)
        assertEquals(custom, store.pending())
        assertFalse(profileStore.adoptPending(10))
        assertEquals(custom, store.pending())
    }

    @Test
    fun `a pending profile config is never taken by a compare widget`() = runBlocking {
        profileStore.savePending(WidgetConfig(playerId = "1"))

        assertFalse(store.configFor(3).adoptedPending)
        assertFalse(store.adoptPending(4))
        assertEquals(WidgetConfig(playerId = "1"), profileStore.pending())
    }

    @Test
    fun `saving a config clears the pending one`() = runBlocking {
        store.savePending(custom)

        store.save(3, CompareWidgetConfig())

        assertNull(store.pending())
    }
}
