package id.sinau.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File

/**
 * Perubahan jadwal untuk SATU tanggal (bukan jadwal tetap ETHOL):
 * - "pindah": kuliah [courseId] di [date] (jam [fromStart], opsional) pindah ke [newDate] [newStart]–[newEnd]
 * - "batal":  kuliah di [date] ditiadakan
 * - "tambah": kuliah tambahan/pengganti di [date] [newStart]–[newEnd]
 * Tanggal "YYYY-MM-DD", jam "HH:mm".
 */
@Serializable
data class ScheduleChange(
    val id: String,
    val courseId: Int,
    val kind: String,
    val date: String,
    val fromStart: String? = null,
    val newDate: String? = null,
    val newStart: String? = null,
    val newEnd: String? = null,
    val room: String? = null,
    val note: String? = null,
    val createdAt: Long = 0,
)

/** To-do buatan pengguna (manual, dari AI, foto, atau suara). [due] = epoch ms, opsional. */
@Serializable
data class Todo(
    val id: String,
    val title: String,
    val note: String? = null,
    val courseId: Int? = null,
    val due: Long? = null,
    val done: Boolean = false,
    val alarm: Boolean = false,
    val source: String = "manual",
    val createdAt: Long = 0,
    val doneAt: Long? = null,
)

@Serializable
data class PlannerState(
    val todos: List<Todo> = emptyList(),
    val changes: List<ScheduleChange> = emptyList(),
    /** Kunci to-do otomatis (dari tugas ETHOL / presensi) yang sudah dicentang pengguna. */
    val autoDone: Set<String> = emptySet(),
)

/**
 * Data rencana milik pengguna, disimpan sebagai satu file JSON (bukan di database ETHOL,
 * jadi tidak tertimpa saat sinkron). Dibaca semua layar, alarm, widget, dan kalender.
 */
object Planner {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val _state = MutableStateFlow(PlannerState())
    val state: StateFlow<PlannerState> = _state
    private var file: File? = null

    @Synchronized
    fun init(ctx: Context) {
        if (file != null) return
        val f = File(ctx.applicationContext.filesDir, "planner.json")
        file = f
        _state.value = runCatching { json.decodeFromString(PlannerState.serializer(), f.readText()) }.getOrDefault(PlannerState())
    }

    @Synchronized
    private fun update(block: (PlannerState) -> PlannerState) {
        val next = block(_state.value)
        _state.value = next
        val f = file ?: return
        runCatching {
            val tmp = File(f.parentFile, f.name + ".tmp")
            tmp.writeText(json.encodeToString(PlannerState.serializer(), next))
            tmp.renameTo(f)
        }
    }

    fun newId(prefix: String) = "$prefix${System.currentTimeMillis().toString(36)}${(0..999).random()}"

    // ---- to-do ----
    fun addTodo(t: Todo) = update { s -> s.copy(todos = s.todos + t) }
    fun updateTodo(t: Todo) = update { s -> s.copy(todos = s.todos.map { if (it.id == t.id) t else it }) }
    fun deleteTodo(id: String) = update { s -> s.copy(todos = s.todos.filterNot { it.id == id }) }
    fun toggleTodo(id: String) = update { s ->
        s.copy(todos = s.todos.map {
            if (it.id == id) it.copy(done = !it.done, doneAt = if (it.done) null else System.currentTimeMillis()) else it
        })
    }
    fun toggleAuto(key: String) = update { s ->
        s.copy(autoDone = if (key in s.autoDone) s.autoDone - key else (s.autoDone + key).toList().takeLast(300).toSet())
    }
    /** Buang to-do selesai yang sudah lebih dari 14 hari. */
    fun prune() = update { s ->
        val cut = System.currentTimeMillis() - 14 * 86_400_000L
        s.copy(todos = s.todos.filterNot { it.done && (it.doneAt ?: 0L) < cut })
    }

    fun exportJson(): String = json.encodeToString(PlannerState.serializer(), _state.value)

    /** Gabungkan isi cadangan: to-do & perubahan yang belum ada ditambahkan, tidak menimpa. */
    fun importJson(s: String) {
        val o = runCatching { json.decodeFromString(PlannerState.serializer(), s) }.getOrNull() ?: return
        update { cur ->
            cur.copy(
                todos = cur.todos + o.todos.filter { t -> cur.todos.none { it.id == t.id } },
                changes = cur.changes + o.changes.filter { c -> cur.changes.none { it.id == c.id } },
                autoDone = cur.autoDone + o.autoDone,
            )
        }
    }

    // ---- perubahan jadwal ----
    fun addChange(c: ScheduleChange) = update { s -> s.copy(changes = s.changes + c) }
    fun deleteChange(id: String) = update { s -> s.copy(changes = s.changes.filterNot { it.id == id }) }
}
