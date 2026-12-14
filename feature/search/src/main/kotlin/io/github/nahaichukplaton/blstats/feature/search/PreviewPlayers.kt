package io.github.nahaichukplaton.blstats.feature.search

import io.github.nahaichukplaton.blstats.core.model.Clan
import io.github.nahaichukplaton.blstats.core.model.FollowedPlayer
import io.github.nahaichukplaton.blstats.core.model.Player

/** Данные для @Preview экрана поиска. */
internal object PreviewPlayers {
    private val first = Player(
        id = "76561190000000001",
        name = "PlayerOne",
        avatarUrl = null,
        country = "UA",
        pp = 12_345.67,
        rank = 1_234,
        countryRank = 42,
        clans = listOf(Clan(id = 1, tag = "DEMO", color = "#ffdd00")),
    )

    val all = listOf(
        first,
        first.copy(
            id = "76561190000000002",
            name = "A Player With A Very Long Nickname That Does Not Fit",
            country = "PL",
            pp = 987.6,
            rank = 123_456,
            clans = listOf(Clan(id = 2, tag = "LONG", color = null), Clan(id = 3, tag = "TAG", color = "#33ccff")),
        ),
        first.copy(id = "76561190000000003", name = "NoCountry", country = "not set", clans = emptyList()),
    )

    val following = listOf(
        FollowedPlayer(id = "76561190000000004", name = "MutualFriend", avatarUrl = null, mutual = true),
        FollowedPlayer(
            id = "76561190000000005",
            name = "A Followed Player With A Very Long Nickname That Does Not Fit",
            avatarUrl = null,
            mutual = false,
        ),
    )
}
