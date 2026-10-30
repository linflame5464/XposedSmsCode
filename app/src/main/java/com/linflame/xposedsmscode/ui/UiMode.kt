package com.linflame.xposedsmscode.ui

import androidx.compose.runtime.staticCompositionLocalOf

/** 与 KernelSU 相同的双界面风格。 */
enum class UiMode(val value: String) {
    Miuix("miuix"),
    Material("material");

    companion object {
        fun fromValue(value: String): UiMode = when (value) {
            Material.value, "material3" -> Material
            else -> Miuix
        }

        val DEFAULT_VALUE = Miuix.value
    }
}

val LocalUiMode = staticCompositionLocalOf { UiMode.Miuix }
