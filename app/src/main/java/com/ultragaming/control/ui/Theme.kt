package com.ultragaming.control.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import com.ultragaming.control.data.Store

enum class Palette(val label: String, val bg: Color, val panel: Color, val primary: Color, val accent: Color) {
    ROXO("Roxo neon", Color(0xFF07040D), Color(0xFF140C24), Color(0xFFA855F7), Color(0xFF22D3EE)),
    AZUL("Azul futurista", Color(0xFF03080F), Color(0xFF0B1626), Color(0xFF3B82F6), Color(0xFF38E8FF)),
    VERMELHO("Vermelho gamer", Color(0xFF0D0405), Color(0xFF1F0B0E), Color(0xFFF43F5E), Color(0xFFFF8A3D)),
    PRETO("Preto minimalista", Color(0xFF000000), Color(0xFF101010), Color(0xFFBDBDBD), Color(0xFFFFFFFF)),
}

/** Preferências visuais observáveis: a tela muda na hora. */
object Look {
    var palette by mutableStateOf(Palette.ROXO)
    var effects by mutableStateOf(true)
    var calm by mutableStateOf(false)

    fun load(store: Store) {
        palette = Palette.entries.firstOrNull { it.name == store.theme } ?: Palette.ROXO
        effects = store.effects
        calm = store.reduceMotion
    }
}

val Bg: Color get() = Look.palette.bg
val Panel: Color get() = Look.palette.panel
val Purple: Color get() = Look.palette.primary
val Cyan: Color get() = Look.palette.accent
val Amber = Color(0xFFFBBF24)
val Red = Color(0xFFF43F5E)
val Muted = Color(0xFFA99BC4)
val Ink = Color(0xFFF3EEFF)

@Composable
fun UltraTheme(content: @Composable () -> Unit) = MaterialTheme(
    colorScheme = darkColorScheme(
        primary = Purple, onPrimary = Color(0xFF07040D), secondary = Cyan, secondaryContainer = Purple.copy(alpha = 0.35f),
        background = Bg, surface = Panel, onBackground = Ink, onSurface = Ink,
    ),
    content = content,
)
