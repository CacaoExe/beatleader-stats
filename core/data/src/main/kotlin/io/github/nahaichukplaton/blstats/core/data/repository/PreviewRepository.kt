package io.github.nahaichukplaton.blstats.core.data.repository

import io.github.nahaichukplaton.blstats.core.model.DataResult
import io.github.nahaichukplaton.blstats.core.model.PreviewWindow

/** Окно превью карты из `Info.dat`. */
interface PreviewRepository {
    /**
     * Начало и длительность превью для карты с данным hash (регистр не важен).
     *
     * Первый вызов скачивает zip карты и читает `Info.dat`, результат кэшируется навсегда.
     */
    suspend fun getPreviewWindow(hash: String): DataResult<PreviewWindow>
}
