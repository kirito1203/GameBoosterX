package com.ultragaming.control.ui

import android.provider.Settings
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ultragaming.control.core.Health
import com.ultragaming.control.data.Store
import com.ultragaming.control.device.AppInfo
import com.ultragaming.control.device.Apps
import com.ultragaming.control.device.Device
import com.ultragaming.control.device.RecentApp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun TurboScreen() {
    val c = LocalContext.current
    val store = remember { Store(c) }
    val tick = resumeTick()
    var recent by remember { mutableStateOf<List<RecentApp>>(emptyList()) }
    var usage by remember { mutableStateOf(false) }
    var dnd by remember { mutableStateOf(false) }
    var report by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(tick) {
        usage = Apps.hasUsageAccess(c)
        dnd = Apps.hasDndAccess(c)
        recent = withContext(Dispatchers.IO) { Apps.recent(c) }
    }

    var selected by remember { mutableStateOf(store.selectedApps) }
    var installed by remember { mutableStateOf<List<AppInfo>>(emptyList()) }
    var choosing by remember { mutableStateOf(false) }
    LaunchedEffect(choosing) { if (choosing) installed = withContext(Dispatchers.IO) { Apps.installed(c) } }

    Screen {
        Title("MODO TURBO", "Prepara o aparelho com o que o Android permite. Não faz overclock.")

        Card("Preparar para jogar") {
            Action("Analisar e preparar") {
                val s = Device.snapshot(c)
                val advice = Health.check(s.freeRam, s.lowMemory, s.battery.temp, s.thermalStatus, s.freeStorage)
                val quiet = Apps.setDnd(c, true)
                report = buildString {
                    append("RAM livre: ${gb(s.freeRam)}. ")
                    append(s.battery.temp?.let { "Bateria: %.1f °C. ".format(it) } ?: "")
                    append(if (quiet) "Não Perturbe ligado. " else "Não Perturbe sem permissão. ")
                    append(if (advice.isEmpty()) "Tudo certo." else advice.joinToString(" ") { it.text })
                }
                store.addLog("Turbo: $report")
            }
            report?.let { Text(it, color = Ink, fontSize = 14.sp) }
        }

        Card("Configurações de jogo do sistema") {
            if (!dnd) Action("Liberar Não Perturbe", false) { Apps.open(c, Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS) }
            else {
                var on by remember { mutableStateOf(store.dndWithSession) }
                Toggle("Ligar Não Perturbe ao iniciar sessão", on) { on = it; store.dndWithSession = it }
                Action("Desligar Não Perturbe", false) { Apps.setDnd(c, false) }
            }
            Action("Tela (brilho e taxa de atualização)", false) { Apps.open(c, Settings.ACTION_DISPLAY_SETTINGS) }
            Action("Economia de bateria", false) { Apps.open(c, Settings.ACTION_BATTERY_SAVER_SETTINGS) }
        }

        Card("Apps para o ULTRA BOOST lembrar") {
            Text("${selected.size} escolhido(s). Eles aparecem no relatório quando tiverem sido usados.", color = Muted, fontSize = 13.sp)
            Action(if (choosing) "Concluir" else "Escolher apps", false) { choosing = !choosing }
            if (choosing) installed.forEach { app ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(app.packageName in selected, { on ->
                        selected = if (on) selected + app.packageName else selected - app.packageName
                        store.selectedApps = selected
                    })
                    Text(app.name, color = Ink, fontSize = 14.sp, modifier = Modifier.weight(1f))
                    TextButton({ Apps.details(c, app.packageName) }) { Text("Parar") }
                }
            }
        }

        Card("Apps usados nas últimas 3 horas") {
            if (!usage) {
                Text("Libere o \"Acesso ao uso\" para o app listar o que foi aberto recentemente.", color = Muted, fontSize = 14.sp)
                Action("Liberar acesso ao uso") { Apps.open(c, Settings.ACTION_USAGE_ACCESS_SETTINGS) }
            } else {
                Text("Toque em Parar e depois em \"Forçar parada\". O Android não deixa um app fechar outro sozinho.", color = Muted, fontSize = 13.sp)
                if (recent.isEmpty()) Text("Nenhum app recente.", color = Ink)
                recent.forEach { r ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(r.app.name, color = Ink, fontSize = 14.sp)
                            Text(r.sizeBytes?.let { "Ocupa ${it / 1_000_000} MB" } ?: "Tamanho não informado", color = Muted, fontSize = 12.sp)
                        }
                        TextButton({ Apps.details(c, r.app.packageName) }) { Text("Parar") }
                    }
                    Spacer(Modifier.height(2.dp))
                }
            }
        }
    }
}
