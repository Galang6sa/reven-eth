package id.sinau.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File

/** Satu istilah glosarium. [materi] = "courseId/materiId" sumbernya, [page] halaman (mulai 1) bila diketahui. */
@Serializable
data class Term(
    val id: String,
    val courseId: Int? = null,
    val term: String,
    val def: String,
    val source: String? = null,
    val materi: String? = null,
    val page: Int? = null,
    val at: Long = 0,
)

/**
 * Data belajar tambahan: glosarium per matkul dan tanda "sudah dibaca" untuk mode persiapan ujian
 * ([read]: kunci ujian → daftar kunci materi "courseId/materiId").
 */
@Serializable
data class LearnState(
    val terms: List<Term> = emptyList(),
    val read: Map<String, List<String>> = emptyMap(),
)

object Learn {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val _state = MutableStateFlow(LearnState())
    val state: StateFlow<LearnState> = _state
    private var file: File? = null

    @Synchronized
    fun init(ctx: Context) {
        if (file != null) return
        val f = File(ctx.applicationContext.filesDir, "belajar.json")
        file = f
        _state.value = runCatching { json.decodeFromString(LearnState.serializer(), f.readText()) }.getOrDefault(LearnState())
    }

    @Synchronized
    private fun update(block: (LearnState) -> LearnState) {
        val next = block(_state.value)
        _state.value = next
        val f = file ?: return
        runCatching {
            val tmp = File(f.parentFile, f.name + ".tmp")
            tmp.writeText(json.encodeToString(LearnState.serializer(), next))
            tmp.renameTo(f)
        }
    }

    private fun norm(s: String) = s.trim().lowercase().replace(Regex("\\s+"), " ")

    /** Tambah istilah; istilah yang sama di matkul yang sama diperbarui artinya. Mengembalikan jumlah istilah baru. */
    fun addTerms(list: List<Term>): Int {
        var added = 0
        update { s ->
            val cur = s.terms.toMutableList()
            list.forEach { t ->
                val i = cur.indexOfFirst { it.courseId == t.courseId && norm(it.term) == norm(t.term) }
                if (i >= 0) cur[i] = t.copy(id = cur[i].id) else {
                    cur += t
                    added++
                }
            }
            s.copy(terms = cur)
        }
        return added
    }

    fun deleteTerm(id: String) = update { s -> s.copy(terms = s.terms.filterNot { it.id == id }) }

    fun terms(courseId: Int?): List<Term> =
        _state.value.terms.filter { courseId == null || it.courseId == courseId }.sortedBy { norm(it.term) }

    fun setRead(exam: String, materi: String, on: Boolean) = update { s ->
        val cur = s.read[exam].orEmpty()
        val next = if (on) (cur + materi).distinct() else cur - materi
        s.copy(read = s.read + (exam to next))
    }

    fun exportJson(): String = json.encodeToString(LearnState.serializer(), _state.value)

    fun importJson(text: String) {
        val o = runCatching { json.decodeFromString(LearnState.serializer(), text) }.getOrNull() ?: return
        addTerms(o.terms.filter { t -> _state.value.terms.none { it.id == t.id } })
        update { s ->
            val merged = s.read.toMutableMap()
            o.read.forEach { (k, v) -> merged[k] = (merged[k].orEmpty() + v).distinct() }
            s.copy(read = merged)
        }
    }
}
