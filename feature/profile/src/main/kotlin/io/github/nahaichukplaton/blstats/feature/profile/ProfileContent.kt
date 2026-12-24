package io.github.nahaichukplaton.blstats.feature.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import io.github.nahaichukplaton.blstats.core.designsystem.component.ClanTag
import io.github.nahaichukplaton.blstats.core.designsystem.component.PinToggleButton
import io.github.nahaichukplaton.blstats.core.designsystem.component.SkillValues
import io.github.nahaichukplaton.blstats.core.designsystem.component.messageRes
import io.github.nahaichukplaton.blstats.core.designsystem.format.countryFlagEmoji
import io.github.nahaichukplaton.blstats.core.designsystem.format.currentLocale
import io.github.nahaichukplaton.blstats.core.designsystem.format.parseHexColor
import io.github.nahaichukplaton.blstats.core.model.DataError
import io.github.nahaichukplaton.blstats.core.model.Player
import io.github.nahaichukplaton.blstats.core.designsystem.R as DsR

@Composable
internal fun ProfileContent(
    state: ProfileUiState,
    player: Player,
    onEvent: (ProfileEvent) -> Unit,
    onTogglePin: () -> Unit,
    scores: ProfileSection,
    modifier: Modifier = Modifier,
) {
    val locale = currentLocale()
    // Элементы секции скоров сами задают отступы (по горизонтали 16dp, по вертикали между карточками),
    // поэтому общего spacedBy нет: каждый блок профиля сам отступает от краёв и от следующего блока.
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 16.dp, bottom = 12.dp),
    ) {
        val cachedError = state.error
        if (state.showsCachedData && cachedError != null) {
            item(key = "cached-banner", contentType = "cached-banner") {
                CachedDataBanner(error = cachedError, modifier = BlockModifier)
            }
        }
        item(key = "header", contentType = "header") {
            ProfileHeader(
                player = player,
                pinned = state.isMyProfile,
                onTogglePin = onTogglePin,
                onOpenClan = { onEvent(ProfileEvent.OpenClan(it)) },
                modifier = BlockModifier,
            )
        }
        item(key = "hero", contentType = "hero") {
            ProfileHero(
                metrics = heroMetrics(player, locale),
                skills = player.stats?.let { SkillValues(acc = it.accPp, tech = it.techPp, pass = it.passPp) },
                modifier = BlockModifier,
            )
        }
        item(key = "details", contentType = "details") {
            ProfileDetailsCard(metrics = detailMetrics(player, locale), modifier = BlockModifier)
        }
        if (state.showsAwards) {
            item(key = "awards", contentType = "awards") {
                AwardsCard(awards = state.awards, modifier = BlockModifier)
            }
        }
        item(key = "history", contentType = "history") {
            HistoryCard(
                history = state.history,
                mode = state.chartMode,
                expanded = state.historyExpanded,
                locale = locale,
                onEvent = onEvent,
                modifier = BlockModifier,
            )
        }
        scores.items(this)
    }
}

private val ClanTapTarget = 48.dp

/** Блок профиля: 16dp от краёв и 16dp до следующего блока. */
private val BlockModifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp)

@Composable
private fun CachedDataBanner(error: DataError, modifier: Modifier = Modifier) {
    Surface(
        color = MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onErrorContainer,
        shape = MaterialTheme.shapes.medium,
        modifier = modifier.fillMaxWidth(),
    ) {
        Text(
            text = stringResource(R.string.profile_cached_banner, stringResource(error.messageRes())),
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(12.dp),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProfileHeader(
    player: Player,
    pinned: Boolean,
    onTogglePin: () -> Unit,
    onOpenClan: (tag: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AsyncImage(
            model = player.avatarUrl,
            contentDescription = stringResource(DsR.string.ds_avatar_description, player.name),
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(72.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant),
        )
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = player.name,
                style = MaterialTheme.typography.headlineSmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (player.country.isNotEmpty()) {
                Text(
                    text = "${countryFlagEmoji(player.country)} ${player.country}".trim(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (player.clans.isNotEmpty()) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    val openClanLabel = stringResource(R.string.profile_open_clan)
                    player.clans.forEach { clan ->
                        // Плашка ~20dp, а цель нажатия не меньше 48dp: плашка по центру, вид не меняется.
                        Box(
                            modifier = Modifier
                                .heightIn(min = ClanTapTarget)
                                .widthIn(min = ClanTapTarget)
                                .clickable(role = Role.Button, onClickLabel = openClanLabel) { onOpenClan(clan.tag) },
                            contentAlignment = Alignment.Center,
                        ) {
                            ClanTag(tag = clan.tag, color = parseHexColor(clan.color))
                        }
                    }
                }
            }
        }
        PinToggleButton(
            pinned = pinned,
            onToggle = onTogglePin,
            pinLabel = stringResource(R.string.profile_pin_my_profile),
            unpinLabel = stringResource(R.string.profile_unpin_my_profile),
        )
    }
}
