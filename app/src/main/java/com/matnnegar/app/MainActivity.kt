package com.matnnegar.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Bg = androidx.compose.ui.graphics.Color(0xFF10131B)
private val Panel = androidx.compose.ui.graphics.Color(0xFF1A1F2B)
private val Accent = androidx.compose.ui.graphics.Color(0xFF8AA4FF)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MatnNegarApp() }
    }
}

@Composable
fun MatnNegarApp() {
    MaterialTheme(
        colorScheme = darkColorScheme(
            background = Bg,
            surface = Panel,
            primary = Accent,
            onBackground = androidx.compose.ui.graphics.Color.White,
            onSurface = androidx.compose.ui.graphics.Color.White
        )
    ) {
        Surface(modifier = Modifier.fillMaxSize(), color = Bg) {
            Box(contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        "متن‌نگار",
                        style = MaterialTheme.typography.headlineLarge,
                        color = Accent
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "از متن خام تا ساختار زیبا",
                        style = MaterialTheme.typography.bodyMedium,
                        fontSize = 14.sp
                    )
                }
            }
        }
    }
}
