package id.sinau.data

import android.content.Context
import java.time.LocalDate

/**
 * Libur nasional & cuti bersama Indonesia (SKB 3 Menteri 2026 dan 2027).
 * Kuliah pada tanggal libur otomatis ditiadakan di jadwal, alarm, mode senyap, widget, dan kalender.
 * Cuti bersama hanya ikut libur kalau diaktifkan (kampus bisa tetap kuliah).
 */
object Holidays {
    private val nasional = mapOf(
        // 2026
        "2026-01-01" to "Tahun Baru Masehi", "2026-01-16" to "Isra Mikraj", "2026-02-17" to "Tahun Baru Imlek",
        "2026-03-19" to "Hari Suci Nyepi", "2026-03-21" to "Idulfitri", "2026-03-22" to "Idulfitri",
        "2026-04-03" to "Wafat Yesus Kristus", "2026-04-05" to "Paskah", "2026-05-01" to "Hari Buruh",
        "2026-05-14" to "Kenaikan Yesus Kristus", "2026-05-27" to "Iduladha", "2026-05-31" to "Waisak",
        "2026-06-01" to "Hari Lahir Pancasila", "2026-06-16" to "Tahun Baru Islam", "2026-08-17" to "Hari Kemerdekaan",
        "2026-08-25" to "Maulid Nabi", "2026-12-25" to "Natal",
        // 2027
        "2027-01-01" to "Tahun Baru Masehi", "2027-01-05" to "Isra Mikraj", "2027-02-06" to "Tahun Baru Imlek",
        "2027-03-08" to "Hari Suci Nyepi", "2027-03-10" to "Idulfitri", "2027-03-11" to "Idulfitri",
        "2027-03-26" to "Wafat Yesus Kristus", "2027-03-28" to "Paskah", "2027-05-01" to "Hari Buruh",
        "2027-05-06" to "Kenaikan Yesus Kristus", "2027-05-17" to "Iduladha", "2027-05-20" to "Waisak",
        "2027-06-01" to "Hari Lahir Pancasila", "2027-06-06" to "Tahun Baru Islam", "2027-08-15" to "Maulid Nabi",
        "2027-08-17" to "Hari Kemerdekaan", "2027-12-25" to "Natal", "2027-12-26" to "Isra Mikraj",
    )
    private val cuti = mapOf(
        // 2026
        "2026-02-16" to "Cuti bersama Imlek", "2026-03-18" to "Cuti bersama Nyepi", "2026-03-20" to "Cuti bersama Idulfitri",
        "2026-03-23" to "Cuti bersama Idulfitri", "2026-03-24" to "Cuti bersama Idulfitri", "2026-05-15" to "Cuti bersama Kenaikan",
        "2026-05-28" to "Cuti bersama Iduladha", "2026-12-24" to "Cuti bersama Natal",
        // 2027
        "2027-02-05" to "Cuti bersama Imlek", "2027-03-09" to "Cuti bersama Idulfitri", "2027-03-12" to "Cuti bersama Idulfitri",
        "2027-03-15" to "Cuti bersama Idulfitri", "2027-03-25" to "Cuti bersama Wafat Yesus", "2027-05-18" to "Cuti bersama Iduladha",
        "2027-05-19" to "Cuti bersama Waisak", "2027-12-24" to "Cuti bersama Natal",
    )

    @Volatile var enabled = true
        private set
    @Volatile var includeCuti = false
        private set

    private fun prefs(ctx: Context) = ctx.getSharedPreferences("sinau_libur", Context.MODE_PRIVATE)

    fun init(ctx: Context) {
        val p = prefs(ctx)
        enabled = p.getBoolean("on", true)
        includeCuti = p.getBoolean("cuti", false)
    }

    fun set(ctx: Context, on: Boolean, withCuti: Boolean) {
        enabled = on
        includeCuti = withCuti
        prefs(ctx).edit().putBoolean("on", on).putBoolean("cuti", withCuti).apply()
    }

    /** Beberapa libur berikutnya mulai [from] (cuti bersama ditandai), untuk Pengaturan. */
    fun upcoming(from: LocalDate, n: Int = 3): List<Pair<LocalDate, String>> =
        (nasional.map { it.key to it.value } + cuti.map { it.key to "${it.value} (cuti bersama)" })
            .mapNotNull { (k, v) -> runCatching { LocalDate.parse(k) }.getOrNull()?.let { it to v } }
            .filter { !it.first.isBefore(from) }
            .sortedBy { it.first }
            .take(n)

    /** Nama hari libur/cuti pada [date] (apa pun pengaturannya), untuk ditampilkan. */
    fun name(date: LocalDate): String? = nasional[date.toString()] ?: cuti[date.toString()]

    /** Nama libur kalau kuliah pada [date] ditiadakan menurut pengaturan; null = kuliah seperti biasa. */
    fun off(date: LocalDate): String? {
        if (!enabled) return null
        val k = date.toString()
        return nasional[k] ?: if (includeCuti) cuti[k] else null
    }
}
