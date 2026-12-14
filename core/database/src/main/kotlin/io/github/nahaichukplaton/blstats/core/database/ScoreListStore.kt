package io.github.nahaichukplaton.blstats.core.database

import androidx.paging.PagingSource
import androidx.room.withTransaction
import io.github.nahaichukplaton.blstats.core.database.entity.ScoreListEntryEntity
import io.github.nahaichukplaton.blstats.core.database.entity.ScoreListKeyEntity
import io.github.nahaichukplaton.blstats.core.database.entity.ScoreWithMap
import io.github.nahaichukplaton.blstats.core.database.mapper.toEntity
import io.github.nahaichukplaton.blstats.core.model.Score
import io.github.nahaichukplaton.blstats.core.model.ScoreSort
import java.util.Locale
import javax.inject.Inject

/**
 * Кэш постраничных списков скоров: скоры, их карты и порядок в списке сохраняются одной транзакцией.
 */
class ScoreListStore @Inject constructor(
    private val database: BlStatsDatabase,
) {
    private val mapDao = database.mapDao()
    private val scoreDao = database.scoreDao()
    private val listDao = database.scoreListDao()
    private val cacheDao = database.cacheDao()

    /** Скоры списка в порядке сервера. */
    fun pagingSource(playerId: String, sort: ScoreSort, search: String? = null): PagingSource<Int, ScoreWithMap> =
        listDao.pagingSource(playerId, listKey(sort, search))

    /** Первые [limit] скоров закэшированного списка [sort] (без поиска); пусто, если он не загружался. */
    suspend fun getScores(playerId: String, sort: ScoreSort, limit: Int): List<ScoreWithMap> =
        listDao.getScores(playerId, listKey(sort, search = null), limit)

    /**
     * Номер следующей страницы списка; `null` — список ещё не загружался или загружен до конца.
     */
    suspend fun getNextPage(playerId: String, sort: ScoreSort, search: String? = null): Int? =
        listDao.getKey(playerId, listKey(sort, search))?.nextPage

    /**
     * Сохраняет страницу списка.
     *
     * @param firstPosition позиция первого скора страницы во всём списке, с 0.
     * @param nextPage номер следующей страницы; `null` — это последняя.
     * @param replace `true` — сначала очистить список (обновление с первой страницы). Для поиска ещё удаляются
     * остальные поисковые списки игрока; обычные списки не трогаются.
     * @param search запрос; `null` — обычный список. Регистр не важен.
     */
    @Suppress("LongParameterList")
    suspend fun savePage(
        playerId: String,
        sort: ScoreSort,
        scores: List<Score>,
        firstPosition: Int,
        nextPage: Int?,
        replace: Boolean,
        search: String? = null,
    ) = database.withTransaction {
        val listKey = listKey(sort, search)
        if (replace) {
            listDao.deleteEntries(playerId, listKey)
            if (search != null) {
                listDao.deleteOtherSearchEntries(playerId, listKey)
                listDao.deleteOtherSearchKeys(playerId, listKey)
            }
        }
        saveScoresInTransaction(scores)
        listDao.upsertEntries(
            scores.mapIndexed { index, score ->
                ScoreListEntryEntity(playerId, listKey, position = firstPosition + index, scoreId = score.id)
            },
        )
        listDao.upsertKey(ScoreListKeyEntity(playerId, listKey, nextPage))
    }

    /** Сохраняет скоры и их карты, не меняя списков. */
    suspend fun saveScores(scores: List<Score>) = database.withTransaction { saveScoresInTransaction(scores) }

    /** Сохраняет скоры и запоминает их как «топ» игрока для сравнения вместо прежнего. */
    suspend fun saveTopScores(playerId: String, scores: List<Score>) = database.withTransaction {
        saveScoresInTransaction(scores)
        cacheDao.replaceTop(playerId, scores.map { it.id })
    }

    /** Первые [limit] скоров последнего сохранённого «топа» игрока для сравнения. */
    suspend fun getTopScores(playerId: String, limit: Int): List<ScoreWithMap> = cacheDao.getTop(playerId, limit)

    private suspend fun saveScoresInTransaction(scores: List<Score>) {
        mapDao.upsertMaps(scores.map { it.map.toEntity() }.distinctBy { it.hash })
        scoreDao.upsertScores(scores.map { it.toEntity() })
    }

    private fun listKey(sort: ScoreSort, search: String?): String =
        if (search == null) sort.name else "${sort.name}$SEARCH_MARKER${search.lowercase(Locale.ROOT)}"

    private companion object {
        const val SEARCH_MARKER = "|search:"
    }
}
