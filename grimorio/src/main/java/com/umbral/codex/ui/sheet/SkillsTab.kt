package com.umbral.codex.ui.sheet

import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import com.umbral.codex.ui.components.ConfirmDialog
import com.umbral.codex.ui.components.DieGlyph
import com.umbral.codex.ui.components.lerpColor
import com.umbral.codex.ui.theme.TitleFont
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.umbral.codex.core.Ids
import com.umbral.codex.core.RollMode
import com.umbral.codex.core.SheetMath
import com.umbral.codex.model.Attribute
import com.umbral.codex.model.Character
import com.umbral.codex.model.Proficiency
import com.umbral.codex.model.Skill
import com.umbral.codex.ui.components.ChoiceChips
import com.umbral.codex.ui.components.CodexTextField
import com.umbral.codex.ui.components.DropdownField
import com.umbral.codex.ui.components.EditorDialog
import com.umbral.codex.ui.components.EmptyState
import com.umbral.codex.ui.components.FieldRow
import com.umbral.codex.ui.components.GhostButton
import com.umbral.codex.ui.components.Hint
import com.umbral.codex.ui.components.IntField
import com.umbral.codex.ui.components.OrnatePanel
import com.umbral.codex.ui.components.RoundIconButton
import com.umbral.codex.ui.components.SwitchRow
import com.umbral.codex.ui.theme.Codex

@Composable
fun SkillsTab(c: Character, ctl: SheetController) {
    val col = Codex.colors
    var query by rememberSaveable { mutableStateOf("") }
    var mode by rememberSaveable { mutableStateOf(RollMode.NORMAL) }
    var onlyTrained by rememberSaveable { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Skill?>(null) }
    var creating by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<Skill?>(null) }
    val attrs = c.attributes.associateBy { it.id }
    val visible = c.skills
        .filter { query.isBlank() || it.name.contains(query.trim(), true) }
        .filter { !onlyTrained || it.trained || it.proficiency != Proficiency.NONE }

    TabColumn {
        OrnatePanel(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Perícias", style = MaterialTheme.typography.titleLarge, color = col.text)
                    Text("Proficiência ${SheetMath.signed(SheetMath.proficiency(c))} · teste ${c.rules.checkDie}${if (c.rules.rollUnder) " (rolar abaixo)" else ""}", style = MaterialTheme.typography.bodySmall, color = col.muted)
                }
                RoundIconButton(Icons.Filled.Add, "Nova perícia", { creating = true }, tint = col.accent, filled = true)
            }
            Spacer(Modifier.size(8.dp))
            CodexTextField(query, { query = it }, "Pesquisar perícia")
            Spacer(Modifier.size(8.dp))
            ChoiceChips(RollMode.entries, mode, { it.label }, { mode = it })
            SwitchRow("Somente treinadas/proficientes", onlyTrained, { onlyTrained = it })
        }
        if (visible.isEmpty()) EmptyState("Nenhuma perícia", if (c.skills.isEmpty()) "Adicione as perícias do seu sistema." else "Nada corresponde ao filtro.")
        else SkillsTable(visible, attrs, c, ctl, mode, onEdit = { editing = it }, onDelete = { deleting = it })
        GhostButton("Adicionar perícia", { creating = true }, Modifier.fillMaxWidth(), icon = Icons.Filled.Add)
    }
    if (creating) SkillDialog(null, c, ctl) { creating = false }
    deleting?.let { s ->
        ConfirmDialog("Excluir perícia?", "“${s.name}” será removida desta ficha.", "Excluir",
            { ctl.update { ch -> ch.copy(skills = ch.skills.filterNot { it.id == s.id }) }; deleting = null }, { deleting = null }, destructive = true)
    }
    editing?.let { s -> SkillDialog(c.skills.firstOrNull { it.id == s.id } ?: s, c, ctl) { editing = null } }
}

/** Próximo grau de proficiência ao tocar em "Treino". */
private fun Proficiency.next() = when (this) {
    Proficiency.NONE -> Proficiency.PROFICIENT
    Proficiency.PROFICIENT -> Proficiency.EXPERT
    Proficiency.EXPERT -> Proficiency.HALF
    Proficiency.HALF -> Proficiency.NONE
}

/**
 * Tabela de perícias: Perícia · Dados (atributo) · Bônus (total) · Treino · Outros · excluir.
 * Toque no nome rola; perícias treinadas brilham; Treino alterna a proficiência; Outros é editável.
 */
