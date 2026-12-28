package de.mm20.launcher2.ui.camera

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader
import androidx.annotation.RequiresApi

@RequiresApi(33)
internal fun cameraLutPreview(lut: CameraColorLut): RenderEffect {
    val size = lut.size
    val colors = IntArray(size * size * size) { index ->
        val r = index % size
        val g = index / size % size
        val b = index / size / size
        lut.gridColor(r, g, b)
    }
    val atlas = Bitmap.createBitmap(colors, size * size, size, Bitmap.Config.ARGB_8888)
    val shader = RuntimeShader("""
        uniform shader content;
        uniform shader atlas;
        uniform float size;
        half3 plane(float2 rg, float b) {
            float2 lo = floor(rg);
            float2 hi = min(lo + 1.0, float2(size - 1.0));
            float2 f = fract(rg);
            half3 a = atlas.eval(float2(lo.x + size * lo.y, b) + 0.5).rgb;
            half3 c = atlas.eval(float2(hi.x + size * lo.y, b) + 0.5).rgb;
            half3 d = atlas.eval(float2(lo.x + size * hi.y, b) + 0.5).rgb;
            half3 e = atlas.eval(float2(hi.x + size * hi.y, b) + 0.5).rgb;
            return mix(mix(a, c, f.x), mix(d, e, f.x), f.y);
        }
        half4 main(float2 p) {
            half4 src = content.eval(p);
            float3 rgb = clamp(src.rgb / max(src.a, 0.0001), 0.0, 1.0) * (size - 1.0);
            float b = floor(rgb.b);
            return half4(mix(plane(rgb.rg, b), plane(rgb.rg, min(b + 1.0, size - 1.0)), fract(rgb.b)) * src.a, src.a);
        }
    """.trimIndent())
    shader.setFloatUniform("size", size.toFloat())
    shader.setInputBuffer("atlas", BitmapShader(atlas, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP))
    return RenderEffect.createRuntimeShaderEffect(shader, "content")
}
