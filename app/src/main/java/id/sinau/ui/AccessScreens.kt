package id.sinau.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.sinau.system.DeviceRow
import id.sinau.system.Online
import id.sinau.system.Updates
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.OffsetDateTime
import java.time.ZonedDateTime

@Composable
private fun Box1(
    value: String,
    onChange: (String) -> Unit,
    placeholder: String,
    secret: Boolean = false,
) {
    BasicTextField(
        value = value, onValueChange = onChange, singleLine = true,
        textStyle = MaterialTheme.typography.bodyLarge.copy(color = Tok.Ink),
        cursorBrush = SolidColor(Tok.Ink),
        visualTransformation = if (secret) PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None,
        keyboardOptions = KeyboardOptions(keyboardType = if (secret) KeyboardType.Password else KeyboardType.Text),
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Tok.Surface).padding(16.dp),
        decorationBox = { inner ->
            Box {
                if (value.isEmpty()) Text(placeholder, style = MaterialTheme.typography.bodyLarge, color = Tok.Ink3)
                inner()
            }
        },
    )
}

private fun codeOf(id: String) = id.replace("-", "").take(8).uppercase().let { "${it.take(4)}-${it.drop(4)}" }

// =====================================================================
// Gerbang izin (HP yang belum disetujui pemilik)
// =====================================================================

@Composable
fun GateScreen(g: Online.Gate.Locked) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var name by rememberSaveable { mutableStateOf(Online.savedName(ctx)) }
    var busy by remember { mutableStateOf(false) }
    var owner by remember { mutableStateOf(false) }
    val code = remember { codeOf(Online.deviceId(ctx)) }

    // Sambil menunggu, cek berkala; layar terbuka sendiri begitu disetujui.
    LaunchedEffect(g.status) {
        if (g.status == "menunggu" || g.status == "kedaluwarsa") {
            while (true) {
                Online.refresh(ctx)
                delay(20_000)
            }
        }
    }
    if (owner) OwnerLoginDialog(onDismiss = { owner = false }, onDone = { owner = false })

    val (pose, title, body) = when (g.status) {
        "menunggu" -> Triple(
            Pose.Tidur, "Menunggu persetujuan",
            "Permintaan sudah terkirim ke pemilik. Halaman ini terbuka sendiri setelah HP ini disetujui.",
        )
        "ditolak" -> Triple(Pose.Panik, "Permintaan ditolak", "Pemilik belum mengizinkan HP ini. Hubungi pemilik kalau ini keliru.")
        "dicabut" -> Triple(Pose.Panik, "Akses HP ini dicabut", "Pemilik mencabut izin HP ini. Hubungi pemilik kalau ini keliru.")
        "kedaluwarsa" -> Triple(
            Pose.Mikir, "Perlu cek izin lagi",
            "Sudah lebih dari 14 hari HP ini tidak mengecek izin. Sambungkan internet, lalu cek lagi.",
        )
        else -> Triple(
            Pose.Normal, "Minta izin pemilik",
            "Sinau dibagikan terbatas. Tulis namamu supaya pemilik mengenali HP ini, lalu kirim permintaan.",
        )
    }

    Column(
        Modifier.fillMaxSize().background(Tok.Paper).statusBarsPadding().navigationBarsPadding().imePadding()
            .verticalScroll(rememberScrollState()).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(32.dp))
        Blek(pose, 132.dp)
        Spacer(Modifier.height(20.dp))
        Text(title, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        Text(body, style = MaterialTheme.typography.bodyLarge, color = Tok.Ink2, textAlign = TextAlign.Center)
        if (g.note.isNotBlank() && g.status in setOf("ditolak", "dicabut")) {
            Spacer(Modifier.height(10.dp))
            Text("Catatan pemilik: ${g.note}", style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
        }
        Spacer(Modifier.height(20.dp))
        FlatCard {
            Text("Kode HP", style = MaterialTheme.typography.labelLarge, color = Tok.Ink3)
            Text(code, style = MaterialTheme.typography.headlineSmall)
            Text(Online.deviceModel(), style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2)
            Spacer(Modifier.height(6.dp))
            Text("Sebutkan kode ini ke pemilik supaya mudah dicari.", style = MaterialTheme.typography.labelMedium, color = Tok.Ink3)
        }
        Spacer(Modifier.height(16.dp))
        if (g.status == "baru") {
            Box1(name, { name = it.take(60) }, "Nama kamu, mis. Rina 1 D4 IT A")
            Spacer(Modifier.height(12.dp))
            PillButton(
                if (busy) "Mengirim…" else "Kirim permintaan", large = true, modifier = Modifier.fillMaxWidth(),
                onClick = {
                    if (!busy && name.isNotBlank()) scope.launch {
                        busy = true
                        Online.refresh(ctx, name)
                        busy = false
                    }
                },
            )
        } else {
            PillButton(
                if (busy) "Mengecek…" else "Cek lagi", icon = Icons.Rounded.Refresh, large = true, modifier = Modifier.fillMaxWidth(),
                onClick = {
                    if (!busy) scope.launch {
                        busy = true
                        Online.refresh(ctx)
                        busy = false
                    }
                },
            )
        }
        g.error?.let {
            Spacer(Modifier.height(10.dp))
            Text(it, style = MaterialTheme.typography.bodyMedium, color = Tok.PinkInk, textAlign = TextAlign.Center)
        }
        Spacer(Modifier.height(24.dp))
        Text(
            "Aku pemilik app ini", style = MaterialTheme.typography.labelLarge, color = Tok.Ink2,
            modifier = Modifier.clip(RoundedCornerShape(12.dp)).clickable { owner = true }.padding(10.dp),
        )
    }
}

