package id.sinau.data

import android.content.Context
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import java.io.File
import java.util.zip.ZipFile

/** Ambil teks dari materi yang sudah diunduh (PDF, PPTX, DOCX, TXT) supaya bisa dibaca AI. Semua di HP. */
object DocText {
    @Volatile private var pdfReady = false

    private fun initPdf(ctx: Context) {
        if (pdfReady) return
        synchronized(this) {
            if (!pdfReady) {
                PDFBoxResourceLoader.init(ctx.applicationContext)
                pdfReady = true
            }
        }
    }

    /** true kalau formatnya bisa dibaca langsung; PPT/DOC lama dikonversi dulu lewat server ETHOL. */
    fun readable(ext: String) = ext.lowercase() in setOf("pdf", "pptx", "docx", "txt", "md", "csv")
    fun needsConversion(ext: String) = ext.lowercase() in setOf("ppt", "doc", "xls", "xlsx")

    /** Teks mentah, dengan cache di cacheDir supaya ekstraksi berat hanya sekali per file. */
    fun extract(ctx: Context, file: File): String {
        val cache = File(ctx.cacheDir, "materi_teks/${file.name}.${file.length()}.${file.lastModified()}.txt")
        if (cache.exists()) return cache.readText()
        val text = when (file.extension.lowercase()) {
            "pdf" -> pdf(ctx, file)
            "pptx" -> pptx(file)
            "docx" -> docx(file)
            else -> file.readText().take(400_000)
        }.replace(Regex("[ \\t]+"), " ").replace(Regex("\\n{3,}"), "\n\n").trim()
        cache.parentFile?.mkdirs()
        cache.writeText(text)
        return text
    }

    private fun pdf(ctx: Context, file: File): String {
        initPdf(ctx)
        return PDDocument.load(file).use { doc ->
            val pages = doc.numberOfPages
            val stripper = PDFTextStripper()
            val sb = StringBuilder()
            // Per halaman supaya AI bisa menyebut nomor slide/halaman.
            for (p in 1..minOf(pages, 300)) {
                stripper.startPage = p
                stripper.endPage = p
                val t = stripper.getText(doc).trim()
                if (t.isNotEmpty()) sb.append("[Halaman ").append(p).append("]\n").append(t).append("\n\n")
            }
            sb.toString()
        }
    }

    private val pptText = Regex("<a:t>([^<]*)</a:t>")
    private val docxPara = Regex("<w:p[ >].*?</w:p>", RegexOption.DOT_MATCHES_ALL)
    private val docxText = Regex("<w:t[^>]*>([^<]*)</w:t>")
    private val slideNo = Regex("""ppt/slides/slide(\d+)\.xml""")

    private fun pptx(file: File): String = ZipFile(file).use { zip ->
        zip.entries().toList()
            .mapNotNull { e -> slideNo.matchEntire(e.name)?.groupValues?.get(1)?.toIntOrNull()?.let { it to e } }
            .sortedBy { it.first }
            .joinToString("\n\n") { (n, e) ->
                val xml = zip.getInputStream(e).bufferedReader().readText()
                "[Slide $n]\n" + pptText.findAll(xml).joinToString("\n") { unescape(it.groupValues[1]) }
            }
    }

    private fun docx(file: File): String = ZipFile(file).use { zip ->
        val entry = zip.getEntry("word/document.xml") ?: return ""
        val xml = zip.getInputStream(entry).bufferedReader().readText()
        docxPara.findAll(xml).joinToString("\n") { p ->
            docxText.findAll(p.value).joinToString("") { unescape(it.groupValues[1]) }
        }
    }

    private fun unescape(s: String) = s.replace("&lt;", "<").replace("&gt;", ">")
        .replace("&quot;", "\"").replace("&apos;", "'").replace("&amp;", "&")
}
