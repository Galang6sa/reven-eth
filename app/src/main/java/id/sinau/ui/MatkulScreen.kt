package id.sinau.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.sinau.data.Materi
import id.sinau.data.Session
import id.sinau.data.Task
import kotlin.math.roundToInt

enum class CourseTab(val label: String) {
    Ringkasan("Ringkasan"), Materi("Materi"), Tugas("Tugas"), Presensi("Presensi"), Catatan("Catatan")
}

private const val DAY_MS = 86_400_000L

/**
 * Materi dikelompokkan per pertemuan: tanggal unggah dicocokkan dengan tanggal sesi presensi matkul itu.
 * Tanpa data sesi → per pekan. Tanpa tanggal sama sekali → satu daftar.
 */
private fun groupMateri(files: List<Materi>, sessions: List<Session>): List<Pair<String, List<Materi>>> {
    if (files.none { it.date != null }) return listOf("" to files)
    val times = sessions.map { it.time }.sorted()
    return files.sortedByDescending { it.date ?: 0L }.groupBy { m ->
        val dt = m.date
        if (dt == null) {
            "Tanpa tanggal"
        } else {
            val day = at(dt).toLocalDate()
            val n = times.count { it <= dt + DAY_MS / 2 }
            if (times.isNotEmpty() && n > 0) "Pertemuan $n" else {
                val monday = day.minusDays((day.dayOfWeek.value - 1).toLong())
                "Pekan ${dateLabel(monday)}"
            }
        }
    }.toList()
}

