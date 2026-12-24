package io.github.nahaichukplaton.blstats.feature.compare

import androidx.annotation.VisibleForTesting
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import io.github.nahaichukplaton.blstats.core.designsystem.component.BlStatsCard
import io.github.nahaichukplaton.blstats.core.designsystem.component.BlStatsCardAction
import io.github.nahaichukplaton.blstats.core.designsystem.component.CardActionSweep
import io.github.nahaichukplaton.blstats.core.designsystem.component.PlayerAvatar
import io.github.nahaichukplaton.blstats.core.designsystem.component.cardActionSpec
import io.github.nahaichukplaton.blstats.core.designsystem.format.currentLocale
import io.github.nahaichukplaton.blstats.core.designsystem.format.formatAccuracy
import io.github.nahaichukplaton.blstats.core.designsystem.format.formatCount
import io.github.nahaichukplaton.blstats.core.designsystem.format.formatDecimal
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme
import io.github.nahaichukplaton.blstats.core.designsystem.theme.tabularNumbers
import io.github.nahaichukplaton.blstats.core.model.ComparisonSide
import io.github.nahaichukplaton.blstats.core.model.Player
import kotlin.coroutines.coroutineContext
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

private val SlotGap = 4.dp

internal const val CompareSlotATag = "compare_slot_a"
internal const val CompareWinsCardTag = "compare_wins_card"
internal const val CompareStatsCardTag = "compare_stats_card"
internal const val CompareSlotBTag = "compare_slot_b"
internal const val CompareSwapTag = "compare_swap"
internal const val SwapAnimationMillis = 550
private const val SwapMinScale = 0.5f
private const val HalfTurnDegrees = 180f

/** Для тестов: угол поворота иконки обмена по часовой, в градусах; та же лямбда задаёт rotationZ. */
@VisibleForTesting
internal val SwapIconDegreesKey = SemanticsPropertyKey<() -> Float>("SwapIconDegrees")

/**
 * Два слота игроков с кнопкой «поменять местами» между ними.
 *
 * @param showProfileButtons показывать ли в выбранных слотах кнопки «Открыть профиль».
 */
@Composable
internal fun PlayerSlots(
    playerA: SlotState,
    playerB: SlotState,
    showProfileButtons: Boolean,
    onEvent: (CompareEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    // Обмен определяем по смене пары прямо в композиции: так в первом кадре после смены состояния
    // фаза анимации ещё прежняя, и карточки остаются на старых местах без кадра в итоговой позиции.
    val identities = slotIdentity(playerA) to slotIdentity(playerB)
    var previous by remember { mutableStateOf(identities) }
    var swaps by remember { mutableIntStateOf(0) }
    if (identities != previous) {
        if (isSwap(previous, identities)) swaps++
        previous = identities
    }
    // Накопленная фаза: каждый обмен добавляет единицу, поэтому угол не откатывается, а повторный обмен
    // посреди анимации продолжает движение с текущего места.
    val phase = remember { Animatable(0f) }
    LaunchedEffect(swaps) {
        if (coroutineContext[MotionDurationScale]?.scaleFactor == 0f) {
            // Системные анимации выключены: сразу итог.
            phase.snapTo(swaps.toFloat())
        } else {
            phase.animateTo(swaps.toFloat(), tween(SwapAnimationMillis, easing = FastOutSlowInEasing))
        }
    }

    // Размеры (не позиции) не зависят от graphicsLayer, поэтому радиус не «плывёт» во время анимации.
    var slotWidth by remember { mutableFloatStateOf(0f) }
    var slotHeight by remember { mutableFloatStateOf(0f) }
    var buttonWidth by remember { mutableFloatStateOf(0f) }
    val gap = with(LocalDensity.current) { SlotGap.toPx() }
    val mirrored = LocalLayoutDirection.current == LayoutDirection.Rtl
    val iconDegrees = remember { { phase.value * HalfTurnDegrees } }

    // Одна орбита на слот: слоты отличаются только стороной.
    fun orbit(isStart: Boolean) = Modifier.swapOrbit(
        SwapOrbit(
            phase = { phase.value - swaps },
            isStart = isStart,
            radiusX = { (slotWidth + buttonWidth) / 2f + gap },
            radiusY = { slotHeight * (1f - SwapMinScale) / 2f },
            mirrored = mirrored,
        ),
    )
    val startOrbit = remember(mirrored, gap) { orbit(isStart = true) }
    val endOrbit = remember(mirrored, gap) { orbit(isStart = false) }
    val buttonModifier = remember(iconDegrees) {
        Modifier
            // Поверх карточек: повторный тап во время анимации всегда попадает в кнопку.
            .zIndex(1f)
            .testTag(CompareSwapTag)
            .semantics { this[SwapIconDegreesKey] = iconDegrees }
            .onSizeChanged { buttonWidth = it.width.toFloat() }
    }

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(SlotGap),
    ) {
        PlayerSlot(
            slot = playerA,
            emptyLabel = stringResource(R.string.compare_slot_a),
            showProfileButton = showProfileButtons,
            onEvent = onEvent,
            onClick = { onEvent(CompareEvent.PickPlayer(CompareSlot.A)) },
            sweep = CardActionSweep.FromStart,
            modifier = Modifier
                .weight(1f)
                .onSizeChanged {
                    slotWidth = it.width.toFloat()
                    slotHeight = it.height.toFloat()
                }
                .then(startOrbit)
                .testTag(CompareSlotATag),
        )
        IconButton(
            onClick = { onEvent(CompareEvent.SwapPlayers) },
            modifier = buttonModifier,
        ) {
            Icon(
                painter = painterResource(R.drawable.compare_ic_swap),
                contentDescription = stringResource(R.string.compare_swap),
                modifier = Modifier.graphicsLayer { rotationZ = iconDegrees() },
            )
        }
        PlayerSlot(
            slot = playerB,
            emptyLabel = stringResource(R.string.compare_slot_b),
            showProfileButton = showProfileButtons,
            onEvent = onEvent,
            onClick = { onEvent(CompareEvent.PickPlayer(CompareSlot.B)) },
            sweep = CardActionSweep.FromEnd,
            modifier = Modifier
                .weight(1f)
                .then(endOrbit)
                .testTag(CompareSlotBTag),
        )
    }
}

