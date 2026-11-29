package com.agdesign.agphotolab

import android.graphics.Bitmap
import android.content.Context
import android.graphics.Color as AndroidColor
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.segmentation.Segmentation
import com.google.mlkit.vision.segmentation.selfie.SelfieSegmenterOptions
import java.util.concurrent.TimeUnit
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
    localSaturation: Float,
    selectionMask: FloatArray? = null,
    selectionWidth: Int = 0,
    selectionHeight: Int = 0,
    localContrast: Float = 1f,
    localTemperature: Float = 0f
): Bitmap {
    val manualMask = type in listOf("Pincel", "Linear", "Radial")
    if (manualMask && ((type == "Pincel" && points.isEmpty()) || (type != "Pincel" && (start == null || end == null)))) return source
    if (!manualMask && selectionMask == null) return source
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
            val mask = if (selectionMask != null && selectionWidth > 0 && selectionHeight > 0) {
                val mx = (x.toFloat() * selectionWidth / w).toInt().coerceIn(0, selectionWidth - 1)
                val my = (y.toFloat() * selectionHeight / h).toInt().coerceIn(0, selectionHeight - 1)
                selectionMask[my * selectionWidth + mx].coerceIn(0f, 1f)
            } else when (type) {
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
                val contrast = 1f + (localContrast.coerceIn(0f, 2f) - 1f) * mask
                val red = (gray + (oldR - gray) * sat) * gain
                val green = (gray + (oldG - gray) * sat) * gain
                val blue = (gray + (oldB - gray) * sat) * gain
                val nr = ((red - 127.5f) * contrast + 127.5f + localTemperature * 0.35f * mask).toInt().coerceIn(0,255)
                val ng = ((green - 127.5f) * contrast + 127.5f).toInt().coerceIn(0,255)
                val nb = ((blue - 127.5f) * contrast + 127.5f - localTemperature * 0.35f * mask).toInt().coerceIn(0,255)
                pixels[i] = (c and -0x1000000) or (nr shl 16) or (ng shl 8) or nb
            }
        }
    }
    return Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).also { it.setPixels(pixels, 0, w, 0, 0, w, h) }
}

/**
 * Person/background use on-device ML Kit. Sky is a blue-hue/position heuristic.
 * Depth selection is intentionally unavailable without an actual depth map.
 */
internal suspend fun createAutomaticSelectionMask(
    context: Context,
    source: Bitmap,
    type: String,
    targetHue: Float = 210f
): Pair<FloatArray, Pair<Int, Int>>? = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
    val maxSide = 900
    val scale = minOf(1f, maxSide.toFloat() / maxOf(source.width, source.height))
    val working = if (scale < 1f) Bitmap.createScaledBitmap(source,
        (source.width * scale).toInt().coerceAtLeast(1),
        (source.height * scale).toInt().coerceAtLeast(1), true) else source
    val width = working.width
    val height = working.height
    val pixels = IntArray(width * height)
    working.getPixels(pixels, 0, width, 0, 0, width, height)
    val mask = FloatArray(pixels.size)
    try {
        when (type) {
            "Selecionar assunto", "Selecionar fundo" -> {
                val options = SelfieSegmenterOptions.Builder().setDetectorMode(SelfieSegmenterOptions.SINGLE_IMAGE_MODE).build()
                val segmenter = Segmentation.getClient(options)
                try {
                    val result = Tasks.await(segmenter.process(InputImage.fromBitmap(working, 0)), 60, TimeUnit.SECONDS)
                    val mw = result.width
                    val mh = result.height
                    val buffer = result.buffer
                    buffer.rewind()
                    val confidence = FloatArray(mw * mh) { buffer.float.coerceIn(0f, 1f) }
                    for (y in 0 until height) for (x in 0 until width) {
                        val mx = (x.toFloat() * mw / width).toInt().coerceIn(0, mw - 1)
                        val my = (y.toFloat() * mh / height).toInt().coerceIn(0, mh - 1)
                        val person = ((confidence[my * mw + mx] - 0.22f) / 0.58f).coerceIn(0f, 1f)
                        mask[y * width + x] = if (type == "Selecionar assunto") person else 1f - person
                    }
                } finally { segmenter.close() }
            }
            "Selecionar céu" -> {
                for (y in 0 until height) for (x in 0 until width) {
                    val c = pixels[y * width + x]
                    val red = AndroidColor.red(c) / 255f
                    val green = AndroidColor.green(c) / 255f
                    val blue = AndroidColor.blue(c) / 255f
                    val mx = maxOf(red, green, blue); val mn = minOf(red, green, blue); val d = mx - mn
                    var hue = when {
                        d < 0.001f -> 0f
                        mx == red -> 60f * (((green - blue) / d) % 6f)
                        mx == green -> 60f * ((blue - red) / d + 2f)
                        else -> 60f * ((red - green) / d + 4f)
                    }
                    if (hue < 0f) hue += 360f
                    val blueBias = (blue - maxOf(red, green) + 0.22f).coerceIn(0f, 1f)
                    val hueScore = if (hue in 175f..255f) 1f else 0f
                    val upperBias = (1f - y.toFloat() / height * 0.72f).coerceIn(0f, 1f)
                    mask[y * width + x] = (blueBias * 0.55f + hueScore * 0.45f) * upperBias
                }
            }
            "Gama de cores" -> {
                for (i in pixels.indices) {
                    val c = pixels[i]
                    val rr = AndroidColor.red(c) / 255f; val gg = AndroidColor.green(c) / 255f; val bb = AndroidColor.blue(c) / 255f
                    val mx = maxOf(rr, gg, bb); val mn = minOf(rr, gg, bb); val d = mx - mn
                    var hue = when {
                        d < 0.001f -> 0f
                        mx == rr -> 60f * (((gg - bb) / d) % 6f)
                        mx == gg -> 60f * ((bb - rr) / d + 2f)
                        else -> 60f * ((rr - gg) / d + 4f)
                    }
                    if (hue < 0f) hue += 360f
                    val raw = kotlin.math.abs(hue - targetHue)
                    val dist = minOf(raw, 360f - raw)
                    mask[i] = (1f - dist / 48f).coerceIn(0f, 1f) * (d * 3.2f).coerceIn(0f, 1f)
                }
            }
            "Intervalo de luminosidade" -> {
                for (i in pixels.indices) {
                    val c = pixels[i]
                    val l = (0.213f * AndroidColor.red(c) + 0.715f * AndroidColor.green(c) + 0.072f * AndroidColor.blue(c)) / 255f
                    mask[i] = when {
                        l < 0.25f -> (1f - l / 0.25f).coerceIn(0f, 1f)
                        l > 0.72f -> ((l - 0.72f) / 0.28f).coerceIn(0f, 1f)
                        else -> 0f
                    }
                }
            }
            else -> return@withContext null
        }
        mask to (width to height)
    } finally {
        if (working !== source && !working.isRecycled) working.recycle()
    }
}
