package io.github.nahaichukplaton.blstats.feature.compare

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.nahaichukplaton.blstats.core.designsystem.format.currentLocale
import io.github.nahaichukplaton.blstats.core.designsystem.format.formatAccuracy
import io.github.nahaichukplaton.blstats.core.designsystem.format.formatDecimal
import io.github.nahaichukplaton.blstats.core.designsystem.format.missesText
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme
import io.github.nahaichukplaton.blstats.core.designsystem.theme.tabularNumbers
import io.github.nahaichukplaton.blstats.core.model.ComparisonSide
import io.github.nahaichukplaton.blstats.core.model.Score
import io.github.nahaichukplaton.blstats.core.designsystem.R as DsR

/** Просвет между рядами цифр. */
private val MetricRowSpacing = 2.dp

/** Стиль ряда точности. */
@Composable
private fun accuracyRowStyle(): TextStyle = MaterialTheme.typography.bodyMedium.tabularNumbers()

/** Стиль рядов PP и ошибок. */
@Composable
private fun statsRowStyle(): TextStyle = MaterialTheme.typography.labelSmall.tabularNumbers()

/**
 * Столбец одного игрока на карте: точность, PP и ошибки; у несыгранной карты — только прочерк. Цифры не нажимаются.
 * Столбец игрока A прижат к левому краю родителя, игрока B — к правому, текст выровнен по тому же краю
 * (ширину и положение задаёт родитель, `ScoreButtonsRow`).
 *
 * На экране столбцы различаются только местом и цветом, поэтому для TalkBack у ячейки своя фраза:
 * чей это результат, лучший ли он, сколько в нём PP и ошибок.
 *
 * Строки не переносятся (`softWrap = false`): перенесённое или обрезанное число сошло бы за настоящее.
 *
 * @param side сторона игрока: по ней выбирается край, к которому прижаты цифры.
 * @param showPpLine PP есть хотя бы у одной стороны карты.
 */
@Composable
internal fun ScoreCell(
    score: Score?,
    playerName: String,
    isWinner: Boolean,
    showPpLine: Boolean,
    side: ComparisonSide,
    modifier: Modifier = Modifier,
) {
    val spoken = spokenResult(score, playerName, isWinner)
    val atStart = side == ComparisonSide.A
    Column(
        modifier = modifier.clearAndSetSemantics { contentDescription = spoken },
        verticalArrangement = Arrangement.spacedBy(MetricRowSpacing),
        horizontalAlignment = if (atStart) Alignment.Start else Alignment.End,
    ) {
        val textAlign = if (atStart) TextAlign.Start else TextAlign.End
        AccuracyText(score = score, isWinner = isWinner, textAlign = textAlign)
        if (score != null) ScoreStatsLines(score = score, showPpLine = showPpLine, textAlign = textAlign)
    }
}

@Composable
private fun spokenResult(score: Score?, playerName: String, isWinner: Boolean): String {
    if (score == null) return stringResource(R.string.compare_cell_not_played, playerName)
    val accuracy = stringResource(
        if (isWinner) R.string.compare_cell_winner else R.string.compare_cell,
        playerName,
        formatAccuracy(score.accuracy, currentLocale()),
    )
    val mistakes = if (score.fullCombo) {
        stringResource(DsR.string.ds_full_combo_description)
    } else {
        missesText(score.mistakes)
    }
    return listOfNotNull(accuracy, ppText(score), mistakes).joinToString(", ")
}

/** PP скора текстом; `null`, если PP нет (нерейтинговая карта). */
@Composable
private fun ppText(score: Score): String? = if (score.pp > 0) {
    stringResource(DsR.string.ds_pp_value, formatDecimal(score.pp, currentLocale()))
} else {
    null
}

/** Строка точности или прочерк; у победителя зелёная и жирная. */
@Composable
private fun AccuracyText(score: Score?, isWinner: Boolean, textAlign: TextAlign) {
    Text(
        text = score?.let { formatAccuracy(it.accuracy, currentLocale()) }
            ?: stringResource(R.string.compare_no_value),
        style = accuracyRowStyle(),
        fontWeight = if (isWinner) FontWeight.Bold else FontWeight.Normal,
        color = if (isWinner) BlStatsTheme.extendedColors.positive else Color.Unspecified,
        textAlign = textAlign,
        softWrap = false,
    )
}

/**
 * PP и число ошибок (при фулл-комбо — `FC`).
 *
 * @param showPpLine нужна строка PP; у стороны без PP она пустая, чтобы ошибки стояли на уровне соперника.
 */
@Composable
private fun ScoreStatsLines(score: Score, showPpLine: Boolean, textAlign: TextAlign) {
    val style = statsRowStyle()
    if (showPpLine) {
        Text(
            text = ppText(score).orEmpty(),
            style = style,
            color = MaterialTheme.colorScheme.primary,
            textAlign = textAlign,
            softWrap = false,
        )
    }
    Text(
        text = if (score.fullCombo) stringResource(DsR.string.ds_full_combo) else missesText(score.mistakes),
        style = style,
        color = if (score.fullCombo) BlStatsTheme.extendedColors.positive else BlStatsTheme.extendedColors.negative,
        textAlign = textAlign,
        softWrap = false,
    )
}
