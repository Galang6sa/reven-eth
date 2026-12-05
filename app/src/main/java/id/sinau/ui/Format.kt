package id.sinau.ui

import id.sinau.WIB
import id.sinau.data.Course
import id.sinau.data.Session
import id.sinau.data.Slot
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

data class ClassItem(val course: Course, val slot: Slot, val start: ZonedDateTime, val end: ZonedDateTime)

fun classesOn(date: LocalDate, slots: List<Slot>, byId: Map<Int, Course>): List<ClassItem> =
    slots.filter { it.day == date.dayOfWeek.value }.mapNotNull { s ->
        val c = byId[s.courseId] ?: return@mapNotNull null
        val st = runCatching { LocalTime.parse(s.start) }.getOrNull() ?: return@mapNotNull null
        val en = runCatching { LocalTime.parse(s.end) }.getOrNull() ?: st.plusMinutes(100)
        ClassItem(c, s, date.atTime(st).atZone(WIB), date.atTime(en).atZone(WIB))
    }.sortedBy { it.start }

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
