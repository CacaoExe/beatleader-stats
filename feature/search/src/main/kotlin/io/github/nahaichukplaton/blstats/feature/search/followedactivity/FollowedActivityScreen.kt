package io.github.nahaichukplaton.blstats.feature.search.followedactivity

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.nahaichukplaton.blstats.core.data.model.FollowedLoadProgress
import io.github.nahaichukplaton.blstats.core.designsystem.component.BlStatsSegmentedSwitch
import io.github.nahaichukplaton.blstats.core.designsystem.component.EmptyState
import io.github.nahaichukplaton.blstats.core.designsystem.component.ErrorState
import io.github.nahaichukplaton.blstats.core.designsystem.component.ListItemEntranceTracker
import io.github.nahaichukplaton.blstats.core.designsystem.component.ScoreCardSkeleton
import io.github.nahaichukplaton.blstats.core.designsystem.component.ScorePlateSkeleton
import io.github.nahaichukplaton.blstats.core.designsystem.component.SkeletonList
import io.github.nahaichukplaton.blstats.core.designsystem.component.messageRes
import io.github.nahaichukplaton.blstats.core.designsystem.component.rememberListItemEntranceTracker
import io.github.nahaichukplaton.blstats.core.model.DataError
import io.github.nahaichukplaton.blstats.feature.search.R
import io.github.nahaichukplaton.blstats.feature.search.follows.NoProfileState
import kotlinx.coroutines.delay
import java.time.Instant
import io.github.nahaichukplaton.blstats.core.designsystem.R as DsR

private const val SkeletonCount = 6
private const val NowRefreshMillis = 60_000L
private val RetryMinHeight = 48.dp

internal const val ProgressBarTag = "followed_progress"
internal const val SkeletonTag = "followed_skeleton"

/**
 * Экран «Активность подписок»: лента свежих скоров подписок и их рейтинг по PP.
 *
 * @param onPlayerClick открыть профиль игрока с этим ID.
 * @param onScoreClick открыть детали скора с этим ID.
 * @param onFindPlayer перейти к поиску, чтобы выбрать игрока для закрепления.
 */
@Composable
fun FollowedActivityRoute(
    onPlayerClick: (playerId: String) -> Unit,
    onScoreClick: (scoreId: Long) -> Unit,
    onFindPlayer: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: FollowedActivityViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    // Подписи «5m ago» устаревают, пока экран открыт: время обновляется раз в минуту.
    val now by produceState(initialValue = Instant.now()) {
        while (true) {
            delay(NowRefreshMillis)
            value = Instant.now()
        }
    }
    FollowedActivityScreen(
        state = state,
        now = now,
        onEvent = viewModel::onEvent,
        onPlayerClick = onPlayerClick,
        onScoreClick = onScoreClick,
        onFindPlayer = onFindPlayer,
        modifier = modifier,
    )
}

@Composable
fun FollowedActivityScreen(
    state: FollowedActivityUiState,
    onEvent: (FollowedActivityEvent) -> Unit,
    onPlayerClick: (playerId: String) -> Unit,
    onScoreClick: (scoreId: Long) -> Unit,
    onFindPlayer: () -> Unit,
    modifier: Modifier = Modifier,
    now: Instant = Instant.now(),
) {
    val ownerId = (state.owner as? FollowedOwner.Pinned)?.id.orEmpty()
    val entries = remember(state.scores.items) { feedEntries(state.scores.items) }
    // Трекеры живут на уровне экрана, а не вкладки: возврат на вкладку не проигрывает появление заново.
    val scoresTracker = rememberListItemEntranceTracker("$ownerId/scores")
    val rankingTracker = rememberListItemEntranceTracker("$ownerId/ranking")
    // Состояния прокрутки тоже на уровне экрана: переключение вкладки не сбрасывает положение списка.
    val scoresListState = rememberLazyListState()
    val rankingListState = rememberLazyListState()
    // Ключи считаются только при смене данных, а не на каждой рекомпозиции (в том числе на шагах загрузки).
    val scoreKeys = remember(entries) { entries.map { it.key } }
    val cachedScoreKeys = remember(entries, state.scores.cachedKeys) {
        cachedEntryKeys(entries, state.scores.cachedKeys)
    }
    val rankingKeys = remember(state.ranking.items) { state.ranking.items.map { it.listKey() } }
    SyncTracker(scoresTracker, scoreKeys, cachedScoreKeys)
    SyncTracker(rankingTracker, rankingKeys, state.ranking.cachedKeys)

    Column(modifier = modifier.fillMaxSize()) {
        BlStatsSegmentedSwitch(
            options = FollowedActivityTab.entries,
            selected = state.tab,
            label = {
                stringResource(
                    when (it) {
                        FollowedActivityTab.Scores -> R.string.followed_tab_scores
                        FollowedActivityTab.Ranking -> R.string.followed_tab_ranking
                    },
                )
            },
            onSelect = { onEvent(FollowedActivityEvent.TabSelected(it)) },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
        )
        when (state.owner) {
            FollowedOwner.Unknown -> FollowedSkeleton(state.tab)
            FollowedOwner.NotPinned -> NoProfileState(
                description = stringResource(R.string.followed_no_profile_description),
                onFindPlayer = onFindPlayer,
            )
            is FollowedOwner.Pinned -> when (state.tab) {
                FollowedActivityTab.Scores -> TabFrame(
                    tab = state.scores,
                    skeleton = { FollowedSkeleton(FollowedActivityTab.Scores) },
                    // Прогресс приходит раньше списка из базы: пока loaded > 0, пустой список ещё догоняет.
                    isEmptyResult = state.scores.items.isEmpty() && (state.scores.progress?.loaded ?: 0) == 0,
                    emptyNoFollows = state.scores.progress?.total == 0,
                    onRefresh = { onEvent(FollowedActivityEvent.Refresh) },
                ) {
                    FeedList(entries, now, scoresTracker, onScoreClick, onPlayerClick, scoresListState)
                }
                FollowedActivityTab.Ranking -> TabFrame(
                    tab = state.ranking,
                    skeleton = { FollowedSkeleton(FollowedActivityTab.Ranking) },
                    // В рейтинге всегда есть владелец: «подписок нет», когда кроме него никого.
                    isEmptyResult = (state.ranking.progress?.total ?: 0) <= 1,
                    emptyNoFollows = true,
                    onRefresh = { onEvent(FollowedActivityEvent.Refresh) },
                ) {
                    RankingList(state.ranking.items, state.owner.id, rankingTracker, onPlayerClick, rankingListState)
                }
            }
        }
    }
}

