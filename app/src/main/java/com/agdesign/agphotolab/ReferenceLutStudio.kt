package com.agdesign.agphotolab

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.CreateDocument
import androidx.activity.result.contract.ActivityResultContracts.OpenDocument
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

private val Lime = Color(0xFFB7F36B)
private val Panel = Color(0xFF202329)
private val Muted = Color(0xFF9AA0AA)

@Composable
fun ReferenceLutStudio(onBack: () -> Unit) {
    val context = LocalContext.current
    var baseBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var referenceBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var resultBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var generatedLut by remember { mutableStateOf<CubeLut?>(null) }
    var strength by remember { mutableFloatStateOf(1f) }
    var temperature by remember { mutableFloatStateOf(0f) }
    var tint by remember { mutableFloatStateOf(0f) }
    var contrast by remember { mutableFloatStateOf(1f) }
    var saturation by remember { mutableFloatStateOf(1f) }
    var redBalance by remember { mutableFloatStateOf(0f) }
    var greenBalance by remember { mutableFloatStateOf(0f) }
    var blueBalance by remember { mutableFloatStateOf(0f) }
    var blueSaturation by remember { mutableFloatStateOf(0f) }
    var skinSaturation by remember { mutableFloatStateOf(0f) }
    var greenSaturation by remember { mutableFloatStateOf(0f) }
    var status by remember { mutableStateOf("Adicione a foto base e a referência de cores.") }

    fun loadBitmap(uri: android.net.Uri, onLoaded: (Bitmap?) -> Unit) {
        Thread {
            val bitmap = runCatching {
                context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
            }.getOrNull()
            android.os.Handler(android.os.Looper.getMainLooper()).post { onLoaded(bitmap) }
        }.start()
    }

    val basePicker = rememberLauncherForActivityResult(OpenDocument()) { uri ->
        if (uri != null) loadBitmap(uri) { baseBitmap = it; resultBitmap = null; generatedLut = null }
    }
    val referencePicker = rememberLauncherForActivityResult(OpenDocument()) { uri ->
        if (uri != null) loadBitmap(uri) { referenceBitmap = it; resultBitmap = null; generatedLut = null }
    }
    val cubeSaver = rememberLauncherForActivityResult(CreateDocument("text/plain")) { uri ->
        val lut = generatedLut
        if (uri != null && lut != null) runCatching {
            context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(CubeLut.toCube(lut)) }
                ?: error("Não foi possível salvar.")
        }.onSuccess { status = "LUT .CUBE salva com sucesso." }
            .onFailure { status = "Falha ao salvar .CUBE: ${it.message}" }
    }
    val threeDlSaver = rememberLauncherForActivityResult(CreateDocument("text/plain")) { uri ->
        val lut = generatedLut
        if (uri != null && lut != null) runCatching {
            context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(toThreeDl(lut)) }
                ?: error("Não foi possível salvar.")
        }.onSuccess { status = "LUT .3DL salva com sucesso." }
            .onFailure { status = "Falha ao salvar .3DL: ${it.message}" }
    }

    Column(
        Modifier.fillMaxSize().background(Color(0xFF101114)).verticalScroll(rememberScrollState()).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.weight(1f)) {
                Text("LUT POR REFERÊNCIA", color = Lime, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Text("Criação inteligente de cores", color = Color.White, fontSize = 21.sp, fontWeight = FontWeight.Bold)
            }
            Button(onClick = onBack, colors = ButtonDefaults.buttonColors(containerColor = Panel)) { Text("Voltar") }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("FOTO BASE", color = Muted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                ImageTile(baseBitmap, "Foto que receberá o tratamento", Modifier.fillMaxWidth().height(110.dp))
                Button(onClick = { basePicker.launch(arrayOf("image/*")) }, modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = Panel)) { Text("Escolher foto") }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("REFERÊNCIA DE COR", color = Muted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                ImageTile(referenceBitmap, "Foto com o visual de cores desejado", Modifier.fillMaxWidth().height(110.dp))
                Button(onClick = { referencePicker.launch(arrayOf("image/*")) }, modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = Panel)) { Text("Escolher referência") }
            }
        }
        Button(
            onClick = {
                val base = baseBitmap
                val ref = referenceBitmap
                if (base == null || ref == null) {
                    status = "Selecione as duas fotos antes de analisar."
                } else {
                    status = "Analisando cores e construindo LUT..."
                    Thread {
                        val lut = runCatching {
                            ReferenceColorMatcher.createLut(base, ref, strength, temperature, tint, contrast, saturation, redBalance, greenBalance, blueBalance, blueSaturation, skinSaturation, greenSaturation)
                        }.getOrNull()
                        val preview = if (lut != null) runCatching { lut.applyTo(base) }.getOrNull() else null
                        android.os.Handler(android.os.Looper.getMainLooper()).post {
                            generatedLut = lut
                            resultBitmap = preview
                            status = if (lut != null && preview != null) "Análise concluída. Ajuste o resultado e exporte." else "Não foi possível analisar essas imagens."
                        }
                    }.start()
                }
            },
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = Lime, contentColor = Color(0xFF101114))
        ) { Text("✦ ANALISAR FOTO E CRIAR LUT", fontWeight = FontWeight.Bold) }

        Text("COMPARAÇÃO • RESULTADO", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        ImageTile(resultBitmap ?: baseBitmap, "Prévia do tratamento gerado", Modifier.fillMaxWidth().height(190.dp))
        Text("CONTROLES DO VISUAL", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        ReferenceSlider("Intensidade", strength, 0f..1.5f, { strength = it })
        ReferenceSlider("Temperatura", temperature, -100f..100f, { temperature = it })
        ReferenceSlider("Matiz", tint, -100f..100f, { tint = it })
        ReferenceSlider("Contraste", contrast, 0.5f..1.8f, { contrast = it })
        ReferenceSlider("Saturação", saturation, 0f..1.8f, { saturation = it })
        Text("MIXAGEM RGB", color = Lime, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        ReferenceSlider("Vermelho", redBalance, -0.25f..0.25f, { redBalance = it }, Color(0xFFFF5252))
        ReferenceSlider("Verde", greenBalance, -0.25f..0.25f, { greenBalance = it }, Color(0xFF69D66F))
        ReferenceSlider("Azul", blueBalance, -0.25f..0.25f, { blueBalance = it }, Color(0xFF559BFF))
        Text("CORES SELETIVAS", color = Lime, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        Text("Ajuste a intensidade de cores específicas sem alterar igualmente toda a imagem.", color = Muted, fontSize = 10.sp)
        ReferenceSlider("Azul • céu", blueSaturation, -1f..1f, { blueSaturation = it }, Color(0xFF559BFF))
        ReferenceSlider("Laranja • pele", skinSaturation, -1f..1f, { skinSaturation = it }, Color(0xFFFFA34A))
        ReferenceSlider("Verde • vegetação", greenSaturation, -1f..1f, { greenSaturation = it }, Color(0xFF69D66F))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Button(onClick = { cubeSaver.launch("AG-PhotoLab-Reference-Look.cube") }, enabled = generatedLut != null,
                modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = Lime, contentColor = Color(0xFF101114))) {
                Text("Exportar .CUBE")
            }
            Button(onClick = { threeDlSaver.launch("AG-PhotoLab-Reference-Look.3dl") }, enabled = generatedLut != null,
                modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = Panel)) {
                Text("Exportar .3DL", color = Color.White)
            }
        }
        Text(status, color = Lime, fontSize = 11.sp)
        Text("A análise usa transferência estatística de cores entre as imagens, executada no aparelho. É uma aproximação de color grading, não uma cópia de máscaras, objetos ou iluminação local.", color = Muted, fontSize = 10.sp)
    }
}

