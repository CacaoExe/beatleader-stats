package io.github.nahaichukplaton.blstats.core.model

/** Раздел списка карт. */
enum class MapListSection {
    /** Карты, у которых есть рейтинговая сложность. */
    Ranked,

    /** Карты, отобранные кураторами BeatSaver. */
    Curated,
    All,
}

/** Сортировка списка карт. Всё, кроме [Name], идёт от большего к меньшему. */
enum class MapListSort {
    /** Новые первыми. В разделе [MapListSection.Ranked] порядок не совпадает с [BeatMap.uploadedAt]. */
    Newest,

    /** По самой сложной рейтинговой сложности. */
    Stars,

    /** По числу игравших. */
    Plays,

    /** По голосам игроков. */
    Votes,
    Duration,

    /** По названию, от A к Z. */
    Name,
}

/**
 * Поиск и фильтр списка карт.
 *
 * @property search название, исполнитель или маппер; пустая строка — без поиска. При поиске первыми идут лучшие
 * совпадения, [MapListSort] действует внутри них.
 * @property starsFrom карта подходит, если в диапазоне хотя бы одна её сложность. В разделах [MapListSection.All]
 * и [MapListSection.Curated] сервер учитывает и нерейтинговые карты, хотя их звёзд не отдаёт. `null` — без границы.
 */
data class MapListFilter(
    val search: String = "",
    val starsFrom: Double? = null,
    val starsTo: Double? = null,
)

/** Подборка раздела Trending. */
enum class TrendingKind {
    /** Больше всего играли за последние сутки. */
    Today,

    /** Больше всего играли за последнюю неделю. */
    Week,

    /** Лучшие по голосам среди загруженных за 30 дней. */
    TopVoted,

    /** Самые популярные среди загруженных за неделю. */
    NewPopular,

    /** Популярное на BeatSaver. */
    BeatSaver,
}
