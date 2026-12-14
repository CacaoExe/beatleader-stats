package io.github.nahaichukplaton.blstats.core.designsystem.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import io.github.nahaichukplaton.blstats.core.designsystem.R
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme

private const val BorderAlpha = 0.4f

/**
 * Кнопка «Sort by: …»: по нажатию открывает список порядков, у текущего стоит галочка.
 * Меню сортировки рисуется только через этот компонент.
 *
 * Выбор закрывает меню; повторный выбор текущего порядка [onSelect] не вызывает.
 *
 * @param label подпись варианта; `@Composable`, чтобы брать `stringResource`
 */
@Composable
fun <T> BlStatsSortMenu(
    options: List<T>,
    selected: T,
    label: @Composable (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current
    val palette = BlStatsTheme.palette
    Box(modifier = modifier) {
        AssistChip(
            onClick = {
                // Иначе после закрытия меню фокус и клавиатура возвращаются в поле ввода.
                focusManager.clearFocus(force = true)
                expanded = true
            },
            label = { Text(text = stringResource(R.string.ds_sort_label, label(selected))) },
            colors = AssistChipDefaults.assistChipColors(
                trailingIconContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            ),
            border = AssistChipDefaults.assistChipBorder(
                enabled = true,
                borderColor = palette.accentEnd.copy(alpha = BorderAlpha),
            ),
            trailingIcon = {
                Icon(
                    painter = painterResource(R.drawable.ds_ic_arrow_drop_down),
                    contentDescription = null,
                    modifier = Modifier.size(AssistChipDefaults.IconSize),
                )
            },
        )
        BlStatsDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { option ->
                val isSelected = option == selected
                DropdownMenuItem(
                    text = { Text(text = label(option)) },
                    onClick = {
                        expanded = false
                        if (!isSelected) onSelect(option)
                    },
                    trailingIcon = if (isSelected) {
                        { Icon(painter = painterResource(R.drawable.ds_ic_check), contentDescription = null) }
                    } else {
                        null
                    },
                    modifier = Modifier.semantics { this.selected = isSelected },
                )
            }
        }
    }
}
