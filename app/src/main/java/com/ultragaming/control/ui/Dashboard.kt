package com.ultragaming.control.ui

import android.os.Build
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.ultragaming.control.core.Health
import com.ultragaming.control.core.Level
import com.ultragaming.control.data.Store
import com.ultragaming.control.device.Device
import com.ultragaming.control.device.Snapshot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext


@Composable
fun Dashboard() {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    var snap by remember { mutableStateOf<Snapshot?>(null) }
    var gpu by remember { mutableStateOf<String?>("Lendo...") }
    val history = remember { mutableStateListOf<Float>() }

    // Só lê enquanto a tela está visível, para não gastar bateria.
    LaunchedEffect(owner) {
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            gpu = withContext(Dispatchers.Default) { Device.gpu?.first }
            while (true) {
                val s = withContext(Dispatchers.IO) { Device.snapshot(context) }
                snap = s
                history.add(Health.usedPercent(s.totalRam, s.freeRam).toFloat())
                if (history.size > 60) history.removeAt(0)
                delay(2000)
            }
        }
    }

    Screen {
            Column {
                Text("ULTRA GAMING CONTROL", color = Cyan, fontSize = 22.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
                Text("REALME BOOSTER ULTRA • ${Build.MODEL} • Android ${Build.VERSION.RELEASE}", color = Muted, fontSize = 12.sp)
            }
            val s = snap ?: return@Screen
            val advice = Health.check(s.freeRam, s.lowMemory, s.battery.temp, s.thermalStatus, s.freeStorage)
            val level = Health.overall(advice)
            val (label, color) = when (level) {
                Level.OK -> "PRONTO PARA JOGAR" to Cyan
                Level.ATENCAO -> "ATENÇÃO" to Amber
                Level.CRITICO -> "CRÍTICO" to Red
            }

            Card("Estado geral", color) {
                Text(label, color = color, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                if (advice.isEmpty()) Text("Nenhum problema detectado agora.", color = Muted)
                advice.forEach { Text("• ${it.text}", color = Ink, fontSize = 14.sp) }
            }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                val ram = Health.usedPercent(s.totalRam, s.freeRam)
                Gauge("RAM", ram / 100f, "$ram%", "${gb(s.freeRam)} livres", Purple, Modifier.weight(1f))
                val t = s.battery.temp
                Gauge(
                    "BATERIA", (t ?: 0f) / 50f, t?.let { "%.1f°".format(it) } ?: "—", "temperatura",
                    if (t != null && t >= 43f) Red else if (t != null && t >= 40f) Amber else Cyan, Modifier.weight(1f),
                )
            }

            Card("Uso da RAM (últimos 2 min)") {
                Chart(history)
                Line("RAM utilizada", gb(s.totalRam - s.freeRam))
                Line("RAM disponível", gb(s.freeRam))
                Line("Total visível ao Android", gb(s.totalRam))
            }

            Card("Bateria") {
                Line("Carga", s.battery.percent?.let { "$it%" } ?: "Não informada")
                Line("Carregando", if (s.battery.charging) "Sim" else "Não")
                Line("Saúde informada", s.battery.health)
                Line("Aquecimento (sistema)", Health.thermalName(s.thermalStatus))
            }

            Card("Armazenamento") {
                Line("Disponível", gb(s.freeStorage))
                Line("Ocupado", gb(s.totalStorage - s.freeStorage))
                Line("Partição de dados", gb(s.totalStorage))
            }

            Card("Hardware") {
                Line("Processador", Device.processor())
                Line("Núcleos", Runtime.getRuntime().availableProcessors().toString())
                Line("GPU", gpu ?: "Não informada")
                val freq = Device.cpuFrequency()
                Line("Frequência dos núcleos", freq?.let { "${it.first} de ${it.second} MHz" } ?: "Não liberada")
                Line("Uso de CPU", "O Android não informa")
                val last = remember { Store(context).results().lastOrNull { it.avgFps != null } }
                Line("Último FPS anotado", last?.avgFps?.toString() ?: "Nenhum teste")
            }

            Text(
                "A temperatura da CPU não aparece porque o Android não a libera.\nLink creator",
                color = Muted, fontSize = 12.sp,
            )
    }
}
