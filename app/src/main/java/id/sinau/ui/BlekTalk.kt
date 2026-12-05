package id.sinau.ui

import id.sinau.WIB
import id.sinau.data.Holidays
import java.time.ZonedDateTime

/**
 * Kalimat Blek saat diketuk. Ketukan pertama memakai info paling relevan (libur, kuliah, tugas mepet),
 * ketukan berikutnya bergiliran ke kalimat lain. [data] diperbarui oleh AppViewModel.
 */
object BlekTalk {
    @Volatile var data: AppData = AppData()

    fun line(pose: Pose, taps: Int): String {
        val now = ZonedDateTime.now(WIB)
        val d = data
        val nowMs = now.toInstant().toEpochMilli()
        val lines = mutableListOf<String>()

        Holidays.name(now.toLocalDate())?.let { lines += "Hari ini libur: $it. Istirahat yang cukup, ya." }
        val byId = d.courses.associateBy { it.id }
        val (next, live) = runCatching { nextClass(d.slots, byId, now) }.getOrDefault(null to false)
        if (next != null) {
            val name = next.course.nama
            lines += when {
                live -> "Sekarang kuliah $name. Jangan lupa presensi!"
                next.start.toLocalDate() == now.toLocalDate() -> "Kuliah berikutnya $name, jam ${next.start.format(hm)}."
                else -> "Kuliah berikutnya ${dayName(next.start.toLocalDate()).lowercase()}: $name."
            }
        }
        val soon = d.tasks.count { t ->
            val dl = t.deadline
            t.submittedAt == null && dl != null && dl - nowMs in 0..86_400_000L
        }
        if (soon > 0) lines += "Ada $soon tugas yang tenggatnya kurang dari sehari. Semangat!"
        val open = runCatching { todoItems(d, now).count { !it.done } }.getOrDefault(0)
        if (open > 0) lines += "Masih ada $open to-do. Satu-satu saja."

        lines += when (pose) {
            Pose.Tidur -> "Zzz… lima menit lagi."
            Pose.Panik -> "Tarik napas. Kerjakan yang tenggatnya paling dekat dulu."
            Pose.Mikir -> "Hmm… lagi mikir. Kalau buntu, tanya AI saja."
            Pose.Senang, Pose.Hadir -> "Yay! Hari yang bagus."
            Pose.Alarm -> "Kring! Bangun, bangun!"
            Pose.Baca -> "Lagi baca materi. Mau ikut?"
            Pose.Normal -> "Halo! Aku Blek."
        }
        lines += listOf(
            "Jangan lupa minum air.",
            "Sudah istirahatkan mata belum?",
            "Ketuk lagi kalau bosan.",
        )
        if (taps > 0 && taps % 7 == 0) return "Hei, geli!"
        return lines[(taps - 1).coerceAtLeast(0) % lines.size]
    }
}
