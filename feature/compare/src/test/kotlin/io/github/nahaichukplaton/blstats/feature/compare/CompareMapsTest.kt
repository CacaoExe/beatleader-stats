package io.github.nahaichukplaton.blstats.feature.compare

import io.github.nahaichukplaton.blstats.core.model.ComparisonResult
import io.github.nahaichukplaton.blstats.core.model.ComparisonSide
import io.github.nahaichukplaton.blstats.core.model.MapComparison
import io.github.nahaichukplaton.blstats.core.model.Score
import io.github.nahaichukplaton.blstats.core.testing.data.SampleData
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import java.time.Duration
import java.time.Instant

class CompareMapsTest {
    // Alice играла три карты (скоры 1–3), Bob — вторую и третью (скоры 4–5).
    private val aliceOnFirst = SampleData.scores[0]
    private val aliceOnSecond = SampleData.scores[1]
    private val aliceOnThird = SampleData.scores[2]
    private val bobOnSecond = SampleData.scores[3]
    private val bobOnThird = SampleData.scores[4]

    private fun row(scoreA: Score?, scoreB: Score?): MapComparison {
        val any = checkNotNull(scoreA ?: scoreB)
        return MapComparison(any.map, any.difficulty, scoreA, scoreB)
    }

    private val onlyAlice = row(aliceOnFirst, null)
    private val second = row(aliceOnSecond, bobOnSecond)
    private val third = row(aliceOnThird, bobOnThird)
    private val maps = listOf(onlyAlice, second, third)

    @Test
    fun `highlight is offered for both players in slot order`() {
        val options = second.highlightOptions(nameA = "Alice", nameB = "Bob")

        assertEquals(listOf(HighlightOption("Alice", aliceOnSecond), HighlightOption("Bob", bobOnSecond)), options)
    }

    @Test
    fun `highlight is offered only for scores that exist and have a replay`() {
        val withoutReplay = row(aliceOnSecond.copy(hasReplay = false), bobOnSecond)

        assertEquals(listOf(HighlightOption("Alice", aliceOnFirst)), onlyAlice.highlightOptions("Alice", "Bob"))
        assertEquals(listOf(HighlightOption("Bob", bobOnSecond)), withoutReplay.highlightOptions("Alice", "Bob"))
    }

    @Test
    fun `only common maps are shown when the filter is on`() {
        assertEquals(setOf(second, third), sortedMaps(maps, MapSort.Date, onlyCommon = true).toSet())
        assertEquals(3, sortedMaps(maps, MapSort.Date, onlyCommon = false).size)
    }

    @Test
    fun `sorting by difference puts the biggest gap first and one-sided maps last`() {
        // Вторая карта: разница 2,07 п. п., третья: 0,46 п. п.
        assertEquals(
            listOf(second, third, onlyAlice),
            sortedMaps(maps, MapSort.AccuracyDiff, onlyCommon = false),
        )
    }

    @Test
    fun `difference is compared by size, not by sign`() {
        val bobAhead = row(aliceOnThird, bobOnThird.copy(accuracy = aliceOnThird.accuracy + 0.05))

        assertEquals(
            listOf(bobAhead, second),
            sortedMaps(listOf(second, bobAhead), MapSort.AccuracyDiff, onlyCommon = true),
        )
    }

    @Test
    fun `sorting by pp uses the first player and puts maps without their score last`() {
        val onlyBob = row(null, bobOnSecond)

        // PP Alice: первая 356,4, вторая 301,7, третья 0 (нерейтинговая).
        assertEquals(
            listOf(onlyAlice, second, third, onlyBob),
            sortedMaps(listOf(onlyBob, third, second, onlyAlice), MapSort.PpA, onlyCommon = false),
        )
    }

