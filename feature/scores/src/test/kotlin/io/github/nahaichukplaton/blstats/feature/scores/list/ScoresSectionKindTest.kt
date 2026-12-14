package io.github.nahaichukplaton.blstats.feature.scores.list

import androidx.paging.LoadState
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class ScoresSectionKindTest {
    private val done = LoadState.NotLoading(endOfPaginationReached = true)

    @Test
    fun `cached scores are shown while refreshing`() {
        assertEquals(ScoresSectionKind.List, scoresSectionKind(3, LoadState.Loading, searching = false))
    }

    @Test
    fun `cached scores win over a refresh error`() {
        assertEquals(
            ScoresSectionKind.List,
            scoresSectionKind(3, LoadState.Error(RuntimeException()), searching = false),
        )
    }

    @Test
    fun `empty list while loading shows skeletons`() {
        assertEquals(ScoresSectionKind.Loading, scoresSectionKind(0, LoadState.Loading, searching = false))
    }

    @Test
    fun `empty list after an error shows the error`() {
        assertEquals(
            ScoresSectionKind.Error,
            scoresSectionKind(0, LoadState.Error(RuntimeException()), searching = false),
        )
    }

    @Test
    fun `empty list after loading shows the empty state`() {
        assertEquals(ScoresSectionKind.Empty, scoresSectionKind(0, done, searching = false))
    }

    @Test
    fun `search without results is no matches, not an empty profile`() {
        assertEquals(ScoresSectionKind.NoMatches, scoresSectionKind(0, done, searching = true))
        assertEquals(ScoresSectionKind.Empty, scoresSectionKind(0, done, searching = false))
    }

    @Test
    fun `loading and errors win over no matches`() {
        assertEquals(ScoresSectionKind.Loading, scoresSectionKind(0, LoadState.Loading, searching = true))
        assertEquals(
            ScoresSectionKind.Error,
            scoresSectionKind(0, LoadState.Error(RuntimeException()), searching = true),
        )
    }
}
