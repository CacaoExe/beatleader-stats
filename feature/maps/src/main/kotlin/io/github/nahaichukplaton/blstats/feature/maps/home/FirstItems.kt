package io.github.nahaichukplaton.blstats.feature.maps.home

import androidx.paging.LoadState
import androidx.paging.PagingData
import androidx.paging.PagingDataEvent
import androidx.paging.PagingDataPresenter
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** Первая страница постраничного списка без экрана; `null`, если она не загрузилась. Следующие не загружаются. */
internal suspend fun <T : Any> Flow<PagingData<T>>.firstPage(): List<T>? = coroutineScope {
    val presenter = object : PagingDataPresenter<T>() {
        override suspend fun presentPagingDataEvent(event: PagingDataEvent<T>) = Unit
    }
    val collecting = launch { collectLatest(presenter::collectFrom) }
    val refresh = presenter.loadStateFlow.filterNotNull().first { it.refresh !is LoadState.Loading }.refresh
    val items = presenter.snapshot().items.takeIf { refresh !is LoadState.Error }
    collecting.cancel()
    items
}
