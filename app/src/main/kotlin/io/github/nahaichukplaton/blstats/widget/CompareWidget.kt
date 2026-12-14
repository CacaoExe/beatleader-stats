@file:Suppress("TooManyFunctions")

package io.github.nahaichukplaton.blstats.widget

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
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
import dagger.hilt.android.EntryPointAccessors
import io.github.nahaichukplaton.blstats.R
import kotlinx.coroutines.coroutineScope

/**
 * Виджет «BeatLeader Compare»: закреплённая в «Сравнении» пара. Данные собирает [CompareWidgetModelLoader], вёрстку
 * решает [compareLayout] (тот же, что у превью в экране настройки). Нажатие ведёт туда, куда выбрал пользователь.
 * Кнопки обновления у него нет: проверку ставит расписание, смена пары и настройка.
 */
class CompareWidget : GlanceAppWidget() {
    /** Настоящий размер виджета в `LocalSize`: какие строки помещаются, решает [compareLayout]. */
    override val sizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val entry = EntryPointAccessors.fromApplication(context.applicationContext, WidgetEntryPoint::class.java)
        val widgetId = GlanceAppWidgetManager(context).getAppWidgetId(id)
        val loader = entry.compareLoader()
        // Поток моделей один на сессию (см. `BlStatsWidget`): `observe` внутри `provideContent` зациклил бы виджет.
        coroutineScope {
            val models = loader.models(this, widgetId)
            provideContent {
                val model by models.collectAsState()
                CompareContent(model)
            }
        }
    }
}

@Composable
internal fun CompareContent(model: CompareWidgetModel) {
    val context = LocalContext.current
    val colors = glanceColors(model.day.colors, model.night.colors)
    val size = LocalSize.current
    val backdrop = rememberWidgetBackdrop(model.day, model.cornerDp, model)
    val ready = model.state as? CompareWidgetState.Ready
    val fontScale = context.resources.configuration.fontScale
    val layout = compareLayout(model.config, ready, size, fontScale)
    Column(
        modifier = rootBackground(model.day, model.night, GlanceModifier.fillMaxSize(), backdrop)
            .cornerRadius(cappedCornerDp(model.cornerDp, size).dp)
            .padding(layout.padding)
            .clickable(actionStartActivity(model.tap.intent(context))),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        when (val state = model.state) {
            CompareWidgetState.NoPin -> Message(R.string.widget_compare_pin_prompt, colors, layout.textSizes)
            CompareWidgetState.Loading -> Message(R.string.widget_compare_loading, colors, layout.textSizes)
            is CompareWidgetState.Ready -> when (layout.shape) {
                CompareShape.Tiny -> TinyContent(state, layout, colors)
                CompareShape.Narrow -> NarrowContent(state, layout, colors)
                CompareShape.Strip -> StripContent(state, layout, colors)
                CompareShape.Regular -> RegularContent(state, layout, colors, model)
            }
        }
    }
}

@Composable
private fun Diff(
    ready: CompareWidgetState.Ready,
    layout: CompareLayout,
    colors: GlanceColors,
    modifier: GlanceModifier,
) {
    val context = LocalContext.current
    Text(
        text = compareDiffText(context, ready, layout),
        maxLines = 1,
        modifier = if (layout.diffPhrase) {
            modifier.semantics { contentDescription = compareDiffDescription(context, ready) }
        } else {
            modifier
        },
        style = TextStyle(
            color = trendColor(ready.ppDifference.trend, colors),
            fontSize = layout.diffSp.sp,
            fontWeight = FontWeight.Bold,
        ),
    )
}

@Composable
private fun Wins(ready: CompareWidgetState.Ready, colors: GlanceColors, sizeSp: Float) {
    Text(
        text = checkNotNull(ready.wins),
        maxLines = 1,
        style = TextStyle(color = colors.text, fontSize = sizeSp.sp, fontWeight = FontWeight.Bold),
    )
}

/** Самый маленький размер: разница крупно (нет её в настройке — счёт). */
@Composable
private fun TinyContent(ready: CompareWidgetState.Ready, layout: CompareLayout, colors: GlanceColors) {
    val description = LocalContext.current.getString(R.string.widget_pp, ready.ppDifference.text)
    if (layout.tinyWins) {
        Wins(ready, colors, layout.diffSp)
    } else if (layout.showPpDifference) {
        Diff(ready, layout, colors, GlanceModifier.semantics { contentDescription = description })
    }
}

/** 2x1: разница и счёт. */
@Composable
private fun NarrowContent(ready: CompareWidgetState.Ready, layout: CompareLayout, colors: GlanceColors) {
    if (layout.showPpDifference) Diff(ready, layout, colors, GlanceModifier)
    if (layout.showWins) Wins(ready, colors, layout.textSizes.body)
}

/** 3x1: имя, разница у лидера, счёт, имя в одной строке. */
@Composable
private fun StripContent(ready: CompareWidgetState.Ready, layout: CompareLayout, colors: GlanceColors) {
    val gap = GlanceModifier.width(SMALL_GAP)
    Row(
        modifier = GlanceModifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (layout.showNames) StripName(ready.a.name, layout, colors)
        if (layout.showPpDifference && ready.leader == CompareSide.A) {
            Spacer(gap)
            Diff(ready, layout, colors, GlanceModifier)
        }
        Spacer(GlanceModifier.defaultWeight())
        if (layout.showPpDifference && ready.leader == null) {
            Diff(ready, layout, colors, GlanceModifier)
            if (layout.showWins) Spacer(gap)
        }
        if (layout.showWins) Wins(ready, colors, layout.textSizes.body)
        Spacer(GlanceModifier.defaultWeight())
        if (layout.showPpDifference && ready.leader == CompareSide.B) {
            Diff(ready, layout, colors, GlanceModifier)
            Spacer(gap)
        }
        if (layout.showNames) StripName(ready.b.name, layout, colors)
    }
}

