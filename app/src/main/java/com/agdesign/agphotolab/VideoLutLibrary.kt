package com.agdesign.agphotolab

import android.graphics.Bitmap
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

internal data class VideoLutPreset(
    val name: String,
    val category: String,
    val exposure: Float,
    val contrast: Float,
    val saturation: Float,
    val temperature: Float,
    val tint: Float
)

// Looks autorais do AG-PhotoLab: inspirados em famílias cinematográficas,
 // sem copiar arquivos, nomes ou grades proprietárias de terceiros.
internal val videoLutPresets = listOf(
    VideoLutPreset("Teal Horizon", "CINEMA", -0.08f, 1.22f, 0.92f, -8f, -4f),
    VideoLutPreset("Amber Frames", "CINEMA", 0.06f, 1.16f, 1.02f, 19f, 3f),
    VideoLutPreset("Deep Narrative", "CINEMA", -0.26f, 1.34f, 0.82f, -5f, -2f),
    VideoLutPreset("Silver Screen", "CINEMA", -0.04f, 1.28f, 0.72f, 2f, 0f),
    VideoLutPreset("Indie Bloom", "CINEMA", 0.14f, 0.96f, 0.86f, 12f, 6f),
    VideoLutPreset("Copper Night", "CINEMA", -0.18f, 1.30f, 0.94f, 12f, -5f),
    VideoLutPreset("Golden Skin", "RETRATO E PELE", 0.12f, 1.08f, 0.94f, 17f, 3f),
    VideoLutPreset("Soft Portrait", "RETRATO E PELE", 0.18f, 0.94f, 0.84f, 11f, 5f),
    VideoLutPreset("Editorial Skin", "RETRATO E PELE", 0.02f, 1.18f, 0.88f, 4f, -1f),
    VideoLutPreset("Natural Tone", "RETRATO E PELE", 0.08f, 1.02f, 0.96f, 3f, 1f),
    VideoLutPreset("Tropical Film", "NATUREZA E VIAGEM", 0.10f, 1.12f, 1.18f, 7f, -3f),
    VideoLutPreset("Oceanic", "NATUREZA E VIAGEM", -0.02f, 1.18f, 1.04f, -12f, -5f),
    VideoLutPreset("Sunset Gold", "NATUREZA E VIAGEM", 0.18f, 1.10f, 1.08f, 25f, 2f),
    VideoLutPreset("Forest Mood", "NATUREZA E VIAGEM", -0.12f, 1.24f, 0.90f, -5f, -4f),
    VideoLutPreset("Travel Airy", "NATUREZA E VIAGEM", 0.22f, 1.04f, 1.10f, 5f, 1f),
    VideoLutPreset("Desert Dust", "NATUREZA E VIAGEM", 0.08f, 1.16f, 0.86f, 21f, 4f),
    VideoLutPreset("Neon Pulse", "NOITE E URBANO", -0.10f, 1.32f, 1.20f, -10f, -7f),
    VideoLutPreset("Midnight Blue", "NOITE E URBANO", -0.28f, 1.26f, 0.86f, -19f, -4f),
    VideoLutPreset("City Chrome", "NOITE E URBANO", -0.06f, 1.22f, 0.76f, -2f, 0f),
    VideoLutPreset("Retro Tape", "VINTAGE", 0.12f, 0.90f, 0.82f, 16f, 7f),
    VideoLutPreset("Faded Memories", "VINTAGE", 0.16f, 0.86f, 0.76f, 12f, 8f),
    VideoLutPreset("Mono Drama", "PRETO E BRANCO", -0.04f, 1.34f, 0f, 0f, 0f)
)

@Composable
internal fun VideoLutLibraryPanel(
    source: Bitmap?,
    selectedName: String,
    onSelect: (VideoLutPreset) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
        Text("AG VIDEO LOOKS", color = Color(0xFFB7F36B), fontSize = 11.sp, fontWeight = FontWeight.Bold)
        Text("22 looks autorais • prévias animadas • exclusivos para vídeo", color = Color(0xFF9298A2), fontSize = 10.sp)
        videoLutPresets.groupBy { it.category }.forEach { (category, presets) ->
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(category, color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    presets.forEach { preset ->
                        val active = selectedName == preset.name
                        val transition = rememberInfiniteTransition(label = "video-look-${preset.name}")
                        val phase by transition.animateFloat(
                            initialValue = 0f,
                            targetValue = 1f,
                            animationSpec = infiniteRepeatable(tween(1800, easing = LinearEasing), RepeatMode.Reverse),
                            label = "video-look-phase"
                        )
                        Column(
                            Modifier.size(width = 116.dp, height = 102.dp).clip(RoundedCornerShape(10.dp))
                                .background(if (active) Color(0xFF303A28) else Color(0xFF252830))
                                .clickable { onSelect(preset) }.padding(5.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Box(Modifier.fillMaxWidth().height(64.dp).clip(RoundedCornerShape(7.dp))
                                .background(videoLookSwatch(preset)), contentAlignment = Alignment.Center) {
                                if (source != null) {
                                    Image(
                                        source.asImageBitmap(),
                                        "Prévia animada do look ${preset.name}",
                                        Modifier.fillMaxWidth().height(64.dp),
                                        contentScale = ContentScale.Crop,
                                        colorFilter = ColorFilter.colorMatrix(videoLookMatrix(preset, phase))
                                    )
                                } else {
                                    Text("AG • VIDEO", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                }
                                Text("▶", modifier = Modifier.align(Alignment.BottomEnd)
                                    .background(Color(0x99000000), RoundedCornerShape(5.dp)).padding(horizontal = 5.dp, vertical = 2.dp),
                                    color = Color.White, fontSize = 9.sp)
                            }
                            Text(preset.name, color = if (active) Color(0xFFB7F36B) else Color.White,
                                fontSize = 10.sp, fontWeight = if (active) FontWeight.Bold else FontWeight.Medium, maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}

private fun videoLookSwatch(p: VideoLutPreset): Color {
    return Color(
        (0.42f + p.temperature / 230f).coerceIn(0.12f, 0.86f),
        (0.43f + p.tint / 250f).coerceIn(0.12f, 0.86f),
        (0.48f - p.temperature / 250f).coerceIn(0.12f, 0.86f)
    )
}

private fun videoLookMatrix(p: VideoLutPreset, phase: Float): ColorMatrix {
    val exposure = Math.pow(2.0, (p.exposure + (phase - 0.5f) * 0.08f).toDouble()).toFloat()
    val contrast = p.contrast + (phase - 0.5f) * 0.05f
    val sat = p.saturation
    val inv = 1f - sat
    val r = 0.213f * inv
    val g = 0.715f * inv
    val b = 0.072f * inv
    val offset = 128f * (1f - contrast)
    val warm = p.temperature * 0.65f
    val tint = p.tint * 0.45f
    return ColorMatrix(floatArrayOf(
        (r + sat) * exposure * contrast, g * exposure * contrast, b * exposure * contrast, 0f, offset + warm,
        r * exposure * contrast, (g + sat) * exposure * contrast, b * exposure * contrast, 0f, offset - tint,
        r * exposure * contrast, g * exposure * contrast, (b + sat) * exposure * contrast, 0f, offset - warm,
        0f, 0f, 0f, 1f, 0f
    ))
}
