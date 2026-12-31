// Copyright 2026, compose-miuix-ui contributors
// SPDX-License-Identifier: Apache-2.0
// Modified for XposedSmsCode: isolate native effects from the API 26 fallback path.
package top.yukonga.miuix.kmp.blur.internal

import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.OffsetEffect
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.nativeCanvas
import top.yukonga.miuix.kmp.material.RuntimeShader
import top.yukonga.miuix.kmp.material.asAndroidRuntimeShader
import android.graphics.RenderEffect as NativeEffect

// Tile rejection is only an optimization. The four-argument overload starts at API 30.
internal fun Canvas.rejectsTile(bounds: Rect): Boolean =
    Build.VERSION.SDK_INT >= 30 && nativeCanvas.quickReject(bounds.left, bounds.top, bounds.right, bounds.bottom)

internal fun RenderEffect.withTileOrigin(x: Float, y: Float): RenderEffect =
    if (Build.VERSION.SDK_INT >= 33) Api33.tile(this, x, y) else this

internal fun RenderEffect?.chain(other: RenderEffect): RenderEffect =
    if (this != null && Build.VERSION.SDK_INT >= 33) Api33.chain(this, other) else other

// The common draw nodes already disable shaders below 33. Keep a non-native identity
// effect here too, so loading the adapter never requires a platform RenderEffect.
internal fun runtimeShaderEffect(runtimeShader: RuntimeShader, uniformShaderName: String): RenderEffect =
    if (Build.VERSION.SDK_INT >= 33) Api33.shader(runtimeShader, uniformShaderName) else OffsetEffect(0f, 0f)

internal fun RenderEffect.preserveInputBounds(width: Float, height: Float): RenderEffect = this

@RequiresApi(33)
private object Api33 {
    fun tile(input: RenderEffect, x: Float, y: Float): RenderEffect {
        val source = NativeEffect.createOffsetEffect(x, y)
        val effect = NativeEffect.createChainEffect(input.asAndroidRenderEffect(), source)
        return NativeEffect.createOffsetEffect(-x, -y, effect).asComposeRenderEffect()
    }

    fun chain(input: RenderEffect, other: RenderEffect): RenderEffect =
        NativeEffect.createChainEffect(other.asAndroidRenderEffect(), input.asAndroidRenderEffect()).asComposeRenderEffect()

    fun shader(shader: RuntimeShader, name: String): RenderEffect =
        NativeEffect.createRuntimeShaderEffect(shader.asAndroidRuntimeShader(), name).asComposeRenderEffect()
}
