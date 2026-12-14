package io.github.nahaichukplaton.blstats.core.testing.repository

import io.github.nahaichukplaton.blstats.core.data.repository.Appearance
import io.github.nahaichukplaton.blstats.core.data.repository.ButtonShapeChoice
import io.github.nahaichukplaton.blstats.core.data.repository.ThemeChoice
import io.github.nahaichukplaton.blstats.core.data.repository.ThemeRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

/** [ThemeRepository] в памяти. */
class FakeThemeRepository(
    initial: Appearance = Appearance(ThemeChoice.Saber, ButtonShapeChoice.Skewed),
) : ThemeRepository {
    private val current = MutableStateFlow(initial)

    override val appearance: Flow<Appearance> = current

    override suspend fun setTheme(theme: ThemeChoice) {
        current.value = current.value.copy(theme = theme)
    }

    override suspend fun setButtonShape(shape: ButtonShapeChoice) {
        current.value = current.value.copy(buttonShape = shape)
    }
}
