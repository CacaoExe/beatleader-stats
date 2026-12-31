package io.github.nahaichukplaton.blstats.feature.maps.list

/**
 * Диапазон звёзд на ползунке, в целых звёздах от 0 до [Max]. Крайние положения означают «без границы».
 * [from] всегда меньше [to]: на совпавшие концы попали бы только карты ровно с таким числом звёзд.
 */
data class StarsRange(val from: Int, val to: Int) {
    val lowerBound: Double? get() = from.takeIf { it > 0 }?.toDouble()
    val upperBound: Double? get() = to.takeIf { it < Max }?.toDouble()

    /** Новое положение концов: тот, который сдвинули, не доходит до второго на одну звезду. */
    fun movedTo(newFrom: Int, newTo: Int): StarsRange = when {
        newFrom < newTo -> StarsRange(newFrom, newTo)
        newFrom != from -> StarsRange((to - 1).coerceAtLeast(0), to)
        else -> StarsRange(from, (from + 1).coerceAtMost(Max))
    }

    companion object {
        /** Самые сложные рейтинговые карты лишь немного сложнее; их показывает правый край ползунка. */
        const val Max = 15

        val All = StarsRange(0, Max)
    }
}