@Composable
fun OwnerLoginDialog(onDismiss: () -> Unit, onDone: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var pass by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var err by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Tok.Paper,
        title = { Text("Masuk sebagai pemilik", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Pakai sandi pemilik yang kamu tulis di SQL Supabase.", style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2)
                Box1(pass, { pass = it }, "Sandi pemilik", secret = true)
                err?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = Tok.PinkInk) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (!busy && pass.isNotBlank()) {
                    busy = true
                    scope.launch {
                        val res = Online.ownerLogin(ctx, pass)
                        if (res.isSuccess) onDone() else err = res.exceptionOrNull()?.message ?: "Gagal"
                        busy = false
                    }
                }
            }) { Text(if (busy) "Mengecek…" else "Masuk", color = Tok.Ink) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal", color = Tok.Ink2) } },
    )
}

// =====================================================================
// Menu Pemilik: kelola izin HP
// =====================================================================

private fun isoMs(s: String?): Long? = s?.let { runCatching { OffsetDateTime.parse(it).toInstant().toEpochMilli() }.getOrNull() }

@Composable
fun OwnerScreen(vm: AppViewModel, nav: Nav) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val now by vm.now.collectAsStateWithLifecycle()
    var list by remember { mutableStateOf<List<DeviceRow>?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf<Pair<DeviceRow, String>?>(null) }
    var leave by remember { mutableStateOf(false) }
    val me = remember { Online.deviceId(ctx) }

    fun load() {
        scope.launch {
            busy = true
            runCatching { Online.devices(ctx) }.onSuccess {
                list = it
                error = null
            }.onFailure { error = it.message }
            busy = false
        }
    }
    fun act(d: DeviceRow, status: String) {
        scope.launch {
            runCatching { Online.setStatus(ctx, d.id, status) }
                .onSuccess {
                    vm.message.value = when (status) {
                        "disetujui" -> "${d.name.ifBlank { d.model }} disetujui."
                        "ditolak" -> "Permintaan ditolak."
                        "dicabut" -> "Izin dicabut."
                        else -> "Dihapus."
                    }
                }
                .onFailure { vm.message.value = it.message }
            load()
        }
    }
    LaunchedEffect(Unit) { load() }

    confirm?.let { (d, status) ->
        AlertDialog(
            onDismissRequest = { confirm = null },
            containerColor = Tok.Paper,
            title = {
                Text(
                    when (status) {
                        "ditolak" -> "Tolak HP ini?"
                        "dicabut" -> "Cabut izin HP ini?"
                        else -> "Hapus dari daftar?"
                    },
                    style = MaterialTheme.typography.titleLarge,
                )
            },
            text = {
                Text(
                    "${d.name.ifBlank { "Tanpa nama" }} · ${d.model} · ${codeOf(d.id)}\n\n" + when (status) {
                        "dicabut" -> "App di HP itu terkunci saat berikutnya terhubung internet."
                        "hapus" -> "Kalau HP itu meminta lagi, ia muncul sebagai permintaan baru."
                        else -> "HP itu tidak bisa memakai Sinau."
                    },
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    act(d, status)
                    confirm = null
                }) { Text("Ya", color = Tok.Ink) }
            },
            dismissButton = { TextButton(onClick = { confirm = null }) { Text("Batal", color = Tok.Ink2) } },
        )
    }
    if (leave) {
        AlertDialog(
            onDismissRequest = { leave = false },
            containerColor = Tok.Paper,
            title = { Text("Keluar dari mode pemilik?", style = MaterialTheme.typography.titleLarge) },
            text = { Text("Sandi pemilik dihapus dari HP ini. HP ini tetap bisa memakai Sinau selama izinnya masih disetujui.") },
            confirmButton = {
                TextButton(onClick = {
                    leave = false
                    Online.ownerLogout(ctx)
                    nav.pop()
                }) { Text("Keluar", color = Tok.Ink) }
            },
            dismissButton = { TextButton(onClick = { leave = false }) { Text("Batal", color = Tok.Ink2) } },
        )
    }

    val all = list.orEmpty()
    val pending = all.filter { it.status == "menunggu" }
    val approved = all.filter { it.status == "disetujui" }
    val blocked = all.filter { it.status == "ditolak" || it.status == "dicabut" }

    LazyColumn(
        modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircleIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Kembali", nav.pop)
                Spacer(Modifier.weight(1f))
                CircleIconButton(Icons.Rounded.Refresh, "Muat ulang", { load() })
            }
        }
        item { ScreenTitle("Pemilik", "Izin HP lain memakai Sinau · gratis") }
        error?.let { e -> item { MascotNote(e, Pose.Panik, Tok.PinkSoft) } }
        if (list == null && busy) item { Text("Memuat…", style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2) }
        if (list != null && all.isEmpty()) item { MascotNote("Belum ada HP yang meminta izin.", Pose.Tidur) }

        if (pending.isNotEmpty()) {
            item { SectionTitle("Menunggu", pending.size.toString()) }
            items(pending, key = { it.id }) { d ->
                DeviceCard(d, me, now) {
                    PillButton("Setujui", onClick = { act(d, "disetujui") })
                    PillButton("Tolak", container = Tok.Card, content = Tok.Ink, onClick = { confirm = d to "ditolak" })
                }
            }
        }
        if (approved.isNotEmpty()) {
            item { SectionTitle("Disetujui", approved.size.toString()) }
            items(approved, key = { it.id }) { d ->
                DeviceCard(d, me, now) {
                    if (d.id != me) PillButton("Cabut izin", container = Tok.Card, content = Tok.Ink, onClick = { confirm = d to "dicabut" })
                }
            }
        }
        if (blocked.isNotEmpty()) {
            item { SectionTitle("Ditolak & dicabut", blocked.size.toString()) }
            items(blocked, key = { it.id }) { d ->
                DeviceCard(d, me, now) {
                    PillButton("Izinkan", onClick = { act(d, "disetujui") })
                    PillButton("Hapus", container = Tok.Card, content = Tok.Ink, onClick = { confirm = d to "hapus" })
                }
            }
        }
        item {
            Spacer(Modifier.height(8.dp))
            Text(
                "HP yang sudah disetujui tetap bisa dipakai tanpa internet sampai 14 hari sejak cek izin terakhir.",
                style = MaterialTheme.typography.labelMedium, color = Tok.Ink3,
            )
        }
        item { PillButton("Keluar dari mode pemilik", container = Tok.Surface, content = Tok.Ink, onClick = { leave = true }) }
    }
}

