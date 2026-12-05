package id.sinau.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.text.HtmlCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.sinau.WIB
import id.sinau.data.Course
import id.sinau.data.Task
import id.sinau.data.etholFileUrl
import id.sinau.data.fileNameOf
import java.time.DayOfWeek
import java.time.ZonedDateTime
import java.time.temporal.TemporalAdjusters
import kotlin.math.roundToInt

enum class TaskFilter(val label: String) { Belum("Belum"), Terkumpul("Terkumpul"), Dinilai("Dinilai") }

private const val DAY_MS = 86_400_000L

/** Skala yang sama dengan heatmap: hijau aman/selesai, biru ≤3 hari, pink ≤24 jam atau terlewat. */
fun taskTone(t: Task, nowMs: Long): Tone {
    val dl = t.deadline
    return when {
        t.submittedAt != null || t.grade != null -> Tone.Green
        dl == null -> Tone.Neutral
        dl - nowMs < DAY_MS -> Tone.Pink
        dl - nowMs < 3 * DAY_MS -> Tone.Blue
        else -> Tone.Green
    }
}

fun taskWhen(t: Task, now: ZonedDateTime): String {
    val nowMs = now.toInstant().toEpochMilli()
    val sub = t.submittedAt
    val dl = t.deadline
    return when {
        sub != null -> "Dikumpulkan ${whenText(at(sub), now)}"
        dl == null -> "Tanpa deadline"
        dl < nowMs -> "Terlewat · ${whenText(at(dl), now)}"
        else -> "${whenText(at(dl), now)} · ${shortLeft(now, at(dl))} lagi"
    }
}

/** Daftar kartu tugas. */
@Composable
fun TaskStack(list: List<Task>, d: AppData, now: ZonedDateTime, onOpen: (Task) -> Unit) {
    val nowMs = now.toInstant().toEpochMilli()
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        list.forEach { t -> TaskCard(t, d, now, nowMs) { onOpen(t) } }
    }
}

/**
 * Kartu tugas: strip kiri = urgensi (pink mendesak, hijau selesai, netral masih lama),
 * ikon & warna folder matkul, label sisa waktu, jumlah lampiran, lingkaran centang (kosong = belum).
 */
@Composable
fun TaskCard(t: Task, d: AppData, now: ZonedDateTime, nowMs: Long, onClick: () -> Unit) {
    val course = d.byId[t.courseId]
    val dl = t.deadline
    val done = t.submittedAt != null || t.grade != null
    val left = dl?.let { it - nowMs }
    val urgent = !done && left != null && left < DAY_MS
    val soon = !done && left != null && left < 3 * DAY_MS
    val strip = when {
        done -> Tok.Green
        soon -> Tok.Pink
        else -> Tok.CardMuted
    }
    val files = remember(t.fileUrls) { t.fileUrls.lines().count { it.isNotBlank() } }
    FlatCard(color = if (urgent) Tok.PinkSoft else Tok.Surface, onClick = onClick, padding = PaddingValues(0.dp)) {
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
            Box(Modifier.width(6.dp).fillMaxHeight().background(strip))
            Column(Modifier.weight(1f).padding(start = 14.dp, end = 16.dp, top = 14.dp, bottom = 14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (course != null) {
                        Box(
                            Modifier.size(26.dp).clip(CircleShape).background(CourseStyle.color(course).color),
                            contentAlignment = Alignment.Center,
                        ) { Icon(CourseStyle.icon(course).icon, null, modifier = Modifier.size(15.dp)) }
                        Spacer(Modifier.width(8.dp))
                    }
                    Text(
                        course?.nama ?: "Mata kuliah", style = MaterialTheme.typography.labelMedium, color = Tok.Ink2,
                        maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(8.dp))
                    val g = t.grade
                    when {
                        g != null -> Tag("Nilai ${g.roundToInt()}", Tok.GreenSoft, Tok.GreenInk)
                        t.submittedAt != null -> Tag("Terkumpul", Tok.GreenSoft, Tok.GreenInk)
                        dl == null -> {}
                        left != null && left < 0 -> Tag("Terlewat", Tok.Pink, Tok.Ink)
                        soon -> Tag(shortLeft(now, at(dl)) + " lagi", Tok.Pink, Tok.Ink)
                        else -> Tag(shortLeft(now, at(dl)) + " lagi", Tok.CardMuted, Tok.Ink2)
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(t.title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Schedule, null, tint = Tok.Ink3, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(
                        taskWhen(t, now), style = MaterialTheme.typography.labelMedium, color = Tok.Ink2,
                        maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
                    )
                    if (files > 0) {
                        Icon(Icons.Rounded.AttachFile, "Lampiran", tint = Tok.Ink3, modifier = Modifier.size(14.dp))
                        Text("$files", style = MaterialTheme.typography.labelMedium, color = Tok.Ink3)
                        Spacer(Modifier.width(10.dp))
                    }
                    if (done) {
                        Box(Modifier.size(26.dp).clip(CircleShape).background(Tok.Ink), contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.Check, "Terkumpul", tint = Tok.OnInk, modifier = Modifier.size(16.dp))
                        }
                    } else {
                        Box(Modifier.size(26.dp).border(2.dp, Tok.Ink, CircleShape))
                    }
                }
            }
        }
    }
}

