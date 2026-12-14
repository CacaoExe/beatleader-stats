package io.github.nahaichukplaton.blstats.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import io.github.nahaichukplaton.blstats.core.designsystem.R
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme

/**
 * Круглый аватар игрока. Пока картинка грузится, а также если её нет или она не загрузилась,
 * показывается заглушка.
 *
 * @param name ник игрока — для описания картинки в TalkBack.
 * @param decorative ник уже написан рядом текстом: TalkBack картинку пропускает, чтобы не читать его дважды.
 */
@Composable
fun PlayerAvatar(
    avatarUrl: String?,
    name: String,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    decorative: Boolean = false,
) {
    RemoteImage(
        url = avatarUrl,
        contentDescription = if (decorative) null else stringResource(R.string.ds_avatar_description, name),
        placeholderRes = R.drawable.ds_ic_person,
        shape = CircleShape,
        modifier = modifier.size(size),
    )
}

/**
 * Обложка карты со скруглёнными углами и заглушкой.
 *
 * @param mapName название карты — для описания картинки в TalkBack.
 * @param decorative название уже написано рядом текстом: TalkBack картинку пропускает.
 */
@Composable
fun MapCover(
    coverUrl: String?,
    mapName: String,
    modifier: Modifier = Modifier,
    size: Dp = 56.dp,
    decorative: Boolean = false,
) {
    RemoteImage(
        url = coverUrl,
        contentDescription = if (decorative) null else stringResource(R.string.ds_cover_description, mapName),
        placeholderRes = R.drawable.ds_ic_music_note,
        shape = RoundedCornerShape(8.dp),
        modifier = modifier.size(size),
    )
}

@Composable
private fun RemoteImage(
    url: String?,
    contentDescription: String?,
    placeholderRes: Int,
    shape: Shape,
    modifier: Modifier = Modifier,
) {
    val placeholder = painterResource(placeholderRes)
    AsyncImage(
        model = url,
        contentDescription = contentDescription,
        modifier = modifier
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceVariant),
        placeholder = placeholder,
        error = placeholder,
        fallback = placeholder,
        contentScale = ContentScale.Crop,
    )
}

@Preview
@Composable
private fun ImagesPreview() {
    BlStatsTheme {
        Surface {
            Row(
                modifier = Modifier.padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                PlayerAvatar(avatarUrl = null, name = "Player")
                PlayerAvatar(avatarUrl = null, name = "Player", size = 72.dp)
                MapCover(coverUrl = null, mapName = "Map")
            }
        }
    }
}
