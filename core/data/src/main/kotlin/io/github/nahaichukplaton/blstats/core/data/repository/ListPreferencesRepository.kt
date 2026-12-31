package io.github.nahaichukplaton.blstats.core.data.repository

import io.github.nahaichukplaton.blstats.core.model.ClanSort
import io.github.nahaichukplaton.blstats.core.model.MapListSort
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

/** Список, для которого запоминается сортировка. */
enum class SortScope {
    /** Скоры в профиле: одна сортировка на все профили. */
    Scores,

    /** Карты в сравнении игроков. */
    CompareMaps,

    /** Рейтинг кланов; читается и пишется через [clanSort] и [setClanSort]. */
    ClanRanking,

    /** Списки карт, одна сортировка на все разделы; читается и пишется через [mapListSort] и [setMapListSort]. */
    Maps,
}

/**
 * Запомненный выбор пользователя в списках: сортировка и фильтр.
 *
 * Хранилище не знает про конкретные enum: расшифровка имени и значение по умолчанию остаются во ViewModel
 * (для рейтинга кланов — в [clanSort], для списков карт — в [mapListSort]).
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

    /**
     * Карточка истории на странице клана, одно значение на все кланы: `true` — раскрыта, `false` — свёрнута,
     * `null` — не сохранено. Реализация без этой настройки ничего не хранит.
     */
    val clanHistoryExpanded: Flow<Boolean?> get() = flowOf(null)

    suspend fun setClanHistoryExpanded(value: Boolean) = Unit

    /** То же для карточки истории в профиле игрока: одно на все профили, от [clanHistoryExpanded] не зависит. */
    val profileHistoryExpanded: Flow<Boolean?> get() = flowOf(null)

    suspend fun setProfileHistoryExpanded(value: Boolean) = Unit
}

/** Сохранённая сортировка рейтинга кланов. Ничего не сохранено или имя неизвестно — [ClanSort.Captured]. */
fun ListPreferencesRepository.clanSort(): Flow<ClanSort> = sortName(SortScope.ClanRanking)
    .map { name -> ClanSort.entries.firstOrNull { it.name == name } ?: ClanSort.Captured }
    .distinctUntilChanged()

suspend fun ListPreferencesRepository.setClanSort(sort: ClanSort) = setSortName(SortScope.ClanRanking, sort.name)

/** Сохранённая сортировка списков карт. Ничего не сохранено или имя неизвестно — [MapListSort.Newest]. */
fun ListPreferencesRepository.mapListSort(): Flow<MapListSort> = sortName(SortScope.Maps)
    .map { name -> MapListSort.entries.firstOrNull { it.name == name } ?: MapListSort.Newest }
    .distinctUntilChanged()

suspend fun ListPreferencesRepository.setMapListSort(sort: MapListSort) = setSortName(SortScope.Maps, sort.name)
