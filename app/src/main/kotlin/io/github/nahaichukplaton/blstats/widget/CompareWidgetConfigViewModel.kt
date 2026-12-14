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
import io.github.nahaichukplaton.blstats.core.data.repository.ButtonShapeChoice
import io.github.nahaichukplaton.blstats.core.data.repository.MyProfileRepository
import io.github.nahaichukplaton.blstats.core.data.repository.PinnedComparison
import io.github.nahaichukplaton.blstats.core.data.repository.PinnedComparisonRepository
import io.github.nahaichukplaton.blstats.core.data.repository.PlayerRepository
import io.github.nahaichukplaton.blstats.core.data.repository.ScoreRepository
import io.github.nahaichukplaton.blstats.core.data.repository.ThemeChoice
import io.github.nahaichukplaton.blstats.core.data.repository.ThemeRepository
import io.github.nahaichukplaton.blstats.core.data.widget.WidgetKind
import io.github.nahaichukplaton.blstats.core.data.widget.WidgetPinner
import io.github.nahaichukplaton.blstats.feature.settings.palette
import io.github.nahaichukplaton.blstats.formatLocale
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Clock
import javax.inject.Inject

/**
 * @property config `null`, пока настройка читается.
 * @property previewChoices что можно выбрать для превью: у поставленного виджета с известным размером первым идёт
 * [WidgetPreviewChoice.Current], дальше образцы.
 * @property previewChoice выбранное; на сохранение настройки не влияет, меняет только превью и предупреждения.
 * @property state то, что показало бы превью для закреплённой сейчас пары.
 * @property previewModel то, что рисует превью (та же модель, что у поставленного виджета); `null`, пока строится.
 * @property isNewWidget настройка до постановки виджета (из кнопки «Add widget»): виджета ещё нет.
 * @property isSaving «Done» уже нажата: повторное нажатие игнорируется.
 */
data class CompareWidgetConfigUiState(
    val config: CompareWidgetConfig? = null,
    val previewChoices: List<WidgetPreviewChoice> = WidgetPreviewChoice.presets,
    val previewChoice: WidgetPreviewChoice = DEFAULT_PREVIEW_CHOICE,
    val previewSize: DpSize = WidgetPreviewSize.Medium.size,
    val state: CompareWidgetState = CompareWidgetState.Loading,
    val previewModel: CompareWidgetModel? = null,
    val theme: ThemeChoice = ThemeChoice.Saber,
    val buttonShape: ButtonShapeChoice = ButtonShapeChoice.Skewed,
    val isNewWidget: Boolean = false,
    val isSaving: Boolean = false,
)

sealed interface CompareWidgetConfigEvent {
    data class ConfigChanged(val config: CompareWidgetConfig) : CompareWidgetConfigEvent

    data class PreviewSizeSelected(val choice: WidgetPreviewChoice) : CompareWidgetConfigEvent

    data object Done : CompareWidgetConfigEvent

    data object Cancel : CompareWidgetConfigEvent
}

/**
 * Экран настройки виджета сравнения. `appWidgetId` приходит в аргументах (extras интента); без него (недопустимый
 * ID) экран работает в режиме «новый виджет»: по «Done» настройка уходит в ожидающие и просится постановка.
 */
