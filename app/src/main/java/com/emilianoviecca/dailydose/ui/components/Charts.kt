package com.emilianoviecca.dailydose.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.emilianoviecca.dailydose.data.DayAdherence
import com.emilianoviecca.dailydose.ui.theme.CoolMist
import com.emilianoviecca.dailydose.ui.theme.CoralPulse
import com.emilianoviecca.dailydose.ui.theme.DD
import com.emilianoviecca.dailydose.ui.theme.DeepAzure
import com.emilianoviecca.dailydose.ui.theme.ElectricCyan
import com.emilianoviecca.dailydose.ui.theme.GridLine
import com.emilianoviecca.dailydose.ui.theme.PureIce
import com.emilianoviecca.dailydose.ui.theme.SlateNavy
import com.emilianoviecca.dailydose.ui.theme.SteelBlue
import com.emilianoviecca.dailydose.ui.theme.VoltLime
import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.roundToInt

data class ChartPoint(val date: LocalDate, val value: Double)

/**
 * Line chart stile tracker atletico: curva morbida ciano 3px, area sfumata,
 * griglia orizzontale tratteggiata, punto attivo con glow e tooltip al tocco.
 */
@Composable
fun LineChart(
    points: List<ChartPoint>,
    modifier: Modifier = Modifier,
    height: androidx.compose.ui.unit.Dp = 200.dp,
    format: (Double) -> String = { DD_format(it) },
    targetLine: Double? = null,
    showAxisLabels: Boolean = true,
    highlightBest: ChartPoint? = null,
) {
    if (points.isEmpty()) return
    var selected by remember(points) { mutableStateOf<Int?>(points.lastIndex) }
    val sorted = points
    val minV0 = (sorted.minOf { it.value }).let { if (targetLine != null) minOf(it, targetLine) else it }
    val maxV0 = (sorted.maxOf { it.value }).let { if (targetLine != null) maxOf(it, targetLine) else it }
    val pad = ((maxV0 - minV0) * 0.15).takeIf { it > 0 } ?: (abs(maxV0) * 0.05 + 1)
    val minV = minV0 - pad
    val maxV = maxV0 + pad
    val density = LocalDensity.current
    val desc = "Grafico con ${points.size} valori, dal ${points.first().date.it()} al ${points.last().date.it()}. " +
        "Minimo ${format(sorted.minOf { it.value })}, massimo ${format(sorted.maxOf { it.value })}, ultimo ${format(points.last().value)}"

    Column(modifier.semantics { contentDescription = desc }) {
        BoxWithConstraints(Modifier.fillMaxWidth().height(height)) {
            val wPx = with(density) { maxWidth.toPx() }
            val hPx = with(density) { maxHeight.toPx() }
            val leftPad = 0f
            val topPad = with(density) { 12.dp.toPx() }
            val bottomPad = with(density) { 8.dp.toPx() }
            fun x(i: Int) = if (points.size == 1) wPx / 2 else leftPad + i * (wPx - leftPad - 12f) / (points.size - 1) + 6f
            fun y(v: Double) = (topPad + (1 - (v - minV) / (maxV - minV)) * (hPx - topPad - bottomPad)).toFloat()

            Canvas(
                Modifier.fillMaxWidth().height(height)
                    .pointerInput(points) {
                        detectTapGestures { o ->
                            selected = (0 until points.size).minByOrNull { abs(x(it) - o.x) }
                        }
                    }
                    .pointerInput(points) {
                        detectHorizontalDragGestures { change, _ ->
                            selected = (0 until points.size).minByOrNull { abs(x(it) - change.position.x) }
                        }
                    }
            ) {
                // griglia orizzontale tratteggiata
                val dash = PathEffect.dashPathEffect(floatArrayOf(8f, 8f))
                for (g in 0..3) {
                    val gy = topPad + g * (size.height - topPad - bottomPad) / 3
                    drawLine(GridLine, Offset(0f, gy), Offset(size.width, gy), strokeWidth = 1.5f, pathEffect = dash)
                }
                targetLine?.let { t ->
                    val ty = y(t)
                    drawLine(VoltLime.copy(alpha = 0.7f), Offset(0f, ty), Offset(size.width, ty), strokeWidth = 2f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f)))
                }
                val pts = points.mapIndexed { i, p -> Offset(x(i), y(p.value)) }
                val line = Path().apply {
                    moveTo(pts[0].x, pts[0].y)
                    for (i in 1 until pts.size) {
                        val p0 = pts[i - 1]; val p1 = pts[i]
                        val cx = (p0.x + p1.x) / 2
                        cubicTo(cx, p0.y, cx, p1.y, p1.x, p1.y)
                    }
                }
                if (pts.size > 1) {
                    val area = Path().apply {
                        addPath(line)
                        lineTo(pts.last().x, size.height)
                        lineTo(pts.first().x, size.height)
                        close()
                    }
                    drawPath(area, Brush.verticalGradient(listOf(ElectricCyan.copy(alpha = 0.25f), Color.Transparent)))
                    drawPath(line, ElectricCyan, style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round))
                }
                highlightBest?.let { b ->
                    val i = points.indexOf(b)
                    if (i >= 0) {
                        drawCircle(VoltLime.copy(alpha = 0.25f), 10.dp.toPx(), pts[i])
                        drawCircle(VoltLime, 4.dp.toPx(), pts[i])
                    }
                }
                if (pts.size <= 40) pts.forEach { drawCircle(ElectricCyan, 2.5.dp.toPx(), it) }
                selected?.let { s ->
                    val p = pts[s]
                    drawLine(ElectricCyan.copy(alpha = 0.35f), Offset(p.x, topPad), Offset(p.x, size.height), strokeWidth = 1.5f)
                    drawCircle(ElectricCyan.copy(alpha = 0.18f), 14.dp.toPx(), p)
                    drawCircle(ElectricCyan.copy(alpha = 0.35f), 9.dp.toPx(), p)
                    drawCircle(PureIce, 5.dp.toPx(), p)
                    drawCircle(ElectricCyan, 3.dp.toPx(), p)
                }
            }
            // tooltip flottante
            selected?.let { s ->
                val p = points[s]
                val tipW = with(density) { 120.dp.toPx() }
                val tx = (x(s) - tipW / 2).coerceIn(0f, wPx - tipW)
                val ty = (y(p.value) - with(density) { 58.dp.toPx() }).coerceAtLeast(0f)
                Column(
                    Modifier.offset { IntOffset(tx.roundToInt(), ty.roundToInt()) }
                        .size(width = 120.dp, height = 44.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(SteelBlue)
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(format(p.value), style = DD.number.copy(fontSize = 15.sp))
                    Text(p.date.format(itDate), style = DD.caption.copy(fontSize = 11.sp))
                }
            }
        }
        if (showAxisLabels) {
            Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(points.first().date.format(itDayMonth), style = DD.caption.copy(fontSize = 11.sp))
                if (points.size > 2) Text(points[points.size / 2].date.format(itDayMonth), style = DD.caption.copy(fontSize = 11.sp))
                Text(points.last().date.format(itDayMonth), style = DD.caption.copy(fontSize = 11.sp))
            }
        }
    }
}

