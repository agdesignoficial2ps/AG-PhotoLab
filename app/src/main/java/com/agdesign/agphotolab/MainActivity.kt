package com.agdesign.agphotolab

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.ColorMatrixColorFilter
import android.media.ExifInterface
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
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.Path
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.runtime.saveable.rememberSaveable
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch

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
    var previewScale by rememberSaveable { mutableFloatStateOf(1f) }
    var previewOffsetX by remember { mutableFloatStateOf(0f) }
    var previewOffsetY by remember { mutableFloatStateOf(0f) }
    var exportBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var exportStatus by remember { mutableStateOf("Exporte sua foto em JPEG.") }
    var aiProcessedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var aiProcessing by remember { mutableStateOf(false) }
    var autoRetouchProcessing by remember { mutableStateOf(false) }
    var autoRetouchStrength by rememberSaveable { mutableFloatStateOf(50f) }
    var autoRetouchStatus by remember { mutableStateOf("Escolha uma foto e aplique um retoque automático.") }
    var aiStatus by remember { mutableStateOf("Selecione uma foto para usar a segmentação por IA.") }
    val aiScope = rememberCoroutineScope()
    var manualRotation by rememberSaveable { mutableStateOf(0) }
    var cropAspect by rememberSaveable { mutableFloatStateOf(0f) }
    var pendingCropAspect by rememberSaveable { mutableFloatStateOf(0f) }
    var cropWidth by rememberSaveable { mutableStateOf("1080") }
    var cropHeight by rememberSaveable { mutableStateOf("1080") }
    var cropDimensionsConfirmed by rememberSaveable { mutableStateOf(false) }
    var mobileMenuExpanded by remember { mutableStateOf(false) }
    var exportDialogOpen by remember { mutableStateOf(false) }
    var shareDialogOpen by remember { mutableStateOf(false) }
    var formatMenuExpanded by remember { mutableStateOf(false) }
    var dimensionMenuExpanded by remember { mutableStateOf(false) }
    var exportFormat by rememberSaveable { mutableStateOf("JPG") }
    var exportDimension by rememberSaveable { mutableStateOf("Maior disponível") }
    var customExportWidth by rememberSaveable { mutableStateOf("2048") }
    var customExportHeight by rememberSaveable { mutableStateOf("2048") }
    var tabletLayout by remember { mutableStateOf(false) }
    var flipHorizontal by rememberSaveable { mutableStateOf(false) }
    var flipVertical by rememberSaveable { mutableStateOf(false) }
    var exposure by remember { mutableFloatStateOf(0f) }
    var contrast by remember { mutableFloatStateOf(1f) }
    var saturation by remember { mutableFloatStateOf(1f) }
    var selectedMixColor by rememberSaveable { mutableStateOf(0) }
    val mixHue = remember { List(8) { mutableFloatStateOf(0f) } }
    val mixSaturation = remember { List(8) { mutableFloatStateOf(0f) } }
    val mixLuminance = remember { List(8) { mutableFloatStateOf(0f) } }
    var mixPreviewBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var detailPreviewBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var temperature by remember { mutableFloatStateOf(0f) }
    var tint by remember { mutableFloatStateOf(0f) }
    var vibrance by remember { mutableFloatStateOf(0f) }
    var shadows by remember { mutableFloatStateOf(0f) }
    var blacks by remember { mutableFloatStateOf(0f) }
    var whites by remember { mutableFloatStateOf(0f) }
    var highlights by remember { mutableFloatStateOf(0f) }
    var texture by remember { mutableFloatStateOf(0f) }
    var clarity by remember { mutableFloatStateOf(0f) }
    var dehaze by remember { mutableFloatStateOf(0f) }
    var vignette by remember { mutableFloatStateOf(0f) }
    var grain by remember { mutableFloatStateOf(0f) }
    var glowIntensity by remember { mutableFloatStateOf(0f) }
    var glowFluorescence by remember { mutableFloatStateOf(0f) }
    var glowDiffusion by remember { mutableFloatStateOf(0f) }
    var glowIrradiation by remember { mutableFloatStateOf(0f) }
    var glowMotion by remember { mutableFloatStateOf(0f) }
    var sharpening by remember { mutableFloatStateOf(0f) }
    var noiseReduction by remember { mutableFloatStateOf(0f) }
    var colorNoise by remember { mutableFloatStateOf(0f) }
    var detailAmount by remember { mutableFloatStateOf(50f) }
    var detailSmoothness by remember { mutableFloatStateOf(50f) }
    val curveMasterPoints = remember { mutableStateListOf(0f, 0.25f, 0.5f, 0.75f, 1f) }
    val curveRedPoints = remember { mutableStateListOf(0f, 0.25f, 0.5f, 0.75f, 1f) }
    val curveGreenPoints = remember { mutableStateListOf(0f, 0.25f, 0.5f, 0.75f, 1f) }
    val curveBluePoints = remember { mutableStateListOf(0f, 0.25f, 0.5f, 0.75f, 1f) }
    var activeCurveChannel by rememberSaveable { mutableStateOf("Mestre") }
    var curveControlMode by rememberSaveable { mutableStateOf("Gráfico") }
    var curveMaster by remember { mutableFloatStateOf(1f) }
    var curveRed by remember { mutableFloatStateOf(1f) }
    var curveGreen by remember { mutableFloatStateOf(1f) }
    var curveBlue by remember { mutableFloatStateOf(1f) }
    var selectedLook by remember { mutableStateOf("Original") }
    var selectedVideoLook by rememberSaveable { mutableStateOf("Original") }
    var activeLut by remember { mutableStateOf<CubeLut?>(null) }
    var lutPreviewBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var lutStatus by remember { mutableStateOf("Nenhuma LUT externa carregada") }
    val savedPresets = remember { mutableStateListOf<LutPreset>() }
    var savePresetDialogOpen by remember { mutableStateOf(false) }
    var newPresetName by rememberSaveable { mutableStateOf("") }
    LaunchedEffect(Unit) {
        val stored = context.getSharedPreferences("ag_photolab_presets", android.content.Context.MODE_PRIVATE).getStringSet("items", emptySet()).orEmpty()
        stored.forEach { entry ->
            val p = entry.split("|")
            if (p.size == 6) runCatching {
                savedPresets.add(LutPreset(p[0], "PREDEFINIÇÕES", p[1].toFloat(), p[2].toFloat(), p[3].toFloat(), p[4].toFloat(), p[5].toFloat()))
            }
        }
    }
    val maskPoints = remember { mutableStateListOf<Offset>() }
    var maskStart by remember { mutableStateOf<Offset?>(null) }
    var maskEnd by remember { mutableStateOf<Offset?>(null) }
    var brushSize by rememberSaveable { mutableFloatStateOf(0.045f) }
    var localMaskExposure by rememberSaveable { mutableFloatStateOf(0f) }
    var localMaskSaturation by rememberSaveable { mutableFloatStateOf(1f) }
    var localMaskContrast by rememberSaveable { mutableFloatStateOf(1f) }
    var localMaskTemperature by rememberSaveable { mutableFloatStateOf(0f) }
    var localMaskTint by rememberSaveable { mutableFloatStateOf(0f) }
    var localMaskHue by rememberSaveable { mutableFloatStateOf(0f) }
    var localMaskHighlights by rememberSaveable { mutableFloatStateOf(0f) }
    var localMaskShadows by rememberSaveable { mutableFloatStateOf(0f) }
    var localMaskWhites by rememberSaveable { mutableFloatStateOf(0f) }
    var localMaskBlacks by rememberSaveable { mutableFloatStateOf(0f) }
    var localMaskTexture by rememberSaveable { mutableFloatStateOf(0f) }
    var localMaskClarity by rememberSaveable { mutableFloatStateOf(0f) }
    var localMaskDehaze by rememberSaveable { mutableFloatStateOf(0f) }
    var localMaskSharpening by rememberSaveable { mutableFloatStateOf(0f) }
    var localMaskNoise by rememberSaveable { mutableFloatStateOf(0f) }
    var localMaskMoire by rememberSaveable { mutableFloatStateOf(0f) }
    var localMaskFringe by rememberSaveable { mutableFloatStateOf(0f) }
    var activeMaskTab by rememberSaveable { mutableStateOf("") }
    var maskReady by remember { mutableStateOf(false) }
    var activeSelectionMask by remember { mutableStateOf<FloatArray?>(null) }
    var selectionMaskWidth by remember { mutableStateOf(0) }
    var selectionMaskHeight by remember { mutableStateOf(0) }
    var selectionOverlayBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var maskedPreviewBitmap by remember { mutableStateOf<Bitmap?>(null) }

    val imagePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            selectedUri = uri
            aiProcessedBitmap = null
            selectedKind = "Foto selecionada"
            manualRotation = 0; flipHorizontal = false; flipVertical = false
            selectedLook = "Original"
        }
    }
    val videoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            selectedUri = uri
            aiProcessedBitmap = null
            selectedKind = "Vídeo selecionado"
            manualRotation = 0; flipHorizontal = false; flipVertical = false
            selectedLook = "Original"
        }
    }

    val mediaPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            selectedUri = uri
            aiProcessedBitmap = null
            val mime = context.contentResolver.getType(uri).orEmpty()
            selectedKind = if (mime.startsWith("video/")) "Vídeo selecionado" else "Foto selecionada"
            manualRotation = 0; flipHorizontal = false; flipVertical = false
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
    val photoExporter = rememberLauncherForActivityResult(CreateDocument("image/jpeg")) { uri ->
        if (uri != null) {
            runCatching {
                val bitmap = exportBitmap ?: error("Nenhuma imagem pronta para exportar.")
                context.contentResolver.openOutputStream(uri)?.use { output ->
                    if (!bitmap.compress(Bitmap.CompressFormat.JPEG, 100, output)) error("Falha ao codificar JPEG.")
                } ?: error("Não foi possível criar o arquivo.")
            }.onSuccess { exportStatus = "Foto JPEG exportada com sucesso." }
                .onFailure { exportStatus = "Erro na exportação: ${it.message}" }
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

    LaunchedEffect(previewBitmap, lutPreviewBitmap, mixHue.map { it.floatValue }, mixSaturation.map { it.floatValue }, mixLuminance.map { it.floatValue }) {
        val source = lutPreviewBitmap ?: previewBitmap
        mixPreviewBitmap = if (source != null) withContext(Dispatchers.Default) {
            runCatching { applyHslColorMix(source, mixHue.map { it.floatValue }, mixSaturation.map { it.floatValue }, mixLuminance.map { it.floatValue }) }.getOrNull()
        } else null
    }

    LaunchedEffect(mixPreviewBitmap, sharpening, noiseReduction, colorNoise, detailAmount, detailSmoothness,
        texture, clarity, dehaze, vignette, grain, glowIntensity, glowFluorescence, glowDiffusion, glowIrradiation, glowMotion) {
        val source = mixPreviewBitmap
        detailPreviewBitmap = if (source != null) withContext(Dispatchers.Default) {
            runCatching { applyPhotoFinishing(source, sharpening, noiseReduction, colorNoise, detailAmount, detailSmoothness,
                texture, clarity, dehaze, vignette, grain, glowIntensity, glowFluorescence, glowDiffusion, glowIrradiation, glowMotion) }.getOrNull()
        } else null
    }

    LaunchedEffect(selectedUri, selectedKind, manualRotation, flipHorizontal, flipVertical) {
        val uri = selectedUri ?: run { previewBitmap = null; return@LaunchedEffect }
        previewBitmap = withContext(Dispatchers.IO) {
            runCatching {
                var source: Bitmap? = null
                var orientationRotation = 0f
                var exifFlipH = false
                var exifFlipV = false
                if (selectedKind == "Vídeo selecionado") {
                    val retriever = MediaMetadataRetriever()
                    try {
                        retriever.setDataSource(context, uri)
                        source = retriever.getFrameAtTime(0, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                        orientationRotation = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toFloatOrNull() ?: 0f
                    } finally { retriever.release() }
                } else {
                    context.contentResolver.openInputStream(uri)?.use { input -> source = BitmapFactory.decodeStream(input) }
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        val exif = ExifInterface(input)
                        when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                            ExifInterface.ORIENTATION_ROTATE_90 -> orientationRotation = 90f
                            ExifInterface.ORIENTATION_ROTATE_180 -> orientationRotation = 180f
                            ExifInterface.ORIENTATION_ROTATE_270 -> orientationRotation = 270f
                            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> exifFlipH = true
                            ExifInterface.ORIENTATION_FLIP_VERTICAL -> exifFlipV = true
                            ExifInterface.ORIENTATION_TRANSPOSE -> { orientationRotation = 90f; exifFlipH = true }
                            ExifInterface.ORIENTATION_TRANSVERSE -> { orientationRotation = 270f; exifFlipH = true }
                        }
                    }
                }
                source?.let { bitmap ->
                    val matrix = Matrix().apply {
                        postRotate(orientationRotation + manualRotation.toFloat())
                        postScale(
                            (if (exifFlipH) -1f else 1f) * (if (flipHorizontal) -1f else 1f),
                            (if (exifFlipV) -1f else 1f) * (if (flipVertical) -1f else 1f),
                            bitmap.width / 2f, bitmap.height / 2f
                        )
                    }
                    Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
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

    var lightingExpanded by rememberSaveable { mutableStateOf(true) }
    var colorExpanded by rememberSaveable { mutableStateOf(true) }
    var colorMixExpanded by rememberSaveable { mutableStateOf(false) }
    var autoRetouchExpanded by rememberSaveable { mutableStateOf(true) }
    var effectsExpanded by rememberSaveable { mutableStateOf(false) }
    var detailExpanded by rememberSaveable { mutableStateOf(false) }
    var lutExpanded by rememberSaveable { mutableStateOf(false) }
    var videoLooksExpanded by rememberSaveable { mutableStateOf(true) }
    var curvesExpanded by rememberSaveable { mutableStateOf(false) }
    var masksExpanded by rememberSaveable { mutableStateOf(false) }
    var aiExpanded by rememberSaveable { mutableStateOf(false) }
    var selectedMobileTool by rememberSaveable { mutableStateOf("Editar") }
    var selectedMask by rememberSaveable { mutableStateOf("Pincel") }
    var maskMenuExpanded by rememberSaveable { mutableStateOf(false) }
    var maskTutorialOption by rememberSaveable { mutableStateOf<String?>(null) }
    var maskCreated by rememberSaveable { mutableStateOf(false) }
    var maskStatus by remember { mutableStateOf("Escolha uma máscara para começar.") }
    var colorRangeHue by rememberSaveable { mutableFloatStateOf(210f) }
    val currentMaskPoints = maskPoints.toList()
    LaunchedEffect(maskCreated, detailPreviewBitmap, selectedMask, currentMaskPoints, maskStart, maskEnd, brushSize, localMaskExposure, localMaskSaturation, localMaskContrast, localMaskTemperature, localMaskTint, localMaskHue, localMaskHighlights, localMaskShadows, localMaskWhites, localMaskBlacks, localMaskTexture, localMaskClarity, localMaskDehaze, localMaskSharpening, localMaskNoise, localMaskMoire, localMaskFringe, colorRangeHue) {
        val source = detailPreviewBitmap ?: mixPreviewBitmap ?: lutPreviewBitmap ?: previewBitmap
        val manual = selectedMask in listOf("Pincel", "Degradê linear", "Degradê radial")
        if (!maskCreated) {
            maskReady = false
            activeSelectionMask = null
            selectionOverlayBitmap = null
            maskedPreviewBitmap = null
            return@LaunchedEffect
        }
        maskedPreviewBitmap = if (source != null && (manual || selectedMask != "Intervalo de profundidade")) {
            withContext(Dispatchers.Default) {
                runCatching {
                    val longest = maxOf(source.width, source.height)
                    val working = if (longest > 1400) {
                        val ratio = 1400f / longest
                        Bitmap.createScaledBitmap(source, (source.width * ratio).toInt().coerceAtLeast(1), (source.height * ratio).toInt().coerceAtLeast(1), true)
                    } else source
                    val internalType = when (selectedMask) {
                        "Degradê linear" -> "Linear"
                        "Degradê radial" -> "Radial"
                        "Intervalo de cores" -> "Gama de cores"
                        else -> selectedMask
                    }
                    val selectionType = if (selectedMask == "Intervalo de cores") "Gama de cores" else selectedMask
                    val autoMask = if (manual) null else createAutomaticSelectionMask(context, working, selectionType, colorRangeHue)
                    if (!manual && autoMask == null) {
                        maskReady = false
                        activeSelectionMask = null
                        selectionOverlayBitmap = null
                        maskStatus = if (selectionType == "Intervalo de profundidade") "Esta máscara precisa de um mapa de profundidade." else "Não foi possível gerar a seleção. Tente outra foto ou outra máscara."
                        null
                    } else {
                        activeSelectionMask = autoMask?.first
                        selectionMaskWidth = autoMask?.second?.first ?: 0
                        selectionMaskHeight = autoMask?.second?.second ?: 0
                        maskReady = if (manual) {
                            if (selectedMask == "Pincel") currentMaskPoints.isNotEmpty() else maskStart != null && maskEnd != null
                        } else true
                        selectionOverlayBitmap = if (autoMask != null) withContext(Dispatchers.Default) {
                            createMaskOverlayBitmap(autoMask.first, autoMask.second.first, autoMask.second.second)
                        } else null
                        maskStatus = when (selectedMask) {
                            "Selecionar assunto", "Selecionar fundo" -> "Seleção de pessoa/fundo gerada pelo ML Kit."
                            "Selecionar céu" -> "Céu estimado por cor e posição; revise as bordas."
                            "Gama de cores", "Intervalo de cores" -> "Faixa de cor selecionada. Ajuste o matiz para refinar."
                            "Intervalo de luminosidade" -> "Sombras e realces selecionados."
                            else -> "Máscara manual aplicada."
                        }
                        applyLocalMask(working, internalType, currentMaskPoints, maskStart, maskEnd, brushSize,
                            localMaskExposure, localMaskSaturation, autoMask?.first, autoMask?.second?.first ?: 0, autoMask?.second?.second ?: 0, localMaskContrast, localMaskTemperature, localMaskTint, localMaskHue, localMaskHighlights, localMaskShadows, localMaskWhites, localMaskBlacks, localMaskTexture, localMaskClarity, localMaskDehaze, localMaskSharpening, localMaskNoise, localMaskMoire, localMaskFringe)
                    }
                }.getOrNull()
            }
        } else {
            if (selectedMask == "Intervalo de profundidade") maskStatus = "Intervalo de profundidade indisponível: a imagem não contém mapa de profundidade."
            null
        }
    }
    fun clearCurrentMask() {
        maskPoints.clear()
        maskStart = null
        maskEnd = null
    }
    fun applyLook(look: ColorLook) {
        selectedLook = look.name
        activeLut = null
        lutPreviewBitmap = null
        exposure = look.exposure
        contrast = look.contrast
        saturation = look.saturation
        temperature = look.temperature
        tint = look.tint
    }


    var showReferenceLut by rememberSaveable { mutableStateOf(false) }
    var layoutMode by rememberSaveable { mutableStateOf("Clássico") }
    var customOrder by rememberSaveable { mutableStateOf(listOf("Preview", "Ferramentas", "Ajustes")) }

    fun movePanel(name: String, direction: Int) {
        val from = customOrder.indexOf(name)
        val to = (from + direction).coerceIn(0, customOrder.lastIndex)
        if (from != to) customOrder = customOrder.toMutableList().also {
            val item = it.removeAt(from)
            it.add(to, item)
        }
    }

    @Composable
    fun previewPanel(modifier: Modifier = Modifier) {
        Box(
            modifier = modifier
                .then(
                    if (previewBitmap == null) Modifier.clickable {
                        mediaPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo))
                    } else Modifier
                )
                .background(Color(0xFF1B1D22), RoundedCornerShape(18.dp))
                .padding(6.dp),
            contentAlignment = Alignment.Center
        ) {
            if (previewBitmap != null) {
                val imageSource = aiProcessedBitmap ?: maskedPreviewBitmap ?: detailPreviewBitmap ?: mixPreviewBitmap ?: lutPreviewBitmap ?: previewBitmap
                val imageForDisplay = if (selectedMobileTool == "Cortar" && pendingCropAspect > 0f && imageSource != null) cropBitmapToAspect(imageSource, pendingCropAspect) else imageSource
                Image(
                    bitmap = imageForDisplay!!.asImageBitmap(),
                    contentDescription = "Pré-visualização da mídia selecionada",
                    modifier = Modifier.fillMaxSize()
                        .graphicsLayer(scaleX = previewScale, scaleY = previewScale, translationX = previewOffsetX, translationY = previewOffsetY)
                        .pointerInput(Unit) {
                            detectTransformGestures { _, pan, zoom, _ ->
                                val nextScale = (previewScale * zoom).coerceIn(1f, 5f)
                                previewScale = nextScale
                                if (nextScale > 1f) {
                                    previewOffsetX += pan.x
                                    previewOffsetY += pan.y
                                } else {
                                    previewOffsetX = 0f
                                    previewOffsetY = 0f
                                }
                            }
                        },
                    contentScale = ContentScale.Fit,
                    colorFilter = ColorFilter.colorMatrix(buildAdjustmentMatrix(exposure, contrast, saturation, temperature, tint, vibrance, curveMaster, curveRed, curveGreen, curveBlue, shadows, blacks, whites, highlights))
                )
                if (masksExpanded && maskReady && activeMaskTab.isBlank() && selectionOverlayBitmap != null) {
                    Image(
                        bitmap = selectionOverlayBitmap!!.asImageBitmap(),
                        contentDescription = "Área selecionada pela máscara",
                        modifier = Modifier.fillMaxSize().graphicsLayer(scaleX = previewScale, scaleY = previewScale, translationX = previewOffsetX, translationY = previewOffsetY),
                        contentScale = ContentScale.Fit,
                        alpha = 0.42f
                    )
                }
                if (masksExpanded && selectedKind == "Foto selecionada" && selectedMask in listOf("Pincel", "Degradê linear", "Degradê radial")) {
                    LocalMaskOverlay(
                        type = when (selectedMask) { "Degradê linear" -> "Linear"; "Degradê radial" -> "Radial"; else -> "Pincel" },
                        points = currentMaskPoints, start = maskStart, end = maskEnd,
                        brushRadius = brushSize,
                        onBrushPoint = { p -> maskPoints.add(p) },
                        onShapeStart = { p -> maskStart = p; maskEnd = p },
                        onShapeEnd = { p -> maskEnd = p }
                    )
                }
                if (tabletLayout) {
                    Column(
                        modifier = Modifier.align(Alignment.TopEnd)
                            .background(Color(0xCC101114), RoundedCornerShape(10.dp))
                            .padding(horizontal = 5.dp, vertical = 3.dp),
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text("GIRAR / ESPELHAR", color = Color(0xFFB7F36B), fontSize = 8.sp, fontWeight = FontWeight.Bold)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            TextButton(onClick = { manualRotation = (manualRotation - 90 + 360) % 360 }, modifier = Modifier.size(38.dp)) { Text("↶", color = Color.White, fontSize = 20.sp) }
                            TextButton(onClick = { manualRotation = (manualRotation + 90) % 360 }, modifier = Modifier.size(38.dp)) { Text("↷", color = Color.White, fontSize = 20.sp) }
                            TextButton(onClick = { flipHorizontal = !flipHorizontal }, modifier = Modifier.size(38.dp)) { Text("⇋", color = if (flipHorizontal) Color(0xFFB7F36B) else Color.White, fontSize = 20.sp) }
                            TextButton(onClick = { flipVertical = !flipVertical }, modifier = Modifier.size(38.dp)) { Text("⇵", color = if (flipVertical) Color(0xFFB7F36B) else Color.White, fontSize = 20.sp) }
                        }
                        TextButton(onClick = { manualRotation = 0; flipHorizontal = false; flipVertical = false }, modifier = Modifier.height(26.dp)) {
                            Text("Redefinir orientação", color = Color(0xFFB7F36B), fontSize = 9.sp)
                        }
                    }
    
                }
                if (selectedKind == "Vídeo selecionado") {
                    Text("VÍDEO • MINIATURA", modifier = Modifier.align(Alignment.BottomStart)
                        .background(Color(0xCC101114), RoundedCornerShape(8.dp)).padding(8.dp),
                        color = Color.White, fontSize = 11.sp)
                }
            } else {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("＋", color = Color(0xFFB7F36B), fontSize = 42.sp)
                    Text("Escolha uma foto ou vídeo", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                    Text("Sua prévia aparecerá aqui", color = Color(0xFF858A94), fontSize = 12.sp)
                }
            }
        }
    }

    @Composable
    fun mediaPanel(modifier: Modifier = Modifier) {
        // A seleção de mídia é feita diretamente pelo quadro principal de pré-visualização.
    }

    @Composable
    fun looksPanel(modifier: Modifier = Modifier) {
        Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            LutLibraryPanel(source = previewBitmap, selectedName = selectedLook, savedPresets = savedPresets) { preset ->
                applyLook(ColorLook(preset.name, preset.exposure, preset.contrast, preset.saturation, preset.temperature, preset.tint))
            }
        }
    }

    @Composable
    fun adjustmentsPanel(modifier: Modifier = Modifier) {
        Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("AJUSTES DE COR", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.weight(1f))
                TextButton(onClick = { applyLook(professionalLooks.first()) }) {
                    Text("Redefinir", color = Color(0xFFB7F36B), fontSize = 12.sp)
                }
            }
            AdjustmentRow("Exposição", exposure, -2f..2f, { exposure = it; selectedLook = "Personalizado" }, "%.1f")
            AdjustmentRow("Contraste", contrast, 0f..2f, { contrast = it; selectedLook = "Personalizado" }, "%.2f")
            AdjustmentRow("Saturação", saturation, 0f..2f, { saturation = it; selectedLook = "Personalizado" }, "%.2f")
            AdjustmentRow("Temperatura", temperature, -100f..100f, { temperature = it; selectedLook = "Personalizado" }, "%.0f")
            AdjustmentRow("Matiz", tint, -100f..100f, { tint = it; selectedLook = "Personalizado" }, "%.0f")
        }
    }

    var selectedAiTool by rememberSaveable { mutableStateOf("Selecionar assunto") }

    @Composable
    fun toolsPanel(modifier: Modifier = Modifier) {
        Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (selectedMobileTool != "Máscara") {
            mediaPanel()
            AccordionSection("ILUMINAÇÃO", "Exposição, contraste, sombras e realces", lightingExpanded, { lightingExpanded = !lightingExpanded }) {
                AdjustmentRow("Exposição", exposure, -2f..2f, { exposure = it; selectedLook = "Personalizado" }, "%.1f")
                AdjustmentRow("Contraste", contrast, 0f..2f, { contrast = it; selectedLook = "Personalizado" }, "%.2f")
                AdjustmentRow("Sombras", shadows, -1f..1f, { shadows = it; selectedLook = "Personalizado" }, "%.2f", accent = Color(0xFF38BDF8))
                AdjustmentRow("Pretos", blacks, -1f..1f, { blacks = it; selectedLook = "Personalizado" }, "%.2f", accent = Color(0xFF64748B))
                AdjustmentRow("Brancos", whites, -1f..1f, { whites = it; selectedLook = "Personalizado" }, "%.2f", accent = Color(0xFFE5E7EB))
                AdjustmentRow("Realces", highlights, -1f..1f, { highlights = it; selectedLook = "Personalizado" }, "%.2f", accent = Color(0xFFFBBF24))
            }
            AccordionSection("COR", "Saturação, vivacidade, temperatura e matiz", colorExpanded, { colorExpanded = !colorExpanded }) {
                Text("CORREÇÃO MANUAL • PRÉVIA EM TEMPO REAL", color = Color(0xFFB7F36B), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                Text("Os ajustes abaixo atualizam a imagem selecionada imediatamente.", color = Color(0xFF858A94), fontSize = 10.sp)
                Text("INTENSIDADE E EQUILÍBRIO", color = Color(0xFFB7F36B), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                GradientAdjustmentRow("Saturação", saturation, 0f..2f, { saturation = it; selectedLook = "Personalizado" }, "%.2f",
                    listOf(Color(0xFF888888), Color(0xFFBFC5C2), Color(0xFF8BCB65), Color(0xFF55B96A), Color(0xFFE6D34D), Color(0xFFF39A35), Color(0xFFE34B3F)))
                AdjustmentRow("Vibração", vibrance, -1f..1f, { vibrance = it; selectedLook = "Personalizado" }, "%.2f", accent = Color(0xFFA3E635))
                GradientAdjustmentRow("Temperatura", temperature, -100f..100f, { temperature = it; selectedLook = "Personalizado" }, "%.0f",
                    listOf(Color(0xFF2878D0), Color(0xFF78BCEB), Color(0xFFE7E8D5), Color(0xFFFFD34E), Color(0xFFFFA51F)))
                GradientAdjustmentRow("Matiz", tint, -100f..100f, { tint = it; selectedLook = "Personalizado" }, "%.0f",
                    listOf(Color(0xFF35A853), Color(0xFF79C96B), Color(0xFFE0C66A), Color(0xFFB18BD5), Color(0xFF7950B8)))
                AccordionSection("CURVAS RGB", "Curva mestre e canais individuais", curvesExpanded, { curvesExpanded = !curvesExpanded }) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        listOf("Mestre", "R", "G", "B").forEach { channel ->
                            val active = activeCurveChannel == channel
                            val tintColor = when(channel) { "R" -> Color(0xFFEF4444); "G" -> Color(0xFF22C55E); "B" -> Color(0xFF3B82F6); else -> Color(0xFFB7F36B) }
                            TextButton(onClick = { activeCurveChannel = channel }, modifier = Modifier.weight(1f).background(if (active) tintColor else Color(0xFF252830), RoundedCornerShape(8.dp))) {
                                Text(channel, color = if (active) Color(0xFF101114) else Color.White, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    val points = when(activeCurveChannel) { "R" -> curveRedPoints; "G" -> curveGreenPoints; "B" -> curveBluePoints; else -> curveMasterPoints }
                    val channelColor = when(activeCurveChannel) { "R" -> Color(0xFFEF4444); "G" -> Color(0xFF22C55E); "B" -> Color(0xFF3B82F6); else -> Color(0xFFB7F36B) }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Gráfico", "Deslizantes").forEach { mode ->
                            TextButton(onClick = { curveControlMode = mode }, modifier = Modifier.weight(1f).background(if (curveControlMode == mode) Color(0xFF343943) else Color(0xFF202329), RoundedCornerShape(8.dp))) {
                                Text(mode, color = if (curveControlMode == mode) channelColor else Color.White, fontSize = 10.sp)
                            }
                        }
                    }
                    if (curveControlMode == "Gráfico") {
                        InteractiveCurveGraph(points, channelColor) { index, value ->
                            points[index] = value
                            val delta = (points.mapIndexed { i, v -> v - i / 4f }.average().toFloat() * 0.8f).coerceIn(-0.5f, 0.5f)
                            when(activeCurveChannel) { "R" -> curveRed = 1f + delta; "G" -> curveGreen = 1f + delta; "B" -> curveBlue = 1f + delta; else -> curveMaster = 1f + delta }
                            selectedLook = "Personalizado"
                        }
                    } else {
                        listOf("Sombras", "Escuros", "Médios", "Claros", "Realces").forEachIndexed { index, label ->
                            AdjustmentRow(label, points[index], 0f..1f, { value ->
                                points[index] = value
                                val delta = (points.mapIndexed { i, v -> v - i / 4f }.average().toFloat() * 0.8f).coerceIn(-0.5f, 0.5f)
                                when(activeCurveChannel) { "R" -> curveRed = 1f + delta; "G" -> curveGreen = 1f + delta; "B" -> curveBlue = 1f + delta; else -> curveMaster = 1f + delta }
                                selectedLook = "Personalizado"
                            }, "%.2f", accent = channelColor)
                        }
                    }
                    Text("Gráfico e deslizantes editam os mesmos cinco pontos e permanecem sincronizados.", color = Color(0xFF858A94), fontSize = 10.sp)
                    TextButton(onClick = {
                        curveMaster = 1f; curveRed = 1f; curveGreen = 1f; curveBlue = 1f
                        listOf(curveMasterPoints, curveRedPoints, curveGreenPoints, curveBluePoints).forEach { list -> for (i in 0..4) list[i] = i / 4f }
                    }) { Text("Redefinir curvas", color = Color(0xFFB7F36B)) }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = {
                        applyLook(professionalLooks.first())
                        vibrance = 0f
                        curveMaster = 1f; curveRed = 1f; curveGreen = 1f; curveBlue = 1f
                    }) { Text("Redefinir ajustes", color = Color(0xFFB7F36B)) }
                }
            }
            AccordionSection("RETOQUE AUTOMÁTICO", "Tratamento profissional em um toque, sem IA", autoRetouchExpanded, { autoRetouchExpanded = !autoRetouchExpanded }) {
                Text("PROCESSAMENTO LOCAL • NÃO USA IA NEM INTERNET", color = Color(0xFFB7F36B), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                Text("Escolha a intensidade e aplique uma melhoria automática na foto.", color = Color(0xFF858A94), fontSize = 11.sp)
                AdjustmentRow("Intensidade", autoRetouchStrength, 0f..100f, { autoRetouchStrength = it }, "%.0f")
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Button(
                        onClick = {
                            val source = previewBitmap
                            if (source != null && !autoRetouchProcessing) {
                                autoRetouchProcessing = true
                                autoRetouchStatus = "Limpando pele..."
                                aiScope.launch {
                                    val result = withContext(Dispatchers.Default) { runCatching { applyAutoRetouch(source, autoRetouchStrength / 100f, "skin") }.getOrNull() }
                                    aiProcessedBitmap = result
                                    autoRetouchStatus = if (result != null) "Limpeza de pele aplicada." else "Não foi possível processar esta foto."
                                    autoRetouchProcessing = false
                                }
                            } else autoRetouchStatus = "Selecione uma foto primeiro."
                        }, modifier = Modifier.weight(1f), enabled = !autoRetouchProcessing
                    ) { Text("Limpeza de pele", fontSize = 10.sp) }
                    Button(
                        onClick = {
                            val source = previewBitmap
                            if (source != null && !autoRetouchProcessing) {
                                autoRetouchProcessing = true
                                autoRetouchStatus = "Aplicando nitidez..."
                                aiScope.launch {
                                    val result = withContext(Dispatchers.Default) { runCatching { applyAutoRetouch(source, autoRetouchStrength / 100f, "sharp") }.getOrNull() }
                                    aiProcessedBitmap = result
                                    autoRetouchStatus = if (result != null) "Nitidez inteligente aplicada." else "Não foi possível processar esta foto."
                                    autoRetouchProcessing = false
                                }
                            } else autoRetouchStatus = "Selecione uma foto primeiro."
                        }, modifier = Modifier.weight(1f), enabled = !autoRetouchProcessing
                    ) { Text("Nitidez inteligente", fontSize = 10.sp) }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Button(
                        onClick = {
                            val source = previewBitmap
                            if (source != null && !autoRetouchProcessing) {
                                autoRetouchProcessing = true
                                autoRetouchStatus = "Reduzindo ruído..."
                                aiScope.launch {
                                    val result = withContext(Dispatchers.Default) { runCatching { applyAutoRetouch(source, autoRetouchStrength / 100f, "noise") }.getOrNull() }
                                    aiProcessedBitmap = result
                                    autoRetouchStatus = if (result != null) "Redução de ruído aplicada." else "Não foi possível processar esta foto."
                                    autoRetouchProcessing = false
                                }
                            } else autoRetouchStatus = "Selecione uma foto primeiro."
                        }, modifier = Modifier.weight(1f), enabled = !autoRetouchProcessing
                    ) { Text("Redução de ruído", fontSize = 10.sp) }
                    Button(
                        onClick = {
                            val source = previewBitmap
                            if (source != null && !autoRetouchProcessing) {
                                autoRetouchProcessing = true
                                autoRetouchStatus = "Executando retoque profissional..."
                                aiScope.launch {
                                    val result = withContext(Dispatchers.Default) { runCatching { applyAutoRetouch(source, autoRetouchStrength / 100f, "pro") }.getOrNull() }
                                    aiProcessedBitmap = result
                                    autoRetouchStatus = if (result != null) "Retoque profissional aplicado." else "Não foi possível processar esta foto."
                                    autoRetouchProcessing = false
                                }
                            } else autoRetouchStatus = "Selecione uma foto primeiro."
                        }, modifier = Modifier.weight(1f), enabled = !autoRetouchProcessing
                    ) { Text("Retoque profissional", fontSize = 10.sp) }
                }
                Text(if (autoRetouchProcessing) "Processando..." else autoRetouchStatus, color = Color(0xFFB7F36B), fontSize = 11.sp)
                TextButton(onClick = { aiProcessedBitmap = null; autoRetouchStatus = "Retoque removido; prévia original restaurada." }) {
                    Text("Remover retoque", color = Color(0xFFB7F36B))
                }
            }
            AccordionSection("EFEITOS", "Textura, atmosfera, vinheta e granulado", effectsExpanded, { effectsExpanded = !effectsExpanded }) {
                Text("PRESENÇA E ATMOSFERA", color = Color(0xFFB7F36B), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                AdjustmentRow("Textura", texture, -100f..100f, { texture = it }, "%.0f")
                AdjustmentRow("Claridade", clarity, -100f..100f, { clarity = it }, "%.0f")
                AdjustmentRow("Desembaçar", dehaze, -100f..100f, { dehaze = it }, "%.0f")
                Text("VINHETA E GRANULADO", color = Color(0xFFB7F36B), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                AdjustmentRow("Vinheta", vignette, -100f..100f, { vignette = it }, "%.0f")
                AdjustmentRow("Granulado", grain, 0f..100f, { grain = it }, "%.0f")
                Text("BRILHO", color = Color(0xFFB7F36B), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                AdjustmentRow("Intensidade", glowIntensity, 0f..100f, { glowIntensity = it }, "%.0f")
                AdjustmentRow("Fluorescência", glowFluorescence, 0f..100f, { glowFluorescence = it }, "%.0f")
                AdjustmentRow("Difusão", glowDiffusion, 0f..100f, { glowDiffusion = it }, "%.0f")
                AdjustmentRow("Irradiação", glowIrradiation, 0f..100f, { glowIrradiation = it }, "%.0f")
                AdjustmentRow("Movimento", glowMotion, 0f..100f, { glowMotion = it }, "%.0f")
                TextButton(onClick = {
                    texture = 0f; clarity = 0f; dehaze = 0f; vignette = 0f; grain = 0f
                    glowIntensity = 0f; glowFluorescence = 0f; glowDiffusion = 0f; glowIrradiation = 0f; glowMotion = 0f
                }) { Text("Redefinir efeitos", color = Color(0xFFB7F36B)) }
            }
            AccordionSection("DETALHE", "Nitidez e redução de ruído", detailExpanded, { detailExpanded = !detailExpanded }) {
                Text("NITIDEZ", color = Color(0xFFB7F36B), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                AdjustmentRow("Intensidade", sharpening, 0f..100f, { sharpening = it }, "%.0f")
                Text("REDUÇÃO DE RUÍDO", color = Color(0xFFB7F36B), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                AdjustmentRow("Ruído", noiseReduction, 0f..100f, { noiseReduction = it }, "%.0f")
                AdjustmentRow("Ruído de cor", colorNoise, 0f..100f, { colorNoise = it }, "%.0f")
                Text("AJUSTE FINO", color = Color(0xFFB7F36B), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                AdjustmentRow("Detalhe", detailAmount, 0f..100f, { detailAmount = it }, "%.0f")
                AdjustmentRow("Suavidade", detailSmoothness, 0f..100f, { detailSmoothness = it }, "%.0f")
                TextButton(onClick = {
                    sharpening = 0f; noiseReduction = 0f; colorNoise = 0f; detailAmount = 50f; detailSmoothness = 50f
                }) { Text("Redefinir detalhe", color = Color(0xFFB7F36B)) }
            }
            AccordionSection("MIX DE CORES", "Ajuste individual de oito faixas de cor", colorMixExpanded, { colorMixExpanded = !colorMixExpanded }) {
                val mixNames = listOf("Vermelho", "Laranja", "Amarelo", "Verde", "Azul-piscina", "Azul", "Violeta", "Rosa")
                val mixColors = listOf(Color(0xFFEF4444), Color(0xFFF97316), Color(0xFFEAB308), Color(0xFF22C55E), Color(0xFF22D3EE), Color(0xFF3B82F6), Color(0xFF8B5CF6), Color(0xFFEC4899))
                Text("SELECIONE UMA COR", color = Color(0xFFB7F36B), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    mixNames.forEachIndexed { index, name ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f).clickable { selectedMixColor = index }) {
                            Box(Modifier.size(25.dp).background(mixColors[index], RoundedCornerShape(50))
                                .then(if (selectedMixColor == index) Modifier.padding(3.dp).background(mixColors[index], RoundedCornerShape(50)) else Modifier))
                            Text(name, color = if (selectedMixColor == index) Color(0xFFB7F36B) else Color(0xFF858A94), fontSize = 7.sp, maxLines = 1)
                        }
                    }
                }
                Text(mixNames[selectedMixColor].uppercase(), color = mixColors[selectedMixColor], fontSize = 11.sp, fontWeight = FontWeight.Bold)
                val base = mixColors[selectedMixColor]
                GradientAdjustmentRow("Matiz", mixHue[selectedMixColor].floatValue, -100f..100f, { mixHue[selectedMixColor].floatValue = it; selectedLook = "Personalizado" }, "%.0f",
                    listOf(base, Color(0xFFB7F36B), Color(0xFFB18BD5), base))
                GradientAdjustmentRow("Saturação", mixSaturation[selectedMixColor].floatValue, -100f..100f, { mixSaturation[selectedMixColor].floatValue = it; selectedLook = "Personalizado" }, "%.0f",
                    listOf(Color(0xFF777777), base.copy(alpha = 0.35f), base, base.copy(red = (base.red * 0.72f).coerceIn(0f,1f), green = (base.green * 0.72f).coerceIn(0f,1f), blue = (base.blue * 0.72f).coerceIn(0f,1f))))
                GradientAdjustmentRow("Luminância", mixLuminance[selectedMixColor].floatValue, -100f..100f, { mixLuminance[selectedMixColor].floatValue = it; selectedLook = "Personalizado" }, "%.0f",
                    listOf(Color(0xFF17191D), base.copy(alpha = 0.55f), base, Color.White))
                Text("Os ajustes afetam principalmente a faixa da cor selecionada e atualizam a prévia.", color = Color(0xFF858A94), fontSize = 10.sp)
                TextButton(onClick = { mixHue[selectedMixColor].floatValue = 0f; mixSaturation[selectedMixColor].floatValue = 0f; mixLuminance[selectedMixColor].floatValue = 0f }) {
                    Text("Redefinir " + mixNames[selectedMixColor], color = Color(0xFFB7F36B))
                }
            }
            AccordionSection("BIBLIOTECA DE LUTs", "Looks e presets para aplicar à imagem", lutExpanded, { lutExpanded = !lutExpanded }) {
                looksPanel()
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(onClick = { lutPicker.launch(arrayOf("*/*")) }, modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF30343C), contentColor = Color.White)) { Text("Importar .CUBE", fontSize = 11.sp) }
                    Button(onClick = { lutSaver.launch("AG-PhotoLab-${selectedLook.replace(" ", "-")}.cube") }, modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFB7F36B), contentColor = Color(0xFF101114))) { Text("Criar / Exportar", fontSize = 11.sp) }
                }
                Text(lutStatus, color = Color(0xFF858A94), fontSize = 10.sp)
            }
            AccordionSection("AG VIDEO LOOKS", "22 looks exclusivos • prévias animadas", videoLooksExpanded, { videoLooksExpanded = !videoLooksExpanded }) {
                if (selectedKind == "Vídeo selecionado") {
                    VideoLutLibraryPanel(source = previewBitmap, selectedName = selectedVideoLook) { preset ->
                        selectedVideoLook = preset.name
                        selectedLook = preset.name
                        activeLut = null
                        lutPreviewBitmap = null
                        exposure = preset.exposure
                        contrast = preset.contrast
                        saturation = preset.saturation
                        temperature = preset.temperature
                        tint = preset.tint
                        lutStatus = "Look de vídeo ativo na prévia: ${preset.name}"
                    }
                    Text("As miniaturas têm animação de demonstração. A aplicação quadro a quadro e a exportação do vídeo completo ainda precisam do renderizador de vídeo.", color = Color(0xFF858A94), fontSize = 10.sp)
                } else {
                    Text("Selecione um vídeo para abrir os 22 looks autorais com prévias animadas. Esta biblioteca é exclusiva para vídeo.", color = Color(0xFFB7F36B), fontSize = 11.sp)
                }
            }

            }
            AccordionSection("MÁSCARAS", "Seleções locais e automáticas", masksExpanded, { masksExpanded = !masksExpanded }) {
                val maskGroups = listOf(
                    listOf("Selecionar assunto" to "♙", "Selecionar céu" to "☁", "Selecionar fundo" to "▧"),
                    listOf("Pincel" to "✎", "Degradê linear" to "▱", "Degradê radial" to "◉"),
                    listOf("Gama de cores" to "◍", "Intervalo de cores" to "◌")
                )
                Column(
                    Modifier.fillMaxWidth().background(Color(0xFF1B1E24), RoundedCornerShape(12.dp)).padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("Criar máscara", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                            Text(if (maskCreated) "Ferramenta: $selectedMask" else "Escolha uma ferramenta para começar", color = Color(0xFF9298A2), fontSize = 10.sp)
                        }
                        TextButton(
                            onClick = { maskMenuExpanded = !maskMenuExpanded },
                            modifier = Modifier.size(44.dp).background(Color(0xFFB7F36B), RoundedCornerShape(10.dp))
                        ) { Text(if (maskMenuExpanded) "−" else "⊕", color = Color(0xFF101114), fontSize = 25.sp, fontWeight = FontWeight.Bold) }
                    }
                    if (maskMenuExpanded) {
                        maskGroups.forEachIndexed { groupIndex, group ->
                            if (groupIndex > 0) androidx.compose.material3.Divider(color = Color(0xFF414650), thickness = 1.dp)
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                group.forEach { (option, glyph) ->
                                    TextButton(
                                        onClick = { maskTutorialOption = option },
                                        modifier = Modifier.fillMaxWidth(),
                                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp, vertical = 5.dp)
                                    ) {
                                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                            Text(glyph, color = Color(0xFFB7F36B), fontSize = 21.sp, modifier = Modifier.width(28.dp))
                                            Text(option, color = Color.White, fontSize = 12.sp)
                                            Spacer(Modifier.weight(1f))
                                            Text("›", color = Color(0xFF9298A2), fontSize = 20.sp)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                val maskTabs = listOf("Luz" to "☼", "Cor" to "◉", "Efeito" to "✧", "Detalhes" to "◇", "Ótica" to "◎")
                Text("AJUSTES DA MÁSCARA", color = Color(0xFFB7F36B), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                Text(if (maskReady) "Selecione uma categoria para abrir seus controles." else "As categorias ficam disponíveis após a seleção da área.", color = Color(0xFF858A94), fontSize = 10.sp)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    maskTabs.forEach { (tab, glyph) ->
                        Column(
                            Modifier.weight(1f).background(if (activeMaskTab == tab && maskReady) Color(0xFF343B2D) else Color(0xFF20242B), RoundedCornerShape(8.dp))
                                .clickable(enabled = maskReady) { if (maskReady) activeMaskTab = tab }.padding(vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(glyph, color = if (!maskReady) Color(0xFF555B65) else if (activeMaskTab == tab) Color(0xFFB7F36B) else Color(0xFFB8BEC8), fontSize = 19.sp)
                            Text(tab, color = if (!maskReady) Color(0xFF666C76) else if (activeMaskTab == tab) Color(0xFFB7F36B) else Color.White, fontSize = 9.sp, fontWeight = if (activeMaskTab == tab) FontWeight.Bold else FontWeight.Normal)
                        }
                    }
                }
                if (maskCreated) {
                    Text(maskStatus, color = if (maskReady) Color(0xFFB7F36B) else Color(0xFFFFC46B), fontSize = 10.sp)
                    if (selectedMask == "Pincel") {
                        Text("Pincele diretamente sobre a foto para definir a área.", color = Color.White, fontSize = 11.sp)
                        AdjustmentRow("Tamanho", brushSize, 0.01f..0.12f, { brushSize = it }, "%.2f")
                    } else if (selectedMask == "Degradê linear" || selectedMask == "Degradê radial") {
                        Text("Arraste na foto para posicionar e dimensionar o degradê.", color = Color.White, fontSize = 11.sp)
                    } else if (selectedMask == "Gama de cores" || selectedMask == "Intervalo de cores") {
                        Text("Ajuste o matiz para definir a faixa de cores que será selecionada.", color = Color.White, fontSize = 10.sp)
                        AdjustmentRow("Matiz da seleção", colorRangeHue, 0f..360f, { colorRangeHue = it }, "%.0f°")
                    } else {
                        Text("A seleção é calculada automaticamente. Os ajustes abaixo afetam somente a área selecionada.", color = Color.White, fontSize = 10.sp)
                    }
                    if (maskReady && activeMaskTab.isNotBlank()) Column(
                        Modifier.fillMaxWidth().background(Color(0xFF20242B), RoundedCornerShape(10.dp)).padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        when (activeMaskTab) {
                            "Luz" -> {
                                AdjustmentRow("Exposição", localMaskExposure, -2f..2f, { localMaskExposure = it }, "%.1f")
                                AdjustmentRow("Contraste", localMaskContrast, 0f..2f, { localMaskContrast = it }, "%.2f")
                                AdjustmentRow("Realces", localMaskHighlights, -100f..100f, { localMaskHighlights = it }, "%.0f")
                                AdjustmentRow("Sombras", localMaskShadows, -100f..100f, { localMaskShadows = it }, "%.0f")
                                AdjustmentRow("Brancos", localMaskWhites, -100f..100f, { localMaskWhites = it }, "%.0f")
                                AdjustmentRow("Pretos", localMaskBlacks, -100f..100f, { localMaskBlacks = it }, "%.0f")
                            }
                            "Cor" -> {
                                AdjustmentRow("Temperatura", localMaskTemperature, -100f..100f, { localMaskTemperature = it }, "%.0f")
                                AdjustmentRow("Matiz", localMaskTint, -100f..100f, { localMaskTint = it }, "%.0f")
                                AdjustmentRow("Saturação", localMaskSaturation, 0f..2f, { localMaskSaturation = it }, "%.2f")
                                AdjustmentRow("Matiz de cor", localMaskHue, -180f..180f, { localMaskHue = it }, "%.0f°")
                            }
                            "Efeito" -> {
                                AdjustmentRow("Textura", localMaskTexture, -100f..100f, { localMaskTexture = it }, "%.0f")
                                AdjustmentRow("Claridade", localMaskClarity, -100f..100f, { localMaskClarity = it }, "%.0f")
                                AdjustmentRow("Desembaçar", localMaskDehaze, -100f..100f, { localMaskDehaze = it }, "%.0f")
                            }
                            "Detalhes" -> {
                                AdjustmentRow("Nitidez", localMaskSharpening, 0f..100f, { localMaskSharpening = it }, "%.0f")
                                AdjustmentRow("Redução de ruído", localMaskNoise, 0f..100f, { localMaskNoise = it }, "%.0f")
                            }
                            "Ótica" -> {
                                AdjustmentRow("Reduzir moiré", localMaskMoire, 0f..100f, { localMaskMoire = it }, "%.0f")
                                AdjustmentRow("Remover bordas", localMaskFringe, 0f..100f, { localMaskFringe = it }, "%.0f")
                            }
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        TextButton(onClick = { clearCurrentMask(); maskedPreviewBitmap = null; selectionOverlayBitmap = null; activeSelectionMask = null; maskReady = false; maskCreated = false; activeMaskTab = "" }) { Text("Limpar máscara", color = Color(0xFFB7F36B)) }
                        TextButton(onClick = {
                            localMaskExposure = 0f; localMaskSaturation = 1f; localMaskContrast = 1f
                            localMaskTemperature = 0f; localMaskTint = 0f; localMaskHue = 0f
                            localMaskHighlights = 0f; localMaskShadows = 0f; localMaskWhites = 0f; localMaskBlacks = 0f
                            localMaskTexture = 0f; localMaskClarity = 0f; localMaskDehaze = 0f
                            localMaskSharpening = 0f; localMaskNoise = 0f; localMaskMoire = 0f; localMaskFringe = 0f
                            brushSize = 0.045f
                        }) { Text("Redefinir ajustes", color = Color(0xFFB7F36B)) }
                    }
                    Text(if (selectedKind == "Foto selecionada") "Máscara ativa: $selectedMask" else "Abra uma foto para usar as máscaras.", color = Color(0xFF858A94), fontSize = 10.sp)
                }
                maskTutorialOption?.let { option ->
                    val description = when (option) {
                        "Selecionar assunto" -> "Identifica a pessoa ou o objeto principal da foto e cria uma seleção ao redor dele."
                        "Selecionar céu" -> "Seleciona a região do céu para permitir ajustes independentes no azul, nas nuvens e na luminosidade."
                        "Selecionar fundo" -> "Separa a pessoa do cenário e seleciona o fundo para edição independente."
                        "Pincel" -> "Pinte diretamente sobre a foto para adicionar ou definir manualmente a área da máscara."
                        "Degradê linear" -> "Arraste sobre a imagem para criar uma transição gradual em linha reta."
                        "Degradê radial" -> "Crie uma área circular ou oval com transição suave para destacar uma região."
                        "Gama de cores" -> "Escolha uma faixa de matiz para selecionar áreas que tenham cores semelhantes."
                        else -> "Defina uma faixa de cores pelo matiz para selecionar regiões semelhantes na imagem."
                    }
                    val glyph = maskGroups.flatten().first { it.first == option }.second
                    AlertDialog(
                        onDismissRequest = { maskTutorialOption = null },
                        title = { Text("Criar máscara") },
                        text = {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Box(
                                    Modifier.fillMaxWidth().height(132.dp).background(Color(0xFF20252D), RoundedCornerShape(12.dp)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(glyph, color = Color(0xFFB7F36B), fontSize = 64.sp)
                                }
                                Text(option, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                Text(description, color = Color(0xFFB8BEC8), fontSize = 12.sp)
                                Text("Depois de criar, você poderá ajustar a máscara diretamente na foto.", color = Color(0xFF9298A2), fontSize = 10.sp)
                            }
                        },
                        confirmButton = {
                            Button(onClick = {
                                if (previewBitmap == null || selectedKind != "Foto selecionada") {
                                    maskStatus = "Selecione uma foto antes de criar a máscara."
                                } else {
                                selectedMask = option
                                clearCurrentMask()
                                maskedPreviewBitmap = null
                                selectionOverlayBitmap = null
                                activeSelectionMask = null
                                maskReady = false
                                activeMaskTab = ""
                                maskCreated = true
                                maskMenuExpanded = false
                                maskTutorialOption = null
                                }
                            }, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFB7F36B), contentColor = Color(0xFF101114))) {
                                Text("Criar")
                            }
                        },
                        dismissButton = { TextButton(onClick = { maskTutorialOption = null }) { Text("Voltar") } }
                    )
                }
            }
            AccordionSection("FERRAMENTAS DE IA", "Segmentação real de pessoas e efeitos inteligentes", aiExpanded, { aiExpanded = !aiExpanded }) {
                AiEffectsStudio(
                    onBack = {},
                    sourceBitmap = previewBitmap,
                    embedded = true,
                    onApplyEffect = { effect, strength ->
                        if (selectedKind != "Foto selecionada" || previewBitmap == null) {
                            aiStatus = "Selecione uma foto antes de executar este efeito."
                        } else {
                            aiScope.launch {
                                aiProcessing = true
                                aiStatus = "A IA está identificando a pessoa e separando o fundo..."
                                try {
                                    val result = AiEngineRouter.processPhoto(context, previewBitmap!!, effect, strength)
                                    aiProcessedBitmap = result
                                    aiStatus = "Concluído: $effect. A prévia já mostra o resultado."
                                } catch (error: Exception) {
                                    aiStatus = "Não foi possível processar: ${error.message ?: "tente outra foto"}"
                                } finally {
                                    aiProcessing = false
                                }
                            }
                        }
                    }
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (aiProcessing) androidx.compose.material3.CircularProgressIndicator(
                        modifier = Modifier.size(18.dp), color = Color(0xFFB7F36B), strokeWidth = 2.dp
                    )
                    Text(aiStatus, color = if (aiProcessing) Color(0xFFB7F36B) else Color(0xFF858A94), fontSize = 10.sp)
                }
                TextButton(onClick = { aiProcessedBitmap = null; aiStatus = "Prévia original restaurada." }) {
                    Text("Restaurar foto original", color = Color(0xFFB7F36B))
                }
            }
            Text("A prévia aplica Mix de Cores, nitidez, redução de ruído e efeitos compatíveis. A exportação em resolução total será refinada em etapa própria.", color = Color(0xFF858A94), fontSize = 10.sp)
        }
    }

    if (showReferenceLut) {
        ReferenceLutStudio(onBack = { showReferenceLut = false })
    } else {
    Surface(modifier = Modifier.fillMaxSize(), color = Color(0xFF101114)) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val tablet = maxWidth >= 700.dp
            tabletLayout = tablet
            Column(Modifier.fillMaxSize().padding(horizontal = if (tablet) 16.dp else 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("AG PHOTOLAB", color = Color(0xFFB7F36B), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        Text("Estúdio de imagem", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            TextButton(onClick = { showReferenceLut = true }) { Text("LUT IA", color = Color(0xFFB7F36B), fontWeight = FontWeight.Bold) }
                            Text("0.7.0", color = Color(0xFF858A94), fontSize = 12.sp)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box {
                                TextButton(onClick = { mobileMenuExpanded = true }, modifier = Modifier.size(36.dp)) { Text("⋮", color = Color.White, fontSize = 23.sp) }
                                DropdownMenu(expanded = mobileMenuExpanded, onDismissRequest = { mobileMenuExpanded = false }) {
                                    DropdownMenuItem(text = { Text("Salvar cópia no dispositivo") }, onClick = { mobileMenuExpanded = false; exportDialogOpen = true })
                                    DropdownMenuItem(text = { Text("Criar predefinição") }, onClick = {
                                        mobileMenuExpanded = false
                                        newPresetName = selectedLook.takeIf { it != "Original" && it != "Personalizado" }.orEmpty()
                                        savePresetDialogOpen = true
                                    })
                                    DropdownMenuItem(text = { Text("Copiar configurações") }, onClick = {
                                        mobileMenuExpanded = false
                                        val value = "Exposição=$exposure; Contraste=$contrast; Saturação=$saturation; Temperatura=$temperature; Matiz=$tint; Vibração=$vibrance"
                                        val clipboard = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                                        clipboard.setPrimaryClip(android.content.ClipData.newPlainText("Configurações AG-PhotoLab", value))
                                        exportStatus = "Configurações copiadas."
                                    })
                                }
                            }
                            TextButton(onClick = { exportDialogOpen = true }, modifier = Modifier.size(36.dp)) { Text("⇩", color = Color.White, fontSize = 20.sp) }
                            TextButton(onClick = { shareDialogOpen = true }, modifier = Modifier.size(36.dp)) { Text("↗", color = Color.White, fontSize = 21.sp) }
                        }
                    }
                }
                if (savePresetDialogOpen) {
                    AlertDialog(
                        onDismissRequest = { savePresetDialogOpen = false },
                        title = { Text("Salvar predefinição") },
                        text = {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Salve os ajustes atuais para reutilizar em outras fotos.", color = Color(0xFF9298A2), fontSize = 12.sp)
                                androidx.compose.material3.OutlinedTextField(value = newPresetName, onValueChange = { newPresetName = it.take(32) }, label = { Text("Nome da predefinição") }, singleLine = true)
                            }
                        },
                        confirmButton = {
                            TextButton(onClick = {
                                val name = newPresetName.trim()
                                if (name.isNotEmpty()) {
                                    val preset = LutPreset(name, "PREDEFINIÇÕES", exposure, contrast, saturation, temperature, tint)
                                    savedPresets.removeAll { it.name.equals(name, ignoreCase = true) }
                                    savedPresets.add(0, preset)
                                    val records = savedPresets.map { listOf(it.name.replace("|", " "), it.exposure, it.contrast, it.saturation, it.temperature, it.tint).joinToString("|") }.toSet()
                                    context.getSharedPreferences("ag_photolab_presets", android.content.Context.MODE_PRIVATE).edit().putStringSet("items", records).apply()
                                    lutStatus = "Predefinição '$name' salva nesta biblioteca."
                                    savePresetDialogOpen = false
                                }
                            }) { Text("Salvar") }
                        },
                        dismissButton = { TextButton(onClick = { savePresetDialogOpen = false }) { Text("Cancelar") } }
                    )
                }
                if (exportDialogOpen) {
                    AlertDialog(
                        onDismissRequest = { exportDialogOpen = false },
                        title = { Text("Exportar como") },
                        text = {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Configuração", color = Color(0xFFB7F36B), fontWeight = FontWeight.Bold)
                                Box {
                                    TextButton(onClick = { formatMenuExpanded = true }) { Text("Tipo de arquivo: $exportFormat  ▾") }
                                    DropdownMenu(expanded = formatMenuExpanded, onDismissRequest = { formatMenuExpanded = false }) {
                                        listOf("JPG", "AVIF", "DNG", "Original").forEach { option ->
                                            DropdownMenuItem(text = { Text(option) }, onClick = { exportFormat = option; formatMenuExpanded = false })
                                        }
                                    }
                                }
                                Text("Dimensões", color = Color(0xFFB7F36B), fontWeight = FontWeight.Bold)
                                Box {
                                    TextButton(onClick = { dimensionMenuExpanded = true }) { Text("$exportDimension  ▾") }
                                    DropdownMenu(expanded = dimensionMenuExpanded, onDismissRequest = { dimensionMenuExpanded = false }) {
                                        listOf("Maior disponível", "Pequeno • 2048 px", "Personalizar").forEach { option ->
                                            DropdownMenuItem(text = { Text(option) }, onClick = { exportDimension = option; dimensionMenuExpanded = false })
                                        }
                                    }
                                }
                                if (exportDimension == "Personalizar") {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        androidx.compose.material3.OutlinedTextField(value = customExportWidth, onValueChange = { customExportWidth = it.filter { c -> c.isDigit() } }, label = { Text("Largura") }, modifier = Modifier.weight(1f), singleLine = true)
                                        androidx.compose.material3.OutlinedTextField(value = customExportHeight, onValueChange = { customExportHeight = it.filter { c -> c.isDigit() } }, label = { Text("Altura") }, modifier = Modifier.weight(1f), singleLine = true)
                                    }
                                }
                                if (exportFormat == "DNG") Text("DNG requer dados RAW originais da câmera.", color = Color(0xFFFFC36B), fontSize = 11.sp)
                            }
                        },
                        confirmButton = {
                            TextButton(onClick = {
                                exportDialogOpen = false
                                val source = aiProcessedBitmap ?: maskedPreviewBitmap ?: detailPreviewBitmap ?: mixPreviewBitmap ?: lutPreviewBitmap ?: previewBitmap
                                if (source == null || selectedKind != "Foto selecionada") exportStatus = "Selecione uma foto antes de exportar."
                                else if (exportFormat == "DNG") exportStatus = "Não é possível gerar DNG verdadeiro a partir desta imagem."
                                else if (exportFormat == "AVIF") exportStatus = "Exportação AVIF ainda precisa ser implementada."
                                else if (exportFormat == "Original") {
                                    val uri = selectedUri
                                    if (uri != null) runCatching {
                                        val intent = Intent(Intent.ACTION_VIEW).apply { setDataAndType(uri, context.contentResolver.getType(uri) ?: "image/*"); addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION) }
                                        context.startActivity(intent)
                                    }.onFailure { exportStatus = "Não foi possível abrir o original." }
                                } else {
                                    val width = if (cropDimensionsConfirmed) cropWidth.toIntOrNull() ?: 0 else when (exportDimension) {
                                         "Pequeno • 2048 px" -> 2048
                                         "Personalizar" -> customExportWidth.toIntOrNull() ?: 0
                                         else -> source.width
                                     }
                                     val height = if (cropDimensionsConfirmed) cropHeight.toIntOrNull() ?: 0 else when (exportDimension) {
                                         "Pequeno • 2048 px" -> (source.height * (2048f / source.width)).toInt().coerceAtLeast(1)
                                         "Personalizar" -> customExportHeight.toIntOrNull() ?: 0
                                         else -> source.height
                                     }rt android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.ColorMatrixColorFilter
import android.media.ExifInterface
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
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.Path
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.runtime.saveable.rememberSaveable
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch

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
    var previewScale by rememberSaveable { mutableFloatStateOf(1f) }
    var previewOffsetX by remember { mutableFloatStateOf(0f) }
    var previewOffsetY by remember { mutableFloatStateOf(0f) }
    var exportBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var exportStatus by remember { mutableStateOf("Exporte sua foto em JPEG.") }
    var aiProcessedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var aiProcessing by remember { mutableStateOf(false) }
    var autoRetouchProcessing by remember { mutableStateOf(false) }
    var autoRetouchStrength by rememberSaveable { mutableFloatStateOf(50f) }
    var autoRetouchStatus by remember { mutableStateOf("Escolha uma foto e aplique um retoque automático.") }
    var aiStatus by remember { mutableStateOf("Selecione uma foto para usar a segmentação por IA.") }
    val aiScope = rememberCoroutineScope()
    var manualRotation by rememberSaveable { mutableStateOf(0) }
    var cropAspect by rememberSaveable { mutableFloatStateOf(0f) }
    var pendingCropAspect by rememberSaveable { mutableFloatStateOf(0f) }
    var cropWidth by rememberSaveable { mutableStateOf("1080") }
    var cropHeight by rememberSaveable { mutableStateOf("1080") }
    var cropDimensionsConfirmed by rememberSaveable { mutableStateOf(false) }
    var mobileMenuExpanded by remember { mutableStateOf(false) }
    var exportDialogOpen by remember { mutableStateOf(false) }
    var shareDialogOpen by remember { mutableStateOf(false) }
    var formatMenuExpanded by remember { mutableStateOf(false) }
    var dimensionMenuExpanded by remember { mutableStateOf(false) }
    var exportFormat by rememberSaveable { mutableStateOf("JPG") }
    var exportDimension by rememberSaveable { mutableStateOf("Maior disponível") }
    var customExportWidth by rememberSaveable { mutableStateOf("2048") }
    var customExportHeight by rememberSaveable { mutableStateOf("2048") }
    var tabletLayout by remember { mutableStateOf(false) }
    var flipHorizontal by rememberSaveable { mutableStateOf(false) }
    var flipVertical by rememberSaveable { mutableStateOf(false) }
    var exposure by remember { mutableFloatStateOf(0f) }
    var contrast by remember { mutableFloatStateOf(1f) }
    var saturation by remember { mutableFloatStateOf(1f) }
    var selectedMixColor by rememberSaveable { mutableStateOf(0) }
    val mixHue = remember { List(8) { mutableFloatStateOf(0f) } }
    val mixSaturation = remember { List(8) { mutableFloatStateOf(0f) } }
    val mixLuminance = remember { List(8) { mutableFloatStateOf(0f) } }
    var mixPreviewBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var detailPreviewBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var temperature by remember { mutableFloatStateOf(0f) }
    var tint by remember { mutableFloatStateOf(0f) }
    var vibrance by remember { mutableFloatStateOf(0f) }
    var shadows by remember { mutableFloatStateOf(0f) }
    var blacks by remember { mutableFloatStateOf(0f) }
    var whites by remember { mutableFloatStateOf(0f) }
    var highlights by remember { mutableFloatStateOf(0f) }
    var texture by remember { mutableFloatStateOf(0f) }
    var clarity by remember { mutableFloatStateOf(0f) }
    var dehaze by remember { mutableFloatStateOf(0f) }
    var vignette by remember { mutableFloatStateOf(0f) }
    var grain by remember { mutableFloatStateOf(0f) }
    var glowIntensity by remember { mutableFloatStateOf(0f) }
    var glowFluorescence by remember { mutableFloatStateOf(0f) }
    var glowDiffusion by remember { mutableFloatStateOf(0f) }
    var glowIrradiation by remember { mutableFloatStateOf(0f) }
    var glowMotion by remember { mutableFloatStateOf(0f) }
    var sharpening by remember { mutableFloatStateOf(0f) }
    var noiseReduction by remember { mutableFloatStateOf(0f) }
    var colorNoise by remember { mutableFloatStateOf(0f) }
    var detailAmount by remember { mutableFloatStateOf(50f) }
    var detailSmoothness by remember { mutableFloatStateOf(50f) }
    val curveMasterPoints = remember { mutableStateListOf(0f, 0.25f, 0.5f, 0.75f, 1f) }
    val curveRedPoints = remember { mutableStateListOf(0f, 0.25f, 0.5f, 0.75f, 1f) }
    val curveGreenPoints = remember { mutableStateListOf(0f, 0.25f, 0.5f, 0.75f, 1f) }
    val curveBluePoints = remember { mutableStateListOf(0f, 0.25f, 0.5f, 0.75f, 1f) }
    var activeCurveChannel by rememberSaveable { mutableStateOf("Mestre") }
    var curveControlMode by rememberSaveable { mutableStateOf("Gráfico") }
    var curveMaster by remember { mutableFloatStateOf(1f) }
    var curveRed by remember { mutableFloatStateOf(1f) }
    var curveGreen by remember { mutableFloatStateOf(1f) }
    var curveBlue by remember { mutableFloatStateOf(1f) }
    var selectedLook by remember { mutableStateOf("Original") }
    var selectedVideoLook by rememberSaveable { mutableStateOf("Original") }
    var activeLut by remember { mutableStateOf<CubeLut?>(null) }
    var lutPreviewBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var lutStatus by remember { mutableStateOf("Nenhuma LUT externa carregada") }
    val savedPresets = remember { mutableStateListOf<LutPreset>() }
    var savePresetDialogOpen by remember { mutableStateOf(false) }
    var newPresetName by rememberSaveable { mutableStateOf("") }
    LaunchedEffect(Unit) {
        val stored = context.getSharedPreferences("ag_photolab_presets", android.content.Context.MODE_PRIVATE).getStringSet("items", emptySet()).orEmpty()
        stored.forEach { entry ->
            val p = entry.split("|")
            if (p.size == 6) runCatching {
                savedPresets.add(LutPreset(p[0], "PREDEFINIÇÕES", p[1].toFloat(), p[2].toFloat(), p[3].toFloat(), p[4].toFloat(), p[5].toFloat()))
            }
        }
    }
    val maskPoints = remember { mutableStateListOf<Offset>() }
    var maskStart by remember { mutableStateOf<Offset?>(null) }
    var maskEnd by remember { mutableStateOf<Offset?>(null) }
    var brushSize by rememberSaveable { mutableFloatStateOf(0.045f) }
    var localMaskExposure by rememberSaveable { mutableFloatStateOf(0f) }
    var localMaskSaturation by rememberSaveable { mutableFloatStateOf(1f) }
    var localMaskContrast by rememberSaveable { mutableFloatStateOf(1f) }
    var localMaskTemperature by rememberSaveable { mutableFloatStateOf(0f) }
    var localMaskTint by rememberSaveable { mutableFloatStateOf(0f) }
    var localMaskHue by rememberSaveable { mutableFloatStateOf(0f) }
    var localMaskHighlights by rememberSaveable { mutableFloatStateOf(0f) }
    var localMaskShadows by rememberSaveable { mutableFloatStateOf(0f) }
    var localMaskWhites by rememberSaveable { mutableFloatStateOf(0f) }
    var localMaskBlacks by rememberSaveable { mutableFloatStateOf(0f) }
    var localMaskTexture by rememberSaveable { mutableFloatStateOf(0f) }
    var localMaskClarity by rememberSaveable { mutableFloatStateOf(0f) }
    var localMaskDehaze by rememberSaveable { mutableFloatStateOf(0f) }
    var localMaskSharpening by rememberSaveable { mutableFloatStateOf(0f) }
    var localMaskNoise by rememberSaveable { mutableFloatStateOf(0f) }
    var localMaskMoire by rememberSaveable { mutableFloatStateOf(0f) }
    var localMaskFringe by rememberSaveable { mutableFloatStateOf(0f) }
    var activeMaskTab by rememberSaveable { mutableStateOf("") }
    var maskReady by remember { mutableStateOf(false) }
    var activeSelectionMask by remember { mutableStateOf<FloatArray?>(null) }
    var selectionMaskWidth by remember { mutableStateOf(0) }
    var selectionMaskHeight by remember { mutableStateOf(0) }
    var selectionOverlayBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var maskedPreviewBitmap by remember { mutableStateOf<Bitmap?>(null) }

    val imagePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            selectedUri = uri
            aiProcessedBitmap = null
            selectedKind = "Foto selecionada"
            manualRotation = 0; flipHorizontal = false; flipVertical = false
            selectedLook = "Original"
        }
    }
    val videoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            selectedUri = uri
            aiProcessedBitmap = null
            selectedKind = "Vídeo selecionado"
            manualRotation = 0; flipHorizontal = false; flipVertical = false
            selectedLook = "Original"
        }
    }

    val mediaPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            selectedUri = uri
            aiProcessedBitmap = null
            val mime = context.contentResolver.getType(uri).orEmpty()
            selectedKind = if (mime.startsWith("video/")) "Vídeo selecionado" else "Foto selecionada"
            manualRotation = 0; flipHorizontal = false; flipVertical = false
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
    val photoExporter = rememberLauncherForActivityResult(CreateDocument("image/jpeg")) { uri ->
        if (uri != null) {
            runCatching {
                val bitmap = exportBitmap ?: error("Nenhuma imagem pronta para exportar.")
                context.contentResolver.openOutputStream(uri)?.use { output ->
                    if (!bitmap.compress(Bitmap.CompressFormat.JPEG, 100, output)) error("Falha ao codificar JPEG.")
                } ?: error("Não foi possível criar o arquivo.")
            }.onSuccess { exportStatus = "Foto JPEG exportada com sucesso." }
                .onFailure { exportStatus = "Erro na exportação: ${it.message}" }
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

    LaunchedEffect(previewBitmap, lutPreviewBitmap, mixHue.map { it.floatValue }, mixSaturation.map { it.floatValue }, mixLuminance.map { it.floatValue }) {
        val source = lutPreviewBitmap ?: previewBitmap
        mixPreviewBitmap = if (source != null) withContext(Dispatchers.Default) {
            runCatching { applyHslColorMix(source, mixHue.map { it.floatValue }, mixSaturation.map { it.floatValue }, mixLuminance.map { it.floatValue }) }.getOrNull()
        } else null
    }

    LaunchedEffect(mixPreviewBitmap, sharpening, noiseReduction, colorNoise, detailAmount, detailSmoothness,
        texture, clarity, dehaze, vignette, grain, glowIntensity, glowFluorescence, glowDiffusion, glowIrradiation, glowMotion) {
        val source = mixPreviewBitmap
        detailPreviewBitmap = if (source != null) withContext(Dispatchers.Default) {
            runCatching { applyPhotoFinishing(source, sharpening, noiseReduction, colorNoise, detailAmount, detailSmoothness,
                texture, clarity, dehaze, vignette, grain, glowIntensity, glowFluorescence, glowDiffusion, glowIrradiation, glowMotion) }.getOrNull()
        } else null
    }

    LaunchedEffect(selectedUri, selectedKind, manualRotation, flipHorizontal, flipVertical) {
        val uri = selectedUri ?: run { previewBitmap = null; return@LaunchedEffect }
        previewBitmap = withContext(Dispatchers.IO) {
            runCatching {
                var source: Bitmap? = null
                var orientationRotation = 0f
                var exifFlipH = false
                var exifFlipV = false
                if (selectedKind == "Vídeo selecionado") {
                    val retriever = MediaMetadataRetriever()
                    try {
                        retriever.setDataSource(context, uri)
                        source = retriever.getFrameAtTime(0, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                        orientationRotation = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toFloatOrNull() ?: 0f
                    } finally { retriever.release() }
                } else {
                    context.contentResolver.openInputStream(uri)?.use { input -> source = BitmapFactory.decodeStream(input) }
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        val exif = ExifInterface(input)
                        when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                            ExifInterface.ORIENTATION_ROTATE_90 -> orientationRotation = 90f
                            ExifInterface.ORIENTATION_ROTATE_180 -> orientationRotation = 180f
                            ExifInterface.ORIENTATION_ROTATE_270 -> orientationRotation = 270f
                            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> exifFlipH = true
                            ExifInterface.ORIENTATION_FLIP_VERTICAL -> exifFlipV = true
                            ExifInterface.ORIENTATION_TRANSPOSE -> { orientationRotation = 90f; exifFlipH = true }
                            ExifInterface.ORIENTATION_TRANSVERSE -> { orientationRotation = 270f; exifFlipH = true }
                        }
                    }
                }
                source?.let { bitmap ->
                    val matrix = Matrix().apply {
                        postRotate(orientationRotation + manualRotation.toFloat())
                        postScale(
                            (if (exifFlipH) -1f else 1f) * (if (flipHorizontal) -1f else 1f),
                            (if (exifFlipV) -1f else 1f) * (if (flipVertical) -1f else 1f),
                            bitmap.width / 2f, bitmap.height / 2f
                        )
                    }
                    Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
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

    var lightingExpanded by rememberSaveable { mutableStateOf(true) }
    var colorExpanded by rememberSaveable { mutableStateOf(true) }
    var colorMixExpanded by rememberSaveable { mutableStateOf(false) }
    var autoRetouchExpanded by rememberSaveable { mutableStateOf(true) }
    var effectsExpanded by rememberSaveable { mutableStateOf(false) }
    var detailExpanded by rememberSaveable { mutableStateOf(false) }
    var lutExpanded by rememberSaveable { mutableStateOf(false) }
    var videoLooksExpanded by rememberSaveable { mutableStateOf(true) }
    var curvesExpanded by rememberSaveable { mutableStateOf(false) }
    var masksExpanded by rememberSaveable { mutableStateOf(false) }
    var aiExpanded by rememberSaveable { mutableStateOf(false) }
    var selectedMobileTool by rememberSaveable { mutableStateOf("Editar") }
    var selectedMask by rememberSaveable { mutableStateOf("Pincel") }
    var maskMenuExpanded by rememberSaveable { mutableStateOf(false) }
    var maskTutorialOption by rememberSaveable { mutableStateOf<String?>(null) }
    var maskCreated by rememberSaveable { mutableStateOf(false) }
    var maskStatus by remember { mutableStateOf("Escolha uma máscara para começar.") }
    var colorRangeHue by rememberSaveable { mutableFloatStateOf(210f) }
    val currentMaskPoints = maskPoints.toList()
    LaunchedEffect(maskCreated, detailPreviewBitmap, selectedMask, currentMaskPoints, maskStart, maskEnd, brushSize, localMaskExposure, localMaskSaturation, localMaskContrast, localMaskTemperature, localMaskTint, localMaskHue, localMaskHighlights, localMaskShadows, localMaskWhites, localMaskBlacks, localMaskTexture, localMaskClarity, localMaskDehaze, localMaskSharpening, localMaskNoise, localMaskMoire, localMaskFringe, colorRangeHue) {
        val source = detailPreviewBitmap ?: mixPreviewBitmap ?: lutPreviewBitmap ?: previewBitmap
        val manual = selectedMask in listOf("Pincel", "Degradê linear", "Degradê radial")
        if (!maskCreated) {
            maskReady = false
            activeSelectionMask = null
            selectionOverlayBitmap = null
            maskedPreviewBitmap = null
            return@LaunchedEffect
        }
        maskedPreviewBitmap = if (source != null && (manual || selectedMask != "Intervalo de profundidade")) {
            withContext(Dispatchers.Default) {
                runCatching {
                    val longest = maxOf(source.width, source.height)
                    val working = if (longest > 1400) {
                        val ratio = 1400f / longest
                        Bitmap.createScaledBitmap(source, (source.width * ratio).toInt().coerceAtLeast(1), (source.height * ratio).toInt().coerceAtLeast(1), true)
                    } else source
                    val internalType = when (selectedMask) {
                        "Degradê linear" -> "Linear"
                        "Degradê radial" -> "Radial"
                        "Intervalo de cores" -> "Gama de cores"
                        else -> selectedMask
                    }
                    val selectionType = if (selectedMask == "Intervalo de cores") "Gama de cores" else selectedMask
                    val autoMask = if (manual) null else createAutomaticSelectionMask(context, working, selectionType, colorRangeHue)
                    if (!manual && autoMask == null) {
                        maskReady = false
                        activeSelectionMask = null
                        selectionOverlayBitmap = null
                        maskStatus = if (selectionType == "Intervalo de profundidade") "Esta máscara precisa de um mapa de profundidade." else "Não foi possível gerar a seleção. Tente outra foto ou outra máscara."
                        null
                    } else {
                        activeSelectionMask = autoMask?.first
                        selectionMaskWidth = autoMask?.second?.first ?: 0
                        selectionMaskHeight = autoMask?.second?.second ?: 0
                        maskReady = if (manual) {
                            if (selectedMask == "Pincel") currentMaskPoints.isNotEmpty() else maskStart != null && maskEnd != null
                        } else true
                        selectionOverlayBitmap = if (autoMask != null) withContext(Dispatchers.Default) {
                            createMaskOverlayBitmap(autoMask.first, autoMask.second.first, autoMask.second.second)
                        } else null
                        maskStatus = when (selectedMask) {
                            "Selecionar assunto", "Selecionar fundo" -> "Seleção de pessoa/fundo gerada pelo ML Kit."
                            "Selecionar céu" -> "Céu estimado por cor e posição; revise as bordas."
                            "Gama de cores", "Intervalo de cores" -> "Faixa de cor selecionada. Ajuste o matiz para refinar."
                            "Intervalo de luminosidade" -> "Sombras e realces selecionados."
                            else -> "Máscara manual aplicada."
                        }
                        applyLocalMask(working, internalType, currentMaskPoints, maskStart, maskEnd, brushSize,
                            localMaskExposure, localMaskSaturation, autoMask?.first, autoMask?.second?.first ?: 0, autoMask?.second?.second ?: 0, localMaskContrast, localMaskTemperature, localMaskTint, localMaskHue, localMaskHighlights, localMaskShadows, localMaskWhites, localMaskBlacks, localMaskTexture, localMaskClarity, localMaskDehaze, localMaskSharpening, localMaskNoise, localMaskMoire, localMaskFringe)
                    }
                }.getOrNull()
            }
        } else {
            if (selectedMask == "Intervalo de profundidade") maskStatus = "Intervalo de profundidade indisponível: a imagem não contém mapa de profundidade."
            null
        }
    }
    fun clearCurrentMask() {
        maskPoints.clear()
        maskStart = null
        maskEnd = null
    }
    fun applyLook(look: ColorLook) {
        selectedLook = look.name
        activeLut = null
        lutPreviewBitmap = null
        exposure = look.exposure
        contrast = look.contrast
        saturation = look.saturation
        temperature = look.temperature
        tint = look.tint
    }


    var showReferenceLut by rememberSaveable { mutableStateOf(false) }
    var layoutMode by rememberSaveable { mutableStateOf("Clássico") }
    var customOrder by rememberSaveable { mutableStateOf(listOf("Preview", "Ferramentas", "Ajustes")) }

    fun movePanel(name: String, direction: Int) {
        val from = customOrder.indexOf(name)
        val to = (from + direction).coerceIn(0, customOrder.lastIndex)
        if (from != to) customOrder = customOrder.toMutableList().also {
            val item = it.removeAt(from)
            it.add(to, item)
        }
    }

    @Composable
    fun previewPanel(modifier: Modifier = Modifier) {
        Box(
            modifier = modifier
                .then(
                    if (previewBitmap == null) Modifier.clickable {
                        mediaPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo))
                    } else Modifier
                )
                .background(Color(0xFF1B1D22), RoundedCornerShape(18.dp))
                .padding(6.dp),
            contentAlignment = Alignment.Center
        ) {
            if (previewBitmap != null) {
                val imageSource = aiProcessedBitmap ?: maskedPreviewBitmap ?: detailPreviewBitmap ?: mixPreviewBitmap ?: lutPreviewBitmap ?: previewBitmap
                val imageForDisplay = if (selectedMobileTool == "Cortar" && pendingCropAspect > 0f && imageSource != null) cropBitmapToAspect(imageSource, pendingCropAspect) else imageSource
                Image(
                    bitmap = imageForDisplay!!.asImageBitmap(),
                    contentDescription = "Pré-visualização da mídia selecionada",
                    modifier = Modifier.fillMaxSize()
                        .graphicsLayer(scaleX = previewScale, scaleY = previewScale, translationX = previewOffsetX, translationY = previewOffsetY)
                        .pointerInput(Unit) {
                            detectTransformGestures { _, pan, zoom, _ ->
                                val nextScale = (previewScale * zoom).coerceIn(1f, 5f)
                                previewScale = nextScale
                                if (nextScale > 1f) {
                                    previewOffsetX += pan.x
                                    previewOffsetY += pan.y
                                } else {
                                    previewOffsetX = 0f
                                    previewOffsetY = 0f
                                }
                            }
                        },
                    contentScale = ContentScale.Fit,
                    colorFilter = ColorFilter.colorMatrix(buildAdjustmentMatrix(exposure, contrast, saturation, temperature, tint, vibrance, curveMaster, curveRed, curveGreen, curveBlue, shadows, blacks, whites, highlights))
                )
                if (masksExpanded && maskReady && activeMaskTab.isBlank() && selectionOverlayBitmap != null) {
                    Image(
                        bitmap = selectionOverlayBitmap!!.asImageBitmap(),
                        contentDescription = "Área selecionada pela máscara",
                        modifier = Modifier.fillMaxSize().graphicsLayer(scaleX = previewScale, scaleY = previewScale, translationX = previewOffsetX, translationY = previewOffsetY),
                        contentScale = ContentScale.Fit,
                        alpha = 0.42f
                    )
                }
                if (masksExpanded && selectedKind == "Foto selecionada" && selectedMask in listOf("Pincel", "Degradê linear", "Degradê radial")) {
                    LocalMaskOverlay(
                        type = when (selectedMask) { "Degradê linear" -> "Linear"; "Degradê radial" -> "Radial"; else -> "Pincel" },
                        points = currentMaskPoints, start = maskStart, end = maskEnd,
                        brushRadius = brushSize,
                        onBrushPoint = { p -> maskPoints.add(p) },
                        onShapeStart = { p -> maskStart = p; maskEnd = p },
                        onShapeEnd = { p -> maskEnd = p }
                    )
                }
                if (tabletLayout) {
                    Column(
                        modifier = Modifier.align(Alignment.TopEnd)
                            .background(Color(0xCC101114), RoundedCornerShape(10.dp))
                            .padding(horizontal = 5.dp, vertical = 3.dp),
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text("GIRAR / ESPELHAR", color = Color(0xFFB7F36B), fontSize = 8.sp, fontWeight = FontWeight.Bold)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            TextButton(onClick = { manualRotation = (manualRotation - 90 + 360) % 360 }, modifier = Modifier.size(38.dp)) { Text("↶", color = Color.White, fontSize = 20.sp) }
                            TextButton(onClick = { manualRotation = (manualRotation + 90) % 360 }, modifier = Modifier.size(38.dp)) { Text("↷", color = Color.White, fontSize = 20.sp) }
                            TextButton(onClick = { flipHorizontal = !flipHorizontal }, modifier = Modifier.size(38.dp)) { Text("⇋", color = if (flipHorizontal) Color(0xFFB7F36B) else Color.White, fontSize = 20.sp) }
                            TextButton(onClick = { flipVertical = !flipVertical }, modifier = Modifier.size(38.dp)) { Text("⇵", color = if (flipVertical) Color(0xFFB7F36B) else Color.White, fontSize = 20.sp) }
                        }
                        TextButton(onClick = { manualRotation = 0; flipHorizontal = false; flipVertical = false }, modifier = Modifier.height(26.dp)) {
                            Text("Redefinir orientação", color = Color(0xFFB7F36B), fontSize = 9.sp)
                        }
                    }
    
                }
                if (selectedKind == "Vídeo selecionado") {
                    Text("VÍDEO • MINIATURA", modifier = Modifier.align(Alignment.BottomStart)
                        .background(Color(0xCC101114), RoundedCornerShape(8.dp)).padding(8.dp),
                        color = Color.White, fontSize = 11.sp)
                }
            } else {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("＋", color = Color(0xFFB7F36B), fontSize = 42.sp)
                    Text("Escolha uma foto ou vídeo", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                    Text("Sua prévia aparecerá aqui", color = Color(0xFF858A94), fontSize = 12.sp)
                }
            }
        }
    }

    @Composable
    fun mediaPanel(modifier: Modifier = Modifier) {
        // A seleção de mídia é feita diretamente pelo quadro principal de pré-visualização.
    }

    @Composable
    fun looksPanel(modifier: Modifier = Modifier) {
        Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            LutLibraryPanel(source = previewBitmap, selectedName = selectedLook, savedPresets = savedPresets) { preset ->
                applyLook(ColorLook(preset.name, preset.exposure, preset.contrast, preset.saturation, preset.temperature, preset.tint))
            }
        }
    }

    @Composable
    fun adjustmentsPanel(modifier: Modifier = Modifier) {
        Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("AJUSTES DE COR", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.weight(1f))
                TextButton(onClick = { applyLook(professionalLooks.first()) }) {
                    Text("Redefinir", color = Color(0xFFB7F36B), fontSize = 12.sp)
                }
            }
            AdjustmentRow("Exposição", exposure, -2f..2f, { exposure = it; selectedLook = "Personalizado" }, "%.1f")
            AdjustmentRow("Contraste", contrast, 0f..2f, { contrast = it; selectedLook = "Personalizado" }, "%.2f")
            AdjustmentRow("Saturação", saturation, 0f..2f, { saturation = it; selectedLook = "Personalizado" }, "%.2f")
            AdjustmentRow("Temperatura", temperature, -100f..100f, { temperature = it; selectedLook = "Personalizado" }, "%.0f")
            AdjustmentRow("Matiz", tint, -100f..100f, { tint = it; selectedLook = "Personalizado" }, "%.0f")
        }
    }

    var selectedAiTool by rememberSaveable { mutableStateOf("Selecionar assunto") }

    @Composable
    fun toolsPanel(modifier: Modifier = Modifier) {
        Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (selectedMobileTool != "Máscara") {
            mediaPanel()
            AccordionSection("ILUMINAÇÃO", "Exposição, contraste, sombras e realces", lightingExpanded, { lightingExpanded = !lightingExpanded }) {
                AdjustmentRow("Exposição", exposure, -2f..2f, { exposure = it; selectedLook = "Personalizado" }, "%.1f")
                AdjustmentRow("Contraste", contrast, 0f..2f, { contrast = it; selectedLook = "Personalizado" }, "%.2f")
                AdjustmentRow("Sombras", shadows, -1f..1f, { shadows = it; selectedLook = "Personalizado" }, "%.2f", accent = Color(0xFF38BDF8))
                AdjustmentRow("Pretos", blacks, -1f..1f, { blacks = it; selectedLook = "Personalizado" }, "%.2f", accent = Color(0xFF64748B))
                AdjustmentRow("Brancos", whites, -1f..1f, { whites = it; selectedLook = "Personalizado" }, "%.2f", accent = Color(0xFFE5E7EB))
                AdjustmentRow("Realces", highlights, -1f..1f, { highlights = it; selectedLook = "Personalizado" }, "%.2f", accent = Color(0xFFFBBF24))
            }
            AccordionSection("COR", "Saturação, vivacidade, temperatura e matiz", colorExpanded, { colorExpanded = !colorExpanded }) {
                Text("CORREÇÃO MANUAL • PRÉVIA EM TEMPO REAL", color = Color(0xFFB7F36B), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                Text("Os ajustes abaixo atualizam a imagem selecionada imediatamente.", color = Color(0xFF858A94), fontSize = 10.sp)
                Text("INTENSIDADE E EQUILÍBRIO", color = Color(0xFFB7F36B), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                GradientAdjustmentRow("Saturação", saturation, 0f..2f, { saturation = it; selectedLook = "Personalizado" }, "%.2f",
                    listOf(Color(0xFF888888), Color(0xFFBFC5C2), Color(0xFF8BCB65), Color(0xFF55B96A), Color(0xFFE6D34D), Color(0xFFF39A35), Color(0xFFE34B3F)))
                AdjustmentRow("Vibração", vibrance, -1f..1f, { vibrance = it; selectedLook = "Personalizado" }, "%.2f", accent = Color(0xFFA3E635))
                GradientAdjustmentRow("Temperatura", temperature, -100f..100f, { temperature = it; selectedLook = "Personalizado" }, "%.0f",
                    listOf(Color(0xFF2878D0), Color(0xFF78BCEB), Color(0xFFE7E8D5), Color(0xFFFFD34E), Color(0xFFFFA51F)))
                GradientAdjustmentRow("Matiz", tint, -100f..100f, { tint = it; selectedLook = "Personalizado" }, "%.0f",
                    listOf(Color(0xFF35A853), Color(0xFF79C96B), Color(0xFFE0C66A), Color(0xFFB18BD5), Color(0xFF7950B8)))
                AccordionSection("CURVAS RGB", "Curva mestre e canais individuais", curvesExpanded, { curvesExpanded = !curvesExpanded }) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        listOf("Mestre", "R", "G", "B").forEach { channel ->
                            val active = activeCurveChannel == channel
                            val tintColor = when(channel) { "R" -> Color(0xFFEF4444); "G" -> Color(0xFF22C55E); "B" -> Color(0xFF3B82F6); else -> Color(0xFFB7F36B) }
                            TextButton(onClick = { activeCurveChannel = channel }, modifier = Modifier.weight(1f).background(if (active) tintColor else Color(0xFF252830), RoundedCornerShape(8.dp))) {
                                Text(channel, color = if (active) Color(0xFF101114) else Color.White, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    val points = when(activeCurveChannel) { "R" -> curveRedPoints; "G" -> curveGreenPoints; "B" -> curveBluePoints; else -> curveMasterPoints }
                    val channelColor = when(activeCurveChannel) { "R" -> Color(0xFFEF4444); "G" -> Color(0xFF22C55E); "B" -> Color(0xFF3B82F6); else -> Color(0xFFB7F36B) }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Gráfico", "Deslizantes").forEach { mode ->
                            TextButton(onClick = { curveControlMode = mode }, modifier = Modifier.weight(1f).background(if (curveControlMode == mode) Color(0xFF343943) else Color(0xFF202329), RoundedCornerShape(8.dp))) {
                                Text(mode, color = if (curveControlMode == mode) channelColor else Color.White, fontSize = 10.sp)
                            }
                        }
                    }
                    if (curveControlMode == "Gráfico") {
                        InteractiveCurveGraph(points, channelColor) { index, value ->
                            points[index] = value
                            val delta = (points.mapIndexed { i, v -> v - i / 4f }.average().toFloat() * 0.8f).coerceIn(-0.5f, 0.5f)
                            when(activeCurveChannel) { "R" -> curveRed = 1f + delta; "G" -> curveGreen = 1f + delta; "B" -> curveBlue = 1f + delta; else -> curveMaster = 1f + delta }
                            selectedLook = "Personalizado"
                        }
                    } else {
                        listOf("Sombras", "Escuros", "Médios", "Claros", "Realces").forEachIndexed { index, label ->
                            AdjustmentRow(label, points[index], 0f..1f, { value ->
                                points[index] = value
                                val delta = (points.mapIndexed { i, v -> v - i / 4f }.average().toFloat() * 0.8f).coerceIn(-0.5f, 0.5f)
                                when(activeCurveChannel) { "R" -> curveRed = 1f + delta; "G" -> curveGreen = 1f + delta; "B" -> curveBlue = 1f + delta; else -> curveMaster = 1f + delta }
                                selectedLook = "Personalizado"
                            }, "%.2f", accent = channelColor)
                        }
                    }
                    Text("Gráfico e deslizantes editam os mesmos cinco pontos e permanecem sincronizados.", color = Color(0xFF858A94), fontSize = 10.sp)
                    TextButton(onClick = {
                        curveMaster = 1f; curveRed = 1f; curveGreen = 1f; curveBlue = 1f
                        listOf(curveMasterPoints, curveRedPoints, curveGreenPoints, curveBluePoints).forEach { list -> for (i in 0..4) list[i] = i / 4f }
                    }) { Text("Redefinir curvas", color = Color(0xFFB7F36B)) }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = {
                        applyLook(professionalLooks.first())
                        vibrance = 0f
                        curveMaster = 1f; curveRed = 1f; curveGreen = 1f; curveBlue = 1f
                    }) { Text("Redefinir ajustes", color = Color(0xFFB7F36B)) }
                }
            }
            AccordionSection("RETOQUE AUTOMÁTICO", "Tratamento profissional em um toque, sem IA", autoRetouchExpanded, { autoRetouchExpanded = !autoRetouchExpanded }) {
                Text("PROCESSAMENTO LOCAL • NÃO USA IA NEM INTERNET", color = Color(0xFFB7F36B), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                Text("Escolha a intensidade e aplique uma melhoria automática na foto.", color = Color(0xFF858A94), fontSize = 11.sp)
                AdjustmentRow("Intensidade", autoRetouchStrength, 0f..100f, { autoRetouchStrength = it }, "%.0f")
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Button(
                        onClick = {
                            val source = previewBitmap
                            if (source != null && !autoRetouchProcessing) {
                                autoRetouchProcessing = true
                                autoRetouchStatus = "Limpando pele..."
                                aiScope.launch {
                                    val result = withContext(Dispatchers.Default) { runCatching { applyAutoRetouch(source, autoRetouchStrength / 100f, "skin") }.getOrNull() }
                                    aiProcessedBitmap = result
                                    autoRetouchStatus = if (result != null) "Limpeza de pele aplicada." else "Não foi possível processar esta foto."
                                    autoRetouchProcessing = false
                                }
                            } else autoRetouchStatus = "Selecione uma foto primeiro."
                        }, modifier = Modifier.weight(1f), enabled = !autoRetouchProcessing
                    ) { Text("Limpeza de pele", fontSize = 10.sp) }
                    Button(
                        onClick = {
                            val source = previewBitmap
                            if (source != null && !autoRetouchProcessing) {
                                autoRetouchProcessing = true
                                autoRetouchStatus = "Aplicando nitidez..."
                                aiScope.launch {
                                    val result = withContext(Dispatchers.Default) { runCatching { applyAutoRetouch(source, autoRetouchStrength / 100f, "sharp") }.getOrNull() }
                                    aiProcessedBitmap = result
                                    autoRetouchStatus = if (result != null) "Nitidez inteligente aplicada." else "Não foi possível processar esta foto."
                                    autoRetouchProcessing = false
                                }
                            } else autoRetouchStatus = "Selecione uma foto primeiro."
                        }, modifier = Modifier.weight(1f), enabled = !autoRetouchProcessing
                    ) { Text("Nitidez inteligente", fontSize = 10.sp) }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Button(
                        onClick = {
                            val source = previewBitmap
                            if (source != null && !autoRetouchProcessing) {
                                autoRetouchProcessing = true
                                autoRetouchStatus = "Reduzindo ruído..."
                                aiScope.launch {
                                    val result = withContext(Dispatchers.Default) { runCatching { applyAutoRetouch(source, autoRetouchStrength / 100f, "noise") }.getOrNull() }
                                    aiProcessedBitmap = result
                                    autoRetouchStatus = if (result != null) "Redução de ruído aplicada." else "Não foi possível processar esta foto."
                                    autoRetouchProcessing = false
                                }
                            } else autoRetouchStatus = "Selecione uma foto primeiro."
                        }, modifier = Modifier.weight(1f), enabled = !autoRetouchProcessing
                    ) { Text("Redução de ruído", fontSize = 10.sp) }
                    Button(
                        onClick = {
                            val source = previewBitmap
                            if (source != null && !autoRetouchProcessing) {
                                autoRetouchProcessing = true
                                autoRetouchStatus = "Executando retoque profissional..."
                                aiScope.launch {
                                    val result = withContext(Dispatchers.Default) { runCatching { applyAutoRetouch(source, autoRetouchStrength / 100f, "pro") }.getOrNull() }
                                    aiProcessedBitmap = result
                                    autoRetouchStatus = if (result != null) "Retoque profissional aplicado." else "Não foi possível processar esta foto."
                                    autoRetouchProcessing = false
                                }
                            } else autoRetouchStatus = "Selecione uma foto primeiro."
                        }, modifier = Modifier.weight(1f), enabled = !autoRetouchProcessing
                    ) { Text("Retoque profissional", fontSize = 10.sp) }
                }
                Text(if (autoRetouchProcessing) "Processando..." else autoRetouchStatus, color = Color(0xFFB7F36B), fontSize = 11.sp)
                TextButton(onClick = { aiProcessedBitmap = null; autoRetouchStatus = "Retoque removido; prévia original restaurada." }) {
                    Text("Remover retoque", color = Color(0xFFB7F36B))
                }
            }
            AccordionSection("EFEITOS", "Textura, atmosfera, vinheta e granulado", effectsExpanded, { effectsExpanded = !effectsExpanded }) {
                Text("PRESENÇA E ATMOSFERA", color = Color(0xFFB7F36B), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                AdjustmentRow("Textura", texture, -100f..100f, { texture = it }, "%.0f")
                AdjustmentRow("Claridade", clarity, -100f..100f, { clarity = it }, "%.0f")
                AdjustmentRow("Desembaçar", dehaze, -100f..100f, { dehaze = it }, "%.0f")
                Text("VINHETA E GRANULADO", color = Color(0xFFB7F36B), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                AdjustmentRow("Vinheta", vignette, -100f..100f, { vignette = it }, "%.0f")
                AdjustmentRow("Granulado", grain, 0f..100f, { grain = it }, "%.0f")
                Text("BRILHO", color = Color(0xFFB7F36B), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                AdjustmentRow("Intensidade", glowIntensity, 0f..100f, { glowIntensity = it }, "%.0f")
                AdjustmentRow("Fluorescência", glowFluorescence, 0f..100f, { glowFluorescence = it }, "%.0f")
                AdjustmentRow("Difusão", glowDiffusion, 0f..100f, { glowDiffusion = it }, "%.0f")
                AdjustmentRow("Irradiação", glowIrradiation, 0f..100f, { glowIrradiation = it }, "%.0f")
                AdjustmentRow("Movimento", glowMotion, 0f..100f, { glowMotion = it }, "%.0f")
                TextButton(onClick = {
                    texture = 0f; clarity = 0f; dehaze = 0f; vignette = 0f; grain = 0f
                    glowIntensity = 0f; glowFluorescence = 0f; glowDiffusion = 0f; glowIrradiation = 0f; glowMotion = 0f
                }) { Text("Redefinir efeitos", color = Color(0xFFB7F36B)) }
            }
            AccordionSection("DETALHE", "Nitidez e redução de ruído", detailExpanded, { detailExpanded = !detailExpanded }) {
                Text("NITIDEZ", color = Color(0xFFB7F36B), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                AdjustmentRow("Intensidade", sharpening, 0f..100f, { sharpening = it }, "%.0f")
                Text("REDUÇÃO DE RUÍDO", color = Color(0xFFB7F36B), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                AdjustmentRow("Ruído", noiseReduction, 0f..100f, { noiseReduction = it }, "%.0f")
                AdjustmentRow("Ruído de cor", colorNoise, 0f..100f, { colorNoise = it }, "%.0f")
                Text("AJUSTE FINO", color = Color(0xFFB7F36B), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                AdjustmentRow("Detalhe", detailAmount, 0f..100f, { detailAmount = it }, "%.0f")
                AdjustmentRow("Suavidade", detailSmoothness, 0f..100f, { detailSmoothness = it }, "%.0f")
                TextButton(onClick = {
                    sharpening = 0f; noiseReduction = 0f; colorNoise = 0f; detailAmount = 50f; detailSmoothness = 50f
                }) { Text("Redefinir detalhe", color = Color(0xFFB7F36B)) }
            }
            AccordionSection("MIX DE CORES", "Ajuste individual de oito faixas de cor", colorMixExpanded, { colorMixExpanded = !colorMixExpanded }) {
                val mixNames = listOf("Vermelho", "Laranja", "Amarelo", "Verde", "Azul-piscina", "Azul", "Violeta", "Rosa")
                val mixColors = listOf(Color(0xFFEF4444), Color(0xFFF97316), Color(0xFFEAB308), Color(0xFF22C55E), Color(0xFF22D3EE), Color(0xFF3B82F6), Color(0xFF8B5CF6), Color(0xFFEC4899))
                Text("SELECIONE UMA COR", color = Color(0xFFB7F36B), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    mixNames.forEachIndexed { index, name ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f).clickable { selectedMixColor = index }) {
                            Box(Modifier.size(25.dp).background(mixColors[index], RoundedCornerShape(50))
                                .then(if (selectedMixColor == index) Modifier.padding(3.dp).background(mixColors[index], RoundedCornerShape(50)) else Modifier))
                            Text(name, color = if (selectedMixColor == index) Color(0xFFB7F36B) else Color(0xFF858A94), fontSize = 7.sp, maxLines = 1)
                        }
                    }
                }
                Text(mixNames[selectedMixColor].uppercase(), color = mixColors[selectedMixColor], fontSize = 11.sp, fontWeight = FontWeight.Bold)
                val base = mixColors[selectedMixColor]
                GradientAdjustmentRow("Matiz", mixHue[selectedMixColor].floatValue, -100f..100f, { mixHue[selectedMixColor].floatValue = it; selectedLook = "Personalizado" }, "%.0f",
                    listOf(base, Color(0xFFB7F36B), Color(0xFFB18BD5), base))
                GradientAdjustmentRow("Saturação", mixSaturation[selectedMixColor].floatValue, -100f..100f, { mixSaturation[selectedMixColor].floatValue = it; selectedLook = "Personalizado" }, "%.0f",
                    listOf(Color(0xFF777777), base.copy(alpha = 0.35f), base, base.copy(red = (base.red * 0.72f).coerceIn(0f,1f), green = (base.green * 0.72f).coerceIn(0f,1f), blue = (base.blue * 0.72f).coerceIn(0f,1f))))
                GradientAdjustmentRow("Luminância", mixLuminance[selectedMixColor].floatValue, -100f..100f, { mixLuminance[selectedMixColor].floatValue = it; selectedLook = "Personalizado" }, "%.0f",
                    listOf(Color(0xFF17191D), base.copy(alpha = 0.55f), base, Color.White))
                Text("Os ajustes afetam principalmente a faixa da cor selecionada e atualizam a prévia.", color = Color(0xFF858A94), fontSize = 10.sp)
                TextButton(onClick = { mixHue[selectedMixColor].floatValue = 0f; mixSaturation[selectedMixColor].floatValue = 0f; mixLuminance[selectedMixColor].floatValue = 0f }) {
                    Text("Redefinir " + mixNames[selectedMixColor], color = Color(0xFFB7F36B))
                }
            }
            AccordionSection("BIBLIOTECA DE LUTs", "Looks e presets para aplicar à imagem", lutExpanded, { lutExpanded = !lutExpanded }) {
                looksPanel()
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(onClick = { lutPicker.launch(arrayOf("*/*")) }, modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF30343C), contentColor = Color.White)) { Text("Importar .CUBE", fontSize = 11.sp) }
                    Button(onClick = { lutSaver.launch("AG-PhotoLab-${selectedLook.replace(" ", "-")}.cube") }, modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFB7F36B), contentColor = Color(0xFF101114))) { Text("Criar / Exportar", fontSize = 11.sp) }
                }
                Text(lutStatus, color = Color(0xFF858A94), fontSize = 10.sp)
            }
            AccordionSection("AG VIDEO LOOKS", "22 looks exclusivos • prévias animadas", videoLooksExpanded, { videoLooksExpanded = !videoLooksExpanded }) {
                if (selectedKind == "Vídeo selecionado") {
                    VideoLutLibraryPanel(source = previewBitmap, selectedName = selectedVideoLook) { preset ->
                        selectedVideoLook = preset.name
                        selectedLook = preset.name
                        activeLut = null
                        lutPreviewBitmap = null
                        exposure = preset.exposure
                        contrast = preset.contrast
                        saturation = preset.saturation
                        temperature = preset.temperature
                        tint = preset.tint
                        lutStatus = "Look de vídeo ativo na prévia: ${preset.name}"
                    }
                    Text("As miniaturas têm animação de demonstração. A aplicação quadro a quadro e a exportação do vídeo completo ainda precisam do renderizador de vídeo.", color = Color(0xFF858A94), fontSize = 10.sp)
                } else {
                    Text("Selecione um vídeo para abrir os 22 looks autorais com prévias animadas. Esta biblioteca é exclusiva para vídeo.", color = Color(0xFFB7F36B), fontSize = 11.sp)
                }
            }

            }
            AccordionSection("MÁSCARAS", "Seleções locais e automáticas", masksExpanded, { masksExpanded = !masksExpanded }) {
                val maskGroups = listOf(
                    listOf("Selecionar assunto" to "♙", "Selecionar céu" to "☁", "Selecionar fundo" to "▧"),
                    listOf("Pincel" to "✎", "Degradê linear" to "▱", "Degradê radial" to "◉"),
                    listOf("Gama de cores" to "◍", "Intervalo de cores" to "◌")
                )
                Column(
                    Modifier.fillMaxWidth().background(Color(0xFF1B1E24), RoundedCornerShape(12.dp)).padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("Criar máscara", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                            Text(if (maskCreated) "Ferramenta: $selectedMask" else "Escolha uma ferramenta para começar", color = Color(0xFF9298A2), fontSize = 10.sp)
                        }
                        TextButton(
                            onClick = { maskMenuExpanded = !maskMenuExpanded },
                            modifier = Modifier.size(44.dp).background(Color(0xFFB7F36B), RoundedCornerShape(10.dp))
                        ) { Text(if (maskMenuExpanded) "−" else "⊕", color = Color(0xFF101114), fontSize = 25.sp, fontWeight = FontWeight.Bold) }
                    }
                    if (maskMenuExpanded) {
                        maskGroups.forEachIndexed { groupIndex, group ->
                            if (groupIndex > 0) androidx.compose.material3.Divider(color = Color(0xFF414650), thickness = 1.dp)
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                group.forEach { (option, glyph) ->
                                    TextButton(
                                        onClick = { maskTutorialOption = option },
                                        modifier = Modifier.fillMaxWidth(),
                                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp, vertical = 5.dp)
                                    ) {
                                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                            Text(glyph, color = Color(0xFFB7F36B), fontSize = 21.sp, modifier = Modifier.width(28.dp))
                                            Text(option, color = Color.White, fontSize = 12.sp)
                                            Spacer(Modifier.weight(1f))
                                            Text("›", color = Color(0xFF9298A2), fontSize = 20.sp)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                val maskTabs = listOf("Luz" to "☼", "Cor" to "◉", "Efeito" to "✧", "Detalhes" to "◇", "Ótica" to "◎")
                Text("AJUSTES DA MÁSCARA", color = Color(0xFFB7F36B), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                Text(if (maskReady) "Selecione uma categoria para abrir seus controles." else "As categorias ficam disponíveis após a seleção da área.", color = Color(0xFF858A94), fontSize = 10.sp)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    maskTabs.forEach { (tab, glyph) ->
                        Column(
                            Modifier.weight(1f).background(if (activeMaskTab == tab && maskReady) Color(0xFF343B2D) else Color(0xFF20242B), RoundedCornerShape(8.dp))
                                .clickable(enabled = maskReady) { if (maskReady) activeMaskTab = tab }.padding(vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(glyph, color = if (!maskReady) Color(0xFF555B65) else if (activeMaskTab == tab) Color(0xFFB7F36B) else Color(0xFFB8BEC8), fontSize = 19.sp)
                            Text(tab, color = if (!maskReady) Color(0xFF666C76) else if (activeMaskTab == tab) Color(0xFFB7F36B) else Color.White, fontSize = 9.sp, fontWeight = if (activeMaskTab == tab) FontWeight.Bold else FontWeight.Normal)
                        }
                    }
                }
                if (maskCreated) {
                    Text(maskStatus, color = if (maskReady) Color(0xFFB7F36B) else Color(0xFFFFC46B), fontSize = 10.sp)
                    if (selectedMask == "Pincel") {
                        Text("Pincele diretamente sobre a foto para definir a área.", color = Color.White, fontSize = 11.sp)
                        AdjustmentRow("Tamanho", brushSize, 0.01f..0.12f, { brushSize = it }, "%.2f")
                    } else if (selectedMask == "Degradê linear" || selectedMask == "Degradê radial") {
                        Text("Arraste na foto para posicionar e dimensionar o degradê.", color = Color.White, fontSize = 11.sp)
                    } else if (selectedMask == "Gama de cores" || selectedMask == "Intervalo de cores") {
                        Text("Ajuste o matiz para definir a faixa de cores que será selecionada.", color = Color.White, fontSize = 10.sp)
                        AdjustmentRow("Matiz da seleção", colorRangeHue, 0f..360f, { colorRangeHue = it }, "%.0f°")
                    } else {
                        Text("A seleção é calculada automaticamente. Os ajustes abaixo afetam somente a área selecionada.", color = Color.White, fontSize = 10.sp)
                    }
                    if (maskReady && activeMaskTab.isNotBlank()) Column(
                        Modifier.fillMaxWidth().background(Color(0xFF20242B), RoundedCornerShape(10.dp)).padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        when (activeMaskTab) {
                            "Luz" -> {
                                AdjustmentRow("Exposição", localMaskExposure, -2f..2f, { localMaskExposure = it }, "%.1f")
                                AdjustmentRow("Contraste", localMaskContrast, 0f..2f, { localMaskContrast = it }, "%.2f")
                                AdjustmentRow("Realces", localMaskHighlights, -100f..100f, { localMaskHighlights = it }, "%.0f")
                                AdjustmentRow("Sombras", localMaskShadows, -100f..100f, { localMaskShadows = it }, "%.0f")
                                AdjustmentRow("Brancos", localMaskWhites, -100f..100f, { localMaskWhites = it }, "%.0f")
                                AdjustmentRow("Pretos", localMaskBlacks, -100f..100f, { localMaskBlacks = it }, "%.0f")
                            }
                            "Cor" -> {
                                AdjustmentRow("Temperatura", localMaskTemperature, -100f..100f, { localMaskTemperature = it }, "%.0f")
                                AdjustmentRow("Matiz", localMaskTint, -100f..100f, { localMaskTint = it }, "%.0f")
                                AdjustmentRow("Saturação", localMaskSaturation, 0f..2f, { localMaskSaturation = it }, "%.2f")
                                AdjustmentRow("Matiz de cor", localMaskHue, -180f..180f, { localMaskHue = it }, "%.0f°")
                            }
                            "Efeito" -> {
                                AdjustmentRow("Textura", localMaskTexture, -100f..100f, { localMaskTexture = it }, "%.0f")
                                AdjustmentRow("Claridade", localMaskClarity, -100f..100f, { localMaskClarity = it }, "%.0f")
                                AdjustmentRow("Desembaçar", localMaskDehaze, -100f..100f, { localMaskDehaze = it }, "%.0f")
                            }
                            "Detalhes" -> {
                                AdjustmentRow("Nitidez", localMaskSharpening, 0f..100f, { localMaskSharpening = it }, "%.0f")
                                AdjustmentRow("Redução de ruído", localMaskNoise, 0f..100f, { localMaskNoise = it }, "%.0f")
                            }
                            "Ótica" -> {
                                AdjustmentRow("Reduzir moiré", localMaskMoire, 0f..100f, { localMaskMoire = it }, "%.0f")
                                AdjustmentRow("Remover bordas", localMaskFringe, 0f..100f, { localMaskFringe = it }, "%.0f")
                            }
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        TextButton(onClick = { clearCurrentMask(); maskedPreviewBitmap = null; selectionOverlayBitmap = null; activeSelectionMask = null; maskReady = false; maskCreated = false; activeMaskTab = "" }) { Text("Limpar máscara", color = Color(0xFFB7F36B)) }
                        TextButton(onClick = {
                            localMaskExposure = 0f; localMaskSaturation = 1f; localMaskContrast = 1f
                            localMaskTemperature = 0f; localMaskTint = 0f; localMaskHue = 0f
                            localMaskHighlights = 0f; localMaskShadows = 0f; localMaskWhites = 0f; localMaskBlacks = 0f
                            localMaskTexture = 0f; localMaskClarity = 0f; localMaskDehaze = 0f
                            localMaskSharpening = 0f; localMaskNoise = 0f; localMaskMoire = 0f; localMaskFringe = 0f
                            brushSize = 0.045f
                        }) { Text("Redefinir ajustes", color = Color(0xFFB7F36B)) }
                    }
                    Text(if (selectedKind == "Foto selecionada") "Máscara ativa: $selectedMask" else "Abra uma foto para usar as máscaras.", color = Color(0xFF858A94), fontSize = 10.sp)
                }
                maskTutorialOption?.let { option ->
                    val description = when (option) {
                        "Selecionar assunto" -> "Identifica a pessoa ou o objeto principal da foto e cria uma seleção ao redor dele."
                        "Selecionar céu" -> "Seleciona a região do céu para permitir ajustes independentes no azul, nas nuvens e na luminosidade."
                        "Selecionar fundo" -> "Separa a pessoa do cenário e seleciona o fundo para edição independente."
                        "Pincel" -> "Pinte diretamente sobre a foto para adicionar ou definir manualmente a área da máscara."
                        "Degradê linear" -> "Arraste sobre a imagem para criar uma transição gradual em linha reta."
                        "Degradê radial" -> "Crie uma área circular ou oval com transição suave para destacar uma região."
                        "Gama de cores" -> "Escolha uma faixa de matiz para selecionar áreas que tenham cores semelhantes."
                        else -> "Defina uma faixa de cores pelo matiz para selecionar regiões semelhantes na imagem."
                    }
                    val glyph = maskGroups.flatten().first { it.first == option }.second
                    AlertDialog(
                        onDismissRequest = { maskTutorialOption = null },
                        title = { Text("Criar máscara") },
                        text = {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Box(
                                    Modifier.fillMaxWidth().height(132.dp).background(Color(0xFF20252D), RoundedCornerShape(12.dp)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(glyph, color = Color(0xFFB7F36B), fontSize = 64.sp)
                                }
                                Text(option, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                Text(description, color = Color(0xFFB8BEC8), fontSize = 12.sp)
                                Text("Depois de criar, você poderá ajustar a máscara diretamente na foto.", color = Color(0xFF9298A2), fontSize = 10.sp)
                            }
                        },
                        confirmButton = {
                            Button(onClick = {
                                if (previewBitmap == null || selectedKind != "Foto selecionada") {
                                    maskStatus = "Selecione uma foto antes de criar a máscara."
                                } else {
                                selectedMask = option
                                clearCurrentMask()
                                maskedPreviewBitmap = null
                                selectionOverlayBitmap = null
                                activeSelectionMask = null
                                maskReady = false
                                activeMaskTab = ""
                                maskCreated = true
                                maskMenuExpanded = false
                                maskTutorialOption = null
                                }
                            }, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFB7F36B), contentColor = Color(0xFF101114))) {
                                Text("Criar")
                            }
                        },
                        dismissButton = { TextButton(onClick = { maskTutorialOption = null }) { Text("Voltar") } }
                    )
                }
            }
            AccordionSection("FERRAMENTAS DE IA", "Segmentação real de pessoas e efeitos inteligentes", aiExpanded, { aiExpanded = !aiExpanded }) {
                AiEffectsStudio(
                    onBack = {},
                    sourceBitmap = previewBitmap,
                    embedded = true,
                    onApplyEffect = { effect, strength ->
                        if (selectedKind != "Foto selecionada" || previewBitmap == null) {
                            aiStatus = "Selecione uma foto antes de executar este efeito."
                        } else {
                            aiScope.launch {
                                aiProcessing = true
                                aiStatus = "A IA está identificando a pessoa e separando o fundo..."
                                try {
                                    val result = AiEngineRouter.processPhoto(context, previewBitmap!!, effect, strength)
                                    aiProcessedBitmap = result
                                    aiStatus = "Concluído: $effect. A prévia já mostra o resultado."
                                } catch (error: Exception) {
                                    aiStatus = "Não foi possível processar: ${error.message ?: "tente outra foto"}"
                                } finally {
                                    aiProcessing = false
                                }
                            }
                        }
                    }
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (aiProcessing) androidx.compose.material3.CircularProgressIndicator(
                        modifier = Modifier.size(18.dp), color = Color(0xFFB7F36B), strokeWidth = 2.dp
                    )
                    Text(aiStatus, color = if (aiProcessing) Color(0xFFB7F36B) else Color(0xFF858A94), fontSize = 10.sp)
                }
                TextButton(onClick = { aiProcessedBitmap = null; aiStatus = "Prévia original restaurada." }) {
                    Text("Restaurar foto original", color = Color(0xFFB7F36B))
                }
            }
            Text("A prévia aplica Mix de Cores, nitidez, redução de ruído e efeitos compatíveis. A exportação em resolução total será refinada em etapa própria.", color = Color(0xFF858A94), fontSize = 10.sp)
        }
    }

    if (showReferenceLut) {
        ReferenceLutStudio(onBack = { showReferenceLut = false })
    } else {
    Surface(modifier = Modifier.fillMaxSize(), color = Color(0xFF101114)) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val tablet = maxWidth >= 700.dp
            tabletLayout = tablet
            Column(Modifier.fillMaxSize().padding(horizontal = if (tablet) 16.dp else 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("AG PHOTOLAB", color = Color(0xFFB7F36B), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        Text("Estúdio de imagem", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            TextButton(onClick = { showReferenceLut = true }) { Text("LUT IA", color = Color(0xFFB7F36B), fontWeight = FontWeight.Bold) }
                            Text("0.7.0", color = Color(0xFF858A94), fontSize = 12.sp)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box {
                                TextButton(onClick = { mobileMenuExpanded = true }, modifier = Modifier.size(36.dp)) { Text("⋮", color = Color.White, fontSize = 23.sp) }
                                DropdownMenu(expanded = mobileMenuExpanded, onDismissRequest = { mobileMenuExpanded = false }) {
                                    DropdownMenuItem(text = { Text("Salvar cópia no dispositivo") }, onClick = { mobileMenuExpanded = false; exportDialogOpen = true })
                                    DropdownMenuItem(text = { Text("Criar predefinição") }, onClick = {
                                        mobileMenuExpanded = false
                                        newPresetName = selectedLook.takeIf { it != "Original" && it != "Personalizado" }.orEmpty()
                                        savePresetDialogOpen = true
                                    })
                                    DropdownMenuItem(text = { Text("Copiar configurações") }, onClick = {
                                        mobileMenuExpanded = false
                                        val value = "Exposição=$exposure; Contraste=$contrast; Saturação=$saturation; Temperatura=$temperature; Matiz=$tint; Vibração=$vibrance"
                                        val clipboard = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                                        clipboard.setPrimaryClip(android.content.ClipData.newPlainText("Configurações AG-PhotoLab", value))
                                        exportStatus = "Configurações copiadas."
                                    })
                                }
                            }
                            TextButton(onClick = { exportDialogOpen = true }, modifier = Modifier.size(36.dp)) { Text("⇩", color = Color.White, fontSize = 20.sp) }
                            TextButton(onClick = { shareDialogOpen = true }, modifier = Modifier.size(36.dp)) { Text("↗", color = Color.White, fontSize = 21.sp) }
                        }
                    }
                }
                if (savePresetDialogOpen) {
                    AlertDialog(
                        onDismissRequest = { savePresetDialogOpen = false },
                        title = { Text("Salvar predefinição") },
                        text = {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Salve os ajustes atuais para reutilizar em outras fotos.", color = Color(0xFF9298A2), fontSize = 12.sp)
                                androidx.compose.material3.OutlinedTextField(value = newPresetName, onValueChange = { newPresetName = it.take(32) }, label = { Text("Nome da predefinição") }, singleLine = true)
                            }
                        },
                        confirmButton = {
                            TextButton(onClick = {
                                val name = newPresetName.trim()
                                if (name.isNotEmpty()) {
                                    val preset = LutPreset(name, "PREDEFINIÇÕES", exposure, contrast, saturation, temperature, tint)
                                    savedPresets.removeAll { it.name.equals(name, ignoreCase = true) }
                                    savedPresets.add(0, preset)
                                    val records = savedPresets.map { listOf(it.name.replace("|", " "), it.exposure, it.contrast, it.saturation, it.temperature, it.tint).joinToString("|") }.toSet()
                                    context.getSharedPreferences("ag_photolab_presets", android.content.Context.MODE_PRIVATE).edit().putStringSet("items", records).apply()
                                    lutStatus = "Predefinição '$name' salva nesta biblioteca."
                                    savePresetDialogOpen = false
                                }
                            }) { Text("Salvar") }
                        },
                        dismissButton = { TextButton(onClick = { savePresetDialogOpen = false }) { Text("Cancelar") } }
                    )
                }
                if (exportDialogOpen) {
                    AlertDialog(
                        onDismissRequest = { exportDialogOpen = false },
                        title = { Text("Exportar como") },
                        text = {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Configuração", color = Color(0xFFB7F36B), fontWeight = FontWeight.Bold)
                                Box {
                                    TextButton(onClick = { formatMenuExpanded = true }) { Text("Tipo de arquivo: $exportFormat  ▾") }
                                    DropdownMenu(expanded = formatMenuExpanded, onDismissRequest = { formatMenuExpanded = false }) {
                                        listOf("JPG", "AVIF", "DNG", "Original").forEach { option ->
                                            DropdownMenuItem(text = { Text(option) }, onClick = { exportFormat = option; formatMenuExpanded = false })
                                        }
                                    }
                                }
                                Text("Dimensões", color = Color(0xFFB7F36B), fontWeight = FontWeight.Bold)
                                Box {
                                    TextButton(onClick = { dimensionMenuExpanded = true }) { Text("$exportDimension  ▾") }
                                    DropdownMenu(expanded = dimensionMenuExpanded, onDismissRequest = { dimensionMenuExpanded = false }) {
                                        listOf("Maior disponível", "Pequeno • 2048 px", "Personalizar").forEach { option ->
                                            DropdownMenuItem(text = { Text(option) }, onClick = { exportDimension = option; dimensionMenuExpanded = false })
                                        }
                                    }
                                }
                                if (exportDimension == "Personalizar") {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        androidx.compose.material3.OutlinedTextField(value = customExportWidth, onValueChange = { customExportWidth = it.filter { c -> c.isDigit() } }, label = { Text("Largura") }, modifier = Modifier.weight(1f), singleLine = true)
                                        androidx.compose.material3.OutlinedTextField(value = customExportHeight, onValueChange = { customExportHeight = it.filter { c -> c.isDigit() } }, label = { Text("Altura") }, modifier = Modifier.weight(1f), singleLine = true)
                                    }
                                }
                                if (exportFormat == "DNG") Text("DNG requer dados RAW originais da câmera.", color = Color(0xFFFFC36B), fontSize = 11.sp)
                            }
                        },
                        confirmButton = {
                            TextButton(onClick = {
                                exportDialogOpen = false
                                val source = aiProcessedBitmap ?: maskedPreviewBitmap ?: detailPreviewBitmap ?: mixPreviewBitmap ?: lutPreviewBitmap ?: previewBitmap
                                if (source == null || selectedKind != "Foto selecionada") exportStatus = "Selecione uma foto antes de exportar."
                                else if (exportFormat == "DNG") exportStatus = "Não é possível gerar DNG verdadeiro a partir desta imagem."
                                else if (exportFormat == "AVIF") exportStatus = "Exportação AVIF ainda precisa ser implementada."
                                else if (exportFormat == "Original") {
                                    val uri = selectedUri
                                    if (uri != null) runCatching {
                                        val intent = Intent(Intent.ACTION_VIEW).apply { setDataAndType(uri, context.contentResolver.getType(uri) ?: "image/*"); addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION) }
                                        context.startActivity(intent)
                                    }.onFailure { exportStatus = "Não foi possível abrir o original." }
                                } else {
                                    val width = when (exportDimension) {
                                        "Pequeno • 2048 px" -> 2048
                                        "Personalizar" -> customExportWidth.toIntOrNull() ?: 0
                                        else -> source.width
                                    }
                                    val height = when (exportDimension) {
                                        "Pequeno • 2048 px" -> (source.height * (2048f / source.width)).toInt().coerceAtLeast(1)
                                        "Personalizar" -> customExportHeight.toIntOrNull() ?: 0
                                        else -> source.height
                                    }
                                    if (width <= 0 || height <= 0 || width > 12000 || height > 12000) exportStatus = "Informe dimensões válidas (máximo 12000 px)."
                                    else {
                                        val adjusted = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
                                        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { colorFilter = ColorMatrixColorFilter(buildAdjustmentMatrix(exposure, contrast, saturation, temperature, tint, vibrance, curveMaster, curveRed, curveGreen, curveBlue, shadows, blacks, whites, highlights).values) }
                                        android.graphics.Canvas(adjusted).drawBitmap(source, 0f, 0f, paint)
                                        exportBitmap = Bitmap.createScaledBitmap(cropBitmapToAspect(adjusted, cropAspect), width, height, true)
                                        photoExporter.launch("AG-PhotoLab-${System.currentTimeMillis()}.jpg")
                                    }
                                }
                            }) { Text("Exportar") }
                        },
                        dismissButton = { TextButton(onClick = { exportDialogOpen = false }) { Text("Cancelar") } }
                    )
                }
                if (shareDialogOpen) {
                    AlertDialog(
                        onDismissRequest = { shareDialogOpen = false },
                        title = { Text("Compartilhar") },
                        text = {
                            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                (aiProcessedBitmap ?: maskedPreviewBitmap ?: detailPreviewBitmap ?: mixPreviewBitmap ?: lutPreviewBitmap ?: previewBitmap)?.let {
                                    Image(it.asImageBitmap(), contentDescription = "Foto selecionada", modifier = Modifier.fillMaxWidth().height(140.dp), contentScale = ContentScale.Fit)
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    TextButton(onClick = { shareDialogOpen = false; exportDialogOpen = true }) { Text("Instagram") }
                                    TextButton(onClick = { shareDialogOpen = false; exportDialogOpen = true }) { Text("WhatsApp") }
                                }
                                TextButton(onClick = {
                                    shareDialogOpen = false
                                    val uri = selectedUri
                                    if (uri != null) runCatching {
                                        val intent = Intent(Intent.ACTION_SEND).apply { type = context.contentResolver.getType(uri) ?: "image/*"; putExtra(Intent.EXTRA_STREAM, uri); addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION) }
                                        context.startActivity(Intent.createChooser(intent, "Compartilhar foto"))
                                    }.onFailure { exportStatus = "Não foi possível compartilhar." }
                                    else exportStatus = "Selecione uma foto antes de compartilhar."
                                }) { Text("Compartilhar") }
                                TextButton(onClick = { shareDialogOpen = false; exportDialogOpen = true }) { Text("Exportar como") }
                            }
                        },
                        confirmButton = { TextButton(onClick = { shareDialogOpen = false }) { Text("Fechar") } }
                    )
                }
                if (tablet) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        listOf("Clássico", "Estúdio", "Personalizado").forEach { mode ->
                            val active = layoutMode == mode
                            TextButton(onClick = { layoutMode = mode }, modifier = Modifier.weight(1f)
                                .background(if (active) Color(0xFFB7F36B) else Color(0xFF252830), RoundedCornerShape(10.dp))) {
                                Text(mode, color = if (active) Color(0xFF101114) else Color.White, fontSize = 11.sp,
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium)
                            }
                        }
                    }
                }

                if (!tablet) {
                    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        previewPanel(
                            Modifier.fillMaxWidth().weight(1f).padding(horizontal = 2.dp)
                        )
                        Column(
                            Modifier.fillMaxWidth().weight(0.78f).verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            when (selectedMobileTool) {
                                "Cortar" -> {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text("GIRAR E ESPELHAR", color = Color(0xFFB7F36B), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            TextButton(onClick = { manualRotation = (manualRotation - 90 + 360) % 360 }) { Text("↶ Girar", color = Color.White) }
                                            TextButton(onClick = { manualRotation = (manualRotation + 90) % 360 }) { Text("Girar ↷", color = Color.White) }
                                            TextButton(onClick = { flipHorizontal = !flipHorizontal }) { Text("⇋", color = Color.White) }
                                            TextButton(onClick = { flipVertical = !flipVertical }) { Text("⇵", color = Color.White) }
                                        }
                                        Text("PROPORÇÃO", color = Color(0xFFB7F36B), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            listOf(
                                                "Original" to 0f,
                                                "Instagram 1:1" to 1f,
                                                "Instagram 4:5" to 0.8f,
                                                "TikTok 9:16" to (9f / 16f),
                                                "16:9" to (16f / 9f)
                                            ).forEach { (label, ratio) ->
                                                TextButton(onClick = {
                                                     pendingCropAspect = ratio
                                                     when (label) {
                                                         "Original" -> { cropWidth = (previewBitmap?.width ?: 1080).toString(); cropHeight = (previewBitmap?.height ?: 1080).toString() }
                                                         "Instagram 1:1" -> { cropWidth = "1080"; cropHeight = "1080" }
                                                         "Instagram 4:5" -> { cropWidth = "1080"; cropHeight = "1350" }
                                                         "TikTok 9:16" -> { cropWidth = "1080"; cropHeight = "1920" }
                                                         "16:9" -> { cropWidth = "1920"; cropHeight = "1080" }
                                                     }
                                                 }) {
                                                    Text(label, color = if (pendingCropAspect == ratio) Color(0xFFB7F36B) else Color.White, fontSize = 10.sp)
                                                }
                                            }
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Button(
                                                onClick = { cropAspect = pendingCropAspect; cropDimensionsConfirmed = true },
                                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFB7F36B), contentColor = Color(0xFF101114))
                                            ) { Text("Confirmar proporção") }
                                            Text(
                                                if (cropAspect == pendingCropAspect) "Proporção aplicada" else "Toque para aplicar",
                                                color = Color(0xFF858A94),
                                                fontSize = 10.sp
                                            )
                                        }
                                        Text("DIMENSÃO PERSONALIZADA (px)", color = Color(0xFFB7F36B), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            androidx.compose.material3.OutlinedTextField(value = cropWidth, onValueChange = { value -> cropWidth = value.filter(Char::isDigit).take(5); cropDimensionsConfirmed = false; val w = cropWidth.toIntOrNull() ?: 0; val h = cropHeight.toIntOrNull() ?: 0; if (w > 0 && h > 0) pendingCropAspect = w.toFloat() / h }, label = { Text("Largura") }, modifier = Modifier.weight(1f), singleLine = true)
                                            androidx.compose.material3.OutlinedTextField(value = cropHeight, onValueChange = { value -> cropHeight = value.filter(Char::isDigit).take(5); cropDimensionsConfirmed = false; val w = cropWidth.toIntOrNull() ?: 0; val h = cropHeight.toIntOrNull() ?: 0; if (w > 0 && h > 0) pendingCropAspect = w.toFloat() / h }, label = { Text("Altura") }, modifier = Modifier.weight(1f), singleLine = true)
                                        }
                                        Text("A prévia acompanha a proporção escolhida. Digite largura e altura para uma dimensão personalizada; ao confirmar, o corte e a resolução final serão aplicados na exportação.", color = Color(0xFF858A94), fontSize = 10.sp)
                                    }
                                }
                                "Predefinições" -> looksPanel()
                                "Editar" -> toolsPanel()
                                "Máscara" -> {
                                    masksExpanded = true
                                    toolsPanel()
                                }
                                "Remover" -> {
                                    aiExpanded = true
                                    toolsPanel()
                                }
                            }
                        }
                        Row(
                            Modifier.fillMaxWidth()
                                .background(Color(0xFF1B1B1B), RoundedCornerShape(16.dp))
                                .padding(horizontal = 3.dp, vertical = 5.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            listOf("Cortar", "Predefinições", "Editar", "Máscara", "Remover").forEach { item ->
                                val active = selectedMobileTool == item
                                Column(
                                    Modifier.weight(1f).clickable {
                                        selectedMobileTool = item
                                        lightingExpanded = item == "Editar"
                                        colorExpanded = item == "Editar"
                                        colorMixExpanded = false
                                        autoRetouchExpanded = false
                                        effectsExpanded = false
                                        detailExpanded = false
                                        lutExpanded = item == "Predefinições"
                                        videoLooksExpanded = false
                                        curvesExpanded = false
                                        masksExpanded = item == "Máscara"
                                        aiExpanded = item == "Remover"
                                    }.padding(vertical = 5.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Text(
                                        when (item) {
                                            "Predefinições" -> "◉"
                                            "Cortar" -> "⌗"
                                            "Editar" -> "☷"
                                            "Máscara" -> "◌"
                                            else -> "◇"
                                        },
                                        color = if (active) Color(0xFFB7F36B) else Color(0xFFCCCCCC),
                                        fontSize = 21.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        item,
                                        color = if (active) Color(0xFFB7F36B) else Color(0xFFCCCCCC),
                                        fontSize = 8.sp,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                } else if (layoutMode == "Estúdio" && tablet) {
                    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        previewPanel(Modifier.weight(1.35f).fillMaxHeight())
                        Column(Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            toolsPanel()
                        }
                    }
                } else if (layoutMode == "Personalizado") {
                    if (tablet) {
                        Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            customOrder.forEach { panel ->
                                when (panel) {
                                    "Preview" -> previewPanel(Modifier.weight(1.2f).fillMaxHeight())
                                    "Ferramentas" -> Column(Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState())) { mediaPanel(); Spacer(Modifier.height(8.dp)); looksPanel() }
                                    "Ajustes" -> Column(Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState())) { adjustmentsPanel() }
                                }
                            }
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("ORGANIZAR PAINÉIS • use as setas para mudar a posição", color = Color(0xFF858A94), fontSize = 10.sp)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                customOrder.forEach { panel ->
                                    Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                                        Text(panel, color = Color.White, fontSize = 10.sp, modifier = Modifier.weight(1f))
                                        TextButton(onClick = { movePanel(panel, -1) }) { Text("↑", color = Color(0xFFB7F36B)) }
                                        TextButton(onClick = { movePanel(panel, 1) }) { Text("↓", color = Color(0xFFB7F36B)) }
                                    }
                                }
                            }
                        }
                    } else {
                        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            customOrder.forEach { panel ->
                                when (panel) {
                                    "Preview" -> previewPanel(Modifier.fillMaxWidth().height(300.dp))
                                    "Ferramentas" -> mediaPanel()
                                    "Ajustes" -> Column { looksPanel(); adjustmentsPanel() }
                                }
                            }
                            Text("ORGANIZAR PAINÉIS", color = Color(0xFF858A94), fontSize = 10.sp)
                            customOrder.forEach { panel ->
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(panel, color = Color.White, modifier = Modifier.weight(1f))
                                    TextButton(onClick = { movePanel(panel, -1) }) { Text("↑", color = Color(0xFFB7F36B)) }
                                    TextButton(onClick = { movePanel(panel, 1) }) { Text("↓", color = Color(0xFFB7F36B)) }
                                }
                            }
                        }
                    }
                } else {
                    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        previewPanel(Modifier.fillMaxWidth().height(if (tablet) 430.dp else 300.dp))
                        toolsPanel()
                    }
                }
            }
        }
    }
}

}

