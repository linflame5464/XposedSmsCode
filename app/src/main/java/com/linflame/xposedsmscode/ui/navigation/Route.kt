package com.linflame.xposedsmscode.ui.navigation

import android.os.Parcelable
import kotlinx.parcelize.Parcelize
import kotlinx.serialization.Serializable
import top.yukonga.miuix.kmp.nav.core.NavKey

@Serializable
sealed interface Route : NavKey, Parcelable {
    @Parcelize @Serializable data object Main : Route
    @Parcelize @Serializable data object Notifications : Route
    @Parcelize @Serializable data object Theme : Route
    @Parcelize @Serializable data object Rules : Route
    @Parcelize @Serializable data object Records : Route
    @Parcelize @Serializable data object RecordCleanup : Route
    @Parcelize @Serializable data object AppBlock : Route
    @Parcelize @Serializable data object SimCards : Route
    @Parcelize @Serializable data object WebDav : Route
    @Parcelize @Serializable data object Sponsor : Route
    @Parcelize @Serializable data object About : Route
}
