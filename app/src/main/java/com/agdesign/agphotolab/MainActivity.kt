package com.agdesign.agphotolab

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Bundle
import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.result.contract.ActivityResultContracts.OpenDocument
import androidx.activity.result.contract.ActivityResultContracts.CreateDocument
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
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
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private data class ColorLook(
    val name: String,
    val exposure: Float,
    val contrast: Float,
    val saturation: Float,
    val temperature: Float,
    val tint: Float
)

private val professionalLooks = listOf(
    ColorLook("Original", 0f, 1f, 1f, 0f, 0f),
    ColorLook("Cinematic", -0.15f, 1.18f, 0.86f, 9f, 3f),
    ColorLook("Teal & Orange", 0.05f, 1.16f, 1.12f, 13f, -5f),
    ColorLook("Kodak Warm", 0.12f, 1.08f, 0.92f, 22f, 4f),
    ColorLook("Portra Soft", 0.18f, 0.92f, 0.82f, 12f, 7f),
    ColorLook("Moody", -0.32f, 1.28f, 0.72f, -7f, -2f),
    ColorLook("Clean", 0.10f, 1.05f, 1.08f, 2f, 0f),
    ColorLook("B&W", 0f, 1.12f, 0f, 0f, 0f)
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                PhotoLabHome()
            }
        }
    }
}

@Composable
private fun PhotoLabHome() {
    val context = androidx.compose.ui.platform.LocalContext.current
    var selectedUri by remember { mutableStateOf<Uri?>(null) }
    var selectedKind by remember { mutableStateOf("Ainda não há mídia selecionada") }
    var previewBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var exposure by remember { mutableFloatStateOf(0f) }
    var contrast by remember { mutableFloatStateOf(1f) }
    var saturation by remember { mutableFloatStateOf(1f) }
    var temperature by remember { mutableFloatStateOf(0f) }
    var tint by remember { mutableFloatStateOf(0f) }
    var selectedLook by remember { mutableStateOf("Original") }
    var activeLut by remember { mutableStateOf<CubeLut?>(null) }
    var lutPreviewBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var lutStatus by remember { mutableStateOf("Nenhuma LUT externa carregada") }

    val imagePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            selectedUri = uri
            selectedKind = "Foto selecionada"
            selectedLook = "Original"
        }
    }
    val videoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            selectedUri = uri
            selectedKind = "Vídeo selecionado"
            selectedLook = "Original"
        }
    }

    val lutPicker = rememberLauncherForActivityResult(OpenDocument()) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                    ?: error("Não foi possível ler o arquivo.")
            }.onSuccess { content ->
                runCatching { CubeLut.parse(content) }
                    .onSuccess { lut -> activeLut = lut; lutStatus = "LUT ativa: ${lut.title}" }
                    .onFailure { error -> lutStatus = "Erro na LUT: ${error.message}" }
            }.onFailure { error -> lutStatus = "Erro ao abrir: ${error.message}" }
        }
    }
    val lutSaver = rememberLauncherForActivityResult(CreateDocument("application/octet-stream")) { uri ->
        if (uri != null) {
            runCatching {
                val lut = CubeLut.fromGrade(selectedLook, exposure, contrast, saturation, temperature, tint)
                context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(CubeLut.toCube(lut)) }
                    ?: error("Não foi possível salvar o arquivo.")
            }.onSuccess { lutStatus = "LUT .cube exportada com sucesso" }
                .onFailure { error -> lutStatus = "Erro ao exportar: ${error.message}" }
        }
    }

    LaunchedEffect(selectedUri, selectedKind) {
        val uri = selectedUri ?: return@LaunchedEffect
        previewBitmap = withContext(Dispatchers.IO) {
            runCatching {
                if (selectedKind == "Vídeo selecionado") {
                    val retriever = MediaMetadataRetriever()
                    try {
                        retriever.setDataSource(context, uri)
                        retriever.getFrameAtTime(0)
                    } finally {
                        retriever.release()
                    }
                } else {
                    context.contentResolver.openInputStream(uri)?.use {
                        BitmapFactory.decodeStream(it)
                    }
                }
            }.getOrNull()
        }
    }

    LaunchedEffect(previewBitmap, activeLut) {
        val source = previewBitmap
        val lut = activeLut
        lutPreviewBitmap = if (source != null && lut != null) {
            withContext(Dispatchers.Default) { runCatching { lut.applyTo(source) }.getOrNull() }
        } else null
    }

    fun applyLook(look: ColorLook) {
        selectedLook = look.name
        exposure = look.exposure
        contrast = look.contrast
        saturation = look.saturation
        temperature = look.temperature
        tint = look.tint
    }

    Surface(modifier = Modifier.fillMaxSize(), color = Color(0xFF101114)) {
        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("AG PHOTOLAB", color = Color(0xFFB7F36B), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    Text("Estúdio de imagem", color = Color.White, fontSize = 25.sp, fontWeight = FontWeight.Bold)
                }
                Text("0.4.0", color = Color(0xFF858A94), fontSize = 12.sp)
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .background(Color(0xFF1B1D22), RoundedCornerShape(18.dp)),
                contentAlignment = Alignment.Center
            ) {
                if (previewBitmap != null) {
                    Image(
                        bitmap = (lutPreviewBitmap ?: previewBitmap)!!.asImageBitmap(),
                        contentDescription = "Pré-visualização da mídia selecionada",
                        modifier = Modifier.fillMaxSize().padding(6.dp),
                        contentScale = ContentScale.Fit,
                        colorFilter = ColorFilter.colorMatrix(buildAdjustmentMatrix(exposure, contrast, saturation, temperature, tint))
                    )
                    if (selectedKind == "Vídeo selecionado") {
                        Text(
                            "VÍDEO • MINIATURA",
                            modifier = Modifier.align(Alignment.BottomStart).padding(14.dp)
                                .background(Color(0xCC101114), RoundedCornerShape(8.dp)).padding(8.dp),
                            color = Color.White,
                            fontSize = 11.sp
                        )
                    }
                } else {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("＋", color = Color(0xFFB7F36B), fontSize = 42.sp)
                        Text("Escolha uma foto ou vídeo", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                        Text("Sua prévia aparecerá aqui", color = Color(0xFF858A94), fontSize = 12.sp)
                    }
                }
            }

            Text(selectedKind, color = Color(0xFFB7F36B), fontSize = 12.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = {
                        imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFB7F36B), contentColor = Color(0xFF101114))
                ) { Text("Abrir foto") }
                Button(
                    onClick = {
                        videoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                    },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF30343C), contentColor = Color.White)
                ) { Text("Abrir vídeo") }
            }

            Text("FERRAMENTAS LUT 3D", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = { lutPicker.launch(arrayOf("*/*")) },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF30343C), contentColor = Color.White)
                ) { Text("Importar .cube", fontSize = 11.sp) }
                Button(
                    onClick = { lutSaver.launch("AG-PhotoLab-${selectedLook.replace(" ", "-")}.cube") },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFB7F36B), contentColor = Color(0xFF101114))
                ) { Text("Exportar .cube", fontSize = 11.sp) }
            }
            Text(lutStatus, color = Color(0xFF858A94), fontSize = 10.sp)

            Text("LOOKS PROFISSIONAIS", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                professionalLooks.forEach { look ->
                    val active = selectedLook == look.name
                    TextButton(
                        onClick = { applyLook(look) },
                        modifier = Modifier.background(
                            if (active) Color(0xFFB7F36B) else Color(0xFF252830),
                            RoundedCornerShape(10.dp)
                        )
                    ) {
                        Text(
                            look.name,
                            color = if (active) Color(0xFF101114) else Color.White,
                            fontSize = 11.sp,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("AJUSTES DE COR", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.weight(1f))
                TextButton(onClick = {
                    applyLook(professionalLooks.first())
                }) {
                    Text("Redefinir", color = Color(0xFFB7F36B), fontSize = 12.sp)
                }
            }
            AdjustmentRow("Exposição", exposure, -2f..2f, { exposure = it; selectedLook = "Personalizado" }, "%.1f")
            AdjustmentRow("Contraste", contrast, 0f..2f, { contrast = it; selectedLook = "Personalizado" }, "%.2f")
            AdjustmentRow("Saturação", saturation, 0f..2f, { saturation = it; selectedLook = "Personalizado" }, "%.2f")
            AdjustmentRow("Temperatura", temperature, -100f..100f, { temperature = it; selectedLook = "Personalizado" }, "%.0f")
            AdjustmentRow("Matiz", tint, -100f..100f, { tint = it; selectedLook = "Personalizado" }, "%.0f")
            Text(
                "LUT 3D .cube: importação, aplicação na prévia e exportação de LUT 33³ gerada pelos ajustes atuais. Processamento e exportação final da foto/vídeo em resolução total serão etapas seguintes.",
                color = Color(0xFF858A94),
                fontSize = 10.sp
            )
        }
    }
}

