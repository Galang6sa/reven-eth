package id.sinau.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.sinau.data.AiLogEntry
import id.sinau.data.AiStore
import id.sinau.data.MemoryItem

@Composable
private fun TextBox(value: String, onChange: (String) -> Unit, placeholder: String, minLines: Int = 1) {
    BasicTextField(
        value = value, onValueChange = onChange, minLines = minLines,
        textStyle = MaterialTheme.typography.bodyLarge.copy(color = Tok.Ink),
        cursorBrush = SolidColor(Tok.Ink),
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Tok.Surface).padding(14.dp),
        decorationBox = { inner ->
            Box {
                if (value.isEmpty()) Text(placeholder, style = MaterialTheme.typography.bodyLarge, color = Tok.Ink3)
                inner()
            }
        },
    )
}

private fun kindLabel(kind: String) = when (kind) {
    "alarm" -> "Alarm"
    "batal_alarm" -> "Batal alarm"
    "todo" -> "To-do"
    "jadwal" -> "Jadwal"
    "catatan" -> "Catatan"
    "blok" -> "Blok belajar"
    "kuis" -> "Kartu belajar"
    "glosarium" -> "Glosarium"
    "ingat" -> "Memori"
    else -> "Aksi"
}

// =====================================================================
// Riwayat aksi AI + Batalkan
// =====================================================================

