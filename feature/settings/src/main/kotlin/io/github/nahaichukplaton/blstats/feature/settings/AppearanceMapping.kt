package io.github.nahaichukplaton.blstats.feature.settings

import io.github.nahaichukplaton.blstats.core.data.repository.ButtonShapeChoice
import io.github.nahaichukplaton.blstats.core.data.repository.ThemeChoice
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsPalette
import io.github.nahaichukplaton.blstats.core.designsystem.theme.BlStatsShapes
import io.github.nahaichukplaton.blstats.core.designsystem.theme.ChamferShapes
import io.github.nahaichukplaton.blstats.core.designsystem.theme.DuskPalette
import io.github.nahaichukplaton.blstats.core.designsystem.theme.PillShapes
import io.github.nahaichukplaton.blstats.core.designsystem.theme.RoundedShapes
import io.github.nahaichukplaton.blstats.core.designsystem.theme.SaberPalette
import io.github.nahaichukplaton.blstats.core.designsystem.theme.SakuraPalette
import io.github.nahaichukplaton.blstats.core.designsystem.theme.SkewedShapes
import io.github.nahaichukplaton.blstats.core.designsystem.theme.ToxicPalette

/** Палитра для сохранённого выбора цветов. */
fun ThemeChoice.palette(): BlStatsPalette = when (this) {
    ThemeChoice.Saber -> SaberPalette
    ThemeChoice.Dusk -> DuskPalette
    ThemeChoice.Toxic -> ToxicPalette
    ThemeChoice.Sakura -> SakuraPalette
}

/** Формы для сохранённого выбора кнопок. */
fun ButtonShapeChoice.shapes(): BlStatsShapes = when (this) {
    ButtonShapeChoice.Skewed -> SkewedShapes
    ButtonShapeChoice.Rounded -> RoundedShapes
    ButtonShapeChoice.Pill -> PillShapes
    ButtonShapeChoice.Chamfer -> ChamferShapes
}
