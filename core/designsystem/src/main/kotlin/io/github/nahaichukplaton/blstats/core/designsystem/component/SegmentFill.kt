package io.github.nahaichukplaton.blstats.core.designsystem.component

/** Закрашенная часть сегмента по ширине: [start]..[end], каждая в 0..1 от стороны начала текста. */
internal data class SegmentFillSpan(val start: Float, val end: Float)

/** Закрашенная часть при доле [fraction]: растёт от начальной стороны, если [anchorAtStart], иначе от конечной. */
internal fun segmentFillSpan(fraction: Float, anchorAtStart: Boolean): SegmentFillSpan {
    val f = fraction.coerceIn(0f, 1f)
    return if (anchorAtStart) SegmentFillSpan(0f, f) else SegmentFillSpan(1f - f, 1f)
}

/**
 * Якорь заливки сегмента [index] после смены выбора с [previousSelected] на [newSelected]: у начальной стороны,
 * если второй участник перетекания лежит перед сегментом. Ставший выбранным смотрит на прежний выбор, переставший
 * быть выбранным на новый. Остальные сегменты оставляют якорь [current], чтобы быстрые нажатия не переворачивали
 * заливку посреди анимации.
 */
internal fun segmentFillAnchorAfter(current: Boolean, index: Int, previousSelected: Int, newSelected: Int): Boolean =
    when (index) {
        newSelected -> previousSelected < index
        previousSelected -> newSelected < index
        else -> current
    }

/**
 * Якорь заливки одного сегмента. Меняется только вместе с выбором, в котором сегмент участвует; начальный выбор
 * ничего не меняет, то есть первая композиция идёт без перетекания.
 */
internal class SegmentFillAnchor(initialSelected: Int) {
    private var seenSelected = initialSelected

    var atStart: Boolean = false
        private set

    fun update(index: Int, selectedIndex: Int) {
        if (selectedIndex != seenSelected) {
            atStart = segmentFillAnchorAfter(atStart, index, seenSelected, selectedIndex)
            seenSelected = selectedIndex
        }
    }
}
