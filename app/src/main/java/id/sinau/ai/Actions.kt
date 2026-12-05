package id.sinau.ai

import kotlinx.serialization.json.*

/**
 * Aksi yang DIUSULKAN AI (pasang/batal alarm, to-do, ubah jadwal, catatan, blok belajar).
 * Tidak ada yang dijalankan sebelum pengguna menekan "Setujui" di kartu chat.
 */
data class PendingAction(
    val kind: String,
    val title: String,
    val detail: String,
    val payload: JsonObject,
    val state: Int = PENDING,
    val result: String? = null,
    /** id entri riwayat aksi (untuk Batalkan) setelah dijalankan. */
    val logId: String? = null,
) {
    companion object {
        const val PENDING = 0
        const val DONE = 1
        const val REJECTED = 2
        const val FAILED = 3
        const val UNDONE = 4
    }
}

/**
 * Sumber/rujukan sebuah jawaban: data yang dibaca AI atau item yang disebut.
 * [kind]: tugas (ref = id tugas), materi (ref = "courseId/id"), matkul (ref = id), jadwal, kehadiran, todo, alarm, catatan, ringkasan, cari.
 */
data class SourceRef(val kind: String, val ref: String?, val label: String)

/** Dokumen yang dilampirkan ke chat (salinan di memori app). [parts] = jumlah bagian teks @12.000 karakter. */
data class DocRef(val name: String, val path: String, val parts: Int)

/** Data tambahan satu pesan chat. Disimpan sebagai JSON di kolom `proposal` (kolom lama, tanpa migrasi database). */
data class ChatExtras(
    val blocks: List<StudyBlock>? = null,
    val actions: List<PendingAction> = emptyList(),
    val sources: List<SourceRef> = emptyList(),
    val suggestions: List<String> = emptyList(),
    val images: List<String> = emptyList(),
    val docs: List<DocRef> = emptyList(),
    /** Instruksi lengkap yang dikirim ke AI bila beda dari teks gelembung (untuk "Ulangi jawaban"). */
    val prompt: String? = null,
) {
    val isEmpty: Boolean
        get() = blocks == null && actions.isEmpty() && sources.isEmpty() && suggestions.isEmpty() && images.isEmpty() &&
            docs.isEmpty() && prompt == null
}

object ChatCodec {
    fun blocksJson(list: List<StudyBlock>) = buildJsonArray {
        list.forEach { b ->
            addJsonObject {
                put("title", b.title)
                put("start", b.start)
                put("end", b.end)
                b.courseId?.let { put("courseId", it) }
            }
        }
    }

    fun blocksFrom(el: JsonElement?): List<StudyBlock>? = (el as? JsonArray)?.mapNotNull { e ->
        val o = e as? JsonObject ?: return@mapNotNull null
        StudyBlock(
            o.s("title") ?: "Belajar",
            (o["start"] as? JsonPrimitive)?.longOrNull ?: return@mapNotNull null,
            (o["end"] as? JsonPrimitive)?.longOrNull ?: return@mapNotNull null,
            (o["courseId"] as? JsonPrimitive)?.intOrNull,
        )
    }

    fun encode(x: ChatExtras): String? {
        if (x.isEmpty) return null
        return buildJsonObject {
            x.blocks?.let { put("blok", blocksJson(it)) }
            if (x.actions.isNotEmpty()) putJsonArray("aksi") {
                x.actions.forEach { a ->
                    addJsonObject {
                        put("kind", a.kind)
                        put("title", a.title)
                        put("detail", a.detail)
                        put("payload", a.payload)
                        put("state", a.state)
                        a.result?.let { put("result", it) }
                        a.logId?.let { put("log", it) }
                    }
                }
            }
            if (x.sources.isNotEmpty()) putJsonArray("sumber") {
                x.sources.forEach { r ->
                    addJsonObject {
                        put("kind", r.kind)
                        r.ref?.let { put("ref", it) }
                        put("label", r.label)
                    }
                }
            }
            if (x.suggestions.isNotEmpty()) putJsonArray("saran") { x.suggestions.forEach { add(it) } }
            if (x.images.isNotEmpty()) putJsonArray("gambar") { x.images.forEach { add(it) } }
            x.prompt?.let { put("prompt", it) }
            if (x.docs.isNotEmpty()) putJsonArray("dokumen") {
                x.docs.forEach { d ->
                    addJsonObject {
                        put("name", d.name)
                        put("path", d.path)
                        put("parts", d.parts)
                    }
                }
            }
        }.toString()
    }

    /** Membaca format baru (objek) dan format lama (array blok belajar). */
    fun decode(s: String?): ChatExtras {
        if (s.isNullOrBlank()) return ChatExtras()
        val el = runCatching { Json.parseToJsonElement(s) }.getOrNull() ?: return ChatExtras()
        if (el is JsonArray) return ChatExtras(blocks = blocksFrom(el))
        val o = el as? JsonObject ?: return ChatExtras()
        return ChatExtras(
            blocks = blocksFrom(o["blok"]),
            actions = (o["aksi"] as? JsonArray)?.mapNotNull { e ->
                val a = e as? JsonObject ?: return@mapNotNull null
                PendingAction(
                    a.s("kind") ?: return@mapNotNull null,
                    a.s("title").orEmpty(),
                    a.s("detail").orEmpty(),
                    a["payload"] as? JsonObject ?: JsonObject(emptyMap()),
                    (a["state"] as? JsonPrimitive)?.intOrNull ?: PendingAction.PENDING,
                    a.s("result"),
                    a.s("log"),
                )
            }.orEmpty(),
            sources = (o["sumber"] as? JsonArray)?.mapNotNull { e ->
                val r = e as? JsonObject ?: return@mapNotNull null
                SourceRef(r.s("kind") ?: return@mapNotNull null, r.s("ref"), r.s("label").orEmpty())
            }.orEmpty(),
            suggestions = (o["saran"] as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull }.orEmpty(),
            images = (o["gambar"] as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull }.orEmpty(),
            prompt = o.s("prompt"),
            docs = (o["dokumen"] as? JsonArray)?.mapNotNull { e ->
                val d = e as? JsonObject ?: return@mapNotNull null
                DocRef(d.s("name").orEmpty(), d.s("path") ?: return@mapNotNull null, (d["parts"] as? JsonPrimitive)?.intOrNull ?: 1)
            }.orEmpty(),
        )
    }

    private fun JsonObject.s(k: String) = (this[k] as? JsonPrimitive)?.contentOrNull

    /** Pisahkan baris "SARAN: a | b | c" di akhir jawaban menjadi chip saran. */
    fun splitSuggestions(answer: String): Pair<String, List<String>> {
        val lines = answer.trimEnd().lines()
        val idx = lines.indexOfLast { it.trim().startsWith("SARAN:", ignoreCase = true) }
        if (idx < 0) return answer to emptyList()
        val sug = lines[idx].trim().substringAfter(':').split('|')
            .map { it.trim().trim('"', '•', '-', ' ') }.filter { it.length in 2..60 }.take(3)
        val rest = lines.filterIndexed { i, _ -> i != idx }.joinToString("\n").trim()
        return rest to sug
    }
}
