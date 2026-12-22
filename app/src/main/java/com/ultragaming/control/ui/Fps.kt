package com.ultragaming.control.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ultragaming.control.core.Advisor
import com.ultragaming.control.core.FrameReport
import com.ultragaming.control.core.Stats
import com.ultragaming.control.data.Store

@Composable
fun FpsScreen() {
    val c = LocalContext.current
    val view = LocalView.current
    val store = remember { Store(c) }
    var running by remember { mutableStateOf(false) }
    var phase by remember { mutableFloatStateOf(0f) }
    var report by remember { mutableStateOf<FrameReport?>(null) }
    val games = remember { store.games() }
    // Abre no jogo testado por último.
    var selected by remember { mutableStateOf(store.results().lastOrNull()?.gameId ?: games.firstOrNull()?.id) }
    val refresh = view.display?.refreshRate ?: 60f

    // Mede os quadros desta própria tela durante 8 segundos, com desenho em movimento.
    LaunchedEffect(running) {
        if (!running) return@LaunchedEffect
        val intervals = mutableListOf<Long>()
        var last = withFrameNanos { it }
        var total = 0L
        while (total < 8_000_000_000L) {
            val now = withFrameNanos { it }
            intervals += now - last
            total += now - last
            last = now
            phase = (total / 1_000_000_000f) % 1f
        }
        report = Stats.frames(intervals, refresh)
        report?.let { store.addLog("Fluidez: ${it.avgFps} FPS, 1% baixo ${it.low1Fps}, ${it.drops} quedas") }
        running = false
    }

    Screen {
        Title("MODO FPS", "O Android não deixa ler o FPS de outro app sem root.")

        Card("Teste de fluidez da tela") {
            Text("Mede a fluidez deste app, não a do jogo. Tela em ${refresh.toInt()} Hz.", color = Muted, fontSize = 13.sp)
            if (running) Canvas(Modifier.fillMaxWidth().height(120.dp)) {
                repeat(120) { i ->
                    val x = size.width * ((i * 0.083f + phase) % 1f)
                    drawCircle(if (i % 2 == 0) Purple else Cyan, 6.dp.toPx(), Offset(x, size.height * ((i * 0.137f) % 1f)))
                }
            }
            Action(if (running) "Medindo..." else "Medir fluidez") { if (!running) { report = null; running = true } }
            report?.let {
                Line("FPS médio da tela", "${it.avgFps}")
                Line("1% mais lentos", "${it.low1Fps} FPS")
                Line("Quedas de quadro", "${it.drops} de ${it.frames}")
            }
        }

        Card("Histórico por jogo") {
            Column {
                games.chunked(2).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { g -> FilterChip(selected == g.id, { selected = g.id }, { Text(g.name, fontSize = 12.sp) }) }
                    }
                }
            }
            val results = store.results().filter { it.gameId == selected && it.avgFps != null }
            if (results.isEmpty()) Text("Sem testes com FPS. Inicie uma sessão na aba Jogos.", color = Ink, fontSize = 14.sp)
            else {
                val values = results.takeLast(20).map { it.avgFps!!.toFloat() }
                Chart(values, 0f, maxOf(60f, values.max()), values.size.coerceAtLeast(2))
                Line("Último FPS médio", "${results.last().avgFps}")
                Line("Melhor", "${results.maxOf { it.avgFps!! }}")
                Line("Testes com quedas", "${results.count { Stats.hasDrops(it.avgFps, it.minFps) }}")
            }
        }

        games.firstOrNull { it.id == selected }?.let {
            val r = Advisor.recommended(it.name, it.platform)
            Card("Recomendação para ${it.name}") {
                Line("Resolução", r.resolution)
                Line("Gráficos", r.graphics)
                Line("Limite de FPS", r.fpsLimit)
            }
        }
    }
}
