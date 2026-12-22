package com.ultragaming.control.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.sp
import com.ultragaming.control.data.Store
import com.ultragaming.control.device.Apps
import com.ultragaming.control.service.MonitorService
import com.ultragaming.control.widget.BoosterWidget

private fun overlaySettings(c: Context) {
    runCatching {
        c.startActivity(
            Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${c.packageName}"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }
}

@Composable
fun AutomationScreen(onBack: () -> Unit) {
    val c = LocalContext.current
    val store = remember { Store(c) }
    val tick = resumeTick()
    val overlayAllowed = remember(tick) { Settings.canDrawOverlays(c) }
    val usage = remember(tick) { Apps.hasUsageAccess(c) }
    var overlay by remember(tick) { mutableStateOf(store.overlayOn) }
    var games by remember(tick) { mutableStateOf(store.autoGame) }
    var heat by remember { mutableStateOf(store.alertsOn) }
    var storage by remember { mutableStateOf(store.alertStorage) }
    var memory by remember { mutableStateOf(store.alertMemory) }

    fun sync() {
        if (store.overlayOn || store.autoGame) MonitorService.start(c) else MonitorService.release(c)
    }

    Screen {
        Title("AUTOMAÇÕES", "Tudo é opcional e pode ser desligado aqui ou no botão Parar da notificação.")
        Action("Voltar", false, onBack)

        Card("Barra flutuante") {
            Text("Um botão pequeno sobre os jogos, com RAM, temperatura, jogos e Turbo. Arraste para onde não atrapalhe.", color = Muted, fontSize = 13.sp)
            if (!overlayAllowed) Action("Permitir sobrepor outros apps", false) { overlaySettings(c) }
            Toggle("Barra flutuante", overlay) {
                if (it && !overlayAllowed) overlaySettings(c)
                else {
                    overlay = it
                    store.overlayOn = it
                    sync()
                }
            }
        }

        Card("Ao abrir e fechar jogos") {
            Text(
                "Ao abrir um jogo da biblioteca, mostra um aviso para ativar o perfil dele. Ao sair do jogo, volta ao perfil anterior.",
                color = Muted, fontSize = 13.sp,
            )
            if (!usage) Action("Liberar acesso ao uso", false) { Apps.open(c, Settings.ACTION_USAGE_ACCESS_SETTINGS) }
            Toggle("Detectar jogos", games) {
                if (it && !usage) Apps.open(c, Settings.ACTION_USAGE_ACCESS_SETTINGS)
                else {
                    games = it
                    store.autoGame = it
                    sync()
                }
            }
        }

        Card("Avisos (com o monitor ligado)") {
            Toggle("Bateria aquecendo e pausas", heat) { heat = it; store.alertsOn = it }
            Toggle("Armazenamento quase cheio", storage) { storage = it; store.alertStorage = it }
            Toggle("Memória baixa", memory) { memory = it; store.alertMemory = it }
        }

        Card("Widget da tela inicial") {
            Text("Mostra bateria e RAM, com botões de Turbo e jogos.", color = Muted, fontSize = 13.sp)
            Action("Adicionar widget", false) { BoosterWidget.requestPin(c) }
        }
    }
}
