package id.sinau.system

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.widget.RemoteViews
import id.sinau.MainActivity
import id.sinau.R
import id.sinau.WIB
import id.sinau.container
import id.sinau.data.Repository
import id.sinau.ui.AppData
import id.sinau.ui.at
import id.sinau.ui.classesOn
import id.sinau.ui.dayLabel
import id.sinau.ui.hm
import id.sinau.ui.nextClass
import id.sinau.ui.shortLeft
import id.sinau.ui.whenText
import id.sinau.work.PresensiWatch
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.ZonedDateTime

/** Membuka app ke layar tertentu: "home", "presensi", "capture", "notif", "ai". */
object Launch {
    const val EXTRA = "sinau_open"

    fun intent(ctx: Context, target: String): Intent =
        Intent(ctx, MainActivity::class.java)
            .putExtra(EXTRA, target)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)

    fun pending(ctx: Context, target: String, req: Int): PendingIntent =
        PendingIntent.getActivity(ctx, req, intent(ctx, target), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
}

/** Snapshot data langsung dari database (untuk worker, widget, kalender). */
suspend fun Repository.snapshot(): AppData {
    val p = id.sinau.data.Planner.state.value
    return AppData(courses.first(), slots.first(), tasks.first(), exams.first(), sessions.first(), p.changes, p.todos, p.autoDone)
}

// ---------------- Widget ----------------

class SinauWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                SinauWidget.refresh(context.applicationContext)
            } catch (e: Exception) {
                // widget tetap menampilkan isi terakhir
            } finally {
                pending.finish()
            }
        }
    }
}

/** Widget 4×2: kiri = kuliah/presensi, kanan = deadline terdekat. Warna mengikuti arti yang sama dengan app. */
object SinauWidget {
    suspend fun refresh(ctx: Context) {
        val mgr = AppWidgetManager.getInstance(ctx)
        val ids = mgr.getAppWidgetIds(ComponentName(ctx, SinauWidgetProvider::class.java))
        if (ids.isEmpty()) return
        val d = ctx.container.repo.snapshot()
        mgr.updateAppWidget(ids, build(ctx, d, ZonedDateTime.now(WIB), PresensiWatch.openCourse(ctx)))
    }

    private fun build(ctx: Context, d: AppData, now: ZonedDateTime, openId: Int?): RemoteViews {
        val v = RemoteViews(ctx.packageName, R.layout.widget_sinau)
        val nowMs = now.toInstant().toEpochMilli()
        val current = classesOn(now.toLocalDate(), d.slots, d.byId)
            .firstOrNull { !now.isBefore(it.start.minusMinutes(5)) && now.isBefore(it.end) }
        val next = current ?: nextClass(d.slots, d.byId, now).first

        when {
            current != null && openId == current.course.id ->
                classBox(v, "PRESENSI DIBUKA", current.course.nama, "Ketuk untuk presensi", R.drawable.widget_block_green)
            current != null ->
                classBox(
                    v, "Sedang kuliah", current.course.nama,
                    "${current.start.format(hm)}–${current.end.format(hm)}" + (current.slot.room?.let { " · $it" } ?: ""),
                    R.drawable.widget_block_blue,
                )
            next != null ->
                classBox(
                    v, "Kuliah · ${dayLabel(next.start, now)}", next.course.nama,
                    "${next.start.format(hm)}–${next.end.format(hm)}" + (next.slot.room?.let { " · $it" } ?: ""),
                    R.drawable.widget_block_blue,
                )
            else -> classBox(v, "Kuliah", "Tidak ada jadwal", "", R.drawable.widget_block_blue)
        }

        val pending = d.tasks.filter { it.submittedAt == null && (it.deadline ?: 0L) > nowMs }.sortedBy { it.deadline }
        val t = pending.firstOrNull()
        if (t == null) {
            taskBox(v, "Tugas", "Semua beres ✓", "", R.drawable.widget_block_green)
        } else {
            val dl = t.deadline ?: nowMs
            val left = dl - nowMs
            val bg = when {
                left < 86_400_000L -> R.drawable.widget_block_pink
                left < 3 * 86_400_000L -> R.drawable.widget_block_blue
                else -> R.drawable.widget_block_green
            }
            taskBox(v, "Deadline · ${pending.size} tugas", t.title, "${whenText(at(dl), now)} · ${shortLeft(now, at(dl))} lagi", bg)
        }

        v.setOnClickPendingIntent(R.id.widget_root, Launch.pending(ctx, "home", 31))
        v.setOnClickPendingIntent(R.id.w_class_box, Launch.pending(ctx, if (openId != null) "presensi" else "home", 32))
        v.setOnClickPendingIntent(R.id.w_task_box, Launch.pending(ctx, "home", 33))
        return v
    }

    private fun classBox(v: RemoteViews, label: String, name: String, time: String, bg: Int) {
        v.setTextViewText(R.id.w_class_label, label)
        v.setTextViewText(R.id.w_class_name, name)
        v.setTextViewText(R.id.w_class_time, time)
        v.setInt(R.id.w_class_box, "setBackgroundResource", bg)
    }

    private fun taskBox(v: RemoteViews, label: String, name: String, time: String, bg: Int) {
        v.setTextViewText(R.id.w_task_label, label)
        v.setTextViewText(R.id.w_task_name, name)
        v.setTextViewText(R.id.w_task_time, time)
        v.setInt(R.id.w_task_box, "setBackgroundResource", bg)
    }
}

// ---------------- Tile Quick Settings ----------------

/** Tile "Catat": langsung membuka editor catatan, otomatis ditandai ke kuliah yang sedang berlangsung. */
class CaptureTileService : TileService() {
    override fun onStartListening() {
        super.onStartListening()
        qsTile?.let { t ->
            t.label = "Catat"
            t.state = Tile.STATE_INACTIVE
            if (Build.VERSION.SDK_INT >= 29) t.subtitle = "Sinau"
            t.updateTile()
        }
    }

    override fun onClick() {
        super.onClick()
        openFromTile(this, "capture")
    }
}

/** Tile "Presensi": menyala saat sesi presensi terbuka di kuliah yang sedang berjalan. */
class PresensiTileService : TileService() {
    override fun onStartListening() {
        super.onStartListening()
        val name = PresensiWatch.openCourseName(this)
        qsTile?.let { t ->
            t.label = "Presensi"
            t.state = if (name != null) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
            if (Build.VERSION.SDK_INT >= 29) t.subtitle = name ?: "Belum dibuka"
            t.updateTile()
        }
    }

    override fun onClick() {
        super.onClick()
        openFromTile(this, "presensi")
    }
}

/** Android 14+ wajib PendingIntent; versi lama memakai Intent. */
private fun openFromTile(s: TileService, target: String) {
    if (Build.VERSION.SDK_INT >= 34) {
        s.startActivityAndCollapse(Launch.pending(s, target, target.hashCode()))
    } else {
        @Suppress("DEPRECATION")
        s.startActivityAndCollapse(Launch.intent(s, target))
    }
}
