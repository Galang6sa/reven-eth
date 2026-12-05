package id.sinau.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.sinau.data.Course
import id.sinau.data.Session
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

private enum class AttLevel(val label: String) { Aman("Aman"), Waspada("Waspada"), Lewat("Lewat batas") }

private class CourseAtt(
    val course: Course,
    val att: Attendance,
    val allowance: Allowance,
    /** Kehadiran akhir semester kalau semua sisa pertemuan dihadiri. */
    val best: Int,
    val sessions: List<Session>,
) {
    val level: AttLevel
        get() = when {
            allowance.left < 0 -> AttLevel.Lewat
            allowance.left <= 1 -> AttLevel.Waspada
            else -> AttLevel.Aman
        }
}

private class AttStats(
    val all: Attendance,
    val courses: List<CourseAtt>,
    /** (label minggu, % hadir atau null kalau minggu itu tidak ada sesi), 8 minggu terakhir. */
    val weeks: List<Pair<String, Int?>>,
    /** Sesi hadir berturut-turut dari yang terbaru (semua matkul). */
    val streak: Int,
    val recent: List<Session>,
)

private fun attStats(d: AppData, today: LocalDate): AttStats {
    val courses = d.courses.mapNotNull { c ->
        val ss = d.sessionsByCourse[c.id].orEmpty().sortedBy { it.time }
        if (ss.isEmpty()) return@mapNotNull null
        val att = attendanceOf(ss)
        val planned = maxOf(PLANNED_MEETINGS, att.total)
        val best = (att.attended + (planned - att.total)) * 100 / planned
        CourseAtt(c, att, allowanceOf(att), best, ss)
    }.sortedWith(compareBy({ it.allowance.left }, { it.course.nama }))

    val monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    val byWeek = d.sessions.groupBy { at(it.time).toLocalDate().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)) }
    val weeks = (7 downTo 0).map { back ->
        val w = monday.minusWeeks(back.toLong())
        val ss = byWeek[w].orEmpty()
        "${w.dayOfMonth}/${w.monthValue}" to (if (ss.isEmpty()) null else ss.count { it.attended } * 100 / ss.size)
    }
    val newest = d.sessions.sortedByDescending { it.time }
    val streak = newest.takeWhile { it.attended }.size
    return AttStats(attendanceOf(d.sessions), courses, weeks, streak, newest.take(12))
}

/** Dashboard kehadiran: total, status per matkul, jatah absen, proyeksi, tren mingguan, riwayat. */
@Composable
fun KehadiranScreen(vm: AppViewModel, nav: Nav) {
    val d by vm.data.collectAsStateWithLifecycle()
    val now by vm.now.collectAsStateWithLifecycle()
    val syncing by vm.syncing.collectAsStateWithLifecycle()
    val st = remember(d, now.toLocalDate()) { attStats(d, now.toLocalDate()) }

    LazyColumn(
        modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item { CircleIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Kembali", nav.pop) }
        item {
            ScreenTitle("Kehadiran", "Batas aman $MIN_ATTENDANCE% per matkul") {
                if (syncing) {
                    Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(Modifier.size(20.dp), color = Tok.Ink, strokeWidth = 2.dp)
                    }
                } else {
                    CircleIconButton(Icons.Rounded.Refresh, "Tarik ulang dari ETHOL", { vm.refresh(manual = true) })
                }
            }
        }
        if (st.all.total == 0) {
            item {
                MascotNote(
                    if (syncing) "Sebentar, Blek sedang menarik rekap presensi dari ETHOL…"
                    else "Belum ada data presensi. Ketuk ↻ untuk menarik rekap dari ETHOL.",
                    if (syncing) Pose.Mikir else Pose.Tidur,
                )
            }
        } else {
            item { Appear(0) { OverviewCard(st) } }
            item { Appear(1) { LevelRow(st) } }
            item { Appear(2) { WeeklyCard(st) } }
            item { SectionTitle("Per matkul", st.courses.size.toString()) }
            items(st.courses, key = { it.course.id }) { c ->
                Box(Modifier.appear(3 + st.courses.indexOf(c)).animateItem()) {
                    CourseAttCard(c) { nav.course(c.course.id, CourseTab.Presensi) }
                }
            }
            item { SectionTitle("Riwayat terbaru") }
            item { RecentCard(st.recent, d) }
            item { PillButton("Lihat rekap semester", onClick = { nav.wrapped() }, container = Tok.Pink, content = Tok.Ink, modifier = Modifier.fillMaxWidth()) }
        }
    }
}

@Composable
private fun OverviewCard(st: AttStats) {
    val pct = st.all.pct ?: 0
    val safe = pct >= MIN_ATTENDANCE
    FlatCard(color = if (safe) Tok.Green else Tok.Pink, padding = PaddingValues(20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            RingChart(pct / 100f, Tok.Ink, Tok.Card, diameter = 112.dp, stroke = 12.dp) {
                CountUpText(pct, MaterialTheme.typography.headlineSmall, suffix = "%")
            }
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text("Semua matkul", style = MaterialTheme.typography.labelLarge)
                Row(verticalAlignment = Alignment.Bottom) {
                    CountUpText(st.all.attended, MaterialTheme.typography.displayLarge)
                    Text(" / ${st.all.total} sesi", style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2)
                }
                Text(
                    when {
                        st.streak >= 3 -> "Hadir ${st.streak}× berturut-turut. Pertahankan!"
                        st.streak > 0 -> "Sesi terakhir hadir."
                        else -> "Sesi terakhir tidak tercatat."
                    },
                    style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2,
                )
            }
            Blek(if (safe) Pose.Hadir else Pose.Panik, 84.dp)
        }
    }
}

