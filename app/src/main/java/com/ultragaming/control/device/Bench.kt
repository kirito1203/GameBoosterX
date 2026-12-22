package com.ultragaming.control.device

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope

/** Teste curto para comparar o mesmo aparelho em momentos diferentes. */
object Bench {
    @Volatile
    private var sink = 0L

    private fun work(ms: Long): Long {
        val end = System.nanoTime() + ms * 1_000_000
        var x = 88172645463325252L
        var blocks = 0L
        while (System.nanoTime() < end) {
            repeat(10_000) {
                x = x xor (x shl 13)
                x = x xor (x ushr 7)
                x = x xor (x shl 17)
            }
            blocks++
        }
        sink = x
        return blocks
    }

    /** @return pontos de CPU (todos os núcleos) e MB/s de cópia de memória. */
    suspend fun run(): Pair<Long, Long> = coroutineScope {
        val cores = Runtime.getRuntime().availableProcessors()
        val cpu = (1..cores).map { async(Dispatchers.Default) { work(3000) } }.awaitAll().sum() / 30
        val mem = async(Dispatchers.Default) {
            val a = ByteArray(8 * 1024 * 1024)
            val b = ByteArray(a.size)
            val start = System.nanoTime()
            var mb = 0L
            while (System.nanoTime() - start < 1_000_000_000L) {
                System.arraycopy(a, 0, b, 0, a.size)
                mb += 8
            }
            mb * 1_000_000_000L / (System.nanoTime() - start)
        }.await()
        cpu to mem
    }
}
