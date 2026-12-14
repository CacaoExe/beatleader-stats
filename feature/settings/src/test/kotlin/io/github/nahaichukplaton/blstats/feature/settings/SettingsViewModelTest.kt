package io.github.nahaichukplaton.blstats.feature.settings

import io.github.nahaichukplaton.blstats.core.data.notification.NotificationType
import io.github.nahaichukplaton.blstats.core.data.repository.ButtonShapeChoice
import io.github.nahaichukplaton.blstats.core.data.repository.ThemeChoice
import io.github.nahaichukplaton.blstats.core.data.widget.WidgetKind
import io.github.nahaichukplaton.blstats.core.testing.repository.FakeCacheRepository
import io.github.nahaichukplaton.blstats.core.testing.repository.FakeNotificationSettingsRepository
import io.github.nahaichukplaton.blstats.core.testing.repository.FakeThemeRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.Instant

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsViewModelTest {
    private val cache = FakeCacheRepository(sizeBytes = 5_000_000)
    private val media = FakeMediaCacheStore(sizeBytes = 2_000_000)
    private val theme = FakeThemeRepository()
    private val notifications = FakeNotificationSettingsRepository()
    private val pinner = FakeWidgetPinner()
    private val checkStatus = FakeBackgroundCheckStatus()

    @AfterEach
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun TestScope.createViewModel(): SettingsViewModel {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        return SettingsViewModel(cache, media, theme, notifications, pinner, checkStatus)
    }

    @Test
    fun `shows the stored settings and the cache size with images and the replay viewer`() = runTest {
        val viewModel = createViewModel()
        advanceUntilIdle()

        assertEquals(
            SettingsUiState(
                cache = CacheState.Ready(7_000_000),
            ),
            viewModel.uiState.value,
        )
    }

    @Test
    fun `the default theme is Saber`() = runTest {
        val viewModel = createViewModel()
        advanceUntilIdle()

        assertEquals(ThemeChoice.Saber, viewModel.uiState.value.theme)
    }

    @Test
    fun `theme choice is stored and shown`() = runTest {
        val viewModel = createViewModel()

        viewModel.onEvent(SettingsEvent.ThemeSelected(ThemeChoice.Dusk))
        advanceUntilIdle()

        assertEquals(ThemeChoice.Dusk, viewModel.uiState.value.theme)
        assertEquals(ThemeChoice.Dusk, theme.appearance.first().theme)
    }

    @Test
    fun `button shape choice is stored and shown`() = runTest {
        val viewModel = createViewModel()

        viewModel.onEvent(SettingsEvent.ButtonShapeSelected(ButtonShapeChoice.Rounded))
        advanceUntilIdle()

        assertEquals(ButtonShapeChoice.Rounded, viewModel.uiState.value.buttonShape)
        assertEquals(ButtonShapeChoice.Rounded, theme.appearance.first().buttonShape)
    }

    @Test
    fun `choosing colours keeps the chosen button shape`() = runTest {
        val viewModel = createViewModel()
        viewModel.onEvent(SettingsEvent.ButtonShapeSelected(ButtonShapeChoice.Rounded))
        advanceUntilIdle()

        viewModel.onEvent(SettingsEvent.ThemeSelected(ThemeChoice.Dusk))
        advanceUntilIdle()

        assertEquals(ThemeChoice.Dusk, viewModel.uiState.value.theme)
        assertEquals(ButtonShapeChoice.Rounded, viewModel.uiState.value.buttonShape)
    }

    @Test
    fun `clearing the cache empties data, images and the replay viewer`() = runTest {
        val viewModel = createViewModel()
        advanceUntilIdle()

        viewModel.onEvent(SettingsEvent.ClearCache)
        advanceUntilIdle()

        assertEquals(1, cache.clearCount)
        assertEquals(1, media.clearCount)
        assertEquals(CacheState.Ready(0), viewModel.uiState.value.cache)
    }

    @Test
    fun `a failing clear shows an error and can be retried instead of crashing`() = runTest {
        cache.failure = IllegalStateException("FOREIGN KEY constraint failed")
        val viewModel = createViewModel()
        advanceUntilIdle()

        viewModel.onEvent(SettingsEvent.ClearCache)
        advanceUntilIdle()

        assertEquals(CacheState.ClearFailed(7_000_000), viewModel.uiState.value.cache)

        cache.failure = null
        viewModel.onEvent(SettingsEvent.ClearCache)
        advanceUntilIdle()

        assertEquals(CacheState.Ready(0), viewModel.uiState.value.cache)
    }

    @Test
    fun `size is measured again while the replay viewer finishes clearing in the background`() = runTest {
        val slowMedia = FakeMediaCacheStore(sizeBytes = 2_000_000, sizesAfterClear = listOf(1_500_000, 400_000, 0))
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val viewModel = SettingsViewModel(cache, slowMedia, theme, notifications, pinner, checkStatus)
        advanceUntilIdle()

        viewModel.onEvent(SettingsEvent.ClearCache)
        runCurrent()
        assertEquals(CacheState.Clearing, viewModel.uiState.value.cache)

        advanceUntilIdle()
        assertEquals(CacheState.Ready(0), viewModel.uiState.value.cache)
    }

    @Test
    fun `notifications are off by default with every type ready`() = runTest {
        val viewModel = createViewModel()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertFalse(state.notifications.enabled)
        assertEquals(NotificationType.entries.toSet(), state.notifications.types)
        assertFalse(state.notificationPermissionDenied)
    }

    @Test
    fun `the master switch turns notifications on and off`() = runTest {
        val viewModel = createViewModel()

        viewModel.onEvent(SettingsEvent.NotificationsToggled(true))
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.notifications.enabled)

        viewModel.onEvent(SettingsEvent.NotificationsToggled(false))
        advanceUntilIdle()
        assertFalse(viewModel.uiState.value.notifications.enabled)
    }

    @Test
    fun `a checkbox switches only its own type`() = runTest {
        val viewModel = createViewModel()
        viewModel.onEvent(SettingsEvent.NotificationsToggled(true))

        viewModel.onEvent(SettingsEvent.NotificationTypeToggled(NotificationType.BeatenScore, false))
        advanceUntilIdle()

        val types = viewModel.uiState.value.notifications.types
        assertEquals(setOf(NotificationType.NewScore, NotificationType.TopPpPlay), types)
    }

    @Test
    fun `a granted permission turns notifications on`() = runTest {
        val viewModel = createViewModel()

        viewModel.onEvent(SettingsEvent.NotificationPermissionResult(granted = true))
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.notifications.enabled)
        assertFalse(viewModel.uiState.value.notificationPermissionDenied)
    }

    @Test
    fun `a denied permission switches notifications off and explains why`() = runTest {
        val viewModel = createViewModel()
        viewModel.onEvent(SettingsEvent.NotificationsToggled(true))
        advanceUntilIdle()

        viewModel.onEvent(SettingsEvent.NotificationPermissionResult(granted = false))
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.notifications.enabled)
        assertTrue(viewModel.uiState.value.notificationPermissionDenied)
    }

    @Test
    fun `the explanation goes away when the switch is used again`() = runTest {
        val viewModel = createViewModel()
        viewModel.onEvent(SettingsEvent.NotificationPermissionResult(granted = false))
        advanceUntilIdle()

        viewModel.onEvent(SettingsEvent.NotificationsToggled(false))
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.notificationPermissionDenied)
    }

    @Test
    fun `size is measured again each time the screen is shown`() = runTest {
        val viewModel = createViewModel()
        advanceUntilIdle()

        cache.sizeBytes = 9_000_000
        viewModel.onEvent(SettingsEvent.ScreenShown)
        advanceUntilIdle()

        assertEquals(CacheState.Ready(11_000_000), viewModel.uiState.value.cache)
    }

    @Test
    fun `the add widget event opens the profile widget configuration instead of pinning`() = runTest {
        val viewModel = createViewModel()
        advanceUntilIdle()

        viewModel.onEvent(SettingsEvent.AddWidget)

        assertEquals(listOf(WidgetKind.Profile), pinner.configurationKinds)
        assertEquals(0, pinner.requests)
    }

    @Test
    fun `the add compare widget event opens the compare widget configuration`() = runTest {
        val viewModel = createViewModel()
        advanceUntilIdle()

        viewModel.onEvent(SettingsEvent.AddCompareWidget)

        assertEquals(listOf(WidgetKind.Compare), pinner.configurationKinds)
        assertEquals(0, pinner.requests)
    }

    @Test
    fun `a refused compare pin request is shown too and a new compare attempt clears it`() = runTest {
        val viewModel = createViewModel()
        advanceUntilIdle()
        pinner.result = false
        pinner.requestPin(WidgetKind.Compare)
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.widgetPinFailed)

        viewModel.onEvent(SettingsEvent.AddCompareWidget)
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.widgetPinFailed)
    }

    @Test
    fun `a refused pin request is shown and a new attempt clears it`() = runTest {
        val viewModel = createViewModel()
        advanceUntilIdle()
        assertFalse(viewModel.uiState.value.widgetPinFailed)

        // The configuration screen asks the launcher when the user taps Done.
        pinner.result = false
        pinner.requestPin()
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.widgetPinFailed)

        viewModel.onEvent(SettingsEvent.AddWidget)
        advanceUntilIdle()
        assertFalse(viewModel.uiState.value.widgetPinFailed)
    }

    @Test
    fun `the last background check time is passed to the state and follows updates`() = runTest {
        val viewModel = createViewModel()
        advanceUntilIdle()
        assertNull(viewModel.uiState.value.lastCheckAt)

        val first = Instant.parse("2026-12-05T08:30:00Z")
        checkStatus.last.value = first
        advanceUntilIdle()
        assertEquals(first, viewModel.uiState.value.lastCheckAt)

        val second = first.plusSeconds(3_600)
        checkStatus.last.value = second
        advanceUntilIdle()
        assertEquals(second, viewModel.uiState.value.lastCheckAt)
    }

    @Test
    fun `the battery saving state comes from the screen and can change`() = runTest {
        val viewModel = createViewModel()
        advanceUntilIdle()
        assertFalse(viewModel.uiState.value.batteryOptimized)

        viewModel.onEvent(SettingsEvent.BatteryOptimizationChecked(optimized = true))
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.batteryOptimized)

        viewModel.onEvent(SettingsEvent.BatteryOptimizationChecked(optimized = false))
        advanceUntilIdle()
        assertFalse(viewModel.uiState.value.batteryOptimized)
    }

    @Test
    fun `the state mirrors whether the launcher can pin widgets`() = runTest {
        val supported = FakeWidgetPinner(isSupported = true)
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val viewModel = SettingsViewModel(cache, media, theme, notifications, supported, checkStatus)
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.widgetPinSupported)
    }
}

/**
 * @param sizesAfterClear размеры, которые отдаются по очереди после очистки: так ведёт себя
 * WebView, который удаляет файлы в фоне. Последний повторяется.
 */
private class FakeMediaCacheStore(
    private var sizeBytes: Long,
    private val sizesAfterClear: List<Long> = listOf(0),
) : MediaCacheStore {
    var clearCount = 0
        private set
    private var reads = 0

    override suspend fun sizeBytes(): Long =
        if (clearCount == 0) sizeBytes else sizesAfterClear[minOf(reads++, sizesAfterClear.lastIndex)]

    override suspend fun clear() {
        clearCount++
    }
}