@Composable
private fun DeviceCard(d: DeviceRow, me: String, now: ZonedDateTime, actions: @Composable RowScope.() -> Unit) {
    FlatCard(padding = PaddingValues(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(d.name.ifBlank { "Tanpa nama" }, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            if (d.id == me) Tag("HP ini", Tok.Green, Tok.Ink)
        }
        Text(
            listOf(d.model, codeOf(d.id), d.version).filter { it.isNotBlank() }.joinToString(" · "),
            style = MaterialTheme.typography.bodySmall, color = Tok.Ink2,
        )
        val last = isoMs(d.lastSeen)
        Text(
            listOfNotNull(
                isoMs(d.created)?.let { "minta ${agoText(it, now)}" },
                last?.let { "aktif ${agoText(it, now)}" },
            ).joinToString(" · "),
            style = MaterialTheme.typography.labelMedium, color = Tok.Ink3,
        )
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), content = actions)
    }
}

// =====================================================================
// Pemberitahuan versi baru
// =====================================================================

/** Kartu "versi baru tersedia" (Beranda). Tidak tampil bila tidak ada update. */
@Composable
fun UpdateBanner() {
    val ctx = LocalContext.current
    val latest by Updates.latest.collectAsStateWithLifecycle()
    val skipped by Updates.skipped.collectAsStateWithLifecycle()
    val r = Updates.available(latest, skipped) ?: return
    FlatCard(color = Tok.Green) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Versi baru tersedia", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Build ${r.number} (kamu memakai build ${id.sinau.BuildConfig.BUILD_NUMBER}). Unduh APK-nya lalu pasang di atas yang lama; data tetap aman.",
                    style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2,
                )
            }
            Spacer(Modifier.width(8.dp))
            Blek(Pose.Senang, 64.dp)
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PillButton("Unduh", icon = Icons.Rounded.Download, onClick = { openUrl(ctx, r.apk ?: r.page) })
            PillButton("Nanti", container = Tok.Card, content = Tok.Ink, onClick = { Updates.dismiss(ctx, r) })
        }
    }
}

