package io.github.nahaichukplaton.blstats.feature.clans.ranking

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.paging.PagingData
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.collectAsLazyPagingItems
import io.github.nahaichukplaton.blstats.core.designsystem.component.BlStatsButton
import io.github.nahaichukplaton.blstats.core.designsystem.component.BlStatsButtonStyle
import io.github.nahaichukplaton.blstats.core.designsystem.component.BlStatsCard
import io.github.nahaichukplaton.blstats.core.designsystem.component.ClanTag
import io.github.nahaichukplaton.blstats.core.designsystem.component.ScoreCardSkeleton
import io.github.nahaichukplaton.blstats.core.designsystem.format.currentLocale
import io.github.nahaichukplaton.blstats.core.designsystem.format.formatCount
import io.github.nahaichukplaton.blstats.core.designsystem.format.formatDecimal
import io.github.nahaichukplaton.blstats.core.designsystem.format.parseHexColor
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme
import io.github.nahaichukplaton.blstats.core.designsystem.theme.tabularNumbers
import io.github.nahaichukplaton.blstats.core.model.ClanSummary
import io.github.nahaichukplaton.blstats.feature.clans.ClanIcon
import io.github.nahaichukplaton.blstats.feature.clans.R
import io.github.nahaichukplaton.blstats.feature.clans.pagedRows
import io.github.nahaichukplaton.blstats.feature.clans.playersText
import kotlinx.coroutines.flow.flowOf
import io.github.nahaichukplaton.blstats.core.designsystem.R as DsR

/**
 * Рейтинг кланов.
 *
 * @param onOpenClan открыть экран клана с этим тегом.
 * @param onOpenGlobalMap открыть карту захватов.
 */
@Composable
fun ClanRankingRoute(
    onOpenClan: (tag: String) -> Unit,
    onOpenGlobalMap: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ClanRankingViewModel = hiltViewModel(),
) {
    val clans = viewModel.clans.collectAsLazyPagingItems()
    ClanRankingScreen(
        clans = clans,
        onEvent = { event ->
            when (event) {
                is ClanRankingEvent.OpenClan -> onOpenClan(event.tag)
            }
        },
        modifier = modifier,
        onOpenGlobalMap = onOpenGlobalMap,
    )
}

@Composable
fun ClanRankingScreen(
    clans: LazyPagingItems<ClanSummary>,
    onEvent: (ClanRankingEvent) -> Unit,
    modifier: Modifier = Modifier,
    onOpenGlobalMap: () -> Unit = {},
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item(key = "global-map", contentType = "global-map") {
            BlStatsButton(
                text = stringResource(R.string.global_map_open),
                onClick = onOpenGlobalMap,
                modifier = Modifier.fillMaxWidth(),
                style = BlStatsButtonStyle.Secondary,
            )
        }
        pagedRows(
            items = clans,
            prefix = "clans",
            key = { it.id },
            emptyTitle = { stringResource(R.string.clans_empty_title) },
            emptyDescription = { stringResource(R.string.clans_empty_description) },
            skeleton = { shimmer -> ScoreCardSkeleton(shimmer = shimmer) },
            row = { clan -> ClanRow(clan = clan, onClick = { onEvent(ClanRankingEvent.OpenClan(clan.tag)) }) },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ClanRow(clan: ClanSummary, onClick: () -> Unit) {
    val locale = currentLocale()
    val numbers = MaterialTheme.typography.labelMedium.tabularNumbers()
    BlStatsCard(onClick = onClick, glow = true) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(R.string.clan_rank, formatCount(clan.rank, locale)),
                modifier = Modifier.defaultMinSize(minWidth = 40.dp),
                style = MaterialTheme.typography.titleSmall.tabularNumbers(),
                softWrap = false,
            )
            ClanIcon(iconUrl = clan.iconUrl, size = 48.dp)
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                    itemVerticalAlignment = Alignment.CenterVertically,
                ) {
                    ClanTag(tag = clan.tag, color = parseHexColor(clan.color))
                    Text(
                        text = clan.name,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = stringResource(DsR.string.ds_pp_value, formatDecimal(clan.pp, locale)),
                        style = numbers,
                        color = MaterialTheme.colorScheme.primary,
                        softWrap = false,
                    )
                    Text(
                        text = playersText(clan.playersCount),
                        style = numbers,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        softWrap = false,
                    )
                }
            }
        }
    }
}

@Preview(widthDp = 360)
@Composable
private fun ClanRankingPreview() {
    BlStatsTheme {
        Surface {
            val clans = listOf(
                ClanSummary(1, "UKR", "Ukrainian Saber", "#ffdd00", null, 1, 123456.78, 142, 0.95, 321, 0.12, 1500.0),
                ClanSummary(2, "CATT", "Cats", "#47ffaf", null, 2, 99000.0, 12, 0.93, 40, 0.02, 9800.0),
            )
            ClanRankingScreen(clans = flowOf(PagingData.from(clans)).collectAsLazyPagingItems(), onEvent = {})
        }
    }
}
