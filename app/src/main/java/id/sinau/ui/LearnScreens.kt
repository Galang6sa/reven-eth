package id.sinau.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Book
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.sinau.data.Deck
import id.sinau.data.Learn
import id.sinau.data.Materi
import id.sinau.data.Planner
import id.sinau.data.Study
import id.sinau.data.StudyCard
import id.sinau.data.Term

// =====================================================================
// Glosarium per matkul
// =====================================================================

/** Materi sumber sebuah istilah: dari kode "courseId/id", atau dari judul sumber di matkul yang sama. */
private fun sourceMateri(t: Term, materi: List<Materi>): Materi? =
    t.materi?.let { k -> materi.firstOrNull { "${it.courseId}/${it.id}" == k } }
        ?: t.source?.let { s -> materi.firstOrNull { it.url != null && (t.courseId == null || it.courseId == t.courseId) && it.title.equals(s, true) } }

@Composable
fun GlossaryScreen(vm: AppViewModel, nav: Nav, courseId: Int?) {
    val ctx = LocalContext.current
    val st by Learn.state.collectAsStateWithLifecycle()
    val d by vm.data.collectAsStateWithLifecycle()
    val materi by vm.materi.collectAsStateWithLifecycle()
    var q by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf(courseId) }
    var picking by remember { mutableStateOf(false) }
    var removing by remember { mutableStateOf<Term?>(null) }
    val course = filter?.let { d.byId[it] }
    val all = remember(st.terms, filter) {
        st.terms.filter { filter == null || it.courseId == filter }.sortedBy { it.term.lowercase() }
    }
    val shown = remember(all, q) {
        if (q.isBlank()) all else all.filter { it.term.contains(q, true) || it.def.contains(q, true) }
    }
    val withTerms = remember(st.terms, d.courses) { d.courses.filter { c -> st.terms.any { it.courseId == c.id } } }

    if (picking) MateriPicker(vm, onDismiss = { picking = false }, courseId = filter) { m ->
        picking = false
        val c = d.byId[m.courseId]
        nav.ai(
            "Buat glosarium dari materi [[materi:${m.courseId}/${m.id}]] \"${m.title}\"" +
                (c?.let { " (matkul ${it.nama}, matkul_id ${it.id})" } ?: "") +
                ". Baca semua bagiannya dengan baca_materi, lalu panggil usulkan_glosarium dengan sumber \"${m.title}\", " +
                "materi \"${m.courseId}/${m.id}\", dan halaman tiap istilah.",
        )
    }
    removing?.let { t ->
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { removing = null },
            containerColor = Tok.Paper,
            title = { Text("Hapus \"${t.term}\"?", style = MaterialTheme.typography.titleLarge) },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = {
                    Learn.deleteTerm(t.id)
                    removing = null
                }) { Text("Hapus", color = Tok.Ink) }
            },
            dismissButton = { androidx.compose.material3.TextButton(onClick = { removing = null }) { Text("Batal", color = Tok.Ink2) } },
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { CircleIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Kembali", nav.pop) }
        item { ScreenTitle("Glosarium", "${course?.nama ?: "Semua matkul"} · ${all.size} istilah") }
        if (withTerms.size > 1 || (filter != null && withTerms.isNotEmpty())) {
            item {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ChoiceChip("Semua", filter == null) { filter = null }
                    withTerms.forEach { c -> ChoiceChip(c.nama, filter == c.id) { filter = c.id } }
                }
            }
        }
        item {
            FlatCard(color = Tok.Pink) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Buat dari materi", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Blek membaca materi lalu mengusulkan istilah penting beserta artinya dan halaman sumbernya. Kamu yang menyetujui.",
                            style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2,
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Blek(Pose.Baca, 76.dp)
                }
                Spacer(Modifier.height(12.dp))
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PillButton("Pilih materi", onClick = { picking = true }, icon = Icons.Rounded.AutoAwesome)
                    if (all.isNotEmpty()) {
                        PillButton("Jadikan kartu hafalan", icon = Icons.Rounded.Quiz, container = Tok.Card, content = Tok.Ink, onClick = {
                            val cards = all.take(80).mapIndexed { i, t -> StudyCard(id = "g$i", q = t.term, back = t.def) }
                            Study.addDeck(
                                Deck(
                                    Planner.newId("d"), "Glosarium ${course?.nama ?: "semua matkul"}", filter, "Glosarium",
                                    System.currentTimeMillis(), cards,
                                )
                            )
                            vm.message.value = "${cards.size} kartu hafalan dibuat. Buka Materi → Belajar & kuis."
                        })
                    }
                }
            }
        }
        if (all.isNotEmpty()) item { SearchField(q, { q = it }, "Cari istilah atau arti…") }
        if (shown.isEmpty()) {
            item {
                MascotNote(
                    if (all.isEmpty()) "Belum ada istilah. Mulai dari satu materi yang penuh istilah baru."
                    else "Tidak ada yang cocok.",
                    Pose.Mikir,
                )
            }
        } else {
            val groups = shown.groupBy { t -> t.term.trim().firstOrNull()?.uppercaseChar()?.takeIf { it.isLetter() } ?: '#' }
            groups.forEach { (letter, list) ->
                item(key = "h-$letter") {
                    Text(letter.toString(), style = MaterialTheme.typography.titleLarge, color = Tok.Ink3, modifier = Modifier.padding(start = 4.dp, top = 4.dp))
                }
                items(list, key = { it.id }) { t ->
                    val src = remember(t, materi) { sourceMateri(t, materi) }
                    TermCard(
                        t,
                        courseName = if (filter == null) t.courseId?.let { d.byId[it]?.nama } else null,
                        onSource = src?.url?.let { url ->
                            { openMaterial(ctx, vm, nav, url, "materi/${src.courseId}", src.title, page = ((t.page ?: 1) - 1).coerceAtLeast(0)) }
                        },
                        onDelete = { removing = t },
                    )
                }
            }
        }
    }
}

