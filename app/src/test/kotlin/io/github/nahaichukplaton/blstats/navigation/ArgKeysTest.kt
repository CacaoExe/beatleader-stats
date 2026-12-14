package io.github.nahaichukplaton.blstats.navigation

import io.github.nahaichukplaton.blstats.feature.profile.navigation.ProfileDestination
import io.github.nahaichukplaton.blstats.feature.scores.list.ScoresViewModel
import io.github.nahaichukplaton.blstats.feature.search.SearchViewModel
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class ArgKeysTest {
    @Test
    fun `scores section reads the player id under the profile argument name`() {
        assertEquals(ProfileDestination.ARG_PLAYER_ID, ScoresViewModel.ARG_PLAYER_ID)
    }

    @Test
    fun `search reads the following flag under the leaderboard argument name`() {
        assertEquals(SearchViewModel.ARG_SHOW_FOLLOWING, LeaderboardDestination::showFollowing.name)
    }
}
