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
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Edit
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.sinau.data.PresensiStatus
import id.sinau.data.Session
import id.sinau.data.Task
import java.time.ZonedDateTime

private const val HOUR = 3_600_000L
private const val DAY = 24 * HOUR

@Composable
fun HomeScreen(vm: AppViewModel, nav: Nav, onTab: (Tab) -> Unit) {
    val ctx = LocalContext.current
    val d by vm.data.collectAsStateWithLifecycle()
    val now by vm.now.collectAsStateWithLifecycle()
    val syncing by vm.syncing.collectAsStateWithLifecycle()
    val lastSync by vm.lastSync.collectAsStateWithLifecycle()
    val presensi by vm.presensi.collectAsStateWithLifecycle()
    val notifs by vm.notifs.collectAsStateWithLifecycle()
    val materi by vm.materi.collectAsStateWithLifecycle()
    val nowMs = now.toInstant().toEpochMilli()

    val current = remember(d, now) {
        classesOn(now.toLocalDate(), d.slots, d.byId)
            .firstOrNull { !now.isBefore(it.start.minusMinutes(5)) && now.isBefore(it.end) }
    }
    val next = remember(d, now) { nextClass(d.slots, d.byId, now).first }
    val dueSoon = remember(d, now) {
        d.tasks.filter { it.submittedAt == null && (it.deadline ?: 0L) in (nowMs + 1)..(nowMs + 3 * DAY) }
            .sortedBy { it.deadline }
    }
    val missed = remember(d, now) {
        d.sessions.filter { !it.attended && it.time in (nowMs - 7 * DAY)..(nowMs - 2 * HOUR) }
            .sortedByDescending { it.time }
    }
    val unread = notifs.count { it.unread }
    val newMateri = remember(materi) { latestMateri(materi, 3) }
    val exams = remember(d, now) { d.exams.filter { (it.end ?: it.start ?: 0L) > nowMs }.sortedBy { it.start }.take(3) }
    val att = attendanceOf(d.sessions)
    val status = when {
        syncing -> "menyinkronkan…"
        lastSync == 0L -> "belum disinkron"
        else -> "disinkron ${agoText(lastSync, now)}"
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            ScreenTitle("Beranda", "${dayName(now.toLocalDate())}, ${dateLabel(now.toLocalDate())} · $status") {
                CircleIconButton(Icons.Rounded.Edit, "Catatan", { nav.notes() })
                Spacer(Modifier.width(8.dp))
                if (syncing) {
                    Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(Modifier.size(18.dp), color = Tok.Blue, strokeWidth = 2.dp)
                    }
                } else {
                    CircleIconButton(Icons.Rounded.Refresh, "Sinkron ulang", { vm.refresh() })
                }
            }
        }
        item { SetupCard() }
        if (current != null) {
            item { PresensiCard(current, presensi?.takeIf { it.courseId == current.course.id }, now) }
        } else if (next != null) {
            item { NextClassCard(next, now) { nav.course(next.course.id) } }
        }
        item { SectionTitle("Perlu tindakan") }
        item { ActionList(dueSoon, missed, unread, d, now, nav, onTab) }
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
        if (att.total > 0) item { AttendanceCard(d, att) }
        if (exams.isNotEmpty()) {
            item { SectionTitle("Ujian terdekat") }
            item {
                ListCard {
                    exams.forEachIndexed { i, e ->
                        if (i > 0) RowDivider()
                        val st = e.start?.let(::at)
                        ListRow(
                            title = (if (e.jenis == 2) "UAS " else "UTS ") + (d.byId[e.courseId]?.nama ?: ""),
                            subtitle = listOfNotNull(
                                st?.let { "${dayName(it.toLocalDate(), true)} ${dateLabel(it.toLocalDate())} ${it.format(hm)}" },
                                e.room,
                            ).joinToString(" · "),
                            onClick = e.url?.let { u -> { openUrl(ctx, u) } },
                            trailing = { st?.let { StatusChip(shortLeft(now, it), Tone.Pink) } },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PresensiCard(cls: ClassItem, s: PresensiStatus?, now: ZonedDateTime) {
    val ctx = LocalContext.current
    val time = "${cls.start.format(hm)}–${cls.end.format(hm)}" + (cls.slot.room?.let { " · $it" } ?: "")
    when {
        s != null && s.open && !s.attended -> FlatCard(color = Tok.Green) {
            Text("Presensi dibuka", style = MaterialTheme.typography.labelLarge, color = Color.White)
            Spacer(Modifier.height(4.dp))
            Text(cls.course.nama, style = MaterialTheme.typography.headlineSmall, color = Color.White)
            Text(time, style = MaterialTheme.typography.bodyMedium, color = Color.White)
            Spacer(Modifier.height(14.dp))
            PillButton(
                "Presensi di ETHOL",
                onClick = { openUrl(ctx, "https://ethol.pens.ac.id/mahasiswa/matakuliah/${cls.course.id}") },
                container = Color.White, content = Tok.GreenInk,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                "Setelah presensi, kembali ke sini. Status dicek otomatis.",
                style = MaterialTheme.typography.labelMedium, color = Color.White,
            )
        }
        s != null && s.attended -> FlatCard(color = Tok.GreenSoft) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.CheckCircle, null, tint = Tok.Green)
                Spacer(Modifier.width(8.dp))
                Text("Presensi tercatat", style = MaterialTheme.typography.titleMedium, color = Tok.GreenInk)
            }
            Spacer(Modifier.height(4.dp))
            Text("${cls.course.nama} · $time", style = MaterialTheme.typography.bodyMedium, color = Tok.GreenInk)
        }
        else -> FlatCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                StatusChip("Sedang kuliah", Tone.Blue)
                Spacer(Modifier.weight(1f))
                Text("selesai ${countdown(now, cls.end)}", style = MaterialTheme.typography.labelMedium, color = Tok.Ink3)
            }
            Spacer(Modifier.height(10.dp))
            Text(cls.course.nama, style = MaterialTheme.typography.titleLarge)
            Text(time, style = MaterialTheme.typography.bodyMedium, color = Tok.Ink3)
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(8.dp).clip(CircleShape).background(Tok.Blue))
                Spacer(Modifier.width(8.dp))
                Text(
                    "Menunggu dosen membuka presensi · dicek otomatis",
                    style = MaterialTheme.typography.bodyMedium, color = Tok.BlueInk,
                )
            }
        }
    }
}

