package id.sinau.data

import android.content.Context
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.io.File
import java.security.MessageDigest

/** Satu goresan stabilo. Titik (x,y) dinormalisasi 0..1 terhadap ukuran halaman; [w] relatif terhadap lebar halaman. */
@Serializable
data class InkStroke(val page: Int, val color: Int, val w: Float, val pts: List<Float>, val id: Long = 0)

@Serializable
data class PageNote(val page: Int, val text: String, val at: Long)

/** Anotasi satu dokumen: stabilo, catatan per halaman, dan halaman terakhir yang dibaca. */
@Serializable
data class DocAnnot(
    val key: String,
    val title: String = "",
    val courseId: Int? = null,
    val strokes: List<InkStroke> = emptyList(),
    val notes: List<PageNote> = emptyList(),
    val lastPage: Int = 0,
    val updatedAt: Long = 0,
) {
    fun noteOf(page: Int): PageNote? = notes.firstOrNull { it.page == page }
    fun marked(page: Int): Boolean = notes.any { it.page == page } || strokes.any { it.page == page }
}

/** Disimpan satu file JSON per dokumen di filesDir/anotasi supaya dokumen besar tidak saling memperlambat. */
object Annots {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = false }

    private fun dir(ctx: Context) = File(ctx.filesDir, "anotasi").apply { mkdirs() }

    private fun hash(key: String): String =
        MessageDigest.getInstance("SHA-1").digest(key.toByteArray()).joinToString("") { "%02x".format(it) }.take(20)

    private fun file(ctx: Context, key: String) = File(dir(ctx), hash(key) + ".json")

    fun load(ctx: Context, key: String): DocAnnot =
        runCatching { json.decodeFromString(DocAnnot.serializer(), file(ctx, key).readText()) }.getOrNull()
            ?: DocAnnot(key)

    fun save(ctx: Context, a: DocAnnot) {
        val f = file(ctx, a.key)
        val empty = a.strokes.isEmpty() && a.notes.isEmpty() && a.lastPage == 0
        if (empty) {
            f.delete()
            return
        }
        val tmp = File(f.path + ".tmp")
        tmp.writeText(json.encodeToString(DocAnnot.serializer(), a.copy(updatedAt = System.currentTimeMillis())))
        tmp.renameTo(f)
    }

    fun all(ctx: Context): List<DocAnnot> = dir(ctx).listFiles { f -> f.extension == "json" }.orEmpty()
        .mapNotNull { f -> runCatching { json.decodeFromString(DocAnnot.serializer(), f.readText()) }.getOrNull() }

    fun exportJson(ctx: Context): String = json.encodeToString(ListSerializer(DocAnnot.serializer()), all(ctx))

    /** Pulihkan dari cadangan: dokumen yang sudah punya anotasi di HP ini tidak ditimpa. */
    fun importJson(ctx: Context, s: String) {
        val list = runCatching { json.decodeFromString(ListSerializer(DocAnnot.serializer()), s) }.getOrNull() ?: return
        list.forEach { a -> if (!file(ctx, a.key).exists()) save(ctx, a) }
    }
}
