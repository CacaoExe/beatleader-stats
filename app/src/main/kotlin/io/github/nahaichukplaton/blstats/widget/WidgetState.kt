package io.github.nahaichukplaton.blstats.widget

import io.github.nahaichukplaton.blstats.core.designsystem.component.SkillValues
import io.github.nahaichukplaton.blstats.core.designsystem.format.countryFlagEmoji
import io.github.nahaichukplaton.blstats.core.designsystem.format.formatAccuracy
import io.github.nahaichukplaton.blstats.core.designsystem.format.formatCount
import io.github.nahaichukplaton.blstats.core.designsystem.format.formatDecimal
import io.github.nahaichukplaton.blstats.core.model.Player
import io.github.nahaichukplaton.blstats.core.model.Score
import java.time.Instant
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

/** Направление изменения за неделю. */
enum class WidgetTrend { Up, Down, Flat }

/**
 * Изменение показателя за неделю.
 *
 * @property text готовый текст со знаком.
 * @property trend направление для цвета.
 * @property amount то же число без знака: от него строится стрелка ранга.
 */
data class WidgetChange(val text: String, val trend: WidgetTrend, val amount: String)

/**
 * Последний скор игрока для виджета.
 *
 * @property accuracy точность с «%».
 * @property pp число PP без подписи; `null` у скора без PP (нерейтинговая карта).
 */
data class WidgetLastScore(
    val scoreId: Long,
    val song: String,
    val coverUrl: String?,
    val accuracy: String,
    val pp: String?,
)

/** Что показывает виджет. */
sealed interface WidgetState {
    /** Профиль не закреплён. */
    data object NoProfile : WidgetState

    /** Профиль закреплён, но ещё не загружен (первая проверка не прошла). */
    data object Loading : WidgetState

    /**
     * @property pp число PP с двумя знаками, без подписи.
     * @property rank глобальный ранг с «#»; без ранга — «#—».
     * @property ppChange изменение PP за неделю; `null`, пока нет недельной статистики.
     * @property rankChange изменение ранга за неделю: «плюс» — поднялся.
     * @property country флаг и ранг в стране (`🇺🇦 #210`); `null`, если страна не указана.
     * @property skills PP по осям треугольника навыков; `null`, пока нет статистики или все оси равны нулю.
     * @property updatedAt когда данные игрока последний раз успешно загрузили; `null`, если неизвестно.
     */
    data class Profile(
        val name: String,
        val pp: String,
        val rank: String,
        val ppChange: WidgetChange?,
        val rankChange: WidgetChange?,
        val avatarUrl: String? = null,
        val country: String? = null,
        val skills: SkillValues? = null,
        val lastScore: WidgetLastScore? = null,
        val updatedAt: Instant? = null,
    ) : WidgetState
}

private const val PP_SCALE = 100.0
private const val MINUS = "−"
private const val UNKNOWN_RANK = "#—"
private val COUNTRY_CODE_LENGTHS = 2..3

/**
 * Состояние виджета по ID показываемого игрока и закэшированному профилю. Числа считаются так же, как в шапке
 * профиля.
 *
 * @param playerId чей профиль показываем (для «моего» это закреплённый ID); `null` — профиль не выбран.
 */
fun widgetState(
    playerId: String?,
    player: Player?,
    locale: Locale,
    lastScore: Score? = null,
    updatedAt: Instant? = null,
): WidgetState = when {
    playerId == null -> WidgetState.NoProfile
    player == null || player.id != playerId -> WidgetState.Loading
    else -> WidgetState.Profile(
        name = player.name,
        pp = formatDecimal(player.pp, locale),
        rank = rankText(player.rank, locale),
        ppChange = player.stats?.let { ppChange(player.pp, it.lastWeekPp, locale) },
        rankChange = player.stats?.let { rankChange(player.rank, it.lastWeekRank, locale) },
        avatarUrl = player.avatarUrl,
        country = countryText(player, locale),
        skills = player.stats
            ?.let { SkillValues(acc = it.accPp, tech = it.techPp, pass = it.passPp) }
            ?.takeIf { it.hasSkills },
        lastScore = lastScore?.takeIf { it.playerId == player.id }?.let { lastScore(it, locale) },
        updatedAt = updatedAt,
    )
}

private fun lastScore(score: Score, locale: Locale) = WidgetLastScore(
    scoreId = score.id,
    song = score.map.name,
    coverUrl = score.map.coverUrl,
    accuracy = formatAccuracy(score.accuracy, locale),
    pp = score.pp.takeIf { it > 0.0 }?.let { formatDecimal(it, locale) },
)

/** Глобальный ранг. У игроков без PP сервер отдаёт 0: вместо него тире. */
internal fun rankText(rank: Int, locale: Locale): String =
    if (rank > 0) "#" + formatCount(rank, locale) else UNKNOWN_RANK

/** Флаг (или код страны, если флага нет) и ранг в стране; `null`, если страны нет. */
private fun countryText(player: Player, locale: Locale): String? {
    val code = player.country.trim()
    val label = countryFlagEmoji(code).ifEmpty { null }
        ?: code.takeIf { it.length in COUNTRY_CODE_LENGTHS && it.all(Char::isLetter) }?.uppercase()
    return label?.let { if (player.countryRank > 0) "$it #${formatCount(player.countryRank, locale)}" else it }
}

internal fun ppChange(current: Double, lastWeek: Double, locale: Locale): WidgetChange {
    val hundredths = ((current - lastWeek) * PP_SCALE).roundToLong()
    return change(formatDecimal(abs(hundredths) / PP_SCALE, locale), hundredths)
}

/** `null`, если ранга неделю назад нет. */
private fun rankChange(current: Int, lastWeek: Int, locale: Locale): WidgetChange? {
    if (lastWeek <= 0 || current <= 0) return null
    val gained = (lastWeek - current).toLong()
    return change(formatCount(abs(gained).toInt(), locale), gained)
}

internal fun change(absolute: String, sign: Long): WidgetChange = when {
    sign > 0 -> WidgetChange("+$absolute", WidgetTrend.Up, absolute)
    sign < 0 -> WidgetChange(MINUS + absolute, WidgetTrend.Down, absolute)
    else -> WidgetChange(absolute, WidgetTrend.Flat, absolute)
}