/**
 * Готовит трекер до композиции строк: забывает ушедшие ключи и один раз помечает показанными строки кэша.
 * Зовётся из `SideEffect`: элементы `LazyColumn` собираются позже, при раскладке.
 */
@Composable
private fun SyncTracker(tracker: ListItemEntranceTracker, keys: List<String>, cachedKeys: Set<String>?) {
    val seeded = remember(tracker.scopeKey) { BooleanArray(1) }
    SideEffect {
        tracker.retain(keys)
        if (cachedKeys != null && !seeded[0]) {
            seeded[0] = true
            tracker.markAllShown(cachedKeys)
        }
    }
}

/**
 * Каркас вкладки: полоса прогресса, строка ошибки при непустом списке и содержимое по состоянию.
 *
 * @param isEmptyResult после обновления показывать пустое состояние.
 * @param emptyNoFollows пустое состояние — «подписок нет», а не «скоров нет».
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TabFrame(
    tab: FollowedTabState<*>,
    skeleton: @Composable () -> Unit,
    isEmptyResult: Boolean,
    emptyNoFollows: Boolean,
    onRefresh: () -> Unit,
    list: @Composable () -> Unit,
) {
    Column(modifier = Modifier.fillMaxSize()) {
        if (tab.showsProgress) ProgressHeader(tab.progress)
        val error = tab.error
        if (error != null && tab.items.isNotEmpty() && !tab.isLoading) ErrorLine(error, onRetry = onRefresh)
        // Кружок крутится только при обновлении от пользователя; автоматическое при открытии рисует полоса сверху.
        PullToRefreshBox(
            isRefreshing = tab.isUserRefreshing,
            onRefresh = onRefresh,
            modifier = Modifier.fillMaxSize(),
        ) {
            val settled = tab.hasRefreshed && !tab.isLoading
            when {
                tab.items.isEmpty() && !settled -> skeleton()
                // Прокрутка нужна и на высоком экране: без неё ошибку нельзя потянуть, чтобы обновить.
                tab.items.isEmpty() && error != null -> ErrorState(
                    error = error,
                    modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                    onRetry = onRefresh,
                )
                settled && error == null && isEmptyResult -> EmptyResult(emptyNoFollows)
                else -> list()
            }
        }
    }
}

@Composable
private fun ProgressHeader(progress: FollowedLoadProgress?) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        val bar = Modifier.fillMaxWidth().testTag(ProgressBarTag)
        if (progress == null || progress.total == 0) {
            LinearProgressIndicator(modifier = bar)
        } else {
            val done = progress.loaded + progress.failed
            LinearProgressIndicator(progress = { done.toFloat() / progress.total }, modifier = bar)
            Text(
                text = stringResource(R.string.followed_loaded_of, done, progress.total),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ErrorLine(error: DataError, onRetry: () -> Unit) {
    // Справа 4 dp: ещё 12 dp даёт поле самой кнопки, и подпись стоит в 16 dp от края, как текст слева.
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(error.messageRes()),
            modifier = Modifier.weight(1f).padding(vertical = 4.dp),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.error,
        )
        TextButton(onClick = onRetry, modifier = Modifier.heightIn(min = RetryMinHeight)) {
            Text(text = stringResource(DsR.string.ds_retry), softWrap = false)
        }
    }
}

/** Шиммер создаётся только здесь: его бесконечная анимация нужна, пока на экране заглушки. */
@Composable
private fun FollowedSkeleton(tab: FollowedActivityTab) {
    SkeletonList(
        count = SkeletonCount,
        modifier = Modifier
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .testTag(SkeletonTag),
    ) { shimmer ->
        when (tab) {
            FollowedActivityTab.Scores -> ScorePlateSkeleton(shimmer = shimmer)
            FollowedActivityTab.Ranking -> ScoreCardSkeleton(shimmer = shimmer)
        }
    }
}

@Composable
private fun EmptyResult(noFollows: Boolean) {
    if (noFollows) {
        EmptyState(
            title = stringResource(R.string.followed_no_follows_title),
            description = stringResource(R.string.followed_no_follows_description),
        )
    } else {
        EmptyState(title = stringResource(R.string.followed_no_scores_title))
    }
}
