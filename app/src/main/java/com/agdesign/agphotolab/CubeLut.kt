package com.agdesign.agphotolab

import android.graphics.Bitmap
import kotlin.math.pow

/** Parsed .cube 3D LUT with trilinear interpolation. */
data class CubeLut(
    val size: Int,
    val domainMin: FloatArray,
    val domainMax: FloatArray,
    val values: FloatArray,
    val title: String = "LUT importada"
) {
    fun apply(r: Float, g: Float, b: Float): FloatArray {
        fun coord(v: Float, channel: Int): Float =
            ((v.coerceIn(domainMin[channel], domainMax[channel]) - domainMin[channel]) /
                (domainMax[channel] - domainMin[channel]).coerceAtLeast(0.000001f)) * (size - 1)
        val xr = coord(r, 0); val yg = coord(g, 1); val zb = coord(b, 2)
        val x0 = xr.toInt().coerceIn(0, size - 1); val y0 = yg.toInt().coerceIn(0, size - 1); val z0 = zb.toInt().coerceIn(0, size - 1)
        val x1 = (x0 + 1).coerceAtMost(size - 1); val y1 = (y0 + 1).coerceAtMost(size - 1); val z1 = (z0 + 1).coerceAtMost(size - 1)
        val tx = xr - x0; val ty = yg - y0; val tz = zb - z0
        fun sample(x: Int, y: Int, z: Int, c: Int): Float = values[((z * size + y) * size + x) * 3 + c]
        return FloatArray(3) { c ->
            val c00 = sample(x0,y0,z0,c) * (1-tx) + sample(x1,y0,z0,c) * tx
            val c10 = sample(x0,y1,z0,c) * (1-tx) + sample(x1,y1,z0,c) * tx
            val c01 = sample(x0,y0,z1,c) * (1-tx) + sample(x1,y0,z1,c) * tx
            val c11 = sample(x0,y1,z1,c) * (1-tx) + sample(x1,y1,z1,c) * tx
            val c0 = c00 * (1-ty) + c10 * ty
            val c1 = c01 * (1-ty) + c11 * ty
            (c0 * (1-tz) + c1 * tz).coerceIn(0f, 1f)
        }
    }

    fun applyTo(bitmap: Bitmap): Bitmap {
        val out = bitmap.copy(Bitmap.Config.ARGB_8888, true)
        val pixels = IntArray(out.width * out.height)
        out.getPixels(pixels, 0, out.width, 0, 0, out.width, out.height)
        for (i in pixels.indices) {
            val p = pixels[i]
            val mapped = apply(((p shr 16) and 255) / 255f, ((p shr 8) and 255) / 255f, (p and 255) / 255f)
            pixels[i] = (p and -0x1000000) or
                ((mapped[0] * 255).toInt().coerceIn(0,255) shl 16) or
                ((mapped[1] * 255).toInt().coerceIn(0,255) shl 8) or
                (mapped[2] * 255).toInt().coerceIn(0,255)
        }
        out.setPixels(pixels, 0, out.width, 0, 0, out.width, out.height)
        return out
    }

    companion object {
        fun parse(text: String): CubeLut {
            var title = "LUT importada"
            var size = 0
            val min = floatArrayOf(0f, 0f, 0f)
            val max = floatArrayOf(1f, 1f, 1f)
            val data = ArrayList<Float>()
            text.lineSequence().forEach { raw ->
                val line = raw.substringBefore("#").trim()
                if (line.isEmpty()) return@forEach
                val parts = line.split(Regex("\\s+"))
                when (parts[0].uppercase()) {
                    "TITLE" -> title = line.substringAfter("TITLE").trim().trim('"')
                    "LUT_3D_SIZE" -> size = parts.getOrNull(1)?.toIntOrNull() ?: 0
                    "DOMAIN_MIN" -> for (i in 0..2) min[i] = parts.getOrNull(i+1)?.toFloatOrNull() ?: min[i]
                    "DOMAIN_MAX" -> for (i in 0..2) max[i] = parts.getOrNull(i+1)?.toFloatOrNull() ?: max[i]
                    else -> if (parts.size >= 3) {
                        val rgb = parts.take(3).mapNotNull { it.toFloatOrNull() }
                        if (rgb.size == 3) data.addAll(rgb)
                    }
                }
            }
            require(size in 2..65) { "Tamanho LUT 3D inválido (permitido: 2 a 65)." }
            require(data.size == size * size * size * 3) { "Arquivo .cube incompleto ou incompatível." }
            return CubeLut(size, min, max, data.toFloatArray(), title)
        }

        fun fromGrade(title: String, exposure: Float, contrast: Float, saturation: Float, temperature: Float, tint: Float, size: Int = 33): CubeLut {
            val values = FloatArray(size * size * size * 3)
            val gain = 2.0.pow(exposure.toDouble()).toFloat()
            var index = 0
            for (b in 0 until size) for (g in 0 until size) for (r in 0 until size) {
                val rr = grade(r.toFloat()/(size-1), g.toFloat()/(size-1), b.toFloat()/(size-1), gain, contrast, saturation, temperature, tint)
                values[index++] = rr[0]; values[index++] = rr[1]; values[index++] = rr[2]
            }
            return CubeLut(size, floatArrayOf(0f,0f,0f), floatArrayOf(1f,1f,1f), values, title)
        }

        private fun grade(r: Float, g: Float, b: Float, gain: Float, contrast: Float, saturation: Float, temperature: Float, tint: Float): FloatArray {
            val y = 0.213f*r + 0.715f*g + 0.072f*b
            val warm = temperature / 100f * 0.12f
            val green = tint / 100f * 0.08f
            return floatArrayOf(r,g,b).mapIndexed { i, v ->
                val channel = (y + (v-y)*saturation - 0.5f)*contrast + 0.5f
                (channel * gain + if (i == 0) warm else if (i == 1) green else -warm).coerceIn(0f,1f)
            }.toFloatArray()
        }

        fun toCube(lut: CubeLut): String = buildString {
            appendLine("TITLE " + 34.toChar() + lut.title.replace(34.toChar().toString(), "") + 34.toChar())
            appendLine("LUT_3D_SIZE " + lut.size)
            appendLine("DOMAIN_MIN 0.0 0.0 0.0")
            appendLine("DOMAIN_MAX 1.0 1.0 1.0")
            for (i in lut.values.indices step 3) appendLine(String.format(java.util.Locale.US, "%.7f %.7f %.7f", lut.values[i], lut.values[i+1], lut.values[i+2]))
        }
    }
}
