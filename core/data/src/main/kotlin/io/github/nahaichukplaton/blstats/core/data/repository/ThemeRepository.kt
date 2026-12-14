package io.github.nahaichukplaton.blstats.core.data.repository

import kotlinx.coroutines.flow.Flow

/** Цветовая тема, которую пользователь выбирает в настройках. */
enum class ThemeChoice { Saber, Dusk, Toxic, Sakura }

/** Форма кнопок, плиток и сегментов; хранится отдельно от цветов. */
enum class ButtonShapeChoice { Skewed, Rounded, Pill, Chamfer }

/** Оба выбора оформления одним значением. */
data class Appearance(val theme: ThemeChoice, val buttonShape: ButtonShapeChoice)

interface ThemeRepository {
    val appearance: Flow<Appearance>

    suspend fun setTheme(theme: ThemeChoice)

    suspend fun setButtonShape(shape: ButtonShapeChoice)
}
