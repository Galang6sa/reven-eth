# Update Sinau v0.8

Diterapkan otomatis oleh GitHub Actions (apply_update.py), lalu APK baru di-build ke Releases.
Berisi perubahan sejak v0.7 (commit "Terapkan update" terakhir di main).

Baru di v0.8:
- Mode gelap: Pengaturan > Tampilan > Tema (Ikuti HP / Terang / Gelap). Ganti tema langsung berlaku tanpa membuka ulang app.
  Di mode gelap Blek hitam otomatis jadi Blek terang bermuka hitam, ikon status bar ikut tema.
- Warna kartu Beranda dirapikan, satu warna satu arti: biru = kuliah, hijau = presensi/kehadiran aman,
  pink = mendesak (pink muda = deadline belum mendesak), hitam = ringkasan AI, netral = statistik.
- Dashboard kehadiran (ketuk kartu Kehadiran di Beranda atau "Detail"): total semua matkul, jumlah matkul aman/waspada/lewat batas,
  tren 8 minggu, kartu per matkul (jatah absen, proyeksi akhir semester, titik per pertemuan), riwayat terbaru.
- Folder matkul: warna, ikon, dan sematan bisa diatur (ikon "palet" di halaman matkul). Folder menampilkan jumlah file, tugas, % hadir.
- Halaman matkul: tab Ringkasan (kuliah berikutnya, kehadiran, tugas terdekat, materi terbaru, catatan),
  materi dikelompokkan per pertemuan + kolom cari, kartu kosong diganti Blek.
- Animasi: kartu muncul bergantian, angka menghitung naik, kerangka berkilau saat data pertama dimuat,
  confetti saat presensi yang kamu lihat berubah jadi tercatat, item daftar kehadiran bergeser halus.

### `app/build.gradle.kts`
```kotlin
plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
    id("com.google.devtools.ksp")
}

android {
    signingConfigs {
        getByName("debug") {
            storeFile = file("debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
    }
    namespace = "id.sinau"
    compileSdk = 35
    defaultConfig {
        applicationId = "id.sinau"
        minSdk = 26
        targetSdk = 35
        versionCode = 8
        versionName = "0.8"
    }
    buildTypes { release { isMinifyEnabled = false } }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures { compose = true }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.work:work-runtime-ktx:2.10.0")
    implementation("androidx.room:room-runtime:2.6.1")
    implementation("androidx.room:room-ktx:2.6.1")
    ksp("androidx.room:room-compiler:2.6.1")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")
    // Ekstraksi teks PDF materi untuk AI (berjalan di HP)
    implementation("com.tom-roush:pdfbox-android:2.0.27.0")
}
```

### `app/src/main/java/id/sinau/ui/AgendaScreen.kt`
```kotlin
package id.sinau.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters

enum class AgendaMode { Week, Month }
enum class Kind(val label: String) { Kuliah("Kuliah"), Deadline("Deadline"), Terkumpul("Terkumpul"), Ujian("Ujian") }

data class AgendaEntry(
    val start: ZonedDateTime,
    val end: ZonedDateTime?,
    val kind: Kind,
    val tone: Tone,
    val title: String,
    val subtitle: String,
    val courseId: Int?,
    val taskId: Int?,
    val examId: Int? = null,
)

fun entriesOn(date: LocalDate, d: AppData): List<AgendaEntry> {
    val classes = classesOn(date, d.slots, d.byId).map {
        AgendaEntry(
            it.start, it.end, Kind.Kuliah, Tone.Blue, it.course.nama,
            listOfNotNull(it.slot.room, it.course.dosen).joinToString(" · "), it.course.id, null,
        )
    }
    val tasks = d.tasks.mapNotNull { t ->
        val dl = t.deadline?.let(::at) ?: return@mapNotNull null
        if (dl.toLocalDate() != date) return@mapNotNull null
        val done = t.submittedAt != null
        AgendaEntry(
            dl, null, if (done) Kind.Terkumpul else Kind.Deadline, if (done) Tone.Green else Tone.Pink,
            t.title, d.byId[t.courseId]?.nama.orEmpty(), t.courseId, t.id,
        )
    }
    val exams = d.exams.mapNotNull { e ->
        val st = e.start?.let(::at) ?: return@mapNotNull null
        if (st.toLocalDate() != date) return@mapNotNull null
        AgendaEntry(
            st, e.end?.let(::at), Kind.Ujian, Tone.Pink,
            (if (e.jenis == 2) "UAS " else "UTS ") + (d.byId[e.courseId]?.nama ?: ""), e.room.orEmpty(), e.courseId, null,
            examId = e.id,
        )
    }
    return (classes + tasks + exams).sortedBy { it.start }
}

@Composable
fun AgendaScreen(vm: AppViewModel, nav: Nav) {
    val d by vm.data.collectAsStateWithLifecycle()
    val now by vm.now.collectAsStateWithLifecycle()
    val today = now.toLocalDate()
    var mode by rememberSaveable { mutableStateOf(AgendaMode.Week) }
    var selected by remember { mutableStateOf(today) }
    var month by remember { mutableStateOf(YearMonth.from(today)) }
    val entries = remember(d, selected) { entriesOn(selected, d) }

    LazyColumn(
        modifier = Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item { ScreenTitle("Agenda", "${dayName(selected)}, ${dateLabel(selected)}") }
        item { Segmented(listOf(AgendaMode.Week to "Minggu", AgendaMode.Month to "Bulan"), mode) { mode = it } }
        item {
            when (mode) {
                AgendaMode.Week -> WeekStrip(selected, today, d) { selected = it; month = YearMonth.from(it) }
                AgendaMode.Month -> MonthCard(month, selected, today, d, onMonth = { month = it }) { selected = it }
            }
        }
        item {
            SectionTitle(
                if (selected == today) "Hari ini" else "${dayName(selected)}, ${dateLabel(selected)}",
                entries.size.takeIf { it > 0 }?.toString(),
            )
        }
        if (entries.isEmpty()) {
            item { MascotNote("Kosong. Waktu yang pas untuk nyicil tugas atau istirahat.", Pose.Tidur) }
        } else {
            itemsIndexed(entries) { i, e ->
                Box(Modifier.appear(i)) {
                    AgendaRow(e) {
                        when {
                            e.examId != null -> nav.exam(e.examId)
                            e.taskId != null -> nav.task(e.taskId)
                            e.courseId != null -> nav.course(e.courseId)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WeekStrip(selected: LocalDate, today: LocalDate, d: AppData, onSelect: (LocalDate) -> Unit) {
    val monday = selected.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    val loads = remember(d, monday) { (0..6).map { entriesOn(monday.plusDays(it.toLong()), d).size } }
    FlatCard(padding = PaddingValues(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CircleIconButton(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, "Minggu lalu", { onSelect(selected.minusWeeks(1)) }, bg = Tok.CardMuted)
            Text(
                "${dateLabel(monday)} – ${dateLabel(monday.plusDays(6))}",
                modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center,
            )
            CircleIconButton(Icons.AutoMirrored.Rounded.KeyboardArrowRight, "Minggu depan", { onSelect(selected.plusWeeks(1)) }, bg = Tok.CardMuted)
        }
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            for (i in 0..6) {
                val day = monday.plusDays(i.toLong())
                val sel = day == selected
                Column(
                    Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).clickable { onSelect(day) }.padding(vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        dayName(day, short = true), style = MaterialTheme.typography.labelMedium,
                        color = if (day == today) Tok.Ink else Tok.Ink3,
                        fontWeight = if (day == today) FontWeight.Bold else null,
                    )
                    Spacer(Modifier.height(6.dp))
                    Box(
                        Modifier.size(40.dp).clip(CircleShape).background(if (sel) Tok.Ink else loadColor(loads[i])),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("${day.dayOfMonth}", style = MaterialTheme.typography.labelLarge, color = if (sel) Tok.OnInk else Tok.Ink)
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        LoadLegend()
    }
}

@Composable
private fun MonthCard(
    month: YearMonth,
    selected: LocalDate,
    today: LocalDate,
    d: AppData,
    onMonth: (YearMonth) -> Unit,
    onSelect: (LocalDate) -> Unit,
) {
    val perDay = remember(d, month) {
        (1..month.lengthOfMonth()).associate { month.atDay(it) to entriesOn(month.atDay(it), d) }
    }
    val load = remember(perDay) { perDay.mapValues { it.value.size } }
    val marks = remember(perDay) {
        perDay.filterValues { list -> list.any { it.kind == Kind.Deadline || it.kind == Kind.Ujian } }.keys
    }
    FlatCard(padding = PaddingValues(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CircleIconButton(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, "Bulan lalu", { onMonth(month.minusMonths(1)) }, bg = Tok.CardMuted)
            Text(
                month.format(DateTimeFormatter.ofPattern("MMMM yyyy", idLocale)),
                modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center,
            )
            CircleIconButton(Icons.AutoMirrored.Rounded.KeyboardArrowRight, "Bulan depan", { onMonth(month.plusMonths(1)) }, bg = Tok.CardMuted)
        }
        Spacer(Modifier.height(12.dp))
        HeatmapCalendar(month, load, marks, selected, today, onSelect)
    }
}

/** Jam dan kegiatan disambung garis (Uniform Connectedness). */
@Composable
private fun AgendaRow(e: AgendaEntry, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
        Column(Modifier.width(56.dp).fillMaxHeight().padding(top = 16.dp)) {
            Text(e.start.format(hm), style = MaterialTheme.typography.labelLarge)
            e.end?.let { Text(it.format(hm), style = MaterialTheme.typography.labelMedium, color = Tok.Ink3) }
            Spacer(Modifier.height(6.dp))
            Box(Modifier.padding(start = 2.dp).width(2.dp).weight(1f).background(Tok.Line))
        }
        FlatCard(Modifier.weight(1f), color = e.tone.strong, onClick = onClick) {
            if (e.kind == Kind.Ujian) Tag(e.kind.label, Tok.Ink, Tok.OnInk) else Tag(e.kind.label, Tok.Card, Tok.Ink)
            Spacer(Modifier.height(8.dp))
            Text(e.title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (e.subtitle.isNotBlank()) {
                Text(e.subtitle, style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}
```

### `app/src/main/java/id/sinau/ui/AiScreen.kt`
```kotlin
package id.sinau.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.History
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.sinau.ai.ChatMsg
import id.sinau.ai.StudyBlock
import id.sinau.data.ChatThread
import java.time.ZonedDateTime

/** Saran pertanyaan (Paradox of the Active User): langsung pakai tanpa harus tahu caranya. */
private val suggestions = listOf(
    "Tugas apa saja yang belum aku kumpulkan?",
    "Susun jadwal belajar minggu ini sesuai deadline",
    "Ringkas hari ini",
    "Kehadiranku aman semua? Berapa jatah absenku?",
    "Ringkas materi terbaru dan bikin 5 soal latihan",
)

@Composable
fun AiScreen(vm: AppViewModel, nav: Nav, initialPrompt: String?) {
    val chat by vm.chat.collectAsStateWithLifecycle()
    val status by vm.aiStatus.collectAsStateWithLifecycle()
    val cfg by vm.aiConfig.collectAsStateWithLifecycle()
    val threads by vm.threads.collectAsStateWithLifecycle()
    val currentId by vm.threadId.collectAsStateWithLifecycle()
    val now by vm.now.collectAsStateWithLifecycle()
    var input by rememberSaveable { mutableStateOf("") }
    var showHistory by rememberSaveable { mutableStateOf(false) }
    val listState = rememberLazyListState()

    // Pertanyaan dari layar lain (tugas, matkul) selalu dibuka sebagai percakapan baru.
    LaunchedEffect(initialPrompt) {
        if (!initialPrompt.isNullOrBlank()) {
            vm.newChat()
            vm.sendAi(initialPrompt)
        }
    }
    LaunchedEffect(chat.size, status) {
        val count = (if (chat.isEmpty()) 1 else 0) + chat.size + (if (status != null) 1 else 0)
        if (count > 0) listState.animateScrollToItem(count - 1)
    }

    Column(Modifier.fillMaxSize().background(Tok.Paper).statusBarsPadding().navigationBarsPadding().imePadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            CircleIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Kembali", nav.pop)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("Asisten", style = MaterialTheme.typography.titleLarge)
                Text(
                    if (cfg.ready) cfg.model else "belum diatur", style = MaterialTheme.typography.labelMedium,
                    color = Tok.Ink3, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
            CircleIconButton(
                Icons.Rounded.History, "Riwayat chat", { showHistory = !showHistory },
                bg = if (showHistory) Tok.Pink else Tok.Surface,
            )
            Spacer(Modifier.width(8.dp))
            if (chat.isNotEmpty()) {
                CircleIconButton(Icons.Rounded.Edit, "Percakapan baru", { vm.newChat(); showHistory = false })
                Spacer(Modifier.width(8.dp))
            }
            CircleIconButton(Icons.Outlined.Settings, "Pengaturan AI", { nav.settings() })
        }
        if (showHistory) {
            HistoryList(
                threads, currentId, now,
                modifier = Modifier.weight(1f),
                onOpen = { vm.openThread(it); showHistory = false },
                onDelete = { vm.deleteThread(it) },
                onDeleteAll = { vm.deleteAllThreads() },
                onNew = { vm.newChat(); showHistory = false },
            )
        } else {
            LazyColumn(
                Modifier.weight(1f).fillMaxWidth(),
                state = listState,
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (chat.isEmpty()) item {
                    Intro(
                        cfg.ready, threads.take(3), now,
                        onSetup = { nav.settings() }, onPick = { vm.sendAi(it) }, onResume = { vm.openThread(it) },
                    )
                }
                itemsIndexed(chat) { i, m -> Bubble(m) { vm.acceptBlocks(i) } }
                status?.let { s -> item { Thinking(s) } }
            }
            InputBar(input, { input = it }, enabled = status == null) {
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
    onSetup: () -> Unit,
    onPick: (String) -> Unit,
    onResume: (Long) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        FlatCard(color = Tok.Anchor, padding = PaddingValues(22.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Tanya apa saja soal kuliahmu.", style = MaterialTheme.typography.headlineSmall,
                    color = Tok.OnAnchor, modifier = Modifier.weight(1f),
                )
                Box(Modifier.size(76.dp).clip(CircleShape).background(Tok.Pink), contentAlignment = Alignment.Center) {
                    Blek(Pose.Mikir, 64.dp, on = Tok.Pink)
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                "Aku Blek. Aku membaca jadwal, tugas, presensi, catatan, dan isi file materimu di Sinau. Aku tidak bisa presensi atau mengumpulkan tugas untukmu.",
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
            Text("Atau mulai yang baru", style = MaterialTheme.typography.labelLarge, color = Tok.Ink3, modifier = Modifier.padding(start = 4.dp, top = 4.dp))
        }
        if (ready) suggestions.forEach { s ->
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

@Composable
private fun Bubble(m: ChatMsg, onAccept: () -> Unit) {
    val mine = m.role == "user"
    Column(Modifier.fillMaxWidth(), horizontalAlignment = if (mine) Alignment.End else Alignment.Start) {
        val shape = if (mine) RoundedCornerShape(22.dp, 22.dp, 6.dp, 22.dp) else RoundedCornerShape(22.dp, 22.dp, 22.dp, 6.dp)
        SelectionContainer {
            Text(
                m.text, style = MaterialTheme.typography.bodyLarge, color = if (mine) Tok.OnInk else Tok.Ink,
                modifier = Modifier.widthIn(max = 320.dp).clip(shape)
                    .background(if (mine) Tok.Ink else Tok.Surface)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            )
        }
        m.proposal?.let { blocks ->
            Spacer(Modifier.height(8.dp))
            ProposalCard(blocks, m.added, onAccept)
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
        Blek(Pose.Mikir, 36.dp)
        Spacer(Modifier.width(8.dp))
        CircularProgressIndicator(Modifier.size(16.dp), color = Tok.Ink, strokeWidth = 2.dp)
        Spacer(Modifier.width(10.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2)
    }
}

/** Daftar percakapan tersimpan (riwayat chat). */
@Composable
private fun HistoryList(
    threads: List<ChatThread>,
    currentId: Long?,
    now: ZonedDateTime,
    modifier: Modifier,
    onOpen: (Long) -> Unit,
    onDelete: (Long) -> Unit,
    onDeleteAll: () -> Unit,
    onNew: () -> Unit,
) {
    var confirmAll by remember { mutableStateOf(false) }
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
        if (threads.isEmpty()) {
            item { MascotNote("Belum ada percakapan tersimpan. Semua chat baru otomatis tersimpan di HP ini.") }
        }
        threads.forEach { t ->
            item(key = t.id) {
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp))
                        .background(if (t.id == currentId) Tok.BlueSoft else Tok.Surface)
                        .clickable { onOpen(t.id) }.padding(start = 18.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(t.title, style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(agoText(t.updatedAt, now), style = MaterialTheme.typography.labelMedium, color = Tok.Ink3)
                    }
                    Box(
                        Modifier.size(44.dp).clip(CircleShape).clickable { onDelete(t.id) },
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

@Composable
private fun InputBar(value: String, onChange: (String) -> Unit, enabled: Boolean, onSend: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.Bottom) {
        BasicTextField(
            value = value, onValueChange = onChange, maxLines = 5,
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = Tok.Ink),
            cursorBrush = SolidColor(Tok.Ink),
            modifier = Modifier.weight(1f).clip(RoundedCornerShape(26.dp)).background(Tok.Surface)
                .padding(horizontal = 18.dp, vertical = 14.dp),
            decorationBox = { inner ->
                Box {
                    if (value.isEmpty()) Text("Tanya atau minta sesuatu…", style = MaterialTheme.typography.bodyLarge, color = Tok.Ink3)
                    inner()
                }
            },
        )
        Spacer(Modifier.width(8.dp))
        val can = enabled && value.isNotBlank()
        Box(
            Modifier.size(52.dp).clip(CircleShape).background(if (can) Tok.Ink else Tok.CardMuted)
                .clickable(enabled = can, onClick = onSend),
            contentAlignment = Alignment.Center,
        ) { Icon(Icons.Rounded.ArrowUpward, "Kirim", tint = if (can) Tok.OnInk else Tok.Ink3) }
    }
}
```

### `app/src/main/java/id/sinau/ui/AlarmScreen.kt`
```kotlin
package id.sinau.ui

import android.app.TimePickerDialog
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.sinau.system.AlarmPrefs
import id.sinau.system.Alarms
import id.sinau.system.CustomAlarm

private val dayShort = listOf("Sen", "Sel", "Rab", "Kam", "Jum", "Sab", "Min")

@Composable
fun AlarmScreen(vm: AppViewModel, nav: Nav) {
    val ctx = LocalContext.current
    val prefs by vm.alarmPrefs.collectAsStateWithLifecycle()
    val custom by vm.customAlarms.collectAsStateWithLifecycle()
    val plan by vm.alarmPlan.collectAsStateWithLifecycle()
    val now by vm.now.collectAsStateWithLifecycle()
    var exactOk by remember { mutableStateOf(Alarms.canExact(ctx)) }
    var fullOk by remember { mutableStateOf(Alarms.canFullScreen(ctx)) }
    var adding by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(Unit) { vm.refreshAlarms() }
    LifecycleResumeEffect(Unit) {
        exactOk = Alarms.canExact(ctx)
        fullOk = Alarms.canFullScreen(ctx)
        onPauseOrDispose { }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item { CircleIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Kembali", nav.pop) }
        item { ScreenTitle("Alarm", "Bunyi keras, tepat waktu, walau HP tidur") }

        item {
            val next = plan.firstOrNull()
            FlatCard(color = Tok.Anchor, padding = PaddingValues(22.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Alarm berikutnya", style = MaterialTheme.typography.labelLarge, color = Tok.OnAnchorMuted)
                        Spacer(Modifier.height(6.dp))
                        if (next == null) {
                            Text("Belum ada", style = MaterialTheme.typography.headlineSmall, color = Tok.OnAnchor)
                            Text("Nyalakan salah satu di bawah.", style = MaterialTheme.typography.bodyMedium, color = Tok.OnAnchorMuted)
                        } else {
                            Text(Alarms.describe(next, now), style = MaterialTheme.typography.headlineSmall, color = Tok.OnAnchor)
                            Text(next.title, style = MaterialTheme.typography.bodyMedium, color = Tok.OnAnchorMuted, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    Box(Modifier.size(76.dp).clip(CircleShape).background(Tok.Pink), contentAlignment = Alignment.Center) {
                        Blek(if (next == null) Pose.Tidur else Pose.Alarm, 70.dp, on = Tok.Pink)
                    }
                }
                Spacer(Modifier.height(14.dp))
                PillButton(
                    "Tes alarm (10 detik)", icon = Icons.Rounded.NotificationsActive,
                    container = Tok.Pink, content = Tok.Ink, onClick = { vm.testAlarm() },
                )
            }
        }

        if (!exactOk || !fullOk) {
            item {
                FlatCard(color = Tok.PinkSoft) {
                    Text("Biar alarm benar-benar bunyi", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Izinkan dua hal ini. Di ColorOS juga nyalakan \"Mulai otomatis\" untuk Sinau supaya alarm tetap ada setelah HP restart.",
                        style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2,
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (!exactOk) PillButton("Alarm tepat waktu", onClick = {
                            runCatching { ctx.startActivity(Alarms.exactSettingsIntent(ctx)) }
                        })
                        if (!fullOk) PillButton("Layar penuh", container = Tok.Card, content = Tok.Ink, onClick = {
                            runCatching { ctx.startActivity(Alarms.fullScreenSettingsIntent(ctx)) }
                        })
                    }
                }
            }
        }

        item { SectionTitle("Otomatis dari ETHOL") }
        item {
            FlatCard {
                AutoRow(
                    "Bangun untuk kuliah pertama", "Tiap hari ada kuliah, sebelum kuliah pertama",
                    prefs.firstClass, prefs.firstLead, listOf(30, 60, 90, 120), ::minuteLabel,
                    onToggle = { vm.setAlarmPrefs(prefs.copy(firstClass = it)) },
                    onLead = { vm.setAlarmPrefs(prefs.copy(firstLead = it)) },
                )
                RowDivider()
                AutoRow(
                    "Sebelum setiap kuliah", "Termasuk kuliah kedua dan seterusnya",
                    prefs.eachClass, prefs.eachLead, listOf(5, 10, 15, 30), ::minuteLabel,
                    onToggle = { vm.setAlarmPrefs(prefs.copy(eachClass = it)) },
                    onLead = { vm.setAlarmPrefs(prefs.copy(eachLead = it)) },
                )
                RowDivider()
                AutoRow(
                    "Deadline tugas", "Hanya tugas yang belum dikumpulkan",
                    prefs.deadline, prefs.deadlineLead, listOf(60, 180, 360, 1440), ::minuteLabel,
                    onToggle = { vm.setAlarmPrefs(prefs.copy(deadline = it)) },
                    onLead = { vm.setAlarmPrefs(prefs.copy(deadlineLead = it)) },
                )
                RowDivider()
                AutoRow(
                    "Ujian (UTS/UAS)", "Sebelum ujian dimulai",
                    prefs.exam, prefs.examLead, listOf(30, 60, 120, 1440), ::minuteLabel,
                    onToggle = { vm.setAlarmPrefs(prefs.copy(exam = it)) },
                    onLead = { vm.setAlarmPrefs(prefs.copy(examLead = it)) },
                )
            }
        }

        item {
            SectionTitle("Alarm buatanmu", action = if (adding) null else "Tambah") { adding = true }
        }
        if (adding) {
            item {
                NewAlarmCard(
                    onCancel = { adding = false },
                    onSave = { label, h, m, days ->
                        vm.addCustomAlarm(label, h, m, days)
                        adding = false
                    },
                )
            }
        }
        if (custom.isEmpty() && !adding) {
            item { MascotNote("Belum ada. Ketuk Tambah, atau minta AI: \"bangunin aku besok jam 5\".", Pose.Tidur) }
        }
        custom.forEach { c -> item(key = "c${c.id}") { CustomRow(c, { vm.toggleCustomAlarm(c.id) }, { vm.deleteCustomAlarm(c.id) }) } }

        item { SectionTitle("7 hari ke depan", plan.size.takeIf { it > 0 }?.toString()) }
        if (plan.isEmpty()) {
            item { EmptyNote("Tidak ada alarm terjadwal.") }
        } else {
            item {
                ListCard {
                    plan.forEachIndexed { i, a ->
                        if (i > 0) RowDivider()
                        ListRow(
                            title = a.title,
                            subtitle = "${Alarms.describe(a, now)} · ${a.text}",
                            trailing = {
                                Text(
                                    "Lewati", style = MaterialTheme.typography.labelLarge, color = Tok.PinkInk,
                                    modifier = Modifier.clip(CircleShape).clickable { vm.skipAlarm(a.key) }
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                )
                            },
                        )
                    }
                }
            }
        }
    }
}

private fun minuteLabel(m: Int): String = when {
    m >= 1440 && m % 1440 == 0 -> "${m / 1440} hari"
    m >= 60 && m % 60 == 0 -> "${m / 60} jam"
    else -> "$m mnt"
}

@Composable
private fun AutoRow(
    title: String,
    subtitle: String,
    on: Boolean,
    lead: Int,
    options: List<Int>,
    label: (Int) -> String,
    onToggle: (Boolean) -> Unit,
    onLead: (Int) -> Unit,
) {
    Column(Modifier.padding(vertical = 10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = Tok.Ink3)
            }
            Spacer(Modifier.width(10.dp))
            InkSwitch(on, onToggle)
        }
        if (on) {
            Spacer(Modifier.height(10.dp))
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                options.forEach { o -> ChoiceChip("${label(o)} sebelum", o == lead, Tok.Blue) { onLead(o) } }
            }
        }
    }
}

@Composable
private fun InkSwitch(checked: Boolean, onChange: (Boolean) -> Unit) {
    Switch(
        checked = checked, onCheckedChange = onChange,
        colors = SwitchDefaults.colors(
            checkedThumbColor = Tok.OnInk, checkedTrackColor = Tok.Ink,
            uncheckedThumbColor = Tok.Ink3, uncheckedTrackColor = Tok.CardMuted,
            uncheckedBorderColor = Color.Transparent,
        ),
    )
}

@Composable
private fun CustomRow(c: CustomAlarm, onToggle: () -> Unit, onDelete: () -> Unit) {
    FlatCard(color = if (c.enabled) Tok.BlueSoft else Tok.Surface) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("%02d.%02d".format(c.hour, c.minute), style = MaterialTheme.typography.displayLarge,
                    color = if (c.enabled) Tok.Ink else Tok.Ink3)
                Text(
                    listOf(
                        c.label.ifBlank { "Alarm" },
                        when {
                            c.at != null -> "sekali, " + Alarms.describe(
                                id.sinau.system.PlannedAlarm("", c.at, "", "", "", ""), at(System.currentTimeMillis()),
                            )
                            c.days.isEmpty() -> "sekali"
                            c.days.size == 7 -> "tiap hari"
                            else -> c.days.sorted().joinToString(" ") { dayShort[it - 1] }
                        },
                    ).joinToString(" · "),
                    style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2,
                )
            }
            InkSwitch(c.enabled) { onToggle() }
            Spacer(Modifier.width(4.dp))
            Box(Modifier.size(44.dp).clip(CircleShape).clickable(onClick = onDelete), contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.Delete, "Hapus", tint = Tok.Ink3, modifier = Modifier.size(20.dp))
            }
        }
    }
}

@Composable
private fun NewAlarmCard(onCancel: () -> Unit, onSave: (String, Int, Int, Set<Int>) -> Unit) {
    val ctx = LocalContext.current
    var hour by rememberSaveable { mutableIntStateOf(6) }
    var minute by rememberSaveable { mutableIntStateOf(0) }
    var label by rememberSaveable { mutableStateOf("") }
    var days by remember { mutableStateOf(setOf<Int>()) }
    FlatCard(color = Tok.BlueSoft) {
        Text(
            "%02d.%02d".format(hour, minute), style = MaterialTheme.typography.displayLarge,
            modifier = Modifier.clip(RoundedCornerShape(16.dp)).clickable {
                TimePickerDialog(ctx, { _, h, m -> hour = h; minute = m }, hour, minute, true).show()
            }.padding(horizontal = 4.dp),
        )
        Text("Ketuk jam untuk mengubah", style = MaterialTheme.typography.labelMedium, color = Tok.Ink3)
        Spacer(Modifier.height(12.dp))
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            dayShort.forEachIndexed { i, d ->
                val v = i + 1
                ChoiceChip(d, v in days) { days = if (v in days) days - v else days + v }
            }
        }
        Text(
            if (days.isEmpty()) "Tanpa hari dipilih = bunyi sekali." else "Berulang tiap hari yang dipilih.",
            style = MaterialTheme.typography.labelMedium, color = Tok.Ink3, modifier = Modifier.padding(top = 6.dp),
        )
        Spacer(Modifier.height(12.dp))
        BasicTextField(
            value = label, onValueChange = { label = it }, singleLine = true,
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = Tok.Ink),
            cursorBrush = SolidColor(Tok.Ink),
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Tok.Card)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            decorationBox = { inner ->
                Box {
                    if (label.isEmpty()) Text("Label, mis. Bangun! Kuliah pagi", style = MaterialTheme.typography.bodyLarge, color = Tok.Ink3)
                    inner()
                }
            },
        )
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PillButton("Simpan", icon = Icons.Rounded.Add, onClick = { onSave(label, hour, minute, days) })
            PillButton("Batal", primary = false, onClick = onCancel)
        }
    }
}
```

