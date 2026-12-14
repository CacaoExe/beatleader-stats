package io.github.nahaichukplaton.blstats.feature.search

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.nahaichukplaton.blstats.core.designsystem.component.BlStatsSearchField
import io.github.nahaichukplaton.blstats.core.designsystem.component.BlStatsSectionHeader
import io.github.nahaichukplaton.blstats.core.designsystem.component.BlStatsSegmentedSwitch
import io.github.nahaichukplaton.blstats.core.designsystem.component.EmptyState
import io.github.nahaichukplaton.blstats.core.designsystem.component.ErrorState
import io.github.nahaichukplaton.blstats.core.designsystem.component.ScoreCardSkeleton
import io.github.nahaichukplaton.blstats.core.designsystem.component.Shimmer
import io.github.nahaichukplaton.blstats.core.designsystem.component.SkeletonList
import io.github.nahaichukplaton.blstats.core.designsystem.component.rememberShimmer
import io.github.nahaichukplaton.blstats.core.designsystem.format.countryFlagEmoji
import io.github.nahaichukplaton.blstats.core.designsystem.format.currentLocale
import io.github.nahaichukplaton.blstats.core.model.Player
import java.util.Locale
import io.github.nahaichukplaton.blstats.core.designsystem.R as DsR

private const val SkeletonCount = 5

// Ключи в списке подсказок. Строки игроков — с префиксом раздела, поэтому ключи не пересекаются.
private const val FollowingHeaderKey = "following-header"
private const val FollowingHintKey = "following-hint"
private const val FollowingErrorKey = "following-error"
private const val FollowingKeyPrefix = "following:"
private const val TopHeaderKey = "top-header"
private const val TopErrorKey = "top-error"

// Типы элементов ленивых списков: Compose переиспользует при прокрутке только элементы одного типа.
private const val HeaderType = "header"
private const val HintType = "hint"
private const val ErrorType = "error"
private const val SkeletonType = "skeleton"
private const val PlayerType = "player"
private const val FollowedPlayerType = "followed-player"
private const val TopKeyPrefix = "top:"
private const val TopSkeletonKeyPrefix = "top-skeleton:"

/**
 * Экран поиска игрока.
 *
 * @param onPlayerClick открыть профиль игрока с этим ID.
 */
@Composable
fun SearchRoute(
    onPlayerClick: (playerId: String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SearchViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    SearchScreen(
        state = state,
        onEvent = viewModel::onEvent,
        onPlayerClick = onPlayerClick,
        modifier = modifier,
    )
}

@Composable
fun SearchScreen(
    state: SearchUiState,
    onEvent: (SearchEvent) -> Unit,
    onPlayerClick: (playerId: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    // Список заканчивается над клавиатурой, иначе нижние результаты не докрутить, пока она открыта.
    Column(
        modifier = modifier
            .fillMaxSize()
            .imePadding(),
    ) {
        BlStatsSearchField(
            query = state.query,
            onQueryChange = { onEvent(SearchEvent.QueryChanged(it)) },
            placeholder = stringResource(R.string.search_field_hint),
            onSearch = { onEvent(SearchEvent.Retry) },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
        )
        val myCountry = state.myCountry
        if (myCountry != null && state.results == SearchResults.Idle) {
            RankingSwitch(
                country = myCountry,
                selected = state.rankingScope,
                onSelect = { onEvent(SearchEvent.RankingScopeSelected(it)) },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, bottom = 8.dp),
            )
        }
        when (val results = state.results) {
            SearchResults.Idle -> IdleContent(state = state, onEvent = onEvent, onPlayerClick = onPlayerClick)
            SearchResults.Loading -> LoadingList()
            is SearchResults.Loaded -> PlayerList(players = results.players, onPlayerClick = onPlayerClick)
            is SearchResults.Empty -> EmptyState(
                title = stringResource(R.string.search_empty_title),
                description = stringResource(R.string.search_empty_description, results.query),
            )
            is SearchResults.Failed -> ErrorState(
                error = results.error,
                onRetry = { onEvent(SearchEvent.Retry) },
            )
        }
    }
}

/**
 * Запрос пустой: вместо результатов — подписки закреплённого профиля, под ними верх глобального рейтинга.
 * Если не загрузилось ни то ни другое, ошибка одна на весь экран, а не по одной на раздел.
 */
@Composable
private fun IdleContent(
    state: SearchUiState,
    onEvent: (SearchEvent) -> Unit,
    onPlayerClick: (playerId: String) -> Unit,
) {
    val following = state.following
    val topPlayers = state.topPlayers
    val onRetry = { onEvent(SearchEvent.RetrySuggestions) }
    val topTitle = rankingTitle(state)
    val countryRanking = state.countryRanking
    val followingUnavailable = following is FollowingSuggestions.Failed || following == FollowingSuggestions.Hidden
    if (followingUnavailable && topPlayers is TopPlayers.Failed) {
        ErrorState(error = topPlayers.error, onRetry = onRetry)
        return
    }
    // Бесконечная анимация шиммера нужна, только пока грузится топ, а не на готовом экране.
    val shimmer = if (topPlayers is TopPlayers.Loading) rememberShimmer() else null
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        followingSection(following = following, onRetry = onRetry, onPlayerClick = onPlayerClick)
        topPlayersSection(
            topPlayers = topPlayers,
            ranking = RankingSection(title = topTitle, countryRanking = countryRanking),
            shimmer = shimmer,
            onRetry = onRetry,
            onPlayerClick = onPlayerClick,
        )
    }
}

