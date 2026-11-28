package com.umbral.codex.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.umbral.codex.ui.theme.Codex
import com.umbral.codex.ui.theme.TitleFont
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

// ---------------------------------------------------------------------------------------------
// Estilo "Sangue e teias": sangue escorrendo no topo dos painéis, teias de aranha nos cantos,
// respingos no fundo, cabeçalhos em selo e títulos com brilho. Tudo desenhado (sem imagens).
// ---------------------------------------------------------------------------------------------

/** Altura reservada no topo do painel para o sangue escorrido. */
val DripSpace = 34.dp

/** Sangue escorrendo da borda superior: faixa ondulada + gotas de comprimentos variados. */
fun Modifier.bloodDrips(color: Color, seed: Int, enabled: Boolean = true): Modifier = if (!enabled) this else drawBehind {
    val rnd = Random(seed)
    val band = 7.dp.toPx()
    val w = size.width
    val dark = lerpColor(color, Color.Black, 0.45f)
    val brush = Brush.verticalGradient(listOf(dark, color, lerpColor(color, Color.Black, 0.2f)), 0f, DripSpace.toPx() * 1.6f)
    // Faixa superior com borda inferior ondulada
    val top = Path().apply {
        moveTo(0f, 0f); lineTo(w, 0f); lineTo(w, band)
        var x = w
        while (x > 0f) {
            val step = (10 + rnd.nextInt(14)).dp.toPx()
            val nx = (x - step).coerceAtLeast(0f)
            quadraticTo((x + nx) / 2, band + (rnd.nextFloat() * 5).dp.toPx(), nx, band)
            x = nx
        }
        close()
    }
    drawPath(top, brush)
    // Gotas
    var x = (6 + rnd.nextInt(18)).dp.toPx()
    while (x < w - 6.dp.toPx()) {
        val dw = (5 + rnd.nextInt(10)).dp.toPx()
        val len = (6 + rnd.nextInt(if (rnd.nextFloat() < 0.35f) 40 else 18)).dp.toPx()
        val p = Path().apply {
            moveTo(x - dw / 2, band - 1f)
            cubicTo(x - dw / 2, band + len * 0.55f, x - dw * 0.28f, band + len * 0.8f, x - dw * 0.28f, band + len)
            lineTo(x + dw * 0.28f, band + len)
            cubicTo(x + dw * 0.28f, band + len * 0.8f, x + dw / 2, band + len * 0.55f, x + dw / 2, band - 1f)
            close()
        }
        drawPath(p, brush)
        drawCircle(brush, dw * 0.36f, Offset(x, band + len))
        // Reflexo de luz na gota
        drawLine(Color.White.copy(alpha = 0.18f), Offset(x - dw * 0.18f, band + 2f), Offset(x - dw * 0.18f, band + len * 0.8f), 1.2f, StrokeCap.Round)
        x += dw + (4 + rnd.nextInt(22)).dp.toPx()
    }
}

/** Respingos discretos no fundo do painel (mancha estrelada + gotículas). */
fun Modifier.bloodSplatter(color: Color, seed: Int, enabled: Boolean = true): Modifier = if (!enabled) this else drawBehind {
    val rnd = Random(seed * 17 + 3)
    val cx = size.width * (0.55f + rnd.nextFloat() * 0.35f)
    val cy = size.height * (0.25f + rnd.nextFloat() * 0.5f)
    val r = (34 + rnd.nextInt(26)).dp.toPx()
    val n = 11 + rnd.nextInt(5)
    val p = Path()
    for (i in 0 until n * 2) {
        val a = i * PI / n
        val rr = if (i % 2 == 0) r * (0.7f + rnd.nextFloat() * 0.5f) else r * (0.3f + rnd.nextFloat() * 0.15f)
        val px = cx + cos(a).toFloat() * rr; val py = cy + sin(a).toFloat() * rr
        if (i == 0) p.moveTo(px, py) else p.lineTo(px, py)
    }
    p.close()
    drawPath(p, color.copy(alpha = 0.10f))
    repeat(5) {
        val a = rnd.nextFloat() * 2 * PI
        val d = r * (1.1f + rnd.nextFloat() * 0.9f)
        drawCircle(color.copy(alpha = 0.12f), (2 + rnd.nextInt(5)).dp.toPx(), Offset(cx + cos(a).toFloat() * d, cy + sin(a).toFloat() * d))
    }
}

