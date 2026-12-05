package id.sinau.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.text.HtmlCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.sinau.data.Course
import id.sinau.data.Task
import id.sinau.data.etholFileUrl
import id.sinau.data.fileNameOf
import java.time.ZonedDateTime
import kotlin.math.roundToInt

enum class TaskFilter(val label: String) { Belum("Belum"), Terkumpul("Terkumpul"), Dinilai("Dinilai") }

private const val DAY_MS = 86_400_000L

@Composable
fun TugasScreen(vm: AppViewModel, nav: Nav) {
    val d by vm.data.collectAsStateWithLifecycle()
    val now by vm.now.collectAsStateWithLifecycle()
    var filter by rememberSaveable { mutableStateOf(TaskFilter.Belum) }
    val groups = remember(d, now) {
        val nowMs = now.toInstant().toEpochMilli()
        mapOf(
            TaskFilter.Belum to d.tasks
                .filter { it.submittedAt == null && it.grade == null && (it.deadline ?: Long.MAX_VALUE) > nowMs - 30 * DAY_MS }
                .sortedWith(compareBy<Task> { (it.deadline ?: Long.MAX_VALUE) < nowMs }.thenBy { it.deadline ?: Long.MAX_VALUE }),
            TaskFilter.Terkumpul to d.tasks.filter { it.submittedAt != null && it.grade == null }.sortedByDescending { it.submittedAt ?: 0L },
            TaskFilter.Dinilai to d.tasks.filter { it.grade != null }.sortedByDescending { it.deadline ?: 0L },
        )
    }
    val list = groups[filter].orEmpty()

    LazyColumn(
        modifier = Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { ScreenTitle("Tugas", "${groups[TaskFilter.Belum].orEmpty().size} belum dikumpulkan") }
        item {
            Segmented(TaskFilter.entries.map { it to "${it.label} ${groups[it].orEmpty().size}" }, filter, fill = true) { filter = it }
        }
        if (list.isEmpty()) {
            item {
                EmptyNote(
                    when (filter) {
                        TaskFilter.Belum -> "Tidak ada tugas yang menunggu."
                        TaskFilter.Terkumpul -> "Belum ada tugas terkumpul yang menunggu nilai."
                        TaskFilter.Dinilai -> "Belum ada tugas yang dinilai."
                    }
                )
            }
        } else {
            item {
                ListCard {
                    list.forEachIndexed { i, t ->
                        if (i > 0) RowDivider()
                        TaskListRow(t, d.byId[t.courseId], now) { nav.task(t.id) }
                    }
                }
            }
        }
    }
}

@Composable
fun TaskListRow(t: Task, course: Course?, now: ZonedDateTime, onClick: () -> Unit) {
    val nowMs = now.toInstant().toEpochMilli()
    ListRow(t.title, course?.nama, onClick = onClick, trailing = {
        val g = t.grade
        val dl = t.deadline
        when {
            g != null -> StatusChip("Nilai ${g.roundToInt()}", Tone.Blue)
            t.submittedAt != null -> StatusChip("Terkumpul", Tone.Green)
            dl == null -> {}
            dl < nowMs -> StatusChip("Terlewat", Tone.Pink)
            dl - nowMs < 3 * DAY_MS -> StatusChip(shortLeft(now, at(dl)), Tone.Pink)
            else -> StatusChip(dateLabel(at(dl).toLocalDate()), Tone.Neutral)
        }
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
    val desc = remember(t.description) {
        t.description?.let { HtmlCompat.fromHtml(it, HtmlCompat.FROM_HTML_MODE_COMPACT).toString().trim() }.orEmpty()
    }
    val files = remember(t.fileUrls) { t.fileUrls.lines().filter { it.isNotBlank() }.map(::etholFileUrl) }
    val nowMs = now.toInstant().toEpochMilli()
    val webUrl = "https://ethol.pens.ac.id/mahasiswa/matakuliah/${t.courseId}/tugas"

    LazyColumn(
        modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { CircleIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Kembali", nav.pop) }
        item {
            Column {
                Text(
                    c?.nama.orEmpty(), style = MaterialTheme.typography.labelLarge, color = Tok.Blue,
                    modifier = Modifier.clickable { nav.course(t.courseId, CourseTab.Tugas) },
                )
                Spacer(Modifier.height(4.dp))
                Text(t.title, style = MaterialTheme.typography.headlineSmall)
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val dl = t.deadline
                    when {
                        t.grade != null -> StatusChip("Dinilai", Tone.Blue)
                        t.submittedAt != null -> StatusChip("Terkumpul", Tone.Green)
                        dl != null && dl < nowMs -> StatusChip("Terlewat", Tone.Pink)
                        else -> StatusChip("Belum dikumpulkan", Tone.Pink)
                    }
                    Spacer(Modifier.width(8.dp))
                    if (dl != null) {
                        Text("Deadline ${whenText(at(dl), now)}", style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2)
                    }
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
            item { SectionTitle("Lampiran dosen") }
            item {
                ListCard {
                    files.forEachIndexed { i, url ->
                        if (i > 0) RowDivider()
                        FileRow(fileNameOf(url), null, url, "tugas/${t.id}", vm, nav)
                    }
                }
            }
        }
        item { SectionTitle("Kirimanmu") }
        item {
            val sub = t.submittedAt
            if (sub != null) {
                FlatCard(color = Tok.GreenSoft) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.CheckCircle, null, tint = Tok.Green)
                        Spacer(Modifier.width(8.dp))
                        Text("Terkumpul ${whenText(at(sub), now)}", style = MaterialTheme.typography.titleMedium, color = Tok.GreenInk)
                    }
                    t.submissionFile?.let { f ->
                        Spacer(Modifier.height(4.dp))
                        Text(fileNameOf(etholFileUrl(f)), style = MaterialTheme.typography.bodyMedium, color = Tok.GreenInk)
                    }
                }
            } else {
                EmptyNote("Belum ada kiriman.")
            }
        }
        if (t.grade != null || t.lecturerNote != null) {
            item {
                FlatCard(color = Tok.BlueSoft) {
                    t.grade?.let { Text("Nilai ${it.roundToInt()}", style = MaterialTheme.typography.headlineSmall, color = Tok.BlueInk) }
                    t.lecturerNote?.let {
                        Spacer(Modifier.height(4.dp))
                        Text(it, style = MaterialTheme.typography.bodyLarge, color = Tok.BlueInk)
                    }
                }
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                PillButton(
                    if (t.submittedAt != null) "Ganti kiriman di ETHOL" else "Kumpulkan di ETHOL",
                    onClick = { openUrl(ctx, webUrl) }, icon = Icons.Rounded.Upload,
                )
                PillButton("Catatan untuk tugas ini", onClick = { nav.editor(null, t.courseId) }, icon = Icons.Rounded.Edit, primary = false)
                Text(
                    "Kumpul langsung dari app menyusul setelah HAR kumpul tugas tersedia.",
                    style = MaterialTheme.typography.labelMedium, color = Tok.Ink3,
                )
            }
        }
    }
}
