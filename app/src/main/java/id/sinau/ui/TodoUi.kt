package id.sinau.ui

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZonedDateTime

/** Satu baris to-do: manual (buatan pengguna/AI) atau otomatis (tugas ETHOL mendekati deadline, presensi hari ini). */
data class TodoItem(
    val key: String,
    val title: String,
    val sub: String?,
    val due: Long?,
    val done: Boolean,
    val auto: Boolean,
    val todoId: String? = null,
    val taskId: Int? = null,
)

private const val DAY_MS = 86_400_000L

fun todoItems(d: AppData, now: ZonedDateTime): List<TodoItem> {
    val nowMs = now.toInstant().toEpochMilli()
    val today = now.toLocalDate()
    val manual = d.todos.map { t ->
        TodoItem(
            "m:${t.id}", t.title,
            listOfNotNull(
                t.courseId?.let { d.byId[it]?.nama },
                t.due?.let { whenText(at(it), now) },
                if (t.alarm && t.due != null) "⏰" else null,
            ).joinToString(" · ").ifBlank { t.note },
            t.due, t.done, false, todoId = t.id,
        )
    }
    val tasks = d.tasks.filter { t ->
        val dl = t.deadline
        t.submittedAt == null && t.grade == null && dl != null && dl > nowMs && dl - nowMs < 3 * DAY_MS
    }.map { t ->
        val key = "t:${t.id}"
        TodoItem(key, "Kumpulkan: ${t.title}", "${d.byId[t.courseId]?.nama.orEmpty()} · ${whenText(at(t.deadline ?: nowMs), now)}",
            t.deadline, key in d.autoDone, true, taskId = t.id)
    }
    val presensi = classesOn(today, d.slots, d.byId).filter { it.end.toInstant().toEpochMilli() > nowMs - 2 * 3_600_000L }.map { c ->
        val key = "p:${c.course.id}@$today"
        val attended = d.sessionsByCourse[c.course.id].orEmpty().any { s -> s.attended && at(s.time).toLocalDate() == today }
        TodoItem(key, "Presensi ${c.course.nama}", "${c.start.format(hm)}–${c.end.format(hm)}" + (c.slot.room?.let { " · $it" } ?: ""),
            c.start.toInstant().toEpochMilli(), attended || key in d.autoDone, true)
    }
    return (manual.filter { !it.done || (it.due ?: 0L) > nowMs - DAY_MS } + tasks + presensi)
        .sortedWith(compareBy({ it.done }, { it.due ?: Long.MAX_VALUE }))
}

/** Kartu to-do. [max] membatasi jumlah baris (Beranda); null = semua (layar Tugas). */
@Composable
fun TodoCard(vm: AppViewModel, nav: Nav, items: List<TodoItem>, max: Int?, onAll: (() -> Unit)? = null) {
    var adding by remember { mutableStateOf(false) }
    if (adding) AddTodoDialog(vm, nav) { adding = false }
    val open = items.count { !it.done }
    val shown = if (max != null) items.filter { !it.done }.take(max) else items
    FlatCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("To-do", style = MaterialTheme.typography.titleMedium)
                Text(
                    if (open == 0) "Semua beres." else "$open belum selesai · otomatis + buatanmu",
                    style = MaterialTheme.typography.labelMedium, color = Tok.Ink3,
                )
            }
            PillButton("Tambah", onClick = { adding = true }, icon = Icons.Rounded.Add, primary = true)
        }
        if (shown.isNotEmpty()) Spacer(Modifier.height(8.dp))
        shown.forEach { item ->
            val tid = item.todoId
            TodoRow(
                item,
                onToggle = { if (tid != null) vm.toggleTodo(tid) else vm.toggleAutoTodo(item.key) },
                onOpen = { item.taskId?.let { nav.task(it) } },
                onDelete = if (tid != null) ({ vm.deleteTodo(tid) }) else null,
            )
        }
        if (max != null && open > max && onAll != null) {
            Spacer(Modifier.height(4.dp))
            Text(
                "Lihat semua ($open)", style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.clip(CircleShape).clickable(onClick = onAll).padding(vertical = 8.dp, horizontal = 4.dp),
            )
        }
    }
}

