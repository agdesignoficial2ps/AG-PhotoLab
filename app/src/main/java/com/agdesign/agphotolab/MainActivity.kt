package com.agdesign.agphotolab

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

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
    Surface(modifier = Modifier.fillMaxSize(), color = Color(0xFF101114)) {
        Column(
            modifier = Modifier.fillMaxSize().padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.Start
        ) {
            Text("AG", color = Color(0xFFB7F36B), fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Text("PhotoLab", color = Color.White, fontSize = 36.sp, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(8.dp))
            Text("Seu espaço profissional para fotografia, vídeo e cor.", color = Color(0xFFB8BBC3), fontSize = 15.sp)
            Spacer(modifier = Modifier.height(28.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(onClick = { }, shape = RoundedCornerShape(14.dp)) { Text("Editar foto") }
                Button(onClick = { }, shape = RoundedCornerShape(14.dp)) { Text("Editar vídeo") }
            }
            Spacer(modifier = Modifier.height(16.dp))
            Text("Base inicial do aplicativo", color = Color(0xFF777D88), fontSize = 12.sp)
        }
    }
}