@Composable
fun TugasScreen(vm: AppViewModel, nav: Nav) {
    val d by vm.data.collectAsStateWithLifecycle()
    val now by vm.now.collectAsStateWithLifecycle()
    var filter by rememberSaveable { mutableStateOf(TaskFilter.Belum) }
    val nowMs = now.toInstant().toEpochMilli()
    val groups = remember(d, now) {
        mapOf(
            TaskFilter.Belum to d.tasks
                .filter { it.submittedAt == null && it.grade == null && (it.deadline ?: Long.MAX_VALUE) > nowMs - 30 * DAY_MS }
                .sortedWith(compareBy<Task> { (it.deadline ?: Long.MAX_VALUE) < nowMs }.thenBy { it.deadline ?: Long.MAX_VALUE }),
            TaskFilter.Terkumpul to d.tasks.filter { it.submittedAt != null && it.grade == null }.sortedByDescending { it.submittedAt ?: 0L },
            TaskFilter.Dinilai to d.tasks.filter { it.grade != null }.sortedByDescending { it.deadline ?: 0L },
        )
    }
    val week = remember(d, now) {
        val monday = now.toLocalDate().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val ws = monday.atStartOfDay(WIB).toInstant().toEpochMilli()
        val we = monday.plusDays(7).atStartOfDay(WIB).toInstant().toEpochMilli()
        d.tasks.filter { (it.deadline ?: -1L) in ws until we }
    }
    val list = groups[filter].orEmpty()

    LazyColumn(
        modifier = Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item { ScreenTitle("Tugas", "${groups[TaskFilter.Belum].orEmpty().size} belum dikumpulkan") }
        item { TodoCard(vm, nav, todoItems(d, now), max = null) }
        item {
            val done = week.count { it.submittedAt != null }
            FlatCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Target minggu ini", style = MaterialTheme.typography.titleMedium)
                        Text(
                            if (week.isEmpty()) "Tidak ada deadline minggu ini" else "$done dari ${week.size} tugas selesai",
                            style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2,
                        )
                    }
                    if (week.isNotEmpty()) Text("${done * 100 / week.size}%", style = MaterialTheme.typography.titleLarge)
                }
                Spacer(Modifier.height(12.dp))
                ProgressSegments(done, week.size, Tok.Green, Tok.CardMuted, height = 12.dp)
            }
        }
        item {
            Segmented(TaskFilter.entries.map { it to "${it.label} ${groups[it].orEmpty().size}" }, filter, fill = true) { filter = it }
        }
        if (filter == TaskFilter.Dinilai) {
            val graded = list.filter { it.grade != null }.sortedBy { it.deadline ?: 0L }.takeLast(8)
            if (graded.size >= 2) item { GradeCard(graded, d) }
        }
        item {
            when {
                list.isNotEmpty() -> TaskStack(list, d, now) { nav.task(it.id) }
                filter == TaskFilter.Belum -> CelebrateCard("Tidak ada tugas yang menunggu.")
                filter == TaskFilter.Terkumpul -> EmptyNote("Tidak ada kiriman yang menunggu nilai.")
                else -> EmptyNote("Belum ada tugas yang dinilai.")
            }
        }
    }
}

@Composable
private fun GradeCard(graded: List<Task>, d: AppData) {
    FlatCard {
        Text("Nilai terbaru", style = MaterialTheme.typography.titleMedium)
        Text(
            "rata-rata ${graded.mapNotNull { it.grade }.average().roundToInt()}",
            style = MaterialTheme.typography.labelMedium, color = Tok.Ink3,
        )
        Spacer(Modifier.height(14.dp))
        BarChart(
            values = graded.map { (it.grade ?: 0.0).toFloat() },
            labels = graded.map { initials(d.byId[it.courseId]?.nama ?: "-") },
            fill = Tok.Blue, highlight = graded.lastIndex, highlightFill = Tok.Pink,
            height = 110.dp, maxValue = 100f, valueText = { it.roundToInt().toString() },
        )
    }
}

/** Baris ringkas (dipakai di daftar padat). */
@Composable
fun TaskListRow(t: Task, course: Course?, now: ZonedDateTime, onClick: () -> Unit) {
    ListRow(t.title, course?.nama, onClick = onClick, trailing = {
        StatusChip(taskWhen(t, now).substringBefore(" · "), taskTone(t, now.toInstant().toEpochMilli()))
    })
}