@Composable
private fun SkillsTable(
    skills: List<Skill>, attrs: Map<String, Attribute>, c: Character, ctl: SheetController, mode: RollMode,
    onEdit: (Skill) -> Unit, onDelete: (Skill) -> Unit,
) {
    val col = Codex.colors
    OrnatePanel(Modifier.fillMaxWidth(), padding = PaddingValues(start = 8.dp, end = 8.dp, top = 22.dp, bottom = 16.dp), seed = c.id.hashCode() + 9) {
        Text(
            "Toque no nome para rolar · treinadas brilham · segure para editar",
            Modifier.fillMaxWidth(), style = MaterialTheme.typography.bodySmall.copy(fontStyle = FontStyle.Italic, fontFamily = TitleFont),
            color = col.faint, textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            HeaderCell("Perícia", Modifier.weight(1f), TextAlign.Start)
            HeaderCell("Dados", Modifier.width(ColAttr))
            HeaderCell("Bônus", Modifier.width(ColTotal))
            HeaderCell("Treino", Modifier.width(ColTrain))
            HeaderCell("Outros", Modifier.width(ColOther))
            Spacer(Modifier.width(ColDel))
        }
        skills.forEach { s ->
            Box(Modifier.fillMaxWidth().height(1.dp).background(col.line.copy(alpha = 0.6f)))
            SkillTableRow(
                s, attrs[s.attributeId], c,
                onRoll = { ctl.rollCheck(c, s.name, SheetMath.skillTotal(s, c), mode) },
                onCycle = { ctl.update { ch -> ch.copy(skills = ch.skills.map { if (it.id == s.id) it.copy(proficiency = it.proficiency.next()) else it }) } },
                onOther = { v -> ctl.update { ch -> ch.copy(skills = ch.skills.map { if (it.id == s.id) it.copy(bonus = v) else it }) } },
                onEdit = { onEdit(s) }, onDelete = { onDelete(s) },
            )
        }
    }
}

private val ColAttr = 44.dp
private val ColTotal = 42.dp
private val ColTrain = 46.dp
private val ColOther = 46.dp
private val ColDel = 34.dp

@Composable
private fun HeaderCell(text: String, modifier: Modifier, align: TextAlign = TextAlign.Center) {
    Text(text, modifier, style = MaterialTheme.typography.labelMedium, fontFamily = TitleFont, color = Codex.colors.muted, textAlign = align, maxLines = 1)
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun SkillTableRow(
    s: Skill, attr: Attribute?, c: Character,
    onRoll: () -> Unit, onCycle: () -> Unit, onOther: (Int) -> Unit, onEdit: () -> Unit, onDelete: () -> Unit,
) {
    val col = Codex.colors
    val total = SheetMath.skillTotal(s, c)
    val trained = s.trained || s.proficiency != Proficiency.NONE
    val glow = Codex.style.glow
    val nameStyle = MaterialTheme.typography.bodyLarge.copy(
        fontFamily = TitleFont,
        shadow = if (trained && glow) androidx.compose.ui.graphics.Shadow(col.accent, androidx.compose.ui.geometry.Offset.Zero, 16f) else null,
    )
    val trainValue = kotlin.math.floor(SheetMath.proficiency(c) * s.proficiency.multiplier).toInt() + if (s.trained) c.rules.trainedBonus else 0
    Row(
        Modifier.fillMaxWidth().heightIn(min = 50.dp)
            .background(if (trained) col.accent.copy(alpha = 0.07f) else Color.Transparent)
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            Modifier.weight(1f).heightIn(min = 48.dp).combinedClickable(onClick = onRoll, onLongClick = onEdit),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            DieGlyph(20, Modifier.size(20.dp), color = if (trained) col.accent else col.faint, label = "")
            Spacer(Modifier.width(6.dp))
            Text(s.name, style = nameStyle, color = if (trained) lerpColor(col.accent, Color.White, 0.25f) else col.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Text(
            "(${attr?.abbr?.ifBlank { attr.name.take(3).uppercase() } ?: "—"})",
            Modifier.width(ColAttr), style = MaterialTheme.typography.bodySmall, fontFamily = TitleFont,
            color = if (trained) col.accent else col.faint, textAlign = TextAlign.Center, maxLines = 1,
        )
        Text(
            if (c.rules.rollUnder) "($total)" else "(${SheetMath.signed(total)})",
            Modifier.width(ColTotal).clickable(onClick = onRoll), style = MaterialTheme.typography.bodyLarge, fontFamily = TitleFont,
            color = if (trained) lerpColor(col.accent, Color.White, 0.25f) else col.text, textAlign = TextAlign.Center, maxLines = 1,
        )
        Column(
            Modifier.width(ColTrain).heightIn(min = 44.dp).clip(RoundedCornerShape(6.dp)).clickable(onClick = onCycle)
                .semantics { contentDescription = "Treino de ${s.name}: ${s.proficiency.label}" },
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
        ) {
            Text("$trainValue", style = MaterialTheme.typography.bodyLarge, color = if (trained) col.text else col.muted)
            Box(Modifier.width(32.dp).height(1.dp).background(col.accent.copy(alpha = 0.6f)))
        }
        InlineNumber(s.bonus, onOther, Modifier.width(ColOther), "Outros bônus de ${s.name}")
        Box(Modifier.width(ColDel).heightIn(min = 44.dp).clickable(onClick = onDelete).semantics { contentDescription = "Excluir ${s.name}" }, contentAlignment = Alignment.Center) {
            Icon(Icons.Filled.Close, null, tint = col.faint, modifier = Modifier.size(18.dp))
        }
    }
}

/** Número editável direto na linha da tabela (sublinhado). */
@Composable
private fun InlineNumber(value: Int, onChange: (Int) -> Unit, modifier: Modifier, description: String) {
    val col = Codex.colors
    var text by remember { mutableStateOf(value.toString()) }
    var focused by remember { mutableStateOf(false) }
    LaunchedEffect(value, focused) { if (!focused && text.toIntOrNull() != value) text = value.toString() }
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        androidx.compose.foundation.text.BasicTextField(
            value = text,
            onValueChange = { raw ->
                val f = raw.filterIndexed { i, ch -> ch.isDigit() || (ch == '-' && i == 0) }.take(4)
                text = f; f.toIntOrNull()?.let(onChange)
            },
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = col.text, textAlign = TextAlign.Center),
            cursorBrush = androidx.compose.ui.graphics.SolidColor(col.accent),
            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number),
            modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp)
                .semantics { contentDescription = description }
                .onFocusChanged { focused = it.isFocused; if (it.isFocused && text == "0") text = "" },
        )
        Box(Modifier.width(32.dp).height(1.dp).background(col.accent.copy(alpha = 0.6f)))
    }
}

