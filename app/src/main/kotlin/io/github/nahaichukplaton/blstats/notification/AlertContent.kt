package io.github.nahaichukplaton.blstats.notification

import android.content.res.Resources
import io.github.nahaichukplaton.blstats.R
import io.github.nahaichukplaton.blstats.core.data.notification.NotificationAlert
import io.github.nahaichukplaton.blstats.core.data.notification.NotificationType
import io.github.nahaichukplaton.blstats.core.designsystem.format.formatAccuracy
import io.github.nahaichukplaton.blstats.core.designsystem.format.formatDecimal
import io.github.nahaichukplaton.blstats.core.model.Difficulty
import io.github.nahaichukplaton.blstats.core.model.Score
import java.util.Locale
import io.github.nahaichukplaton.blstats.core.designsystem.R as DsR

/** Заголовок и текст уведомления. */
internal data class AlertContent(val title: String, val text: String)

/**
 * Тексты уведомления: «Bizzy825 set 96.12% (612 pp) on Song [Expert+]»,
 * «Bizzy825 beat your score on Song [Expert+]: 95.40% vs 94.80%».
 */
internal fun NotificationAlert.content(resources: Resources, locale: Locale): AlertContent {
    val score = followed.score
    val name = followed.player.name
    val song = score.map.name
    val difficulty = resources.getString(score.difficulty.difficulty.labelRes())
    val accuracy = formatAccuracy(score.accuracy, locale)
    val pp = formatDecimal(score.pp, locale, fractionDigits = 0)
    return when (type) {
        NotificationType.NewScore -> AlertContent(
            title = resources.getString(DsR.string.ds_new_score),
            text = if (score.hasPp()) {
                resources.getString(R.string.notification_text_new_score_pp, name, accuracy, pp, song, difficulty)
            } else {
                resources.getString(R.string.notification_text_new_score, name, accuracy, song, difficulty)
            },
        )
        NotificationType.BeatenScore -> AlertContent(
            title = resources.getString(R.string.notification_title_beaten_score),
            text = resources.getString(
                R.string.notification_text_beaten_score,
                name,
                song,
                difficulty,
                accuracy,
                mine?.let { formatAccuracy(it.accuracy, locale) }.orEmpty(),
            ),
        )
        NotificationType.TopPpPlay -> AlertContent(
            title = resources.getString(R.string.notification_title_top_pp_play),
            text = resources.getString(R.string.notification_text_top_pp_play, name, accuracy, pp, song, difficulty),
        )
    }
}

private fun Score.hasPp(): Boolean = difficulty.ranked && pp > 0

private fun Difficulty.labelRes(): Int = when (this) {
    Difficulty.Easy -> R.string.notification_difficulty_easy
    Difficulty.Normal -> R.string.notification_difficulty_normal
    Difficulty.Hard -> R.string.notification_difficulty_hard
    Difficulty.Expert -> R.string.notification_difficulty_expert
    Difficulty.ExpertPlus -> R.string.notification_difficulty_expert_plus
}
