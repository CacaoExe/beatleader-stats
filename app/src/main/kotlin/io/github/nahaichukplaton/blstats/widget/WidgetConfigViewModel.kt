package io.github.nahaichukplaton.blstats.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import androidx.compose.ui.unit.DpSize
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.nahaichukplaton.blstats.background.CheckRequester
import io.github.nahaichukplaton.blstats.core.data.repository.Appearance
import io.github.nahaichukplaton.blstats.core.data.repository.ButtonShapeChoice
import io.github.nahaichukplaton.blstats.core.data.repository.FollowedActivityRepository
import io.github.nahaichukplaton.blstats.core.data.repository.MyProfileRepository
import io.github.nahaichukplaton.blstats.core.data.repository.PlayerRepository
import io.github.nahaichukplaton.blstats.core.data.repository.ScoreRepository
import io.github.nahaichukplaton.blstats.core.data.repository.ThemeChoice
import io.github.nahaichukplaton.blstats.core.data.repository.ThemeRepository
import io.github.nahaichukplaton.blstats.core.data.widget.WidgetKind
import io.github.nahaichukplaton.blstats.core.data.widget.WidgetPinner
import io.github.nahaichukplaton.blstats.core.model.DataResult
import io.github.nahaichukplaton.blstats.core.model.Score
import io.github.nahaichukplaton.blstats.feature.settings.palette
import io.github.nahaichukplaton.blstats.formatLocale
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.Instant
import javax.inject.Inject

/** Игрок в выборе: подписка пользователя. */
data class WidgetPlayerOption(val id: String, val name: String, val avatarUrl: String?)

/**
 * @property config `null`, пока настройка читается.
 * @property previewChoices что можно выбрать для превью: у поставленного виджета с известным размером первым идёт
 * [WidgetPreviewChoice.Current], дальше образцы.
 * @property previewChoice выбранное; на сохранение настройки не влияет, меняет только превью и предупреждения.
 * @property previewSize размер в dp, по которому считается раскладка превью.
 * @property profile то, что показало бы превью для выбранного игрока.
 * @property previewModel то, что рисует превью (та же модель, что у поставленного виджета); `null`, пока строится.
 * @property isNewWidget настройка до постановки виджета (из «Add to home screen»): виджета ещё нет.
 * @property isSaving «Done» уже нажата: повторное нажатие игнорируется, кнопка недоступна.
 */
data class WidgetConfigUiState(
    val config: WidgetConfig? = null,
    val previewChoices: List<WidgetPreviewChoice> = WidgetPreviewChoice.presets,
    val previewChoice: WidgetPreviewChoice = DEFAULT_PREVIEW_CHOICE,
    val previewSize: DpSize = WidgetPreviewSize.Medium.size,
    val profile: WidgetState = WidgetState.Loading,
    val previewModel: WidgetModel? = null,
    val players: List<WidgetPlayerOption> = emptyList(),
    val theme: ThemeChoice = ThemeChoice.Saber,
    val buttonShape: ButtonShapeChoice = ButtonShapeChoice.Skewed,
    val isNewWidget: Boolean = false,
    val isSaving: Boolean = false,
)

sealed interface WidgetConfigEvent {
    data class ConfigChanged(val config: WidgetConfig) : WidgetConfigEvent

    data class PreviewSizeSelected(val choice: WidgetPreviewChoice) : WidgetConfigEvent

    data object Done : WidgetConfigEvent

    data object Cancel : WidgetConfigEvent
}

private data class Extras(val lastScore: Score? = null, val updatedAt: Instant? = null)

/**
 * Экран настройки виджета. `appWidgetId` приходит в аргументах (extras интента); без него (недопустимый ID)
 * экран работает в режиме «новый виджет»: по «Done» настройка уходит в ожидающие и просится постановка.
 */