@Composable
private fun AccordionSection(
    title: String,
    subtitle: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    content: @Composable () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth()
            .background(Color(0xFF1B1E24), RoundedCornerShape(12.dp))
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        TextButton(onClick = onToggle, modifier = Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.Start) {
                    Text(title, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Text(subtitle, color = Color(0xFF858A94), fontSize = 10.sp)
                }
                Text(if (expanded) "⌄" else "›", color = Color(0xFFB7F36B), fontSize = 22.sp, fontWeight = FontWeight.Bold)
            }
        }
        if (expanded) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) { content() }
        }
    }
}

private fun cropBitmapToAspect(source: Bitmap, aspect: Float): Bitmap {
    if (aspect <= 0f) return source
    val sourceAspect = source.width.toFloat() / source.height.toFloat()
    val width: Int
    val height: Int
    if (sourceAspect > aspect) {
        height = source.height
        width = (height * aspect).toInt().coerceIn(1, source.width)
    } else {
        width = source.width
        height = (width / aspect).toInt().coerceIn(1, source.height)
    }
    val left = (source.width - width) / 2
    val top = (source.height - height) / 2
    return Bitmap.createBitmap(source, left, top, width, height)
}

private fun buildAdjustmentMatrix(
    exposure: Float,
    contrast: Float,
    saturation: Float,
    temperature: Float,
    tint: Float,
    vibrance: Float,
    curveMaster: Float,
    curveRed: Float,
    curveGreen: Float,
    curveBlue: Float,
    shadows: Float,
    blacks: Float,
    whites: Float,
    highlights: Float
): ColorMatrix {
    val exposureFactor = Math.pow(2.0, exposure.toDouble()).toFloat() * (1f + whites * 0.16f + highlights * 0.10f)
    val scale = exposureFactor * contrast * (1f - highlights * 0.08f)
    val offset = 128f * (1f - contrast) * exposureFactor + shadows * 42f + blacks * 58f + whites * 24f - highlights * 18f
    val effectiveSaturation = (saturation + vibrance * (1f - saturation * 0.65f) * 0.65f).coerceIn(0f, 2.5f)
    val inverse = 1f - effectiveSaturation
    val red = 0.213f * inverse
    val green = 0.715f * inverse
    val blue = 0.072f * inverse
    val warmShift = temperature * 0.65f
    val tintShift = tint * 0.45f
    val master = curveMaster.coerceIn(0.5f, 1.5f)
    val r = master * curveRed.coerceIn(0.5f, 1.5f)
    val g = master * curveGreen.coerceIn(0.5f, 1.5f)
    val b = master * curveBlue.coerceIn(0.5f, 1.5f)

    return ColorMatrix(
        floatArrayOf(
            (red + effectiveSaturation) * scale * r, green * scale * r, blue * scale * r, 0f, (offset + warmShift) * r + 128f * (1f - r),
            red * scale * g, (green + effectiveSaturation) * scale * g, blue * scale * g, 0f, (offset - tintShift) * g + 128f * (1f - g),
            red * scale * b, green * scale * b, (blue + effectiveSaturation) * scale * b, 0f, (offset - warmShift) * b + 128f * (1f - b),
            0f, 0f, 0f, 1f, 0f
        )
    )
}


