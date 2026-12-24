package io.github.nahaichukplaton.blstats.feature.scores.list

import androidx.compose.runtime.SideEffect
import androidx.compose.ui.test.junit4.createComposeRule
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
class ScoreDetailTextTest {
    @get:Rule
    val composeRule = createComposeRule()

    private fun pauseTexts(vararg counts: Int): List<String> = texts(counts.map { ScoreDetail.Pauses(it) })

    private fun texts(details: List<ScoreDetail>): List<String> {
        val texts = mutableListOf<String>()
        composeRule.setContent {
            val current = details.map { it.text() }
            SideEffect {
                texts.clear()
                texts.addAll(current)
            }
        }
        composeRule.waitForIdle()
        return texts
    }

    // Строки английские, а формы множественного числа Android выбирает по языку системы.
    @Test
    @Config(qualifiers = "uk-rUA")
    fun `english pauses ignore the plural rules of a Ukrainian system`() {
        assertEquals(
            listOf("0 pauses", "1 pause", "2 pauses", "11 pauses", "21 pauses", "101 pauses"),
            pauseTexts(0, 1, 2, 11, 21, 101),
        )
    }

    @Test
    @Config(qualifiers = "ja-rJP")
    fun `one pause is singular where the system language has no singular form`() {
        assertEquals(listOf("1 pause", "2 pauses"), pauseTexts(1, 2))
    }

    @Test
    fun `an unknown rank is a dash and a known one is unchanged`() {
        assertEquals(
            listOf("#3 on the map", "#— on the map"),
            texts(listOf(ScoreDetail.Rank(3), ScoreDetail.Rank(0))),
        )
    }
}
