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
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import id.sinau.WIB
import id.sinau.container
import id.sinau.data.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

private val hm = DateTimeFormatter.ofPattern("HH.mm")
private val idLocale: Locale = Locale.forLanguageTag("id-ID")

data class ClassItem(val course: Course, val slot: Slot, val start: ZonedDateTime, val end: ZonedDateTime)
data class TaskItem(val task: Task, val course: Course?)
data class ExamItem(val exam: Exam, val course: Course?)

data class TodayState(
    val now: ZonedDateTime = ZonedDateTime.now(WIB),
    val brief: AnnotatedString = AnnotatedString(""),
    val next: ClassItem? = null,
    val ongoing: Boolean = false,
    val pending: List<TaskItem> = emptyList(),
    val exams: List<ExamItem> = emptyList(),
    val lastSync: Long = 0L,
)

class TodayViewModel(private val repo: Repository) : ViewModel() {
    private val clock = MutableStateFlow(ZonedDateTime.now(WIB))
    val syncing = MutableStateFlow(false)
    val message = MutableStateFlow<String?>(null)
    val expired = MutableStateFlow(false)

    val state: StateFlow<TodayState> =
        combine(repo.courses, repo.slots, repo.tasks, repo.exams, clock) { c, s, t, e, now ->
            buildToday(c, s, t, e, now, repo.userName, repo.lastSync)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TodayState())

    init {
        viewModelScope.launch {
            while (true) { delay(60_000); clock.value = ZonedDateTime.now(WIB) }
        }
    }

    /** Hemat server: sinkron penuh paling sering tiap 10 menit (kecuali ditekan manual). */
    fun refreshIfStale() {
        if (System.currentTimeMillis() - repo.lastSync > 10 * 60_000) refresh()
    }

    fun refresh() {
        if (syncing.value) return
        viewModelScope.launch {
            syncing.value = true
            message.value = null
            try {
                repo.syncAll()
            } catch (e: AuthExpired) {
                expired.value = true
            } catch (e: Exception) {
                message.value = "Gagal sinkron. Menampilkan data terakhir."
            } finally {
                syncing.value = false
                clock.value = ZonedDateTime.now(WIB)
            }
        }
    }
}

// ---------- logika layar (murni, gampang dites) ----------

private fun classesOn(date: LocalDate, slots: List<Slot>, byId: Map<Int, Course>): List<ClassItem> =
    slots.filter { it.day == date.dayOfWeek.value }.mapNotNull { s ->
        val c = byId[s.courseId] ?: return@mapNotNull null
        val st = runCatching { LocalTime.parse(s.start) }.getOrNull() ?: return@mapNotNull null
        val en = runCatching { LocalTime.parse(s.end) }.getOrNull() ?: st.plusMinutes(100)
        ClassItem(c, s, date.atTime(st).atZone(WIB), date.atTime(en).atZone(WIB))
    }.sortedBy { it.start }

private fun nextClass(slots: List<Slot>, byId: Map<Int, Course>, now: ZonedDateTime): Pair<ClassItem?, Boolean> {
    for (d in 0L..7L) {
        val hit = classesOn(now.toLocalDate().plusDays(d), slots, byId).firstOrNull { it.end.isAfter(now) } ?: continue
        return hit to !hit.start.isAfter(now)
    }
    return null to false
}

private fun countdown(from: ZonedDateTime, to: ZonedDateTime): String {
    val m = Duration.between(from, to).toMinutes()
    return when {
        m < 1 -> "sekarang"
        m < 60 -> "$m mnt lagi"
        m < 1440 -> "${m / 60} jam ${m % 60} mnt lagi"
        else -> "${m / 1440} hari lagi"
    }
}

private fun whenText(t: ZonedDateTime, now: ZonedDateTime): String {
    val day = when (ChronoUnit.DAYS.between(now.toLocalDate(), t.toLocalDate())) {
        0L -> "hari ini"
        1L -> "besok"
        in 2L..6L -> t.dayOfWeek.getDisplayName(java.time.format.TextStyle.FULL, idLocale)
        else -> t.format(DateTimeFormatter.ofPattern("d MMM", idLocale))
    }
    return "$day ${t.format(hm)}"
}

