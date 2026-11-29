package com.agdesign.agphotolab

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.segmentation.Segmentation
import com.google.mlkit.vision.segmentation.selfie.SelfieSegmenterOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

/**
 * Real on-device person segmentation. The bundled ML Kit model identifies people,
 * not arbitrary objects or sky regions.
 */
internal suspend fun applyPersonSegmentationEffect(
    context: Context,
    source: Bitmap,
    effectName: String,
    strength: Float
): Bitmap = withContext(Dispatchers.IO) {
    require(source.width >= 256 && source.height >= 256) {
        "A foto precisa ter pelo menos 256 × 256 pixels."
    }
    val maxSide = 1200
    val scale = minOf(1f, maxSide.toFloat() / maxOf(source.width, source.height))
    val inputBitmap = if (scale < 1f) {
        Bitmap.createScaledBitmap(
            source,
            (source.width * scale).toInt().coerceAtLeast(256),
            (source.height * scale).toInt().coerceAtLeast(256),
            true
        )
    } else source

    val options = SelfieSegmenterOptions.Builder()
        .setDetectorMode(SelfieSegmenterOptions.SINGLE_IMAGE_MODE)
        .build()
    val segmenter = Segmentation.getClient(options)
    try {
        val image = InputImage.fromBitmap(inputBitmap, 0)
        val mask = Tasks.await(segmenter.process(image), 60, TimeUnit.SECONDS)
        val maskWidth = mask.width
        val maskHeight = mask.height
        val buffer = mask.buffer
        buffer.rewind()
        val confidence = FloatArray(maskWidth * maskHeight)
        for (i in confidence.indices) confidence[i] = buffer.float.coerceIn(0f, 1f)

        val width = inputBitmap.width
        val height = inputBitmap.height
        val original = IntArray(width * height)
        inputBitmap.getPixels(original, 0, width, 0, 0, width, height)

        val isRemove = effectName.contains("remover fundo", true)
        val isBlur = effectName.contains("desfoque de fundo", true)
        val isReplace = effectName.contains("trocar fundo", true)
        val output = IntArray(original.size)
        val blurred = if (isBlur) boxBlur(original, width, height, 7) else null
        val amount = strength.coerceIn(0f, 1f)

        for (y in 0 until height) {
            val my = (y.toFloat() * maskHeight / height).toInt().coerceIn(0, maskHeight - 1)
            for (x in 0 until width) {
                val mx = (x.toFloat() * maskWidth / width).toInt().coerceIn(0, maskWidth - 1)
                val i = y * width + x
                val person = confidence[my * maskWidth + mx]
                val alpha = ((person - 0.35f) / 0.45f).coerceIn(0f, 1f)
                output[i] = when {
                    isRemove -> {
                        val a = (alpha * 255f).toInt()
                        (a shl 24) or (original[i] and 0x00FFFFFF)
                    }
                    isBlur -> blend(original[i], blurred!![i], alpha * amount)
                    isReplace -> {
                        val t = y.toFloat() / height.coerceAtLeast(1)
                        val backdrop = Color.rgb((42 + 24 * t).toInt(), (105 + 55 * t).toInt(), (170 + 45 * t).toInt())
                        blend(original[i], backdrop, (1f - alpha) * amount)
                    }
                    else -> original[i]
                }
            }
        }
        val result = Bitmap.createBitmap(width, height, if (isRemove) Bitmap.Config.ARGB_8888 else Bitmap.Config.ARGB_8888)
        result.setPixels(output, 0, width, 0, 0, width, height)
        result
    } finally {
        segmenter.close()
        if (inputBitmap !== source && !inputBitmap.isRecycled) inputBitmap.recycle()
    }
}

private fun blend(foreground: Int, background: Int, backgroundAmount: Float): Int {
    val t = backgroundAmount.coerceIn(0f, 1f)
    val a = Color.alpha(foreground)
    val r = (Color.red(foreground) * (1f - t) + Color.red(background) * t).toInt()
    val g = (Color.green(foreground) * (1f - t) + Color.green(background) * t).toInt()
    val b = (Color.blue(foreground) * (1f - t) + Color.blue(background) * t).toInt()
    return Color.argb(a, r, g, b)
}

