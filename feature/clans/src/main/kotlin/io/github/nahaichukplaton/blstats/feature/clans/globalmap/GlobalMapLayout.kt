package io.github.nahaichukplaton.blstats.feature.clans.globalmap

import io.github.nahaichukplaton.blstats.core.model.GlobalMap
import io.github.nahaichukplaton.blstats.core.model.GlobalMapClan
import io.github.nahaichukplaton.blstats.core.model.GlobalMapPoint
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt

/** Угол между соседними точками подсолнечной спирали: с ним точки ложатся равномерно, без рядов и пустот. */
private val GoldenAngle = PI * (3 - sqrt(5.0))

/** Сдвиг начала спирали: с ним две первые точки не слипаются. */
private const val SpiralStart = 0.5

/** Просвет между участками кланов, в единицах раскладки (шаг между точками около 1,7). */
private const val TerritoryGap = 1.6

/**
 * Если два самых крупных клана ближе друг к другу, их координаты ничего не говорят о взаимном положении, а масштаб по
 * ним вышел бы огромным.
 */
private const val MinServerDistance = 1.0

/** Координаты дальше этого предела — ошибка сервера: клан ставится как клан без координат. */
private const val MaxServerCoordinate = 1e9

/** Погрешность, с которой касание участков не считается наложением. */
private const val TouchTolerance = 1e-6

/** Запас радиуса участка на округление координат точек до `Float`. */
private const val RoundingMargin = 0.01

/**
 * Размер точки: чем больше звёзд у карты, тем крупнее. Ступеней несколько, а не плавная шкала, чтобы точки одного
 * размера и цвета рисовались одним вызовом.
 *
 * @property radius радиус в единицах раскладки; двойной радиус самой крупной точки меньше шага спирали.
 */
enum class DotSize(val minStars: Double, val radius: Float) {
    Small(minStars = 0.0, radius = 0.42f),
    Medium(minStars = 5.0, radius = 0.54f),
    Large(minStars = 8.0, radius = 0.66f),
    Huge(minStars = 11.0, radius = 0.76f),
    ;

    companion object {
        fun of(stars: Double?): DotSize = entries.last { (stars ?: 0.0) >= it.minStars || it == Small }
    }
}

/**
 * Точки одного вида: рисуются одним вызовом.
 *
 * @property xy координаты подряд: x и y точки `leaderboardIds[i]` лежат в `xy[2 * i]` и `xy[2 * i + 1]`.
 */
class DotBatch(
    val size: DotSize,
    val isTie: Boolean,
    val leaderboardIds: List<String>,
    val xy: FloatArray,
)

/**
 * Участок клана: круг, внутри которого лежат все его карты.
 *
 * @property clan `null` у общего участка карт, владелец которых неизвестен.
 */
class MapTerritory(
    val clan: GlobalMapClan?,
    val mapsCount: Int,
    val x: Float,
    val y: Float,
    val radius: Float,
    val dots: List<DotBatch>,
)

data class ClanCaptures(val clan: GlobalMapClan, val mapsCount: Int)

/**
 * Карта захватов, разложенная по плоскости. Единица длины условная, см. [layOutGlobalMap].
 *
 * @property territories участки от крупного к мелкому.
 * @property clans все кланы ответа по убыванию числа карт, в том числе кланы без карт.
 */
class GlobalMapLayout(val territories: List<MapTerritory>, val clans: List<ClanCaptures>) {
    val left: Float = territories.minOfOrNull { it.x - it.radius } ?: 0f
    val top: Float = territories.minOfOrNull { it.y - it.radius } ?: 0f
    val right: Float = territories.maxOfOrNull { it.x + it.radius } ?: 0f
    val bottom: Float = territories.maxOfOrNull { it.y + it.radius } ?: 0f

    private val batches = territories.flatMap { it.dots }

    val mapsCount: Int = territories.sumOf { it.mapsCount }
    val hasTies: Boolean = batches.any { it.isTie }

    /**
     * Лидерборд карты, точка которой ближе всех к ([x], [y]), или `null`, если в пределах [maxDistance] точек нет.
     * Простой перебор: четыре тысячи точек проходятся за десятки микросекунд, сетка тут не нужна.
     */
    fun nearestMap(x: Float, y: Float, maxDistance: Float): String? {
        var best: String? = null
        var bestSquare = maxDistance * maxDistance
        for (batch in batches) {
            for (i in batch.leaderboardIds.indices) {
                val dx = batch.xy[2 * i] - x
                val dy = batch.xy[2 * i + 1] - y
                val square = dx * dx + dy * dy
                if (square <= bestSquare) {
                    bestSquare = square
                    best = batch.leaderboardIds[i]
                }
            }
        }
        return best
    }

