package id.sinau.ui

import android.app.WallpaperManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import id.sinau.R
import id.sinau.data.Holidays
import java.io.File
import java.time.LocalDate

/** Jadwal satu minggu digambar ke Bitmap (tegak 1080 px, cocok jadi wallpaper), lalu PNG/PDF/wallpaper. */
object ScheduleExport {
    private const val W = 1080

    fun render(ctx: Context, d: AppData, monday: LocalDate, forLockScreen: Boolean = false): Bitmap {
        val bold = runCatching { ResourcesCompat.getFont(ctx, R.font.plus_jakarta_sans_bold) }.getOrNull() ?: Typeface.DEFAULT_BOLD
        val reg = runCatching { ResourcesCompat.getFont(ctx, R.font.plus_jakarta_sans_regular) }.getOrNull() ?: Typeface.DEFAULT
        fun paint(size: Float, tf: Typeface, color: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = size; typeface = tf; this.color = color }
        val ink = 0xFF121212.toInt()
        val ink2 = 0xFF4A4640.toInt()
        val blue = 0xFF9CCFFF.toInt()
        val green = 0xFFDDF5E5.toInt()
        val surface = 0xFFF5F3EF.toInt()

        val days = (0L..6L).map { monday.plusDays(it) }.map { it to classesOn(it, d.slots, d.byId) }
            .filter { (day, list) -> list.isNotEmpty() || day.dayOfWeek.value <= 5 }
        val top = if (forLockScreen) 520f else 90f
        val rowH = 128f
        val contentH = days.sumOf { (_, list) -> (maxOf(list.size, 1) * rowH + 70f).toDouble() }.toFloat()
        val h = maxOf(if (forLockScreen) 2340f else 0f, top + 180f + contentH + 200f).toInt()

        val bmp = Bitmap.createBitmap(W, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(0xFFFFFFFF.toInt())
        var y = top
        c.drawText("Jadwal kuliah", 72f, y + 70f, paint(72f, bold, ink))
        c.drawText("${dateLabel(monday)} – ${dateLabel(monday.plusDays(6))} ${monday.plusDays(6).year}", 72f, y + 130f, paint(36f, reg, ink2))
        y += 190f
        val block = Paint(Paint.ANTI_ALIAS_FLAG)
        days.forEach { (day, list) ->
            c.drawText(dayName(day), 72f, y + 44f, paint(40f, bold, ink))
            val holiday = Holidays.name(day)
            if (holiday != null) c.drawText(holiday, 420f, y + 44f, paint(30f, reg, 0xFF0E5A2E.toInt()))
            y += 66f
            if (list.isEmpty()) {
                block.color = if (holiday != null) green else surface
                c.drawRoundRect(RectF(72f, y, W - 72f, y + rowH - 20f), 36f, 36f, block)
                c.drawText(if (holiday != null) "Libur" else "Tidak ada kuliah", 108f, y + 68f, paint(32f, reg, ink2))
                y += rowH
            } else {
                list.forEach { ci ->
                    block.color = blue
                    c.drawRoundRect(RectF(72f, y, W - 72f, y + rowH - 20f), 36f, 36f, block)
                    c.drawText("${ci.start.format(hm)}–${ci.end.format(hm)}", 108f, y + 46f, paint(30f, reg, ink2))
                    val name = ci.course.nama.let { if (it.length > 34) it.take(33) + "…" else it }
                    c.drawText(name, 108f, y + 88f, paint(36f, bold, ink))
                    ci.slot.room?.let { r ->
                        val p = paint(30f, reg, ink2)
                        c.drawText(r, W - 108f - p.measureText(r), y + 46f, p)
                    }
                    y += rowH
                }
            }
            y += 4f
        }
        ContextCompat.getDrawable(ctx, R.drawable.blek_normal)?.let { dr ->
            dr.setBounds(W - 72 - 200, h - 260, W - 72, h - 60)
            dr.draw(c)
        }
        c.drawText("Sinau", 72f, h - 110f, paint(44f, bold, ink))
        return bmp
    }

    private fun outFile(ctx: Context, name: String): File {
        val dir = File(ctx.getExternalFilesDir(null), "share").apply { mkdirs() }
        return File(dir, name)
    }

    private fun share(ctx: Context, f: File, mime: String) {
        val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.files", f)
        val send = Intent(Intent.ACTION_SEND).setType(mime).putExtra(Intent.EXTRA_STREAM, uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        ctx.startActivity(Intent.createChooser(send, "Bagikan jadwal").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    fun sharePng(ctx: Context, bmp: Bitmap) {
        val f = outFile(ctx, "jadwal_sinau.png")
        f.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        share(ctx, f, "image/png")
    }

    fun sharePdf(ctx: Context, bmp: Bitmap) {
        val doc = PdfDocument()
        // A4 dalam point (1/72 inci).
        val page = doc.startPage(PdfDocument.PageInfo.Builder(595, 842, 1).create())
        val scale = minOf(595f / bmp.width, 842f / bmp.height)
        val w = bmp.width * scale
        val h = bmp.height * scale
        page.canvas.drawBitmap(bmp, null, RectF((595 - w) / 2, 0f, (595 + w) / 2, h), Paint(Paint.FILTER_BITMAP_FLAG))
        doc.finishPage(page)
        val f = outFile(ctx, "jadwal_sinau.pdf")
        f.outputStream().use { doc.writeTo(it) }
        doc.close()
        share(ctx, f, "application/pdf")
    }

    /** Pasang sebagai wallpaper layar kunci (ruang atas dikosongkan untuk jam). */
    fun setLockWallpaper(ctx: Context, bmp: Bitmap): Boolean = runCatching {
        val wm = WallpaperManager.getInstance(ctx)
        if (Build.VERSION.SDK_INT >= 24) wm.setBitmap(bmp, null, true, WallpaperManager.FLAG_LOCK) else wm.setBitmap(bmp)
        true
    }.getOrDefault(false)
}
