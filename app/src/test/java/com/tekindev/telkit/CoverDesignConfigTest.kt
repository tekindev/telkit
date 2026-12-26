package com.tekindev.telkit

import com.tekindev.telkit.domain.cover.CoverColorPresets
import com.tekindev.telkit.domain.cover.CoverDesignConfig
import com.tekindev.telkit.domain.cover.CoverEmblem
import com.tekindev.telkit.domain.cover.CoverFontStyle
import com.tekindev.telkit.domain.cover.CoverTemplate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CoverDesignConfigTest {

    @Test
    fun catalogs_haveExpectedCountsAndUniqueNames() {
        assertEquals(6, CoverTemplate.entries.size)
        assertEquals(12, CoverColorPresets.size)
        assertEquals(4, CoverFontStyle.entries.size)
        assertEquals(8, CoverEmblem.entries.size)

        val paletteNames = CoverColorPresets.map { it.name }
        assertEquals(12, paletteNames.distinct().size)
        CoverColorPresets.forEach { preset ->
            assertTrue(preset.name.isNotBlank())
            assertNotEquals(preset.backgroundTop, preset.textPrimary)
            assertNotEquals(preset.backgroundBottom, preset.textPrimary)
        }
    }

    @Test
    fun normalized_clampsBoundsAndProvidesDefaults() {
        val raw = CoverDesignConfig(
            title = "   ",
            subtitle = "  Alt  ",
            author = "",
            genreTag = "  Roman ",
            paletteIndex = 999,
            titleScale = 5.0f,
            scrimAlpha = -1.0f,
        )
        val normalized = raw.normalized()
        assertEquals("Adsız Kitap", normalized.title)
        assertEquals("Alt", normalized.subtitle)
        assertEquals("Yazar", normalized.author)
        assertEquals("Roman", normalized.genreTag)
        assertEquals(CoverColorPresets.lastIndex, normalized.paletteIndex)
        assertEquals(CoverDesignConfig.MAX_TITLE_SCALE, normalized.titleScale, 0.001f)
        assertEquals(CoverDesignConfig.MIN_SCRIM_ALPHA, normalized.scrimAlpha, 0.001f)
    }

    @Test
    fun activePalette_handlesNegativeIndexSafely() {
        val cfg = CoverDesignConfig(title = "Test", paletteIndex = -5)
        assertEquals(CoverColorPresets.first(), cfg.activePalette())
    }
}
