package com.agdesign.agphotolab

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.Slider
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val AiLime = Color(0xFFB7F36B)
private val AiPanel = Color(0xFF1B1E24)
private val AiMuted = Color(0xFF9298A2)

private data class AiEffectItem(val name: String, val description: String)

private val photoAiEffects = listOf(
    "RETRATO E PELE" to listOf(
        AiEffectItem("Retrato editorial", "Acabamento de retrato com aparência de estúdio"),
        AiEffectItem("Pele natural", "Suavização preservando textura e detalhes"),
        AiEffectItem("Retoque facial", "Correções sutis de rosto e pequenas imperfeições"),
        AiEffectItem("Realce dos olhos", "Destaque de íris, brilho e definição"),
        AiEffectItem("Cabelo detalhado", "Refino de fios e contornos do cabelo")
    ),
    "CENÁRIO E LUZ" to listOf(
        AiEffectItem("Desfoque de fundo", "Separação de pessoa e plano de fundo"),
        AiEffectItem("Remover fundo", "Recorte inteligente do assunto"),
        AiEffectItem("Trocar fundo", "Substituição do cenário da fotografia"),
        AiEffectItem("Céu inteligente", "Seleção e transformação do céu"),
        AiEffectItem("Luz de estúdio", "Iluminação de retrato com aparência profissional")
    ),
    "QUALIDADE E ESTILO" to listOf(
        AiEffectItem("Relight 3D", "Reposicionamento virtual da iluminação"),
        AiEffectItem("Super resolução", "Ampliação com reconstrução de detalhes"),
        AiEffectItem("Redução de ruído", "Limpeza de granulação e ruído digital"),
        AiEffectItem("Nitidez inteligente", "Recuperação de detalhes e contornos"),
        AiEffectItem("Color grade inteligente", "Harmonização de cores com estilo cinematográfico")
    )
)

private val videoAiEffects = listOf(
    "PESSOAS E CENA" to listOf(
        AiEffectItem("Rastreamento de pessoa", "Acompanhamento do assunto ao longo do vídeo"),
        AiEffectItem("Desfoque de fundo", "Separação do assunto com profundidade"),
        AiEffectItem("Remover fundo", "Recorte do cenário quadro a quadro"),
        AiEffectItem("Trocar céu", "Substituição do céu mantendo o movimento"),
        AiEffectItem("Retoque facial", "Ajustes sutis de rosto durante o vídeo")
    ),
    "MOVIMENTO E EDIÇÃO" to listOf(
        AiEffectItem("Estabilização IA", "Redução inteligente de tremores"),
        AiEffectItem("Interpolação de quadros", "Geração de quadros para movimento mais fluido"),
        AiEffectItem("Reenquadramento automático", "Ajuste de enquadramento acompanhando a ação"),
        AiEffectItem("Rastreamento de objeto", "Acompanhamento de um objeto em movimento"),
        AiEffectItem("Remoção de objeto", "Apagamento de elementos indesejados da cena")
    ),
    "QUALIDADE E COR" to listOf(
        AiEffectItem("Redução de ruído", "Limpeza de ruído preservando detalhes"),
        AiEffectItem("Super resolução", "Aprimoramento e ampliação da imagem"),
        AiEffectItem("Color grade inteligente", "Harmonização de cor entre cenas"),
        AiEffectItem("Luz cinematográfica", "Ajuste inteligente de luz e contraste"),
        AiEffectItem("Pele natural", "Retoque de pele consistente entre quadros")
    )
)