@Composable
private fun SkillDialog(initial: Skill?, c: Character, ctl: SheetController, onDismiss: () -> Unit) {
    var s by remember { mutableStateOf(initial ?: Skill(Ids.new(), "", c.attributes.firstOrNull()?.id)) }
    val col = Codex.colors
    EditorDialog(
        if (initial == null) "Nova perícia" else "Editar ${initial.name}", onDismiss,
        {
            val fixed = s.copy(name = s.name.trim())
            ctl.update { ch -> ch.copy(skills = if (initial == null) ch.skills + fixed else ch.skills.map { if (it.id == fixed.id) fixed else it }) }
            onDismiss()
        },
        saveEnabled = s.name.isNotBlank(),
        onDelete = initial?.let { { ctl.update { ch -> ch.copy(skills = ch.skills.filterNot { it.id == initial.id }) }; onDismiss() } },
        deleteWhat = "a perícia “${initial?.name}”",
    ) {
        CodexTextField(s.name, { s = s.copy(name = it) }, "Nome")
        DropdownField("Atributo relacionado", listOf<Attribute?>(null) + c.attributes, c.attributes.firstOrNull { it.id == s.attributeId }, { it?.name ?: "Nenhum" }, { s = s.copy(attributeId = it?.id) })
        Text("Proficiência", style = MaterialTheme.typography.bodySmall, color = col.muted)
        ChoiceChips(Proficiency.entries, s.proficiency, { it.label }, { s = s.copy(proficiency = it) })
        SwitchRow("Treinada", s.trained, { s = s.copy(trained = it) }, description = if (c.rules.trainedBonus != 0) "Soma +${c.rules.trainedBonus} (configurável em Outras informações)" else "Marcação livre; bônus de treino configurável em Outras informações.")
        FieldRow {
            IntField(s.base, { s = s.copy(base = it) }, "Valor base", Modifier.weight(1f))
            IntField(s.bonus, { s = s.copy(bonus = it) }, "Bônus", Modifier.weight(1f))
            IntField(s.penalty, { s = s.copy(penalty = it) }, "Penalidade", Modifier.weight(1f))
        }
        Text("Resultado total: ${SheetMath.skillTotal(s, c).let { if (c.rules.rollUnder) "$it" else SheetMath.signed(it) }}", style = MaterialTheme.typography.titleSmall, color = col.gold)
        CodexTextField(s.description, { s = s.copy(description = it) }, "Descrição", singleLine = false, minLines = 2)
    }
}
