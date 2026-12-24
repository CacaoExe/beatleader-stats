package io.github.nahaichukplaton.blstats.feature.compare

import io.github.nahaichukplaton.blstats.core.model.ComparisonResult
import io.github.nahaichukplaton.blstats.core.model.ComparisonSide
import io.github.nahaichukplaton.blstats.core.model.MapComparison
import kotlin.math.abs

/**
 * Карты для таблицы.
 *
 * Карты, для которых значение сортировки неизвестно (играл только один, нет скора игрока A,
 * нерейтинговая при сортировке по звёздам), идут в конце. Сортировка устойчивая.
 *
 * @param onlyCommon оставить только карты, которые играли оба.
 * @param query поиск по названию, исполнителю и мапперу без учёта регистра; пустой или из пробелов — без поиска.
 */
internal fun sortedMaps(
    maps: List<MapComparison>,
    sort: MapSort,
    onlyCommon: Boolean,
    query: String = "",
): List<MapComparison> {
    val needle = query.trim()
    val visible = maps
        .filter { !onlyCommon || it.isCommon }
        .filter { needle.isEmpty() || it.matches(needle) }
    return when (sort) {
        MapSort.AccuracyDiff -> visible.sortedNullsLast { it.accuracyDiff?.let(::abs) }
        MapSort.PpA -> visible.sortedNullsLast { it.scoreA?.pp }
        MapSort.Date -> visible.sortedNullsLast { map ->
            listOfNotNull(map.scoreA?.postedAt, map.scoreB?.postedAt).max()
        }
        MapSort.Accuracy -> visible.sortedNullsLast { it.scoreA?.accuracy }
        MapSort.Stars -> visible.sortedNullsLast { it.difficulty.stars }
        // Место 0 — неизвестное, а не первое.
        MapSort.Rank -> visible.sortedNullsLast(descending = false) { map -> map.scoreA?.rank?.takeIf { it > 0 } }
        MapSort.Mistakes -> visible.sortedNullsLast { it.scoreA?.mistakes }
        MapSort.Pauses -> visible.sortedNullsLast { it.scoreA?.pauses }
    }
}

/** Устойчивая сортировка по ключу; карты без ключа (`null`) всегда в конце. */
private fun <T : Comparable<T>> List<MapComparison>.sortedNullsLast(
    descending: Boolean = true,
    key: (MapComparison) -> T?,
): List<MapComparison> {
    val order = if (descending) nullsLast(reverseOrder<T>()) else nullsLast<T>()
    return sortedWith(compareBy(order, key))
}

private fun MapComparison.matches(needle: String): Boolean =
    map.name.contains(needle, ignoreCase = true) ||
        map.author.contains(needle, ignoreCase = true) ||
        map.mapper.contains(needle, ignoreCase = true)

/** Что сказать, когда таблица пуста. */
internal enum class NoMapsReason {
    /** Поиска нет, карты у игроков есть, но общих нет: совет выбрать «Все карты». */
    NoCommon,

    /** Поиска нет, карт нет совсем (у игроков нет топ-скоров): при любом фильтре, совета нет. */
    NoMaps,

    /** Поиск ничего не нашёл среди всех карт. */
    NoMatch,

    /** Поиск ничего не нашёл среди общих карт. */
    NoMatchOnlyCommon,
}

/** @param anyMaps есть ли карты в сравнении вообще, до фильтра «Только общие» и поиска. */
internal fun noMapsReason(query: String, onlyCommon: Boolean, anyMaps: Boolean): NoMapsReason = when {
    query.isBlank() -> if (anyMaps) NoMapsReason.NoCommon else NoMapsReason.NoMaps
    onlyCommon -> NoMapsReason.NoMatchOnlyCommon
    else -> NoMapsReason.NoMatch
}

/**
 * У кого показатель лучше; `null` при равенстве или если одно из значений неизвестно.
 *
 * @param lowerIsBetter для рангов: меньшее число — выше место.
 */
internal fun betterSide(a: Double?, b: Double?, lowerIsBetter: Boolean = false): ComparisonSide? = when {
    a == null || b == null || a == b -> null
    (a > b) != lowerIsBetter -> ComparisonSide.A
    else -> ComparisonSide.B
}

/** У кого выше место в рейтинге. 0 — места нет (игрок без PP): он уступает любому, у кого оно есть. */
internal fun betterRankSide(a: Int, b: Int): ComparisonSide? {
    fun position(rank: Int) = if (rank > 0) rank.toDouble() else Double.POSITIVE_INFINITY
    return betterSide(position(a), position(b), lowerIsBetter = true)
}

/** То же сравнение с точки зрения второго игрока: без повторной загрузки при смене мест. */
internal fun ComparisonResult.swapped(): ComparisonResult = ComparisonResult(
    playerA = playerB,
    playerB = playerA,
    maps = maps.map { it.copy(scoreA = it.scoreB, scoreB = it.scoreA) },
)
