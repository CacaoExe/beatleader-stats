package io.github.nahaichukplaton.blstats.feature.scores.details

import io.github.nahaichukplaton.blstats.core.model.Difficulty
import io.github.nahaichukplaton.blstats.core.model.MapDifficulty
import io.github.nahaichukplaton.blstats.core.model.Score
import io.github.nahaichukplaton.blstats.core.testing.data.SampleData
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
class ScoreShareTest {
    private val resources get() = RuntimeEnvironment.getApplication().resources

    private val ranked = SampleData.scores.first().copy(
        id = 42L,
        difficulty = MapDifficulty(Difficulty.ExpertPlus, mode = "Standard", stars = 10.2, ranked = true),
        accuracy = 0.9551,
        pp = 786.57,
        rank = 12,
    ).let { it.copy(map = it.map.copy(name = "Empires")) }

    private fun text(
        score: Score = ranked,
        player: String? = "Alice",
    ) = scoreShareText(resources, score, player)

    @Test
    fun `ranked score has accuracy pp rank and replay link`() {
        assertEquals(
            "Alice — Empires [Expert+]\n95.51% · 786.57pp · #12\nhttps://replay.beatleader.com/?scoreId=42",
            text(),
        )
    }

    @Test
    fun `unranked score omits pp`() {
        assertEquals(
            "Alice — Empires [Expert+]\n95.51% · #12\nhttps://replay.beatleader.com/?scoreId=42",
            text(ranked.copy(pp = 0.0)),
        )
    }

    @Test
    fun `unknown rank is omitted`() {
        assertEquals(
            "Alice — Empires [Expert+]\n95.51% · 786.57pp\nhttps://replay.beatleader.com/?scoreId=42",
            text(ranked.copy(rank = 0)),
        )
    }

    @Test
    fun `missing or blank player name drops the prefix`() {
        assertEquals(
            "Empires [Expert+]\n95.51% · 786.57pp · #12\nhttps://replay.beatleader.com/?scoreId=42",
            text(player = null),
        )
        assertEquals("Empires [Expert+]", text(player = "  ").lineSequence().first())
    }

    @Test
    @Config(qualifiers = "de")
    fun `numbers ignore the device locale`() {
        assertEquals("95.51% · 786.57pp · #12", scoreShareText(resources, ranked, "Alice").lines()[1])
    }

    @Test
    fun `score without a replay has no replay link`() {
        assertEquals("Alice — Empires [Expert+]\n95.51% · 786.57pp · #12", text(ranked.copy(hasReplay = false)))
    }
}
