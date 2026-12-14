package io.github.nahaichukplaton.blstats.feature.compare

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import io.github.nahaichukplaton.blstats.core.designsystem.component.BlStatsDropdownMenu
import io.github.nahaichukplaton.blstats.core.designsystem.component.MapCover
import io.github.nahaichukplaton.blstats.core.model.MapComparison
import io.github.nahaichukplaton.blstats.core.model.Score

private const val SCRIM_ALPHA = 0.6f
private val BadgeSize = 28.dp
private val BadgeIconSize = 20.dp
private val BadgeInset = 2.dp

/** Скор, хайлайт которого можно открыть, и имя его игрока для пункта меню. */
internal data class HighlightOption(val playerName: String, val score: Score)

/** Скоры строки, у которых есть реплей, в порядке «игрок A, игрок B». */
internal fun MapComparison.highlightOptions(nameA: String, nameB: String): List<HighlightOption> = listOfNotNull(
    scoreA?.takeIf { it.hasReplay }?.let { HighlightOption(nameA, it) },
    scoreB?.takeIf { it.hasReplay }?.let { HighlightOption(nameB, it) },
)

/**
 * Обложка карты, которая открывает хайлайт: по нажатию предлагает выбрать, чей реплей смотреть.
 *
 * Если реплеев нет ([options] пуст), это обычная обложка без значка и без нажатия.
 */
@Composable
internal fun HighlightCover(
    map: MapComparison,
    options: List<HighlightOption>,
    onOpenHighlight: (Score) -> Unit,
    modifier: Modifier = Modifier,
) {
    var menuOpen by rememberSaveable { mutableStateOf(false) }
    val clickable = if (options.isNotEmpty()) {
        Modifier.clickable(
            onClickLabel = stringResource(R.string.compare_highlight),
            role = Role.Button,
            onClick = { menuOpen = true },
        )
    } else {
        Modifier
    }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .then(clickable),
        contentAlignment = Alignment.Center,
    ) {
        MapCover(coverUrl = map.map.coverUrl, mapName = map.map.name, size = 48.dp)
        if (options.isNotEmpty()) {
            HighlightBadge(modifier = Modifier.align(Alignment.BottomEnd).padding(BadgeInset))
        }
        BlStatsDropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
            options.forEach { option ->
                DropdownMenuItem(
                    text = { Text(text = stringResource(R.string.compare_highlight_of, option.playerName)) },
                    onClick = {
                        menuOpen = false
                        onOpenHighlight(option.score)
                    },
                )
            }
        }
    }
}

/** Значок «играть» в нижнем правом углу обложки: центр с артом остаётся свободным. */
@Composable
private fun HighlightBadge(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(BadgeSize)
            .background(color = Color.Black.copy(alpha = SCRIM_ALPHA), shape = CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(R.drawable.compare_ic_highlight),
            // Действие уже названо в onClickLabel обложки.
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(BadgeIconSize),
        )
    }
}
