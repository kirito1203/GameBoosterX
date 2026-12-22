package com.ultragaming.control.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import com.ultragaming.control.core.*
import com.ultragaming.control.data.Store
import com.ultragaming.control.device.Actions
import com.ultragaming.control.device.AppInfo
import com.ultragaming.control.device.Apps
import com.ultragaming.control.device.Device
import com.ultragaming.control.service.MonitorService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun date(t: Long): String = SimpleDateFormat("dd/MM HH:mm", Locale("pt", "BR")).format(Date(t))

@Composable
private fun GameIcon(game: Game) {
    val c = LocalContext.current
    val icon = remember(game.packageName) {
        runCatching { c.packageManager.getApplicationIcon(game.packageName).toBitmap(96, 96).asImageBitmap() }.getOrNull()
    }
    if (icon != null) Image(icon, null, Modifier.size(44.dp))
    else Box(Modifier.size(44.dp).background(Purple, CircleShape), contentAlignment = Alignment.Center) {
        Text(game.name.take(1).uppercase(), color = Ink, fontWeight = FontWeight.Black, fontSize = 20.sp)
    }
}

@Composable
fun Field(label: String, value: String, number: Boolean = false, onChange: (String) -> Unit) = OutlinedTextField(
    value, onChange, Modifier.fillMaxWidth().testTag(label), label = { Text(label) }, singleLine = true,
    keyboardOptions = KeyboardOptions(keyboardType = if (number) KeyboardType.Number else KeyboardType.Text),
)

