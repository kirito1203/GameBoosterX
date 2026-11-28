package com.umbral.codex.ui.sheet

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.HistoryEdu
import androidx.compose.material.icons.filled.KeyboardDoubleArrowUp
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.outlined.ChangeHistory
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.umbral.codex.core.SheetMath
import com.umbral.codex.model.Attribute
import com.umbral.codex.model.Catalog
import com.umbral.codex.model.Character
import com.umbral.codex.model.ModifierRule
import com.umbral.codex.model.ProficiencyRule
import com.umbral.codex.model.XpCurve
import com.umbral.codex.ui.components.ArcaneButton
import com.umbral.codex.ui.components.AutoGrid
import com.umbral.codex.ui.components.CodexTextField
import com.umbral.codex.ui.components.DropdownField
import com.umbral.codex.ui.components.EditorDialog
import com.umbral.codex.ui.components.FieldRow
import com.umbral.codex.ui.components.GhostButton
import com.umbral.codex.ui.components.GlowBar
import com.umbral.codex.ui.components.GlowTitle
import com.umbral.codex.ui.components.Hint
import com.umbral.codex.ui.components.IntField
import com.umbral.codex.ui.components.LongField
import com.umbral.codex.ui.components.OrnatePanel
import com.umbral.codex.ui.components.Portrait
import com.umbral.codex.ui.components.RoundIconButton
import com.umbral.codex.ui.components.SealHeader
import com.umbral.codex.ui.components.SectionTitle
import com.umbral.codex.ui.components.StarDivider
import com.umbral.codex.ui.components.StatBadge
import com.umbral.codex.ui.components.SuggestField
import com.umbral.codex.ui.components.lerpColor
import com.umbral.codex.ui.components.rememberImagePicker
import com.umbral.codex.ui.theme.Codex
import com.umbral.codex.ui.theme.TitleFont
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

// ---------------------------------------------------------------------------------------------
// Topo da ficha: retrato, nome em destaque, ideia do personagem, dossiê com progressão e
// atributos em constelação.
// ---------------------------------------------------------------------------------------------

@Composable
fun HeroCard(c: Character, ctl: SheetController, onEditDossier: () -> Unit) {
    val col = Codex.colors
    var writing by remember { mutableStateOf(false) }
    val pick = rememberImagePicker { id -> if (id != null) ctl.update { it.copy(portraitId = id) } else ctl.vm.toast("Não foi possível carregar a imagem") }
    OrnatePanel(Modifier.fillMaxWidth(), seed = c.id.hashCode(), padding = PaddingValues(horizontal = 16.dp, vertical = 18.dp)) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Box {
                Portrait(
                    c.portraitId, c.name,
                    Modifier.size(116.dp)
                        .then(if (Codex.style.glow) Modifier.shadow(18.dp, CircleShape, ambientColor = col.accent, spotColor = col.accent) else Modifier)
                        .clickable(onClick = pick),
                )
                RoundIconButton(Icons.Filled.AddPhotoAlternate, "Trocar retrato", pick, Modifier.align(Alignment.BottomEnd), tint = col.gold, size = 36.dp, filled = true)
            }
            Spacer(Modifier.height(10.dp))
            Box(Modifier.clickable(onClick = onEditDossier)) { GlowTitle(c.name.ifBlank { "Sem nome" }) }
            if (c.title.isNotBlank()) Text(c.title, style = MaterialTheme.typography.titleSmall, color = col.gold, textAlign = TextAlign.Center)
            Spacer(Modifier.height(8.dp))
            StarDivider()
            Spacer(Modifier.height(8.dp))
            Text("Ideia do personagem", style = MaterialTheme.typography.titleMedium, color = col.text, fontFamily = TitleFont)
            Spacer(Modifier.height(4.dp))
            Text(
                c.concept.ifBlank { "Quem é? De onde vem, o que deseja, o que teme…" },
                style = MaterialTheme.typography.bodyLarge.copy(fontStyle = FontStyle.Italic, fontFamily = TitleFont),
                color = if (c.concept.isBlank()) col.faint else col.text.copy(alpha = 0.9f),
                textAlign = TextAlign.Center, maxLines = 6, overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(12.dp))
            GhostButton(if (c.concept.isBlank()) "Escrever personagem" else "Editar ideia", { writing = true }, icon = Icons.Filled.HistoryEdu)
        }
    }
    if (writing) {
        var text by remember { mutableStateOf(c.concept) }
        EditorDialog("Ideia do personagem", { writing = false }, { ctl.update { it.copy(concept = text.trim()) }; writing = false }) {
            Hint("Um resumo curto: quem é, de onde vem, por que se aventura, o que teme. A história completa fica na aba História.")
            CodexTextField(text, { text = it }, "Ideia do personagem", singleLine = false, minLines = 6)
        }
    }
}

