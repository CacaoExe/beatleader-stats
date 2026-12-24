package io.github.nahaichukplaton.blstats.widget

import io.github.nahaichukplaton.blstats.core.designsystem.component.SkillValues
import io.github.nahaichukplaton.blstats.core.testing.data.SampleData
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import java.util.Locale

class WidgetStateTest {
    private val alice = SampleData.alice

    @Test
    fun `no pinned profile shows the pick prompt`() {
        assertEquals(WidgetState.NoProfile, widgetState(null, null, Locale.US))
        assertEquals(WidgetState.NoProfile, widgetState(null, alice, Locale.US))
    }

    @Test
    fun `a pinned profile that is not loaded yet shows loading`() {
        assertEquals(WidgetState.Loading, widgetState(alice.id, null, Locale.US))
        assertEquals(WidgetState.Loading, widgetState("someone-else", alice, Locale.US))
    }

    @Test
    fun `a loaded profile shows name, pp, rank and the weekly change`() {
        // Alice: 9120.5 pp (неделю назад 9050.0), ранг 8450 (неделю назад 8600).
        assertEquals(
            WidgetState.Profile(
                name = "Alice",
                pp = "9,120.50",
                rank = "#8,450",
                ppChange = WidgetChange("+70.50", WidgetTrend.Up, "70.50"),
                rankChange = WidgetChange("+150", WidgetTrend.Up, "150"),
                country = "🇺🇦 #210",
                skills = SkillValues(acc = 6100.0, tech = 820.5, pass = 2200.0),
            ),
            widgetState(alice.id, alice, Locale.US),
        )
    }

    @Test
    fun `losing pp and rank is shown with a minus and the down trend`() {
        val worse = alice.copy(pp = 9000.0, rank = 8700)

        val state = widgetState(alice.id, worse, Locale.US) as WidgetState.Profile

        assertEquals(WidgetChange("−50.00", WidgetTrend.Down, "50.00"), state.ppChange)
        assertEquals(WidgetChange("−100", WidgetTrend.Down, "100"), state.rankChange)
    }

    @Test
    fun `an unchanged value is flat`() {
        val same = alice.copy(pp = alice.stats!!.lastWeekPp, rank = alice.stats!!.lastWeekRank)

        val state = widgetState(alice.id, same, Locale.US) as WidgetState.Profile

        assertEquals(WidgetTrend.Flat, state.ppChange?.trend)
        assertEquals(WidgetTrend.Flat, state.rankChange?.trend)
    }

    @Test
    fun `a profile without weekly stats has no changes`() {
        val state = widgetState(alice.id, alice.copy(stats = null), Locale.US) as WidgetState.Profile

        assertNull(state.ppChange)
        assertNull(state.rankChange)
    }

    @Test
    fun `no rank a week ago means no rank change`() {
        val player = alice.copy(stats = alice.stats!!.copy(lastWeekRank = 0))

        assertNull((widgetState(alice.id, player, Locale.US) as WidgetState.Profile).rankChange)
    }

    @Test
    fun `an unknown rank is a dash without a change`() {
        val state = widgetState(alice.id, alice.copy(rank = 0), Locale.US) as WidgetState.Profile

        assertEquals("#—", state.rank)
        assertNull(state.rankChange)
    }

    @Test
    fun `the country is the flag and the country rank, or nothing when it is not set`() {
        fun country(player: io.github.nahaichukplaton.blstats.core.model.Player) =
            (widgetState(player.id, player, Locale.US) as WidgetState.Profile).country

        assertEquals("🇺🇦 #210", country(alice))
        assertEquals("🇺🇦", country(alice.copy(countryRank = 0)))
        assertNull(country(alice.copy(country = "not set")))
        assertNull(country(alice.copy(country = "")))
    }

    @Test
    fun `skills are hidden when every axis is zero or stats are missing`() {
        fun skills(player: io.github.nahaichukplaton.blstats.core.model.Player) =
            (widgetState(player.id, player, Locale.US) as WidgetState.Profile).skills

        assertNull(skills(alice.copy(stats = null)))
        assertNull(skills(alice.copy(stats = alice.stats!!.copy(accPp = 0.0, techPp = 0.0, passPp = 0.0))))
    }

    @Test
    fun `the last score and update time are carried along when they belong to the player`() {
        val score = SampleData.scores.first { it.playerId == alice.id }.copy(pp = 0.0)
        val at = java.time.Instant.parse("2026-12-01T10:00:00Z")

        val state = widgetState(alice.id, alice, Locale.US, score, at) as WidgetState.Profile

        assertEquals(score.id, state.lastScore?.scoreId)
        assertNull(state.lastScore?.pp)
        assertEquals(at, state.updatedAt)
        val foreign = widgetState(alice.id, alice, Locale.US, score.copy(playerId = "x")) as WidgetState.Profile
        assertNull(foreign.lastScore)
    }
}
