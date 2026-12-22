package com.ultragaming.control.ui

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ultragaming.control.core.Command
import com.ultragaming.control.core.Commands
import com.ultragaming.control.core.Profile
import com.ultragaming.control.data.Store
import com.ultragaming.control.device.Actions
import com.ultragaming.control.device.Apps
import com.ultragaming.control.device.Tuner

@Composable
fun CentralScreen() {
    val c = LocalContext.current
    val store = remember { Store(c) }
    val tick = resumeTick()
    var active by remember { mutableStateOf(store.activeProfile) }
    var typed by remember { mutableStateOf("") }
    val canWrite = remember(tick) { Tuner.canWrite(c) }
    val dnd = remember(tick) { Apps.hasDndAccess(c) }
    val report = Actions.report

    fun run(cmd: Command) {
        Actions.run(c, cmd)
        active = store.activeProfile
    }
    LaunchedEffect(tick, report) { active = store.activeProfile }

    val voice = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        if (r.resultCode != Activity.RESULT_OK) return@rememberLauncherForActivityResult
        val said = r.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS).orEmpty()
        val cmd = said.firstNotNullOfOrNull { Commands.parse(it) }
        if (cmd != null) run(cmd) else Actions.report = "Não entendi: ${said.firstOrNull() ?: "nada"}"
    }

    Screen {
        Title("ULTRA CONTROL CENTER", "Perfil ativo: ${active?.title ?: "nenhum"}")

        Button({ run(Command.BOOST) }, Modifier.fillMaxWidth().height(72.dp), shape = RoundedCornerShape(20.dp)) {
            Text("ULTRA BOOST", fontSize = 24.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp)
        }
        Action("RESTAURAR CONFIGURAÇÕES", false) {
            Actions.report = Tuner.restore(c).joinToString("\n")
            active = null
        }
        Action("DIAGNÓSTICO ULTRA") { Nav.go("mais", "ultra") }
        Action("PC GAMING CENTER", false) { Nav.go("mais", "pc") }
        report?.let { Card("Relatório", Cyan) { Text(it, color = Ink, fontSize = 14.sp) } }

        Card("Perfis (um toque)") {
            Profile.entries.forEach { p ->
                Action(p.title, active == p) {
                    Actions.report = Tuner.apply(c, p).joinToString("\n")
                    active = p
                }
                Text(p.description, color = Muted, fontSize = 12.sp)
            }
            if (!canWrite) Action("Permitir mudar brilho e tempo de tela", false) { Actions.writeSettings(c) }
            if (!dnd) Action("Permitir Não Perturbe", false) { Apps.open(c, Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS) }
        }

        val shortcuts: List<Pair<String, () -> Unit>> = listOf(
            "Ativar Turbo" to { run(Command.TURBO_ON) },
            "Desativar Turbo" to { run(Command.TURBO_OFF) },
            "Iniciar otimização" to { Nav.go("turbo") },
            "Modo de jogo" to { Actions.gameMode(c) },
            "Monitor de RAM" to { run(Command.MEMORY) },
            "Temperatura" to { run(Command.TEMPERATURE) },
            "Bateria" to { run(Command.BATTERY) },
            "Biblioteca de jogos" to { run(Command.GAMES) },
            "GameHub" to { run(Command.GAMEHUB) },
            "Winlator" to { run(Command.WINLATOR) },
            "Diagnóstico" to { run(Command.DIAGNOSIS) },
            "Desempenho" to { run(Command.HISTORY) },
            "Android" to { Apps.open(c, Settings.ACTION_SETTINGS) },
            "Aparência" to { Nav.go("mais", "tema") },
            "Barra flutuante" to { Nav.go("mais", "auto") },
            "Automações" to { Nav.go("mais", "auto") },
        )
        shortcuts.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { (label, action) ->
                    FilledTonalButton(action, Modifier.weight(1f).height(64.dp), shape = RoundedCornerShape(16.dp)) {
                        Text(label, textAlign = TextAlign.Center, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        Card("Comandos rápidos") {
            Field("Digite um comando", typed) { typed = it }
            Action("Executar comando") {
                val cmd = Commands.parse(typed)
                if (cmd != null) run(cmd) else Actions.report = "Comando não reconhecido."
            }
            Action("Falar um comando", false) {
                try {
                    voice.launch(
                        Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "pt-BR"),
                    )
                } catch (_: ActivityNotFoundException) {
                    Actions.report = "Este aparelho não tem reconhecimento de voz disponível."
                }
            }
            Text(Command.entries.joinToString(" • ") { it.label }, color = Muted, fontSize = 12.sp)
        }
    }
}
