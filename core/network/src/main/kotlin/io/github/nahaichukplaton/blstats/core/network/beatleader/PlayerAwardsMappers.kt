package io.github.nahaichukplaton.blstats.core.network.beatleader

import io.github.nahaichukplaton.blstats.core.model.Achievement
import io.github.nahaichukplaton.blstats.core.model.Badge
import java.time.Instant

/** Скрытые значки не показываем; сначала с высоким `priority`, внутри — свежие. */
internal fun List<BadgeDto>.toBadges(): List<Badge> = this
    .filter { !it.hidden && !it.image.isNullOrEmpty() }
    .sortedWith(compareByDescending<BadgeDto> { it.priority }.thenByDescending { it.timeset })
    .map {
        Badge(
            id = it.id,
            description = it.description.orEmpty(),
            imageUrl = it.image.orEmpty(),
            link = it.link?.takeIf(String::isNotEmpty),
            awardedAt = Instant.ofEpochSecond(it.timeset),
        )
    }

/** `null`, если в ответе нет описания достижения. Без данных об уровне считаем, что получен первый из одного. */
internal fun AchievementDto.toModelOrNull(): Achievement? {
    val description = achievementDescription ?: return null
    val earned = level?.level ?: 1
    val maxLevel = maxOf(earned, description.levels.orEmpty().maxOfOrNull { it.level } ?: earned)
    return Achievement(
        id = id,
        name = description.name.orEmpty(),
        description = description.description.orEmpty(),
        iconUrl = level?.image?.takeIf(String::isNotEmpty),
        level = earned,
        maxLevel = maxLevel,
        levelName = level?.name.orEmpty(),
        awardedAt = Instant.ofEpochSecond(timeset),
    )
}
