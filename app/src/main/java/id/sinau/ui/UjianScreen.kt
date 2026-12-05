package id.sinau.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.sinau.data.Exam
import id.sinau.data.etholFileUrl
import id.sinau.data.fileNameOf

/**
 * Mode ujian: semua yang dibutuhkan saat UTS/UAS dalam satu layar —
 * hitung mundur, presensi ujian, soal, ruang ujian, upload jawaban, dan checklist.
 */
@Composable
fun ExamScreen(vm: AppViewModel, nav: Nav, examId: Int) {
    val ctx = LocalContext.current
    val d by vm.data.collectAsStateWithLifecycle()
    val live by vm.examLive.collectAsStateWithLifecycle()
    val tick by vm.checklistTick.collectAsStateWithLifecycle()
    val nowMs = rememberTicker(1_000L)
    val e = d.exams.firstOrNull { it.id == examId }
    var pendingUpload by remember { mutableStateOf<Uri?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> pendingUpload = uri }

    LaunchedEffect(examId, e != null) { if (e != null) vm.loadExam(e) }

    if (e == null) {
        Column(Modifier.fillMaxSize().statusBarsPadding().padding(16.dp)) {
            CircleIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Kembali", nav.pop)
            Spacer(Modifier.height(12.dp))
            MascotNote("Data ujian tidak ditemukan. Tarik sinkron di Beranda.", Pose.Panik)
        }
        return
    }
    val course = vm.courseForExam(e)
    val name = d.byId[e.courseId]?.nama ?: "Ujian"
    val label = if (e.jenis == 2) "UAS" else "UTS"
    val start = e.start
    val end = e.end
    val started = start != null && nowMs >= start
    val ended = end != null && nowMs > end
    val phase = when {
        ended -> "Selesai"
        started -> "Berlangsung"
        else -> "Belum dimulai"
    }
    val checklist = remember(examId, tick) { vm.checklist(examId) }

    LazyColumn(
        modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircleIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Kembali", nav.pop)
                Spacer(Modifier.weight(1f))
                CircleIconButton(Icons.Rounded.Refresh, "Muat ulang", { vm.loadExam(e) })
            }
        }
        item {
            FlatCard(color = if (started && !ended) Tok.Pink else Tok.Blue, padding = PaddingValues(22.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Tag("Mode $label", Tok.Ink, Tok.OnInk)
                            Tag(phase, Tok.Card, Tok.Ink)
                        }
                        Spacer(Modifier.height(10.dp))
                        Text(name, style = MaterialTheme.typography.headlineSmall)
                        Text(
                            listOfNotNull(
                                start?.let { "${dayName(at(it).toLocalDate())}, ${dateLabel(at(it).toLocalDate())} ${at(it).format(hm)}" },
                                end?.let { "s.d. ${at(it).format(hm)}" },
                                e.room,
                            ).joinToString(" · "),
                            style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2,
                        )
                    }
                    Blek(if (started && !ended) Pose.Panik else Pose.Mikir, 64.dp)
                }
                Spacer(Modifier.height(16.dp))
                when {
                    start != null && !started -> {
                        Text("Mulai dalam", style = MaterialTheme.typography.labelLarge, color = Tok.Ink2)
                        Text(countdownClock(start - nowMs), style = MaterialTheme.typography.displayLarge)
                    }
                    end != null && !ended -> {
                        Text("Sisa waktu", style = MaterialTheme.typography.labelLarge, color = Tok.Ink2)
                        Text(countdownClock(end - nowMs), style = MaterialTheme.typography.displayLarge)
                    }
                    else -> Text("Ujian sudah selesai.", style = MaterialTheme.typography.titleMedium)
                }
            }
        }

        if (!started) {
            item {
                FlatCard(color = Tok.Green, onClick = { nav.prep(e.id) }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Mode persiapan $label", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Checklist materi, rencana belajar dari AI, kuis, dan glosarium matkul ini.",
                                style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2,
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Blek(Pose.Baca, 64.dp)
                    }
                }
            }
        }

        if (live.loading) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(Modifier.size(18.dp), color = Tok.Ink, strokeWidth = 2.dp)
                    Spacer(Modifier.width(10.dp))
                    Text("Mengecek presensi, soal, dan jawaban di ETHOL…", style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2)
                }
            }
        }
        live.error?.let { err -> item { MascotNote("Gagal memuat: $err", Pose.Panik, Tok.PinkSoft) } }

        // 1. Presensi ujian
        item {
            val p = live.presensi
            FlatCard {
                Text("1 · Presensi ujian", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                when {
                    p != null && p.attended -> Row(verticalAlignment = Alignment.CenterVertically) {
                        Blek(Pose.Hadir, 64.dp)
                        Spacer(Modifier.width(10.dp))
                        Text("Presensi tercatat.", style = MaterialTheme.typography.bodyLarge)
                    }
                    p != null && p.open -> PresensiButton(vm, course, p.key)
                    else -> Text(
                        if (ended) "Ujian sudah selesai." else "Belum dibuka pengawas. Muat ulang saat ujian dimulai.",
                        style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2,
                    )
                }
            }
        }

        // 2. Soal + ruang ujian
        item {
            FlatCard {
                Text("2 · Soal & ruang ujian", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                val soal = live.soalUrl
                when {
                    soal == null -> Text(
                        if (live.loading) "…" else "Soal belum tersedia di ETHOL untuk ujian ini.",
                        style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2,
                    )
                    !started -> Text(
                        "Soal sudah diunggah dosen. Bisa dibuka saat ujian dimulai.",
                        style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2,
                    )
                    else -> PillButton(
                        "Buka soal", icon = Icons.Rounded.Description, modifier = Modifier.fillMaxWidth(), large = true,
                        onClick = { openMaterial(ctx, vm, nav, soal, "ujian/${e.id}", "Soal $label $name") },
                    )
                }
                e.url?.let { url ->
                    Spacer(Modifier.height(10.dp))
                    PillButton(
                        "Masuk ruang ujian", icon = Icons.Rounded.Videocam, container = Tok.Card, content = Tok.Ink,
                        modifier = Modifier.fillMaxWidth(), onClick = { openUrl(ctx, url) },
                    )
                    if (live.presensi?.attended != true) {
                        Text(
                            "Di web ETHOL, ruang ujian baru aktif setelah presensi.",
                            style = MaterialTheme.typography.labelMedium, color = Tok.Ink3,
                            modifier = Modifier.padding(top = 6.dp),
                        )
                    }
                }
            }
        }

        // 3. Jawaban
        item {
            val j = live.jawaban
            val used = j?.jumlahUpload ?: 0
            val left = (2 - used).coerceAtLeast(0)
            FlatCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("3 · Upload jawaban", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    Tag(if (left == 0) "Kesempatan habis" else "Sisa $left dari 2", if (left <= 1) Tok.Pink else Tok.Green, Tok.Ink)
                }
                Spacer(Modifier.height(8.dp))
                if (j != null && (j.tglUpload != null || j.urlJawaban != null)) {
                    FlatCard(color = Tok.Card, padding = PaddingValues(14.dp)) {
                        Text("Terkirim ${j.tglUploadIndonesia ?: j.tglUpload.orEmpty()}", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            if (j.terlambat == 1) "Status: terlambat" else "Status: tepat waktu",
                            style = MaterialTheme.typography.labelLarge, color = if (j.terlambat == 1) Tok.PinkInk else Tok.GreenInk,
                        )
                        Text(
                            j.nilaiText?.let { "Nilai: $it" } ?: "Belum dinilai",
                            style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2,
                        )
                        j.keterangan?.takeIf { it.isNotBlank() }?.let {
                            Text("Catatan dosen: $it", style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2)
                        }
                        j.urlJawaban?.let { url ->
                            Spacer(Modifier.height(8.dp))
                            PillButton(
                                "Lihat kirimanmu", primary = false,
                                onClick = { openMaterial(ctx, vm, nav, etholFileUrl(url), "ujian/${e.id}/jawaban", fileNameOf(url)) },
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                }
                if (left > 0) {
                    PillButton(
                        if (live.uploading) "Mengunggah…" else if (used > 0) "Ganti jawaban" else "Pilih file jawaban",
                        icon = Icons.Rounded.Upload, modifier = Modifier.fillMaxWidth(), large = true,
                        onClick = {
                            if (!live.uploading) picker.launch(
                                arrayOf(
                                    "application/pdf", "application/msword",
                                    "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                                    "application/vnd.ms-excel",
                                    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                                    "image/png", "image/jpeg", "application/zip",
                                )
                            )
                        },
                    )
                }
                Text(
                    "PDF, DOC/DOCX, XLS/XLSX, JPG/PNG, atau ZIP · maks. 20 MB · tiap upload menimpa file sebelumnya." +
                        if (ended) " Ujian sudah lewat; kiriman bisa ditandai terlambat." else "",
                    style = MaterialTheme.typography.labelMedium, color = Tok.Ink3, modifier = Modifier.padding(top = 8.dp),
                )
            }
        }

        // 4. Checklist
        item {
            FlatCard {
                val done = checklist.count { it.second }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Checklist", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    Tag("$done/${checklist.size}", Tok.CardMuted, Tok.Ink)
                }
                Spacer(Modifier.height(8.dp))
                checklist.forEach { (entry, checked) ->
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                            .clickable { vm.toggleChecklist(examId, entry) }.padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (checked) {
                            Box(Modifier.size(26.dp).clip(CircleShape).background(Tok.Ink), contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.Check, null, tint = Tok.OnInk, modifier = Modifier.size(16.dp))
                            }
                        } else {
                            Box(Modifier.size(26.dp).border(2.dp, Tok.Ink, CircleShape))
                        }
                        Spacer(Modifier.width(12.dp))
                        Text(entry, style = MaterialTheme.typography.bodyLarge, color = if (checked) Tok.Ink3 else Tok.Ink)
                    }
                }
                Spacer(Modifier.height(8.dp))
                AddItemField { vm.addChecklist(examId, it) }
            }
        }

        item {
            PillButton(
                "Belajar untuk $label ini bareng AI", icon = Icons.Rounded.AutoAwesome,
                container = Tok.Pink, content = Tok.Ink, modifier = Modifier.fillMaxWidth(),
                onClick = { nav.ai("Bantu aku belajar untuk $label $name: ringkas materi terpenting dari file materinya, lalu bikin 10 soal latihan beserta kunci jawaban.") },
            )
        }
    }

    pendingUpload?.let { uri ->
        AlertDialog(
            onDismissRequest = { pendingUpload = null },
            containerColor = Tok.Paper,
            shape = RoundedCornerShape(28.dp),
            title = { Text("Kirim jawaban?", style = MaterialTheme.typography.titleLarge) },
            text = {
                Text(
                    "Upload ke ETHOL dibatasi 2 kali per ujian dan menimpa kiriman sebelumnya. Pastikan file-nya sudah benar.",
                    style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2,
                )
            },
            confirmButton = { PillButton("Kirim", onClick = { vm.uploadJawaban(e, uri); pendingUpload = null }) },
            dismissButton = { PillButton("Batal", onClick = { pendingUpload = null }, primary = false) },
        )
    }
}

@Composable
private fun AddItemField(onAdd: (String) -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    Row(verticalAlignment = Alignment.CenterVertically) {
        BasicTextField(
            value = text, onValueChange = { text = it }, singleLine = true,
            textStyle = MaterialTheme.typography.bodyMedium.copy(color = Tok.Ink),
            cursorBrush = SolidColor(Tok.Ink),
            modifier = Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).background(Tok.Card)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            decorationBox = { inner ->
                Box {
                    if (text.isEmpty()) Text("Tambah item, mis. bawa KTM", style = MaterialTheme.typography.bodyMedium, color = Tok.Ink3)
                    inner()
                }
            },
        )
        Spacer(Modifier.width(8.dp))
        PillButton("Tambah", primary = false, onClick = {
            onAdd(text)
            text = ""
        })
    }
}
