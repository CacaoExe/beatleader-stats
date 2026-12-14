package io.github.nahaichukplaton.blstats.background

import io.github.nahaichukplaton.blstats.core.data.repository.PinnedComparison
import io.github.nahaichukplaton.blstats.core.data.repository.PinnedComparisonRepository
import io.github.nahaichukplaton.blstats.core.data.repository.PlayerRepository
import io.github.nahaichukplaton.blstats.core.data.repository.ScoreRepository
import io.github.nahaichukplaton.blstats.core.model.DataResult
import io.github.nahaichukplaton.blstats.widget.CompareTargets
import io.github.nahaichukplaton.blstats.widget.CompareWidgetConfig
import io.github.nahaichukplaton.blstats.widget.CompareWidgetConfigStore
import io.github.nahaichukplaton.blstats.widget.WidgetConfigStore
import io.github.nahaichukplaton.blstats.widget.compareRefreshKey
import io.github.nahaichukplaton.blstats.widget.compareWidgetTargets
import kotlinx.coroutines.flow.first
import java.time.Clock
import javax.inject.Inject

/**
 * Часть фоновой проверки для виджетов сравнения: профили игроков закреплённой пары, последний скор соперника
 * (`refreshLatestScore`) и мой скор на той же карте (`getScoreOnMap`, с обходом свежести кэша). Полное сравнение
 * (топы и догрузка скоров по карте) в фоне не запускается: счёт побед виджет берёт из кэша, который наполняет экран
 * «Сравнение». Запросов: до двух профилей (в потолок `MAX_WIDGET_PLAYERS` вместе с игроками виджетов профиля), плюс
 * два на скоры.
 */
class CompareWidgetBackground @Inject constructor(
    private val pinned: PinnedComparisonRepository,
    private val configs: CompareWidgetConfigStore,
    private val players: PlayerRepository,
    private val scores: ScoreRepository,
    private val refreshTimes: WidgetConfigStore,
    private val clock: Clock,
) {
    /** Настройки виджетов сравнения; читаются раньше списка виджетов (см. `BackgroundCheck`). */
    suspend fun configs(): Map<Int, CompareWidgetConfig> = configs.all()

    /**
     * Обновляет пару для поставленных виджетов сравнения [widgetIds] с настройками [widgetConfigs] и стирает настройки
     * виджетов, которых нет в этом списке; при пустом списке настройки не стираются (см. `BackgroundCheck`).
     * Время обновления пары отмечается последним, после скоров: открытый виджет перечитывает скоры вслед за ним.
     *
     * @param alreadyRefreshed игроки, которых за эту проверку уже обновили виджеты профиля.
     * @param alreadyScored игроки, чей последний скор они уже обновили.
     * @return `true`, если сеть не отвечала.
     */
    suspend fun refresh(
        widgetIds: List<Int>,
        widgetConfigs: Map<Int, CompareWidgetConfig>,
        myId: String?,
        alreadyRefreshed: List<String>,
        alreadyScored: Set<String>,
    ): Boolean {
        if (widgetIds.isEmpty()) return false
        val pin = pinned.pinned.first()
        val targets = compareWidgetTargets(widgetIds, widgetConfigs, pin, myId, alreadyRefreshed, alreadyScored)
        targets.staleConfigIds.forEach { configs.delete(it) }
        return if (pin == null) false else refreshPair(pin, targets)
    }

    private suspend fun refreshPair(pin: PinnedComparison, targets: CompareTargets): Boolean {
        var failed = false
        for (id in targets.profiles) {
            val profile = players.refreshPlayer(id, force = true)
            if (profile is DataResult.Failure) failed = failed || profile.shouldRetry()
        }
        val opponent = targets.opponent
        if (opponent != null) {
            if (opponent.refreshLatest) {
                val latest = scores.refreshLatestScore(opponent.opponentId)
                if (latest is DataResult.Failure) failed = failed || latest.shouldRetry()
            }
            val last = scores.getLatestScore(opponent.opponentId)
            if (last != null) {
                val mine = scores.getScoreOnMap(opponent.meId, last.key, force = true)
                if (mine is DataResult.Failure) failed = failed || mine.shouldRetry()
            }
        }
        if (!failed) refreshTimes.markRefreshed(compareRefreshKey(pin), clock.instant())
        return failed
    }
}