    @Test
    fun `sorting by date puts the map with the newest score of either player first`() {
        val oldBoth = row(aliceOnSecond.copy(postedAt = day(1)), bobOnSecond.copy(postedAt = day(2)))
        // Alice играла давно, но Bob — недавно: карта свежая.
        val newByBob = row(aliceOnThird.copy(postedAt = day(1)), bobOnThird.copy(postedAt = day(5)))
        val onlyAliceRecent = row(aliceOnFirst.copy(postedAt = day(4)), null)

        assertEquals(
            listOf(newByBob, onlyAliceRecent, oldBoth),
            sortedMaps(listOf(oldBoth, onlyAliceRecent, newByBob), MapSort.Date, onlyCommon = false),
        )
    }

    @Test
    fun `maps with the same date keep their order`() {
        val first = row(aliceOnSecond.copy(postedAt = day(3)), bobOnSecond.copy(postedAt = day(3)))
        val secondSameDay = row(aliceOnThird.copy(postedAt = day(3)), null)

        assertEquals(
            listOf(first, secondSameDay),
            sortedMaps(listOf(first, secondSameDay), MapSort.Date, onlyCommon = false),
        )
    }

    private fun day(number: Long): Instant = Instant.parse("2026-11-01T12:00:00Z").plus(Duration.ofDays(number))

    @Test
    fun `sorting by accuracy uses the first player and puts maps without their score last`() {
        val onlyBob = row(null, bobOnSecond)
        val low = row(aliceOnSecond.copy(accuracy = 0.90), bobOnSecond)
        val high = row(aliceOnThird.copy(accuracy = 0.99), bobOnThird)

        assertEquals(
            listOf(high, low, onlyBob),
            sortedMaps(listOf(onlyBob, low, high), MapSort.Accuracy, onlyCommon = false),
        )
    }

    @Test
    fun `sorting by stars puts the hardest map first and unranked maps last`() {
        fun withStars(stars: Double?) = row(aliceOnSecond, bobOnSecond).let {
            it.copy(difficulty = it.difficulty.copy(stars = stars, ranked = stars != null))
        }
        val easy = withStars(3.0)
        val hard = withStars(9.5)
        val unranked = withStars(null)

        assertEquals(
            listOf(hard, easy, unranked),
            sortedMaps(listOf(unranked, easy, hard), MapSort.Stars, onlyCommon = false),
        )
    }

    @Test
    fun `sorting by rank puts the best place of the first player first`() {
        val onlyBob = row(null, bobOnSecond)
        val first = row(aliceOnFirst.copy(rank = 1), null)
        val fifth = row(aliceOnSecond.copy(rank = 5), bobOnSecond)
        val tenth = row(aliceOnThird.copy(rank = 10), bobOnThird)

        assertEquals(
            listOf(first, fifth, tenth, onlyBob),
            sortedMaps(listOf(onlyBob, tenth, first, fifth), MapSort.Rank, onlyCommon = false),
        )
    }

    @Test
    fun `sorting by rank keeps maps with an unknown rank at the end`() {
        val unknown = row(aliceOnFirst.copy(rank = 0), null)
        val fifth = row(aliceOnSecond.copy(rank = 5), bobOnSecond)
        val tenth = row(aliceOnThird.copy(rank = 10), bobOnThird)

        assertEquals(
            listOf(fifth, tenth, unknown),
            sortedMaps(listOf(unknown, tenth, fifth), MapSort.Rank, onlyCommon = false),
        )
    }

    @Test
    fun `sorting by mistakes uses all mistakes of the first player`() {
        val clean = row(aliceOnFirst.copy(missedNotes = 0, badCuts = 0, bombCuts = 0, wallsHit = 0), null)
        // Промахов меньше, но бомбы и стены в сумме дают больше всех.
        val bombs = row(aliceOnSecond.copy(missedNotes = 1, badCuts = 0, bombCuts = 4, wallsHit = 3), bobOnSecond)
        val misses = row(aliceOnThird.copy(missedNotes = 5, badCuts = 0, bombCuts = 0, wallsHit = 0), bobOnThird)

        assertEquals(
            listOf(bombs, misses, clean),
            sortedMaps(listOf(clean, misses, bombs), MapSort.Mistakes, onlyCommon = false),
        )
    }