private fun dayLabel(t: ZonedDateTime, now: ZonedDateTime): String =
    when (ChronoUnit.DAYS.between(now.toLocalDate(), t.toLocalDate())) {
        0L -> "Hari ini"
        1L -> "Besok"
        else -> t.dayOfWeek.getDisplayName(java.time.format.TextStyle.FULL, idLocale)
    }

private fun at(ms: Long) = Instant.ofEpochMilli(ms).atZone(WIB)

private fun buildToday(
    courses: List<Course>, slots: List<Slot>, tasks: List<Task>, exams: List<Exam>,
    now: ZonedDateTime, name: String, lastSync: Long,
): TodayState {
    val byId = courses.associateBy { it.id }
    val nowMs = now.toInstant().toEpochMilli()
    val (next, ongoing) = nextClass(slots, byId, now)
    val leftToday = classesOn(now.toLocalDate(), slots, byId).count { it.end.isAfter(now) }
    val pending = tasks.filter { it.submittedAt == null && (it.deadline ?: 0L) > nowMs }
        .sortedBy { it.deadline }.map { TaskItem(it, byId[it.courseId]) }
    val upcoming = exams.filter { (it.end ?: it.start ?: 0L) > nowMs }
        .sortedBy { it.start }.take(6).map { ExamItem(it, byId[it.courseId]) }

    // Gaya referensi "Today": kalimat abu-abu, kata kunci putih.
    val strong = SpanStyle(color = Color.White)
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
            append(" (${first.course?.nama ?: "-"}) ${whenText(at(first.task.deadline!!), now)}. ")
        }
        upcoming.firstOrNull()?.let { e ->
            val s = e.exam.start
            if (s != null && s - nowMs < 7L * 24 * 3_600_000) {
                append(if (e.exam.jenis == 2) "UAS berikutnya " else "UTS berikutnya ")
                withStyle(strong) { append(whenText(at(s), now)) }
                append(": ${e.course?.nama ?: "-"}.")
            }
        }
    }
    return TodayState(now, brief, next, ongoing, pending, upcoming, lastSync)
}

// ---------- UI ----------

@Composable
fun TodayScreen(onSessionExpired: () -> Unit) {
    val ctx = LocalContext.current
    val vm: TodayViewModel = viewModel { TodayViewModel(ctx.container.repo) }
    val s by vm.state.collectAsStateWithLifecycle()
    val syncing by vm.syncing.collectAsStateWithLifecycle()
    val message by vm.message.collectAsStateWithLifecycle()
    val expired by vm.expired.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) { vm.refreshIfStale() }
    LaunchedEffect(expired) {
        if (expired) { vm.expired.value = false; onSessionExpired() }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(Tok.Paper).statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item { Header(s, syncing, vm::refresh) }
        message?.let { m -> item { Tag(m, Tok.CardMuted, Tok.Ink2) } }
        item { SetupCard() }
        item { BriefCard(s.brief) }
        s.next?.let { n -> item { NextClassCard(n, s.ongoing, s.now) } }
        item { SectionTitle("Belum dikumpulkan", s.pending.size.takeIf { it > 0 }?.toString()) }
        item {
            if (s.pending.isEmpty()) EmptyNote("Tidak ada tugas yang menunggu.")
            else TaskStack(s.pending, s.now)
        }
        if (s.exams.isNotEmpty()) {
            item { SectionTitle("Ujian terdekat") }
            items(s.exams, key = { it.exam.id }) { ExamRow(it, s.now) }
        }
    }
}

