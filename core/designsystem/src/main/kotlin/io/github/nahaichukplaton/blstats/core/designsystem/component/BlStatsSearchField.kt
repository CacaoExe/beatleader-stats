package io.github.nahaichukplaton.blstats.core.designsystem.component

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import io.github.nahaichukplaton.blstats.core.designsystem.R
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme

private val FieldCornerRadius = 12.dp
private const val BorderAlpha = 0.4f

/**
 * Поле поиска в одну строку: значок поиска слева, кнопка очистки справа (только при непустом [query]).
 * Кнопка «Search» на клавиатуре прячет её, снимает фокус с поля и вызывает [onSearch].
 * Рамка и курсор берут цвета из палитры темы. Поля поиска рисуются только через этот компонент.
 */
@Composable
fun BlStatsSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    onSearch: () -> Unit = {},
) {
    val palette = BlStatsTheme.palette
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = modifier,
        placeholder = { Text(text = placeholder) },
        leadingIcon = {
            Icon(painter = painterResource(R.drawable.ds_ic_search), contentDescription = null)
        },
        trailingIcon = {
            if (query.isNotEmpty()) {
                IconButton(onClick = { onQueryChange("") }) {
                    Icon(
                        painter = painterResource(R.drawable.ds_ic_clear),
                        contentDescription = stringResource(R.string.ds_search_clear),
                    )
                }
            }
        },
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = {
            keyboard?.hide()
            focusManager.clearFocus()
            onSearch()
        }),
        singleLine = true,
        shape = RoundedCornerShape(FieldCornerRadius),
        colors = OutlinedTextFieldDefaults.colors(
            unfocusedBorderColor = palette.accentEnd.copy(alpha = BorderAlpha),
            focusedBorderColor = palette.accentStart,
            cursorColor = palette.accentStart,
        ),
    )
}