@Composable
fun GamesScreen(pcOnly: Boolean = false) {
    val c = LocalContext.current
    val store = remember { Store(c) }
    var games by remember { mutableStateOf(store.games()) }
    var openId by remember { mutableStateOf<Long?>(null) }
    var editing by remember { mutableStateOf<Game?>(null) }
    var picking by remember { mutableStateOf(false) }
    val reload = { games = store.games() }

    BackHandler(openId != null || editing != null || picking) {
        if (editing != null) editing = null else if (picking) picking = false else openId = null
    }

    val edit = editing
    val open = games.firstOrNull { it.id == openId }
    when {
        edit != null -> key(edit.id) {
            Editor(edit, onSave = { store.saveGame(it); reload(); editing = null }, onCancel = { editing = null })
        }
        picking -> Picker(
            onPick = {
                editing = Game(System.currentTimeMillis(), it.name, Platform.ANDROID, it.packageName, Advisor.recommended(it.name, Platform.ANDROID))
                picking = false
            },
            onBack = { picking = false },
        )
        open != null -> Detail(
            open, store,
            onEdit = { editing = open },
            onDelete = { store.deleteGame(open.id); openId = null; reload() },
            onBack = { openId = null },
            onChanged = reload,
        )
        else -> Screen {
            if (pcOnly) {
                Title("PC GAMING CENTER", "Jogos de PC no GameHub e no Winlator. O app registra e compara; os ajustes são feitos dentro deles.")
                Action("Voltar", false) { Nav.page = null }
                PcApps(store)
                Action("Adicionar jogo de PC") {
                    editing = Game(System.currentTimeMillis(), "", Platform.WINLATOR, config = Advisor.recommended("", Platform.WINLATOR))
                }
            } else {
            Title("BIBLIOTECA", "Toque em um jogo para ver perfil, sessão e testes.")
            Action("Adicionar jogo manualmente") {
                editing = Game(System.currentTimeMillis(), "", Platform.ANDROID, config = Advisor.recommended("", Platform.ANDROID))
            }
            Action("Escolher entre os apps instalados", false) { picking = true }
            Action("PC Gaming Center", false) { Nav.go("mais", "pc") }
            }
            val session = store.session
            games.filter { !pcOnly || it.platform != Platform.ANDROID }.forEach { g ->
                Card(g.platform.label, if (session?.gameId == g.id) Cyan else Purple) {
                    Row(Modifier.fillMaxWidth().clickable { openId = g.id }, verticalAlignment = Alignment.CenterVertically) {
                        GameIcon(g)
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(g.name, color = Ink, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                            Text(
                                if (session?.gameId == g.id) "Sessão em andamento" else "${g.config.resolution} • ${g.config.graphics}",
                                color = Muted, fontSize = 12.sp,
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Qual app instalado é o GameHub e qual é o Winlator (os nomes variam entre versões). */
@Composable
private fun PcApps(store: Store) {
    val c = LocalContext.current
    var choosing by remember { mutableStateOf<String?>(null) }
    var apps by remember { mutableStateOf<List<AppInfo>>(emptyList()) }
    LaunchedEffect(choosing) { if (choosing != null) apps = withContext(Dispatchers.IO) { Apps.installed(c) } }
    Card("Seus emuladores") {
        listOf("GameHub", "Winlator").forEach { name ->
            Action("Abrir $name") { Actions.pcApp(c, name) }
            Action(if (choosing == name) "Cancelar escolha" else "Escolher o app do $name", false) {
                choosing = if (choosing == name) null else name
            }
            if (choosing == name) apps.forEach { app ->
                Text(
                    app.name, color = Ink, fontSize = 15.sp,
                    modifier = Modifier.fillMaxWidth().clickable {
                        if (name == "GameHub") store.gameHubPackage = app.packageName else store.winlatorPackage = app.packageName
                        choosing = null
                    }.padding(vertical = 10.dp),
                )
            }
        }
    }
}

@Composable
private fun Picker(onPick: (AppInfo) -> Unit, onBack: () -> Unit) {
    val c = LocalContext.current
    var apps by remember { mutableStateOf<List<AppInfo>?>(null) }
    LaunchedEffect(Unit) { apps = withContext(Dispatchers.IO) { Apps.installed(c) } }
    Screen {
        Title("APPS INSTALADOS", "Os que o Android marca como jogo aparecem primeiro.")
        Action("Voltar", false, onBack)
        apps?.forEach {
            Text(
                (if (it.isGame) "🎮 " else "") + it.name, color = Ink, fontSize = 16.sp,
                modifier = Modifier.fillMaxWidth().clickable { onPick(it) }.padding(vertical = 12.dp),
            )
        } ?: Text("Lendo...", color = Muted)
    }
}

@Composable
private fun Editor(game: Game, onSave: (Game) -> Unit, onCancel: () -> Unit) {
    var g by remember { mutableStateOf(game) }
    fun cfg(change: Config.() -> Config) { g = g.copy(config = g.config.change()) }
    Screen {
        Title("PERFIL DO JOGO")
        Field("Nome", g.name) { g = g.copy(name = it) }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Platform.entries.forEach { p ->
                FilterChip(g.platform == p, { g = g.copy(platform = p) }, { Text(p.label) })
            }
        }
        Action("Usar configuração recomendada", false) { g = g.copy(config = Advisor.recommended(g.name, g.platform)) }
        Field("Resolução", g.config.resolution) { cfg { copy(resolution = it) } }
        Field("Qualidade gráfica", g.config.graphics) { cfg { copy(graphics = it) } }
        Field("Limite de FPS", g.config.fpsLimit, true) { cfg { copy(fpsLimit = it) } }
        if (g.platform != Platform.ANDROID) {
            Field("Versão do DXVK", g.config.dxvk) { cfg { copy(dxvk = it) } }
            Field("Versão do VKD3D", g.config.vkd3d) { cfg { copy(vkd3d = it) } }
            Field("Driver de GPU", g.config.driver) { cfg { copy(driver = it) } }
        }
        Field("Anotações", g.notes) { g = g.copy(notes = it) }
        Card("Perfil ao abrir este jogo") {
            Profile.entries.forEach { p -> FilterChip(g.profile == p, { g = g.copy(profile = p) }, { Text(p.title) }) }
        }
        if (g.packageName.isBlank()) Text(
            "Para a automação reconhecer o jogo, adicione-o por \"Escolher entre os apps instalados\".",
            color = Muted, fontSize = 12.sp,
        )
        Action("Salvar perfil") { if (g.name.isNotBlank()) onSave(g.copy(name = g.name.trim())) }
        Action("Cancelar", false, onCancel)
    }
}

@Composable
fun Detail(game: Game, store: Store, onEdit: () -> Unit, onDelete: () -> Unit, onBack: () -> Unit, onChanged: () -> Unit) {
    val c = LocalContext.current
    var session by remember { mutableStateOf(store.session) }
    var results by remember { mutableStateOf(store.results().filter { it.gameId == game.id }) }
    var avg by remember { mutableStateOf("") }
    var min by remember { mutableStateOf("") }
    var confirmDelete by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf(listOf<Long>()) }
    var message by remember { mutableStateOf<String?>(null) }
    var favorite by remember(game) { mutableStateOf(game.favorite) }

    Screen {
        Title(game.name.uppercase(), game.platform.label)
        Action("Voltar", false, onBack)

        Card("Sessão de jogo", Cyan) {
            val s = session
            if (s?.gameId != game.id) {
                Text("Inicia o monitor de temperatura e abre o jogo. Ao voltar, encerre e anote o FPS.", color = Muted, fontSize = 13.sp)
                Action("Iniciar sessão") {
                    val new = Session(game.id, System.currentTimeMillis(), Device.snapshot(c).battery.temp)
                    store.session = new
                    session = new
                    MonitorService.start(c)
                    if (store.dndWithSession) Apps.setDnd(c, true)
                    store.addLog("Sessão iniciada: ${game.name}")
                    if (!Apps.launch(c, game.packageName)) message = "Abra o jogo manualmente e depois volte aqui."
                }
                message?.let { Text(it, color = Amber, fontSize = 13.sp) }
            } else {
                Text("Em andamento desde ${date(s.start)}. Anote o FPS que o contador do jogo mostrou.", color = Ink, fontSize = 14.sp)
                Field("FPS médio", avg, true) { avg = it.filter(Char::isDigit).take(3) }
                Field("FPS mínimo", min, true) { min = it.filter(Char::isDigit).take(3) }
                Action("Encerrar e salvar teste") {
                    val result = TestResult(
                        System.currentTimeMillis(), game.id, System.currentTimeMillis(), game.config,
                        avg.toIntOrNull(), min.toIntOrNull(), s.startTemp, Device.snapshot(c).battery.temp,
                        ((System.currentTimeMillis() - s.start) / 60_000).toInt(),
                    )
                    store.saveResults(store.results() + result)
                    store.session = null
                    session = null
                    MonitorService.release(c)
                    if (store.dndWithSession) Apps.setDnd(c, false)
                    store.addLog("Teste salvo: ${game.name}, FPS médio ${result.avgFps ?: "não informado"}")
                    results = store.results().filter { it.gameId == game.id }
                    avg = ""
                    min = ""
                }
            }
        }

        Card("Configuração atual") {
            Line("Resolução", game.config.resolution)
            Line("Gráficos", game.config.graphics)
            Line("Limite de FPS", game.config.fpsLimit)
            if (game.platform != Platform.ANDROID) {
                Line("DXVK", game.config.dxvk.ifBlank { "—" })
                Line("VKD3D", game.config.vkd3d.ifBlank { "—" })
                Line("Driver", game.config.driver.ifBlank { "—" })
            }
            if (game.notes.isNotBlank()) Text(game.notes, color = Muted, fontSize = 13.sp)
            favorite?.let { f ->
                Text("Sua recomendada: ${f.resolution}, ${f.graphics}" + if (f.dxvk.isNotBlank()) ", DXVK ${f.dxvk}" else "", color = Cyan, fontSize = 13.sp)
                if (f != game.config) Action("Usar minha recomendada", false) { store.saveGame(game.copy(config = f, favorite = f)); onChanged() }
            }
            Action("Editar perfil", false, onEdit)
        }

        Card("Como aplicar (passo a passo)") {
            if (game.platform != Platform.ANDROID) Text(
                "O app não altera o ${game.platform.label}. Os nomes dos menus podem variar conforme a versão.",
                color = Muted, fontSize = 13.sp,
            )
            Advisor.steps(game.platform).forEachIndexed { i, step -> Text("${i + 1}. $step", color = Ink, fontSize = 14.sp) }
        }

        if (results.isNotEmpty()) Card("Testes salvos (marque dois para comparar)") {
            results.asReversed().forEach { r ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        r.id in selected,
                        { on -> selected = if (on) (selected + r.id).takeLast(2) else selected - r.id },
                        Modifier.testTag("teste"),
                    )
                    Column {
                        Text("${date(r.time)} • médio ${r.avgFps ?: "—"} • mínimo ${r.minFps ?: "—"}", color = Ink, fontSize = 14.sp)
                        Text("${r.config.resolution} • ${r.config.graphics} • ${r.minutes} min • ${temp(r.startTemp)} → ${temp(r.endTemp)}", color = Muted, fontSize = 12.sp)
                        if (Stats.hasDrops(r.avgFps, r.minFps)) Text("Quedas de fluidez detectadas", color = Amber, fontSize = 12.sp)
                        TextButton({ store.saveGame(game.copy(favorite = r.config)); favorite = r.config }) { Text("Guardar como recomendada") }
                    }
                }
            }
        }

        val pair = results.filter { it.id in selected }.sortedBy { it.time }
        if (pair.size == 2) Card("Antes e depois", Cyan) {
            val (a, b) = pair
            Line("FPS médio", "${a.avgFps ?: "—"} → ${b.avgFps ?: "—"} (${Stats.delta(a.avgFps, b.avgFps)})")
            Line("FPS mínimo", "${a.minFps ?: "—"} → ${b.minFps ?: "—"} (${Stats.delta(a.minFps, b.minFps)})")
            Line("Temperatura final", "${temp(a.endTemp)} → ${temp(b.endTemp)}")
            Line("Resolução", "${a.config.resolution} → ${b.config.resolution}")
            Line("Gráficos", "${a.config.graphics} → ${b.config.graphics}")
            Line("DXVK", "${a.config.dxvk.ifBlank { "—" }} → ${b.config.dxvk.ifBlank { "—" }}")
            Line("VKD3D", "${a.config.vkd3d.ifBlank { "—" }} → ${b.config.vkd3d.ifBlank { "—" }}")
            Line("Driver", "${a.config.driver.ifBlank { "—" }} → ${b.config.driver.ifBlank { "—" }}")
        }

        Action(if (confirmDelete) "Confirmar: apagar jogo e testes" else "Apagar jogo", false) {
            if (confirmDelete) onDelete() else confirmDelete = true
        }
    }
}

fun temp(t: Float?) = t?.let { "%.1f °C".format(it) } ?: "—"