@Composable
fun CourseScreen(vm: AppViewModel, nav: Nav, courseId: Int, initial: CourseTab) {
    val ctx = LocalContext.current
    val d by vm.data.collectAsStateWithLifecycle()
    val now by vm.now.collectAsStateWithLifecycle()
    val notes by vm.notes.collectAsStateWithLifecycle()
    val materi by vm.materi.collectAsStateWithLifecycle()
    val syncing by vm.syncing.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableStateOf(initial) }
    var styling by remember { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var contact by remember { mutableStateOf<Pair<String?, String?>>(null to null) }
    val c = d.byId[courseId]
    LaunchedEffect(courseId, c != null) {
        if (c != null) contact = runCatching { vm.contact(c) }.getOrDefault(null to null)
    }
    if (c == null) {
        Column(Modifier.fillMaxSize().statusBarsPadding().padding(16.dp)) {
            CircleIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Kembali", nav.pop)
            Spacer(Modifier.height(12.dp))
            EmptyNote("Mata kuliah tidak ditemukan.")
        }
        return
    }
    val sessions = d.sessionsByCourse[courseId].orEmpty()
    // Warna hero = warna folder matkul (bisa diatur); status kehadiran ada di tab Ringkasan & Presensi.
    val hero = CourseStyle.color(c).color
    val tasks = remember(d) { d.tasks.filter { it.courseId == courseId }.sortedByDescending { it.deadline ?: 0L } }
    val files = remember(materi) { materi.filter { it.courseId == courseId } }
    val courseNotes = remember(notes) { notes.filter { it.courseId == courseId } }
    val nowMs = now.toInstant().toEpochMilli()
    val pending = remember(d, now) {
        tasks.filter { t ->
            val dl = t.deadline
            t.submittedAt == null && t.grade == null && dl != null && dl > nowMs - 7 * DAY_MS
        }.sortedBy { it.deadline }
    }
    val groups = remember(files, sessions, query) {
        groupMateri(if (query.isBlank()) files else files.filter { it.title.contains(query, ignoreCase = true) }, sessions)
    }
    val next = remember(d, now) { nextClassOf(courseId, d, now) }
    val info = listOfNotNull(
        c.kelas.ifBlank { null },
        next?.let { "${dayName(it.start.toLocalDate())} ${it.start.format(hm)}" + (it.slot.room?.let { r -> " · $r" } ?: "") },
    ).joinToString(" · ")

    LazyColumn(
        modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircleIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Kembali", nav.pop)
                Spacer(Modifier.weight(1f))
                val pinned = CourseStyle.pinned(c)
                CircleIconButton(
                    if (pinned) Icons.Rounded.PushPin else Icons.Outlined.PushPin,
                    if (pinned) "Lepas sematan" else "Sematkan folder",
                    { CourseStyle.setPinned(ctx, c, !pinned) },
                )
                Spacer(Modifier.width(8.dp))
                CircleIconButton(Icons.Rounded.Palette, "Atur tampilan folder", { styling = true })
            }
        }
        item {
            FlatCard(color = hero, padding = PaddingValues(22.dp)) {
                Box(Modifier.size(44.dp).clip(CircleShape).background(Tok.Card), contentAlignment = Alignment.Center) {
                    Icon(CourseStyle.icon(c).icon, null, tint = Tok.Ink, modifier = Modifier.size(24.dp))
                }
                Spacer(Modifier.height(12.dp))
                Text(c.nama, style = MaterialTheme.typography.headlineSmall)
                Spacer(Modifier.height(4.dp))
                Text(c.dosen, style = MaterialTheme.typography.bodyLarge)
                if (info.isNotBlank()) Text(info, style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2)
                Spacer(Modifier.height(16.dp))
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    contact.first?.let { email ->
                        PillButton("Email dosen", onClick = { openUrl(ctx, "mailto:$email") }, icon = Icons.Rounded.Email)
                    }
                    contact.second?.let { url ->
                        PillButton("Kelas virtual", onClick = { openUrl(ctx, url) }, icon = Icons.Rounded.Videocam, container = Tok.Card, content = Tok.Ink)
                    }
                    PillButton(
                        "ETHOL", onClick = { openUrl(ctx, "https://ethol.pens.ac.id/mahasiswa/matakuliah/$courseId") },
                        icon = Icons.Rounded.Language, container = Tok.Card, content = Tok.Ink,
                    )
                }
            }
        }
        item {
            PillButton(
                "Tanya AI soal matkul ini", icon = Icons.Rounded.AutoAwesome,
                container = Tok.Pink, content = Tok.Ink, modifier = Modifier.fillMaxWidth(),
                onClick = { nav.ai("Apa yang perlu aku perhatikan di matkul ${c.nama}? Cek tugas, kehadiran, dan materi terbarunya.") },
            )
        }
        item {
            Row(Modifier.horizontalScroll(rememberScrollState())) {
                Segmented(CourseTab.entries.map { it to it.label }, tab) { tab = it }
            }
        }
        when (tab) {
            CourseTab.Ringkasan -> overviewItems(
                vm, nav, c, d, now, next, sessions, pending, files, courseNotes,
                onTab = { tab = it },
                dosenEmail = contact.first,
            )
            CourseTab.Materi ->
                if (files.isEmpty()) {
                    item { MascotNote("Belum ada materi di matkul ini. Tarik ulang dari tab Materi.", Pose.Baca) }
                } else {
                    if (files.size > 6) item { SearchField(query, { query = it }, "Cari di materi ${c.nama}…") }
                    if (groups.all { it.second.isEmpty() }) item { EmptyNote("Tidak ada materi yang cocok.") }
                    groups.forEachIndexed { gi, (label, list) ->
                        if (list.isNotEmpty()) {
                            if (label.isNotBlank()) item(key = "g$label") { SectionTitle(label, list.size.toString()) }
                            item(key = "l$label") {
                                ListCard(Modifier.appear(gi)) {
                                    list.forEachIndexed { i, m ->
                                        if (i > 0) RowDivider()
                                        FileRow(m.title, m.date?.let { dateLabel(at(it).toLocalDate()) }, m.url, "materi/$courseId", vm, nav)
                                    }
                                }
                            }
                        }
                    }
                }
            CourseTab.Tugas -> {
                val graded = tasks.filter { it.grade != null }.sortedBy { it.deadline ?: 0L }.takeLast(8)
                if (graded.size >= 2) item { GradeChart(graded) }
                if (tasks.isEmpty()) item { MascotNote("Belum ada tugas di matkul ini.", Pose.Senang) }
                else item { TaskStack(tasks, d, now) { nav.task(it.id) } }
            }
            CourseTab.Presensi -> item { AttendanceDetail(sessions, syncing) { vm.refreshAttendance(courseId) } }
            CourseTab.Catatan -> {
                item { PillButton("Catatan baru", onClick = { nav.editor(null, courseId) }, icon = Icons.Rounded.Edit) }
                if (courseNotes.isEmpty()) item { MascotNote("Belum ada catatan. Catatan yang ditulis saat jam kuliah ini otomatis masuk ke sini.", Pose.Mikir) }
                else items(courseNotes, key = { it.id }) { n -> NoteCard(n, d, now) { nav.editor(n.id, null) } }
            }
        }
    }
    if (styling) CourseStyleDialog(c, folderStats(c, d, materi)) { styling = false }
}

