package io.github.nahaichukplaton.blstats.core.designsystem.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable

/**
 * Тема приложения (тёмная). Палитра задаётся параметром и фиксированная (без Material You), чтобы цвета сложностей
 * одинаково читались на любом устройстве.
 */
@Composable
fun BlStatsTheme(
    palette: BlStatsPalette = SaberPalette,
    shapes: BlStatsShapes = SkewedShapes,
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(
        LocalExtendedColors provides BlStatsExtendedColors,
        LocalBlStatsPalette provides palette,
        LocalBlStatsShapes provides shapes,
    ) {
        MaterialTheme(
            colorScheme = palette.colorScheme,
            typography = BlStatsTypography,
            content = content,
        )
    }
}

/** Доступ к палитре, формам и цветам темы, которых нет в [MaterialTheme]. */
object BlStatsTheme {
    val palette: BlStatsPalette
        @Composable
        @ReadOnlyComposable
        get() = LocalBlStatsPalette.current

    val shapes: BlStatsShapes
        @Composable
        @ReadOnlyComposable
        get() = LocalBlStatsShapes.current

    val extendedColors: ExtendedColors
        @Composable
        @ReadOnlyComposable
        get() = LocalExtendedColors.current
}
