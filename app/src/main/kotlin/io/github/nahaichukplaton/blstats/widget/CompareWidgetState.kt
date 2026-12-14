package io.github.nahaichukplaton.blstats.widget

import io.github.nahaichukplaton.blstats.AppLink
import io.github.nahaichukplaton.blstats.core.data.repository.CachedScoreOnMap
import io.github.nahaichukplaton.blstats.core.data.repository.PinnedComparison
import io.github.nahaichukplaton.blstats.core.designsystem.format.formatAccuracy
import io.github.nahaichukplaton.blstats.core.designsystem.format.formatCount
import io.github.nahaichukplaton.blstats.core.designsystem.format.formatDecimal
import io.github.nahaichukplaton.blstats.core.model.Player
import io.github.nahaichukplaton.blstats.core.model.Score
import java.time.Instant
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

/**
 * Игрок виджета сравнения.
 *
 * @property weeklyPp изменение PP самого игрока за неделю (знак и цвет по его приросту); `null` без статистики.
 */
data class ComparePlayer(
    val id: String,
    val name: String,
    val pp: String,
    val rank: String,
    val avatarUrl: String? = null,
    val weeklyPp: WidgetChange? = null,
)

/** Что с моим скором на карте последнего скора соперника. */
sealed interface CompareMyScore {
    /** @property diff мой минус соперника в процентных пунктах, со знаком; плюс — я лучше. */
    data class Played(val accuracy: String, val diff: WidgetChange) : CompareMyScore

    data object NotPlayed : CompareMyScore

    /** Скор ещё не запрашивался (фоновая проверка не успела). */
    data object Unknown : CompareMyScore
}

/** Последний скор соперника и мой скор на той же карте. */
data class CompareLastScore(
    val scoreId: Long,
    val song: String,
    val coverUrl: String?,
    val opponentAccuracy: String,
    val mine: CompareMyScore,
)

/** Что показывает виджет сравнения. */
sealed interface CompareWidgetState {
    /** Ничего не закреплено. */
    data object NoPin : CompareWidgetState

    /** Пара закреплена, но профили ещё не загружены. */
    data object Loading : CompareWidgetState

    /**
     * @property a игрок слева, как закреплён.
     * @property b игрок справа.
     * @property ppDifference разница PP «я минус соперник» со знаком для меня: «+312.40» ([WidgetTrend.Up]), если я
     * впереди, «−312.40» ([WidgetTrend.Down]), если позади; при равенстве «0.00» ([WidgetTrend.Flat]). В `Regular`
     * стоит по центру, в `Strip` рядом с лидером; знак и цвет всегда про меня. Число без знака и направление
     * ([WidgetChange.amount] и [WidgetChange.trend]) строят фразу «▲ 520.50 pp ahead» / «▼ … behind» / «Tied»
     * (`compareDiffPhrase`).
     * @property leader кто впереди по PP; `null` при равенстве.
     * @property wins счёт «23 : 17» (побед A : побед B на общих картах); `null`, если сравнения нет в кэше.
     * @property opponentId тот из пары, кто не я (если я не в паре — B).
     * @property meId мой профиль в паре (если меня там нет — A).
     */
    data class Ready(
        val a: ComparePlayer,
        val b: ComparePlayer,
        val ppDifference: WidgetChange,
        val leader: CompareSide?,
        val wins: String?,
        val opponentId: String,
        val meId: String,
        val lastScore: CompareLastScore? = null,
        val updatedAt: Instant? = null,
    ) : CompareWidgetState {
        /** Хотя бы у одного игрока есть недельное изменение PP. */
        val hasWeekly: Boolean get() = a.weeklyPp != null || b.weeklyPp != null
    }
}

enum class CompareSide { A, B }

/** Победы на общих картах. */
data class CompareWins(val a: Int, val b: Int)

/** Кто «я» и кто соперник в закреплённой паре. */
data class CompareSides(val meId: String, val opponentId: String)

/** Я — тот из пары, чей ID совпал с [myId]: если это B, соперник A; иначе (A или меня нет) я — A, соперник B. */
fun compareSides(pin: PinnedComparison, myId: String?): CompareSides =
    if (myId != null && myId == pin.playerBId) {
        CompareSides(meId = pin.playerBId, opponentId = pin.playerAId)
    } else {
        CompareSides(meId = pin.playerAId, opponentId = pin.playerBId)
    }

/** Ключ, под которым хранится время обновления закреплённой пары (рядом со временем обновления игроков). */
fun compareRefreshKey(pin: PinnedComparison): String = "compare_${pin.playerAId}_${pin.playerBId}"

private const val HUNDREDTHS = 100.0

