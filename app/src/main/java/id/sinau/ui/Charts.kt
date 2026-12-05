package id.sinau.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.YearMonth

/** Bar dengan track membulat (gaya "Macronutrients"); warna per-bar opsional untuk tingkat beban. */
@Composable
fun BarChart(
    values: List<Float>,
    labels: List<String>,
    fill: Color,
    modifier: Modifier = Modifier,
    highlight: Int? = null,
    highlightFill: Color = Tok.Ink,
    track: Color = Tok.CardMuted,
    height: Dp = 120.dp,
    maxValue: Float? = null,
    valueText: (Float) -> String = { if (it == 0f) "" else it.toInt().toString() },
    colors: List<Color>? = null,
) {
    val max = (maxValue ?: values.maxOrNull() ?: 0f).coerceAtLeast(1f)
    val shape = RoundedCornerShape(16.dp)
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        values.forEachIndexed { i, v ->
            val hi = i == highlight
            val barColor = colors?.getOrNull(i) ?: if (hi) highlightFill else fill
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    valueText(v), style = MaterialTheme.typography.labelMedium,
                    color = if (hi) Tok.Ink else Tok.Ink3, fontWeight = if (hi) FontWeight.Bold else null,
                )
                Spacer(Modifier.height(4.dp))
                Box(
                    Modifier.fillMaxWidth().height(height).clip(shape).background(track),
                    contentAlignment = Alignment.BottomCenter,
                ) {
                    if (v > 0f) Box(
                        Modifier.fillMaxWidth().fillMaxHeight((v / max).coerceIn(0.08f, 1f))
                            .clip(shape).background(barColor)
                            .then(if (hi && colors != null) Modifier.border(2.dp, Tok.Ink, shape) else Modifier)
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    labels.getOrElse(i) { "" }, style = MaterialTheme.typography.labelMedium, maxLines = 1,
                    color = if (hi) Tok.Ink else Tok.Ink3, fontWeight = if (hi) FontWeight.Bold else null,
                )
            }
        }
    }
}

@Composable
fun RingChart(
    fraction: Float,
    fill: Color,
    track: Color,
    diameter: Dp = 88.dp,
    stroke: Dp = 10.dp,
    center: @Composable () -> Unit = {},
) {
    // Cincin terisi dari 0 saat pertama tampil, lalu bergeser halus kalau angkanya berubah.
    val entrance = rememberEntrance()
    val anim = remember { Animatable(if (entrance) 0f else fraction) }
    LaunchedEffect(fraction) {
        if (entrance) anim.animateTo(fraction, tween(900, easing = FastOutSlowInEasing)) else anim.snapTo(fraction)
    }
    Box(Modifier.size(diameter), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val sw = stroke.toPx()
            val topLeft = Offset(sw / 2, sw / 2)
            val arc = Size(size.width - sw, size.height - sw)
            drawArc(track, -90f, 360f, false, topLeft, arc, style = Stroke(sw))
            val sweep = 360f * anim.value.coerceIn(0f, 1f)
            if (sweep > 0f) drawArc(fill, -90f, sweep, false, topLeft, arc, style = Stroke(sw, cap = StrokeCap.Round))
        }
        center()
    }
}

@Composable
fun HBar(fraction: Float, fill: Color, track: Color, modifier: Modifier = Modifier, height: Dp = 12.dp) {
    val entrance = rememberEntrance()
    val anim = remember { Animatable(if (entrance) 0f else fraction) }
    LaunchedEffect(fraction) {
        if (entrance) anim.animateTo(fraction, tween(800, easing = FastOutSlowInEasing)) else anim.snapTo(fraction)
    }
    Box(modifier.fillMaxWidth().height(height).clip(CircleShape).background(track)) {
        val w = anim.value.coerceIn(0f, 1f)
        if (w > 0f) Box(Modifier.fillMaxHeight().fillMaxWidth(w).clip(CircleShape).background(fill))
    }
}

