package id.sinau.ui

import android.content.ActivityNotFoundException
import android.content.Intent
import android.graphics.BitmapFactory
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.AlarmOff
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.EditCalendar
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.AlternateEmail
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.sinau.ai.PendingAction
import id.sinau.ai.SourceRef

private fun kindIcon(kind: String): ImageVector = when (kind) {
    "alarm" -> Icons.Outlined.Alarm
    "batal_alarm" -> Icons.Outlined.AlarmOff
    "todo" -> Icons.Outlined.TaskAlt
    "jadwal" -> Icons.Outlined.EditCalendar
    "blok" -> Icons.Outlined.CalendarMonth
    "kuis" -> Icons.Rounded.Quiz
    "glosarium" -> Icons.Rounded.Description
    "tugas" -> Icons.Outlined.TaskAlt
    "materi", "hal" -> Icons.Rounded.Description
    "kehadiran", "jadwal_src" -> Icons.Outlined.CalendarMonth
    else -> Icons.Outlined.Edit
}

/** Kartu aksi usulan AI. Tidak ada yang berubah sebelum "Setujui" ditekan. */
@Composable
fun ActionCards(
    actions: List<PendingAction>,
    onDecide: (Int, Boolean) -> Unit,
    onApproveAll: () -> Unit,
    onUndo: (Int) -> Unit = {},
) {
    Column(Modifier.widthIn(max = 340.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        actions.forEachIndexed { i, a ->
            val bg = when (a.kind) {
                "alarm", "batal_alarm" -> Tok.PinkSoft
                "todo" -> Tok.GreenSoft
                "jadwal", "blok", "kuis", "glosarium" -> Tok.BlueSoft
                else -> Tok.Surface
            }
            FlatCard(color = bg, padding = PaddingValues(14.dp)) {
                Row(verticalAlignment = Alignment.Top) {
                    Box(Modifier.size(36.dp).clip(CircleShape).background(Tok.Card), contentAlignment = Alignment.Center) {
                        Icon(kindIcon(a.kind), null, modifier = Modifier.size(20.dp))
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(a.title, style = MaterialTheme.typography.titleMedium)
                        if (a.detail.isNotBlank()) Text(a.detail, style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2)
                    }
                }
                Spacer(Modifier.height(10.dp))
                when (a.state) {
                    PendingAction.PENDING -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PillButton("Setujui", onClick = { onDecide(i, true) }, primary = true)
                        PillButton("Tolak", onClick = { onDecide(i, false) }, container = Tok.Card, content = Tok.Ink)
                    }
                    PendingAction.DONE -> Column {
                        Text("✓ ${a.result ?: "Disetujui"}", style = MaterialTheme.typography.labelLarge, color = Tok.GreenInk)
                        val canUndo = a.logId != null && id.sinau.data.AiStore.entry(a.logId)?.undo != null
                        if (canUndo) {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "Batalkan", style = MaterialTheme.typography.labelLarge, color = Tok.Ink,
                                modifier = Modifier.clip(CircleShape).background(Tok.Card).clickable { onUndo(i) }
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                            )
                        }
                    }
                    PendingAction.UNDONE -> Text("↩ Dibatalkan", style = MaterialTheme.typography.labelLarge, color = Tok.Ink3)
                    PendingAction.REJECTED -> Text("Ditolak", style = MaterialTheme.typography.labelLarge, color = Tok.Ink3)
                    else -> Text("Gagal: ${a.result.orEmpty()}", style = MaterialTheme.typography.labelLarge, color = Tok.PinkInk)
                }
            }
        }
        val open = actions.count { it.state == PendingAction.PENDING }
        if (open > 1) PillButton("Setujui semua ($open)", onClick = onApproveAll, primary = true, modifier = Modifier.fillMaxWidth())
    }
}

/** Chip sumber/rujukan di bawah jawaban; yang bisa dibuka diberi aksi ketuk. */
@Composable
fun SourceChips(sources: List<SourceRef>, label: String, onOpen: (SourceRef) -> Unit) {
    if (sources.isEmpty()) return
    Row(
        Modifier.widthIn(max = 340.dp).horizontalScroll(rememberScrollState()),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = Tok.Ink3)
        sources.forEach { r ->
            Row(
                Modifier.clip(CircleShape).background(Tok.Card).clickable { onOpen(r) }
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(kindIcon(r.kind), null, tint = Tok.Ink2, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(4.dp))
                Text(r.label, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(max = 180.dp))
            }
        }
    }
}