private fun buildAdjustmentMatrix(
    exposure: Float,
    contrast: Float,
    saturation: Float,
    temperature: Float,
    tint: Float
): ColorMatrix {
    val exposureFactor = Math.pow(2.0, exposure.toDouble()).toFloat()
    val scale = exposureFactor * contrast
    val offset = 128f * (1f - contrast)
    val inverse = 1f - saturation
    val red = 0.213f * inverse
    val green = 0.715f * inverse
    val blue = 0.072f * inverse
    val warmShift = temperature * 0.65f
    val tintShift = tint * 0.45f

    return ColorMatrix(
        floatArrayOf(
            (red + saturation) * scale, green * scale, blue * scale, 0f, offset + warmShift,
            red * scale, (green + saturation) * scale, blue * scale, 0f, offset - tintShift,
            red * scale, green * scale, (blue + saturation) * scale, 0f, offset - warmShift,
            0f, 0f, 0f, 1f, 0f
        )
    )
}

@Composable
private fun AdjustmentRow(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    format: String
) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Text(label, color = Color(0xFFD7D9DE), fontSize = 12.sp, modifier = Modifier.size(width = 82.dp, height = 22.dp))
        Slider(value = value, onValueChange = onValueChange, valueRange = range, modifier = Modifier.weight(1f))
        Text(String.format(java.util.Locale.US, format, value), color = Color.White, fontSize = 11.sp, modifier = Modifier.padding(start = 8.dp))
    }
}
