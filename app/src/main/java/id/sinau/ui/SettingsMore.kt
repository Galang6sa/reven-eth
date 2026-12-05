package id.sinau.ui

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.provider.DocumentsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import id.sinau.R
import id.sinau.WIB
import id.sinau.data.Holidays
import id.sinau.system.AutoBackup
import id.sinau.system.Routine
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZonedDateTime

// =====================================================================
// Ikon app alternatif (activity-alias di manifest)
// =====================================================================

object AppIcon {
    enum class Choice(val alias: String, val label: String, val bg: Int, val fg: Int) {
        Pink("IconPink", "Pink", R.color.ic_bg, R.drawable.ic_launcher_fg),
        Biru("IconBiru", "Biru", R.color.ic_bg_biru, R.drawable.ic_launcher_fg),
        Hijau("IconHijau", "Hijau", R.color.ic_bg_hijau, R.drawable.ic_launcher_fg),
        Hitam("IconHitam", "Hitam", R.color.ic_bg_hitam, R.drawable.ic_launcher_fg_terang),
    }

    private fun cn(ctx: Context, c: Choice) = ComponentName(ctx.packageName, "id.sinau.${c.alias}")

    fun current(ctx: Context): Choice {
        val pm = ctx.packageManager
        return Choice.entries.firstOrNull { c ->
            val st = runCatching { pm.getComponentEnabledSetting(cn(ctx, c)) }.getOrDefault(PackageManager.COMPONENT_ENABLED_STATE_DEFAULT)
            st == PackageManager.COMPONENT_ENABLED_STATE_ENABLED ||
                (st == PackageManager.COMPONENT_ENABLED_STATE_DEFAULT && c == Choice.Pink)
        } ?: Choice.Pink
    }

    /** Aktifkan ikon pilihan dulu, baru matikan yang lain, supaya selalu ada satu ikon di laci app. */
    fun set(ctx: Context, choice: Choice) {
        val pm = ctx.packageManager
        runCatching {
            pm.setComponentEnabledSetting(cn(ctx, choice), PackageManager.COMPONENT_ENABLED_STATE_ENABLED, PackageManager.DONT_KILL_APP)
            Choice.entries.filter { it != choice }.forEach {
                pm.setComponentEnabledSetting(cn(ctx, it), PackageManager.COMPONENT_ENABLED_STATE_DISABLED, PackageManager.DONT_KILL_APP)
            }
        }
    }
}

@Composable
fun AppIconCard() {
    val ctx = LocalContext.current
    var cur by remember { mutableStateOf(AppIcon.current(ctx)) }
    FlatCard {
        Text("Ikon app", style = MaterialTheme.typography.titleMedium)
        Text(
            "Ikon di layar utama bisa hilang sebentar setelah diganti. Kalau begitu, tambahkan lagi dari laci aplikasi.",
            style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2,
        )
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AppIcon.Choice.entries.forEach { c ->
                val sel = cur == c
                Column(
                    Modifier.weight(1f).clip(RoundedCornerShape(20.dp)).background(Tok.Card)
                        .then(if (sel) Modifier.border(2.dp, Tok.Ink, RoundedCornerShape(20.dp)) else Modifier)
                        .clickable {
                            if (!sel) {
                                AppIcon.set(ctx, c)
                                cur = c
                            }
                        }
                        .padding(vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(Modifier.size(52.dp).clip(CircleShape).background(colorResource(c.bg))) {
                        Image(painterResource(c.fg), contentDescription = null, modifier = Modifier.fillMaxSize())
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(c.label, style = MaterialTheme.typography.labelLarge, color = if (sel) Tok.Ink else Tok.Ink3)
                }
            }
        }
    }
}

// =====================================================================
// Rutinitas: kuliah berlangsung, saran jam tidur, checklist berangkat
// =====================================================================

@Composable
private fun ToggleRow(title: String, desc: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(desc, style = MaterialTheme.typography.bodySmall, color = Tok.Ink2)
        }
        Spacer(Modifier.width(10.dp))
        Switch(
            checked = checked, onCheckedChange = onChange,
            colors = SwitchDefaults.colors(checkedThumbColor = Tok.OnInk, checkedTrackColor = Tok.Ink),
        )
    }
}

