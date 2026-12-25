package io.github.nahaichukplaton.blstats.feature.search

import io.github.nahaichukplaton.blstats.core.model.DataError
import io.github.nahaichukplaton.blstats.core.model.FollowedPlayer
import io.github.nahaichukplaton.blstats.core.model.Player

/**
 * Состояние экрана поиска.
 *
 * @property query текст в поле ввода как есть, без обрезки пробелов.
 * @property following подписки закреплённого «моего профиля». Показываются как подсказка, пока запрос
 * пустой ([SearchResults.Idle]).
 * @property topPlayers рейтинг игроков: на лидерборде страница [page], при выборе игрока верх мирового. Показывается
 * под подписками, тоже только при пустом запросе.
 * @property myPlayerId ID закреплённого профиля: его строка в рейтинге помечена «You». `null` — профиль не закреплён;
 * при выборе игрока для сравнения не заполняется.
 * @property myCountry код страны закреплённого профиля (`FR`); `null` — профиль не закреплён или страна неизвестна:
 * переключатель «мировой / страна» скрыт. Заполняется только на лидерборде.
 * @property rankingScope выбранный рейтинг. Страна действует, лишь пока известна [myCountry]: см. [countryRanking].
 * @property rankingPending лидерборд ещё не знает, какой рейтинг показывать (не прочитан выбор или грузится страна
 * профиля): заголовок раздела скрыт, чтобы не назвать рейтинг мировым.
 * @property page открытая страница рейтинга, с 1. Меняется сразу при выборе, ещё до ответа сервера.
 * @property pageCount сколько страниц в рейтинге; `null`, пока это неизвестно, и всегда при выборе игрока для
 * сравнения: там рейтинг без страниц.
 */
data class SearchUiState(
    val query: String = "",
    val results: SearchResults = SearchResults.Idle,
    val following: FollowingSuggestions = FollowingSuggestions.Loading,
    val topPlayers: TopPlayers = TopPlayers.Loading,
    val myPlayerId: String? = null,
    val myCountry: String? = null,
    val rankingScope: RankingScope = RankingScope.Global,
    val rankingPending: Boolean = false,
    val page: Int = 1,
    val pageCount: Int? = null,
) {
    /** Показан рейтинг страны [myCountry], а не мировой. */
    val countryRanking: Boolean get() = myCountry != null && rankingScope == RankingScope.Country

    /** Экран открыт как лидерборд, а не для выбора игрока: подписок на нём нет. */
    val leaderboard: Boolean get() = following == FollowingSuggestions.Hidden

    /** Полоса страниц под списком: только у рейтинга (не у результатов поиска), в котором больше одной страницы. */
    val showsPager: Boolean
        get() {
            val rankingShown = !rankingPending && query.isBlank() && results == SearchResults.Idle
            return rankingShown && pageCount != null && pageCount > 1
        }
}

/** Какой рейтинг показывать на лидерборде. */
enum class RankingScope { Global, Country }

/** Подсказка при пустом запросе: на кого подписан закреплённый профиль. */
sealed interface FollowingSuggestions {
    /** Экран работает без подсказки с подписками (лидерборд): их не грузят и не показывают. */
    data object Hidden : FollowingSuggestions

    /** Профиль не закреплён: подписки брать не у кого. */
    data object NoProfile : FollowingSuggestions

    /** Закреплённый профиль ещё не прочитан или подписки ещё загружаются. */
    data object Loading : FollowingSuggestions

    /** [players] пустой, если профиль ни на кого не подписан. */
    data class Loaded(val players: List<FollowedPlayer>) : FollowingSuggestions

    data class Failed(val error: DataError) : FollowingSuggestions
}

/** Подсказка при пустом запросе: верх глобального рейтинга. */
sealed interface TopPlayers {
    data object Loading : TopPlayers

    data class Loaded(val players: List<Player>) : TopPlayers

    data class Failed(val error: DataError) : TopPlayers
}

sealed interface SearchResults {
    /** Запрос пустой, искать нечего. */
    data object Idle : SearchResults

    data object Loading : SearchResults

    data class Loaded(val players: List<Player>) : SearchResults

    /** Запрос выполнен, но никого не нашлось. [query] — запрос (без пробелов по краям), по которому искали. */
    data class Empty(val query: String) : SearchResults

    data class Failed(val error: DataError) : SearchResults
}

sealed interface SearchEvent {
    data class QueryChanged(val query: String) : SearchEvent

    /** Повторить последний запрос после ошибки. */
    data object Retry : SearchEvent

    /** Выбран мировой рейтинг или рейтинг страны закреплённого профиля; выбор запоминается. */
    data class RankingScopeSelected(val scope: RankingScope) : SearchEvent

    /** Выбрана страница рейтинга с этим номером. */
    data class PageSelected(val page: Int) : SearchEvent

    /** Повторить загрузку подсказок (подписок и рейтинга), которые не загрузились. */
    data object RetrySuggestions : SearchEvent
}