private fun applyAutoRetouch(source: Bitmap, strength: Float, mode: String): Bitmap {
    val w = source.width
    val h = source.height
    val input = IntArray(w * h)
    source.getPixels(input, 0, w, 0, 0, w, h)
    val output = input.copyOf()
    val amount = strength.coerceIn(0f, 1f)
    if (amount <= 0f) return source.copy(Bitmap.Config.ARGB_8888, true)
    for (y in 1 until h - 1) {
        for (x in 1 until w - 1) {
            val i = y * w + x
            val center = input[i]
            val cr = android.graphics.Color.red(center).toFloat()
            val cg = android.graphics.Color.green(center).toFloat()
            val cb = android.graphics.Color.blue(center).toFloat()
            var sr = 0f; var sg = 0f; var sb = 0f
            var count = 0
            for (dy in -1..1) for (dx in -1..1) {
                val p = input[(y + dy) * w + x + dx]
                sr += android.graphics.Color.red(p); sg += android.graphics.Color.green(p); sb += android.graphics.Color.blue(p); count++
            }
            val br = sr / count; val bg = sg / count; val bb = sb / count
            val blend = when (mode) {
                "skin" -> amount * 0.38f
                "noise" -> amount * 0.62f
                "sharp" -> 0f
                else -> amount * 0.28f
            }
            val sharpen = if (mode == "sharp" || mode == "pro") amount * 0.75f else 0f
            fun channel(c: Float, blur: Float): Int =
                (c + (c - blur) * sharpen - (c - blur) * blend).toInt().coerceIn(0, 255)
            output[i] = android.graphics.Color.argb(
                android.graphics.Color.alpha(center),
                channel(cr, br), channel(cg, bg), channel(cb, bb)
            )
        }
    }
    return Bitmap.createBitmap(output, w, h, Bitmap.Config.ARGB_8888)
}

