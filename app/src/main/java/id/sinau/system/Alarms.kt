package id.sinau.system

import android.Manifest
import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import id.sinau.AlarmActivity
import id.sinau.R
import id.sinau.WIB
import id.sinau.container
import id.sinau.ui.AppData
import id.sinau.ui.classesOn
import id.sinau.ui.dayName
import id.sinau.ui.hm
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import java.time.Instant
import java.time.LocalTime
import java.time.ZonedDateTime

/** Alarm buatan sendiri: berulang per hari (days 1=Sen..7=Min) atau sekali pada waktu tertentu (at). */
data class CustomAlarm(
    val id: Long,
    val label: String,
    val hour: Int,
    val minute: Int,
    val days: Set<Int> = emptySet(),
    val at: Long? = null,
    val enabled: Boolean = true,
)

/** Satu alarm yang akan berbunyi. `target` = tujuan saat dibuka ("home", "task:<id>", "exam:<id>"). */
data class PlannedAlarm(val key: String, val at: Long, val title: String, val text: String, val kind: String, val target: String)

/** Pengaturan alarm otomatis dari jadwal ETHOL. Semua lead time dalam menit. */
data class AlarmPrefs(
    val firstClass: Boolean = false,
    val firstLead: Int = 60,
    val eachClass: Boolean = false,
    val eachLead: Int = 10,
    val deadline: Boolean = true,
    val deadlineLead: Int = 180,
    val exam: Boolean = true,
    val examLead: Int = 60,
)

/**
 * Alarm Sinau memakai AlarmManager.setAlarmClock: tepat waktu, tetap jalan saat HP tidur,
 * dan tidak ditunda penghemat baterai seperti WorkManager. Bunyi memakai suara alarm HP,
 * berulang sampai dimatikan/ditunda, plus layar penuh di layar kunci.
 */
object Alarms {
    const val CHANNEL = "alarm_v1"
    private const val ACTION_FIRE = "id.sinau.ALARM_FIRE"
    const val ACTION_SNOOZE = "id.sinau.ALARM_SNOOZE"
    const val ACTION_DISMISS = "id.sinau.ALARM_DISMISS"
    const val SNOOZE_MIN = 5
    private const val HORIZON_DAYS = 7L

    private fun prefs(ctx: Context) = ctx.getSharedPreferences("sinau_alarm", Context.MODE_PRIVATE)

    // ---------- Pengaturan ----------

    fun load(ctx: Context): AlarmPrefs {
        val p = prefs(ctx)
        val d = AlarmPrefs()
        return AlarmPrefs(
            firstClass = p.getBoolean("first", d.firstClass), firstLead = p.getInt("firstLead", d.firstLead),
            eachClass = p.getBoolean("each", d.eachClass), eachLead = p.getInt("eachLead", d.eachLead),
            deadline = p.getBoolean("deadline", d.deadline), deadlineLead = p.getInt("deadlineLead", d.deadlineLead),
            exam = p.getBoolean("exam", d.exam), examLead = p.getInt("examLead", d.examLead),
        )
    }

    fun save(ctx: Context, a: AlarmPrefs) {
        prefs(ctx).edit()
            .putBoolean("first", a.firstClass).putInt("firstLead", a.firstLead)
            .putBoolean("each", a.eachClass).putInt("eachLead", a.eachLead)
            .putBoolean("deadline", a.deadline).putInt("deadlineLead", a.deadlineLead)
            .putBoolean("exam", a.exam).putInt("examLead", a.examLead)
            .apply()
    }

    fun customList(ctx: Context): List<CustomAlarm> {
        val raw = prefs(ctx).getString("custom", "[]").orEmpty()
        val arr = runCatching { Json.parseToJsonElement(raw) as? JsonArray }.getOrNull() ?: return emptyList()
        return arr.mapNotNull { el ->
            val o = el as? JsonObject ?: return@mapNotNull null
            CustomAlarm(
                id = o.long("id") ?: return@mapNotNull null,
                label = o.str("label").orEmpty(),
                hour = o.int("hour") ?: 6,
                minute = o.int("minute") ?: 0,
                days = (o["days"] as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.intOrNull }?.toSet().orEmpty(),
                at = o.long("at"),
                enabled = (o["enabled"] as? JsonPrimitive)?.booleanOrNull ?: true,
            )
        }
    }