@Composable
private fun StepRow(label: String, value: String, onMinus: () -> Unit, onPlus: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Box(
            Modifier.size(34.dp).clip(CircleShape).background(Tok.Card).clickable(onClick = onMinus),
            contentAlignment = Alignment.Center,
        ) { Icon(Icons.Rounded.Remove, contentDescription = "Kurangi $label", tint = Tok.Ink, modifier = Modifier.size(18.dp)) }
        Text(
            value, style = MaterialTheme.typography.titleSmall,
            modifier = Modifier.widthIn(min = 76.dp).padding(horizontal = 6.dp),
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
        Box(
            Modifier.size(34.dp).clip(CircleShape).background(Tok.Card).clickable(onClick = onPlus),
            contentAlignment = Alignment.Center,
        ) { Icon(Icons.Rounded.Add, contentDescription = "Tambah $label", tint = Tok.Ink, modifier = Modifier.size(18.dp)) }
    }
}

private fun durText(min: Int): String = when {
    min < 60 -> "$min mnt"
    min % 60 == 0 -> "${min / 60} jam"
    else -> "${min / 60} j ${min % 60} m"
}

@Composable
fun RoutineCard(vm: AppViewModel) {
    val ctx = LocalContext.current
    var p by remember { mutableStateOf(Routine.load(ctx)) }
    fun update(n: Routine.Prefs) {
        p = n
        Routine.save(ctx, n)
        vm.refreshAlarms()
    }
    FlatCard {
        Text("Rutinitas harian", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(12.dp))
        ToggleRow(
            "Kuliah berlangsung", "Notifikasi hitung mundur sampai kuliah selesai, dengan tombol Presensi & Catatan.",
            p.live,
        ) { update(p.copy(live = it)) }
        Spacer(Modifier.height(12.dp))
        ToggleRow(
            "Checklist sebelum berangkat", "15 menit sebelum berangkat: barang yang perlu dibawa (atur di info dosen tiap matkul).",
            p.checklist,
        ) { update(p.copy(checklist = it)) }
        Spacer(Modifier.height(12.dp))
        ToggleRow(
            "Saran jam tidur", "Malam sebelum kuliah pagi, Sinau menyarankan jam tidur dan bisa memasang alarm bangun.",
            p.bedtime,
        ) { update(p.copy(bedtime = it)) }
        Spacer(Modifier.height(14.dp))
        StepRow("Perjalanan", durText(p.travelMin),
            { update(p.copy(travelMin = (p.travelMin - 5).coerceAtLeast(0))) },
            { update(p.copy(travelMin = (p.travelMin + 5).coerceAtMost(240))) })
        Spacer(Modifier.height(8.dp))
        StepRow("Siap-siap", durText(p.prepMin),
            { update(p.copy(prepMin = (p.prepMin - 5).coerceAtLeast(0))) },
            { update(p.copy(prepMin = (p.prepMin + 5).coerceAtMost(180))) })
        Spacer(Modifier.height(8.dp))
        StepRow("Lama tidur", durText(p.sleepMin),
            { update(p.copy(sleepMin = (p.sleepMin - 30).coerceAtLeast(240))) },
            { update(p.copy(sleepMin = (p.sleepMin + 30).coerceAtMost(600))) })
        Spacer(Modifier.height(10.dp))
        val wake = LocalTime.of(7, 0).minusMinutes((p.travelMin + p.prepMin).toLong())
        val bed = wake.minusMinutes(p.sleepMin.toLong())
        Text(
            "Contoh: kuliah 07.00 → berangkat ${LocalTime.of(7, 0).minusMinutes(p.travelMin.toLong()).format(hm)}, " +
                "bangun ${wake.format(hm)}, tidur ${bed.format(hm)}.",
            style = MaterialTheme.typography.labelMedium, color = Tok.Ink3,
        )
    }
}