private fun applyHslColorMix(
    source: Bitmap,
    hueAdjustments: List<Float>,
    saturationAdjustments: List<Float>,
    luminanceAdjustments: List<Float>
): Bitmap {
    if (hueAdjustments.all { it == 0f } && saturationAdjustments.all { it == 0f } && luminanceAdjustments.all { it == 0f }) return source
    val width = source.width
    val height = source.height
    val pixels = IntArray(width * height)
    source.getPixels(pixels, 0, width, 0, 0, width, height)
    val centers = floatArrayOf(0f, 30f, 60f, 120f, 180f, 220f, 275f, 330f)
    val hsv = FloatArray(3)
    for (i in pixels.indices) {
        val color = pixels[i]
        android.graphics.Color.colorToHSV(color, hsv)
        val originalHue = hsv[0]
        var hueShift = 0f
        var saturationShift = 0f
        var valueShift = 0f
        var totalWeight = 0f
        for (index in centers.indices) {
            val rawDistance = kotlin.math.abs(originalHue - centers[index])
            val distance = minOf(rawDistance, 360f - rawDistance)
            val weight = kotlin.math.exp(-(distance * distance) / (2.0 * 30.0 * 30.0)).toFloat()
            hueShift += hueAdjustments[index] * 0.45f * weight
            saturationShift += saturationAdjustments[index] / 100f * weight
            valueShift += luminanceAdjustments[index] / 100f * 0.45f * weight
            totalWeight += weight
        }
        val normalizer = maxOf(1f, totalWeight)
        hsv[0] = (originalHue + hueShift / normalizer + 360f) % 360f
        hsv[1] = (hsv[1] + saturationShift / normalizer).coerceIn(0f, 1f)
        hsv[2] = (hsv[2] + valueShift / normalizer).coerceIn(0f, 1f)
        pixels[i] = android.graphics.Color.HSVToColor(android.graphics.Color.alpha(color), hsv)
    }
    return Bitmap.createBitmap(pixels, width, height, Bitmap.Config.ARGB_8888)
}