@Composable
private fun ImageTile(bitmap: Bitmap?, description: String, modifier: Modifier = Modifier) {
    androidx.compose.foundation.layout.Box(
        modifier.background(Panel, RoundedCornerShape(12.dp)).padding(5.dp),
        contentAlignment = Alignment.Center
    ) {
        if (bitmap != null) Image(bitmap.asImageBitmap(), description, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
        else Text("＋\nAdicionar imagem", color = Muted, fontSize = 12.sp)
    }
}

@Composable
private fun ReferenceSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit,
    accent: Color = Lime
) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Text(label, color = accent, fontSize = 11.sp, modifier = Modifier.size(width = 88.dp, height = 20.dp))
        Slider(
            value = value,
            onValueChange = onChange,
            valueRange = range,
            modifier = Modifier.weight(1f),
            colors = SliderDefaults.colors(
                thumbColor = accent,
                activeTrackColor = accent,
                inactiveTrackColor = accent.copy(alpha = 0.24f),
                activeTickColor = accent,
                inactiveTickColor = accent.copy(alpha = 0.24f)
            )
        )
        Text(String.format(Locale.US, "%.2f", value), color = accent.copy(alpha = 0.9f), fontSize = 10.sp)
    }
}

private object ReferenceColorMatcher {
    fun createLut(base: Bitmap, reference: Bitmap, strength: Float, temperature: Float, tint: Float, contrast: Float, saturation: Float, redBalance: Float, greenBalance: Float, blueBalance: Float, blueSaturation: Float, skinSaturation: Float, greenSaturation: Float): CubeLut {
        val baseStats = stats(base)
        val refStats = stats(reference)
        val size = 33
        val values = FloatArray(size * size * size * 3)
        var index = 0
        for (b in 0 until size) for (g in 0 until size) for (r in 0 until size) {
            val input = floatArrayOf(r / 32f, g / 32f, b / 32f)
            val lum = 0.213f * input[0] + 0.715f * input[1] + 0.072f * input[2]
            val out = FloatArray(3)
            val blueWeight = (input[2] - maxOf(input[0], input[1]) * 0.72f).coerceIn(0f, 1f)
            val skinWeight = ((input[0] - input[2] * 1.10f).coerceIn(0f, 1f) *
                (1f - kotlin.math.abs(input[1] - input[0] * 0.72f)).coerceIn(0f, 1f))
            val greenWeight = (input[1] - maxOf(input[0], input[2]) * 0.72f).coerceIn(0f, 1f)
            val selectiveSat = (1f + blueWeight * blueSaturation + skinWeight * skinSaturation + greenWeight * greenSaturation).coerceIn(0f, 2f)
            val balances = floatArrayOf(redBalance, greenBalance, blueBalance)
            for (c in 0..2) {
                val matched = ((input[c] - baseStats.first[c]) * (refStats.second[c] / baseStats.second[c].coerceAtLeast(0.025f)) + refStats.first[c])
                val mixed = input[c] + (matched - input[c]) * strength.coerceIn(0f, 1.5f)
                val sat = lum + (mixed - lum) * saturation * selectiveSat
                val temp = temperature / 100f * if (c == 0) 0.12f else if (c == 2) -0.12f else 0f
                val tintShift = tint / 100f * if (c == 1) 0.08f else 0f
                out[c] = ((((sat - 0.5f) * contrast + 0.5f) + temp + tintShift) + balances[c]).coerceIn(0f, 1f)
            }
            values[index++] = out[0]; values[index++] = out[1]; values[index++] = out[2]
        }
        return CubeLut(size, floatArrayOf(0f,0f,0f), floatArrayOf(1f,1f,1f), values, "AG PhotoLab Reference")
    }

