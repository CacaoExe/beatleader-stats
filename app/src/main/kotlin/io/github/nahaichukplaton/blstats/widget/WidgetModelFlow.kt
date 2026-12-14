package io.github.nahaichukplaton.blstats.widget

import android.graphics.Bitmap
import android.util.Log
import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import io.github.nahaichukplaton.blstats.background.logFailure
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsPalette
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.retryWhen

// Общий каркас загрузчиков моделей виджетов (профиль и сравнение): поток, повторы, сборка, стили и картинки.

private const val MAX_RETRIES = 3L
private const val RETRY_DELAY_MILLIS = 1_500L

/**
 * Поток моделей одного виджета. Настройка берётся через [resolve] (при забранной ожидающей настройке зовётся
 * [onAdopted], один раз при подписке: сами изменения проверку не просят, иначе после неудачной проверки получилась бы
 * петля), дальше следит за [observeConfig]; [inputs] даёт входы сборки для настройки, совпадение с прежним значением
 * не даёт новой модели ([distinctUntilChanged]). Падение одной сборки не рвёт поток: модель пропускается, прежняя
 * остаётся. Сбой чтения повторяется до [MAX_RETRIES] раз с паузой, потом исключение уходит из потока и Glance
 * показывает свою ошибку; следующий `update()` откроет сессию заново.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@Suppress("LongParameterList") // Шаги одного потока, группировать нет смысла.
internal fun <C : Any, I : Any, M : Any> widgetModelFlow(
    tag: String,
    resolve: suspend () -> Resolved<C>,
    observeConfig: () -> Flow<C?>,
    onAdopted: suspend () -> Unit,
    inputs: (C) -> Flow<I>,
    build: suspend (I) -> M,
): Flow<M> = flow {
    val resolved = resolve()
    // Сбой постановки проверки не рвёт поток: повтор не увидит забранную настройку и проверку не поставит.
    if (resolved.adoptedPending) logFailure(tag, "requesting a check for the adopted widget") { onAdopted() }
    emitAll(
        observeConfig()
            .map { it ?: resolved.config }
            .flatMapLatest(inputs)
            .distinctUntilChanged()
            .mapLatest { buildOrNull(tag, it, build) }
            .filterNotNull(),
    )
}.retryWhen { cause, attempt ->
    if (cause is CancellationException) {
        false
    } else {
        Log.w(tag, "widget model flow failed, attempt ${attempt + 1} of $MAX_RETRIES", cause)
        delay(RETRY_DELAY_MILLIS)
        attempt < MAX_RETRIES
    }
}

// Сбой одной сборки пропускает модель, прежняя остаётся.
private suspend fun <I : Any, M : Any> buildOrNull(tag: String, inputs: I, build: suspend (I) -> M): M? =
    logFailure(tag, "widget model build") { build(inputs) }

internal fun widgetStyleSet(appearance: WidgetAppearance, palette: BlStatsPalette, dynamic: ColorScheme?) =
    WidgetStyleSet(widgetColors(appearance, palette, dynamic), widgetBackdrop(appearance, palette, dynamic))

/** Круглый аватар; не загрузился — серая заглушка. */
internal suspend fun WidgetImageSource.loadAvatarBitmap(url: String?): Bitmap =
    load(url, AVATAR_PX)?.let { circleBitmap(it, AVATAR_PX) }
        ?: placeholderBitmap(AVATAR_PX, Color.Gray, circle = true)

/** Скруглённая обложка; не загрузилась — серая заглушка. */
internal suspend fun WidgetImageSource.loadCoverBitmap(url: String?): Bitmap =
    load(url, COVER_PX)?.let { roundedBitmap(it, COVER_PX) }
        ?: placeholderBitmap(COVER_PX, Color.Gray, circle = false)
