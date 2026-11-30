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

fun createMaskOverlayBitmap(mask: FloatArray, width: Int, height: Int): Bitmap {
    require(width > 0 && height > 0 && mask.size >= width * height)
    val pixels = IntArray(width * height) { index ->
        val alpha = (mask[index].coerceIn(0f, 1f) * 150f).toInt()
        if (alpha <= 3) AndroidColor.TRANSPARENT else AndroidColor.argb(alpha, 92, 240, 165)
    }
    return Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also {
        it.setPixels(pixels, 0, width, 0, 0, width, height)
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
    localTemperature: Float = 0f,
    localTint: Float = 0f,
    localHue: Float = 0f,
    localHighlights: Float = 0f,
    localShadows: Float = 0f,
    localWhites: Float = 0f,
    localBlacks: Float = 0f,
    localTexture: Float = 0f,
    localClarity: Float = 0f,
    localDehaze: Float = 0f,
    localSharpening: Float = 0f,
    localNoise: Float = 0f,
    localMoire: Float = 0f,
    localFringe: Float = 0f
): Bitmap {
    val manualMask = type in listOf("Pincel", "Linear", "Radial")
    if (manualMask && ((type == "Pincel" && points.isEmpty()) || (type != "Pincel" && (start == null || end == null)))) return source
    if (!manualMask && selectionMask == null) return source
    val w = source.width
    val h = source.height
    val input = IntArray(w * h)
    source.getPixels(input, 0, w, 0, 0, w, h)
    val pixels = input.copyOf()
    val exposure = Math.pow(2.0, localExposure.toDouble()).toFloat()
    val radius = brushRadius.coerceIn(0.005f, 0.15f)
    val a = start ?: Offset.Zero
    val b = end ?: Offset.Zero
    val dx = b.x - a.x
    val dy = b.y - a.y
    val len2 = max(0.000001f, dx * dx + dy * dy)
    val rx = max(0.01f, kotlin.math.abs(dx))
    val ry = max(0.01f, kotlin.math.abs(dy))
    val sharp = localSharpening.coerceIn(0f, 100f) / 100f
    val denoise = localNoise.coerceIn(0f, 100f) / 100f
    val texture = localTexture.coerceIn(-100f, 100f) / 100f
    val clarity = localClarity.coerceIn(-100f, 100f) / 100f
    val dehaze = localDehaze.coerceIn(-100f, 100f) / 100f
    val moire = localMoire.coerceIn(0f, 100f) / 100f
    val fringe = localFringe.coerceIn(0f, 100f) / 100f
    val hsv = FloatArray(3)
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
                val c = input[i]
                val oldR = ((c shr 16) and 255).toFloat()
                val oldG = ((c shr 8) and 255).toFloat()
                val oldB = (c and 255).toFloat()
                val gray = 0.213f * oldR + 0.715f * oldG + 0.072f * oldB
                var blurR = 0f; var blurG = 0f; var blurB = 0f; var count = 0
                for (oy in -1..1) for (ox in -1..1) {
                    val p = input[(y + oy).coerceIn(0, h - 1) * w + (x + ox).coerceIn(0, w - 1)]
                    blurR += ((p shr 16) and 255); blurG += ((p shr 8) and 255); blurB += (p and 255); count++
                }
                blurR /= count; blurG /= count; blurB /= count
                val detailGain = 1f + (sharp * 1.35f + texture * 0.45f + clarity * 0.55f) * mask
                val denoiseBlend = (denoise * 0.72f + moire * 0.28f) * mask
                var r = oldR + (oldR - blurR) * (detailGain - 1f)
                var g = oldG + (oldG - blurG) * (detailGain - 1f)
                var bl = oldB + (oldB - blurB) * (detailGain - 1f)
                r = r * (1f - denoiseBlend) + blurR * denoiseBlend
                g = g * (1f - denoiseBlend) + blurG * denoiseBlend
                bl = bl * (1f - denoiseBlend) + blurB * denoiseBlend
                val lum = (0.213f * r + 0.715f * g + 0.072f * bl) / 255f
                val shadowWeight = ((0.55f - lum) / 0.55f).coerceIn(0f, 1f)
                val highlightWeight = ((lum - 0.45f) / 0.55f).coerceIn(0f, 1f)
                val whiteWeight = ((lum - 0.72f) / 0.28f).coerceIn(0f, 1f)
                val blackWeight = ((0.28f - lum) / 0.28f).coerceIn(0f, 1f)
                val gain = 1f + (exposure - 1f) * mask
                val contrast = 1f + (localContrast.coerceIn(0f, 2f) - 1f) * mask
                val tonalOffset = (localShadows * shadowWeight * 0.42f +
                    localHighlights * highlightWeight * 0.38f +
                    localWhites * whiteWeight * 0.30f +
                    localBlacks * blackWeight * 0.30f) * mask
                val sat = 1f + (localSaturation - 1f) * mask
                r = ((gray + (r - gray) * sat) * gain - 127.5f) * contrast + 127.5f + tonalOffset + (localTemperature * 0.35f + localTint * 0.18f) * mask
                g = ((gray + (g - gray) * sat) * gain - 127.5f) * contrast + 127.5f + tonalOffset - localTint * 0.12f * mask
                bl = ((gray + (bl - gray) * sat) * gain - 127.5f) * contrast + 127.5f + tonalOffset - (localTemperature * 0.35f + localTint * 0.18f) * mask
                val dehazeFactor = 1f + dehaze * 0.55f * mask
                r = (r - 127.5f) * dehazeFactor + 127.5f
                g = (g - 127.5f) * dehazeFactor + 127.5f
                bl = (bl - 127.5f) * dehazeFactor + 127.5f
                if (localHue != 0f || fringe > 0f) {
                    val tempColor = AndroidColor.rgb(r.toInt().coerceIn(0,255), g.toInt().coerceIn(0,255), bl.toInt().coerceIn(0,255))
                    AndroidColor.colorToHSV(tempColor, hsv)
                    hsv[0] = (hsv[0] + localHue * mask + 360f) % 360f
                    if (fringe > 0f) hsv[1] *= 1f - fringe * mask * 0.28f
                    val converted = AndroidColor.HSVToColor(hsv)
                    r = AndroidColor.red(converted).toFloat()
                    g = AndroidColor.green(converted).toFloat()
                    bl = AndroidColor.blue(converted).toFloat()
                }
                pixels[i] = (c and -0x1000000) or
                    (r.toInt().coerceIn(0,255) shl 16) or
                    (g.toInt().coerceIn(0,255) shl 8) or
                    bl.toInt().coerceIn(0,255)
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
