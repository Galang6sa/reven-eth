package id.sinau.system

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import id.sinau.R
import id.sinau.WIB
import id.sinau.container
import id.sinau.data.CourseInfo
import id.sinau.ui.AppData
import id.sinau.ui.ClassItem
import id.sinau.ui.classesOn
import id.sinau.ui.dayName
import id.sinau.ui.hm
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZonedDateTime

/**
 * Rutinitas harian:
 * - Notifikasi kuliah berlangsung (menetap selama kuliah: hitung mundur, ruang, tombol presensi & catatan).
 * - Saran jam tidur (malam sebelum hari kuliah) dengan tombol pasang alarm bangun.
 * - Checklist sebelum berangkat (barang bawaan matkul hari itu).
 */
object Routine {
    private const val CH_LIVE = "kuliah_live_v1"
    private const val CH_DAILY = "rutin_v1"
    const val A_LIVE = "id.sinau.RUTIN_KULIAH"
    const val A_BED = "id.sinau.RUTIN_TIDUR"
    const val A_WAKE = "id.sinau.RUTIN_PASANG_BANGUN"
    const val A_CHECK = "id.sinau.RUTIN_CHECKLIST"
    const val N_LIVE = 881_000
    const val N_BED = 882_001
    const val N_CHECK = 882_002

    data class Prefs(
        val live: Boolean = true,
        val bedtime: Boolean = false,
        val checklist: Boolean = true,
        val travelMin: Int = 45,
        val prepMin: Int = 45,
        val sleepMin: Int = 450,
    )

    private fun prefs(ctx: Context) = ctx.getSharedPreferences("sinau_rutin", Context.MODE_PRIVATE)

    fun load(ctx: Context): Prefs {
        val p = prefs(ctx)
        val d = Prefs()
        return Prefs(
            p.getBoolean("live", d.live), p.getBoolean("bed", d.bedtime), p.getBoolean("check", d.checklist),
            p.getInt("travel", d.travelMin), p.getInt("prep", d.prepMin), p.getInt("sleep", d.sleepMin),
        )
    }

    fun save(ctx: Context, v: Prefs) {
        prefs(ctx).edit().putBoolean("live", v.live).putBoolean("bed", v.bedtime).putBoolean("check", v.checklist)
            .putInt("travel", v.travelMin).putInt("prep", v.prepMin).putInt("sleep", v.sleepMin).apply()
    }

    private fun intent(ctx: Context, action: String, key: String) =
        Intent(ctx, RoutineReceiver::class.java).setAction(action).setData(Uri.parse("sinau-rutin://$key"))

