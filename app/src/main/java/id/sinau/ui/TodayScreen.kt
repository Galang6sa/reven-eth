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
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.sinau.data.Course
import id.sinau.data.Exam
import id.sinau.data.Task
import java.time.DayOfWeek
import java.time.Duration
import java.time.ZonedDateTime
import java.time.temporal.TemporalAdjusters

private data class TaskItem(val task: Task, val course: Course?)
private data class ExamItem(val exam: Exam, val course: Course?)
private data class TodayState(
    val brief: AnnotatedString,
    val next: ClassItem?,
    val ongoing: Boolean,
    val pending: List<TaskItem>,
    val exams: List<ExamItem>,
    val attendance: Attendance,
    val week: List<Float>,
    val todayIndex: Int,
)

private val weekLabels = listOf("Sen", "Sel", "Rab", "Kam", "Jum", "Sab", "Min")

private fun buildToday(d: AppData, now: ZonedDateTime, name: String): TodayState {
    val nowMs = now.toInstant().toEpochMilli()
    val (next, ongoing) = nextClass(d.slots, d.byId, now)
    val leftToday = classesOn(now.toLocalDate(), d.slots, d.byId).count { it.end.isAfter(now) }
    val pending = d.tasks.filter { it.submittedAt == null && (it.deadline ?: 0L) > nowMs }
        .sortedBy { it.deadline }.map { TaskItem(it, d.byId[it.courseId]) }
    val exams = d.exams.filter { (it.end ?: it.start ?: 0L) > nowMs }
        .sortedBy { it.start }.take(6).map { ExamItem(it, d.byId[it.courseId]) }
    val monday = now.toLocalDate().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    val week = (0..6).map { loadOn(monday.plusDays(it.toLong()), d).toFloat() }

    val strong = SpanStyle(color = Tok.Ink)
    val brief = buildAnnotatedString {
        append("Hai, ")
        withStyle(strong) { append(name.substringBefore(' ').ifBlank { "kamu" }) }
        append("! ")
        when {
            next != null && ongoing -> {
                append("Sekarang ")
                withStyle(strong) { append(next.course.nama) }
                append(" sampai ${next.end.format(hm)}")
                next.slot.room?.let { append(" di "); withStyle(strong) { append(it) } }
                append(". ")
            }
            next != null && leftToday > 0 -> {
                append("Masih ada $leftToday kuliah hari ini, mulai ")
                withStyle(strong) { append(next.course.nama) }
                append(" jam ${next.start.format(hm)}")
                next.slot.room?.let { append(" di "); withStyle(strong) { append(it) } }
                append(". ")
            }
            else -> append("Hari ini tidak ada kuliah lagi. ")
        }
        val first = pending.firstOrNull()
        if (first == null) {
            append("Semua tugas sudah dikumpulkan. ")
        } else {
            append("${pending.size} tugas belum dikumpulkan, terdekat ")
            withStyle(strong) { append(first.task.title) }
            append(" ${whenText(at(first.task.deadline!!), now)}. ")
        }
        exams.firstOrNull()?.let { e ->
            val s = e.exam.start
            if (s != null && s - nowMs < 7L * 24 * 3_600_000) {
                append(if (e.exam.jenis == 2) "UAS berikutnya " else "UTS berikutnya ")
                withStyle(strong) { append(whenText(at(s), now)) }
                append(": ${e.course?.nama ?: "-"}.")
            }
        }
    }
    return TodayState(brief, next, ongoing, pending, exams, attendanceOf(d.sessions), week, now.dayOfWeek.value - 1)
}

@Composable
fun TodayScreen(vm: AppViewModel) {
    val d by vm.data.collectAsStateWithLifecycle()
    val now by vm.now.collectAsStateWithLifecycle()
    val syncing by vm.syncing.collectAsStateWithLifecycle()
    val message by vm.message.collectAsStateWithLifecycle()
    val lastSync by vm.lastSync.collectAsStateWithLifecycle()
    val s = remember(d, now) { buildToday(d, now, vm.userName) }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(Tok.Paper).statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item { Header(now, syncing, lastSync) { vm.refresh() } }
        message?.let { m -> item { Tag(m, Tok.Blush, Tok.Ink) } }
        item { SetupCard() }
        item { BriefCard(s.brief) }
        s.next?.let { n -> item { NextClassCard(n, s.ongoing, now) } }
        item { StatsRow(s, now) }
        item { WeekLoadCard(s) }
        item { SectionTitle("Belum dikumpulkan", s.pending.size.takeIf { it > 0 }?.toString()) }
        item {
            if (s.pending.isEmpty()) EmptyNote("Tidak ada tugas yang menunggu.")
            else TaskStack(s.pending, now)
        }
        if (s.exams.isNotEmpty()) {
            item { SectionTitle("Ujian terdekat") }
            items(s.exams, key = { it.exam.id }) { ExamRow(it, now) }
        }
    }
}

