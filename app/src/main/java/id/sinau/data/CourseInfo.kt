package id.sinau.data

import android.content.Context
import androidx.compose.runtime.mutableStateMapOf
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json

/** Info dosen & barang bawaan per matkul, diisi pengguna (tidak ada di ETHOL). */
@Serializable
data class CourseNote(
    val wa: String = "",
    val email: String = "",
    val ruang: String = "",
    val konsultasi: String = "",
    val catatan: String = "",
    /** Barang yang harus dibawa tiap kuliah ini, mis. "laptop", "kabel LAN". */
    val bawa: List<String> = emptyList(),
) {
    val isEmpty: Boolean get() = wa.isBlank() && email.isBlank() && ruang.isBlank() && konsultasi.isBlank() && catatan.isBlank() && bawa.isEmpty()
}

object CourseInfo {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val map = mutableStateMapOf<Int, CourseNote>()
    private fun prefs(ctx: Context) = ctx.getSharedPreferences("sinau_info_dosen", Context.MODE_PRIVATE)

    fun init(ctx: Context) {
        map.clear()
        prefs(ctx).all.forEach { (k, v) ->
            val id = k.toIntOrNull() ?: return@forEach
            val n = (v as? String)?.let { runCatching { json.decodeFromString(CourseNote.serializer(), it) }.getOrNull() } ?: return@forEach
            map[id] = n
        }
    }

    fun get(courseId: Int): CourseNote = map[courseId] ?: CourseNote()

    fun save(ctx: Context, courseId: Int, n: CourseNote) {
        map[courseId] = n
        prefs(ctx).edit().putString(courseId.toString(), json.encodeToString(CourseNote.serializer(), n)).apply()
    }

    /** Semua isi (untuk cadangan). */
    fun exportJson(ctx: Context): String = json.encodeToString(
        MapSerializer(String.serializer(), CourseNote.serializer()),
        prefs(ctx).all.mapNotNull { (k, v) ->
            val n = (v as? String)?.let { runCatching { json.decodeFromString(CourseNote.serializer(), it) }.getOrNull() } ?: return@mapNotNull null
            k to n
        }.toMap(),
    )

    fun importJson(ctx: Context, s: String) {
        val m = runCatching {
            json.decodeFromString(
                MapSerializer(String.serializer(), CourseNote.serializer()), s,
            )
        }.getOrNull() ?: return
        m.forEach { (k, n) -> k.toIntOrNull()?.let { id -> if (get(id).isEmpty) save(ctx, id, n) } }
    }
}
