package id.sinau.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File

/**
 * Rekaman kuliah. Audio disimpan per potongan 5 menit di filesDir/rekaman/<id>/ supaya bisa ditranskripsi
 * satu per satu (permintaan kecil, bisa dilanjutkan bila terputus).
 * [status]: "rekam" → "siap" → "proses" → "selesai" | "gagal".
 */
@Serializable
data class Recording(
    val id: String,
    val courseId: Int? = null,
    val title: String,
    val startedAt: Long,
    val durationMs: Long = 0,
    val ext: String = "ogg",
    val parts: List<String> = emptyList(),
    /** Transkrip per potongan (null = belum). */
    val texts: List<String?> = emptyList(),
    val summary: String? = null,
    val status: String = "rekam",
    val progress: String? = null,
    val error: String? = null,
    val noteId: Long? = null,
) {
    val transcript: String
        get() = texts.mapIndexedNotNull { i, t ->
            t?.takeIf { it.isNotBlank() }?.let { "[menit ${i * Recordings.PART_MIN}–${(i + 1) * Recordings.PART_MIN}]\n$it" }
        }.joinToString("\n\n")
}

@Serializable
data class RecordingState(val items: List<Recording> = emptyList())

object Recordings {
    const val PART_MIN = 5
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val _state = MutableStateFlow(RecordingState())
    val state: StateFlow<RecordingState> = _state
    private var file: File? = null

    fun dir(ctx: Context, id: String) = File(ctx.applicationContext.filesDir, "rekaman/$id").apply { mkdirs() }

    @Synchronized
    fun init(ctx: Context) {
        if (file != null) return
        val f = File(ctx.applicationContext.filesDir, "rekaman.json")
        file = f
        val loaded = runCatching { json.decodeFromString(RecordingState.serializer(), f.readText()) }.getOrDefault(RecordingState())
        // Proses app baru dimulai: rekaman yang masih "rekam" berarti terhenti mendadak → simpan potongan yang ada.
        // Yang "proses" dilanjutkan oleh pekerja transkripsi (WorkManager) saat dijadwalkan ulang.
        _state.value = loaded.copy(items = loaded.items.map { r ->
            if (r.status != "rekam") r else {
                val parts = dir(ctx, r.id).listFiles().orEmpty().filter { it.length() > 1024 && !it.name.endsWith(".wav") }
                    .map { it.path }.sorted()
                r.copy(status = if (parts.isEmpty()) "gagal" else "siap", parts = parts, texts = List(parts.size) { null },
                    error = if (parts.isEmpty()) "Rekaman terhenti sebelum tersimpan." else null)
            }
        })
        save()
    }

    @Synchronized
    private fun save() {
        val f = file ?: return
        runCatching {
            val tmp = File(f.parentFile, f.name + ".tmp")
            tmp.writeText(json.encodeToString(RecordingState.serializer(), _state.value))
            tmp.renameTo(f)
        }
    }

    @Synchronized
    fun update(id: String, block: (Recording) -> Recording) {
        _state.value = _state.value.copy(items = _state.value.items.map { if (it.id == id) block(it) else it })
        save()
    }

    @Synchronized
    fun add(r: Recording) {
        _state.value = _state.value.copy(items = listOf(r) + _state.value.items)
        save()
    }

    fun get(id: String): Recording? = _state.value.items.firstOrNull { it.id == id }

    @Synchronized
    fun delete(ctx: Context, id: String) {
        dir(ctx, id).deleteRecursively()
        _state.value = _state.value.copy(items = _state.value.items.filterNot { it.id == id })
        save()
    }

    /** Untuk cadangan: hanya teks (transkrip & ringkasan), tanpa audio. */
    fun exportJson(): String = json.encodeToString(
        RecordingState.serializer(),
        RecordingState(_state.value.items.filter { it.summary != null || it.texts.any { t -> t != null } }.map { it.copy(parts = emptyList()) }),
    )

    @Synchronized
    fun importJson(text: String) {
        val o = runCatching { json.decodeFromString(RecordingState.serializer(), text) }.getOrNull() ?: return
        val have = _state.value.items.map { it.id }.toSet()
        val add = o.items.filter { it.id !in have }.map { it.copy(status = if (it.summary != null) "selesai" else "gagal", progress = null) }
        if (add.isEmpty()) return
        _state.value = _state.value.copy(items = (_state.value.items + add).sortedByDescending { it.startedAt })
        save()
    }
}
