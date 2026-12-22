package com.ultragaming.control

import android.app.NotificationManager
import android.content.Intent
import android.widget.FrameLayout
import android.widget.TextView
import com.ultragaming.control.core.Game
import com.ultragaming.control.core.Platform
import com.ultragaming.control.overlay.OverlayBar
import com.ultragaming.control.widget.BoosterWidget
import android.content.Context
import android.os.ParcelFileDescriptor
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.ultragaming.control.data.Store
import com.ultragaming.control.device.Apps
import com.ultragaming.control.service.MonitorService
import com.ultragaming.control.core.Profile
import com.ultragaming.control.device.Actions
import com.ultragaming.control.ui.Look
import com.ultragaming.control.ui.Nav
import com.ultragaming.control.ui.Palette
import android.provider.Settings
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.runner.RunWith

private val context: Context get() = InstrumentationRegistry.getInstrumentation().targetContext

private fun shell(cmd: String) {
    val fd = InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommand(cmd)
    ParcelFileDescriptor.AutoCloseInputStream(fd).use { it.readBytes() }
}

/** Usa cada função pela interface, num Android 16 virtual. */
@RunWith(AndroidJUnit4::class)
class FeatureTest {
    @get:Rule(order = 0)
    val clean = object : ExternalResource() {
        override fun before() {
            context.getSharedPreferences("ubu", 0).edit().clear().commit()
            Nav.reset()
            Actions.report = null
            Look.load(Store(context))
            shell("appops set com.ultragaming.control WRITE_SETTINGS allow")
            shell("appops set com.ultragaming.control SYSTEM_ALERT_WINDOW allow")
            shell("pm grant com.ultragaming.control android.permission.POST_NOTIFICATIONS")
            shell("appops set com.ultragaming.control GET_USAGE_STATS allow")
            shell("cmd notification allow_dnd com.ultragaming.control")
        }
        override fun after() {
            context.getSharedPreferences("ubu", 0).edit().clear().commit()
            MonitorService.stop(context)
        }
    }

    @get:Rule(order = 1)
    val ui = createAndroidComposeRule<MainActivity>()

    private val store get() = Store(context)
    private fun tab(i: Int) = ui.onNodeWithTag("tab_" + listOf("painel", "turbo", "jogos", "fps", "mais")[i]).performClick()
    private fun click(text: String) = ui.onNodeWithText(text).performScrollTo().performClick()
    private fun type(field: String, value: String) = ui.onNodeWithTag(field).performScrollTo().performTextReplacement(value)
    private fun waitText(text: String, ms: Long = 30_000) =
        ui.waitUntil(ms) { ui.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty() }

    @Test fun painelMostraLeituras() {
        tab(0)
        waitText("ESTADO GERAL")
        ui.onNodeWithText("HARDWARE").performScrollTo().assertIsDisplayed()
    }

    @Test fun turboPreparaELigaNaoPerturbe() {
        tab(1)
        click("Analisar e preparar")
        waitText("RAM livre:")
        waitText("Não Perturbe ligado")
        assertTrue(store.log().any { it.text.startsWith("Turbo") })
        click("Desligar Não Perturbe")
        val nm = context.getSystemService(NotificationManager::class.java)
        ui.waitUntil(5000) { nm.currentInterruptionFilter == NotificationManager.INTERRUPTION_FILTER_ALL }
        assertTrue(Apps.hasUsageAccess(context))
        ui.onNodeWithText("APPS USADOS NAS ÚLTIMAS 3 HORAS").performScrollTo().assertIsDisplayed()
    }

    @Test fun bibliotecaAdicionaEApagaJogo() {
        tab(2)
        listOf("Roblox", "Minecraft", "Friday Night Funkin'", "Hollow Knight").forEach {
            ui.onNodeWithText(it).performScrollTo().assertIsDisplayed()
        }
        click("Adicionar jogo manualmente")
        type("Nome", "Celeste")
        click("GameHub")
        click("Salvar perfil")
        assertEquals(5, store.games().size)
        click("Celeste")
        click("Apagar jogo")
        click("Confirmar: apagar jogo e testes")
        assertEquals(4, store.games().size)
    }

