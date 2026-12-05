package id.sinau.work

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.service.quicksettings.TileService
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.*
import id.sinau.WIB
import id.sinau.container
import id.sinau.data.AuthExpired
import id.sinau.data.Course
import id.sinau.data.Notif
import id.sinau.data.PresensiStatus
import id.sinau.data.Repository
import id.sinau.data.Task
import id.sinau.system.CalendarSync
import id.sinau.system.Launch
import id.sinau.system.PresensiTileService
import id.sinau.system.SinauWidget
import id.sinau.system.snapshot
import id.sinau.ui.classesOn
import java.time.Duration
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit

/**
 * Tiap ±15 menit: notif ETHOL, pengingat deadline, cek presensi untuk kuliah hari ini,
 * sinkron penuh ringan tiap 6 jam, kalender sekali sehari, dan perbarui widget.
 */
class NotifWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        val ctx = applicationContext
        val c = ctx.container
        if (!c.cookies.hasSession()) return Result.success()
        val now = ZonedDateTime.now(WIB)
        return try {
            if (now.hour in 6..22 && BgSync.due(ctx)) {
                runCatching { c.repo.syncAll(); BgSync.mark(ctx) }
            }
            if (now.hour >= 6) c.repo.syncNotifs().forEach { Notifs.show(ctx, it) }
            Reminders.run(ctx, c.repo, now)
            PresensiWatch.run(ctx, c.repo, now)
            if (CalendarSync.isEnabled(ctx) && CalendarSync.hasPermission(ctx) && CalendarSync.due(ctx)) {
                runCatching { CalendarSync.sync(ctx, c.repo.snapshot()) }
            }
            runCatching { SinauWidget.refresh(ctx) }
            Result.success()
        } catch (e: AuthExpired) {
            Notifs.loginNeeded(ctx)
            Result.success()
        } catch (e: Exception) {
            Result.retry()
        }
    }

    companion object {
        fun schedule(ctx: Context) {
            val req = PeriodicWorkRequestBuilder<NotifWorker>(15, TimeUnit.MINUTES)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 5, TimeUnit.MINUTES)
                .build()
            WorkManager.getInstance(ctx).enqueueUniquePeriodicWork("ethol-notif", ExistingPeriodicWorkPolicy.KEEP, req)
        }
    }
}

/** Sinkron penuh di latar maksimal tiap 6 jam, supaya widget/pengingat tetap segar walau app jarang dibuka. */
private object BgSync {
    private fun prefs(ctx: Context) = ctx.getSharedPreferences("sinau_bg", Context.MODE_PRIVATE)
    fun due(ctx: Context) = System.currentTimeMillis() - prefs(ctx).getLong("full", 0L) > 6 * 3_600_000L
    fun mark(ctx: Context) = prefs(ctx).edit().putLong("full", System.currentTimeMillis()).apply()
}

class PresensiCheckWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        val c = applicationContext.container
        if (!c.cookies.hasSession()) return Result.success()
        val id = inputData.getInt("courseId", 0)
        val end = inputData.getLong("end", 0L)
        val course = c.repo.courseList().firstOrNull { it.id == id } ?: return Result.success()
        runCatching { PresensiWatch.check(applicationContext, c.repo, course, end) }
        return Result.success()
    }
}

object PresensiWatch {
    private val offsets = listOf(3L, 8L, 15L, 25L, 40L)

    private fun prefs(ctx: Context) = ctx.getSharedPreferences("sinau_presensi", Context.MODE_PRIVATE)

    /** Matkul yang presensinya sedang terbuka (dibaca widget & tile). */
    fun openCourse(ctx: Context): Int? {
        val p = prefs(ctx)
        if (p.getLong("until", 0L) < System.currentTimeMillis()) return null
        return p.getInt("id", -1).takeIf { it > 0 }
    }

    fun openCourseName(ctx: Context): String? = if (openCourse(ctx) != null) prefs(ctx).getString("name", null) else null

    suspend fun run(ctx: Context, repo: Repository, now: ZonedDateTime) {
        val courses = repo.courseList().associateBy { it.id }
        val today = classesOn(now.toLocalDate(), repo.slotList(), courses)
        val wm = WorkManager.getInstance(ctx)
        for (cls in today) {
            val end = cls.end.toInstant().toEpochMilli()
            if (!now.isBefore(cls.start) && now.isBefore(cls.end)) runCatching { check(ctx, repo, cls.course, end) }
            for (m in offsets) {
                val at = cls.start.plusMinutes(m)
                if (!at.isAfter(now) || !at.isBefore(cls.end)) continue
                val req = OneTimeWorkRequestBuilder<PresensiCheckWorker>()
                    .setInitialDelay(Duration.between(now, at).toMillis(), TimeUnit.MILLISECONDS)
                    .setInputData(workDataOf("courseId" to cls.course.id, "end" to end))
                    .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                    .build()
                wm.enqueueUniqueWork("presensi-${cls.course.id}-${now.toLocalDate()}-$m", ExistingWorkPolicy.KEEP, req)
            }
        }
    }

    suspend fun check(ctx: Context, repo: Repository, course: Course, classEnd: Long) {
        val s = repo.presensiStatus(course)
        val changed = store(ctx, course, s, classEnd)
        if (s.open && !s.attended && s.key != null && repo.firstTime("presensi-${s.key}")) Notifs.presensi(ctx, course)
        if (changed) {
            runCatching { TileService.requestListeningState(ctx, ComponentName(ctx, PresensiTileService::class.java)) }
            runCatching { SinauWidget.refresh(ctx) }
        }
    }

