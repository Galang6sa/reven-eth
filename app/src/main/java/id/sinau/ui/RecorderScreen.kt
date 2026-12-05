package id.sinau.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.sinau.data.Recording
import id.sinau.data.Recordings
import id.sinau.system.RecordService
import id.sinau.system.TranscribeWorker
import java.io.File

private fun durText(ms: Long): String {
    val m = ms / 60_000
    return when {
        m < 1 -> "< 1 mnt"
        m < 60 -> "$m mnt"
        else -> "${m / 60} j ${m % 60} m"
    }
}

private fun clockText(ms: Long): String {
    val s = (ms / 1000).coerceAtLeast(0)
    return if (s >= 3600) "%d:%02d:%02d".format(s / 3600, (s % 3600) / 60, s % 60) else "%02d:%02d".format(s / 60, s % 60)
}

@Composable
fun RecorderScreen(vm: AppViewModel, nav: Nav, courseId: Int?) {
    val ctx = LocalContext.current
    val d by vm.data.collectAsStateWithLifecycle()
    val st by Recordings.state.collectAsStateWithLifecycle()
    val active by RecordService.active.collectAsStateWithLifecycle()
    val cfg by vm.aiConfig.collectAsStateWithLifecycle()
    var filter by rememberSaveable { mutableStateOf(courseId) }
    var removing by remember { mutableStateOf<Recording?>(null) }
    var openSummary by rememberSaveable { mutableStateOf<String?>(null) }
    val course = filter?.let { d.byId[it] }
    val list = st.items.filter { filter == null || it.courseId == filter }
    val rec = active?.let { a -> st.items.firstOrNull { it.id == a } }

    fun startRec() {
        val cid = filter ?: vm.currentCourseId()
        val c = cid?.let { d.byId[it] }
        val today = java.time.LocalDate.now(id.sinau.WIB)
        val title = (c?.nama ?: "Kuliah") + " · " + dayName(today, short = true) + " " + dateLabel(today)
        RecordService.start(ctx, cid, title)
    }
    val perms = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { res ->
        if (res[Manifest.permission.RECORD_AUDIO] == true) startRec()
        else vm.message.value = "Izin mikrofon diperlukan untuk merekam."
    }
    fun askAndStart() {
        val need = buildList {
            if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) add(Manifest.permission.RECORD_AUDIO)
            if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        if (need.isEmpty()) startRec() else perms.launch(need.toTypedArray())
    }

    removing?.let { r ->
        AlertDialog(
            onDismissRequest = { removing = null },
            containerColor = Tok.Paper,
            title = { Text("Hapus rekaman?", style = MaterialTheme.typography.titleLarge) },
            text = { Text("Audio, transkrip, dan ringkasan \"${r.title}\" dihapus dari HP. Catatan yang sudah disimpan tidak ikut terhapus.") },
            confirmButton = {
                TextButton(onClick = {
                    TranscribeWorker.cancel(ctx, r.id)
                    Recordings.delete(ctx, r.id)
                    removing = null
                }) { Text("Hapus", color = Tok.Ink) }
            },
            dismissButton = { TextButton(onClick = { removing = null }) { Text("Batal", color = Tok.Ink2) } },
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item { CircleIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Kembali", nav.pop) }
        item { ScreenTitle("Rekam kuliah", course?.nama ?: "Semua matkul") }
        if (d.courses.isNotEmpty() && rec == null) {
            item {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ChoiceChip("Semua", filter == null) { filter = null }
                    d.courses.forEach { c -> ChoiceChip(c.nama, filter == c.id) { filter = c.id } }
                }
            }
        }
        item {
            if (rec != null) {
                val nowMs = rememberTicker(1_000L)
                FlatCard(color = Tok.Pink, padding = PaddingValues(22.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Tag("● Merekam", Tok.Ink, Tok.OnInk)
                            Spacer(Modifier.height(8.dp))
                            Text(rec.title, style = MaterialTheme.typography.titleMedium)
                            Text(clockText(nowMs - rec.startedAt), style = MaterialTheme.typography.displaySmall)
                        }
                        Blek(Pose.Baca, 72.dp)
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "Boleh kunci layar. Rekaman tetap berjalan; berhenti lewat tombol ini atau notifikasi.",
                        style = MaterialTheme.typography.bodySmall, color = Tok.Ink2,
                    )
                    Spacer(Modifier.height(12.dp))
                    PillButton("Selesai merekam", icon = Icons.Rounded.Stop, onClick = { RecordService.stop(ctx) })
                }
            } else {
                FlatCard(color = Tok.Pink) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Rekam, lalu jadi ringkasan", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Setelah selesai, AI mentranskripsi rekaman dan menyusun catatan: poin penting, istilah, dan tugas yang disebut dosen.",
                                style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2,
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Blek(Pose.Normal, 72.dp)
                    }
                    Spacer(Modifier.height(12.dp))
                    PillButton("Mulai merekam", icon = Icons.Rounded.Mic, onClick = { askAndStart() })
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "Minta izin dosen dulu sebelum merekam. Transkripsi memakai kuota AI: kira-kira 1 permintaan per 5 menit rekaman + 1 untuk ringkasan.",
                        style = MaterialTheme.typography.labelMedium, color = Tok.Ink2,
                    )
                }
            }
        }
        if (list.none { it.id != rec?.id }) {
            item { MascotNote("Belum ada rekaman" + (course?.let { " untuk ${it.nama}" } ?: "") + ".", Pose.Tidur) }
        } else {
            item { SectionTitle("Rekaman", list.size.toString()) }
            items(list.filter { it.id != rec?.id }, key = { it.id }) { r ->
                RecordingCard(
                    r,
                    courseName = if (filter == null) r.courseId?.let { d.byId[it]?.nama } else null,
                    expanded = openSummary == r.id,
                    aiReady = cfg.ready,
                    onToggle = { openSummary = if (openSummary == r.id) null else r.id },
                    onTranscribe = { TranscribeWorker.enqueue(ctx, r.id) },
                    onSave = { vm.saveRecordingNote(r) },
                    onOpenNote = { r.noteId?.let { nav.editor(it, null) } },
                    onAsk = {
                        vm.askRecording(r)
                        nav.ai(null)
                    },
                    onShare = {
                        val text = buildString {
                            append(r.title).append("\n\n")
                            r.summary?.let { append(it).append("\n\n---\n\n") }
                            append(r.transcript)
                        }.take(90_000)
                        val i = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
                        runCatching { ctx.startActivity(Intent.createChooser(i, "Bagikan transkrip")) }
                    },
                    onDelete = { removing = r },
                )
            }
        }
    }
}