@Composable
fun DossierPanel(c: Character, ctl: SheetController, catalog: Catalog?, onEdit: () -> Unit, onAddXp: () -> Unit, onLevelUp: () -> Unit) {
    val col = Codex.colors
    OrnatePanel(Modifier.fillMaxWidth(), drips = true, seed = c.id.hashCode() + 1) {
        Box(Modifier.fillMaxWidth()) {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                GlowTitle(c.charClass.ifBlank { "Personagem" }, size = 30.sp)
                Spacer(Modifier.height(6.dp))
                SealHeader("Dossiê", Icons.Filled.Visibility)
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 2.dp), horizontalArrangement = Arrangement.End) {
            Row(
                Modifier.clip(RoundedCornerShape(8.dp)).background(col.void.copy(alpha = 0.6f))
                    .border(1.dp, col.accent.copy(alpha = 0.4f), RoundedCornerShape(8.dp)).clickable(onClick = onEdit)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Filled.Edit, null, tint = col.text, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(6.dp))
                Text("EDITAR", style = MaterialTheme.typography.labelMedium, color = col.text)
            }
        }
        Spacer(Modifier.height(8.dp))
        val tiles = listOf(
            c.label("race", "Raça") to c.race, c.label("charClass", "Classe") to c.charClass,
            c.label("subclass", "Subclasse") to c.subclass, c.label("background", "Antecedente") to c.background,
            c.label("alignment", "Alinhamento") to c.alignment, c.label("faction", "Organização") to c.faction,
            c.label("age", "Idade") to c.age, "Universo" to (catalog?.name ?: ""),
        )
        AutoGrid(tiles, minItemWidth = 130.dp, maxColumns = 3) { (label, value) -> InfoTile(label, value, onEdit) }
        Spacer(Modifier.height(16.dp))
        LevelRow(c)
        Spacer(Modifier.height(12.dp))
        val canLevel = SheetMath.canLevelUp(c)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GhostButton("Experiência", onAddXp, Modifier.weight(1f), icon = Icons.Filled.Add, color = col.gold)
            if (canLevel) ArcaneButton("Subir de nível", onLevelUp, Modifier.weight(1f), icon = Icons.Filled.KeyboardDoubleArrowUp)
            else GhostButton("Subir de nível", onLevelUp, Modifier.weight(1f), icon = Icons.Filled.KeyboardDoubleArrowUp, enabled = c.level < c.rules.maxLevel)
        }
        if (canLevel) Text("✦ Pronto para subir de nível!", style = MaterialTheme.typography.labelMedium, color = col.gold, modifier = Modifier.padding(top = 6.dp))
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatBadge(c.label("armorClass", "Defesa / CA"), "${c.armorClass}", Modifier.weight(1f), onClick = onEdit)
            StatBadge(c.label("initiative", "Iniciativa") + " 🎲", SheetMath.signed(c.initiative), Modifier.weight(1f),
                onClick = { ctl.roll("Iniciativa", "1d20${if (c.initiative >= 0) "+" else ""}${c.initiative}") })
            StatBadge(c.label("speed", "Deslocamento"), c.speed.ifBlank { "—" }, Modifier.weight(1f), onClick = onEdit)
        }
    }
}

@Composable
private fun InfoTile(label: String, value: String, onClick: () -> Unit) {
    val col = Codex.colors
    Column(
        Modifier.fillMaxWidth().heightIn(min = 64.dp).clip(RoundedCornerShape(8.dp))
            .background(col.void.copy(alpha = 0.55f)).border(1.dp, col.accent.copy(alpha = 0.28f), RoundedCornerShape(8.dp))
            .clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = col.muted, fontFamily = TitleFont, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(value.ifBlank { "—" }, style = MaterialTheme.typography.titleMedium, color = col.text, fontFamily = TitleFont, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

/** Círculo do nível com anel de experiência, barra de XP e caixa de proficiência. */
@Composable
private fun LevelRow(c: Character) {
    val col = Codex.colors
    val progress = SheetMath.xpProgress(c)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(104.dp), contentAlignment = Alignment.Center) {
            val accent = col.accent
            Canvas(Modifier.fillMaxSize()) {
                val r = size.minDimension / 2 - 4.dp.toPx()
                drawCircle(Brush.radialGradient(listOf(lerpColor(accent, Color.Black, 0.75f), Color(0xFF0A0608))), r)
                drawCircle(accent.copy(alpha = 0.25f), r + 2.dp.toPx(), style = Stroke(6.dp.toPx()))
                drawCircle(Color(0xFFF2E8EA), r, style = Stroke(2.5.dp.toPx()))
                drawArc(
                    accent, -90f, 360f * progress, false,
                    topLeft = Offset(center.x - r, center.y - r), size = Size(r * 2, r * 2),
                    style = Stroke(4.dp.toPx(), cap = StrokeCap.Round),
                )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("${c.level}", fontFamily = TitleFont, fontWeight = FontWeight.Bold, fontSize = 34.sp, color = col.text)
                Text("NÍVEL", style = MaterialTheme.typography.labelSmall, color = col.muted)
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text("${c.label("xp", "Experiência")}  ${c.xp} / ${c.xpToNext}", style = MaterialTheme.typography.bodySmall, color = col.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(6.dp))
            GlowBar(progress, col.accent, height = 12.dp)
        }
        Spacer(Modifier.width(12.dp))
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                Modifier.width(76.dp).height(52.dp).clip(RoundedCornerShape(8.dp)).background(col.void.copy(alpha = 0.6f))
                    .border(1.dp, col.accent.copy(alpha = 0.35f), RoundedCornerShape(8.dp)),
                contentAlignment = Alignment.Center,
            ) { Text(SheetMath.signed(SheetMath.proficiency(c)), style = MaterialTheme.typography.titleLarge, color = col.text) }
            Text(c.label("proficiency", "Proficiência"), style = MaterialTheme.typography.labelSmall, color = col.muted, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.width(84.dp), textAlign = TextAlign.Center)
        }
    }
}