@Composable
fun SuggestionChips(list: List<String>, onPick: (String) -> Unit) {
    if (list.isEmpty()) return
    Row(
        Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        list.forEach { s ->
            Row(
                Modifier.clip(CircleShape).background(Tok.PinkSoft).clickable { onPick(s) }
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.AutoAwesome, null, tint = Tok.PinkInk, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(6.dp))
                Text(s, style = MaterialTheme.typography.labelLarge, color = Tok.Ink)
            }
        }
    }
}

/** Gambar mini dari file lokal (diperkecil saat dibaca). */
@Composable
fun Thumb(path: String, size: Int, onRemove: (() -> Unit)? = null) {
    val bmp = remember(path) {
        runCatching { BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = 4 })?.asImageBitmap() }.getOrNull()
    }
    Box {
        Box(Modifier.size(size.dp).clip(RoundedCornerShape(14.dp)).background(Tok.CardMuted)) {
            if (bmp != null) Image(bmp, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        }
        if (onRemove != null) {
            Box(
                Modifier.align(Alignment.TopEnd).padding(2.dp).size(20.dp).clip(CircleShape).background(Tok.Ink).clickable(onClick = onRemove),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Rounded.Close, "Hapus gambar", tint = Tok.OnInk, modifier = Modifier.size(14.dp)) }
        }
    }
}

