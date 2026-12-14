package io.github.nahaichukplaton.blstats.widget

import io.github.nahaichukplaton.blstats.core.data.repository.PinnedComparison
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class CompareWidgetTargetsTest {
    private val pin = PinnedComparison("1", "2")

    @Test
    fun `no compare widget or no pin means nothing to refresh`() {
        val none = CompareTargets(emptyList(), null, emptySet())
        val config = mapOf(7 to CompareWidgetConfig())

        assertEquals(none, compareWidgetTargets(emptyList(), emptyMap(), pin, "1", emptyList()))
        val gone = compareWidgetTargets(emptyList(), config, pin, "1", emptyList())
        assertEquals(none.copy(staleConfigIds = setOf(7)), gone)
        assertEquals(none, compareWidgetTargets(listOf(5), emptyMap(), null, "1", emptyList()))
    }

    @Test
    fun `both players of the pair are refreshed and the opponent score is wanted`() {
        val targets = compareWidgetTargets(listOf(5), emptyMap(), pin, "1", emptyList())

        assertEquals(listOf("1", "2"), targets.profiles)
        assertEquals(CompareScoreTarget(opponentId = "2", meId = "1"), targets.opponent)
    }

    @Test
    fun `the opponent is the other member when I am B`() {
        val targets = compareWidgetTargets(listOf(5), emptyMap(), pin, "2", emptyList())

        assertEquals(CompareScoreTarget(opponentId = "1", meId = "2"), targets.opponent)
    }

    @Test
    fun `an opponent whose latest score a profile widget refreshed is not asked again`() {
        val targets = compareWidgetTargets(
            listOf(5),
            emptyMap(),
            pin,
            "1",
            alreadyRefreshed = listOf("2"),
            alreadyScored = setOf("2"),
        )

        assertEquals(CompareScoreTarget(opponentId = "2", meId = "1", refreshLatest = false), targets.opponent)
    }

    @Test
    fun `a player already refreshed for a profile widget costs nothing`() {
        val targets = compareWidgetTargets(listOf(5), emptyMap(), pin, "1", alreadyRefreshed = listOf("1"))

        assertEquals(listOf("2"), targets.profiles)
    }

    @Test
    fun `the pair shares the player limit with profile widgets`() {
        val busy = (10..18).map { it.toString() } + "1"

        val targets = compareWidgetTargets(listOf(5), emptyMap(), pin, "1", alreadyRefreshed = busy)

        assertEquals(emptyList<String>(), targets.profiles)
        // Соперник не вошёл в лимит: его скор не обновляем.
        assertNull(targets.opponent)
    }

    @Test
    fun `the score is not refreshed when no widget shows it`() {
        val configs = mapOf(5 to CompareWidgetConfig(showLastScore = false))

        assertNull(compareWidgetTargets(listOf(5), configs, pin, "1", emptyList()).opponent)
    }

    @Test
    fun `one widget that shows the score is enough`() {
        val configs = mapOf(5 to CompareWidgetConfig(showLastScore = false), 6 to CompareWidgetConfig())

        assertEquals("2", compareWidgetTargets(listOf(5, 6), configs, pin, "1", emptyList()).opponent?.opponentId)
    }

    @Test
    fun `configs of widgets that are gone are stale`() {
        val configs = mapOf(5 to CompareWidgetConfig(), 9 to CompareWidgetConfig())

        assertEquals(setOf(9), compareWidgetTargets(listOf(5), configs, pin, "1", emptyList()).staleConfigIds)
    }
}