private fun LazyListScope.followingSection(
    following: FollowingSuggestions,
    onRetry: () -> Unit,
    onPlayerClick: (playerId: String) -> Unit,
) {
    when (following) {
        FollowingSuggestions.NoProfile -> item(key = FollowingHintKey, contentType = HintType) {
            Text(
                text = stringResource(R.string.search_following_no_profile),
                modifier = Modifier.padding(vertical = 4.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        FollowingSuggestions.Loading, FollowingSuggestions.Hidden -> Unit
        is FollowingSuggestions.Loaded -> if (following.players.isNotEmpty()) {
            item(key = FollowingHeaderKey, contentType = HeaderType) {
                SectionHeader(text = stringResource(R.string.search_following_title))
            }
            items(
                items = following.players,
                key = { FollowingKeyPrefix + it.id },
                contentType = { FollowedPlayerType },
            ) { player ->
                FollowedPlayerRow(
                    player = player,
                    onClick = { onPlayerClick(player.id) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        is FollowingSuggestions.Failed -> item(key = FollowingErrorKey, contentType = ErrorType) {
            ErrorState(error = following.error, onRetry = onRetry)
        }
    }
}

private fun LazyListScope.topPlayersSection(
    topPlayers: TopPlayers,
    ranking: RankingSection,
    shimmer: Shimmer?,
    onRetry: () -> Unit,
    onPlayerClick: (playerId: String) -> Unit,
) {
    when (topPlayers) {
        TopPlayers.Loading -> {
            ranking.title?.let { title ->
                item(key = TopHeaderKey, contentType = HeaderType) { SectionHeader(text = title) }
            }
            if (shimmer != null) {
                items(
                    count = SkeletonCount,
                    key = { TopSkeletonKeyPrefix + it },
                    contentType = { SkeletonType },
                ) {
                    ScoreCardSkeleton(shimmer = shimmer)
                }
            }
        }
        is TopPlayers.Loaded -> if (topPlayers.players.isNotEmpty()) {
            item(key = TopHeaderKey, contentType = HeaderType) {
                SectionHeader(text = ranking.title.orEmpty())
            }
            // Игрок может быть и в подписках, и в рейтинге, поэтому ключи разделов с разными префиксами.
            items(items = topPlayers.players, key = { TopKeyPrefix + it.id }, contentType = { PlayerType }) { player ->
                PlayerRow(
                    player = player,
                    onClick = { onPlayerClick(player.id) },
                    modifier = Modifier.fillMaxWidth(),
                    countryRank = ranking.countryRanking,
                )
            }
        }
        is TopPlayers.Failed -> item(key = TopErrorKey, contentType = ErrorType) {
            ErrorState(error = topPlayers.error, onRetry = onRetry)
        }
    }
}

@Composable
private fun SectionHeader(text: String) {
    // Список уже даёт 8 dp между элементами: ещё 16 dp сверху — вместе 24 dp до предыдущего блока.
    BlStatsSectionHeader(text = text, modifier = Modifier.padding(top = 16.dp))
}

@Composable
private fun PlayerList(
    players: List<Player>,
    onPlayerClick: (playerId: String) -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(items = players, key = { it.id }, contentType = { PlayerType }) { player ->
            PlayerRow(
                player = player,
                onClick = { onPlayerClick(player.id) },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun LoadingList() {
    SkeletonList(count = SkeletonCount, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) { shimmer ->
        ScoreCardSkeleton(shimmer = shimmer)
    }
}

/** Заголовок раздела рейтинга и то, показывать ли в строках место в стране. */
private data class RankingSection(val title: String?, val countryRanking: Boolean)

/** Название раздела с рейтингом: «Global ranking» или «France ranking»; `null`, пока рейтинг не определён. */
@Composable
private fun rankingTitle(state: SearchUiState): String? {
    val country = state.myCountry
    val locale = currentLocale()
    val name = remember(country, locale) {
        country?.let { Locale.Builder().setRegion(it).build().getDisplayCountry(locale).ifBlank { it } }
    }
    return when {
        state.rankingPending -> null
        !state.countryRanking || name == null -> stringResource(R.string.search_top_title)
        else -> stringResource(R.string.search_top_title_country, name)
    }
}

/** «Global» и страна закреплённого профиля с флагом, как «All maps / Common only» в сравнении. */
@Composable
private fun RankingSwitch(
    country: String,
    selected: RankingScope,
    onSelect: (RankingScope) -> Unit,
    modifier: Modifier = Modifier,
) {
    BlStatsSegmentedSwitch(
        options = RankingScope.entries,
        selected = selected,
        label = {
            when (it) {
                RankingScope.Global -> stringResource(DsR.string.ds_scope_global)
                RankingScope.Country ->
                    stringResource(R.string.search_scope_country, countryFlagEmoji(country), country)
            }
        },
        onSelect = onSelect,
        modifier = modifier,
    )
}
