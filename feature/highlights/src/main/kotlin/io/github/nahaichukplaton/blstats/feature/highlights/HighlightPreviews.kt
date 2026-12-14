package io.github.nahaichukplaton.blstats.feature.highlights

import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme
import io.github.nahaichukplaton.blstats.core.model.DataError
import kotlin.time.Duration.Companion.seconds

private val PreviewHighlight =
    ReplayHighlight(url = "https://replay.beatleader.com/?scoreId=1&time=12000", stopAt = 22.seconds)

@Composable
private fun HighlightPreview(replay: ReplayState) {
    BlStatsTheme {
        Surface {
            HighlightScreen(state = HighlightUiState(replay), onEvent = {}, onOpenInBrowser = {})
        }
    }
}

@Preview
@Composable
private fun HighlightReplayPreview() {
    HighlightPreview(ReplayState.Open(PreviewHighlight, phase = ReplayPhase.WindowEnded))
}

@Preview
@Composable
private fun HighlightPreparingPreview() {
    HighlightPreview(ReplayState.Preparing)
}

@Preview
@Composable
private fun HighlightNoPreviewPointPreview() {
    HighlightPreview(ReplayState.Unavailable(DataError.Network))
}

@Preview
@Composable
private fun HighlightNoMapPreview() {
    HighlightPreview(ReplayState.Unavailable(DataError.NotFound))
}
