package id.sinau.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.NoteAdd
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.StopCircle
import androidx.compose.material.icons.rounded.ThumbDown
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.sinau.ai.ChatMsg
import id.sinau.ai.SourceRef
import id.sinau.ai.StudyBlock
import id.sinau.data.AiStore
import id.sinau.data.ChatThread
import java.time.ZonedDateTime

private fun copyText(ctx: Context, text: String) {
    val cm = ctx.getSystemService(ClipboardManager::class.java)
    cm.setPrimaryClip(ClipData.newPlainText("Jawaban Blek", text))
    Toast.makeText(ctx, "Disalin.", Toast.LENGTH_SHORT).show()
}

/** Teks jawaban tanpa sintaks tautan internal, untuk disalin/dibagikan. */
private fun shareable(text: String) = text.replace(Regex("""\[([^\]]+)]\(sinau:[^)]+\)"""), "$1")

@Composable
fun AiScreen(vm: AppViewModel, nav: Nav, initialPrompt: String?, courseId: Int? = null) {
    val chat by vm.chat.collectAsStateWithLifecycle()
    val status by vm.aiStatus.collectAsStateWithLifecycle()
    val stream by vm.streamText.collectAsStateWithLifecycle()
    val cfg by vm.aiConfig.collectAsStateWithLifecycle()
    val threads by vm.threads.collectAsStateWithLifecycle()
    val currentId by vm.threadId.collectAsStateWithLifecycle()
    val focus by vm.chatCourse.collectAsStateWithLifecycle()
    val store by AiStore.state.collectAsStateWithLifecycle()
    val speaking by Speaker.speaking.collectAsStateWithLifecycle()
    val d by vm.data.collectAsStateWithLifecycle()
    val now by vm.now.collectAsStateWithLifecycle()
    val ctx = LocalContext.current
    var input by rememberSaveable { mutableStateOf("") }
    var showHistory by rememberSaveable { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    var editQuick by remember { mutableStateOf(false) }
    var feedbackFor by remember { mutableStateOf<Int?>(null) }
    val listState = rememberLazyListState()
    val course = focus?.let { d.byId[it] }

    // Pertanyaan dari layar lain (tugas, matkul) selalu dibuka sebagai percakapan baru.
    LaunchedEffect(initialPrompt, courseId) {
        if (!initialPrompt.isNullOrBlank()) {
            vm.newChat(courseId)
            vm.sendAi(initialPrompt)
        } else if (courseId != null && vm.chatCourse.value != courseId) {
            vm.newChat(courseId)
        }
    }
    DisposableEffect(Unit) { onDispose { Speaker.stop() } }
    // Ikuti jawaban yang sedang ditulis tanpa animasi berulang (lompat langsung ke bawah).
    val streamLen = stream?.length ?: 0
    LaunchedEffect(chat.size, status, streamLen / 200) {
        val count = (if (chat.isEmpty()) 1 else 0) + chat.size + (if (status != null) 1 else 0)
        if (count > 0) listState.scrollToItem(count - 1, scrollOffset = Int.MAX_VALUE / 2)
    }

    if (editQuick) QuickEditDialog { editQuick = false }
    feedbackFor?.let { idx ->
        FeedbackDialog(
            onDismiss = { feedbackFor = null },
            onOnlyRate = {
                vm.rate(idx, -1)
                feedbackFor = null
            },
            onImprove = { reason ->
                feedbackFor = null
                vm.improve(idx, reason)
            },
        )
    }

    Column(Modifier.fillMaxSize().background(Tok.Paper).statusBarsPadding().navigationBarsPadding().imePadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            CircleIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Kembali", nav.pop)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("Asisten", style = MaterialTheme.typography.titleLarge)
                Text(
                    when {
                        !cfg.ready -> "belum diatur"
                        course != null -> "Khusus ${course.nama}"
                        else -> cfg.model + if (cfg.saver) " · hemat" else ""
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = Tok.Ink3, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = if (course != null) Modifier.clickable { nav.course(course.id) } else Modifier,
                )
            }
            CircleIconButton(
                Icons.Rounded.History, "Riwayat chat", { showHistory = !showHistory },
                bg = if (showHistory) Tok.Pink else Tok.Surface,
            )
            Spacer(Modifier.width(8.dp))
            if (chat.isNotEmpty()) {
                CircleIconButton(Icons.Rounded.Edit, "Percakapan baru", { vm.newChat(focus); showHistory = false })
                Spacer(Modifier.width(8.dp))
            }
            Box {
                CircleIconButton(Icons.Rounded.MoreVert, "Menu lain", { menu = true })
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }, containerColor = Tok.Paper) {
                    if (chat.size >= 4) DropdownMenuItem(text = { Text("Ringkas obrolan ini") }, onClick = { menu = false; vm.summarizeChat() })
                    if (course != null) DropdownMenuItem(text = { Text("Chat umum (semua matkul)") }, onClick = { menu = false; vm.newChat(null) })
                    DropdownMenuItem(text = { Text("Riwayat aksi AI") }, onClick = { menu = false; nav.aiLog() })
                    DropdownMenuItem(text = { Text("Memori Blek") }, onClick = { menu = false; nav.memory() })
                    DropdownMenuItem(text = { Text("Atur tanya cepat") }, onClick = { menu = false; editQuick = true })
                    DropdownMenuItem(
                        text = { Text("Pengaturan AI") },
                        leadingIcon = { Icon(Icons.Outlined.Settings, null) },
                        onClick = { menu = false; nav.settings() },
                    )
                }
            }
        }
        if (showHistory) {
            HistoryList(
                vm, threads, currentId, now, d, store.threads,
                modifier = Modifier.weight(1f),
                onOpen = { vm.openThread(it); showHistory = false },
                onDelete = { vm.deleteThread(it) },
                onDeleteAll = { vm.deleteAllThreads() },
                onNew = { vm.newChat(focus); showHistory = false },
            )
        } else {
            LazyColumn(
                Modifier.weight(1f).fillMaxWidth(),
                state = listState,
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (chat.isEmpty()) item {
                    val recent = threads.filter { t -> focus == null || store.threads[t.id.toString()]?.courseId == focus }.take(3)
                    Intro(
                        cfg.ready, recent, now, course?.nama, AiStore.quick(),
                        onSetup = { nav.settings() }, onPick = { vm.sendAi(it) }, onResume = { vm.openThread(it) },
                        onEditQuick = { editQuick = true },
                    )
                }
                itemsIndexed(chat) { i, m ->
                    val isLast = i == chat.lastIndex && status == null
                    Bubble(
                        m, last = isLast,
                        rating = store.ratings[m.id.toString()] ?: 0,
                        speaking = speaking == m.id && m.id > 0,
                        onAccept = { vm.acceptBlocks(i) },
                        onDecide = { a, ok -> vm.decideAction(i, a, ok) },
                        onUndo = { a -> vm.undoAction(i, a) },
                        onApproveAll = { vm.approveAll(i) },
                        onSource = { r -> openSource(ctx, vm, nav, r) },
                        onLink = { url -> openSinauLink(ctx, vm, nav, url) },
                        onSuggest = { s -> vm.sendAi(s) },
                        onDoc = { dref -> openChatDoc(ctx, nav, dref) },
                        onCopy = { copyText(ctx, shareable(m.text)) },
                        onSpeak = { if (speaking == m.id) Speaker.stop() else Speaker.speak(ctx, m.id, m.text) },
                        onShare = {
                            val intent = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, shareable(m.text))
                            runCatching { ctx.startActivity(Intent.createChooser(intent, "Bagikan jawaban")) }
                        },
                        onSave = { vm.saveAnswerAsNote(i) },
                        onRegenerate = if (isLast && status == null) ({ vm.regenerate() }) else null,
                        onRate = { v ->
                            if (v < 0) feedbackFor = i
                            else vm.rate(i, if ((store.ratings[m.id.toString()] ?: 0) == v) 0 else v)
                            Unit
                        },
                    )
                }
                status?.let { s ->
                    item {
                        val live = stream
                        if (live.isNullOrBlank()) Thinking(s)
                        else StreamingBubble(live)
                    }
                }
            }
            Composer(
                vm, input, { input = it }, enabled = status == null,
                onStop = if (status != null) ({ vm.stopAi() }) else null,
                quick = AiStore.quick(),
                onEditQuick = { editQuick = true },
            ) {
                vm.sendAi(input)
                input = ""
            }
        }
    }
}

