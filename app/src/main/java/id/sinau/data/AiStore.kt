package id.sinau.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File

/** Hal yang diingat Blek tentang pengguna (disetujui pengguna). */
@Serializable
data class MemoryItem(val id: String, val text: String, val at: Long)

/** Info tambahan per percakapan (tanpa mengubah database chat). */
@Serializable
data class ThreadMeta(val courseId: Int? = null, val titled: Boolean = false)

/**
 * Satu aksi AI yang sudah dijalankan. [undo] = JSON cara membatalkannya (null = tidak bisa dibatalkan).
 */
@Serializable
data class AiLogEntry(
    val id: String,
    val kind: String,
    val title: String,
    val detail: String = "",
    val at: Long,
    val undo: String? = null,
    val undone: Boolean = false,
    val threadId: Long? = null,
)

@Serializable
data class AiStoreState(
    val memory: List<MemoryItem> = emptyList(),
    /** null = pakai daftar bawaan. */
    val quick: List<String>? = null,
    val threads: Map<String, ThreadMeta> = emptyMap(),
    val log: List<AiLogEntry> = emptyList(),
    /** Nilai jawaban: id pesan → 1 / -1. */
    val ratings: Map<String, Int> = emptyMap(),
)

object AiStore {
    val defaultQuick = listOf(
        "Tugas apa saja yang belum aku kumpulkan?",
        "Susun jadwal belajar minggu ini sesuai deadline",
        "Ringkas hari ini",
        "Kehadiranku aman semua? Berapa jatah absenku?",
        "Ringkas materi terbaru dan bikin 5 soal latihan",
    )

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val _state = MutableStateFlow(AiStoreState())
    val state: StateFlow<AiStoreState> = _state
    private var file: File? = null

    @Synchronized
    fun init(ctx: Context) {
        if (file != null) return
        val f = File(ctx.applicationContext.filesDir, "ai_data.json")
        file = f
        _state.value = runCatching { json.decodeFromString(AiStoreState.serializer(), f.readText()) }.getOrDefault(AiStoreState())
    }

    @Synchronized
    private fun update(block: (AiStoreState) -> AiStoreState) {
        val next = block(_state.value)
        _state.value = next
        val f = file ?: return
        runCatching {
            val tmp = File(f.parentFile, f.name + ".tmp")
            tmp.writeText(json.encodeToString(AiStoreState.serializer(), next))
            tmp.renameTo(f)
        }
    }

    // ---- memori ----
    fun addMemory(text: String): MemoryItem {
        val m = MemoryItem(Planner.newId("m"), text.trim().take(300), System.currentTimeMillis())
        update { s -> s.copy(memory = (s.memory + m).takeLast(40)) }
        return m
    }

    fun editMemory(id: String, text: String) = update { s ->
        s.copy(memory = s.memory.map { if (it.id == id) it.copy(text = text.trim().take(300)) else it })
    }

    fun deleteMemory(id: String) = update { s -> s.copy(memory = s.memory.filterNot { it.id == id }) }

    // ---- tanya cepat ----
    fun quick(): List<String> = _state.value.quick ?: defaultQuick
    fun setQuick(list: List<String>) = update { s -> s.copy(quick = list.map { it.trim() }.filter { it.isNotEmpty() }.distinct().take(12)) }

    // ---- percakapan ----
    fun meta(threadId: Long): ThreadMeta = _state.value.threads[threadId.toString()] ?: ThreadMeta()
    fun setMeta(threadId: Long, m: ThreadMeta) = update { s -> s.copy(threads = s.threads + (threadId.toString() to m)) }
    fun dropMeta(threadId: Long?) = update { s ->
        if (threadId == null) s.copy(threads = emptyMap()) else s.copy(threads = s.threads - threadId.toString())
    }

    // ---- riwayat aksi ----
    fun log(e: AiLogEntry) = update { s -> s.copy(log = (listOf(e) + s.log).take(300)) }
    fun markUndone(id: String) = update { s -> s.copy(log = s.log.map { if (it.id == id) it.copy(undone = true) else it }) }
    fun entry(id: String): AiLogEntry? = _state.value.log.firstOrNull { it.id == id }

    // ---- nilai ----
    fun rate(messageId: Long, v: Int) = update { s ->
        s.copy(ratings = if (v == 0) s.ratings - messageId.toString() else s.ratings + (messageId.toString() to v))
    }

    fun exportJson(): String = json.encodeToString(
        AiStoreState.serializer(),
        // Meta percakapan & nilai terikat id database chat di HP ini; tidak ikut dicadangkan.
        _state.value.copy(threads = emptyMap(), ratings = emptyMap(), log = emptyList()),
    )

    fun importJson(text: String) {
        val o = runCatching { json.decodeFromString(AiStoreState.serializer(), text) }.getOrNull() ?: return
        update { s ->
            s.copy(
                memory = (s.memory + o.memory.filter { m -> s.memory.none { it.text == m.text } }).takeLast(40),
                quick = s.quick ?: o.quick,
            )
        }
    }
}
