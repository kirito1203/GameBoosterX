package com.ultragaming.control.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ultragaming.control.core.Advisor
import com.ultragaming.control.data.Store
import com.ultragaming.control.device.Apps
import com.ultragaming.control.device.Bench
import com.ultragaming.control.device.Device
import com.ultragaming.control.service.MonitorService
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
fun MoreScreen() {
    var page by remember { mutableStateOf<String?>(null) }
    BackHandler(page != null) { page = null }
    val back = { page = null }
    when (page) {
        "temp" -> Temperature(back)
        "smart" -> Smart(back)
        "bench" -> Performance(back)
        "diag" -> Diagnosis(back)
        "log" -> History(back)
        else -> Screen {
            Title("MAIS", "Sem anúncios e sem internet. Link creator")
            Action("Temperatura e notificações") { page = "temp" }
            Action("Modo inteligente") { page = "smart" }
            Action("Teste de desempenho") { page = "bench" }
            Action("Diagnóstico do aparelho") { page = "diag" }
            Action("Histórico de otimizações") { page = "log" }
        }
    }
}

@Composable
private fun Temperature(onBack: () -> Unit) {
    val c = LocalContext.current
    val store = remember { Store(c) }
    var on by remember { mutableStateOf(MonitorService.running) }
    var alerts by remember { mutableStateOf(store.alertsOn) }
    var limit by remember { mutableFloatStateOf(store.tempLimit.toFloat()) }
    var minutes by remember { mutableIntStateOf(store.breakMinutes) }
    var samples by remember { mutableStateOf(store.temps()) }
    val tick = resumeTick()
    val allowed = remember(tick) {
        Build.VERSION.SDK_INT < 33 || c.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
    }
    var granted by remember { mutableStateOf(false) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted = it }
    LaunchedEffect(Unit) { while (true) { samples = store.temps(); delay(2000) } }

    Screen {
        Title("TEMPERATURA", "Da bateria. A da CPU não é liberada pelo Android.")
        Action("Voltar", false, onBack)
        Card("Monitoramento") {
            if (!allowed && !granted) Action("Permitir notificações", false) {
                if (Build.VERSION.SDK_INT >= 33) ask.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
            Action(if (on) "Parar monitoramento" else "Iniciar monitoramento") {
                if (on) { MonitorService.stop(c); on = false } else on = MonitorService.start(c)
            }
            Toggle("Avisos de calor e de pausa", alerts) { alerts = it; store.alertsOn = it }
            Line("Avisar a partir de", "${limit.roundToInt()} °C")
            Slider(limit, { limit = it; store.tempLimit = it.roundToInt() }, valueRange = 36f..45f, steps = 8)
            Text("Lembrete de pausa", color = Muted, fontSize = 13.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(0, 30, 45, 60).forEach { m ->
                    FilterChip(minutes == m, { minutes = m; store.breakMinutes = m }, { Text(if (m == 0) "Não" else "$m min") })
                }
            }
            Action("Ajustes de notificação do Android", false) { Apps.open(c, Settings.ACTION_SETTINGS) }
        }
        Card("Histórico") {
            if (samples.isEmpty()) Text("Sem leituras ainda. Inicie o monitoramento.", color = Ink, fontSize = 14.sp)
            else {
                val values = samples.takeLast(120).map { it.celsius }
                Chart(values, 20f, 50f, values.size.coerceAtLeast(2))
                Line("Leituras", "${samples.size}")
                Line("Atual", temp(samples.last().celsius))
                Line("Máxima registrada", temp(samples.maxOf { it.celsius }))
            }
        }
    }
}

@Composable
private fun Smart(onBack: () -> Unit) {
    val c = LocalContext.current
    val store = remember { Store(c) }
    var games by remember { mutableStateOf(store.games()) }
    var id by remember { mutableStateOf(games.firstOrNull()?.id) }
    var applied by remember { mutableStateOf(false) }
    val snap = remember { Device.snapshot(c) }
    Screen {
        Title("MODO INTELIGENTE", "Regras sobre o seu aparelho e o perfil do jogo.")
        Action("Voltar", false, onBack)
        Card("Aparelho agora") {
            Line("Modelo", Build.MODEL)
            Line("GPU", Device.gpu?.first ?: "Não informada")
            Line("RAM livre", "${gb(snap.freeRam)} de ${gb(snap.totalRam)}")
            Line("Temperatura da bateria", temp(snap.battery.temp))
        }
        Card("Jogo") {
            games.forEach { g -> FilterChip(id == g.id, { id = g.id; applied = false }, { Text(g.name) }) }
        }
        games.firstOrNull { it.id == id }?.let { g ->
            Card("Análise de ${g.name}", Cyan) {
                AdviceList(Advisor.forGame(g, Device.gpu?.first, snap.freeRam, snap.battery.temp, snap.thermalStatus))
                Action(if (applied) "Recomendação aplicada" else "Aplicar ao perfil") {
                    store.saveGame(g.copy(config = Advisor.recommended(g.name, g.platform)))
                    store.addLog("Recomendação aplicada ao perfil: ${g.name}")
                    games = store.games()
                    applied = true
                }
            }
        }
    }
}

@Composable
private fun Performance(onBack: () -> Unit) {
    val c = LocalContext.current
    val store = remember { Store(c) }
    val scope = rememberCoroutineScope()
    var running by remember { mutableStateOf(false) }
    val previous = remember { store.lastBench }
    var result by remember { mutableStateOf<Pair<Long, Long>?>(null) }
    Screen {
        Title("TESTE DE DESEMPENHO", "Compara o seu aparelho com ele mesmo.")
        Action("Voltar", false, onBack)
        Card("CPU e memória") {
            Action(if (running) "Testando..." else "Iniciar teste") {
                if (!running) {
                    running = true
                    scope.launch {
                        val r = Bench.run()
                        result = r
                        store.lastBench = r
                        store.addLog("Desempenho: CPU ${r.first}, memória ${r.second} MB/s")
                        running = false
                    }
                }
            }
            result?.let {
                Line("Pontos de CPU", "${it.first}")
                Line("Cópia de memória", "${it.second} MB/s")
            }
            previous?.let {
                Line("Anterior (CPU)", "${it.first}")
                Line("Anterior (memória)", "${it.second} MB/s")
            }
        }
    }
}

@Composable
private fun Diagnosis(onBack: () -> Unit) {
    val c = LocalContext.current
    val s = remember { Device.snapshot(c) }
    Screen {
        Title("DIAGNÓSTICO", "Informações que o Android fornece.")
        Action("Voltar", false, onBack)
        Card("Aparelho") {
            Line("Fabricante", Build.MANUFACTURER)
            Line("Modelo", Build.MODEL)
            Line("Android", "${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
            Line("Arquitetura", Build.SUPPORTED_ABIS.firstOrNull() ?: "—")
            Line("Processador", Device.processor())
            Line("Núcleos", "${Runtime.getRuntime().availableProcessors()}")
            Line("GPU", Device.gpu?.first ?: "Não informada")
            Line("OpenGL ES", Device.gpu?.second ?: "Não informado")
            val pm = c.packageManager
            Line("Vulkan", if (pm.hasSystemFeature(PackageManager.FEATURE_VULKAN_HARDWARE_VERSION, 0x403000)) "1.3 ou mais" else if (pm.hasSystemFeature(PackageManager.FEATURE_VULKAN_HARDWARE_VERSION, 0x401000)) "1.1 ou 1.2" else "Não informado")
        }
        Card("Saúde") {
            Line("RAM livre", "${gb(s.freeRam)} de ${gb(s.totalRam)}")
            Line("Espaço livre", gb(s.freeStorage))
            Line("Bateria", s.battery.health)
            Line("Permissão: acesso ao uso", if (Apps.hasUsageAccess(c)) "Sim" else "Não")
            Line("Permissão: Não Perturbe", if (Apps.hasDndAccess(c)) "Sim" else "Não")
        }
    }
}

@Composable
private fun History(onBack: () -> Unit) {
    val c = LocalContext.current
    val store = remember { Store(c) }
    var entries by remember { mutableStateOf(store.log()) }
    Screen {
        Title("HISTÓRICO")
        Action("Voltar", false, onBack)
        if (entries.isEmpty()) Text("Nada registrado ainda.", color = Muted)
        entries.asReversed().forEach { Card(date(it.time)) { Text(it.text, color = Ink, fontSize = 14.sp) } }
        if (entries.isNotEmpty()) Action("Limpar histórico", false) { store.clearHistory(); entries = emptyList() }
    }
}
