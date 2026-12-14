package io.github.nahaichukplaton.blstats.widget

import android.content.Context
import android.graphics.Bitmap
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.nahaichukplaton.blstats.background.CheckRequester
import io.github.nahaichukplaton.blstats.core.data.repository.Appearance
import io.github.nahaichukplaton.blstats.core.data.repository.ButtonShapeChoice
import io.github.nahaichukplaton.blstats.core.data.repository.ThemeRepository
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsPalette
import io.github.nahaichukplaton.blstats.feature.settings.palette
import io.github.nahaichukplaton.blstats.formatLocale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.time.Clock
import java.time.Instant
import javax.inject.Inject

/** Картинки виджета сравнения (маленькие, не аппаратные); `null` — рисуется без них. */
class CompareWidgetImages(
    val avatarA: Bitmap? = null,
    val avatarB: Bitmap? = null,
    val cover: Bitmap? = null,
)

/** Всё, что нужно нарисовать виджет сравнения; [night] отличается от [day] только у «Material You». */
// Модель отрисовки: одно значение со всем нужным, группировать поля нет смысла.
@Suppress("LongParameterList")
class CompareWidgetModel(
    val config: CompareWidgetConfig,
    val state: CompareWidgetState,
    val day: WidgetStyleSet,
    val night: WidgetStyleSet,
    val cornerDp: Int,
    val images: CompareWidgetImages,
    val tap: TapTarget,
    val now: Instant,
)

/** Что определяет картинки модели виджета сравнения; одинаковые ключи — одинаковые картинки. */
internal data class CompareImagesKey(
    val avatarAUrl: String?,
    val avatarBUrl: String?,
    val loadAvatars: Boolean,
    val coverUrl: String?,
    val loadCover: Boolean,
)

/** Сборка [CompareWidgetModel], общая для виджета ([CompareWidgetModelLoader]) и превью (см. [WidgetModelBuilder]). */
class CompareWidgetModelBuilder @Inject constructor(
    @ApplicationContext private val context: Context,
    private val images: WidgetImageSource,
    private val clock: Clock,
) {
    /** От чего зависят картинки [images]. */
    internal fun imagesKey(config: CompareWidgetConfig, state: CompareWidgetState): CompareImagesKey {
        val ready = state as? CompareWidgetState.Ready
        val score = ready?.lastScore?.takeIf { config.showLastScore }
        return CompareImagesKey(
            avatarAUrl = ready?.a?.avatarUrl,
            avatarBUrl = ready?.b?.avatarUrl,
            loadAvatars = ready != null && config.showAvatars,
            coverUrl = score?.coverUrl,
            loadCover = score != null,
        )
    }

    suspend fun images(config: CompareWidgetConfig, state: CompareWidgetState): CompareWidgetImages {
        val ready = state as? CompareWidgetState.Ready ?: return CompareWidgetImages()
        // Картинки грузятся одновременно: у каждой свой таймаут, вместе они не должны его складывать.
        val (avatarA, avatarB, cover) = coroutineScope {
            val a = async { if (config.showAvatars) images.loadAvatarBitmap(ready.a.avatarUrl) else null }
            val b = async { if (config.showAvatars) images.loadAvatarBitmap(ready.b.avatarUrl) else null }
            val c = async {
                ready.lastScore?.takeIf { config.showLastScore }?.let { images.loadCoverBitmap(it.coverUrl) }
            }
            awaitAll(a, b, c)
        }
        return CompareWidgetImages(avatarA, avatarB, cover)
    }

    // Все части модели приходят готовыми; группировать их нет смысла.
    @Suppress("LongParameterList")
    fun model(
        config: CompareWidgetConfig,
        state: CompareWidgetState,
        tap: TapTarget,
        palette: BlStatsPalette,
        shape: ButtonShapeChoice,
        images: CompareWidgetImages,
    ): CompareWidgetModel {
        val dynamic = dynamicWidgetSchemes(context)
        return CompareWidgetModel(
            config = config,
            state = state,
            day = widgetStyleSet(config.appearance, palette, dynamic?.first),
            night = widgetStyleSet(config.appearance, palette, dynamic?.second),
            cornerDp = widgetCornerDp(shape),
            images = images,
            tap = tap,
            now = clock.instant(),
        )
    }
}

/**
 * Собирает [CompareWidgetModel] из настроек и данных (см. [CompareWidgetData]); устроен как [WidgetModelLoader]:
 * [observe] не бросает, нет пары или профилей — состояние «не закреплено / грузится», нет картинки — заглушка.
 */
// Все зависимости приходят из Hilt; группировать их в подобъекты нет смысла.
@Suppress("LongParameterList")
class CompareWidgetModelLoader @Inject constructor(
    @ApplicationContext private val context: Context,
    private val configs: CompareWidgetConfigStore,
    private val data: CompareWidgetData,
    private val theme: ThemeRepository,
    images: WidgetImageSource,
    private val checks: CheckRequester,
    clock: Clock,
) {
    private val builder = CompareWidgetModelBuilder(context, images, clock)

    /**
     * Модель по мере изменений: настройки виджета, тема и форма кнопок, закреплённая пара и её данные. Проверку
     * (`checkNow`) просит только забранная ожидающая настройка, один раз при подписке (иначе после неудачной
     * проверки получилась бы петля). Сбой чтения повторяется (см. [widgetModelFlow]).
     */
    fun observe(widgetId: Int): Flow<CompareWidgetModel> = widgetModelFlow(
        tag = TAG,
        resolve = { configs.configFor(widgetId) },
        observeConfig = { configs.observe(widgetId) },
        onAdopted = checks::checkNow,
        inputs = { config ->
            combine(data.observe(context.formatLocale()), theme.appearance) { snapshot, appearance ->
                ModelInputs(config, snapshot, appearance)
            }
        },
        build = { build(it) },
    )

    /** Один поток моделей на сессию виджета: сбор идёт в [scope], композиция только читает [StateFlow]. */
    suspend fun models(scope: CoroutineScope, widgetId: Int): StateFlow<CompareWidgetModel> =
        observe(widgetId).stateIn(scope)

    private data class ModelInputs(
        val config: CompareWidgetConfig,
        val snapshot: CompareSnapshot,
        val appearance: Appearance,
    )

    private suspend fun build(inputs: ModelInputs): CompareWidgetModel {
        val config = inputs.config
        val state = inputs.snapshot.state
        return builder.model(
            config = config,
            state = state,
            tap = compareTapTarget(config, inputs.snapshot.pin, state),
            palette = inputs.appearance.theme.palette(),
            shape = inputs.appearance.buttonShape,
            images = builder.images(config, state),
        )
    }

    private companion object {
        const val TAG = "CompareWidgetModelLoader"
    }
}
