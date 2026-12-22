package com.ultragaming.control.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag

@Composable
fun App() {
    val tabs = listOf(
        Triple("central", "Central", Icons.Filled.Build), Triple("painel", "Painel", Icons.Filled.Home),
        Triple("turbo", "Turbo", Icons.Filled.Warning), Triple("jogos", "Jogos", Icons.Filled.PlayArrow),
        Triple("fps", "FPS", Icons.Filled.Star), Triple("mais", "Mais", Icons.Filled.Menu),
    )
    Scaffold(
        containerColor = Bg,
        bottomBar = {
            NavigationBar(containerColor = Panel) {
                tabs.forEach { (id, label, icon) ->
                    NavigationBarItem(
                        selected = Nav.tab == id,
                        onClick = { Nav.go(id) },
                        icon = { Icon(icon, null) },
                        label = { Text(label, maxLines = 1) },
                        modifier = Modifier.testTag("tab_$id"),
                    )
                }
            }
        },
    ) { pad ->
        BackHandler(Nav.tab != "central" && Nav.page == null) { Nav.go("central") }
        Box(Modifier.padding(pad).consumeWindowInsets(pad).imePadding()) {
            when (Nav.tab) {
                "central" -> CentralScreen()
                "painel" -> Dashboard()
                "turbo" -> TurboScreen()
                "jogos" -> GamesScreen()
                "fps" -> FpsScreen()
                else -> MoreScreen()
            }
        }
    }
}
