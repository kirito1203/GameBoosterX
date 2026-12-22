package com.ultragaming.control.ui

import android.Manifest
import android.content.Intent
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
import com.ultragaming.control.core.Health
import com.ultragaming.control.core.Diagnosis
import com.ultragaming.control.core.DiagnosisInput
import com.ultragaming.control.core.Section
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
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
    val page = Nav.page
    BackHandler(page != null) { Nav.page = null }
    val back = { Nav.page = null }
    when (page) {
        "temp" -> Temperature(back)
        "smart" -> Smart(back)
        "bench" -> Performance(back)
        "diag" -> Diagnosis(back)
        "log" -> History(back)
        "ram" -> RamMonitor(back)
        "bateria" -> BatteryMonitor(back)
        "desempenho" -> PerformanceHistory(back)
        "tema" -> Appearance(back)
        "auto" -> AutomationScreen(back)
        "pc" -> GamesScreen(pcOnly = true)
        "ultra" -> UltraDiagnosis(back)
        else -> Screen {
            Title("MAIS", "Sem anúncios e sem internet. Link creator")
            Action("Temperatura e notificações") { Nav.page = "temp" }
            Action("Modo inteligente") { Nav.page = "smart" }
            Action("PC Gaming Center") { Nav.page = "pc" }
            Action("DIAGNÓSTICO ULTRA") { Nav.page = "ultra" }
            Action("Teste de desempenho") { Nav.page = "bench" }
            Action("Diagnóstico do aparelho") { Nav.page = "diag" }
            Action("Histórico de otimizações") { Nav.page = "log" }
            Action("Histórico de desempenho") { Nav.page = "desempenho" }
            Action("Automações e barra flutuante") { Nav.page = "auto" }
            Action("Personalização") { Nav.page = "tema" }
        }
    }
}

@Composable
private fun RamMonitor(onBack: () -> Unit) {
    val c = LocalContext.current
    var s by remember { mutableStateOf(Device.snapshot(c)) }
    val values = remember { mutableStateListOf<Float>() }
    LaunchedEffect(Unit) {
        while (true) {
            s = Device.snapshot(c)
            values.add(Health.usedPercent(s.totalRam, s.freeRam).toFloat())
            if (values.size > 60) values.removeAt(0)
            delay(2000)
        }
    }
    Screen {
        Title("MONITOR DE RAM", "Atualiza a cada 2 s enquanto a tela está aberta.")
        Action("Voltar", false, onBack)
        Card("Memória") {
            Line("Utilizada", gb(s.totalRam - s.freeRam))
            Line("Disponível", gb(s.freeRam))
            Line("Uso", "${Health.usedPercent(s.totalRam, s.freeRam)}%")
            Chart(values)
        }
    }
}

@Composable
private fun BatteryMonitor(onBack: () -> Unit) {
    val c = LocalContext.current
    var s by remember { mutableStateOf(Device.snapshot(c)) }
    LaunchedEffect(Unit) { while (true) { s = Device.snapshot(c); delay(3000) } }
    Screen {
        Title("MONITOR DE BATERIA")
        Action("Voltar", false, onBack)
        Card("Bateria agora") {
            Line("Nível", s.battery.percent?.let { "$it%" } ?: "Não informado")
            Line("Temperatura", temp(s.battery.temp))
            Line("Carregando", if (s.battery.charging) "Sim" else "Não")
            Line("Saúde informada", s.battery.health)
        }
        Action("Consumo por app (Android)", false) { Apps.open(c, Intent.ACTION_POWER_USAGE_SUMMARY) }
    }
}

@Composable
private fun PerformanceHistory(onBack: () -> Unit) {
    val c = LocalContext.current
    val store = remember { Store(c) }
    val ram = remember { store.ramHistory().takeLast(120).map { it.celsius } }
    val temps = remember { store.temps().takeLast(120).map { it.celsius } }
    val games = remember { store.games().associateBy { it.id } }
    val results = remember { store.results().takeLast(15).reversed() }
    Screen {
        Title("HISTÓRICO DE DESEMPENHO", "Gravado enquanto o monitor está ligado e nas sessões.")
        Action("Voltar", false, onBack)
        Card("Uso de RAM (%)") {
            if (ram.isEmpty()) Text("Sem leituras ainda.", color = Ink) else Chart(ram, slots = ram.size.coerceAtLeast(2))
        }
        Card("Temperatura da bateria") {
            if (temps.isEmpty()) Text("Sem leituras ainda.", color = Ink) else Chart(temps, 20f, 50f, temps.size.coerceAtLeast(2))
        }
        Card("Testes de jogos") {
            if (results.isEmpty()) Text("Nenhum teste salvo.", color = Ink)
            results.forEach { Line("${date(it.time)} ${games[it.gameId]?.name ?: ""}", it.avgFps?.let { f -> "$f FPS" } ?: "sem FPS") }
        }
    }
}

@Composable
private fun Appearance(onBack: () -> Unit) {
    val c = LocalContext.current
    val store = remember { Store(c) }
    Screen {
        Title("PERSONALIZAÇÃO")
        Action("Voltar", false, onBack)
        Card("Tema") {
            Palette.entries.forEach { p -> FilterChip(Look.palette == p, { Look.palette = p; store.theme = p.name }, { Text(p.label) }) }
        }
        Card("Efeitos") {
            Toggle("Bordas neon", Look.effects) { Look.effects = it; store.effects = it }
            Toggle("Reduzir animações", Look.calm) { Look.calm = it; store.reduceMotion = it }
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
                if (on) { store.overlayOn = false; store.autoGame = false; MonitorService.stop(c); on = false } else on = MonitorService.start(c)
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
private fun UltraDiagnosis(onBack: () -> Unit) {
    val c = LocalContext.current
    var sections by remember { mutableStateOf<List<Section>?>(null) }
    var run by remember { mutableIntStateOf(0) }
    LaunchedEffect(run) {
        sections = null
        sections = withContext(Dispatchers.Default) {
            val s = Device.snapshot(c)
            val store = Store(c)
            Diagnosis.report(
                DiagnosisInput(
                    Device.gpu?.first, Runtime.getRuntime().availableProcessors(), s.totalRam, s.freeRam, s.lowMemory,
                    s.battery.temp, s.thermalStatus, s.freeStorage, Apps.hasUsageAccess(c), Apps.hasDndAccess(c),
                    Apps.recent(c).map { it.app.name }, store.games(), store.results(),
                ),
            )
        }
        Store(c).addLog("Diagnóstico Ultra executado")
    }
    Screen {
        Title("DIAGNÓSTICO ULTRA", "Feito com as leituras de agora e os seus testes.")
        Action("Voltar", false, onBack)
        Action("Analisar de novo", false) { run++ }
        sections?.forEach { section ->
            Card(section.title) { section.lines.forEach { Text("• $it", color = Ink, fontSize = 14.sp) } }
        } ?: Text("Analisando...", color = Muted)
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