### `app/src/main/java/id/sinau/ui/Components.kt`
```kotlin
package id.sinau.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.webkit.MimeTypeMap
import android.widget.Toast
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import kotlinx.coroutines.delay
import java.io.File
import java.time.Duration
import java.time.ZonedDateTime

/** Batas kehadiran aman; di bawah ini warnanya pink. */
const val MIN_ATTENDANCE = 75

private val CardShape = RoundedCornerShape(28.dp)

/** Kartu netral default: abu-krem muda di atas latar putih (tanpa bayangan, tanpa garis). */
@Composable
fun FlatCard(
    modifier: Modifier = Modifier,
    color: Color = Tok.Surface,
    border: Boolean = false,
    onClick: (() -> Unit)? = null,
    padding: PaddingValues = PaddingValues(18.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    // Kartu yang bisa diketuk sedikit mengecil saat ditekan (umpan balik fisik).
    val scale by animateFloatAsState(if (pressed && onClick != null) 0.97f else 1f, spring(stiffness = 600f), label = "kartu")
    var m = modifier.fillMaxWidth().graphicsLayer { scaleX = scale; scaleY = scale }.clip(CardShape).background(color)
    if (border) m = m.border(1.dp, Tok.Line, CardShape)
    if (onClick != null) m = m.clickable(interactionSource = interaction, indication = LocalIndication.current, onClick = onClick)
    CompositionLocalProvider(LocalCardColor provides color) {
        Column(m.padding(padding), content = content)
    }
}

@Composable
fun ListCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) =
    FlatCard(modifier, padding = PaddingValues(vertical = 4.dp), content = content)

@Composable
fun RowDivider() {
    Box(Modifier.fillMaxWidth().padding(horizontal = 18.dp).height(1.dp).background(Tok.Line))
}

@Composable
fun ListRow(
    title: String,
    subtitle: String? = null,
    onClick: (() -> Unit)? = null,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        Modifier.fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leading != null) {
            leading()
            Spacer(Modifier.width(14.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = Tok.Ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (!subtitle.isNullOrBlank()) {
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = Tok.Ink3, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
        if (trailing != null) {
            Spacer(Modifier.width(10.dp))
            trailing()
        }
    }
}

@Composable
fun PillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    primary: Boolean = true,
    container: Color? = null,
    content: Color? = null,
    large: Boolean = false,
) {
    val bg = container ?: if (primary) Tok.Ink else Tok.Surface
    val fg = content ?: if (primary) Tok.OnInk else Tok.Ink
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.94f else 1f, spring(stiffness = 700f), label = "tombol")
    Row(
        modifier.graphicsLayer { scaleX = scale; scaleY = scale }.clip(CircleShape).background(bg)
            .clickable(interactionSource = interaction, indication = LocalIndication.current, onClick = onClick)
            .heightIn(min = if (large) 56.dp else 44.dp)
            .padding(horizontal = 20.dp, vertical = if (large) 16.dp else 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
    ) {
        if (icon != null) Icon(icon, null, tint = fg, modifier = Modifier.size(20.dp))
        Text(text, style = MaterialTheme.typography.labelLarge, color = fg)
    }
}

@Composable
fun Tag(text: String, bg: Color, fg: Color, modifier: Modifier = Modifier) {
    Text(
        text, style = MaterialTheme.typography.labelMedium, color = fg,
        maxLines = 1, overflow = TextOverflow.Ellipsis,
        modifier = modifier.clip(CircleShape).background(bg).padding(horizontal = 12.dp, vertical = 5.dp),
    )
}

@Composable
fun StatusChip(text: String, tone: Tone, modifier: Modifier = Modifier) = Tag(text, tone.strong, Tok.Ink, modifier)

@Composable
fun CountBadge(text: String) {
    Box(
        Modifier.defaultMinSize(minWidth = 28.dp, minHeight = 28.dp).clip(CircleShape).background(Tok.Ink)
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text, style = MaterialTheme.typography.labelLarge, color = Tok.OnInk) }
}

@Composable
fun ChoiceChip(text: String, selected: Boolean, color: Color = Tok.Ink, onClick: () -> Unit) {
    val fg = if (selected && color == Tok.Ink) Tok.OnInk else Tok.Ink
    Text(
        text, style = MaterialTheme.typography.labelLarge, color = fg, maxLines = 1,
        modifier = Modifier.clip(CircleShape).background(if (selected) color else Tok.Surface)
            .clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 10.dp),
    )
}

fun initials(s: String) = s.split(" ")
    .filter { it.isNotBlank() && it.first().isLetter() }
    .take(2).joinToString("") { it.first().uppercase() }
    .ifBlank { "MK" }

@Composable
fun Avatar(name: String, size: Dp = 40.dp, bg: Color = Tok.Card) {
    Box(Modifier.size(size).clip(CircleShape).background(bg), contentAlignment = Alignment.Center) {
        Text(initials(name), style = MaterialTheme.typography.labelLarge, color = Tok.Ink)
    }
}

@Composable
fun SectionTitle(text: String, trailing: String? = null, action: String? = null, onAction: (() -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
        if (trailing != null) CountBadge(trailing)
        if (action != null && onAction != null) {
            Text(
                action, style = MaterialTheme.typography.labelLarge, color = Tok.Ink,
                modifier = Modifier.clip(CircleShape).clickable(onClick = onAction).padding(horizontal = 10.dp, vertical = 8.dp),
            )
        }
    }
}

@Composable
fun ScreenTitle(title: String, subtitle: String? = null, actions: @Composable RowScope.() -> Unit = {}) {
    Row(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.displayLarge)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = Tok.Ink3)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically, content = actions)
    }
}

@Composable
fun CircleIconButton(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit,
    tint: Color = Tok.Ink,
    bg: Color = Tok.Surface,
    badge: Int = 0,
) {
    Box {
        Box(
            Modifier.size(48.dp).clip(CircleShape).background(bg).clickable(onClick = onClick),
            contentAlignment = Alignment.Center,
        ) { Icon(icon, description, tint = tint, modifier = Modifier.size(22.dp)) }
        if (badge > 0) {
            Text(
                if (badge > 99) "99+" else "$badge",
                style = MaterialTheme.typography.labelMedium, color = Tok.OnInk,
                modifier = Modifier.align(Alignment.TopEnd).offset(x = 6.dp, y = (-4).dp)
                    .clip(CircleShape).background(Tok.Ink).border(2.dp, Tok.Paper, CircleShape)
                    .padding(horizontal = 6.dp, vertical = 1.dp),
            )
        }
    }
}

@Composable
fun <T> Segmented(
    options: List<Pair<T, String>>,
    selected: T,
    modifier: Modifier = Modifier,
    fill: Boolean = false,
    onSelect: (T) -> Unit,
) {
    Row(
        modifier.then(if (fill) Modifier.fillMaxWidth() else Modifier)
            .clip(CircleShape).background(Tok.Surface).padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        options.forEach { (value, label) ->
            val sel = value == selected
            Text(
                label, style = MaterialTheme.typography.labelLarge, color = if (sel) Tok.OnInk else Tok.Ink2,
                maxLines = 1, textAlign = TextAlign.Center,
                modifier = (if (fill) Modifier.weight(1f) else Modifier)
                    .clip(CircleShape).background(if (sel) Tok.Ink else Color.Transparent)
                    .clickable { onSelect(value) }
                    .padding(horizontal = if (fill) 6.dp else 20.dp, vertical = 10.dp),
            )
        }
    }
}

@Composable
fun SearchField(value: String, onChange: (String) -> Unit, placeholder: String) {
    Row(
        Modifier.fillMaxWidth().clip(CircleShape).background(Tok.Surface).padding(horizontal = 18.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.Search, null, tint = Tok.Ink3, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        BasicTextField(
            value = value, onValueChange = onChange, singleLine = true,
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = Tok.Ink),
            cursorBrush = SolidColor(Tok.Ink),
            modifier = Modifier.weight(1f),
            decorationBox = { inner ->
                Box {
                    if (value.isEmpty()) Text(placeholder, style = MaterialTheme.typography.bodyLarge, color = Tok.Ink3)
                    inner()
                }
            },
        )
    }
}

@Composable
fun EmptyNote(text: String) {
    FlatCard(color = Tok.Surface) {
        Text(text, style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2)
    }
}

/** Momen "puncak" (Peak-End): dibuat jelas dan menyenangkan, ditemani Blek yang senang. */
@Composable
fun CelebrateCard(text: String) {
    FlatCard(color = Tok.Green) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Blek(Pose.Senang, 52.dp)
            Spacer(Modifier.width(12.dp))
            Text(text, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            Icon(Icons.Rounded.CheckCircle, null, tint = Tok.Ink, modifier = Modifier.size(22.dp))
        }
    }
}

/** Waktu sekarang yang diperbarui tiap [stepMs] selama composable terlihat. */
@Composable
fun rememberTicker(stepMs: Long): Long {
    var t by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(stepMs) {
        while (true) {
            t = System.currentTimeMillis()
            delay(stepMs)
        }
    }
    return t
}

/** Hitung mundur yang berdetak tiap detik, mis. "03:12:09". */
@Composable
fun LiveCountdown(targetMs: Long, style: TextStyle, color: Color = Tok.Ink, modifier: Modifier = Modifier) {
    val now = rememberTicker(1_000L)
    Text(countdownClock(targetMs - now), style = style, color = color, modifier = modifier)
}

fun shortLeft(from: ZonedDateTime, to: ZonedDateTime): String {
    val m = Duration.between(from, to).toMinutes()
    return when {
        m < 60 -> "${m.coerceAtLeast(0)} mnt"
        m < 1440 -> "${m / 60} jam"
        else -> "${m / 1440} hari"
    }
}

enum class Tab(val label: String, val icon: ImageVector) {
    Beranda("Beranda", Icons.Outlined.WbSunny),
    Agenda("Agenda", Icons.Outlined.CalendarMonth),
    Tugas("Tugas", Icons.Outlined.TaskAlt),
    Materi("Materi", Icons.Outlined.Book),
}

/** Pill hitam mengambang (ref "Today"); tombol AI pink di tengah supaya paling mudah dijangkau & dikenali. */
@Composable
fun FloatingNav(current: Tab, onSelect: (Tab) -> Unit, onAi: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier.clip(CircleShape).background(Tok.Anchor).padding(6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Tab.entries.forEachIndexed { i, tab ->
            if (i == 2) {
                Box(
                    Modifier.size(56.dp).clip(CircleShape).background(Tok.Pink).clickable(onClick = onAi),
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Rounded.AutoAwesome, "Asisten AI", tint = Tok.Ink, modifier = Modifier.size(26.dp)) }
            }
            val sel = tab == current
            // Pindah tab: latar putih & warna ikon bergeser halus, bukan lompat.
            val chip by animateColorAsState(if (sel) Tok.OnAnchor else Tok.Anchor, label = "tab")
            val tint by animateColorAsState(if (sel) Tok.Anchor else Tok.OnAnchorMuted, label = "ikon")
            Box(
                Modifier.size(52.dp).clip(CircleShape)
                    .background(chip)
                    .clickable { onSelect(tab) },
                contentAlignment = Alignment.Center,
            ) { Icon(tab.icon, tab.label, tint = tint) }
        }
    }
}

fun openUrl(ctx: Context, url: String) {
    runCatching {
        ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}

fun openLocalFile(ctx: Context, file: File) {
    val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.files", file)
    val mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(file.extension.lowercase()) ?: "*/*"
    val intent = Intent(Intent.ACTION_VIEW).setDataAndType(uri, mime)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { ctx.startActivity(intent) }
        .onFailure { Toast.makeText(ctx, "Tidak ada aplikasi untuk membuka file ini", Toast.LENGTH_SHORT).show() }
}
```

### `app/src/main/java/id/sinau/ui/CourseOverview.kt`
```kotlin
package id.sinau.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import id.sinau.data.Course
import id.sinau.data.Materi
import id.sinau.data.Note
import id.sinau.data.Session
import id.sinau.data.Task
import java.time.ZonedDateTime

/**
 * Tab Ringkasan halaman matkul: yang paling perlu diketahui, tanpa harus membuka tab satu per satu.
 * Kuliah berikutnya → kehadiran & tugas → tugas terdekat → materi terbaru → catatan.
 */
fun LazyListScope.overviewItems(
    vm: AppViewModel,
    nav: Nav,
    c: Course,
    d: AppData,
    now: ZonedDateTime,
    next: ClassItem?,
    sessions: List<Session>,
    pending: List<Task>,
    files: List<Materi>,
    notes: List<Note>,
    onTab: (CourseTab) -> Unit,
) {
    val att = attendanceOf(sessions)
    val al = allowanceOf(att)
    val latest = latestMateri(files, 3)

    item(key = "ov-next") { Appear(0) { NextClassMini(next, now) } }
    item(key = "ov-stats") {
        Appear(1) {
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                val pct = att.pct
                FlatCard(
                    Modifier.weight(1f).fillMaxHeight(),
                    color = when {
                        pct == null -> Tok.Surface
                        al.left <= 1 -> Tok.Pink
                        else -> Tok.Green
                    },
                    onClick = { onTab(CourseTab.Presensi) },
                ) {
                    Text("Kehadiran", style = MaterialTheme.typography.labelLarge)
                    Spacer(Modifier.height(10.dp))
                    RingChart((pct ?: 0) / 100f, Tok.Ink, Tok.Card, diameter = 72.dp, stroke = 9.dp) {
                        if (pct != null) CountUpText(pct, MaterialTheme.typography.labelLarge, suffix = "%")
                        else Text("–", style = MaterialTheme.typography.labelLarge)
                    }
                    Spacer(Modifier.weight(1f))
                    Spacer(Modifier.height(8.dp))
                    Text(
                        when {
                            pct == null -> "belum ada data"
                            al.left >= 0 -> "jatah absen ${al.left}× lagi"
                            else -> "lewat batas ${-al.left}×"
                        },
                        style = MaterialTheme.typography.labelMedium, color = Tok.Ink2,
                    )
                }
                FlatCard(Modifier.weight(1f).fillMaxHeight(), onClick = { onTab(CourseTab.Tugas) }) {
                    Text("Tugas", style = MaterialTheme.typography.labelLarge)
                    Spacer(Modifier.height(10.dp))
                    CountUpText(pending.size, MaterialTheme.typography.displayLarge)
                    Text("belum dikumpulkan", style = MaterialTheme.typography.labelMedium, color = Tok.Ink2)
                    Spacer(Modifier.weight(1f))
                    Spacer(Modifier.height(8.dp))
                    val first = pending.firstOrNull()?.deadline
                    Text(
                        if (first == null) "tidak ada deadline" else "terdekat ${whenText(at(first), now)}",
                        style = MaterialTheme.typography.labelMedium, color = Tok.Ink, maxLines = 2, overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }

    if (pending.isNotEmpty()) {
        item(key = "ov-task-t") {
            SectionTitle("Tugas terdekat", action = if (pending.size > 2) "Semua" else null) { onTab(CourseTab.Tugas) }
        }
        item(key = "ov-task") { Appear(2) { TaskStack(pending.take(2), d, now) { nav.task(it.id) } } }
    }

    if (latest.isNotEmpty()) {
        item(key = "ov-mat-t") { SectionTitle("Materi terbaru", action = "Semua") { onTab(CourseTab.Materi) } }
        item(key = "ov-mat") {
            Appear(3) {
                ListCard {
                    latest.forEachIndexed { i, m ->
                        if (i > 0) RowDivider()
                        FileRow(m.title, m.date?.let { dateLabel(at(it).toLocalDate()) }, m.url, "materi/${c.id}", vm, nav)
                    }
                }
            }
        }
    }

    item(key = "ov-note-t") { SectionTitle("Catatan", action = "Tulis") { nav.editor(null, c.id) } }
    if (notes.isEmpty()) {
        item(key = "ov-note-empty") {
            Appear(4) {
                MascotNote("Belum ada catatan. Catatan yang ditulis saat jam kuliah ini otomatis masuk ke folder ini.", Pose.Mikir)
            }
        }
    } else {
        notes.take(2).forEach { n -> item(key = "ov-note${n.id}") { Appear(4) { NoteCard(n, d, now) { nav.editor(n.id, null) } } } }
        if (notes.size > 2) item(key = "ov-note-more") {
            PillButton("Semua catatan (${notes.size})", onClick = { onTab(CourseTab.Catatan) }, container = Tok.Card, content = Tok.Ink)
        }
    }
}

@Composable
private fun NextClassMini(next: ClassItem?, now: ZonedDateTime) {
    if (next == null) {
        FlatCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Blek(Pose.Tidur, 52.dp)
                Spacer(Modifier.width(12.dp))
                Text(
                    "Belum ada jadwal kuliah untuk matkul ini minggu ini.",
                    style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2, modifier = Modifier.weight(1f),
                )
            }
        }
        return
    }
    val live = !now.isBefore(next.start) && now.isBefore(next.end)
    FlatCard(color = Tok.Blue, padding = PaddingValues(20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Tag(if (live) "Sedang kuliah" else "Kuliah berikutnya", Tok.Ink, Tok.OnInk)
                Spacer(Modifier.height(10.dp))
                Text(
                    "${dayName(next.start.toLocalDate())}, ${next.start.format(hm)}–${next.end.format(hm)}",
                    style = MaterialTheme.typography.titleLarge,
                )
                Text(
                    listOfNotNull(next.slot.room, if (live) "selesai ${countdown(now, next.end)}" else countdown(now, next.start))
                        .joinToString(" · "),
                    style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2,
                )
            }
            Blek(if (live) Pose.Baca else Pose.Normal, 64.dp)
        }
    }
}
```

### `app/src/main/java/id/sinau/ui/CourseStyle.kt`
```kotlin
package id.sinau.ui

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Book
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Functions
import androidx.compose.material.icons.rounded.Lan
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import id.sinau.data.Course

/** Warna folder matkul: hanya warna palet Sinau. */
enum class FolderColor(val label: String) {
    Hijau("Hijau"), Biru("Biru"), Pink("Pink"), Abu("Abu");

    val color: Color get() = when (this) {
        Hijau -> Tok.Green
        Biru -> Tok.Blue
        Pink -> Tok.Pink
        Abu -> Tok.CardMuted
    }
}

enum class FolderIcon(val label: String, val icon: ImageVector) {
    Buku("Umum", Icons.Rounded.Book),
    Kode("Pemrograman", Icons.Rounded.Code),
    Rumus("Matematika", Icons.Rounded.Functions),
    Hitung("Hitungan", Icons.Rounded.Calculate),
    Data("Basis data", Icons.Rounded.Storage),
    Jaringan("Jaringan", Icons.Rounded.Lan),
    Chip("Sistem komputer", Icons.Rounded.Memory),
    Listrik("Elektro", Icons.Rounded.Bolt),
    Sains("Sains", Icons.Rounded.Science),
    Ai("AI", Icons.Rounded.Psychology),
    Desain("Desain", Icons.Rounded.Brush),
    Bahasa("Bahasa", Icons.Rounded.Translate),
}

/** Tebakan ikon dari nama matkul (bisa diganti pengguna). Urutan penting: yang lebih spesifik di atas. */
private val iconGuess = listOf(
    listOf("basis data", "database", "big data", "data warehouse") to FolderIcon.Data,
    listOf("kecerdasan", "machine learning", "pembelajaran mesin", "deep learning", "data mining", "visi komputer") to FolderIcon.Ai,
    listOf("jaringan", "network", "komunikasi data", "keamanan", "cloud", "internet") to FolderIcon.Jaringan,
    listOf("pemrograman", "algoritma", "struktur data", "program", "web", "mobile", "perangkat lunak", "software", "basis kode") to FolderIcon.Kode,
    listOf("matematika", "kalkulus", "aljabar", "diskrit", "statistik", "probabilitas", "numerik", "logika") to FolderIcon.Rumus,
    listOf("elektronika", "listrik", "rangkaian", "sinyal", "kontrol", "digital") to FolderIcon.Listrik,
    listOf("sistem operasi", "arsitektur", "organisasi komputer", "mikro", "embedded", "iot") to FolderIcon.Chip,
    listOf("fisika", "kimia", "biologi") to FolderIcon.Sains,
    listOf("desain", "grafis", "multimedia", "interaksi", "animasi", "ui", "ux") to FolderIcon.Desain,
    listOf("bahasa", "inggris", "english", "indonesia", "jepang") to FolderIcon.Bahasa,
    listOf("akuntansi", "ekonomi", "bisnis", "kewirausahaan", "manajemen") to FolderIcon.Hitung,
)

private fun guessIcon(name: String): FolderIcon {
    val n = name.lowercase()
    return iconGuess.firstOrNull { (words, _) -> words.any { w -> n.contains(w) } }?.second ?: FolderIcon.Buku
}

/** Tampilan folder per matkul (warna, ikon, disematkan), disimpan di HP. */
object CourseStyle {
    private val colors = mutableStateMapOf<Int, FolderColor>()
    private val icons = mutableStateMapOf<Int, FolderIcon>()
    private val pins = mutableStateMapOf<Int, Boolean>()

    private fun prefs(ctx: Context) = ctx.getSharedPreferences("sinau_matkul", Context.MODE_PRIVATE)

    fun load(ctx: Context) {
        colors.clear(); icons.clear(); pins.clear()
        for ((k, v) in prefs(ctx).all) {
            val id = k.substringAfter('_').toIntOrNull() ?: continue
            if (k.startsWith("warna_")) {
                val fc = FolderColor.entries.firstOrNull { it.name == v }
                if (fc != null) colors[id] = fc
            } else if (k.startsWith("ikon_")) {
                val fi = FolderIcon.entries.firstOrNull { it.name == v }
                if (fi != null) icons[id] = fi
            } else if (k.startsWith("pin_") && v == true) {
                pins[id] = true
            }
        }
    }

    fun color(c: Course): FolderColor = colors[c.id] ?: FolderColor.entries[Math.floorMod(c.colorIndex, 3)]
    fun icon(c: Course): FolderIcon = icons[c.id] ?: guessIcon(c.nama)
    fun pinned(c: Course): Boolean = pins[c.id] == true

    fun setColor(ctx: Context, c: Course, v: FolderColor) {
        colors[c.id] = v
        prefs(ctx).edit().putString("warna_${c.id}", v.name).apply()
    }

    fun setIcon(ctx: Context, c: Course, v: FolderIcon) {
        icons[c.id] = v
        prefs(ctx).edit().putString("ikon_${c.id}", v.name).apply()
    }

    fun setPinned(ctx: Context, c: Course, v: Boolean) {
        if (v) pins[c.id] = true else pins.remove(c.id)
        prefs(ctx).edit().putBoolean("pin_${c.id}", v).apply()
    }

    /** Disematkan di atas, sisanya urutan asli dari ETHOL. */
    fun sorted(list: List<Course>): List<Course> = list.sortedByDescending { pinned(it) }
}

/** Ringkasan kecil di folder. */
class FolderStats(val files: Int, val pending: Int, val pct: Int?)

/** Folder matkul: tab di atas + badan berwarna; ikon, nama, dan ringkasan isi. */
@Composable
fun FolderCard(c: Course, stats: FolderStats, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val color = CourseStyle.color(c).color
    Column(modifier.clip(RoundedCornerShape(22.dp)).clickable(onClick = onClick)) {
        Box(Modifier.width(72.dp).height(16.dp).clip(RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp)).background(color))
        Column(
            Modifier.fillMaxWidth().height(148.dp)
                .clip(RoundedCornerShape(topEnd = 22.dp, bottomStart = 22.dp, bottomEnd = 22.dp))
                .background(color).padding(16.dp),
        ) {
            Row(verticalAlignment = Alignment.Top) {
                Box(Modifier.size(40.dp).clip(CircleShape).background(Tok.Card), contentAlignment = Alignment.Center) {
                    Icon(CourseStyle.icon(c).icon, null, tint = Tok.Ink, modifier = Modifier.size(22.dp))
                }
                Spacer(Modifier.weight(1f))
                if (CourseStyle.pinned(c)) Icon(Icons.Rounded.PushPin, "Disematkan", tint = Tok.Ink, modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.weight(1f))
            Text(c.nama, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(
                listOfNotNull(
                    "${stats.files} file",
                    stats.pending.takeIf { it > 0 }?.let { "$it tugas" },
                    stats.pct?.let { "$it% hadir" },
                ).joinToString(" · "),
                style = MaterialTheme.typography.labelMedium, color = Tok.Ink2, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** Atur warna, ikon, dan sematan folder; pratinjau ikut berubah langsung. */
@Composable
fun CourseStyleDialog(c: Course, stats: FolderStats, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Tok.Paper,
        title = { Text("Tampilan folder", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column {
                FolderCard(c, stats, Modifier.fillMaxWidth(0.62f)) {}
                Spacer(Modifier.height(16.dp))
                Text("Warna", style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    FolderColor.entries.forEach { fc ->
                        val sel = CourseStyle.color(c) == fc
                        Box(
                            Modifier.size(40.dp).clip(CircleShape).background(fc.color)
                                .then(if (sel) Modifier.border(2.dp, Tok.Ink, CircleShape) else Modifier)
                                .clickable { CourseStyle.setColor(ctx, c, fc) },
                            contentAlignment = Alignment.Center,
                        ) { if (sel) Icon(Icons.Rounded.Check, fc.label, tint = Tok.Ink, modifier = Modifier.size(18.dp)) }
                    }
                }
                Spacer(Modifier.height(16.dp))
                Text("Ikon", style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.height(8.dp))
                FolderIcon.entries.chunked(6).forEach { row ->
                    Row(Modifier.padding(vertical = 3.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        row.forEach { fi ->
                            val sel = CourseStyle.icon(c) == fi
                            Box(
                                Modifier.size(36.dp).clip(RoundedCornerShape(12.dp))
                                    .background(if (sel) Tok.Ink else Tok.Surface)
                                    .clickable { CourseStyle.setIcon(ctx, c, fi) },
                                contentAlignment = Alignment.Center,
                            ) { Icon(fi.icon, fi.label, tint = if (sel) Tok.OnInk else Tok.Ink, modifier = Modifier.size(20.dp)) }
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Sematkan di atas", style = MaterialTheme.typography.titleMedium)
                        Text("Folder ini tampil paling depan.", style = MaterialTheme.typography.labelMedium, color = Tok.Ink3)
                    }
                    Switch(
                        checked = CourseStyle.pinned(c),
                        onCheckedChange = { CourseStyle.setPinned(ctx, c, it) },
                        colors = SwitchDefaults.colors(checkedThumbColor = Tok.OnInk, checkedTrackColor = Tok.Ink),
                    )
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Selesai", color = Tok.Ink) } },
    )
}
```

