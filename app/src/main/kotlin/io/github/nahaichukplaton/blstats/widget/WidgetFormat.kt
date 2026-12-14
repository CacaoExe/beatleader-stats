package io.github.nahaichukplaton.blstats.widget

import android.content.Context
import io.github.nahaichukplaton.blstats.R
import io.github.nahaichukplaton.blstats.core.designsystem.format.RelativeAge
import io.github.nahaichukplaton.blstats.core.designsystem.format.relativeAge
import java.time.Duration
import java.time.Instant
import io.github.nahaichukplaton.blstats.core.designsystem.R as DsR

/**
 * «Updated 5m ago» для виджета и превью. Единицы те же, что у скоров (`ds_time_*`); старше недели считаем в днях:
 * в виджете даты ни к чему.
 */
fun updatedText(context: Context, updatedAt: Instant, now: Instant): String {
    val age = when (val age = relativeAge(updatedAt, now)) {
        RelativeAge.JustNow -> context.getString(DsR.string.ds_time_just_now)
        is RelativeAge.Minutes -> context.getString(DsR.string.ds_time_minutes_ago, age.count)
        is RelativeAge.Hours -> context.getString(DsR.string.ds_time_hours_ago, age.count)
        is RelativeAge.Days -> context.getString(DsR.string.ds_time_days_ago, age.count)
        RelativeAge.Older -> context.getString(
            DsR.string.ds_time_days_ago,
            Duration.between(updatedAt, now).toDays().toInt(),
        )
    }
    return context.getString(R.string.widget_updated, age)
}

/** Текст части строки недельных изменений: «+24.32 pp», «▲12», «this week». */
fun changePartText(context: Context, part: WidgetChangePart): String = when (part) {
    is WidgetChangePart.Pp -> context.getString(R.string.widget_pp, part.change.text)
    is WidgetChangePart.Rank -> context.getString(
        when (part.trend) {
            WidgetTrend.Up -> R.string.widget_rank_up
            WidgetTrend.Down -> R.string.widget_rank_down
            WidgetTrend.Flat -> R.string.widget_rank_flat
        },
        part.amount,
    )
    WidgetChangePart.ThisWeek -> context.getString(R.string.widget_this_week)
}

/** Описание для TalkBack, если текст части сам не читается («▲12» читалось бы как название фигуры); иначе `null`. */
fun changePartDescription(context: Context, part: WidgetChangePart): String? = when (part) {
    is WidgetChangePart.Rank -> when (part.trend) {
        WidgetTrend.Up -> context.getString(R.string.widget_rank_up_description, part.amount)
        WidgetTrend.Down -> context.getString(R.string.widget_rank_down_description, part.amount)
        WidgetTrend.Flat -> context.getString(R.string.widget_rank_flat_description)
    }
    else -> null
}
