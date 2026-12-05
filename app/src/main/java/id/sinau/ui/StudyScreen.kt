package id.sinau.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.sinau.data.Deck
import id.sinau.data.Study
import id.sinau.data.StudyCard

/** Belajar & kuis: set kartu dari AI, diulang dengan jeda makin panjang untuk yang sudah dikuasai. */
@Composable
fun StudyScreen(vm: AppViewModel, nav: Nav) {
    val st by Study.state.collectAsStateWithLifecycle()
    val d by vm.data.collectAsStateWithLifecycle()
    var running by rememberSaveable { mutableStateOf<String?>(null) }
    var picking by remember { mutableStateOf(false) }
    val now = System.currentTimeMillis()

    val deck = st.decks.firstOrNull { it.id == running }
    if (deck != null) {
        Session(deck, onExit = { running = null })
        return
    }
    if (picking) MateriPicker(vm, onDismiss = { picking = false }) { m ->
        picking = false
        val course = d.byId[m.courseId]
        nav.ai(
            "Buat kuis dan kartu belajar dari materi [[materi:${m.courseId}/${m.id}]] \"${m.title}\"" +
                (course?.let { " (matkul ${it.nama}, matkul_id ${it.id})" } ?: "") +
                ". Baca isinya dulu, lalu panggil buat_kartu_belajar.",
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item { CircleIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Kembali", nav.pop) }
        val due = st.decks.sumOf { Study.dueCount(it, now) }
        item { ScreenTitle("Belajar & kuis", if (st.decks.isEmpty()) "Kartu dibuat AI dari isi materimu" else "$due kartu waktunya diulang") }
        item {
            FlatCard(color = Tok.Pink) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Buat dari materi", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Pilih file materi; Blek membaca isinya lalu menyusun soal pilihan ganda & kartu hafalan. Kamu yang menyetujui.",
                            style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2,
                        )
                        Spacer(Modifier.height(10.dp))
                        PillButton("Pilih materi", onClick = { picking = true }, icon = Icons.Rounded.AutoAwesome, primary = true)
                    }
                    Blek(Pose.Baca, 88.dp)
                }
            }
        }
        if (st.decks.isEmpty()) {
            item { MascotNote("Belum ada kartu. Mulai dari satu materi yang paling bikin bingung.", Pose.Mikir) }
        } else {
            item { SectionTitle("Set kartu", st.decks.size.toString()) }
            items(st.decks, key = { it.id }) { dk ->
                DeckCard(dk, d.byId[dk.courseId ?: -1]?.nama, now, onStart = { running = dk.id }, onDelete = { Study.deleteDeck(dk.id) })
            }
        }
    }
}

@Composable
private fun DeckCard(dk: Deck, course: String?, now: Long, onStart: () -> Unit, onDelete: () -> Unit) {
    var confirm by remember { mutableStateOf(false) }
    if (confirm) AlertDialog(
        onDismissRequest = { confirm = false },
        containerColor = Tok.Paper,
        title = { Text("Hapus \"${dk.title}\"?") },
        text = { Text("${dk.cards.size} kartu dan riwayat latihannya akan dihapus.") },
        confirmButton = { TextButton(onClick = { confirm = false; onDelete() }) { Text("Hapus", color = Tok.PinkInk) } },
        dismissButton = { TextButton(onClick = { confirm = false }) { Text("Batal", color = Tok.Ink) } },
    )
    val mastered = dk.cards.count { it.box >= 3 }
    val due = Study.dueCount(dk, now)
    FlatCard(onClick = onStart) {
        Row(verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f)) {
                Text(dk.title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(
                    listOfNotNull(course, "${dk.cards.size} kartu", if (due > 0) "$due perlu diulang" else "semua aman dulu").joinToString(" · "),
                    style = MaterialTheme.typography.labelMedium, color = Tok.Ink3,
                )
            }
            Box(Modifier.size(36.dp).clip(CircleShape).clickable { confirm = true }, contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.Delete, "Hapus set", tint = Tok.Ink3, modifier = Modifier.size(20.dp))
            }
        }
        Spacer(Modifier.height(10.dp))
        HBar(if (dk.cards.isEmpty()) 0f else mastered.toFloat() / dk.cards.size, Tok.Green, Tok.CardMuted, height = 8.dp)
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("$mastered dari ${dk.cards.size} dikuasai", style = MaterialTheme.typography.labelMedium, color = Tok.Ink2, modifier = Modifier.weight(1f))
            PillButton(if (due > 0) "Ulangi $due" else "Latihan lagi", onClick = onStart, primary = due > 0,
                container = if (due > 0) null else Tok.Card, content = if (due > 0) null else Tok.Ink)
        }
    }
}

