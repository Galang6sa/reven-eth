package id.sinau.ui

import androidx.activity.compose.BackHandler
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
fun BrainScreen(vm: AppViewModel, onOpen: (Long) -> Unit) {
    val notes by vm.notes.collectAsStateWithLifecycle()
    val d by vm.data.collectAsStateWithLifecycle()
    val now by vm.now.collectAsStateWithLifecycle()
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf<Int?>(null) }
    val used = remember(notes, d) { d.courses.filter { c -> notes.any { it.courseId == c.id } } }
    val shown = remember(notes, query, filter) {
        notes.filter { n ->
            (filter == null || n.courseId == filter) &&
                (query.isBlank() || n.title.contains(query, true) || n.body.contains(query, true))
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(Tok.Paper).statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item { ScreenTitle("Brain", "${notes.size} catatan") }
        item { SearchField(query, { query = it }, "Cari catatan…") }
        if (used.isNotEmpty()) item {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ChoiceChip("Semua", filter == null) { filter = null }
                used.forEach { c -> ChoiceChip(c.nama, filter == c.id, courseColor(c.colorIndex).deep) { filter = c.id } }
            }
        }
        if (shown.isEmpty()) {
            item {
                FlatCard(color = Tok.Lilac) {
                    Text(
                        if (notes.isEmpty()) "Mulai tangkap pikiranmu" else "Tidak ada yang cocok",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Ketuk tombol + kuning di bawah. Saat jam kuliah, catatan otomatis ditandai ke matkul yang sedang berlangsung.",
                        style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2,
                    )
                }
            }
        } else {
            items(shown, key = { it.id }) { n -> NoteCard(n, d, now) { onOpen(n.id) } }
        }
    }
}

@Composable
fun NoteCard(n: Note, d: AppData, now: ZonedDateTime, onClick: () -> Unit) {
    val course = n.courseId?.let { d.byId[it] }
    val cc = course?.let { courseColor(it.colorIndex) }
    FlatCard(color = cc?.soft ?: Tok.Lilac, onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Tag(course?.nama ?: "Umum", cc?.deep ?: Tok.LilacDeep, Tok.Ink, Modifier.weight(1f, fill = false))
            Spacer(Modifier.weight(1f))
            Text(agoText(n.updatedAt, now), style = MaterialTheme.typography.labelMedium, color = Tok.Ink3)
        }
        Spacer(Modifier.height(10.dp))
        val firstLine = n.body.lineSequence().firstOrNull { it.isNotBlank() }.orEmpty()
        val title = n.title.ifBlank { firstLine }.ifBlank { "Tanpa judul" }
        Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
        val snippet = if (n.title.isBlank()) n.body.substringAfter(firstLine).trim() else n.body.trim()
        if (snippet.isNotBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(snippet, style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2, maxLines = 3, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
fun NoteEditorScreen(vm: AppViewModel, noteId: Long?, initialCourse: Int?, onClose: () -> Unit) {
    val d by vm.data.collectAsStateWithLifecycle()
    val existing = remember(noteId) { noteId?.let { id -> vm.notes.value.firstOrNull { it.id == id } } }
    var title by rememberSaveable { mutableStateOf(existing?.title.orEmpty()) }
    var body by rememberSaveable { mutableStateOf(existing?.body.orEmpty()) }
    var courseId by rememberSaveable { mutableStateOf(existing?.courseId ?: initialCourse) }
    val createdAt = remember { existing?.createdAt ?: System.currentTimeMillis() }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { if (existing == null) focus.requestFocus() }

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

    val cc = courseId?.let { id -> d.byId[id]?.let { courseColor(it.colorIndex) } }
    Column(
        Modifier.fillMaxSize().background(cc?.soft ?: Tok.Lilac)
            .statusBarsPadding().navigationBarsPadding().imePadding()
    ) {
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            CircleIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Simpan dan kembali", saveAndClose)
            Spacer(Modifier.weight(1f))
            if (existing != null) {
                CircleIconButton(Icons.Rounded.Delete, "Hapus catatan", { vm.deleteNote(existing.id); onClose() })
                Spacer(Modifier.width(8.dp))
            }
            PillButton("Simpan", onClick = saveAndClose, icon = Icons.Rounded.Check)
        }
        Row(
            Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            ChoiceChip("Umum", courseId == null) { courseId = null }
            d.courses.forEach { c -> ChoiceChip(c.nama, courseId == c.id, courseColor(c.colorIndex).deep) { courseId = c.id } }
        }
        if (existing == null && initialCourse != null && courseId == initialCourse) {
            Text(
                "Otomatis ditandai ke kuliah yang sedang berlangsung",
                style = MaterialTheme.typography.labelMedium, color = Tok.Ink2,
                modifier = Modifier.padding(start = 20.dp, top = 8.dp),
            )
        }
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(20.dp)) {
            PlainField(title, { title = it }, "Judul", MaterialTheme.typography.headlineSmall)
            Spacer(Modifier.height(12.dp))
            PlainField(
                body, { body = it }, "Tulis apa saja: poin dosen, ide, pertanyaan…",
                MaterialTheme.typography.bodyLarge, Modifier.fillMaxWidth().focusRequester(focus),
            )
        }
    }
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
        textStyle = style.copy(color = Tok.Ink), cursorBrush = SolidColor(Tok.Ink),
        decorationBox = { inner ->
            Box {
                if (value.isEmpty()) Text(placeholder, style = style, color = Tok.Ink3)
                inner()
            }
        },
    )
}
