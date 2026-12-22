package com.ultragaming.control

import com.ultragaming.control.core.Health
import com.ultragaming.control.core.Health.GB
import com.ultragaming.control.core.Level
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HealthTest {
    private fun check(ram: Long = 4 * GB, temp: Float? = 30f, thermal: Int? = 0, storage: Long = 100 * GB, low: Boolean = false) =
        Health.check(ram, low, temp, thermal, storage)

    @Test fun percentualDeRam() {
        assertEquals(75, Health.usedPercent(8 * GB, 2 * GB))
        assertEquals(0, Health.usedPercent(0, 0))
        assertEquals(0, Health.usedPercent(GB, 2 * GB))
    }

    @Test fun aparelhoNormalNaoGeraAvisos() = assertTrue(check().isEmpty())

    @Test fun limitesDeTemperatura() {
        assertTrue(check(temp = 39.9f).isEmpty())
        assertEquals(Level.ATENCAO, Health.overall(check(temp = 40f)))
        assertEquals(Level.CRITICO, Health.overall(check(temp = 43f)))
    }

    @Test fun dadosAusentesNaoViramAviso() = assertTrue(check(temp = null, thermal = null).isEmpty())

    @Test fun poucaRamEEspaco() {
        assertEquals(1, check(ram = GB).size)
        assertEquals(1, check(low = true).size)
        assertEquals(1, check(storage = 5 * GB).size)
    }

    @Test fun aquecimentoDoSistema() {
        assertEquals(Level.ATENCAO, Health.overall(check(thermal = 1)))
        assertEquals(Level.CRITICO, Health.overall(check(thermal = 3)))
    }
}
