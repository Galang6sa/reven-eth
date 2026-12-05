package id.sinau.system

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.provider.Settings
import android.widget.RemoteViews
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import id.sinau.R
import id.sinau.WIB
import id.sinau.container
import id.sinau.data.Planner
import id.sinau.ui.AppData
import id.sinau.ui.allowanceOf
import id.sinau.ui.attendanceOf
import id.sinau.ui.classesOn
import id.sinau.ui.dayName
import id.sinau.ui.hm
import id.sinau.ui.nextClass
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.ZonedDateTime
import java.time.temporal.TemporalAdjusters

private fun exactOrNot(ctx: Context, at: Long, pi: PendingIntent) {
    val am = ctx.getSystemService(AlarmManager::class.java)
    runCatching {
        if (Alarms.canExact(ctx)) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
    }.onFailure { am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi) }
}

// =====================================================================
// Mode senyap otomatis saat kuliah
// =====================================================================

/**
 * Saat kuliah mulai HP dibuat getar (atau Jangan Ganggu bila diizinkan), saat selesai dikembalikan
 * ke mode sebelumnya. Selama aktif ada notifikasi dengan tombol "Akhiri sekarang", jadi HP tidak
 * pernah terjebak senyap. Mengikuti jadwal yang sudah diubah per minggu.
 */
object QuietMode {
    private const val CHANNEL = "senyap_v1"
    private const val NOTIF = 880_001
    const val ACTION_START = "id.sinau.SENYAP_MULAI"
    const val ACTION_END = "id.sinau.SENYAP_SELESAI"
    const val ACTION_STOP = "id.sinau.SENYAP_AKHIRI"

