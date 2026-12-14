package io.github.nahaichukplaton.blstats.core.data.repository

import io.github.nahaichukplaton.blstats.core.database.dao.CacheDao
import io.github.nahaichukplaton.blstats.core.database.entity.CacheStampEntity
import java.time.Clock
import javax.inject.Inject
import kotlin.time.Duration.Companion.minutes

/** Время загрузки кэшированных данных: по нему решается, нужно ли снова идти в сеть. */
internal class CacheStampStore @Inject constructor(
    private val dao: CacheDao,
    private val clock: Clock,
) {
    suspend fun get(key: String): CacheStampEntity? = dao.getStamp(key)

    /** Данные с этим [stamp] загружены не дольше [FRESH_FOR] назад. Часы, ушедшие назад, свежесть не дают. */
    fun isFresh(stamp: CacheStampEntity?): Boolean {
        val age = clock.millis() - (stamp?.loadedAt ?: return false)
        return age in 0 until FRESH_FOR_MILLIS
    }

    suspend fun isFresh(key: String): Boolean = isFresh(get(key))

    /** Запоминает успешную загрузку сейчас; [empty] — ответ «данных нет». */
    suspend fun stamp(key: String, empty: Boolean = false) {
        dao.upsertStamp(CacheStampEntity(key, clock.millis(), empty))
    }

    companion object {
        /** Столько данные считаются свежими без повторного запроса. */
        val FRESH_FOR = 10.minutes
        private val FRESH_FOR_MILLIS = FRESH_FOR.inWholeMilliseconds

        fun playerKey(id: String) = "player:$id"

        fun topKey(playerId: String, count: Int) = "top:$playerId:$count"

        /** [hash] в нижнем регистре, как в `LeaderboardKey`. */
        fun scoreOnMapKey(playerId: String, hash: String, difficulty: Int, mode: String) =
            "map:$playerId:$hash:$difficulty:$mode"
    }
}
