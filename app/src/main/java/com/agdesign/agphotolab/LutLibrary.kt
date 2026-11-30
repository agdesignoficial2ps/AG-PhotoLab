package com.agdesign.agphotolab

import android.graphics.Bitmap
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
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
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

internal data class LutPreset(val name: String, val category: String, val exposure: Float, val contrast: Float, val saturation: Float, val temperature: Float, val tint: Float)

internal val lutPresets = listOf(
    LutPreset("Cinema Teal", "CINEMATOGRÁFICO", -0.12f, 1.20f, 0.88f, -5f, -3f),
    LutPreset("Blockbuster", "CINEMATOGRÁFICO", 0.02f, 1.24f, 1.08f, 8f, -5f),
    LutPreset("Dark Film", "CINEMATOGRÁFICO", -0.30f, 1.32f, 0.78f, -8f, 1f),
    LutPreset("Hollywood Warm", "CINEMATOGRÁFICO", 0.08f, 1.16f, 0.96f, 18f, 3f),
    LutPreset("Bleach Bypass", "CINEMATOGRÁFICO", -0.08f, 1.38f, 0.58f, -3f, 0f),
    LutPreset("Indie Film", "CINEMATOGRÁFICO", 0.12f, 0.94f, 0.82f, 10f, 5f),
    LutPreset("Portra 400", "RETRATO", 0.18f, 0.94f, 0.86f, 14f, 5f),
    LutPreset("Soft Skin", "RETRATO", 0.16f, 0.92f, 0.90f, 10f, 4f),
    LutPreset("Golden Portrait", "RETRATO", 0.10f, 1.06f, 0.98f, 24f, 2f),
    LutPreset("Editorial", "RETRATO", -0.02f, 1.18f, 0.90f, 4f, -2f),
    LutPreset("Pastel Portrait", "RETRATO", 0.22f, 0.88f, 0.78f, 12f, 7f),
    LutPreset("Studio Neutral", "RETRATO", 0.06f, 1.04f, 0.96f, 2f, 0f),
    LutPreset("Food Warm", "COMIDA", 0.12f, 1.12f, 1.18f, 20f, 2f),
    LutPreset("Fresh Food", "COMIDA", 0.16f, 1.08f, 1.22f, 5f, 0f),
    LutPreset("Restaurant", "COMIDA", -0.04f, 1.24f, 1.12f, 14f, -2f),
    LutPreset("Bakery Cream", "COMIDA", 0.20f, 0.96f, 0.96f, 22f, 4f),
    LutPreset("Vibrant Market", "COMIDA", 0.08f, 1.10f, 1.32f, 8f, -1f),
    LutPreset("Moody Coffee", "COMIDA", -0.24f, 1.30f, 0.82f, 12f, 1f),
    LutPreset("Tropical", "PAISAGEM", 0.08f, 1.12f, 1.18f, 8f, -2f),
    LutPreset("Ocean Teal", "PAISAGEM", -0.02f, 1.16f, 1.06f, -10f, -4f),
    LutPreset("Golden Hour", "PAISAGEM", 0.16f, 1.08f, 1.04f, 26f, 2f),
    LutPreset("Forest Deep", "PAISAGEM", -0.12f, 1.22f, 0.92f, -4f, -5f),
    LutPreset("Travel Bright", "PAISAGEM", 0.20f, 1.06f, 1.14f, 6f, 0f),
    LutPreset("Desert Sand", "PAISAGEM", 0.10f, 1.18f, 0.88f, 22f, 5f),
    LutPreset("Classic B&W", "PRETO E BRANCO", 0f, 1.18f, 0f, 0f, 0f),
    LutPreset("Silver Film", "PRETO E BRANCO", 0.04f, 1.34f, 0f, 0f, 0f),
    LutPreset("Matte Mono", "PRETO E BRANCO", 0.12f, 0.88f, 0f, 0f, 0f),
    LutPreset("Noir", "PRETO E BRANCO", -0.18f, 1.48f, 0f, 0f, 0f),
    LutPreset("Vintage Fade", "VINTAGE", 0.14f, 0.88f, 0.74f, 16f, 7f),
    LutPreset("Retro 70s", "VINTAGE", 0.08f, 1.02f, 0.90f, 20f, 4f),
    LutPreset("Night Blue", "NOITE", -0.24f, 1.24f, 0.82f, -18f, -4f),
    LutPreset("Neon Night", "NOITE", -0.10f, 1.30f, 1.18f, -8f, -6f)
)

