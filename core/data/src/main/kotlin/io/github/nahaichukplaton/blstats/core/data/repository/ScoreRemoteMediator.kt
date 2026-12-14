package io.github.nahaichukplaton.blstats.core.data.repository

import androidx.paging.ExperimentalPagingApi
import androidx.paging.LoadType
import androidx.paging.PagingState
import androidx.paging.RemoteMediator
import io.github.nahaichukplaton.blstats.core.database.ScoreListStore
import io.github.nahaichukplaton.blstats.core.database.entity.ScoreWithMap
import io.github.nahaichukplaton.blstats.core.model.DataError
import io.github.nahaichukplaton.blstats.core.model.DataResult
import io.github.nahaichukplaton.blstats.core.model.ScoreSort
import io.github.nahaichukplaton.blstats.core.network.beatleader.BeatLeaderDataSource
import kotlinx.coroutines.CancellationException

/**
 * Догружает страницы списка скоров из BeatLeader в базу.
 *
 * При открытии списка первая страница загружается заново и заменяет кэш этого списка;
 * если сети нет, загрузка завершается ошибкой, а на экране остаются закэшированные скоры.
 * Сбой базы (например, нет места на диске) тоже даёт [MediatorResult.Error], а не обрывает список исключением.
 */
@OptIn(ExperimentalPagingApi::class)
internal class ScoreRemoteMediator(
    private val playerId: String,
    private val sort: ScoreSort,
    private val search: String?,
    private val network: BeatLeaderDataSource,
    private val store: ScoreListStore,
    private val pageSize: Int,
) : RemoteMediator<Int, ScoreWithMap>() {
    @Suppress("TooGenericExceptionCaught")
    override suspend fun load(loadType: LoadType, state: PagingState<Int, ScoreWithMap>): MediatorResult = try {
        loadOrThrow(loadType)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        // Сеть исключений не бросает (её ошибки приходят как DataResult), так что это чтение или запись базы.
        MediatorResult.Error(DataErrorException(DataError.Unknown(e.message), e))
    }

    private suspend fun loadOrThrow(loadType: LoadType): MediatorResult {
        val page = when (loadType) {
            LoadType.REFRESH -> FIRST_PAGE
            LoadType.PREPEND -> null
            LoadType.APPEND -> store.getNextPage(playerId, sort, search)
        }
        return if (page == null) MediatorResult.Success(endOfPaginationReached = true) else loadPage(page, loadType)
    }

    private suspend fun loadPage(page: Int, loadType: LoadType): MediatorResult =
        when (val result = network.getPlayerScores(playerId, sort, page = page, count = pageSize, search = search)) {
            is DataResult.Failure -> MediatorResult.Error(DataErrorException(result.error))
            is DataResult.Success -> {
                val nextPage = if (result.data.hasMore) page + 1 else null
                store.savePage(
                    playerId = playerId,
                    sort = sort,
                    scores = result.data.items,
                    firstPosition = (page - 1) * pageSize,
                    nextPage = nextPage,
                    replace = loadType == LoadType.REFRESH,
                    search = search,
                )
                MediatorResult.Success(endOfPaginationReached = nextPage == null)
            }
        }

    private companion object {
        const val FIRST_PAGE = 1
    }
}
