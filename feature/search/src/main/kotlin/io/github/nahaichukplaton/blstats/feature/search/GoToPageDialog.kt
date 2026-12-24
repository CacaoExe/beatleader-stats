package io.github.nahaichukplaton.blstats.feature.search

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import io.github.nahaichukplaton.blstats.core.designsystem.component.BlStatsButton
import io.github.nahaichukplaton.blstats.core.designsystem.component.BlStatsButtonStyle
import io.github.nahaichukplaton.blstats.core.designsystem.format.currentLocale
import io.github.nahaichukplaton.blstats.core.designsystem.format.formatCount
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsTheme
import java.text.DecimalFormatSymbols
import java.util.Locale

/** Длиннее номера страницы не бывают: такой ввод — ошибка. */
private const val MaxPageInput = 12

/** Сколько цифр между разделителями тысяч. */
private const val GroupSize = 3

/** Выбор страницы рейтинга по номеру от 1 до [pageCount]. Неверный номер не закрывает диалог, а показывает ошибку. */
@Composable
internal fun GoToPageDialog(
    pageCount: Int,
    onConfirm: (page: Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val locale = currentLocale()
    var input by rememberSaveable { mutableStateOf("") }
    var submitted by rememberSaveable { mutableStateOf(false) }
    val page = parsePage(input, pageCount, locale)
    // Ошибка появляется после попытки перейти, а не на первой же цифре, и уходит, как только номер стал верным.
    val showError = submitted && page == null
    val submit = {
        submitted = true
        if (page != null) onConfirm(page)
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.search_page_go_to)) },
        text = {
            // В альбомной ориентации над клавиатурой мало места: содержимое прокручивается.
            Column(Modifier.verticalScroll(rememberScrollState())) {
                PageField(
                    input = input,
                    // Один лишний символ остаётся, чтобы слишком длинный ввод дал ошибку, а не стал другим номером.
                    onInputChange = { input = it.take(MaxPageInput + 1) },
                    lastPage = formatCount(pageCount, locale),
                    showError = showError,
                    onSubmit = submit,
                )
            }
        },
        confirmButton = { BlStatsButton(text = stringResource(R.string.search_page_confirm), onClick = submit) },
        dismissButton = {
            BlStatsButton(
                text = stringResource(R.string.search_page_cancel),
                onClick = onDismiss,
                style = BlStatsButtonStyle.Secondary,
            )
        },
    )
}

@Composable
private fun PageField(
    input: String,
    onInputChange: (String) -> Unit,
    lastPage: String,
    showError: Boolean,
    onSubmit: () -> Unit,
) {
    val palette = BlStatsTheme.palette
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { focusRequester.requestFocus() }
    OutlinedTextField(
        value = input,
        onValueChange = onInputChange,
        modifier = Modifier
            .fillMaxWidth()
            .focusRequester(focusRequester),
        label = { Text(stringResource(R.string.search_page_field)) },
        supportingText = {
            val hint = if (showError) R.string.search_page_error else R.string.search_page_range
            Text(
                text = stringResource(hint, lastPage),
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        },
        isError = showError,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Go),
        keyboardActions = KeyboardActions(onGo = { onSubmit() }),
        singleLine = true,
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = palette.accentStart,
            cursorColor = palette.accentStart,
        ),
    )
}

/**
 * Номер страницы из ввода: «6687» или «6,687» с разделителем тысяч локали на своём месте.
 *
 * `null`, если номер не от 1 до [pageCount] или его можно прочитать по-разному («1,5»): лучше ошибка, чем чужая
 * страница.
 */
internal fun parsePage(input: String, pageCount: Int, locale: Locale): Int? {
    if (input.length > MaxPageInput) return null
    val separator = DecimalFormatSymbols.getInstance(locale).groupingSeparator
    // Во многих локалях разделитель — неразрывный пробел, а с клавиатуры вводят обычный.
    val typed = input.trim()
    val groups = (if (separator.isWhitespace()) typed.replace(' ', separator) else typed).split(separator)
    return groups.joinToString("")
        .takeIf { digits -> groupedRight(groups) && digits.all(Char::isDigit) }
        ?.toIntOrNull()
        ?.takeIf { it in 1..pageCount }
}

/** Число без разделителей или с группами по три цифры: «1,234,567». */
private fun groupedRight(groups: List<String>): Boolean {
    val first = groups.first()
    val firstFits = first.length in 1..GroupSize && first.first() != '0'
    return groups.size == 1 || (firstFits && groups.drop(1).all { it.length == GroupSize })
}

@Preview
@Composable
private fun GoToPageDialogPreview() {
    BlStatsTheme { GoToPageDialog(pageCount = 6_687, onConfirm = {}, onDismiss = {}) }
}
