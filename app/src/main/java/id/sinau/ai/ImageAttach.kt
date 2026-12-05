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

    /** [folder] = subfolder di memori app (chat_img untuk chat, catatan_img untuk gambar catatan). */
    fun save(ctx: Context, uri: Uri, folder: String = "chat_img"): String {
        val bmp = decode(ctx, uri) ?: throw IllegalStateException("Gambar tidak bisa dibuka")
        val f = File(File(ctx.filesDir, folder).apply { mkdirs() }, "img_${System.currentTimeMillis()}.jpg")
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

/**
 * Lampiran dokumen untuk chat (PDF, DOCX, PPTX, TXT, MD, CSV): disalin ke memori app lalu teksnya diambil di HP.
 * Isi dikirim ke AI per bagian; bagian lain dibaca AI lewat alat baca_lampiran.
 */
object DocAttach {
    const val PART = 12_000
    val types = arrayOf(
        "application/pdf",
        "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
        "application/vnd.openxmlformats-officedocument.presentationml.presentation",
        "text/plain", "text/markdown", "text/csv", "text/comma-separated-values",
    )

    fun dir(ctx: Context) = File(ctx.filesDir, "chat_doc").apply { mkdirs() }

    private fun nameOf(ctx: Context, uri: Uri): String {
        val n = runCatching {
            ctx.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
        }.getOrNull()
        return (n ?: uri.lastPathSegment ?: "dokumen").substringAfterLast('/')
    }

    private fun extOf(ctx: Context, uri: Uri, name: String): String {
        val fromName = name.substringAfterLast('.', "").lowercase()
        if (fromName.isNotEmpty()) return fromName
        return when (ctx.contentResolver.getType(uri)) {
            "application/pdf" -> "pdf"
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document" -> "docx"
            "application/vnd.openxmlformats-officedocument.presentationml.presentation" -> "pptx"
            "text/markdown" -> "md"
            "text/csv", "text/comma-separated-values" -> "csv"
            else -> "txt"
        }
    }

    /** Salin + ekstrak teks. Mengembalikan (lampiran, teks). Teks kosong = PDF hasil scan / tidak terbaca. */
    fun save(ctx: Context, uri: Uri): Pair<DocRef, String> {
        val name = nameOf(ctx, uri)
        val ext = extOf(ctx, uri, name)
        require(id.sinau.data.DocText.readable(ext)) { "Format .$ext belum didukung. Pakai PDF, DOCX, PPTX, atau TXT." }
        val base = name.substringBeforeLast('.').replace(Regex("[^A-Za-z0-9 ._-]"), "_").take(60).ifBlank { "dokumen" }
        val f = File(dir(ctx), "${System.currentTimeMillis()}_$base.$ext")
        (ctx.contentResolver.openInputStream(uri) ?: error("Dokumen tidak bisa dibuka")).use { input ->
            f.outputStream().use { input.copyTo(it) }
        }
        require(f.length() <= 40L * 1024 * 1024) { "Dokumen terlalu besar (maks 40 MB)." }
        val text = runCatching { id.sinau.data.DocText.extract(ctx, f) }.getOrDefault("")
        val parts = ((text.length + PART - 1) / PART).coerceAtLeast(1)
        val shown = if (name.contains('.')) name else "$name.$ext"
        return DocRef(shown, f.path, parts) to text
    }

    fun part(text: String, p: Int): String {
        val total = ((text.length + PART - 1) / PART).coerceAtLeast(1)
        val k = p.coerceIn(1, total)
        return text.substring(((k - 1) * PART).coerceAtMost(text.length), minOf(text.length, k * PART))
    }
}
