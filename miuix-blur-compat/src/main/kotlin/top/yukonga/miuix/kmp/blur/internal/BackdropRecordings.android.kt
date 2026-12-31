// Copyright 2026, compose-miuix-ui contributors
// SPDX-License-Identifier: Apache-2.0
// Adapted for XposedSmsCode: Android-only implementation of the common recording stack.
package top.yukonga.miuix.kmp.blur.internal

import androidx.compose.ui.graphics.layer.GraphicsLayer

private val recordings = ThreadLocal.withInitial { ArrayList<GraphicsLayer>() }

internal val activeBackdropRecordings: ArrayList<GraphicsLayer>
    get() = checkNotNull(recordings.get())