@Composable
private fun Intro(
    ready: Boolean,
    recent: List<ChatThread>,
    now: ZonedDateTime,
    courseName: String?,
    quick: List<String>,
    onSetup: () -> Unit,
    onPick: (String) -> Unit,
    onResume: (Long) -> Unit,
    onEditQuick: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        FlatCard(color = Tok.Anchor, padding = PaddingValues(22.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (courseName != null) "Tanya apa saja soal $courseName." else "Tanya apa saja soal kuliahmu.",
                    style = MaterialTheme.typography.headlineSmall,
                    color = Tok.OnAnchor, modifier = Modifier.weight(1f),
                )
                Box(Modifier.size(76.dp).clip(CircleShape).background(Tok.Pink), contentAlignment = Alignment.Center) {
                    Blek(Pose.Mikir, 64.dp, on = Tok.Pink)
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                if (courseName != null) "Percakapan ini fokus ke $courseName: tugas, materi, jadwal, dan catatannya."
                else "Aku Blek. Aku membaca jadwal, tugas, presensi, catatan, dan isi file materimu di Sinau. Aku tidak bisa presensi atau mengumpulkan tugas untukmu.",
                style = MaterialTheme.typography.bodyMedium, color = Tok.OnAnchorMuted,
            )
            if (!ready) {
                Spacer(Modifier.height(14.dp))
                PillButton("Atur AI dulu", onClick = onSetup, container = Tok.Pink, content = Tok.Ink)
            }
        }
        if (recent.isNotEmpty()) {
            Text("Lanjutkan", style = MaterialTheme.typography.labelLarge, color = Tok.Ink3, modifier = Modifier.padding(start = 4.dp, top = 4.dp))
            recent.forEach { t ->
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Tok.BlueSoft)
                        .clickable { onResume(t.id) }.padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(t.title, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(agoText(t.updatedAt, now), style = MaterialTheme.typography.labelMedium, color = Tok.Ink3)
                    }
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = Tok.Ink3)
                }
            }
        }
        if (ready) {
            Row(Modifier.padding(start = 4.dp, top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Tanya cepat", style = MaterialTheme.typography.labelLarge, color = Tok.Ink3, modifier = Modifier.weight(1f))
                Text(
                    "Atur", style = MaterialTheme.typography.labelLarge, color = Tok.Ink2,
                    modifier = Modifier.clip(CircleShape).clickable(onClick = onEditQuick).padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
            quick.forEach { s ->
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Tok.Surface)
                        .clickable { onPick(s) }.padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(s, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = Tok.Ink3)
                }
            }
        }
    }
}