@Composable
private fun Header(s: TodayState, syncing: Boolean, onRefresh: () -> Unit) {
    Column(Modifier.padding(top = 8.dp)) {
        Row(verticalAlignment = Alignment.Top) {
            Text("Hari ini", style = MaterialTheme.typography.displayLarge, modifier = Modifier.weight(1f))
            Column(horizontalAlignment = Alignment.End, modifier = Modifier.padding(top = 6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(7.dp).clip(CircleShape).background(Tok.Alert))
                    Spacer(Modifier.width(6.dp))
                    Text(s.now.format(DateTimeFormatter.ofPattern("d MMM", idLocale)), style = MaterialTheme.typography.titleMedium)
                }
                Text(
                    s.now.dayOfWeek.getDisplayName(java.time.format.TextStyle.FULL, idLocale),
                    style = MaterialTheme.typography.bodyMedium, color = Tok.Ink3,
                )
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            val label = when {
                syncing -> "Menyinkronkan…"
                s.lastSync == 0L -> "Belum disinkron"
                else -> "Disinkron ${minutesAgo(s.lastSync, s.now)}"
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

private fun minutesAgo(ms: Long, now: ZonedDateTime): String {
    val m = Duration.between(Instant.ofEpochMilli(ms), now.toInstant()).toMinutes()
    return when {
        m < 1 -> "barusan"
        m < 60 -> "$m mnt lalu"
        m < 1440 -> "${m / 60} jam lalu"
        else -> "${m / 1440} hari lalu"
    }
}

@Composable
private fun BriefCard(text: AnnotatedString) {
    FlatCard(color = Tok.Ink, padding = PaddingValues(22.dp)) {
        Text(text, style = MaterialTheme.typography.headlineSmall, color = Tok.Ink3)
        Spacer(Modifier.height(14.dp))
        Text("Dirangkum dari jadwal, tugas & ujian ETHOL", style = MaterialTheme.typography.labelMedium, color = Tok.Ink3)
    }
}

@Composable
private fun NextClassCard(n: ClassItem, ongoing: Boolean, now: ZonedDateTime) {
    val ctx = LocalContext.current
    val cc = courseColor(n.course.colorIndex)
    FlatCard(color = cc.vivid, onClick = { openUrl(ctx, "https://ethol.pens.ac.id/mahasiswa/matakuliah/${n.course.id}") }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Tag(if (ongoing) "Sedang berlangsung" else "Kuliah berikutnya", Tok.Ink, Color.White)
            Spacer(Modifier.weight(1f))
            Text(
                if (ongoing) "selesai ${countdown(now, n.end)}" else countdown(now, n.start),
                style = MaterialTheme.typography.labelLarge, color = Tok.Ink,
            )
        }
        Spacer(Modifier.height(14.dp))
        Text(n.course.nama, style = MaterialTheme.typography.titleLarge, color = Tok.Ink)
        Spacer(Modifier.height(2.dp))
        Text(
            "${dayLabel(n.start, now)} · ${n.start.format(hm)}–${n.end.format(hm)}",
            style = MaterialTheme.typography.bodyLarge, color = Tok.Ink,
        )
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            n.slot.room?.let { Tag(it, cc.soft, cc.ink) }
            Tag(n.course.dosen, cc.soft, cc.ink, Modifier.weight(1f, fill = false))
        }
    }
}

/** Kartu tugas bertumpuk ala referensi pet care; pemisahnya warna, bukan bayangan. */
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
                            color = Tok.Ink, maxLines = 2, overflow = TextOverflow.Ellipsis,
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
                Modifier.size(64.dp).clip(RoundedCornerShape(18.dp)).background(cc.vivid),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text(start?.dayOfMonth?.toString() ?: "–", style = MaterialTheme.typography.titleLarge, color = Tok.Ink)
                Text(
                    start?.dayOfWeek?.getDisplayName(java.time.format.TextStyle.SHORT, idLocale).orEmpty(),
                    style = MaterialTheme.typography.labelMedium, color = Tok.Ink,
                )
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

@Composable
private fun EmptyNote(text: String) {
    FlatCard(color = Tok.CardMuted) {
        Text(text, style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2)
    }
}

private fun notifGranted(ctx: Context) = Build.VERSION.SDK_INT < 33 ||
    ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

private fun batteryIgnored(ctx: Context) =
    ctx.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(ctx.packageName)

/** Khusus ColorOS: minta izin tepat saat dibutuhkan, lalu hilang sendiri. */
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

    FlatCard(color = Tok.Paper, outlined = true) {
        Text("Biar notifikasi tidak telat", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(4.dp))
        Text(
            "ColorOS sering menghentikan app di latar. Izinkan ini:",
            style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2,
        )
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
            "Lalu di Setelan → Baterai → pengaturan per aplikasi → Sinau: izinkan aktivitas latar belakang & mulai otomatis. Nama menu bisa sedikit beda.",
            style = MaterialTheme.typography.labelMedium, color = Tok.Ink3,
        )
    }
}
