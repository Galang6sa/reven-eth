package id.sinau.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.School
import androidx.compose.material3.Icon
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.sinau.data.ChatMessage
import id.sinau.data.Study
import kotlinx.coroutines.delay

private class Hit(val title: String, val sub: String?, val icon: ImageVector, val open: () -> Unit)

/** Potongan teks di sekitar kata yang dicari. */
private fun snippet(text: String, q: String): String {
    val i = text.indexOf(q, ignoreCase = true)
    if (i < 0) return text.take(90)
    val s = (i - 35).coerceAtLeast(0)
    return (if (s > 0) "…" else "") + text.substring(s, (i + q.length + 55).coerceAtMost(text.length)).replace('\n', ' ')
}

/** Satu kolom cari untuk semua isi Sinau. */
@Composable
fun SearchScreen(vm: AppViewModel, nav: Nav) {
    val ctx = LocalContext.current
    val d by vm.data.collectAsStateWithLifecycle()
    val materi by vm.materi.collectAsStateWithLifecycle()
    val notes by vm.notes.collectAsStateWithLifecycle()
    val study by Study.state.collectAsStateWithLifecycle()
    var q by rememberSaveable { mutableStateOf("") }
    var chats by remember { mutableStateOf<List<ChatMessage>>(emptyList()) }
    var inside by remember { mutableStateOf<List<MateriHit>>(emptyList()) }
    var searchingInside by remember { mutableStateOf(false) }
    val learn by id.sinau.data.Learn.state.collectAsStateWithLifecycle()
    LaunchedEffect(q) {
        delay(250)
        chats = if (q.trim().length >= 2) vm.searchChats(q) else emptyList()
        // Isi materi lebih berat: tunggu sedikit lebih lama setelah berhenti mengetik.
        delay(400)
        if (q.trim().length >= 3) {
            searchingInside = true
            inside = vm.searchMateri(q, limit = 20)
            searchingInside = false
        } else {
            inside = emptyList()
        }
    }
    val k = q.trim()
    val groups: List<Pair<String, List<Hit>>> = remember(k, d, materi, notes, study, chats, inside, learn) {
        if (k.length < 2) return@remember emptyList()
        fun has(s: String?) = s?.contains(k, ignoreCase = true) == true
        listOf(
            "Tugas" to d.tasks.filter { has(it.title) || has(it.description) }.take(8).map { t ->
                Hit(t.title, d.byId[t.courseId]?.nama, Icons.Outlined.TaskAlt) { nav.task(t.id) }
            },
            "To-do" to d.todos.filter { has(it.title) || has(it.note) }.take(6).map { t ->
                Hit(t.title, t.courseId?.let { d.byId[it]?.nama } ?: "to-do", Icons.Outlined.TaskAlt) { nav.open("tugas") }
            },
            "Materi" to materi.filter { it.url != null && has(it.title) }.take(8).map { m ->
                Hit(m.title, d.byId[m.courseId]?.nama, Icons.Outlined.Book) {
                    m.url?.let { u -> openMaterial(ctx, vm, nav, u, "materi/${m.courseId}", m.title) }
                }
            },
            "Isi materi" to inside.map { h ->
                Hit(
                    h.materi.title + (h.page?.let { " · hal. $it" } ?: ""), h.snippet, Icons.Outlined.Book,
                ) {
                    h.materi.url?.let { u -> openMaterial(ctx, vm, nav, u, "materi/${h.materi.courseId}", h.materi.title, page = ((h.page ?: 1) - 1).coerceAtLeast(0)) }
                }
            },
            "Glosarium" to learn.terms.filter { has(it.term) || has(it.def) }.take(6).map { t ->
                Hit(t.term, t.def, Icons.Rounded.School) { nav.glossary(t.courseId) }
            },
            "Catatan" to notes.filter { has(it.title) || has(it.body) }.take(8).map { n ->
                Hit(n.title.ifBlank { "Catatan" }, snippet(n.body, k), Icons.Outlined.Edit) { nav.editor(n.id, null) }
            },
            "Mata kuliah" to d.courses.filter { has(it.nama) || has(it.dosen) }.take(6).map { c ->
                Hit(c.nama, c.dosen, CourseStyle.icon(c).icon) { nav.course(c.id) }
            },
            "Kartu belajar" to study.decks.flatMap { dk -> dk.cards.filter { has(it.q) || has(it.back) }.map { dk to it } }.take(6).map { (dk, c) ->
                Hit(c.q, dk.title, Icons.Rounded.Quiz) { nav.study() }
            },
            "Chat AI" to chats.take(8).map { m ->
                Hit(snippet(m.text, k), if (m.role == "user") "kamu" else "Blek", Icons.Outlined.ChatBubbleOutline) {
                    vm.openThread(m.threadId)
                    nav.ai(null)
                }
            },
        ).filter { it.second.isNotEmpty() }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item { CircleIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Kembali", nav.pop) }
        item { ScreenTitle("Cari", "Tugas, materi (judul & isi), catatan, glosarium, kartu, dan chat") }
        item { SearchField(q, { q = it }, "Ketik minimal 2 huruf…") }
        when {
            k.length < 2 -> item { MascotNote("Cari apa saja: judul tugas, isi catatan, nama dosen, atau obrolan dengan Blek.", Pose.Baca) }
            groups.isEmpty() -> item {
                MascotNote(
                    if (searchingInside) "Mencari di isi materi…" else "Tidak ketemu \"$k\". Coba kata lain. Isi materi hanya dicari di file yang sudah diunduh.",
                    Pose.Mikir,
                )
            }
            else -> groups.forEachIndexed { gi, (label, hits) ->
                item(key = "h$label") { SectionTitle(label, hits.size.toString()) }
                item(key = "l$label") {
                    ListCard(Modifier.appear(gi)) {
                        hits.forEachIndexed { i, h ->
                            if (i > 0) RowDivider()
                            ListRow(
                                title = h.title, subtitle = h.sub, onClick = h.open,
                                leading = { Icon(h.icon, null, tint = Tok.Ink2, modifier = Modifier.size(22.dp)) },
                            )
                        }
                    }
                }
            }
        }
    }
}
