package io.github.nahaichukplaton.blstats.myprofile

import app.cash.turbine.test
import io.github.nahaichukplaton.blstats.core.testing.repository.FakeMyProfileRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class MyProfileViewModelTest {
    @BeforeEach
    fun setUp() {
        Dispatchers.setMain(StandardTestDispatcher())
    }

    @AfterEach
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `starts loading until the storage answers`() = runTest {
        MyProfileViewModel(FakeMyProfileRepository()).uiState.test {
            assertEquals(MyProfileUiState.Loading, awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `nothing pinned gives the not pinned state`() = runTest {
        MyProfileViewModel(FakeMyProfileRepository()).uiState.test {
            assertEquals(MyProfileUiState.Loading, awaitItem())
            assertEquals(MyProfileUiState.NotPinned, awaitItem())
        }
    }

    @Test
    fun `pinned player id is exposed`() = runTest {
        MyProfileViewModel(FakeMyProfileRepository(initialPlayerId = "76561190000000001")).uiState.test {
            assertEquals(MyProfileUiState.Loading, awaitItem())
            assertEquals(MyProfileUiState.Pinned("76561190000000001"), awaitItem())
        }
    }

    @Test
    fun `state follows pinning, replacing and unpinning`() = runTest {
        val repository = FakeMyProfileRepository()
        MyProfileViewModel(repository).uiState.test {
            assertEquals(MyProfileUiState.Loading, awaitItem())
            assertEquals(MyProfileUiState.NotPinned, awaitItem())

            repository.setMyPlayerId("76561190000000001")
            assertEquals(MyProfileUiState.Pinned("76561190000000001"), awaitItem())

            repository.setMyPlayerId("76561190000000002")
            assertEquals(MyProfileUiState.Pinned("76561190000000002"), awaitItem())

            repository.setMyPlayerId(null)
            assertEquals(MyProfileUiState.NotPinned, awaitItem())
        }
    }
}
