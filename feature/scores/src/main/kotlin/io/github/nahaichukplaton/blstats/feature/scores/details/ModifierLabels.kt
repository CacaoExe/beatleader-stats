package io.github.nahaichukplaton.blstats.feature.scores.details

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalResources
import io.github.nahaichukplaton.blstats.feature.scores.R

/** Полное название модификатора BeatLeader по коду; `null`, если код неизвестен. */
@StringRes
internal fun modifierLabelRes(code: String): Int? = when (code) {
    "DA" -> R.string.modifier_da
    "FS" -> R.string.modifier_fs
    "SS" -> R.string.modifier_ss
    "SF" -> R.string.modifier_sf
    "GN" -> R.string.modifier_gn
    "NA" -> R.string.modifier_na
    "NB" -> R.string.modifier_nb
    "NF" -> R.string.modifier_nf
    "NO" -> R.string.modifier_no
    "PM" -> R.string.modifier_pm
    "SC" -> R.string.modifier_sc
    "SA" -> R.string.modifier_sa
    else -> null
}

/** Названия модификаторов; неизвестный код остаётся как есть, пустой строки не бывает. */
internal fun modifierLabels(codes: List<String>, label: (Int) -> String): List<String> =
    codes.map { code -> modifierLabelRes(code)?.let(label) ?: code }

/** Полные названия модификаторов через запятую для экрана деталей. */
@Composable
internal fun modifierLabelsText(codes: List<String>): String {
    val resources = LocalResources.current
    return modifierLabels(codes) { resources.getString(it) }.joinToString(separator = ", ")
}