@Composable
private fun NextClassCard(n: ClassItem, now: ZonedDateTime, onClick: () -> Unit) {
    FlatCard(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            StatusChip("Kuliah berikutnya", Tone.Blue)
            Spacer(Modifier.weight(1f))
            Text(countdown(now, n.start), style = MaterialTheme.typography.labelMedium, color = Tok.Ink3)
        }
        Spacer(Modifier.height(10.dp))
        Text(n.course.nama, style = MaterialTheme.typography.titleLarge)
        Text(
            "${dayLabel(n.start, now)} · ${n.start.format(hm)}–${n.end.format(hm)}" + (n.slot.room?.let { " · $it" } ?: ""),
            style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2,
        )
        Text(n.course.dosen, style = MaterialTheme.typography.bodyMedium, color = Tok.Ink3, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun ActionList(
    dueSoon: List<Task>,
    missed: List<Session>,
    unread: Int,
    d: AppData,
    now: ZonedDateTime,
    nav: Nav,
    onTab: (Tab) -> Unit,
) {
    if (dueSoon.isEmpty() && missed.isEmpty() && unread == 0) {
        FlatCard(color = Tok.GreenSoft) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.CheckCircle, null, tint = Tok.Green)
                Spacer(Modifier.width(8.dp))
                Text("Tidak ada yang mendesak.", style = MaterialTheme.typography.bodyLarge, color = Tok.GreenInk)
            }
        }
        return
    }
    ListCard {
        var n = 0
        dueSoon.forEach { t ->
            if (n++ > 0) RowDivider()
            ListRow(
                t.title, d.byId[t.courseId]?.nama, onClick = { nav.task(t.id) },
                trailing = { StatusChip(shortLeft(now, at(t.deadline ?: 0L)), Tone.Pink) },
            )
        }
        missed.forEach { s ->
            if (n++ > 0) RowDivider()
            val t = at(s.time)
            ListRow(
                "Presensi tidak tercatat",
                "${d.byId[s.courseId]?.nama ?: "-"} · ${dayName(t.toLocalDate(), true)} ${dateLabel(t.toLocalDate())} ${t.format(hm)}",
                onClick = { nav.course(s.courseId, CourseTab.Presensi) },
                trailing = { StatusChip("Cek", Tone.Pink) },
            )
        }
        if (unread > 0) {
            if (n++ > 0) RowDivider()
            ListRow("$unread notifikasi belum dibaca", null, onClick = { onTab(Tab.Notif) }, trailing = { StatusChip("Buka", Tone.Blue) })
        }
    }
}

@Composable
private fun AttendanceCard(d: AppData, att: Attendance) {
    FlatCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            val pct = att.pct ?: 0
            RingChart(pct / 100f, if (pct < MIN_ATTENDANCE) Tok.Pink else Tok.Green, Tok.CardMuted, diameter = 72.dp, stroke = 9.dp) {
                Text("$pct%", style = MaterialTheme.typography.titleMedium)
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text("Kehadiran", style = MaterialTheme.typography.titleMedium)
                Text("Hadir ${att.attended} dari ${att.total} sesi", style = MaterialTheme.typography.bodyMedium, color = Tok.Ink3)
            }
        }
        Spacer(Modifier.height(12.dp))
        d.courses.forEach { c ->
            val a = attendanceOf(d.sessionsByCourse[c.id].orEmpty())
            val pct = a.pct
            if (pct != null) {
                Row(Modifier.padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        c.nama, style = MaterialTheme.typography.labelMedium, color = Tok.Ink2,
                        maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.width(120.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    HBar(pct / 100f, if (pct < MIN_ATTENDANCE) Tok.Pink else Tok.Green, Tok.CardMuted, Modifier.weight(1f))
                    Text("$pct%", style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.End, modifier = Modifier.width(44.dp))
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
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (!notifOk) PillButton("Izinkan notifikasi", icon = Icons.Outlined.Notifications, onClick = {
                if (Build.VERSION.SDK_INT >= 33) launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
            })
            if (!batteryOk) PillButton("Atur baterai", icon = Icons.Outlined.BatteryChargingFull, primary = false, onClick = {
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
