package io.github.nahaichukplaton.blstats.feature.search

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.nahaichukplaton.blstats.core.designsystem.component.BlStatsSearchField
import io.github.nahaichukplaton.blstats.core.designsystem.component.BlStatsSectionHeader
import io.github.nahaichukplaton.blstats.core.designsystem.component.EmptyState
import io.github.nahaichukplaton.blstats.core.designsystem.component.ErrorState
import io.github.nahaichukplaton.blstats.core.designsystem.component.ScoreCardSkeleton
import io.github.nahaichukplaton.blstats.core.designsystem.component.Shimmer
import io.github.nahaichukplaton.blstats.core.designsystem.component.SkeletonList
import io.github.nahaichukplaton.blstats.core.designsystem.component.rememberShimmer
import io.github.nahaichukplaton.blstats.core.designsystem.format.currentLocale
import io.github.nahaichukplaton.blstats.core.model.Player
import java.util.Locale

private const val SkeletonCount = 5

/** Ниже этой высоты (альбомная ориентация, клавиатура) переключателю рейтинга нет места над списком. */
private val MinHeightForFixedSwitch = 240.dp

// Ключи в списке подсказок. Строки игроков — с префиксом раздела, поэтому ключи не пересекаются.
private const val FollowingHeaderKey = "following-header"
private const val FollowingHintKey = "following-hint"
private const val FollowingErrorKey = "following-error"
private const val FollowingKeyPrefix = "following:"
private const val SwitchKey = "ranking-switch"
private const val TopHeaderKey = "top-header"
private const val TopErrorKey = "top-error"

// Типы элементов ленивых списков: Compose переиспользует при прокрутке только элементы одного типа.
private const val SwitchType = "switch"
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
                modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                onRetry = { onEvent(SearchEvent.Retry) },
            )
        }
    }
}

/**
 * Запрос пустой: переключатель рейтинга, подсказки (см. [Suggestions]) и под ними полоса страниц рейтинга.
 *
 * Полоса видна всегда, поэтому на низком экране (альбомная ориентация) переключатель лидерборда стоит в списке и
 * прокручивается с ним: иначе списку почти не остаётся места. Решает только высота, а не то, известно ли число
 * страниц: вставленный позже переключатель оказался бы выше видимой части списка.
 */
@Composable
private fun IdleContent(
    state: SearchUiState,
    onEvent: (SearchEvent) -> Unit,
    onPlayerClick: (playerId: String) -> Unit,
) {
    // Диалог живёт здесь, а не в полосе: так он переживает смену страницы и поворот.
    var choosingPage by rememberSaveable { mutableStateOf(false) }
    val pageCount = state.pageCount
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val scrollSwitch = state.leaderboard && maxHeight < MinHeightForFixedSwitch
        Column {
            if (!scrollSwitch) {
                RankingSwitch(
                    state = state,
                    onEvent = onEvent,
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp),
                )
            }
            Suggestions(
                state = state,
                scrollSwitch = scrollSwitch,
                onEvent = onEvent,
                onPlayerClick = onPlayerClick,
                modifier = Modifier.weight(1f),
            )
            if (state.showsPager && pageCount != null) {
                RankingPager(
                    page = state.page,
                    pageCount = pageCount,
                    onPageSelected = { onEvent(SearchEvent.PageSelected(it)) },
                    onLabelClick = { choosingPage = true },
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                )
            }
        }
    }
    if (choosingPage && state.showsPager && pageCount != null) {
        GoToPageDialog(
            pageCount = pageCount,
            onConfirm = { page ->
                choosingPage = false
                onEvent(SearchEvent.PageSelected(page))
            },
            onDismiss = { choosingPage = false },
        )
    }
}

/**
 * Подписки закреплённого профиля, под ними рейтинг.
 * Если не загрузилось ни то ни другое, ошибка одна на весь экран, а не по одной на раздел.
 */
@Composable
private fun Suggestions(
    state: SearchUiState,
    scrollSwitch: Boolean,
    onEvent: (SearchEvent) -> Unit,
    onPlayerClick: (playerId: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val following = state.following
    val topPlayers = state.topPlayers
    val onRetry = { onEvent(SearchEvent.RetrySuggestions) }
    val ranking = RankingSection(
        title = rankingTitle(state),
        countryRanking = state.countryRanking,
        myPlayerId = state.myPlayerId,
    )
    // У каждой страницы рейтинга своя прокрутка: новая страница начинается сверху, а возврат из профиля и поворот
    // место не сбрасывают.
    val listState = rememberSaveable(state.page, state.countryRanking, saver = LazyListState.Saver) { LazyListState() }
    val followingUnavailable = following is FollowingSuggestions.Failed || following == FollowingSuggestions.Hidden
    // С полосой страниц и на низком экране места меньше, поэтому ошибка стоит в списке, где её можно прокрутить.
    val errorInList = state.showsPager || scrollSwitch
    if (followingUnavailable && topPlayers is TopPlayers.Failed && !errorInList) {
        ErrorState(
            error = topPlayers.error,
            modifier = modifier.verticalScroll(rememberScrollState()),
            onRetry = onRetry,
        )
        return
    }
    // Бесконечная анимация шиммера нужна, только пока грузится топ, а не на готовом экране.
    val shimmer = if (topPlayers is TopPlayers.Loading) rememberShimmer() else null
    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        state = listState,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (scrollSwitch) {
            item(key = SwitchKey, contentType = SwitchType) { RankingSwitch(state = state, onEvent = onEvent) }
        }
        followingSection(following = following, onRetry = onRetry, onPlayerClick = onPlayerClick)
        topPlayersSection(
            topPlayers = topPlayers,
            ranking = ranking,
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
                    isMe = player.id == ranking.myPlayerId,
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

/** Заголовок раздела рейтинга, показывать ли в строках место в стране и чья строка помечена «You». */
private data class RankingSection(val title: String?, val countryRanking: Boolean, val myPlayerId: String?)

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
