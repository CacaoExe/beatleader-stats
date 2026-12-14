package io.github.nahaichukplaton.blstats.core.designsystem.component

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.nahaichukplaton.blstats.core.designsystem.R
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme
import io.github.nahaichukplaton.blstats.core.model.DataError

/** Текст для пользователя по виду ошибки репозитория. */
@StringRes
fun DataError.messageRes(): Int = when (this) {
    DataError.Network -> R.string.ds_error_network
    DataError.NotFound -> R.string.ds_error_not_found
    is DataError.RateLimited -> R.string.ds_error_rate_limited
    is DataError.Unknown -> R.string.ds_error_unknown
}

/**
 * Состояние ошибки на весь экран или блок.
 *
 * @param onRetry действие кнопки «Повторить»; без него кнопка не показывается.
 */
@Composable
fun ErrorState(
    error: DataError,
    modifier: Modifier = Modifier,
    onRetry: (() -> Unit)? = null,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Icon(
            painter = painterResource(R.drawable.ds_ic_error),
            contentDescription = null,
            modifier = Modifier.size(48.dp),
            tint = MaterialTheme.colorScheme.error,
        )
        Text(
            text = stringResource(error.messageRes()),
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center,
        )
        if (onRetry != null) {
            BlStatsButton(text = stringResource(R.string.ds_retry), onClick = onRetry)
        }
    }
}

@Preview
@Composable
private fun ErrorStatePreview() {
    BlStatsTheme {
        Surface {
            ErrorState(error = DataError.Network, onRetry = {})
        }
    }
}

@Preview
@Composable
private fun ErrorStateWithoutRetryPreview() {
    BlStatsTheme {
        Surface {
            ErrorState(error = DataError.NotFound)
        }
    }
}
