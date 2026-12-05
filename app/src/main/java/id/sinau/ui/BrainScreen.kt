package id.sinau.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import id.sinau.ai.ImageAttach
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.sinau.data.Note
import java.time.ZonedDateTime

@Composable
fun NotesScreen(vm: AppViewModel, nav: Nav) {
    val notes by vm.notes.collectAsStateWithLifecycle()
    val d by vm.data.collectAsStateWithLifecycle()
    val now by vm.now.collectAsStateWithLifecycle()
    var query by rememberSaveable { mutableStateOf("") }
    val shown = remember(notes, query) {
        if (query.isBlank()) notes
        else notes.filter { it.title.contains(query, ignoreCase = true) || it.body.contains(query, ignoreCase = true) }
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { CircleIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Kembali", nav.pop) }
        item {
            ScreenTitle("Catatan", "${notes.size} catatan") {
                PillButton("Baru", onClick = { nav.editor(null, vm.currentCourseId()) }, icon = Icons.Rounded.Add)
            }
        }
        item { SearchField(query, { query = it }, "Cari catatan…") }
        if (shown.isEmpty()) {
            item {
                EmptyNote(
                    if (notes.isEmpty()) "Belum ada catatan. Saat jam kuliah, catatan baru otomatis ditandai ke matkul yang sedang berlangsung."
                    else "Tidak ada yang cocok."
                )
            }
        } else {
            items(shown, key = { it.id }) { n -> NoteCard(n, d, now) { nav.editor(n.id, null) } }
        }
    }
}

@Composable
fun NoteCard(n: Note, d: AppData, now: ZonedDateTime, onClick: () -> Unit) {
    val course = n.courseId?.let { d.byId[it] }
    FlatCard(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            StatusChip(course?.nama ?: "Umum", if (course != null) Tone.Blue else Tone.Neutral, Modifier.weight(1f, fill = false))
            Spacer(Modifier.weight(1f))
            Text(agoText(n.updatedAt, now), style = MaterialTheme.typography.labelMedium, color = Tok.Ink3)
        }
        Spacer(Modifier.height(8.dp))
        val plain = remember(n.body) { mdPlain(n.body) }
        val firstLine = plain.lineSequence().firstOrNull { it.isNotBlank() }.orEmpty()
        val title = n.title.ifBlank { firstLine }.ifBlank { "Tanpa judul" }
        Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
        val snippet = if (n.title.isBlank()) plain.substringAfter(firstLine).trim() else plain
        if (snippet.isNotBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(snippet, style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2, maxLines = 3, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
fun NoteEditorScreen(vm: AppViewModel, noteId: Long?, initialCourse: Int?, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val d by vm.data.collectAsStateWithLifecycle()
    val existing = remember(noteId) { noteId?.let { id -> vm.notes.value.firstOrNull { it.id == id } } }
    var title by rememberSaveable { mutableStateOf(existing?.title.orEmpty()) }
    var bodyV by rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue(existing?.body.orEmpty())) }
    val body = bodyV.text
    var courseId by rememberSaveable { mutableStateOf(existing?.courseId ?: initialCourse) }
    // Catatan lama dibuka dalam mode baca (format rapi, checklist bisa dicentang); catatan baru langsung ditulis.
    var editing by rememberSaveable { mutableStateOf(existing == null) }
    val createdAt = remember { existing?.createdAt ?: System.currentTimeMillis() }
    val focus = remember { FocusRequester() }
    LaunchedEffect(editing) { if (editing && existing == null) runCatching { focus.requestFocus() } }
    val pickImg = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch {
            val path = withContext(Dispatchers.IO) { runCatching { ImageAttach.save(ctx, uri, "catatan_img") }.getOrNull() }
            if (path != null) bodyV = mdBlock(bodyV, "![]($path)")
        }
    }

    fun persist(newBody: String) {
        if (existing == null) return
        vm.saveNote(existing.copy(title = title.trim(), body = newBody.trimEnd(), courseId = courseId, updatedAt = System.currentTimeMillis()))
    }

    val saveAndClose: () -> Unit = {
        val empty = title.isBlank() && body.isBlank()
        if (empty && existing != null) {
            vm.deleteNote(existing.id)
        } else if (!empty) {
            val changed = existing == null || existing.title != title || existing.body != body || existing.courseId != courseId
            if (changed) vm.saveNote(
                Note(
                    id = existing?.id ?: 0L, courseId = courseId, title = title.trim(), body = body.trimEnd(),
                    createdAt = createdAt, updatedAt = System.currentTimeMillis(),
                )
            )
        }
        onClose()
    }
    BackHandler(onBack = saveAndClose)

    Column(Modifier.fillMaxSize().background(Tok.Card).statusBarsPadding().navigationBarsPadding().imePadding()) {
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            CircleIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Simpan dan kembali", saveAndClose)
            Spacer(Modifier.weight(1f))
            if (existing != null) {
                CircleIconButton(Icons.Rounded.Delete, "Hapus catatan", { vm.deleteNote(existing.id); onClose() }, tint = Tok.Pink)
                Spacer(Modifier.width(8.dp))
                PillButton(
                    if (editing) "Baca" else "Ubah", onClick = { editing = !editing },
                    icon = if (editing) Icons.Rounded.Visibility else Icons.Rounded.Edit,
                    container = Tok.Surface, content = Tok.Ink,
                )
                Spacer(Modifier.width(8.dp))
            }
            PillButton("Simpan", onClick = saveAndClose, icon = Icons.Rounded.Check)
        }
        Row(
            Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            ChoiceChip("Umum", courseId == null) { courseId = null }
            d.courses.forEach { c -> ChoiceChip(c.nama, courseId == c.id) { courseId = c.id } }
        }
        if (existing == null && initialCourse != null && courseId == initialCourse) {
            Text(
                "Otomatis ditandai ke kuliah yang sedang berlangsung",
                style = MaterialTheme.typography.labelMedium, color = Tok.Ink3,
                modifier = Modifier.padding(start = 20.dp, top = 8.dp),
            )
        }
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(20.dp)) {
            if (editing) {
                PlainField(title, { title = it }, "Judul", MaterialTheme.typography.headlineSmall)
                Spacer(Modifier.height(12.dp))
                BasicTextField(
                    value = bodyV, onValueChange = { nv -> bodyV = mdContinueList(bodyV, nv) },
                    modifier = Modifier.fillMaxWidth().focusRequester(focus),
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = Tok.Ink), cursorBrush = SolidColor(Tok.Blue),
                    decorationBox = { inner ->
                        Box {
                            if (bodyV.text.isEmpty()) {
                                Text(
                                    "Tulis apa saja: poin dosen, ide, pertanyaan…\nPakai tombol di bawah untuk judul, tebal, checklist, atau gambar.",
                                    style = MaterialTheme.typography.bodyLarge, color = Tok.Ink3,
                                )
                            }
                            inner()
                        }
                    },
                )
            } else {
                if (title.isNotBlank()) {
                    Text(title, style = MaterialTheme.typography.headlineSmall)
                    Spacer(Modifier.height(12.dp))
                }
                if (body.isBlank()) {
                    Text("Catatan kosong. Ketuk Ubah untuk menulis.", style = MaterialTheme.typography.bodyLarge, color = Tok.Ink3)
                } else {
                    MdView(
                        body,
                        onToggle = { line ->
                            val nb = toggleCheck(body, line)
                            bodyV = TextFieldValue(nb)
                            persist(nb)
                        },
                        onImage = { f -> runCatching { openLocalFile(ctx, f) } },
                    )
                }
            }
        }
        if (editing) {
            Row(
                Modifier.fillMaxWidth().background(Tok.Surface).horizontalScroll(rememberScrollState())
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FormatKey("Judul") { bodyV = mdLine(bodyV, "## ") }
                FormatKey("B", bold = true) { bodyV = mdWrap(bodyV, "**") }
                FormatKey("I", italic = true) { bodyV = mdWrap(bodyV, "_") }
                FormatKey("• Poin") { bodyV = mdLine(bodyV, "- ") }
                FormatKey("☐ Ceklis") { bodyV = mdLine(bodyV, "- [ ] ") }
                FormatKey("1. Nomor") { bodyV = mdLine(bodyV, "1. ") }
                FormatKey("Kode") { bodyV = mdWrap(bodyV, "`") }
                FormatKey("Kutip") { bodyV = mdLine(bodyV, "> ") }
                FormatKey("Gambar") { pickImg.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
                FormatKey("Garis") { bodyV = mdBlock(bodyV, "---") }
            }
        }
    }
}

@Composable
private fun FormatKey(label: String, bold: Boolean = false, italic: Boolean = false, onClick: () -> Unit) {
    Text(
        label,
        style = MaterialTheme.typography.labelLarge.copy(
            fontWeight = if (bold) FontWeight.Bold else null,
            fontStyle = if (italic) FontStyle.Italic else null,
        ),
        modifier = Modifier.clip(CircleShape).background(Tok.Card).clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 9.dp),
    )
}

@Composable
private fun PlainField(
    value: String,
    onChange: (String) -> Unit,
    placeholder: String,
    style: TextStyle,
    modifier: Modifier = Modifier.fillMaxWidth(),
) {
    BasicTextField(
        value = value, onValueChange = onChange, modifier = modifier,
        textStyle = style.copy(color = Tok.Ink), cursorBrush = SolidColor(Tok.Blue),
        decorationBox = { inner ->
            Box {
                if (value.isEmpty()) Text(placeholder, style = style, color = Tok.Ink3)
                inner()
            }
        },
    )
}