private fun applyPhotoFinishing(
    source: Bitmap,
    sharpening: Float,
    noiseReduction: Float,
    colorNoise: Float,
    detailAmount: Float,
    detailSmoothness: Float,
    texture: Float,
    clarity: Float,
    dehaze: Float,
    vignette: Float,
    grain: Float,
    glowIntensity: Float,
    glowFluorescence: Float,
    glowDiffusion: Float,
    glowIrradiation: Float,
    glowMotion: Float
): Bitmap {
    val sharp = sharpening.coerceIn(0f, 100f) / 100f
    val denoise = noiseReduction.coerceIn(0f, 100f) / 100f
    val chromaDenoise = colorNoise.coerceIn(0f, 100f) / 100f
    val textureAmount = texture.coerceIn(-100f, 100f) / 100f
    val clarityAmount = clarity.coerceIn(-100f, 100f) / 100f
    val dehazeAmount = dehaze.coerceIn(-100f, 100f) / 100f
    val vignetteAmount = vignette.coerceIn(-100f, 100f) / 100f
    val grainAmount = grain.coerceIn(0f, 100f) / 100f
    val glow = (glowIntensity + glowFluorescence * 0.35f + glowIrradiation * 0.25f + glowMotion * 0.15f).coerceIn(0f, 160f) / 100f
    if (sharp == 0f && denoise == 0f && chromaDenoise == 0f && textureAmount == 0f &&
        clarityAmount == 0f && dehazeAmount == 0f && vignetteAmount == 0f && grainAmount == 0f &&
        glow == 0f && glowDiffusion == 0f && glowMotion == 0f) return source

    val width = source.width
    val height = source.height
    val input = IntArray(width * height)
    source.getPixels(input, 0, width, 0, 0, width, height)
    val output = IntArray(input.size)
    val detailFactor = 0.45f + detailAmount.coerceIn(0f, 100f) / 100f
    val smoothFactor = 0.5f + detailSmoothness.coerceIn(0f, 100f) / 200f
    val edgeStrength = sharp * detailFactor * 1.45f + textureAmount * 0.42f + clarityAmount * 0.58f
    val noiseBlend = denoise * (0.58f + (1f - smoothFactor) * 0.25f)
    val glowBlend = (glow * (0.12f + glowDiffusion.coerceIn(0f, 100f) / 100f * 0.22f)).coerceIn(0f, 0.45f)
    val centerX = width / 2f
    val centerY = height / 2f
    val maxRadius = kotlin.math.sqrt(centerX * centerX + centerY * centerY).coerceAtLeast(1f)

    for (y in 0 until height) {
        for (x in 0 until width) {
            val i = y * width + x
            val c = input[i]
            var blurR = 0f; var blurG = 0f; var blurB = 0f; var count = 0
            for (dy in -1..1) for (dx in -1..1) {
                val p = input[(y + dy).coerceIn(0, height - 1) * width + (x + dx).coerceIn(0, width - 1)]
                blurR += android.graphics.Color.red(p); blurG += android.graphics.Color.green(p); blurB += android.graphics.Color.blue(p); count++
            }
            blurR /= count; blurG /= count; blurB /= count
            val originalR = android.graphics.Color.red(c).toFloat()
            val originalG = android.graphics.Color.green(c).toFloat()
            val originalB = android.graphics.Color.blue(c).toFloat()
            val gray = 0.213f * originalR + 0.715f * originalG + 0.072f * originalB
            val distance = kotlin.math.sqrt((x - centerX) * (x - centerX) + (y - centerY) * (y - centerY)) / maxRadius
            val vignetteFactor = 1f - vignetteAmount * 0.72f * distance * distance
            val pseudoNoise = (((i.toLong() * 1103515245L + 12345L) ushr 16).toInt() and 255) / 127.5f - 1f
            val luminance = gray / 255f
            val highlightGlow = ((luminance - 0.48f) / 0.52f).coerceIn(0f, 1f) * glowBlend
            fun channel(value: Float, blurred: Float): Int {
                var v = value + (value - blurred) * edgeStrength
                v = v * (1f - noiseBlend) + blurred * noiseBlend
                v = gray + (v - gray) * (1f - chromaDenoise * 0.7f)
                v = (v - 127.5f) * (1f + dehazeAmount * 0.65f) + 127.5f
                v *= vignetteFactor
                v += blurred * highlightGlow
                v += pseudoNoise * grainAmount * 12f
                return v.toInt().coerceIn(0, 255)
            }
            output[i] = android.graphics.Color.argb(android.graphics.Color.alpha(c),
                channel(originalR, blurR), channel(originalG, blurG), channel(originalB, blurB))
        }
    }
    return Bitmap.createBitmap(output, width, height, Bitmap.Config.ARGB_8888)
}

