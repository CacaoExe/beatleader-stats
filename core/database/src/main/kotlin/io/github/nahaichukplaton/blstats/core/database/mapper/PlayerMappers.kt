package io.github.nahaichukplaton.blstats.core.database.mapper

import io.github.nahaichukplaton.blstats.core.database.entity.PlayerClanEntity
import io.github.nahaichukplaton.blstats.core.database.entity.PlayerEntity
import io.github.nahaichukplaton.blstats.core.database.entity.PlayerWithClans
import io.github.nahaichukplaton.blstats.core.database.entity.RankHistoryEntity
import io.github.nahaichukplaton.blstats.core.model.Clan
import io.github.nahaichukplaton.blstats.core.model.Player
import io.github.nahaichukplaton.blstats.core.model.PlayerStats
import io.github.nahaichukplaton.blstats.core.model.RankHistoryPoint
import java.time.Instant

fun Player.toEntity(): PlayerEntity = PlayerEntity(
    id = id,
    name = name,
    avatarUrl = avatarUrl,
    country = country,
    pp = pp,
    rank = rank,
    countryRank = countryRank,
    accPp = stats?.accPp,
    passPp = stats?.passPp,
    techPp = stats?.techPp,
    lastWeekPp = stats?.lastWeekPp,
    lastWeekRank = stats?.lastWeekRank,
    lastWeekCountryRank = stats?.lastWeekCountryRank,
    averageRankedAccuracy = stats?.averageRankedAccuracy,
    topPp = stats?.topPp,
    totalPlayCount = stats?.totalPlayCount,
    rankedPlayCount = stats?.rankedPlayCount,
)

fun Player.toClanEntities(): List<PlayerClanEntity> = clans.mapIndexed { index, clan ->
    PlayerClanEntity(playerId = id, clanId = clan.id, tag = clan.tag, color = clan.color, position = index)
}

fun PlayerWithClans.toModel(): Player = Player(
    id = player.id,
    name = player.name,
    avatarUrl = player.avatarUrl,
    country = player.country,
    pp = player.pp,
    rank = player.rank,
    countryRank = player.countryRank,
    clans = clans.sortedBy { it.position }.map { Clan(id = it.clanId, tag = it.tag, color = it.color) },
    stats = player.statsOrNull(),
)

@Suppress("ComplexCondition", "CyclomaticComplexMethod")
private fun PlayerEntity.statsOrNull(): PlayerStats? =
    if (accPp == null || passPp == null || techPp == null || lastWeekPp == null || lastWeekRank == null ||
        lastWeekCountryRank == null || averageRankedAccuracy == null || topPp == null ||
        totalPlayCount == null || rankedPlayCount == null
    ) {
        null
    } else {
        PlayerStats(
            accPp = accPp,
            passPp = passPp,
            techPp = techPp,
            lastWeekPp = lastWeekPp,
            lastWeekRank = lastWeekRank,
            lastWeekCountryRank = lastWeekCountryRank,
            averageRankedAccuracy = averageRankedAccuracy,
            topPp = topPp,
            totalPlayCount = totalPlayCount,
            rankedPlayCount = rankedPlayCount,
        )
    }

fun RankHistoryPoint.toEntity(playerId: String): RankHistoryEntity = RankHistoryEntity(
    playerId = playerId,
    timestamp = timestamp.epochSecond,
    pp = pp,
    rank = rank,
    countryRank = countryRank,
    averageRankedAccuracy = averageRankedAccuracy,
)

fun RankHistoryEntity.toModel(): RankHistoryPoint = RankHistoryPoint(
    timestamp = Instant.ofEpochSecond(timestamp),
    pp = pp,
    rank = rank,
    countryRank = countryRank,
    averageRankedAccuracy = averageRankedAccuracy,
)