@Suppress("FunctionName")
fun DD_format(v: Double): String = com.emilianoviecca.dailydose.data.Sports.formatNumber(v, 1)

/** Anello di progresso stile Apple Fitness con gradiente ciano → blu. */
@Composable
fun ProgressRing(
    progress: Float,
    modifier: Modifier = Modifier,
    size: androidx.compose.ui.unit.Dp = 64.dp,
    stroke: androidx.compose.ui.unit.Dp = 7.dp,
    complete: Boolean = false,
    center: @Composable () -> Unit = {},
) {
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(size)) {
            val sw = stroke.toPx()
            val arcSize = Size(this.size.width - sw, this.size.height - sw)
            val tl = Offset(sw / 2, sw / 2)
            drawArc(SteelBlue, -90f, 360f, false, tl, arcSize, style = Stroke(sw))
            val brush = if (complete) Brush.sweepGradient(listOf(VoltLime, ElectricCyan, VoltLime))
            else Brush.sweepGradient(listOf(DeepAzure, ElectricCyan, DeepAzure))
            if (progress > 0f) drawArc(brush, -90f, 360f * progress.coerceIn(0f, 1f), false, tl, arcSize, style = Stroke(sw, cap = StrokeCap.Round))
        }
        center()
    }
}

/** Heatmap della costanza: blocchi arrotondati, una riga per settimana. */
@Composable
fun AdherenceHeatmap(days: List<DayAdherence>, modifier: Modifier = Modifier) {
    val desc = run {
        val withDoses = days.filter { it.total > 0 }
        val perfect = withDoses.count { it.taken == it.total }
        "Costanza: $perfect giorni completi su ${withDoses.size} giorni con dosi previste"
    }
    Column(modifier.semantics { contentDescription = desc }) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("L", "M", "M", "G", "V", "S", "D").forEach {
                Text(it, style = DD.caption.copy(fontSize = 11.sp), modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            }
        }
        Spacer(Modifier.height(4.dp))
        // allinea al lunedì
        val first = days.firstOrNull()?.date ?: return@Column
        val lead = first.dayOfWeek.value - 1
        val cells: List<DayAdherence?> = List(lead) { null } + days
        cells.chunked(7).forEach { week ->
            Row(Modifier.fillMaxWidth().padding(bottom = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                for (i in 0 until 7) {
                    val d = week.getOrNull(i)
                    val color = when {
                        d == null -> Color.Transparent
                        d.date.isAfter(LocalDate.now()) -> SlateNavy
                        d.total == 0 -> SteelBlue.copy(alpha = 0.5f)
                        d.taken == d.total -> ElectricCyan
                        d.date == LocalDate.now() && d.taken + d.skipped < d.total -> if (d.taken > 0) DeepAzure else SteelBlue
                        d.taken > 0 -> DeepAzure
                        else -> CoralPulse.copy(alpha = 0.75f)
                    }
                    Canvas(Modifier.weight(1f).aspectRatio(1f)) {
                        drawRoundRect(color, cornerRadius = CornerRadius(6.dp.toPx()))
                        if (d != null && d.date == LocalDate.now()) {
                            drawRoundRect(PureIce, cornerRadius = CornerRadius(6.dp.toPx()), style = Stroke(1.5.dp.toPx()))
                        }
                    }
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Legend(ElectricCyan, "Tutte prese"); Legend(DeepAzure, "Parziale"); Legend(CoralPulse.copy(alpha = 0.75f), "Saltate")
        }
    }
}

@Composable
private fun Legend(c: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(10.dp).clip(RoundedCornerShape(3.dp)).background(c))
        Spacer(Modifier.size(4.dp))
        Text(label, style = DD.caption.copy(fontSize = 11.sp))
    }
}