### `app/src/main/java/id/sinau/ui/KehadiranScreen.kt`
```kotlin
package id.sinau.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.sinau.data.Course
import id.sinau.data.Session
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

private enum class AttLevel(val label: String) { Aman("Aman"), Waspada("Waspada"), Lewat("Lewat batas") }

private class CourseAtt(
    val course: Course,
    val att: Attendance,
    val allowance: Allowance,
    /** Kehadiran akhir semester kalau semua sisa pertemuan dihadiri. */
    val best: Int,
    val sessions: List<Session>,
) {
    val level: AttLevel
        get() = when {
            allowance.left < 0 -> AttLevel.Lewat
            allowance.left <= 1 -> AttLevel.Waspada
            else -> AttLevel.Aman
        }
}

private class AttStats(
    val all: Attendance,
    val courses: List<CourseAtt>,
    /** (label minggu, % hadir atau null kalau minggu itu tidak ada sesi), 8 minggu terakhir. */
    val weeks: List<Pair<String, Int?>>,
    /** Sesi hadir berturut-turut dari yang terbaru (semua matkul). */
    val streak: Int,
    val recent: List<Session>,
)

private fun attStats(d: AppData, today: LocalDate): AttStats {
    val courses = d.courses.mapNotNull { c ->
        val ss = d.sessionsByCourse[c.id].orEmpty().sortedBy { it.time }
        if (ss.isEmpty()) return@mapNotNull null
        val att = attendanceOf(ss)
        val planned = maxOf(PLANNED_MEETINGS, att.total)
        val best = (att.attended + (planned - att.total)) * 100 / planned
        CourseAtt(c, att, allowanceOf(att), best, ss)
    }.sortedWith(compareBy({ it.allowance.left }, { it.course.nama }))

    val monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    val byWeek = d.sessions.groupBy { at(it.time).toLocalDate().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)) }
    val weeks = (7 downTo 0).map { back ->
        val w = monday.minusWeeks(back.toLong())
        val ss = byWeek[w].orEmpty()
        "${w.dayOfMonth}/${w.monthValue}" to (if (ss.isEmpty()) null else ss.count { it.attended } * 100 / ss.size)
    }
    val newest = d.sessions.sortedByDescending { it.time }
    val streak = newest.takeWhile { it.attended }.size
    return AttStats(attendanceOf(d.sessions), courses, weeks, streak, newest.take(12))
}

/** Dashboard kehadiran: total, status per matkul, jatah absen, proyeksi, tren mingguan, riwayat. */
@Composable
fun KehadiranScreen(vm: AppViewModel, nav: Nav) {
    val d by vm.data.collectAsStateWithLifecycle()
    val now by vm.now.collectAsStateWithLifecycle()
    val syncing by vm.syncing.collectAsStateWithLifecycle()
    val st = remember(d, now.toLocalDate()) { attStats(d, now.toLocalDate()) }

    LazyColumn(
        modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item { CircleIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Kembali", nav.pop) }
        item {
            ScreenTitle("Kehadiran", "Batas aman $MIN_ATTENDANCE% per matkul") {
                if (syncing) {
                    Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(Modifier.size(20.dp), color = Tok.Ink, strokeWidth = 2.dp)
                    }
                } else {
                    CircleIconButton(Icons.Rounded.Refresh, "Tarik ulang dari ETHOL", { vm.refresh(manual = true) })
                }
            }
        }
        if (st.all.total == 0) {
            item {
                MascotNote(
                    if (syncing) "Sebentar, Blek sedang menarik rekap presensi dari ETHOL…"
                    else "Belum ada data presensi. Ketuk ↻ untuk menarik rekap dari ETHOL.",
                    if (syncing) Pose.Mikir else Pose.Tidur,
                )
            }
        } else {
            item { Appear(0) { OverviewCard(st) } }
            item { Appear(1) { LevelRow(st) } }
            item { Appear(2) { WeeklyCard(st) } }
            item { SectionTitle("Per matkul", st.courses.size.toString()) }
            items(st.courses, key = { it.course.id }) { c ->
                Box(Modifier.appear(3 + st.courses.indexOf(c)).animateItem()) {
                    CourseAttCard(c) { nav.course(c.course.id, CourseTab.Presensi) }
                }
            }
            item { SectionTitle("Riwayat terbaru") }
            item { RecentCard(st.recent, d) }
        }
    }
}

@Composable
private fun OverviewCard(st: AttStats) {
    val pct = st.all.pct ?: 0
    val safe = pct >= MIN_ATTENDANCE
    FlatCard(color = if (safe) Tok.Green else Tok.Pink, padding = PaddingValues(20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            RingChart(pct / 100f, Tok.Ink, Tok.Card, diameter = 112.dp, stroke = 12.dp) {
                CountUpText(pct, MaterialTheme.typography.headlineSmall, suffix = "%")
            }
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text("Semua matkul", style = MaterialTheme.typography.labelLarge)
                Row(verticalAlignment = Alignment.Bottom) {
                    CountUpText(st.all.attended, MaterialTheme.typography.displayLarge)
                    Text(" / ${st.all.total} sesi", style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2)
                }
                Text(
                    when {
                        st.streak >= 3 -> "Hadir ${st.streak}× berturut-turut. Pertahankan!"
                        st.streak > 0 -> "Sesi terakhir hadir."
                        else -> "Sesi terakhir tidak tercatat."
                    },
                    style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2,
                )
            }
            Blek(if (safe) Pose.Hadir else Pose.Panik, 64.dp)
        }
    }
}

@Composable
private fun LevelRow(st: AttStats) {
    val counts = AttLevel.entries.associateWith { l -> st.courses.count { it.level == l } }
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        AttLevel.entries.forEach { l ->
            val (bg, fg) = when (l) {
                AttLevel.Aman -> Tok.GreenSoft to Tok.GreenInk
                AttLevel.Waspada -> Tok.Surface to Tok.Ink2
                AttLevel.Lewat -> Tok.PinkSoft to Tok.PinkInk
            }
            FlatCard(Modifier.weight(1f).fillMaxHeight(), color = bg, padding = PaddingValues(14.dp)) {
                CountUpText(counts[l] ?: 0, MaterialTheme.typography.headlineSmall, color = fg)
                Text(l.label, style = MaterialTheme.typography.labelMedium, color = fg)
            }
        }
    }
}

@Composable
private fun WeeklyCard(st: AttStats) {
    FlatCard {
        Text("Tren 8 minggu", style = MaterialTheme.typography.titleMedium)
        Text("% hadir per minggu · pink = di bawah $MIN_ATTENDANCE%", style = MaterialTheme.typography.labelMedium, color = Tok.Ink3)
        Spacer(Modifier.height(14.dp))
        BarChart(
            values = st.weeks.map { (it.second ?: 0).toFloat() },
            labels = st.weeks.map { it.first },
            fill = Tok.Green,
            maxValue = 100f,
            height = 120.dp,
            valueText = { if (it == 0f) "" else "${it.toInt()}" },
            colors = st.weeks.map { (_, p) ->
                when {
                    p == null -> Tok.CardMuted
                    p < MIN_ATTENDANCE -> Tok.Pink
                    else -> Tok.Green
                }
            },
        )
    }
}

@Composable
private fun CourseAttCard(c: CourseAtt, onOpen: () -> Unit) {
    val pct = c.att.pct ?: 0
    val (tagBg, tagFg) = when (c.level) {
        AttLevel.Aman -> Tok.GreenSoft to Tok.GreenInk
        AttLevel.Waspada -> Tok.CardMuted to Tok.Ink2
        AttLevel.Lewat -> Tok.Pink to Tok.Ink
    }
    FlatCard(onClick = onOpen) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(c.course.nama, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text("${c.att.attended}/${c.att.total} sesi · ${c.course.dosen}",
                    style = MaterialTheme.typography.labelMedium, color = Tok.Ink3, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Spacer(Modifier.width(10.dp))
            CountUpText(pct, MaterialTheme.typography.titleLarge, suffix = "%")
        }
        Spacer(Modifier.height(10.dp))
        HBar(pct / 100f, if (pct >= MIN_ATTENDANCE) Tok.Green else Tok.Pink, Tok.CardMuted, height = 10.dp)
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Tag(c.level.label, tagBg, tagFg)
            Spacer(Modifier.width(8.dp))
            Text(
                allowanceText(c.allowance), style = MaterialTheme.typography.labelMedium, color = Tok.Ink2,
                modifier = Modifier.weight(1f), maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
        }
        val remaining = maxOf(PLANNED_MEETINGS, c.att.total) - c.att.total
        if (remaining > 0) {
            Spacer(Modifier.height(6.dp))
            Text(
                "Kalau ${remaining} pertemuan sisa dihadiri semua: akhir semester ${c.best}%",
                style = MaterialTheme.typography.labelMedium, color = if (c.best < MIN_ATTENDANCE) Tok.PinkInk else Tok.Ink3,
            )
        }
        Spacer(Modifier.height(10.dp))
        // Titik per pertemuan: hijau hadir, pink tidak tercatat, abu belum berlangsung.
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
            val planned = maxOf(PLANNED_MEETINGS, c.att.total)
            repeat(planned) { i ->
                val s = c.sessions.getOrNull(i)
                Box(
                    Modifier.weight(1f).height(8.dp).clip(CircleShape).background(
                        when {
                            s == null -> Tok.CardMuted
                            s.attended -> Tok.Green
                            else -> Tok.Pink
                        },
                    ),
                )
            }
        }
    }
}

@Composable
private fun RecentCard(list: List<Session>, d: AppData) {
    FlatCard(padding = PaddingValues(vertical = 6.dp)) {
        list.forEachIndexed { i, s ->
            if (i > 0) Box(Modifier.fillMaxWidth().padding(horizontal = 18.dp).height(1.dp).background(Tok.Line))
            val t = at(s.time)
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).padding(horizontal = 18.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(10.dp).clip(CircleShape).background(if (s.attended) Tok.Green else Tok.Pink))
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(d.byId[s.courseId]?.nama.orEmpty(), style = MaterialTheme.typography.labelLarge,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("${dayName(t.toLocalDate())}, ${dateLabel(t.toLocalDate())} · ${t.format(hm)}",
                        style = MaterialTheme.typography.labelMedium, color = Tok.Ink3)
                }
                Text(if (s.attended) "Hadir" else "Tidak tercatat", style = MaterialTheme.typography.labelMedium,
                    color = if (s.attended) Tok.GreenInk else Tok.PinkInk)
            }
        }
    }
}
```

### `app/src/main/java/id/sinau/ui/Mascot.kt`
```kotlin
package id.sinau.ui

import android.content.Context
import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import id.sinau.R
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlin.random.Random

private val BlekInk = Color(0xFF121212)
private val BlekPaper = Color(0xFFFFFFFF)

/**
 * Warna badan Blek (warna tetap dari gambarnya, tidak ikut tema).
 * Badan hitam bermuka putih; badan berwarna/terang bermuka hitam.
 * [Terang] tidak bisa dipilih: dipakai otomatis menggantikan Hitam di mode gelap.
 */
enum class BlekColor(val label: String, val color: Color) {
    Hitam("Hitam", BlekInk),
    Pink("Pink", Color(0xFFFF9ECB)),
    Biru("Biru", Color(0xFF9CCFFF)),
    Hijau("Hijau", Color(0xFF8EE3AC)),
    Terang("Terang", Color(0xFFE8E3DA));

    companion object {
        val choices = listOf(Hitam, Pink, Biru, Hijau)
    }
}

/** Pilihan warna Blek, disimpan di HP dan dibaca semua layar. */
object BlekStyle {
    var color by mutableStateOf(BlekColor.Hitam)
        private set

    private fun prefs(ctx: Context) = ctx.getSharedPreferences("sinau_ui", Context.MODE_PRIVATE)

    fun load(ctx: Context) {
        val saved = prefs(ctx).getString("blek", null)
        color = BlekColor.choices.firstOrNull { it.name == saved } ?: BlekColor.Hitam
    }

    fun save(ctx: Context, c: BlekColor) {
        color = c
        prefs(ctx).edit().putString("blek", c.name).apply()
    }
}

/** Warna kartu tempat Blek berada; kalau sama dengan warna badannya, Blek otomatis pakai badan hitam. */
val LocalCardColor = staticCompositionLocalOf<Color?> { null }

/**
 * Pose Blek. `eyes` = posisi mata (kanvas 300) untuk animasi kedip; null = pose tanpa kedip.
 */
enum class Pose(
    val black: Int, val pink: Int, val blue: Int, val green: Int, val light: Int,
    val eyes: List<Offset>? = null,
) {
    Normal(R.drawable.blek_normal, R.drawable.blek_normal_pink, R.drawable.blek_normal_biru, R.drawable.blek_normal_hijau,
        R.drawable.blek_normal_putih, listOf(Offset(116f, 110f), Offset(131f, 110f))),
    Senang(R.drawable.blek_senang, R.drawable.blek_senang_pink, R.drawable.blek_senang_biru, R.drawable.blek_senang_hijau,
        R.drawable.blek_senang_putih),
    Panik(R.drawable.blek_panik, R.drawable.blek_panik_pink, R.drawable.blek_panik_biru, R.drawable.blek_panik_hijau,
        R.drawable.blek_panik_putih),
    Tidur(R.drawable.blek_tidur, R.drawable.blek_tidur_pink, R.drawable.blek_tidur_biru, R.drawable.blek_tidur_hijau,
        R.drawable.blek_tidur_putih),
    Mikir(R.drawable.blek_mikir, R.drawable.blek_mikir_pink, R.drawable.blek_mikir_biru, R.drawable.blek_mikir_hijau,
        R.drawable.blek_mikir_putih, listOf(Offset(126f, 106f), Offset(141f, 106f))),
    Hadir(R.drawable.blek_hadir, R.drawable.blek_hadir_pink, R.drawable.blek_hadir_biru, R.drawable.blek_hadir_hijau,
        R.drawable.blek_hadir_putih),
    Alarm(R.drawable.blek_alarm, R.drawable.blek_alarm_pink, R.drawable.blek_alarm_biru, R.drawable.blek_alarm_hijau,
        R.drawable.blek_alarm_putih),
    Baca(R.drawable.blek_baca, R.drawable.blek_baca_pink, R.drawable.blek_baca_biru, R.drawable.blek_baca_hijau,
        R.drawable.blek_baca_putih, listOf(Offset(122f, 115f), Offset(137f, 115f)));

    fun res(c: BlekColor): Int = when (c) {
        BlekColor.Hitam -> black
        BlekColor.Pink -> pink
        BlekColor.Biru -> blue
        BlekColor.Hijau -> green
        BlekColor.Terang -> light
    }
}

/** Hormati setelan "Hapus animasi" / skala animasi 0 di Opsi pengembang & aksesibilitas. */
@Composable
fun rememberReducedMotion(): Boolean {
    val ctx = LocalContext.current
    return remember {
        runCatching {
            Settings.Global.getFloat(ctx.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
        }.getOrDefault(false)
    }
}

private fun periodOf(p: Pose) = when (p) {
    Pose.Senang, Pose.Hadir -> 1_100
    Pose.Panik -> 1_400
    Pose.Tidur -> 3_400
    Pose.Mikir -> 3_000
    Pose.Alarm -> 1_600
    else -> 2_600
}

/**
 * Blek beranimasi sesuai pose:
 * Normal/Baca mengangguk pelan & berkedip, Senang/Hadir melompat, Panik gemetar,
 * Tidur bernapas, Mikir memiringkan badan & berkedip, Alarm bergetar seperti jam berdering.
 */
@Composable
fun Blek(
    pose: Pose,
    size: Dp,
    modifier: Modifier = Modifier,
    on: Color? = null,
    tint: BlekColor? = null,
    animate: Boolean = true,
) {
    val chosen = tint ?: BlekStyle.color
    val bg = on ?: LocalCardColor.current
    // Mode gelap: badan hitam tak terlihat, jadi diganti badan terang. Badan yang sama warnanya dengan kartu → hitam/terang.
    val plain = if (Tok.dark) BlekColor.Terang else BlekColor.Hitam
    val body = when {
        chosen == BlekColor.Hitam -> plain
        bg == chosen.color -> plain
        else -> chosen
    }
    val moving = animate && !rememberReducedMotion()

    val phase = if (moving) {
        val inf = rememberInfiniteTransition(label = "blek")
        inf.animateFloat(
            0f, 1f, infiniteRepeatable(tween(periodOf(pose), easing = LinearEasing), RepeatMode.Restart), label = "fase",
        )
    } else remember { mutableFloatStateOf(0f) }

    val enter = remember(pose) { Animatable(if (moving) 0.86f else 1f) }
    LaunchedEffect(pose, moving) { if (moving) enter.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = 320f)) }

    var blink by remember { mutableStateOf(false) }
    if (moving && pose.eyes != null) {
        LaunchedEffect(pose) {
            while (true) {
                delay(Random.nextLong(2_400, 4_800))
                blink = true
                delay(130)
                blink = false
            }
        }
    }

    Box(
        modifier.size(size).graphicsLayer {
            val p = phase.value
            val w = this.size.width
            val s = enter.value
            var dx = 0f
            var dy = 0f
            var rot = 0f
            var sx = 1f
            var sy = 1f
            when (pose) {
                Pose.Normal, Pose.Baca -> dy = -0.018f * sin(2 * PI * p).toFloat()
                Pose.Senang, Pose.Hadir -> {
                    val h = abs(sin(PI * p)).toFloat()
                    val land = (1 - h) * (1 - h) * (1 - h)
                    dy = -0.07f * h
                    sx = 1 + 0.05f * land
                    sy = 1 - 0.05f * land
                }
                Pose.Panik -> {
                    dx = 0.012f * sin(2 * PI * 7 * p).toFloat()
                    dy = -0.01f * sin(2 * PI * p).toFloat()
                }
                Pose.Tidur -> {
                    val b = sin(2 * PI * p).toFloat()
                    sy = 1 + 0.035f * b
                    sx = 1 - 0.015f * b
                }
                Pose.Mikir -> rot = 4f * sin(2 * PI * p).toFloat()
                Pose.Alarm -> rot = if (p < 0.4f) 7f * sin(2 * PI * 10 * p).toFloat() else 0f
            }
            translationX = dx * w
            translationY = dy * w
            rotationZ = rot
            scaleX = sx * s
            scaleY = sy * s
            alpha = ((s - 0.86f) / 0.14f).coerceIn(0f, 1f) * 0.6f + 0.4f
            transformOrigin = TransformOrigin(0.5f, 0.88f)
        },
    ) {
        Image(painterResource(pose.res(body)), contentDescription = null, modifier = Modifier.fillMaxSize())
        val eyes = pose.eyes
        if (blink && eyes != null) {
            val face = if (body == BlekColor.Hitam) BlekPaper else BlekInk
            Canvas(Modifier.fillMaxSize()) {
                val k = this.size.width / 300f
                eyes.forEach { e ->
                    drawCircle(body.color, radius = 6.2f * k, center = Offset(e.x * k, e.y * k))
                    drawLine(face, Offset((e.x - 5f) * k, e.y * k), Offset((e.x + 5f) * k, e.y * k), 3.6f * k, StrokeCap.Round)
                }
            }
        }
    }
}

/** Kartu kosong yang ramah: Blek + pesan. */
@Composable
fun MascotNote(text: String, pose: Pose = Pose.Tidur, color: Color = Tok.Surface) {
    FlatCard(color = color) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Blek(pose, 64.dp)
            Spacer(Modifier.width(14.dp))
            Text(text, style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2, modifier = Modifier.weight(1f))
        }
    }
}
```

### `app/src/main/java/id/sinau/ui/MateriScreen.kt`
```kotlin
package id.sinau.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Refresh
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
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.sinau.data.Course
import id.sinau.data.Materi
import id.sinau.data.isDownloadable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

enum class MateriTab { Materi, Catatan }

fun folderStats(c: Course, d: AppData, materi: List<Materi>) = FolderStats(
    files = materi.count { it.courseId == c.id && it.url != null },
    pending = d.tasks.count { it.courseId == c.id && it.submittedAt == null && it.grade == null && it.deadline != null },
    pct = attendanceOf(d.sessionsByCourse[c.id].orEmpty()).pct,
)

fun latestMateri(all: List<Materi>, n: Int): List<Materi> {
    val files = all.filter { it.url != null }
    return if (files.any { it.date != null }) files.sortedByDescending { it.date ?: 0L }.take(n)
    else files.takeLast(n).reversed()
}

/** Tautan → browser. File → unduh dulu bila belum ada, lalu PDF di app, lainnya di app lain. */
fun openMaterial(ctx: Context, vm: AppViewModel, nav: Nav, url: String, folder: String, title: String) {
    if (!isDownloadable(url)) { openUrl(ctx, url); return }
    val open: (File) -> Unit = { f ->
        if (f.extension.equals("pdf", ignoreCase = true)) nav.pdf(f.path, title) else openLocalFile(ctx, f)
    }
    val local = vm.localFile(url, folder)
    if (local.exists()) open(local) else vm.download(url, folder, open)
}

@Composable
private fun ExtBadge(url: String?) {
    val ext = when {
        url == null -> "—"
        !isDownloadable(url) -> "LINK"
        else -> url.substringBefore('?').substringAfterLast('.').uppercase().take(4)
    }
    val tone = when (ext) {
        "PDF" -> Tone.Pink
        "PPT", "PPTX", "DOC", "DOCX", "XLS", "XLSX" -> Tone.Blue
        "LINK", "MP4" -> Tone.Green
        else -> Tone.Neutral
    }
    Box(
        Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(tone.strong),
        contentAlignment = Alignment.Center,
    ) { Text(ext, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold) }
}

@Composable
fun FileRow(title: String, subtitle: String?, url: String?, folder: String, vm: AppViewModel, nav: Nav) {
    val ctx = LocalContext.current
    val downloading by vm.downloading.collectAsStateWithLifecycle()
    val tick by vm.fileTick.collectAsStateWithLifecycle()
    val isFile = url != null && isDownloadable(url)
    val saved = remember(url, folder, tick) { url != null && isFile && vm.localFile(url, folder).exists() }
    val busy = url != null && url in downloading
    ListRow(
        title = title,
        subtitle = subtitle,
        onClick = url?.let { u -> { openMaterial(ctx, vm, nav, u, folder, title) } },
        leading = { ExtBadge(url) },
        trailing = {
            when {
                busy -> CircularProgressIndicator(Modifier.size(20.dp), color = Tok.Ink, strokeWidth = 2.dp)
                saved -> Icon(Icons.Rounded.CheckCircle, "Tersimpan offline", tint = Tok.GreenInk, modifier = Modifier.size(22.dp))
                isFile -> Icon(Icons.Rounded.Download, "Unduh", tint = Tok.Ink2, modifier = Modifier.size(22.dp))
                url != null -> Icon(Icons.Rounded.Link, "Tautan", tint = Tok.Ink2, modifier = Modifier.size(22.dp))
                else -> {}
            }
        },
    )
}

@Composable
fun MateriScreen(vm: AppViewModel, nav: Nav) {
    val d by vm.data.collectAsStateWithLifecycle()
    val now by vm.now.collectAsStateWithLifecycle()
    val materi by vm.materi.collectAsStateWithLifecycle()
    val notes by vm.notes.collectAsStateWithLifecycle()
    val syncing by vm.materiSyncing.collectAsStateWithLifecycle()
    val tick by vm.fileTick.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableStateOf(MateriTab.Materi) }
    var query by rememberSaveable { mutableStateOf("") }
    val saved = remember(tick, materi) { vm.savedCount() }
    val latest = remember(materi) { latestMateri(materi, 4) }
    val foundMateri = remember(materi, query) {
        if (query.isBlank()) emptyList() else materi.filter { it.title.contains(query, ignoreCase = true) }
    }
    val foundNotes = remember(notes, query) {
        if (query.isBlank()) notes
        else notes.filter { it.title.contains(query, ignoreCase = true) || it.body.contains(query, ignoreCase = true) }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            ScreenTitle("Materi", "${materi.count { it.url != null }} file · $saved offline · ${notes.size} catatan") {
                if (syncing) {
                    Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(Modifier.size(20.dp), color = Tok.Ink, strokeWidth = 2.dp)
                    }
                } else {
                    CircleIconButton(Icons.Rounded.Refresh, "Tarik materi", { vm.refreshMateri() })
                }
            }
        }
        item { Segmented(listOf(MateriTab.Materi to "Materi", MateriTab.Catatan to "Catatan"), tab, fill = true) { tab = it } }
        item { SearchField(query, { query = it }, if (tab == MateriTab.Materi) "Cari judul materi…" else "Cari catatan…") }

        if (tab == MateriTab.Catatan) {
            item { PillButton("Catatan baru", onClick = { nav.editor(null, vm.currentCourseId()) }, icon = Icons.Rounded.Add) }
            if (foundNotes.isEmpty()) {
                item {
                    EmptyNote(
                        if (notes.isEmpty()) "Belum ada catatan. Saat jam kuliah, catatan baru otomatis ditandai ke matkul yang sedang berlangsung."
                        else "Tidak ada yang cocok."
                    )
                }
            } else {
                items(foundNotes, key = { it.id }) { n -> NoteCard(n, d, now) { nav.editor(n.id, null) } }
            }
        } else if (query.isNotBlank()) {
            item {
                if (foundMateri.isEmpty()) {
                    EmptyNote("Tidak ada materi yang cocok.")
                } else {
                    ListCard {
                        foundMateri.forEachIndexed { i, m ->
                            if (i > 0) RowDivider()
                            FileRow(m.title, d.byId[m.courseId]?.nama, m.url, "materi/${m.courseId}", vm, nav)
                        }
                    }
                }
            }
        } else {
            if (materi.isEmpty()) item { MascotNote("Belum ada materi tersimpan. Ketuk ↻ untuk menarik dari ETHOL.", Pose.Baca) }
            if (latest.isNotEmpty()) {
                item { SectionTitle("Terbaru") }
                item {
                    ListCard {
                        latest.forEachIndexed { i, m ->
                            if (i > 0) RowDivider()
                            FileRow(m.title, d.byId[m.courseId]?.nama, m.url, "materi/${m.courseId}", vm, nav)
                        }
                    }
                }
            }
            item { SectionTitle("Folder matkul", d.courses.size.toString()) }
            // Disematkan di depan; tiap folder menunjukkan jumlah file, tugas belum dikumpulkan, dan % hadir.
            CourseStyle.sorted(d.courses).chunked(2).forEachIndexed { r, row ->
                item(key = "folder${row.first().id}") {
                    Row(Modifier.appear(r), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        row.forEach { c ->
                            FolderCard(c, folderStats(c, d, materi), Modifier.weight(1f)) { nav.course(c.id) }
                        }
                        if (row.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

/** Penampil PDF ringan: halaman dirender satu per satu saat terlihat. */
@Composable
fun PdfViewerScreen(path: String, title: String, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val file = remember(path) { File(path) }
    val renderer = remember(file) {
        runCatching { PdfRenderer(ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)) }.getOrNull()
    }
    DisposableEffect(renderer) {
        onDispose { renderer?.let { r -> synchronized(r) { r.close() } } }
    }
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            CircleIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Kembali", onBack)
            Spacer(Modifier.width(10.dp))
            Text(
                title, style = MaterialTheme.typography.titleMedium, maxLines = 1,
                overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
            )
            PillButton("App lain", onClick = { openLocalFile(ctx, file) }, primary = false)
        }
        if (renderer == null) {
            Box(Modifier.padding(16.dp)) { EmptyNote("PDF tidak bisa dibuka di sini. Coba \"App lain\".") }
        } else {
            BoxWithConstraints(Modifier.fillMaxSize()) {
                val widthPx = constraints.maxWidth
                LazyColumn(
                    contentPadding = PaddingValues(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(renderer.pageCount) { i -> PdfPage(renderer, i, widthPx) }
                }
            }
        }
    }
}

@Composable
private fun PdfPage(r: PdfRenderer, index: Int, widthPx: Int) {
    val bmp by produceState<ImageBitmap?>(null, r, index, widthPx) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                synchronized(r) {
                    val page = r.openPage(index)
                    try {
                        val w = widthPx.coerceIn(1, 1440)
                        val h = (w.toFloat() * page.height / page.width).toInt().coerceAtLeast(1)
                        val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                        b.eraseColor(android.graphics.Color.WHITE)
                        page.render(b, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        b.asImageBitmap()
                    } finally {
                        page.close()
                    }
                }
            }.getOrNull()
        }
    }
    val shape = RoundedCornerShape(12.dp)
    val img = bmp
    if (img == null) {
        Box(Modifier.fillMaxWidth().aspectRatio(0.707f).clip(shape).background(Tok.Card))
    } else {
        Image(
            bitmap = img, contentDescription = "Halaman ${index + 1}",
            modifier = Modifier.fillMaxWidth().clip(shape).border(1.dp, Tok.Line, shape),
        )
    }
}
```

