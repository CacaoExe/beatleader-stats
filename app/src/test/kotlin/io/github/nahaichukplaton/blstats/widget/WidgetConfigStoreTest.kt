package io.github.nahaichukplaton.blstats.widget

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.time.Duration
import java.time.Instant

class WidgetConfigStoreTest {
    private lateinit var dataStore: DataStore<Preferences>
    private val clock = MutableTestClock()
    private lateinit var store: DataStoreWidgetConfigStore

    private val custom = WidgetConfig(
        playerId = "76561198000000001",
        background = WidgetBackground.MaterialYou,
        backgroundOpacity = 0.4f,
        transparentText = WidgetTransparentText.Dark,
        alignment = WidgetAlignment.End,
        textSize = WidgetTextSize.Large,
        arrangement = WidgetArrangement.Stacked,
        showAvatar = false,
        showName = false,
        showCountry = false,
        showWeeklyChange = false,
        showSkillTriangle = true,
        showLastScore = true,
        showUpdatedAt = false,
        tapAction = WidgetTapAction.OpenLastScore,
    )

    @BeforeEach
    fun setUp() {
        dataStore = InMemoryPreferences()
        store = DataStoreWidgetConfigStore(dataStore, clock)
    }

    @Test
    fun `the defaults are the out of the box look`() {
        val config = WidgetConfig()

        assertNull(config.playerId)
        assertEquals(WidgetBackground.AppTheme, config.background)
        assertTrue(config.showAvatar && config.showName && config.showCountry && config.showWeeklyChange)
        assertTrue(config.showUpdatedAt)
        assertFalse(config.showSkillTriangle || config.showLastScore)
        assertEquals(WidgetTapAction.OpenApp, config.tapAction)
        assertEquals(WidgetTransparentText.Light, config.transparentText)
    }

    @Test
    fun `a config saved before the text colour option reads as light text`() = runBlocking {
        dataStore.edit {
            it[stringPreferencesKey("widget_config_4")] = """{"background":"Transparent","showAvatar":false}"""
        }

        val config = store.get(4)

        assertEquals(WidgetBackground.Transparent, config?.background)
        assertEquals(false, config?.showAvatar)
        assertEquals(WidgetTransparentText.Light, config?.transparentText)
    }

    @Test
    fun `a config survives a round trip`() = runBlocking {
        store.save(7, custom)

        assertEquals(custom, store.get(7))
        assertEquals(mapOf(7 to custom), store.all())
    }

    @Test
    fun `json saved by 1_2_0 reads as the same config`() = runBlocking {
        dataStore.edit {
            it[stringPreferencesKey("widget_config_5")] =
                """{"playerId":"42","background":"Transparent","backgroundOpacity":0.5,""" +
                """"transparentText":"Dark","alignment":"End","textSize":"Large",""" +
                """"arrangement":"Stacked","showAvatar":false,"showName":false,"showCountry":false,""" +
                """"showWeeklyChange":false,"showSkillTriangle":true,"showLastScore":true,""" +
                """"showUpdatedAt":false,"tapAction":"OpenLastScore"}"""
        }

        assertEquals(
            WidgetConfig(
                playerId = "42",
                background = WidgetBackground.Transparent,
                backgroundOpacity = 0.5f,
                transparentText = WidgetTransparentText.Dark,
                alignment = WidgetAlignment.End,
                textSize = WidgetTextSize.Large,
                arrangement = WidgetArrangement.Stacked,
                showAvatar = false,
                showName = false,
                showCountry = false,
                showWeeklyChange = false,
                showSkillTriangle = true,
                showLastScore = true,
                showUpdatedAt = false,
                tapAction = WidgetTapAction.OpenLastScore,
            ),
            store.get(5),
        )
    }

    @Test
    fun `a missing, broken or out of range record is read safely`() = runBlocking {
        assertNull(store.get(1))
        dataStore.edit { it[stringPreferencesKey("widget_config_2")] = "not json" }
        dataStore.edit {
            it[stringPreferencesKey("widget_config_3")] =
                Json.encodeToString(WidgetConfig.serializer(), WidgetConfig(backgroundOpacity = 4f))
        }

        assertNull(store.get(2))
        assertEquals(1f, store.get(3)?.backgroundOpacity)
        assertEquals(setOf(3), store.all().keys)
    }