// Все зависимости приходят из Hilt; группировать их в подобъекты нет смысла.
@Suppress("LongParameterList")
@HiltViewModel
class CompareWidgetConfigViewModel @Inject constructor(
    savedState: SavedStateHandle,
    @ApplicationContext context: Context,
    configs: CompareWidgetConfigStore,
    data: CompareWidgetData,
    private val pinned: PinnedComparisonRepository,
    private val myProfile: MyProfileRepository,
    private val players: PlayerRepository,
    private val scores: ScoreRepository,
    theme: ThemeRepository,
    widget: WidgetController,
    checks: CheckRequester,
    pinner: WidgetPinner,
    sizes: WidgetSizeSource,
    private val modelBuilder: CompareWidgetModelBuilder,
    private val clock: Clock,
) : ViewModel() {
    private val widgetId: Int = savedState[AppWidgetManager.EXTRA_APPWIDGET_ID] ?: AppWidgetManager.INVALID_APPWIDGET_ID

    private val session = WidgetConfigSession(
        scope = viewModelScope,
        widgetId = widgetId,
        kind = WidgetKind.Compare,
        store = configs,
        sizes = sizes,
        pinner = pinner,
        widget = widget,
        checks = checks,
        default = ::CompareWidgetConfig,
        sanitize = CompareWidgetConfig::sanitized,
        // Виджет из списка лаунчера: данные пары ещё могут быть не загружены, просим проверку сразу.
        needsCheck = { _, initial -> initial == null },
    )
    private val config: StateFlow<CompareWidgetConfig?> = session.config
    val effect: Flow<WidgetConfigEffect> = session.effect

    // Экран догружает профили и скоры пары для превью и просит перечитать кэш.
    private val reload = MutableStateFlow(0)

    /** Состояние для превью: у пары, которую фоновая проверка ещё не обновляла, время обновления — сейчас. */
    // Один поток на подсказки размера и на модель превью: два независимых сбора могли бы на миг разойтись.
    private val previewState: Flow<CompareWidgetState> = data.observe(context.formatLocale(), reload).map {
        (it.state as? CompareWidgetState.Ready)?.let { ready ->
            ready.copy(updatedAt = ready.updatedAt ?: clock.instant())
        } ?: it.state
    }.shareIn(viewModelScope, SharingStarted.Eagerly, replay = 1)

    /**
     * Модель для превью собирает тот же [CompareWidgetModelBuilder], что и виджет; картинки грузятся в своей
     * стадии ([previewModelFlow]), правка настройки не ждёт их и не отменяет загрузку.
     */
    private val previewModel: Flow<CompareWidgetModel?> = previewModelFlow(
        config = config,
        state = previewState,
        appearance = theme.appearance,
        noImages = CompareWidgetImages(),
        imagesKey = { modelBuilder.imagesKey(it.config, it.state) },
        loadImages = { modelBuilder.images(it.config, it.state) },
        // Нажатия по превью выключены, куда бы оно вело, значит и цель нажатия не нужна.
        build = { input, images ->
            modelBuilder.model(
                config = input.config,
                state = input.state,
                tap = TapTarget.App,
                palette = input.appearance.theme.palette(),
                shape = input.appearance.buttonShape,
                images = images,
            )
        },
    )

    val uiState: StateFlow<CompareWidgetConfigUiState> = combine(
        config,
        session.frame,
        previewState,
        theme.appearance,
        previewModel,
    ) { config, frame, state, appearance, preview ->
        CompareWidgetConfigUiState(
            config = config,
            previewChoices = frame.previewChoices,
            previewChoice = frame.previewChoice,
            previewSize = frame.previewSize,
            state = state,
            previewModel = preview,
            theme = appearance.theme,
            buttonShape = appearance.buttonShape,
            isNewWidget = frame.isNewWidget,
            isSaving = frame.isSaving,
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, CompareWidgetConfigUiState(isNewWidget = session.isNew))

    init {
        viewModelScope.launch {
            val showLastScore = config.map { it?.showLastScore == true }.distinctUntilChanged()
            combine(pinned.pinned.distinctUntilChanged(), showLastScore, ::Pair).collectLatest { (pin, withScore) ->
                if (pin != null) loadPreviewData(pin, withScore)
            }
        }
    }

    /** Данные для превью: профили пары (свежее десяти минут не трогаем) и, если нужен, последний скор соперника. */
    private suspend fun loadPreviewData(pin: PinnedComparison, withScore: Boolean) {
        players.refreshPlayer(pin.playerAId, force = false)
        players.refreshPlayer(pin.playerBId, force = false)
        if (withScore) {
            val sides = compareSides(pin, myProfile.myPlayerId.first())
            scores.refreshLatestScore(sides.opponentId)
            scores.getLatestScore(sides.opponentId)?.let { scores.getScoreOnMap(sides.meId, it.key, force = false) }
        }
        reload.update { it + 1 }
    }

    fun onEvent(event: CompareWidgetConfigEvent) {
        when (event) {
            is CompareWidgetConfigEvent.ConfigChanged -> session.change(event.config)
            is CompareWidgetConfigEvent.PreviewSizeSelected -> session.selectPreview(event.choice)
            CompareWidgetConfigEvent.Done -> session.done()
            CompareWidgetConfigEvent.Cancel -> session.cancel()
        }
    }
}