@Composable
fun HolidayCard(vm: AppViewModel) {
    val ctx = LocalContext.current
    var on by remember { mutableStateOf(Holidays.enabled) }
    var cuti by remember { mutableStateOf(Holidays.includeCuti) }
    fun apply(o: Boolean, c: Boolean) {
        on = o
        cuti = c
        Holidays.set(ctx, o, c)
        vm.refreshAlarms()
    }
    FlatCard {
        ToggleRow(
            "Libur nasional otomatis", "Pada tanggal merah, jadwal kuliah tetap ditiadakan (alarm & pengingat ikut libur). Kuliah pengganti tetap muncul.",
            on,
        ) { apply(it, cuti) }
        if (on) {
            Spacer(Modifier.height(12.dp))
            ToggleRow("Cuti bersama juga libur", "Kampus tidak selalu ikut cuti bersama, jadi defaultnya mati.", cuti) { apply(on, it) }
        }
        val next = remember { Holidays.upcoming(LocalDate.now(WIB)) }
        if (next.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            Text("Berikutnya", style = MaterialTheme.typography.labelLarge, color = Tok.Ink3)
            next.forEach { (date, name) ->
                Text("${dayName(date, short = true)}, ${dateLabel(date)} · $name", style = MaterialTheme.typography.bodySmall, color = Tok.Ink2)
            }
        }
    }
}

// =====================================================================
// Cadangan otomatis mingguan
// =====================================================================

@Composable
fun AutoBackupCard() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var tick by remember { mutableStateOf(0) }
    var busy by remember { mutableStateOf(false) }
    var msg by remember { mutableStateOf<String?>(null) }
    val folder = remember(tick) { AutoBackup.folder(ctx) }
    val last = remember(tick) { AutoBackup.last(ctx) }
    val err = remember(tick) { AutoBackup.lastError(ctx) }
    fun backupNow() {
        if (busy) return
        busy = true
        scope.launch {
            msg = AutoBackup.runNow(ctx).fold({ "Tersimpan: $it" }, { "Gagal: ${it.message}" })
            busy = false
            tick += 1
        }
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            AutoBackup.setFolder(ctx, uri)
            tick += 1
            backupNow()
        }
    }
    FlatCard {
        Text("Cadangan otomatis mingguan", style = MaterialTheme.typography.titleMedium)
        if (folder == null) {
            Text(
                "Pilih folder sekali, lalu Sinau menyimpan cadangan tiap minggu (4 terbaru disimpan). Pilih folder Google Drive di pemilih file supaya aman di cloud.",
                style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2,
            )
            Spacer(Modifier.height(12.dp))
            PillButton("Pilih folder", onClick = { picker.launch(null) })
        } else {
            val name = runCatching { DocumentsContract.getTreeDocumentId(folder) }.getOrNull()
                ?.substringAfter(':')?.takeIf { it.isNotBlank() && it.length < 60 && !it.contains('=') }
                ?: "folder pilihanmu"
            Text("Aktif · disimpan ke $name", style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2)
            Text(
                if (last == 0L) "Belum ada cadangan." else "Terakhir: ${agoText(last, ZonedDateTime.now(WIB))}",
                style = MaterialTheme.typography.bodySmall, color = Tok.Ink3,
            )
            if (err != null && msg == null) Text("Gagal terakhir: $err", style = MaterialTheme.typography.bodySmall, color = Tok.PinkInk)
            msg?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = Tok.Ink2) }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PillButton(if (busy) "Menyimpan…" else "Cadangkan sekarang", onClick = { backupNow() })
                PillButton("Matikan", container = Tok.Card, content = Tok.Ink, onClick = {
                    AutoBackup.turnOff(ctx)
                    msg = null
                    tick += 1
                })
            }
        }
    }
}

// =====================================================================
// Tur perkenalan
// =====================================================================

@Composable
fun TourCard() {
    FlatCard(onClick = { Tour.replay() }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Tur perkenalan", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Putar lagi tur singkat bersama Blek dan cek izin penting (notifikasi, alarm, baterai).",
                    style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2,
                )
            }
            Spacer(Modifier.width(8.dp))
            Blek(Pose.Senang, 64.dp, tappable = false)
        }
    }
}