/** Kartu Pengaturan: status izin HP ini, mode pemilik, dan versi app. */
@Composable
fun AccessCard(vm: AppViewModel, nav: Nav) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var login by remember { mutableStateOf(false) }
    var isOwner by remember { mutableStateOf(Online.isOwner(ctx)) }
    var checking by remember { mutableStateOf(false) }
    val latest by Updates.latest.collectAsStateWithLifecycle()
    if (login) OwnerLoginDialog(onDismiss = { login = false }, onDone = {
        login = false
        isOwner = true
    })
    FlatCard {
        Text("Akses & versi", style = MaterialTheme.typography.titleMedium)
        Text(
            if (Online.enabled) {
                "Kode HP ini ${codeOf(Online.deviceId(ctx))} · " + if (isOwner) "pemilik" else "disetujui pemilik"
            } else {
                "Persetujuan HP lain belum aktif. Isi sinau-online.properties di GitHub (lihat supabase/sinau-online.sql) untuk mengaktifkan."
            },
            style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2,
        )
        val build = id.sinau.BuildConfig.BUILD_NUMBER
        val newest = latest?.number
        Text(
            "Versi ${runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }.getOrNull() ?: "?"}" +
                (if (build > 0) " · build $build" else " · build lokal") +
                (if (newest != null && build in 1 until newest) " · build $newest tersedia" else ""),
            style = MaterialTheme.typography.labelMedium, color = Tok.Ink3, modifier = Modifier.padding(top = 4.dp),
        )
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (Online.enabled) {
                if (isOwner) PillButton("Kelola izin HP", onClick = { nav.owner() })
                else PillButton("Aku pemilik", container = Tok.Card, content = Tok.Ink, onClick = { login = true })
            }
            PillButton(if (checking) "Mengecek…" else "Cek update", container = Tok.Card, content = Tok.Ink, onClick = {
                if (!checking) scope.launch {
                    checking = true
                    Updates.check(ctx, force = true)
                    checking = false
                    val r = Updates.latest.value
                    vm.message.value = when {
                        r == null -> "Belum bisa mengecek rilis. Coba lagi nanti."
                        build <= 0 -> "Build lokal; rilis terbaru build ${r.number}."
                        r.number > build -> "Build ${r.number} tersedia. Lihat kartu di Beranda."
                        else -> "Sudah versi terbaru."
                    }
                }
            })
        }
    }
}
