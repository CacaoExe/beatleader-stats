package io.github.nahaichukplaton.blstats.core.data.repository

import androidx.datastore.core.CorruptionException
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import app.cash.turbine.test
import io.github.nahaichukplaton.blstats.core.model.ClanSort
import io.github.nahaichukplaton.blstats.core.model.MapListSort
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.io.IOException

class DataStoreListPreferencesRepositoryTest {
    private val dataStore = InMemoryPreferences()
    private val repository = DataStoreListPreferencesRepository(dataStore, RecordingDataLog())

    @Test
    fun `nothing is stored by default`() = runTest {
        SortScope.entries.forEach { assertNull(repository.sortName(it).first()) }
        assertNull(repository.compareOnlyCommon.first())
    }

    @Test
    fun `sort name is stored and overwritten`() = runTest {
        repository.setSortName(SortScope.Scores, "Pp")
        assertEquals("Pp", repository.sortName(SortScope.Scores).first())

        repository.setSortName(SortScope.Scores, "Date")
        assertEquals("Date", repository.sortName(SortScope.Scores).first())
    }

    @Test
    fun `scopes are stored independently`() = runTest {
        repository.setSortName(SortScope.Scores, "Pp")
        assertNull(repository.sortName(SortScope.CompareMaps).first())

        repository.setSortName(SortScope.CompareMaps, "Gap")
        assertEquals("Pp", repository.sortName(SortScope.Scores).first())
        assertEquals("Gap", repository.sortName(SortScope.CompareMaps).first())
    }

    @Test
    fun `clan sort is captured until another one is chosen and survives a restart`() = runTest {
        assertEquals(ClanSort.Captured, repository.clanSort().first())

        repository.setClanSort(ClanSort.AverageRank)

        assertEquals(ClanSort.AverageRank, repository.clanSort().first())
        val restarted = DataStoreListPreferencesRepository(dataStore, RecordingDataLog())
        assertEquals(ClanSort.AverageRank, restarted.clanSort().first())
        assertNull(repository.sortName(SortScope.Scores).first())
    }

    @Test
    fun `choosing captured on empty storage does not emit the sort again`() = runTest {
        repository.clanSort().test {
            assertEquals(ClanSort.Captured, awaitItem())

            repository.setClanSort(ClanSort.Captured)
            expectNoEvents()

            repository.setClanSort(ClanSort.Pp)
            assertEquals(ClanSort.Pp, awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `unknown stored clan sort reads as captured`() = runTest {
        repository.setSortName(SortScope.ClanRanking, "Removed")

        assertEquals(ClanSort.Captured, repository.clanSort().first())
    }

    @Test
    fun `map sort is newest until another one is chosen and survives a restart`() = runTest {
        assertEquals(MapListSort.Newest, repository.mapListSort().first())

        repository.setMapListSort(MapListSort.Votes)

        val restarted = DataStoreListPreferencesRepository(dataStore, RecordingDataLog())
        assertEquals(MapListSort.Votes, restarted.mapListSort().first())
        assertNull(repository.sortName(SortScope.CompareMaps).first())
    }

    @Test
    fun `unknown stored map sort reads as newest`() = runTest {
        repository.setSortName(SortScope.Maps, "Removed")

        assertEquals(MapListSort.Newest, repository.mapListSort().first())
    }

    @Test
    fun `only common goes from null to true to false`() = runTest {
        assertNull(repository.compareOnlyCommon.first())

        repository.setCompareOnlyCommon(true)
        assertEquals(true, repository.compareOnlyCommon.first())

        repository.setCompareOnlyCommon(false)
        assertEquals(false, repository.compareOnlyCommon.first())
    }

    @Test
    fun `leaderboard country goes from null to true to false and survives a restart`() = runTest {
        assertNull(repository.leaderboardCountry.first())

        repository.setLeaderboardCountry(true)
        assertEquals(true, repository.leaderboardCountry.first())
        assertEquals(true, DataStoreListPreferencesRepository(dataStore, RecordingDataLog()).leaderboardCountry.first())

        repository.setLeaderboardCountry(false)
        assertEquals(false, repository.leaderboardCountry.first())
    }

    @Test
    fun `clan history goes from null to expanded to collapsed and survives a restart`() = runTest {
        assertNull(repository.clanHistoryExpanded.first())

        repository.setClanHistoryExpanded(true)
        assertEquals(true, repository.clanHistoryExpanded.first())
        val restarted = DataStoreListPreferencesRepository(dataStore, RecordingDataLog())
        assertEquals(true, restarted.clanHistoryExpanded.first())
        assertNull(repository.leaderboardCountry.first())

        repository.setClanHistoryExpanded(false)
        assertEquals(false, repository.clanHistoryExpanded.first())
    }

    @Test
    fun `profile history survives a restart and is separate from the clan one`() = runTest {
        assertNull(repository.profileHistoryExpanded.first())

        repository.setProfileHistoryExpanded(true)
        assertEquals(true, repository.profileHistoryExpanded.first())
        val restarted = DataStoreListPreferencesRepository(dataStore, RecordingDataLog())
        assertEquals(true, restarted.profileHistoryExpanded.first())
        assertNull(repository.clanHistoryExpanded.first())

        repository.setClanHistoryExpanded(true)
        repository.setProfileHistoryExpanded(false)
        assertEquals(false, repository.profileHistoryExpanded.first())
        assertEquals(true, repository.clanHistoryExpanded.first())
    }

    @Test
    fun `corrupted storage reads as nothing saved`() = runTest {
        val storage = FailingPreferences(CorruptionException("corrupted"))
        val broken = DataStoreListPreferencesRepository(storage, RecordingDataLog())

        assertNull(broken.sortName(SortScope.Scores).first())
        assertNull(broken.compareOnlyCommon.first())
        assertNull(broken.leaderboardCountry.first())
        assertNull(broken.clanHistoryExpanded.first())
        assertNull(broken.profileHistoryExpanded.first())
    }

    @Test
    fun `programming errors are not swallowed`() = runTest {
        val storage = FailingPreferences(IllegalStateException("bug"))
        val broken = DataStoreListPreferencesRepository(storage, RecordingDataLog())

        val failure = runCatching { broken.sortName(SortScope.Scores).first() }.exceptionOrNull()

        assertTrue(failure is IllegalStateException, "expected IllegalStateException but was $failure")
    }

    @Test
    fun `failed writes are logged and do not throw`() = runTest {
        val log = RecordingDataLog()
        val failing = DataStoreListPreferencesRepository(WriteFailingPreferences(IOException("disk is full")), log)

        failing.setSortName(SortScope.Scores, "Pp")
        failing.setCompareOnlyCommon(true)
        failing.setLeaderboardCountry(true)
        failing.setClanHistoryExpanded(true)
        failing.setProfileHistoryExpanded(true)
        failing.setClanSort(ClanSort.Pp)

        assertEquals(6, log.warnings.size)
    }
}

/** DataStore, чтение которого сразу падает с [error]; запись не используется. */
private class FailingPreferences(private val error: Throwable) : DataStore<Preferences> {
    override val data: Flow<Preferences> = flow { throw error }

    override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences): Preferences =
        error("not used")
}