### `app/src/main/java/id/sinau/ui/MatkulScreen.kt`
```kotlin
package id.sinau.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.sinau.data.Materi
import id.sinau.data.Session
import id.sinau.data.Task
import kotlin.math.roundToInt

enum class CourseTab(val label: String) {
    Ringkasan("Ringkasan"), Materi("Materi"), Tugas("Tugas"), Presensi("Presensi"), Catatan("Catatan")
}

private const val DAY_MS = 86_400_000L

/**
 * Materi dikelompokkan per pertemuan: tanggal unggah dicocokkan dengan tanggal sesi presensi matkul itu.
 * Tanpa data sesi → per pekan. Tanpa tanggal sama sekali → satu daftar.
 */
private fun groupMateri(files: List<Materi>, sessions: List<Session>): List<Pair<String, List<Materi>>> {
    if (files.none { it.date != null }) return listOf("" to files)
    val times = sessions.map { it.time }.sorted()
    return files.sortedByDescending { it.date ?: 0L }.groupBy { m ->
        val dt = m.date
        if (dt == null) {
            "Tanpa tanggal"
        } else {
            val day = at(dt).toLocalDate()
            val n = times.count { it <= dt + DAY_MS / 2 }
            if (times.isNotEmpty() && n > 0) "Pertemuan $n" else {
                val monday = day.minusDays((day.dayOfWeek.value - 1).toLong())
                "Pekan ${dateLabel(monday)}"
            }
        }
    }.toList()
}

@Composable
fun CourseScreen(vm: AppViewModel, nav: Nav, courseId: Int, initial: CourseTab) {
    val ctx = LocalContext.current
    val d by vm.data.collectAsStateWithLifecycle()
    val now by vm.now.collectAsStateWithLifecycle()
    val notes by vm.notes.collectAsStateWithLifecycle()
    val materi by vm.materi.collectAsStateWithLifecycle()
    val syncing by vm.syncing.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableStateOf(initial) }
    var styling by remember { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var contact by remember { mutableStateOf<Pair<String?, String?>>(null to null) }
    val c = d.byId[courseId]
    LaunchedEffect(courseId, c != null) {
        if (c != null) contact = runCatching { vm.contact(c) }.getOrDefault(null to null)
    }
    if (c == null) {
        Column(Modifier.fillMaxSize().statusBarsPadding().padding(16.dp)) {
            CircleIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Kembali", nav.pop)
            Spacer(Modifier.height(12.dp))
            EmptyNote("Mata kuliah tidak ditemukan.")
        }
        return
    }
    val sessions = d.sessionsByCourse[courseId].orEmpty()
    // Warna hero = warna folder matkul (bisa diatur); status kehadiran ada di tab Ringkasan & Presensi.
    val hero = CourseStyle.color(c).color
    val tasks = remember(d) { d.tasks.filter { it.courseId == courseId }.sortedByDescending { it.deadline ?: 0L } }
    val files = remember(materi) { materi.filter { it.courseId == courseId } }
    val courseNotes = remember(notes) { notes.filter { it.courseId == courseId } }
    val nowMs = now.toInstant().toEpochMilli()
    val pending = remember(d, now) {
        tasks.filter { t ->
            val dl = t.deadline
            t.submittedAt == null && t.grade == null && dl != null && dl > nowMs - 7 * DAY_MS
        }.sortedBy { it.deadline }
    }
    val groups = remember(files, sessions, query) {
        groupMateri(if (query.isBlank()) files else files.filter { it.title.contains(query, ignoreCase = true) }, sessions)
    }
    val next = remember(d, now) { nextClassOf(courseId, d, now) }
    val info = listOfNotNull(
        c.kelas.ifBlank { null },
        next?.let { "${dayName(it.start.toLocalDate())} ${it.start.format(hm)}" + (it.slot.room?.let { r -> " · $r" } ?: "") },
    ).joinToString(" · ")

    LazyColumn(
        modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircleIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Kembali", nav.pop)
                Spacer(Modifier.weight(1f))
                val pinned = CourseStyle.pinned(c)
                CircleIconButton(
                    if (pinned) Icons.Rounded.PushPin else Icons.Outlined.PushPin,
                    if (pinned) "Lepas sematan" else "Sematkan folder",
                    { CourseStyle.setPinned(ctx, c, !pinned) },
                )
                Spacer(Modifier.width(8.dp))
                CircleIconButton(Icons.Rounded.Palette, "Atur tampilan folder", { styling = true })
            }
        }
        item {
            FlatCard(color = hero, padding = PaddingValues(22.dp)) {
                Box(Modifier.size(44.dp).clip(CircleShape).background(Tok.Card), contentAlignment = Alignment.Center) {
                    Icon(CourseStyle.icon(c).icon, null, tint = Tok.Ink, modifier = Modifier.size(24.dp))
                }
                Spacer(Modifier.height(12.dp))
                Text(c.nama, style = MaterialTheme.typography.headlineSmall)
                Spacer(Modifier.height(4.dp))
                Text(c.dosen, style = MaterialTheme.typography.bodyLarge)
                if (info.isNotBlank()) Text(info, style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2)
                Spacer(Modifier.height(16.dp))
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    contact.first?.let { email ->
                        PillButton("Email dosen", onClick = { openUrl(ctx, "mailto:$email") }, icon = Icons.Rounded.Email)
                    }
                    contact.second?.let { url ->
                        PillButton("Kelas virtual", onClick = { openUrl(ctx, url) }, icon = Icons.Rounded.Videocam, container = Tok.Card, content = Tok.Ink)
                    }
                    PillButton(
                        "ETHOL", onClick = { openUrl(ctx, "https://ethol.pens.ac.id/mahasiswa/matakuliah/$courseId") },
                        icon = Icons.Rounded.Language, container = Tok.Card, content = Tok.Ink,
                    )
                }
            }
        }
        item {
            PillButton(
                "Tanya AI soal matkul ini", icon = Icons.Rounded.AutoAwesome,
                container = Tok.Pink, content = Tok.Ink, modifier = Modifier.fillMaxWidth(),
                onClick = { nav.ai("Apa yang perlu aku perhatikan di matkul ${c.nama}? Cek tugas, kehadiran, dan materi terbarunya.") },
            )
        }
        item {
            Row(Modifier.horizontalScroll(rememberScrollState())) {
                Segmented(CourseTab.entries.map { it to it.label }, tab) { tab = it }
            }
        }
        when (tab) {
            CourseTab.Ringkasan -> overviewItems(
                vm, nav, c, d, now, next, sessions, pending, files, courseNotes,
                onTab = { tab = it },
            )
            CourseTab.Materi ->
                if (files.isEmpty()) {
                    item { MascotNote("Belum ada materi di matkul ini. Tarik ulang dari tab Materi.", Pose.Baca) }
                } else {
                    if (files.size > 6) item { SearchField(query, { query = it }, "Cari di materi ${c.nama}…") }
                    if (groups.all { it.second.isEmpty() }) item { EmptyNote("Tidak ada materi yang cocok.") }
                    groups.forEachIndexed { gi, (label, list) ->
                        if (list.isNotEmpty()) {
                            if (label.isNotBlank()) item(key = "g$label") { SectionTitle(label, list.size.toString()) }
                            item(key = "l$label") {
                                ListCard(Modifier.appear(gi)) {
                                    list.forEachIndexed { i, m ->
                                        if (i > 0) RowDivider()
                                        FileRow(m.title, m.date?.let { dateLabel(at(it).toLocalDate()) }, m.url, "materi/$courseId", vm, nav)
                                    }
                                }
                            }
                        }
                    }
                }
            CourseTab.Tugas -> {
                val graded = tasks.filter { it.grade != null }.sortedBy { it.deadline ?: 0L }.takeLast(8)
                if (graded.size >= 2) item { GradeChart(graded) }
                if (tasks.isEmpty()) item { MascotNote("Belum ada tugas di matkul ini.", Pose.Senang) }
                else item { TaskStack(tasks, d, now) { nav.task(it.id) } }
            }
            CourseTab.Presensi -> item { AttendanceDetail(sessions, syncing) { vm.refreshAttendance(courseId) } }
            CourseTab.Catatan -> {
                item { PillButton("Catatan baru", onClick = { nav.editor(null, courseId) }, icon = Icons.Rounded.Edit) }
                if (courseNotes.isEmpty()) item { MascotNote("Belum ada catatan. Catatan yang ditulis saat jam kuliah ini otomatis masuk ke sini.", Pose.Mikir) }
                else items(courseNotes, key = { it.id }) { n -> NoteCard(n, d, now) { nav.editor(n.id, null) } }
            }
        }
    }
    if (styling) CourseStyleDialog(c, folderStats(c, d, materi)) { styling = false }
}

@Composable
private fun AttendanceDetail(sessions: List<Session>, syncing: Boolean, onRefresh: () -> Unit) {
    val att = attendanceOf(sessions)
    val pct = att.pct
    val al = allowanceOf(att)
    Column {
        if (att.total > 0) {
            FlatCard(color = if (al.left <= 1) Tok.Pink else Tok.Green) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Blek(
                        when {
                            al.left < 0 -> Pose.Panik
                            al.left <= 1 -> Pose.Mikir
                            else -> Pose.Senang
                        },
                        60.dp,
                    )
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            if (al.left >= 0) "Sisa jatah absen: ${al.left}×" else "Lewat batas ${-al.left}×",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(allowanceText(al), style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2)
                        Text(
                            "Asumsi $PLANNED_MEETINGS pertemuan, wajib hadir $MIN_ATTENDANCE%.",
                            style = MaterialTheme.typography.labelMedium, color = Tok.Ink3,
                        )
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
        }
        FlatCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                RingChart(
                    (pct ?: 0) / 100f, if ((pct ?: 100) < MIN_ATTENDANCE) Tok.Pink else Tok.Green,
                    Tok.CardMuted, diameter = 92.dp, stroke = 12.dp,
                ) { Text(pct?.let { "$it%" } ?: "–", style = MaterialTheme.typography.titleMedium) }
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    Text("Kehadiran", style = MaterialTheme.typography.titleMedium)
                    Text(
                        if (att.total == 0) "Belum ada data. Tarik ulang di bawah." else "Hadir ${att.attended} dari ${att.total} sesi",
                        style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2,
                    )
                    val missed = att.total - att.attended
                    if (missed > 0) Text("$missed sesi tidak tercatat", style = MaterialTheme.typography.labelLarge, color = Tok.PinkInk)
                }
            }
            if (sessions.isNotEmpty()) {
                Spacer(Modifier.height(16.dp))
                sessions.chunked(7).forEachIndexed { row, chunk ->
                    Row(Modifier.padding(vertical = 3.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        chunk.forEachIndexed { i, s ->
                            Box(
                                Modifier.size(34.dp).clip(CircleShape).background(if (s.attended) Tok.Green else Tok.Pink),
                                contentAlignment = Alignment.Center,
                            ) { Text("${row * 7 + i + 1}", style = MaterialTheme.typography.labelLarge) }
                        }
                    }
                }
                val missedList = sessions.filter { !it.attended }
                if (missedList.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    missedList.forEach { s ->
                        val t = at(s.time)
                        Text(
                            "• ${dayName(t.toLocalDate())}, ${dateLabel(t.toLocalDate())} ${t.format(hm)}",
                            style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2,
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    listOf(Tok.Green to "Hadir", Tok.Pink to "Tidak tercatat").forEach { (color, label) ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(10.dp).clip(CircleShape).background(color))
                            Spacer(Modifier.width(4.dp))
                            Text(label, style = MaterialTheme.typography.labelMedium, color = Tok.Ink2)
                        }
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            PillButton(
                if (syncing) "Menarik…" else "Tarik ulang dari ETHOL", icon = Icons.Rounded.Refresh,
                container = Tok.Card, content = Tok.Ink, onClick = { if (!syncing) onRefresh() },
            )
        }
    }
}

@Composable
private fun GradeChart(graded: List<Task>) {
    FlatCard {
        Text("Nilai tugas", style = MaterialTheme.typography.titleMedium)
        Text(
            "rata-rata ${graded.mapNotNull { it.grade }.average().roundToInt()}",
            style = MaterialTheme.typography.labelMedium, color = Tok.Ink3,
        )
        Spacer(Modifier.height(12.dp))
        BarChart(
            values = graded.map { (it.grade ?: 0.0).toFloat() },
            labels = graded.indices.map { "T${it + 1}" },
            fill = Tok.Blue, highlight = graded.lastIndex, highlightFill = Tok.Pink,
            height = 110.dp, maxValue = 100f, valueText = { it.roundToInt().toString() },
        )
    }
}
```

### `app/src/main/java/id/sinau/ui/Motion.kt`
```kotlin
package id.sinau.ui

import android.os.SystemClock
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

/** Waktu (uptime) saat layar yang sedang tampil mulai dibuat. Disediakan Root untuk tiap layar. */
val LocalScreenStart = staticCompositionLocalOf { 0L }

/**
 * Muncul sambil naik sedikit dan memudar, bergantian menurut [index].
 * Hanya untuk elemen yang tampil saat layar baru dibuka; elemen yang muncul karena digulir tidak dianimasikan.
 */
fun Modifier.appear(index: Int): Modifier = composed {
    val reduced = rememberReducedMotion()
    val start = LocalScreenStart.current
    val animate = remember { !reduced && SystemClock.uptimeMillis() - start < 700 }
    val p = remember { Animatable(if (animate) 0f else 1f) }
    if (animate) {
        LaunchedEffect(Unit) {
            delay(index.coerceIn(0, 8) * 45L)
            p.animateTo(1f, tween(380, easing = FastOutSlowInEasing))
        }
    }
    graphicsLayer {
        alpha = p.value
        translationY = (1f - p.value) * 22.dp.toPx()
    }
}

/** Pembungkus [appear] untuk isi item LazyColumn. */
@Composable
fun Appear(index: Int, content: @Composable () -> Unit) {
    Box(Modifier.appear(index)) { content() }
}

/** Angka yang menghitung naik ke nilainya (dan bergeser halus kalau nilainya berubah). */
@Composable
fun CountUpText(
    value: Int,
    style: TextStyle,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    prefix: String = "",
    suffix: String = "",
) {
    val reduced = rememberReducedMotion()
    val anim = remember { Animatable(if (reduced) value.toFloat() else 0f) }
    LaunchedEffect(value) {
        if (reduced) anim.snapTo(value.toFloat())
        else anim.animateTo(value.toFloat(), tween(750, easing = FastOutSlowInEasing))
    }
    Text("$prefix${anim.value.roundToInt()}$suffix", style = style, color = color, modifier = modifier)
}

/** Kotak abu dengan kilau bergerak, pengganti kartu selama data pertama dimuat. */
@Composable
fun Skeleton(modifier: Modifier = Modifier, height: Dp = 96.dp, shape: Shape = RoundedCornerShape(28.dp)) {
    val reduced = rememberReducedMotion()
    val x: State<Float> = if (reduced) {
        remember { mutableFloatStateOf(0.5f) }
    } else {
        rememberInfiniteTransition(label = "kilau").animateFloat(
            -0.6f, 1.6f, infiniteRepeatable(tween(1_300, easing = LinearEasing), RepeatMode.Restart), label = "x",
        )
    }
    Box(
        modifier.fillMaxWidth().height(height).clip(shape).drawBehind {
            val w = size.width
            val c = x.value
            drawRect(
                Brush.linearGradient(
                    listOf(Tok.Surface, Tok.CardMuted, Tok.Surface),
                    start = Offset(w * (c - 0.4f), 0f),
                    end = Offset(w * (c + 0.4f), size.height),
                ),
            )
        },
    )
}

/**
 * Perayaan hanya untuk perubahan yang dilihat langsung: kartu pernah tampil "terbuka" ([arm]),
 * lalu berubah jadi "selesai" ([consume] = true sekali). Membuka app saat sudah selesai tidak memicu confetti.
 */
object Celebrate {
    private val armed = mutableSetOf<String>()
    fun arm(key: String) { armed.add(key) }
    fun consume(key: String): Boolean = armed.remove(key)
}

private class Bit(val angle: Float, val speed: Float, val spin: Float, val color: Int, val w: Float, val h: Float)

/**
 * Ledakan confetti kecil di atas isi [content] (warna palet Sinau, tanpa garis).
 * Diputar sekali saat pertama tampil, kalau [play] true.
 */
@Composable
fun ConfettiBox(play: Boolean, modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    val reduced = rememberReducedMotion()
    val run = play && !reduced
    val t = remember { Animatable(if (run) 0f else 1f) }
    if (run) LaunchedEffect(Unit) { t.animateTo(1f, tween(1_400, easing = LinearEasing)) }
    val bits = remember {
        List(26) {
            Bit(
                angle = (-PI / 2 + (Random.nextFloat() - 0.5f) * PI * 1.4f).toFloat(),
                speed = 0.55f + Random.nextFloat() * 0.6f,
                spin = (Random.nextFloat() - 0.5f) * 720f,
                color = it % 3,
                w = 6f + Random.nextFloat() * 5f,
                h = 10f + Random.nextFloat() * 6f,
            )
        }
    }
    Box(modifier) {
        content()
        if (t.value < 1f) {
            val palette = listOf(Color(0xFFFF9ECB), Color(0xFF9CCFFF), Color(0xFF8EE3AC))
            Canvas(Modifier.fillMaxSize()) {
                val p = t.value
                val origin = Offset(size.width * 0.5f, size.height * 0.55f)
                val reach = size.minDimension * 0.9f
                bits.forEach { b ->
                    val d = reach * b.speed * (1f - (1f - p) * (1f - p))
                    val gravity = reach * 0.55f * p * p
                    val pos = Offset(origin.x + cos(b.angle) * d, origin.y + sin(b.angle) * d + gravity)
                    rotate(b.spin * p, pos) {
                        drawRect(
                            palette[b.color].copy(alpha = ((1f - p) * 1.6f).coerceIn(0f, 1f)),
                            topLeft = Offset(pos.x - b.w / 2, pos.y - b.h / 2),
                            size = Size(b.w * density / 2.5f, b.h * density / 2.5f),
                        )
                    }
                }
            }
        }
    }
}
```

### `app/src/main/java/id/sinau/ui/PresensiUi.kt`
```kotlin
package id.sinau.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.rounded.HowToReg
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.text.HtmlCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.sinau.data.Course
import id.sinau.data.etholFileUrl

/**
 * Tombol presensi 1-tap: mengirim presensi ke ETHOL persis seperti tombol di web.
 * Tidak pernah otomatis; selalu menunggu ketukanmu.
 */
@Composable
fun PresensiButton(vm: AppViewModel, course: Course, key: String?, modifier: Modifier = Modifier) {
    val busy by vm.presensiBusy.collectAsStateWithLifecycle()
    val mine = busy == course.id
    Row(
        modifier.fillMaxWidth().clip(CircleShape).background(Tok.Ink)
            .clickable(enabled = busy == null) { vm.submitPresensi(course.id, key) }
            .heightIn(min = 56.dp).padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
    ) {
        if (mine) CircularProgressIndicator(Modifier.size(20.dp), color = Tok.OnInk, strokeWidth = 2.dp)
        else Icon(Icons.Rounded.HowToReg, null, tint = Tok.OnInk, modifier = Modifier.size(22.dp))
        Text(if (mine) "Mengirim presensi…" else "Presensi sekarang", style = MaterialTheme.typography.labelLarge, color = Tok.OnInk)
    }
}

/** Kartu presensi kuliah pengganti (dibuka di luar jadwal; terdeteksi dari notif ETHOL). */
@Composable
fun PenggantiCard(vm: AppViewModel, course: Course, key: String?) {
    val ctx = LocalContext.current
    FlatCard(color = Tok.Green, padding = PaddingValues(20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Tag("PRESENSI DIBUKA · DI LUAR JADWAL", Tok.Ink, Tok.OnInk)
                Spacer(Modifier.height(12.dp))
                Text(course.nama, style = MaterialTheme.typography.headlineSmall)
                Text("Kemungkinan kuliah pengganti", style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2)
            }
            Blek(Pose.Panik, 64.dp)
        }
        Spacer(Modifier.height(16.dp))
        PresensiButton(vm, course, key)
        Spacer(Modifier.height(8.dp))
        PillButton(
            "Buka di ETHOL", icon = Icons.Rounded.Language, container = Tok.Card, content = Tok.Ink,
            modifier = Modifier.fillMaxWidth(),
            onClick = { openUrl(ctx, "https://ethol.pens.ac.id/mahasiswa/matakuliah/${course.id}") },
        )
    }
}

/** Kontrak kuliah/RPS yang wajib disetujui sebelum ETHOL menerima presensi. */
@Composable
fun KontrakDialog(p: KontrakPrompt, onAgree: () -> Unit, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val text = remember(p.kontrak.isi) {
        HtmlCompat.fromHtml(p.kontrak.isi.orEmpty(), HtmlCompat.FROM_HTML_MODE_COMPACT).toString().trim()
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Tok.Paper,
        shape = RoundedCornerShape(28.dp),
        title = {
            Column {
                Text("Kontrak kuliah", style = MaterialTheme.typography.titleLarge)
                Text(p.course.nama, style = MaterialTheme.typography.bodyMedium, color = Tok.Ink3)
            }
        },
        text = {
            Column(Modifier.heightIn(max = 380.dp).verticalScroll(rememberScrollState())) {
                Text(
                    "ETHOL meminta kontrak kuliah ini disetujui dulu sebelum presensi bisa dikirim.",
                    style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2,
                )
                Spacer(Modifier.height(12.dp))
                if (text.isNotBlank() && text != "-") {
                    Text(text, style = MaterialTheme.typography.bodyMedium, color = Tok.Ink)
                    Spacer(Modifier.height(12.dp))
                }
                p.kontrak.urlRps?.let { url ->
                    PillButton(
                        "Lihat RPS", icon = Icons.Outlined.Description, primary = false,
                        onClick = { openUrl(ctx, etholFileUrl(url)) },
                    )
                }
            }
        },
        confirmButton = { PillButton("Setuju & presensi", onClick = onAgree) },
        dismissButton = { PillButton("Nanti", onClick = onDismiss, primary = false) },
    )
}
```

### `app/src/main/java/id/sinau/ui/Root.kt`
```kotlin
package id.sinau.ui

import android.widget.Toast
import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import id.sinau.container
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow

sealed interface Route {
    data class CoursePage(val id: Int, val tab: CourseTab) : Route
    data class TaskDetail(val id: Int) : Route
    data class Pdf(val path: String, val title: String) : Route
    data object Notes : Route
    data object Notifs : Route
    data object Settings : Route
    data class Ai(val prompt: String?, val nonce: Long = System.nanoTime()) : Route
    data class Editor(val noteId: Long?, val courseId: Int?) : Route
    data class ExamPage(val id: Int) : Route
    data object Alarms : Route
    data object Kehadiran : Route
}

class Nav(private val push: (Route) -> Unit, val pop: () -> Unit) {
    fun course(id: Int, tab: CourseTab = CourseTab.Ringkasan) = push(Route.CoursePage(id, tab))
    fun task(id: Int) = push(Route.TaskDetail(id))
    fun pdf(path: String, title: String) = push(Route.Pdf(path, title))
    fun notes() = push(Route.Notes)
    fun notifs() = push(Route.Notifs)
    fun settings() = push(Route.Settings)
    fun ai(prompt: String?) = push(Route.Ai(prompt))
    fun editor(noteId: Long?, courseId: Int?) = push(Route.Editor(noteId, courseId))
    fun exam(id: Int) = push(Route.ExamPage(id))
    fun alarms() = push(Route.Alarms)
    fun kehadiran() = push(Route.Kehadiran)
}

/** Tujuan yang diminta dari luar app (widget, tile, notifikasi). Diisi oleh MainActivity. */
object DeepLinks {
    val target = MutableStateFlow<String?>(null)
}

@Composable
fun SinauRoot() {
    val app = LocalContext.current.container
    var loggedIn by remember { mutableStateOf(app.cookies.hasSession()) }
    if (!loggedIn) {
        LoginScreen(onLoggedIn = { loggedIn = true })
    } else {
        MainShell(
            onSessionExpired = {
                app.cookies.clear(alsoWebView = false) // sesi CAS tetap ada → masuk ulang otomatis
                loggedIn = false
            },
            onLogout = {
                app.cookies.clear(alsoWebView = true)
                loggedIn = false
            },
        )
    }
}

@Composable
private fun MainShell(onSessionExpired: () -> Unit, onLogout: () -> Unit) {
    val ctx = LocalContext.current
    val vm: AppViewModel = viewModel { AppViewModel(ctx.container.repo, ctx.applicationContext) }
    var tab by rememberSaveable { mutableStateOf(Tab.Beranda) }
    val stack = remember { mutableStateListOf<Route>() }
    val nav = remember { Nav(push = { stack.add(it) }, pop = { if (stack.isNotEmpty()) stack.removeAt(stack.lastIndex) }) }
    val expired by vm.expired.collectAsStateWithLifecycle()
    val message by vm.message.collectAsStateWithLifecycle()
    val link by DeepLinks.target.collectAsStateWithLifecycle()
    val kontrak by vm.kontrakPrompt.collectAsStateWithLifecycle()
    val lifecycle = LocalLifecycleOwner.current.lifecycle

    LaunchedEffect(Unit) { vm.refreshIfStale() }
    // Selama app terlihat: tiap 2 menit cek notif ETHOL (kuliah pengganti) dan presensi kuliah yang berjalan.
    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                vm.pollNotifs()
                vm.checkPresensi()
                delay(120_000)
            }
        }
    }
    LaunchedEffect(expired) {
        if (expired) { vm.expired.value = false; onSessionExpired() }
    }
    LaunchedEffect(message) {
        message?.let { Toast.makeText(ctx, it, Toast.LENGTH_SHORT).show(); vm.message.value = null }
    }
    LaunchedEffect(link) {
        val l = link
        when {
            l == null -> {}
            l == "capture" -> nav.editor(null, vm.currentCourseId())
            l == "notif" -> nav.notifs()
            l == "ai" -> nav.ai(null)
            l == "home" || l == "presensi" -> { stack.clear(); tab = Tab.Beranda; vm.checkPresensi() }
            // Dari tombol "Presensi sekarang" di notifikasi: presensi_now:<courseId>:<key>
            l.startsWith("presensi_now:") -> {
                stack.clear(); tab = Tab.Beranda
                val parts = l.split(':')
                parts.getOrNull(1)?.toIntOrNull()?.let { id -> vm.submitPresensi(id, parts.getOrNull(2)?.ifBlank { null }) }
                vm.checkPresensi()
            }
            l.startsWith("task:") -> l.substringAfter(':').toIntOrNull()?.let { nav.task(it) }
            l.startsWith("exam:") -> l.substringAfter(':').toIntOrNull()?.let { nav.exam(it) }
            l == "alarms" -> nav.alarms()
            l == "kehadiran" -> nav.kehadiran()
        }
        if (l != null) DeepLinks.target.value = null
    }
    BackHandler(enabled = stack.isNotEmpty() && stack.last() !is Route.Editor) { nav.pop() }

    val reduced = rememberReducedMotion()
    Box(Modifier.fillMaxSize().background(Tok.Paper)) {
        // Layar baru meluncur dari kanan; kembali meluncur dari kiri. Kedalaman tumpukan menentukan arah.
        AnimatedContent(
            targetState = stack.lastOrNull() to stack.size,
            transitionSpec = {
                if (reduced) {
                    EnterTransition.None togetherWith ExitTransition.None
                } else {
                    val dir = if (targetState.second > initialState.second) 1 else -1
                    (slideInHorizontally(tween(300, easing = FastOutSlowInEasing)) { w -> dir * w / 4 } + fadeIn(tween(220)))
                        .togetherWith(slideOutHorizontally(tween(300, easing = FastOutSlowInEasing)) { w -> -dir * w / 10 } + fadeOut(tween(160)))
                        .using(SizeTransform(clip = false))
                }
            },
            label = "layar",
        ) { (top, _) ->
            // Tiap layar mencatat kapan ia mulai tampil, untuk animasi "muncul bergantian".
            CompositionLocalProvider(LocalScreenStart provides remember { SystemClock.uptimeMillis() }) {
                Box(Modifier.fillMaxSize().background(Tok.Paper)) {
                    ShellContent(top, tab, { tab = it }, vm, nav, onLogout, reduced)
                }
            }
        }
        kontrak?.let { p -> KontrakDialog(p, onAgree = { vm.agreeKontrak() }, onDismiss = { vm.dismissKontrak() }) }
    }
}

@Composable
private fun BoxScope.ShellContent(
    top: Route?,
    tab: Tab,
    setTab: (Tab) -> Unit,
    vm: AppViewModel,
    nav: Nav,
    onLogout: () -> Unit,
    reduced: Boolean,
) {
    when (top) {
        null -> {
            // Ganti tab: memudar singkat, bilah navigasi tetap diam di tempat.
            AnimatedContent(
                targetState = tab,
                transitionSpec = {
                    if (reduced) EnterTransition.None togetherWith ExitTransition.None
                    else fadeIn(tween(220, delayMillis = 60)) togetherWith fadeOut(tween(120))
                },
                label = "tab",
            ) { t ->
                CompositionLocalProvider(LocalScreenStart provides remember { SystemClock.uptimeMillis() }) {
                when (t) {
                    Tab.Beranda -> HomeScreen(vm, nav, setTab)
                    Tab.Agenda -> AgendaScreen(vm, nav)
                    Tab.Tugas -> TugasScreen(vm, nav)
                    Tab.Materi -> MateriScreen(vm, nav)
                }
                }
            }
            FloatingNav(
                current = tab,
                onSelect = setTab,
                onAi = { nav.ai(null) },
                modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 12.dp),
            )
        }
        is Route.CoursePage -> key(top) { CourseScreen(vm, nav, top.id, top.tab) }
        is Route.TaskDetail -> key(top) { TaskDetailScreen(vm, nav, top.id) }
        is Route.Pdf -> key(top) { PdfViewerScreen(top.path, top.title, nav.pop) }
        Route.Notes -> NotesScreen(vm, nav)
        Route.Notifs -> NotifScreen(vm, nav)
        Route.Settings -> SettingsScreen(vm, nav, onLogout)
        is Route.Ai -> key(top) { AiScreen(vm, nav, top.prompt) }
        is Route.Editor -> key(top) { NoteEditorScreen(vm, top.noteId, top.courseId, onClose = nav.pop) }
        is Route.ExamPage -> key(top) { ExamScreen(vm, nav, top.id) }
        Route.Alarms -> AlarmScreen(vm, nav)
        Route.Kehadiran -> KehadiranScreen(vm, nav)
    }
}
```