@Composable
private fun TermCard(t: Term, courseName: String?, onSource: (() -> Unit)?, onDelete: () -> Unit) {
    FlatCard(padding = PaddingValues(16.dp)) {
        Row(verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f)) {
                Text(t.term, style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(2.dp))
                Text(t.def, style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2)
            }
            Box(
                Modifier.size(36.dp).clip(CircleShape).clickable(onClick = onDelete),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Outlined.Delete, "Hapus istilah", tint = Tok.Ink3, modifier = Modifier.size(18.dp)) }
        }
        val meta = listOfNotNull(courseName, t.source?.let { s -> s + (t.page?.let { " · hal. $it" } ?: "") })
        if (meta.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    meta.joinToString(" · "), style = MaterialTheme.typography.labelMedium,
                    color = if (onSource != null) Tok.Ink else Tok.Ink3, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false).clip(CircleShape)
                        .then(if (onSource != null) Modifier.background(Tok.BlueSoft).clickable(onClick = onSource) else Modifier)
                        .padding(horizontal = if (onSource != null) 10.dp else 0.dp, vertical = 4.dp),
                )
            }
        }
    }
}

// =====================================================================
// Mode persiapan UTS/UAS
// =====================================================================

/** Materi yang relevan untuk ujian: UTS = materi sampai tanggal ujian, UAS = semua. Urut dari yang terlama. */
fun prepMateri(e: id.sinau.data.Exam, materi: List<Materi>): List<Materi> =
    materi.filter { it.courseId == e.courseId && it.url != null }
        .filter { m -> e.jenis == 2 || e.start == null || m.date == null || m.date <= e.start }
        .sortedBy { it.date ?: Long.MAX_VALUE }