@Composable
private fun Bubble(
    m: ChatMsg,
    last: Boolean,
    rating: Int,
    speaking: Boolean,
    onAccept: () -> Unit,
    onDecide: (Int, Boolean) -> Unit,
    onUndo: (Int) -> Unit,
    onApproveAll: () -> Unit,
    onSource: (SourceRef) -> Unit,
    onLink: (String) -> Unit,
    onSuggest: (String) -> Unit,
    onDoc: (id.sinau.ai.DocRef) -> Unit,
    onCopy: () -> Unit,
    onSpeak: () -> Unit,
    onShare: () -> Unit,
    onSave: () -> Unit,
    onRegenerate: (() -> Unit)?,
    onRate: (Int) -> Unit,
) {
    val mine = m.role == "user"
    val ex = m.extras
    Column(
        Modifier.fillMaxWidth(),
        horizontalAlignment = if (mine) Alignment.End else Alignment.Start,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (ex.images.isNotEmpty()) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { ex.images.forEach { p -> Thumb(p, 96) } }
        }
        ex.docs.forEach { dref -> DocChip(dref.name, onClick = { onDoc(dref) }) }
        val shape = if (mine) RoundedCornerShape(22.dp, 22.dp, 6.dp, 22.dp) else RoundedCornerShape(22.dp, 22.dp, 22.dp, 6.dp)
        if (mine) {
            SelectionContainer {
                Text(
                    m.text, style = MaterialTheme.typography.bodyLarge, color = Tok.OnInk,
                    modifier = Modifier.widthIn(max = 320.dp).clip(shape).background(Tok.Ink)
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                )
            }
        } else {
            SelectionContainer {
                MdView(
                    m.text,
                    modifier = Modifier.widthIn(max = 340.dp).clip(shape).background(Tok.Surface)
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    onLink = onLink,
                )
            }
        }
        // Usulan blok belajar format lama (chat dari versi sebelumnya).
        if (ex.actions.isEmpty()) m.proposal?.let { blocks -> ProposalCard(blocks, m.added, onAccept) }
        if (ex.actions.isNotEmpty()) ActionCards(ex.actions, onDecide, onApproveAll, onUndo)
        SourceChips(ex.sources, if (mine) "Disebut" else "Sumber", onSource)
        if (!mine && m.id > 0) {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                MiniAction(Icons.Rounded.ContentCopy, "Salin", onClick = onCopy)
                MiniAction(if (speaking) Icons.Rounded.StopCircle else Icons.Rounded.VolumeUp, if (speaking) "Berhenti membacakan" else "Bacakan", on = speaking, onClick = onSpeak)
                MiniAction(Icons.Rounded.Share, "Bagikan", onClick = onShare)
                MiniAction(Icons.Rounded.NoteAdd, "Simpan ke catatan", onClick = onSave)
                if (onRegenerate != null) MiniAction(Icons.Rounded.Refresh, "Ulangi jawaban", onClick = onRegenerate)
                MiniAction(Icons.Rounded.ThumbUp, "Membantu", on = rating > 0) { onRate(1) }
                MiniAction(Icons.Rounded.ThumbDown, "Kurang tepat", on = rating < 0) { onRate(-1) }
            }
        }
        if (!mine && last) SuggestionChips(ex.suggestions, onSuggest)
    }
}