// Все зависимости приходят из Hilt; группировать их в подобъекты нет смысла.
@Suppress("LongParameterList")
@HiltViewModel
class WidgetConfigViewModel @Inject constructor(
    savedState: SavedStateHandle,
    @ApplicationContext context: Context,
    private val configs: WidgetConfigStore,
    private val myProfile: MyProfileRepository,
    private val players: PlayerRepository,
    private val followed: FollowedActivityRepository,
    private val scores: ScoreRepository,
    theme: ThemeRepository,
    widget: WidgetController,
    checks: CheckRequester,
    pinner: WidgetPinner,
    sizes: WidgetSizeSource,
    private val modelBuilder: WidgetModelBuilder,
    private val clock: Clock,
) : ViewModel() {
    private val widgetId: Int = savedState[AppWidgetManager.EXTRA_APPWIDGET_ID] ?: AppWidgetManager.INVALID_APPWIDGET_ID
    private val locale = context.formatLocale()

    private val session = WidgetConfigSession(
        scope = viewModelScope,
        widgetId = widgetId,
        kind = WidgetKind.Profile,
        store = configs,
        sizes = sizes,
        pinner = pinner,
        widget = widget,
        checks = checks,
        default = ::WidgetConfig,
        sanitize = WidgetConfig::sanitized,
        // Новый игрок: его профиль ещё не загружен, поэтому просим проверку сразу, не ждём часа.
        needsCheck = { saved, initial -> initial == null || saved.playerId != initial.playerId },
    )
    private val config: StateFlow<WidgetConfig?> = session.config
    val effect: Flow<WidgetConfigEffect> = session.effect

    private val extras = MutableStateFlow(Extras())

    private val effectivePlayerId: Flow<String?> = combine(
        config.map { it?.playerId }.distinctUntilChanged(),
        myProfile.myPlayerId,
    ) { chosen, mine -> chosen ?: mine }.distinctUntilChanged()

    /** Что нужно для данных превью: игрок и нужен ли последний скор. */
    private val extrasKey: Flow<Pair<String?, Boolean>> = combine(
        effectivePlayerId,
        config.map { it?.showLastScore == true }.distinctUntilChanged(),
    ) { id, showLastScore -> id to showLastScore }

    @OptIn(ExperimentalCoroutinesApi::class)
    // Один поток на подсказки размера и на модель превью: два независимых сбора могли бы на миг разойтись.
    private val profile: Flow<WidgetState> = effectivePlayerId.flatMapLatest { id ->
        if (id == null) {
            flowOf(WidgetState.NoProfile)
        } else {
            combine(players.observePlayer(id), extras) { player, extra ->
                widgetState(id, player, locale, extra.lastScore, extra.updatedAt)
            }
        }
    }.shareIn(viewModelScope, SharingStarted.Eagerly, replay = 1)

    /**
     * Подписки берутся с сервера, как на экранах Following и Compare: кэш рейтинга подписок заполняет только
     * экран «Following activity», и после чистой установки он пуст. Пока список грузится, он пуст; без сети
     * показывается то, что осталось в кэше рейтинга.
     */
    private val playerOptions: Flow<List<WidgetPlayerOption>> = myProfile.myPlayerId.flatMapLatestOrEmpty { mine ->
        flow {
            emit(emptyList())
            when (val result = players.following(mine)) {
                is DataResult.Success -> emit(
                    result.data.filter { it.id != mine }.map { WidgetPlayerOption(it.id, it.name, it.avatarUrl) },
                )
                is DataResult.Failure -> emitAll(
                    followed.observeRanking(mine).map { list ->
                        list.filter { it.id != mine }.map { WidgetPlayerOption(it.id, it.name, it.avatarUrl) }
                    },
                )
            }
        }
    }

    /**
     * Модель для превью собирает тот же [WidgetModelBuilder], что и виджет; картинки грузятся в своей стадии
     * ([previewModelFlow]), правка настройки не ждёт их и не отменяет загрузку.
     */
    private val previewModel: Flow<WidgetModel?> = previewModelFlow(
        config = config,
        state = profile,
        appearance = theme.appearance,
        noImages = WidgetImages(),
        imagesKey = { modelBuilder.imagesKey(it.config, it.state, it.appearance.theme) },
        loadImages = { modelBuilder.images(it.config, it.state, it.appearance.theme.palette()) },
        // Нажатия по превью выключены, куда бы оно вело, значит и цель нажатия не нужна.
        build = { input, images ->
            modelBuilder.model(
                input.config,
                input.state,
                TapTarget.App,
                input.appearance.theme.palette(),
                input.appearance.buttonShape,
                images,
            )
        },
    )

    val uiState: StateFlow<WidgetConfigUiState> = combine(
        combine(config, session.frame, profile) { config, frame, profile -> Triple(config, frame, profile) },
        playerOptions,
        theme.appearance,
        previewModel,
    ) { (config, frame, profile), options, appearance: Appearance, preview ->
        WidgetConfigUiState(
            config = config,
            previewChoices = frame.previewChoices,
            previewChoice = frame.previewChoice,
            previewSize = frame.previewSize,
            profile = profile,
            previewModel = preview,
            players = options,
            theme = appearance.theme,
            buttonShape = appearance.buttonShape,
            isNewWidget = frame.isNewWidget,
            isSaving = frame.isSaving,
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, WidgetConfigUiState(isNewWidget = session.isNew))

    init {
        viewModelScope.launch {
            extrasKey.collectLatest { (id, showLastScore) ->
                extras.value = Extras()
                if (id != null) loadExtras(id, showLastScore)
            }
        }
    }

    /** Данные для превью: профиль и последний скор подгружаются в кэш (профиль, свежее десяти минут, не трогаем). */
    private suspend fun loadExtras(id: String, showLastScore: Boolean) {
        players.refreshPlayer(id, force = false)
        if (showLastScore) scores.refreshLatestScore(id)
        extras.value = Extras(scores.getLatestScore(id), configs.refreshedAt(id) ?: clock.instant())
    }

    fun onEvent(event: WidgetConfigEvent) {
        when (event) {
            is WidgetConfigEvent.ConfigChanged -> session.change(event.config)
            is WidgetConfigEvent.PreviewSizeSelected -> session.selectPreview(event.choice)
            WidgetConfigEvent.Done -> session.done()
            WidgetConfigEvent.Cancel -> session.cancel()
        }
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
private fun <T> Flow<String?>.flatMapLatestOrEmpty(block: (String) -> Flow<List<T>>): Flow<List<T>> =
    flatMapLatest { if (it == null) flowOf(emptyList()) else block(it) }