@Composable
private fun StripName(name: String, layout: CompareLayout, colors: GlanceColors) {
    Text(
        text = name,
        maxLines = 1,
        style = TextStyle(color = colors.accent, fontSize = layout.textSizes.body.sp, fontWeight = FontWeight.Bold),
    )
}

@Composable
private fun RegularContent(
    ready: CompareWidgetState.Ready,
    layout: CompareLayout,
    colors: GlanceColors,
    model: CompareWidgetModel,
) {
    Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        PlayerColumn(ready.a, model.images.avatarA, layout, colors, GlanceModifier.defaultWeight())
        Spacer(GlanceModifier.width(SMALL_GAP))
        PlayerColumn(ready.b, model.images.avatarB, layout, colors, GlanceModifier.defaultWeight())
    }
    if (layout.showPpDifference) {
        // Фраза «ahead / behind / Tied» всегда по центру: про меня, а не про колонку лидера.
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Diff(ready, layout, colors, GlanceModifier)
        }
    }
    if (layout.showWins) Wins(ready, colors, layout.textSizes.body)
    val score = ready.lastScore
    val cover = model.images.cover
    if (layout.showLastScore && score != null && cover != null) LastScore(score, cover, layout, colors)
    if (layout.showUpdatedAt) {
        Text(
            text = updatedText(LocalContext.current, checkNotNull(ready.updatedAt), model.now),
            maxLines = 1,
            modifier = GlanceModifier.padding(top = SMALL_GAP),
            style = TextStyle(color = colors.muted, fontSize = layout.textSizes.caption.sp),
        )
    }
}

@Composable
private fun PlayerColumn(
    player: ComparePlayer,
    avatar: Bitmap?,
    layout: CompareLayout,
    colors: GlanceColors,
    modifier: GlanceModifier,
) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        if (layout.showHeader) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (layout.showAvatars && avatar != null) {
                    Image(ImageProvider(avatar), contentDescription = null, modifier = GlanceModifier.size(AVATAR_SIZE))
                    if (layout.showNames) Spacer(GlanceModifier.width(SMALL_GAP))
                }
                if (layout.showNames) StripName(player.name, layout, colors)
            }
        }
        if (layout.showPp) {
            Text(
                text = LocalContext.current.getString(R.string.widget_pp, player.pp),
                maxLines = 1,
                style = TextStyle(color = colors.text, fontSize = layout.ppSp.sp, fontWeight = FontWeight.Bold),
            )
        }
        val weekly = player.weeklyPp
        if (layout.showWeekly) {
            // У одного игрока данных нет: пустая строка той же высоты держит ранги на одной линии.
            if (weekly != null) WeeklyPp(weekly, layout, colors) else WeeklyPlaceholder(layout)
        }
        if (layout.showRanks) {
            Text(
                text = player.rank,
                maxLines = 1,
                style = TextStyle(color = colors.muted, fontSize = layout.textSizes.caption.sp),
            )
        }
    }
}

/** Пустая строка высотой с недельное изменение (для игрока без него). */
@Composable
private fun WeeklyPlaceholder(layout: CompareLayout) {
    Text(text = " ", maxLines = 1, style = TextStyle(fontSize = layout.textSizes.caption.sp))
}

/** Недельное изменение PP игрока: «+60.10 pp this week», число цветом прироста, подпись приглушена. */
@Composable
private fun WeeklyPp(change: WidgetChange, layout: CompareLayout, colors: GlanceColors) {
    val context = LocalContext.current
    val size = layout.textSizes.caption.sp
    val description = context.getString(R.string.widget_compare_weekly_description, change.text)
    // Одна подпись для TalkBack на всю строку: число и «this week» отдельно не читаются.
    Row(
        modifier = GlanceModifier.semantics { contentDescription = description },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = changePartText(context, WidgetChangePart.Pp(change)),
            maxLines = 1,
            style = TextStyle(color = trendColor(change.trend, colors), fontSize = size),
        )
        if (layout.weeklyLabel) {
            Spacer(GlanceModifier.width(SMALL_GAP))
            Text(
                text = changePartText(context, WidgetChangePart.ThisWeek),
                maxLines = 1,
                style = TextStyle(color = colors.muted, fontSize = size),
            )
        }
    }
}

@Composable
private fun LastScore(
    score: CompareLastScore,
    cover: Bitmap,
    layout: CompareLayout,
    colors: GlanceColors,
) {
    val (line, diff) = compareScoreText(LocalContext.current, score, layout.scoreDetail)
    Row(
        modifier = GlanceModifier.fillMaxWidth().padding(top = SMALL_GAP),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Image(ImageProvider(cover), contentDescription = null, modifier = GlanceModifier.size(COVER_SIZE))
        Spacer(GlanceModifier.width(SMALL_GAP))
        Column {
            Text(
                text = layout.songText(score.song),
                maxLines = 1,
                style = TextStyle(
                    color = colors.text,
                    fontSize = layout.textSizes.caption.sp,
                    fontWeight = FontWeight.Bold,
                ),
            )
            Row {
                Text(
                    text = line,
                    maxLines = 1,
                    style = TextStyle(color = colors.muted, fontSize = layout.textSizes.caption.sp),
                )
                if (diff != null) {
                    val trend = (score.mine as? CompareMyScore.Played)?.diff?.trend ?: WidgetTrend.Flat
                    Spacer(GlanceModifier.width(SMALL_GAP))
                    Text(
                        text = diff,
                        maxLines = 1,
                        style = TextStyle(color = trendColor(trend, colors), fontSize = layout.textSizes.caption.sp),
                    )
                }
            }
        }
    }
}
