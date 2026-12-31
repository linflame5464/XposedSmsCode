package com.linflame.xposedsmscode.ui.theme

import com.linflame.xposedsmscode.core.constant.PrefConst
import org.junit.Assert.assertEquals
import org.junit.Test

class GlassSettingsTest {
    @Test fun android8Through12LDisableEffectsEvenWithRestoredSettings() {
        for (sdk in 26..32) {
            val settings = GlassSettings.read(sdk) { _, _ -> true }
            assertEquals("API $sdk", GlassSettings(false, false, false), settings)
        }
    }

    @Test fun android13AndLaterPreserveFirstLaunchDefaults() {
        for (sdk in 33..37) {
            val settings = GlassSettings.read(sdk) { _, default -> default }
            assertEquals("API $sdk", GlassSettings(true, false, false), settings)
        }
    }

    @Test fun supportedDevicesKeepAllThreeSwitchesIndependent() {
        for (mask in 0..7) {
            val blur = mask and 1 != 0
            val floating = mask and 2 != 0
            val floatingBlur = mask and 4 != 0
            val prefs = mapOf(
                PrefConst.KEY_ENABLE_BLUR to blur,
                PrefConst.KEY_FLOATING_BOTTOM_BAR to floating,
                PrefConst.KEY_FLOATING_BOTTOM_BAR_BLUR to floatingBlur,
            )
            val settings = GlassSettings.read(33) { key, _ -> prefs.getValue(key) }
            assertEquals(GlassSettings(blur, floating, floatingBlur), settings)
        }
    }
}
