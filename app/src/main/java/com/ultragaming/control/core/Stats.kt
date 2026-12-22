package com.ultragaming.control.core

data class FrameReport(val avgFps: Int, val low1Fps: Int, val drops: Int, val frames: Int)

object Stats {
    /** drops = quadros que demoraram mais de 1,5x o intervalo esperado da tela. */
    fun frames(intervalsNs: List<Long>, refreshHz: Float): FrameReport? {
        val valid = intervalsNs.filter { it > 0 }
        if (valid.size < 10 || refreshHz <= 0f) return null
        val worst = valid.sortedDescending().take((valid.size / 100).coerceAtLeast(1)).average()
        val budget = 1e9 / refreshHz
        return FrameReport(
            avgFps = Math.round(1e9 / valid.average()).toInt(),
            low1Fps = Math.round(1e9 / worst).toInt(),
            drops = valid.count { it > budget * 1.5 },
            frames = valid.size,
        )
    }

    /** Queda de fluidez: FPS mínimo menor que 70% da média. */
    fun hasDrops(avg: Int?, min: Int?): Boolean = avg != null && min != null && avg > 0 && min < avg * 0.7

    fun delta(before: Int?, after: Int?): String = when {
        before == null || after == null -> "sem dados"
        after > before -> "+${after - before}"
        else -> "${after - before}"
    }
}