@Composable
private fun InteractiveCurveGraph(points: List<Float>, accent: Color, onChanged: (Int, Float) -> Unit) {
    Canvas(Modifier.fillMaxWidth().height(190.dp).background(Color(0xFF111318), RoundedCornerShape(10.dp))
        .pointerInput(Unit) {
            detectDragGestures { change, _ ->
                val x = change.position.x.coerceIn(0f, size.width.toFloat())
                val y = change.position.y.coerceIn(0f, size.height.toFloat())
                val index = ((x / size.width) * 4f).toInt().coerceIn(0, 4)
                onChanged(index, (1f - y / size.height).coerceIn(0f, 1f))
                change.consume()
            }
        }.padding(10.dp)) {
        val w = size.width; val h = size.height
        for (i in 0..4) {
            drawLine(Color(0xFF343943), Offset(w * i / 4f, 0f), Offset(w * i / 4f, h), 1f)
            drawLine(Color(0xFF343943), Offset(0f, h * i / 4f), Offset(w, h * i / 4f), 1f)
        }
        val curve = Path()
        points.forEachIndexed { i, value ->
            val p = Offset(w * i / 4f, h * (1f - value.coerceIn(0f, 1f)))
            if (i == 0) curve.moveTo(p.x, p.y) else curve.lineTo(p.x, p.y)
        }
        drawPath(curve, accent, style = Stroke(width = 3.dp.toPx()))
        points.forEachIndexed { i, value -> drawCircle(accent, 6.dp.toPx(), Offset(w * i / 4f, h * (1f - value.coerceIn(0f, 1f)))) }
    }
}

