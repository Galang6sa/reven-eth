package id.sinau.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters

enum class AgendaMode { Week, Month }
enum class Kind(val label: String) { Kuliah("Kuliah"), Deadline("Deadline"), Terkumpul("Terkumpul"), Ujian("Ujian") }

data class AgendaEntry(
    val start: ZonedDateTime,
    val end: ZonedDateTime?,
    val kind: Kind,
    val tone: Tone,
    val title: String,
    val subtitle: String,
    val courseId: Int?,
    val taskId: Int?,
)

fun entriesOn(date: LocalDate, d: AppData): List<AgendaEntry> {
    val classes = classesOn(date, d.slots, d.byId).map {
        AgendaEntry(
            it.start, it.end, Kind.Kuliah, Tone.Blue, it.course.nama,
            listOfNotNull(it.slot.room, it.course.dosen).joinToString(" · "), it.course.id, null,
        )
    }
    val tasks = d.tasks.mapNotNull { t ->
        val dl = t.deadline?.let(::at) ?: return@mapNotNull null
        if (dl.toLocalDate() != date) return@mapNotNull null
        val done = t.submittedAt != null
        AgendaEntry(
            dl, null, if (done) Kind.Terkumpul else Kind.Deadline, if (done) Tone.Green else Tone.Pink,
            t.title, d.byId[t.courseId]?.nama.orEmpty(), t.courseId, t.id,
        )
    }
    val exams = d.exams.mapNotNull { e ->
        val st = e.start?.let(::at) ?: return@mapNotNull null
        if (st.toLocalDate() != date) return@mapNotNull null
        AgendaEntry(
            st, e.end?.let(::at), Kind.Ujian, Tone.Pink,
            (if (e.jenis == 2) "UAS " else "UTS ") + (d.byId[e.courseId]?.nama ?: ""), e.room.orEmpty(), e.courseId, null,
        )
    }
    return (classes + tasks + exams).sortedBy { it.start }
}

@Composable
fun AgendaScreen(vm: AppViewModel, nav: Nav) {
    val d by vm.data.collectAsStateWithLifecycle()
    val now by vm.now.collectAsStateWithLifecycle()
    val today = now.toLocalDate()
    var mode by rememberSaveable { mutableStateOf(AgendaMode.Week) }
    var selected by remember { mutableStateOf(today) }
    var month by remember { mutableStateOf(YearMonth.from(today)) }
    val entries = remember(d, selected) { entriesOn(selected, d) }

    LazyColumn(
        modifier = Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { ScreenTitle("Agenda", "${dayName(selected)}, ${dateLabel(selected)}") }
        item { Segmented(listOf(AgendaMode.Week to "Minggu", AgendaMode.Month to "Bulan"), mode) { mode = it } }
        item {
            when (mode) {
                AgendaMode.Week -> WeekStrip(selected, today, d) { selected = it; month = YearMonth.from(it) }
                AgendaMode.Month -> MonthCard(month, selected, today, d, onMonth = { month = it }) { selected = it }
            }
        }
        item {
            SectionTitle(
                if (selected == today) "Hari ini" else "${dayName(selected)}, ${dateLabel(selected)}",
                entries.size.takeIf { it > 0 }?.toString(),
            )
        }
        if (entries.isEmpty()) {
            item { EmptyNote("Kosong. Waktu yang pas untuk nyicil tugas atau istirahat.") }
        } else {
            items(entries) { e ->
                AgendaRow(e) {
                    when {
                        e.taskId != null -> nav.task(e.taskId)
                        e.courseId != null -> nav.course(e.courseId)
                    }
                }
            }
        }
    }
}

@Composable
private fun WeekStrip(selected: LocalDate, today: LocalDate, d: AppData, onSelect: (LocalDate) -> Unit) {
    val monday = selected.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    val busy = remember(d, monday) { (0..6).map { entriesOn(monday.plusDays(it.toLong()), d).isNotEmpty() } }
    FlatCard(padding = PaddingValues(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CircleIconButton(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, "Minggu lalu", { onSelect(selected.minusWeeks(1)) })
            Text(
                "${dateLabel(monday)} – ${dateLabel(monday.plusDays(6))}",
                modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center,
            )
            CircleIconButton(Icons.AutoMirrored.Rounded.KeyboardArrowRight, "Minggu depan", { onSelect(selected.plusWeeks(1)) })
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            for (i in 0..6) {
                val day = monday.plusDays(i.toLong())
                val sel = day == selected
                Column(
                    Modifier.weight(1f).clip(RoundedCornerShape(14.dp))
                        .background(if (sel) Tok.Blue else Color.Transparent)
                        .clickable { onSelect(day) }.padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(dayName(day, short = true), style = MaterialTheme.typography.labelMedium, color = if (sel) Color.White else Tok.Ink3)
                    Text(
                        "${day.dayOfMonth}", style = MaterialTheme.typography.titleMedium,
                        color = if (sel) Color.White else Tok.Ink,
                        fontWeight = if (day == today) FontWeight.Bold else FontWeight.Normal,
                    )
                    Spacer(Modifier.height(4.dp))
                    Box(
                        Modifier.size(5.dp).clip(CircleShape)
                            .background(if (!busy[i]) Color.Transparent else if (sel) Color.White else Tok.Blue)
                    )
                }
            }
        }
    }
}

@Composable
private fun MonthCard(
    month: YearMonth,
    selected: LocalDate,
    today: LocalDate,
    d: AppData,
    onMonth: (YearMonth) -> Unit,
    onSelect: (LocalDate) -> Unit,
) {
    val perDay = remember(d, month) {
        (1..month.lengthOfMonth()).associate { month.atDay(it) to entriesOn(month.atDay(it), d) }
    }
    val load = remember(perDay) { perDay.mapValues { it.value.size } }
    val marks = remember(perDay) {
        perDay.filterValues { list -> list.any { it.kind == Kind.Deadline || it.kind == Kind.Ujian } }.keys
    }
    FlatCard(padding = PaddingValues(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CircleIconButton(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, "Bulan lalu", { onMonth(month.minusMonths(1)) })
            Text(
                month.format(DateTimeFormatter.ofPattern("MMMM yyyy", idLocale)),
                modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center,
            )
            CircleIconButton(Icons.AutoMirrored.Rounded.KeyboardArrowRight, "Bulan depan", { onMonth(month.plusMonths(1)) })
        }
        Spacer(Modifier.height(12.dp))
        HeatmapCalendar(month, load, marks, selected, today, onSelect)
    }
}

@Composable
private fun AgendaRow(e: AgendaEntry, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        Column(Modifier.width(52.dp).padding(top = 14.dp)) {
            Text(e.start.format(hm), style = MaterialTheme.typography.labelLarge)
            e.end?.let { Text(it.format(hm), style = MaterialTheme.typography.labelMedium, color = Tok.Ink3) }
        }
        FlatCard(Modifier.weight(1f), onClick = onClick, padding = PaddingValues(0.dp)) {
            Row(Modifier.height(IntrinsicSize.Min)) {
                Box(Modifier.width(4.dp).fillMaxHeight().background(e.tone.strong))
                Column(Modifier.padding(14.dp)) {
                    StatusChip(e.kind.label, e.tone)
                    Spacer(Modifier.height(6.dp))
                    Text(e.title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    if (e.subtitle.isNotBlank()) {
                        Text(e.subtitle, style = MaterialTheme.typography.bodyMedium, color = Tok.Ink3, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}
