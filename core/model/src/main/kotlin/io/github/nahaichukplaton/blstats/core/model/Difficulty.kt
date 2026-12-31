package io.github.nahaichukplaton.blstats.core.model

/**
 * Сложность карты.
 *
 * @property apiValue числовое значение `difficulty.value` в ответах BeatLeader.
 * @property apiName имя для путей запросов (`/score/{player}/{hash}/{apiName}/{mode}`).
 */
enum class Difficulty(val apiValue: Int, val apiName: String) {
    Easy(apiValue = 1, apiName = "Easy"),
    Normal(apiValue = 3, apiName = "Normal"),
    Hard(apiValue = 5, apiName = "Hard"),
    Expert(apiValue = 7, apiName = "Expert"),
    ExpertPlus(apiValue = 9, apiName = "ExpertPlus"),
    ;

    companion object {
        fun fromApiValue(value: Int): Difficulty? = entries.firstOrNull { it.apiValue == value }

        fun fromApiName(name: String): Difficulty? = entries.firstOrNull { it.apiName.equals(name, ignoreCase = true) }
    }
}

/**
 * Сложность конкретной карты.
 *
 * @property mode имя режима (`modeName`): `Standard`, `OneSaber` и т. д.
 * @property stars звёзды; `null` у нерейтинговых карт. У карт из самой игры (OST) звёзды есть, хотя [ranked] — `false`.
 */
data class MapDifficulty(
    val difficulty: Difficulty,
    val mode: String,
    val stars: Double?,
    val ranked: Boolean,
)
