package io.github.nahaichukplaton.blstats.widget

import io.github.nahaichukplaton.blstats.core.data.repository.CachedScoreOnMap
import io.github.nahaichukplaton.blstats.core.data.repository.PinnedComparison
import io.github.nahaichukplaton.blstats.core.model.Player
import io.github.nahaichukplaton.blstats.core.model.Score
import io.github.nahaichukplaton.blstats.core.testing.data.SampleData
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.Instant
import java.util.Locale

class CompareWidgetStateTest {
    private val alice = SampleData.alice
    private val bob = SampleData.bob
    private val pin = PinnedComparison(alice.id, bob.id)

    // Последний скор Боба и скор Алисы на той же карте.
    private val bobScore = SampleData.scores.first { it.id == 4L }
    private val aliceScore = SampleData.scores.first { it.id == 2L }

    @Suppress("LongParameterList")
    private fun state(
        pin: PinnedComparison? = this.pin,
        myId: String? = alice.id,
        a: Player? = alice,
        b: io.github.nahaichukplaton.blstats.core.model.Player? = bob,
        wins: CompareWins? = null,
        score: Score? = null,
        mine: CachedScoreOnMap? = null,
        updatedAt: Instant? = null,
    ) = compareWidgetState(pin, myId, a, b, Locale.US, wins, score, mine, updatedAt)

    @Test
    fun `nothing pinned shows the pin prompt`() {
        assertEquals(CompareWidgetState.NoPin, state(pin = null))
    }

    @Test
    fun `a pinned pair whose profiles are not loaded or do not match is loading`() {
        assertEquals(CompareWidgetState.Loading, state(a = null))
        assertEquals(CompareWidgetState.Loading, state(b = null))
        assertEquals(CompareWidgetState.Loading, state(a = bob, b = alice))
    }

    @Test
    fun `players keep the pinned order and show pp and rank`() {
        val ready = state() as CompareWidgetState.Ready

        val aliceWeekly = WidgetChange("+70.50", WidgetTrend.Up, "70.50")
        val bobWeekly = WidgetChange("\u221210.00", WidgetTrend.Down, "10.00")

        assertEquals(ComparePlayer(alice.id, "Alice", "9,120.50", "#8,450", null, aliceWeekly), ready.a)
        assertEquals(ComparePlayer(bob.id, "Bob", "8,600.00", "#9,880", null, bobWeekly), ready.b)
    }

    @Test
    fun `a player without a rank gets a dash`() {
        val ready = state(b = bob.copy(rank = 0)) as CompareWidgetState.Ready

        assertEquals("#8,450", ready.a.rank)
        assertEquals("#—", ready.b.rank)
    }

    @Test
    fun `the pp difference is signed relative to me`() {
        val ahead = state() as CompareWidgetState.Ready
        val behind = state(myId = bob.id) as CompareWidgetState.Ready
        val bLeads = state(pin = PinnedComparison(bob.id, alice.id), a = bob, b = alice, myId = alice.id)
            as CompareWidgetState.Ready

        assertEquals(WidgetChange("+520.50", WidgetTrend.Up, "520.50"), ahead.ppDifference)
        assertEquals(CompareSide.A, ahead.leader)
        // I am Bob and Alice leads: the difference is negative for me.
        assertEquals(WidgetChange("\u2212520.50", WidgetTrend.Down, "520.50"), behind.ppDifference)
        assertEquals(CompareSide.A, behind.leader)
        // I am Alice (right side) and lead: positive.
        assertEquals(CompareSide.B, bLeads.leader)
        assertEquals("+520.50", bLeads.ppDifference.text)
    }

    @Test
    fun `the difference keeps the unsigned number and the direction for me`() {
        val ahead = state() as CompareWidgetState.Ready
        val behind = state(myId = bob.id) as CompareWidgetState.Ready
        val tied = state(b = bob.copy(pp = alice.pp)) as CompareWidgetState.Ready
        // I am Alice on the right side and lead.
        val meB = state(pin = PinnedComparison(bob.id, alice.id), a = bob, b = alice, myId = alice.id)
            as CompareWidgetState.Ready

        assertEquals(WidgetTrend.Up to "520.50", ahead.ppDifference.trend to ahead.ppDifference.amount)
        assertEquals(WidgetTrend.Down to "520.50", behind.ppDifference.trend to behind.ppDifference.amount)
        assertEquals(WidgetTrend.Flat to "0.00", tied.ppDifference.trend to tied.ppDifference.amount)
        assertEquals(WidgetTrend.Up to "520.50", meB.ppDifference.trend to meB.ppDifference.amount)
    }

    @Test
    fun `each player gets their own weekly pp change and none without stats`() {
        val ready = state() as CompareWidgetState.Ready
        val lost = state(a = alice.copy(stats = null)) as CompareWidgetState.Ready

        assertEquals(WidgetChange("+70.50", WidgetTrend.Up, "70.50"), ready.a.weeklyPp)
        assertEquals(WidgetChange("\u221210.00", WidgetTrend.Down, "10.00"), ready.b.weeklyPp)
        assertNull(lost.a.weeklyPp)
        assertEquals(WidgetTrend.Down, lost.b.weeklyPp?.trend)
    }