    /** Simpan status terbuka untuk widget & tile; mengembalikan true bila status berubah. */
    private fun store(ctx: Context, course: Course, s: PresensiStatus, until: Long): Boolean {
        val p = prefs(ctx)
        val wasOpen = p.getInt("id", -1) == course.id && p.getLong("until", 0L) > System.currentTimeMillis()
        val isOpen = s.open && !s.attended
        when {
            isOpen -> p.edit().putInt("id", course.id).putString("name", course.nama)
                .putLong("until", if (until > 0) until else System.currentTimeMillis() + 3_600_000L).apply()
            wasOpen -> p.edit().clear().apply()
        }
        return isOpen != wasOpen
    }
}

object Reminders {
    private val windows = listOf(1L to "1 jam lagi", 3L to "3 jam lagi", 24L to "kurang dari 24 jam")

    suspend fun run(ctx: Context, repo: Repository, now: ZonedDateTime) {
        val courses = repo.courseList().associateBy { it.id }
        val nowMs = now.toInstant().toEpochMilli()
        for (t in repo.taskList()) {
            val dl = t.deadline ?: continue
            if (t.submittedAt != null || dl <= nowMs) continue
            val hit = windows.firstOrNull { (h, _) -> dl - nowMs <= h * 3_600_000L } ?: continue
            // Tandai jendela ini & yang lebih longgar sekaligus, supaya tidak muncul beruntun.
            val fresh = windows.filter { it.first >= hit.first }.map { repo.firstTime("deadline-${t.id}-${it.first}") }.first()
            if (fresh) Notifs.reminder(ctx, t, courses[t.courseId], hit.second)
        }
    }
}

object Notifs {
    private const val PRESENSI = "presensi"
    private const val TUGAS = "tugas"
    private const val PENGINGAT = "pengingat"
    private const val INFO = "info"
    private const val AKUN = "akun"

    fun createChannels(ctx: Context) {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        listOf(
            NotificationChannel(PRESENSI, "Presensi dibuka", NotificationManager.IMPORTANCE_HIGH),
            NotificationChannel(TUGAS, "Tugas & nilai", NotificationManager.IMPORTANCE_DEFAULT),
            NotificationChannel(PENGINGAT, "Pengingat deadline", NotificationManager.IMPORTANCE_HIGH),
            NotificationChannel(INFO, "Materi & info lain", NotificationManager.IMPORTANCE_LOW),
            NotificationChannel(AKUN, "Akun", NotificationManager.IMPORTANCE_DEFAULT),
        ).forEach(nm::createNotificationChannel)
    }

    fun show(ctx: Context, n: Notif) {
        val (channel, title) = when (n.code) {
            "PRESENSI-KULIAH" -> PRESENSI to "Presensi dibuka"
            "TUGAS-BARU" -> TUGAS to "Tugas baru"
            "TUGAS-DINILAI" -> TUGAS to "Tugas dinilai"
            "PENGINGAT-TUGAS" -> return // Sinau punya pengingat sendiri
            "MATERI-BARU" -> INFO to "Materi baru"
            else -> INFO to "ETHOL"
        }
        post(
            ctx, n.id.hashCode(),
            NotificationCompat.Builder(ctx, channel)
                .setSmallIcon(android.R.drawable.ic_popup_reminder)
                .setContentTitle(title)
                .setContentText(n.text)
                .setStyle(NotificationCompat.BigTextStyle().bigText(n.text))
                .setContentIntent(Launch.pending(ctx, "notif", n.id.hashCode()))
                .setAutoCancel(true),
        )
    }

    fun presensi(ctx: Context, course: Course) {
        val web = PendingIntent.getActivity(
            ctx, course.id + 7,
            Intent(Intent.ACTION_VIEW, Uri.parse("https://ethol.pens.ac.id/mahasiswa/matakuliah/${course.id}")),
            PendingIntent.FLAG_IMMUTABLE,
        )
        post(
            ctx, course.id,
            NotificationCompat.Builder(ctx, PRESENSI)
                .setSmallIcon(android.R.drawable.ic_popup_reminder)
                .setContentTitle("Presensi dibuka")
                .setContentText(course.nama)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setContentIntent(Launch.pending(ctx, "presensi", course.id))
                .addAction(0, "Buka presensi", web)
                .setAutoCancel(true),
        )
    }

    fun reminder(ctx: Context, t: Task, course: Course?, label: String) {
        post(
            ctx, 100_000 + t.id,
            NotificationCompat.Builder(ctx, PENGINGAT)
                .setSmallIcon(android.R.drawable.ic_popup_reminder)
                .setContentTitle("Deadline $label")
                .setContentText(listOfNotNull(t.title, course?.nama).joinToString(" · "))
                .setContentIntent(Launch.pending(ctx, "home", 100_000 + t.id))
                .setAutoCancel(true),
        )
    }

    fun loginNeeded(ctx: Context) {
        post(
            ctx, 1,
            NotificationCompat.Builder(ctx, AKUN)
                .setSmallIcon(android.R.drawable.ic_popup_reminder)
                .setContentTitle("Login ETHOL lagi")
                .setContentText("Sesi habis. Buka Sinau untuk masuk ulang.")
                .setContentIntent(Launch.pending(ctx, "home", 1))
                .setOnlyAlertOnce(true)
                .setAutoCancel(true),
        )
    }

    @SuppressLint("MissingPermission")
    private fun post(ctx: Context, id: Int, b: NotificationCompat.Builder) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        NotificationManagerCompat.from(ctx).notify(id, b.build())
    }
}
