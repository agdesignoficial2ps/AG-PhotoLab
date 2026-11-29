package com.agdesign.agphotolab

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

@Composable
fun LocalMaskOverlay(
    type: String,
    points: List<Offset>,
    start: Offset?,
    end: Offset?,
    brushRadius: Float,
    onBrushPoint: (Offset) -> Unit,
    onShapeStart: (Offset) -> Unit,
    onShapeEnd: (Offset) -> Unit
) {
    Canvas(
        Modifier.fillMaxSize().pointerInput(type, brushRadius) {
            detectDragGestures(
                onDragStart = { p ->
                    val n = Offset((p.x / size.width).coerceIn(0f, 1f), (p.y / size.height).coerceIn(0f, 1f))
                    if (type == "Pincel") onBrushPoint(n) else onShapeStart(n)
                },
                onDrag = { change, _ ->
                    val n = Offset((change.position.x / size.width).coerceIn(0f, 1f), (change.position.y / size.height).coerceIn(0f, 1f))
                    if (type == "Pincel") onBrushPoint(n) else onShapeEnd(n)
                    change.consume()
                }
            )
        }
    ) {
        val w = size.width
        val h = size.height
        if (type == "Pincel") {
            points.forEach { p ->
                drawCircle(Color(0x995EF0A5), brushRadius * min(w, h), Offset(p.x * w, p.y * h))
            }
        } else if (start != null && end != null) {
            val a = Offset(start.x * w, start.y * h)
            val b = Offset(end.x * w, end.y * h)
            if (type == "Radial") {
                val rx = max(12f, kotlin.math.abs(b.x - a.x))
                val ry = max(12f, kotlin.math.abs(b.y - a.y))
                drawOval(Color(0x665EF0A5), topLeft = Offset(a.x - rx, a.y - ry), size = androidx.compose.ui.geometry.Size(rx * 2, ry * 2), style = Stroke(width = 3f))
            } else {
                drawLine(Color(0xCC5EF0A5), a, b, strokeWidth = 3f)
                val dx = b.x - a.x
                val dy = b.y - a.y
                val len = max(1f, sqrt(dx * dx + dy * dy))
                val nx = -dy / len * min(w, h)
                val ny = dx / len * min(w, h)
                drawLine(Color(0x995EF0A5), Offset(a.x - nx, a.y - ny), Offset(a.x + nx, a.y + ny), strokeWidth = 2f)
                drawLine(Color(0x995EF0A5), Offset(b.x - nx, b.y - ny), Offset(b.x + nx, b.y + ny), strokeWidth = 2f)
            }
        }
    }
}

fun applyLocalMask(
    source: Bitmap,
    type: String,
    points: List<Offset>,
    start: Offset?,
    end: Offset?,
    brushRadius: Float,
    localExposure: Float,
    localSaturation: Float
): Bitmap {
    if (type !in listOf("Pincel", "Linear", "Radial") || (type == "Pincel" && points.isEmpty()) ||
        (type != "Pincel" && (start == null || end == null))) return source
    val w = source.width
    val h = source.height
    val pixels = IntArray(w * h)
    source.getPixels(pixels, 0, w, 0, 0, w, h)
    val exposure = Math.pow(2.0, localExposure.toDouble()).toFloat()
    val radius = brushRadius.coerceIn(0.005f, 0.15f)
    val a = start ?: Offset.Zero
    val b = end ?: Offset.Zero
    val dx = b.x - a.x
    val dy = b.y - a.y
    val len2 = max(0.000001f, dx * dx + dy * dy)
    val rx = max(0.01f, kotlin.math.abs(dx))
    val ry = max(0.01f, kotlin.math.abs(dy))
    for (y in 0 until h) {
        val ny = y.toFloat() / max(1, h - 1)
        for (x in 0 until w) {
            val nx = x.toFloat() / max(1, w - 1)
            val mask = when (type) {
                "Pincel" -> {
                    var d = Float.MAX_VALUE
                    for (p in points) d = min(d, sqrt((nx-p.x)*(nx-p.x) + (ny-p.y)*(ny-p.y)))
                    (1f - (d / radius)).coerceIn(0f, 1f)
                }
                "Radial" -> {
                    val cx = (a.x + b.x) / 2f
                    val cy = (a.y + b.y) / 2f
                    val dist = sqrt(((nx-cx)/rx)*((nx-cx)/rx) + ((ny-cy)/ry)*((ny-cy)/ry))
                    (1f - ((dist - 0.72f) / 0.28f)).coerceIn(0f, 1f)
                }
                else -> {
                    val projection = (((nx-a.x)*dx + (ny-a.y)*dy) / len2).coerceIn(0f, 1f)
                    1f - (projection * projection * (3f - 2f * projection))
                }
            }
            if (mask > 0f) {
                val i = y * w + x
                val c = pixels[i]
                val oldR = (c shr 16) and 255
                val oldG = (c shr 8) and 255
                val oldB = c and 255
                val gray = 0.213f * oldR + 0.715f * oldG + 0.072f * oldB
                val sat = 1f + (localSaturation - 1f) * mask
                val gain = 1f + (exposure - 1f) * mask
                val nr = ((gray + (oldR - gray) * sat) * gain).toInt().coerceIn(0,255)
                val ng = ((gray + (oldG - gray) * sat) * gain).toInt().coerceIn(0,255)
                val nb = ((gray + (oldB - gray) * sat) * gain).toInt().coerceIn(0,255)
                pixels[i] = (c and -0x1000000) or (nr shl 16) or (ng shl 8) or nb
            }
        }
    }
    return Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).also { it.setPixels(pixels, 0, w, 0, 0, w, h) }
}