    @Test
    fun `without me in the pair the difference is read from the left player`() {
        val ready = state(myId = "999") as CompareWidgetState.Ready

        assertEquals("+520.50", ready.ppDifference.text)
    }

    @Test
    fun `equal pp has no leader`() {
        val ready = state(b = bob.copy(pp = alice.pp)) as CompareWidgetState.Ready

        assertNull(ready.leader)
        assertEquals(WidgetChange("0.00", WidgetTrend.Flat, "0.00"), ready.ppDifference)
    }

    @Test
    fun `wins are written as a score and are absent without a cached comparison`() {
        assertEquals("23 : 17", (state(wins = CompareWins(23, 17)) as CompareWidgetState.Ready).wins)
        assertNull((state() as CompareWidgetState.Ready).wins)
    }

    @Test
    fun `the opponent is the pair member that is not me`() {
        val asA = state(myId = alice.id) as CompareWidgetState.Ready
        val asB = state(myId = bob.id) as CompareWidgetState.Ready

        assertEquals(bob.id, asA.opponentId)
        assertEquals(alice.id, asA.meId)
        assertEquals(alice.id, asB.opponentId)
        assertEquals(bob.id, asB.meId)
    }

    @Test
    fun `when neither is me the opponent is B and the me side is A`() {
        for (myId in listOf("999", null)) {
            val ready = state(myId = myId) as CompareWidgetState.Ready

            assertEquals(bob.id, ready.opponentId)
            assertEquals(alice.id, ready.meId)
        }
    }

    @Test
    fun `the last score compares the opponent with my score on the map`() {
        val ready = state(score = bobScore, mine = CachedScoreOnMap.Played(aliceScore)) as CompareWidgetState.Ready

        val last = checkNotNull(ready.lastScore)
        assertEquals("91.05%", last.opponentAccuracy)
        assertEquals(
            CompareMyScore.Played("93.12%", WidgetChange("+2.07%", WidgetTrend.Up, "2.07%")),
            last.mine,
        )
    }

    @Test
    fun `a map I did not play is marked, an unknown one is not guessed`() {
        val notPlayed = state(score = bobScore, mine = CachedScoreOnMap.NotPlayed) as CompareWidgetState.Ready
        val unknown = state(score = bobScore, mine = CachedScoreOnMap.Unknown) as CompareWidgetState.Ready

        assertEquals(CompareMyScore.NotPlayed, notPlayed.lastScore?.mine)
        assertEquals(CompareMyScore.Unknown, unknown.lastScore?.mine)
    }

    @Test
    fun `my score being worse is a minus with the down trend`() {
        val worse = aliceScore.copy(accuracy = 0.9)

        val last = (state(score = bobScore, mine = CachedScoreOnMap.Played(worse)) as CompareWidgetState.Ready)
            .lastScore

        assertEquals(WidgetChange("−1.05%", WidgetTrend.Down, "1.05%"), (last?.mine as CompareMyScore.Played).diff)
    }

    @Test
    fun `a last score of someone else is dropped`() {
        val ready = state(score = aliceScore) as CompareWidgetState.Ready

        assertNull(ready.lastScore)
    }

    @Test
    fun `the refresh key identifies the ordered pair`() {
        assertEquals("compare_${alice.id}_${bob.id}", compareRefreshKey(pin))
    }

    @Test
    fun `tap targets fall back from the opponent score to the comparison to the app`() {
        val ready = state(score = bobScore) as CompareWidgetState.Ready
        val noScore = state() as CompareWidgetState.Ready
        val digits = PinnedComparison("1", "2")
        fun target(action: CompareTapAction, p: PinnedComparison?, s: CompareWidgetState) =
            compareTapTarget(CompareWidgetConfig(tapAction = action), p, s)

        assertEquals(TapTarget.App, target(CompareTapAction.OpenApp, pin, ready))
        assertEquals(TapTarget.Compare(alice.id, bob.id), target(CompareTapAction.OpenComparison, pin, ready))
        assertEquals(TapTarget.Score(4), target(CompareTapAction.OpenOpponentScore, pin, ready))
        assertEquals(TapTarget.Compare(alice.id, bob.id), target(CompareTapAction.OpenOpponentScore, pin, noScore))
        assertEquals(TapTarget.App, target(CompareTapAction.OpenComparison, null, CompareWidgetState.NoPin))
        assertEquals(TapTarget.Compare("1", "2"), target(CompareTapAction.OpenComparison, digits, noScore))
        assertEquals(
            TapTarget.App,
            target(CompareTapAction.OpenComparison, PinnedComparison("abc", "2"), noScore),
        )
        assertTrue(TapTarget.Compare("1", "2") != TapTarget.App)
    }
}
