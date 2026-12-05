package id.sinau.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.HowToReg
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.sinau.data.Notif
import java.time.LocalDate
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit

enum class NotifFilter(val label: String) {
    Semua("Semua"), Presensi("Presensi"), Tugas("Tugas"), Materi("Materi"), Lainnya("Lainnya")
}

private fun Notif.group(): NotifFilter = when {
    code.startsWith("PRESENSI") -> NotifFilter.Presensi
    code.startsWith("TUGAS") || code.startsWith("PENGINGAT-TUGAS") -> NotifFilter.Tugas
    code.startsWith("MATERI") -> NotifFilter.Materi
    else -> NotifFilter.Lainnya
}

private fun Notif.tone(): Tone = when {
    code == "TUGAS-DINILAI" -> Tone.Green
    group() == NotifFilter.Presensi -> Tone.Green
    group() == NotifFilter.Tugas -> Tone.Pink
    group() == NotifFilter.Materi -> Tone.Blue
    else -> Tone.Neutral
}

private fun Notif.icon(): ImageVector = when (group()) {
    NotifFilter.Presensi -> Icons.Outlined.HowToReg
    NotifFilter.Tugas -> Icons.Outlined.TaskAlt
    NotifFilter.Materi -> Icons.Outlined.Book
    else -> Icons.Outlined.Notifications
}

/** Id matkul dari urlWeb (/matakuliah/{id}) atau dataTerkait ("{kuliah}-{schema}"). */
fun Notif.courseId(): Int? =
    Regex("""/matakuliah/(\d+)""").find(urlWeb.orEmpty())?.groupValues?.get(1)?.toIntOrNull()
        ?: related?.substringBefore('-')?.toIntOrNull()

private fun dayHeader(date: LocalDate, now: ZonedDateTime): String =
    when (ChronoUnit.DAYS.between(date, now.toLocalDate())) {
        0L -> "Hari ini"
        1L -> "Kemarin"
        else -> "${dayName(date)}, ${dateLabel(date)}"
    }

@Composable
fun NotifScreen(vm: AppViewModel, nav: Nav) {
    val notifs by vm.notifs.collectAsStateWithLifecycle()
    val now by vm.now.collectAsStateWithLifecycle()
    var filter by rememberSaveable { mutableStateOf(NotifFilter.Semua) }
    var unreadOnly by rememberSaveable { mutableStateOf(false) }
    val shown = remember(notifs, filter, unreadOnly) {
        notifs.filter { (filter == NotifFilter.Semua || it.group() == filter) && (!unreadOnly || it.unread) }
    }
    val grouped = remember(shown) { shown.groupBy { at(it.createdAt).toLocalDate() } }
    val open: (Notif) -> Unit = { n ->
        vm.markRead(n)
        val cid = n.courseId()
        if (cid != null) {
            when (n.group()) {
                NotifFilter.Presensi -> nav.course(cid, CourseTab.Presensi)
                NotifFilter.Tugas -> nav.course(cid, CourseTab.Tugas)
                NotifFilter.Materi -> nav.course(cid, CourseTab.Materi)
                else -> nav.course(cid)
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item { CircleIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Kembali", nav.pop) }
        item {
            val unread = notifs.count { it.unread }
            ScreenTitle("Notifikasi", "$unread belum dibaca") {
                if (unread > 0) PillButton("Baca semua", onClick = { vm.markAllRead() }, icon = Icons.Rounded.DoneAll, primary = false)
            }
        }
        item {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NotifFilter.entries.forEach { f -> ChoiceChip(f.label, filter == f) { filter = f } }
                ChoiceChip("Belum dibaca", unreadOnly, Tok.Pink) { unreadOnly = !unreadOnly }
            }
        }
        if (shown.isEmpty()) item { MascotNote(if (unreadOnly) "Semua sudah dibaca. Santai dulu." else "Tidak ada notifikasi.") }
        grouped.forEach { (date, list) ->
            item(key = "h$date") {
                Text(
                    dayHeader(date, now), style = MaterialTheme.typography.labelLarge, color = Tok.Ink3,
                    modifier = Modifier.padding(top = 4.dp, start = 4.dp),
                )
            }
            item(key = "g$date") {
                ListCard {
                    list.forEachIndexed { i, n ->
                        if (i > 0) RowDivider()
                        NotifRow(n) { open(n) }
                    }
                }
            }
        }
    }
}

@Composable
private fun NotifRow(n: Notif, onClick: () -> Unit) {
    val tone = n.tone()
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 18.dp, vertical = 14.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(Modifier.size(40.dp).clip(CircleShape).background(tone.strong), contentAlignment = Alignment.Center) {
            Icon(n.icon(), null, tint = Tok.Ink, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                n.text, style = MaterialTheme.typography.bodyMedium,
                color = if (n.unread) Tok.Ink else Tok.Ink2,
                fontWeight = if (n.unread) FontWeight.Bold else null,
                maxLines = 3, overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(at(n.createdAt).format(hm), style = MaterialTheme.typography.labelMedium, color = Tok.Ink3)
        }
        if (n.unread) {
            Spacer(Modifier.width(8.dp))
            Box(Modifier.padding(top = 6.dp).size(10.dp).clip(CircleShape).background(Tok.PinkInk))
        }
    }
}
