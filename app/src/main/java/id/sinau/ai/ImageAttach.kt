package id.sinau.ai

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import java.io.File

/**
 * Lampiran gambar untuk chat: diperkecil (sisi terpanjang ≤ 1280 px), disimpan sebagai JPEG di memori app.
 * File ini juga dipakai sebagai gambar mini di gelembung chat.
 */
object ImageAttach {
    private const val MAX = 1280

    fun dir(ctx: Context) = File(ctx.filesDir, "chat_img").apply { mkdirs() }

    fun save(ctx: Context, uri: Uri): String {
        val bmp = decode(ctx, uri) ?: throw IllegalStateException("Gambar tidak bisa dibuka")
        val f = File(dir(ctx), "img_${System.currentTimeMillis()}.jpg")
        f.outputStream().use { out -> bmp.compress(Bitmap.CompressFormat.JPEG, 82, out) }
        bmp.recycle()
        return f.path
    }

    private fun decode(ctx: Context, uri: Uri): Bitmap? {
        if (Build.VERSION.SDK_INT >= 28) {
            return runCatching {
                // ImageDecoder ikut memutar foto sesuai EXIF.
                ImageDecoder.decodeBitmap(ImageDecoder.createSource(ctx.contentResolver, uri)) { decoder, info, _ ->
                    val w = info.size.width
                    val h = info.size.height
                    val k = minOf(1f, MAX.toFloat() / maxOf(w, h))
                    decoder.setTargetSize((w * k).toInt().coerceAtLeast(1), (h * k).toInt().coerceAtLeast(1))
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                }
            }.getOrNull()
        }
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= MAX) sample *= 2
        val raw = ctx.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
        } ?: return null
        val k = minOf(1f, MAX.toFloat() / maxOf(raw.width, raw.height))
        if (k >= 1f) return raw
        val scaled = Bitmap.createScaledBitmap(raw, (raw.width * k).toInt(), (raw.height * k).toInt(), true)
        if (scaled !== raw) raw.recycle()
        return scaled
    }
}