/** Progres bersegmen (Goal-Gradient): tiap segmen = satu tugas. */
@Composable
fun ProgressSegments(done: Int, total: Int, fill: Color, track: Color, modifier: Modifier = Modifier, height: Dp = 10.dp) {
    if (total <= 0 || total > 10) {
        HBar(if (total <= 0) 0f else done.toFloat() / total, fill, track, modifier, height)
        return
    }
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        repeat(total) { i ->
            Box(Modifier.weight(1f).height(height).clip(CircleShape).background(if (i < done) fill else track))
        }
    }
}

/** Skala beban yang sama di seluruh app: sepi → ringan (hijau) → sedang (biru) → padat (pink). */
fun loadColor(n: Int): Color = when {
    n <= 0 -> Tok.CardMuted
    n <= 2 -> Tok.Green
    n <= 4 -> Tok.Blue
    else -> Tok.Pink
}

@Composable
fun LoadLegend(extra: (@Composable () -> Unit)? = null) {
    Row(
        Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        listOf("Sepi" to 0, "Ringan" to 1, "Sedang" to 3, "Padat" to 5).forEach { (label, n) ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(10.dp).clip(CircleShape).background(loadColor(n)))
                Spacer(Modifier.width(4.dp))
                Text(label, style = MaterialTheme.typography.labelMedium, color = Tok.Ink2)
            }
        }
        extra?.invoke()
    }
}

/** Heatmap bulanan (ref "Activity"); titik hitam = ada deadline/ujian. */
@Composable
fun HeatmapCalendar(
    month: YearMonth,
    load: Map<LocalDate, Int>,
    marks: Set<LocalDate>,
    selected: LocalDate,
    today: LocalDate,
    onSelect: (LocalDate) -> Unit,
) {
    val offset = month.atDay(1).dayOfWeek.value - 1
    val cells: List<LocalDate?> = List(offset) { null } + (1..month.lengthOfMonth()).map { month.atDay(it) }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("Sen", "Sel", "Rab", "Kam", "Jum", "Sab", "Min").forEach {
                Text(
                    it, modifier = Modifier.weight(1f), style = MaterialTheme.typography.labelMedium,
                    color = Tok.Ink3, textAlign = TextAlign.Center,
                )
            }
        }
        cells.chunked(7).forEach { week ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                for (i in 0 until 7) {
                    val day = week.getOrNull(i)
                    Box(Modifier.weight(1f).aspectRatio(1f), contentAlignment = Alignment.Center) {
                        if (day != null) {
                            Box(
                                Modifier.fillMaxSize().clip(CircleShape).background(loadColor(load[day] ?: 0))
                                    .then(
                                        when {
                                            day == selected -> Modifier.border(2.dp, Tok.Ink, CircleShape)
                                            day == today -> Modifier.border(2.5.dp, Tok.PinkInk, CircleShape)
                                            else -> Modifier
                                        },
                                    )
                                    .clickable { onSelect(day) },
                                contentAlignment = Alignment.Center,
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        "${day.dayOfMonth}", style = MaterialTheme.typography.labelLarge, color = Tok.Ink,
                                        fontWeight = if (day == today) FontWeight.Bold else FontWeight.Normal,
                                    )
                                    if (day in marks) Box(Modifier.size(5.dp).clip(CircleShape).background(Tok.Ink))
                                }
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        LoadLegend {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(6.dp).clip(CircleShape).background(Tok.Ink))
                Spacer(Modifier.width(4.dp))
                Text("Deadline", style = MaterialTheme.typography.labelMedium, color = Tok.Ink2)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(10.dp).border(2.dp, Tok.PinkInk, CircleShape))
                Spacer(Modifier.width(4.dp))
                Text("Hari ini", style = MaterialTheme.typography.labelMedium, color = Tok.Ink2)
            }
        }
    }
}
