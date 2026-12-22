package com.ultragaming.control.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.ultragaming.control.core.Advice
import com.ultragaming.control.core.Health
import com.ultragaming.control.core.Level

fun gb(bytes: Long) = "%.1f GB".format(bytes.toDouble() / Health.GB)

@Composable
fun Screen(content: @Composable ColumnScope.() -> Unit) = Column(
    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
    content = content,
)

@Composable
fun Title(text: String, sub: String? = null) = Column {
    Text(text, color = Cyan, fontSize = 22.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
    if (sub != null) Text(sub, color = Muted, fontSize = 13.sp)
}

@Composable
fun Action(text: String, primary: Boolean = true, onClick: () -> Unit) {
    if (primary) Button(onClick, Modifier.fillMaxWidth()) { Text(text) }
    else OutlinedButton(onClick, Modifier.fillMaxWidth()) { Text(text) }
}

@Composable
fun Toggle(text: String, checked: Boolean, onChange: (Boolean) -> Unit) =
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(text, color = Ink, fontSize = 14.sp, modifier = Modifier.weight(1f))
        Switch(checked, onChange, Modifier.testTag(text))
    }

@Composable
fun AdviceList(list: List<Advice>) = list.forEach {
    val color = when (it.level) { Level.OK -> Ink; Level.ATENCAO -> Amber; Level.CRITICO -> Red }
    Text("• ${it.text}", color = color, fontSize = 14.sp)
}

/** Muda a cada vez que o app volta para a frente, para reler permissões e dados. */
@Composable
fun resumeTick(): Int {
    val owner = LocalLifecycleOwner.current
    var tick by remember { mutableIntStateOf(0) }
    LaunchedEffect(owner) { owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) { tick++ } }
    return tick
}

@Composable
fun Card(title: String, accent: Color = Purple, content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(18.dp)
    Column(
        Modifier.fillMaxWidth().background(Panel, shape)
            .border(if (Look.effects) 1.dp else 0.dp, Brush.linearGradient(listOf(accent.copy(alpha = if (Look.effects) 1f else 0f), accent.copy(alpha = if (Look.effects) 0.15f else 0f))), shape).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(title.uppercase(), color = Muted, fontSize = 11.sp, letterSpacing = 1.5.sp)
        content()
    }
}

@Composable
fun Line(label: String, value: String) = Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
    // O rótulo mantém a largura; valores longos (nome da GPU) quebram de linha.
    Text(label, color = Muted, fontSize = 14.sp)
    Text(value, color = Ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.End, modifier = Modifier.weight(1f))
}

@Composable
fun Gauge(title: String, fraction: Float, value: String, caption: String, color: Color, modifier: Modifier) {
    val f by animateFloatAsState(fraction.coerceIn(0f, 1f), tween(if (Look.calm) 0 else 700), label = "gauge")
    Column(modifier.background(Panel, RoundedCornerShape(18.dp)).padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(title, color = Muted, fontSize = 11.sp)
        Box(Modifier.size(120.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize().padding(10.dp)) {
                val stroke = Stroke(10.dp.toPx(), cap = StrokeCap.Round)
                val arc = Size(size.width, size.height)
                drawArc(color.copy(alpha = 0.18f), 135f, 270f, false, Offset.Zero, arc, style = stroke)
                drawArc(color, 135f, 270f * f, false, Offset.Zero, arc, style = stroke)
            }
            Text(value, color = Ink, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        }
        Text(caption, color = Muted, fontSize = 12.sp)
    }
}

@Composable
fun Chart(values: List<Float>, min: Float = 0f, max: Float = 100f, slots: Int = 60) = Canvas(Modifier.fillMaxWidth().height(80.dp)) {
    for (i in 0..4) drawLine(Muted.copy(alpha = 0.15f), Offset(0f, size.height * i / 4), Offset(size.width, size.height * i / 4))
    if (values.size < 2) return@Canvas
    val path = Path()
    values.forEachIndexed { i, v ->
        val x = size.width * i / (slots - 1).coerceAtLeast(1)
        val y = size.height * (1 - ((v - min) / (max - min)).coerceIn(0f, 1f))
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    drawPath(path, Cyan, style = Stroke(2.dp.toPx()))
}