/**
 * Righello orizzontale scorrevole: scatti da [step] con feedback aptico.
 * Valore centrato sotto l'indicatore ciano.
 */
@Composable
fun RulerPicker(
    value: Double,
    onValueChange: (Double) -> Unit,
    modifier: Modifier = Modifier,
    min: Double = 30.0,
    max: Double = 250.0,
    step: Double = 0.1,
) {
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val tickSpacing = with(density) { 10.dp.toPx() }
    var accum by remember { mutableFloatStateOf(0f) }
    var current by remember { mutableStateOf(value) }
    LaunchedEffect(value) { current = value }
    val onChange by rememberUpdatedState(onValueChange)
    Box(
        modifier.fillMaxWidth().height(72.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(SlateNavy)
            .pointerInput(Unit) {
                detectHorizontalDragGestures(onDragEnd = { accum = 0f }) { change, dx ->
                    change.consume()
                    accum -= dx
                    val steps = (accum / tickSpacing).toInt()
                    if (steps != 0) {
                        accum -= steps * tickSpacing
                        val nv = ((current + steps * step).coerceIn(min, max) * 10).roundToInt() / 10.0
                        if (nv != current) {
                            current = nv
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onChange(nv)
                        }
                    }
                }
            }
    ) {
        Canvas(Modifier.fillMaxWidth().height(72.dp)) {
            val cx = size.width / 2
            val centerTick = (current / step).roundToInt()
            val half = (size.width / 2 / tickSpacing).toInt() + 1
            for (k in -half..half) {
                val tickIndex = centerTick + k
                val v = tickIndex * step
                if (v < min - 1e-6 || v > max + 1e-6) continue
                val xx = cx + k * tickSpacing
                val major = tickIndex % 10 == 0
                val mid = tickIndex % 5 == 0
                val h = when { major -> 30.dp.toPx(); mid -> 20.dp.toPx(); else -> 12.dp.toPx() }
                val alpha = 1f - (abs(k).toFloat() / half).coerceIn(0f, 1f) * 0.8f
                drawLine(CoolMist.copy(alpha = alpha), Offset(xx, 8.dp.toPx()), Offset(xx, 8.dp.toPx() + h), strokeWidth = if (major) 2.5f else 1.5f)
            }
            drawLine(ElectricCyan, Offset(cx, 2.dp.toPx()), Offset(cx, 48.dp.toPx()), strokeWidth = 4.dp.toPx(), cap = StrokeCap.Round)
        }
        Text(
            "← trascina →", style = DD.caption.copy(fontSize = 11.sp, fontWeight = FontWeight.Medium),
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 4.dp)
        )
    }
}
