package com.ultragaming.control.device

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.ultragaming.control.core.Command
import com.ultragaming.control.core.Health
import com.ultragaming.control.core.Profile
import com.ultragaming.control.data.Store
import com.ultragaming.control.ui.Nav

/** Ações usadas pela central, pelos comandos e pelos atalhos externos. */
object Actions {
    /** Último relatório, mostrado na central. */
    var report by mutableStateOf<String?>(null)

    fun run(c: Context, cmd: Command) {
        when (cmd) {
            Command.TURBO_ON -> {
                report = "Turbo ativado\n" + Tuner.apply(c, Profile.ULTRA).joinToString("\n")
                Nav.go("central")
            }
            Command.TURBO_OFF -> {
                report = "Turbo desativado\n" + Tuner.restore(c).joinToString("\n")
                Nav.go("central")
            }
            Command.BOOST -> {
                report = boost(c)
                Nav.go("central")
            }
            Command.GAMES -> Nav.go("jogos")
            Command.TEMPERATURE -> Nav.go("mais", "temp")
            Command.MEMORY -> Nav.go("mais", "ram")
            Command.BATTERY -> Nav.go("mais", "bateria")
            Command.GAMEHUB -> pcApp(c, "GameHub")
            Command.WINLATOR -> pcApp(c, "Winlator")
            Command.DIAGNOSIS -> Nav.go("mais", "diag")
            Command.HISTORY -> Nav.go("mais", "desempenho")
        }
    }

    /** ULTRA BOOST: verifica, recomenda e faz só o que o Android permite. */
    fun boost(c: Context): String {
        val store = Store(c)
        val s = Device.snapshot(c)
        val lines = mutableListOf<String>()
        lines += "RAM disponível: %.1f de %.1f GB".format(s.freeRam.toDouble() / Health.GB, s.totalRam.toDouble() / Health.GB)
        lines += s.battery.temp?.let { "Temperatura da bateria: %.1f °C".format(it) } ?: "Temperatura não informada"
        lines += "Espaço livre: %.1f GB".format(s.freeStorage.toDouble() / Health.GB)

        val selected = store.selectedApps
        lines += if (selected.isEmpty()) "Apps escolhidos: nenhum (marque na aba Turbo)"
        else if (!Apps.hasUsageAccess(c)) "Apps escolhidos: libere o \"Acesso ao uso\" para saber quais foram usados"
        else {
            val used = Apps.recent(c).filter { it.app.packageName in selected }.map { it.app.name }
            if (used.isEmpty()) "Nenhum dos apps escolhidos foi usado nas últimas 3 horas"
            else "Feche na aba Turbo: ${used.joinToString()}"
        }

        val advice = Health.check(s.freeRam, s.lowMemory, s.battery.temp, s.thermalStatus, s.freeStorage)
        lines += if (advice.isEmpty()) "Recomendações: nenhum problema agora" else advice.joinToString("\n") { "• ${it.text}" }

        lines += if (Apps.setDnd(c, true)) {
            store.dndByApp = true
            "Feito: Não Perturbe ligado (use RESTAURAR para desfazer)"
        } else "Nada alterado: falta permissão do Não Perturbe"
        lines += "O app não fecha outros apps nem aumenta a velocidade do processador."
        store.addLog("ULTRA BOOST: ${lines[0]}; ${lines[1]}")
        return lines.joinToString("\n")
    }

    private fun find(c: Context, name: String): String {
        val store = Store(c)
        val saved = if (name == "GameHub") store.gameHubPackage else store.winlatorPackage
        if (saved.isNotBlank() && c.packageManager.getLaunchIntentForPackage(saved) != null) return saved
        return Apps.installed(c).firstOrNull { it.name.replace(" ", "").contains(name, ignoreCase = true) }?.packageName.orEmpty()
    }

    /** Abre o app instalado; os ajustes internos são feitos por você dentro dele. */
    fun pcApp(c: Context, name: String) {
        if (Apps.launch(c, find(c, name))) return
        report = "$name não encontrado. Instale-o ou escolha o app no PC Gaming Center."
        Nav.go("central")
    }

    /** Modo de jogo: liga o Não Perturbe e abre o Espaço de Jogos da realme, se existir. */
    fun gameMode(c: Context) {
        val quiet = Apps.setDnd(c, true)
        if (quiet) Store(c).dndByApp = true
        val space = listOf("com.oplus.games", "com.coloros.gamespace").firstOrNull { Apps.launch(c, it) }
        report = (if (quiet) "Não Perturbe ligado. " else "Sem permissão do Não Perturbe. ") +
            if (space != null) "Espaço de Jogos aberto." else "Espaço de Jogos do aparelho não encontrado."
        Store(c).addLog("Modo de jogo: $report")
    }

    fun writeSettings(c: Context) {
        runCatching {
            c.startActivity(
                Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:${c.packageName}"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        }
    }
}
