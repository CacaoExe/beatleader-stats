package io.github.nahaichukplaton.blstats.core.designsystem.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle

internal val BlStatsTypography = Typography()

/** Цифры одинаковой ширины: числа в списках и таблицах не «прыгают» по горизонтали. */
fun TextStyle.tabularNumbers(): TextStyle = copy(fontFeatureSettings = "tnum")