### `app/src/main/java/id/sinau/ui/SettingsScreen.kt`
```kotlin
package id.sinau.ui

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.sinau.ai.AiConfig
import id.sinau.ai.AiProvider
import id.sinau.system.CalendarSync
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(vm: AppViewModel, nav: Nav, onLogout: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val saved by vm.aiConfig.collectAsStateWithLifecycle()
    val calendarOn by vm.calendarOn.collectAsStateWithLifecycle()
    var provider by remember(saved) { mutableStateOf(AiProvider.entries.firstOrNull { it.name == saved.provider } ?: AiProvider.Gemini) }
    var baseUrl by remember(saved) { mutableStateOf(saved.baseUrl) }
    var key by remember(saved) { mutableStateOf(saved.apiKey) }
    var model by remember(saved) { mutableStateOf(saved.model) }
    var models by remember { mutableStateOf<List<String>>(emptyList()) }
    var status by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val draft = AiConfig(provider.name, baseUrl.trim(), model.trim(), key.trim())
    val calPerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { res ->
        if (res.values.all { it }) vm.setCalendar(true) else status = "Izin kalender ditolak."
    }
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) vm.exportBackup(uri)
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.importBackup(uri)
    }
    var diag by remember { mutableStateOf<List<Pair<String, String>>?>(null) }
    val run: (String, suspend () -> String) -> Unit = { label, block ->
        if (!busy) {
            busy = true
            status = label
            scope.launch {
                status = runCatching { block() }.getOrElse { it.message ?: "Gagal" }
                busy = false
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item { CircleIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Kembali", nav.pop) }
        item { ScreenTitle("Pengaturan") }

        item { SectionTitle("Asisten AI") }
        item {
            FlatCard {
                Text("Penyedia", style = MaterialTheme.typography.labelLarge, color = Tok.Ink2)
                Spacer(Modifier.height(8.dp))
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AiProvider.entries.forEach { p ->
                        ChoiceChip(p.label, provider == p) {
                            provider = p
                            if (p != AiProvider.Lainnya) baseUrl = p.baseUrl
                            model = p.defaultModel
                            models = emptyList()
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
                if (provider == AiProvider.Lainnya) {
                    Field("Base URL (format OpenAI)", baseUrl) { baseUrl = it }
                    Spacer(Modifier.height(12.dp))
                }
                Field("API key", key, secret = true) { key = it }
                if (provider.keyUrl.isNotBlank()) {
                    Text(
                        "Ambil API key ${provider.label} →", style = MaterialTheme.typography.labelLarge, color = Tok.BlueInk,
                        modifier = Modifier.padding(top = 8.dp).clickable { openUrl(ctx, provider.keyUrl) },
                    )
                }
                Spacer(Modifier.height(12.dp))
                Field("Model", model) { model = it }
                if (models.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        models.forEach { m -> ChoiceChip(m, m == model, Tok.Blue) { model = m } }
                    }
                }
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PillButton("Muat model", container = Tok.Card, content = Tok.Ink, onClick = {
                        run("Memuat daftar model…") {
                            val list = vm.loadModels(draft)
                            models = list.sortedByDescending { "flash" in it || ":free" in it }
                            "${list.size} model ditemukan. Ketuk salah satu untuk memilih."
                        }
                    })
                    PillButton("Tes", container = Tok.Card, content = Tok.Ink, onClick = {
                        run("Menghubungi AI…") { "Berhasil, AI menjawab: " + vm.testAi(draft) }
                    })
                }
                Spacer(Modifier.height(10.dp))
                PillButton(
                    "Simpan", onClick = { vm.saveAi(draft); status = "Tersimpan." },
                    modifier = Modifier.fillMaxWidth(), large = true,
                )
                status?.let {
                    Spacer(Modifier.height(8.dp))
                    Text(it, style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2)
                }
            }
        }
        item {
            FlatCard(color = Tok.PinkSoft) {
                Text("Soal privasi", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Saat kamu bertanya, Sinau hanya mengirim pertanyaanmu dan hasil alat yang relevan (jadwal, judul tugas, potongan catatan) ke penyedia AI. Cookie ETHOL dan password tidak pernah dikirim. Di paket gratis Gemini, data bisa dipakai Google untuk meningkatkan produknya, jadi hindari menulis data sensitif di catatan.",
                    style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2,
                )
            }
        }

        item { SectionTitle("Kalender HP") }
        item {
            FlatCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Sinkron ke kalender", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Kuliah 4 minggu ke depan, ujian, dan deadline masuk ke kalender \"Sinau\". Blok belajar dari AI juga di sini.",
                            style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2,
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Switch(
                        checked = calendarOn,
                        onCheckedChange = { on ->
                            when {
                                !on -> vm.setCalendar(false)
                                CalendarSync.hasPermission(ctx) -> vm.setCalendar(true)
                                else -> calPerm.launch(arrayOf(Manifest.permission.READ_CALENDAR, Manifest.permission.WRITE_CALENDAR))
                            }
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Tok.OnInk, checkedTrackColor = Tok.Ink,
                            uncheckedThumbColor = Tok.Ink3, uncheckedTrackColor = Tok.CardMuted,
                            uncheckedBorderColor = Color.Transparent,
                        ),
                    )
                }
                if (calendarOn) {
                    Spacer(Modifier.height(12.dp))
                    PillButton("Sinkron sekarang", container = Tok.Card, content = Tok.Ink, onClick = { vm.syncCalendar() })
                }
            }
        }

        item { SectionTitle("Widget & Quick Settings") }
        item {
            FlatCard {
                Text("Widget layar utama", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Tekan lama layar utama → Widget → Sinau. Isinya kuliah berikutnya, status presensi, dan deadline terdekat.",
                    style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2,
                )
                Spacer(Modifier.height(12.dp))
                Text("Tile Quick Settings", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Tarik panel notifikasi → ketuk ikon edit → seret tile \"Catat\" dan \"Presensi\" ke panel.",
                    style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2,
                )
            }
        }

        item { SectionTitle("Tampilan") }
        item {
            FlatCard {
                Text("Tema", style = MaterialTheme.typography.titleMedium)
                Text(
                    "\"Ikuti HP\" berganti sendiri mengikuti mode gelap di setelan HP.",
                    style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2,
                )
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ThemeMode.entries.forEach { m ->
                        ChoiceChip(m.label, Tok.mode == m) { Tok.save(ctx, m) }
                    }
                }
            }
        }

        item { SectionTitle("Maskot") }
        item {
            FlatCard {
                Text("Warna Blek", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Badan hitam bermuka putih; badan berwarna bermuka hitam. Di mode gelap Blek hitam jadi terang, dan di kartu yang warnanya sama Blek otomatis jadi polos supaya tetap kelihatan.",
                    style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2,
                )
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BlekColor.choices.forEach { c ->
                        val sel = BlekStyle.color == c
                        Column(
                            Modifier.weight(1f).clip(RoundedCornerShape(20.dp)).background(Tok.Card)
                                .then(if (sel) Modifier.border(2.dp, Tok.Ink, RoundedCornerShape(20.dp)) else Modifier)
                                .clickable { BlekStyle.save(ctx, c) }
                                .padding(vertical = 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Blek(if (sel) Pose.Senang else Pose.Normal, 56.dp, on = Tok.Card, tint = c, animate = sel)
                            Text(
                                if (c == BlekColor.Hitam && Tok.dark) "Hitam/terang" else c.label,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (sel) Tok.Ink else Tok.Ink3,
                            )
                        }
                    }
                }
            }
        }

        item { SectionTitle("Alarm") }
        item {
            FlatCard(onClick = { nav.alarms() }) {
                Text("Alarm kuliah, deadline & ujian", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Bunyi seperti alarm jam, tetap tepat waktu walau HP tidur. Atur di sini, atau minta AI: \"bangunin aku jam 5\".",
                    style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2,
                )
                Spacer(Modifier.height(12.dp))
                PillButton("Atur alarm", onClick = { nav.alarms() })
            }
        }

        item { SectionTitle("Cadangan") }
        item {
            FlatCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Catatan & riwayat chat AI", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Simpan ke satu file JSON (mis. ke Drive), lalu pulihkan di HP baru. Data ETHOL tidak perlu dicadangkan.",
                            style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2,
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Blek(Pose.Normal, 52.dp)
                }
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PillButton("Ekspor", onClick = {
                        val stamp = java.time.LocalDate.now(id.sinau.WIB).toString()
                        exportLauncher.launch("sinau-cadangan-$stamp.json")
                    })
                    PillButton("Pulihkan", container = Tok.Card, content = Tok.Ink, onClick = {
                        importLauncher.launch(arrayOf("application/json", "text/plain", "application/octet-stream"))
                    })
                }
            }
        }

        item { SectionTitle("Status sinkron") }
        item {
            FlatCard {
                Text("Diagnostik", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Kalau presensi tidak tersinkron, buka ini dan kirim tangkapan layarnya. Nilai cookie tidak ditampilkan.",
                    style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2,
                )
                Spacer(Modifier.height(12.dp))
                val rows = diag
                if (rows == null) {
                    PillButton("Tampilkan", container = Tok.Card, content = Tok.Ink, onClick = { diag = vm.diagnostics() })
                } else {
                    rows.forEach { (k, v) ->
                        Text(k, style = MaterialTheme.typography.labelLarge, color = Tok.Ink2)
                        Text(v, style = MaterialTheme.typography.bodyMedium)
                        Spacer(Modifier.height(8.dp))
                    }
                    PillButton("Muat ulang", container = Tok.Card, content = Tok.Ink, onClick = { diag = vm.diagnostics() })
                }
            }
        }

        item { SectionTitle("Akun") }
        item {
            FlatCard {
                Text(vm.userName.ifBlank { "Mahasiswa PENS" }, style = MaterialTheme.typography.titleMedium)
                Text("Masuk lewat SSO PENS", style = MaterialTheme.typography.bodyMedium, color = Tok.Ink3)
                Spacer(Modifier.height(12.dp))
                PillButton("Keluar", onClick = onLogout, container = Tok.Pink, content = Tok.Ink)
            }
        }
        item {
            Text(
                "Sinau v0.8 · bukan aplikasi resmi PENS", style = MaterialTheme.typography.labelMedium,
                color = Tok.Ink3, modifier = Modifier.padding(start = 4.dp),
            )
        }
    }
}

@Composable
private fun Field(label: String, value: String, secret: Boolean = false, onChange: (String) -> Unit) {
    Column {
        Text(label, style = MaterialTheme.typography.labelLarge, color = Tok.Ink2)
        Spacer(Modifier.height(6.dp))
        BasicTextField(
            value = value, onValueChange = onChange, singleLine = true,
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = Tok.Ink),
            cursorBrush = SolidColor(Tok.Ink),
            visualTransformation = if (secret) PasswordVisualTransformation() else VisualTransformation.None,
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Tok.Card)
                .padding(horizontal = 16.dp, vertical = 14.dp),
        )
    }
}
```

### `app/src/main/java/id/sinau/ui/Theme.kt`
```kotlin
package id.sinau.ui

import android.app.Activity
import android.content.Context
import android.content.res.Configuration
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import id.sinau.R

/** Satu set warna. Terang = latar putih + hitam sebagai jangkar; gelap = kebalikannya, pastel jadi blok tua. */
@Immutable
class Pal(
    val paper: Color, val surface: Color, val card: Color, val cardMuted: Color, val line: Color,
    val ink: Color, val ink2: Color, val ink3: Color, val onInk: Color, val onInkMuted: Color,
    val anchor: Color, val onAnchor: Color, val onAnchorMuted: Color,
    val green: Color, val greenSoft: Color, val greenInk: Color,
    val blue: Color, val blueSoft: Color, val blueInk: Color,
    val pink: Color, val pinkSoft: Color, val pinkInk: Color,
)

private val Light = Pal(
    paper = Color(0xFFFFFFFF), surface = Color(0xFFF5F3EF), card = Color(0xFFFFFFFF),
    cardMuted = Color(0xFFEBE7E0), line = Color(0xFFE6E2DB),
    ink = Color(0xFF121212), ink2 = Color(0xFF4A4640), ink3 = Color(0xFF6B665E),
    onInk = Color(0xFFFFFFFF), onInkMuted = Color(0xFF8F8A83),
    anchor = Color(0xFF121212), onAnchor = Color(0xFFFFFFFF), onAnchorMuted = Color(0xFF8F8A83),
    green = Color(0xFF8EE3AC), greenSoft = Color(0xFFDDF5E5), greenInk = Color(0xFF0E5A2E),
    blue = Color(0xFF9CCFFF), blueSoft = Color(0xFFDFEEFF), blueInk = Color(0xFF0B4A85),
    pink = Color(0xFFFF9ECB), pinkSoft = Color(0xFFFFE2EF), pinkInk = Color(0xFF8A1550),
)

private val Dark = Pal(
    paper = Color(0xFF141312), surface = Color(0xFF1F1E1C), card = Color(0xFF2B2927),
    cardMuted = Color(0xFF34312E), line = Color(0xFF34312E),
    ink = Color(0xFFF3F1EC), ink2 = Color(0xFFC9C4BC), ink3 = Color(0xFF9E978E),
    onInk = Color(0xFF141312), onInkMuted = Color(0xFF7A746C),
    anchor = Color(0xFF2B2927), onAnchor = Color(0xFFF3F1EC), onAnchorMuted = Color(0xFF9E978E),
    green = Color(0xFF1F4A32), greenSoft = Color(0xFF172820), greenInk = Color(0xFF8EE3AC),
    blue = Color(0xFF1E3A5A), blueSoft = Color(0xFF16212E), blueInk = Color(0xFF9CCFFF),
    pink = Color(0xFF58233F), pinkSoft = Color(0xFF2C1923), pinkInk = Color(0xFFFF9ECB),
)

enum class ThemeMode(val label: String) { Sistem("Ikuti HP"), Terang("Terang"), Gelap("Gelap") }

/**
 * Token warna. Semua dibaca lewat getter dari [dark] (state Compose), jadi mengganti tema
 * langsung mewarnai ulang semua layar tanpa membuka ulang app.
 * Kartu netral dibedakan lewat isi (Surface), bukan bayangan.
 */
object Tok {
    var mode by mutableStateOf(ThemeMode.Sistem)
        private set
    private var systemDark by mutableStateOf(false)
    val dark: Boolean get() = when (mode) {
        ThemeMode.Sistem -> systemDark
        ThemeMode.Terang -> false
        ThemeMode.Gelap -> true
    }
    private val p: Pal get() = if (dark) Dark else Light

    private fun prefs(ctx: Context) = ctx.getSharedPreferences("sinau_ui", Context.MODE_PRIVATE)

    /** Dipanggil di onCreate tiap Activity (Activity dibuat ulang saat mode gelap HP berubah). */
    fun load(ctx: Context) {
        systemDark = (ctx.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
        val saved = prefs(ctx).getString("tema", null)
        mode = ThemeMode.entries.firstOrNull { it.name == saved } ?: ThemeMode.Sistem
    }

    fun save(ctx: Context, m: ThemeMode) {
        mode = m
        prefs(ctx).edit().putString("tema", m.name).apply()
    }

    val Paper: Color get() = p.paper          // latar halaman
    val Surface: Color get() = p.surface      // kartu netral, kolom cari, chip, tombol bulat
    val Card: Color get() = p.card            // elemen di atas kartu atau blok berwarna
    val CardMuted: Color get() = p.cardMuted  // track grafik, sel kosong, tag netral
    val Line: Color get() = p.line
    val Ink: Color get() = p.ink
    val Ink2: Color get() = p.ink2
    val Ink3: Color get() = p.ink3
    val OnInk: Color get() = p.onInk          // teks/ikon di atas latar Ink (tombol utama, tag hitam)
    val OnInkMuted: Color get() = p.onInkMuted
    /** Kartu besar "jangkar" (ringkasan AI, alarm, bilah navigasi): hitam di mode terang, abu tua di mode gelap. */
    val Anchor: Color get() = p.anchor
    val OnAnchor: Color get() = p.onAnchor
    val OnAnchorMuted: Color get() = p.onAnchorMuted

    val Green: Color get() = p.green          // aman · selesai · hadir
    val GreenSoft: Color get() = p.greenSoft
    val GreenInk: Color get() = p.greenInk

    val Blue: Color get() = p.blue            // info · kuliah · sedang
    val BlueSoft: Color get() = p.blueSoft
    val BlueInk: Color get() = p.blueInk

    val Pink: Color get() = p.pink            // mendesak · padat · ujian
    val PinkSoft: Color get() = p.pinkSoft
    val PinkInk: Color get() = p.pinkInk
}

enum class Tone {
    Neutral, Green, Blue, Pink;

    val soft: Color get() = when (this) {
        Neutral -> Tok.CardMuted
        Green -> Tok.GreenSoft
        Blue -> Tok.BlueSoft
        Pink -> Tok.PinkSoft
    }
    val strong: Color get() = when (this) {
        Neutral -> Tok.CardMuted
        Green -> Tok.Green
        Blue -> Tok.Blue
        Pink -> Tok.Pink
    }
    val ink: Color get() = when (this) {
        Neutral -> Tok.Ink2
        Green -> Tok.GreenInk
        Blue -> Tok.BlueInk
        Pink -> Tok.PinkInk
    }
}

val Jakarta = FontFamily(
    Font(R.font.plus_jakarta_sans_regular, FontWeight.Normal),
    Font(R.font.plus_jakarta_sans_bold, FontWeight.Bold),
)

private fun style(size: Int, line: Int, bold: Boolean, track: Double = 0.0) = TextStyle(
    fontFamily = Jakarta,
    fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
    fontSize = size.sp, lineHeight = line.sp, letterSpacing = track.sp,
)

val SinauType = Typography(
    displayLarge = style(40, 44, true, -1.4),
    headlineSmall = style(22, 30, true, -0.3),
    titleLarge = style(22, 28, true, -0.4),
    titleMedium = style(16, 22, true, -0.1),
    bodyLarge = style(16, 24, false),
    bodyMedium = style(14, 20, false),
    labelLarge = style(14, 18, true),
    labelMedium = style(12, 16, false),
)

@Composable
fun SinauTheme(content: @Composable () -> Unit) {
    val dark = Tok.dark
    // Ikon status bar & navigasi ikut tema (gelap di latar terang, terang di latar gelap).
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !dark
                isAppearanceLightNavigationBars = !dark
            }
        }
    }
    val base = if (dark) darkColorScheme() else lightColorScheme()
    MaterialTheme(
        colorScheme = base.copy(
            primary = Tok.Ink, onPrimary = Tok.OnInk,
            secondary = Tok.Ink2, onSecondary = Tok.OnInk,
            background = Tok.Paper, onBackground = Tok.Ink,
            surface = Tok.Paper, onSurface = Tok.Ink,
            surfaceVariant = Tok.Surface, onSurfaceVariant = Tok.Ink2,
            surfaceTint = Color.Transparent,
            outline = Tok.Line, outlineVariant = Tok.Line,
            error = Tok.PinkInk,
            surfaceContainerLowest = Tok.Paper, surfaceContainerLow = Tok.Surface, surfaceContainer = Tok.Surface,
            surfaceContainerHigh = Tok.CardMuted, surfaceContainerHighest = Tok.CardMuted,
            inverseSurface = Tok.Ink, inverseOnSurface = Tok.OnInk,
        ),
        typography = SinauType,
        shapes = Shapes(
            small = RoundedCornerShape(14.dp),
            medium = RoundedCornerShape(20.dp),
            large = RoundedCornerShape(28.dp),
        ),
        content = content,
    )
}
```

