package io.github.nahaichukplaton.blstats.core.designsystem.component

import androidx.compose.ui.geometry.Offset
import kotlin.math.sqrt

/**
 * Опорные максимумы осей треугольника навыков: PP, которыми BeatLeader считает ось заполненной (текущая эпоха PP).
 * Логика масштаба и геометрии повторяет сайт BeatLeader:
 * https://github.com/BeatLeader/beatleader-website/blob/master/src/components/Player/Charts/SkillTriangleChart.svelte
 */
const val SkillTechMax = 1200.0
const val SkillAccMax = 14500.0
const val SkillPassMax = 3000.0

/** Высота равностороннего треугольника со стороной 1. */
internal val SkillTriangleHeight: Float = (sqrt(3.0) / 2).toFloat()

/** Опорные вершины в единичном пространстве (сторона 1, y вниз): Tech сверху слева, Acc сверху справа, Pass внизу. */
internal val SkillTechVertex = Offset(0f, 0f)
internal val SkillAccVertex = Offset(1f, 0f)
internal val SkillPassVertex = Offset(0.5f, SkillTriangleHeight)

/** Центр опорного треугольника: из него растут вершины игрока. */
internal val SkillCentroid = Offset(0.5f, SkillTriangleHeight / 3)

/** PP по трём осям одного игрока. */
data class SkillValues(val acc: Double, val tech: Double, val pass: Double) {
    /** Есть ли что рисовать: если все три равны нулю, треугольник скрывают. */
    val hasSkills: Boolean get() = acc.finiteOrZero() > 0.0 || tech.finiteOrZero() > 0.0 || pass.finiteOrZero() > 0.0

    /** Масштаб треугольника игрока: наибольший из масштабов осей, не меньше 1. */
    val scale: Double
        get() = maxOf(
            skillAxisScale(acc, SkillAccMax),
            skillAxisScale(tech, SkillTechMax),
            skillAxisScale(pass, SkillPassMax),
        )
}

/** Масштаб одной оси: значение выше опорного максимума растягивает шкалу, иначе 1. */
internal fun skillAxisScale(value: Double, max: Double): Double {
    val safe = value.finiteOrZero()
    return if (safe > max) safe / max else 1.0
}

/** NaN и бесконечность из сети считаются нулём: иначе они ломают масштаб и геометрию. */
internal fun Double.finiteOrZero(): Double = takeIf { it.isFinite() } ?: 0.0

/** Общий масштаб двух игроков для сравнения: оба треугольника рисуются в одной шкале. */
fun sharedSkillScale(a: SkillValues, b: SkillValues): Double = maxOf(a.scale, b.scale)

/** Значение оси в долях от 0 до 1: `value / (max * triangleScale)`. */
fun normalizedSkill(value: Double, max: Double, triangleScale: Double): Double =
    (value.finiteOrZero() / (max * triangleScale)).coerceIn(0.0, 1.0)

/** Вершины треугольника игрока в единичном пространстве (сторона опорного треугольника равна 1). */
internal data class SkillVertices(val tech: Offset, val acc: Offset, val pass: Offset)

/**
 * Вершина движется по прямой от центра (значение 0) до опорной вершины (значение 1).
 *
 * @param scale общий масштаб; `null` — собственный масштаб игрока.
 * @param progress ход появления: 0 — все вершины в центре, 1 — на своих местах.
 */
internal fun skillVertices(skills: SkillValues, scale: Double? = null, progress: Float = 1f): SkillVertices {
    val triangleScale = maxOf(scale ?: skills.scale, 1.0)
    fun vertex(value: Double, max: Double, reference: Offset): Offset {
        val fraction = normalizedSkill(value, max, triangleScale).toFloat() * progress
        return SkillCentroid + (reference - SkillCentroid) * fraction
    }
    return SkillVertices(
        tech = vertex(skills.tech, SkillTechMax, SkillTechVertex),
        acc = vertex(skills.acc, SkillAccMax, SkillAccVertex),
        pass = vertex(skills.pass, SkillPassMax, SkillPassVertex),
    )
}
