package io.github.nahaichukplaton.blstats.feature.clans

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import coil3.compose.AsyncImage

/**
 * Значок клана. Пока картинка грузится, а также если её нет или она не загрузилась, показывается заглушка.
 * Цвет заглушки тот же, что у аватара и обложки карты в дизайн-системе (`ds_ic_person`, `ds_ic_music_note`).
 * Название клана всегда написано рядом, поэтому TalkBack значок пропускает.
 */
@Composable
internal fun ClanIcon(iconUrl: String?, size: Dp, modifier: Modifier = Modifier) {
    val placeholder = painterResource(R.drawable.ic_clan_placeholder)
    AsyncImage(
        model = iconUrl,
        contentDescription = null,
        modifier = modifier
            .size(size)
            .clip(MaterialTheme.shapes.small)
            .background(MaterialTheme.colorScheme.surfaceVariant),
        placeholder = placeholder,
        error = placeholder,
        fallback = placeholder,
        contentScale = ContentScale.Crop,
    )
}
