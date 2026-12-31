package io.github.nahaichukplaton.blstats.core.network.beatleader

import io.github.nahaichukplaton.blstats.core.model.BeatLeaderEvent
import io.github.nahaichukplaton.blstats.core.model.BeatMap
import io.github.nahaichukplaton.blstats.core.model.BeatMapDifficulty
import io.github.nahaichukplaton.blstats.core.model.EventParticipant
import io.github.nahaichukplaton.blstats.core.model.EventScoreUnit
import io.github.nahaichukplaton.blstats.core.model.FeaturedPlaylist
import io.github.nahaichukplaton.blstats.core.model.MapInfo
import io.github.nahaichukplaton.blstats.core.model.Player
import io.github.nahaichukplaton.blstats.core.model.TrendingKind
import io.github.nahaichukplaton.blstats.core.model.TrendingMap
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.time.Instant
import kotlin.time.Duration.Companion.seconds

private const val STANDARD_MODE = "Standard"

/** `eventType` события, где каждый день новая карта. */
private const val EVENT_TYPE_MAP_OF_THE_DAY = 1

/** `eventType` танцевального события. */
private const val EVENT_TYPE_DANCE = 2

/** Earth Day 2023 и 2024: тип у них обычный, но считались скоры, а не PP. */
private val ScoreCountEvents = setOf(32, 48)

/** Порядок сложностей в ответе произвольный, см. [BeatMap.difficulties]. */
private val DifficultyOrder: Comparator<BeatMapDifficulty> =
    compareByDescending<BeatMapDifficulty> { it.difficulty.mode == STANDARD_MODE }
        .thenBy { it.difficulty.mode }
        .thenBy { it.difficulty.difficulty }

/** `null`, если нет ID, hash или названия. Нераспознанные сложности пропускаются. */
internal fun BeatMapDto.toModelOrNull(): BeatMap? {
    if (id == null || hash == null || name == null) return null
    return BeatMap(
        id = id,
        info = MapInfo(
            hash = hash,
            name = name,
            subName = subName.orEmpty(),
            author = author.orEmpty(),
            mapper = mapper.orEmpty(),
            coverUrl = coverImage?.takeIf(String::isNotEmpty),
            bpm = bpm,
            duration = duration.seconds,
        ),
        uploadedAt = Instant.ofEpochSecond(uploadTime),
        difficulties = difficulties.mapNotNull { it.toModelOrNull() }.sortedWith(DifficultyOrder),
    )
}

/** `null` там же, где у [toModelOrNull]. Лишнее для подборки число не отдаётся: сервер шлёт в нём 0. */
internal fun BeatMapDto.toTrendingMapOrNull(kind: TrendingKind): TrendingMap? = toModelOrNull()?.let { map ->
    TrendingMap(
        map = map,
        // Сумма по ответу, а не по модели: в модели нет сложностей, которые не распознаны.
        plays = if (kind.countsPlays) difficulties.sumOf { it.plays } else null,
        upvotes = if (kind == TrendingKind.BeatSaver) upvotes else null,
    )
}

private val TrendingKind.countsPlays: Boolean
    get() = when (this) {
        TrendingKind.Today, TrendingKind.Week, TrendingKind.NewPopular -> true
        TrendingKind.TopVoted, TrendingKind.BeatSaver -> false
    }

private fun BeatMapDifficultyDto.toModelOrNull(): BeatMapDifficulty? {
    val difficulty = DifficultyDto(value, difficultyName, modeName, status, stars).toModelOrNull()
    if (leaderboardId == null || difficulty == null) return null
    return BeatMapDifficulty(leaderboardId = leaderboardId, difficulty = difficulty, attempts = attempts)
}

/** `null`, если из ссылки не понять ID плейлиста: без него не открыть его карты. */
internal fun FeaturedPlaylistDto.toModelOrNull(): FeaturedPlaylist? = playlistIdOrNull(playlistLink)?.let { id ->
    FeaturedPlaylist(
        id = id,
        title = title.orEmpty(),
        description = description.orEmpty(),
        coverUrl = cover?.takeIf(String::isNotEmpty),
        mapCount = mapCount,
        owner = owner.orEmpty(),
        ownerAvatarUrl = ownerCover?.takeIf(String::isNotEmpty),
        ownerUrl = ownerLink?.takeIf(String::isNotEmpty),
    )
}

/** ID из ссылки вида `https://beatleader.com/playlist/106443`. */
private fun playlistIdOrNull(link: String?): Int? {
    val segments = link?.toHttpUrlOrNull()?.pathSegments?.filter(String::isNotEmpty).orEmpty()
    return segments.lastOrNull()
        ?.takeIf { segments.getOrNull(segments.lastIndex - 1) == "playlist" }
        ?.toIntOrNull()
        ?.takeIf { it > 0 }
}

/** `null`, если нет ID или названия. */
internal fun EventDto.toModelOrNull(): BeatLeaderEvent? {
    if (id == null || name == null) return null
    return BeatLeaderEvent(
        id = id,
        name = name,
        description = description.orEmpty(),
        imageUrl = image?.takeIf(String::isNotEmpty),
        endsAt = endDate.takeIf { it > 0 }?.let(Instant::ofEpochSecond),
        playlistId = playlistId.takeIf { it > 0 },
        scoreUnit = scoreUnit(),
        playerCount = playerCount,
        leader = leader?.toPlayerOrNull(),
    )
}

/** Единицы те же, что на сайте BeatLeader: сервер их не присылает. Неизвестный тип считается обычным, с PP. */
private fun EventDto.scoreUnit(): EventScoreUnit = when {
    id in ScoreCountEvents -> EventScoreUnit.Scores
    eventType == EVENT_TYPE_MAP_OF_THE_DAY || eventType == EVENT_TYPE_DANCE -> EventScoreUnit.Points
    else -> EventScoreUnit.Pp
}

private fun EventPlayerDto.toPlayerOrNull(): Player? {
    if (id == null || name == null) return null
    return Player(
        id = id,
        name = name,
        avatarUrl = avatar?.takeIf(String::isNotEmpty),
        country = country.orEmpty(),
        pp = pp,
        rank = rank,
        countryRank = countryRank,
    )
}

/** `null`, если нет ID или ника. */
internal fun EventPlayerDto.toParticipantOrNull(): EventParticipant? {
    if (id == null || name == null) return null
    return EventParticipant(
        id = id,
        name = name,
        avatarUrl = avatar?.takeIf(String::isNotEmpty),
        country = country.orEmpty(),
        score = pp,
        rank = rank,
        countryRank = countryRank,
    )
}