/**
 * Состояние виджета сравнения по закреплённой паре и кэшу. Числа форматируются как в профиле. Последний скор
 * показывается, только если он соперника.
 *
 * @param wins победы из кэша сравнения; `null` — в кэше его нет.
 * @param opponentScore последний скор соперника из кэша.
 * @param mine что кэш знает о моём скоре на этой карте; `null` — не спрашивали.
 */
@Suppress("LongParameterList") // входы одной сборки состояния
fun compareWidgetState(
    pin: PinnedComparison?,
    myId: String?,
    playerA: Player?,
    playerB: Player?,
    locale: Locale,
    wins: CompareWins? = null,
    opponentScore: Score? = null,
    mine: CachedScoreOnMap? = null,
    updatedAt: Instant? = null,
): CompareWidgetState {
    val loaded = pin != null && playerA?.id == pin.playerAId && playerB?.id == pin.playerBId
    return when {
        pin == null -> CompareWidgetState.NoPin
        !loaded -> CompareWidgetState.Loading
        else -> ready(pin, myId, playerA, playerB, locale, wins, opponentScore, mine, updatedAt)
    }
}

@Suppress("LongParameterList") // входы одной сборки состояния
private fun ready(
    pin: PinnedComparison,
    myId: String?,
    playerA: Player,
    playerB: Player,
    locale: Locale,
    wins: CompareWins?,
    opponentScore: Score?,
    mine: CachedScoreOnMap?,
    updatedAt: Instant?,
): CompareWidgetState {
    val sides = compareSides(pin, myId)
    val diffHundredths = ((playerA.pp - playerB.pp) * HUNDREDTHS).roundToLong()
    // Знак — для меня: я позади, значит минус. Если меня в паре нет, «я» — A.
    val myDiff = if (sides.meId == playerA.id) diffHundredths else -diffHundredths
    return CompareWidgetState.Ready(
        a = comparePlayer(playerA, locale),
        b = comparePlayer(playerB, locale),
        ppDifference = change(formatDecimal(abs(diffHundredths) / HUNDREDTHS, locale), myDiff),
        leader = when {
            diffHundredths > 0 -> CompareSide.A
            diffHundredths < 0 -> CompareSide.B
            else -> null
        },
        wins = wins?.let { "${formatCount(it.a, locale)} : ${formatCount(it.b, locale)}" },
        opponentId = sides.opponentId,
        meId = sides.meId,
        lastScore = opponentScore?.takeIf { it.playerId == sides.opponentId }
            ?.let { compareLastScore(it, mine, locale) },
        updatedAt = updatedAt,
    )
}

private fun comparePlayer(player: Player, locale: Locale) = ComparePlayer(
    id = player.id,
    name = player.name,
    pp = formatDecimal(player.pp, locale),
    rank = "#" + formatCount(player.rank, locale),
    avatarUrl = player.avatarUrl,
    weeklyPp = player.stats?.let { ppChange(player.pp, it.lastWeekPp, locale) },
)

private fun compareLastScore(score: Score, mine: CachedScoreOnMap?, locale: Locale) = CompareLastScore(
    scoreId = score.id,
    song = score.map.name,
    coverUrl = score.map.coverUrl,
    opponentAccuracy = formatAccuracy(score.accuracy, locale),
    mine = when (mine) {
        is CachedScoreOnMap.Played -> {
            val hundredths = ((mine.score.accuracy - score.accuracy) * PERCENT * HUNDREDTHS).roundToLong()
            CompareMyScore.Played(
                accuracy = formatAccuracy(mine.score.accuracy, locale),
                diff = change(formatDecimal(abs(hundredths) / HUNDREDTHS, locale) + "%", hundredths),
            )
        }
        CachedScoreOnMap.NotPlayed -> CompareMyScore.NotPlayed
        CachedScoreOnMap.Unknown, null -> CompareMyScore.Unknown
    },
)

private const val PERCENT = 100

/**
 * Куда вести нажатие на виджет сравнения. «Открыть скор соперника» без скора ведёт на сравнение, без закреплённой
 * пары — в приложение. Ссылка на сравнение принимает только ID из цифр: другие ведут в приложение.
 */
fun compareTapTarget(config: CompareWidgetConfig, pin: PinnedComparison?, state: CompareWidgetState): TapTarget {
    val comparison = pin?.takeIf { AppLink.isPlayerId(it.playerAId) && AppLink.isPlayerId(it.playerBId) }
        ?.let { TapTarget.Compare(it.playerAId, it.playerBId) } ?: TapTarget.App
    val lastScore = (state as? CompareWidgetState.Ready)?.lastScore
    return when (config.tapAction) {
        CompareTapAction.OpenApp -> TapTarget.App
        CompareTapAction.OpenComparison -> comparison
        CompareTapAction.OpenOpponentScore -> lastScore?.let { TapTarget.Score(it.scoreId) } ?: comparison
    }
}
