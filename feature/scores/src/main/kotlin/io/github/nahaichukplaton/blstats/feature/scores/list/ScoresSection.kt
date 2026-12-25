package io.github.nahaichukplaton.blstats.feature.scores.list

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.paging.LoadState
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.paging.compose.itemContentType
import androidx.paging.compose.itemKey
import io.github.nahaichukplaton.blstats.core.data.repository.DataErrorException
import io.github.nahaichukplaton.blstats.core.designsystem.component.BlStatsButton
import io.github.nahaichukplaton.blstats.core.designsystem.component.BlStatsSearchField
import io.github.nahaichukplaton.blstats.core.designsystem.component.BlStatsSortMenu
import io.github.nahaichukplaton.blstats.core.designsystem.component.EmptyState
import io.github.nahaichukplaton.blstats.core.designsystem.component.ErrorState
import io.github.nahaichukplaton.blstats.core.designsystem.component.ScoreCard
import io.github.nahaichukplaton.blstats.core.designsystem.component.ScorePlateSkeleton
import io.github.nahaichukplaton.blstats.core.designsystem.component.SkeletonList
import io.github.nahaichukplaton.blstats.core.designsystem.component.messageRes
import io.github.nahaichukplaton.blstats.core.model.DataError
import io.github.nahaichukplaton.blstats.core.model.Score
import io.github.nahaichukplaton.blstats.core.model.ScoreSort
import io.github.nahaichukplaton.blstats.feature.scores.R
import io.github.nahaichukplaton.blstats.core.designsystem.R as DsR

internal const val SkeletonCount = 6
internal const val ScoreType = "score"

/**
 * Список скоров игрока как часть чужого `LazyColumn`.
 *
 * @property refresh обновить список; вызывает владелец прокрутки (например, pull-to-refresh).
 * @property items добавляет поле поиска, меню сортировки и содержимое списка в `LazyColumn` владельца.
 */
class ScoresSection(
    val refresh: () -> Unit,
    val items: LazyListScope.() -> Unit,
)

/**
 * Собирает [ScoresSection] для игрока из `SavedStateHandle` ([ScoresViewModel.ARG_PLAYER_ID]).
 *
 * @param onScoreClick открыть детали скора с этим ID.
 */
@Composable
fun rememberScoresSection(
    onScoreClick: (scoreId: Long) -> Unit,
    viewModel: ScoresViewModel = hiltViewModel(),
): ScoresSection {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val scores = viewModel.scores.collectAsLazyPagingItems()
    return remember(scores, state, onScoreClick) {
        ScoresSection(
            refresh = scores::refresh,
            items = {
                scoresSectionItems(
                    state = state,
                    scores = scores,
                    onEvent = viewModel::onEvent,
                    onScoreClick = onScoreClick,
                )
            },
        )
    }
}

internal enum class ScoresSectionKind { Loading, Empty, NoMatches, Error, List }

/**
 * Скоры из кэша важнее состояния обновления: пока они есть, показываем список.
 * Пустой результат при [searching] — «ничего не найдено», а не пустой профиль.
 */
internal fun scoresSectionKind(itemCount: Int, refresh: LoadState, searching: Boolean): ScoresSectionKind = when {
    itemCount > 0 -> ScoresSectionKind.List
    refresh is LoadState.Loading -> ScoresSectionKind.Loading
    refresh is LoadState.Error -> ScoresSectionKind.Error
    searching -> ScoresSectionKind.NoMatches
    else -> ScoresSectionKind.Empty
}

