package io.github.nahaichukplaton.blstats.feature.profile

import io.github.nahaichukplaton.blstats.core.testing.data.SampleData
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import java.util.Locale

class ProfileMetricsTest {
    private val en = Locale.US
    private val alice = SampleData.alice

    @Test
    fun `hero holds pp and global rank in that order`() {
        val hero = heroMetrics(alice, en)

        assertEquals(listOf(R.string.profile_metric_pp, R.string.profile_metric_rank), hero.map { it.label })
        assertEquals("#8,450", hero[1].value)
    }

    @Test
    fun `details hold country rank first and omit the stats rows when stats are missing`() {
        val withStats = detailMetrics(alice, en)
        val withoutStats = detailMetrics(alice.copy(stats = null), en)

        assertEquals(
            listOf(
                R.string.profile_metric_country_rank,
                R.string.profile_metric_accuracy,
                R.string.profile_metric_top_pp,
                R.string.profile_metric_plays,
                R.string.profile_metric_ranked_plays,
            ),
            withStats.map { it.label },
        )
        assertEquals(listOf(R.string.profile_metric_country_rank), withoutStats.map { it.label })
        assertNull(withoutStats.single().change)
    }

    @Test
    fun `week change is attached to pp, global rank and country rank only`() {
        val hero = heroMetrics(alice, en)
        val details = detailMetrics(alice, en)

        assertNotNull(hero[0].change)
        assertNotNull(hero[1].change)
        assertNotNull(details[0].change)
        details.drop(1).forEach { assertNull(it.change, "no change for ${it.label}") }
    }
}