    fun saveCustom(ctx: Context, list: List<CustomAlarm>) {
        val arr = buildJsonArray {
            list.forEach { c ->
                addJsonObject {
                    put("id", c.id)
                    put("label", c.label)
                    put("hour", c.hour)
                    put("minute", c.minute)
                    putJsonArray("days") { c.days.sorted().forEach { add(JsonPrimitive(it)) } }
                    c.at?.let { put("at", it) }
                    put("enabled", c.enabled)
                }
            }
        }
        prefs(ctx).edit().putString("custom", arr.toString()).apply()
    }

    fun skipped(ctx: Context): Set<String> = prefs(ctx).getStringSet("skip", emptySet()).orEmpty()

    fun toggleSkip(ctx: Context, key: String) {
        val s = skipped(ctx).toMutableSet()
        if (!s.add(key)) s.remove(key)
        if (s.size > 200) s.clear()
        prefs(ctx).edit().putStringSet("skip", s).apply()
    }

    // ---------- Perencanaan ----------

    fun plan(ctx: Context, d: AppData, now: ZonedDateTime = ZonedDateTime.now(WIB)): List<PlannedAlarm> {
        val a = load(ctx)
        val nowMs = now.toInstant().toEpochMilli()
        val until = now.plusDays(HORIZON_DAYS + 1).toInstant().toEpochMilli()
        val out = mutableListOf<PlannedAlarm>()
        val today = now.toLocalDate()
        for (i in 0..HORIZON_DAYS) {
            val date = today.plusDays(i)
            val classes = classesOn(date, d.slots, d.byId)
            if (a.firstClass && classes.isNotEmpty()) {
                val c = classes.first()
                out += PlannedAlarm(
                    "pertama-$date", c.start.minusMinutes(a.firstLead.toLong()).toInstant().toEpochMilli(),
                    "Kuliah pertama ${c.start.format(hm)}",
                    listOfNotNull(c.course.nama, c.slot.room).joinToString(" · "),
                    "kuliah", "home",
                )
            }
            if (a.eachClass) classes.forEach { c ->
                out += PlannedAlarm(
                    "kuliah-${c.course.id}-$date-${c.start.format(hm)}",
                    c.start.minusMinutes(a.eachLead.toLong()).toInstant().toEpochMilli(),
                    "${c.course.nama} ${a.eachLead} menit lagi",
                    listOfNotNull("Mulai ${c.start.format(hm)}", c.slot.room).joinToString(" · "),
                    "kuliah", "home",
                )
            }
        }
        if (a.deadline) d.tasks.forEach { t ->
            val dl = t.deadline ?: return@forEach
            if (t.submittedAt != null || t.grade != null) return@forEach
            out += PlannedAlarm(
                "deadline-${t.id}-${a.deadlineLead}", dl - a.deadlineLead * 60_000L,
                "Deadline: ${t.title}",
                listOfNotNull(d.byId[t.courseId]?.nama, "batas ${at(dl).format(hm)}").joinToString(" · "),
                "deadline", "task:${t.id}",
            )
        }
        if (a.exam) d.exams.forEach { e ->
            val st = e.start ?: return@forEach
            out += PlannedAlarm(
                "ujian-${e.id}-${a.examLead}", st - a.examLead * 60_000L,
                (if (e.jenis == 2) "UAS " else "UTS ") + (d.byId[e.courseId]?.nama ?: ""),
                listOfNotNull("Mulai ${at(st).format(hm)}", e.room).joinToString(" · "),
                "ujian", "exam:${e.id}",
            )
        }
        customList(ctx).filter { it.enabled }.forEach { c -> out += customOccurrences(c, now) }
        // To-do yang diminta pakai alarm: berbunyi saat tenggatnya (dikurangi jeda deadline).
        id.sinau.data.Planner.state.value.todos.filter { it.alarm && !it.done }.forEach { t ->
            val due = t.due ?: return@forEach
            out += PlannedAlarm(
                "todo-${t.id}", due - a.deadlineLead * 60_000L, "To-do: ${t.title}",
                listOfNotNull(t.courseId?.let { d.byId[it]?.nama }, "tenggat ${at(due).format(hm)}").joinToString(" · "),
                "deadline", "tugas",
            )
        }
        val skip = skipped(ctx)
        return out.filter { it.at in (nowMs + 5_000)..until && it.key !in skip }
            .distinctBy { it.key }.sortedBy { it.at }.take(48)
    }