    @Test
    fun `sorting by pauses puts the most paused score of the first player first`() {
        val onlyBob = row(null, bobOnSecond)
        val few = row(aliceOnFirst.copy(pauses = 1), null)
        val many = row(aliceOnSecond.copy(pauses = 7), bobOnSecond)

        assertEquals(
            listOf(many, few, onlyBob),
            sortedMaps(listOf(onlyBob, few, many), MapSort.Pauses, onlyCommon = false),
        )
    }

    private fun named(name: String = "Song", author: String = "Artist", mapper: String = "Mapper"): MapComparison {
        val base = row(aliceOnSecond, bobOnSecond)
        return base.copy(map = base.map.copy(name = name, author = author, mapper = mapper))
    }

    @Test
    fun `search matches name, author or mapper ignoring case`() {
        val love = named(name = "Love Sux")
        val camellia = named(author = "Camellia")
        val jabob = named(mapper = "Jabob")
        val other = named()
        val all = listOf(love, camellia, jabob, other)

        assertEquals(listOf(love), sortedMaps(all, MapSort.Date, onlyCommon = false, query = "LOVE"))
        assertEquals(listOf(camellia), sortedMaps(all, MapSort.Date, onlyCommon = false, query = "camellia"))
        assertEquals(listOf(jabob), sortedMaps(all, MapSort.Date, onlyCommon = false, query = "jab"))
    }

    @Test
    fun `blank search shows all maps`() {
        assertEquals(3, sortedMaps(maps, MapSort.Date, onlyCommon = false, query = "   ").size)
    }

    @Test
    fun `search applies on top of the only-common filter`() {
        val commonLove = named(name = "Love Sux")
        val onlyAliceLove = row(aliceOnFirst, null).let { it.copy(map = it.map.copy(name = "Love Me")) }

        assertEquals(
            listOf(commonLove),
            sortedMaps(listOf(onlyAliceLove, commonLove), MapSort.Date, onlyCommon = true, query = "love"),
        )
    }

    @Test
    fun `empty table explains a failed search separately from no common maps`() {
        assertEquals(NoMapsReason.NoCommon, noMapsReason("", onlyCommon = true, anyMaps = true))
        assertEquals(NoMapsReason.NoMatch, noMapsReason("x", onlyCommon = false, anyMaps = true))
        assertEquals(NoMapsReason.NoMatchOnlyCommon, noMapsReason("x", onlyCommon = true, anyMaps = true))
    }

    @Test
    fun `no maps at all is told apart from no common maps at any filter`() {
        assertEquals(NoMapsReason.NoMaps, noMapsReason("", onlyCommon = true, anyMaps = false))
        assertEquals(NoMapsReason.NoMaps, noMapsReason("", onlyCommon = false, anyMaps = false))
        assertEquals(NoMapsReason.NoMaps, noMapsReason("  ", onlyCommon = true, anyMaps = false))
    }

    @Test
    fun `higher value is better by default`() {
        assertEquals(ComparisonSide.A, betterSide(9120.5, 8600.0))
        assertEquals(ComparisonSide.B, betterSide(100.0, 200.0))
    }

    @Test
    fun `lower value is better for ranks`() {
        assertEquals(ComparisonSide.A, betterSide(8450.0, 9880.0, lowerIsBetter = true))
        assertEquals(ComparisonSide.B, betterSide(9880.0, 8450.0, lowerIsBetter = true))
    }

    @Test
    fun `equal or missing values have no better side`() {
        assertNull(betterSide(5.0, 5.0))
        assertNull(betterSide(null, 5.0))
        assertNull(betterSide(5.0, null))
    }

    @Test
    fun `swapped result exchanges players and scores`() {
        val result = ComparisonResult(SampleData.alice, SampleData.bob, maps)

        val swapped = result.swapped()

        assertEquals(SampleData.bob, swapped.playerA)
        assertEquals(SampleData.alice, swapped.playerB)
        assertEquals(bobOnSecond, swapped.maps[1].scoreA)
        assertEquals(aliceOnSecond, swapped.maps[1].scoreB)
        assertEquals(result.winsA, swapped.winsB)
        assertEquals(result.winsB, swapped.winsA)
        assertEquals(result, swapped.swapped())
    }
}
