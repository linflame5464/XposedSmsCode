package com.linflame.xposedsmscode.ui.theme

import androidx.compose.ui.graphics.Color
import com.materialkolor.dynamiccolor.ColorSpec.SpecVersion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class PaletteTest {
    @Test
    fun persistedStyleAndSpecCombinationsUseSupportedVersions() {
        for (version in SpecVersion.entries) {
            assertEquals(SpecVersion.SPEC_2026, version.effectiveFor(PaletteStyle.Cmf))
            assertEquals(SpecVersion.SPEC_2021, version.effectiveFor(PaletteStyle.Fidelity))
        }
        assertEquals(SpecVersion.SPEC_2025, SpecVersion.SPEC_2025.effectiveFor(PaletteStyle.TonalSpot))
        assertEquals(SpecVersion.SPEC_2021, SpecVersion.SPEC_2026.effectiveFor(PaletteStyle.Neutral))
    }

    @Test
    fun everyStyleRendersLightDarkAndPureBlackSwatches() {
        val seed = Color(0xFF3367D6)
        for (style in PaletteStyle.entries) {
            fun palette(dark: Boolean, black: Boolean = false) =
                computeColorButtonPalette(seed, dark, black, style, SpecVersion.SPEC_2025)

            val light = palette(false)
            val dark = palette(true)
            assertNotEquals(style.name, light.surfaceContainer, dark.surfaceContainer)
            assertNotEquals(style.name, light.primary, light.onPrimary)
            assertNotEquals(style.name, dark.primary, dark.onPrimary)
            assertEquals(style.name, dark.copy(surfaceContainer = Color.Black), palette(true, true))
        }
    }
}