/** Pilih tugas/materi/matkul/to-do untuk disebut (@) di pertanyaan berikutnya. */
@Composable
fun MentionPicker(vm: AppViewModel, onDismiss: () -> Unit) {
    val d by vm.data.collectAsStateWithLifecycle()
    val materi by vm.materi.collectAsStateWithLifecycle()
    var q by remember { mutableStateOf("") }
    val all = remember(d, materi) {
        val now = System.currentTimeMillis()
        d.tasks.filter { it.submittedAt == null && (it.deadline ?: now) >= now - 7 * 86_400_000L }
            .sortedBy { it.deadline ?: Long.MAX_VALUE }.map { SourceRef("tugas", it.id.toString(), it.title) } +
            d.todos.filterNot { it.done }.map { SourceRef("todo", it.id, it.title) } +
            latestMateri(materi, 40).map { SourceRef("materi", "${it.courseId}/${it.id}", it.title) } +
            d.courses.map { SourceRef("matkul", it.id.toString(), it.nama) }
    }
    val shown = remember(all, q) { if (q.isBlank()) all.take(40) else all.filter { it.label.contains(q, true) }.take(40) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Tok.Paper,
        title = { Text("Sebut di chat", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column {
                SearchField(q, { q = it }, "Cari tugas, materi, matkul…")
                Spacer(Modifier.height(8.dp))
                LazyColumn(Modifier.heightIn(max = 360.dp)) {
                    items(shown, key = { "${it.kind}|${it.ref}" }) { r ->
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                                .clickable { vm.addMention(r); onDismiss() }.padding(vertical = 10.dp, horizontal = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(kindIcon(r.kind), null, tint = Tok.Ink2, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(r.label, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                Text(
                                    when (r.kind) { "tugas" -> "Tugas"; "todo" -> "To-do"; "materi" -> "Materi"; else -> "Mata kuliah" },
                                    style = MaterialTheme.typography.labelMedium, color = Tok.Ink3,
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Tutup", color = Tok.Ink) } },
    )
}

/** Kolom tulis: lampirkan gambar, sebut (@) item, bicara (suara → teks), kirim. */
@Composable
fun Composer(
    vm: AppViewModel,
    value: String,
    onChange: (String) -> Unit,
    enabled: Boolean,
    onStop: (() -> Unit)? = null,
    quick: List<String> = emptyList(),
    onEditQuick: () -> Unit = {},
    onSend: () -> Unit,
) {
    val ctx = LocalContext.current
    val atts by vm.attachments.collectAsStateWithLifecycle()
    val refs by vm.mentions.collectAsStateWithLifecycle()
    val docs by vm.docAttachments.collectAsStateWithLifecycle()
    var picking by remember { mutableStateOf(false) }
    var attachMenu by remember { mutableStateOf(false) }
    var showQuick by remember { mutableStateOf(false) }
    val pickImage = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) vm.attachImage(uri)
    }
    val pickDoc = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.attachDoc(uri)
    }
    val speech = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        val said = r.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
        if (!said.isNullOrBlank()) onChange(if (value.isBlank()) said else "$value $said")
    }
    if (picking) MentionPicker(vm) { picking = false }

    Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)) {
        if (showQuick && enabled && quick.isNotEmpty()) {
            Row(
                Modifier.horizontalScroll(rememberScrollState()).padding(bottom = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                quick.forEach { q ->
                    Text(
                        q, style = MaterialTheme.typography.labelLarge, maxLines = 1,
                        modifier = Modifier.clip(CircleShape).background(Tok.BlueSoft).clickable {
                            showQuick = false
                            vm.sendAi(q)
                        }.padding(horizontal = 14.dp, vertical = 9.dp),
                    )
                }
                Text(
                    "Atur…", style = MaterialTheme.typography.labelLarge, color = Tok.Ink2,
                    modifier = Modifier.clip(CircleShape).background(Tok.Surface).clickable {
                        showQuick = false
                        onEditQuick()
                    }.padding(horizontal = 14.dp, vertical = 9.dp),
                )
            }
        }
        if (atts.isNotEmpty() || refs.isNotEmpty() || docs.isNotEmpty()) {
            Row(
                Modifier.horizontalScroll(rememberScrollState()).padding(bottom = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                atts.forEach { p -> Thumb(p, 56) { vm.removeAttachment(p) } }
                docs.forEach { (d, _) -> DocChip(d.name, onRemove = { vm.removeDoc(d.path) }) }
                refs.forEach { r ->
                    Row(
                        Modifier.clip(CircleShape).background(Tok.BlueSoft).padding(start = 10.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("@${r.label}", style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.widthIn(max = 180.dp))
                        Box(Modifier.size(24.dp).clip(CircleShape).clickable { vm.removeMention(r) }, contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.Close, "Hapus", modifier = Modifier.size(14.dp))
                        }
                    }
                }
            }
        }
        Row(verticalAlignment = Alignment.Bottom) {
            Box {
                SmallRound(Icons.Rounded.AttachFile, "Lampirkan gambar atau dokumen") { attachMenu = true }
                DropdownMenu(expanded = attachMenu, onDismissRequest = { attachMenu = false }, containerColor = Tok.Paper) {
                    DropdownMenuItem(
                        text = { Text("Gambar") },
                        leadingIcon = { Icon(Icons.Rounded.AddPhotoAlternate, null) },
                        onClick = {
                            attachMenu = false
                            pickImage.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("Dokumen (PDF, Word, PPT, teks)") },
                        leadingIcon = { Icon(Icons.Rounded.Description, null) },
                        onClick = {
                            attachMenu = false
                            pickDoc.launch(id.sinau.ai.DocAttach.types)
                        },
                    )
                }
            }
            Spacer(Modifier.width(6.dp))
            SmallRound(Icons.Rounded.AlternateEmail, "Sebut tugas atau materi") { picking = true }
            if (quick.isNotEmpty() && value.isBlank()) {
                Spacer(Modifier.width(6.dp))
                SmallRound(Icons.Rounded.Bolt, "Tanya cepat") { showQuick = !showQuick }
            }
            Spacer(Modifier.width(8.dp))
            BasicTextField(
                value = value, onValueChange = onChange, maxLines = 5,
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = Tok.Ink),
                cursorBrush = SolidColor(Tok.Ink),
                modifier = Modifier.weight(1f).clip(RoundedCornerShape(26.dp)).background(Tok.Surface)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                decorationBox = { inner ->
                    Box {
                        if (value.isEmpty()) Text("Tanya, tempel pengumuman…", style = MaterialTheme.typography.bodyLarge, color = Tok.Ink3)
                        inner()
                    }
                },
            )
            Spacer(Modifier.width(8.dp))
            val can = enabled && (value.isNotBlank() || atts.isNotEmpty() || docs.isNotEmpty())
            if (onStop != null) {
                Box(
                    Modifier.size(52.dp).clip(CircleShape).background(Tok.Ink).clickable(onClickLabel = "Hentikan jawaban", onClick = onStop),
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Rounded.Stop, "Hentikan", tint = Tok.OnInk, modifier = Modifier.size(24.dp)) }
            } else if (!can && enabled && value.isBlank()) {
                Box(
                    Modifier.size(52.dp).clip(CircleShape).background(Tok.Surface).clickable {
                        val i = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "id-ID")
                            .putExtra(RecognizerIntent.EXTRA_PROMPT, "Bicara ke Sinau")
                        try {
                            speech.launch(i)
                        } catch (e: ActivityNotFoundException) {
                            Toast.makeText(ctx, "Input suara tidak tersedia di HP ini.", Toast.LENGTH_SHORT).show()
                        }
                    },
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Rounded.Mic, "Bicara", modifier = Modifier.size(24.dp)) }
            } else {
                Box(
                    Modifier.size(52.dp).clip(CircleShape).background(if (can) Tok.Ink else Tok.CardMuted)
                        .clickable(enabled = can, onClick = onSend),
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Rounded.ArrowUpward, "Kirim", tint = if (can) Tok.OnInk else Tok.Ink3) }
            }
        }
    }
}

