package io.github.nahaichukplaton.blstats.feature.settings

import androidx.annotation.StringRes
import io.github.nahaichukplaton.blstats.core.data.repository.ButtonShapeChoice
import io.github.nahaichukplaton.blstats.core.data.repository.ThemeChoice

@StringRes
internal fun ThemeChoice.labelRes(): Int = when (this) {
    ThemeChoice.Saber -> R.string.settings_theme_saber
    ThemeChoice.Dusk -> R.string.settings_theme_dusk
    ThemeChoice.Toxic -> R.string.settings_theme_toxic
    ThemeChoice.Sakura -> R.string.settings_theme_sakura
}

@StringRes
internal fun ButtonShapeChoice.labelRes(): Int = when (this) {
    ButtonShapeChoice.Skewed -> R.string.settings_button_skewed
    ButtonShapeChoice.Rounded -> R.string.settings_button_rounded
    ButtonShapeChoice.Pill -> R.string.settings_button_pill
    ButtonShapeChoice.Chamfer -> R.string.settings_button_chamfer
}