/** Edição do dossiê inteiro num só lugar. */
@Composable
fun DossierDialog(c: Character, ctl: SheetController, catalogs: List<Catalog>, onDismiss: () -> Unit) {
    var d by remember { mutableStateOf(c) }
    val catalog = catalogs.firstOrNull { it.id == d.catalogId }
    EditorDialog("Editar dossiê", onDismiss, {
        val fixed = d
        ctl.update { cur ->
            SheetMath.syncDerived(cur.copy(
                name = fixed.name, title = fixed.title, catalogId = fixed.catalogId, age = fixed.age, gender = fixed.gender,
                race = fixed.race, charClass = fixed.charClass, subclass = fixed.subclass, background = fixed.background,
                alignment = fixed.alignment, faction = fixed.faction, level = fixed.level, xp = fixed.xp,
                xpToNext = fixed.xpToNext, rules = fixed.rules, proficiencyBonus = fixed.proficiencyBonus,
                armorClass = fixed.armorClass, initiative = fixed.initiative, speed = fixed.speed,
            )).let { synced -> if (fixed.rules.xpCurve == XpCurve.MANUAL) synced.copy(xpToNext = fixed.xpToNext) else synced }
        }
        onDismiss()
    }) {
        CodexTextField(d.name, { d = d.copy(name = it) }, "Nome do personagem", capitalization = KeyboardCapitalization.Words)
        CodexTextField(d.title, { d = d.copy(title = it) }, c.label("title", "Título"))
        DropdownField("Universo de RPG", listOf<Catalog?>(null) + catalogs.sortedBy { it.order }, catalog, { it?.name ?: "Nenhum" }, { d = d.copy(catalogId = it?.id) })
        FieldRow {
            CodexTextField(d.age, { d = d.copy(age = it) }, c.label("age", "Idade"), Modifier.weight(1f))
            CodexTextField(d.gender, { d = d.copy(gender = it) }, c.label("gender", "Gênero"), Modifier.weight(1f))
        }
        SuggestField(d.race, { d = d.copy(race = it) }, c.label("race", "Raça"), catalog?.races?.map { it.name }.orEmpty())
        SuggestField(d.charClass, { d = d.copy(charClass = it) }, c.label("charClass", "Classe"), catalog?.classes?.map { it.name }.orEmpty())
        FieldRow {
            CodexTextField(d.subclass, { d = d.copy(subclass = it) }, c.label("subclass", "Subclasse"), Modifier.weight(1f))
            CodexTextField(d.background, { d = d.copy(background = it) }, c.label("background", "Antecedente"), Modifier.weight(1f))
        }
        SuggestField(d.alignment, { d = d.copy(alignment = it) }, c.label("alignment", "Alinhamento"), Alignments)
        CodexTextField(d.faction, { d = d.copy(faction = it) }, c.label("faction", "Organização / facção"))
        SectionTitle("Progressão e combate")
        FieldRow {
            IntField(d.level, { d = d.copy(level = it) }, "Nível", Modifier.weight(1f), allowNegative = false, min = 1, max = 999)
            LongField(d.xp, { d = d.copy(xp = it) }, "XP atual", Modifier.weight(1f))
        }
        FieldRow {
            LongField(d.xpToNext, { v -> d = d.copy(xpToNext = v, rules = d.rules.copy(xpCurve = XpCurve.MANUAL)) }, "XP p/ próximo", Modifier.weight(1f))
            if (d.rules.proficiencyRule == ProficiencyRule.MANUAL)
                IntField(d.proficiencyBonus, { d = d.copy(proficiencyBonus = it) }, c.label("proficiency", "Proficiência"), Modifier.weight(1f))
        }
        FieldRow {
            IntField(d.armorClass, { d = d.copy(armorClass = it) }, c.label("armorClass", "CA"), Modifier.weight(1f))
            IntField(d.initiative, { d = d.copy(initiative = it) }, c.label("initiative", "Iniciativa"), Modifier.weight(1f))
        }
        CodexTextField(d.speed, { d = d.copy(speed = it) }, c.label("speed", "Deslocamento"))
    }
}

