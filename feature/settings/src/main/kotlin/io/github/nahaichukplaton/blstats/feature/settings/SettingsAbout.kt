package io.github.nahaichukplaton.blstats.feature.settings

import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp

private const val PRIVACY_POLICY_URL = "https://bruhthergg.github.io/blstats-privacy/privacy-policy"
private const val BEATLEADER_URL = "https://beatleader.com"
private const val BEATSAVER_URL = "https://beatsaver.com"

/** Версия, пометка о неофициальности, коротко о данных и ссылки на источники. */
@Composable
internal fun AboutSection(versionName: String) {
    val uriHandler = LocalUriHandler.current
    val context = LocalContext.current
    val openLink = { url: String ->
        try {
            uriHandler.openUri(url)
        } catch (_: IllegalArgumentException) {
            // На устройстве нет приложения, которое открывает ссылки.
            Toast.makeText(context, R.string.settings_link_open_failed, Toast.LENGTH_SHORT).show()
        }
    }
    Column(
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(text = stringResource(R.string.settings_version, versionName), style = MaterialTheme.typography.bodyLarge)
        Text(
            text = stringResource(R.string.settings_disclaimer),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = stringResource(R.string.settings_privacy),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    LinkRow(
        name = stringResource(R.string.settings_privacy_policy),
        onClick = { openLink(PRIVACY_POLICY_URL) },
    )
    LinkRow(name = "BeatLeader", onClick = { openLink(BEATLEADER_URL) })
    LinkRow(name = "BeatSaver", onClick = { openLink(BEATSAVER_URL) })
}

@Composable
private fun LinkRow(name: String, onClick: () -> Unit) {
    val description = stringResource(R.string.settings_open_link, name)
    ListItem(
        headlineContent = { Text(text = name) },
        trailingContent = {
            Icon(painter = painterResource(R.drawable.settings_ic_open_in_new), contentDescription = null)
        },
        modifier = Modifier.clickable(onClickLabel = description, role = Role.Button, onClick = onClick),
        colors = transparentListItem(),
    )
}