/** Идентичность слота для распознавания обмена: ID выбранного игрока или `null` для пустого слота. */
private fun slotIdentity(slot: SlotState): String? = (slot as? SlotState.Selected)?.playerId

/** Обмен: пара стала зеркальной прежней и при этом изменилась (два пустых слота обменом не считаются). */
internal fun isSwap(old: Pair<String?, String?>, new: Pair<String?, String?>): Boolean =
    new.first == old.second && new.second == old.first && new != old

/**
 * Параметры движения карточки по полуэллипсу вокруг кнопки обмена. Всё лямбдами: значения читаются
 * в фазе отрисовки, без рекомпозиции на каждый кадр.
 *
 * @param phase прогресс текущего обмена в долях полуоборота: от -1 (карточка в слоте напротив) до 0 (на месте).
 * @param isStart карточка стоит в слоте начала строки (слева в LTR).
 */
private class SwapOrbit(
    val phase: () -> Float,
    val isStart: Boolean,
    val radiusX: () -> Float,
    val radiusY: () -> Float,
    val mirrored: Boolean,
)

/**
 * Карточка с начала строки идёт на сторону конца поверху, с конца строки на начало понизу (по часовой
 * вокруг центра кнопки). Угол на эллипсе: `from + π·phase`; в верхней и нижней точке карточка уменьшается.
 */
private fun Modifier.swapOrbit(orbit: SwapOrbit): Modifier = graphicsLayer {
    val restAngle = if (orbit.isStart) PI else 0.0
    val angle = restAngle + PI * orbit.phase()
    val side = if (orbit.mirrored) -1f else 1f
    translationX = side * orbit.radiusX() * (cos(angle) - cos(restAngle)).toFloat()
    translationY = orbit.radiusY() * sin(angle).toFloat()
    val scale = 1f - (1f - SwapMinScale) * abs(sin(angle)).toFloat()
    scaleX = scale
    scaleY = scale
}