    @Test
    fun `deleting removes only that widget`() = runBlocking {
        store.save(1, custom)
        store.save(2, WidgetConfig())

        store.delete(1)

        assertNull(store.get(1))
        assertEquals(WidgetConfig(), store.get(2))
    }

    @Test
    fun `a pending config goes to the first widget that asks, once`() = runBlocking {
        store.savePending(custom)

        assertTrue(store.adoptPending(10))
        assertEquals(custom, store.get(10))
        assertFalse(store.adoptPending(11))
        assertNull(store.get(11))
    }

    @Test
    fun `a widget that already has a config does not take the pending one`() = runBlocking {
        store.save(10, WidgetConfig())
        store.savePending(custom)

        assertFalse(store.adoptPending(10))
        assertEquals(WidgetConfig(), store.get(10))
        // The pending config is dropped: it can no longer reach a later widget.
        assertNull(store.pending())
        assertFalse(store.adoptPending(11))
    }

    @Test
    fun `saving a config explicitly clears the pending one`() = runBlocking {
        store.savePending(custom)
        assertEquals(custom, store.pending())

        store.save(10, WidgetConfig())

        assertNull(store.pending())
        assertFalse(store.adoptPending(11))
    }

    @Test
    fun `a stale pending config is not reported`() = runBlocking {
        store.savePending(custom)
        clock.now = clock.now.plus(WidgetConfigStore.PENDING_TTL).plus(Duration.ofSeconds(1))

        assertNull(store.pending())
    }

    @Test
    fun `the first render adopts the pending config and the receiver is then a no-op`() = runBlocking {
        store.savePending(custom)

        assertEquals(Resolved(custom, adoptedPending = true), store.configFor(10))
        assertFalse(store.adoptPending(10))
        assertEquals(custom, store.get(10))
    }

    @Test
    fun `a widget without a config and without a pending one persists the defaults`() = runBlocking {
        assertEquals(WidgetConfig(), store.configFor(5).config)
        store.savePending(custom)

        // The widget now has its own config, so it can no longer take a later pending one by re-rendering.
        assertEquals(WidgetConfig(), store.configFor(5).config)
        assertFalse(store.adoptPending(5))
    }

    @Test
    fun `a stale pending config is ignored`() = runBlocking {
        store.savePending(custom)
        clock.now = clock.now.plus(WidgetConfigStore.PENDING_TTL).plus(Duration.ofSeconds(1))

        assertFalse(store.adoptPending(10))
        assertEquals(WidgetConfig(), store.configFor(10).config)
    }

    @Test
    fun `clearing the pending config drops it`() = runBlocking {
        store.savePending(custom)

        store.clearPending()

        assertFalse(store.adoptPending(10))
    }

    @Test
    fun `refresh times are remembered per player`() = runBlocking {
        assertNull(store.refreshedAt("1"))

        store.markRefreshed("1", clock.now)

        assertEquals(clock.now, store.refreshedAt("1"))
        assertNull(store.refreshedAt("2"))
    }

    @Test
    fun `observing a config follows saves and deletion and skips repeats`() = runTest {
        val seen = mutableListOf<WidgetConfig?>()
        backgroundScope.launch { store.observe(3).toList(seen) }
        runCurrent()

        store.save(3, custom)
        runCurrent()
        // Neighbouring keys and the same value again are not news for this widget.
        store.save(4, WidgetConfig())
        store.markRefreshed("1", clock.now)
        store.save(3, custom)
        runCurrent()
        store.delete(3)
        runCurrent()

        assertEquals(listOf(null, custom, null), seen)
    }

    @Test
    fun `observing the refresh time follows marks and skips repeats`() = runTest {
        val seen = mutableListOf<Instant?>()
        backgroundScope.launch { store.observeRefreshedAt("1").toList(seen) }
        runCurrent()

        store.markRefreshed("1", clock.now)
        runCurrent()
        store.markRefreshed("2", clock.now.plusSeconds(1))
        store.markRefreshed("1", clock.now)
        runCurrent()
        store.markRefreshed("1", clock.now.plusSeconds(60))
        runCurrent()

        assertEquals(listOf(null, clock.now, clock.now.plusSeconds(60)), seen)
    }
}
