package io.github.nahaichukplaton.blstats.core.model

import java.time.Instant

/**
 * Событие BeatLeader: соревнование на наборе карт.
 *
 * @property endsAt когда событие заканчивается; `null`, если срок не указан.
 * @property playlistId плейлист с картами события; `null`, если карт у события нет.
 * @property description может быть пустым.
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
    val playerCount: Int,
    val leader: Player?,
)

/**
 * Участник события. Отдельно от [Player], потому что [pp], [rank] и [countryRank] относятся к событию,
 * а не к мировому рейтингу.
 */
data class EventParticipant(
    val id: String,
    val name: String,
    val avatarUrl: String?,
    val country: String,
    val pp: Double,
    val rank: Int,
    val countryRank: Int,
)
