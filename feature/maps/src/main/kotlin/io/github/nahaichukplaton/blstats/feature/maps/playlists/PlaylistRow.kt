package io.github.nahaichukplaton.blstats.feature.maps.playlists

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.nahaichukplaton.blstats.core.designsystem.component.BlStatsBackground
import io.github.nahaichukplaton.blstats.core.designsystem.component.BlStatsCard
import io.github.nahaichukplaton.blstats.core.designsystem.component.MapCover
import io.github.nahaichukplaton.blstats.core.designsystem.component.Shimmer
import io.github.nahaichukplaton.blstats.core.designsystem.component.ShimmerBox
import io.github.nahaichukplaton.blstats.core.designsystem.component.rememberShimmer
import io.github.nahaichukplaton.blstats.core.designsystem.format.currentLocale
import io.github.nahaichukplaton.blstats.core.designsystem.format.formatCount
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme
import io.github.nahaichukplaton.blstats.core.designsystem.theme.tabularNumbers
import io.github.nahaichukplaton.blstats.core.model.FeaturedPlaylist
import io.github.nahaichukplaton.blstats.feature.maps.R
import io.github.nahaichukplaton.blstats.feature.maps.component.LineSkeleton
import io.github.nahaichukplaton.blstats.feature.maps.map.StackedFontScale

// Как у MapRow.
private val CoverSize = 64.dp
private const val TitleLines = 2
private const val TitleWidthFraction = 0.7f
private const val OwnerWidthFraction = 0.4f
private const val CountWidthFraction = 0.25f

/** Плейлист в списке: обложка, название, автор и заявленное число карт. */
@Composable
internal fun PlaylistRow(playlist: FeaturedPlaylist, onClick: () -> Unit, modifier: Modifier = Modifier) {
    // Названия часто начинаются одинаково («2025 Beasties: …»), различает их конец, поэтому второй строке есть место.
    // На крупном шрифте в строку входит одно слово: текст переносится сколько нужно, а стрелка, которая ничего
    // не сообщает, уступает ему место.
    val largeFont = LocalDensity.current.fontScale >= StackedFontScale
    BlStatsCard(modifier = modifier.fillMaxWidth(), onClick = onClick) {
        PlaylistRowLayout(
            // Название написано рядом.
            cover = {
                MapCover(coverUrl = playlist.coverUrl, mapName = playlist.title, size = CoverSize, decorative = true)
            },
            chevron = {
                if (!largeFont) {
                    Icon(
                        painter = painterResource(R.drawable.ic_maps_chevron),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
        ) {
            Text(
                text = playlist.title,
                style = MaterialTheme.typography.titleMedium,
                maxLines = if (largeFont) Int.MAX_VALUE else TitleLines,
                overflow = TextOverflow.Ellipsis,
            )
            if (playlist.owner.isNotBlank()) {
                Text(
                    text = stringResource(R.string.playlist_owner, playlist.owner),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = if (largeFont) Int.MAX_VALUE else 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                text = mapCountText(playlist.mapCount),
                style = MaterialTheme.typography.labelMedium.tabularNumbers(),
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

/** Заглушка [PlaylistRow] с названием в одну строку: такие почти все. */
@Composable
internal fun PlaylistRowSkeleton(shimmer: Shimmer, modifier: Modifier = Modifier) {
    BlStatsCard(modifier = modifier.fillMaxWidth()) {
        PlaylistRowLayout(cover = { ShimmerBox(Modifier.size(CoverSize), shimmer) }, chevron = {}) {
            LineSkeleton(shimmer, MaterialTheme.typography.titleMedium, TitleWidthFraction)
            LineSkeleton(shimmer, MaterialTheme.typography.bodySmall, OwnerWidthFraction)
            LineSkeleton(shimmer, MaterialTheme.typography.labelMedium, CountWidthFraction)
        }
    }
}

/** «1 map» / «25 maps». Единица — отдельной строкой: форму plurals Android выбирает по языку системы. */
@Composable
internal fun mapCountText(count: Int): String = if (count == 1) {
    stringResource(R.string.playlist_one_map)
} else {
    pluralStringResource(R.plurals.playlist_maps, count, formatCount(count, currentLocale()))
}

@Composable
private fun PlaylistRowLayout(
    cover: @Composable () -> Unit,
    chevron: @Composable () -> Unit,
    lines: @Composable () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        cover()
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) { lines() }
        chevron()
    }
}

/** Выдуманные плейлисты для превью. */
@Suppress("MagicNumber")
internal val PreviewPlaylists: List<FeaturedPlaylist> = listOf("Demo Pack" to 9, "Night Drive" to 25, "Solo" to 1)
    .mapIndexed { index, (title, count) ->
        FeaturedPlaylist(
            id = index,
            title = title,
            description = "Demo maps. More info on https://example.com/pack",
            coverUrl = null,
            mapCount = count,
            owner = "Demo Team",
            ownerAvatarUrl = null,
            ownerUrl = null,
        )
    }

@Preview(widthDp = 393)
@Composable
private fun PlaylistRowPreview() {
    BlStatsTheme {
        BlStatsBackground {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                PlaylistRow(playlist = PreviewPlaylists.first(), onClick = {})
                PlaylistRowSkeleton(rememberShimmer())
            }
        }
    }
}
