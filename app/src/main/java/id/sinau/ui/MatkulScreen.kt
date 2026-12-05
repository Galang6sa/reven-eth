package id.sinau.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.sinau.data.Course
import id.sinau.data.Session
import id.sinau.data.Task
import java.time.ZonedDateTime
import kotlin.math.roundToInt

@Composable
fun MatkulScreen(vm: AppViewModel, onOpen: (Int) -> Unit) {
    val d by vm.data.collectAsStateWithLifecycle()
    val now by vm.now.collectAsStateWithLifecycle()
    val syncing by vm.syncing.collectAsStateWithLifecycle()

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(Tok.Paper).statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item { ScreenTitle("Matkul", "${d.courses.size} mata kuliah semester ini") }
        item { AttendanceOverview(d, syncing) { vm.refresh(forceAttendance = true) } }
        items(d.courses, key = { it.id }) { c -> CourseCard(c, d, now) { onOpen(c.id) } }
    }
}

@Composable
private fun AttendanceOverview(d: AppData, syncing: Boolean, onRefresh: () -> Unit) {
    val all = attendanceOf(d.sessions)
    FlatCard(color = Tok.Mint) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            RingChart((all.pct ?: 0) / 100f, Tok.MintDeep, Tok.Card, diameter = 104.dp) {
                Text(all.pct?.let { "$it%" } ?: "–", style = MaterialTheme.typography.titleLarge)
            }
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text("Kehadiran semester", style = MaterialTheme.typography.titleMedium)
                Text(
                    if (all.total == 0) "Belum ada data presensi." else "Hadir ${all.attended} dari ${all.total} sesi",
                    style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2,
                )
                Spacer(Modifier.height(10.dp))
                PillButton(if (syncing) "Menarik data…" else "Perbarui", onClick = { if (!syncing) onRefresh() }, dark = false)
            }
        }
        if (all.total > 0) {
            Spacer(Modifier.height(16.dp))
            d.courses.forEach { c ->
                val a = attendanceOf(d.sessionsByCourse[c.id].orEmpty())
                if (a.total > 0) {
                    Row(Modifier.padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            c.nama, style = MaterialTheme.typography.labelMedium, maxLines = 1,
                            overflow = TextOverflow.Ellipsis, modifier = Modifier.width(118.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        HBar(a.attended.toFloat() / a.total, courseColor(c.colorIndex).deep, Tok.Card, Modifier.weight(1f))
                        Text(
                            "${a.pct}%", style = MaterialTheme.typography.labelLarge,
                            textAlign = TextAlign.End, modifier = Modifier.width(48.dp),
                        )
                    }
                }
            }
        }
    }
}

private fun initials(s: String) = s.split(" ")
    .filter { it.isNotBlank() && it.first().isLetter() }
    .take(2).joinToString("") { it.first().uppercase() }
    .ifBlank { "MK" }

@Composable
private fun CourseCard(c: Course, d: AppData, now: ZonedDateTime, onClick: () -> Unit) {
    val cc = courseColor(c.colorIndex)
    val next = nextClassOf(c.id, d, now)
    val nowMs = now.toInstant().toEpochMilli()
    val pending = d.tasks.count { it.courseId == c.id && it.submittedAt == null && (it.deadline ?: 0L) > nowMs }
    val a = attendanceOf(d.sessionsByCourse[c.id].orEmpty())
    FlatCard(color = cc.soft, onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(cc.deep),
                contentAlignment = Alignment.Center,
            ) { Text(initials(c.nama), style = MaterialTheme.typography.labelLarge) }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(c.nama, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(c.dosen, style = MaterialTheme.typography.bodyMedium, color = cc.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            next?.let {
                Tag(
                    "${dayName(it.start.toLocalDate(), short = true)} ${it.start.format(hm)}" +
                        (it.slot.room?.let { r -> " · $r" } ?: ""),
                    Tok.Card, cc.ink,
                )
            }
            if (pending > 0) Tag("$pending tugas aktif", Tok.Card, cc.ink)
            if (a.total > 0) Tag("Hadir ${a.attended}/${a.total}", Tok.Card, cc.ink)
        }
    }
}