/** Teias de aranha nos quatro cantos + filetes nas laterais e ornamento central embaixo. */
fun Modifier.webCorners(color: Color, enabled: Boolean = true, bottomOrnament: Boolean = true): Modifier = if (!enabled) this else drawWithContent {
    drawContent()
    val l = 26.dp.toPx(); val i = 3.dp.toPx(); val s = 0.8.dp.toPx()
    fun web(cx: Float, cy: Float, dx: Float, dy: Float) {
        val rays = 5
        val pts = (0 until rays).map { k ->
            val a = (k / (rays - 1f)) * (PI / 2)
            Offset(cos(a).toFloat() * dx, sin(a).toFloat() * dy)
        }
        pts.forEach { d -> drawLine(color, Offset(cx, cy), Offset(cx + d.x * l, cy + d.y * l), s) }
        listOf(0.38f, 0.66f, 0.92f).forEach { f ->
            for (k in 0 until rays - 1) {
                val a = Offset(cx + pts[k].x * l * f, cy + pts[k].y * l * f)
                val b = Offset(cx + pts[k + 1].x * l * f, cy + pts[k + 1].y * l * f)
                val mid = Offset((a.x + b.x) / 2, (a.y + b.y) / 2)
                val ctrl = Offset(mid.x + (cx - mid.x) * 0.22f, mid.y + (cy - mid.y) * 0.22f)
                drawPath(Path().apply { moveTo(a.x, a.y); quadraticTo(ctrl.x, ctrl.y, b.x, b.y) }, color, style = Stroke(s))
            }
        }
        // Filetes ao longo das bordas
        drawLine(color, Offset(cx, cy + dy * l * 1.2f), Offset(cx, cy + dy * l * 2.2f), s)
        drawLine(color, Offset(cx + dx * l * 1.2f, cy), Offset(cx + dx * l * 2.6f, cy), s)
    }
    val w = size.width; val h = size.height
    web(i, i, 1f, 1f); web(w - i, i, -1f, 1f); web(i, h - i, 1f, -1f); web(w - i, h - i, -1f, -1f)
    if (bottomOrnament) drawBottomOrnament(color, w / 2, h - 7.dp.toPx())
}

private fun DrawScope.drawBottomOrnament(color: Color, cx: Float, cy: Float) {
    val d = 5.dp.toPx(); val s = 1.dp.toPx()
    val diamond = Path().apply { moveTo(cx, cy - d * 1.6f); lineTo(cx + d * 0.7f, cy); lineTo(cx, cy + d * 1.6f); lineTo(cx - d * 0.7f, cy); close() }
    drawPath(diamond, color)
    for (sign in listOf(-1f, 1f)) {
        val p = Path().apply {
            moveTo(cx + sign * d * 1.4f, cy)
            cubicTo(cx + sign * d * 3f, cy - d * 1.4f, cx + sign * d * 4.5f, cy + d * 0.8f, cx + sign * d * 6f, cy - d * 0.4f)
        }
        drawPath(p, color, style = Stroke(s))
        drawLine(color, Offset(cx + sign * d * 6f, cy + d * 0.6f), Offset(cx + sign * d * 19f, cy + d * 0.6f), s)
    }
}

/** Cabeçalho em selo: linhas, losangos e uma placa central com ícone e título. */
@Composable
fun SealHeader(title: String, icon: ImageVector?, modifier: Modifier = Modifier) {
    val c = Codex.colors
    Row(modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f).height(1.5.dp).background(Brush.horizontalGradient(listOf(Color.Transparent, c.accent.copy(alpha = 0.8f)))))
        Box(Modifier.size(9.dp).rotate(45f).background(c.void).border(1.dp, c.accent.copy(alpha = 0.8f)))
        Row(
            Modifier.clip(RoundedCornerShape(6.dp))
                .background(Brush.verticalGradient(listOf(lerpColor(c.accentDeep, Color.Black, 0.35f), lerpColor(c.accentDeep, Color.Black, 0.6f))))
                .border(1.dp, c.accent.copy(alpha = 0.55f), RoundedCornerShape(6.dp))
                .padding(horizontal = 14.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) {
                Box(Modifier.size(26.dp).clip(RoundedCornerShape(13.dp)).border(1.5.dp, c.accent, RoundedCornerShape(13.dp)), contentAlignment = Alignment.Center) {
                    Icon(icon, null, tint = c.accent, modifier = Modifier.size(16.dp))
                }
                Spacer(Modifier.width(10.dp))
            }
            Text(title, style = MaterialTheme.typography.titleMedium, color = c.text, fontFamily = TitleFont, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Box(Modifier.size(9.dp).rotate(45f).background(c.void).border(1.dp, c.accent.copy(alpha = 0.8f)))
        Box(Modifier.weight(1f).height(1.5.dp).background(Brush.horizontalGradient(listOf(c.accent.copy(alpha = 0.8f), Color.Transparent))))
    }
}

/** Título com brilho na cor do app (nome do personagem, títulos de painel). */
@Composable
fun GlowTitle(text: String, modifier: Modifier = Modifier, size: TextUnit = 34.sp, color: Color = Codex.colors.accent) {
    val glow = Codex.style.glow
    Text(
        text,
        modifier,
        style = TextStyle(
            fontFamily = TitleFont, fontWeight = FontWeight.Bold, fontSize = size, color = lerpColor(color, Color.White, 0.12f),
            shadow = if (glow) Shadow(color.copy(alpha = 0.9f), Offset.Zero, 22f) else null,
            textAlign = TextAlign.Center,
        ),
        maxLines = 2, overflow = TextOverflow.Ellipsis,
    )
}

/** Divisor com estrela central (✦) e linhas na cor do app. */
@Composable
fun StarDivider(modifier: Modifier = Modifier, width: Dp = 220.dp) {
    val c = Codex.colors
    Row(modifier.width(width), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f).height(1.dp).background(Brush.horizontalGradient(listOf(Color.Transparent, c.accent))))
        Text("  ✦  ", color = c.accent, fontSize = 16.sp)
        Box(Modifier.weight(1f).height(1.dp).background(Brush.horizontalGradient(listOf(c.accent, Color.Transparent))))
    }
}
