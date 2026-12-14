package io.github.nahaichukplaton.blstats.core.data.repository

import kotlinx.coroutines.flow.Flow

/** Список, для которого запоминается сортировка. */
enum class SortScope {
    /** Скоры в профиле: одна сортировка на все профили. */
    Scores,

    /** Карты в сравнении игроков. */
    CompareMaps,
}

/**
 * Запомненный выбор пользователя в списках: сортировка и фильтр.
 *
 * Хранилище не знает про конкретные enum: расшифровка имени и значение по умолчанию остаются во ViewModel.
 *
 * Чтение не бросает `IOException`: он читается как `null` («ничего не сохранено»); остальные ошибки проходят дальше.
 */
interface ListPreferencesRepository {
    /** Сохранённое имя сортировки для [scope] или `null`, если ничего не сохранено. */
    fun sortName(scope: SortScope): Flow<String?>

    suspend fun setSortName(scope: SortScope, name: String)

    /** Переключатель «только общие карты» в сравнении или `null`, если ничего не сохранено. */
    val compareOnlyCommon: Flow<Boolean?>

    suspend fun setCompareOnlyCommon(value: Boolean)

    /** Рейтинг на экране лидерборда: `true` — страна «моего профиля», `false` — мировой, `null` — не сохранено. */
    val leaderboardCountry: Flow<Boolean?>

    suspend fun setLeaderboardCountry(value: Boolean)
}