@Composable
private fun RecordingCard(
    r: Recording,
    courseName: String?,
    expanded: Boolean,
    aiReady: Boolean,
    onToggle: () -> Unit,
    onTranscribe: () -> Unit,
    onSave: () -> Unit,
    onOpenNote: () -> Unit,
    onAsk: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit,
) {
    val size = remember(r.parts) { r.parts.sumOf { File(it).length() } }
    FlatCard(onClick = if (r.summary != null) onToggle else null) {
        Row(verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f)) {
                Text(r.title, style = MaterialTheme.typography.titleMedium)
                Text(
                    listOfNotNull(
                        courseName,
                        durText(r.durationMs),
                        if (size > 0) "%.1f MB".format(size / 1_048_576.0) else null,
                    ).joinToString(" · "),
                    style = MaterialTheme.typography.labelMedium, color = Tok.Ink3,
                )
            }
            CircleIconButton(Icons.Outlined.Delete, "Hapus rekaman", onDelete, tint = Tok.Ink3, bg = Tok.Card)
        }
        Spacer(Modifier.height(10.dp))
        when (r.status) {
            "siap" -> {
                Text(
                    if (aiReady) "Belum ditranskripsi." else "Atur AI di Pengaturan untuk mentranskripsi.",
                    style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2,
                )
                if (aiReady) {
                    Spacer(Modifier.height(10.dp))
                    PillButton("Transkripsi & ringkas", icon = Icons.Rounded.AutoAwesome, onClick = onTranscribe)
                }
            }
            "proses" -> {
                val done = r.texts.count { it != null }
                Text(r.progress ?: "Memproses…", style = MaterialTheme.typography.bodyMedium)
                if (r.parts.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Box(Modifier.fillMaxWidth().height(8.dp).clip(CircleShape).background(Tok.Card)) {
                        Box(
                            Modifier.fillMaxWidth(done.toFloat() / (r.parts.size + 1)).fillMaxHeight()
                                .clip(CircleShape).background(Tok.Ink),
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text("Boleh tutup app; Sinau memberi notifikasi saat ringkasan siap.", style = MaterialTheme.typography.labelMedium, color = Tok.Ink3)
            }
            "gagal" -> {
                Text(r.error ?: "Gagal.", style = MaterialTheme.typography.bodyMedium, color = Tok.PinkInk)
                if (r.parts.isNotEmpty() && aiReady) {
                    Spacer(Modifier.height(10.dp))
                    PillButton("Coba lagi", icon = Icons.Rounded.Refresh, container = Tok.Card, content = Tok.Ink, onClick = onTranscribe)
                }
            }
            "selesai" -> {
                val sum = r.summary.orEmpty()
                if (expanded) {
                    MdView(sum)
                } else {
                    Text(
                        mdPlain(sum).lineSequence().filter { it.isNotBlank() }.take(3).joinToString(" "),
                        style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2, maxLines = 3,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    )
                    Text("Ketuk untuk membaca ringkasan", style = MaterialTheme.typography.labelMedium, color = Tok.Ink3)
                }
                Spacer(Modifier.height(12.dp))
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (r.noteId == null) PillButton("Simpan ke Catatan", onClick = onSave)
                    else PillButton("Buka catatan", onClick = onOpenNote, container = Tok.Green, content = Tok.Ink)
                    PillButton("Tanya AI", icon = Icons.Rounded.AutoAwesome, container = Tok.Card, content = Tok.Ink, onClick = onAsk)
                    PillButton("Bagikan", icon = Icons.Rounded.Share, container = Tok.Card, content = Tok.Ink, onClick = onShare)
                }
            }
            else -> Text("Merekam…", style = MaterialTheme.typography.bodyMedium)
        }
    }
}
