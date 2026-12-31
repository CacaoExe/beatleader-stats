package io.github.nahaichukplaton.blstats.navigation

import io.github.nahaichukplaton.blstats.feature.maps.events.EventDestination
import io.github.nahaichukplaton.blstats.feature.maps.navigation.MapDestination
import io.github.nahaichukplaton.blstats.feature.maps.navigation.MapListDestination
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

    @Test
    fun `map list reads the section under its argument name`() {
        assertEquals(MapListDestination.ARG_SECTION, MapListDestination::section.name)
    }

    @Test
    fun `map page reads the map under its argument names`() {
        assertEquals(MapDestination.ARG_HASH, MapDestination::hash.name)
        assertEquals(MapDestination.ARG_NAME, MapDestination::name.name)
        assertEquals(MapDestination.ARG_AUTHOR, MapDestination::author.name)
        assertEquals(MapDestination.ARG_MAPPER, MapDestination::mapper.name)
        assertEquals(MapDestination.ARG_COVER_URL, MapDestination::coverUrl.name)
    }

    @Test
    fun `event page reads the event under its argument names`() {
        assertEquals(EventDestination.ARG_ID, EventDestination::id.name)
        assertEquals(EventDestination.ARG_NAME, EventDestination::name.name)
        assertEquals(EventDestination.ARG_IMAGE_URL, EventDestination::imageUrl.name)
        assertEquals(EventDestination.ARG_ENDS_AT, EventDestination::endsAt.name)
        assertEquals(EventDestination.ARG_PLAYLIST_ID, EventDestination::playlistId.name)
        assertEquals(EventDestination.ARG_SCORE_UNIT, EventDestination::scoreUnit.name)
        assertEquals(EventDestination.ARG_DESCRIPTION, EventDestination::description.name)
    }
}
