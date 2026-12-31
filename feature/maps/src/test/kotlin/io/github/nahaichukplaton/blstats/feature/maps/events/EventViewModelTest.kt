package io.github.nahaichukplaton.blstats.feature.maps.events

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.paging.testing.asSnapshot
import io.github.nahaichukplaton.blstats.core.model.BeatLeaderEvent
import io.github.nahaichukplaton.blstats.core.model.EventScoreUnit
import io.github.nahaichukplaton.blstats.core.testing.data.SampleData
import io.github.nahaichukplaton.blstats.core.testing.repository.FakeEventRepository
import io.github.nahaichukplaton.blstats.core.testing.repository.FakeMapCatalogRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

@OptIn(ExperimentalCoroutinesApi::class)
class EventViewModelTest {
    private val event = SampleData.events.first().copy(
        imageUrl = "https://cdn.example.com/a.png",
        scoreUnit = EventScoreUnit.Scores,
    )
    private val now = Instant.parse("2026-12-10T12:00:00Z")
    private val events = FakeEventRepository()
    private val catalog = FakeMapCatalogRepository(playlistMaps = mapOf(101 to SampleData.beatMaps))

    @AfterEach
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun eventTest(
        handle: SavedStateHandle = eventArguments(event),
        body: suspend TestScope.(EventViewModel) -> Unit,
    ) = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val viewModel = EventViewModel(handle, events, catalog, Clock.fixed(now, ZoneOffset.UTC))
        body(viewModel)
        viewModel.viewModelScope.cancel()
    }

    @Test
    fun `header comes from the route`() = eventTest { viewModel ->
        assertEquals(
            EventUiState(
                name = event.name,
                now = now,
                imageUrl = "https://cdn.example.com/a.png",
                endsAt = event.endsAt,
                scoreUnit = EventScoreUnit.Scores,
                description = event.description,
            ),
            viewModel.uiState.value,
        )
    }

    @Test
    fun `unknown unit is pp`() {
        val handle = eventArguments(event).apply { set(EventDestination.ARG_SCORE_UNIT, "Gone") }
        eventTest(handle) { viewModel -> assertEquals(EventScoreUnit.Pp, viewModel.uiState.value.scoreUnit) }
    }

    @Test
    fun `event without a date or a playlist has neither`() =
        eventTest(eventArguments(event.copy(endsAt = null, playlistId = null))) { viewModel ->
            assertNull(viewModel.uiState.value.endsAt)
            assertNull(viewModel.maps)
            assertEquals(emptyList<Int>(), catalog.playlistRequests)
        }

    @Test
    fun `lists are requested only when they are needed`() = eventTest { viewModel ->
        assertEquals(emptyList<Int>(), events.participantRequests + catalog.playlistRequests)

        assertEquals(SampleData.eventParticipants, viewModel.participants.asSnapshot())
        assertEquals(SampleData.beatMaps, viewModel.maps?.asSnapshot())

        assertEquals(listOf(event.id), events.participantRequests)
        assertEquals(listOf(event.playlistId), catalog.playlistRequests)
    }

    @Test
    fun `chosen tab survives the process`() {
        val handle = eventArguments(event)
        eventTest(handle) { viewModel ->
            assertEquals(EventTab.Players, viewModel.uiState.value.tab)
            viewModel.onEvent(EventEvent.TabSelected(EventTab.Maps))
            assertEquals(EventTab.Maps, viewModel.uiState.value.tab)
        }
        eventTest(handle) { viewModel -> assertEquals(EventTab.Maps, viewModel.uiState.value.tab) }
    }
}

/** Аргументы страницы события, какими их кладёт навигация. */
internal fun eventArguments(event: BeatLeaderEvent): SavedStateHandle = with(EventDestination(event)) {
    SavedStateHandle(
        mapOf(
            EventDestination.ARG_ID to id,
            EventDestination.ARG_NAME to name,
            EventDestination.ARG_IMAGE_URL to imageUrl,
            EventDestination.ARG_ENDS_AT to endsAt,
            EventDestination.ARG_PLAYLIST_ID to playlistId,
            EventDestination.ARG_SCORE_UNIT to scoreUnit,
            EventDestination.ARG_DESCRIPTION to description,
        ),
    )
}
