package io.github.nahaichukplaton.blstats.feature.maps.playlists

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import io.github.nahaichukplaton.blstats.core.testing.data.SampleData
import io.github.nahaichukplaton.blstats.feature.maps.description.limitDescription
import io.github.nahaichukplaton.blstats.feature.maps.description.plainDescription
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Переход на страницу плейлиста без экрана: ему нужен Hilt. */
@RunWith(RobolectricTestRunner::class)
class PlaylistsNavigationTest {
    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var navController: NavHostController

    private val playlist = SampleData.featuredPlaylists.first()

    @Before
    fun start() {
        composeRule.setContent {
            navController = rememberNavController()
            NavHost(navController, startDestination = Start) {
                composable(Start) {}
                composable<PlaylistDestination> {}
            }
        }
    }

    private fun current(): NavBackStackEntry = checkNotNull(navController.currentBackStackEntry)

    @Test
    fun `a double tap opens the playlist once`() {
        composeRule.runOnIdle {
            navController.navigateToPlaylist(playlist)
            navController.navigateToPlaylist(playlist)
        }
        composeRule.runOnIdle {
            navController.popBackStack()
            assertEquals(Start, current().destination.route)
        }
    }

    @Test
    fun `any texts reach the page unchanged`() {
        val odd = playlist.copy(
            title = "50% off / what? #1 & \"more\" 春",
            description = "One\ntwo & three? 100% #4 = {x} \uD83D\uDD25 https://x.y/a?b=c&d=%20",
            coverUrl = "https://cdn.example.com/a b.webp?x=1&y=2",
            owner = "a/b?c=d",
        )
        val empty = playlist.copy(title = "", description = "", coverUrl = null, owner = "")
        val long = playlist.copy(description = "слово \n".repeat(MaxDescriptionLength))

        listOf(odd, empty, long).forEach { value ->
            composeRule.runOnIdle { navController.navigateToPlaylist(value) }
            composeRule.runOnIdle {
                assertEquals(PlaylistDestination(value), current().toRoute<PlaylistDestination>())
                // Эти же аргументы читает ViewModel, и их же система сохраняет при выгрузке приложения.
                val saved = current().savedStateHandle
                assertEquals(value.id, saved[PlaylistDestination.ARG_ID])
                assertEquals(value.title, saved[PlaylistDestination.ARG_TITLE])
                assertEquals(value.owner, saved[PlaylistDestination.ARG_OWNER])
                assertEquals(value.coverUrl, saved[PlaylistDestination.ARG_COVER_URL])
                val description = limitDescription(plainDescription(value.description), MaxDescriptionLength)
                assertEquals(description, saved[PlaylistDestination.ARG_DESCRIPTION])
                navController.popBackStack()
            }
        }
    }

    @Test
    fun `description reaches the page as plain text`() {
        val html = playlist.copy(description = "<p>About\u200B it &amp; <b>more</b></p>")

        assertEquals("About it & more", PlaylistDestination(html).description)
    }

    private companion object {
        const val Start = "start"
    }
}