private fun boxBlur(input: IntArray, width: Int, height: Int, radius: Int): IntArray {
    val horizontal = IntArray(input.size)
    val output = IntArray(input.size)
    for (y in 0 until height) {
        var sr = 0L; var sg = 0L; var sb = 0L; var count = 0
        for (x in -radius..radius) {
            val c = input[y * width + x.coerceIn(0, width - 1)]
            sr += Color.red(c); sg += Color.green(c); sb += Color.blue(c); count++
        }
        for (x in 0 until width) {
            horizontal[y * width + x] = Color.rgb((sr / count).toInt(), (sg / count).toInt(), (sb / count).toInt())
            val removeX = (x - radius).coerceIn(0, width - 1)
            val addX = (x + radius + 1).coerceIn(0, width - 1)
            val remove = input[y * width + removeX]
            val add = input[y * width + addX]
            sr += Color.red(add) - Color.red(remove)
            sg += Color.green(add) - Color.green(remove)
            sb += Color.blue(add) - Color.blue(remove)
        }
    }
    for (x in 0 until width) {
        var sr = 0L; var sg = 0L; var sb = 0L; var count = 0
        for (y in -radius..radius) {
            val c = horizontal[y.coerceIn(0, height - 1) * width + x]
            sr += Color.red(c); sg += Color.green(c); sb += Color.blue(c); count++
        }
        for (y in 0 until height) {
            output[y * width + x] = Color.rgb((sr / count).toInt(), (sg / count).toInt(), (sb / count).toInt())
            val removeY = (y - radius).coerceIn(0, height - 1)
            val addY = (y + radius + 1).coerceIn(0, height - 1)
            val remove = horizontal[removeY * width + x]
            val add = horizontal[addY * width + x]
            sr += Color.red(add) - Color.red(remove)
            sg += Color.green(add) - Color.green(remove)
            sb += Color.blue(add) - Color.blue(remove)
        }
    }
    return output
}


/**
 * Local image-processing effects. They run on the device and do not require a paid API.
 * These are deterministic enhancement algorithms, not generative AI models.
 */
internal suspend fun applyLocalAiPhotoEffect(
    context: Context,
    source: Bitmap,
    effectName: String,
    strength: Float
): Bitmap = withContext(Dispatchers.Default) {
    if (effectName in setOf("Remover fundo", "Desfoque de fundo", "Trocar fundo")) {
        return@withContext applyPersonSegmentationEffect(context, source, effectName, strength)
    }
    val amount = strength.coerceIn(0f, 1f)
    val width = source.width
    val height = source.height
    val input = IntArray(width * height)
    source.getPixels(input, 0, width, 0, 0, width, height)
    val blurred = when (effectName) {
        "Redução de ruído", "Nitidez inteligente" -> boxBlur(input, width, height, if (effectName == "Redução de ruído") 1 else 2)
        else -> null
    }
    val output = IntArray(input.size)
    when (effectName) {
        "Redução de ruído" -> {
            for (i in input.indices) output[i] = blend(input[i], blurred!![i], amount * 0.58f)
        }
        "Nitidez inteligente" -> {
            for (i in input.indices) {
                val original = input[i]
                val soft = blurred!![i]
                fun sharpen(a: Int, b: Int) = (a + (a - b) * amount * 1.35f).toInt().coerceIn(0, 255)
                output[i] = Color.argb(
                    Color.alpha(original),
                    sharpen(Color.red(original), Color.red(soft)),
                    sharpen(Color.green(original), Color.green(soft)),
                    sharpen(Color.blue(original), Color.blue(soft))
                )
            }
        }
        "Color grade inteligente" -> {
            val min = intArrayOf(255, 255, 255)
            val max = intArrayOf(0, 0, 0)
            for (pixel in input) {
                val channels = intArrayOf(Color.red(pixel), Color.green(pixel), Color.blue(pixel))
                for (c in 0..2) { min[c] = minOf(min[c], channels[c]); max[c] = maxOf(max[c], channels[c]) }
            }
            for (i in input.indices) {
                val p = input[i]
                fun grade(value: Int, c: Int): Int {
                    val range = (max[c] - min[c]).coerceAtLeast(1)
                    val stretched = ((value - min[c]) * 255f / range).coerceIn(0f, 255f)
                    return (value + (stretched - value) * amount * 0.62f).toInt().coerceIn(0, 255)
                }
                output[i] = Color.argb(Color.alpha(p), grade(Color.red(p), 0), grade(Color.green(p), 1), grade(Color.blue(p), 2))
            }
        }
        "Luz de estúdio" -> {
            val cx = width * 0.5f
            val cy = height * 0.38f
            val maxDistance = kotlin.math.sqrt(cx * cx + (height - cy) * (height - cy)).coerceAtLeast(1f)
            for (y in 0 until height) for (x in 0 until width) {
                val i = y * width + x
                val dx = (x - cx) / maxDistance
                val dy = (y - cy) / maxDistance
                val falloff = (1f - kotlin.math.sqrt(dx * dx + dy * dy)).coerceIn(0f, 1f)
                val lift = falloff * amount * 34f
                val p = input[i]
                output[i] = Color.argb(Color.alpha(p),
                    (Color.red(p) + lift).toInt().coerceIn(0, 255),
                    (Color.green(p) + lift).toInt().coerceIn(0, 255),
                    (Color.blue(p) + lift).toInt().coerceIn(0, 255))
            }
        }
        else -> throw IllegalArgumentException("Este efeito ainda não possui processamento local.")
    }
    Bitmap.createBitmap(output, width, height, Bitmap.Config.ARGB_8888)
}
