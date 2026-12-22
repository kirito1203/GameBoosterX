package com.ultragaming.control

import com.ultragaming.control.core.*
import com.ultragaming.control.core.Health.GB
import org.junit.Assert.*
import org.junit.Test

class RulesTest {
    private val pc = Game(1, "Hollow Knight", Platform.WINLATOR, config = Advisor.recommended("Hollow Knight", Platform.WINLATOR))
    private fun advice(g: Game, gpu: String? = "Mali-G57") = Advisor.forGame(g, gpu, 4 * GB, 30f, 0)

    @Test fun recomendacaoNaoGeraAlerta() = assertTrue(advice(pc).all { it.level == Level.OK })

    @Test fun turnipNaMaliEhCritico() {
        val g = pc.copy(config = pc.config.copy(driver = "Turnip 25"))
        assertTrue(advice(g).any { it.level == Level.CRITICO })
        assertFalse(advice(g, "Adreno 740").any { it.level == Level.CRITICO })
    }

    @Test fun vkd3dDxvk2EResolucaoAlta() {
        val g = pc.copy(config = pc.config.copy(vkd3d = "2.13", dxvk = "2.3", resolution = "1920x1080"))
        assertEquals(3, advice(g).count { it.level == Level.ATENCAO })
    }

    @Test fun jogoAndroidNaoUsaDxvk() = assertEquals("", Advisor.recommended("Roblox", Platform.ANDROID).dxvk)

    @Test fun comandos() {
        assertEquals(Command.TURBO_ON, Commands.parse("Iniciar Turbo"))
        assertEquals(Command.TURBO_OFF, Commands.parse("desligar turbo"))
        assertEquals(Command.BOOST, Commands.parse("Otimizar celular"))
        assertEquals(Command.MEMORY, Commands.parse("ver memória"))
        assertEquals(Command.GAMES, Commands.parse("abrir jogos"))
        assertEquals(Command.GAMEHUB, Commands.parse("Abrir GameHub"))
        assertEquals(Command.DIAGNOSIS, Commands.parse("abrir diagnóstico"))
        assertEquals(Command.TEMPERATURE, Commands.parse("ver temperatura"))
        assertNull(Commands.parse("bom dia"))
    }

    @Test fun detectaJogoAbertoEFechado() {
        val w = GameWatcher(10_000)
        val games = mapOf("jogo" to 7L)
        assertEquals(listOf(GameEvent.Opened(7)), w.update("jogo", games, 0))
        assertTrue(w.update("jogo", games, 3000).isEmpty())
        assertTrue(w.update("chat", games, 6000).isEmpty())
        assertTrue(w.update("jogo", games, 9000).isEmpty())
        assertTrue(w.update("chat", games, 12_000).isEmpty())
        assertEquals(listOf(GameEvent.Closed(7)), w.update("chat", games, 22_000))
        assertTrue(w.update(null, games, 30_000).isEmpty())
    }

    @Test fun diagnosticoUsaSoDadosReais() {
        val drop = TestResult(1, 1, 0, pc.config, 40, 10, null, null, 5)
        val report = Diagnosis.report(
            DiagnosisInput("Mali-G57", 8, 7 * GB, GB, false, 44f, 0, 5 * GB, false, false, emptyList(), listOf(pc), listOf(drop)),
        )
        val all = report.flatMap { it.lines }.joinToString("\n")
        assertTrue("Pouca RAM" in all)
        assertTrue("(elevada)" in all)
        assertTrue("quedas de fluidez" in all)
        assertTrue("Turnip" in all)
        assertEquals("Hollow Knight", report.last().title)
    }

    @Test fun quadros() {
        val r = Stats.frames(List(99) { 10_000_000L } + 50_000_000L, 100f)!!
        assertEquals(96, r.avgFps)
        assertEquals(20, r.low1Fps)
        assertEquals(1, r.drops)
        assertNull(Stats.frames(listOf(1L), 60f))
    }

    @Test fun quedasEComparacao() {
        assertTrue(Stats.hasDrops(60, 30))
        assertFalse(Stats.hasDrops(60, 50))
        assertFalse(Stats.hasDrops(null, 10))
        assertEquals("+5", Stats.delta(30, 35))
        assertEquals("-5", Stats.delta(35, 30))
        assertEquals("sem dados", Stats.delta(null, 1))
    }
}