    private fun customOccurrences(c: CustomAlarm, now: ZonedDateTime): List<PlannedAlarm> {
        val label = c.label.ifBlank { "Alarm" }
        c.at?.let { ms -> return listOf(PlannedAlarm("custom-${c.id}", ms, label, "Alarm sekali", "custom", "alarms")) }
        val time = LocalTime.of(c.hour.coerceIn(0, 23), c.minute.coerceIn(0, 59))
        return (0..HORIZON_DAYS).mapNotNull { i ->
            val date = now.toLocalDate().plusDays(i)
            if (c.days.isNotEmpty() && date.dayOfWeek.value !in c.days) return@mapNotNull null
            val t = date.atTime(time).atZone(WIB)
            if (!t.isAfter(now)) return@mapNotNull null
            PlannedAlarm("custom-${c.id}-$date", t.toInstant().toEpochMilli(), label,
                if (c.days.isEmpty()) "Alarm sekali" else "Alarm rutin", "custom", "alarms")
        }.let { if (c.days.isEmpty()) it.take(1) else it }
    }

    private fun at(ms: Long) = Instant.ofEpochMilli(ms).atZone(WIB)

    // ---------- Penjadwalan ----------

    fun canExact(ctx: Context): Boolean =
        Build.VERSION.SDK_INT < 31 || ctx.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()

    fun canFullScreen(ctx: Context): Boolean =
        Build.VERSION.SDK_INT < 34 || ctx.getSystemService(NotificationManager::class.java).canUseFullScreenIntent()

    fun exactSettingsIntent(ctx: Context): Intent =
        if (Build.VERSION.SDK_INT >= 31) Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:${ctx.packageName}"))
        else Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${ctx.packageName}"))