@Composable
fun AiLogScreen(vm: AppViewModel, nav: Nav) {
    val st by AiStore.state.collectAsStateWithLifecycle()
    val now by vm.now.collectAsStateWithLifecycle()
    var confirm by remember { mutableStateOf<AiLogEntry?>(null) }
    confirm?.let { e ->
        AlertDialog(
            onDismissRequest = { confirm = null },
            containerColor = Tok.Paper,
            title = { Text("Batalkan aksi ini?", style = MaterialTheme.typography.titleLarge) },
            text = { Text("${e.title}\n\nPerubahan dari aksi ini dikembalikan seperti sebelum disetujui.") },
            confirmButton = {
                TextButton(onClick = {
                    vm.undoLog(e.id)
                    confirm = null
                }) { Text("Batalkan aksi", color = Tok.Ink) }
            },
            dismissButton = { TextButton(onClick = { confirm = null }) { Text("Tutup", color = Tok.Ink2) } },
        )
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { CircleIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Kembali", nav.pop) }
        item { ScreenTitle("Riwayat aksi AI", "Semua yang kamu setujui dari chat") }
        if (st.log.isEmpty()) {
            item { MascotNote("Belum ada aksi. Usulan Blek (alarm, to-do, jadwal, catatan, kartu) muncul di sini setelah kamu setujui.", Pose.Tidur) }
        } else {
            items(st.log, key = { it.id }) { e ->
                FlatCard(padding = PaddingValues(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Tag(kindLabel(e.kind), if (e.undone) Tok.Card else Tok.BlueSoft, Tok.Ink)
                        Spacer(Modifier.weight(1f))
                        Text(agoText(e.at, now), style = MaterialTheme.typography.labelMedium, color = Tok.Ink3)
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(e.title, style = MaterialTheme.typography.titleSmall, color = if (e.undone) Tok.Ink3 else Tok.Ink)
                    if (e.detail.isNotBlank()) {
                        Text(e.detail, style = MaterialTheme.typography.bodySmall, color = Tok.Ink2, maxLines = 3)
                    }
                    Spacer(Modifier.height(10.dp))
                    when {
                        e.undone -> Text("Dibatalkan", style = MaterialTheme.typography.labelLarge, color = Tok.Ink3)
                        e.undo != null -> PillButton("Batalkan", onClick = { confirm = e }, container = Tok.Card, content = Tok.Ink)
                        else -> Text("Tidak bisa dibatalkan dari Sinau", style = MaterialTheme.typography.labelMedium, color = Tok.Ink3)
                    }
                }
            }
        }
    }
}

// =====================================================================
// Memori Blek
// =====================================================================

@Composable
fun MemoryScreen(vm: AppViewModel, nav: Nav) {
    val st by AiStore.state.collectAsStateWithLifecycle()
    var draft by remember { mutableStateOf("") }
    var editing by remember { mutableStateOf<MemoryItem?>(null) }
    editing?.let { m ->
        var t by remember(m.id) { mutableStateOf(m.text) }
        AlertDialog(
            onDismissRequest = { editing = null },
            containerColor = Tok.Paper,
            title = { Text("Ubah ingatan", style = MaterialTheme.typography.titleLarge) },
            text = { TextBox(t, { t = it }, "Satu kalimat singkat", minLines = 2) },
            confirmButton = {
                TextButton(onClick = {
                    if (t.isBlank()) AiStore.deleteMemory(m.id) else AiStore.editMemory(m.id, t)
                    editing = null
                }) { Text("Simpan", color = Tok.Ink) }
            },
            dismissButton = { TextButton(onClick = { editing = null }) { Text("Batal", color = Tok.Ink2) } },
        )
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { CircleIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Kembali", nav.pop) }
        item { ScreenTitle("Memori Blek", "${st.memory.size} hal yang diingat") }
        item {
            FlatCard(color = Tok.Pink) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "Blek mengingat preferensi & fakta tentangmu di semua percakapan, mis. \"suka belajar malam\" atau \"kelas 2 D4 IT B\". " +
                            "Blek hanya menambah ingatan setelah kamu setujui.",
                        style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(8.dp))
                    Blek(Pose.Mikir, 64.dp)
                }
                Spacer(Modifier.height(12.dp))
                TextBox(draft, { draft = it }, "Tambah sendiri, mis. Lebih suka penjelasan dengan contoh")
                Spacer(Modifier.height(8.dp))
                PillButton("Tambah", icon = Icons.Rounded.Add, onClick = {
                    if (draft.isNotBlank()) {
                        AiStore.addMemory(draft)
                        draft = ""
                    }
                })
            }
        }
        if (st.memory.isEmpty()) {
            item { MascotNote("Belum ada ingatan. Coba bilang ke Blek: \"ingat ya, aku lebih fokus belajar pagi\".", Pose.Tidur) }
        } else {
            items(st.memory.reversed(), key = { it.id }) { m ->
                FlatCard(padding = PaddingValues(start = 16.dp, end = 6.dp, top = 8.dp, bottom = 8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(m.text, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                        Box(Modifier.size(40.dp).clip(CircleShape).clickable { editing = m }, contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.Edit, "Ubah", tint = Tok.Ink3, modifier = Modifier.size(18.dp))
                        }
                        Box(Modifier.size(40.dp).clip(CircleShape).clickable { AiStore.deleteMemory(m.id) }, contentAlignment = Alignment.Center) {
                            Icon(Icons.Outlined.Delete, "Lupakan", tint = Tok.Ink3, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }
}

// =====================================================================
// Tanya cepat yang bisa diatur sendiri
// =====================================================================

@Composable
fun QuickEditDialog(onDismiss: () -> Unit) {
    val st by AiStore.state.collectAsStateWithLifecycle()
    var list by remember { mutableStateOf(st.quick ?: AiStore.defaultQuick) }
    var draft by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Tok.Paper,
        title = { Text("Tanya cepat", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Tombol pertanyaan yang sering kamu pakai. Ketuk ↑ untuk menaikkan urutan.", style = MaterialTheme.typography.bodySmall, color = Tok.Ink2)
                list.forEachIndexed { i, q ->
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Tok.Surface).padding(start = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(q, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f).padding(vertical = 10.dp))
                        if (i > 0) {
                            Box(Modifier.size(36.dp).clip(CircleShape).clickable {
                                list = list.toMutableList().also { l -> l.add(i - 1, l.removeAt(i)) }
                            }, contentAlignment = Alignment.Center) { Icon(Icons.Rounded.KeyboardArrowUp, "Naikkan", modifier = Modifier.size(18.dp)) }
                        }
                        Box(Modifier.size(36.dp).clip(CircleShape).clickable { list = list - q }, contentAlignment = Alignment.Center) {
                            Icon(Icons.Outlined.Delete, "Hapus", tint = Tok.Ink3, modifier = Modifier.size(18.dp))
                        }
                    }
                }
                Spacer(Modifier.height(4.dp))
                TextBox(draft, { draft = it }, "Pertanyaan baru…")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PillButton("Tambah", icon = Icons.Rounded.Add, container = Tok.Card, content = Tok.Ink, onClick = {
                        if (draft.isNotBlank() && list.size < 12) {
                            list = list + draft.trim()
                            draft = ""
                        }
                    })
                    PillButton("Bawaan", container = Tok.Card, content = Tok.Ink, onClick = { list = AiStore.defaultQuick })
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                AiStore.setQuick(if (draft.isNotBlank()) list + draft.trim() else list)
                onDismiss()
            }) { Text("Simpan", color = Tok.Ink) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal", color = Tok.Ink2) } },
    )
}

/** Alasan jawaban kurang tepat → AI memperbaiki, atau cukup simpan nilainya. */
@Composable
fun FeedbackDialog(onDismiss: () -> Unit, onOnlyRate: () -> Unit, onImprove: (String) -> Unit) {
    val reasons = listOf("Salah / tidak akurat", "Kurang lengkap", "Terlalu panjang", "Tidak sesuai pertanyaan", "Sumbernya keliru")
    var picked by remember { mutableStateOf<String?>(null) }
    var note by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Tok.Paper,
        title = { Text("Apa yang kurang?", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                reasons.forEach { r ->
                    Text(
                        r, style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                            .background(if (picked == r) Tok.Ink else Tok.Surface)
                            .clickable { picked = r }.padding(horizontal = 14.dp, vertical = 10.dp),
                        color = if (picked == r) Tok.OnInk else Tok.Ink,
                    )
                }
                TextBox(note, { note = it }, "Detail (opsional)")
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val reason = listOfNotNull(picked, note.trim().ifBlank { null }).joinToString(" — ").ifBlank { "kurang tepat" }
                onImprove(reason)
            }) { Text("Perbaiki jawaban", color = Tok.Ink) }
        },
        dismissButton = { TextButton(onClick = onOnlyRate) { Text("Simpan nilai saja", color = Tok.Ink2) } },
    )
}
