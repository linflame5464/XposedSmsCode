package com.linflame.xposedsmscode.ui.compose

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import androidx.compose.ui.graphics.asComposeRenderEffect
import top.yukonga.miuix.kmp.blur.BackdropEffectScope

// Lens refraction samples the actual scrolling content. Edge dispersion and
// directional highlights remain visible without an opaque surface hiding them.
internal const val GLASS_LENS_SHADER = """
uniform shader content;
uniform float2 dimensions;
uniform float radius;
uniform float refraction;
uniform float dispersion;
uniform float highlight;
half4 main(float2 position) {
    float2 halfSize = dimensions * 0.5;
    float r = min(radius, min(halfSize.x, halfSize.y));
    float2 p = position - halfSize;
    float2 q = abs(p) - halfSize + r;
    float2 outside = max(q, 0.0);
    float distance = length(outside) + min(max(q.x, q.y), 0.0) - r;
    float2 n = q.x > q.y ? float2(sign(p.x), 0.0) : float2(0.0, sign(p.y));
    if (length(outside) > 0.001) n = normalize(outside) * sign(p);
    float rim = 1.0 - smoothstep(0.0, r * 0.75, max(-distance, 0.0));
    float2 offset = n * refraction * rim * rim;
    float2 uv = position - offset;
    half4 center = content.eval(uv);
    half red = content.eval(uv - offset * dispersion).r;
    half blue = content.eval(uv + offset * dispersion).b;
    float light = pow(rim, 6.0) * highlight * (0.04 + 0.16 * max(0.0, dot(n, normalize(float2(-0.4, -1.0)))));
    return half4(half3(red, center.g, blue) + half3(light), center.a);
}
"""

internal fun BackdropEffectScope.glassLens(
    shader: RuntimeShader,
    radius: Float,
    refraction: Float,
    dispersion: Float = 0.05f,
    highlight: Float = 0.8f
) {
    shader.setFloatUniform("dimensions", size.width, size.height)
    shader.setFloatUniform("radius", radius)
    shader.setFloatUniform("refraction", refraction)
    shader.setFloatUniform("dispersion", dispersion)
    shader.setFloatUniform("highlight", highlight)
    val lens = RenderEffect.createRuntimeShaderEffect(shader, "content")
    renderEffect = renderEffect?.let { RenderEffect.createChainEffect(lens, it.asAndroidRenderEffect()) }
        ?.asComposeRenderEffect() ?: lens.asComposeRenderEffect()
}
