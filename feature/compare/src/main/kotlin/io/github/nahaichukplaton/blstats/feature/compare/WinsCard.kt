package io.github.nahaichukplaton.blstats.feature.compare

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import io.github.nahaichukplaton.blstats.core.designsystem.component.BlStatsCard
import io.github.nahaichukplaton.blstats.core.designsystem.component.SkillTriangle
import io.github.nahaichukplaton.blstats.core.designsystem.component.SkillValues
import io.github.nahaichukplaton.blstats.core.designsystem.component.sharedSkillScale
import io.github.nahaichukplaton.blstats.core.designsystem.component.skillTriangleDescription
import io.github.nahaichukplaton.blstats.core.designsystem.theme.tabularNumbers
import io.github.nahaichukplaton.blstats.core.model.ComparisonResult
import io.github.nahaichukplaton.blstats.core.model.Player

private val WinsTriangleWidth = 72.dp
private val WinsTriangleHeight = 64.dp
private val WinsTriangleGap = 8.dp
private val WinsRowGap = 8.dp

/** Строка треугольника навыков в карточке побед: слева игрок A, справа игрок B. */
private const val WinsTriangleIndex = 1

/**
 * Счёт побед на общих картах. Слева и справа от счёта стоят треугольники навыков игроков в одной шкале
 * ([sharedSkillScale]): по размеру видно, кто сильнее по каждой оси. Если у игрока нет навыков, его треугольник
 * скрыт, но место остаётся, поэтому счёт не уезжает в сторону. Если сторонам не хватает места рядом со счётом,
 * треугольники встают ниже одной строкой.
 */
@Composable
internal fun WinsCard(
    result: ComparisonResult,
    modifier: Modifier = Modifier,
    entrance: StatEntrance? = null,
) {
    val skillsA = result.playerA.skills()
    val skillsB = result.playerB.skills()
    val showTriangles = skillsA.hasSkills || skillsB.hasSkills
    val scale = sharedSkillScale(skillsA, skillsB)
    BlStatsCard(modifier = modifier.fillMaxWidth()) {
        WinsLayout(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            centre = { WinsCentre(result, entrance) },
            left = if (showTriangles) {
                { WinsTriangle(skillsA, result.playerA.name, scale, left = true, entrance = entrance) }
            } else {
                null
            },
            right = if (showTriangles) {
                { WinsTriangle(skillsB, result.playerB.name, scale, left = false, entrance = entrance) }
            } else {
                null
            },
        )
    }
}

private fun Player.skills(): SkillValues =
    stats?.let { SkillValues(acc = it.accPp, tech = it.techPp, pass = it.passPp) } ?: SkillValues(0.0, 0.0, 0.0)

@Composable
private fun WinsCentre(result: ComparisonResult, entrance: StatEntrance?) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = stringResource(R.string.compare_wins_title),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.statEntrance(index = 0, entrance = entrance),
        )
        Text(
            text = stringResource(R.string.compare_wins_value, result.winsA, result.winsB),
            style = MaterialTheme.typography.headlineMedium.tabularNumbers(),
            softWrap = false,
            modifier = Modifier.statEntrance(index = 1, entrance = entrance, movesOnSwap = true),
        )
        Text(
            text = stringResource(R.string.compare_wins_summary, result.commonMaps.size, result.ties),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.statEntrance(index = 2, entrance = entrance),
        )
    }
}

/**
 * Треугольник одной стороны. Появляется вместе со счётом (строка [WinsTriangleIndex]) и меняет сторону вместе с
 * игроками при перестановке. Описание стоит на неподвижной обёртке, а прозрачность `statEntrance` — на рисунке внутри.
 */
@Composable
private fun WinsTriangle(
    skills: SkillValues,
    playerName: String,
    scale: Double,
    left: Boolean,
    entrance: StatEntrance?,
) {
    val size = Modifier.size(WinsTriangleWidth, WinsTriangleHeight)
    if (!skills.hasSkills) {
        Spacer(size)
        return
    }
    SkillTriangle(
        acc = skills.acc,
        tech = skills.tech,
        pass = skills.pass,
        scale = scale,
        contentDescription = stringResource(
            R.string.compare_wins_skill_triangle,
            playerName,
            skillTriangleDescription(skills.acc, skills.tech, skills.pass),
        ),
        modifier = size,
        contentModifier = Modifier.statEntrance(
            index = WinsTriangleIndex,
            entrance = entrance,
            movesOnSwap = true,
            tag = statEntranceValueTag(WinsTriangleIndex, left = left),
        ),
    )
}

/**
 * Раскладка карточки побед: [centre] и необязательные [left] и [right] одного размера.
 * Если центр помещается между сторонами при своей естественной ширине, все три в одной строке. Иначе центр на всю
 * ширину, а стороны под ним: каждая по центру своей половины.
 */
@Composable
private fun WinsLayout(
    centre: @Composable () -> Unit,
    left: (@Composable () -> Unit)?,
    right: (@Composable () -> Unit)?,
    modifier: Modifier = Modifier,
) {
    Layout(
        content = {
            centre()
            left?.invoke()
            right?.invoke()
        },
        modifier = modifier,
    ) { measurables, constraints ->
        val width = constraints.maxWidth
        val centreMeasurable = measurables[0]
        val sides = measurables.drop(1)
        if (sides.isEmpty()) {
            val placeable = centreMeasurable.measure(Constraints.fixedWidth(width))
            return@Layout layout(width, placeable.height) { placeable.place(0, 0) }
        }
        val loose = Constraints()
        val (a, b) = sides.map { it.measure(loose) }
        val gap = WinsTriangleGap.roundToPx()
        val sideWidth = maxOf(a.width, b.width)
        val sideHeight = maxOf(a.height, b.height)
        val natural = centreMeasurable.maxIntrinsicWidth(Constraints.Infinity)
        if (natural + 2 * (sideWidth + gap) <= width) {
            val centre = centreMeasurable.measure(Constraints.fixedWidth(width - 2 * (sideWidth + gap)))
            val height = maxOf(centre.height, sideHeight)
            layout(width, height) {
                a.place(0, (height - a.height) / 2)
                b.place(width - b.width, (height - b.height) / 2)
                centre.place(sideWidth + gap, (height - centre.height) / 2)
            }
        } else {
            val centre = centreMeasurable.measure(Constraints.fixedWidth(width))
            val rowGap = WinsRowGap.roundToPx()
            layout(width, centre.height + rowGap + sideHeight) {
                centre.place(0, 0)
                val top = centre.height + rowGap
                val half = width / 2
                a.place(half / 2 - a.width / 2, top)
                b.place(half + half / 2 - b.width / 2, top)
            }
        }
    }
}