@Composable
private fun GradientAdjustmentRow(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    format: String,
    gradientColors: List<Color>
) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Text(label, color = Color(0xFFD7D9DE), fontSize = 12.sp, modifier = Modifier.size(width = 82.dp, height = 22.dp))
        Box(modifier = Modifier.weight(1f).height(34.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxWidth().height(6.dp)) {
                drawLine(
                    brush = androidx.compose.ui.graphics.Brush.horizontalGradient(gradientColors),
                    start = Offset(0f, size.height / 2f),
                    end = Offset(size.width, size.height / 2f),
                    strokeWidth = size.height
                )
            }
            Slider(
                value = value,
                onValueChange = onValueChange,
                valueRange = range,
                modifier = Modifier.fillMaxWidth(),
                colors = androidx.compose.material3.SliderDefaults.colors(
                    thumbColor = Color.White,
                    activeTrackColor = Color.Transparent,
                    inactiveTrackColor = Color.Transparent,
                    activeTickColor = Color.Transparent,
                    inactiveTickColor = Color.Transparent
                )
            )
        }
        Text(String.format(java.util.Locale.US, format, value), color = Color.White, fontSize = 11.sp, modifier = Modifier.padding(start = 8.dp))
    }
}

@Composable
private fun AdjustmentRow(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    format: String,
    accent: Color? = null
) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Text(label, color = Color(0xFFD7D9DE), fontSize = 12.sp, modifier = Modifier.size(width = 82.dp, height = 22.dp))
        Slider(value = value, onValueChange = onValueChange, valueRange = range, modifier = Modifier.weight(1f), colors = accent?.let { androidx.compose.material3.SliderDefaults.colors(thumbColor = it, activeTrackColor = it, inactiveTrackColor = it.copy(alpha = 0.28f)) } ?: androidx.compose.material3.SliderDefaults.colors())
        Text(String.format(java.util.Locale.US, format, value), color = Color.White, fontSize = 11.sp, modifier = Modifier.padding(start = 8.dp))
    }
}