    /** Задевает ли прямоугольник (в единицах раскладки) чей-нибудь участок, кроме [own]. */
    fun touchesOtherTerritory(own: MapTerritory, left: Float, top: Float, right: Float, bottom: Float): Boolean {
        for (i in territories.indices) {
            val other = territories[i]
            val dx = other.x - other.x.coerceIn(left, right)
            val dy = other.y - other.y.coerceIn(top, bottom)
            if (other !== own && dx * dx + dy * dy < other.radius * other.radius) return true
        }
        return false
    }
}

/**
 * Раскладывает карту захватов: каждому клану достаётся круг, площадь которого пропорциональна числу его карт.
 *
 * Своих координат у карт нет, а у кланов они есть не у всех, поэтому координаты сервера задают только взаимное
 * положение. Круги ставятся по одному, от крупного к мелкому: каждый вплотную к уже стоящим, в ближайшем к своему
 * месту просвете. Так участки не накладываются, а карта остаётся плотной. Клан без координат (сервер отдаёт нули)
 * ставится как можно ближе к середине карты.
 *
 * Результат зависит только от данных, но не от их порядка. Считать не на главном потоке.
 */
fun layOutGlobalMap(map: GlobalMap): GlobalMapLayout {
    val clans = map.clans.distinctBy { it.id }.associateBy { it.id }
    val owned = map.points.groupBy { point -> clans[point.clans.firstOrNull()?.clanId] }
    val groups = owned.entries.sortedWith(
        compareByDescending<Map.Entry<GlobalMapClan?, List<GlobalMapPoint>>> { it.value.size }
            .thenBy { it.key?.id ?: Int.MAX_VALUE },
    )
    val places = placeDiscs(
        groups.map { (clan, points) ->
            WishedDisc(x = clan?.x ?: 0.0, y = clan?.y ?: 0.0, radius = territoryRadius(points.size))
        },
    )
    return GlobalMapLayout(
        territories = groups.mapIndexed { i, (clan, points) ->
            MapTerritory(
                clan = clan,
                mapsCount = points.size,
                x = places[i].x.toFloat(),
                y = places[i].y.toFloat(),
                radius = places[i].radius.toFloat(),
                dots = layOutDots(points, places[i]),
            )
        },
        clans = clans.values
            .map { ClanCaptures(clan = it, mapsCount = owned[it]?.size ?: 0) }
            .sortedWith(compareByDescending<ClanCaptures> { it.mapsCount }.thenBy { it.clan.tag }),
    )
}

/** Круг, которому ищется место рядом с ([x], [y]) — координатами сервера; нули значат, что сервер места не задал. */
private class WishedDisc(val x: Double, val y: Double, val radius: Double) {
    val hasPlace: Boolean
        get() = (x != 0.0 || y != 0.0) && abs(x) < MaxServerCoordinate && abs(y) < MaxServerCoordinate
    val area: Double get() = radius * radius
}

private class Disc(val x: Double, val y: Double, val radius: Double)

private fun spiralRadius(index: Int, count: Int): Double = if (count == 1) 0.0 else sqrt(index + SpiralStart)

private fun territoryRadius(count: Int): Double = spiralRadius(count - 1, count) + DotSize.Huge.radius + RoundingMargin

/** Ставит круги по очереди; результат в том же порядке, что и [wishes]. */
private fun placeDiscs(wishes: List<WishedDisc>): List<Disc> {
    val known = wishes.filter { it.hasPlace }
    val server = serverFrame(known)
    // Место для кланов без координат: центр масс остальных. Без единой координаты это просто ноль.
    val area = known.sumOf { it.area }.coerceAtLeast(1.0)
    val middleX = known.sumOf { server.x(it) * it.area } / area
    val middleY = known.sumOf { server.y(it) * it.area } / area
    val placed = ArrayList<Disc>(wishes.size)
    for (wish in wishes) {
        placed += if (wish.hasPlace) {
            nearestFreePlace(server.x(wish), server.y(wish), wish.radius, placed)
        } else {
            nearestFreePlace(middleX, middleY, wish.radius, placed)
        }
    }
    return placed
}

/** Перевод координат сервера в раскладку: ноль в ([originX], [originY]), длины умножаются на [scale]. */
private class ServerFrame(private val originX: Double, private val originY: Double, private val scale: Double) {
    fun x(disc: WishedDisc): Double = (disc.x - originX) * scale

    fun y(disc: WishedDisc): Double = (disc.y - originY) * scale
}

/**
 * Масштаб, при котором два самых крупных клана с координатами стоят вплотную, и ноль между ними. Ноль нужен рядом с
 * участками: вдали от него у `Float` не хватает точности, и точки слиплись бы.
 */
