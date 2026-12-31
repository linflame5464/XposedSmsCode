package com.linflame.xposedsmscode.ui.theme

import android.os.Build
import com.linflame.xposedsmscode.core.constant.PrefConst

/** Apply device limits at read time so a restored backup keeps its original preferences. */
internal data class GlassSettings(val blur: Boolean, val floating: Boolean, val floatingBlur: Boolean) {
    companion object {
        fun read(sdk: Int, getBoolean: (String, Boolean) -> Boolean): GlassSettings {
            if (sdk < Build.VERSION_CODES.TIRAMISU) return GlassSettings(false, false, false)
            return GlassSettings(
                blur = getBoolean(PrefConst.KEY_ENABLE_BLUR, true),
                floating = getBoolean(PrefConst.KEY_FLOATING_BOTTOM_BAR, false),
                floatingBlur = getBoolean(PrefConst.KEY_FLOATING_BOTTOM_BAR_BLUR, false),
            )
        }
    }
}