    private fun prefs(ctx: Context) = ctx.getSharedPreferences("sinau_senyap", Context.MODE_PRIVATE)
    fun isOn(ctx: Context) = prefs(ctx).getBoolean("on", false)
    fun setOn(ctx: Context, v: Boolean) {
        prefs(ctx).edit().putBoolean("on", v).apply()
        if (!v) end(ctx)
    }
    /** true = Jangan Ganggu (butuh izin), false = getar saja. */
    fun useDnd(ctx: Context) = prefs(ctx).getBoolean("dnd", false)
    fun setUseDnd(ctx: Context, v: Boolean) = prefs(ctx).edit().putBoolean("dnd", v).apply()
    fun hasDndAccess(ctx: Context) = ctx.getSystemService(NotificationManager::class.java).isNotificationPolicyAccessGranted
    fun dndSettings(): Intent = Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)

    private fun pi(ctx: Context, action: String, key: String, extra: Long = 0L, name: String = ""): PendingIntent =
        PendingIntent.getBroadcast(
            ctx, 0,
            Intent(ctx, QuietReceiver::class.java).setAction(action).setData(Uri.parse("sinau-senyap://$key"))
                .putExtra("until", extra).putExtra("name", name),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

    /** Jadwalkan mulai/selesai untuk kuliah 2 hari ke depan (dipanggil tiap jadwal/alarm dihitung ulang). */
    fun reschedule(ctx: Context, d: AppData) {
        val am = ctx.getSystemService(AlarmManager::class.java)
        val p = prefs(ctx)
        p.getStringSet("keys", emptySet()).orEmpty().forEach { k ->
            listOf(ACTION_START, ACTION_END).forEach { a ->
                PendingIntent.getBroadcast(
                    ctx, 0, Intent(ctx, QuietReceiver::class.java).setAction(a).setData(Uri.parse("sinau-senyap://$k")),
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_NO_CREATE,
                )?.let { am.cancel(it); it.cancel() }
            }
        }
        if (!isOn(ctx)) {
            p.edit().putStringSet("keys", emptySet()).apply()
            return
        }
        val now = ZonedDateTime.now(WIB)
        val nowMs = now.toInstant().toEpochMilli()
        // Kuliah berurutan (jeda ≤ 20 menit) digabung jadi satu blok senyap.
        val blocks = mutableListOf<Triple<Long, Long, String>>()
        (0L..1L).flatMap { classesOn(now.toLocalDate().plusDays(it), d.slots, d.byId) }.sortedBy { it.start }.forEach { c ->
            val s = c.start.toInstant().toEpochMilli()
            val e = c.end.toInstant().toEpochMilli()
            val last = blocks.lastOrNull()
            if (last != null && s - last.second <= 20 * 60_000L) blocks[blocks.lastIndex] = Triple(last.first, maxOf(last.second, e), last.third)
            else blocks += Triple(s, e, c.course.nama)
        }
        val keys = mutableSetOf<String>()
        blocks.filter { it.second > nowMs }.forEach { (s, e, name) ->
            val key = "b$s"
            keys += key
            if (s > nowMs) exactOrNot(ctx, s, pi(ctx, ACTION_START, key, e, name))
            else if (!isActive(ctx)) start(ctx, e, name)
            exactOrNot(ctx, e, pi(ctx, ACTION_END, key))
        }
        p.edit().putStringSet("keys", keys).apply()
    }

    private fun isActive(ctx: Context) = prefs(ctx).getBoolean("active", false)

    fun start(ctx: Context, until: Long, name: String) {
        if (!isOn(ctx) || isActive(ctx)) return
        val am = ctx.getSystemService(AudioManager::class.java)
        val nm = ctx.getSystemService(NotificationManager::class.java)
        val prevRinger = am.ringerMode
        val prevFilter = nm.currentInterruptionFilter
        val dnd = useDnd(ctx) && hasDndAccess(ctx)
        val ok = runCatching {
            if (dnd) {
                nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_PRIORITY)
            } else if (am.ringerMode == AudioManager.RINGER_MODE_NORMAL) {
                am.ringerMode = AudioManager.RINGER_MODE_VIBRATE
            }
            Unit
        }.isSuccess
        if (!ok) return
        prefs(ctx).edit().putBoolean("active", true).putInt("prevRinger", prevRinger).putInt("prevFilter", prevFilter)
            .putBoolean("usedDnd", dnd).apply()
        createChannel(ctx)
        val stop = PendingIntent.getBroadcast(
            ctx, 1, Intent(ctx, QuietReceiver::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val endText = java.time.Instant.ofEpochMilli(until).atZone(WIB).format(hm)
        val n = NotificationCompat.Builder(ctx, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_blek)
            .setContentTitle(if (dnd) "Jangan Ganggu selama kuliah" else "HP getar selama kuliah")
            .setContentText("$name · kembali normal $endText")
            .setOngoing(true)
            .setSilent(true)
            .addAction(0, "Akhiri sekarang", stop)
            .setContentIntent(Launch.pending(ctx, "home", 34))
            .build()
        runCatching { NotificationManagerCompat.from(ctx).notify(NOTIF, n) }
    }

    fun end(ctx: Context) {
        val p = prefs(ctx)
        if (!p.getBoolean("active", false)) return
        val am = ctx.getSystemService(AudioManager::class.java)
        val nm = ctx.getSystemService(NotificationManager::class.java)
        runCatching {
            if (p.getBoolean("usedDnd", false)) {
                if (nm.currentInterruptionFilter == NotificationManager.INTERRUPTION_FILTER_PRIORITY) {
                    nm.setInterruptionFilter(p.getInt("prevFilter", NotificationManager.INTERRUPTION_FILTER_ALL))
                }
            } else if (am.ringerMode == AudioManager.RINGER_MODE_VIBRATE) {
                // Hanya dikembalikan kalau pengguna tidak mengubahnya sendiri selama kuliah.
                am.ringerMode = p.getInt("prevRinger", AudioManager.RINGER_MODE_NORMAL)
            }
            Unit
        }
        p.edit().putBoolean("active", false).apply()
        NotificationManagerCompat.from(ctx).cancel(NOTIF)
    }

    private fun createChannel(ctx: Context) {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(CHANNEL) != null) return
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL, "Mode senyap kuliah", NotificationManager.IMPORTANCE_LOW).apply {
                description = "Tanda HP sedang disenyapkan selama kuliah"
            },
        )
    }
}

class QuietReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            QuietMode.ACTION_START -> QuietMode.start(context, intent.getLongExtra("until", 0L), intent.getStringExtra("name").orEmpty())
            QuietMode.ACTION_END, QuietMode.ACTION_STOP -> QuietMode.end(context)
        }
    }
}

// =====================================================================
// Ringkasan mingguan (Minggu 19.00)
// =====================================================================

