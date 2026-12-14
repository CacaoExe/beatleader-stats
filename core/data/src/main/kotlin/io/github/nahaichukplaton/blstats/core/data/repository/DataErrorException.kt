package io.github.nahaichukplaton.blstats.core.data.repository

import io.github.nahaichukplaton.blstats.core.model.DataError

/**
 * Ошибка загрузки постраничного списка.
 *
 * Paging 3 сообщает об ошибках только через `LoadState.Error(throwable)`, поэтому [DataError]
 * приходит в UI завёрнутым в это исключение: `(loadState.refresh as? LoadState.Error)?.error`.
 */
class DataErrorException(val error: DataError, cause: Throwable? = null) :
    Exception("Failed to load a page: $error", cause)