internal fun LazyListScope.scoresSectionItems(
    state: ScoresUiState,
    scores: LazyPagingItems<Score>,
    onEvent: (ScoresEvent) -> Unit,
    onScoreClick: (Long) -> Unit,
) {
    item(key = "scores-search", contentType = "scores-search") {
        BlStatsSearchField(
            query = state.query,
            onQueryChange = { onEvent(ScoresEvent.QueryChanged(it)) },
            placeholder = stringResource(R.string.scores_search_hint),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
        )
    }
    item(key = "scores-sort", contentType = "scores-sort") {
        BlStatsSortMenu(
            options = ScoreSort.entries,
            selected = state.sort,
            label = { stringResource(it.labelRes()) },
            onSelect = { onEvent(ScoresEvent.SortSelected(it)) },
            modifier = Modifier.padding(horizontal = 16.dp).hiddenWhile(state.sortPending),
        )
    }
    val refresh = scores.loadState.refresh
    when (scoresSectionKind(scores.itemCount, refresh, searching = state.query.isNotBlank())) {
        ScoresSectionKind.Loading -> item(key = "scores-loading", contentType = "scores-loading") { LoadingList() }
        ScoresSectionKind.Error -> item(key = "scores-error", contentType = "scores-error") {
            ErrorState(
                error = (refresh as LoadState.Error).error.toDataError(),
                onRetry = scores::retry,
            )
        }
        ScoresSectionKind.Empty -> item(key = "scores-empty", contentType = "scores-empty") {
            EmptyState(
                title = stringResource(R.string.scores_empty_title),
                description = stringResource(R.string.scores_empty_description),
            )
        }
        ScoresSectionKind.NoMatches -> item(key = "scores-no-matches", contentType = "scores-no-matches") {
            EmptyState(
                title = stringResource(R.string.scores_search_empty_title),
                description = stringResource(R.string.scores_search_empty_description),
            )
        }
        ScoresSectionKind.List -> scoreItems(scores = scores, sort = state.sort, onScoreClick = onScoreClick)
    }
}

/**
 * Держит место под содержимое, но не размещает его: оно не рисуется, не озвучивается и не нажимается. Подпись не
 * мигает, а список не прыгает.
 */
private fun Modifier.hiddenWhile(pending: Boolean): Modifier =
    if (pending) {
        clearAndSetSemantics { }.layout { measurable, constraints ->
            val placeable = measurable.measure(constraints)
            layout(placeable.width, placeable.height) { }
        }
    } else {
        this
    }

private fun LazyListScope.scoreItems(
    scores: LazyPagingItems<Score>,
    sort: ScoreSort,
    onScoreClick: (Long) -> Unit,
) {
    items(
        count = scores.itemCount,
        key = scores.itemKey { it.id },
        // Скор и заглушка на его месте (null от Paging) получают разные типы.
        contentType = scores.itemContentType { ScoreType },
    ) { index ->
        val score = scores[index]
        val modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
        if (score != null) {
            ScoreCard(
                score = score,
                modifier = modifier,
                onClick = { onScoreClick(score.id) },
                detail = sort.detailOf(score)?.text(),
            )
        } else {
            ScorePlateSkeleton(modifier = modifier)
        }
    }
    when (val append = scores.loadState.append) {
        is LoadState.Loading -> item(key = "scores-append-loading", contentType = "scores-append-loading") {
            AppendLoading()
        }
        is LoadState.Error -> item(key = "scores-append-error", contentType = "scores-append-error") {
            AppendError(error = append.error.toDataError(), onRetry = scores::retry)
        }
        is LoadState.NotLoading -> Unit
    }
}

@Composable
internal fun AppendLoading() {
    val description = stringResource(DsR.string.ds_loading_more)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        contentAlignment = Alignment.Center,
    ) {
        CircularProgressIndicator(modifier = Modifier.semantics { contentDescription = description })
    }
}

@Composable
internal fun AppendError(
    error: DataError,
    onRetry: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(text = stringResource(error.messageRes()))
        BlStatsButton(text = stringResource(DsR.string.ds_retry), onClick = onRetry)
    }
}

/** Шиммер живёт только пока на экране заглушки: его анимация тикает, пока он в композиции. */
@Composable
internal fun LoadingList() {
    SkeletonList(
        count = SkeletonCount,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        contentDescription = stringResource(R.string.scores_loading),
    ) { shimmer ->
        ScorePlateSkeleton(shimmer = shimmer)
    }
}

/** Paging отдаёт ошибку как `Throwable`; репозиторий заворачивает [DataError] в [DataErrorException]. */
internal fun Throwable.toDataError(): DataError = (this as? DataErrorException)?.error ?: DataError.Unknown(message)