    fun fullScreenSettingsIntent(ctx: Context): Intent =
        if (Build.VERSION.SDK_INT >= 34) Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, Uri.parse("package:${ctx.packageName}"))
        else Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${ctx.packageName}"))

    private fun fireIntent(ctx: Context, a: PlannedAlarm): Intent =
        Intent(ctx, AlarmReceiver::class.java)
            .setAction(ACTION_FIRE)
            .setData(Uri.parse("sinau-alarm://${Uri.encode(a.key)}"))
            .putExtra("key", a.key).putExtra("title", a.title).putExtra("text", a.text)
            .putExtra("kind", a.kind).putExtra("target", a.target).putExtra("at", a.at)

    private fun cancelKey(ctx: Context, key: String) {
        val i = Intent(ctx, AlarmReceiver::class.java).setAction(ACTION_FIRE).setData(Uri.parse("sinau-alarm://${Uri.encode(key)}"))
        PendingIntent.getBroadcast(ctx, 0, i, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_NO_CREATE)?.let {
            ctx.getSystemService(AlarmManager::class.java).cancel(it)
            it.cancel()
        }
    }

    private fun schedule(ctx: Context, a: PlannedAlarm) {
        val am = ctx.getSystemService(AlarmManager::class.java)
        val pi = PendingIntent.getBroadcast(ctx, 0, fireIntent(ctx, a), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        try {
            if (canExact(ctx)) am.setAlarmClock(AlarmManager.AlarmClockInfo(a.at, Launch.pending(ctx, "alarms", 9_001)), pi)
            else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, a.at, pi)
        } catch (e: SecurityException) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, a.at, pi)
        }
    }

    /** Hitung ulang semua alarm 7 hari ke depan; alarm lama yang tidak relevan dibatalkan. */
    @Synchronized
    fun apply(ctx: Context, list: List<PlannedAlarm>) {
        val p = prefs(ctx)
        val old = p.getStringSet("scheduled", emptySet()).orEmpty()
        val keys = list.map { it.key }.toSet()
        (old - keys).forEach { cancelKey(ctx, it) }
        list.forEach { schedule(ctx, it) }
        p.edit().putStringSet("scheduled", keys).apply()
    }

    suspend fun reschedule(ctx: Context) {
        val d = ctx.container.repo.snapshot()
        apply(ctx, plan(ctx, d))
        runCatching { QuietMode.reschedule(ctx, d) }
        runCatching { Routine.reschedule(ctx, d) }
        runCatching { Weekly.schedule(ctx) }
        runCatching { NextWidget.refresh(ctx) }
        runCatching { TodoWidget.refresh(ctx) }
    }

    fun rescheduleAsync(ctx: Context) {
        val app = ctx.applicationContext
        CoroutineScope(Dispatchers.IO).launch { runCatching { reschedule(app) } }
    }

    /** Tunda: alarm sekali beberapa menit lagi (tidak ikut dibatalkan saat jadwal dihitung ulang). */
    fun snooze(ctx: Context, title: String, text: String, kind: String, target: String, minutes: Int = SNOOZE_MIN) {
        val at = System.currentTimeMillis() + minutes * 60_000L
        schedule(ctx, PlannedAlarm("tunda-$at", at, title, text, kind, target))
    }

    /** Alarm uji 10 detik lagi, untuk memastikan izin & suara di HP ini. */
    fun test(ctx: Context) {
        val at = System.currentTimeMillis() + 10_000L
        schedule(ctx, PlannedAlarm("tes-$at", at, "Tes alarm Sinau", "Kalau ini bunyi, alarm sudah siap.", "custom", "alarms"))
    }

    // ---------- Bunyi ----------

    /** Kanal notifikasi alarm SENYAP: suara & getar diputar sendiri oleh [AlarmRingService]. */
    const val RING_CHANNEL = "alarm_ring_v2"

    fun createChannel(ctx: Context) {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(RING_CHANNEL) == null) {
            nm.createNotificationChannel(
                NotificationChannel(RING_CHANNEL, "Alarm berbunyi", NotificationManager.IMPORTANCE_HIGH).apply {
                    description = "Layar alarm yang sedang berbunyi (suara & getar diatur di Sinau → Alarm)"
                    setSound(null, null)
                    enableVibration(false)
                    lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                },
            )
        }
        if (nm.getNotificationChannel(CHANNEL) != null) return
        val sound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
        val ch = NotificationChannel(CHANNEL, "Alarm (cadangan)", NotificationManager.IMPORTANCE_HIGH).apply {
            description = "Dipakai bila layanan alarm tidak bisa dimulai"
            setSound(
                sound,
                AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build(),
            )
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 900, 500, 900, 500, 900)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }
        nm.createNotificationChannel(ch)
    }

    fun notifId(key: String) = 700_000 + (key.hashCode() and 0xFFFFF)

    // ---------- Pilihan bunyi ----------

    fun vibrateOnly(ctx: Context) = prefs(ctx).getBoolean("getar", false)
    fun setVibrateOnly(ctx: Context, v: Boolean) = prefs(ctx).edit().putBoolean("getar", v).apply()
    fun useClockApp(ctx: Context) = prefs(ctx).getBoolean("jamhp", false)
    fun setUseClockApp(ctx: Context, v: Boolean) = prefs(ctx).edit().putBoolean("jamhp", v).apply()

    /** Volume alarm HP (0 = alarm tidak akan terdengar). */
    fun alarmVolume(ctx: Context): Int =
        runCatching { ctx.getSystemService(android.media.AudioManager::class.java).getStreamVolume(android.media.AudioManager.STREAM_ALARM) }.getOrDefault(1)

    /**
     * Pasang alarm yang sama di app Jam bawaan HP (cadangan kalau HP mematikan Sinau di latar).
     * Sekali: hanya untuk waktu ≤ 24 jam lagi (app Jam memasang jam itu pada kemunculan berikutnya).
     * Rutin: [days] = 1 (Senin) .. 7 (Minggu).
     */
    fun setInClockApp(ctx: Context, label: String, hour: Int, minute: Int, days: Set<Int> = emptySet()): Boolean {
        val i = Intent(android.provider.AlarmClock.ACTION_SET_ALARM)
            .putExtra(android.provider.AlarmClock.EXTRA_HOUR, hour)
            .putExtra(android.provider.AlarmClock.EXTRA_MINUTES, minute)
            .putExtra(android.provider.AlarmClock.EXTRA_MESSAGE, label.ifBlank { "Sinau" }.take(60))
            .putExtra(android.provider.AlarmClock.EXTRA_VIBRATE, true)
            .putExtra(android.provider.AlarmClock.EXTRA_SKIP_UI, true)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (days.isNotEmpty()) {
            // java.util.Calendar: Minggu = 1, Senin = 2, ...
            val cal = ArrayList(days.map { d -> if (d == 7) java.util.Calendar.SUNDAY else d + 1 })
            i.putExtra(android.provider.AlarmClock.EXTRA_DAYS, cal)
        }
        return runCatching { ctx.startActivity(i) }.isSuccess
    }

    fun buildRing(ctx: Context, key: String, title: String, text: String, kind: String, target: String, channel: String): Notification {
        val id = notifId(key)
        fun extras(i: Intent) = i.putExtra("key", key).putExtra("title", title).putExtra("text", text)
            .putExtra("kind", kind).putExtra("target", target).putExtra("notifId", id)
        val full = PendingIntent.getActivity(
            ctx, id, extras(Intent(ctx, AlarmActivity::class.java)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_USER_ACTION),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val snooze = PendingIntent.getBroadcast(
            ctx, id + 1, extras(Intent(ctx, AlarmActionReceiver::class.java).setAction(ACTION_SNOOZE)),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val dismiss = PendingIntent.getBroadcast(
            ctx, id + 2, extras(Intent(ctx, AlarmActionReceiver::class.java).setAction(ACTION_DISMISS)),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        return NotificationCompat.Builder(ctx, channel)
            .setSmallIcon(R.drawable.ic_stat_blek)
            .setContentTitle(title)
            .setContentText(text)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setFullScreenIntent(full, true)
            .setContentIntent(full)
            .addAction(0, "Tunda $SNOOZE_MIN mnt", snooze)
            .addAction(0, "Matikan", dismiss)
            .setTimeoutAfter(10 * 60_000L)
            .build()
    }

    /** Bunyikan alarm lewat [AlarmRingService]; kalau sistem menolak, pakai notifikasi bersuara sebagai cadangan. */
    @SuppressLint("MissingPermission")
    fun ring(ctx: Context, key: String, title: String, text: String, kind: String, target: String) {
        createChannel(ctx)
        val svc = Intent(ctx, AlarmRingService::class.java)
            .putExtra("key", key).putExtra("title", title).putExtra("text", text)
            .putExtra("kind", kind).putExtra("target", target)
        val started = runCatching { ContextCompat.startForegroundService(ctx, svc) }.isSuccess
        if (started) return
        val n = buildRing(ctx, key, title, text, kind, target, CHANNEL)
        // Bunyi diulang terus sampai notifikasi ditutup (seperti alarm jam).
        n.flags = n.flags or Notification.FLAG_INSISTENT
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        NotificationManagerCompat.from(ctx).notify(notifId(key), n)
    }

    fun stop(ctx: Context, notifId: Int) {
        runCatching { ctx.stopService(Intent(ctx, AlarmRingService::class.java)) }
        NotificationManagerCompat.from(ctx).cancel(notifId)
    }

    fun describe(a: PlannedAlarm, now: ZonedDateTime): String {
        val t = at(a.at)
        val day = when (t.toLocalDate()) {
            now.toLocalDate() -> "Hari ini"
            now.toLocalDate().plusDays(1) -> "Besok"
            else -> dayName(t.toLocalDate())
        }
        return "$day ${t.format(hm)}"
    }

    private fun JsonObject.str(k: String) = (this[k] as? JsonPrimitive)?.contentOrNull
    private fun JsonObject.int(k: String) = (this[k] as? JsonPrimitive)?.intOrNull
    private fun JsonObject.long(k: String) = (this[k] as? JsonPrimitive)?.longOrNull
}

/** Dipicu AlarmManager saat waktunya tiba. */
class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val key = intent.getStringExtra("key") ?: return
        Alarms.ring(
            context, key,
            intent.getStringExtra("title").orEmpty(), intent.getStringExtra("text").orEmpty(),
            intent.getStringExtra("kind").orEmpty(), intent.getStringExtra("target") ?: "home",
        )
        Alarms.rescheduleAsync(context)
    }
}

/** Tombol "Tunda" dan "Matikan" di notifikasi alarm. */
class AlarmActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        Alarms.stop(context, intent.getIntExtra("notifId", 0))
        if (intent.action == Alarms.ACTION_SNOOZE) {
            Alarms.snooze(
                context, intent.getStringExtra("title").orEmpty(), intent.getStringExtra("text").orEmpty(),
                intent.getStringExtra("kind").orEmpty(), intent.getStringExtra("target") ?: "home",
            )
        }
    }
}

/** Alarm hilang saat HP restart/app diperbarui/jam diubah: jadwalkan ulang. */
class AlarmBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                Alarms.reschedule(context.applicationContext)
            } catch (e: Exception) {
                // dicoba lagi saat app dibuka atau worker berikutnya
            } finally {
                pending.finish()
            }
        }
    }
}