@Composable
private fun Header(now: ZonedDateTime, syncing: Boolean, lastSync: Long, onRefresh: () -> Unit) {
    Column(Modifier.padding(top = 8.dp)) {
        Row(verticalAlignment = Alignment.Top) {
            Text("Hari ini", style = MaterialTheme.typography.displayLarge, modifier = Modifier.weight(1f))
            Column(horizontalAlignment = Alignment.End, modifier = Modifier.padding(top = 6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(7.dp).clip(CircleShape).background(Tok.Alert))
                    Spacer(Modifier.width(6.dp))
                    Text(dateLabel(now.toLocalDate()), style = MaterialTheme.typography.titleMedium)
                }
                Text(dayName(now.toLocalDate()), style = MaterialTheme.typography.bodyMedium, color = Tok.Ink3)
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            val label = when {
                syncing -> "Menyinkronkan…"
                lastSync == 0L -> "Belum disinkron"
                else -> "Disinkron ${agoText(lastSync, now)}"
            }
            Text(label, style = MaterialTheme.typography.labelMedium, color = Tok.Ink3)
            if (syncing) {
                Spacer(Modifier.width(8.dp))
                CircularProgressIndicator(Modifier.size(14.dp), color = Tok.Ink, strokeWidth = 2.dp)
            } else {
                IconButton(onClick = onRefresh, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Rounded.Refresh, "Sinkron ulang", tint = Tok.Ink2, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

@Composable
private fun BriefCard(text: AnnotatedString) {
    FlatCard(color = Tok.Lilac, padding = PaddingValues(22.dp)) {
        Text(text, style = MaterialTheme.typography.headlineSmall, color = Tok.Ink2)
        Spacer(Modifier.height(14.dp))
        Text("Dirangkum dari jadwal, tugas & ujian ETHOL", style = MaterialTheme.typography.labelMedium, color = Tok.Ink2)
    }
}

@Composable
private fun NextClassCard(n: ClassItem, ongoing: Boolean, now: ZonedDateTime) {
    val ctx = LocalContext.current
    val cc = courseColor(n.course.colorIndex)
    FlatCard(color = cc.soft, onClick = { openUrl(ctx, "https://ethol.pens.ac.id/mahasiswa/matakuliah/${n.course.id}") }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Tag(if (ongoing) "Sedang berlangsung" else "Kuliah berikutnya", cc.deep, Tok.Ink)
            Spacer(Modifier.weight(1f))
            Text(
                if (ongoing) "selesai ${countdown(now, n.end)}" else countdown(now, n.start),
                style = MaterialTheme.typography.labelLarge, color = cc.ink,
            )
        }
        Spacer(Modifier.height(14.dp))
        Text(n.course.nama, style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(2.dp))
        Text(
            "${dayLabel(n.start, now)} · ${n.start.format(hm)}–${n.end.format(hm)}",
            style = MaterialTheme.typography.bodyLarge, color = cc.ink,
        )
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            n.slot.room?.let { Tag(it, Tok.Card, cc.ink) }
            Tag(n.course.dosen, Tok.Card, cc.ink, Modifier.weight(1f, fill = false))
        }
    }
}

@Composable
private fun StatsRow(s: TodayState, now: ZonedDateTime) {
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        FlatCard(Modifier.weight(1f).fillMaxHeight(), color = Tok.Mint) {
            Text("Kehadiran", style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.height(10.dp))
            val pct = s.attendance.pct
            RingChart((pct ?: 0) / 100f, Tok.MintDeep, Tok.Card, diameter = 84.dp, stroke = 10.dp) {
                Text(pct?.let { "$it%" } ?: "–", style = MaterialTheme.typography.titleMedium)
            }
            Spacer(Modifier.height(8.dp))
            Text(
                if (s.attendance.total == 0) "Belum ada data" else "${s.attendance.attended}/${s.attendance.total} sesi",
                style = MaterialTheme.typography.labelMedium, color = Tok.Ink2,
            )
        }
        FlatCard(Modifier.weight(1f).fillMaxHeight(), color = Tok.Butter) {
            Text("Tugas aktif", style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.height(10.dp))
            Text("${s.pending.size}", style = MaterialTheme.typography.displayLarge)
            Spacer(Modifier.weight(1f))
            Text(
                s.pending.firstOrNull()?.let { "Terdekat ${whenText(at(it.task.deadline!!), now)}" } ?: "Semua beres",
                style = MaterialTheme.typography.labelMedium, color = Tok.Ink2,
            )
        }
    }
}

@Composable
private fun WeekLoadCard(s: TodayState) {
    FlatCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Beban minggu ini", style = MaterialTheme.typography.titleMedium)
                Text("kuliah + deadline + ujian per hari", style = MaterialTheme.typography.labelMedium, color = Tok.Ink3)
            }
            Tag("total ${s.week.sum().toInt()}", Tok.Lilac, Tok.Ink)
        }
        Spacer(Modifier.height(14.dp))
        BarChart(
            values = s.week, labels = weekLabels, fill = Tok.SkyDeep,
            highlight = s.todayIndex, highlightFill = Tok.LilacDeep, height = 110.dp,
        )
    }
}

