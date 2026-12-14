package io.github.nahaichukplaton.blstats.widget

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.nahaichukplaton.blstats.AppLink
import io.github.nahaichukplaton.blstats.MainActivity
import io.github.nahaichukplaton.blstats.background.CheckRequester
import io.github.nahaichukplaton.blstats.core.data.repository.Appearance
import io.github.nahaichukplaton.blstats.core.data.repository.ButtonShapeChoice
import io.github.nahaichukplaton.blstats.core.data.repository.MyProfileRepository
import io.github.nahaichukplaton.blstats.core.data.repository.PlayerRepository
import io.github.nahaichukplaton.blstats.core.data.repository.ScoreRepository
import io.github.nahaichukplaton.blstats.core.data.repository.ThemeChoice
import io.github.nahaichukplaton.blstats.core.data.repository.ThemeRepository
import io.github.nahaichukplaton.blstats.core.designsystem.component.SkillValues
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsPalette
import io.github.nahaichukplaton.blstats.core.model.Player
import io.github.nahaichukplaton.blstats.feature.settings.palette
import io.github.nahaichukplaton.blstats.formatLocale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import java.time.Clock
import java.time.Instant
import javax.inject.Inject

/** Куда ведёт нажатие на виджет. */
sealed interface TapTarget {
    data object App : TapTarget

    data class Profile(val playerId: String) : TapTarget

    data class Score(val scoreId: Long) : TapTarget

    data class Compare(val playerAId: String, val playerBId: String) : TapTarget
}

/**
 * Куда вести нажатие. «Открыть последний скор» без скора (или «Открыть профиль» без игрока) ведёт на ближайшее
 * подходящее: скор -> профиль -> приложение.
 *
 * @param playerId чей профиль показан (выбранный игрок или «мой»); `null`, если профиль не выбран.
 */
fun tapTarget(config: WidgetConfig, playerId: String?, state: WidgetState): TapTarget {
    val profile = playerId?.let { TapTarget.Profile(it) } ?: TapTarget.App
    val lastScore = (state as? WidgetState.Profile)?.lastScore
    return when (config.tapAction) {
        WidgetTapAction.OpenApp -> TapTarget.App
        WidgetTapAction.OpenProfile -> profile
        WidgetTapAction.OpenLastScore -> lastScore?.let { TapTarget.Score(it.scoreId) } ?: profile
    }
}

fun TapTarget.intent(context: Context): Intent = when (this) {
    TapTarget.App -> Intent(context, MainActivity::class.java)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
    is TapTarget.Profile -> AppLink.playerIntent(context, playerId)
    is TapTarget.Score -> AppLink.scoreIntent(context, scoreId)
    is TapTarget.Compare -> AppLink.compareIntent(context, playerAId, playerBId)
}

/** Картинки виджета, готовые для RemoteViews (маленькие, не аппаратные). `null` — рисуется без них. */
class WidgetImages(
    val avatar: Bitmap? = null,
    val cover: Bitmap? = null,
    val triangle: Bitmap? = null,
)

/** Цвета и фон для одной системной темы (дневной или ночной). */
class WidgetStyleSet(val colors: WidgetColors, val backdrop: WidgetBackdrop)

/**
 * Всё, что нужно нарисовать виджет. [night] отличается от [day] только у «Material You»: система сама выбирает
 * нужный набор, когда меняется тема, без перерисовки.
 */
// Модель отрисовки: одно значение со всем нужным, группировать поля нет смысла.
@Suppress("LongParameterList")
class WidgetModel(
    val config: WidgetConfig,
    val state: WidgetState,
    val day: WidgetStyleSet,
    val night: WidgetStyleSet,
    val cornerDp: Int,
    val images: WidgetImages,
    val tap: TapTarget,
    val now: Instant,
)

/**
 * Что определяет картинки модели виджета профиля: пока оно то же, прежние картинки подходят и новой модели (так
 * ползунок непрозрачности в экране настройки не грузит их заново).
 */
internal data class WidgetImagesKey(
    val avatarUrl: String?,
    val loadAvatar: Boolean,
    val coverUrl: String?,
    val loadCover: Boolean,
    val skills: SkillValues?,
    val theme: ThemeChoice,
)

/**
 * Собирает [WidgetModel] из настроек, данных и картинок: одна сборка у виджета ([WidgetModelLoader]) и у превью в
 * экране настройки, чтобы превью показывало то же, что поставленный виджет.
 */
