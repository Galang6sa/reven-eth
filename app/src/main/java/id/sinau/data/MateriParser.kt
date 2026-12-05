package id.sinau.data

import id.sinau.WIB
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

private val fileExt = Regex("""\.(pdf|pptx?|docx?|xlsx?|zip|rar|png|jpe?g|mp4|txt)$""", RegexOption.IGNORE_CASE)
private val stamp = Regex("""_\d{10,}(?=\.[A-Za-z0-9]+$)""")
private val badChars = Regex("""[\\/:*?"<>|]""")

fun isDownloadable(url: String) = !url.contains("youtu") && fileExt.containsMatchIn(url.substringBefore('?'))

/** Nama file rapi dari URL: decode %20, buang angka timestamp di belakang nama. */
fun fileNameOf(url: String): String {
    val last = android.net.Uri.decode(url.substringBefore('?').substringAfterLast('/'))
    return last.replace(stamp, "").replace(badChars, "_").ifBlank { "file" }
}

/**
 * Format respons /materi belum terdokumentasi, jadi dibaca longgar:
 * cari judul & tanggal dengan beberapa nama kunci umum, dan kumpulkan semua string yang tampak seperti file/tautan.
 */
fun parseMateri(json: Json, body: String, courseId: Int): List<Materi> {
    val root = runCatching { json.parseToJsonElement(body) }.getOrNull() ?: return emptyList()
    val arr: List<JsonElement> = when (root) {
        is JsonArray -> root
        is JsonObject -> (root["data"] as? JsonArray) ?: (root.values.firstOrNull { it is JsonArray } as? JsonArray) ?: emptyList()
        else -> emptyList()
    }
    val out = mutableListOf<Materi>()
    val seenUrls = HashSet<String>()
    arr.forEachIndexed { i, el ->
        val o = el as? JsonObject ?: return@forEachIndexed
        val id = o.text("id", "nomor", "id_materi", "idMateri") ?: "i$i"
        val title = (o.text("judul", "nama", "title", "nama_materi", "materi", "keterangan") ?: "Materi ${i + 1}").trim()
        // ETHOL memakai kunci "created" (ISO); kunci lain disimpan untuk jaga-jaga.
        val date = o.text("created", "created_at", "createdAt", "tanggal", "waktu", "tanggal_upload", "updated_at")?.let(::parseAnyDate)
        // File yang sama sering diunggah ulang untuk beberapa kelas; web ETHOL menampilkannya sekali.
        val found = mutableListOf<String>().also { collectFiles(o, it) }
        // tipe 2 = tautan (YouTube, Drive, dll.) yang tidak selalu berakhiran nama file.
        if (o.text("tipe") == "2") o.text("path")?.let { found += it }
        val all = found.distinct()
        val files = all.filter { seenUrls.add(etholFileUrl(it)) }
        if (all.isNotEmpty() && files.isEmpty()) return@forEachIndexed
        if (files.isEmpty()) {
            out += Materi(courseId, id, title, null, date, out.size)
        } else {
            files.forEachIndexed { j, f ->
                val url = etholFileUrl(f)
                val single = files.size == 1
                out += Materi(
                    courseId, if (single) id else "$id#$j",
                    if (single) title else "$title · ${fileNameOf(url)}", url, date, out.size,
                )
            }
        }
    }
    return out
}

private fun JsonObject.text(vararg keys: String): String? = keys.firstNotNullOfOrNull { k ->
    (this[k] as? JsonPrimitive)?.takeIf { it !is JsonNull }?.content?.takeIf { it.isNotBlank() }
}

private fun collectFiles(el: JsonElement, out: MutableList<String>) {
    when (el) {
        is JsonObject -> el.values.forEach { collectFiles(it, out) }
        is JsonArray -> el.forEach { collectFiles(it, out) }
        is JsonPrimitive -> if (el.isString) {
            val s = el.content.trim()
            if (s.contains("upload/") || fileExt.containsMatchIn(s.substringBefore('?')) || s.contains("youtu")) out += s
        }
    }
}

private val dateFormats = listOf("yyyy-MM-dd HH:mm:ss", "dd-MM-yyyy HH:mm:ss", "yyyy-MM-dd", "dd-MM-yyyy")
    .map { DateTimeFormatter.ofPattern(it) }

fun parseAnyDate(s: String): Long? {
    runCatching { return Instant.parse(s).toEpochMilli() }
    for (f in dateFormats) {
        runCatching { return LocalDateTime.parse(s, f).atZone(WIB).toInstant().toEpochMilli() }
        runCatching { return LocalDate.parse(s, f).atStartOfDay(WIB).toInstant().toEpochMilli() }
    }
    return null
}
