package com.agdesign.agphotolab

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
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
fun AiEffectsStudio(onBack: () -> Unit) {
    var videoFolder by remember { mutableStateOf(false) }
    var selectedEffect by remember { mutableStateOf("") }
    var expandedGroups by remember { mutableStateOf(setOf("RETRATO E PELE", "PESSOAS E CENA")) }
    val groups = if (videoFolder) videoAiEffects else photoAiEffects
    val total = groups.sumOf { it.second.size }

    Column(
        Modifier.fillMaxSize().background(Color(0xFF101114)).verticalScroll(rememberScrollState()).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.weight(1f)) {
                Text("BIBLIOTECA DE IA", color = AiLime, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Text("Efeitos profissionais", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            }
            Button(onClick = onBack, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF30343C))) {
                Text("Voltar", color = Color.White)
            }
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
                                .clickable { selectedEffect = effect.name }.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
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
            Column(Modifier.fillMaxWidth().background(Color(0xFF202820), RoundedCornerShape(10.dp)).padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text("EFEITO SELECIONADO", color = AiLime, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                Text(selectedEffect, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                Text("O catálogo e a seleção já estão organizados. A aplicação visual deste efeito depende da integração do respectivo motor de IA.", color = AiMuted, fontSize = 11.sp)
            }
        }
        Text(
            "IMPORTANTE: estes 30 itens são o catálogo de efeitos planejados. Nesta versão, a biblioteca organiza e permite selecionar os efeitos; a transformação real por IA ainda precisa dos modelos de processamento para foto e vídeo.",
            color = AiMuted, fontSize = 10.sp
        )
    }
}