@Composable
internal fun LutLibraryPanel(
    source: Bitmap?,
    selectedName: String,
    savedPresets: List<LutPreset>,
    onSelect: (LutPreset) -> Unit
) {
    var expandedCategory by rememberSaveable { mutableStateOf("PREDEFINIÇÕES") }
    val categories = listOf("CINEMATOGRÁFICO", "RETRATO", "COMIDA", "PAISAGEM", "PRETO E BRANCO", "VINTAGE", "NOITE")
    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        Text("BIBLIOTECA DE LUTs", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        Text("Abra uma categoria para visualizar e aplicar seus looks.", color = Color(0xFF9298A2), fontSize = 10.sp)
        (listOf("PREDEFINIÇÕES") + categories).forEach { category ->
            val expanded = expandedCategory == category
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFF252830)).padding(horizontal = 10.dp, vertical = 3.dp)
            ) {
                TextButton(onClick = { expandedCategory = if (expanded) "" else category }, modifier = Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.weight(1f)) {
                            Text(if (category == "PREDEFINIÇÕES") "Predefinições" else category, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            Text(if (category == "PREDEFINIÇÕES") "${savedPresets.size} salvas" else "${lutPresets.count { it.category == category }} LUTs", color = Color(0xFF9298A2), fontSize = 9.sp)
                        }
                        Text(if (expanded) "⌄" else "›", color = Color(0xFFB7F36B), fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    }
                }
                if (expanded) {
                    val items = if (category == "PREDEFINIÇÕES") savedPresets else lutPresets.filter { it.category == category }
                    if (items.isEmpty()) {
                        Text("Nenhuma predefinição salva ainda. Edite uma foto e use ⋮ > Criar predefinição.", color = Color(0xFF9298A2), fontSize = 10.sp,
                            modifier = Modifier.padding(start = 8.dp, end = 8.dp, bottom = 10.dp))
                    } else {
                        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(bottom = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items.forEach { preset ->
                                val active = selectedName == preset.name
                                Column(
                                    Modifier.size(width = 104.dp, height = 94.dp).clip(RoundedCornerShape(10.dp))
                                        .background(if (active) Color(0xFF303A28) else Color(0xFF1B1E24))
                                        .clickable { onSelect(preset) }.padding(5.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Box(Modifier.fillMaxWidth().height(58.dp).clip(RoundedCornerShape(7.dp)).background(Color(0xFF414752)), contentAlignment = Alignment.Center) {
                                        if (source != null) {
                                            Image(source.asImageBitmap(), "Prévia do LUT " + preset.name,
                                                Modifier.fillMaxWidth().height(58.dp), contentScale = ContentScale.Crop,
                                                colorFilter = ColorFilter.colorMatrix(lutPreviewMatrix(preset)))
                                        } else {
                                            Box(Modifier.fillMaxWidth().height(58.dp).background(lutSwatch(preset)))
                                            Text("FOTO", color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                        }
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
    }
}

private fun lutSwatch(p: LutPreset): Color {
    val red = (0.42f + p.temperature / 220f).coerceIn(0.12f, 0.85f)
    val green = (0.42f + p.tint / 240f).coerceIn(0.12f, 0.85f)
    val blue = (0.48f - p.temperature / 240f).coerceIn(0.12f, 0.85f)
    return Color(red, green, blue)
}

private fun lutPreviewMatrix(p: LutPreset): ColorMatrix {
    val exposure = Math.pow(2.0, p.exposure.toDouble()).toFloat()
    val contrast = p.contrast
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
