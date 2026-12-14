package io.github.nahaichukplaton.blstats.feature.settings

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.util.Locale

class FileSizeTest {
    @Test
    fun `small sizes are in bytes`() {
        assertEquals(FileSize(SizeUnit.Bytes, "0"), fileSize(0, Locale.ENGLISH))
        assertEquals(FileSize(SizeUnit.Bytes, "1023"), fileSize(1023, Locale.ENGLISH))
    }

    @Test
    fun `kilobytes are whole numbers`() {
        assertEquals(FileSize(SizeUnit.Kilobytes, "650"), fileSize(650 * 1024 + 300, Locale.ENGLISH))
    }

    @Test
    fun `megabytes keep one decimal in the locale's format`() {
        val bytes = 1_782_579L // 1,7 МБ
        assertEquals(FileSize(SizeUnit.Megabytes, "1.7"), fileSize(bytes, Locale.ENGLISH))
        assertEquals(FileSize(SizeUnit.Megabytes, "1,7"), fileSize(bytes, Locale.forLanguageTag("ru")))
    }
}
