package io.github.nahaichukplaton.blstats.widget

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Test

class SizeHintSearchTest {
    /** Раскладка: что скрыто и стала ли она хуже. */
    private data class FakeLayout(val hidden: Set<String>, val worse: Boolean)

    private val options = listOf("A", "B", "C", "D")

    /** Конфиг в тесте — просто включённый параметр: `enable` отдаёт его, `layoutOf` строит по нему раскладку. */
    private fun search(
        alreadyOn: Set<String> = emptySet(),
        hiddenWhenOn: Set<String> = emptySet(),
        degradingWhenOn: Set<String> = emptySet(),
    ): Set<String> = fittingOptions(
        options = options,
        config = "",
        current = FakeLayout(emptySet(), worse = false),
        enable = { _, option -> option.takeIf { it !in alreadyOn } },
        layoutOf = { enabled ->
            FakeLayout(hidden = setOf(enabled).intersect(hiddenWhenOn), worse = enabled in degradingWhenOn)
        },
        isHidden = { layout, option -> option in layout.hidden },
        degrades = { after, _ -> after.worse },
    )

    @Test
    fun `option already on is not offered`() {
        assertFalse("A" in search(alreadyOn = setOf("A")))
    }

    @Test
    fun `option that would be hidden is not offered`() {
        assertFalse("B" in search(hiddenWhenOn = setOf("B")))
    }

    @Test
    fun `option that degrades the current layout is not offered`() {
        assertFalse("C" in search(degradingWhenOn = setOf("C")))
    }

    @Test
    fun `option that fits is offered`() {
        val result = search(
            alreadyOn = setOf("A"),
            hiddenWhenOn = setOf("B"),
            degradingWhenOn = setOf("C"),
        )

        assertEquals(setOf("D"), result)
    }
}
