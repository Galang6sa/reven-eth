package id.sinau.data

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray

/**
 * Cadangan data pribadi (catatan + riwayat chat AI) sebagai satu file JSON.
 * Data ETHOL tidak ikut: itu bisa ditarik ulang kapan saja.
 */
object Backup {
    /** Data "ekstra" dari file cadangan (kunci → JSON mentah), untuk dipulihkan pemanggil. */
    fun extras(text: String): Map<String, String> = runCatching {
        val o = Json.parseToJsonElement(text).jsonObject["ekstra"] as? JsonObject ?: return@runCatching emptyMap<String, String>()
        o.mapNotNull { (k, v) -> (v as? JsonPrimitive)?.contentOrNull?.let { k to it } }.toMap()
    }.getOrDefault(emptyMap())

    private const val VERSION = 1

    /** [extra]: data lain (to-do & jadwal, kartu belajar, info dosen) sebagai JSON mentah per kunci. */
    suspend fun export(notes: List<Note>, chat: ChatDao, extra: Map<String, String> = emptyMap()): String {
        val threads = chat.threadList()
        // Ambil dulu di luar lambda JSON: lambda buildJsonObject bukan coroutine, tidak boleh memanggil fungsi suspend.
        val messages = threads.associate { it.id to chat.messages(it.id) }
        val root = buildJsonObject {
            put("app", "Sinau")
            put("versi", VERSION)
            put("dibuat", System.currentTimeMillis())
            putJsonArray("catatan") {
                notes.forEach { n ->
                    addJsonObject {
                        n.courseId?.let { put("courseId", it) }
                        put("title", n.title)
                        put("body", n.body)
                        put("createdAt", n.createdAt)
                        put("updatedAt", n.updatedAt)
                    }
                }
            }
            putJsonArray("chat") {
                threads.forEach { t ->
                    val msgs = messages[t.id].orEmpty()
                    addJsonObject {
                        put("title", t.title)
                        put("createdAt", t.createdAt)
                        put("updatedAt", t.updatedAt)
                        put("context", t.context)
                        putJsonArray("pesan") {
                            msgs.forEach { m ->
                                addJsonObject {
                                    put("role", m.role)
                                    put("text", m.text)
                                    m.proposal?.let { put("proposal", it) }
                                    put("added", m.added)
                                    put("createdAt", m.createdAt)
                                }
                            }
                        }
                    }
                }
            }
        }
        if (extra.isEmpty()) return root.toString()
        return JsonObject(root + ("ekstra" to buildJsonObject { extra.forEach { (k, v) -> put(k, v) } })).toString()
    }

    /** Mengembalikan (jumlah catatan, jumlah percakapan) yang dipulihkan. Data lama tidak ditimpa, hanya ditambah. */
    suspend fun import(text: String, saveNote: suspend (Note) -> Long, chat: ChatDao): Pair<Int, Int> {
        val root = Json.parseToJsonElement(text).jsonObject
        require(root.str("app") == "Sinau") { "Bukan file cadangan Sinau." }
        var notes = 0
        (root["catatan"] as? JsonArray)?.forEach { el ->
            val o = el as? JsonObject ?: return@forEach
            val now = System.currentTimeMillis()
            saveNote(
                Note(
                    courseId = o.int("courseId"),
                    title = o.str("title").orEmpty(),
                    body = o.str("body").orEmpty(),
                    createdAt = o.long("createdAt") ?: now,
                    updatedAt = o.long("updatedAt") ?: now,
                )
            )
            notes++
        }
        var threads = 0
        (root["chat"] as? JsonArray)?.forEach { el ->
            val o = el as? JsonObject ?: return@forEach
            val now = System.currentTimeMillis()
            val id = chat.insertThread(
                ChatThread(
                    title = o.str("title") ?: "Percakapan",
                    createdAt = o.long("createdAt") ?: now,
                    updatedAt = o.long("updatedAt") ?: now,
                    context = o.str("context") ?: "[]",
                )
            )
            (o["pesan"] as? JsonArray)?.forEach { mEl ->
                val m = mEl as? JsonObject ?: return@forEach
                chat.insertMessage(
                    ChatMessage(
                        threadId = id,
                        role = m.str("role") ?: "assistant",
                        text = m.str("text").orEmpty(),
                        proposal = m.str("proposal"),
                        added = (m["added"] as? JsonPrimitive)?.booleanOrNull ?: false,
                        createdAt = m.long("createdAt") ?: now,
                    )
                )
            }
            threads++
        }
        return notes to threads
    }

    private fun JsonObject.str(k: String) = (this[k] as? JsonPrimitive)?.contentOrNull
    private fun JsonObject.int(k: String) = (this[k] as? JsonPrimitive)?.intOrNull
    private fun JsonObject.long(k: String) = (this[k] as? JsonPrimitive)?.longOrNull
}

/** Data di luar database yang ikut dicadangkan (JSON mentah per kunci), dipakai cadangan manual & mingguan. */
object BackupExtras {
    fun collect(ctx: android.content.Context): Map<String, String> = mapOf(
        "planner" to Planner.exportJson(),
        "study" to Study.exportJson(),
        "infoDosen" to CourseInfo.exportJson(ctx),
        "anotasi" to Annots.exportJson(ctx),
        "belajar" to Learn.exportJson(),
        "rekaman" to Recordings.exportJson(),
        "ai" to AiStore.exportJson(),
    )

    fun restore(ctx: android.content.Context, x: Map<String, String>) {
        x["planner"]?.let { runCatching { Planner.importJson(it) } }
        x["study"]?.let { runCatching { Study.importJson(it) } }
        x["infoDosen"]?.let { runCatching { CourseInfo.importJson(ctx, it) } }
        x["anotasi"]?.let { runCatching { Annots.importJson(ctx, it) } }
        x["belajar"]?.let { runCatching { Learn.importJson(it) } }
        x["rekaman"]?.let { runCatching { Recordings.importJson(it) } }
        x["ai"]?.let { runCatching { AiStore.importJson(it) } }
    }
}