### `app/src/main/java/id/sinau/ui/TodayScreen.kt`
```kotlin
package id.sinau.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.sinau.WIB
import id.sinau.data.Exam
import id.sinau.data.PresensiStatus
import id.sinau.data.Session
import id.sinau.data.Task
import java.time.DayOfWeek
import java.time.ZonedDateTime
import java.time.temporal.TemporalAdjusters

private const val HOUR = 3_600_000L
private const val DAY = 24 * HOUR
private val weekLabels = listOf("Sen", "Sel", "Rab", "Kam", "Jum", "Sab", "Min")

private data class HomeState(
    val brief: AnnotatedString,
    val current: ClassItem?,
    val next: ClassItem?,
    val pending: List<Task>,
    val weekDone: Int,
    val weekTotal: Int,
    val week: List<Float>,
    val todayIndex: Int,
    val missed: List<Session>,
    val exams: List<Exam>,
    val att: Attendance,
    /** Matkul dengan sisa jatah absen paling sedikit (nama, sisa). */
    val tightest: Pair<String, Int>?,
)

/*
 * Warna kartu Beranda, satu arti per warna:
 * biru = kuliah · hijau = presensi & kehadiran aman · pink = mendesak (pink muda = deadline belum mendesak)
 * · hitam = ringkasan AI · netral = statistik & daftar.
 */
private fun buildHome(d: AppData, now: ZonedDateTime, name: String): HomeState {
    val nowMs = now.toInstant().toEpochMilli()
    val today = now.toLocalDate()
    val todays = classesOn(today, d.slots, d.byId)
    val current = todays.firstOrNull { !now.isBefore(it.start.minusMinutes(5)) && now.isBefore(it.end) }
    val next = nextClass(d.slots, d.byId, now).first
    val leftToday = todays.count { it.end.isAfter(now) }
    val pending = d.tasks.filter { it.submittedAt == null && (it.deadline ?: 0L) > nowMs }.sortedBy { it.deadline }
    val monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    val ws = monday.atStartOfDay(WIB).toInstant().toEpochMilli()
    val we = monday.plusDays(7).atStartOfDay(WIB).toInstant().toEpochMilli()
    val weekTasks = d.tasks.filter { (it.deadline ?: -1L) in ws until we }
    val missed = d.sessions.filter { !it.attended && it.time in (nowMs - 7 * DAY)..(nowMs - 2 * HOUR) }
        .sortedByDescending { it.time }
    val exams = d.exams.filter { (it.end ?: it.start ?: 0L) > nowMs }.sortedBy { it.start }.take(3)

    val strong = SpanStyle(color = Tok.OnAnchor)
    val brief = buildAnnotatedString {
        append("Hai, ")
        withStyle(strong) { append(name.substringBefore(' ').ifBlank { "kamu" }) }
        append("! ")
        when {
            current != null -> {
                append("Sekarang ")
                withStyle(strong) { append(current.course.nama) }
                append(" sampai ${current.end.format(hm)}")
                current.slot.room?.let { append(" di "); withStyle(strong) { append(it) } }
                append(". ")
            }
            next != null && leftToday > 0 -> {
                append("Masih ada $leftToday kuliah hari ini, mulai ")
                withStyle(strong) { append(next.course.nama) }
                append(" jam ${next.start.format(hm)}. ")
            }
            next != null -> {
                append("Hari ini tidak ada kuliah lagi. Berikutnya ")
                withStyle(strong) { append(next.course.nama) }
                append(" ${whenText(next.start, now)}. ")
            }
            else -> append("Tidak ada kuliah terjadwal. ")
        }
        val first = pending.firstOrNull()
        if (first == null) {
            withStyle(strong) { append("Semua tugas beres. ") }
        } else {
            append("${pending.size} tugas belum dikumpulkan, terdekat ")
            withStyle(strong) { append(first.title) }
            append(" ${whenText(at(first.deadline ?: nowMs), now)}. ")
        }
        if (missed.isNotEmpty()) {
            withStyle(strong) { append("${missed.size} presensi tidak tercatat") }
            append(" minggu ini. ")
        }
        val e = exams.firstOrNull()
        val s = e?.start
        if (e != null && s != null && s - nowMs < 7 * DAY) {
            append(if (e.jenis == 2) "UAS berikutnya " else "UTS berikutnya ")
            withStyle(strong) { append(whenText(at(s), now)) }
            append(": ${d.byId[e.courseId]?.nama ?: "-"}.")
        }
    }
    return HomeState(
        brief, current, next, pending,
        weekTasks.count { it.submittedAt != null }, weekTasks.size,
        (0..6).map { loadOn(monday.plusDays(it.toLong()), d).toFloat() }, now.dayOfWeek.value - 1,
        missed, exams, attendanceOf(d.sessions),
        d.courses.mapNotNull { c ->
            val a = attendanceOf(d.sessionsByCourse[c.id].orEmpty())
            if (a.total == 0) null else c.nama to allowanceOf(a).left
        }.minByOrNull { it.second },
    )
}

@Composable
fun HomeScreen(vm: AppViewModel, nav: Nav, onTab: (Tab) -> Unit) {
    val d by vm.data.collectAsStateWithLifecycle()
    val now by vm.now.collectAsStateWithLifecycle()
    val syncing by vm.syncing.collectAsStateWithLifecycle()
    val lastSync by vm.lastSync.collectAsStateWithLifecycle()
    val presensi by vm.presensi.collectAsStateWithLifecycle()
    val pengganti by vm.pengganti.collectAsStateWithLifecycle()
    val notifs by vm.notifs.collectAsStateWithLifecycle()
    val materi by vm.materi.collectAsStateWithLifecycle()
    val s = remember(d, now, Tok.dark) { buildHome(d, now, vm.userName) }
    val newMateri = remember(materi) { latestMateri(materi, 3) }

    LazyColumn(
        modifier = Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            HomeHeader(
                now, syncing, lastSync, notifs.count { it.unread },
                onRefresh = { vm.refresh(manual = true) }, onNotif = { nav.notifs() }, onSettings = { nav.settings() },
                onAlarm = { nav.alarms() },
            )
        }
        item { SetupCard() }
        // Data pertama belum ada (baru login): kerangka berkilau, bukan layar kosong.
        if (d.courses.isEmpty() && syncing) {
            item { Skeleton(height = 132.dp) }
            item { Skeleton(height = 96.dp) }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Skeleton(Modifier.weight(1f), height = 190.dp)
                    Skeleton(Modifier.weight(1f), height = 190.dp)
                }
            }
            item { Skeleton(height = 150.dp) }
        }
        val cur = s.current
        if (cur != null) item { Appear(0) { PresensiCard(vm, cur, presensi?.takeIf { it.courseId == cur.course.id }, now) } }
        pengganti.forEach { p ->
            d.byId[p.courseId]?.let { c -> item(key = "pg${p.courseId}") { Appear(1) { PenggantiCard(vm, c, p.key) } } }
        }
        item { Appear(1) { BriefCard(s.brief) { nav.ai(null) } } }
        s.pending.firstOrNull()?.let { t ->
            val dl = t.deadline
            if (dl != null && dl - now.toInstant().toEpochMilli() < 3 * DAY) {
                item { Appear(2) { DeadlineCountdownCard(t, d, dl) { nav.task(t.id) } } }
            }
        }
        val nx = s.next
        if (cur == null && nx != null) item { Appear(3) { NextClassCard(nx, now) { nav.course(nx.course.id) } } }
        item { Appear(4) { StatsRow(s, onAtt = { nav.kehadiran() }) { onTab(Tab.Tugas) } } }
        item { Appear(5) { WeekLoadCard(s) { onTab(Tab.Agenda) } } }
        item {
            SectionTitle(
                "Belum dikumpulkan", s.pending.size.takeIf { it > 0 }?.toString(),
                action = if (s.pending.size > 4) "Semua" else null,
            ) { onTab(Tab.Tugas) }
        }
        item {
            Appear(6) {
                if (s.pending.isEmpty()) CelebrateCard("Semua tugas sudah dikumpulkan.")
                else TaskStack(s.pending.take(4), d, now) { nav.task(it.id) }
            }
        }
        if (s.missed.isNotEmpty()) {
            item { SectionTitle("Presensi tidak tercatat") }
            item { MissedCard(s.missed, d) { nav.course(it, CourseTab.Presensi) } }
        }
        if (newMateri.isNotEmpty()) {
            item { SectionTitle("Materi baru", action = "Semua") { onTab(Tab.Materi) } }
            item {
                ListCard {
                    newMateri.forEachIndexed { i, m ->
                        if (i > 0) RowDivider()
                        FileRow(m.title, d.byId[m.courseId]?.nama, m.url, "materi/${m.courseId}", vm, nav)
                    }
                }
            }
        }
        if (s.exams.isNotEmpty()) {
            item { SectionTitle("Ujian terdekat") }
            s.exams.forEach { e -> item(key = "exam${e.id}") { ExamCard(e, d, now) { nav.exam(e.id) } } }
        }
        if (s.att.total > 0) {
            item { SectionTitle("Kehadiran", action = "Detail") { nav.kehadiran() } }
            item { AttendanceByCourse(d) { nav.course(it, CourseTab.Presensi) } }
        }
    }
}

@Composable
private fun HomeHeader(
    now: ZonedDateTime,
    syncing: Boolean,
    lastSync: Long,
    unread: Int,
    onRefresh: () -> Unit,
    onNotif: () -> Unit,
    onSettings: () -> Unit,
    onAlarm: () -> Unit,
) {
    Column(Modifier.padding(top = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Hari ini", style = MaterialTheme.typography.displayLarge, modifier = Modifier.weight(1f))
            CircleIconButton(Icons.Outlined.Alarm, "Alarm", onAlarm)
            Spacer(Modifier.width(8.dp))
            CircleIconButton(Icons.Outlined.Notifications, "Notifikasi", onNotif, badge = unread)
            Spacer(Modifier.width(8.dp))
            CircleIconButton(Icons.Outlined.Settings, "Pengaturan", onSettings)
        }
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(8.dp).clip(CircleShape).background(Tok.Pink))
            Spacer(Modifier.width(8.dp))
            Text("${dayName(now.toLocalDate())}, ${dateLabel(now.toLocalDate())}", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.width(8.dp))
            Text(
                when {
                    syncing -> "· menyinkronkan…"
                    lastSync == 0L -> "· belum disinkron"
                    else -> "· ${agoText(lastSync, now)}"
                },
                style = MaterialTheme.typography.bodyMedium, color = Tok.Ink3,
            )
            Spacer(Modifier.weight(1f))
            if (syncing) {
                CircularProgressIndicator(Modifier.size(18.dp), color = Tok.Ink, strokeWidth = 2.dp)
            } else {
                Icon(
                    Icons.Rounded.Refresh, "Sinkron ulang", tint = Tok.Ink2,
                    modifier = Modifier.size(40.dp).clip(CircleShape).clickable(onClick = onRefresh).padding(9.dp),
                )
            }
        }
    }
}

@Composable
private fun PresensiCard(vm: AppViewModel, cls: ClassItem, s: PresensiStatus?, now: ZonedDateTime) {
    val celebrateKey = "${cls.course.id}@${cls.start.toLocalDate()}"
    val ctx = LocalContext.current
    val time = "${cls.start.format(hm)}–${cls.end.format(hm)}" + (cls.slot.room?.let { " · $it" } ?: "")
    when {
        s != null && s.open && !s.attended -> FlatCard(color = Tok.Green, padding = PaddingValues(20.dp)) {
            SideEffect { Celebrate.arm(celebrateKey) }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Tag("PRESENSI DIBUKA", Tok.Ink, Tok.OnInk)
                    Spacer(Modifier.height(12.dp))
                    Text(cls.course.nama, style = MaterialTheme.typography.headlineSmall)
                    Text(time, style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2)
                }
                Blek(Pose.Normal, 64.dp)
            }
            Spacer(Modifier.height(16.dp))
            PresensiButton(vm, cls.course, s.key)
            Spacer(Modifier.height(8.dp))
            PillButton(
                "Buka di ETHOL", icon = Icons.Rounded.Language, container = Tok.Card, content = Tok.Ink,
                onClick = { openUrl(ctx, "https://ethol.pens.ac.id/mahasiswa/matakuliah/${cls.course.id}") },
                modifier = Modifier.fillMaxWidth(),
            )
        }
        s != null && s.attended -> {
            val play = remember(celebrateKey) { Celebrate.consume(celebrateKey) }
            ConfettiBox(play) {
                FlatCard(color = Tok.Green) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Blek(Pose.Hadir, 60.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Presensi tercatat", style = MaterialTheme.typography.titleMedium)
                            Text("${cls.course.nama} · $time", style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2)
                        }
                        Icon(Icons.Rounded.CheckCircle, null, tint = Tok.Ink, modifier = Modifier.size(26.dp))
                    }
                }
            }
        }
        else -> FlatCard(color = Tok.Blue) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Tag("Sedang kuliah", Tok.Ink, Tok.OnInk)
                Spacer(Modifier.weight(1f))
                Text("selesai ${countdown(now, cls.end)}", style = MaterialTheme.typography.labelMedium, color = Tok.Ink2)
            }
            Spacer(Modifier.height(12.dp))
            Text(cls.course.nama, style = MaterialTheme.typography.headlineSmall)
            Text(time, style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2)
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(8.dp).clip(CircleShape).background(Tok.Ink))
                Spacer(Modifier.width(8.dp))
                Text("Menunggu dosen membuka presensi · dicek tiap 2 menit", style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

/** Hitung mundur detik demi detik untuk deadline terdekat (≤ 3 hari). */
@Composable
private fun DeadlineCountdownCard(t: Task, d: AppData, deadline: Long, onClick: () -> Unit) {
    val left = deadline - rememberTicker(1_000L)
    val urgent = left < DAY
    FlatCard(color = if (urgent) Tok.Pink else Tok.PinkSoft, onClick = onClick, padding = PaddingValues(20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Tag("Deadline terdekat", Tok.Ink, Tok.OnInk)
                Spacer(Modifier.height(10.dp))
                Text(t.title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(d.byId[t.courseId]?.nama.orEmpty(), style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Blek(if (urgent) Pose.Panik else Pose.Normal, 56.dp)
        }
        Spacer(Modifier.height(12.dp))
        Text(countdownClock(left), style = MaterialTheme.typography.displayLarge)
        Text("sampai ${whenText(at(deadline), at(System.currentTimeMillis()))}", style = MaterialTheme.typography.labelMedium, color = Tok.Ink2)
    }
}

@Composable
private fun BriefCard(text: AnnotatedString, onAi: () -> Unit) {
    FlatCard(color = Tok.Anchor, padding = PaddingValues(22.dp)) {
        Text(text, style = MaterialTheme.typography.headlineSmall, color = Tok.OnAnchorMuted)
        Spacer(Modifier.height(16.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Dirangkum dari ETHOL", style = MaterialTheme.typography.labelMedium,
                color = Tok.OnAnchorMuted, modifier = Modifier.weight(1f),
            )
            PillButton("Tanya AI", onClick = onAi, icon = Icons.Rounded.AutoAwesome, container = Tok.Pink, content = Tok.Ink)
        }
    }
}

@Composable
private fun NextClassCard(n: ClassItem, now: ZonedDateTime, onClick: () -> Unit) {
    FlatCard(color = Tok.Blue, onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Tag("Kuliah berikutnya", Tok.Ink, Tok.OnInk)
            Spacer(Modifier.weight(1f))
            Text(countdown(now, n.start), style = MaterialTheme.typography.labelLarge)
        }
        Spacer(Modifier.height(14.dp))
        Text(n.course.nama, style = MaterialTheme.typography.headlineSmall)
        Text(
            "${dayLabel(n.start, now)} · ${n.start.format(hm)}–${n.end.format(hm)}",
            style = MaterialTheme.typography.bodyLarge, color = Tok.Ink2,
        )
        Spacer(Modifier.height(12.dp))
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            n.slot.room?.let { Tag(it, Tok.Card, Tok.Ink) }
            Tag(n.course.dosen, Tok.Card, Tok.Ink)
        }
    }
}

@Composable
private fun StatsRow(s: HomeState, onAtt: () -> Unit, onTasks: () -> Unit) {
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        val pct = s.att.pct
        FlatCard(
            Modifier.weight(1f).fillMaxHeight(),
            color = if ((pct ?: 100) < MIN_ATTENDANCE) Tok.Pink else Tok.Green,
            onClick = onAtt,
        ) {
            Text("Kehadiran", style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.height(12.dp))
            RingChart((pct ?: 0) / 100f, Tok.Ink, Tok.Card, diameter = 88.dp, stroke = 10.dp) {
                if (pct != null) CountUpText(pct, MaterialTheme.typography.titleMedium, suffix = "%")
                else Text("–", style = MaterialTheme.typography.titleMedium)
            }
            Spacer(Modifier.weight(1f))
            Spacer(Modifier.height(8.dp))
            Text(
                if (s.att.total == 0) "belum ada data" else "${s.att.attended}/${s.att.total} sesi",
                style = MaterialTheme.typography.labelMedium, color = Tok.Ink2,
            )
            s.tightest?.let { (name, left) ->
                Text(
                    if (left >= 0) "jatah absen $name: ${left}×" else "$name lewat batas",
                    style = MaterialTheme.typography.labelMedium, color = Tok.Ink, maxLines = 2, overflow = TextOverflow.Ellipsis,
                )
            }
        }
        FlatCard(Modifier.weight(1f).fillMaxHeight(), onClick = onTasks) {
            Text("Tugas minggu ini", style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.height(12.dp))
            if (s.weekTotal == 0) {
                Text("–", style = MaterialTheme.typography.displayLarge)
            } else {
                Row(verticalAlignment = Alignment.Bottom) {
                    CountUpText(s.weekDone, MaterialTheme.typography.displayLarge)
                    Text("/${s.weekTotal}", style = MaterialTheme.typography.displayLarge, color = Tok.Ink3)
                }
            }
            Spacer(Modifier.weight(1f))
            Spacer(Modifier.height(8.dp))
            ProgressSegments(s.weekDone, s.weekTotal, Tok.Ink, Tok.Card)
            Spacer(Modifier.height(8.dp))
            val left = s.weekTotal - s.weekDone
            Text(
                when {
                    s.weekTotal == 0 -> "tidak ada deadline"
                    left == 0 -> "semua beres!"
                    else -> "$left lagi menuju beres"
                },
                style = MaterialTheme.typography.labelMedium, color = Tok.Ink2,
            )
        }
    }
}

@Composable
private fun WeekLoadCard(s: HomeState, onClick: () -> Unit) {
    FlatCard(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Beban minggu ini", style = MaterialTheme.typography.titleMedium)
                Text("kuliah + deadline + ujian per hari", style = MaterialTheme.typography.labelMedium, color = Tok.Ink3)
            }
            Tag("total ${s.week.sum().toInt()}", Tok.CardMuted, Tok.Ink)
        }
        Spacer(Modifier.height(16.dp))
        BarChart(
            values = s.week, labels = weekLabels, fill = Tok.Blue,
            highlight = s.todayIndex, colors = s.week.map { loadColor(it.toInt()) }, height = 120.dp,
        )
        Spacer(Modifier.height(12.dp))
        LoadLegend()
    }
}

@Composable
private fun MissedCard(list: List<Session>, d: AppData, onOpen: (Int) -> Unit) {
    FlatCard(color = Tok.Pink, padding = PaddingValues(vertical = 6.dp)) {
        Row(Modifier.padding(start = 18.dp, end = 18.dp, top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Blek(Pose.Panik, 44.dp)
            Spacer(Modifier.width(10.dp))
            Text("Cek lagi sesi ini, ya.", style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
        }
        list.forEachIndexed { i, s ->
            if (i > 0) Box(Modifier.fillMaxWidth().padding(horizontal = 18.dp).height(1.dp).background(Tok.Card.copy(alpha = 0.6f)))
            val t = at(s.time)
            Row(
                Modifier.fillMaxWidth().clickable { onOpen(s.courseId) }.padding(horizontal = 18.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(d.byId[s.courseId]?.nama ?: "-", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "${dayName(t.toLocalDate())}, ${dateLabel(t.toLocalDate())} ${t.format(hm)}",
                        style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2,
                    )
                }
                Tag("Cek", Tok.Ink, Tok.OnInk)
            }
        }
        Text(
            "Kalau sebenarnya hadir, hubungi dosen secepatnya.",
            style = MaterialTheme.typography.labelMedium, color = Tok.Ink2,
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp),
        )
    }
}

@Composable
private fun ExamCard(e: Exam, d: AppData, now: ZonedDateTime, onOpen: () -> Unit) {
    val st = e.start?.let(::at)
    FlatCard(padding = PaddingValues(12.dp), onClick = onOpen) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(
                Modifier.size(68.dp).clip(RoundedCornerShape(22.dp)).background(Tok.Pink),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text(st?.dayOfMonth?.toString() ?: "–", style = MaterialTheme.typography.titleLarge)
                Text(st?.let { dayName(it.toLocalDate(), short = true) }.orEmpty(), style = MaterialTheme.typography.labelMedium)
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(if (e.jenis == 2) "UAS" else "UTS", style = MaterialTheme.typography.labelMedium, color = Tok.Ink3)
                Text(
                    d.byId[e.courseId]?.nama ?: "-", style = MaterialTheme.typography.titleMedium,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                Text(
                    listOfNotNull(st?.format(hm), e.room, st?.let { shortLeft(now, it) + " lagi" }).joinToString(" · "),
                    style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2,
                )
            }
            Spacer(Modifier.width(8.dp))
            PillButton("Buka", onClick = onOpen)
        }
    }
}

@Composable
private fun AttendanceByCourse(d: AppData, onOpen: (Int) -> Unit) {
    FlatCard {
        Text("Kehadiran per matkul", style = MaterialTheme.typography.titleMedium)
        Text("batas aman $MIN_ATTENDANCE% · angka kanan = sisa jatah absen", style = MaterialTheme.typography.labelMedium, color = Tok.Ink3)
        Spacer(Modifier.height(12.dp))
        d.courses.forEach { c ->
            val att = attendanceOf(d.sessionsByCourse[c.id].orEmpty())
            val pct = att.pct
            val left = allowanceOf(att).left
            if (pct != null) {
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { onOpen(c.id) }.padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        c.nama, style = MaterialTheme.typography.labelMedium, color = Tok.Ink2,
                        maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.width(112.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    HBar(pct / 100f, if (pct < MIN_ATTENDANCE) Tok.Pink else Tok.Green, Tok.CardMuted, Modifier.weight(1f))
                    Text("$pct%", style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.End, modifier = Modifier.width(48.dp))
                    Spacer(Modifier.width(6.dp))
                    Tag(
                        if (left >= 0) "${left}×" else "lewat", if (left <= 1) Tok.Pink else Tok.CardMuted, Tok.Ink,
                        Modifier.width(52.dp),
                    )
                }
            }
        }
    }
}

private fun notifGranted(ctx: Context) = Build.VERSION.SDK_INT < 33 ||
    ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

private fun batteryIgnored(ctx: Context) =
    ctx.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(ctx.packageName)

@Composable
private fun SetupCard() {
    val ctx = LocalContext.current
    var notifOk by remember { mutableStateOf(notifGranted(ctx)) }
    var batteryOk by remember { mutableStateOf(batteryIgnored(ctx)) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { notifOk = it }
    LifecycleResumeEffect(Unit) {
        notifOk = notifGranted(ctx)
        batteryOk = batteryIgnored(ctx)
        onPauseOrDispose { }
    }
    if (notifOk && batteryOk) return

    FlatCard {
        Text("Biar presensi & deadline tidak terlewat", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(4.dp))
        Text("ColorOS sering menghentikan app di latar. Izinkan ini:", style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2)
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (!notifOk) PillButton("Notifikasi", icon = Icons.Outlined.Notifications, onClick = {
                if (Build.VERSION.SDK_INT >= 33) launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
            })
            if (!batteryOk) PillButton("Baterai", icon = Icons.Outlined.BatteryChargingFull, container = Tok.CardMuted, content = Tok.Ink, onClick = {
                runCatching {
                    ctx.startActivity(
                        Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${ctx.packageName}"))
                    )
                }
            })
        }
        Spacer(Modifier.height(10.dp))
        Text(
            "Lalu di Setelan → Baterai → pengaturan per aplikasi → Sinau: izinkan aktivitas latar belakang & mulai otomatis.",
            style = MaterialTheme.typography.labelMedium, color = Tok.Ink3,
        )
    }
}
```

### `app/src/main/java/id/sinau/ui/TugasScreen.kt`
```kotlin
package id.sinau.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.text.HtmlCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.sinau.WIB
import id.sinau.data.Course
import id.sinau.data.Task
import id.sinau.data.etholFileUrl
import id.sinau.data.fileNameOf
import java.time.DayOfWeek
import java.time.ZonedDateTime
import java.time.temporal.TemporalAdjusters
import kotlin.math.roundToInt

enum class TaskFilter(val label: String) { Belum("Belum"), Terkumpul("Terkumpul"), Dinilai("Dinilai") }

private const val DAY_MS = 86_400_000L

/** Skala yang sama dengan heatmap: hijau aman/selesai, biru ≤3 hari, pink ≤24 jam atau terlewat. */
fun taskTone(t: Task, nowMs: Long): Tone {
    val dl = t.deadline
    return when {
        t.submittedAt != null || t.grade != null -> Tone.Green
        dl == null -> Tone.Neutral
        dl - nowMs < DAY_MS -> Tone.Pink
        dl - nowMs < 3 * DAY_MS -> Tone.Blue
        else -> Tone.Green
    }
}

fun taskWhen(t: Task, now: ZonedDateTime): String {
    val nowMs = now.toInstant().toEpochMilli()
    val sub = t.submittedAt
    val dl = t.deadline
    return when {
        sub != null -> "Dikumpulkan ${whenText(at(sub), now)}"
        dl == null -> "Tanpa deadline"
        dl < nowMs -> "Terlewat · ${whenText(at(dl), now)}"
        else -> "${whenText(at(dl), now)} · ${shortLeft(now, at(dl))} lagi"
    }
}

/** Kartu tugas bertumpuk (ref pet care): lingkaran kosong = belum (Zeigarnik), terisi = selesai. */
@Composable
fun TaskStack(list: List<Task>, d: AppData, now: ZonedDateTime, onOpen: (Task) -> Unit) {
    val nowMs = now.toInstant().toEpochMilli()
    Column(verticalArrangement = Arrangement.spacedBy((-22).dp)) {
        list.forEachIndexed { i, t ->
            val tone = taskTone(t, nowMs)
            FlatCard(
                color = tone.strong,
                onClick = { onOpen(t) },
                padding = PaddingValues(start = 20.dp, end = 18.dp, top = 18.dp, bottom = if (i == list.lastIndex) 20.dp else 40.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            d.byId[t.courseId]?.nama ?: "Mata kuliah", style = MaterialTheme.typography.labelMedium,
                            color = Tok.Ink2, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(t.title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Spacer(Modifier.height(6.dp))
                        Text(taskWhen(t, now), style = MaterialTheme.typography.bodyMedium)
                    }
                    Spacer(Modifier.width(12.dp))
                    val g = t.grade
                    when {
                        g != null -> Tag("Nilai ${g.roundToInt()}", Tok.Card, Tok.Ink)
                        t.submittedAt != null -> Box(
                            Modifier.size(30.dp).clip(CircleShape).background(Tok.Ink),
                            contentAlignment = Alignment.Center,
                        ) { Icon(Icons.Rounded.Check, "Terkumpul", tint = Tok.OnInk, modifier = Modifier.size(18.dp)) }
                        else -> Box(Modifier.size(30.dp).border(2.dp, Tok.Ink, CircleShape))
                    }
                }
            }
        }
    }
}

@Composable
fun TugasScreen(vm: AppViewModel, nav: Nav) {
    val d by vm.data.collectAsStateWithLifecycle()
    val now by vm.now.collectAsStateWithLifecycle()
    var filter by rememberSaveable { mutableStateOf(TaskFilter.Belum) }
    val nowMs = now.toInstant().toEpochMilli()
    val groups = remember(d, now) {
        mapOf(
            TaskFilter.Belum to d.tasks
                .filter { it.submittedAt == null && it.grade == null && (it.deadline ?: Long.MAX_VALUE) > nowMs - 30 * DAY_MS }
                .sortedWith(compareBy<Task> { (it.deadline ?: Long.MAX_VALUE) < nowMs }.thenBy { it.deadline ?: Long.MAX_VALUE }),
            TaskFilter.Terkumpul to d.tasks.filter { it.submittedAt != null && it.grade == null }.sortedByDescending { it.submittedAt ?: 0L },
            TaskFilter.Dinilai to d.tasks.filter { it.grade != null }.sortedByDescending { it.deadline ?: 0L },
        )
    }
    val week = remember(d, now) {
        val monday = now.toLocalDate().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val ws = monday.atStartOfDay(WIB).toInstant().toEpochMilli()
        val we = monday.plusDays(7).atStartOfDay(WIB).toInstant().toEpochMilli()
        d.tasks.filter { (it.deadline ?: -1L) in ws until we }
    }
    val list = groups[filter].orEmpty()

    LazyColumn(
        modifier = Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item { ScreenTitle("Tugas", "${groups[TaskFilter.Belum].orEmpty().size} belum dikumpulkan") }
        item {
            val done = week.count { it.submittedAt != null }
            FlatCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Target minggu ini", style = MaterialTheme.typography.titleMedium)
                        Text(
                            if (week.isEmpty()) "Tidak ada deadline minggu ini" else "$done dari ${week.size} tugas selesai",
                            style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2,
                        )
                    }
                    if (week.isNotEmpty()) Text("${done * 100 / week.size}%", style = MaterialTheme.typography.titleLarge)
                }
                Spacer(Modifier.height(12.dp))
                ProgressSegments(done, week.size, Tok.Green, Tok.CardMuted, height = 12.dp)
            }
        }
        item {
            Segmented(TaskFilter.entries.map { it to "${it.label} ${groups[it].orEmpty().size}" }, filter, fill = true) { filter = it }
        }
        if (filter == TaskFilter.Dinilai) {
            val graded = list.filter { it.grade != null }.sortedBy { it.deadline ?: 0L }.takeLast(8)
            if (graded.size >= 2) item { GradeCard(graded, d) }
        }
        item {
            when {
                list.isNotEmpty() -> TaskStack(list, d, now) { nav.task(it.id) }
                filter == TaskFilter.Belum -> CelebrateCard("Tidak ada tugas yang menunggu.")
                filter == TaskFilter.Terkumpul -> EmptyNote("Tidak ada kiriman yang menunggu nilai.")
                else -> EmptyNote("Belum ada tugas yang dinilai.")
            }
        }
    }
}

@Composable
private fun GradeCard(graded: List<Task>, d: AppData) {
    FlatCard {
        Text("Nilai terbaru", style = MaterialTheme.typography.titleMedium)
        Text(
            "rata-rata ${graded.mapNotNull { it.grade }.average().roundToInt()}",
            style = MaterialTheme.typography.labelMedium, color = Tok.Ink3,
        )
        Spacer(Modifier.height(14.dp))
        BarChart(
            values = graded.map { (it.grade ?: 0.0).toFloat() },
            labels = graded.map { initials(d.byId[it.courseId]?.nama ?: "-") },
            fill = Tok.Blue, highlight = graded.lastIndex, highlightFill = Tok.Pink,
            height = 110.dp, maxValue = 100f, valueText = { it.roundToInt().toString() },
        )
    }
}

/** Baris ringkas (dipakai di daftar padat). */
@Composable
fun TaskListRow(t: Task, course: Course?, now: ZonedDateTime, onClick: () -> Unit) {
    ListRow(t.title, course?.nama, onClick = onClick, trailing = {
        StatusChip(taskWhen(t, now).substringBefore(" · "), taskTone(t, now.toInstant().toEpochMilli()))
    })
}

@Composable
fun TaskDetailScreen(vm: AppViewModel, nav: Nav, taskId: Int) {
    val ctx = LocalContext.current
    val d by vm.data.collectAsStateWithLifecycle()
    val now by vm.now.collectAsStateWithLifecycle()
    val t = d.tasks.firstOrNull { it.id == taskId }
    if (t == null) {
        Column(Modifier.fillMaxSize().statusBarsPadding().padding(16.dp)) {
            CircleIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Kembali", nav.pop)
            Spacer(Modifier.height(12.dp))
            EmptyNote("Tugas tidak ditemukan.")
        }
        return
    }
    val c = d.byId[t.courseId]
    val nowMs = now.toInstant().toEpochMilli()
    val tone = taskTone(t, nowMs)
    val desc = remember(t.description) {
        t.description?.let { HtmlCompat.fromHtml(it, HtmlCompat.FROM_HTML_MODE_COMPACT).toString().trim() }.orEmpty()
    }
    val files = remember(t.fileUrls) { t.fileUrls.lines().filter { it.isNotBlank() }.map(::etholFileUrl) }
    val webUrl = "https://ethol.pens.ac.id/mahasiswa/matakuliah/${t.courseId}/tugas"

    LazyColumn(
        modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item { CircleIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Kembali", nav.pop) }
        item {
            FlatCard(color = tone.strong, padding = PaddingValues(22.dp)) {
                Text(
                    c?.nama.orEmpty(), style = MaterialTheme.typography.labelLarge, color = Tok.Ink2,
                    modifier = Modifier.clickable { nav.course(t.courseId, CourseTab.Tugas) },
                )
                Spacer(Modifier.height(6.dp))
                Text(t.title, style = MaterialTheme.typography.headlineSmall)
                Spacer(Modifier.height(16.dp))
                val dl = t.deadline
                val sub = t.submittedAt
                when {
                    sub != null -> Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.CheckCircle, null, tint = Tok.Ink, modifier = Modifier.size(28.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Terkumpul ${whenText(at(sub), now)}", style = MaterialTheme.typography.titleMedium)
                    }
                    dl != null && dl > nowMs -> {
                        // ≤ 3 hari: hitung mundur detik demi detik supaya terasa mendesak.
                        if (dl - nowMs < 3 * DAY_MS) LiveCountdown(dl, MaterialTheme.typography.displayLarge)
                        else Text("${shortLeft(now, at(dl))} lagi", style = MaterialTheme.typography.displayLarge)
                        Text("Deadline ${whenText(at(dl), now)}", style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2)
                    }
                    dl != null -> {
                        Text("Terlewat", style = MaterialTheme.typography.displayLarge)
                        Text("Deadline ${whenText(at(dl), now)}", style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2)
                    }
                    else -> Text("Tanpa deadline", style = MaterialTheme.typography.titleMedium)
                }
                t.grade?.let {
                    Spacer(Modifier.height(12.dp))
                    Tag("Nilai ${it.roundToInt()}", Tok.Ink, Tok.OnInk)
                }
            }
        }
        if (desc.isNotBlank()) {
            item {
                FlatCard {
                    Text("Instruksi", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(6.dp))
                    Text(desc, style = MaterialTheme.typography.bodyLarge, color = Tok.Ink2)
                }
            }
        }
        if (files.isNotEmpty()) {
            item { SectionTitle("Lampiran dosen", files.size.toString()) }
            item {
                ListCard {
                    files.forEachIndexed { i, url ->
                        if (i > 0) RowDivider()
                        FileRow(fileNameOf(url), null, url, "tugas/${t.id}", vm, nav)
                    }
                }
            }
        }
        t.submissionFile?.let { f ->
            item {
                FlatCard(color = Tok.GreenSoft) {
                    Text("Kirimanmu", style = MaterialTheme.typography.labelLarge, color = Tok.GreenInk)
                    Text(fileNameOf(etholFileUrl(f)), style = MaterialTheme.typography.bodyLarge)
                }
            }
        }
        t.lecturerNote?.let { note ->
            item {
                FlatCard(color = Tok.BlueSoft) {
                    Text("Catatan dosen", style = MaterialTheme.typography.labelLarge, color = Tok.BlueInk)
                    Spacer(Modifier.height(4.dp))
                    Text(note, style = MaterialTheme.typography.bodyLarge)
                }
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                PillButton(
                    if (t.submittedAt != null) "Ganti kiriman di ETHOL" else "Kumpulkan di ETHOL",
                    onClick = { openUrl(ctx, webUrl) }, icon = Icons.Rounded.Upload,
                    modifier = Modifier.fillMaxWidth(), large = true,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    PillButton(
                        "Tanya AI", icon = Icons.Rounded.AutoAwesome, container = Tok.Pink, content = Tok.Ink,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            nav.ai("Bantu aku mengerjakan tugas \"${t.title}\" (${c?.nama ?: "-"}). Jelaskan langkah-langkahnya dan susun jadwal pengerjaan sebelum deadline.")
                        },
                    )
                    PillButton(
                        "Catatan", icon = Icons.Rounded.Edit, primary = false,
                        modifier = Modifier.weight(1f), onClick = { nav.editor(null, t.courseId) },
                    )
                }
                Text(
                    "Kumpul langsung dari app menyusul setelah HAR kumpul tugas tersedia.",
                    style = MaterialTheme.typography.labelMedium, color = Tok.Ink3,
                )
            }
        }
    }
}
```

### `app/src/main/java/id/sinau/ui/UjianScreen.kt`
```kotlin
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
                        Blek(Pose.Hadir, 48.dp)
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
```

