package io.github.nahaichukplaton.blstats.feature.scores.details

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.nahaichukplaton.blstats.core.designsystem.component.BlStatsButton
import io.github.nahaichukplaton.blstats.core.designsystem.component.BlStatsButtonStyle
import io.github.nahaichukplaton.blstats.core.designsystem.component.BlStatsCard
import io.github.nahaichukplaton.blstats.core.designsystem.component.BlStatsSectionHeader
import io.github.nahaichukplaton.blstats.core.designsystem.component.DifficultyBadge
import io.github.nahaichukplaton.blstats.core.designsystem.component.ErrorState
import io.github.nahaichukplaton.blstats.core.designsystem.component.MapCover
import io.github.nahaichukplaton.blstats.core.designsystem.format.currentLocale
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme
import io.github.nahaichukplaton.blstats.core.designsystem.theme.tabularNumbers
import io.github.nahaichukplaton.blstats.core.model.Score
import io.github.nahaichukplaton.blstats.feature.scores.R
import io.github.nahaichukplaton.blstats.feature.scores.format.formatScoreDate
import java.time.ZoneId

/**
 * Экран деталей скора: карта, результат, ошибки и подробная статистика по рукам.
 *
 * @param onOpenHighlight открыть хайлайт скора на карте с этим hash.
 * @param onOpenMapLeaderboard открыть лидерборд карты с этим ID.
 * @param onOpenPlayer открыть профиль автора скора.
 */
@Composable
fun ScoreDetailsRoute(
    onOpenHighlight: (scoreId: Long, mapHash: String) -> Unit,
    onOpenMapLeaderboard: (leaderboardId: String) -> Unit,
    onOpenPlayer: (playerId: String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ScoreDetailsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val chooserTitle = stringResource(R.string.score_share)

    ScoreDetailsScreen(
        state = state,
        onEvent = { event ->
            when (event) {
                is ScoreDetailsEvent.OpenHighlight -> onOpenHighlight(event.scoreId, event.mapHash)
                is ScoreDetailsEvent.OpenMapLeaderboard -> onOpenMapLeaderboard(event.leaderboardId)
                is ScoreDetailsEvent.OpenPlayer -> onOpenPlayer(event.playerId)
                is ScoreDetailsEvent.Share -> context.shareText(event.text, chooserTitle)
                else -> viewModel.onEvent(event)
            }
        },
        modifier = modifier,
    )
}

@Composable
fun ScoreDetailsScreen(
    state: ScoreDetailsUiState,
    onEvent: (ScoreDetailsEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    when (val score = state.score) {
        ScoreState.Loading -> Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            val description = stringResource(R.string.score_loading)
            CircularProgressIndicator(modifier = Modifier.semantics { contentDescription = description })
        }
        is ScoreState.Failed -> Box(
            modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()),
            contentAlignment = Alignment.Center,
        ) {
            ErrorState(error = score.error, onRetry = { onEvent(ScoreDetailsEvent.Retry) })
        }
        is ScoreState.Loaded -> ScoreDetailsContent(
            score = score.score,
            player = state.player,
            stats = state.stats,
            onEvent = onEvent,
            modifier = modifier,
        )
    }
}

