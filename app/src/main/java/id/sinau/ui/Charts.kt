package id.sinau.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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

/** Bar chart vertikal: track pastel + isi membulat. */
@Composable
fun BarChart(
    values: List<Float>,
    labels: List<String>,
    fill: Color,
    modifier: Modifier = Modifier,
    highlight: Int? = null,
    highlightFill: Color = Tok.LilacDeep,
    track: Color = Tok.CardMuted,
    height: Dp = 120.dp,
    maxValue: Float? = null,
    valueText: (Float) -> String = { if (it == 0f) "" else it.toInt().toString() },
) {
    val max = (maxValue ?: values.maxOrNull() ?: 0f).coerceAtLeast(1f)
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        values.forEachIndexed { i, v ->
            val hi = i == highlight
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(valueText(v), style = MaterialTheme.typography.labelMedium, color = if (hi) Tok.Ink else Tok.Ink2)
                Spacer(Modifier.height(4.dp))
                Box(
                    Modifier.fillMaxWidth().height(height).clip(RoundedCornerShape(14.dp)).background(track),
                    contentAlignment = Alignment.BottomCenter,
                ) {
                    if (v > 0f) Box(
                        Modifier.fillMaxWidth().fillMaxHeight((v / max).coerceIn(0.08f, 1f))
                            .clip(RoundedCornerShape(14.dp)).background(if (hi) highlightFill else fill)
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
    diameter: Dp = 96.dp,
    stroke: Dp = 12.dp,
    center: @Composable () -> Unit = {},
) {
    Box(Modifier.size(diameter), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val sw = stroke.toPx()
            val topLeft = Offset(sw / 2, sw / 2)
            val arc = Size(size.width - sw, size.height - sw)
            drawArc(track, -90f, 360f, false, topLeft, arc, style = Stroke(sw))
            val sweep = 360f * fraction.coerceIn(0f, 1f)
            if (sweep > 0f) drawArc(fill, -90f, sweep, false, topLeft, arc, style = Stroke(sw, cap = StrokeCap.Round))
        }
        center()
    }
}

@Composable
fun HBar(fraction: Float, fill: Color, track: Color, modifier: Modifier = Modifier, height: Dp = 10.dp) {
    Box(modifier.fillMaxWidth().height(height).clip(CircleShape).background(track)) {
        Box(Modifier.fillMaxHeight().fillMaxWidth(fraction.coerceIn(0f, 1f)).clip(CircleShape).background(fill))
    }
}

fun loadColor(n: Int): Color = when {
    n <= 0 -> Tok.CardMuted
    n <= 2 -> Tok.Sky
    n <= 4 -> Tok.MintDeep
    else -> Tok.BlushDeep
}

/** Kalender heatmap ala referensi "Activity": warna = seberapa padat harinya. */
@Composable
fun HeatmapCalendar(
    month: YearMonth,
    load: Map<LocalDate, Int>,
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
                                    .then(if (day == selected) Modifier.border(2.dp, Tok.Ink, CircleShape) else Modifier)
                                    .clickable { onSelect(day) },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    "${day.dayOfMonth}", style = MaterialTheme.typography.labelLarge, color = Tok.Ink,
                                    fontWeight = if (day == today) FontWeight.Bold else FontWeight.Normal,
                                )
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(2.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            listOf("Sepi" to 0, "Ringan" to 1, "Sedang" to 3, "Padat" to 5).forEach { (label, n) ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(10.dp).clip(CircleShape).background(loadColor(n)))
                    Spacer(Modifier.width(4.dp))
                    Text(label, style = MaterialTheme.typography.labelMedium, color = Tok.Ink2)
                }
            }
        }
    }
}