@Composable
private fun TaskStack(list: List<TaskItem>, now: ZonedDateTime) {
    val ctx = LocalContext.current
    Column(verticalArrangement = Arrangement.spacedBy((-18).dp)) {
        list.forEachIndexed { i, item ->
            val cc = courseColor(item.course?.colorIndex ?: 0)
            val deadline = at(item.task.deadline ?: 0L)
            val urgent = Duration.between(now, deadline).toHours() < 24
            FlatCard(
                color = cc.soft,
                padding = PaddingValues(start = 18.dp, end = 18.dp, top = 16.dp, bottom = if (i == list.lastIndex) 18.dp else 36.dp),
                onClick = { openUrl(ctx, "https://ethol.pens.ac.id/mahasiswa/matakuliah/${item.task.courseId}/tugas") },
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            item.course?.nama ?: "Mata kuliah", style = MaterialTheme.typography.labelMedium,
                            color = cc.ink, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            item.task.title, style = MaterialTheme.typography.titleMedium,
                            maxLines = 2, overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.height(6.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (urgent) {
                                Box(Modifier.size(7.dp).clip(CircleShape).background(Tok.Alert))
                                Spacer(Modifier.width(6.dp))
                            }
                            Text(
                                "${whenText(deadline, now)} · ${countdown(now, deadline)}",
                                style = MaterialTheme.typography.bodyMedium, color = cc.ink,
                            )
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    Box(Modifier.size(26.dp).border(1.5.dp, cc.ink, CircleShape))
                }
            }
        }
    }
}

@Composable
private fun ExamRow(e: ExamItem, now: ZonedDateTime) {
    val ctx = LocalContext.current
    val cc = courseColor(e.course?.colorIndex ?: 0)
    val start = e.exam.start?.let { at(it) }
    FlatCard(padding = PaddingValues(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(
                Modifier.size(64.dp).clip(RoundedCornerShape(18.dp)).background(cc.deep),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text(start?.dayOfMonth?.toString() ?: "–", style = MaterialTheme.typography.titleLarge)
                Text(start?.let { dayName(it.toLocalDate(), short = true) }.orEmpty(), style = MaterialTheme.typography.labelMedium)
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(if (e.exam.jenis == 2) "UAS" else "UTS", style = MaterialTheme.typography.labelMedium, color = Tok.Ink3)
                Text(
                    e.course?.nama ?: "-", style = MaterialTheme.typography.titleMedium,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                Text(
                    listOfNotNull(start?.format(hm), e.exam.room, start?.let { countdown(now, it) }).joinToString(" · "),
                    style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2,
                )
            }
            e.exam.url?.let { url ->
                Spacer(Modifier.width(8.dp))
                PillButton("Buka", onClick = { openUrl(ctx, url) })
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

    FlatCard(color = Tok.Peach) {
        Text("Biar notifikasi tidak telat", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(4.dp))
        Text("ColorOS sering menghentikan app di latar. Izinkan ini:", style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2)
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (!notifOk) PillButton("Notifikasi", icon = Icons.Outlined.Notifications, onClick = {
                if (Build.VERSION.SDK_INT >= 33) launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
            })
            if (!batteryOk) PillButton("Baterai", icon = Icons.Outlined.BatteryChargingFull, dark = false, onClick = {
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
            style = MaterialTheme.typography.labelMedium, color = Tok.Ink2,
        )
    }
}
