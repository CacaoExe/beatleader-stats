@file:Suppress("TooManyFunctions")

package io.github.nahaichukplaton.blstats.widget

import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.LocalAppWidgetOptions
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import io.github.nahaichukplaton.blstats.R
import kotlinx.coroutines.coroutineScope
import androidx.glance.color.ColorProvider as DayNightColorProvider

@EntryPoint
@InstallIn(SingletonComponent::class)
internal interface WidgetEntryPoint {
    fun loader(): WidgetModelLoader

    fun compareLoader(): CompareWidgetModelLoader
}

/**
 * Настраиваемый виджет профиля (см. [WidgetConfig]). Данные собирает [WidgetModelLoader], вёрстку решает
 * [widgetLayout] — тот же, что у превью в экране настройки. Нажатие ведёт туда, куда выбрал пользователь.
 */
class BlStatsWidget : GlanceAppWidget() {
    /** Настоящий размер виджета в `LocalSize`: какие строки помещаются, решает [widgetLayout], а не три вида. */
    override val sizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val entry = EntryPointAccessors.fromApplication(context.applicationContext, WidgetEntryPoint::class.java)
        val widgetId = GlanceAppWidgetManager(context).getAppWidgetId(id)
        val loader = entry.loader()
        // Поток моделей один на сессию и собирается вне композиции: `observe` внутри `provideContent` пересоздавался бы
        // при каждой перекомпоновке и зацикливал виджет. Пока сессия жива, `update()` не вызывает `provideGlance`
        // заново, поэтому модель, прочитанную один раз, обновляет только этот поток. Отмена сессии отменяет сбор.
        coroutineScope {
            val models = loader.models(this, widgetId)
            provideContent {
                val model by models.collectAsState()
                WidgetContent(model)
            }
        }
    }
}

/** Цвета текста: у «Material You» это пара «день/ночь», которую система выбирает сама. */
internal class GlanceColors(
    val text: ColorProvider,
    val muted: ColorProvider,
    val accent: ColorProvider,
    val up: ColorProvider,
    val down: ColorProvider,
)

internal fun glanceColors(day: WidgetColors, night: WidgetColors): GlanceColors {
    fun pick(select: (WidgetColors) -> androidx.compose.ui.graphics.Color): ColorProvider =
        if (select(day) == select(night)) {
            ColorProvider(select(day))
        } else {
            DayNightColorProvider(day = select(day), night = select(night))
        }
    return GlanceColors(pick { it.text }, pick { it.muted }, pick { it.accent }, pick { it.up }, pick { it.down })
}

/**
 * Фон корня. [backdrop] — битмап фона (градиент всегда, сплошная заливка только ниже Android 12, где `cornerRadius`
 * не работает), см. [backdropBitmap]; без него сплошной фон остаётся цветом.
 */
internal fun rootBackground(
    day: WidgetStyleSet,
    night: WidgetStyleSet,
    modifier: GlanceModifier,
    backdrop: Bitmap?,
): GlanceModifier {
    val dayBackdrop = day.backdrop
    val nightBackdrop = night.backdrop
    return when {
        backdrop != null -> modifier.background(ImageProvider(backdrop), ContentScale.FillBounds)
        dayBackdrop is WidgetBackdrop.Solid && nightBackdrop is WidgetBackdrop.Solid ->
            modifier.background(
                if (dayBackdrop.color == nightBackdrop.color) {
                    ColorProvider(dayBackdrop.color)
                } else {
                    DayNightColorProvider(day = dayBackdrop.color, night = nightBackdrop.color)
                },
            )
        else -> modifier
    }
}

/**
 * Битмап фона для корня: ниже Android 12 скругление запекается в него, и ему нужен настоящий размер виджета. При
 * `SizeMode.Exact` `LocalSize` и так он, но запас остался: опции приходят в `LocalAppWidgetOptions` и обновляются при
 * ресайзе. С Android 12 битмап от размера не зависит. [key] — то, от чего он пересчитывается (модель).
 */
