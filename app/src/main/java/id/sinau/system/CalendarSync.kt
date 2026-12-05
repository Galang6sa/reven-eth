package id.sinau.system

import android.Manifest
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.BaseColumns
import android.provider.CalendarContract
import android.provider.CalendarContract.Calendars
import android.provider.CalendarContract.Events
import android.provider.CalendarContract.Reminders
import androidx.core.content.ContextCompat
import id.sinau.data.Planner
import id.sinau.WIB
import id.sinau.ai.StudyBlock
import id.sinau.ui.AppData
import id.sinau.ui.classesOn
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.ZonedDateTime

/**
 * Kalender lokal "Sinau" di HP. Acara otomatis (kuliah, ujian, deadline) diganti total tiap sinkron;
 * blok belajar dari AI ditandai berbeda supaya tidak ikut terhapus.
 */
object CalendarSync {
    private const val ACCOUNT = "Sinau"
    private const val AUTO = "[sinau:auto]"
    private const val STUDY = "[sinau:belajar]"
    private const val TZ = "Asia/Jakarta"

    private fun prefs(ctx: Context) = ctx.getSharedPreferences("sinau_calendar", Context.MODE_PRIVATE)

    fun isEnabled(ctx: Context) = prefs(ctx).getBoolean("on", false)
    fun setEnabled(ctx: Context, on: Boolean) = prefs(ctx).edit().putBoolean("on", on).apply()
    fun due(ctx: Context) = System.currentTimeMillis() - prefs(ctx).getLong("last", 0L) > 20 * 3_600_000L

    fun hasPermission(ctx: Context) = listOf(Manifest.permission.READ_CALENDAR, Manifest.permission.WRITE_CALENDAR)
        .all { ContextCompat.checkSelfPermission(ctx, it) == PackageManager.PERMISSION_GRANTED }

    private fun asSyncAdapter(uri: Uri): Uri = uri.buildUpon()
        .appendQueryParameter(CalendarContract.CALLER_IS_SYNCADAPTER, "true")
        .appendQueryParameter(Calendars.ACCOUNT_NAME, ACCOUNT)
        .appendQueryParameter(Calendars.ACCOUNT_TYPE, CalendarContract.ACCOUNT_TYPE_LOCAL)
        .build()

    private fun calendarId(ctx: Context, create: Boolean): Long? {
        val cr = ctx.contentResolver
        cr.query(
            Calendars.CONTENT_URI, arrayOf(BaseColumns._ID),
            "${Calendars.ACCOUNT_NAME}=? AND ${Calendars.ACCOUNT_TYPE}=?",
            arrayOf(ACCOUNT, CalendarContract.ACCOUNT_TYPE_LOCAL), null,
        )?.use { c -> if (c.moveToFirst()) return c.getLong(0) }
        if (!create) return null
        val v = ContentValues().apply {
            put(Calendars.ACCOUNT_NAME, ACCOUNT)
            put(Calendars.ACCOUNT_TYPE, CalendarContract.ACCOUNT_TYPE_LOCAL)
            put(Calendars.NAME, "sinau")
            put(Calendars.CALENDAR_DISPLAY_NAME, "Sinau")
            put(Calendars.CALENDAR_COLOR, 0xFF9CCFFF.toInt())
            put(Calendars.CALENDAR_ACCESS_LEVEL, Calendars.CAL_ACCESS_OWNER)
            put(Calendars.OWNER_ACCOUNT, ACCOUNT)
            put(Calendars.VISIBLE, 1)
            put(Calendars.SYNC_EVENTS, 1)
            put(Calendars.CALENDAR_TIME_ZONE, TZ)
        }
        return cr.insert(asSyncAdapter(Calendars.CONTENT_URI), v)?.lastPathSegment?.toLongOrNull()
    }

    private fun event(cal: Long, title: String, start: Long, end: Long, location: String?, desc: String) =
        ContentValues().apply {
            put(Events.CALENDAR_ID, cal)
            put(Events.TITLE, title)
            put(Events.DTSTART, start)
            put(Events.DTEND, end)
            put(Events.EVENT_TIMEZONE, TZ)
            put(Events.DESCRIPTION, desc)
            if (location != null) put(Events.EVENT_LOCATION, location)
        }

