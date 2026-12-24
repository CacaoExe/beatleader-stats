package io.github.nahaichukplaton.blstats.feature.clans.ranking

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import io.github.nahaichukplaton.blstats.core.designsystem.component.BlStatsButton
import io.github.nahaichukplaton.blstats.core.designsystem.component.EmptyState
import io.github.nahaichukplaton.blstats.core.designsystem.component.SkeletonList
import io.github.nahaichukplaton.blstats.core.model.ClanSort
import io.github.nahaichukplaton.blstats.core.model.ClanSummary
import io.github.nahaichukplaton.blstats.feature.clans.R
import io.github.nahaichukplaton.blstats.core.designsystem.R as DsR

/** У игрока обычно от одного до нескольких кланов. */
private const val SkeletonCount = 3

/**
 * Порядок [sort], как его отдаёт сервер для всего рейтинга. Клан без среднего ранга (ноль) идёт последним, равные
 * остаются в прежнем порядке. При равном числе захватов, у маленьких кланов это обычно ноль, порядок задаёт
 * [ClanSummary.rank]: он виден в строке, и номера не должны идти вразнобой.
 */
internal fun List<ClanSummary>.sortedLikeRanking(sort: ClanSort): List<ClanSummary> = when (sort) {
    ClanSort.Captured -> sortedWith(compareByDescending(ClanSummary::capturedMapsCount).thenBy(ClanSummary::rank))
    ClanSort.Pp -> sortedByDescending { it.pp }
    ClanSort.Accuracy -> sortedByDescending { it.averageAccuracy }
    ClanSort.Players -> sortedByDescending { it.playersCount }
    ClanSort.AverageRank -> sortedBy { if (it.averageRank > 0) it.averageRank else Double.MAX_VALUE }
}

/**
 * Строки вкладки «My clans».
 *
 * @param clans кланы в порядке [sort]; `null`, пока они грузятся.
 */
internal fun LazyListScope.myClans(
    clans: List<ClanSummary>?,
    sort: ClanSort,
    numberWidth: Dp,
    onEvent: (ClanRankingEvent) -> Unit,
) {
    // Место известно только по захватам. В других сортировках номеров нет ни у кого, и столбец не нужен.
    val numberColumn = numberWidth.takeIf { sort == ClanSort.Captured }
    when {
        clans == null -> item(key = "my-loading", contentType = "loading") {
            SkeletonList(count = SkeletonCount, contentDescription = stringResource(R.string.clans_loading)) {
                ClanRowSkeleton(numberWidth = numberColumn, shimmer = it)
            }
        }
        clans.isEmpty() -> item(key = "my-empty", contentType = "empty") {
            NoMyClans(onRetry = { onEvent(ClanRankingEvent.Retry) })
        }
        else -> items(items = clans, key = { it.id }, contentType = { "clans" }) { clan ->
            ClanRankingRow(
                clan = clan,
                sort = sort,
                number = clan.officialPlace(sort),
                numberWidth = numberColumn,
                onClick = { onEvent(ClanRankingEvent.OpenClan(clan.tag)) },
            )
        }
    }
}

/** Профиля нет, кланов у него нет или нет сети: репозиторий их не различает, поэтому текст верен для всех случаев. */
@Composable
private fun NoMyClans(onRetry: () -> Unit) {
    Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        EmptyState(
            title = stringResource(R.string.clans_my_empty_title),
            description = stringResource(R.string.clans_my_empty_description),
        )
        BlStatsButton(text = stringResource(DsR.string.ds_retry), onClick = onRetry)
    }
}
