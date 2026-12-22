package com.ultragaming.control.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val Bg = Color(0xFF07040D)
val Panel = Color(0xFF140C24)
val Purple = Color(0xFFA855F7)
val Cyan = Color(0xFF22D3EE)
val Amber = Color(0xFFFBBF24)
val Red = Color(0xFFF43F5E)
val Muted = Color(0xFFA99BC4)
val Ink = Color(0xFFF3EEFF)

@Composable
fun UltraTheme(content: @Composable () -> Unit) = MaterialTheme(
    colorScheme = darkColorScheme(primary = Purple, secondary = Cyan, background = Bg, surface = Panel, onBackground = Ink, onSurface = Ink),
    content = content,
)