@Composable
fun CourseDetailScreen(vm: AppViewModel, courseId: Int, onBack: () -> Unit, onNote: (Long?, Int?) -> Unit) {
    val ctx = LocalContext.current
    val d by vm.data.collectAsStateWithLifecycle()
    val now by vm.now.collectAsStateWithLifecycle()
    val notes by vm.notes.collectAsStateWithLifecycle()
    val c = d.byId[courseId]
    if (c == null) {
        Box(Modifier.fillMaxSize().background(Tok.Paper).statusBarsPadding().padding(16.dp)) {
            EmptyNote("Mata kuliah tidak ditemukan.")
        }
        return
    }
    val cc = courseColor(c.colorIndex)
    var contact by remember { mutableStateOf<Pair<String?, String?>>(null to null) }
    LaunchedEffect(courseId) { contact = runCatching { vm.contact(c) }.getOrDefault(null to null) }
    val sessions = d.sessionsByCourse[courseId].orEmpty()
    val att = attendanceOf(sessions)
    val tasks = d.tasks.filter { it.courseId == courseId }.sortedByDescending { it.deadline ?: 0L }
    val graded = tasks.filter { it.grade != null }.sortedBy { it.deadline ?: 0L }.takeLast(8)
    val courseNotes = notes.filter { it.courseId == courseId }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(Tok.Paper).statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 40.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item { CircleIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Kembali", onBack) }
        item {
            FlatCard(color = cc.deep) {
                Text(c.nama, style = MaterialTheme.typography.headlineSmall)
                Spacer(Modifier.height(4.dp))
                Text(c.dosen, style = MaterialTheme.typography.bodyLarge)
                Text(c.kelas, style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2)
                Spacer(Modifier.height(14.dp))
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    contact.first?.let { email ->
                        PillButton("Email dosen", onClick = { openUrl(ctx, "mailto:$email") }, icon = Icons.Rounded.Email)
                    }
                    contact.second?.let { url ->
                        PillButton("Kelas virtual", onClick = { openUrl(ctx, url) }, icon = Icons.Rounded.Videocam, dark = false)
                    }
                    PillButton(
                        "ETHOL", onClick = { openUrl(ctx, "https://ethol.pens.ac.id/mahasiswa/matakuliah/$courseId") },
                        icon = Icons.Rounded.Language, dark = false,
                    )
                }
            }
        }
        item { AttendanceDetail(sessions, att, cc) }
        item { SectionTitle("Tugas", tasks.size.takeIf { it > 0 }?.toString()) }
        if (graded.size >= 2) item { GradeChart(graded, cc) }
        if (tasks.isEmpty()) {
            item { EmptyNote("Belum ada tugas.") }
        } else {
            items(tasks, key = { it.id }) { t ->
                TaskRow(t, cc, now) { openUrl(ctx, "https://ethol.pens.ac.id/mahasiswa/matakuliah/$courseId/tugas") }
            }
        }
        item { SectionTitle("Catatan", courseNotes.size.takeIf { it > 0 }?.toString()) }
        item { PillButton("Catatan baru", onClick = { onNote(null, courseId) }, icon = Icons.Rounded.Edit) }
        items(courseNotes, key = { it.id }) { n -> NoteCard(n, d, now) { onNote(n.id, null) } }
    }
}

@Composable
private fun AttendanceDetail(sessions: List<Session>, att: Attendance, cc: CourseColor) {
    FlatCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            RingChart((att.pct ?: 0) / 100f, cc.deep, Tok.CardMuted, diameter = 92.dp) {
                Text(att.pct?.let { "$it%" } ?: "–", style = MaterialTheme.typography.titleMedium)
            }
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text("Kehadiran", style = MaterialTheme.typography.titleMedium)
                Text(
                    if (att.total == 0) "Belum ada data. Ketuk Perbarui di tab Matkul." else "Hadir ${att.attended} dari ${att.total} sesi",
                    style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2,
                )
                val missed = att.total - att.attended
                if (missed > 0) Text("$missed sesi tidak tercatat", style = MaterialTheme.typography.bodyMedium, color = Tok.Alert)
            }
        }
        if (sessions.isNotEmpty()) {
            Spacer(Modifier.height(14.dp))
            sessions.chunked(8).forEachIndexed { row, chunk ->
                Row(Modifier.padding(vertical = 3.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    chunk.forEachIndexed { i, s ->
                        Box(
                            Modifier.size(30.dp).clip(CircleShape).background(if (s.attended) Tok.MintDeep else Tok.BlushDeep),
                            contentAlignment = Alignment.Center,
                        ) { Text("${row * 8 + i + 1}", style = MaterialTheme.typography.labelMedium) }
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
                listOf(Tok.MintDeep to "Hadir", Tok.BlushDeep to "Tidak tercatat").forEach { (color, label) ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(10.dp).clip(CircleShape).background(color))
                        Spacer(Modifier.width(4.dp))
                        Text(label, style = MaterialTheme.typography.labelMedium, color = Tok.Ink2)
                    }
                }
            }
        }
    }
}

@Composable
private fun GradeChart(graded: List<Task>, cc: CourseColor) {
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
            fill = cc.deep, highlight = graded.lastIndex, highlightFill = Tok.LilacDeep,
            height = 100.dp, maxValue = 100f, valueText = { it.roundToInt().toString() },
        )
    }
}

@Composable
private fun TaskRow(t: Task, cc: CourseColor, now: ZonedDateTime, onClick: () -> Unit) {
    FlatCard(onClick = onClick, padding = PaddingValues(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (t.submittedAt != null) {
                Box(
                    Modifier.size(28.dp).clip(CircleShape).background(Tok.MintDeep),
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Rounded.Check, "Sudah dikumpulkan", tint = Tok.Ink, modifier = Modifier.size(16.dp)) }
            } else {
                Box(Modifier.size(28.dp).border(1.5.dp, cc.ink, CircleShape))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(t.title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                val info = when {
                    t.submittedAt != null -> "Dikumpulkan ${whenText(at(t.submittedAt), now)}"
                    t.deadline != null -> "Deadline ${whenText(at(t.deadline), now)}"
                    else -> "Tanpa deadline"
                }
                Text(info, style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2)
            }
            t.grade?.let { g ->
                Spacer(Modifier.width(8.dp))
                Tag("Nilai ${g.roundToInt()}", Tok.Butter, Tok.Ink)
            }
        }
    }
}
