package io.github.nahaichukplaton.blstats.core.model

import java.time.Instant

/**
 * Событие BeatLeader: соревнование на наборе карт.
 *
 * @property endsAt когда событие заканчивается; `null`, если срок не указан.
 * @property playlistId плейлист с картами события; `null`, если карт у события нет.
 * @property description может быть пустым.
 * @property scoreUnit в чём измеряется [EventParticipant.score] у участников.
 * @property playerCount сколько игроков участвует. Список участников бывает короче.
 * @property leader первое место; `null`, если его нет. PP и ранги здесь мировые, а не в событии;
 * `stats` и `clans` не заполнены.
 */
data class BeatLeaderEvent(
    val id: Int,
    val name: String,
    val description: String,
    val imageUrl: String?,
    val endsAt: Instant?,
    val playlistId: Int?,
    val scoreUnit: EventScoreUnit,
    val playerCount: Int,
    val leader: Player?,
)

/** Единица результата в событии. */
enum class EventScoreUnit {
    /** PP, набранные на картах события. */
    Pp,

    /** Очки по правилам самого события. */
    Points,

    /** Число скоров. */
    Scores,
}

/**
 * Участник события. Отдельно от [Player], потому что [score], [rank] и [countryRank] относятся к событию,
 * а не к мировому рейтингу.
 *
 * @property score результат в событии. Это не всегда PP: единица указана у события, [BeatLeaderEvent.scoreUnit].
 */
data class EventParticipant(
    val id: String,
    val name: String,
    val avatarUrl: String?,
    val country: String,
    val score: Double,
    val rank: Int,
    val countryRank: Int,
)