@Composable
internal fun rememberWidgetBackdrop(day: WidgetStyleSet, cornerDp: Int, key: Any): Bitmap? {
    val context = LocalContext.current
    val size = LocalSize.current
    val options = LocalAppWidgetOptions.current
    val landscape = context.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    return remember(key, size, options, landscape) {
        val bake = cornersNeedBaking()
        val backdropSize = if (bake) actualWidgetSize(WidgetBounds.from(options), landscape, size) else size
        backdropBitmap(day.backdrop, cappedCornerDp(cornerDp, backdropSize), backdropSize, bake)
    }
}

@Composable
internal fun WidgetContent(model: WidgetModel) {
    val context = LocalContext.current
    val colors = glanceColors(model.day.colors, model.night.colors)
    val size = LocalSize.current
    val backdrop = rememberWidgetBackdrop(model.day, model.cornerDp, model)
    val profile = model.state as? WidgetState.Profile
    val fontScale = context.resources.configuration.fontScale
    val layout = widgetLayout(model.config, profile, size, fontScale)
    Column(
        modifier = rootBackground(model.day, model.night, GlanceModifier.fillMaxSize(), backdrop)
            .cornerRadius(cappedCornerDp(model.cornerDp, size).dp)
            .padding(layout.padding)
            .clickable(actionStartActivity(model.tap.intent(context))),
        horizontalAlignment = layout.alignment.glance(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        when (val state = model.state) {
            WidgetState.NoProfile -> Message(R.string.widget_pick_profile, colors, layout.textSizes)
            WidgetState.Loading -> Message(R.string.widget_loading, colors, layout.textSizes)
            is WidgetState.Profile -> when (layout.shape) {
                WidgetShape.Tiny -> TinyContent(state, layout, colors)
                WidgetShape.Strip -> StripContent(state, layout, colors, model, fontScale)
                WidgetShape.Regular -> ProfileContent(state, layout, colors, model, fontScale)
            }
        }
    }
}

/** Одна строка вместо содержимого: «выберите профиль», «загрузка». Общая для виджетов профиля и сравнения. */
@Composable
internal fun Message(textRes: Int, colors: GlanceColors, textSizes: WidgetTextSizes) {
    Text(
        text = LocalContext.current.getString(textRes),
        style = TextStyle(color = colors.text, fontSize = textSizes.body.sp),
    )
}

/** Аватар (если он есть и включён) и имя: начало строки в шапке и в полосе. */
@Composable
private fun AvatarAndName(state: WidgetState.Profile, layout: WidgetLayout, colors: GlanceColors, model: WidgetModel) {
    val avatar = model.images.avatar
    if (layout.showAvatar && avatar != null) {
        Image(ImageProvider(avatar), contentDescription = null, modifier = GlanceModifier.size(AVATAR_SIZE))
        Spacer(GlanceModifier.width(SMALL_GAP))
    }
    if (layout.showName) {
        Text(
            text = state.name,
            maxLines = 1,
            style = TextStyle(color = colors.accent, fontSize = layout.nameSp.sp, fontWeight = FontWeight.Bold),
        )
    }
}

/** Совсем маленький размер: только PP, крупно. */
@Composable
private fun TinyContent(state: WidgetState.Profile, layout: WidgetLayout, colors: GlanceColors) {
    val context = LocalContext.current
    val description = context.getString(R.string.widget_pp, state.pp)
    Text(
        text = if (layout.showPpUnit) description else layout.ppNumber(state.pp),
        maxLines = 1,
        modifier = GlanceModifier.semantics { contentDescription = description },
        style = TextStyle(color = colors.text, fontSize = layout.ppSp.sp, fontWeight = FontWeight.Bold),
    )
}

/** Широкий и низкий размер: аватар, имя, PP, ранг и (если есть место) недельное изменение в одной строке. */
@Composable
private fun StripContent(
    state: WidgetState.Profile,
    layout: WidgetLayout,
    colors: GlanceColors,
    model: WidgetModel,
    fontScale: Float,
) {
    Row(
        modifier = GlanceModifier.fillMaxWidth(),
        horizontalAlignment = layout.alignment.glance(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AvatarAndName(state, layout, colors, model)
        if (layout.showName) Spacer(GlanceModifier.width(SMALL_GAP))
        Value(LocalContext.current.getString(R.string.widget_pp, state.pp), layout, colors)
        if (layout.showRank) {
            Spacer(GlanceModifier.width(WIDGET_PADDING))
            Value(state.rank, layout, colors)
        }
        val parts = weeklyChangeParts(state, layout, fontScale)
        if (parts.isNotEmpty()) {
            Spacer(GlanceModifier.width(SMALL_GAP))
            WeeklyChange(parts, layout, colors)
        }
    }
}

@Composable
private fun ProfileContent(
    state: WidgetState.Profile,
    layout: WidgetLayout,
    colors: GlanceColors,
    model: WidgetModel,
    fontScale: Float,
) {
    if (layout.showHeader) Header(state, layout, colors, model)
    Values(state, layout, colors)
    WeeklyChange(weeklyChangeParts(state, layout, fontScale), layout, colors)
    if (layout.showExtras) Extras(state, layout, colors, model)
    if (layout.showUpdatedAt) Updated(state, layout, colors, model)
}

@Composable
private fun Header(state: WidgetState.Profile, layout: WidgetLayout, colors: GlanceColors, model: WidgetModel) {
    Row(
        modifier = GlanceModifier.fillMaxWidth(),
        horizontalAlignment = layout.alignment.glance(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AvatarAndName(state, layout, colors, model)
        if (layout.rankInHeader) {
            if (layout.showName) Spacer(GlanceModifier.width(SMALL_GAP))
            Text(
                text = state.rank,
                maxLines = 1,
                style = TextStyle(
                    color = colors.text,
                    fontSize = layout.nameSp.sp,
                    fontWeight = FontWeight.Bold,
                ),
            )
        }
        if (layout.showCountry) {
            Spacer(GlanceModifier.width(SMALL_GAP))
            Text(
                text = checkNotNull(state.country),
                maxLines = 1,
                style = TextStyle(color = colors.muted, fontSize = layout.textSizes.caption.sp),
            )
        }
    }
}

@Composable
private fun Values(state: WidgetState.Profile, layout: WidgetLayout, colors: GlanceColors) {
    val context = LocalContext.current
    if (!layout.showRank || layout.rankInHeader) {
        Value(context.getString(R.string.widget_pp, state.pp), layout, colors)
    } else if (layout.stacked) {
        Value(context.getString(R.string.widget_pp, state.pp), layout, colors)
        Value(state.rank, layout, colors)
    } else {
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            horizontalAlignment = layout.alignment.glance(),
            verticalAlignment = Alignment.Bottom,
        ) {
            Value(context.getString(R.string.widget_pp, state.pp), layout, colors)
            Spacer(GlanceModifier.width(WIDGET_PADDING))
            Value(state.rank, layout, colors)
        }
    }
}

@Composable
private fun Value(text: String, layout: WidgetLayout, colors: GlanceColors) {
    Text(
        text = text,
        maxLines = 1,
        style = TextStyle(color = colors.text, fontSize = layout.ppSp.sp, fontWeight = FontWeight.Bold),
    )
}

/** Недельные изменения одной строкой «+24.32 pp ▲12 this week»; что поместилось, решает `weeklyChangeParts`. */
@Composable
private fun WeeklyChange(parts: List<WidgetChangePart>, layout: WidgetLayout, colors: GlanceColors) {
    if (parts.isEmpty()) return
    val context = LocalContext.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        parts.forEachIndexed { index, part ->
            if (index > 0) Spacer(GlanceModifier.width(SMALL_GAP))
            val color = when (part) {
                is WidgetChangePart.Pp -> trendColor(part.change.trend, colors)
                is WidgetChangePart.Rank -> trendColor(part.trend, colors)
                WidgetChangePart.ThisWeek -> colors.muted
            }
            val description = changePartDescription(context, part)
            val modifier = if (description == null) {
                GlanceModifier
            } else {
                GlanceModifier.semantics { contentDescription = description }
            }
            Text(
                text = changePartText(context, part),
                maxLines = 1,
                modifier = modifier,
                style = TextStyle(color = color, fontSize = layout.textSizes.caption.sp),
            )
        }
    }
}

internal fun trendColor(trend: WidgetTrend, colors: GlanceColors) = when (trend) {
    WidgetTrend.Up -> colors.up
    WidgetTrend.Down -> colors.down
    WidgetTrend.Flat -> colors.muted
}

@Composable
private fun Extras(state: WidgetState.Profile, layout: WidgetLayout, colors: GlanceColors, model: WidgetModel) {
    Row(
        modifier = GlanceModifier.fillMaxWidth().padding(top = SMALL_GAP),
        horizontalAlignment = layout.alignment.glance(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val triangle = model.images.triangle
        if (layout.showSkillTriangle && triangle != null) {
            Image(ImageProvider(triangle), contentDescription = null, modifier = GlanceModifier.size(TRIANGLE_SIZE))
            Spacer(GlanceModifier.width(WIDGET_PADDING))
        }
        val cover = model.images.cover
        val score = state.lastScore
        if (layout.showLastScore && score != null && cover != null) {
            Image(ImageProvider(cover), contentDescription = null, modifier = GlanceModifier.size(COVER_SIZE))
            Spacer(GlanceModifier.width(SMALL_GAP))
            Column {
                Text(
                    text = score.song,
                    maxLines = 1,
                    style = TextStyle(
                        color = colors.text,
                        fontSize = layout.textSizes.caption.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                )
                val context = LocalContext.current
                Text(
                    text = listOfNotNull(
                        score.accuracy,
                        score.pp?.takeIf { layout.lastScorePp }?.let { context.getString(R.string.widget_pp, it) },
                    )
                        .joinToString(" · "),
                    maxLines = 1,
                    style = TextStyle(color = colors.muted, fontSize = layout.textSizes.caption.sp),
                )
            }
        }
    }
}

@Composable
private fun Updated(state: WidgetState.Profile, layout: WidgetLayout, colors: GlanceColors, model: WidgetModel) {
    val context = LocalContext.current
    // Внешняя строка только выравнивает; нажимается внутренняя («Updated · иконка»), иначе низ виджета
    // перестал бы открывать приложение. Вертикальный отступ 7 dp: строка около 32 dp высотой.
    Row(
        modifier = GlanceModifier.fillMaxWidth(),
        horizontalAlignment = layout.alignment.glance(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = GlanceModifier
                .padding(vertical = REFRESH_PADDING)
                .clickable(actionRunCallback<RefreshWidgetAction>()),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = updatedText(context, checkNotNull(state.updatedAt), model.now),
                maxLines = 1,
                style = TextStyle(color = colors.muted, fontSize = layout.textSizes.caption.sp),
            )
            Image(
                provider = ImageProvider(R.drawable.widget_ic_refresh),
                contentDescription = context.getString(R.string.widget_refresh),
                colorFilter = ColorFilter.tint(colors.muted),
                modifier = GlanceModifier.padding(start = SMALL_GAP).size(REFRESH_SIZE),
            )
        }
    }
}

private fun WidgetAlignment.glance(): Alignment.Horizontal = when (this) {
    WidgetAlignment.Start -> Alignment.Start
    WidgetAlignment.Center -> Alignment.CenterHorizontally
    WidgetAlignment.End -> Alignment.End
}