    @Test fun sessoesSalvamTestesEComparam() {
        tab(2)
        click("Hollow Knight")
        listOf("30" to "15", "40" to "35").forEach { (avg, min) ->
            click("Iniciar sessão")
            type("FPS médio", avg)
            type("FPS mínimo", min)
            click("Encerrar e salvar teste")
        }
        assertEquals(listOf(30, 40), store.results().map { it.avgFps })
        assertNull(store.session)
        waitText("Quedas de fluidez detectadas")
        val boxes = ui.onAllNodesWithTag("teste")
        boxes[0].performScrollTo().performClick()
        boxes[1].performScrollTo().performClick()
        waitText("(+10)")
        tab(3)
        waitText("Testes com quedas")
    }

    @Test fun medeFluidez() {
        tab(3)
        click("Medir fluidez")
        waitText("Quedas de quadro", 60_000)
    }

    @Test fun monitoraTemperatura() {
        tab(4)
        click("Temperatura e notificações")
        click("Iniciar monitoramento")
        ui.waitUntil(20_000) { store.temps().isNotEmpty() }
        assertTrue(MonitorService.running)
        click("Parar monitoramento")
        assertFalse(MonitorService.running)
        click("60 min")
        assertEquals(60, store.breakMinutes)
    }

    @Test fun modoInteligenteAplicaRecomendacao() {
        tab(4)
        click("Modo inteligente")
        click("Aplicar ao perfil")
        waitText("Recomendação aplicada")
    }

    @Test fun desempenhoDiagnosticoEHistorico() {
        tab(4)
        click("Teste de desempenho")
        click("Iniciar teste")
        waitText("Pontos de CPU", 60_000)
        assertNotNull(store.lastBench)
        click("Voltar")
        click("Diagnóstico do aparelho")
        waitText("OpenGL ES")
        click("Voltar")
        click("Histórico de otimizações")
        waitText("Desempenho: CPU")
        click("Limpar histórico")
        waitText("Nada registrado ainda.")
    }

    private fun setting(key: String) = Settings.System.getInt(context.contentResolver, key)
    private fun central() = ui.onNodeWithTag("tab_central").performClick()

    @Test fun perfisMudamERestauram() {
        shell("settings put system screen_off_timeout 120000")
        shell("settings put system screen_brightness 100")
        click("ECONOMIA")
        assertEquals(30_000, setting(Settings.System.SCREEN_OFF_TIMEOUT))
        assertEquals(76, setting(Settings.System.SCREEN_BRIGHTNESS))
        click("ULTRA GAMING")
        assertEquals(1_800_000, setting(Settings.System.SCREEN_OFF_TIMEOUT))
        assertEquals(Profile.ULTRA, store.activeProfile)
        ui.waitUntil(10_000) { MonitorService.running }
        click("RESTAURAR CONFIGURAÇÕES")
        assertEquals(120_000, setting(Settings.System.SCREEN_OFF_TIMEOUT))
        assertEquals(100, setting(Settings.System.SCREEN_BRIGHTNESS))
        assertNull(store.activeProfile)
        assertFalse(MonitorService.running)
    }

    @Test fun ultraBoostMostraRelatorio() {
        click("ULTRA BOOST")
        waitText("RAM disponível:")
        waitText("Espaço livre:")
        waitText("Não Perturbe ligado")
        click("RESTAURAR CONFIGURAÇÕES")
        waitText("Não Perturbe desligado")
    }

    @Test fun atalhosDaCentralAbremAsTelas() {
        listOf(
            "Monitor de RAM" to "MONITOR DE RAM", "Temperatura" to "TEMPERATURA", "Bateria" to "MONITOR DE BATERIA",
            "Biblioteca de jogos" to "BIBLIOTECA", "Diagnóstico" to "DIAGNÓSTICO", "Desempenho" to "HISTÓRICO DE DESEMPENHO",
            "Iniciar otimização" to "MODO TURBO", "Aparência" to "PERSONALIZAÇÃO",
        ).forEach { (button, title) ->
            central()
            click(button)
            waitText(title)
        }
        central()
        click("GameHub")
        waitText("GameHub não encontrado")
        click("Ativar Turbo")
        waitText("Turbo ativado")
        click("Desativar Turbo")
        waitText("Turbo desativado")
    }