/** Sesi latihan: kartu jatuh tempo dulu, maks 20 kartu. */
@Composable
private fun Session(deck: Deck, onExit: () -> Unit) {
    val queue = remember(deck.id) {
        val now = System.currentTimeMillis()
        (deck.cards.filter { it.due <= now }.shuffled() + deck.cards.filter { it.due > now }.sortedBy { it.box }).take(20)
    }
    var idx by rememberSaveable(deck.id) { mutableStateOf(0) }
    var score by rememberSaveable(deck.id) { mutableStateOf(0) }

    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CircleIconButton(Icons.Rounded.Close, "Selesai", onExit)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(deck.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (idx < queue.size) Text("Kartu ${idx + 1} dari ${queue.size}", style = MaterialTheme.typography.labelMedium, color = Tok.Ink3)
            }
        }
        Spacer(Modifier.height(10.dp))
        ProgressSegments(idx, queue.size, Tok.Ink, Tok.CardMuted, height = 6.dp)
        Spacer(Modifier.height(16.dp))
        AnimatedContent(
            targetState = idx,
            transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(120)) },
            label = "kartu",
            modifier = Modifier.weight(1f),
        ) { i ->
            val card = queue.getOrNull(i)
            if (card == null) {
                Summary(score, queue.size, onAgain = { idx = 0; score = 0 }, onExit = onExit)
            } else if (card.isChoice) {
                ChoiceCard(card) { ok ->
                    Study.grade(deck.id, card.id, ok)
                    if (ok) score++
                    idx++
                }
            } else {
                FlipCard(card) { ok ->
                    Study.grade(deck.id, card.id, ok)
                    if (ok) score++
                    idx++
                }
            }
        }
    }
}

@Composable
private fun ChoiceCard(card: StudyCard, onNext: (Boolean) -> Unit) {
    var picked by remember(card.id) { mutableStateOf<Int?>(null) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Tag("Pilihan ganda", Tok.BlueSoft, Tok.BlueInk)
        Spacer(Modifier.height(10.dp))
        Text(card.q, style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(16.dp))
        card.options.forEachIndexed { i, opt ->
            val p = picked
            val bg = when {
                p == null -> Tok.Surface
                i == card.answer -> Tok.Green
                i == p -> Tok.Pink
                else -> Tok.Surface
            }
            Row(
                Modifier.fillMaxWidth().padding(vertical = 4.dp).clip(RoundedCornerShape(18.dp)).background(bg)
                    .clickable(enabled = p == null) { picked = i }.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(28.dp).clip(CircleShape).background(Tok.Card), contentAlignment = Alignment.Center) {
                    when {
                        p != null && i == card.answer -> Icon(Icons.Rounded.Check, null, modifier = Modifier.size(16.dp))
                        p != null && i == p -> Icon(Icons.Rounded.Close, null, modifier = Modifier.size(16.dp))
                        else -> Text("${'A' + i}", style = MaterialTheme.typography.labelLarge)
                    }
                }
                Spacer(Modifier.width(12.dp))
                Text(opt, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
            }
        }
        val p = picked
        if (p != null) {
            Spacer(Modifier.height(12.dp))
            Text(
                if (p == card.answer) "Benar!" else "Kurang tepat. Jawabannya ${'A' + card.answer}.",
                style = MaterialTheme.typography.titleMedium, color = if (p == card.answer) Tok.GreenInk else Tok.PinkInk,
            )
            card.explain?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2) }
            Spacer(Modifier.height(14.dp))
            PillButton("Lanjut", onClick = { onNext(p == card.answer) }, primary = true, large = true, modifier = Modifier.fillMaxWidth())
        }
    }
}