@Composable
fun AiEffectsStudio(onBack: () -> Unit, sourceBitmap: Bitmap? = null, embedded: Boolean = false, cloudAvailable: Boolean = false, onApplyEffect: (String, Float) -> Unit = { _, _ -> }) {
    var videoFolder by remember { mutableStateOf(false) }
    var selectedEffect by remember { mutableStateOf("") }
    var strength by remember { mutableStateOf(0.65f) }
    var applied by remember { mutableStateOf(false) }
    var expandedGroups by remember { mutableStateOf(setOf("RETRATO E PELE", "PESSOAS E CENA", "CENÁRIO E LUZ")) }
    val groups = if (videoFolder) videoAiEffects else photoAiEffects
    val total = groups.sumOf { it.second.size }

    Column(
        (if (embedded) Modifier.fillMaxWidth() else Modifier.fillMaxSize())
            .background(if (embedded) Color.Transparent else Color(0xFF101114))
            .then(if (embedded) Modifier else Modifier.verticalScroll(rememberScrollState()))
            .padding(if (embedded) 0.dp else 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (!embedded) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.weight(1f)) {
                    Text("BIBLIOTECA DE IA", color = AiLime, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Text("Efeitos profissionais", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                }
                Button(onClick = onBack, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF30343C))) {
                    Text("Voltar", color = Color.White)
                }
            }
        } else {
            Text("30 EFEITOS • FOTO E VÍDEO", color = AiLime, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Text("Escolha um efeito para abrir seus controles e conferir a amostra.", color = AiMuted, fontSize = 11.sp)
        }
        Text("Escolha uma pasta para visualizar os efeitos separados por tipo de mídia.", color = AiMuted, fontSize = 12.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Button(
                onClick = { videoFolder = false; selectedEffect = "" },
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(containerColor = if (!videoFolder) AiLime else AiPanel, contentColor = if (!videoFolder) Color(0xFF101114) else Color.White)
            ) { Text("📷  IA PARA FOTOS", fontSize = 11.sp, fontWeight = FontWeight.Bold) }
            Button(
                onClick = { videoFolder = true; selectedEffect = "" },
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(containerColor = if (videoFolder) AiLime else AiPanel, contentColor = if (videoFolder) Color(0xFF101114) else Color.White)
            ) { Text("🎬  IA PARA VÍDEOS", fontSize = 11.sp, fontWeight = FontWeight.Bold) }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(if (videoFolder) "PASTA • EFEITOS DE VÍDEO" else "PASTA • EFEITOS DE FOTO", color = AiLime, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.weight(1f))
            Text("$total efeitos", color = AiMuted, fontSize = 11.sp)
        }
        groups.forEach { (groupName, effects) ->
            Column(
                Modifier.fillMaxWidth().background(AiPanel, RoundedCornerShape(12.dp)).padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Row(
                    Modifier.fillMaxWidth().clickable {
                        expandedGroups = if (groupName in expandedGroups) expandedGroups - groupName else expandedGroups + groupName
                    },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(groupName, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    Text("${effects.size}  ${if (groupName in expandedGroups) "⌄" else "›"}", color = AiLime, fontSize = 12.sp)
                }
                if (groupName in expandedGroups) {
                    effects.forEach { effect ->
                        val active = selectedEffect == effect.name
                        Row(
                            Modifier.fillMaxWidth().background(if (active) Color(0xFF303A28) else Color(0xFF252830), RoundedCornerShape(9.dp))
                                .clickable { selectedEffect = effect.name; strength = 0.65f; applied = false }.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(Modifier.size(width = 76.dp, height = 52.dp).background(Color(0xFF414752), RoundedCornerShape(7.dp)), contentAlignment = Alignment.Center) {
                                if (sourceBitmap != null) {
                                    Image(sourceBitmap.asImageBitmap(), "Prévia ilustrativa do efeito", Modifier.fillMaxSize(), contentScale = ContentScale.Crop, colorFilter = ColorFilter.colorMatrix(effectPreviewMatrix(effect.name, if (selectedEffect == effect.name) strength else 0.55f)))
                                } else {
                                    Text("IA", color = AiLime, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(effect.name, color = if (active) AiLime else Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                Text(effect.description, color = AiMuted, fontSize = 10.sp)
                            }
                            Text(if (active) "✓" else "＋", color = AiLime, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
        if (selectedEffect.isNotBlank()) {
            Column(Modifier.fillMaxWidth().background(Color(0xFF202820), RoundedCornerShape(10.dp)).padding(12.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Text("PAINEL DE AJUSTE", color = AiLime, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                Text(selectedEffect, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                Text("Intensidade da amostra", color = Color.White, fontSize = 11.sp)
                Slider(value = strength, onValueChange = { strength = it; applied = false }, valueRange = 0f..1f)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("${(strength * 100).toInt()}%", color = AiLime, fontSize = 11.sp, modifier = Modifier.weight(1f))
                    TextButton(onClick = { strength = 0.65f; applied = false }) { Text("Redefinir", color = AiLime) }
                }
                val localEffect = !videoFolder && selectedEffect in listOf("Remover fundo", "Desfoque de fundo", "Trocar fundo", "Redução de ruído", "Nitidez inteligente", "Color grade inteligente", "Luz de estúdio")
                val canRunEffect = localEffect || (!videoFolder && cloudAvailable)
                Button(
                    onClick = { applied = true; onApplyEffect(selectedEffect, strength) },
                    enabled = canRunEffect,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = AiLime, contentColor = Color(0xFF101114), disabledContainerColor = Color(0xFF343943), disabledContentColor = AiMuted)
                ) {
                    Text(if (applied) "Executado na foto" else if (localEffect) "Executar processamento local" else if (cloudAvailable && !videoFolder) "Executar IA online" else "Motor ainda não integrado")
                }
                Text(
                    if (localEffect)
                        "Este efeito é processado no próprio aparelho, sem assinatura ou chave de API. A segmentação de pessoas usa ML Kit; redução de ruído, nitidez, luz e cor usam processamento local de imagem."
                    else if (cloudAvailable && !videoFolder)
                        "Este efeito será enviado ao servidor seguro do AG-PhotoLab para processamento generativo. O servidor configurado precisa oferecer este efeito."
                    else if (selectedEffect.contains("céu", true))
                        "A troca de céu ainda precisa de um modelo específico de segmentação de céu e geração/composição. Não está ativa nesta versão."
                    else if (selectedEffect.contains("pessoa", true) || selectedEffect.contains("objeto", true))
                        "Remover uma pessoa ou objeto de dentro da cena exige preenchimento generativo (inpainting), diferente de separar uma pessoa do fundo. Esse motor ainda será integrado."
                    else
                        "Este efeito ainda não possui motor de processamento integrado. O botão ficará indisponível até estar realmente funcional.",
                    color = AiMuted, fontSize = 10.sp
                )
            }
        }
        Text(
            "RECURSOS LOCAIS DISPONÍVEIS: remover fundo, desfocar fundo, trocar por degradê, redução de ruído, nitidez inteligente, color grade e luz de estúdio. Troca de céu, remoção de objetos/pessoas e IA de vídeo ainda precisam de modelos específicos.",
            color = AiMuted, fontSize = 10.sp
        )
    }
}


private fun effectPreviewMatrix(name: String, strength: Float = 1f): ColorMatrix {
    val lower = name.lowercase()
    val targetSaturation = when {
        "pele" in lower || "retrato" in lower || "facial" in lower -> 0.88f
        "céu" in lower || "objeto" in lower -> 1.12f
        "ruído" in lower || "nitidez" in lower || "super resolução" in lower -> 0.92f
        "color grade" in lower || "luz" in lower -> 0.84f
        "fundo" in lower || "desfoque" in lower -> 0.96f
        else -> 1.04f
    }
    val targetContrast = when {
        "nitidez" in lower || "color grade" in lower || "luz" in lower -> 1.18f
        "pele" in lower || "natural" in lower -> 0.96f
        else -> 1.06f
    }
    val saturation = 1f + (targetSaturation - 1f) * strength.coerceIn(0f, 1f)
    val contrast = 1f + (targetContrast - 1f) * strength.coerceIn(0f, 1f)
    val inv = 1f - saturation
    val r = 0.213f * inv
    val g = 0.715f * inv
    val b = 0.072f * inv
    val warm = (if ("pele" in lower || "retrato" in lower || "luz" in lower) 9f else 0f) * strength
    val cool = (if ("céu" in lower || "estabilização" in lower || "rastreamento" in lower) 7f else 0f) * strength
    val offset = 128f * (1f - contrast)
    return ColorMatrix(floatArrayOf(
        (r + saturation) * contrast, g * contrast, b * contrast, 0f, offset + warm,
        r * contrast, (g + saturation) * contrast, b * contrast, 0f, offset,
        r * contrast, g * contrast, (b + saturation) * contrast, 0f, offset - cool,
        0f, 0f, 0f, 1f, 0f
    ))
}
