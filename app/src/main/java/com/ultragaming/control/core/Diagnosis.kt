package com.ultragaming.control.core

data class DiagnosisInput(
    val gpu: String?,
    val cores: Int,
    val totalRam: Long,
    val freeRam: Long,
    val lowMemory: Boolean,
    val batteryTemp: Float?,
    val thermalStatus: Int?,
    val freeStorage: Long,
    val usageAccess: Boolean,
    val dndAccess: Boolean,
    val recentApps: List<String>,
    val games: List<Game>,
    val results: List<TestResult>,
)

data class Section(val title: String, val lines: List<String>)

/** Relatório montado só com o que foi lido do aparelho e registrado pelo usuário. */
object Diagnosis {
    private fun gb(b: Long) = "%.1f GB".format(b.toDouble() / Health.GB)

    fun report(i: DiagnosisInput): List<Section> {
        val causes = mutableListOf<String>()
        if (i.lowMemory || i.freeRam < Health.GB * 3 / 2) causes += "Pouca RAM livre (${gb(i.freeRam)})."
        if ((i.batteryTemp ?: 0f) >= 40f || (i.thermalStatus ?: 0) >= 1) causes += "Aquecimento: o sistema pode reduzir o desempenho."
        if (i.freeStorage < 10 * Health.GB) causes += "Pouco espaço livre (${gb(i.freeStorage)})."
        i.games.forEach { g ->
            val mine = i.results.filter { it.gameId == g.id }
            if (mine.any { Stats.hasDrops(it.avgFps, it.minFps) }) causes += "${g.name}: seus testes registraram quedas de fluidez."
        }
        if (causes.isEmpty()) causes += "Nenhuma causa aparente nas leituras de agora."

        val apps = mutableListOf("O Android não informa quanta RAM cada app usa.")
        apps += when {
            !i.usageAccess -> "Libere o \"Acesso ao uso\" para ver os apps usados recentemente."
            i.recentApps.isEmpty() -> "Nenhum app usado nas últimas 3 horas."
            else -> "Usados recentemente: ${i.recentApps.take(8).joinToString()}."
        }

        val heat = listOf(
            i.batteryTemp?.let { "Bateria: %.1f °C%s.".format(it, if (it >= 40f) " (elevada)" else " (normal)") } ?: "Temperatura não informada.",
            "Aquecimento informado pelo sistema: ${Health.thermalName(i.thermalStatus)}.",
        )
        val storage = listOf(
            "Livre: ${gb(i.freeStorage)}." + if (i.freeStorage < 10 * Health.GB) " Insuficiente para folga: apague o que não usa." else " Suficiente.",
        )

        val settings = mutableListOf<String>()
        if (!i.usageAccess) settings += "Acesso ao uso: necessário para detectar jogos."
        if (!i.dndAccess) settings += "Não Perturbe: libere para silenciar notificações ao jogar."
        i.games.filter { it.platform != Platform.ANDROID }.forEach { g ->
            val h = g.config.resolution.lowercase().substringAfter('x', "").trim().toIntOrNull()
            if (h != null && h > 720) settings += "${g.name}: baixe a resolução para 720p ou menos."
        }
        if (settings.isEmpty()) settings += "Nada pendente."

        val limits = mutableListOf("${i.cores} núcleos e ${gb(i.totalRam)} de RAM visível. Nenhum app aumenta essa capacidade.")
        limits += "GPU: ${i.gpu ?: "não informada"}."
        if (i.gpu?.contains("mali", true) == true) {
            limits += "Em GPU Mali o driver Turnip não funciona, e jogos DirectX 12 (VKD3D) dificilmente rodam bem."
            limits += "Jogos de PC 3D pesados provavelmente não ficarão jogáveis; prefira 2D e jogos antigos."
        }
        limits += "Sem root não há overclock, leitura de FPS de outro app nem fechamento forçado automático."

        val perGame = i.games.map { g ->
            val advice = Advisor.forGame(g, i.gpu, i.freeRam, i.batteryTemp, i.thermalStatus)
            val best = i.results.filter { it.gameId == g.id && it.avgFps != null }.maxByOrNull { it.avgFps!! }
            Section(
                g.name,
                advice.map { it.text } + listOfNotNull(best?.let { "Seu melhor teste: ${it.avgFps} FPS em ${it.config.resolution}, ${it.config.graphics}." }),
            )
        }

        return listOf(
            Section("Possíveis causas de travamentos", causes),
            Section("Aplicativos e memória", apps),
            Section("Temperatura", heat),
            Section("Armazenamento", storage),
            Section("Configurações que podem melhorar", settings),
            Section("Limitações do hardware", limits),
        ) + perGame
    }
}