    @Test fun comandoDigitadoExecuta() {
        type("Digite um comando", "ver memória")
        click("Executar comando")
        waitText("MONITOR DE RAM")
    }

    @Test fun temaEEfeitosSaoSalvos() {
        click("Aparência")
        click("Vermelho gamer")
        click("Azul futurista")
        assertEquals("AZUL", store.theme)
        assertEquals(Palette.AZUL, Look.palette)
    }

    private fun waitFor(what: String, ms: Long = 40_000, condition: () -> Boolean) {
        val end = System.currentTimeMillis() + ms
        while (!condition()) {
            assertTrue("esperando: $what", System.currentTimeMillis() < end)
            Thread.sleep(500)
        }
    }

    @Test fun barraFlutuanteLigaEDesliga() {
        click("Barra flutuante")
        ui.onNodeWithTag("Barra flutuante").performScrollTo().performClick()
        waitFor("barra aparecer") { OverlayBar.visible }
        ui.onNodeWithTag("Barra flutuante").performScrollTo().performClick()
        waitFor("barra sumir") { !OverlayBar.visible }
        assertFalse(store.overlayOn)
    }

    @Test fun automacaoAtivaERestauraPerfil() {
        // As Configurações do Android fazem o papel de um jogo instalado.
        store.saveGame(Game(99, "Jogo de teste", Platform.ANDROID, "com.android.settings"))
        shell("settings put system screen_off_timeout 120000")
        click("Automações")
        ui.onNodeWithTag("Detectar jogos").performScrollTo().performClick()
        waitFor("serviço") { MonitorService.running }
        context.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        val nm = context.getSystemService(NotificationManager::class.java)
        fun offer() = nm.activeNotifications.firstOrNull { it.id == 4 }
        waitFor("aviso de jogo aberto") { offer() != null }
        offer()!!.notification.actions[0].actionIntent.send()
        waitFor("perfil aplicado") { store.activeProfile == Profile.ULTRA }
        assertEquals(1_800_000, setting(Settings.System.SCREEN_OFF_TIMEOUT))
        shell("input keyevent KEYCODE_HOME")
        waitFor("perfil restaurado") { store.activeProfile == null }
        assertEquals(120_000, setting(Settings.System.SCREEN_OFF_TIMEOUT))
    }

    @Test fun widgetMostraDadosReais() {
        ui.runOnUiThread {
            val view = BoosterWidget.views(context).apply(context, FrameLayout(context))
            assertTrue(view.findViewById<TextView>(R.id.widget_ram).text.startsWith("RAM livre"))
            assertTrue(view.findViewById<TextView>(R.id.widget_battery).text.startsWith("Bateria "))
        }
    }

    @Test fun diagnosticoUltraGeraRelatorio() {
        click("DIAGNÓSTICO ULTRA")
        waitText("POSSÍVEIS CAUSAS DE TRAVAMENTOS")
        waitText("LIMITAÇÕES DO HARDWARE")
        waitText("HOLLOW KNIGHT")
    }

    @Test fun pcGamingCenterComPerfilERecomendada() {
        click("PC GAMING CENTER")
        ui.onNodeWithText("Roblox").assertDoesNotExist()
        click("Hollow Knight")
        waitText("ainda não testado no aparelho")
        click("Iniciar sessão")
        type("FPS médio", "33")
        click("Encerrar e salvar teste")
        click("Guardar como recomendada")
        waitText("Sua recomendada: 1280x720")
        assertNotNull(store.games().first { it.name == "Hollow Knight" }.favorite)
        click("Voltar")
        click("Adicionar jogo de PC")
        type("Nome", "Celeste")
        type("Driver de GPU", "Vortek")
        click("Salvar perfil")
        assertEquals("Vortek", store.games().first { it.name == "Celeste" }.config.driver)
    }
}