object Weekly {
    private const val CHANNEL = "ringkasan_v1"
    private fun prefs(ctx: Context) = ctx.getSharedPreferences("sinau_mingguan", Context.MODE_PRIVATE)
    fun isOn(ctx: Context) = prefs(ctx).getBoolean("on", true)
    fun setOn(ctx: Context, v: Boolean) {
        prefs(ctx).edit().putBoolean("on", v).apply()
        schedule(ctx)
    }

    private fun pi(ctx: Context) = PendingIntent.getBroadcast(
        ctx, 0, Intent(ctx, WeeklyReceiver::class.java),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    fun schedule(ctx: Context) {
        val am = ctx.getSystemService(AlarmManager::class.java)
        if (!isOn(ctx)) {
            am.cancel(pi(ctx))
            return
        }
        val now = ZonedDateTime.now(WIB)
        var t = now.with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY)).withHour(19).withMinute(0).withSecond(0).withNano(0)
        if (!t.isAfter(now)) t = t.plusWeeks(1)
        // Tidak perlu tepat ke detik: boleh ditunda sedikit oleh sistem.
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, t.toInstant().toEpochMilli(), pi(ctx))
    }

    /** Isi ringkasan untuk Senin–Minggu berikutnya. */
    fun summary(d: AppData, now: ZonedDateTime): Pair<String, String> {
        val monday = now.toLocalDate().with(TemporalAdjusters.next(DayOfWeek.MONDAY))
        val days = (0L..6L).map { monday.plusDays(it) }
        val ws = monday.atStartOfDay(WIB).toInstant().toEpochMilli()
        val we = monday.plusDays(7).atStartOfDay(WIB).toInstant().toEpochMilli()
        val classes = days.associateWith { classesOn(it, d.slots, d.byId) }
        val tasks = d.tasks.filter { it.submittedAt == null && (it.deadline ?: -1L) in ws until we }.sortedBy { it.deadline }
        val exams = d.exams.filter { (it.start ?: -1L) in ws until we }
        val todos = Planner.state.value.todos.filter { !it.done && (it.due ?: -1L) in ws until we }
        val changes = Planner.state.value.changes.count { c -> days.any { it.toString() == c.date || it.toString() == c.newDate } }
        val busiest = days.maxByOrNull { day ->
            classes[day].orEmpty().size + tasks.count { java.time.Instant.ofEpochMilli(it.deadline ?: 0L).atZone(WIB).toLocalDate() == day }
        }
        val tight = d.courses.mapNotNull { c ->
            val att = attendanceOf(d.sessionsByCourse[c.id].orEmpty())
            if (att.total == 0) null else c.nama to allowanceOf(att).left
        }.minByOrNull { it.second }
        val total = classes.values.sumOf { it.size }
        val title = "Minggu depan: $total kuliah · ${tasks.size + todos.size} deadline" + (if (exams.isNotEmpty()) " · ${exams.size} ujian" else "")
        val lines = buildList {
            val busyN = busiest?.let { classes[it].orEmpty().size } ?: 0
            if (busiest != null && busyN > 0) add("Paling padat ${dayName(busiest)} ($busyN kuliah)")
            tasks.take(3).forEach { t ->
                val z = java.time.Instant.ofEpochMilli(t.deadline ?: 0L).atZone(WIB)
                add("• ${t.title} — ${dayName(z.toLocalDate(), short = true)} ${z.format(hm)}")
            }
            todos.take(2).forEach { add("• ${it.title} (to-do)") }
            if (exams.isNotEmpty()) add("Ujian: " + exams.joinToString { d.byId[it.courseId]?.nama ?: "ujian" })
            if (changes > 0) add("$changes perubahan jadwal minggu itu")
            if (tight != null && tight.second <= 2) {
                add(if (tight.second >= 0) "Jatah absen ${tight.first} tinggal ${tight.second}×" else "${tight.first} sudah lewat batas absen")
            }
        }
        return title to lines.joinToString("\n").ifBlank { "Belum ada kuliah atau deadline. Waktunya nyicil!" }
    }

    fun post(ctx: Context, d: AppData) {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(CHANNEL) == null) {
            nm.createNotificationChannel(NotificationChannel(CHANNEL, "Ringkasan mingguan", NotificationManager.IMPORTANCE_DEFAULT))
        }
        val (title, body) = summary(d, ZonedDateTime.now(WIB))
        val n = NotificationCompat.Builder(ctx, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_blek)
            .setContentTitle(title)
            .setContentText(body.lineSequence().firstOrNull().orEmpty())
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setAutoCancel(true)
            .setContentIntent(Launch.pending(ctx, "agenda", 35))
            .build()
        runCatching { NotificationManagerCompat.from(ctx).notify(880_002, n) }
    }
}

class WeeklyReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                Weekly.post(context, context.container.repo.snapshot())
            } catch (e: Exception) {
                // dicoba minggu depan
            } finally {
                Weekly.schedule(context)
                pending.finish()
            }
        }
    }
}

// =====================================================================
// Widget 2×2 "Kuliah berikutnya"
// =====================================================================

class NextWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                NextWidget.refresh(context.applicationContext)
            } catch (e: Exception) {
                // tetap tampilkan isi terakhir
            } finally {
                pending.finish()
            }
        }
    }
}

object NextWidget {
    suspend fun refresh(ctx: Context) {
        val mgr = AppWidgetManager.getInstance(ctx)
        val ids = mgr.getAppWidgetIds(ComponentName(ctx, NextWidgetProvider::class.java))
        if (ids.isEmpty()) return
        val d = ctx.container.repo.snapshot()
        mgr.updateAppWidget(ids, build(ctx, d, ZonedDateTime.now(WIB)))
        // Perbarui lagi tepat saat kuliah berikutnya mulai/selesai.
        val (c, live) = nextClass(d.slots, d.byId, ZonedDateTime.now(WIB))
        if (c != null) {
            val at = (if (live) c.end else c.start).toInstant().toEpochMilli() + 1_000L
            exactOrNot(
                ctx, at,
                PendingIntent.getBroadcast(
                    ctx, 0,
                    Intent(ctx, NextWidgetProvider::class.java).setAction(AppWidgetManager.ACTION_APPWIDGET_UPDATE)
                        .putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids),
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                ),
            )
        }
    }

    private fun build(ctx: Context, d: AppData, now: ZonedDateTime): RemoteViews {
        val v = RemoteViews(ctx.packageName, R.layout.widget_next)
        val (c, live) = nextClass(d.slots, d.byId, now)
        v.setOnClickPendingIntent(R.id.wn_root, Launch.pending(ctx, if (c != null) "course:${c.course.id}" else "home", 36))
        if (c == null) {
            v.setTextViewText(R.id.wn_label, "Kuliah")
            v.setTextViewText(R.id.wn_name, "Tidak ada jadwal")
            v.setTextViewText(R.id.wn_time, "7 hari ke depan kosong")
            v.setTextViewText(R.id.wn_count_label, "")
            v.setChronometer(R.id.wn_count, SystemClock.elapsedRealtime(), "", false)
            v.setImageViewResource(R.id.wn_blek, R.drawable.blek_tidur)
            return v
        }
        val day = when (c.start.toLocalDate()) {
            now.toLocalDate() -> "Hari ini"
            now.toLocalDate().plusDays(1) -> "Besok"
            else -> dayName(c.start.toLocalDate())
        }
        v.setTextViewText(R.id.wn_label, if (live) "Sedang kuliah" else "Kuliah berikutnya · $day")
        v.setTextViewText(R.id.wn_name, c.course.nama)
        v.setTextViewText(R.id.wn_time, "${c.start.format(hm)}–${c.end.format(hm)}" + (c.slot.room?.let { " · $it" } ?: ""))
        val target = (if (live) c.end else c.start).toInstant().toEpochMilli()
        val base = SystemClock.elapsedRealtime() + (target - System.currentTimeMillis())
        v.setChronometer(R.id.wn_count, base, null, true)
        if (Build.VERSION.SDK_INT >= 24) v.setChronometerCountDown(R.id.wn_count, true)
        v.setTextViewText(R.id.wn_count_label, if (live) "sampai selesai" else "lagi")
        v.setImageViewResource(R.id.wn_blek, if (live) R.drawable.blek_baca else R.drawable.blek_normal)
        return v
    }
}