    private fun stats(bitmap: Bitmap): Pair<FloatArray, FloatArray> {
        val w = minOf(bitmap.width, 256)
        val h = minOf(bitmap.height, 256)
        val scaled = Bitmap.createScaledBitmap(bitmap, w, h, true)
        val pixels = IntArray(w * h)
        scaled.getPixels(pixels, 0, w, 0, 0, w, h)
        val means = FloatArray(3)
        val squares = FloatArray(3)
        pixels.forEach { p ->
            val channels = intArrayOf((p shr 16) and 255, (p shr 8) and 255, p and 255)
            for (c in 0..2) {
                val v = channels[c] / 255f
                means[c] += v
                squares[c] += v * v
            }
        }
        val count = pixels.size.coerceAtLeast(1).toFloat()
        val std = FloatArray(3)
        for (c in 0..2) {
            means[c] /= count
            std[c] = kotlin.math.sqrt((squares[c] / count - means[c] * means[c]).coerceAtLeast(0.0001f))
        }
        if (scaled !== bitmap) scaled.recycle()
        return means to std
    }
}

private fun toThreeDl(lut: CubeLut): String = buildString {
    val grid = 17
    appendLine((0 until grid).joinToString(" ") { (it * 64).toString() })
    for (b in 0 until grid) for (g in 0 until grid) for (r in 0 until grid) {
        val mapped = lut.apply(r / 16f, g / 16f, b / 16f)
        appendLine(mapped.joinToString(" ") { ((it * 1023f).toInt()).toString() })
    }
}