/** Kartu hafalan: ketuk untuk membalik (animasi sekali), lalu nilai sendiri Lupa/Ingat. */
@Composable
private fun FlipCard(card: StudyCard, onNext: (Boolean) -> Unit) {
    var flipped by remember(card.id) { mutableStateOf(false) }
    val reduced = rememberReducedMotion()
    val rot by animateFloatAsState(if (flipped) 180f else 0f, tween(if (reduced) 0 else 420), label = "balik")
    Column(Modifier.fillMaxSize()) {
        Tag("Kartu hafalan", Tok.GreenSoft, Tok.GreenInk)
        Spacer(Modifier.height(12.dp))
        Box(
            Modifier.fillMaxWidth().weight(1f)
                .graphicsLayer { rotationY = rot; cameraDistance = 12f * density }
                .clip(RoundedCornerShape(28.dp)).background(if (rot <= 90f) Tok.Blue else Tok.Green)
                .clickable { flipped = !flipped }.padding(24.dp),
            contentAlignment = Alignment.Center,
        ) {
            val back = rot > 90f
            Column(
                Modifier.graphicsLayer { rotationY = if (back) 180f else 0f }.verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(if (back) card.back.orEmpty() else card.q, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
                if (back) card.explain?.let {
                    Spacer(Modifier.height(10.dp))
                    Text(it, style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2, textAlign = TextAlign.Center)
                }
                if (!back) {
                    Spacer(Modifier.height(14.dp))
                    Text("Ketuk untuk melihat jawaban", style = MaterialTheme.typography.labelMedium, color = Tok.Ink2)
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        if (flipped) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PillButton("Lupa", onClick = { onNext(false) }, container = Tok.Pink, content = Tok.Ink, large = true, modifier = Modifier.weight(1f))
                PillButton("Ingat", onClick = { onNext(true) }, primary = true, large = true, modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun Summary(score: Int, total: Int, onAgain: () -> Unit, onExit: () -> Unit) {
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Blek(if (total > 0 && score * 100 / total >= 70) Pose.Senang else Pose.Mikir, 160.dp)
        Spacer(Modifier.height(12.dp))
        Text("$score dari $total benar", style = MaterialTheme.typography.headlineSmall)
        Text(
            if (total > 0 && score == total) "Sempurna! Kartu ini akan muncul lagi beberapa hari lagi."
            else "Yang salah muncul lagi 10 menit lagi; yang benar diulang makin jarang.",
            style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2, textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(20.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PillButton("Ulangi", onClick = onAgain, container = Tok.Surface, content = Tok.Ink)
            PillButton("Selesai", onClick = onExit, primary = true)
        }
    }
}

/** Pilih satu file materi (untuk dibuat kuis). */
@Composable
fun MateriPicker(vm: AppViewModel, onDismiss: () -> Unit, courseId: Int? = null, onPick: (id.sinau.data.Materi) -> Unit) {
    val d by vm.data.collectAsStateWithLifecycle()
    val materi by vm.materi.collectAsStateWithLifecycle()
    var q by remember { mutableStateOf("") }
    val shown = remember(materi, q) {
        materi.filter { it.url != null && (courseId == null || it.courseId == courseId) }
            .filter { q.isBlank() || it.title.contains(q, true) || d.byId[it.courseId]?.nama?.contains(q, true) == true }
            .sortedByDescending { it.date ?: 0L }.take(60)
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Tok.Paper,
        title = { Text("Pilih materi", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column {
                SearchField(q, { q = it }, "Cari judul atau matkul…")
                Spacer(Modifier.height(8.dp))
                if (shown.isEmpty()) Text("Belum ada materi. Tarik dulu di tab Materi.", style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2)
                LazyColumn(Modifier.heightIn(max = 380.dp)) {
                    items(shown, key = { "${it.courseId}/${it.id}" }) { m ->
                        Column(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable { onPick(m) }
                                .padding(vertical = 10.dp, horizontal = 6.dp),
                        ) {
                            Text(m.title, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text(d.byId[m.courseId]?.nama.orEmpty(), style = MaterialTheme.typography.labelMedium, color = Tok.Ink3)
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Tutup", color = Tok.Ink) } },
    )
}
