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
    ClanSort.AverageRank -> sortedBy { if (it.hasAverageRank) it.averageRank else Double.MAX_VALUE }
}

/**
 * Строки вкладки «My clans».
 *
 * @param needsProfile профиль не закреплён: вместо кланов — как его закрепить.
 * @param clans кланы в порядке [sort]; `null`, пока они грузятся.
 */
internal fun LazyListScope.myClans(
    needsProfile: Boolean,
    clans: List<ClanSummary>?,
    sort: ClanSort,
    numberWidth: Dp,
    onEvent: (ClanRankingEvent) -> Unit,
) {
    // Место известно только по захватам. В других сортировках номеров нет ни у кого, и столбец не нужен.
    val numberColumn = numberWidth.takeIf { sort == ClanSort.Captured }
    when {
        needsProfile -> item(key = "my-no-profile", contentType = "empty") {
            NoMyClans(
                title = stringResource(DsR.string.ds_pin_a_profile),
                description = stringResource(R.string.clans_my_no_profile_description),
                button = stringResource(R.string.clans_my_find_player),
                onClick = { onEvent(ClanRankingEvent.FindPlayer) },
            )
        }
        clans == null -> item(key = "my-loading", contentType = "loading") {
            SkeletonList(count = SkeletonCount, contentDescription = stringResource(R.string.clans_loading)) {
                ClanRowSkeleton(numberWidth = numberColumn, shimmer = it)
            }
        }
        clans.isEmpty() -> item(key = "my-empty", contentType = "empty") {
            NoMyClans(
                title = stringResource(R.string.clans_my_empty_title),
                description = stringResource(R.string.clans_my_empty_description),
                button = stringResource(DsR.string.ds_retry),
                onClick = { onEvent(ClanRankingEvent.Retry) },
            )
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

/** Общий вид пустой вкладки: без профиля кнопка ведёт его искать, с профилем повторяет загрузку. */
@Composable
private fun NoMyClans(title: String, description: String, button: String, onClick: () -> Unit) {
    Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        EmptyState(title = title, description = description)
        BlStatsButton(text = button, onClick = onClick)
    }
}