    private fun pi(ctx: Context, i: Intent) =
        PendingIntent.getBroadcast(ctx, 0, i, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

    private fun at(ctx: Context, ms: Long, p: PendingIntent) {
        val am = ctx.getSystemService(AlarmManager::class.java)
        runCatching {
            if (Alarms.canExact(ctx)) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, ms, p)
            else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, ms, p)
        }
    }

    /** Hari kuliah berikutnya setelah [after] (maks 7 hari), beserta kuliah pertamanya. */
    private fun firstClassAfter(d: AppData, after: ZonedDateTime): ClassItem? {
        for (i in 0L..7L) {
            val c = classesOn(after.toLocalDate().plusDays(i), d.slots, d.byId).firstOrNull { it.start.isAfter(after) }
            if (c != null) return c
        }
        return null
    }

    /** Dipanggil setiap jadwal/alarm dihitung ulang. */
    fun reschedule(ctx: Context, d: AppData) {
        val am = ctx.getSystemService(AlarmManager::class.java)
        val store = prefs(ctx)
        store.getStringSet("keys", emptySet()).orEmpty().forEach { k ->
            val (action, key) = k.split('|', limit = 2).let { it[0] to it.getOrElse(1) { "" } }
            PendingIntent.getBroadcast(ctx, 0, intent(ctx, action, key), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_NO_CREATE)
                ?.let { am.cancel(it); it.cancel() }
        }
        val p = load(ctx)
        val now = ZonedDateTime.now(WIB)
        val nowMs = now.toInstant().toEpochMilli()
        val keys = mutableSetOf<String>()

        if (p.live) {
            (0L..1L).flatMap { classesOn(now.toLocalDate().plusDays(it), d.slots, d.byId) }.forEach { c ->
                val s = c.start.toInstant().toEpochMilli()
                val e = c.end.toInstant().toEpochMilli()
                if (e <= nowMs) return@forEach
                val key = "${c.course.id}-$s"
                val i = intent(ctx, A_LIVE, key).putExtra("id", c.course.id).putExtra("name", c.course.nama)
                    .putExtra("room", c.slot.room).putExtra("start", s).putExtra("end", e)
                if (s > nowMs) {
                    at(ctx, s, pi(ctx, i))
                    keys += "$A_LIVE|$key"
                } else {
                    showLive(ctx, c.course.id, c.course.nama, c.slot.room, s, e)
                }
            }
        }
        val next = firstClassAfter(d, now.plusHours(3))
        if (next != null) {
            val leave = next.start.minusMinutes(p.travelMin.toLong())
            val wake = leave.minusMinutes(p.prepMin.toLong())
            if (p.bedtime) {
                val bed = wake.minusMinutes(p.sleepMin.toLong())
                val notify = bed.minusMinutes(30).toInstant().toEpochMilli()
                if (notify > nowMs) {
                    val key = "bed-${next.start.toLocalDate()}"
                    at(ctx, notify, pi(ctx, intent(ctx, A_BED, key)
                        .putExtra("wake", wake.toInstant().toEpochMilli()).putExtra("bed", bed.toInstant().toEpochMilli())
                        .putExtra("name", next.course.nama).putExtra("start", next.start.toInstant().toEpochMilli())))
                    keys += "$A_BED|$key"
                }
            }
            if (p.checklist) {
                val notify = leave.minusMinutes(15).toInstant().toEpochMilli()
                if (notify > nowMs) {
                    val key = "check-${next.start.toLocalDate()}"
                    at(ctx, notify, pi(ctx, intent(ctx, A_CHECK, key).putExtra("day", next.start.toLocalDate().toString())
                        .putExtra("leave", leave.toInstant().toEpochMilli())))
                    keys += "$A_CHECK|$key"
                }
            }
        }
        store.edit().putStringSet("keys", keys).apply()
    }

    /** Barang bawaan untuk semua kuliah pada [day]. */
    fun bring(d: AppData, day: LocalDate): List<Pair<String, String>> =
        classesOn(day, d.slots, d.byId).flatMap { c -> CourseInfo.get(c.course.id).bawa.map { it to c.course.nama } }
            .distinctBy { it.first.lowercase() }

    private fun channels(ctx: Context) {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(CH_LIVE) == null) {
            nm.createNotificationChannel(NotificationChannel(CH_LIVE, "Kuliah berlangsung", NotificationManager.IMPORTANCE_LOW).apply {
                description = "Notifikasi menetap selama kuliah: sisa waktu, ruang, tombol presensi"
            })
        }
        if (nm.getNotificationChannel(CH_DAILY) == null) {
            nm.createNotificationChannel(NotificationChannel(CH_DAILY, "Rutinitas harian", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "Saran jam tidur dan checklist sebelum berangkat"
            })
        }
    }

    private fun notify(ctx: Context, id: Int, n: android.app.Notification) {
        runCatching { NotificationManagerCompat.from(ctx).notify(id, n) }
    }

    fun showLive(ctx: Context, courseId: Int, name: String, room: String?, start: Long, end: Long) {
        val now = System.currentTimeMillis()
        if (end <= now) return
        channels(ctx)
        val endText = Instant.ofEpochMilli(end).atZone(WIB).format(hm)
        val n = NotificationCompat.Builder(ctx, CH_LIVE)
            .setSmallIcon(R.drawable.ic_stat_blek)
            .setContentTitle(name)
            .setContentText(listOfNotNull(room, "selesai $endText").joinToString(" · "))
            .setOngoing(true)
            .setSilent(true)
            .setWhen(end)
            .setShowWhen(true)
            .setUsesChronometer(true)
            .setChronometerCountDown(true)
            .setTimeoutAfter(end - now)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setContentIntent(Launch.pending(ctx, "course:$courseId", 40))
            .addAction(0, "Presensi", Launch.pending(ctx, "presensi", 41))
            .addAction(0, "Catatan", Launch.pending(ctx, "course:$courseId", 42))
            .build()
        notify(ctx, N_LIVE, n)
    }

    fun showBedtime(ctx: Context, wake: Long, bed: Long, name: String, start: Long) {
        channels(ctx)
        val w = Instant.ofEpochMilli(wake).atZone(WIB)
        val b = Instant.ofEpochMilli(bed).atZone(WIB)
        val s = Instant.ofEpochMilli(start).atZone(WIB)
        val set = PendingIntent.getBroadcast(
            ctx, 2, Intent(ctx, RoutineReceiver::class.java).setAction(A_WAKE).putExtra("wake", wake).putExtra("name", name),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val n = NotificationCompat.Builder(ctx, CH_DAILY)
            .setSmallIcon(R.drawable.ic_stat_blek)
            .setContentTitle("Tidur jam ${b.format(hm)} ya")
            .setContentText("Besok $name ${s.format(hm)}. Bangun ${w.format(hm)} biar tidak buru-buru.")
            .setStyle(NotificationCompat.BigTextStyle().bigText(
                "Kuliah pertama: $name, ${dayName(s.toLocalDate())} ${s.format(hm)}.\n" +
                    "Bangun ${w.format(hm)} (siap-siap + perjalanan), tidur ${b.format(hm)} supaya tidurnya cukup.",
            ))
            .setAutoCancel(true)
            .addAction(0, "Pasang alarm ${w.format(hm)}", set)
            .setContentIntent(Launch.pending(ctx, "alarms", 43))
            .build()
        notify(ctx, N_BED, n)
    }

    fun showChecklist(ctx: Context, d: AppData, day: LocalDate, leave: Long) {
        val items = bring(d, day)
        if (items.isEmpty()) return
        channels(ctx)
        val l = Instant.ofEpochMilli(leave).atZone(WIB)
        val body = items.joinToString("\n") { (thing, course) -> "☐ $thing  ($course)" }
        val n = NotificationCompat.Builder(ctx, CH_DAILY)
            .setSmallIcon(R.drawable.ic_stat_blek)
            .setContentTitle("Berangkat ${l.format(hm)} · cek bawaan")
            .setContentText(items.joinToString(", ") { it.first })
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setAutoCancel(true)
            .setContentIntent(Launch.pending(ctx, "home", 44))
            .build()
        notify(ctx, N_CHECK, n)
    }
}

class RoutineReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Routine.A_LIVE -> Routine.showLive(
                context, intent.getIntExtra("id", 0), intent.getStringExtra("name").orEmpty(), intent.getStringExtra("room"),
                intent.getLongExtra("start", 0L), intent.getLongExtra("end", 0L),
            )
            Routine.A_BED -> Routine.showBedtime(
                context, intent.getLongExtra("wake", 0L), intent.getLongExtra("bed", 0L),
                intent.getStringExtra("name").orEmpty(), intent.getLongExtra("start", 0L),
            )
            Routine.A_WAKE -> {
                val wake = intent.getLongExtra("wake", 0L)
                if (wake > System.currentTimeMillis()) {
                    val z = Instant.ofEpochMilli(wake).atZone(WIB)
                    val list = Alarms.customList(context) +
                        CustomAlarm(System.currentTimeMillis(), "Bangun, kuliah ${intent.getStringExtra("name").orEmpty()}", z.hour, z.minute, emptySet(), wake)
                    Alarms.saveCustom(context, list)
                    Alarms.rescheduleAsync(context)
                }
                NotificationManagerCompat.from(context).cancel(Routine.N_BED)
            }
            Routine.A_CHECK -> {
                val pending = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        val day = runCatching { LocalDate.parse(intent.getStringExtra("day")) }.getOrNull() ?: return@launch
                        Routine.showChecklist(context, context.container.repo.snapshot(), day, intent.getLongExtra("leave", 0L))
                    } catch (e: Exception) {
                        // lewati
                    } finally {
                        pending.finish()
                    }
                }
            }
        }
    }
}