@Composable
private fun LevelRow(st: AttStats) {
    val counts = AttLevel.entries.associateWith { l -> st.courses.count { it.level == l } }
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        AttLevel.entries.forEach { l ->
            val (bg, fg) = when (l) {
                AttLevel.Aman -> Tok.GreenSoft to Tok.GreenInk
                AttLevel.Waspada -> Tok.Surface to Tok.Ink2
                AttLevel.Lewat -> Tok.PinkSoft to Tok.PinkInk
            }
            FlatCard(Modifier.weight(1f).fillMaxHeight(), color = bg, padding = PaddingValues(14.dp)) {
                CountUpText(counts[l] ?: 0, MaterialTheme.typography.headlineSmall, color = fg)
                Text(l.label, style = MaterialTheme.typography.labelMedium, color = fg)
            }
        }
    }
}

@Composable
private fun WeeklyCard(st: AttStats) {
    FlatCard {
        Text("Tren 8 minggu", style = MaterialTheme.typography.titleMedium)
        Text("% hadir per minggu · pink = di bawah $MIN_ATTENDANCE%", style = MaterialTheme.typography.labelMedium, color = Tok.Ink3)
        Spacer(Modifier.height(14.dp))
        BarChart(
            values = st.weeks.map { (it.second ?: 0).toFloat() },
            labels = st.weeks.map { it.first },
            fill = Tok.Green,
            maxValue = 100f,
            height = 120.dp,
            valueText = { if (it == 0f) "" else "${it.toInt()}" },
            colors = st.weeks.map { (_, p) ->
                when {
                    p == null -> Tok.CardMuted
                    p < MIN_ATTENDANCE -> Tok.Pink
                    else -> Tok.Green
                }
            },
        )
    }
}

@Composable
private fun CourseAttCard(c: CourseAtt, onOpen: () -> Unit) {
    val pct = c.att.pct ?: 0
    val (tagBg, tagFg) = when (c.level) {
        AttLevel.Aman -> Tok.GreenSoft to Tok.GreenInk
        AttLevel.Waspada -> Tok.CardMuted to Tok.Ink2
        AttLevel.Lewat -> Tok.Pink to Tok.Ink
    }
    FlatCard(onClick = onOpen) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(c.course.nama, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text("${c.att.attended}/${c.att.total} sesi · ${c.course.dosen}",
                    style = MaterialTheme.typography.labelMedium, color = Tok.Ink3, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Spacer(Modifier.width(10.dp))
            CountUpText(pct, MaterialTheme.typography.titleLarge, suffix = "%")
        }
        Spacer(Modifier.height(10.dp))
        HBar(pct / 100f, if (pct >= MIN_ATTENDANCE) Tok.Green else Tok.Pink, Tok.CardMuted, height = 10.dp)
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Tag(c.level.label, tagBg, tagFg)
            Spacer(Modifier.width(8.dp))
            Text(
                allowanceText(c.allowance), style = MaterialTheme.typography.labelMedium, color = Tok.Ink2,
                modifier = Modifier.weight(1f), maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
        }
        val remaining = maxOf(PLANNED_MEETINGS, c.att.total) - c.att.total
        if (remaining > 0) {
            Spacer(Modifier.height(6.dp))
            Text(
                "Kalau ${remaining} pertemuan sisa dihadiri semua: akhir semester ${c.best}%",
                style = MaterialTheme.typography.labelMedium, color = if (c.best < MIN_ATTENDANCE) Tok.PinkInk else Tok.Ink3,
            )
        }
        Spacer(Modifier.height(10.dp))
        // Titik per pertemuan: hijau hadir, pink tidak tercatat, abu belum berlangsung.
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
            val planned = maxOf(PLANNED_MEETINGS, c.att.total)
            repeat(planned) { i ->
                val s = c.sessions.getOrNull(i)
                Box(
                    Modifier.weight(1f).height(8.dp).clip(CircleShape).background(
                        when {
                            s == null -> Tok.CardMuted
                            s.attended -> Tok.Green
                            else -> Tok.Pink
                        },
                    ),
                )
            }
        }
    }
}

@Composable
private fun RecentCard(list: List<Session>, d: AppData) {
    FlatCard(padding = PaddingValues(vertical = 6.dp)) {
        list.forEachIndexed { i, s ->
            if (i > 0) Box(Modifier.fillMaxWidth().padding(horizontal = 18.dp).height(1.dp).background(Tok.Line))
            val t = at(s.time)
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).padding(horizontal = 18.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(10.dp).clip(CircleShape).background(if (s.attended) Tok.Green else Tok.Pink))
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(d.byId[s.courseId]?.nama.orEmpty(), style = MaterialTheme.typography.labelLarge,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("${dayName(t.toLocalDate())}, ${dateLabel(t.toLocalDate())} · ${t.format(hm)}",
                        style = MaterialTheme.typography.labelMedium, color = Tok.Ink3)
                }
                Text(if (s.attended) "Hadir" else "Tidak tercatat", style = MaterialTheme.typography.labelMedium,
                    color = if (s.attended) Tok.GreenInk else Tok.PinkInk)
            }
        }
    }
}
