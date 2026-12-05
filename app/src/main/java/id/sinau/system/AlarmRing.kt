package id.sinau.system

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationManagerCompat

/**
 * Layanan latar depan yang MEMBUNYIKAN alarm: nada alarm diputar berulang di jalur suara alarm
 * (tetap bunyi saat HP mode getar/senyap selama volume alarm tidak 0) dan HP bergetar terus,
 * sampai Matikan/Tunda ditekan atau 10 menit berlalu. Cara yang sama dipakai app Jam.
 * Tidak lagi bergantung pada suara notifikasi yang sering dibisukan sistem/ColorOS.
 */
class AlarmRingService : Service() {
    private var player: MediaPlayer? = null
    private var vibrator: Vibrator? = null
    private var notifId = 0
    private val handler = Handler(Looper.getMainLooper())
    private val timeout = Runnable { stopSelf() }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val i = intent ?: return START_NOT_STICKY
        val key = i.getStringExtra("key") ?: return START_NOT_STICKY
        val title = i.getStringExtra("title").orEmpty()
        val text = i.getStringExtra("text").orEmpty()
        val kind = i.getStringExtra("kind").orEmpty()
        val target = i.getStringExtra("target") ?: "home"

        // Alarm baru saat alarm lain masih berbunyi: ganti notifikasinya.
        if (notifId != 0 && notifId != Alarms.notifId(key)) NotificationManagerCompat.from(this).cancel(notifId)
        notifId = Alarms.notifId(key)
        val n = Alarms.buildRing(this, key, title, text, kind, target, Alarms.RING_CHANNEL)
        if (Build.VERSION.SDK_INT >= 29) startForeground(notifId, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
        else startForeground(notifId, n)

        stopSound()
        if (!Alarms.vibrateOnly(this)) playSound()
        vibrate()
        handler.removeCallbacks(timeout)
        handler.postDelayed(timeout, 10 * 60_000L)
        return START_NOT_STICKY
    }

    private fun playSound() {
        val am = getSystemService(AudioManager::class.java)
        // Volume alarm 0 = alarm tak terdengar sama sekali; naikkan ke batas wajar.
        runCatching {
            val max = am.getStreamMaxVolume(AudioManager.STREAM_ALARM)
            if (am.getStreamVolume(AudioManager.STREAM_ALARM) == 0) {
                am.setStreamVolume(AudioManager.STREAM_ALARM, (max * 0.6f).toInt().coerceAtLeast(1), 0)
            }
            Unit
        }
        val uri = RingtoneManager.getActualDefaultRingtoneUri(this, RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            ?: return
        player = runCatching {
            MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build(),
                )
                setDataSource(this@AlarmRingService, uri)
                isLooping = true
                prepare()
                start()
            }
        }.getOrNull()
    }

    @Suppress("DEPRECATION")
    private fun vibrate() {
        val v = if (Build.VERSION.SDK_INT >= 31) getSystemService(VibratorManager::class.java)?.defaultVibrator
        else getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        vibrator = v
        if (v == null || !v.hasVibrator()) return
        val effect = VibrationEffect.createWaveform(longArrayOf(0, 900, 600, 900, 600), 0)
        runCatching {
            if (Build.VERSION.SDK_INT >= 33) v.vibrate(effect, VibrationAttributes.createForUsage(VibrationAttributes.USAGE_ALARM))
            else v.vibrate(effect, AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build())
        }
    }

    private fun stopSound() {
        runCatching { player?.stop() }
        runCatching { player?.release() }
        player = null
        runCatching { vibrator?.cancel() }
    }

    override fun onDestroy() {
        handler.removeCallbacks(timeout)
        stopSound()
        if (Build.VERSION.SDK_INT >= 24) stopForeground(STOP_FOREGROUND_REMOVE)
        if (notifId != 0) NotificationManagerCompat.from(this).cancel(notifId)
        super.onDestroy()
    }
}
