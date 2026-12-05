package id.sinau.ui

import id.sinau.WIB
import id.sinau.data.Course
import id.sinau.data.Session
import id.sinau.data.Slot
import id.sinau.data.ScheduleChange
import id.sinau.data.Planner
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

val hm: DateTimeFormatter = DateTimeFormatter.ofPattern("HH.mm")
val idLocale: Locale = Locale.forLanguageTag("id-ID")
private val dMMM = DateTimeFormatter.ofPattern("d MMM", idLocale)

fun at(ms: Long): ZonedDateTime = Instant.ofEpochMilli(ms).atZone(WIB)

fun dayName(d: LocalDate, short: Boolean = false): String = d.dayOfWeek.getDisplayName(
    if (short) java.time.format.TextStyle.SHORT else java.time.format.TextStyle.FULL, idLocale,
)

fun dateLabel(d: LocalDate): String = d.format(dMMM)

fun countdown(from: ZonedDateTime, to: ZonedDateTime): String {
    val m = Duration.between(from, to).toMinutes()
    return when {
        m < 1 -> "sekarang"
        m < 60 -> "$m mnt lagi"
        m < 1440 -> "${m / 60} jam ${m % 60} mnt lagi"
        else -> "${m / 1440} hari lagi"
    }
}

fun whenText(t: ZonedDateTime, now: ZonedDateTime): String {
    val day = when (ChronoUnit.DAYS.between(now.toLocalDate(), t.toLocalDate())) {
        0L -> "hari ini"
        1L -> "besok"
        in 2L..6L -> dayName(t.toLocalDate())
        else -> dateLabel(t.toLocalDate())
    }
    return "$day ${t.format(hm)}"
}

fun dayLabel(t: ZonedDateTime, now: ZonedDateTime): String =
    when (ChronoUnit.DAYS.between(now.toLocalDate(), t.toLocalDate())) {
        0L -> "Hari ini"
        1L -> "Besok"
        else -> dayName(t.toLocalDate())
    }

fun agoText(ms: Long, now: ZonedDateTime): String {
    val m = Duration.between(Instant.ofEpochMilli(ms), now.toInstant()).toMinutes()
    return when {
        m < 1 -> "barusan"
        m < 60 -> "$m mnt lalu"
        m < 1440 -> "${m / 60} jam lalu"
        m < 2880 -> "kemarin"
        else -> dateLabel(at(ms).toLocalDate())
    }
}

/** [change] terisi kalau kuliah ini hasil perubahan jadwal minggu itu (pindah/tambahan). */
data class ClassItem(
    val course: Course,
    val slot: Slot,
    val start: ZonedDateTime,
    val end: ZonedDateTime,
    val change: ScheduleChange? = null,
)

private fun parseClock(s: String?): LocalTime? = s?.let { runCatching { LocalTime.parse(it.trim().take(5)) }.getOrNull() }

/**
 * Kuliah pada [date]: jadwal tetap ETHOL, lalu diterapkan perubahan per tanggal ([changes]):
 * batal/pindah menghapus kuliah asal, pindah/tambah menambah kuliah di tanggal tujuan.
 */