### `app/src/main/java/id/sinau/AlarmActivity.kt`
```kotlin
package id.sinau

import android.app.KeyguardManager
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.sinau.system.Alarms
import id.sinau.system.Launch
import id.sinau.ui.Blek
import id.sinau.ui.BlekStyle
import id.sinau.ui.PillButton
import id.sinau.ui.Pose
import id.sinau.ui.SinauTheme
import id.sinau.ui.Tok
import id.sinau.ui.hm
import id.sinau.ui.rememberTicker
import java.time.Instant

/** Layar penuh saat alarm berbunyi, tampil di atas layar kunci. */
class AlarmActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 27) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON)
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        render(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        render(intent)
    }

    private fun render(i: Intent) {
        val title = i.getStringExtra("title").orEmpty()
        val text = i.getStringExtra("text").orEmpty()
        val kind = i.getStringExtra("kind").orEmpty()
        val target = i.getStringExtra("target") ?: "home"
        val notifId = i.getIntExtra("notifId", 0)

        val stop = { Alarms.stop(this, notifId); finish() }
        val snooze = {
            Alarms.stop(this, notifId)
            Alarms.snooze(this, title, text, kind, target)
            finish()
        }
        val open = {
            Alarms.stop(this, notifId)
            // Buka kunci dulu (kalau terkunci), lalu ke layar terkait di Sinau.
            if (Build.VERSION.SDK_INT >= 26) {
                getSystemService(KeyguardManager::class.java)?.requestDismissKeyguard(this, null)
            }
            startActivity(Launch.intent(this, target))
            finish()
        }

        BlekStyle.load(this)
        Tok.load(this)
        setContent {
            SinauTheme {
                val now = rememberTicker(1_000L)
                val bg = if (kind == "deadline" || kind == "ujian") Tok.Pink else Tok.Blue
                Column(
                    Modifier.fillMaxSize().background(bg)
                        .statusBarsPadding().navigationBarsPadding().padding(28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Spacer(Modifier.weight(1f))
                    Text(
                        Instant.ofEpochMilli(now).atZone(WIB).format(hm),
                        fontSize = 76.sp, style = MaterialTheme.typography.displayLarge, color = Tok.Ink,
                    )
                    Spacer(Modifier.height(18.dp))
                    Blek(if (kind == "deadline" || kind == "ujian") Pose.Panik else Pose.Alarm, 180.dp, on = bg)
                    Spacer(Modifier.height(18.dp))
                    Text(title, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center, color = Tok.Ink)
                    if (text.isNotBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Text(text, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center, color = Tok.Ink2)
                    }
                    Spacer(Modifier.weight(1f))
                    PillButton("Matikan", onClick = stop, modifier = Modifier.fillMaxWidth(), large = true)
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        PillButton(
                            "Tunda ${Alarms.SNOOZE_MIN} mnt", onClick = snooze, container = Tok.Card, content = Tok.Ink,
                            modifier = Modifier.weight(1f), large = true,
                        )
                        PillButton(
                            "Buka Sinau", onClick = open, container = Tok.Card.copy(alpha = 0.6f), content = Tok.Ink,
                            modifier = Modifier.weight(1f), large = true,
                        )
                    }
                }
            }
        }
    }
}
```

### `app/src/main/java/id/sinau/MainActivity.kt`
```kotlin
package id.sinau

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import id.sinau.system.Launch
import id.sinau.ui.BlekStyle
import id.sinau.ui.CourseStyle
import id.sinau.ui.DeepLinks
import id.sinau.ui.SinauRoot
import id.sinau.ui.SinauTheme
import id.sinau.ui.Tok

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Tok.load(this)
        // Ikon bilah sistem diatur ulang oleh SinauTheme setiap kali tema berganti.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { Tok.dark },
            navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { Tok.dark },
        )
        handle(intent)
        BlekStyle.load(this)
        CourseStyle.load(this)
        setContent { SinauTheme { SinauRoot() } }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handle(intent)
    }

    /** Widget, tile, dan notifikasi membuka layar tertentu lewat extra "sinau_open". */
    private fun handle(i: Intent?) {
        val target = i?.getStringExtra(Launch.EXTRA) ?: return
        DeepLinks.target.value = target
        i.removeExtra(Launch.EXTRA)
    }
}
```

### `app/src/main/res/drawable/blek_alarm_putih.xml`
```xml
<?xml version="1.0" encoding="utf-8"?>
<!-- Blek (alarm, badan putih) - maskot Sinau, flat -->
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="120dp" android:height="120dp"
    android:viewportWidth="300" android:viewportHeight="300">
    <path android:pathData="M106,270 a44,5.5 0 1,0 88,0 a44,5.5 0 1,0 -88,0 Z" android:fillColor="#E8E3DA" android:fillAlpha="0.08" />
    <path android:pathData="M134,190 C133.3,196.7 131.3,218 130,230 C128.7,242 126.7,256.7 126,262" android:fillColor="#00000000" android:strokeColor="#E8E3DA" android:strokeWidth="9" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M166,190 C166.7,196.7 168.7,218 170,230 C171.3,242 173.3,256.7 174,262" android:fillColor="#00000000" android:strokeColor="#E8E3DA" android:strokeWidth="9" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M129,267 C129,257 111,257 106,267 Z" android:fillColor="#E8E3DA" />
    <path android:pathData="M171,267 C171,257 189,257 194,267 Z" android:fillColor="#E8E3DA" />
    <path android:pathData="M210.8,130 C209.8,132.7 208.8,135.1 207.9,137.6 C207,140.1 206.2,142.4 205.5,144.9 C204.8,147.3 204.2,149.7 203.6,152.2 C203.1,154.7 202.6,157.4 202,160 C201.3,162.7 200.8,165.6 199.8,168.2 C198.7,170.8 197.5,173.6 195.8,175.8 C194,178 191.8,179.9 189.4,181.3 C187,182.7 184.1,183.6 181.3,184.3 C178.6,184.9 175.7,185.1 172.9,185.4 C170.2,185.6 167.5,185.7 165,185.8 C162.4,185.9 159.9,186.1 157.4,186.1 C154.9,186.2 152.5,186 150,186.2 C147.5,186.4 145.5,185.3 142.5,187.2 C139.4,189.1 135.8,194.7 131.9,197.7 C127.9,200.8 121.2,207.3 118.7,205.6 C116.1,204 117.3,192.6 116.7,187.7 C116.1,182.7 116.1,178.6 114.8,175.8 C113.5,173.1 111,172.6 108.9,171.1 C106.8,169.6 104.5,168.3 102.2,166.7 C99.9,165.1 97.4,163.6 95.1,161.7 C92.9,159.8 90.4,157.8 88.5,155.5 C86.6,153.1 84.8,150.5 83.7,147.8 C82.6,145 81.9,141.9 81.8,139 C81.8,136 82.4,132.9 83.2,130 C84.1,127.1 85.6,124.3 86.9,121.7 C88.3,119.1 90,116.7 91.4,114.3 C92.9,111.9 94.4,109.8 95.7,107.5 C97,105.2 98.2,103.1 99.2,100.7 C100.3,98.3 101.1,95.8 101.9,93.1 C102.7,90.3 103.2,87.3 104.2,84.2 C105.1,81.1 105.9,77.5 107.4,74.5 C108.9,71.5 110.8,68.4 113.2,66.3 C115.6,64.3 118.8,62.8 121.9,62.2 C125,61.6 128.7,62.1 132,62.7 C135.3,63.4 138.6,65 141.6,66.1 C144.6,67.3 147.3,68.8 150,69.9 C152.7,71 155.1,71.9 157.5,72.7 C160,73.5 162.3,74.1 164.9,74.4 C167.4,74.8 169.9,75 172.8,75 C175.6,75 178.7,74.6 182,74.6 C185.3,74.5 189,74.2 192.4,74.8 C195.7,75.3 199.3,76.3 202.1,77.9 C204.9,79.5 207.4,81.9 209.4,84.4 C211.4,87 212.9,90 214.1,93 C215.3,96 216.1,99.3 216.4,102.5 C216.8,105.7 216.6,109.1 216.2,112.3 C215.8,115.4 214.8,118.6 213.9,121.6 C213,124.5 211.8,127.3 210.8,130 Z" android:fillColor="#E8E3DA" />
    <path android:pathData="M223.3,73.1 a6.5,6.5 0 1,0 13,0 a6.5,6.5 0 1,0 -13,0 Z" android:fillColor="#E8E3DA" />
    <path android:pathData="M248.7,84.3 a3.6,3.6 0 1,0 7.2,0 a3.6,3.6 0 1,0 -7.2,0 Z" android:fillColor="#E8E3DA" />
    <path android:pathData="M73.7,204 a3.2,3.2 0 1,0 6.4,0 a3.2,3.2 0 1,0 -6.4,0 Z" android:fillColor="#E8E3DA" />
    <path android:pathData="M112.5,104 L123.5,104" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="3.6" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M127.5,104 L138.5,104" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="3.6" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M121,119 L131,118" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="3.6" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M123.2,150.4 a10.2,10.2 0 1,0 20.4,0 a10.2,10.2 0 1,0 -20.4,0 Z" android:fillColor="#E8E3DA" />
    <path android:pathData="M160.4,150.4 a10.2,10.2 0 1,0 20.4,0 a10.2,10.2 0 1,0 -20.4,0 Z" android:fillColor="#E8E3DA" />
    <path android:pathData="M137,205 L130.4,213.4" android:fillColor="#00000000" android:strokeColor="#E8E3DA" android:strokeWidth="6" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M167,205 L173.6,213.4" android:fillColor="#00000000" android:strokeColor="#E8E3DA" android:strokeWidth="6" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M122,178 a30,30 0 1,0 60,0 a30,30 0 1,0 -60,0 Z" android:fillColor="#FF9ECB" />
    <path android:pathData="M131,178 a21,21 0 1,0 42,0 a21,21 0 1,0 -42,0 Z" android:fillColor="#FFFFFF" />
    <path android:pathData="M152,178 L152,164.5" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="4" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M152,178 L162.2,181.6" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="4" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M149.4,178 a2.6,2.6 0 1,0 5.2,0 a2.6,2.6 0 1,0 -5.2,0 Z" android:fillColor="#121212" />
    <path android:pathData="M108.5,139 L96.5,129.4" android:fillColor="#00000000" android:strokeColor="#E8E3DA" android:strokeWidth="4" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M195.5,139 L207.5,129.4" android:fillColor="#00000000" android:strokeColor="#E8E3DA" android:strokeWidth="4" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M104,161.5 L89,161.5" android:fillColor="#00000000" android:strokeColor="#E8E3DA" android:strokeWidth="4" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M200,161.5 L215,161.5" android:fillColor="#00000000" android:strokeColor="#E8E3DA" android:strokeWidth="4" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M96,150 C97.3,154.3 99.7,169.7 104,176 C108.3,182.3 119,186 122,188" android:fillColor="#00000000" android:strokeColor="#E8E3DA" android:strokeWidth="9" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M204,150 C203,154.3 201.7,169.7 198,176 C194.3,182.3 184.7,186 182,188" android:fillColor="#00000000" android:strokeColor="#E8E3DA" android:strokeWidth="9" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M114.5,188 a7.5,7.5 0 1,0 15,0 a7.5,7.5 0 1,0 -15,0 Z" android:fillColor="#E8E3DA" />
    <path android:pathData="M174.5,188 a7.5,7.5 0 1,0 15,0 a7.5,7.5 0 1,0 -15,0 Z" android:fillColor="#E8E3DA" />
</vector>
```

### `app/src/main/res/drawable/blek_baca_putih.xml`
```xml
<?xml version="1.0" encoding="utf-8"?>
<!-- Blek (baca, badan putih) - maskot Sinau, flat -->
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="120dp" android:height="120dp"
    android:viewportWidth="300" android:viewportHeight="300">
    <path android:pathData="M106,270 a44,5.5 0 1,0 88,0 a44,5.5 0 1,0 -88,0 Z" android:fillColor="#E8E3DA" android:fillAlpha="0.08" />
    <path android:pathData="M134,186 C133.7,193 133,215.3 132,228 C131,240.7 128.7,256.3 128,262" android:fillColor="#00000000" android:strokeColor="#E8E3DA" android:strokeWidth="9" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M166,186 C166.3,193 167,215.3 168,228 C169,240.7 171.3,256.3 172,262" android:fillColor="#00000000" android:strokeColor="#E8E3DA" android:strokeWidth="9" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M131,267 C131,257 113,257 108,267 Z" android:fillColor="#E8E3DA" />
    <path android:pathData="M169,267 C169,257 187,257 192,267 Z" android:fillColor="#E8E3DA" />
    <path android:pathData="M210.8,130 C209.8,132.7 208.8,135.1 207.9,137.6 C207,140.1 206.2,142.4 205.5,144.9 C204.8,147.3 204.2,149.7 203.6,152.2 C203.1,154.7 202.6,157.4 202,160 C201.3,162.7 200.8,165.6 199.8,168.2 C198.7,170.8 197.5,173.6 195.8,175.8 C194,178 191.8,179.9 189.4,181.3 C187,182.7 184.1,183.6 181.3,184.3 C178.6,184.9 175.7,185.1 172.9,185.4 C170.2,185.6 167.5,185.7 165,185.8 C162.4,185.9 159.9,186.1 157.4,186.1 C154.9,186.2 152.5,186 150,186.2 C147.5,186.4 145.5,185.3 142.5,187.2 C139.4,189.1 135.8,194.7 131.9,197.7 C127.9,200.8 121.2,207.3 118.7,205.6 C116.1,204 117.3,192.6 116.7,187.7 C116.1,182.7 116.1,178.6 114.8,175.8 C113.5,173.1 111,172.6 108.9,171.1 C106.8,169.6 104.5,168.3 102.2,166.7 C99.9,165.1 97.4,163.6 95.1,161.7 C92.9,159.8 90.4,157.8 88.5,155.5 C86.6,153.1 84.8,150.5 83.7,147.8 C82.6,145 81.9,141.9 81.8,139 C81.8,136 82.4,132.9 83.2,130 C84.1,127.1 85.6,124.3 86.9,121.7 C88.3,119.1 90,116.7 91.4,114.3 C92.9,111.9 94.4,109.8 95.7,107.5 C97,105.2 98.2,103.1 99.2,100.7 C100.3,98.3 101.1,95.8 101.9,93.1 C102.7,90.3 103.2,87.3 104.2,84.2 C105.1,81.1 105.9,77.5 107.4,74.5 C108.9,71.5 110.8,68.4 113.2,66.3 C115.6,64.3 118.8,62.8 121.9,62.2 C125,61.6 128.7,62.1 132,62.7 C135.3,63.4 138.6,65 141.6,66.1 C144.6,67.3 147.3,68.8 150,69.9 C152.7,71 155.1,71.9 157.5,72.7 C160,73.5 162.3,74.1 164.9,74.4 C167.4,74.8 169.9,75 172.8,75 C175.6,75 178.7,74.6 182,74.6 C185.3,74.5 189,74.2 192.4,74.8 C195.7,75.3 199.3,76.3 202.1,77.9 C204.9,79.5 207.4,81.9 209.4,84.4 C211.4,87 212.9,90 214.1,93 C215.3,96 216.1,99.3 216.4,102.5 C216.8,105.7 216.6,109.1 216.2,112.3 C215.8,115.4 214.8,118.6 213.9,121.6 C213,124.5 211.8,127.3 210.8,130 Z" android:fillColor="#E8E3DA" />
    <path android:pathData="M223.3,73.1 a6.5,6.5 0 1,0 13,0 a6.5,6.5 0 1,0 -13,0 Z" android:fillColor="#E8E3DA" />
    <path android:pathData="M248.7,84.3 a3.6,3.6 0 1,0 7.2,0 a3.6,3.6 0 1,0 -7.2,0 Z" android:fillColor="#E8E3DA" />
    <path android:pathData="M73.7,204 a3.2,3.2 0 1,0 6.4,0 a3.2,3.2 0 1,0 -6.4,0 Z" android:fillColor="#E8E3DA" />
    <path android:pathData="M117.8,115 a4.2,4.2 0 1,0 8.4,0 a4.2,4.2 0 1,0 -8.4,0 Z" android:fillColor="#121212" />
    <path android:pathData="M132.8,115 a4.2,4.2 0 1,0 8.4,0 a4.2,4.2 0 1,0 -8.4,0 Z" android:fillColor="#121212" />
    <path android:pathData="M124,128 Q130,135 136,128" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="3.6" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M98,158 C99,161 102,171.3 104,176 C106,180.7 109,184.3 110,186" android:fillColor="#00000000" android:strokeColor="#E8E3DA" android:strokeWidth="9" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M202,158 C201,161 198,171.3 196,176 C194,180.7 191,184.3 190,186" android:fillColor="#00000000" android:strokeColor="#E8E3DA" android:strokeWidth="9" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M96,178 L204,178 L204,222 Q150,214 96,222 Z" android:fillColor="#8EE3AC" />
    <path android:pathData="M150,214 Q125,204 100,214 L100,174 Q125,164 150,174 Z" android:fillColor="#FFFFFF" />
    <path android:pathData="M150,214 Q175,204 200,214 L200,174 Q175,164 150,174 Z" android:fillColor="#F5F3EF" />
    <path android:pathData="M110,182 L140,180" android:fillColor="#00000000" android:strokeColor="#EBE7E0" android:strokeWidth="3" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M110,190 L140,188" android:fillColor="#00000000" android:strokeColor="#EBE7E0" android:strokeWidth="3" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M110,198 L140,196" android:fillColor="#00000000" android:strokeColor="#EBE7E0" android:strokeWidth="3" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M160,180 L190,182" android:fillColor="#00000000" android:strokeColor="#EBE7E0" android:strokeWidth="3" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M160,188 L190,190" android:fillColor="#00000000" android:strokeColor="#EBE7E0" android:strokeWidth="3" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M160,196 L190,198" android:fillColor="#00000000" android:strokeColor="#EBE7E0" android:strokeWidth="3" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M96.5,190 a7.5,7.5 0 1,0 15,0 a7.5,7.5 0 1,0 -15,0 Z" android:fillColor="#E8E3DA" />
    <path android:pathData="M188.5,190 a7.5,7.5 0 1,0 15,0 a7.5,7.5 0 1,0 -15,0 Z" android:fillColor="#E8E3DA" />
</vector>
```

### `app/src/main/res/drawable/blek_hadir_putih.xml`
```xml
<?xml version="1.0" encoding="utf-8"?>
<!-- Blek (hadir, badan putih) - maskot Sinau, flat -->
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="120dp" android:height="120dp"
    android:viewportWidth="300" android:viewportHeight="300">
    <path android:pathData="M106,270 a44,5.5 0 1,0 88,0 a44,5.5 0 1,0 -88,0 Z" android:fillColor="#E8E3DA" android:fillAlpha="0.08" />
    <path android:pathData="M136,186 C135.7,193.3 135,217.3 134,230 C133,242.7 130.7,256.7 130,262" android:fillColor="#00000000" android:strokeColor="#E8E3DA" android:strokeWidth="9" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M164,186 C164.3,193.3 165,217.3 166,230 C167,242.7 169.3,256.7 170,262" android:fillColor="#00000000" android:strokeColor="#E8E3DA" android:strokeWidth="9" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M133,267 C133,257 115,257 110,267 Z" android:fillColor="#E8E3DA" />
    <path android:pathData="M167,267 C167,257 185,257 190,267 Z" android:fillColor="#E8E3DA" />
    <path android:pathData="M94,154 C90.3,156.3 72.7,163 72,168 C71.3,173 87,181.3 90,184" android:fillColor="#00000000" android:strokeColor="#E8E3DA" android:strokeWidth="9" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M204,118 C206.3,111 214.3,89.3 218,76 C221.7,62.7 224.7,44.3 226,38" android:fillColor="#00000000" android:strokeColor="#E8E3DA" android:strokeWidth="9" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M210.8,136 C209.8,138.7 208.8,141.1 207.9,143.6 C207,146.1 206.2,148.4 205.5,150.9 C204.8,153.3 204.2,155.7 203.6,158.2 C203.1,160.7 202.6,163.4 202,166 C201.3,168.7 200.8,171.6 199.8,174.2 C198.7,176.8 197.5,179.6 195.8,181.8 C194,184 191.8,185.9 189.4,187.3 C187,188.7 184.1,189.6 181.3,190.3 C178.6,190.9 175.7,191.1 172.9,191.4 C170.2,191.6 167.5,191.7 165,191.8 C162.4,191.9 159.9,192.1 157.4,192.1 C154.9,192.2 152.5,192 150,192.2 C147.5,192.4 145.5,191.3 142.5,193.2 C139.4,195.1 135.8,200.7 131.9,203.7 C127.9,206.8 121.2,213.3 118.7,211.6 C116.1,210 117.3,198.6 116.7,193.7 C116.1,188.7 116.1,184.6 114.8,181.8 C113.5,179.1 111,178.6 108.9,177.1 C106.8,175.6 104.5,174.3 102.2,172.7 C99.9,171.1 97.4,169.6 95.1,167.7 C92.9,165.8 90.4,163.8 88.5,161.5 C86.6,159.1 84.8,156.5 83.7,153.8 C82.6,151 81.9,147.9 81.8,145 C81.8,142 82.4,138.9 83.2,136 C84.1,133.1 85.6,130.3 86.9,127.7 C88.3,125.1 90,122.7 91.4,120.3 C92.9,117.9 94.4,115.8 95.7,113.5 C97,111.2 98.2,109.1 99.2,106.7 C100.3,104.3 101.1,101.8 101.9,99.1 C102.7,96.3 103.2,93.3 104.2,90.2 C105.1,87.1 105.9,83.5 107.4,80.5 C108.9,77.5 110.8,74.4 113.2,72.3 C115.6,70.3 118.8,68.8 121.9,68.2 C125,67.6 128.7,68.1 132,68.7 C135.3,69.4 138.6,71 141.6,72.1 C144.6,73.3 147.3,74.8 150,75.9 C152.7,77 155.1,77.9 157.5,78.7 C160,79.5 162.3,80.1 164.9,80.4 C167.4,80.8 169.9,81 172.8,81 C175.6,81 178.7,80.6 182,80.6 C185.3,80.5 189,80.2 192.4,80.8 C195.7,81.3 199.3,82.3 202.1,83.9 C204.9,85.5 207.4,87.9 209.4,90.4 C211.4,93 212.9,96 214.1,99 C215.3,102 216.1,105.3 216.4,108.5 C216.8,111.7 216.6,115.1 216.2,118.3 C215.8,121.4 214.8,124.6 213.9,127.6 C213,130.5 211.8,133.3 210.8,136 Z" android:fillColor="#E8E3DA" />
    <path android:pathData="M223.3,79.1 a6.5,6.5 0 1,0 13,0 a6.5,6.5 0 1,0 -13,0 Z" android:fillColor="#E8E3DA" />
    <path android:pathData="M248.7,90.3 a3.6,3.6 0 1,0 7.2,0 a3.6,3.6 0 1,0 -7.2,0 Z" android:fillColor="#E8E3DA" />
    <path android:pathData="M73.7,210 a3.2,3.2 0 1,0 6.4,0 a3.2,3.2 0 1,0 -6.4,0 Z" android:fillColor="#E8E3DA" />
    <path android:pathData="M117,114 Q122,107 127,114" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="3.6" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M132,114 Q137,107 142,114" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="3.6" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M122,126 Q130,142 138,126 Z" android:fillColor="#121212" />
    <path android:pathData="M84.5,186 a7.5,7.5 0 1,0 15,0 a7.5,7.5 0 1,0 -15,0 Z" android:fillColor="#E8E3DA" />
    <path android:pathData="M218.5,34 a7.5,7.5 0 1,0 15,0 a7.5,7.5 0 1,0 -15,0 Z" android:fillColor="#E8E3DA" />
    <path android:pathData="M61,31 L83,31 A21,21 0 0,1 104,52 L104,52 A21,21 0 0,1 83,73 L61,73 A21,21 0 0,1 40,52 L40,52 A21,21 0 0,1 61,31 Z" android:fillColor="#8EE3AC" />
    <path android:pathData="M77.1,71 L92.5,85 L91.2,71 Z" android:fillColor="#8EE3AC" />
    <path android:pathData="M62,52 L69,59 L83,44" android:fillColor="#00000000" android:strokeColor="#0E5A2E" android:strokeWidth="5" android:strokeLineCap="round" android:strokeLineJoin="round" />
</vector>
```

### `app/src/main/res/drawable/blek_mikir_putih.xml`
```xml
<?xml version="1.0" encoding="utf-8"?>
<!-- Blek (mikir, badan putih) - maskot Sinau, flat -->
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="120dp" android:height="120dp"
    android:viewportWidth="300" android:viewportHeight="300">
    <path android:pathData="M106,270 a44,5.5 0 1,0 88,0 a44,5.5 0 1,0 -88,0 Z" android:fillColor="#E8E3DA" android:fillAlpha="0.08" />
    <path android:pathData="M134,186 C133.7,193 133,215.3 132,228 C131,240.7 128.7,256.3 128,262" android:fillColor="#00000000" android:strokeColor="#E8E3DA" android:strokeWidth="9" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M166,186 C166.3,193 167,215.3 168,228 C169,240.7 171.3,256.3 172,262" android:fillColor="#00000000" android:strokeColor="#E8E3DA" android:strokeWidth="9" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M131,267 C131,257 113,257 108,267 Z" android:fillColor="#E8E3DA" />
    <path android:pathData="M169,267 C169,257 187,257 192,267 Z" android:fillColor="#E8E3DA" />
    <path android:pathData="M206,150 C208.3,154.3 216.7,167.7 220,176 C223.3,184.3 225,196 226,200" android:fillColor="#00000000" android:strokeColor="#E8E3DA" android:strokeWidth="9" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M210.8,134 C209.8,136.7 208.8,139.1 207.9,141.6 C207,144.1 206.2,146.4 205.5,148.9 C204.8,151.3 204.2,153.7 203.6,156.2 C203.1,158.7 202.6,161.4 202,164 C201.3,166.7 200.8,169.6 199.8,172.2 C198.7,174.8 197.5,177.6 195.8,179.8 C194,182 191.8,183.9 189.4,185.3 C187,186.7 184.1,187.6 181.3,188.3 C178.6,188.9 175.7,189.1 172.9,189.4 C170.2,189.6 167.5,189.7 165,189.8 C162.4,189.9 159.9,190.1 157.4,190.1 C154.9,190.2 152.5,190 150,190.2 C147.5,190.4 145.5,189.3 142.5,191.2 C139.4,193.1 135.8,198.7 131.9,201.7 C127.9,204.8 121.2,211.3 118.7,209.6 C116.1,208 117.3,196.6 116.7,191.7 C116.1,186.7 116.1,182.6 114.8,179.8 C113.5,177.1 111,176.6 108.9,175.1 C106.8,173.6 104.5,172.3 102.2,170.7 C99.9,169.1 97.4,167.6 95.1,165.7 C92.9,163.8 90.4,161.8 88.5,159.5 C86.6,157.1 84.8,154.5 83.7,151.8 C82.6,149 81.9,145.9 81.8,143 C81.8,140 82.4,136.9 83.2,134 C84.1,131.1 85.6,128.3 86.9,125.7 C88.3,123.1 90,120.7 91.4,118.3 C92.9,115.9 94.4,113.8 95.7,111.5 C97,109.2 98.2,107.1 99.2,104.7 C100.3,102.3 101.1,99.8 101.9,97.1 C102.7,94.3 103.2,91.3 104.2,88.2 C105.1,85.1 105.9,81.5 107.4,78.5 C108.9,75.5 110.8,72.4 113.2,70.3 C115.6,68.3 118.8,66.8 121.9,66.2 C125,65.6 128.7,66.1 132,66.7 C135.3,67.4 138.6,69 141.6,70.1 C144.6,71.3 147.3,72.8 150,73.9 C152.7,75 155.1,75.9 157.5,76.7 C160,77.5 162.3,78.1 164.9,78.4 C167.4,78.8 169.9,79 172.8,79 C175.6,79 178.7,78.6 182,78.6 C185.3,78.5 189,78.2 192.4,78.8 C195.7,79.3 199.3,80.3 202.1,81.9 C204.9,83.5 207.4,85.9 209.4,88.4 C211.4,91 212.9,94 214.1,97 C215.3,100 216.1,103.3 216.4,106.5 C216.8,109.7 216.6,113.1 216.2,116.3 C215.8,119.4 214.8,122.6 213.9,125.6 C213,128.5 211.8,131.3 210.8,134 Z" android:fillColor="#E8E3DA" />
    <path android:pathData="M223.3,77.1 a6.5,6.5 0 1,0 13,0 a6.5,6.5 0 1,0 -13,0 Z" android:fillColor="#E8E3DA" />
    <path android:pathData="M248.7,88.3 a3.6,3.6 0 1,0 7.2,0 a3.6,3.6 0 1,0 -7.2,0 Z" android:fillColor="#E8E3DA" />
    <path android:pathData="M73.7,208 a3.2,3.2 0 1,0 6.4,0 a3.2,3.2 0 1,0 -6.4,0 Z" android:fillColor="#E8E3DA" />
    <path android:pathData="M98,166 C100.7,165 109.3,164 114,160 C118.7,156 124,145 126,142" android:fillColor="#00000000" android:strokeColor="#E8E3DA" android:strokeWidth="9" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M121.8,106 a4.2,4.2 0 1,0 8.4,0 a4.2,4.2 0 1,0 -8.4,0 Z" android:fillColor="#121212" />
    <path android:pathData="M136.8,106 a4.2,4.2 0 1,0 8.4,0 a4.2,4.2 0 1,0 -8.4,0 Z" android:fillColor="#121212" />
    <path android:pathData="M129,125 L139,124" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="3.6" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M118.5,138 a7.5,7.5 0 1,0 15,0 a7.5,7.5 0 1,0 -15,0 Z" android:fillColor="#E8E3DA" />
    <path android:pathData="M218.5,204 a7.5,7.5 0 1,0 15,0 a7.5,7.5 0 1,0 -15,0 Z" android:fillColor="#E8E3DA" />
    <path android:pathData="M208.5,70 a5.5,5.5 0 1,0 11,0 a5.5,5.5 0 1,0 -11,0 Z" android:fillColor="#9CCFFF" />
    <path android:pathData="M220.5,50 a8.5,8.5 0 1,0 17,0 a8.5,8.5 0 1,0 -17,0 Z" android:fillColor="#9CCFFF" />
    <path android:pathData="M242,12 L266,12 A16,16 0 0,1 282,28 L282,28 A16,16 0 0,1 266,44 L242,44 A16,16 0 0,1 226,28 L226,28 A16,16 0 0,1 242,12 Z" android:fillColor="#9CCFFF" />
    <path android:pathData="M249.5,42 L236.1,56 L237.2,42 Z" android:fillColor="#9CCFFF" />
    <path android:pathData="M237.4,28 a3.6,3.6 0 1,0 7.2,0 a3.6,3.6 0 1,0 -7.2,0 Z" android:fillColor="#0B4A85" />
    <path android:pathData="M250.4,28 a3.6,3.6 0 1,0 7.2,0 a3.6,3.6 0 1,0 -7.2,0 Z" android:fillColor="#0B4A85" />
    <path android:pathData="M263.4,28 a3.6,3.6 0 1,0 7.2,0 a3.6,3.6 0 1,0 -7.2,0 Z" android:fillColor="#0B4A85" />
</vector>
```

