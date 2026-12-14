package io.github.nahaichukplaton.blstats.feature.scores.list

import io.github.nahaichukplaton.blstats.core.model.ScoreSort
import io.github.nahaichukplaton.blstats.core.testing.data.SampleData
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class ScoreDetailTest {
    private val score = SampleData.scores.first()

    @Test
    fun `only sorts hidden on the card add a detail`() {
        assertEquals(ScoreDetail.Date(score.postedAt), ScoreSort.Recent.detailOf(score))
        assertEquals(ScoreDetail.Rank(score.rank), ScoreSort.Rank.detailOf(score))
        assertEquals(ScoreDetail.Pauses(score.pauses), ScoreSort.Pauses.detailOf(score))
        listOf(ScoreSort.Top, ScoreSort.Accuracy, ScoreSort.Stars, ScoreSort.Mistakes).forEach {
            assertNull(it.detailOf(score), "$it")
        }
    }
}