@Composable
private fun AttendanceDetail(sessions: List<Session>, syncing: Boolean, onRefresh: () -> Unit) {
    val att = attendanceOf(sessions)
    val pct = att.pct
    val al = allowanceOf(att)
    Column {
        if (att.total > 0) {
            FlatCard(color = if (al.left <= 1) Tok.Pink else Tok.Green) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Blek(
                        when {
                            al.left < 0 -> Pose.Panik
                            al.left <= 1 -> Pose.Mikir
                            else -> Pose.Senang
                        },
                        60.dp,
                    )
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            if (al.left >= 0) "Sisa jatah absen: ${al.left}×" else "Lewat batas ${-al.left}×",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(allowanceText(al), style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2)
                        Text(
                            "Asumsi $PLANNED_MEETINGS pertemuan, wajib hadir $MIN_ATTENDANCE%.",
                            style = MaterialTheme.typography.labelMedium, color = Tok.Ink3,
                        )
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
        }
        FlatCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                RingChart(
                    (pct ?: 0) / 100f, if ((pct ?: 100) < MIN_ATTENDANCE) Tok.Pink else Tok.Green,
                    Tok.CardMuted, diameter = 92.dp, stroke = 12.dp,
                ) { Text(pct?.let { "$it%" } ?: "–", style = MaterialTheme.typography.titleMedium) }
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    Text("Kehadiran", style = MaterialTheme.typography.titleMedium)
                    Text(
                        if (att.total == 0) "Belum ada data. Tarik ulang di bawah." else "Hadir ${att.attended} dari ${att.total} sesi",
                        style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2,
                    )
                    val missed = att.total - att.attended
                    if (missed > 0) Text("$missed sesi tidak tercatat", style = MaterialTheme.typography.labelLarge, color = Tok.PinkInk)
                }
            }
            if (sessions.isNotEmpty()) {
                Spacer(Modifier.height(16.dp))
                sessions.chunked(7).forEachIndexed { row, chunk ->
                    Row(Modifier.padding(vertical = 3.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        chunk.forEachIndexed { i, s ->
                            Box(
                                Modifier.size(34.dp).clip(CircleShape).background(if (s.attended) Tok.Green else Tok.Pink),
                                contentAlignment = Alignment.Center,
                            ) { Text("${row * 7 + i + 1}", style = MaterialTheme.typography.labelLarge) }
                        }
                    }
                }
                val missedList = sessions.filter { !it.attended }
                if (missedList.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    missedList.forEach { s ->
                        val t = at(s.time)
                        Text(
                            "• ${dayName(t.toLocalDate())}, ${dateLabel(t.toLocalDate())} ${t.format(hm)}",
                            style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2,
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    listOf(Tok.Green to "Hadir", Tok.Pink to "Tidak tercatat").forEach { (color, label) ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(10.dp).clip(CircleShape).background(color))
                            Spacer(Modifier.width(4.dp))
                            Text(label, style = MaterialTheme.typography.labelMedium, color = Tok.Ink2)
                        }
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            PillButton(
                if (syncing) "Menarik…" else "Tarik ulang dari ETHOL", icon = Icons.Rounded.Refresh,
                container = Tok.Card, content = Tok.Ink, onClick = { if (!syncing) onRefresh() },
            )
        }
    }
}

@Composable
private fun GradeChart(graded: List<Task>) {
    FlatCard {
        Text("Nilai tugas", style = MaterialTheme.typography.titleMedium)
        Text(
            "rata-rata ${graded.mapNotNull { it.grade }.average().roundToInt()}",
            style = MaterialTheme.typography.labelMedium, color = Tok.Ink3,
        )
        Spacer(Modifier.height(12.dp))
        BarChart(
            values = graded.map { (it.grade ?: 0.0).toFloat() },
            labels = graded.indices.map { "T${it + 1}" },
            fill = Tok.Blue, highlight = graded.lastIndex, highlightFill = Tok.Pink,
            height = 110.dp, maxValue = 100f, valueText = { it.roundToInt().toString() },
        )
    }
}
