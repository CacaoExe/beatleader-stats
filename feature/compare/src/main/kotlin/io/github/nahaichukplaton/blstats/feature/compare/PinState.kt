package io.github.nahaichukplaton.blstats.feature.compare

import io.github.nahaichukplaton.blstats.core.data.repository.PinnedComparison

/** Можно ли закрепить текущую пару игроков и закреплена ли она уже. */
enum class PinState {
    /** Выбраны не оба игрока или в слотах один и тот же игрок. */
    Unavailable,

    /** Пару можно закрепить; если закреплена другая, она будет заменена. */
    CanPin,

    /** Текущая пара уже закреплена. */
    Pinned,
}

/** Состояние закрепления для игроков [a] и [b]; порядок слотов для закреплённой пары не важен. */
internal fun pinState(a: String?, b: String?, pinned: PinnedComparison?): PinState = when {
    a == null || b == null || a == b -> PinState.Unavailable
    pinned != null && setOf(a, b) == setOf(pinned.playerAId, pinned.playerBId) -> PinState.Pinned
    else -> PinState.CanPin
}
