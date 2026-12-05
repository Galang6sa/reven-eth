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
    var fallback by remember(saved) { mutableStateOf(saved.fallbackModel) }
    var saver by remember(saved) { mutableStateOf(saved.saver) }
    var models by remember { mutableStateOf<List<String>>(emptyList()) }
    var status by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val draft = AiConfig(provider.name, baseUrl.trim(), model.trim(), key.trim(), fallback.trim(), saver)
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
                            fallback = ""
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
                Spacer(Modifier.height(12.dp))
                Field("Model cadangan (opsional)", fallback) { fallback = it }
                Text(
                    "Dipakai otomatis kalau model utama sibuk atau kena batas pemakaian.",
                    style = MaterialTheme.typography.labelMedium, color = Tok.Ink3, modifier = Modifier.padding(top = 4.dp),
                )
                if (models.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        models.filter { it != model }.forEach { m -> ChoiceChip(m, m == fallback, Tok.Green) { fallback = if (fallback == m) "" else m } }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Hemat kuota", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Jawaban lebih singkat, riwayat chat lebih cepat diringkas, hasil alat dipotong, tanpa judul chat dari AI.",
                            style = MaterialTheme.typography.bodySmall, color = Tok.Ink2,
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Switch(
                        checked = saver, onCheckedChange = { saver = it },
                        colors = SwitchDefaults.colors(checkedThumbColor = Tok.OnInk, checkedTrackColor = Tok.Ink),
                    )
                }
                val (req, tok) = remember(status) { id.sinau.ai.AiUsage.today(ctx) }
                Text(
                    "Hari ini: $req permintaan" + if (tok > 0) " · ±${"%,d".format(tok).replace(',', '.')} token" else "",
                    style = MaterialTheme.typography.labelMedium, color = Tok.Ink3, modifier = Modifier.padding(top = 8.dp),
                )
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
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PillButton("Memori Blek", container = Tok.Surface, content = Tok.Ink, onClick = { nav.memory() })
                PillButton("Riwayat aksi AI", container = Tok.Surface, content = Tok.Ink, onClick = { nav.aiLog() })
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
                    "Tekan lama layar utama → Widget → Sinau. Ada widget kuliah berikutnya (presensi & deadline terdekat) dan widget To-do yang bisa dicentang langsung.",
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

        item { AppIconCard() }
        item {
            val auto by vm.autoNote.collectAsStateWithLifecycle()
            FlatCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Catatan otomatis", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Saat kuliah mulai, Sinau membuat draf catatan (pertemuan ke-, jam, ruang, materi terbaru).",
                            style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2,
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Switch(
                        checked = auto, onCheckedChange = { vm.setAutoNote(it) },
                        colors = SwitchDefaults.colors(checkedThumbColor = Tok.OnInk, checkedTrackColor = Tok.Ink),
                    )
                }
            }
        }
        item {
            FlatCard(color = Tok.Pink, onClick = { nav.wrapped() }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Rekap semester", style = MaterialTheme.typography.titleMedium)
                        Text("Kehadiran, tugas, matkul paling rajin, dan belajar, dalam kartu yang bisa dibagikan.",
                            style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2)
                    }
                    Blek(Pose.Senang, 72.dp)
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
                            Blek(if (sel) Pose.Senang else Pose.Normal, 56.dp, on = Tok.Card, tint = c, animate = sel, tappable = false)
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

        item { SectionTitle("Rutinitas & libur") }
        item { RoutineCard(vm) }
        item { HolidayCard(vm) }

        item { SectionTitle("Cadangan") }
        item {
            FlatCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Catatan, chat AI, to-do & kartu belajar", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Simpan ke satu file JSON (mis. ke Drive), lalu pulihkan di HP baru. Info dosen & perubahan jadwal ikut tersimpan. Data ETHOL tidak perlu dicadangkan.",
                            style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2,
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Blek(Pose.Normal, 68.dp)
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

        item { AutoBackupCard() }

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

        item { SectionTitle("Bantuan") }
        item { TourCard() }

        item { AccessCard(vm, nav) }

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
                "Sinau v1.4.1 · bukan aplikasi resmi PENS", style = MaterialTheme.typography.labelMedium,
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