@Composable
fun TaskDetailScreen(vm: AppViewModel, nav: Nav, taskId: Int) {
    val ctx = LocalContext.current
    val d by vm.data.collectAsStateWithLifecycle()
    val now by vm.now.collectAsStateWithLifecycle()
    val t = d.tasks.firstOrNull { it.id == taskId }
    if (t == null) {
        Column(Modifier.fillMaxSize().statusBarsPadding().padding(16.dp)) {
            CircleIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Kembali", nav.pop)
            Spacer(Modifier.height(12.dp))
            EmptyNote("Tugas tidak ditemukan.")
        }
        return
    }
    val c = d.byId[t.courseId]
    val nowMs = now.toInstant().toEpochMilli()
    val tone = taskTone(t, nowMs)
    val desc = remember(t.description) {
        t.description?.let { HtmlCompat.fromHtml(it, HtmlCompat.FROM_HTML_MODE_COMPACT).toString().trim() }.orEmpty()
    }
    val files = remember(t.fileUrls) { t.fileUrls.lines().filter { it.isNotBlank() }.map(::etholFileUrl) }
    val webUrl = "https://ethol.pens.ac.id/mahasiswa/matakuliah/${t.courseId}/tugas"

    LazyColumn(
        modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item { CircleIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Kembali", nav.pop) }
        item {
            FlatCard(color = tone.strong, padding = PaddingValues(22.dp)) {
                Text(
                    c?.nama.orEmpty(), style = MaterialTheme.typography.labelLarge, color = Tok.Ink2,
                    modifier = Modifier.clickable { nav.course(t.courseId, CourseTab.Tugas) },
                )
                Spacer(Modifier.height(6.dp))
                Text(t.title, style = MaterialTheme.typography.headlineSmall)
                Spacer(Modifier.height(16.dp))
                val dl = t.deadline
                val sub = t.submittedAt
                when {
                    sub != null -> Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.CheckCircle, null, tint = Tok.Ink, modifier = Modifier.size(28.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Terkumpul ${whenText(at(sub), now)}", style = MaterialTheme.typography.titleMedium)
                    }
                    dl != null && dl > nowMs -> {
                        // ≤ 3 hari: hitung mundur detik demi detik supaya terasa mendesak.
                        if (dl - nowMs < 3 * DAY_MS) LiveCountdown(dl, MaterialTheme.typography.displayLarge)
                        else Text("${shortLeft(now, at(dl))} lagi", style = MaterialTheme.typography.displayLarge)
                        Text("Deadline ${whenText(at(dl), now)}", style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2)
                    }
                    dl != null -> {
                        Text("Terlewat", style = MaterialTheme.typography.displayLarge)
                        Text("Deadline ${whenText(at(dl), now)}", style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2)
                    }
                    else -> Text("Tanpa deadline", style = MaterialTheme.typography.titleMedium)
                }
                t.grade?.let {
                    Spacer(Modifier.height(12.dp))
                    Tag("Nilai ${it.roundToInt()}", Tok.Ink, Tok.OnInk)
                }
            }
        }
        if (desc.isNotBlank()) {
            item {
                FlatCard {
                    Text("Instruksi", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(6.dp))
                    Text(desc, style = MaterialTheme.typography.bodyLarge, color = Tok.Ink2)
                }
            }
        }
        if (files.isNotEmpty()) {
            item { SectionTitle("Lampiran dosen", files.size.toString()) }
            item {
                ListCard {
                    files.forEachIndexed { i, url ->
                        if (i > 0) RowDivider()
                        FileRow(fileNameOf(url), null, url, "tugas/${t.id}", vm, nav)
                    }
                }
            }
        }
        t.submissionFile?.let { f ->
            item {
                FlatCard(color = Tok.GreenSoft) {
                    Text("Kirimanmu", style = MaterialTheme.typography.labelLarge, color = Tok.GreenInk)
                    Text(fileNameOf(etholFileUrl(f)), style = MaterialTheme.typography.bodyLarge)
                }
            }
        }
        t.lecturerNote?.let { note ->
            item {
                FlatCard(color = Tok.BlueSoft) {
                    Text("Catatan dosen", style = MaterialTheme.typography.labelLarge, color = Tok.BlueInk)
                    Spacer(Modifier.height(4.dp))
                    Text(note, style = MaterialTheme.typography.bodyLarge)
                }
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                PillButton(
                    if (t.submittedAt != null) "Ganti kiriman di ETHOL" else "Kumpulkan di ETHOL",
                    onClick = { openUrl(ctx, webUrl) }, icon = Icons.Rounded.Upload,
                    modifier = Modifier.fillMaxWidth(), large = true,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    PillButton(
                        "Tanya AI", icon = Icons.Rounded.AutoAwesome, container = Tok.Pink, content = Tok.Ink,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            nav.ai("Bantu aku mengerjakan tugas \"${t.title}\" (${c?.nama ?: "-"}). Jelaskan langkah-langkahnya dan susun jadwal pengerjaan sebelum deadline.")
                        },
                    )
                    PillButton(
                        "Catatan", icon = Icons.Rounded.Edit, primary = false,
                        modifier = Modifier.weight(1f), onClick = { nav.editor(null, t.courseId) },
                    )
                }
                Text(
                    "Kumpul langsung dari app menyusul setelah HAR kumpul tugas tersedia.",
                    style = MaterialTheme.typography.labelMedium, color = Tok.Ink3,
                )
            }
        }
    }
}
