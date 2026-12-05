package id.sinau.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.os.SystemClock
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import id.sinau.system.Alarms

/** Tur perkenalan bersama Blek: muncul sekali setelah login, bisa diputar lagi dari Pengaturan. */
object Tour {
    var visible by mutableStateOf(false)

    private fun prefs(ctx: Context) = ctx.getSharedPreferences("sinau_ui", Context.MODE_PRIVATE)

    fun checkFirst(ctx: Context) {
        if (!prefs(ctx).getBoolean("tour_done", false)) visible = true
    }

    fun replay() {
        visible = true
    }

    fun finish(ctx: Context) {
        prefs(ctx).edit().putBoolean("tour_done", true).apply()
        visible = false
    }
}

private class TourPage(val pose: Pose, val color: Color, val title: String, val body: String)

@Composable
fun TourDialog(onDone: () -> Unit) {
    val pages = listOf(
        TourPage(
            Pose.Senang, Tok.Pink, "Halo, aku Blek!",
            "Sinau merangkum ETHOL: jadwal, tugas, materi, dan presensi dalam satu tempat. Ketuk aku kapan saja untuk info singkat.",
        ),
        TourPage(
            Pose.Normal, Tok.Blue, "Beranda & to-do",
            "Kuliah berikutnya, tenggat tugas, dan to-do hari ini ada di Beranda. Pasang widget To-do supaya bisa dicentang dari layar utama.",
        ),
        TourPage(
            Pose.Mikir, Tok.Green, "Tanya AI",
            "Tanya isi materi, minta ringkasan, atau bagikan pengumuman grup WA ke Sinau. AI hanya mengusulkan; perubahan baru terjadi setelah kamu setujui.",
        ),
        TourPage(
            Pose.Alarm, Tok.Pink, "Presensi & alarm",
            "Sinau mengingatkan presensi, kuliah yang sedang berlangsung, dan tenggat. Tombol presensi tetap kamu yang tekan.",
        ),
    )
    val last = pages.size // halaman terakhir: izin
    var i by rememberSaveable { mutableStateOf(0) }

    Dialog(
        onDismissRequest = { if (i > 0) i -= 1 },
        properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = false),
    ) {
        Column(Modifier.fillMaxSize().background(Tok.Paper).padding(horizontal = 24.dp, vertical = 20.dp)) {
            Row(Modifier.fillMaxWidth().height(40.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("${i + 1}/${last + 1}", style = MaterialTheme.typography.labelLarge, color = Tok.Ink3)
                Spacer(Modifier.weight(1f))
                if (i < last) {
                    Text(
                        "Lewati", style = MaterialTheme.typography.labelLarge, color = Tok.Ink2,
                        modifier = Modifier.clip(RoundedCornerShape(12.dp)).clickable { i = last }.padding(8.dp),
                    )
                }
            }
            key(i) {
                // Blek hanya bergerak sekali saat halaman berganti.
                CompositionLocalProvider(LocalScreenStart provides remember { SystemClock.uptimeMillis() }) {
                    Column(
                        Modifier.weight(1f).fillMaxWidth(),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        if (i < last) {
                            val p = pages[i]
                            Box(Modifier.size(200.dp).clip(CircleShape).background(p.color), contentAlignment = Alignment.Center) {
                                Blek(p.pose, 150.dp, on = p.color)
                            }
                            Spacer(Modifier.height(28.dp))
                            Text(p.title, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
                            Spacer(Modifier.height(10.dp))
                            Text(
                                p.body, style = MaterialTheme.typography.bodyLarge, color = Tok.Ink2,
                                textAlign = TextAlign.Center,
                            )
                        } else {
                            PermissionChecklist()
                        }
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalArrangement = Arrangement.Center) {
                repeat(last + 1) { k ->
                    Box(
                        Modifier.padding(horizontal = 4.dp).size(if (k == i) 22.dp else 8.dp, 8.dp)
                            .clip(CircleShape).background(if (k == i) Tok.Ink else Tok.Line),
                    )
                }
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                if (i > 0) PillButton("Kembali", onClick = { i -= 1 }, container = Tok.Card, content = Tok.Ink)
                Spacer(Modifier.weight(1f))
                PillButton(if (i == last) "Mulai" else "Lanjut", large = true, onClick = { if (i == last) onDone() else i += 1 })
            }
        }
    }
}

private class Perm(val title: String, val desc: String, val ok: Boolean, val ask: () -> Unit)

private fun notifOk(ctx: Context) = Build.VERSION.SDK_INT < 33 ||
    ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

private fun batteryOk(ctx: Context) =
    ctx.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(ctx.packageName)

@Composable
private fun PermissionChecklist() {
    val ctx = LocalContext.current
    var tick by remember { mutableStateOf(0) }
    val notif = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { tick += 1 }
    LifecycleResumeEffect(Unit) {
        tick += 1
        onPauseOrDispose { }
    }
    fun open(intent: Intent) {
        runCatching { ctx.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }
    val items = remember(tick) {
        listOf(
            Perm("Notifikasi", "Pengingat presensi, tenggat, dan kuliah berlangsung.", notifOk(ctx)) {
                if (Build.VERSION.SDK_INT >= 33) notif.launch(Manifest.permission.POST_NOTIFICATIONS)
            },
            Perm("Alarm tepat waktu", "Supaya alarm berbunyi pas walau HP tidur.", Alarms.canExact(ctx)) {
                open(Alarms.exactSettingsIntent(ctx))
            },
            Perm("Alarm layar penuh", "Alarm muncul di layar kunci seperti jam alarm.", Alarms.canFullScreen(ctx)) {
                open(Alarms.fullScreenSettingsIntent(ctx))
            },
            Perm("Baterai tanpa batasan", "ColorOS sering menghentikan app di latar.", batteryOk(ctx)) {
                open(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${ctx.packageName}")))
            },
        )
    }
    val allOk = items.all { it.ok }
    Blek(if (allOk) Pose.Hadir else Pose.Normal, 110.dp)
    Spacer(Modifier.height(16.dp))
    Text("Satu langkah lagi", style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
    Spacer(Modifier.height(6.dp))
    Text(
        if (allOk) "Semua izin sudah siap." else "Izinkan ini supaya pengingat tidak terlewat. Bisa juga nanti.",
        style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2, textAlign = TextAlign.Center,
    )
    Spacer(Modifier.height(16.dp))
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items.forEach { p ->
            FlatCard(padding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(p.title, style = MaterialTheme.typography.titleSmall)
                        Text(p.desc, style = MaterialTheme.typography.bodySmall, color = Tok.Ink2)
                    }
                    Spacer(Modifier.width(10.dp))
                    if (p.ok) {
                        Box(Modifier.size(34.dp).clip(CircleShape).background(Tok.Green), contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.Check, contentDescription = "Sudah diizinkan", tint = Tok.Ink, modifier = Modifier.size(20.dp))
                        }
                    } else {
                        PillButton("Izinkan", onClick = p.ask)
                    }
                }
            }
        }
    }
}