@Composable
private fun ScoreDetailsContent(
    score: Score,
    player: PlayerState,
    stats: StatsState,
    onEvent: (ScoreDetailsEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val locale = currentLocale()
    val resources = LocalResources.current
    val playerName = (player as? PlayerState.Loaded)?.player?.name
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        MapHeader(
            score = score,
            onOpenMapLeaderboard = { onEvent(ScoreDetailsEvent.OpenMapLeaderboard(score.leaderboardId)) },
            onShare = { onEvent(ScoreDetailsEvent.Share(scoreShareText(resources, score, playerName))) },
        )
        ScorePlayerRow(player = player, onClick = { onEvent(ScoreDetailsEvent.OpenPlayer(score.playerId)) })
        // Экран хайлайта всегда предлагает реплей, поэтому у скора без реплея кнопки нет.
        if (score.hasReplay) {
            HighlightButton(onClick = { onEvent(ScoreDetailsEvent.OpenHighlight(score.id, score.map.hash)) })
        }
        ScoreHero(tiles = heroTiles(score, locale))
        ScoreSummaryRow(tiles = summaryTiles(score, locale))
        // Колонка даёт 16 dp между блоками: 8 dp сверху — вместе 24 dp; заголовок с содержимым через 8 dp.
        SectionWithHeader(title = stringResource(R.string.score_section_mistakes)) {
            MistakesCard(segments = mistakeSegments(score, locale))
        }
        when (stats) {
            StatsState.Loading -> {
                val description = stringResource(R.string.score_stats_loading)
                CircularProgressIndicator(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .semantics { contentDescription = description },
                )
            }
            is StatsState.Loaded -> {
                val parts = detailsCardParts(stats.stats)
                if (parts.isNotEmpty) {
                    SectionWithHeader(title = stringResource(R.string.score_section_stats)) {
                        DetailsCard(
                            fcAccuracy = if (parts.fcAccuracy) fcAccuracyData(stats.stats, locale) else null,
                            hands = if (parts.hands) handsData(stats.stats, locale) else null,
                        )
                    }
                }
            }
            StatsState.Unavailable -> Unit
        }
        Text(
            text = stringResource(
                R.string.score_played_at,
                formatScoreDate(score.postedAt, locale, ZoneId.systemDefault()),
            ),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/**
 * Шапка: обложка и блок названия. Кнопка «поделиться» стоит в правом верхнем углу блока, название ей уступает
 * место и переносится; «Map leaderboard» лежит рядом со значком сложности и уходит на следующую строку, если не
 * помещается.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MapHeader(score: Score, onOpenMapLeaderboard: () -> Unit, onShare: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        MapCover(coverUrl = score.map.coverUrl, mapName = score.map.name, size = 96.dp, decorative = true)
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Text(
                    text = score.map.name,
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(top = 4.dp),
                )
                IconButton(onClick = onShare) {
                    Icon(
                        painter = painterResource(R.drawable.ic_share),
                        contentDescription = stringResource(R.string.score_share),
                    )
                }
            }
            Text(
                text = stringResource(R.string.score_map_credits, score.map.author, score.map.mapper),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            // Полные названия длиннее кода, поэтому при нехватке места они переносятся под значок.
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                DifficultyBadge(difficulty = score.difficulty)
                if (score.modifiers.isNotEmpty()) {
                    Text(
                        text = modifierLabelsText(score.modifiers),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                BlStatsButton(
                    text = stringResource(R.string.score_map_leaderboard),
                    onClick = onOpenMapLeaderboard,
                    style = BlStatsButtonStyle.Secondary,
                )
            }
        }
    }
}

/** Открывает системное меню «Поделиться» с обычным текстом. */
private fun Context.shareText(text: String, chooserTitle: String) {
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
    }
    startActivity(Intent.createChooser(send, chooserTitle))
}

/** Кнопка «Хайлайт»: открывает реплей скора на фрагменте превью карты. */
@Composable
private fun HighlightButton(onClick: () -> Unit) {
    BlStatsButton(
        text = stringResource(R.string.score_highlight),
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun SectionWithHeader(title: String, content: @Composable () -> Unit) {
    Column(
        modifier = Modifier.padding(top = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        BlStatsSectionHeader(text = title)
        content()
    }
}

/** Одна карточка ошибок: столбцы «число сверху, подпись под ним»; на крупном шрифте переносятся целиком. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MistakesCard(segments: List<MistakeSegment>) {
    val negative = BlStatsTheme.extendedColors.negative
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    BlStatsCard(modifier = Modifier.fillMaxWidth().testTag(ScoreMistakesTag)) {
        FlowRow(
            modifier = Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            segments.forEach { segment ->
                Column(
                    modifier = Modifier.widthIn(min = 72.dp).semantics(mergeDescendants = true) {},
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = segment.value,
                        style = MaterialTheme.typography.titleMedium.tabularNumbers(),
                        color = if (segment.highlighted) negative else muted,
                    )
                    Text(
                        text = segment.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = muted,
                    )
                }
            }
        }
    }
}

/**
 * Одна карточка «Подробности»: сверху точность при FC, под ней средний разрез левой и правой руки.
 * Части читаются TalkBack отдельно: точность одной фразой, рука — подписью и числом.
 */
@Composable
private fun DetailsCard(fcAccuracy: TileData?, hands: HandsData?) {
    BlStatsCard(modifier = Modifier.fillMaxWidth().testTag(ScoreDetailsCardTag)) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (fcAccuracy != null) {
                DetailValue(label = fcAccuracy.label, value = fcAccuracy.value)
            }
            if (hands != null) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        DetailValue(
                            label = stringResource(R.string.score_left_hand),
                            value = hands.left,
                            modifier = Modifier.weight(1f),
                        )
                        DetailValue(
                            label = stringResource(R.string.score_right_hand),
                            value = hands.right,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Text(
                        text = stringResource(R.string.score_average_cut_note),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

/** Подпись и число в стиле плитки статистики; читаются одной фразой. */
@Composable
private fun DetailValue(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.semantics(mergeDescendants = true) {},
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(text = value, style = MaterialTheme.typography.titleLarge.tabularNumbers(), maxLines = 1)
    }
}
