package com.ultragaming.control.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag

@Composable
fun App() {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val tabs = listOf(
        "Painel" to Icons.Filled.Home, "Turbo" to Icons.Filled.Warning, "Jogos" to Icons.Filled.PlayArrow,
        "FPS" to Icons.Filled.Star, "Mais" to Icons.Filled.Menu,
    )
    Scaffold(
        containerColor = Bg,
        bottomBar = {
            NavigationBar(containerColor = Panel) {
                tabs.forEachIndexed { i, (label, icon) ->
                    NavigationBarItem(
                        selected = tab == i,
                        onClick = { tab = i },
                        icon = { Icon(icon, null) },
                        label = { Text(label) },
                        modifier = Modifier.testTag("tab$i"),
                    )
                }
            }
        },
    ) { pad ->
        Box(Modifier.padding(pad).consumeWindowInsets(pad).imePadding()) {
            when (tab) {
                0 -> Dashboard()
                1 -> TurboScreen()
                2 -> GamesScreen()
                3 -> FpsScreen()
                else -> MoreScreen()
            }
        }
    }
}
