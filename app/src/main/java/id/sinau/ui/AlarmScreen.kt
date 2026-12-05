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
import id.sinau.system.Weekly
import id.sinau.system.QuietMode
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

        item { SectionTitle("Bunyi") }
        item {
            var vib by remember { mutableStateOf(Alarms.vibrateOnly(ctx)) }
            var clock by remember { mutableStateOf(Alarms.useClockApp(ctx)) }
            val vol = remember(now) { Alarms.alarmVolume(ctx) }
            FlatCard {
                if (vol == 0 && !vib) {
                    Text(
                        "Volume alarm HP sedang 0. Sinau akan menaikkannya saat alarm berbunyi, tapi sebaiknya naikkan sendiri di pengaturan suara.",
                        style = MaterialTheme.typography.bodyMedium, color = Tok.PinkInk,
                    )
                    Spacer(Modifier.height(10.dp))
                }
                SwitchRow("Getar saja", "Alarm bergetar tanpa suara", vib) { vib = it; Alarms.setVibrateOnly(ctx, it) }
                Spacer(Modifier.height(10.dp))
                SwitchRow(
                    "Pasang juga di app Jam HP",
                    "Alarm yang kamu setujui dari AI ikut dipasang di app Jam bawaan, sebagai cadangan kalau HP mematikan Sinau",
                    clock,
                ) { clock = it; Alarms.setUseClockApp(ctx, it) }
            }
        }

        item { SectionTitle("Saat kuliah & akhir pekan") }
        item {
            var quiet by remember { mutableStateOf(QuietMode.isOn(ctx)) }
            var dnd by remember { mutableStateOf(QuietMode.useDnd(ctx)) }
            var dndOk by remember { mutableStateOf(QuietMode.hasDndAccess(ctx)) }
            var weekly by remember { mutableStateOf(Weekly.isOn(ctx)) }
            LifecycleResumeEffect(Unit) {
                dndOk = QuietMode.hasDndAccess(ctx)
                onPauseOrDispose { }
            }
            FlatCard {
                SwitchRow(
                    "Senyap otomatis saat kuliah",
                    "HP getar saat kuliah mulai, kembali normal saat selesai. Ada tombol \"Akhiri sekarang\" di notifikasi.",
                    quiet,
                ) { quiet = it; QuietMode.setOn(ctx, it); vm.refreshAlarms() }
                if (quiet) {
                    Spacer(Modifier.height(10.dp))
                    SwitchRow("Pakai Jangan Ganggu", "Lebih senyap dari getar; butuh izin sekali", dnd && dndOk) { v ->
                        if (v && !dndOk) runCatching { ctx.startActivity(QuietMode.dndSettings()) }
                        dnd = v
                        QuietMode.setUseDnd(ctx, v)
                    }
                }
                Spacer(Modifier.height(10.dp))
                SwitchRow("Ringkasan mingguan", "Minggu 19.00: kuliah, deadline, ujian, dan jatah absen minggu depan", weekly) {
                    weekly = it
                    Weekly.setOn(ctx, it)
                }
                if (weekly) {
                    Spacer(Modifier.height(8.dp))
                    PillButton("Lihat contohnya sekarang", container = Tok.Card, content = Tok.Ink, onClick = { vm.previewWeekly() })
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
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    // App Jam hanya bisa memasang jam berikutnya, jadi hanya untuk ≤ 24 jam lagi.
                                    if (a.at - System.currentTimeMillis() < 86_400_000L) {
                                        Text(
                                            "Jam HP", style = MaterialTheme.typography.labelLarge, color = Tok.BlueInk,
                                            modifier = Modifier.clip(CircleShape).clickable {
                                                val z = at(a.at)
                                                if (!Alarms.setInClockApp(ctx, a.title, z.hour, z.minute)) {
                                                    android.widget.Toast.makeText(ctx, "App Jam tidak ditemukan.", android.widget.Toast.LENGTH_SHORT).show()
                                                }
                                            }.padding(horizontal = 8.dp, vertical = 8.dp),
                                        )
                                    }
                                    Text(
                                        "Lewati", style = MaterialTheme.typography.labelLarge, color = Tok.PinkInk,
                                        modifier = Modifier.clip(CircleShape).clickable { vm.skipAlarm(a.key) }
                                            .padding(horizontal = 10.dp, vertical = 8.dp),
                                    )
                                }
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SwitchRow(title: String, sub: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(sub, style = MaterialTheme.typography.labelMedium, color = Tok.Ink3)
        }
        Spacer(Modifier.width(10.dp))
        Switch(
            checked = checked, onCheckedChange = onChange,
            colors = SwitchDefaults.colors(checkedThumbColor = Tok.OnInk, checkedTrackColor = Tok.Ink),
        )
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