class WidgetModelBuilder @Inject constructor(
    @ApplicationContext private val context: Context,
    private val images: WidgetImageSource,
    private val clock: Clock,
) {
    /** От чего зависят картинки [images]; одинаковые ключи — одинаковые картинки. */
    internal fun imagesKey(config: WidgetConfig, state: WidgetState, theme: ThemeChoice): WidgetImagesKey {
        val profile = state as? WidgetState.Profile
        val score = profile?.lastScore?.takeIf { config.showLastScore }
        return WidgetImagesKey(
            avatarUrl = profile?.avatarUrl,
            loadAvatar = profile != null && config.showAvatar,
            coverUrl = score?.coverUrl,
            loadCover = score != null,
            skills = profile?.skills?.takeIf { config.showSkillTriangle },
            theme = theme,
        )
    }

    suspend fun images(config: WidgetConfig, state: WidgetState, palette: BlStatsPalette): WidgetImages {
        val profile = state as? WidgetState.Profile ?: return WidgetImages()
        // Аватар и обложка грузятся одновременно: у каждой свой таймаут, вместе они не должны его складывать.
        val (avatar, cover) = coroutineScope {
            val avatarJob = async { if (config.showAvatar) images.loadAvatarBitmap(profile.avatarUrl) else null }
            val coverJob = async {
                profile.lastScore?.takeIf { config.showLastScore }?.let { images.loadCoverBitmap(it.coverUrl) }
            }
            awaitAll(avatarJob, coverJob)
        }
        val triangle = profile.skills?.takeIf { config.showSkillTriangle }?.let {
            skillTriangleBitmap(it, TRIANGLE_PX, palette.accentStart, palette.accentEnd, Color.Gray)
        }
        return WidgetImages(avatar, cover, triangle)
    }

    // Все части модели приходят готовыми; группировать их нет смысла.
    @Suppress("LongParameterList")
    fun model(
        config: WidgetConfig,
        state: WidgetState,
        tap: TapTarget,
        palette: BlStatsPalette,
        shape: ButtonShapeChoice,
        images: WidgetImages,
    ): WidgetModel {
        val dynamic = dynamicWidgetSchemes(context)
        return WidgetModel(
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
 * Собирает [WidgetModel] из настроек и данных. [observe] не бросает: нет профиля, скора или картинки — виджет
 * получает состояние «нет профиля / грузится», строку без данных или заглушку.
 */
// Все зависимости приходят из Hilt; группировать их в подобъекты нет смысла. Функции — шаги одной сборки модели.
@Suppress("LongParameterList", "TooManyFunctions")
class WidgetModelLoader @Inject constructor(
    @ApplicationContext private val context: Context,
    private val configs: WidgetConfigStore,
    private val myProfile: MyProfileRepository,
    private val players: PlayerRepository,
    private val scores: ScoreRepository,
    private val theme: ThemeRepository,
    images: WidgetImageSource,
    private val checks: CheckRequester,
    clock: Clock,
) {
    private val builder = WidgetModelBuilder(context, images, clock)

    /**
     * Модель по мере изменений того, что виджет показывает: его настройки, тема и форма кнопок, мой профиль, данные
     * игрока, время обновления (а с ним и последний скор: фоновая проверка отмечает обновление после него).
     * Нужна внутри композиции: пока сессия Glance жива, `update()` не вызывает `provideGlance` заново, а лишь
     * перекомпонует то, что уже прочитано. Новая модель отменяет загрузку картинок для прежней.
     *
     * Проверку (`checkNow`) просит только забранная ожидающая настройка, один раз при подписке: сами изменения
     * её не просят, иначе после неудачной проверки получилась бы петля.
     *
     * Сбой чтения повторяется (см. [widgetModelFlow]), потом исключение уходит из потока.
     */
    fun observe(widgetId: Int): Flow<WidgetModel> = widgetModelFlow(
        tag = TAG,
        resolve = { configs.configFor(widgetId) },
        observeConfig = { configs.observe(widgetId) },
        // Новый виджет забрал ожидающую настройку: данные его игрока ещё не загружены, просим проверку.
        onAdopted = checks::checkNow,
        inputs = { inputs(it) },
        build = { build(it) },
    )

    /**
     * Один поток моделей на сессию виджета: сбор идёт в [scope], композиция только читает [StateFlow]. Вызов
     * [observe] прямо в композиции пересоздавал бы поток при каждой перекомпоновке и зацикливал виджет. Возвращается
     * после первой модели, она строится один раз.
     */
    suspend fun models(scope: CoroutineScope, widgetId: Int): StateFlow<WidgetModel> =
        observe(widgetId).stateIn(scope)

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun inputs(config: WidgetConfig): Flow<ModelInputs> {
        val playerIds = config.playerId?.let { flowOf(it) } ?: myProfile.myPlayerId
        return playerIds.distinctUntilChanged().flatMapLatest { playerId ->
            combine(
                playerId?.let { players.observePlayer(it) } ?: flowOf(null),
                playerId?.let { configs.observeRefreshedAt(it) } ?: flowOf(null),
                theme.appearance,
            ) { player, updatedAt, appearance ->
                ModelInputs(config, playerId, player, updatedAt, appearance)
            }
        }
    }

    private suspend fun build(inputs: ModelInputs): WidgetModel {
        val config = inputs.config
        val playerId = inputs.playerId
        val lastScore = if (config.showLastScore && playerId != null) scores.getLatestScore(playerId) else null
        val state = widgetState(playerId, inputs.player, context.formatLocale(), lastScore, inputs.updatedAt)
        val palette = inputs.appearance.theme.palette()
        return builder.model(
            config = config,
            state = state,
            tap = tapTarget(config, playerId, state),
            palette = palette,
            shape = inputs.appearance.buttonShape,
            images = builder.images(config, state, palette),
        )
    }

    /** Всё, от чего зависит модель; совпадение с прежним значением не даёт новой модели. */
    private data class ModelInputs(
        val config: WidgetConfig,
        val playerId: String?,
        val player: Player?,
        val updatedAt: Instant?,
        val appearance: Appearance,
    )
}

private const val TAG = "WidgetModelLoader"

/** Динамические схемы цвета (дневная, ночная) для «Material You»; `null` до Android 12. */
fun dynamicWidgetSchemes(context: Context): Pair<ColorScheme, ColorScheme>? =
    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
        androidx.compose.material3.dynamicLightColorScheme(context) to
            androidx.compose.material3.dynamicDarkColorScheme(context)
    } else {
        null
    }
