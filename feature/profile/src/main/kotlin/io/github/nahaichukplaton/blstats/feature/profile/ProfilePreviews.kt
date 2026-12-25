package io.github.nahaichukplaton.blstats.feature.profile

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.nahaichukplaton.blstats.core.designsystem.component.BlStatsCard
import io.github.nahaichukplaton.blstats.core.model.Clan
import io.github.nahaichukplaton.blstats.core.model.DataError
import io.github.nahaichukplaton.blstats.core.model.Player
import io.github.nahaichukplaton.blstats.core.model.PlayerStats
import io.github.nahaichukplaton.blstats.core.model.RankHistoryPoint
import java.time.Instant

private val previewPlayer = Player(
    id = "76561190000000001",
    name = "Alice",
    avatarUrl = null,
    country = "UA",
    pp = 8952.285,
    rank = 8960,
    countryRank = 41,
    clans = listOf(Clan(1, "UKR", "#ffdd00"), Clan(2, "BSUA", "#0000ff")),
    stats = PlayerStats(
        accPp = 7116.783,
        passPp = 934.324,
        techPp = 901.184,
        lastWeekPp = 8932.887,
        lastWeekRank = 8974,
        lastWeekCountryRank = 41,
        averageRankedAccuracy = 0.8344,
        topPp = 356.37,
        totalPlayCount = 148,
        rankedPlayCount = 135,
    ),
)

private fun previewHistory() = List(PREVIEW_HISTORY_DAYS) { day ->
    RankHistoryPoint(
        timestamp = Instant.parse("2026-11-01T00:00:00Z").plusSeconds(day * SECONDS_IN_DAY),
        pp = 8800.0 + day * 15,
        rank = 9100 - day * 14,
        countryRank = 42,
        averageRankedAccuracy = 0.83,
    )
}

private const val PREVIEW_HISTORY_DAYS = 10
private const val SECONDS_IN_DAY = 86_400L

@Preview(showBackground = true)
@Composable
private fun ProfileScreenContentPreview() {
    MaterialTheme {
        ProfileScreen(
            state = ProfileUiState(playerId = previewPlayer.id, player = previewPlayer, history = previewHistory()),
            onEvent = {},
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun ProfileScreenComparePreview() {
    MaterialTheme {
        ProfileScreen(
            state = ProfileUiState(playerId = previewPlayer.id, player = previewPlayer, compareWithId = "2"),
            onEvent = {},
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun ProfileScreenCachedPreview() {
    MaterialTheme {
        ProfileScreen(
            state = ProfileUiState(
                playerId = previewPlayer.id,
                player = previewPlayer,
                history = previewHistory(),
                error = DataError.Network,
                chartMode = ChartMode.Pp,
                historyExpanded = true,
            ),
            onEvent = {},
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun ProfileScreenLoadingPreview() {
    MaterialTheme {
        ProfileScreen(state = ProfileUiState(playerId = previewPlayer.id, isRefreshing = true), onEvent = {})
    }
}

@Preview(showBackground = true)
@Composable
private fun ProfileScreenErrorPreview() {
    MaterialTheme {
        ProfileScreen(state = ProfileUiState(playerId = previewPlayer.id, error = DataError.Network), onEvent = {})
    }
}

@Preview(showBackground = true)
@Composable
private fun ProfileScreenNotFoundPreview() {
    MaterialTheme {
        ProfileScreen(state = ProfileUiState(playerId = "12345", error = DataError.NotFound), onEvent = {})
    }
}

/** Секция скоров с теми же отступами, что у настоящей: 16dp по горизонтали и 4dp по вертикали у каждой карточки. */
private val previewScoresSection = ProfileSection(
    refresh = {},
    items = {
        items(count = PREVIEW_SCORE_ROWS, key = { "preview-score-$it" }) { index ->
            BlStatsCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
                Column(modifier = Modifier.padding(16.dp)) { Text(text = "Score ${index + 1}") }
            }
        }
    },
)

private const val PREVIEW_SCORE_ROWS = 3

@Preview(showBackground = true, heightDp = 1200)
@Composable
private fun ProfileScreenWithScoresPreview() {
    MaterialTheme {
        ProfileScreen(
            state = ProfileUiState(playerId = previewPlayer.id, player = previewPlayer, history = previewHistory()),
            onEvent = {},
            scores = previewScoresSection,
        )
    }
}

@Preview(showBackground = true, heightDp = 900)
@Composable
private fun ProfileScreenNoStatsPreview() {
    MaterialTheme {
        ProfileScreen(
            state = ProfileUiState(
                playerId = previewPlayer.id,
                player = previewPlayer.copy(stats = null),
                history = previewHistory(),
            ),
            onEvent = {},
        )
    }
}

@Preview(showBackground = true, heightDp = 1200, fontScale = PREVIEW_FONT_SCALE)
@Composable
private fun ProfileScreenLargeFontPreview() {
    MaterialTheme {
        ProfileScreen(
            state = ProfileUiState(
                playerId = previewPlayer.id,
                player = previewPlayer,
                history = previewHistory(),
                historyExpanded = true,
            ),
            onEvent = {},
        )
    }
}

private const val PREVIEW_FONT_SCALE = 2f