@Composable
private fun TodoRow(item: TodoItem, onToggle: () -> Unit, onOpen: () -> Unit, onDelete: (() -> Unit)?) {
    // Centang: lingkaran terisi + memantul sedikit (sekali, tidak berulang).
    val fill by animateColorAsState(if (item.done) Tok.Ink else Tok.Card, label = "centang")
    val bounce by animateFloatAsState(if (item.done) 1f else 0.9f, spring(dampingRatio = 0.4f, stiffness = 500f), label = "pantul")
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable(onClick = onOpen).padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(28.dp).graphicsLayer { scaleX = bounce; scaleY = bounce }.clip(CircleShape).background(fill)
                .border(2.dp, Tok.Ink, CircleShape).clickable(onClick = onToggle),
            contentAlignment = Alignment.Center,
        ) { if (item.done) Icon(Icons.Rounded.Check, "Selesai", tint = Tok.OnInk, modifier = Modifier.size(16.dp)) }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                item.title, style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis,
                color = if (item.done) Tok.Ink3 else Tok.Ink,
                textDecoration = if (item.done) TextDecoration.LineThrough else null,
            )
            val sub = listOfNotNull(if (item.auto) "otomatis" else null, item.sub?.takeIf { it.isNotBlank() }).joinToString(" · ")
            if (sub.isNotBlank()) Text(sub, style = MaterialTheme.typography.labelMedium, color = Tok.Ink3, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (onDelete != null && item.done) {
            Box(Modifier.size(32.dp).clip(CircleShape).clickable(onClick = onDelete), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Close, "Hapus", tint = Tok.Ink3, modifier = Modifier.size(18.dp))
            }
        }
    }
}

/** Tambah to-do manual. "Pakai AI" membuka chat untuk mengisi dari teks, foto, atau suara (tetap lewat persetujuan). */
@Composable
fun AddTodoDialog(vm: AppViewModel, nav: Nav, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val d = vm.data.value
    var title by remember { mutableStateOf("") }
    var course by remember { mutableStateOf<Int?>(vm.currentCourseId()) }
    var date by remember { mutableStateOf<LocalDate?>(null) }
    var time by remember { mutableStateOf(LocalTime.of(23, 59)) }
    var alarm by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Tok.Paper,
        title = { Text("To-do baru", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column {
                BasicTextField(
                    value = title, onValueChange = { title = it }, maxLines = 3,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = Tok.Ink), cursorBrush = SolidColor(Tok.Ink),
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Tok.Surface).padding(14.dp),
                    decorationBox = { inner ->
                        Box {
                            if (title.isEmpty()) Text("Mis. Kumpul laporan praktikum 3", style = MaterialTheme.typography.bodyLarge, color = Tok.Ink3)
                            inner()
                        }
                    },
                )
                Spacer(Modifier.height(12.dp))
                Text("Matkul", style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.height(6.dp))
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ChoiceChip("Tanpa", course == null) { course = null }
                    d.courses.forEach { c -> ChoiceChip(c.nama.take(22), course == c.id) { course = c.id } }
                }
                Spacer(Modifier.height(12.dp))
                Text("Tenggat", style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.height(6.dp))
                val today = LocalDate.now(id.sinau.WIB)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ChoiceChip("Tanpa", date == null) { date = null }
                    ChoiceChip("Hari ini", date == today) { date = today }
                    ChoiceChip("Besok", date == today.plusDays(1)) { date = today.plusDays(1) }
                    ChoiceChip(
                        date?.takeIf { it != today && it != today.plusDays(1) }?.let { "${dayName(it, short = true)} ${dateLabel(it)}" } ?: "Pilih…",
                        date != null && date != today && date != today.plusDays(1),
                    ) {
                        val base = date ?: today
                        DatePickerDialog(ctx, { _, y, m, dd -> date = LocalDate.of(y, m + 1, dd) }, base.year, base.monthValue - 1, base.dayOfMonth).show()
                    }
                }
                if (date != null) {
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "Jam ${"%02d.%02d".format(time.hour, time.minute)}", style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.clip(CircleShape).background(Tok.Surface)
                                .clickable { TimePickerDialog(ctx, { _, h, mm -> time = LocalTime.of(h, mm) }, time.hour, time.minute, true).show() }
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                        )
                        Spacer(Modifier.weight(1f))
                        Text("Alarm", style = MaterialTheme.typography.labelLarge)
                        Spacer(Modifier.width(6.dp))
                        Switch(
                            checked = alarm, onCheckedChange = { alarm = it },
                            colors = SwitchDefaults.colors(checkedThumbColor = Tok.OnInk, checkedTrackColor = Tok.Ink),
                        )
                    }
                }
                Spacer(Modifier.height(14.dp))
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Tok.PinkSoft).clickable {
                        onDismiss()
                        nav.ai("Aku mau menambah to-do. Aku akan tempel pengumuman, kirim foto, atau ketik tugasnya; usulkan to-do-nya ya.")
                    }.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.AutoAwesome, null, tint = Tok.PinkInk, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "Pakai AI: dari pengumuman WA, foto, atau suara",
                        style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f),
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val due = date?.atTime(time)?.atZone(id.sinau.WIB)?.toInstant()?.toEpochMilli()
                vm.addTodo(title, course, due, alarm)
                onDismiss()
            }, enabled = title.isNotBlank()) { Text("Simpan", color = if (title.isNotBlank()) Tok.Ink else Tok.Ink3) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal", color = Tok.Ink2) } },
    )
}
