package io.github.nahaichukplaton.blstats.feature.notifications

import androidx.lifecycle.SavedStateHandle
import io.github.nahaichukplaton.blstats.core.data.notification.NotificationSettings
import io.github.nahaichukplaton.blstats.core.testing.repository.FakeNotificationHistoryRepository
import io.github.nahaichukplaton.blstats.core.testing.repository.FakeNotificationSettingsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

@OptIn(ExperimentalCoroutinesApi::class)
class NotificationsViewModelTest {
    private val now = Instant.parse("2026-12-10T12:00:00Z")
    private val clock = MutableClock(now)
    private var zone: ZoneId = ZoneOffset.UTC
    private val previousVisit = Instant.parse("2026-12-10T09:00:00Z")
    private val older = record(1, Instant.parse("2026-12-10T08:00:00Z"))
    private val newer = record(2, Instant.parse("2026-12-10T10:00:00Z"))
    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel(
        history: FakeNotificationHistoryRepository,
        settings: NotificationSettings = NotificationSettings(enabled = true),
        savedState: SavedStateHandle = SavedStateHandle(),
    ) = NotificationsViewModel(
        history,
        FakeNotificationSettingsRepository(settings),
        clock,
        savedState,
    ) { zone }

    private fun TestScope.collect(viewModel: NotificationsViewModel) =
        viewModel.uiState.onEach { }.launchIn(backgroundScope)

    @Test
    fun `opening marks the history seen`() = runTest(dispatcher) {
        val history = FakeNotificationHistoryRepository(listOf(newer), seenAt = previousVisit)
        val viewModel = viewModel(history)
        collect(viewModel)

        advanceUntilIdle()

        assertEquals(listOf(now), history.seenMarks)
        assertFalse(history.hasUnread.first())
        assertEquals(LocalDate.of(2026, 12, 10), viewModel.uiState.value.today)
    }

    @Test
    fun `items newer than the previous visit stay new after the seen mark`() = runTest(dispatcher) {
        val history = FakeNotificationHistoryRepository(listOf(newer, older), seenAt = previousVisit)
        val viewModel = viewModel(history)
        collect(viewModel)

        advanceUntilIdle()

        val rows = viewModel.uiState.value.days.single().rows
        assertEquals(listOf(2L to true, 1L to false), rows.map { it.record.id to it.isNew })
    }

    @Test
    fun `everything is new when the history was never opened`() = runTest(dispatcher) {
        val viewModel = viewModel(FakeNotificationHistoryRepository(listOf(newer, older), seenAt = null))
        collect(viewModel)

        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.days.single().rows.all { it.isNew })
    }

    @Test
    fun `it is loading until the previous visit is read`() = runTest(dispatcher) {
        val viewModel = viewModel(FakeNotificationHistoryRepository(listOf(newer)))
        collect(viewModel)
        assertTrue(viewModel.uiState.value.isLoading)

        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.isLoading)
    }

    @Test
    fun `clearing needs a confirmation`() = runTest(dispatcher) {
        val history = FakeNotificationHistoryRepository(listOf(newer))
        val viewModel = viewModel(history)
        collect(viewModel)
        advanceUntilIdle()

        viewModel.onEvent(NotificationsEvent.ClearAllClicked)
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.confirmingClear)
        assertEquals(0, history.clearCount)

        viewModel.onEvent(NotificationsEvent.ClearAllDismissed)
        advanceUntilIdle()
        assertFalse(viewModel.uiState.value.confirmingClear)
        assertEquals(0, history.clearCount)

        viewModel.onEvent(NotificationsEvent.ClearAllClicked)
        viewModel.onEvent(NotificationsEvent.ClearAllConfirmed)
        advanceUntilIdle()
        assertEquals(1, history.clearCount)
        assertFalse(viewModel.uiState.value.confirmingClear)
        assertTrue(viewModel.uiState.value.isEmpty)
    }

    @Test
    fun `the state reports whether notifications are enabled`() = runTest(dispatcher) {
        val viewModel = viewModel(FakeNotificationHistoryRepository(), NotificationSettings(enabled = false))
        collect(viewModel)

        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.notificationsEnabled)
    }

    @Test
    fun `the previous visit survives process death`() = runTest(dispatcher) {
        val history = FakeNotificationHistoryRepository(listOf(newer, older), seenAt = previousVisit)
        val first = viewModel(history)
        collect(first)
        advanceUntilIdle()
        val saved = SavedStateHandle(mapOf("previous_seen_at" to previousVisit.toEpochMilli()))

        // Новый процесс: в хранилище уже стоит отметка этого визита, но подсветка идёт от сохранённой.
        val restored = viewModel(history, savedState = saved)
        collect(restored)
        advanceUntilIdle()

        val rows = restored.uiState.value.days.single().rows
        assertEquals(listOf(true, false), rows.map { it.isNew })
        assertFalse(restored.uiState.value.isLoading)
    }

    @Test
    fun `the previous visit is saved for a later restore`() = runTest(dispatcher) {
        val saved = SavedStateHandle()
        val viewModel = viewModel(FakeNotificationHistoryRepository(seenAt = previousVisit), savedState = saved)
        collect(viewModel)

        advanceUntilIdle()

        assertEquals(previousVisit.toEpochMilli(), saved.get<Long>("previous_seen_at"))
    }

    @Test
    fun `leaving the screen marks records that arrived meanwhile as seen`() = runTest(dispatcher) {
        val history = FakeNotificationHistoryRepository(listOf(older), seenAt = previousVisit)
        val viewModel = viewModel(history)
        collect(viewModel)
        advanceUntilIdle()
        clock.now = now.plusSeconds(600)
        history.records.value = listOf(record(3, now.plusSeconds(300))) + history.records.value
        assertTrue(history.hasUnread.first())

        viewModel.onEvent(NotificationsEvent.Stopped)
        advanceUntilIdle()

        assertFalse(history.hasUnread.first())
        // Подсветка идёт от отметки при открытии, а не от новой.
        val rows = viewModel.uiState.value.days.single().rows
        assertEquals(listOf(3L to true, 1L to false), rows.map { it.record.id to it.isNew })
    }

    @Test
    fun `today and the zone are read again when the screen starts`() = runTest(dispatcher) {
        val viewModel = viewModel(FakeNotificationHistoryRepository(listOf(newer)))
        collect(viewModel)
        advanceUntilIdle()
        assertEquals(LocalDate.of(2026, 12, 10), viewModel.uiState.value.today)

        clock.now = Instant.parse("2026-12-10T23:30:00Z")
        zone = ZoneId.of("Asia/Tokyo")
        viewModel.onEvent(NotificationsEvent.Started)
        advanceUntilIdle()

        assertEquals(LocalDate.of(2026, 12, 11), viewModel.uiState.value.today)
        assertEquals(LocalDate.of(2026, 12, 10), viewModel.uiState.value.days.single().date)
    }
}

private class MutableClock(var now: Instant) : Clock() {
    override fun getZone(): ZoneId = ZoneOffset.UTC

    override fun withZone(zone: ZoneId): Clock = this

    override fun instant(): Instant = now
}