@Composable
private fun PlayerSlot(
    slot: SlotState,
    emptyLabel: String,
    showProfileButton: Boolean,
    onEvent: (CompareEvent) -> Unit,
    onClick: () -> Unit,
    sweep: CardActionSweep,
    modifier: Modifier = Modifier,
) {
    val player = (slot as? SlotState.Selected)?.player
    val actionVisible = showProfileButton && slot is SlotState.Selected
    // С секцией нижний отступ меньше (полоса ближе к рангу); меняется за то же время и по той же кривой,
    // что и раскрытие секции, иначе полоса «подпрыгнет».
    val bottomPadding by animateDpAsState(
        targetValue = if (actionVisible) 6.dp else 12.dp,
        animationSpec = cardActionSpec(),
        label = "slotBottomPadding",
    )
    BlStatsCard(onClick = onClick, modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, top = 12.dp, end = 12.dp, bottom = bottomPadding),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            PlayerAvatar(
                avatarUrl = player?.avatarUrl,
                name = player?.name ?: emptyLabel,
                size = 48.dp,
                decorative = true,
            )
            Text(
                text = when (slot) {
                    SlotState.Empty -> emptyLabel
                    // Пока профиль грузится, показываем ID: он уже известен.
                    is SlotState.Selected -> player?.name ?: slot.playerId
                },
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = if (player != null) {
                    // У игроков без PP сервер отдаёт место 0: вместо него тире.
                    val rank = if (player.rank > 0) {
                        formatCount(player.rank, currentLocale())
                    } else {
                        stringResource(R.string.compare_no_value)
                    }
                    stringResource(R.string.compare_rank_value, rank)
                } else {
                    stringResource(R.string.compare_slot_choose)
                },
                style = MaterialTheme.typography.bodySmall.tabularNumbers(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
        // Вне отступов верхней части: полоса идёт от края до края карточки.
        BlStatsCardAction(
            text = stringResource(R.string.compare_view_profile),
            onClick = { (slot as? SlotState.Selected)?.let { onEvent(CompareEvent.OpenProfile(it.playerId)) } },
            visible = actionVisible,
            sweep = sweep,
        )
    }
}

/** Показатели профилей «A против B» с подсветкой лучшего значения. */
@Composable
internal fun StatsCard(
    playerA: Player,
    playerB: Player,
    modifier: Modifier = Modifier,
    entrance: StatEntrance? = null,
) {
    val locale = currentLocale()
    BlStatsCard(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            StatRow(
                label = stringResource(R.string.compare_metric_pp),
                valueA = formatDecimal(playerA.pp, locale),
                valueB = formatDecimal(playerB.pp, locale),
                better = betterSide(playerA.pp, playerB.pp),
                index = 3,
                entrance = entrance,
            )
            StatRow(
                label = stringResource(R.string.compare_metric_rank),
                valueA = stringResource(R.string.compare_rank_value, formatCount(playerA.rank, locale)),
                valueB = stringResource(R.string.compare_rank_value, formatCount(playerB.rank, locale)),
                better = betterSide(playerA.rank.toDouble(), playerB.rank.toDouble(), lowerIsBetter = true),
                index = 4,
                entrance = entrance,
            )
            val accuracyA = playerA.stats?.averageRankedAccuracy
            val accuracyB = playerB.stats?.averageRankedAccuracy
            StatRow(
                label = stringResource(R.string.compare_metric_accuracy),
                valueA = accuracyA?.let { formatAccuracy(it, locale) },
                valueB = accuracyB?.let { formatAccuracy(it, locale) },
                better = betterSide(accuracyA, accuracyB),
                index = 5,
                entrance = entrance,
            )
            val topPpA = playerA.stats?.topPp
            val topPpB = playerB.stats?.topPp
            StatRow(
                label = stringResource(R.string.compare_metric_top_pp),
                valueA = topPpA?.let { formatDecimal(it, locale) },
                valueB = topPpB?.let { formatDecimal(it, locale) },
                better = betterSide(topPpA, topPpB),
                index = 6,
                entrance = entrance,
            )
        }
    }
}

/**
 * @param valueA значение игрока A; `null` — неизвестно, показывается прочерк.
 * @param index номер строки в общей лесенке появления.
 */
@Composable
private fun StatRow(
    label: String,
    valueA: String?,
    valueB: String?,
    better: ComparisonSide?,
    index: Int,
    entrance: StatEntrance?,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        StatValue(
            value = valueA,
            highlighted = better == ComparisonSide.A,
            textAlign = TextAlign.Start,
            modifier = Modifier
                .weight(1f)
                .statEntrance(index, entrance, movesOnSwap = true, tag = statEntranceValueTag(index, left = true)),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .weight(1f)
                .statEntrance(index, entrance),
        )
        StatValue(
            value = valueB,
            highlighted = better == ComparisonSide.B,
            textAlign = TextAlign.End,
            modifier = Modifier
                .weight(1f)
                .statEntrance(index, entrance, movesOnSwap = true, tag = statEntranceValueTag(index, left = false)),
        )
    }
}

@Composable
private fun StatValue(
    value: String?,
    highlighted: Boolean,
    textAlign: TextAlign,
    modifier: Modifier = Modifier,
) {
    Text(
        text = value ?: stringResource(R.string.compare_no_value),
        style = MaterialTheme.typography.titleMedium.tabularNumbers(),
        fontWeight = if (highlighted) FontWeight.Bold else FontWeight.Normal,
        color = if (highlighted) BlStatsTheme.extendedColors.positive else Color.Unspecified,
        textAlign = textAlign,
        maxLines = 1,
        modifier = modifier,
    )
}