private fun serverFrame(known: List<WishedDisc>): ServerFrame {
    val first = known.firstOrNull() ?: return ServerFrame(0.0, 0.0, 1.0)
    val second = known.getOrElse(1) { first }
    val distance = hypot(first.x - second.x, first.y - second.y)
    val scale = if (distance < MinServerDistance) 1.0 else (first.radius + second.radius + TerritoryGap) / distance
    return ServerFrame((first.x + second.x) / 2, (first.y + second.y) / 2, scale)
}

/**
 * Ближайшее к ([x], [y]) место, где круг радиуса [radius] касается хотя бы одного из [placed] и ни на кого не заходит.
 *
 * Такое место лежит либо на луче из центра соседа к желаемой точке, либо там, где круг касается сразу двух соседей;
 * перебираются все такие точки. Кругов несколько десятков, поэтому перебор ничего не стоит.
 */
private fun nearestFreePlace(x: Double, y: Double, radius: Double, placed: List<Disc>): Disc {
    if (placed.isEmpty()) return Disc(x, y, radius)
    val candidates = ArrayList<Disc>()
    placed.forEachIndexed { i, a ->
        val reachA = a.radius + radius + TerritoryGap
        val distance = hypot(x - a.x, y - a.y)
        // Желаемая точка в самом центре соседа направления не задаёт: ставим справа.
        val directionX = if (distance == 0.0) 1.0 else (x - a.x) / distance
        val directionY = if (distance == 0.0) 0.0 else (y - a.y) / distance
        candidates += Disc(a.x + directionX * reachA, a.y + directionY * reachA, radius)
        for (j in 0 until i) {
            val b = placed[j]
            candidates.addTouchingBoth(a, reachA, b, reachB = b.radius + radius + TerritoryGap, radius = radius)
        }
    }
    return candidates.filter { it.isFree(placed) }.minByOrNull { hypot(it.x - x, it.y - y) }
        // Свободное место касания есть всегда, но округление могло забраковать и его: тогда ставим правее всех.
        ?: Disc(placed.maxOf { it.x + it.radius } + TerritoryGap + radius, 0.0, radius)
}

private fun Disc.isFree(placed: List<Disc>): Boolean =
    placed.all { hypot(it.x - x, it.y - y) >= it.radius + radius + TerritoryGap - TouchTolerance }

/** Добавляет места на расстоянии [reachA] от [a] и [reachB] от [b]: до двух пересечений окружностей. */
private fun MutableList<Disc>.addTouchingBoth(a: Disc, reachA: Double, b: Disc, reachB: Double, radius: Double) {
    val dx = b.x - a.x
    val dy = b.y - a.y
    val distance = hypot(dx, dy)
    if (distance > reachA + reachB) return
    val along = (distance * distance + reachA * reachA - reachB * reachB) / (2 * distance)
    val across = sqrt((reachA * reachA - along * along).coerceAtLeast(0.0))
    val footX = a.x + dx * along / distance
    val footY = a.y + dy * along / distance
    add(Disc(footX - dy * across / distance, footY + dx * across / distance, radius))
    add(Disc(footX + dy * across / distance, footY - dx * across / distance, radius))
}

/**
 * Карты клана ложатся по спирали от центра участка к краю: в середине те, что клан держит с большим отрывом,
 * у края спорные.
 */
private fun layOutDots(points: List<GlobalMapPoint>, place: Disc): List<DotBatch> {
    val spiral = points.sortedWith(compareByDescending<GlobalMapPoint> { it.lead }.thenBy { it.leaderboardId })
    return spiral.withIndex()
        .groupBy { (_, point) -> DotSize.of(point.stars) to point.isTie }
        .entries
        .sortedWith(compareBy({ it.key.second }, { it.key.first }))
        .map { (look, dots) ->
            val xy = FloatArray(dots.size * 2)
            dots.forEachIndexed { i, (index, _) ->
                val distance = spiralRadius(index, points.size)
                xy[2 * i] = (place.x + distance * cos(index * GoldenAngle)).toFloat()
                xy[2 * i + 1] = (place.y + distance * sin(index * GoldenAngle)).toFloat()
            }
            DotBatch(
                size = look.first,
                isTie = look.second,
                leaderboardIds = dots.map { it.value.leaderboardId },
                xy = xy,
            )
        }
}

/** Отрыв владельца от второго места в PP; без соперников — бесконечный, при ничьей — нулевой. */
private val GlobalMapPoint.lead: Double
    get() = when {
        isTie -> 0.0
        clans.size < 2 -> Double.POSITIVE_INFINITY
        else -> clans[0].pp - clans[1].pp
    }
