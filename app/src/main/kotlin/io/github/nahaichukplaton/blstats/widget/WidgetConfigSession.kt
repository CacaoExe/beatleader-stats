package io.github.nahaichukplaton.blstats.widget

import android.appwidget.AppWidgetManager
import androidx.compose.ui.unit.DpSize
import io.github.nahaichukplaton.blstats.background.CheckRequester
import io.github.nahaichukplaton.blstats.background.logFailure
import io.github.nahaichukplaton.blstats.core.data.widget.WidgetKind
import io.github.nahaichukplaton.blstats.core.data.widget.WidgetPinner
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val TAG = "WidgetConfigSession"

/** То, что сессии нужно от хранилища: настройка по ID и одна «ожидающая» до постановки виджета. */
interface WidgetConfigSlots<C : Any> {
    /** Настройка виджета; `null`, если её нет. */
    suspend fun get(widgetId: Int): C?

    /** Сохраняет настройку (перезаписывает любую прежнюю) и стирает ожидающую: пользователь настроил явно. */
    suspend fun save(widgetId: Int, config: C)

    /** Кладёт настройку нового виджета, который ещё не поставлен. Действует [WidgetConfigStore.PENDING_TTL]. */
    suspend fun savePending(config: C)

    suspend fun clearPending()

    /** Годная ожидающая настройка (не просроченная) без изменения хранилища; `null`, если её нет. */
    suspend fun pending(): C?
}

/** Что экрану настройки сделать сразу; общее для виджета профиля и виджета сравнения. */
sealed interface WidgetConfigEffect {
    /** Закрыть экран; [saved] — результат `RESULT_OK` (настройка сохранена). */
    data class Finish(val saved: Boolean) : WidgetConfigEffect
}

/**
 * То, что у экранов настройки одинаковое, кроме самой настройки.
 *
 * @property previewChoices что можно выбрать для превью: у поставленного виджета с известным размером первым идёт
 * [WidgetPreviewChoice.Current], дальше образцы.
 * @property previewChoice выбранное; на сохранение настройки не влияет, меняет только превью и предупреждения.
 * @property previewSize размер в dp, по которому считается раскладка превью.
 * @property isNewWidget настройка до постановки виджета: виджета ещё нет.
 * @property isSaving «Done» уже нажата: повторное нажатие игнорируется.
 */
data class ConfigFrame(
    val previewChoices: List<WidgetPreviewChoice>,
    val previewChoice: WidgetPreviewChoice,
    val previewSize: DpSize,
    val isNewWidget: Boolean,
    val isSaving: Boolean,
)

internal val DEFAULT_PREVIEW_CHOICE = WidgetPreviewChoice.Preset(WidgetPreviewSize.Medium)

/**
 * Общая часть экрана настройки виджета любого вида: посев настройки, выбор размера превью, «Done» и «Cancel».
 * Данные превью и сборка состояния экрана остаются во ViewModel вида.
 *
 * `appWidgetId` недопустимый — режим «новый виджет»: по «Done» настройка уходит в ожидающие и просится постановка.
 * Иначе настройка сохраняется сразу.
 *
 * @param needsCheck просить ли фоновую проверку сразу после сохранения существующего виджета; `initial` — настройка
 * до открытия экрана (`null`, если её не было).
 */
// Все зависимости разные и приходят снаружи; группировать их в подобъекты нет смысла.
@Suppress("LongParameterList")
class WidgetConfigSession<C : Any>(
    private val scope: CoroutineScope,
    private val widgetId: Int,
    private val kind: WidgetKind,
    private val store: WidgetConfigSlots<C>,
    sizes: WidgetSizeSource,
    private val pinner: WidgetPinner,
    private val widget: WidgetController,
    private val checks: CheckRequester,
    private val default: () -> C,
    private val sanitize: (C) -> C,
    private val needsCheck: (saved: C, initial: C?) -> Boolean,
) {
    val isNew: Boolean = widgetId == AppWidgetManager.INVALID_APPWIDGET_ID

    // Настоящий размер известен только у поставленного виджета и только если система его сообщила. Читается один
    // раз, когда открывается экран, с ориентацией на этот момент.
    private val currentSize: DpSize? = if (isNew) {
        null
    } else {
        actualWidgetSize(sizes.boundsOf(widgetId), sizes.isLandscape(), declared = DpSize.Zero)
            .takeIf { it != DpSize.Zero }
    }

    private val _config = MutableStateFlow<C?>(null)

    /** Настройка; `null`, пока читается. */
    val config: StateFlow<C?> = _config.asStateFlow()

    private val _frame = MutableStateFlow(
        (if (currentSize != null) WidgetPreviewChoice.Current else DEFAULT_PREVIEW_CHOICE).let { choice ->
            ConfigFrame(
                previewChoices = (if (currentSize != null) listOf(WidgetPreviewChoice.Current) else emptyList()) +
                    WidgetPreviewChoice.presets,
                previewChoice = choice,
                previewSize = sizeOf(choice),
                isNewWidget = isNew,
                isSaving = false,
            )
        },
    )
    val frame: StateFlow<ConfigFrame> = _frame.asStateFlow()

    private val effects = Channel<WidgetConfigEffect>(Channel.BUFFERED)
    val effect: Flow<WidgetConfigEffect> = effects.receiveAsFlow()

    private var initial: C? = null

    init {
        scope.launch {
            val saved = if (isNew) null else store.get(widgetId)
            initial = saved
            // Виджет только что поставлен, а лаунчер открыл его настройку: берём выбранное до постановки.
            val seed = saved ?: if (isNew) null else store.pending()
            _config.value = seed ?: default()
        }
    }

    private fun sizeOf(choice: WidgetPreviewChoice): DpSize = when (choice) {
        WidgetPreviewChoice.Current -> currentSize ?: DEFAULT_PREVIEW_CHOICE.size.size
        is WidgetPreviewChoice.Preset -> choice.size.size
    }

    fun change(config: C) {
        _config.update { sanitize(config) }
    }

    fun selectPreview(choice: WidgetPreviewChoice) {
        _frame.update { it.copy(previewChoice = choice, previewSize = sizeOf(choice)) }
    }

    fun done() {
        if (_frame.value.isSaving) return
        _frame.update { it.copy(isSaving = true) }
        scope.launch { save() }
    }

    fun cancel() {
        effects.trySend(WidgetConfigEffect.Finish(saved = false))
    }

    private suspend fun save() {
        val chosen = _config.value ?: run {
            _frame.update { it.copy(isSaving = false) }
            return
        }
        if (isNew) {
            // Виджета ещё нет: настройку заберёт приёмник успеха постановки или первая отрисовка нового виджета.
            store.savePending(chosen)
            if (!pinner.requestPin(kind)) store.clearPending()
        } else {
            store.save(widgetId, chosen)
            widget.update()
            // Настройка уже сохранена: если WorkManager не принял проверку, экран всё равно закрываем, а не вешаем
            // в isSaving.
            if (needsCheck(chosen, initial)) logFailure(TAG, "requesting a check after saving") { checks.checkNow() }
        }
        effects.trySend(WidgetConfigEffect.Finish(saved = true))
    }
}
