package net.umnia.dualtube

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DisplayModeTest {
    private fun shown(mode: DisplayMode, flipped: Boolean, translated: Boolean): Pair<Boolean, Boolean> =
        linesToShow(mode, flipped, translated).let { it.original to it.translation }

    @Test
    fun showsWhatTheModeSays() {
        assertEquals(true to true, shown(DisplayMode.BOTH, false, true))
        assertEquals(true to false, shown(DisplayMode.ORIGINAL_ONLY, false, true))
        assertEquals(false to true, shown(DisplayMode.TRANSLATION_ONLY, false, true))
    }

    @Test
    fun alwaysShowsTheOriginalWhenThereIsNoTranslation() {
        DisplayMode.values().forEach { mode ->
            assertEquals(true to false, shown(mode, false, false))
            assertEquals(true to false, shown(mode, true, false))
        }
    }

    @Test
    fun theUpArrowSwapsAndSwapsBack() {
        assertEquals(true to false, shown(DisplayMode.BOTH, true, true))
        assertEquals(true to true, shown(DisplayMode.ORIGINAL_ONLY, true, true))
        // In translation only, the swap brings the original in, never leaves nothing.
        val swapped = shown(DisplayMode.TRANSLATION_ONLY, true, true)
        assertTrue(swapped.first)
        assertFalse(swapped.second)
    }
}