    /** Ganti semua acara otomatis: kuliah 4 minggu ke depan, ujian, dan deadline yang belum dikumpulkan. */
    suspend fun sync(ctx: Context, d: AppData): Int = withContext(Dispatchers.IO) {
        if (!hasPermission(ctx)) throw IllegalStateException("Izin kalender belum diberikan")
        val cal = calendarId(ctx, create = true) ?: throw IllegalStateException("Kalender Sinau tidak bisa dibuat")
        val cr = ctx.contentResolver
        cr.delete(
            asSyncAdapter(Events.CONTENT_URI),
            "${Events.CALENDAR_ID}=? AND ${Events.DESCRIPTION} LIKE ?",
            arrayOf(cal.toString(), "%$AUTO%"),
        )
        val now = ZonedDateTime.now(WIB)
        val nowMs = now.toInstant().toEpochMilli()
        // (acara, pengingat menit sebelum mulai) — pengingat memakai notifikasi + getar app Kalender HP.
        val rows = mutableListOf<Pair<ContentValues, Int>>()
        for (i in 0L until 28L) {
            classesOn(now.toLocalDate().plusDays(i), d.slots, d.byId).forEach { c ->
                val changed = c.change?.let { ch -> " (jadwal diubah" + (ch.note?.let { n -> ": $n" } ?: "") + ")" }.orEmpty()
                rows += event(
                    cal, c.course.nama + changed, c.start.toInstant().toEpochMilli(), c.end.toInstant().toEpochMilli(),
                    c.slot.room, "Kuliah · ${c.course.dosen}\n$AUTO",
                ) to 10
            }
        }
        d.exams.forEach { e ->
            val s = e.start ?: return@forEach
            if (s <= nowMs) return@forEach
            val name = d.byId[e.courseId]?.nama ?: "Ujian"
            rows += event(cal, (if (e.jenis == 2) "UAS " else "UTS ") + name, s, e.end ?: (s + 100 * 60_000L), e.room, "Ujian\n$AUTO") to 60
        }
        d.tasks.forEach { t ->
            val dl = t.deadline ?: return@forEach
            if (t.submittedAt != null || dl <= nowMs) return@forEach
            rows += event(cal, "Deadline: ${t.title}", dl - 30 * 60_000L, dl, null, "${d.byId[t.courseId]?.nama.orEmpty()}\n$AUTO") to 60
        }
        Planner.state.value.todos.forEach { t ->
            val due = t.due ?: return@forEach
            if (t.done || due <= nowMs) return@forEach
            rows += event(cal, "To-do: ${t.title}", due - 30 * 60_000L, due, null, "${t.note.orEmpty()}\n$AUTO") to 30
        }
        var n = 0
        rows.forEach { (values, minutes) ->
            values.put(Events.HAS_ALARM, 1)
            val uri = runCatching { cr.insert(asSyncAdapter(Events.CONTENT_URI), values) }.getOrNull() ?: return@forEach
            n++
            val id = uri.lastPathSegment?.toLongOrNull() ?: return@forEach
            runCatching {
                cr.insert(
                    CalendarContract.Reminders.CONTENT_URI,
                    ContentValues().apply {
                        put(CalendarContract.Reminders.EVENT_ID, id)
                        put(CalendarContract.Reminders.MINUTES, minutes)
                        put(CalendarContract.Reminders.METHOD, CalendarContract.Reminders.METHOD_ALERT)
                    },
                )
            }
        }
        prefs(ctx).edit().putLong("last", System.currentTimeMillis()).apply()
        n
    }

    /** Hapus kalender Sinau beserta semua acaranya (dipakai saat sinkron dimatikan). */
    suspend fun clear(ctx: Context): Unit = withContext(Dispatchers.IO) {
        if (!hasPermission(ctx)) return@withContext
        val id = calendarId(ctx, create = false) ?: return@withContext
        ctx.contentResolver.delete(asSyncAdapter(Calendars.CONTENT_URI), "${BaseColumns._ID}=?", arrayOf(id.toString()))
        Unit
    }

    /** Blok belajar usulan AI yang sudah dikonfirmasi pengguna; diberi pengingat 10 menit sebelumnya. */
    suspend fun addStudyBlocks(ctx: Context, blocks: List<StudyBlock>): Int = withContext(Dispatchers.IO) {
        if (!isEnabled(ctx) || !hasPermission(ctx)) return@withContext 0
        val cal = calendarId(ctx, create = true) ?: return@withContext 0
        val cr = ctx.contentResolver
        var n = 0
        blocks.forEach { b ->
            val values = event(cal, b.title, b.start, b.end, null, "Blok belajar dari Asisten Sinau\n$STUDY")
                .apply { put(Events.HAS_ALARM, 1) }
            val id = cr.insert(asSyncAdapter(Events.CONTENT_URI), values)?.lastPathSegment?.toLongOrNull() ?: return@forEach
            cr.insert(Reminders.CONTENT_URI, ContentValues().apply {
                put(Reminders.EVENT_ID, id)
                put(Reminders.MINUTES, 10)
                put(Reminders.METHOD, Reminders.METHOD_ALERT)
            })
            n++
        }
        n
    }
}
