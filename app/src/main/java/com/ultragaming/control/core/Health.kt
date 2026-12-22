package com.ultragaming.control.core

enum class Level { OK, ATENCAO, CRITICO }

data class Advice(val level: Level, val text: String)

/** Regras do estado geral do aparelho. Valores nulos significam "o Android não informou". */
object Health {
    const val GB = 1024L * 1024 * 1024

    fun usedPercent(total: Long, free: Long): Int =
        if (total <= 0) 0 else (((total - free).coerceIn(0, total)) * 100 / total).toInt()

    fun check(freeRam: Long, lowMemory: Boolean, batteryTemp: Float?, thermalStatus: Int?, freeStorage: Long): List<Advice> {
        val out = mutableListOf<Advice>()
        if (batteryTemp != null && batteryTemp >= 43f)
            out += Advice(Level.CRITICO, "Bateria muito quente. Pare de jogar por 10 a 15 minutos e tire o carregador.")
        else if (batteryTemp != null && batteryTemp >= 40f)
            out += Advice(Level.ATENCAO, "Bateria aquecendo. Baixe o brilho e evite jogar carregando.")
        if (thermalStatus != null && thermalStatus >= 3)
            out += Advice(Level.CRITICO, "O Android informa aquecimento severo: o desempenho está sendo reduzido.")
        else if (thermalStatus != null && thermalStatus >= 1)
            out += Advice(Level.ATENCAO, "O Android informa aquecimento leve ou moderado.")
        if (lowMemory || freeRam < GB * 3 / 2)
            out += Advice(Level.ATENCAO, "Pouca RAM livre. Feche apps pesados antes de jogar.")
        if (freeStorage < 10 * GB)
            out += Advice(Level.ATENCAO, "Menos de 10 GB livres. Libere espaço para evitar travadas.")
        return out
    }

    fun overall(advice: List<Advice>): Level = advice.maxOfOrNull { it.level } ?: Level.OK

    fun thermalName(status: Int?): String = when (status) {
        null -> "Não informado"
        0 -> "Normal"
        1 -> "Leve"
        2 -> "Moderado"
        3 -> "Severo"
        4 -> "Crítico"
        else -> "Emergência"
    }
}
