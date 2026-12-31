package io.github.nahaichukplaton.blstats.feature.maps.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.paging.LoadState
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.itemContentType
import androidx.paging.compose.itemKey
import io.github.nahaichukplaton.blstats.core.data.repository.DataErrorException
import io.github.nahaichukplaton.blstats.core.designsystem.component.BlStatsButton
import io.github.nahaichukplaton.blstats.core.designsystem.component.EmptyState
import io.github.nahaichukplaton.blstats.core.designsystem.component.ErrorState
import io.github.nahaichukplaton.blstats.core.designsystem.component.Shimmer
import io.github.nahaichukplaton.blstats.core.designsystem.component.SkeletonList
import io.github.nahaichukplaton.blstats.core.designsystem.component.messageRes
import io.github.nahaichukplaton.blstats.core.designsystem.component.rememberShimmer
import io.github.nahaichukplaton.blstats.core.model.DataError
import io.github.nahaichukplaton.blstats.feature.maps.R
import io.github.nahaichukplaton.blstats.core.designsystem.R as DsR

private const val SkeletonCount = 6

/** Paging отдаёт ошибку как `Throwable`; репозиторий заворачивает [DataError] в [DataErrorException]. */
internal fun Throwable.toDataError(): DataError = (this as? DataErrorException)?.error ?: DataError.Unknown(message)

/**
 * Состояния постраничного списка внутри `LazyColumn`: строки, дозагрузка, заглушки первой загрузки,
 * ошибка с повтором и пустой список. Шиммер заглушек живёт только пока они на экране.
 *
 * @param prefix префикс ключей служебных элементов: в одном `LazyColumn` их может быть два набора.
 * @param retryHold держит заглушки после Retry, см. [rememberRetryHold].
 */
@Suppress("LongParameterList") // Каждый параметр задаёт свою часть списка; общего объекта настроек не нужно.
internal fun <T : Any> LazyListScope.pagedRows(
    items: LazyPagingItems<T>,
    prefix: String,
    key: (T) -> Any,
    retryHold: RetryHold,
    emptyTitle: @Composable () -> String,
    emptyDescription: @Composable () -> String,
    skeleton: @Composable (Shimmer) -> Unit,
    row: @Composable (T) -> Unit,
) {
    indexedPagedRows(
        items = items,
        prefix = prefix,
        key = key,
        retryHold = retryHold,
        emptyTitle = emptyTitle,
        emptyDescription = emptyDescription,
        skeleton = skeleton,
        row = { _, value -> row(value) },
    )
}

/**
 * [pagedRows], где строка знает своё место в списке.
 *
 * @param onRetry повтор после ошибки; кроме `items.retry()` экран может перезагрузить и то, что стоит рядом со списком.
 * @param row номер строки с нуля и сама запись. Номер считается по загруженным строкам: список грузится только вниз,
 * поэтому дозагрузка номера не сдвигает.
 */
@Suppress("LongParameterList") // См. [pagedRows].
internal fun <T : Any> LazyListScope.indexedPagedRows(
    items: LazyPagingItems<T>,
    prefix: String,
    key: (T) -> Any,
    retryHold: RetryHold,
    emptyTitle: @Composable () -> String,
    emptyDescription: @Composable () -> String,
    skeleton: @Composable (Shimmer) -> Unit,
    onRetry: () -> Unit = items::retry,
    row: @Composable (index: Int, value: T) -> Unit,
) {
    val refresh = items.loadState.refresh
    when {
        retryHold.isActive -> loadingItem(prefix, skeleton)
        items.itemCount > 0 -> {
            items(
                count = items.itemCount,
                key = items.itemKey { key(it) },
                contentType = items.itemContentType { prefix },
            ) { index ->
                val value = items[index]
                if (value != null) row(index, value) else skeleton(rememberShimmer())
            }
            when (val append = items.loadState.append) {
                is LoadState.Loading -> item(key = "$prefix-append-loading", contentType = "append") {
                    AppendLoading()
                }
                is LoadState.Error -> item(key = "$prefix-append-error", contentType = "append") {
                    AppendError(error = append.error.toDataError(), onRetry = onRetry)
                }
                is LoadState.NotLoading -> Unit
            }
        }
        refresh is LoadState.Loading -> loadingItem(prefix, skeleton)
        refresh is LoadState.Error -> item(key = "$prefix-error", contentType = "error") {
            ErrorState(
                error = refresh.error.toDataError(),
                onRetry = {
                    retryHold.start()
                    onRetry()
                },
            )
        }
        else -> item(key = "$prefix-empty", contentType = "empty") {
            EmptyState(title = emptyTitle(), description = emptyDescription())
        }
    }
}

private fun LazyListScope.loadingItem(prefix: String, skeleton: @Composable (Shimmer) -> Unit) {
    item(key = "$prefix-loading", contentType = "loading") {
        // Одно объявление на весь блок, сами заглушки TalkBack не читает.
        SkeletonList(
            count = SkeletonCount,
            contentDescription = stringResource(R.string.maps_loading),
            skeleton = skeleton,
        )
    }
}

@Composable
private fun AppendLoading() {
    val description = stringResource(DsR.string.ds_loading_more)
    Box(modifier = Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(modifier = Modifier.semantics { contentDescription = description })
    }
}

@Composable
private fun AppendError(error: DataError, onRetry: () -> Unit) {
    Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = stringResource(error.messageRes()))
        BlStatsButton(text = stringResource(DsR.string.ds_retry), onClick = onRetry)
    }
}
