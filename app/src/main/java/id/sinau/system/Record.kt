package id.sinau.system

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.MediaRecorder
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import id.sinau.R
import id.sinau.WIB
import id.sinau.container
import id.sinau.ai.AiSettings
import id.sinau.ai.Transcriber
import id.sinau.data.Planner
import id.sinau.data.Recording
import id.sinau.data.Recordings
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.time.Instant
import java.util.concurrent.TimeUnit

/**
 * Merekam kuliah di latar (layar boleh mati). Audio dipotong tiap 5 menit supaya file kecil
 * dan transkripsi bisa dilanjutkan per potongan. Hanya dimulai dari tombol di app.
 */
class RecordService : Service() {
    companion object {
        const val A_START = "id.sinau.REKAM_MULAI"
        const val A_STOP = "id.sinau.REKAM_SELESAI"
        private const val CH = "rekam_v1"
        private const val NID = 883_001

        private val _active = MutableStateFlow<String?>(null)
        /** id rekaman yang sedang berjalan (null = tidak merekam). */
        val active: StateFlow<String?> = _active

        fun start(ctx: Context, courseId: Int?, title: String) {
            val i = Intent(ctx, RecordService::class.java).setAction(A_START)
                .putExtra("course", courseId ?: -1).putExtra("title", title)
            ContextCompat.startForegroundService(ctx, i)
        }

        fun stop(ctx: Context) {
            runCatching { ctx.startService(Intent(ctx, RecordService::class.java).setAction(A_STOP)) }
        }
    }

    private var rec: MediaRecorder? = null
    private var id: String? = null
    private var ext = "ogg"
    private var part = 0
    private var started = 0L
    private var wake: PowerManager.WakeLock? = null
    private val handler = Handler(Looper.getMainLooper())
    private val rotate = object : Runnable {
        override fun run() {
            stopPart()
            part++
            if (!startPart()) {
                finish()
                return
            }
            handler.postDelayed(this, Recordings.PART_MIN * 60_000L)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            A_START -> if (id == null) intent?.let { begin(it) }
            A_STOP -> finish()
            else -> if (id == null) stopSelf()
        }
        return START_NOT_STICKY
    }

    private fun begin(intent: Intent) {
        val course = intent.getIntExtra("course", -1).takeIf { it >= 0 }
        val title = intent.getStringExtra("title").orEmpty().ifBlank { "Rekaman kuliah" }
        val now = System.currentTimeMillis()
        ext = if (Build.VERSION.SDK_INT >= 29) "ogg" else "aac"
        val rid = Planner.newId("r")
        channel()
        val n = notification(title, now)
        try {
            if (Build.VERSION.SDK_INT >= 30) startForeground(NID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
            else startForeground(NID, n)
        } catch (e: Exception) {
            stopSelf()
            return
        }
        Recordings.add(Recording(rid, course, title, now, ext = ext, status = "rekam"))
        id = rid
        started = now
        part = 0
        wake = getSystemService(PowerManager::class.java)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "sinau:rekam")
            .apply { acquire(4 * 60 * 60_000L) }
        if (!startPart()) {
            Recordings.update(rid) { it.copy(status = "gagal", error = "Mikrofon tidak bisa dipakai (mungkin sedang dipakai app lain).") }
            cleanup()
            return
        }
        _active.value = rid
        handler.postDelayed(rotate, Recordings.PART_MIN * 60_000L)
    }

    private fun startPart(): Boolean {
        val rid = id ?: return false
        val f = File(Recordings.dir(this, rid), "part_%03d.%s".format(part, ext))
        @Suppress("DEPRECATION")
        val r = if (Build.VERSION.SDK_INT >= 31) MediaRecorder(this) else MediaRecorder()
        return try {
            r.setAudioSource(MediaRecorder.AudioSource.MIC)
            if (ext == "ogg") {
                r.setOutputFormat(MediaRecorder.OutputFormat.OGG)
                r.setAudioEncoder(MediaRecorder.AudioEncoder.OPUS)
                r.setAudioEncodingBitRate(24_000)
            } else {
                r.setOutputFormat(MediaRecorder.OutputFormat.AAC_ADTS)
                r.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                r.setAudioEncodingBitRate(32_000)
            }
            r.setAudioSamplingRate(16_000)
            r.setAudioChannels(1)
            r.setOutputFile(f.path)
            r.prepare()
            r.start()
            rec = r
            Recordings.update(rid) { it.copy(parts = it.parts + f.path, texts = it.texts + null) }
            true
        } catch (e: Exception) {
            runCatching { r.release() }
            f.delete()
            false
        }
    }

    private fun stopPart() {
        val r = rec ?: return
        rec = null
        val ok = runCatching { r.stop() }.isSuccess
        runCatching { r.release() }
        if (!ok) {
            // Potongan terlalu pendek/rusak: buang dari daftar.
            val rid = id ?: return
            Recordings.update(rid) { cur ->
                val last = cur.parts.lastOrNull()
                last?.let { File(it).delete() }
                cur.copy(parts = cur.parts.dropLast(1), texts = cur.texts.dropLast(1))
            }
        }
    }

    private fun finish() {
        handler.removeCallbacks(rotate)
        val rid = id
        stopPart()
        if (rid != null) {
            val dur = System.currentTimeMillis() - started
            Recordings.update(rid) { it.copy(status = if (it.parts.isEmpty()) "gagal" else "siap", durationMs = dur) }
        }
        cleanup()
    }

