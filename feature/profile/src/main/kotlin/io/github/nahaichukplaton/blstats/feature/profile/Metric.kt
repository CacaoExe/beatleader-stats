package io.github.nahaichukplaton.blstats.feature.profile

import androidx.annotation.StringRes

/** Показатель профиля: подпись, готовое значение и изменение за неделю (если оно есть). */
internal data class Metric(@StringRes val label: Int, val value: String, val change: Change? = null)