### `app/src/main/res/drawable/blek_normal_putih.xml`
```xml
<?xml version="1.0" encoding="utf-8"?>
<!-- Blek (normal, badan putih) - maskot Sinau, flat -->
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="120dp" android:height="120dp"
    android:viewportWidth="300" android:viewportHeight="300">
    <path android:pathData="M106,270 a44,5.5 0 1,0 88,0 a44,5.5 0 1,0 -88,0 Z" android:fillColor="#E8E3DA" android:fillAlpha="0.08" />
    <path android:pathData="M134,186 C133.5,193 132,215.3 131,228 C130,240.7 128.5,256.3 128,262" android:fillColor="#00000000" android:strokeColor="#E8E3DA" android:strokeWidth="9" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M166,186 C166.7,193 169,215.3 170,228 C171,240.7 171.7,256.3 172,262" android:fillColor="#00000000" android:strokeColor="#E8E3DA" android:strokeWidth="9" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M133,267 C133,257 115,257 110,267 Z" android:fillColor="#E8E3DA" />
    <path android:pathData="M167,267 C167,257 185,257 190,267 Z" android:fillColor="#E8E3DA" />
    <path android:pathData="M92,150 C89.7,153.7 81.7,164.3 78,172 C74.3,179.7 71.3,192 70,196" android:fillColor="#00000000" android:strokeColor="#E8E3DA" android:strokeWidth="9" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M208,130 C211.3,126 223,115 228,106 C233,97 236.3,81 238,76" android:fillColor="#00000000" android:strokeColor="#E8E3DA" android:strokeWidth="9" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M210.8,132 C209.8,134.7 208.8,137.1 207.9,139.6 C207,142.1 206.2,144.4 205.5,146.9 C204.8,149.3 204.2,151.7 203.6,154.2 C203.1,156.7 202.6,159.4 202,162 C201.3,164.7 200.8,167.6 199.8,170.2 C198.7,172.8 197.5,175.6 195.8,177.8 C194,180 191.8,181.9 189.4,183.3 C187,184.7 184.1,185.6 181.3,186.3 C178.6,186.9 175.7,187.1 172.9,187.4 C170.2,187.6 167.5,187.7 165,187.8 C162.4,187.9 159.9,188.1 157.4,188.1 C154.9,188.2 152.5,188 150,188.2 C147.5,188.4 145.5,187.3 142.5,189.2 C139.4,191.1 135.8,196.7 131.9,199.7 C127.9,202.8 121.2,209.3 118.7,207.6 C116.1,206 117.3,194.6 116.7,189.7 C116.1,184.7 116.1,180.6 114.8,177.8 C113.5,175.1 111,174.6 108.9,173.1 C106.8,171.6 104.5,170.3 102.2,168.7 C99.9,167.1 97.4,165.6 95.1,163.7 C92.9,161.8 90.4,159.8 88.5,157.5 C86.6,155.1 84.8,152.5 83.7,149.8 C82.6,147 81.9,143.9 81.8,141 C81.8,138 82.4,134.9 83.2,132 C84.1,129.1 85.6,126.3 86.9,123.7 C88.3,121.1 90,118.7 91.4,116.3 C92.9,113.9 94.4,111.8 95.7,109.5 C97,107.2 98.2,105.1 99.2,102.7 C100.3,100.3 101.1,97.8 101.9,95.1 C102.7,92.3 103.2,89.3 104.2,86.2 C105.1,83.1 105.9,79.5 107.4,76.5 C108.9,73.5 110.8,70.4 113.2,68.3 C115.6,66.3 118.8,64.8 121.9,64.2 C125,63.6 128.7,64.1 132,64.7 C135.3,65.4 138.6,67 141.6,68.1 C144.6,69.3 147.3,70.8 150,71.9 C152.7,73 155.1,73.9 157.5,74.7 C160,75.5 162.3,76.1 164.9,76.4 C167.4,76.8 169.9,77 172.8,77 C175.6,77 178.7,76.6 182,76.6 C185.3,76.5 189,76.2 192.4,76.8 C195.7,77.3 199.3,78.3 202.1,79.9 C204.9,81.5 207.4,83.9 209.4,86.4 C211.4,89 212.9,92 214.1,95 C215.3,98 216.1,101.3 216.4,104.5 C216.8,107.7 216.6,111.1 216.2,114.3 C215.8,117.4 214.8,120.6 213.9,123.6 C213,126.5 211.8,129.3 210.8,132 Z" android:fillColor="#E8E3DA" />
    <path android:pathData="M223.3,75.1 a6.5,6.5 0 1,0 13,0 a6.5,6.5 0 1,0 -13,0 Z" android:fillColor="#E8E3DA" />
    <path android:pathData="M248.7,86.3 a3.6,3.6 0 1,0 7.2,0 a3.6,3.6 0 1,0 -7.2,0 Z" android:fillColor="#E8E3DA" />
    <path android:pathData="M73.7,206 a3.2,3.2 0 1,0 6.4,0 a3.2,3.2 0 1,0 -6.4,0 Z" android:fillColor="#E8E3DA" />
    <path android:pathData="M111.8,110 a4.2,4.2 0 1,0 8.4,0 a4.2,4.2 0 1,0 -8.4,0 Z" android:fillColor="#121212" />
    <path android:pathData="M126.8,110 a4.2,4.2 0 1,0 8.4,0 a4.2,4.2 0 1,0 -8.4,0 Z" android:fillColor="#121212" />
    <path android:pathData="M118,126 Q124,133 130,126" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="3.6" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M62.5,198 a7.5,7.5 0 1,0 15,0 a7.5,7.5 0 1,0 -15,0 Z" android:fillColor="#E8E3DA" />
    <path android:pathData="M230.5,72 a7.5,7.5 0 1,0 15,0 a7.5,7.5 0 1,0 -15,0 Z" android:fillColor="#E8E3DA" />
    <path android:pathData="M254,60 L262,51" android:fillColor="#00000000" android:strokeColor="#E8E3DA" android:strokeWidth="4" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M258,76 L268,73" android:fillColor="#00000000" android:strokeColor="#E8E3DA" android:strokeWidth="4" android:strokeLineCap="round" android:strokeLineJoin="round" />
</vector>
```

### `app/src/main/res/drawable/blek_panik_putih.xml`
```xml
<?xml version="1.0" encoding="utf-8"?>
<!-- Blek (panik, badan putih) - maskot Sinau, flat -->
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="120dp" android:height="120dp"
    android:viewportWidth="300" android:viewportHeight="300">
    <path android:pathData="M94,262 a52,5.5 0 1,0 104,0 a52,5.5 0 1,0 -104,0 Z" android:fillColor="#E8E3DA" android:fillAlpha="0.08" />
    <path android:pathData="M140,182 C137,187 129,203.3 122,212 C115,220.7 102,230.3 98,234" android:fillColor="#00000000" android:strokeColor="#E8E3DA" android:strokeWidth="9" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M160,184 C165.3,188 187.7,197 192,208 C196.3,219 187,243 186,250" android:fillColor="#00000000" android:strokeColor="#E8E3DA" android:strokeWidth="9" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M105,240 C105,230 87,230 82,240 Z" android:fillColor="#E8E3DA" />
    <path android:pathData="M181,255 C181,245 199,245 204,255 Z" android:fillColor="#E8E3DA" />
    <path android:pathData="M94,132 C89.3,129.3 74,117.3 66,116 C58,114.7 49.3,122.7 46,124" android:fillColor="#00000000" android:strokeColor="#E8E3DA" android:strokeWidth="9" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M209.3,114.7 C208.9,117.6 208.5,120.2 208.1,122.8 C207.8,125.4 207.6,127.9 207.4,130.4 C207.3,132.9 207.2,135.4 207.2,138 C207.2,140.6 207.3,143.2 207.3,145.9 C207.2,148.7 207.3,151.6 206.9,154.4 C206.4,157.2 205.9,160.2 204.6,162.7 C203.4,165.2 201.7,167.6 199.6,169.5 C197.6,171.4 195,172.9 192.4,174.1 C189.9,175.4 187.1,176.2 184.5,177 C181.9,177.9 179.3,178.5 176.8,179.2 C174.3,179.9 171.9,180.6 169.5,181.2 C167,181.8 164.7,182.1 162.3,182.9 C159.9,183.6 157.7,183 155.1,185.5 C152.6,188 150.3,194.2 147.1,198.1 C143.9,201.9 138.8,209.7 135.9,208.7 C133.1,207.6 131.8,196.3 130.1,191.5 C128.4,186.8 127.6,182.8 125.7,180.4 C123.8,178 121.3,178.1 118.9,177.1 C116.5,176.1 113.9,175.3 111.3,174.3 C108.7,173.2 106,172.2 103.4,170.9 C100.7,169.6 97.9,168.1 95.6,166.3 C93.2,164.4 90.8,162.3 89.1,159.8 C87.5,157.4 86.1,154.5 85.4,151.6 C84.7,148.8 84.7,145.6 84.9,142.6 C85.1,139.6 85.9,136.5 86.6,133.7 C87.4,130.8 88.5,128.1 89.4,125.5 C90.3,122.8 91.4,120.4 92.1,117.9 C92.9,115.4 93.6,113 94.1,110.5 C94.5,107.9 94.8,105.3 95,102.5 C95.2,99.6 95,96.5 95.3,93.3 C95.5,90 95.5,86.4 96.3,83.1 C97.1,79.9 98.3,76.4 100.2,73.9 C102.1,71.3 104.9,69.2 107.8,67.9 C110.7,66.7 114.4,66.4 117.7,66.3 C121.1,66.2 124.7,67 127.9,67.5 C131,68 134,68.8 136.9,69.3 C139.7,69.8 142.3,70.2 144.9,70.4 C147.4,70.6 149.8,70.7 152.4,70.5 C155,70.4 157.4,70 160.2,69.4 C163,68.8 166,67.7 169.1,66.9 C172.3,66.2 175.9,65 179.3,64.8 C182.7,64.6 186.4,64.8 189.5,65.8 C192.6,66.7 195.5,68.6 198,70.6 C200.5,72.6 202.7,75.2 204.5,77.9 C206.3,80.6 207.8,83.6 208.8,86.7 C209.9,89.7 210.4,93 210.7,96.2 C211,99.4 210.8,102.8 210.5,105.8 C210.3,108.9 209.7,111.9 209.3,114.7 Z" android:fillColor="#E8E3DA" />
    <path android:pathData="M208.9,55 a6.5,6.5 0 1,0 13,0 a6.5,6.5 0 1,0 -13,0 Z" android:fillColor="#E8E3DA" />
    <path android:pathData="M236.2,61.1 a3.6,3.6 0 1,0 7.2,0 a3.6,3.6 0 1,0 -7.2,0 Z" android:fillColor="#E8E3DA" />
    <path android:pathData="M91.6,216.2 a3.2,3.2 0 1,0 6.4,0 a3.2,3.2 0 1,0 -6.4,0 Z" android:fillColor="#E8E3DA" />
    <path android:pathData="M111,104 a7,7 0 1,0 14,0 a7,7 0 1,0 -14,0 Z" android:fillColor="#FFFFFF" />
    <path android:pathData="M117.5,104.5 a3,3 0 1,0 6,0 a3,3 0 1,0 -6,0 Z" android:fillColor="#121212" />
    <path android:pathData="M126,104 a7,7 0 1,0 14,0 a7,7 0 1,0 -14,0 Z" android:fillColor="#FFFFFF" />
    <path android:pathData="M132.5,104.5 a3,3 0 1,0 6,0 a3,3 0 1,0 -6,0 Z" android:fillColor="#121212" />
    <path android:pathData="M120,126 L124,123 L128,126 L132,123 L136,126" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="3" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M36.5,126 a7.5,7.5 0 1,0 15,0 a7.5,7.5 0 1,0 -15,0 Z" android:fillColor="#E8E3DA" />
    <path android:pathData="M206,150 C209.3,151 220.7,155.7 226,156 C231.3,156.3 236,152.7 238,152" android:fillColor="#00000000" android:strokeColor="#E8E3DA" android:strokeWidth="9" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M231,118 L279,118 A5,5 0 0,1 284,123 L284,153 A5,5 0 0,1 279,158 L231,158 A5,5 0 0,1 226,153 L226,123 A5,5 0 0,1 231,118 Z" android:fillColor="#E8E3DA" />
    <path android:pathData="M233,123 L277,123 A2,2 0 0,1 279,125 L279,151 A2,2 0 0,1 277,153 L233,153 A2,2 0 0,1 231,151 L231,125 A2,2 0 0,1 233,123 Z" android:fillColor="#9CCFFF" />
    <path android:pathData="M218,157 L290,157 L296,165 L212,165 Z" android:fillColor="#E8E3DA" />
    <path android:pathData="M232.5,152 a7.5,7.5 0 1,0 15,0 a7.5,7.5 0 1,0 -15,0 Z" android:fillColor="#E8E3DA" />
    <path android:pathData="M96,60 C90,68 89,73 89,75 C89,79 92,82 96,82 C100,82 103,79 103,75 C103,73 102,68 96,60 Z" android:fillColor="#9CCFFF" />
    <path android:pathData="M78,87 C73.8,92.6 73.1,96.1 73.1,97.5 C73.1,100.3 75.2,102.4 78,102.4 C80.8,102.4 82.9,100.3 82.9,97.5 C82.9,96.1 82.2,92.6 78,87 Z" android:fillColor="#9CCFFF" />
    <path android:pathData="M26,182 L58,182" android:fillColor="#00000000" android:strokeColor="#E8E3DA" android:strokeWidth="4" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M18,198 L44,198" android:fillColor="#00000000" android:strokeColor="#E8E3DA" android:strokeWidth="4" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M32,214 L60,214" android:fillColor="#00000000" android:strokeColor="#E8E3DA" android:strokeWidth="4" android:strokeLineCap="round" android:strokeLineJoin="round" />
</vector>
```

### `app/src/main/res/drawable/blek_senang_putih.xml`
```xml
<?xml version="1.0" encoding="utf-8"?>
<!-- Blek (senang, badan putih) - maskot Sinau, flat -->
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="120dp" android:height="120dp"
    android:viewportWidth="300" android:viewportHeight="300">
    <path android:pathData="M110,268 a40,5 0 1,0 80,0 a40,5 0 1,0 -80,0 Z" android:fillColor="#E8E3DA" android:fillAlpha="0.08" />
    <path android:pathData="M136,176 C133.7,179.7 122,191.7 122,198 C122,204.3 133.7,211.3 136,214" android:fillColor="#00000000" android:strokeColor="#E8E3DA" android:strokeWidth="9" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M164,176 C166.3,179.7 178,191.7 178,198 C178,204.3 166.3,211.3 164,214" android:fillColor="#00000000" android:strokeColor="#E8E3DA" android:strokeWidth="9" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M149,219 C149,209 131,209 126,219 Z" android:fillColor="#E8E3DA" />
    <path android:pathData="M151,219 C151,209 169,209 174,219 Z" android:fillColor="#E8E3DA" />
    <path android:pathData="M98,110 C93.7,105 77.7,90.3 72,80 C66.3,69.7 65.3,53.3 64,48" android:fillColor="#00000000" android:strokeColor="#E8E3DA" android:strokeWidth="9" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M202,110 C206.3,105 222.3,90.3 228,80 C233.7,69.7 234.7,53.3 236,48" android:fillColor="#00000000" android:strokeColor="#E8E3DA" android:strokeWidth="9" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M210.8,120 C209.8,122.7 208.8,125.1 207.9,127.6 C207,130.1 206.2,132.4 205.5,134.9 C204.8,137.3 204.2,139.7 203.6,142.2 C203.1,144.7 202.6,147.4 202,150 C201.3,152.7 200.8,155.6 199.8,158.2 C198.7,160.8 197.5,163.6 195.8,165.8 C194,168 191.8,169.9 189.4,171.3 C187,172.7 184.1,173.6 181.3,174.3 C178.6,174.9 175.7,175.1 172.9,175.4 C170.2,175.6 167.5,175.7 165,175.8 C162.4,175.9 159.9,176.1 157.4,176.1 C154.9,176.2 152.5,176 150,176.2 C147.5,176.4 145.5,175.3 142.5,177.2 C139.4,179.1 135.8,184.7 131.9,187.7 C127.9,190.8 121.2,197.3 118.7,195.6 C116.1,194 117.3,182.6 116.7,177.7 C116.1,172.7 116.1,168.6 114.8,165.8 C113.5,163.1 111,162.6 108.9,161.1 C106.8,159.6 104.5,158.3 102.2,156.7 C99.9,155.1 97.4,153.6 95.1,151.7 C92.9,149.8 90.4,147.8 88.5,145.5 C86.6,143.1 84.8,140.5 83.7,137.8 C82.6,135 81.9,131.9 81.8,129 C81.8,126 82.4,122.9 83.2,120 C84.1,117.1 85.6,114.3 86.9,111.7 C88.3,109.1 90,106.7 91.4,104.3 C92.9,101.9 94.4,99.8 95.7,97.5 C97,95.2 98.2,93.1 99.2,90.7 C100.3,88.3 101.1,85.8 101.9,83.1 C102.7,80.3 103.2,77.3 104.2,74.2 C105.1,71.1 105.9,67.5 107.4,64.5 C108.9,61.5 110.8,58.4 113.2,56.3 C115.6,54.3 118.8,52.8 121.9,52.2 C125,51.6 128.7,52.1 132,52.7 C135.3,53.4 138.6,55 141.6,56.1 C144.6,57.3 147.3,58.8 150,59.9 C152.7,61 155.1,61.9 157.5,62.7 C160,63.5 162.3,64.1 164.9,64.4 C167.4,64.8 169.9,65 172.8,65 C175.6,65 178.7,64.6 182,64.6 C185.3,64.5 189,64.2 192.4,64.8 C195.7,65.3 199.3,66.3 202.1,67.9 C204.9,69.5 207.4,71.9 209.4,74.4 C211.4,77 212.9,80 214.1,83 C215.3,86 216.1,89.3 216.4,92.5 C216.8,95.7 216.6,99.1 216.2,102.3 C215.8,105.4 214.8,108.6 213.9,111.6 C213,114.5 211.8,117.3 210.8,120 Z" android:fillColor="#E8E3DA" />
    <path android:pathData="M223.3,63.1 a6.5,6.5 0 1,0 13,0 a6.5,6.5 0 1,0 -13,0 Z" android:fillColor="#E8E3DA" />
    <path android:pathData="M248.7,74.3 a3.6,3.6 0 1,0 7.2,0 a3.6,3.6 0 1,0 -7.2,0 Z" android:fillColor="#E8E3DA" />
    <path android:pathData="M73.7,194 a3.2,3.2 0 1,0 6.4,0 a3.2,3.2 0 1,0 -6.4,0 Z" android:fillColor="#E8E3DA" />
    <path android:pathData="M115,100 Q120,93 125,100" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="3.6" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M130,100 Q135,93 140,100" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="3.6" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M120,112 Q128,128 136,112 Z" android:fillColor="#121212" />
    <path android:pathData="M56.5,44 a7.5,7.5 0 1,0 15,0 a7.5,7.5 0 1,0 -15,0 Z" android:fillColor="#E8E3DA" />
    <path android:pathData="M228.5,44 a7.5,7.5 0 1,0 15,0 a7.5,7.5 0 1,0 -15,0 Z" android:fillColor="#E8E3DA" />
    <path android:pathData="M35.8,115.5 L46.1,119.3 L44.2,124.5 L33.9,120.7 Z" android:fillColor="#FF9ECB" />
    <path android:pathData="M245.9,118.4 L255.4,112.9 L258.1,117.6 L248.6,123.1 Z" android:fillColor="#8EE3AC" />
    <path android:pathData="M60.6,166 L67.6,174.4 L63.4,178 L56.4,169.6 Z" android:fillColor="#9CCFFF" />
    <path android:pathData="M232.1,176.2 L242.9,174.3 L243.9,179.8 L233.1,181.7 Z" android:fillColor="#FF9ECB" />
    <path android:pathData="M145.4,19.9 L156,22.8 L154.6,28.1 L144,25.2 Z" android:fillColor="#8EE3AC" />
    <path android:pathData="M94,29.4 L102.4,22.4 L106,26.6 L97.6,33.6 Z" android:fillColor="#9CCFFF" />
    <path android:pathData="M197.1,20.6 L206.1,26.9 L202.9,31.4 L193.9,25.1 Z" android:fillColor="#FF9ECB" />
</vector>
```

### `app/src/main/res/drawable/blek_tidur_putih.xml`
```xml
<?xml version="1.0" encoding="utf-8"?>
<!-- Blek (tidur, badan putih) - maskot Sinau, flat -->
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="120dp" android:height="120dp"
    android:viewportWidth="300" android:viewportHeight="300">
    <path android:pathData="M80,268 a70,5.5 0 1,0 140,0 a70,5.5 0 1,0 -140,0 Z" android:fillColor="#E8E3DA" android:fillAlpha="0.08" />
    <path android:pathData="M71,222 L229,222 L229,284 Q150,276 71,284 Z" android:fillColor="#FF9ECB" />
    <path android:pathData="M150,276 Q112.5,266 75,276 L75,218 Q112.5,208 150,218 Z" android:fillColor="#FFFFFF" />
    <path android:pathData="M150,276 Q187.5,266 225,276 L225,218 Q187.5,208 150,218 Z" android:fillColor="#F5F3EF" />
    <path android:pathData="M90,226 L135,224" android:fillColor="#00000000" android:strokeColor="#EBE7E0" android:strokeWidth="3" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M90,234 L135,232" android:fillColor="#00000000" android:strokeColor="#EBE7E0" android:strokeWidth="3" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M90,242 L135,240" android:fillColor="#00000000" android:strokeColor="#EBE7E0" android:strokeWidth="3" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M165,224 L210,226" android:fillColor="#00000000" android:strokeColor="#EBE7E0" android:strokeWidth="3" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M165,232 L210,234" android:fillColor="#00000000" android:strokeColor="#EBE7E0" android:strokeWidth="3" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M165,240 L210,242" android:fillColor="#00000000" android:strokeColor="#EBE7E0" android:strokeWidth="3" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M203.3,194.3 C202.3,196.1 201.3,197.7 200.3,199.4 C199.4,201.1 198.6,202.7 197.9,204.3 C197.1,206 196.5,207.6 195.8,209.4 C195.1,211.1 194.6,212.9 193.9,214.7 C193.2,216.5 192.6,218.5 191.5,220.3 C190.4,222.1 189.2,223.9 187.6,225.3 C185.9,226.7 183.9,228 181.7,228.8 C179.5,229.6 176.9,230 174.4,230.3 C172,230.6 169.4,230.5 167,230.5 C164.6,230.4 162.3,230.3 160,230.2 C157.7,230.1 155.5,230 153.3,229.9 C151.1,229.8 149,229.5 146.8,229.4 C144.6,229.4 142.9,228.5 140.2,229.6 C137.4,230.8 133.9,234.4 130.3,236.3 C126.6,238.1 120.4,242.2 118.3,240.9 C116.1,239.5 117.8,231.7 117.6,228.1 C117.3,224.6 117.6,221.7 116.6,219.7 C115.6,217.7 113.4,217.2 111.6,215.9 C109.9,214.7 107.9,213.7 106,212.4 C104,211.1 102,209.8 100.1,208.4 C98.2,206.9 96.2,205.3 94.6,203.5 C93.1,201.8 91.6,199.8 90.8,197.8 C90,195.8 89.6,193.6 89.7,191.5 C89.8,189.4 90.5,187.3 91.4,185.3 C92.3,183.3 93.8,181.5 95.1,179.7 C96.5,178 98.1,176.4 99.5,174.9 C100.9,173.3 102.4,171.9 103.7,170.4 C104.9,168.9 106.1,167.5 107.1,165.9 C108.2,164.2 109,162.6 109.9,160.7 C110.7,158.8 111.4,156.7 112.4,154.6 C113.3,152.5 114.3,150 115.8,148.1 C117.3,146.1 119.1,144 121.3,142.7 C123.6,141.4 126.4,140.6 129.2,140.4 C131.9,140.2 135.1,140.8 138,141.5 C140.8,142.2 143.7,143.5 146.2,144.6 C148.8,145.6 151.1,146.8 153.4,147.8 C155.7,148.8 157.7,149.6 159.8,150.3 C162,151 164,151.6 166.2,152.1 C168.4,152.5 170.6,152.8 173.1,153 C175.6,153.2 178.3,153.1 181.2,153.3 C184.1,153.5 187.4,153.6 190.3,154.2 C193.2,154.8 196.2,155.8 198.6,157.1 C201,158.4 203,160.3 204.7,162.2 C206.3,164.1 207.4,166.3 208.3,168.5 C209.2,170.7 209.7,173.1 209.8,175.4 C209.9,177.6 209.6,180 209.1,182.2 C208.5,184.4 207.5,186.6 206.5,188.6 C205.6,190.6 204.4,192.5 203.3,194.3 Z" android:fillColor="#E8E3DA" />
    <path android:pathData="M217.4,155.7 a5.7,5.7 0 1,0 11.4,0 a5.7,5.7 0 1,0 -11.4,0 Z" android:fillColor="#E8E3DA" />
    <path android:pathData="M239.1,165.1 a3.2,3.2 0 1,0 6.3,0 a3.2,3.2 0 1,0 -6.3,0 Z" android:fillColor="#E8E3DA" />
    <path android:pathData="M78.9,236.8 a2.8,2.8 0 1,0 5.6,0 a2.8,2.8 0 1,0 -5.6,0 Z" android:fillColor="#E8E3DA" />
    <path android:pathData="M98,204 C96,207.3 88.3,217.7 86,224 C83.7,230.3 84.3,239 84,242" android:fillColor="#00000000" android:strokeColor="#E8E3DA" android:strokeWidth="9" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M76.5,246 a7.5,7.5 0 1,0 15,0 a7.5,7.5 0 1,0 -15,0 Z" android:fillColor="#E8E3DA" />
    <path android:pathData="M202,206 C204,209 211.3,217.7 214,224 C216.7,230.3 217.3,240.7 218,244" android:fillColor="#00000000" android:strokeColor="#E8E3DA" android:strokeWidth="9" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M210.5,248 a7.5,7.5 0 1,0 15,0 a7.5,7.5 0 1,0 -15,0 Z" android:fillColor="#E8E3DA" />
    <path android:pathData="M121,181 Q126,187 131,181" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="3.6" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M136,181 Q141,187 146,181" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="3.6" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M130.4,198 a3.6,4.6 0 1,0 7.2,0 a3.6,4.6 0 1,0 -7.2,0 Z" android:fillColor="#121212" />
    <path android:pathData="M214,118 L227.2,118 L214,132.4 L227.2,132.4" android:fillColor="#00000000" android:strokeColor="#E8E3DA" android:strokeWidth="4.8" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M238,96.4 L247.2,96.4 L238,106.5 L247.2,106.5" android:fillColor="#00000000" android:strokeColor="#E8E3DA" android:strokeWidth="3.36" android:strokeLineCap="round" android:strokeLineJoin="round" />
</vector>
```
