package id.sinau.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Icon
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import kotlinx.coroutines.launch
import androidx.compose.material.icons.rounded.Share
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
    val examId: Int? = null,
)

fun entriesOn(date: LocalDate, d: AppData): List<AgendaEntry> {
    val classes = classesOn(date, d.slots, d.byId).map {
        AgendaEntry(
            it.start, it.end, Kind.Kuliah, Tone.Blue, it.course.nama,
            listOfNotNull(
                it.change?.let { ch -> if (ch.kind == "tambah") "kuliah tambahan" else "jadwal diubah" },
                it.slot.room, it.change?.note, it.course.dosen,
            ).joinToString(" · "), it.course.id, null,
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
            examId = e.id,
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
    var exporting by remember { mutableStateOf(false) }
    if (exporting) ExportDialog(d, selected) { exporting = false }

    LazyColumn(
        modifier = Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            ScreenTitle("Agenda", "${dayName(selected)}, ${dateLabel(selected)}") {
                CircleIconButton(Icons.Rounded.Share, "Ekspor jadwal", { exporting = true })
            }
        }
        id.sinau.data.Holidays.name(selected)?.let { h ->
            item {
                FlatCard(color = Tok.GreenSoft) {
                    Text(h, style = MaterialTheme.typography.titleMedium)
                    Text(
                        if (id.sinau.data.Holidays.off(selected) != null) "Libur: kuliah, alarm, dan mode senyap hari ini dilewati."
                        else "Cuti bersama: jadwal kuliah tetap ditampilkan (bisa diubah di Pengaturan).",
                        style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2,
                    )
                }
            }
        }
        // Perubahan jadwal 14 hari ke depan (dari pengumuman dosen / AI) + cara menambahkannya.
        item {
            val upcoming = d.changes.filter { ch ->
                val a = runCatching { LocalDate.parse(ch.newDate ?: ch.date) }.getOrNull()
                val b = runCatching { LocalDate.parse(ch.date) }.getOrNull()
                listOfNotNull(a, b).any { !it.isBefore(today) && it.isBefore(today.plusDays(15)) }
            }
            ScheduleChangesCard(upcoming, d, onDelete = { vm.deleteChange(it) }) {
                nav.ai("Ada perubahan jadwal kuliah. Aku tempel pengumumannya (atau kirim fotonya), tolong usulkan perubahan jadwal minggu itu.")
            }
        }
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
            item { MascotNote("Kosong. Waktu yang pas untuk nyicil tugas atau istirahat.", Pose.Tidur) }
        } else {
            itemsIndexed(entries) { i, e ->
                Box(Modifier.appear(i)) {
                    AgendaRow(e) {
                        when {
                            e.examId != null -> nav.exam(e.examId)
                            e.taskId != null -> nav.task(e.taskId)
                            e.courseId != null -> nav.course(e.courseId)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WeekStrip(selected: LocalDate, today: LocalDate, d: AppData, onSelect: (LocalDate) -> Unit) {
    val monday = selected.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    val loads = remember(d, monday) { (0..6).map { entriesOn(monday.plusDays(it.toLong()), d).size } }
    FlatCard(padding = PaddingValues(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CircleIconButton(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, "Minggu lalu", { onSelect(selected.minusWeeks(1)) }, bg = Tok.CardMuted)
            Text(
                "${dateLabel(monday)} – ${dateLabel(monday.plusDays(6))}",
                modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center,
            )
            CircleIconButton(Icons.AutoMirrored.Rounded.KeyboardArrowRight, "Minggu depan", { onSelect(selected.plusWeeks(1)) }, bg = Tok.CardMuted)
        }
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            for (i in 0..6) {
                val day = monday.plusDays(i.toLong())
                val sel = day == selected
                Column(
                    Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).clickable { onSelect(day) }.padding(vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        dayName(day, short = true), style = MaterialTheme.typography.labelMedium,
                        color = if (day == today) Tok.Ink else Tok.Ink3,
                        fontWeight = if (day == today) FontWeight.Bold else null,
                    )
                    Spacer(Modifier.height(6.dp))
                    Box(
                        Modifier.size(40.dp).clip(CircleShape).background(if (sel) Tok.Ink else loadColor(loads[i]))
                            // Hari ini: cincin pink (tetap terlihat walau hari lain yang dipilih).
                            .then(if (day == today && !sel) Modifier.border(2.5.dp, Tok.PinkInk, CircleShape) else Modifier),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("${day.dayOfMonth}", style = MaterialTheme.typography.labelLarge, color = if (sel) Tok.OnInk else Tok.Ink)
                    }
                    Spacer(Modifier.height(4.dp))
                    Box(Modifier.size(6.dp).clip(CircleShape).background(if (day == today) Tok.PinkInk else Color.Transparent))
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        LoadLegend()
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
            CircleIconButton(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, "Bulan lalu", { onMonth(month.minusMonths(1)) }, bg = Tok.CardMuted)
            Text(
                month.format(DateTimeFormatter.ofPattern("MMMM yyyy", idLocale)),
                modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center,
            )
            CircleIconButton(Icons.AutoMirrored.Rounded.KeyboardArrowRight, "Bulan depan", { onMonth(month.plusMonths(1)) }, bg = Tok.CardMuted)
        }
        Spacer(Modifier.height(12.dp))
        HeatmapCalendar(month, load, marks, selected, today, onSelect)
    }
}

/** Jam dan kegiatan disambung garis (Uniform Connectedness). */
@Composable
private fun AgendaRow(e: AgendaEntry, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
        Column(Modifier.width(56.dp).fillMaxHeight().padding(top = 16.dp)) {
            Text(e.start.format(hm), style = MaterialTheme.typography.labelLarge)
            e.end?.let { Text(it.format(hm), style = MaterialTheme.typography.labelMedium, color = Tok.Ink3) }
            Spacer(Modifier.height(6.dp))
            Box(Modifier.padding(start = 2.dp).width(2.dp).weight(1f).background(Tok.Line))
        }
        FlatCard(Modifier.weight(1f), color = e.tone.strong, onClick = onClick) {
            if (e.kind == Kind.Ujian) Tag(e.kind.label, Tok.Ink, Tok.OnInk) else Tag(e.kind.label, Tok.Card, Tok.Ink)
            Spacer(Modifier.height(8.dp))
            Text(e.title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (e.subtitle.isNotBlank()) {
                Text(e.subtitle, style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}


@Composable
private fun ScheduleChangesCard(
    list: List<id.sinau.data.ScheduleChange>,
    d: AppData,
    onDelete: (String) -> Unit,
    onAi: () -> Unit,
) {
    FlatCard(color = if (list.isEmpty()) Tok.Surface else Tok.BlueSoft) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Perubahan jadwal", style = MaterialTheme.typography.titleMedium)
                Text(
                    if (list.isEmpty()) "Dosen pindah/libur? Tempel pengumumannya ke AI." else "${list.size} perubahan berlaku",
                    style = MaterialTheme.typography.labelMedium, color = Tok.Ink3,
                )
            }
            PillButton("Ubah lewat AI", onClick = onAi, icon = Icons.Rounded.AutoAwesome, container = Tok.Pink, content = Tok.Ink)
        }
        list.forEach { ch ->
            Spacer(Modifier.height(8.dp))
            val name = d.byId[ch.courseId]?.nama ?: "Matkul"
            val day = { s: String -> runCatching { LocalDate.parse(s) }.getOrNull()?.let { "${dayName(it, short = true)} ${dateLabel(it)}" } ?: s }
            val text = when (ch.kind) {
                "batal" -> "$name ditiadakan · ${day(ch.date)}"
                "tambah" -> "$name tambahan · ${day(ch.date)} ${ch.newStart.orEmpty()}"
                else -> "$name: ${day(ch.date)} → ${day(ch.newDate ?: ch.date)} ${ch.newStart.orEmpty()}"
            } + (ch.room?.let { " · $it" } ?: "")
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                Box(Modifier.size(32.dp).clip(CircleShape).clickable { onDelete(ch.id) }, contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Close, "Hapus perubahan", tint = Tok.Ink3, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}


@Composable
private fun ExportDialog(d: AppData, day: LocalDate, onDismiss: () -> Unit) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    val monday = day.minusDays((day.dayOfWeek.value - 1).toLong())
    var busy by remember { mutableStateOf(false) }
    fun run(lock: Boolean, then: suspend (android.graphics.Bitmap) -> Unit) {
        if (busy) return
        busy = true
        scope.launch {
            val bmp = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { ScheduleExport.render(ctx, d, monday, lock) }
            runCatching { then(bmp) }
            busy = false
            onDismiss()
        }
    }
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Tok.Paper,
        title = { Text("Ekspor jadwal", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Minggu ${dateLabel(monday)} – ${dateLabel(monday.plusDays(6))}", style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2)
                PillButton("Gambar (PNG)", onClick = { run(false) { ScheduleExport.sharePng(ctx, it) } }, modifier = Modifier.fillMaxWidth(), primary = true)
                PillButton("PDF untuk dicetak", onClick = { run(false) { ScheduleExport.sharePdf(ctx, it) } }, modifier = Modifier.fillMaxWidth(),
                    container = Tok.Surface, content = Tok.Ink)
                PillButton("Jadikan wallpaper layar kunci", modifier = Modifier.fillMaxWidth(), container = Tok.Surface, content = Tok.Ink, onClick = {
                    run(true) { bmp ->
                        val ok = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { ScheduleExport.setLockWallpaper(ctx, bmp) }
                        android.widget.Toast.makeText(ctx, if (ok) "Wallpaper layar kunci dipasang." else "Gagal memasang wallpaper.", android.widget.Toast.LENGTH_SHORT).show()
                    }
                })
                if (busy) Text("Menyiapkan gambar…", style = MaterialTheme.typography.labelMedium, color = Tok.Ink3)
            }
        },
        confirmButton = { androidx.compose.material3.TextButton(onClick = onDismiss) { Text("Tutup", color = Tok.Ink) } },
    )
}
