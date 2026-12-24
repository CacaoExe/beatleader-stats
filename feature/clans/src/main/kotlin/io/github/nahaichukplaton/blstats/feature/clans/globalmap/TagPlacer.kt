package io.github.nahaichukplaton.blstats.feature.clans.globalmap

/**
 * Участок с меньшим радиусом тег закрыл бы целиком, поэтому его тег стоит под участком. Пока карта мелкая, места там
 * может не быть; тогда тега нет, чтобы не путать, чей это участок.
 */
private const val TagInsideMinRadius = 5f

private const val RectSize = 4
private const val LastEdge = 3

/** Тег клана, измеренный в нескольких размерах от крупного к мелкому, в пикселях. */
internal class TagSizes(val widths: FloatArray, val heights: FloatArray)

/**
 * Решает, какие теги видны, где они стоят и какого размера. Рисовать не умеет, поэтому проверяется без холста.
 *
 * Тег никогда не лежит на чужом участке: иначе не понять, чей это участок, и у соседа не остаётся места для своего.
 * Не помещается или шире своего участка — берётся размер поменьше, а если не помещается и самый мелкий, тега нет,
 * пока карту не приблизят.
 * Тег участка, середина которого ушла за край экрана, стоит в видимой его части.
 *
 * @param sizes размеры тега каждого участка [layout] в том же порядке; `null`, если тега у участка нет.
 */
internal class TagPlacer(private val layout: GlobalMapLayout, private val sizes: List<TagSizes?>) {
    private val levels = IntArray(sizes.size)
    private val lefts = FloatArray(sizes.size)
    private val tops = FloatArray(sizes.size)

    /** Края уже поставленных тегов подряд: левый, верхний, правый, нижний. */
    private val taken = FloatArray(sizes.size * RectSize)
    private var takenCount = 0

    /** Какой из размеров выбран, или [Hidden]. */
    fun levelOf(territory: Int): Int = levels[territory]

    fun leftOf(territory: Int): Float = lefts[territory]

    fun topOf(territory: Int): Float = tops[territory]

    /** Расставляет теги для этого вида. Участки в [layout] идут от крупного к мелкому, и место занимают так же. */
    fun place(viewport: MapViewport, camera: MapCamera) {
        takenCount = 0
        for (i in sizes.indices) levels[i] = largestFitting(i, viewport, camera)
    }

    private fun largestFitting(index: Int, viewport: MapViewport, camera: MapCamera): Int {
        val size = sizes[index] ?: return Hidden
        val territory = layout.territories[index]
        val diameter = 2 * territory.radius * viewport.scale(camera)
        var level = 0
        // Тег шире своего участка занял бы место, где может стоять тег маленького соседа.
        if (territory.radius >= TagInsideMinRadius) {
            while (level < size.widths.lastIndex && size.widths[level] > diameter) level++
        }
        while (level < size.widths.size && !fits(index, size.widths[level], size.heights[level], viewport, camera)) {
            level++
        }
        return if (level < size.widths.size) level else Hidden
    }

    private fun fits(index: Int, width: Float, height: Float, viewport: MapViewport, camera: MapCamera): Boolean {
        val territory = layout.territories[index]
        val radius = territory.radius * viewport.scale(camera)
        val x = viewport.screenX(camera, territory.x)
        val y = viewport.screenY(camera, territory.y)
        val isUnder = territory.radius < TagInsideMinRadius
        val middleX = if (isUnder) x else intoView(x, width, viewport.width, viewport.padding)
        val middleY = if (isUnder) y + radius + height / 2 else intoView(y, height, viewport.height, viewport.padding)
        val shiftX = middleX - x
        val shiftY = middleY - y
        val left = middleX - width / 2
        val top = middleY - height / 2
        val right = left + width
        val bottom = top + height
        lefts[index] = left
        tops[index] = top
        val hasRoom = (isUnder || shiftX * shiftX + shiftY * shiftY <= radius * radius) &&
            viewport.sees(left, top, right, bottom) &&
            !overlapsTaken(left, top, right, bottom) &&
            !coversNeighbour(territory, left, top, right, bottom, viewport, camera)
        if (hasRoom) take(left, top, right, bottom)
        return hasRoom
    }

    /** Ближайшее к [middle] положение середины тега, при котором он виден целиком. */
    private fun intoView(middle: Float, size: Float, screen: Float, padding: Float): Float {
        val first = padding + size / 2
        val last = screen - first
        return if (first > last) screen / 2 else middle.coerceIn(first, last)
    }

    private fun take(left: Float, top: Float, right: Float, bottom: Float) {
        val at = takenCount * RectSize
        taken[at] = left
        taken[at + 1] = top
        taken[at + 2] = right
        taken[at + LastEdge] = bottom
        takenCount++
    }

    @Suppress("LongParameterList") // Края тега отдельными числами: прямоугольник создавал бы объект на каждый кадр.
    private fun coversNeighbour(
        own: MapTerritory,
        left: Float,
        top: Float,
        right: Float,
        bottom: Float,
        viewport: MapViewport,
        camera: MapCamera,
    ): Boolean = layout.touchesOtherTerritory(
        own = own,
        left = viewport.mapX(camera, left),
        top = viewport.mapY(camera, top),
        right = viewport.mapX(camera, right),
        bottom = viewport.mapY(camera, bottom),
    )

    private fun overlapsTaken(left: Float, top: Float, right: Float, bottom: Float): Boolean {
        for (i in 0 until takenCount) {
            val at = i * RectSize
            val apart = right < taken[at] || left > taken[at + 2] ||
                bottom < taken[at + 1] || top > taken[at + LastEdge]
            if (!apart) return true
        }
        return false
    }

    companion object {
        /** Уровень тега, которому не нашлось места. */
        const val Hidden = -1
    }
}
