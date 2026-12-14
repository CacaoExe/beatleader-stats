package io.github.nahaichukplaton.blstats.feature.profile

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import io.github.nahaichukplaton.blstats.core.designsystem.component.BlStatsButton
import io.github.nahaichukplaton.blstats.core.designsystem.component.BlStatsCard
import io.github.nahaichukplaton.blstats.core.model.Achievement
import io.github.nahaichukplaton.blstats.core.model.Badge
import io.github.nahaichukplaton.blstats.core.model.PlayerAwards

/** Высота значка: у BeatLeader они маленькие и широкие (около 80x30), ширина берётся из картинки. */
private val BadgeHeight = 30.dp

/** Пока картинка не загрузилась (или не загрузилась вовсе), значок занимает типичную ширину, строки не прыгают. */
private val BadgeMinWidth = 80.dp
private val AchievementIconSize = 40.dp
private val MinTouchHeight = 48.dp

/** Что показано в окне с описанием: значок или достижение. */
private sealed interface AwardDetails {
    data class OfBadge(val badge: Badge) : AwardDetails

    data class OfAchievement(val achievement: Achievement) : AwardDetails
}

/**
 * Карточка значков и достижений. Ничего не рисует, если нет ни того, ни другого.
 * Нажатие на значок или достижение открывает окно с описанием, у значка со ссылкой — с кнопкой «Open».
 */
@Composable
internal fun AwardsCard(awards: PlayerAwards, modifier: Modifier = Modifier) {
    if (awards.badges.isEmpty() && awards.achievements.isEmpty()) return
    // Сохраняем только ключ: объект берём из текущих наград, чтобы окно пережило поворот.
    var openKey by rememberSaveable(stateSaver = AwardKeySaver) { mutableStateOf<AwardKey?>(null) }
    val details = openKey?.let { resolveDetails(awards, it) }
    if (openKey != null && details == null) openKey = null
    BlStatsCard(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(awardsTitle(awards)),
                style = MaterialTheme.typography.titleMedium,
            )
            if (awards.badges.isNotEmpty()) {
                BadgeFlow(awards.badges, onClick = { openKey = AwardKey(AwardKind.Badge, it.id) })
            }
            awards.achievements.forEach { achievement ->
                AchievementRow(achievement, onClick = { openKey = AwardKey(AwardKind.Achievement, achievement.id) })
            }
        }
    }
    details?.let { AwardDialog(it, onDismiss = { openKey = null }) }
}

private enum class AwardKind { Badge, Achievement }

/** Что открыто в окне: вид и id, этого хватает, чтобы восстановить окно после пересоздания. */
private data class AwardKey(val kind: AwardKind, val id: Int)

private val AwardKeySaver = Saver<AwardKey?, List<Int>>(
    save = { key -> key?.let { listOf(it.kind.ordinal, it.id) } ?: emptyList() },
    restore = { saved -> if (saved.size == 2) AwardKey(AwardKind.entries[saved[0]], saved[1]) else null },
)

private fun resolveDetails(awards: PlayerAwards, key: AwardKey): AwardDetails? = when (key.kind) {
    AwardKind.Badge -> awards.badges.firstOrNull { it.id == key.id }?.let { AwardDetails.OfBadge(it) }
    AwardKind.Achievement ->
        awards.achievements.firstOrNull { it.id == key.id }?.let { AwardDetails.OfAchievement(it) }
}

/** Ссылки значков приходят из API: открываем только https. */
private fun isOpenableLink(link: String?): Boolean = link != null && link.startsWith("https://", ignoreCase = true)

private fun awardsTitle(awards: PlayerAwards): Int = when {
    awards.badges.isEmpty() -> R.string.profile_awards_achievements
    awards.achievements.isEmpty() -> R.string.profile_awards_badges
    else -> R.string.profile_awards_title
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BadgeFlow(badges: List<Badge>, onClick: (Badge) -> Unit) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        val detailsLabel = stringResource(R.string.profile_awards_show_details)
        badges.forEach { badge ->
            // Описание ставим на нажимаемую обёртку, картинка внутри без описания (см. ui.md).
            Box(
                modifier = Modifier
                    .heightIn(min = MinTouchHeight)
                    .clip(RoundedCornerShape(4.dp))
                    .then(
                        // Значок без описания показывать в окне нечего: он не нажимается.
                        if (badge.description.isBlank()) {
                            Modifier
                        } else {
                            Modifier
                                .clickable(
                                    onClickLabel = detailsLabel,
                                    role = Role.Button,
                                    onClick = { onClick(badge) },
                                )
                                .semantics { contentDescription = badge.description }
                        },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                val fallback = painterResource(R.drawable.profile_ic_award)
                AsyncImage(
                    model = badge.imageUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    placeholder = fallback,
                    error = fallback,
                    modifier = Modifier
                        .height(BadgeHeight)
                        .widthIn(min = BadgeMinWidth),
                )
            }
        }
    }
}

@Composable
private fun AchievementRow(achievement: Achievement, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = MinTouchHeight)
            .clip(RoundedCornerShape(8.dp))
            .clickable(
                onClickLabel = stringResource(R.string.profile_awards_show_details),
                role = Role.Button,
                onClick = onClick,
            ),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val fallback = painterResource(R.drawable.profile_ic_award)
        AsyncImage(
            model = achievement.iconUrl,
            contentDescription = null,
            contentScale = ContentScale.Fit,
            placeholder = fallback,
            error = fallback,
            fallback = fallback,
            modifier = Modifier
                .size(AchievementIconSize)
                .clip(RoundedCornerShape(8.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(text = achievement.name, style = MaterialTheme.typography.bodyLarge)
            Text(
                text = achievementLevelText(achievement),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun achievementLevelText(achievement: Achievement): String =
    achievement.levelName.ifBlank {
        stringResource(R.string.profile_achievement_level, achievement.level, achievement.maxLevel)
    }

@Composable
private fun AwardDialog(details: AwardDetails, onDismiss: () -> Unit) {
    val uriHandler = LocalUriHandler.current
    val context = LocalContext.current
    val (title, text, rawLink) = when (details) {
        is AwardDetails.OfBadge -> Triple(null, details.badge.description, details.badge.link)
        is AwardDetails.OfAchievement ->
            Triple(details.achievement.name, details.achievement.description, null)
    }
    val link = rawLink?.takeIf(::isOpenableLink)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = title?.let { { Text(it) } },
        text = { Text(text) },
        confirmButton = {
            if (link != null) {
                BlStatsButton(
                    text = stringResource(R.string.profile_awards_open),
                    onClick = {
                        try {
                            uriHandler.openUri(link)
                        } catch (_: IllegalArgumentException) {
                            // На устройстве нет приложения, которое открывает ссылки.
                            Toast.makeText(context, R.string.profile_awards_open_failed, Toast.LENGTH_SHORT).show()
                        }
                        onDismiss()
                    },
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.profile_awards_close)) }
        },
    )
}