fun classesOn(
    date: LocalDate,
    slots: List<Slot>,
    byId: Map<Int, Course>,
    changes: List<ScheduleChange> = Planner.state.value.changes,
): List<ClassItem> {
    val ds = date.toString()
    // Libur nasional (dan cuti bersama bila diaktifkan): jadwal tetap ditiadakan, kuliah pengganti tetap ada.
    val holiday = id.sinau.data.Holidays.off(date) != null
    val base = if (holiday) emptyList() else slots.filter { it.day == date.dayOfWeek.value }.mapNotNull { s ->
        val c = byId[s.courseId] ?: return@mapNotNull null
        val st = parseClock(s.start) ?: return@mapNotNull null
        val en = parseClock(s.end) ?: st.plusMinutes(100)
        ClassItem(c, s, date.atTime(st).atZone(WIB), date.atTime(en).atZone(WIB))
    }
    if (changes.isEmpty()) return base.sortedBy { it.start }
    val removed = changes.filter { (it.kind == "pindah" || it.kind == "batal") && it.date == ds }
    val kept = base.filterNot { ci ->
        removed.any { ch -> ch.courseId == ci.course.id && (ch.fromStart == null || ch.fromStart.take(5) == ci.slot.start.take(5)) }
    }
    val added = changes.filter { (it.kind == "pindah" && (it.newDate ?: it.date) == ds) || (it.kind == "tambah" && it.date == ds) }
        .mapNotNull { ch ->
            val c = byId[ch.courseId] ?: return@mapNotNull null
            val orig = slots.firstOrNull { it.courseId == ch.courseId && (ch.fromStart == null || it.start.take(5) == ch.fromStart.take(5)) }
            val st = parseClock(ch.newStart) ?: parseClock(orig?.start) ?: return@mapNotNull null
            val origLen = orig?.let { o ->
                val a = parseClock(o.start)
                val b = parseClock(o.end)
                if (a != null && b != null) Duration.between(a, b).toMinutes() else null
            } ?: 100L
            val en = parseClock(ch.newEnd) ?: st.plusMinutes(origLen)
            val slot = Slot(ch.courseId, date.dayOfWeek.value, st.toString(), en.toString(), ch.room ?: orig?.room)
            ClassItem(c, slot, date.atTime(st).atZone(WIB), date.atTime(en).atZone(WIB), ch)
        }
    return (kept + added).sortedBy { it.start }
}

fun nextClass(slots: List<Slot>, byId: Map<Int, Course>, now: ZonedDateTime): Pair<ClassItem?, Boolean> {
    for (d in 0L..7L) {
        val hit = classesOn(now.toLocalDate().plusDays(d), slots, byId).firstOrNull { it.end.isAfter(now) } ?: continue
        return hit to !hit.start.isAfter(now)
    }
    return null to false
}

fun nextClassOf(courseId: Int, d: AppData, now: ZonedDateTime): ClassItem? {
    for (i in 0L..7L) {
        val hit = classesOn(now.toLocalDate().plusDays(i), d.slots, d.byId)
            .firstOrNull { it.course.id == courseId && it.end.isAfter(now) }
        if (hit != null) return hit
    }
    return null
}

/** Beban harian = jumlah kuliah + deadline + ujian di tanggal itu. */
fun loadOn(date: LocalDate, d: AppData): Int =
    classesOn(date, d.slots, d.byId).size +
        d.tasks.count { t -> t.deadline?.let { at(it).toLocalDate() == date } == true } +
        d.exams.count { e -> e.start?.let { at(it).toLocalDate() == date } == true }

data class Attendance(val attended: Int, val total: Int) {
    val pct: Int? get() = if (total == 0) null else attended * 100 / total
}

fun attendanceOf(s: List<Session>) = Attendance(s.count { it.attended }, s.size)

/** Web ETHOL menghitung satu semester 16 pertemuan; kalau sesi yang dibuka sudah lebih banyak, pakai jumlah itu. */
const val PLANNED_MEETINGS = 16

/** Jatah absen: berapa kali lagi boleh tidak hadir sebelum kehadiran akhir di bawah [MIN_ATTENDANCE]%. */
data class Allowance(val allowed: Int, val used: Int) {
    val left: Int get() = allowed - used
}

fun allowanceOf(a: Attendance): Allowance {
    val planned = maxOf(PLANNED_MEETINGS, a.total)
    val mustAttend = (planned * MIN_ATTENDANCE + 99) / 100
    return Allowance(planned - mustAttend, a.total - a.attended)
}

fun allowanceText(al: Allowance): String = when {
    al.left > 1 -> "Masih boleh absen ${al.left}× sebelum di bawah $MIN_ATTENDANCE%"
    al.left == 1 -> "Tinggal 1× lagi boleh absen sebelum di bawah $MIN_ATTENDANCE%"
    al.left == 0 -> "Jatah absen habis. Jangan bolos lagi."
    else -> "Sudah lewat batas ${-al.left}× dari jatah absen"
}

/** Hitung mundur presisi detik: "2 hari 03:12:09" atau "03:12:09". */
fun countdownClock(leftMs: Long): String {
    if (leftMs <= 0) return "lewat"
    val s = leftMs / 1000
    val days = s / 86_400
    val clock = "%02d:%02d:%02d".format((s % 86_400) / 3600, (s % 3600) / 60, s % 60)
    return if (days > 0) "$days hari $clock" else clock
}