@Composable
fun PrepScreen(vm: AppViewModel, nav: Nav, examId: Int) {
    val d by vm.data.collectAsStateWithLifecycle()
    val materi by vm.materi.collectAsStateWithLifecycle()
    val learn by Learn.state.collectAsStateWithLifecycle()
    val study by Study.state.collectAsStateWithLifecycle()
    val notes by vm.notes.collectAsStateWithLifecycle()
    val now by vm.now.collectAsStateWithLifecycle()
    val ctx = LocalContext.current
    val e = d.exams.firstOrNull { it.id == examId }
    if (e == null) {
        Column(Modifier.fillMaxSize().statusBarsPadding().padding(16.dp)) {
            CircleIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Kembali", nav.pop)
            Spacer(Modifier.height(12.dp))
            MascotNote("Data ujian tidak ditemukan. Tarik sinkron di Beranda.", Pose.Panik)
        }
        return
    }
    val c = d.byId[e.courseId]
    val name = c?.nama ?: "Ujian"
    val label = if (e.jenis == 2) "UAS" else "UTS"
    val key = "e${e.id}"
    val files = remember(e, materi) { prepMateri(e, materi) }
    val read = learn.read[key].orEmpty()
    val doneCount = files.count { "${it.courseId}/${it.id}" in read }
    val decks = study.decks.filter { it.courseId == e.courseId }
    val due = decks.sumOf { Study.dueCount(it) }
    val terms = learn.terms.count { it.courseId == e.courseId }
    val courseNotes = notes.count { it.courseId == e.courseId }
    val start = e.start?.let(::at)
    val days = start?.let { java.time.temporal.ChronoUnit.DAYS.between(now.toLocalDate(), it.toLocalDate()) }
    val refs = files.takeLast(12).joinToString("; ") { "[[materi:${it.courseId}/${it.id}]]" }

    LazyColumn(
        modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item { CircleIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Kembali", nav.pop) }
        item {
            FlatCard(color = Tok.Blue, padding = PaddingValues(22.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Tag("Persiapan $label", Tok.Ink, Tok.OnInk)
                        Spacer(Modifier.height(10.dp))
                        Text(name, style = MaterialTheme.typography.headlineSmall)
                        start?.let {
                            Text(
                                "${dayName(it.toLocalDate())}, ${dateLabel(it.toLocalDate())} ${it.format(hm)}" + (e.room?.let { r -> " · $r" } ?: ""),
                                style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2,
                            )
                        }
                    }
                    Blek(if (days != null && days <= 2) Pose.Panik else Pose.Mikir, 72.dp)
                }
                Spacer(Modifier.height(14.dp))
                Text(
                    when {
                        days == null -> "Jadwal belum ada"
                        days < 0 -> "Ujian sudah lewat"
                        days == 0L -> "Hari ini!"
                        else -> "H-$days"
                    },
                    style = MaterialTheme.typography.displaySmall,
                )
                if (files.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    Text("$doneCount dari ${files.size} materi sudah dibaca", style = MaterialTheme.typography.labelLarge, color = Tok.Ink2)
                    Spacer(Modifier.height(6.dp))
                    Box(Modifier.fillMaxWidth().height(10.dp).clip(CircleShape).background(Tok.BlueSoft)) {
                        Box(
                            Modifier.fillMaxWidth(if (files.isEmpty()) 0f else doneCount.toFloat() / files.size)
                                .fillMaxHeight().clip(CircleShape).background(Tok.Ink),
                        )
                    }
                }
            }
        }

        item { SectionTitle("Rencana belajar") }
        item {
            FlatCard {
                Text("Susun rencana sampai hari ujian", style = MaterialTheme.typography.titleMedium)
                Text(
                    "AI melihat waktu kosongmu dan materi yang belum dibaca, lalu mengusulkan to-do harian. Kamu yang menyetujui.",
                    style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2,
                )
                Spacer(Modifier.height(12.dp))
                PillButton("Susun dengan AI", icon = Icons.Rounded.AutoAwesome, onClick = {
                    val unread = files.filter { "${it.courseId}/${it.id}" !in read }.takeLast(12)
                    nav.ai(
                        "Bantu aku persiapan $label $name (matkul_id ${e.courseId})" +
                            (start?.let { " pada ${it.toLocalDate()} jam ${it.format(hm)}" } ?: "") + ". " +
                            (if (unread.isNotEmpty()) "Materi yang belum kubaca: " + unread.joinToString("; ") { "[[materi:${it.courseId}/${it.id}]]" } + ". " else "") +
                            "Cek slot_kosong dari hari ini sampai sehari sebelum ujian, lalu usulkan to-do harian dengan tambah_todo " +
                            "(satu atau dua materi per hari, tenggat di hari itu). Sisakan hari terakhir untuk latihan soal & mengulang.",
                    )
                })
            }
        }

        item { SectionTitle("Materi", if (files.isEmpty()) null else "$doneCount/${files.size}") }
        if (files.isEmpty()) {
            item { MascotNote("Belum ada materi untuk matkul ini. Tarik dulu di tab Materi.", Pose.Tidur) }
        } else {
            item {
                ListCard {
                    files.forEachIndexed { i, m ->
                        if (i > 0) RowDivider()
                        val mk = "${m.courseId}/${m.id}"
                        val done = mk in read
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                Modifier.size(28.dp).clip(RoundedCornerShape(9.dp))
                                    .background(if (done) Tok.Ink else Tok.Card)
                                    .clickable { Learn.setRead(key, mk, !done) },
                                contentAlignment = Alignment.Center,
                            ) { if (done) Icon(Icons.Rounded.Check, "Sudah dibaca", tint = Tok.OnInk, modifier = Modifier.size(18.dp)) }
                            Spacer(Modifier.width(12.dp))
                            Column(
                                Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).clickable {
                                    m.url?.let { u -> openMaterial(ctx, vm, nav, u, "materi/${m.courseId}", m.title) }
                                },
                            ) {
                                Text(
                                    m.title, style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis,
                                    color = if (done) Tok.Ink3 else Tok.Ink,
                                )
                                m.date?.let { Text(dateLabel(at(it).toLocalDate()), style = MaterialTheme.typography.labelMedium, color = Tok.Ink3) }
                            }
                        }
                    }
                }
            }
        }

        item { SectionTitle("Latihan & bahan") }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                PrepTile(
                    Icons.Rounded.Quiz, "Kartu belajar",
                    if (decks.isEmpty()) "Belum ada set untuk matkul ini" else "${decks.size} set · $due waktunya diulang",
                ) { nav.study() }
                PrepTile(Icons.Rounded.AutoAwesome, "Kuis campuran dari AI", "15 soal dari beberapa materi sekaligus") {
                    nav.ai(
                        "Buat kuis campuran 15 soal pilihan ganda untuk persiapan $label $name (matkul_id ${e.courseId})" +
                            (if (refs.isNotEmpty()) " dari materi: $refs" else "") +
                            ". Baca materinya dulu, ambil topik yang paling mungkin keluar, lalu panggil buat_kartu_belajar.",
                    )
                }
                PrepTile(Icons.Rounded.Book, "Glosarium", if (terms == 0) "Belum ada istilah" else "$terms istilah") { nav.glossary(e.courseId) }
                PrepTile(Icons.Rounded.Book, "Catatan matkul", if (courseNotes == 0) "Belum ada catatan" else "$courseNotes catatan") {
                    nav.course(e.courseId, CourseTab.Catatan)
                }
                PrepTile(Icons.Rounded.AutoAwesome, "Tanya AI", "Topik yang mungkin keluar, penjelasan, contoh soal") {
                    nav.ai("Aku persiapan $label $name (matkul_id ${e.courseId}). Dari materinya, topik apa saja yang paling penting dan contoh soalnya seperti apa?")
                }
            }
        }
    }
}

@Composable
private fun PrepTile(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, sub: String, onClick: () -> Unit) {
    FlatCard(onClick = onClick, padding = PaddingValues(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(40.dp).clip(CircleShape).background(Tok.Card), contentAlignment = Alignment.Center) {
                Icon(icon, null, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(sub, style = MaterialTheme.typography.bodySmall, color = Tok.Ink2)
            }
        }
    }
}