// ---------------- Atributos em constelação ----------------

@Composable
fun AttributeConstellation(c: Character, ctl: SheetController) {
    val col = Codex.colors
    if (c.attributes.isEmpty()) return
    OrnatePanel(Modifier.fillMaxWidth(), drips = true, seed = c.id.hashCode() + 2) {
        SealHeader("Atributos", Icons.Outlined.ChangeHistory)
        Spacer(Modifier.height(8.dp))
        val attrs = c.attributes
        if (attrs.size in 3..8) {
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val w = maxWidth
                val node = (w * (if (attrs.size <= 5) 0.27f else 0.23f)).coerceAtMost(112.dp)
                val radius = (w - node) / 2 * 0.94f
                val height = radius * 2 + node + 6.dp
                val accent = col.accent
                Box(Modifier.fillMaxWidth().height(height)) {
                    Canvas(Modifier.fillMaxSize()) {
                        val cx = size.width / 2; val cy = radius.toPx() + node.toPx() / 2
                        val r = radius.toPx()
                        drawCircle(accent.copy(alpha = 0.35f), r + node.toPx() * 0.12f, Offset(cx, cy),
                            style = Stroke(1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(2.dp.toPx(), 6.dp.toPx()))))
                        val pts = attrs.indices.map { i -> val a = -PI / 2 + i * 2 * PI / attrs.size; Offset(cx + cos(a).toFloat() * r, cy + sin(a).toFloat() * r) }
                        val step = if (attrs.size >= 5) 2 else 1
                        pts.indices.forEach { i -> drawLine(Color(0xFFF2E8EA).copy(alpha = 0.22f), pts[i], pts[(i + step) % pts.size], 1.2.dp.toPx()) }
                        drawCircle(Brush.radialGradient(listOf(accent.copy(alpha = 0.22f), Color.Transparent), Offset(cx, cy), r * 0.7f), r * 0.7f, Offset(cx, cy))
                    }
                    attrs.forEachIndexed { i, a ->
                        val ang = -PI / 2 + i * 2 * PI / attrs.size
                        val x = w / 2 + radius * cos(ang).toFloat() - node / 2
                        val y = radius + radius * sin(ang).toFloat()
                        AttrNode(a, c, node, Modifier.offset(x = x, y = y)) { roll(c, ctl, a) }
                    }
                }
            }
        } else {
            AutoGrid(attrs, minItemWidth = 96.dp, maxColumns = 4) { a ->
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { AttrNode(a, c, 92.dp) { roll(c, ctl, a) } }
            }
        }
        Hint("Toque num atributo para testar. Edite na aba Atributos.")
    }
}

private fun roll(c: Character, ctl: SheetController, a: Attribute) =
    ctl.rollCheck(c, a.name, if (c.rules.rollUnder) a.value else SheetMath.modifier(a, c.rules))

@Composable
private fun AttrNode(a: Attribute, c: Character, size: Dp, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val col = Codex.colors
    val showMod = !c.rules.rollUnder && c.rules.modifierRule != ModifierRule.DIRECT
    Box(
        modifier.size(size)
            .then(if (Codex.style.glow) Modifier.shadow(12.dp, CircleShape, ambientColor = col.accent, spotColor = col.accent) else Modifier)
            .clip(CircleShape)
            .background(Brush.radialGradient(listOf(lerpColor(col.accent, Color.Black, 0.72f), Color(0xFF0A0608))))
            .border(2.dp, Color(0xFFF2E8EA).copy(alpha = 0.85f), CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("${a.value}", fontFamily = TitleFont, fontWeight = FontWeight.Bold, fontSize = (size.value * 0.3f).sp, color = col.text, maxLines = 1)
            Text(a.name.uppercase(), fontSize = (size.value * 0.075f).coerceAtLeast(7f).sp, color = col.muted, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(horizontal = 6.dp))
            Text(
                if (showMod) "${a.abbr.ifBlank { a.name.take(3).uppercase() }} ${SheetMath.signed(SheetMath.modifier(a, c.rules))}" else a.abbr.ifBlank { a.name.take(3).uppercase() },
                fontFamily = TitleFont, fontWeight = FontWeight.Bold, fontSize = (size.value * 0.12f).sp, color = col.text, maxLines = 1,
            )
        }
    }
}