    private fun cleanup() {
        id = null
        _active.value = null
        wake?.let { if (it.isHeld) runCatching { it.release() } }
        wake = null
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        if (id != null) finish()
        super.onDestroy()
    }

    private fun channel() {
        val nm = getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(CH) == null) {
            nm.createNotificationChannel(NotificationChannel(CH, "Rekam kuliah", NotificationManager.IMPORTANCE_LOW).apply {
                description = "Tampil selama Sinau merekam kuliah"
                setShowBadge(false)
            })
        }
    }

    private fun notification(title: String, since: Long): Notification {
        val stop = PendingIntent.getService(
            this, 883_002, Intent(this, RecordService::class.java).setAction(A_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        return NotificationCompat.Builder(this, CH)
            .setSmallIcon(R.drawable.ic_stat_blek)
            .setContentTitle("Merekam · $title")
            .setContentText("Ketuk Selesai bila kuliah berakhir.")
            .setWhen(since)
            .setUsesChronometer(true)
            .setShowWhen(true)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setContentIntent(Launch.pending(this, "rekam", 883_003))
            .addAction(0, "Selesai", stop)
            .build()
    }
}

/**
 * Transkripsi + ringkasan rekaman, potongan demi potongan. Kemajuan disimpan, jadi bila terputus
 * (koneksi, batas kuota, batas waktu WorkManager) pekerjaan dilanjutkan dari potongan berikutnya.
 */
class TranscribeWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    companion object {
        fun enqueue(ctx: Context, id: String) {
            Recordings.update(id) { it.copy(status = "proses", progress = "Menunggu koneksi…", error = null) }
            val req = OneTimeWorkRequestBuilder<TranscribeWorker>()
                .setInputData(workDataOf("id" to id))
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
                .build()
            WorkManager.getInstance(ctx).enqueueUniqueWork("transkrip_$id", ExistingWorkPolicy.KEEP, req)
        }

        fun cancel(ctx: Context, id: String) {
            WorkManager.getInstance(ctx).cancelUniqueWork("transkrip_$id")
        }
    }

    override suspend fun doWork(): Result {
        val id = inputData.getString("id") ?: return Result.failure()
        val ctx = applicationContext
        Recordings.init(ctx)
        val cfg = AiSettings(ctx).load()
        if (!cfg.ready) {
            Recordings.update(id) { it.copy(status = "gagal", progress = null, error = "AI belum diatur (Pengaturan → Asisten AI).") }
            return Result.failure()
        }
        try {
            val first = Recordings.get(id) ?: return Result.failure()
            first.parts.forEachIndexed { i, path ->
                val cur = Recordings.get(id) ?: return Result.failure()
                if (cur.texts.getOrNull(i) != null) return@forEachIndexed
                Recordings.update(id) { it.copy(status = "proses", progress = "Transkripsi ${i + 1} dari ${cur.parts.size}…", error = null) }
                val f = File(path)
                val text = if (!f.exists()) "[potongan audio hilang]"
                else withContext(Dispatchers.IO) { Transcriber.transcribe(ctx, cfg, f, cur.ext) }.trim().ifEmpty { "[hening]" }
                Recordings.update(id) { r ->
                    val list = r.texts.toMutableList()
                    while (list.size <= i) list += null
                    list[i] = text
                    r.copy(texts = list)
                }
            }
            val r = Recordings.get(id) ?: return Result.failure()
            Recordings.update(id) { it.copy(progress = "Membuat ringkasan…") }
            val course = r.courseId?.let { cid ->
                runCatching { ctx.container.repo.courses.first().firstOrNull { it.id == cid }?.nama }.getOrNull()
            }
            val date = Instant.ofEpochMilli(r.startedAt).atZone(WIB).toLocalDate().toString()
            val sum = withContext(Dispatchers.IO) { Transcriber.summarize(cfg, course, date, r.transcript) }
            Recordings.update(id) { it.copy(summary = sum, status = "selesai", progress = null, error = null) }
            notifyDone(ctx, r.title)
            return Result.success()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Transcriber.RateLimited) {
            Recordings.update(id) { it.copy(progress = "Batas pemakaian AI tercapai; dicoba lagi otomatis…") }
            return if (runAttemptCount < 8) Result.retry() else fail(id, "Batas pemakaian AI tercapai. Coba lagi nanti.")
        } catch (e: IOException) {
            Recordings.update(id) { it.copy(progress = "Koneksi terputus; dicoba lagi otomatis…") }
            return if (runAttemptCount < 8) Result.retry() else fail(id, "Koneksi gagal berulang kali.")
        } catch (e: Exception) {
            return fail(id, e.message ?: "Transkripsi gagal.")
        }
    }

    private fun fail(id: String, msg: String): Result {
        Recordings.update(id) { it.copy(status = "gagal", progress = null, error = msg) }
        return Result.failure()
    }

    private fun notifyDone(ctx: Context, title: String) {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel("rekam_hasil_v1") == null) {
            nm.createNotificationChannel(NotificationChannel("rekam_hasil_v1", "Ringkasan rekaman", NotificationManager.IMPORTANCE_DEFAULT))
        }
        val n = NotificationCompat.Builder(ctx, "rekam_hasil_v1")
            .setSmallIcon(R.drawable.ic_stat_blek)
            .setContentTitle("Ringkasan kuliah siap")
            .setContentText(title)
            .setAutoCancel(true)
            .setContentIntent(Launch.pending(ctx, "rekam", 883_004))
            .build()
        runCatching { nm.notify(883_005, n) }
    }
}
