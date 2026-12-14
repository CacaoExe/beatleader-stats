package io.github.nahaichukplaton.blstats.core.designsystem.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.graphics.Color

internal val SaberColorScheme = darkColorScheme(
    // Светлее неона сабель: PP и другие цифры цвета primary лежат на полупрозрачной плашке и должны давать 4.5:1.
    primary = Color(0xFFFF6666),
    onPrimary = Color(0xFF000000),
    primaryContainer = Color(0xFF5C0A0A),
    onPrimaryContainer = Color(0xFFFFDAD6),
    secondary = SaberBlue,
    onSecondary = Color(0xFF000000),
    secondaryContainer = Color(0xFF062A5C),
    onSecondaryContainer = Color(0xFFD3E4FF),
    tertiary = SaberPurple,
    onTertiary = Color(0xFF000000),
    tertiaryContainer = Color(0xFF3D1466),
    onTertiaryContainer = Color(0xFFEBDCFF),
    background = Color(0xFF000000),
    onBackground = Color(0xFFF2F2F5),
    surface = Color(0xFF000000),
    onSurface = Color(0xFFF2F2F5),
    surfaceVariant = Color(0xFF17171F),
    onSurfaceVariant = Color(0xFFB5B5C0),
    outline = Color(0xFF6E6E7A),
    outlineVariant = Color(0xFF2A2A33),
    surfaceContainerLowest = Color(0xFF000000),
    surfaceContainerLow = Color(0xFF0A0A0F),
    surfaceContainer = Color(0xFF101016),
    surfaceContainerHigh = Color(0xFF17171F),
    surfaceContainerHighest = Color(0xFF1F1F29),
)
