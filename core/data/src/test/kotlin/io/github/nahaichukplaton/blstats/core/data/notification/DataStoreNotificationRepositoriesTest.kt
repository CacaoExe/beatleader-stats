package io.github.nahaichukplaton.blstats.core.data.notification

import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringSetPreferencesKey
import io.github.nahaichukplaton.blstats.core.data.repository.InMemoryPreferences
import io.github.nahaichukplaton.blstats.core.data.repository.RecordingDataLog
import io.github.nahaichukplaton.blstats.core.data.repository.WriteFailingPreferences
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.io.IOException
import java.time.Instant

class DataStoreNotificationRepositoriesTest {
    private val dataStore = InMemoryPreferences()
    private val settings = DataStoreNotificationSettingsRepository(dataStore, RecordingDataLog())
    private val baselines = DataStoreNotificationBaselineStore(dataStore)

    @Test
    fun `notifications are off by default and all types are on`() = runTest {
        val stored = settings.settings.first()

        assertFalse(stored.enabled)
        assertEquals(NotificationType.entries.toSet(), stored.types)
        assertFalse(stored.hasActiveTypes)
    }

    @Test
    fun `turning the master switch on activates every type`() = runTest {
        settings.setEnabled(true)

        val stored = settings.settings.first()
        assertTrue(stored.hasActiveTypes)
        NotificationType.entries.forEach { assertTrue(stored.isActive(it)) }
    }

    @Test
    fun `a type can be switched off and stays off across the master switch`() = runTest {
        settings.setEnabled(true)
        settings.setTypeEnabled(NotificationType.TopPpPlay, false)
        settings.setEnabled(false)
        settings.setEnabled(true)

        val stored = settings.settings.first()
        assertFalse(stored.isActive(NotificationType.TopPpPlay))
        assertTrue(stored.isActive(NotificationType.NewScore))
    }

    @Test
    fun `no types active means nothing to check`() = runTest {
        settings.setEnabled(true)
        NotificationType.entries.forEach { settings.setTypeEnabled(it, false) }

        assertFalse(settings.settings.first().hasActiveTypes)
    }

    @Test
    fun `baselines round trip`() = runTest {
        settings.setEnabled(true)
        val saved = mapOf("1" to PlayerBaseline(Instant.ofEpochMilli(1_790_000_000_123), 77, 412.5))

        baselines.save(saved)

        assertEquals(saved, baselines.load())
    }

    @Test
    fun `changing the master switch clears the baselines, repeating it does not`() = runTest {
        settings.setEnabled(true)
        baselines.save(mapOf("1" to PlayerBaseline(Instant.EPOCH, 1, 0.0)))

        settings.setEnabled(true)
        assertEquals(1, baselines.load().size)

        settings.setEnabled(false)
        assertTrue(baselines.load().isEmpty())

        settings.setEnabled(true)
        assertTrue(baselines.load().isEmpty())
    }

    @Test
    fun `saving after notifications were switched off does not bring the baselines back`() = runTest {
        settings.setEnabled(true)
        baselines.save(mapOf("1" to PlayerBaseline(Instant.EPOCH, 1, 0.0)))
        settings.setEnabled(false)

        baselines.save(mapOf("1" to PlayerBaseline(Instant.EPOCH, 2, 5.0)))

        assertTrue(baselines.load().isEmpty())
    }

    @Test
    fun `a malformed stored baseline is skipped`() = runTest {
        settings.setEnabled(true)
        val stored = setOf("broken", "1|x|2|3.0", "2|5|6|7.5")
        dataStore.edit { it[stringSetPreferencesKey("notification_baselines")] = stored }

        assertEquals(setOf("2"), baselines.load().keys)
    }

    @Test
    fun `failed setting writes are logged and do not throw`() = runTest {
        val log = RecordingDataLog()
        val failing = DataStoreNotificationSettingsRepository(WriteFailingPreferences(IOException("disk is full")), log)

        failing.setEnabled(true)
        failing.setTypeEnabled(NotificationType.NewScore, false)

        assertEquals(2, log.warnings.size)
    }

    @Test
    fun `a failed baseline write still throws so the check does not notify twice`() = runTest {
        val failing = DataStoreNotificationBaselineStore(WriteFailingPreferences(IOException("disk is full")))

        assertThrows(IOException::class.java) { runBlocking { failing.save(emptyMap()) } }
    }
}