@Composable
private fun MiniAction(icon: ImageVector, desc: String, on: Boolean = false, onClick: () -> Unit) {
    Box(
        Modifier.size(36.dp).clip(CircleShape).background(if (on) Tok.Ink else androidx.compose.ui.graphics.Color.Transparent)
            .clickable(onClickLabel = desc, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, desc, tint = if (on) Tok.OnInk else Tok.Ink3, modifier = Modifier.size(18.dp)) }
}

/** Jawaban yang sedang ditulis AI (streaming). */
@Composable
private fun StreamingBubble(text: String) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        MdView(
            text,
            modifier = Modifier.widthIn(max = 340.dp).clip(RoundedCornerShape(22.dp, 22.dp, 22.dp, 6.dp))
                .background(Tok.Surface).padding(horizontal = 16.dp, vertical = 12.dp),
        )
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 6.dp)) {
            Blek(Pose.Baca, 32.dp, animate = false, tappable = false)
            Spacer(Modifier.width(6.dp))
            Text("menulis…", style = MaterialTheme.typography.labelMedium, color = Tok.Ink3)
        }
    }
}

@Composable
private fun ProposalCard(blocks: List<StudyBlock>, added: Boolean, onAccept: () -> Unit) {
    FlatCard(Modifier.widthIn(max = 340.dp), color = Tok.Blue) {
        Text("Usulan blok belajar", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(8.dp))
        blocks.forEach { b ->
            val s = at(b.start)
            val e = at(b.end)
            Row(Modifier.padding(vertical = 4.dp)) {
                Text(
                    "${dayName(s.toLocalDate(), short = true)} ${dateLabel(s.toLocalDate())}\n${s.format(hm)}–${e.format(hm)}",
                    style = MaterialTheme.typography.labelMedium, color = Tok.Ink2, modifier = Modifier.width(96.dp),
                )
                Text(b.title, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            }
        }
        Spacer(Modifier.height(10.dp))
        if (added) Tag("Sudah di kalender ✓", Tok.Ink, Tok.OnInk)
        else PillButton("Tambah ke kalender", onClick = onAccept, icon = Icons.Outlined.CalendarMonth)
    }
}

@Composable
private fun Thinking(text: String) {
    Row(
        Modifier.clip(RoundedCornerShape(22.dp)).background(Tok.Surface).padding(start = 8.dp, end = 16.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Blek(Pose.Mikir, 44.dp, tappable = false)
        Spacer(Modifier.width(8.dp))
        CircularProgressIndicator(Modifier.size(16.dp), color = Tok.Ink, strokeWidth = 2.dp)
        Spacer(Modifier.width(10.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2)
    }
}

/** Daftar percakapan tersimpan (riwayat chat), bisa disaring per matkul dan diganti namanya. */
@Composable
private fun HistoryList(
    vm: AppViewModel,
    threads: List<ChatThread>,
    currentId: Long?,
    now: ZonedDateTime,
    d: AppData,
    metas: Map<String, id.sinau.data.ThreadMeta>,
    modifier: Modifier,
    onOpen: (Long) -> Unit,
    onDelete: (Long) -> Unit,
    onDeleteAll: () -> Unit,
    onNew: () -> Unit,
) {
    var confirmAll by remember { mutableStateOf(false) }
    var filter by rememberSaveable { mutableStateOf<Int?>(null) }
    var renaming by remember { mutableStateOf<ChatThread?>(null) }
    val courseIds = remember(threads, metas) { threads.mapNotNull { metas[it.id.toString()]?.courseId }.distinct() }
    val shown = threads.filter { t -> filter == null || metas[t.id.toString()]?.courseId == filter }
    renaming?.let { t ->
        var name by remember(t.id) { mutableStateOf(t.title) }
        AlertDialog(
            onDismissRequest = { renaming = null },
            containerColor = Tok.Paper,
            title = { Text("Ganti nama", style = MaterialTheme.typography.titleLarge) },
            text = {
                BasicTextField(
                    value = name, onValueChange = { name = it.take(60) }, singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = Tok.Ink), cursorBrush = SolidColor(Tok.Ink),
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Tok.Surface).padding(14.dp),
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    if (name.isNotBlank()) vm.renameThread(t.id, name.trim())
                    renaming = null
                }) { Text("Simpan", color = Tok.Ink) }
            },
            dismissButton = { TextButton(onClick = { renaming = null }) { Text("Batal", color = Tok.Ink2) } },
        )
    }
    LazyColumn(
        modifier.fillMaxWidth(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Riwayat chat", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                PillButton("Chat baru", onClick = onNew, icon = Icons.Rounded.Edit)
            }
        }
        if (courseIds.isNotEmpty()) {
            item {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ChoiceChip("Semua", filter == null) { filter = null }
                    courseIds.forEach { cid -> d.byId[cid]?.let { c -> ChoiceChip(c.nama, filter == cid) { filter = cid } } }
                }
            }
        }
        if (shown.isEmpty()) {
            item { MascotNote("Belum ada percakapan tersimpan. Semua chat baru otomatis tersimpan di HP ini.") }
        }
        shown.forEach { t ->
            item(key = t.id) {
                val cname = metas[t.id.toString()]?.courseId?.let { d.byId[it]?.nama }
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp))
                        .background(if (t.id == currentId) Tok.BlueSoft else Tok.Surface)
                        .clickable { onOpen(t.id) }.padding(start = 18.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(t.title, style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(
                            listOfNotNull(cname, agoText(t.updatedAt, now)).joinToString(" · "),
                            style = MaterialTheme.typography.labelMedium, color = Tok.Ink3,
                        )
                    }
                    Box(
                        Modifier.size(40.dp).clip(CircleShape).clickable { renaming = t },
                        contentAlignment = Alignment.Center,
                    ) { Icon(Icons.Rounded.Edit, "Ganti nama", tint = Tok.Ink3, modifier = Modifier.size(18.dp)) }
                    Box(
                        Modifier.size(40.dp).clip(CircleShape).clickable { onDelete(t.id) },
                        contentAlignment = Alignment.Center,
                    ) { Icon(Icons.Outlined.Delete, "Hapus", tint = Tok.Ink3, modifier = Modifier.size(20.dp)) }
                }
            }
        }
        if (threads.size > 1) {
            item {
                if (confirmAll) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PillButton("Ya, hapus semua", onClick = { onDeleteAll(); confirmAll = false }, container = Tok.Pink, content = Tok.Ink)
                        PillButton("Batal", onClick = { confirmAll = false }, primary = false)
                    }
                } else {
                    PillButton("Hapus semua riwayat", onClick = { confirmAll = true }, primary = false, icon = Icons.Outlined.Delete)
                }
            }
        }
    }
}