/** Chip dokumen terlampir (di komposer dengan tombol hapus, di gelembung bisa diketuk untuk dibuka). */
@Composable
fun DocChip(name: String, onClick: (() -> Unit)? = null, onRemove: (() -> Unit)? = null) {
    Row(
        Modifier.widthIn(max = 260.dp).clip(RoundedCornerShape(14.dp)).background(Tok.PinkSoft)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(start = 10.dp, end = if (onRemove != null) 4.dp else 12.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.Description, null, tint = Tok.Ink, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(name, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
        if (onRemove != null) {
            Box(Modifier.size(24.dp).clip(CircleShape).clickable(onClick = onRemove), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Close, "Hapus lampiran", modifier = Modifier.size(14.dp))
            }
        }
    }
}

/** Buka dokumen lampiran chat: PDF di penampil Sinau, lainnya di app lain. */
fun openChatDoc(ctx: android.content.Context, nav: Nav, d: id.sinau.ai.DocRef) {
    val f = java.io.File(d.path)
    if (!f.exists()) {
        android.widget.Toast.makeText(ctx, "File lampiran sudah tidak ada.", android.widget.Toast.LENGTH_SHORT).show()
        return
    }
    if (f.extension.equals("pdf", ignoreCase = true)) nav.pdf(f.path, d.name) else openLocalFile(ctx, f)
}

@Composable
private fun SmallRound(icon: ImageVector, desc: String, onClick: () -> Unit) {
    Box(
        Modifier.padding(bottom = 6.dp).size(40.dp).clip(CircleShape).background(Tok.Surface).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, desc, modifier = Modifier.size(20.dp)) }
}

/** Buka tautan "sinau:jenis/ref" dari teks jawaban AI. */
fun openSinauLink(ctx: android.content.Context, vm: AppViewModel, nav: Nav, url: String) {
    val body = url.removePrefix("sinau:")
    val kind = body.substringBefore('/')
    val ref = body.substringAfter('/', "")
    openSource(ctx, vm, nav, SourceRef(kind, ref.ifEmpty { null }, ""))
}

/** Buka rujukan dari chat (tugas, materi, matkul, kehadiran, alarm, to-do, jadwal, halaman materi). */
fun openSource(ctx: android.content.Context, vm: AppViewModel, nav: Nav, r: SourceRef) {
    when (r.kind) {
        "tugas" -> r.ref?.toIntOrNull()?.let { nav.task(it) } ?: nav.open("tugas")
        "matkul" -> r.ref?.toIntOrNull()?.let { nav.course(it) }
        "materi" -> {
            val m = vm.materi.value.firstOrNull { "${it.courseId}/${it.id}" == r.ref }
            val url = m?.url
            if (m != null && url != null) openMaterial(ctx, vm, nav, url, "materi/${m.courseId}", m.title) else nav.open("materi")
        }
        "hal" -> {
            // ref = "courseId/materiId:halaman"
            val ref = r.ref.orEmpty()
            val key = ref.substringBeforeLast(':')
            val page = ref.substringAfterLast(':', "1").toIntOrNull() ?: 1
            val m = vm.materi.value.firstOrNull { "${it.courseId}/${it.id}" == key }
            val url = m?.url
            if (m != null && url != null) openMaterial(ctx, vm, nav, url, "materi/${m.courseId}", m.title, page = (page - 1).coerceAtLeast(0))
            else nav.open("materi")
        }
        "kehadiran" -> nav.kehadiran()
        "alarm" -> nav.alarms()
        "todo" -> nav.open("tugas")
        "jadwal" -> nav.open("agenda")
        "catatan", "cari" -> nav.notes()
        else -> nav.open("home")
    }
}
