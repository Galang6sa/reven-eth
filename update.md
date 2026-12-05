# Update Sinau v1.0

Diterapkan otomatis oleh GitHub Actions (apply_update.py), lalu APK baru di-build ke Releases.
Berisi perubahan sejak v0.9 (commit "Terapkan update" terakhir di main).

Baru di v1.0 (update C):
- Belajar & kuis (Materi → Belajar & kuis): pilih file materi, AI membaca isinya lalu mengusulkan set kartu
  (pilihan ganda + kartu hafalan, dengan penjelasan & halaman sumber). Setelah disetujui, latihan dengan
  pengulangan berjarak: benar → muncul lagi makin jarang; salah → muncul lagi 10 menit kemudian.
- Pencarian global (kolom "Cari…" di Beranda): tugas, to-do, materi, isi catatan, matkul, kartu belajar, riwayat chat.
- Foto papan tulis → catatan (Materi → Catatan, atau Ringkasan matkul): foto dibaca AI, disalin rapi,
  lalu diusulkan sebagai catatan (tetap lewat Setujui).
- Catatan otomatis: saat kuliah mulai, draf catatan dibuat (pertemuan ke-, jam, ruang, materi terbaru).
  Tombol "Ringkas materi" & "Kuis" di Ringkasan matkul. Bisa dimatikan di Pengaturan.
- Rekap semester (Pengaturan atau Kehadiran → Lihat rekap semester): kartu kehadiran, tugas, matkul paling rajin,
  dan belajar; ketuk kanan/kiri untuk pindah, bisa dibagikan sebagai gambar.
- Blek otomatis berbadan terang di kartu berlatar gelap.

### `app/build.gradle.kts`
```kotlin
plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
    id("com.google.devtools.ksp")
}

android {
    signingConfigs {
        getByName("debug") {
            storeFile = file("debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
    }
    namespace = "id.sinau"
    compileSdk = 35
    defaultConfig {
        applicationId = "id.sinau"
        minSdk = 26
        targetSdk = 35
        versionCode = 10
        versionName = "1.0"
    }
    buildTypes { release { isMinifyEnabled = false } }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures { compose = true }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.work:work-runtime-ktx:2.10.0")
    implementation("androidx.room:room-runtime:2.6.1")
    implementation("androidx.room:room-ktx:2.6.1")
    ksp("androidx.room:room-compiler:2.6.1")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")
    // Ekstraksi teks PDF materi untuk AI (berjalan di HP)
    implementation("com.tom-roush:pdfbox-android:2.0.27.0")
}
```

### `app/src/main/java/id/sinau/data/ChatDb.kt`
```kotlin
package id.sinau.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

/**
 * Riwayat chat AI disimpan di database terpisah dari cache ETHOL.
 * Cache ETHOL boleh dibuang saat skemanya berubah; riwayat chat tidak ikut terhapus.
 */
@Entity
data class ChatThread(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val createdAt: Long,
    val updatedAt: Long,
    /** Riwayat format OpenAI (termasuk tool-call) dalam JSON, supaya konteks AI bisa dipulihkan. */
    val context: String = "[]",
)

@Entity(indices = [Index("threadId")])
data class ChatMessage(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val threadId: Long,
    val role: String,
    val text: String,
    /** Usulan blok belajar (JSON) bila ada. */
    val proposal: String? = null,
    val added: Boolean = false,
    val createdAt: Long,
)

@Dao
abstract class ChatDao {
    @Query("SELECT * FROM ChatThread ORDER BY updatedAt DESC") abstract fun threads(): Flow<List<ChatThread>>
    @Query("SELECT * FROM ChatThread ORDER BY updatedAt DESC") abstract suspend fun threadList(): List<ChatThread>
    @Query("SELECT * FROM ChatThread WHERE id = :id") abstract suspend fun thread(id: Long): ChatThread?
    @Query("SELECT * FROM ChatMessage WHERE threadId = :threadId ORDER BY id") abstract suspend fun messages(threadId: Long): List<ChatMessage>
    @Query("SELECT * FROM ChatMessage WHERE text LIKE '%' || :q || '%' ORDER BY id DESC LIMIT 20") abstract suspend fun search(q: String): List<ChatMessage>

    @Insert abstract suspend fun insertThread(t: ChatThread): Long
    @Insert abstract suspend fun insertMessage(m: ChatMessage): Long

    @Query("UPDATE ChatThread SET context = :context, updatedAt = :updatedAt WHERE id = :id")
    abstract suspend fun updateContext(id: Long, context: String, updatedAt: Long)
    @Query("UPDATE ChatThread SET title = :title WHERE id = :id") abstract suspend fun rename(id: Long, title: String)
    @Query("UPDATE ChatMessage SET added = 1 WHERE id = :id") abstract suspend fun markAdded(id: Long)
    @Query("UPDATE ChatMessage SET proposal = :extras WHERE id = :id") abstract suspend fun setExtras(id: Long, extras: String?)

    @Query("DELETE FROM ChatMessage WHERE threadId = :id") abstract suspend fun deleteMessages(id: Long)
    @Query("DELETE FROM ChatThread WHERE id = :id") abstract suspend fun deleteThreadRow(id: Long)

    @Transaction
    open suspend fun deleteThread(id: Long) {
        deleteMessages(id)
        deleteThreadRow(id)
    }

    @Query("DELETE FROM ChatMessage") abstract suspend fun deleteAllMessages()
    @Query("DELETE FROM ChatThread") abstract suspend fun deleteAllThreads()

    @Transaction
    open suspend fun deleteAll() {
        deleteAllMessages()
        deleteAllThreads()
    }
}

@Database(entities = [ChatThread::class, ChatMessage::class], version = 1, exportSchema = false)
abstract class ChatDb : RoomDatabase() {
    abstract fun dao(): ChatDao

    companion object {
        @Volatile private var instance: ChatDb? = null

        fun get(ctx: Context): ChatDb = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(ctx.applicationContext, ChatDb::class.java, "sinau_chat.db")
                .build().also { instance = it }
        }
    }
}
```

### `app/src/main/java/id/sinau/data/Study.kt`
```kotlin
package id.sinau.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File

/**
 * Satu kartu: pilihan ganda ([options] + [answer] = indeks benar) atau kartu hafalan ([back]).
 * [box] = kotak Leitner 0..5; makin tinggi makin jarang diulang. [due] = kapan muncul lagi.
 */
@Serializable
data class StudyCard(
    val id: String,
    val q: String,
    val options: List<String> = emptyList(),
    val answer: Int = -1,
    val back: String? = null,
    val explain: String? = null,
    val box: Int = 0,
    val due: Long = 0,
    val right: Int = 0,
    val wrong: Int = 0,
) {
    val isChoice: Boolean get() = options.size >= 2 && answer in options.indices
}

@Serializable
data class Deck(
    val id: String,
    val title: String,
    val courseId: Int? = null,
    val source: String? = null,
    val createdAt: Long = 0,
    val cards: List<StudyCard> = emptyList(),
)

@Serializable
data class StudyState(
    val decks: List<Deck> = emptyList(),
    /** Total jawaban (untuk rekap semester). */
    val answered: Int = 0,
    val correct: Int = 0,
)

/** Kartu belajar & kuis, disimpan sebagai JSON di memori app (tidak ikut sinkron ETHOL). */
object Study {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val _state = MutableStateFlow(StudyState())
    val state: StateFlow<StudyState> = _state
    private var file: File? = null

    /** Jeda ulang per kotak (hari): kotak 1 = besok, 2 = lusa, 3 = 4 hari, dst. */
    private val intervalDays = listOf(0L, 1L, 2L, 4L, 8L, 16L)

    @Synchronized
    fun init(ctx: Context) {
        if (file != null) return
        val f = File(ctx.applicationContext.filesDir, "study.json")
        file = f
        _state.value = runCatching { json.decodeFromString(StudyState.serializer(), f.readText()) }.getOrDefault(StudyState())
    }

    @Synchronized
    private fun update(block: (StudyState) -> StudyState) {
        val next = block(_state.value)
        _state.value = next
        val f = file ?: return
        runCatching {
            val tmp = File(f.parentFile, f.name + ".tmp")
            tmp.writeText(json.encodeToString(StudyState.serializer(), next))
            tmp.renameTo(f)
        }
    }

    fun addDeck(d: Deck) = update { s -> s.copy(decks = listOf(d) + s.decks) }
    fun deleteDeck(id: String) = update { s -> s.copy(decks = s.decks.filterNot { it.id == id }) }

    /** Benar → naik kotak & muncul lagi nanti; salah → kembali ke kotak 1, muncul lagi 10 menit. */
    fun grade(deckId: String, cardId: String, correct: Boolean) = update { s ->
        val now = System.currentTimeMillis()
        s.copy(
            answered = s.answered + 1,
            correct = s.correct + if (correct) 1 else 0,
            decks = s.decks.map { d ->
                if (d.id != deckId) d else d.copy(cards = d.cards.map { c ->
                    if (c.id != cardId) c
                    else if (correct) {
                        val box = (c.box + 1).coerceAtMost(5)
                        c.copy(box = box, due = now + intervalDays[box] * 86_400_000L, right = c.right + 1)
                    } else {
                        c.copy(box = 1, due = now + 10 * 60_000L, wrong = c.wrong + 1)
                    }
                })
            },
        )
    }

    fun dueCount(d: Deck, now: Long = System.currentTimeMillis()) = d.cards.count { it.due <= now }
}
```

### `app/src/main/java/id/sinau/ai/AiTools.kt`
```kotlin
package id.sinau.ai

import androidx.core.text.HtmlCompat
import id.sinau.WIB
import id.sinau.data.Materi
import id.sinau.data.Note
import id.sinau.data.Task
import id.sinau.data.Todo
import id.sinau.data.etholFileUrl
import id.sinau.data.fileNameOf
import id.sinau.ui.AppData
import id.sinau.ui.Kind
import id.sinau.ui.at
import id.sinau.ui.allowanceOf
import id.sinau.ui.attendanceOf
import id.sinau.ui.classesOn
import id.sinau.ui.dateLabel
import id.sinau.ui.dayName
import id.sinau.ui.entriesOn
import id.sinau.ui.hm
import id.sinau.ui.whenText
import kotlinx.serialization.json.*
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZonedDateTime

data class StudyBlock(val title: String, val start: Long, val end: Long, val courseId: Int?)

private const val DAY = 86_400_000L

/** Alat lokal yang boleh dipanggil AI. Semua fakta diambil dari database Sinau, bukan dikarang model. */
class AiTools(
    private val data: () -> AppData,
    private val notes: () -> List<Note>,
    private val materi: () -> List<Materi>,
    private val saveNote: suspend (Note) -> Unit,
    private val onProposal: (List<StudyBlock>) -> Unit,
    /** Unduh (bila perlu) lalu ambil teks materi. Berjalan di HP; hanya potongan teks yang dikirim ke AI. */
    private val readMateri: suspend (Materi) -> String,
    /** (tidak dipakai lagi: alarm kini lewat persetujuan) */
    @Suppress("unused") private val addAlarm: (String, Long) -> String,
    /** Usulan aksi yang menunggu tombol Setujui pengguna. */
    private val onAction: (PendingAction) -> Unit = {},
    /** Catat data yang dibaca untuk ditampilkan sebagai "Sumber" jawaban. */
    private val onSource: (SourceRef) -> Unit = {},
    /** Alarm yang ada: custom ("c:<id>") dan otomatis 7 hari ke depan ("p:<kunci>"). */
    private val alarmList: () -> JsonArray = { JsonArray(emptyList()) },
    private val todos: () -> List<Todo> = { emptyList() },
) {
    val spec: JsonArray = buildJsonArray {
        tool("ringkas_hari_ini", "Ringkasan hari ini: kuliah, tugas belum dikumpulkan, ujian 7 hari ke depan, presensi tidak tercatat.",
            mapOf("detail" to prop("boolean", "Opsional; boleh diabaikan.")))
        tool("daftar_tugas", "Daftar tugas dari ETHOL beserta id, matkul, deadline, status, nilai.",
            mapOf("status" to propEnum("Filter status", listOf("belum", "terkumpul", "dinilai", "semua"))))
        tool("detail_tugas", "Instruksi lengkap, lampiran, dan catatan dosen untuk satu tugas.",
            mapOf("id" to prop("integer", "id tugas dari daftar_tugas")), listOf("id"))
        tool("jadwal", "Kuliah, deadline, dan ujian per hari dalam rentang tanggal (maks 31 hari).",
            mapOf("dari" to prop("string", "YYYY-MM-DD"), "sampai" to prop("string", "YYYY-MM-DD")), listOf("dari", "sampai"))
        tool("slot_kosong", "Waktu kosong 07.00–21.00 di luar kuliah & ujian, untuk menyusun jadwal belajar.",
            mapOf(
                "dari" to prop("string", "YYYY-MM-DD"),
                "sampai" to prop("string", "YYYY-MM-DD"),
                "min_menit" to prop("integer", "Durasi minimal slot, default 60"),
            ), listOf("dari", "sampai"))
        tool("kehadiran", "Rekap kehadiran per mata kuliah, sisa jatah absen sebelum di bawah 75%, dan sesi yang tidak tercatat.",
            mapOf("matkul" to prop("string", "Opsional, sebagian nama matkul")))
        tool("cari", "Cari kata di catatan, judul materi, dan tugas.",
            mapOf("kata" to prop("string", "Kata kunci")), listOf("kata"))
        tool("daftar_materi", "Daftar file materi ETHOL (judul, nama file, tanggal) per mata kuliah.",
            mapOf("matkul" to prop("string", "Opsional, sebagian nama matkul")))
        tool("baca_materi", "Baca ISI file materi (PDF/PPTX/DOCX) untuk meringkas, menjelaskan, atau membuat soal latihan. Teks panjang dibagi per bagian.",
            mapOf(
                "judul" to prop("string", "Judul atau nama file materi, mis. 'Topik 7'"),
                "matkul" to prop("string", "Opsional, sebagian nama matkul untuk mempersempit"),
                "bagian" to prop("integer", "Opsional, bagian ke- (mulai 1) bila teks panjang"),
            ), listOf("judul"))
        tool("daftar_alarm", "Daftar alarm yang aktif (buatan pengguna & otomatis 7 hari ke depan) beserta id-nya.", emptyMap())
        tool("batalkan_alarm", "USULKAN membatalkan alarm (pengguna yang menyetujui). Ambil id dari daftar_alarm.",
            mapOf("id" to prop("string", "id dari daftar_alarm, mis. 'c:1733' atau 'p:kuliah-12-2026-12-07-07.00'")), listOf("id"))
        tool("daftar_todo", "Daftar to-do buatan pengguna (belum & sudah selesai).", emptyMap())
        tool("tambah_todo", "USULKAN to-do/tugas baru (dari permintaan, pengumuman WA, foto, atau suara). Pengguna yang menyetujui.",
            mapOf("item" to buildJsonObject {
                put("type", "array")
                putJsonObject("items") {
                    put("type", "object")
                    putJsonObject("properties") {
                        put("judul", prop("string", "Apa yang harus dikerjakan"))
                        put("tenggat", prop("string", "Opsional, YYYY-MM-DDTHH:mm WIB"))
                        put("matkul_id", prop("integer", "Opsional, id matkul"))
                        put("catatan", prop("string", "Opsional, detail singkat"))
                        put("alarm", prop("boolean", "true kalau pengguna minta diingatkan dengan alarm"))
                    }
                    putJsonArray("required") { add("judul") }
                }
            }), listOf("item"))
        tool("ubah_jadwal", "USULKAN perubahan jadwal kuliah untuk tanggal tertentu saja (dosen memindah, meniadakan, atau menambah kuliah pengganti). Pengguna yang menyetujui.",
            mapOf("perubahan" to buildJsonObject {
                put("type", "array")
                putJsonObject("items") {
                    put("type", "object")
                    putJsonObject("properties") {
                        put("matkul_id", prop("integer", "id matkul (lihat alat jadwal)"))
                        put("jenis", propEnum("pindah = jadwal digeser; batal = ditiadakan; tambah = kuliah tambahan/pengganti", listOf("pindah", "batal", "tambah")))
                        put("tanggal", prop("string", "YYYY-MM-DD tanggal kuliah asal (untuk tambah: tanggal kuliahnya)"))
                        put("jam_asal", prop("string", "Opsional HH:mm jam mulai kuliah asal bila matkul ada 2x sehari"))
                        put("tanggal_baru", prop("string", "Untuk pindah: YYYY-MM-DD"))
                        put("mulai", prop("string", "HH:mm"))
                        put("selesai", prop("string", "Opsional HH:mm"))
                        put("ruang", prop("string", "Opsional"))
                        put("catatan", prop("string", "Opsional, mis. 'online via Zoom'"))
                    }
                    putJsonArray("required") { add("matkul_id"); add("jenis"); add("tanggal") }
                }
            }), listOf("perubahan"))
        tool("buat_kartu_belajar", "USULKAN satu set kartu belajar/kuis (pengguna yang menyetujui). Untuk kuis dari materi: baca_materi dulu.",
            mapOf(
                "judul" to prop("string", "Judul set, mis. 'Kuis Topik 7 – Normalisasi'"),
                "matkul_id" to prop("integer", "Opsional, id matkul"),
                "sumber" to prop("string", "Opsional, judul materi sumber"),
                "kartu" to buildJsonObject {
                    put("type", "array")
                    putJsonObject("items") {
                        put("type", "object")
                        putJsonObject("properties") {
                            put("tanya", prop("string", "Pertanyaan / sisi depan kartu"))
                            put("pilihan", buildJsonObject {
                                put("type", "array")
                                putJsonObject("items") { put("type", "string") }
                                put("description", "Untuk pilihan ganda: 4 opsi. Kosongkan untuk kartu hafalan.")
                            })
                            put("jawaban_benar", prop("integer", "Pilihan ganda: indeks opsi benar (mulai 0)"))
                            put("jawaban", prop("string", "Kartu hafalan: jawaban / sisi belakang"))
                            put("penjelasan", prop("string", "Opsional, alasan singkat + halaman/slide sumber"))
                        }
                        putJsonArray("required") { add("tanya") }
                    }
                },
            ), listOf("judul", "kartu"))
        tool("pasang_alarm", "USULKAN alarm berbunyi pada waktu tertentu (pengguna yang menyetujui). HANYA jika pengguna meminta alarm/dibangunkan/diingatkan dengan bunyi.",
            mapOf(
                "waktu" to prop("string", "YYYY-MM-DDTHH:mm (WIB)"),
                "judul" to prop("string", "Label alarm, mis. 'Bangun, kuliah Pancasila'"),
            ), listOf("waktu"))
        tool("simpan_catatan", "USULKAN catatan baru (pengguna yang menyetujui). HANYA jika pengguna meminta mencatat.",
            mapOf(
                "isi" to prop("string", "Isi catatan"),
                "judul" to prop("string", "Opsional"),
                "matkul_id" to prop("integer", "Opsional, id matkul"),
            ), listOf("isi"))
        tool("usulkan_blok_belajar", "Tampilkan usulan blok belajar ke pengguna. Pengguna yang menekan tombol untuk menambah ke kalender; jangan bilang sudah ditambahkan.",
            mapOf("blok" to buildJsonObject {
                put("type", "array")
                putJsonObject("items") {
                    put("type", "object")
                    putJsonObject("properties") {
                        put("judul", prop("string", "Nama kegiatan belajar"))
                        put("mulai", prop("string", "YYYY-MM-DDTHH:mm"))
                        put("selesai", prop("string", "YYYY-MM-DDTHH:mm"))
                        put("matkul_id", prop("integer", "Opsional"))
                    }
                    putJsonArray("required") { add("judul"); add("mulai"); add("selesai") }
                }
            }), listOf("blok"))
    }

    suspend fun execute(name: String, rawArgs: String): String {
        val a = runCatching { Json.parseToJsonElement(rawArgs.ifBlank { "{}" }).jsonObject }.getOrElse { JsonObject(emptyMap()) }
        val now = ZonedDateTime.now(WIB)
        val d = data()
        val out: JsonElement = try {
            when (name) {
                "ringkas_hari_ini" -> today(d, now)
                "daftar_tugas" -> tasks(d, now, a.str("status") ?: "belum")
                "detail_tugas" -> taskDetail(d, now, a.int("id"))
                "jadwal" -> schedule(d, a.date("dari") ?: now.toLocalDate(), a.date("sampai") ?: now.toLocalDate().plusDays(6))
                "slot_kosong" -> free(d, now, a.date("dari") ?: now.toLocalDate(), a.date("sampai") ?: now.toLocalDate().plusDays(6), a.int("min_menit") ?: 60)
                "kehadiran" -> attendance(d, a.str("matkul"))
                "cari" -> search(d, now, a.str("kata").orEmpty())
                "daftar_materi" -> listMateri(d, a.str("matkul"))
                "baca_materi" -> readDoc(d, a.str("judul").orEmpty(), a.str("matkul"), a.int("bagian") ?: 1)
                "simpan_catatan" -> note(a)
                "pasang_alarm" -> alarm(a)
                "usulkan_blok_belajar" -> propose(a)
                "daftar_alarm" -> alarmList()
                "batalkan_alarm" -> cancelAlarm(a)
                "daftar_todo" -> todoList(d)
                "tambah_todo" -> addTodos(d, a)
                "ubah_jadwal" -> changeSchedule(d, a)
                "buat_kartu_belajar" -> makeDeck(d, a)
                else -> err("Alat tidak dikenal: $name")
            }
        } catch (e: Exception) {
            err(e.message ?: "Gagal menjalankan alat")
        }
        sourceOf(name, a, d)?.let(onSource)
        return out.toString()
    }

    /** Rujukan umum per alat (rujukan spesifik materi dicatat di readDoc). */
    private fun sourceOf(name: String, a: JsonObject, d: AppData): SourceRef? = when (name) {
        "ringkas_hari_ini" -> SourceRef("ringkasan", null, "Ringkasan hari ini")
        "daftar_tugas" -> SourceRef("tugas", null, "Daftar tugas")
        "detail_tugas" -> a.int("id")?.let { id -> d.tasks.firstOrNull { it.id == id }?.let { SourceRef("tugas", id.toString(), it.title) } }
        "jadwal", "slot_kosong" -> SourceRef("jadwal", null, "Jadwal")
        "kehadiran" -> SourceRef("kehadiran", null, "Rekap kehadiran")
        "cari" -> SourceRef("cari", null, "Cari \"${a.str("kata").orEmpty()}\"")
        "daftar_materi" -> SourceRef("materi", null, "Daftar materi")
        "daftar_todo" -> SourceRef("todo", null, "To-do")
        "daftar_alarm" -> SourceRef("alarm", null, "Alarm")
        else -> null
    }

    private fun pending(title: String) = buildJsonObject {
        put("status", "diusulkan; menunggu pengguna menekan Setujui di chat")
        put("aksi", title)
    }

    private fun cancelAlarm(a: JsonObject): JsonObject {
        val id = a.str("id") ?: return err("id alarm kosong; pakai daftar_alarm")
        val found = alarmList().firstOrNull { (it as? JsonObject)?.str("id") == id } as? JsonObject
            ?: return err("Alarm $id tidak ditemukan; pakai daftar_alarm")
        val label = listOfNotNull(found.str("waktu"), found.str("judul")).joinToString(" · ")
        val title = "Batalkan alarm"
        onAction(PendingAction("batal_alarm", title, label, buildJsonObject { put("id", id) }))
        return pending("$title $label")
    }

    private fun todoList(d: AppData) = buildJsonArray {
        todos().sortedWith(compareBy({ it.done }, { it.due ?: Long.MAX_VALUE })).take(40).forEach { t ->
            addJsonObject {
                put("id", t.id)
                put("judul", t.title)
                put("selesai", t.done)
                t.due?.let { put("tenggat", "${dayName(at(it).toLocalDate())} ${dateLabel(at(it).toLocalDate())} ${at(it).format(hm)}") }
                t.courseId?.let { cid -> put("matkul", d.byId[cid]?.nama ?: "-") }
                t.note?.let { put("catatan", it) }
            }
        }
    }

    private fun addTodos(d: AppData, a: JsonObject): JsonObject {
        val arr = a["item"] as? JsonArray ?: return err("item kosong")
        var n = 0
        arr.take(10).forEach { el ->
            val o = el as? JsonObject ?: return@forEach
            val judul = o.str("judul") ?: return@forEach
            val due = o.str("tenggat")?.let(::parseDt)?.atZone(WIB)?.toInstant()?.toEpochMilli()
            val cid = o.int("matkul_id")?.takeIf { d.byId.containsKey(it) }
            val alarm = (o["alarm"] as? JsonPrimitive)?.booleanOrNull == true
            val detail = listOfNotNull(
                cid?.let { d.byId[it]?.nama },
                due?.let { "tenggat ${dayName(at(it).toLocalDate())} ${dateLabel(at(it).toLocalDate())} ${at(it).format(hm)}" },
                if (alarm && due != null) "dengan alarm" else null,
                o.str("catatan"),
            ).joinToString(" · ")
            onAction(PendingAction("todo", judul, detail, buildJsonObject {
                put("judul", judul)
                due?.let { put("due", it) }
                cid?.let { put("courseId", it) }
                o.str("catatan")?.let { put("catatan", it) }
                put("alarm", alarm && due != null)
            }))
            n++
        }
        if (n == 0) return err("Tidak ada item yang valid")
        return buildJsonObject { put("status", "$n to-do diusulkan; menunggu pengguna menekan Setujui") }
    }

    private fun makeDeck(d: AppData, a: JsonObject): JsonObject {
        val arr = a["kartu"] as? JsonArray ?: return err("kartu kosong")
        val cards = arr.take(40).mapNotNull { el ->
            val o = el as? JsonObject ?: return@mapNotNull null
            val q = o.str("tanya") ?: return@mapNotNull null
            val opts = (o["pilihan"] as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull?.trim() }?.filter { it.isNotBlank() }.orEmpty()
            val idx = o.int("jawaban_benar") ?: -1
            val back = o.str("jawaban")
            if (opts.size >= 2 && idx !in opts.indices && back == null) return@mapNotNull null
            if (opts.size < 2 && back == null) return@mapNotNull null
            buildJsonObject {
                put("q", q)
                if (opts.size >= 2 && idx in opts.indices) {
                    putJsonArray("options") { opts.take(6).forEach { add(it) } }
                    put("answer", idx)
                }
                back?.let { put("back", it) }
                o.str("penjelasan")?.let { put("explain", it) }
            }
        }
        if (cards.isEmpty()) return err("Tidak ada kartu yang valid (pilihan ganda butuh pilihan + jawaban_benar, kartu hafalan butuh jawaban)")
        val judul = a.str("judul") ?: "Kartu belajar"
        val cid = a.int("matkul_id")?.takeIf { d.byId.containsKey(it) }
        val choice = cards.count { it.containsKey("options") }
        onAction(PendingAction(
            "kuis", "Simpan ${cards.size} kartu: $judul",
            listOfNotNull(
                cid?.let { d.byId[it]?.nama },
                if (choice > 0) "$choice pilihan ganda" else null,
                if (cards.size - choice > 0) "${cards.size - choice} kartu hafalan" else null,
            ).joinToString(" · "),
            buildJsonObject {
                put("judul", judul)
                cid?.let { put("courseId", it) }
                a.str("sumber")?.let { put("sumber", it) }
                put("kartu", JsonArray(cards))
            },
        ))
        return buildJsonObject { put("status", "${cards.size} kartu diusulkan; menunggu pengguna menekan Setujui. Jangan tulis ulang semua soal di jawaban.") }
    }

    private fun changeSchedule(d: AppData, a: JsonObject): JsonObject {
        val arr = a["perubahan"] as? JsonArray ?: return err("perubahan kosong")
        val problems = mutableListOf<String>()
        var n = 0
        arr.take(10).forEach { el ->
            val o = el as? JsonObject ?: return@forEach
            val cid = o.int("matkul_id")
            val course = cid?.let { d.byId[it] }
            val jenis = o.str("jenis")
            val tgl = o.date("tanggal")
            if (course == null || jenis !in setOf("pindah", "batal", "tambah") || tgl == null) {
                problems += "matkul_id/jenis/tanggal tidak valid: $o"
                return@forEach
            }
            val baru = o.date("tanggal_baru")
            val mulai = o.str("mulai")?.take(5)?.replace('.', ':')
            val selesai = o.str("selesai")?.take(5)?.replace('.', ':')
            if (jenis != "batal" && mulai == null && jenis == "tambah") {
                problems += "kuliah tambahan butuh jam mulai"
                return@forEach
            }
            val day = { x: LocalDate -> "${dayName(x)} ${dateLabel(x)}" }
            val title = when (jenis) {
                "batal" -> "${course.nama} ditiadakan"
                "tambah" -> "Kuliah tambahan ${course.nama}"
                else -> "${course.nama} dipindah"
            }
            val detail = listOfNotNull(
                when (jenis) {
                    "batal" -> day(tgl)
                    "tambah" -> "${day(tgl)} $mulai" + (selesai?.let { "–$it" } ?: "")
                    else -> "dari ${day(tgl)} → ${day(baru ?: tgl)}" + (mulai?.let { " $it" } ?: "") + (selesai?.let { "–$it" } ?: "")
                },
                o.str("ruang"),
                o.str("catatan"),
            ).joinToString(" · ")
            onAction(PendingAction("jadwal", title, detail, buildJsonObject {
                put("courseId", course.id)
                put("kind", jenis)
                put("date", tgl.toString())
                o.str("jam_asal")?.let { put("fromStart", it.take(5).replace('.', ':')) }
                baru?.let { put("newDate", it.toString()) }
                mulai?.let { put("newStart", it) }
                selesai?.let { put("newEnd", it) }
                o.str("ruang")?.let { put("room", it) }
                o.str("catatan")?.let { put("note", it) }
            }))
            n++
        }
        return buildJsonObject {
            put("status", "$n perubahan diusulkan; menunggu pengguna menekan Setujui")
            if (problems.isNotEmpty()) putJsonArray("dilewati") { problems.forEach { add(it) } }
        }
    }

    private fun taskJson(t: Task, d: AppData, now: ZonedDateTime) = buildJsonObject {
        val nowMs = now.toInstant().toEpochMilli()
        put("id", t.id)
        put("judul", t.title)
        put("matkul", d.byId[t.courseId]?.nama ?: "-")
        t.deadline?.let { put("deadline", "${whenText(at(it), now)} (${at(it).toLocalDate()})") }
        put(
            "status", when {
                t.grade != null -> "dinilai"
                t.submittedAt != null -> "terkumpul"
                (t.deadline ?: Long.MAX_VALUE) < nowMs -> "terlewat"
                else -> "belum"
            }
        )
        t.grade?.let { put("nilai", it) }
    }

    private fun today(d: AppData, now: ZonedDateTime): JsonObject {
        val nowMs = now.toInstant().toEpochMilli()
        return buildJsonObject {
            put("sekarang", "${dayName(now.toLocalDate())}, ${now.toLocalDate()} ${now.format(hm)} WIB")
            putJsonArray("kuliah_hari_ini") {
                classesOn(now.toLocalDate(), d.slots, d.byId).forEach { c ->
                    addJsonObject {
                        put("matkul", c.course.nama)
                        put("jam", "${c.start.format(hm)}–${c.end.format(hm)}")
                        put("ruang", c.slot.room ?: "-")
                        put("dosen", c.course.dosen)
                    }
                }
            }
            putJsonArray("tugas_belum") {
                d.tasks.filter { it.submittedAt == null && (it.deadline ?: 0L) > nowMs }
                    .sortedBy { it.deadline }.take(8).forEach { add(taskJson(it, d, now)) }
            }
            putJsonArray("ujian_7_hari") {
                d.exams.filter { (it.start ?: 0L) in nowMs..(nowMs + 7 * DAY) }.sortedBy { it.start }.forEach { e ->
                    addJsonObject {
                        put("matkul", d.byId[e.courseId]?.nama ?: "-")
                        put("jenis", if (e.jenis == 2) "UAS" else "UTS")
                        put("waktu", whenText(at(e.start ?: nowMs), now))
                        put("ruang", e.room ?: "-")
                    }
                }
            }
            put("presensi_tidak_tercatat_7_hari", d.sessions.count { !it.attended && it.time in (nowMs - 7 * DAY)..nowMs })
        }
    }

    private fun tasks(d: AppData, now: ZonedDateTime, status: String) = buildJsonArray {
        val nowMs = now.toInstant().toEpochMilli()
        d.tasks.filter {
            when (status) {
                "terkumpul" -> it.submittedAt != null && it.grade == null
                "dinilai" -> it.grade != null
                "semua" -> true
                else -> it.submittedAt == null && (it.deadline ?: Long.MAX_VALUE) > nowMs - 7 * DAY
            }
        }.sortedBy { it.deadline ?: Long.MAX_VALUE }.take(30).forEach { add(taskJson(it, d, now)) }
    }

    private fun taskDetail(d: AppData, now: ZonedDateTime, id: Int?): JsonObject {
        val t = d.tasks.firstOrNull { it.id == id } ?: return err("Tugas tidak ditemukan")
        return buildJsonObject {
            put("tugas", taskJson(t, d, now))
            put("instruksi", HtmlCompat.fromHtml(t.description.orEmpty(), HtmlCompat.FROM_HTML_MODE_COMPACT).toString().trim().take(3000))
            putJsonArray("lampiran") { t.fileUrls.lines().filter { it.isNotBlank() }.forEach { add(fileNameOf(etholFileUrl(it))) } }
            t.lecturerNote?.let { put("catatan_dosen", it) }
        }
    }

    private fun schedule(d: AppData, from: LocalDate, to: LocalDate) = buildJsonArray {
        var day = from
        var n = 0
        while (!day.isAfter(to) && n < 31) {
            val current = day
            val es = entriesOn(current, d)
            addJsonObject {
                put("tanggal", current.toString())
                put("hari", dayName(current))
                putJsonArray("kegiatan") {
                    es.forEach { e ->
                        addJsonObject {
                            put("jenis", e.kind.label)
                            put("judul", e.title)
                            put("mulai", e.start.format(hm))
                            e.end?.let { put("selesai", it.format(hm)) }
                            if (e.subtitle.isNotBlank()) put("keterangan", e.subtitle)
                        }
                    }
                }
            }
            day = day.plusDays(1)
            n++
        }
    }

    private fun fmt(t: LocalTime) = "%02d.%02d".format(t.hour, t.minute)

    private fun free(d: AppData, now: ZonedDateTime, from: LocalDate, to: LocalDate, minMin: Int) = buildJsonArray {
        val today = now.toLocalDate()
        val endOfDay = LocalTime.of(21, 0)
        var day = maxOf(from, today)
        var n = 0
        while (!day.isAfter(to) && n < 31) {
            val current = day
            day = day.plusDays(1)
            n++
            var cursor = LocalTime.of(7, 0)
            if (current == today) {
                val t = now.toLocalTime()
                if (t.isAfter(LocalTime.of(20, 0))) continue
                cursor = maxOf(cursor, t.withSecond(0).withNano(0).plusMinutes(15))
            }
            val busy = entriesOn(current, d)
                .filter { it.kind == Kind.Kuliah || it.kind == Kind.Ujian }
                .map { it.start.toLocalTime() to (it.end?.toLocalTime() ?: it.start.toLocalTime().plusMinutes(100)) }
                .sortedBy { it.first }
            val slots = mutableListOf<String>()
            for ((s, e) in busy) {
                if (s.isAfter(cursor) && Duration.between(cursor, s).toMinutes() >= minMin) slots += "${fmt(cursor)}–${fmt(s)}"
                if (e.isAfter(cursor)) cursor = e
            }
            if (cursor.isBefore(endOfDay) && Duration.between(cursor, endOfDay).toMinutes() >= minMin) {
                slots += "${fmt(cursor)}–${fmt(endOfDay)}"
            }
            if (slots.isNotEmpty()) addJsonObject {
                put("tanggal", current.toString())
                put("hari", dayName(current))
                putJsonArray("kosong") { slots.forEach { add(it) } }
            }
        }
    }

    private fun attendance(d: AppData, filter: String?): JsonElement {
        val arr = buildJsonArray {
            d.courses.filter { filter == null || it.nama.contains(filter, ignoreCase = true) }.forEach { c ->
                val s = d.sessionsByCourse[c.id].orEmpty()
                val a = attendanceOf(s)
                if (a.total > 0) addJsonObject {
                    put("matkul", c.nama)
                    put("hadir", a.attended)
                    put("total", a.total)
                    put("persen", a.pct ?: 0)
                    val al = allowanceOf(a)
                    put("sisa_jatah_absen", al.left)
                    put("catatan_jatah", "asumsi 16 pertemuan per semester, batas hadir 75%")
                    putJsonArray("tidak_tercatat") {
                        s.filter { !it.attended }.forEach {
                            val t = at(it.time)
                            add("${dayName(t.toLocalDate())} ${dateLabel(t.toLocalDate())} ${t.format(hm)}")
                        }
                    }
                }
            }
        }
        return if (arr.isEmpty()) err("Belum ada data kehadiran. Minta pengguna menekan sinkron di Beranda.") else arr
    }

    private fun search(d: AppData, now: ZonedDateTime, q: String): JsonObject {
        if (q.isBlank()) return err("Kata kunci kosong")
        return buildJsonObject {
            putJsonArray("catatan") {
                notes().filter { it.title.contains(q, true) || it.body.contains(q, true) }.take(6).forEach { n ->
                    addJsonObject {
                        put("judul", n.title.ifBlank { n.body.take(40) })
                        put("isi", n.body.take(500))
                        put("matkul", n.courseId?.let { d.byId[it]?.nama } ?: "Umum")
                    }
                }
            }
            putJsonArray("materi") {
                materi().filter { it.title.contains(q, true) }.take(8).forEach { m ->
                    addJsonObject {
                        put("judul", m.title)
                        put("matkul", d.byId[m.courseId]?.nama ?: "-")
                    }
                }
            }
            putJsonArray("tugas") {
                d.tasks.filter { it.title.contains(q, true) || it.description.orEmpty().contains(q, true) }
                    .take(6).forEach { add(taskJson(it, d, now)) }
            }
        }
    }

    private fun listMateri(d: AppData, matkul: String?) = buildJsonArray {
        materi().filter { it.url != null }
            .filter { m -> matkul == null || d.byId[m.courseId]?.nama?.contains(matkul, true) == true }
            .take(60).forEach { m ->
                addJsonObject {
                    put("id", "${m.courseId}/${m.id}")
                    put("judul", m.title)
                    put("file", fileNameOf(m.url.orEmpty()))
                    put("matkul", d.byId[m.courseId]?.nama ?: "-")
                    m.date?.let { put("tanggal", dateLabel(at(it).toLocalDate())) }
                }
            }
    }

    private suspend fun readDoc(d: AppData, q: String, matkul: String?, part: Int): JsonObject {
        if (q.isBlank()) return err("Judul materi kosong")
        val words = q.lowercase().split(' ', '-', '_').filter { it.length > 1 }
        val pool = materi().filter { it.url != null }
            .filter { m -> matkul == null || d.byId[m.courseId]?.nama?.contains(matkul, true) == true }
        fun score(m: Materi): Int {
            val hay = (m.title + " " + fileNameOf(m.url.orEmpty())).lowercase()
            return if (hay.contains(q.lowercase())) 100 else words.count { hay.contains(it) }
        }
        val ranked = pool.map { it to score(it) }.filter { it.second > 0 }.sortedByDescending { it.second }
        val best = ranked.firstOrNull() ?: return err("Materi \"$q\" tidak ditemukan. Pakai daftar_materi untuk melihat judul yang ada.")
        val tied = ranked.filter { it.second == best.second }
        if (tied.size > 1 && best.second < 100) {
            return buildJsonObject {
                put("pilih_salah_satu", true)
                putJsonArray("kandidat") {
                    tied.take(6).forEach { (m, _) -> add("${m.title} · ${fileNameOf(m.url.orEmpty())} (${d.byId[m.courseId]?.nama ?: "-"})") }
                }
            }
        }
        val m = best.first
        onSource(SourceRef("materi", "${m.courseId}/${m.id}", m.title))
        val text = readMateri(m)
        if (text.isBlank()) return err("Isi file kosong atau berupa gambar hasil scan, jadi teksnya tidak bisa dibaca.")
        val size = 12_000
        val total = (text.length + size - 1) / size
        val p = part.coerceIn(1, total)
        return buildJsonObject {
            put("judul", m.title)
            put("file", fileNameOf(m.url.orEmpty()))
            put("matkul", d.byId[m.courseId]?.nama ?: "-")
            put("bagian", p)
            put("total_bagian", total)
            put("isi", text.substring((p - 1) * size, minOf(text.length, p * size)))
        }
    }

    private fun note(a: JsonObject): JsonObject {
        val isi = a.str("isi") ?: return err("Isi catatan kosong")
        val judul = a.str("judul").orEmpty()
        onAction(PendingAction("catatan", "Simpan catatan" + (if (judul.isNotBlank()) ": $judul" else ""), isi.take(140), buildJsonObject {
            put("isi", isi)
            put("judul", judul)
            a.int("matkul_id")?.let { put("courseId", it) }
        }))
        return pending("simpan catatan")
    }

    private fun alarm(a: JsonObject): JsonObject {
        val t = a.str("waktu")?.let(::parseDt) ?: return err("Format waktu tidak valid; pakai YYYY-MM-DDTHH:mm")
        val ms = t.atZone(WIB).toInstant().toEpochMilli()
        if (ms <= System.currentTimeMillis()) return err("Waktunya sudah lewat")
        val label = a.str("judul") ?: "Alarm"
        val z = at(ms)
        val title = "Pasang alarm ${dayName(z.toLocalDate())} ${dateLabel(z.toLocalDate())} ${z.format(hm)}"
        onAction(PendingAction("alarm", title, label, buildJsonObject { put("judul", label); put("at", ms) }))
        return pending(title)
    }

    private fun propose(a: JsonObject): JsonObject {
        val arr = a["blok"] as? JsonArray ?: return err("blok kosong")
        val blocks = arr.mapNotNull { el ->
            val o = el as? JsonObject ?: return@mapNotNull null
            val s = o.str("mulai")?.let(::parseDt) ?: return@mapNotNull null
            val e = o.str("selesai")?.let(::parseDt) ?: return@mapNotNull null
            if (!e.isAfter(s)) return@mapNotNull null
            StudyBlock(
                o.str("judul") ?: "Belajar",
                s.atZone(WIB).toInstant().toEpochMilli(),
                e.atZone(WIB).toInstant().toEpochMilli(),
                o.int("matkul_id"),
            )
        }.take(14)
        if (blocks.isEmpty()) return err("Format waktu tidak valid; pakai YYYY-MM-DDTHH:mm")
        onProposal(blocks)
        onAction(PendingAction(
            "blok", "Tambah ${blocks.size} blok belajar ke kalender",
            blocks.joinToString("\n") { b ->
                val s = at(b.start)
                "${dayName(s.toLocalDate(), short = true)} ${s.format(hm)}–${at(b.end).format(hm)} ${b.title}"
            },
            buildJsonObject { put("blocks", ChatCodec.blocksJson(blocks)) },
        ))
        return buildJsonObject {
            put("status", "ditampilkan ke pengguna untuk dikonfirmasi")
            put("jumlah", blocks.size)
        }
    }

    private fun parseDt(s: String): LocalDateTime? = runCatching { LocalDateTime.parse(s.trim().take(16)) }.getOrNull()
}

private fun JsonArrayBuilder.tool(name: String, desc: String, props: Map<String, JsonElement>, required: List<String> = emptyList()) {
    addJsonObject {
        put("type", "function")
        putJsonObject("function") {
            put("name", name)
            put("description", desc)
            putJsonObject("parameters") {
                put("type", "object")
                put("properties", JsonObject(props))
                if (required.isNotEmpty()) putJsonArray("required") { required.forEach { add(it) } }
            }
        }
    }
}

private fun prop(type: String, desc: String) = buildJsonObject { put("type", type); put("description", desc) }

private fun propEnum(desc: String, values: List<String>) = buildJsonObject {
    put("type", "string")
    put("description", desc)
    putJsonArray("enum") { values.forEach { add(it) } }
}

private fun err(m: String) = buildJsonObject { put("error", m) }
private fun JsonObject.str(k: String) = (this[k] as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }
private fun JsonObject.int(k: String) = (this[k] as? JsonPrimitive)?.intOrNull ?: str(k)?.toIntOrNull()
private fun JsonObject.date(k: String) = str(k)?.let { runCatching { LocalDate.parse(it.take(10)) }.getOrNull() }
```

### `app/src/main/java/id/sinau/ui/AppViewModel.kt`
```kotlin
package id.sinau.ui

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import id.sinau.WIB
import id.sinau.ai.AiConfig
import id.sinau.ai.AiSession
import id.sinau.ai.AiSettings
import id.sinau.ai.AiTools
import id.sinau.ai.ChatCodec
import id.sinau.ai.ChatExtras
import id.sinau.ai.ChatMsg
import id.sinau.ai.ImageAttach
import id.sinau.ai.PendingAction
import id.sinau.ai.SourceRef
import id.sinau.ai.LlmClient
import id.sinau.ai.StudyBlock
import id.sinau.container
import id.sinau.data.Todo
import id.sinau.data.ScheduleChange
import id.sinau.data.Planner
import id.sinau.data.Deck
import id.sinau.data.StudyCard
import id.sinau.data.Study
import id.sinau.data.*
import id.sinau.system.AlarmPrefs
import id.sinau.system.Alarms
import id.sinau.system.CalendarSync
import id.sinau.system.CustomAlarm
import id.sinau.system.PlannedAlarm
import id.sinau.system.NextWidget
import id.sinau.system.QuietMode
import id.sinau.system.SinauWidget
import id.sinau.system.Weekly
import id.sinau.work.Notifs
import id.sinau.work.PresensiWatch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import java.io.File
import java.time.ZonedDateTime

data class AppData(
    val courses: List<Course> = emptyList(),
    val slots: List<Slot> = emptyList(),
    val tasks: List<Task> = emptyList(),
    val exams: List<Exam> = emptyList(),
    val sessions: List<Session> = emptyList(),
    /** Perubahan jadwal per tanggal & to-do milik pengguna (lihat [Planner]). */
    val changes: List<ScheduleChange> = emptyList(),
    val todos: List<Todo> = emptyList(),
    val autoDone: Set<String> = emptySet(),
) {
    val byId: Map<Int, Course> = courses.associateBy { it.id }
    val sessionsByCourse: Map<Int, List<Session>> = sessions.groupBy { it.courseId }
}

/** Kontrak kuliah yang harus disetujui sebelum presensi bisa dikirim. */
data class KontrakPrompt(val course: Course, val key: String, val kontrak: KontrakDto)

/** Data langsung (tidak disimpan) untuk layar Mode Ujian. */
data class ExamLive(
    val loading: Boolean = true,
    val soalUrl: String? = null,
    val jawaban: JawabanUjianDto? = null,
    val presensi: PresensiStatus? = null,
    val uploading: Boolean = false,
    val error: String? = null,
)

private const val HOUR_MS = 3_600_000L
private val DEFAULT_CHECKLIST = listOf(
    "HP & laptop tercas penuh",
    "Koneksi internet stabil",
    "Presensi ujian",
    "Soal sudah diunduh",
    "Jawaban diunggah sebelum waktu habis",
)

class AppViewModel(private val repo: Repository, app: Context) : ViewModel() {
    private val appCtx: Context = app.applicationContext
    private val filesRoot: File = appCtx.getExternalFilesDir("unduhan") ?: File(appCtx.filesDir, "unduhan")
    private val aiSettings = AiSettings(appCtx)
    private val llm = LlmClient()
    private val chatDao = ChatDb.get(appCtx).dao()
    private val examPrefs = appCtx.getSharedPreferences("sinau_ujian", Context.MODE_PRIVATE)
    private var pendingProposal: List<StudyBlock>? = null

    val now = MutableStateFlow(ZonedDateTime.now(WIB))
    val syncing = MutableStateFlow(false)
    val materiSyncing = MutableStateFlow(false)
    val message = MutableStateFlow<String?>(null)
    val expired = MutableStateFlow(false)
    val lastSync = MutableStateFlow(repo.lastSync)
    val presensi = MutableStateFlow<PresensiStatus?>(null)
    /** Presensi terbuka di luar jadwal (kuliah pengganti), terdeteksi dari notif ETHOL. */
    val pengganti = MutableStateFlow<List<PresensiStatus>>(emptyList())
    val presensiBusy = MutableStateFlow<Int?>(null)
    val kontrakPrompt = MutableStateFlow<KontrakPrompt?>(null)
    val downloading = MutableStateFlow<Set<String>>(emptySet())
    val fileTick = MutableStateFlow(0)
    val calendarOn = MutableStateFlow(CalendarSync.isEnabled(appCtx))
    val examLive = MutableStateFlow(ExamLive())
    val checklistTick = MutableStateFlow(0)
    val alarmPrefs = MutableStateFlow(Alarms.load(appCtx))
    val customAlarms = MutableStateFlow(Alarms.customList(appCtx))
    val alarmPlan = MutableStateFlow<List<PlannedAlarm>>(emptyList())

    val aiConfig = MutableStateFlow(aiSettings.load())
    val chat = MutableStateFlow<List<ChatMsg>>(emptyList())
    /** Gambar (path file) & item yang disebut (@) untuk pesan berikutnya. */
    val attachments = MutableStateFlow<List<String>>(emptyList())
    val mentions = MutableStateFlow<List<SourceRef>>(emptyList())
    private val turnActions = mutableListOf<PendingAction>()
    private val turnSources = mutableListOf<SourceRef>()
    private val actionLock = Mutex()
    val aiStatus = MutableStateFlow<String?>(null)
    val threadId = MutableStateFlow<Long?>(null)
    val threads: StateFlow<List<ChatThread>> = chatDao.threads().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val data: StateFlow<AppData> =
        combine(
            combine(repo.courses, repo.slots, repo.tasks, repo.exams, repo.sessions) { c, s, t, e, ss -> AppData(c, s, t, e, ss) },
            Planner.state,
        ) { d, p -> d.copy(changes = p.changes, todos = p.todos, autoDone = p.autoDone) }
            .stateIn(viewModelScope, SharingStarted.Eagerly, AppData())
    val notes: StateFlow<List<Note>> = repo.notes.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val notifs: StateFlow<List<Notif>> = repo.notifs.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val materi: StateFlow<List<Materi>> = repo.materi.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val aiTools = AiTools(
        data = { data.value },
        notes = { notes.value },
        materi = { materi.value },
        saveNote = { repo.saveNote(it) },
        onProposal = { },
        readMateri = { materiText(it) },
        addAlarm = { _, _ -> "" },
        onAction = { synchronized(turnActions) { turnActions += it } },
        onSource = { synchronized(turnSources) { turnSources += it } },
        alarmList = { alarmsForAi() },
        todos = { Planner.state.value.todos },
    )
    private val session = AiSession(llm, aiTools)

    val userName: String get() = repo.userName

    init {
        viewModelScope.launch {
            while (true) { delay(60_000); now.value = ZonedDateTime.now(WIB) }
        }
    }

    /** Snapshot langsung dari database (tidak menunggu flow UI), dipakai kalender & widget. */
    suspend fun snapshot(): AppData =
        AppData(repo.courses.first(), repo.slots.first(), repo.tasks.first(), repo.exams.first(), repo.sessions.first())

    fun refreshIfStale() {
        viewModelScope.launch {
            if (!repo.hasData() || System.currentTimeMillis() - repo.lastSync > 10 * 60_000) refresh()
        }
    }

    /**
     * manual = tombol ↻ ditekan: rekap presensi dipaksa ditarik ulang.
     * Dulu tombol ini tetap terkunci 6 jam, jadi presensi terlihat "tidak mau sinkron".
     */
    fun refresh(manual: Boolean = false) {
        if (syncing.value) return
        viewModelScope.launch {
            syncing.value = true
            try {
                repo.syncAll()
                runCatching { repo.syncNotifs() }
                runCatching { repo.syncMateri(false) }
                try {
                    val r = repo.syncAttendance(force = manual)
                    if (manual && r.failed > 0) message.value = "Presensi: ${r.ok} matkul tersinkron, ${r.failed} gagal (${r.error})."
                } catch (e: AuthExpired) {
                    throw e
                } catch (e: Exception) {
                    message.value = "Rekap presensi gagal ditarik: ${e.message ?: "cek koneksi"}"
                }
                if (CalendarSync.isEnabled(appCtx)) runCatching { CalendarSync.sync(appCtx, snapshot()) }
                runCatching { SinauWidget.refresh(appCtx) }
            } catch (e: AuthExpired) {
                expired.value = true
            } catch (e: Exception) {
                message.value = "Gagal sinkron. Menampilkan data terakhir."
            } finally {
                refreshAlarms()
                autoNotes()
                syncing.value = false
                lastSync.value = repo.lastSync
                now.value = ZonedDateTime.now(WIB)
            }
        }
    }

    /** Tarik ulang rekap presensi satu matkul (tombol di tab Presensi). */
    fun refreshAttendance(courseId: Int) {
        if (syncing.value) return
        viewModelScope.launch {
            syncing.value = true
            try {
                repo.syncAttendance(force = true, onlyCourse = courseId)
                message.value = "Rekap presensi diperbarui."
            } catch (e: AuthExpired) {
                expired.value = true
            } catch (e: Exception) {
                message.value = "Rekap presensi gagal ditarik: ${e.message ?: "cek koneksi"}"
            } finally {
                syncing.value = false
            }
        }
    }

    fun refreshMateri() {
        if (materiSyncing.value) return
        viewModelScope.launch {
            materiSyncing.value = true
            try {
                repo.syncMateri(force = true)
            } catch (e: AuthExpired) {
                expired.value = true
            } catch (e: Exception) {
                message.value = "Gagal menarik materi."
            } finally {
                materiSyncing.value = false
            }
        }
    }

    // ---------- Presensi ----------

    /**
     * Cek kelas yang sedang berjalan menurut jadwal, ditambah kuliah pengganti:
     * matkul yang notif "dosen membuka presensi"-nya masuk dalam 3 jam terakhir, kapan pun harinya.
     */
    fun checkPresensi() {
        val d = data.value
        val t = ZonedDateTime.now(WIB)
        val cls = classesOn(t.toLocalDate(), d.slots, d.byId)
            .firstOrNull { !t.isBefore(it.start.minusMinutes(5)) && t.isBefore(it.end) }
        viewModelScope.launch {
            if (cls == null) presensi.value = null
            else runCatching { repo.presensiStatus(cls.course) }.onSuccess { presensi.value = it }
            val since = System.currentTimeMillis() - 3 * HOUR_MS
            val ids = runCatching { repo.presensiNotifsSince(since) }.getOrDefault(emptyList())
                .mapNotNull { it.courseId() }.distinct().filter { it != cls?.course?.id }.take(3)
            pengganti.value = ids.mapNotNull { id ->
                d.byId[id]?.let { c -> runCatching { repo.presensiStatus(c) }.getOrNull() }
            }.filter { it.open }
        }
    }

    /** Dipanggil tiap 2 menit saat app terlihat: notif ETHOL baru → presensi pengganti langsung muncul. */
    fun pollNotifs() {
        viewModelScope.launch {
            runCatching { repo.syncNotifs() }.onSuccess { fresh ->
                if (fresh.any { it.code == "PRESENSI-KULIAH" }) checkPresensi()
            }
        }
    }

    /** Presensi 1-tap. Selalu dipicu ketukan pengguna; kunci sesi diambil ulang bila tidak diberikan. */
    fun submitPresensi(courseId: Int, key: String?, kontrakChecked: Boolean = false) {
        if (presensiBusy.value != null) return
        presensiBusy.value = courseId
        viewModelScope.launch {
            try {
                val c = repo.courseList().firstOrNull { it.id == courseId }
                if (c == null) {
                    message.value = "Mata kuliah tidak ditemukan. Tarik sinkron dulu."
                    return@launch
                }
                val k = key ?: repo.presensiStatus(c).takeIf { it.open }?.key
                if (k == null) {
                    message.value = "Presensi ${c.nama} sedang tidak dibuka."
                    return@launch
                }
                when (val r = repo.submitPresensi(c, k, kontrakChecked)) {
                    is PresensiResult.Success -> {
                        message.value = "Presensi ${c.nama} tercatat ✓"
                        Notifs.cancelPresensi(appCtx, c)
                        val s = runCatching { PresensiWatch.check(appCtx, repo, c, 0L) }.getOrNull()
                        val done = s ?: PresensiStatus(c.id, true, k, true, System.currentTimeMillis())
                        if (presensi.value?.courseId == c.id) presensi.value = done
                        pengganti.update { list -> list.filterNot { it.courseId == c.id } }
                    }
                    is PresensiResult.NeedKontrak -> kontrakPrompt.value = KontrakPrompt(c, k, r.kontrak)
                    is PresensiResult.Failed -> message.value = r.message
                }
            } catch (e: AuthExpired) {
                expired.value = true
            } catch (e: Exception) {
                message.value = "Presensi gagal terkirim: ${e.message ?: "cek koneksi"}"
            } finally {
                presensiBusy.value = null
            }
        }
    }

    fun agreeKontrak() {
        val p = kontrakPrompt.value ?: return
        kontrakPrompt.value = null
        viewModelScope.launch {
            val ok = runCatching { repo.setujuKontrak(p.course) }.getOrDefault(false)
            if (!ok) {
                message.value = "Persetujuan kontrak gagal dikirim. Coba lagi atau setujui di web ETHOL."
                return@launch
            }
            submitPresensi(p.course.id, p.key, kontrakChecked = true)
        }
    }

    fun dismissKontrak() { kontrakPrompt.value = null }

    // ---------- Notifikasi ----------

    fun markRead(n: Notif) {
        if (n.unread) viewModelScope.launch { repo.markRead(n.id) }
    }

    fun markAllRead() {
        viewModelScope.launch {
            try {
                repo.markAllRead()
                message.value = "Semua notifikasi ditandai dibaca."
            } catch (e: AuthExpired) {
                expired.value = true
            } catch (e: Exception) {
                message.value = "Ditandai di HP. ETHOL belum menerima (${e.message ?: "koneksi"})."
            }
        }
    }

    // ---------- File ----------

    fun localFile(url: String, folder: String) = File(filesRoot, "$folder/${fileNameOf(url)}")

    fun savedCount(): Int = filesRoot.walkTopDown().count { it.isFile && !it.name.endsWith(".part") }

    fun download(url: String, folder: String, then: (File) -> Unit = {}) {
        if (url in downloading.value) return
        viewModelScope.launch {
            downloading.update { it + url }
            try {
                val f = localFile(url, folder)
                repo.download(url, f)
                fileTick.update { it + 1 }
                then(f)
            } catch (e: AuthExpired) {
                expired.value = true
            } catch (e: Exception) {
                message.value = "Gagal mengunduh file. Coba lagi."
            } finally {
                downloading.update { it - url }
            }
        }
    }

    /** Teks materi untuk AI: unduh bila belum ada, PPT/DOC lama dikonversi server ETHOL ke PDF dulu. */
    private suspend fun materiText(m: Materi): String = withContext(Dispatchers.IO) {
        val url = m.url ?: error("Materi ini tidak punya file.")
        if (!isDownloadable(url)) error("Ini tautan, bukan file: $url")
        val f = localFile(url, "materi/${m.courseId}")
        if (!f.exists()) {
            repo.download(url, f)
            fileTick.update { it + 1 }
        }
        when {
            DocText.readable(f.extension) -> DocText.extract(appCtx, f)
            DocText.needsConversion(f.extension) -> {
                val pdf = File(appCtx.cacheDir, "konversi/${f.nameWithoutExtension}.pdf")
                if (!pdf.exists()) repo.officePreview(url, pdf)
                DocText.extract(appCtx, pdf)
            }
            else -> error("Format .${f.extension} belum bisa dibaca AI.")
        }
    }

    suspend fun contact(c: Course): Pair<String?, String?> = repo.lecturerContact(c)

    fun saveNote(n: Note): Job = viewModelScope.launch { repo.saveNote(n) }
    fun deleteNote(id: Long): Job = viewModelScope.launch { repo.deleteNote(id) }

    fun currentCourseId(): Int? {
        val d = data.value
        val t = ZonedDateTime.now(WIB)
        return classesOn(t.toLocalDate(), d.slots, d.byId).firstOrNull {
            !t.isBefore(it.start.minusMinutes(15)) && !t.isAfter(it.end.plusMinutes(30))
        }?.course?.id
    }

    // ---------- Mode ujian ----------

    fun courseForExam(e: Exam): Course =
        data.value.byId[e.courseId] ?: Course(
            id = e.courseId, kuliahAsal = e.courseId, schema = 4, nama = "Ujian",
            dosen = "", nomorDosen = null, kelas = "", colorIndex = 0,
        )

    fun loadExam(e: Exam) {
        viewModelScope.launch {
            examLive.value = ExamLive(loading = true)
            try {
                val c = courseForExam(e)
                val soal = runCatching { repo.soalUjian(e.id) }.getOrNull()
                val jaw = runCatching { repo.jawabanUjian(e.id) }.getOrNull()
                val pres = runCatching { repo.presensiStatus(c) }.getOrNull()
                examLive.value = ExamLive(loading = false, soalUrl = soal?.let(::etholFileUrl), jawaban = jaw, presensi = pres)
            } catch (ex: AuthExpired) {
                expired.value = true
            } catch (ex: Exception) {
                examLive.value = ExamLive(loading = false, error = ex.message)
            }
        }
    }

    /** Upload jawaban ujian; aturan sama dengan web: format tertentu, maks. 20 MB, maks. 2 kali. */
    fun uploadJawaban(e: Exam, uri: Uri) {
        if (examLive.value.uploading) return
        examLive.update { it.copy(uploading = true) }
        viewModelScope.launch {
            try {
                val (file, name) = withContext(Dispatchers.IO) { copyToCache(uri) }
                val ext = name.substringAfterLast('.', "").lowercase()
                when {
                    ext !in setOf("pdf", "doc", "docx", "xls", "xlsx", "png", "jpg", "jpeg", "zip") ->
                        message.value = "Format tidak didukung. Pakai PDF, DOC/DOCX, XLS/XLSX, JPG/PNG, atau ZIP."
                    file.length() > 20L * 1024 * 1024 -> message.value = "Ukuran file maksimal 20 MB."
                    else -> {
                        val r = repo.kirimJawabanUjian(e.id, file, name)
                        val ok = r.sukses == true || r.success == true
                        message.value = r.text ?: if (ok) "Jawaban terkirim." else "Upload ditolak ETHOL."
                        if (ok) {
                            examPrefs.edit().putBoolean("uploaded-${e.id}", true).apply()
                            loadExam(e)
                        }
                    }
                }
                file.delete()
            } catch (ex: AuthExpired) {
                expired.value = true
            } catch (ex: Exception) {
                message.value = "Upload gagal: ${ex.message ?: "cek koneksi"}"
            } finally {
                examLive.update { it.copy(uploading = false) }
            }
        }
    }

    private fun copyToCache(uri: Uri): Pair<File, String> {
        val cr = appCtx.contentResolver
        val name = cr.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        } ?: "jawaban"
        val f = File(appCtx.cacheDir, "upload/$name")
        f.parentFile?.mkdirs()
        (cr.openInputStream(uri) ?: error("File tidak bisa dibaca")).use { input -> f.outputStream().use { input.copyTo(it) } }
        return f to name
    }

    fun checklist(examId: Int): List<Pair<String, Boolean>> {
        val custom = examPrefs.getString("item-$examId", "").orEmpty().lines().filter { it.isNotBlank() }
        val checked = examPrefs.getStringSet("cek-$examId", emptySet()).orEmpty()
        return (DEFAULT_CHECKLIST + custom).map { it to (it in checked) }
    }

    fun toggleChecklist(examId: Int, item: String) {
        val set = examPrefs.getStringSet("cek-$examId", emptySet()).orEmpty().toMutableSet()
        if (!set.add(item)) set.remove(item)
        examPrefs.edit().putStringSet("cek-$examId", set).apply()
        checklistTick.update { it + 1 }
    }

    fun addChecklist(examId: Int, item: String) {
        val text = item.trim().replace('\n', ' ')
        if (text.isBlank()) return
        val old = examPrefs.getString("item-$examId", "").orEmpty()
        examPrefs.edit().putString("item-$examId", if (old.isBlank()) text else "$old\n$text").apply()
        checklistTick.update { it + 1 }
    }

    // ---------- Alarm ----------

    /** Hitung ulang & pasang alarm 7 hari ke depan dari data terbaru. */
    fun refreshAlarms() {
        viewModelScope.launch {
            runCatching {
                val plan = withContext(Dispatchers.IO) {
                    val snap = snapshot()
                    val p = Alarms.plan(appCtx, snap)
                    Alarms.apply(appCtx, p)
                    runCatching { QuietMode.reschedule(appCtx, snap) }
                    runCatching { NextWidget.refresh(appCtx) }
                    p
                }
                alarmPlan.value = plan
            }.onFailure { message.value = "Alarm gagal dipasang: ${it.message}" }
        }
    }

    fun setAlarmPrefs(p: AlarmPrefs) {
        Alarms.save(appCtx, p)
        alarmPrefs.value = p
        refreshAlarms()
    }

    private fun saveCustom(list: List<CustomAlarm>) {
        Alarms.saveCustom(appCtx, list)
        customAlarms.value = list
        refreshAlarms()
    }

    fun addCustomAlarm(label: String, hour: Int, minute: Int, days: Set<Int>) {
        saveCustom(customAlarms.value + CustomAlarm(System.currentTimeMillis(), label.trim(), hour, minute, days))
        message.value = "Alarm %02d.%02d dipasang.".format(hour, minute)
    }

    /** Alarm sekali di waktu tertentu (dipakai AI: "bangunin aku jam 5"). */
    fun addOneTimeAlarm(label: String, atMs: Long): String {
        if (atMs <= System.currentTimeMillis()) return "Waktunya sudah lewat."
        val t = at(atMs)
        saveCustom(customAlarms.value + CustomAlarm(System.currentTimeMillis(), label.trim(), t.hour, t.minute, emptySet(), atMs))
        return "Alarm \"${label.ifBlank { "Alarm" }}\" dipasang ${dayName(t.toLocalDate())} ${dateLabel(t.toLocalDate())} ${t.format(hm)}."
    }

    fun toggleCustomAlarm(id: Long) = saveCustom(customAlarms.value.map { if (it.id == id) it.copy(enabled = !it.enabled) else it })
    fun deleteCustomAlarm(id: Long) = saveCustom(customAlarms.value.filterNot { it.id == id })

    fun skipAlarm(key: String) {
        Alarms.toggleSkip(appCtx, key)
        refreshAlarms()
    }

    fun testAlarm() {
        Alarms.test(appCtx)
        message.value = "Alarm uji berbunyi 10 detik lagi. Kunci layar HP-mu untuk mencoba tampilan penuhnya."
    }

    // ---------- Kalender ----------

    fun setCalendar(on: Boolean) {
        CalendarSync.setEnabled(appCtx, on)
        calendarOn.value = on
        if (on) syncCalendar() else viewModelScope.launch { runCatching { CalendarSync.clear(appCtx) } }
    }

    fun syncCalendar() {
        viewModelScope.launch {
            message.value = runCatching { CalendarSync.sync(appCtx, snapshot()) }
                .fold({ "Kalender diperbarui: $it acara." }, { "Gagal sinkron kalender: ${it.message}" })
        }
    }

    // ---------- Asisten AI + riwayat ----------

    fun sendAi(text: String) {
        val q = text.trim()
        val imgs = attachments.value
        val refs = mentions.value
        if ((q.isEmpty() && imgs.isEmpty()) || aiStatus.value != null) return
        val shown = q.ifEmpty { "Lihat gambar ini." }
        val cfg = aiConfig.value
        if (!cfg.ready) {
            chat.update {
                it + ChatMsg("user", shown) +
                    ChatMsg("assistant", "AI belum diatur. Buka Pengaturan → Asisten AI, tempel API key, lalu Simpan.")
            }
            return
        }
        attachments.value = emptyList()
        mentions.value = emptyList()
        aiStatus.value = if (imgs.isEmpty()) "Berpikir…" else "Melihat gambar…"
        viewModelScope.launch {
            try {
                val tid = threadId.value ?: chatDao.insertThread(
                    ChatThread(title = shown.take(60), createdAt = System.currentTimeMillis(), updatedAt = System.currentTimeMillis())
                ).also { threadId.value = it }
                val userExtras = ChatExtras(sources = refs, images = imgs)
                val userId = chatDao.insertMessage(
                    ChatMessage(threadId = tid, role = "user", text = shown, proposal = ChatCodec.encode(userExtras), createdAt = System.currentTimeMillis())
                )
                chat.update { it + ChatMsg("user", shown, id = userId, extras = userExtras) }
                synchronized(turnActions) { turnActions.clear() }
                synchronized(turnSources) { turnSources.clear() }
                val prompt = buildString {
                    append(shown)
                    if (refs.isNotEmpty()) {
                        append("\n\n(Yang disebut pengguna: ")
                        append(refs.joinToString("; ") { r -> "${r.kind} id ${r.ref} \"${r.label}\"" })
                        append(")")
                    }
                }
                val b64 = withContext(Dispatchers.IO) {
                    imgs.mapNotNull { p -> runCatching { android.util.Base64.encodeToString(File(p).readBytes(), android.util.Base64.NO_WRAP) }.getOrNull() }
                }
                val answer = try {
                    session.ask(cfg, systemPrompt(), prompt, b64) { name -> aiStatus.value = toolLabel(name) }
                } catch (e: Exception) {
                    "Gagal menghubungi AI: ${e.message ?: "periksa koneksi"}"
                }
                val (body, suggestions) = ChatCodec.splitSuggestions(cleanText(answer))
                val (clean, mentioned) = resolveMentions(body)
                val sources = (mentioned + synchronized(turnSources) { turnSources.toList() })
                    .distinctBy { "${it.kind}|${it.ref}|${it.label}" }.take(8)
                val extras = ChatExtras(
                    actions = synchronized(turnActions) { turnActions.toList() },
                    sources = sources,
                    suggestions = suggestions,
                )
                val at = System.currentTimeMillis()
                val aid = chatDao.insertMessage(
                    ChatMessage(threadId = tid, role = "assistant", text = clean, proposal = ChatCodec.encode(extras), createdAt = at)
                )
                chatDao.updateContext(tid, session.snapshot().toString(), at)
                chat.update { it + ChatMsg("assistant", clean, id = aid, extras = extras) }
            } catch (e: Exception) {
                message.value = "Chat gagal disimpan: ${e.message}"
            } finally {
                aiStatus.value = null
            }
        }
    }

    /** Ganti token [[tugas:ID]] / [[materi:ID]] / [[matkul:ID]] / [[todo:ID]] di jawaban AI dengan nama, dan jadikan rujukan. */
    private fun resolveMentions(text: String): Pair<String, List<SourceRef>> {
        val refs = mutableListOf<SourceRef>()
        val d = data.value
        val out = Regex("""\[\[(tugas|materi|matkul|todo):([^\]]+)]]""").replace(text) { m ->
            val kind = m.groupValues[1]
            val id = m.groupValues[2].trim()
            val label = when (kind) {
                "tugas" -> id.toIntOrNull()?.let { i -> d.tasks.firstOrNull { it.id == i }?.title }
                "materi" -> materi.value.firstOrNull { "${it.courseId}/${it.id}" == id }?.title
                "matkul" -> id.toIntOrNull()?.let { i -> d.byId[i]?.nama }
                else -> Planner.state.value.todos.firstOrNull { it.id == id }?.title
            }
            if (label == null) {
                ""
            } else {
                refs += SourceRef(kind, id, label)
                label
            }
        }
        return out.replace(Regex("[ \t]{2,}"), " ") to refs
    }

    fun attachImage(uri: Uri) {
        viewModelScope.launch {
            val path = withContext(Dispatchers.IO) { runCatching { ImageAttach.save(appCtx, uri) }.getOrNull() }
            if (path == null) message.value = "Gambar tidak bisa dibuka."
            else attachments.update { (it + path).takeLast(3) }
        }
    }

    fun removeAttachment(path: String) = attachments.update { it - path }

    // ---------- Catatan dari foto & catatan otomatis ----------

    /**
     * Foto papan tulis/slide → chat baru dengan foto terlampir → AI menyalin & merapikan,
     * lalu mengusulkan catatan (tetap lewat tombol Setujui).
     */
    fun photoToNote(uri: Uri, courseId: Int?) {
        viewModelScope.launch {
            val path = withContext(Dispatchers.IO) { runCatching { ImageAttach.save(appCtx, uri) }.getOrNull() }
            if (path == null) {
                message.value = "Foto tidak bisa dibaca."
                return@launch
            }
            newChat()
            mentions.value = emptyList()
            attachments.value = listOf(path)
            val c = courseId?.let { data.value.byId[it] }
            sendAi(
                "Ini foto papan tulis/slide kuliah" + (c?.let { " ${it.nama} (matkul_id ${it.id})" } ?: "") +
                    ". Salin isinya jadi catatan yang rapi: poin-poin, rumus/kode ditulis jelas, tandai bagian yang tidak terbaca. " +
                    "Lalu panggil simpan_catatan dengan judul yang sesuai.",
            )
        }
    }

    private val uiPrefs = appCtx.getSharedPreferences("sinau_ui", Context.MODE_PRIVATE)
    val autoNote = MutableStateFlow(uiPrefs.getBoolean("autoNote", true))

    fun setAutoNote(v: Boolean) {
        uiPrefs.edit().putBoolean("autoNote", v).apply()
        autoNote.value = v
        if (v) autoNotes()
    }

    /**
     * Draf catatan otomatis untuk tiap kuliah hari ini yang sudah mulai: judul, pertemuan ke-, jam & ruang,
     * materi terbaru matkul itu, dan tempat menulis. Tidak dibuat dua kali.
     */
    fun autoNotes() {
        if (!autoNote.value) return
        viewModelScope.launch {
            runCatching {
                val now = ZonedDateTime.now(WIB)
                val nowMs = now.toInstant().toEpochMilli()
                val today = now.toLocalDate()
                val d = data.value
                val existing = repo.noteList()
                classesOn(today, d.slots, d.byId).filter { !now.isBefore(it.start) }.forEach { c ->
                    val title = "Kuliah ${c.course.nama} · ${dayName(today)} ${dateLabel(today)}"
                    if (existing.any { it.courseId == c.course.id && it.title == title }) return@forEach
                    val meeting = d.sessionsByCourse[c.course.id].orEmpty().count { it.time <= nowMs + 3_600_000L }.coerceAtLeast(1)
                    val recent = materi.value
                        .filter { it.courseId == c.course.id && it.url != null && (it.date ?: 0L) > nowMs - 8 * 86_400_000L }
                        .take(4)
                    val body = buildString {
                        append("Pertemuan ke-$meeting · ${c.start.format(hm)}–${c.end.format(hm)}")
                        c.slot.room?.let { append(" · $it") }
                        append("\n")
                        if (recent.isNotEmpty()) append("Materi terbaru: ${recent.joinToString("; ") { it.title }}\n")
                        append("\nCatatan:\n• ")
                    }
                    val t = System.currentTimeMillis()
                    repo.saveNote(Note(courseId = c.course.id, title = title, body = body, createdAt = t, updatedAt = t))
                }
            }
        }
    }

    suspend fun searchChats(q: String): List<ChatMessage> = runCatching { chatDao.search(q.trim()) }.getOrDefault(emptyList())
    fun addMention(r: SourceRef) = mentions.update { (it.filterNot { m -> m.kind == r.kind && m.ref == r.ref } + r).takeLast(5) }
    fun removeMention(r: SourceRef) = mentions.update { it - r }

    /** Alarm untuk alat AI (daftar_alarm & batalkan_alarm). */
    private fun alarmsForAi(): JsonArray = buildJsonArray {
        val now = ZonedDateTime.now(WIB)
        customAlarms.value.forEach { c ->
            addJsonObject {
                put("id", "c:${c.id}")
                put("judul", c.label.ifBlank { "Alarm" })
                put("waktu", c.at?.let { ms -> "${dayName(at(ms).toLocalDate())} ${dateLabel(at(ms).toLocalDate())} ${at(ms).format(hm)}" }
                    ?: ("%02d.%02d".format(c.hour, c.minute) + if (c.days.isEmpty()) " sekali" else " rutin"))
                put("aktif", c.enabled)
                put("jenis", "buatan pengguna")
            }
        }
        val plan = runCatching { Alarms.plan(appCtx, data.value) }.getOrDefault(alarmPlan.value)
        plan.filterNot { it.key.startsWith("custom-") }.take(30).forEach { p ->
            addJsonObject {
                put("id", "p:${p.key}")
                put("judul", p.title)
                put("waktu", Alarms.describe(p, now))
                put("jenis", "otomatis (${p.kind})")
            }
        }
    }

    /** Pengguna menekan Setujui/Tolak pada kartu aksi AI. Baru di sini perubahan benar-benar dijalankan. */
    fun decideAction(msgIndex: Int, actIndex: Int, approve: Boolean) {
        viewModelScope.launch {
            actionLock.withLock {
                val msg = chat.value.getOrNull(msgIndex) ?: return@withLock
                val act = msg.extras.actions.getOrNull(actIndex) ?: return@withLock
                if (act.state != PendingAction.PENDING) return@withLock
                val updated = if (!approve) {
                    act.copy(state = PendingAction.REJECTED)
                } else {
                    runCatching { runAction(act) }.fold(
                        { act.copy(state = PendingAction.DONE, result = it) },
                        { act.copy(state = PendingAction.FAILED, result = it.message ?: "Gagal") },
                    )
                }
                val cur = chat.value.getOrNull(msgIndex) ?: return@withLock
                val ex = cur.extras.copy(actions = cur.extras.actions.mapIndexed { i, a -> if (i == actIndex) updated else a })
                chat.update { l -> l.mapIndexed { i, m -> if (i == msgIndex) m.copy(extras = ex) else m } }
                if (cur.id > 0) runCatching { chatDao.setExtras(cur.id, ChatCodec.encode(ex)) }
                if (approve) updated.result?.let { message.value = it }
            }
        }
    }

    fun approveAll(msgIndex: Int) {
        val msg = chat.value.getOrNull(msgIndex) ?: return
        msg.extras.actions.forEachIndexed { i, a -> if (a.state == PendingAction.PENDING) decideAction(msgIndex, i, true) }
    }

    private suspend fun runAction(a: PendingAction): String {
        val p = a.payload
        fun s(k: String) = (p[k] as? JsonPrimitive)?.contentOrNull
        fun l(k: String) = (p[k] as? JsonPrimitive)?.longOrNull
        fun i(k: String) = (p[k] as? JsonPrimitive)?.intOrNull
        return when (a.kind) {
            "alarm" -> {
                val atMs = l("at") ?: throw IllegalStateException("Waktu alarm tidak ada")
                if (atMs <= System.currentTimeMillis()) throw IllegalStateException("Waktunya sudah lewat")
                val res = addOneTimeAlarm(s("judul").orEmpty(), atMs)
                // Cadangan di app Jam HP (hanya bisa untuk ≤ 24 jam lagi).
                if (Alarms.useClockApp(appCtx) && atMs - System.currentTimeMillis() < 86_400_000L) {
                    val z = at(atMs)
                    if (Alarms.setInClockApp(appCtx, s("judul").orEmpty(), z.hour, z.minute)) return "$res Juga dipasang di app Jam."
                }
                res
            }
            "batal_alarm" -> {
                val id = s("id").orEmpty()
                when {
                    id.startsWith("c:") -> {
                        val cid = id.removePrefix("c:").toLongOrNull() ?: throw IllegalStateException("id alarm tidak valid")
                        if (customAlarms.value.none { it.id == cid }) throw IllegalStateException("Alarm sudah tidak ada")
                        deleteCustomAlarm(cid)
                    }
                    id.startsWith("p:") -> {
                        val key = id.removePrefix("p:")
                        if (key !in Alarms.skipped(appCtx)) Alarms.toggleSkip(appCtx, key)
                        refreshAlarms()
                    }
                    else -> throw IllegalStateException("id alarm tidak valid")
                }
                "Alarm dibatalkan."
            }
            "todo" -> {
                Planner.addTodo(
                    Todo(
                        id = Planner.newId("t"), title = s("judul").orEmpty().ifBlank { "To-do" }, note = s("catatan"),
                        courseId = i("courseId"), due = l("due"), alarm = (p["alarm"] as? JsonPrimitive)?.booleanOrNull == true,
                        source = "ai", createdAt = System.currentTimeMillis(),
                    ),
                )
                refreshAlarms()
                "To-do ditambahkan."
            }
            "jadwal" -> {
                Planner.addChange(
                    ScheduleChange(
                        id = Planner.newId("j"), courseId = i("courseId") ?: throw IllegalStateException("Matkul tidak ada"),
                        kind = s("kind") ?: "pindah", date = s("date") ?: throw IllegalStateException("Tanggal tidak ada"),
                        fromStart = s("fromStart"), newDate = s("newDate"), newStart = s("newStart"), newEnd = s("newEnd"),
                        room = s("room"), note = s("note"), createdAt = System.currentTimeMillis(),
                    ),
                )
                plannerChanged()
                "Jadwal minggu itu diperbarui."
            }
            "catatan" -> {
                val t = System.currentTimeMillis()
                repo.saveNote(Note(courseId = i("courseId"), title = s("judul").orEmpty(), body = s("isi").orEmpty(), createdAt = t, updatedAt = t))
                "Catatan disimpan."
            }
            "blok" -> {
                val blocks = ChatCodec.blocksFrom(p["blocks"]).orEmpty()
                val n = CalendarSync.addStudyBlocks(appCtx, blocks)
                if (n <= 0) throw IllegalStateException("Aktifkan sinkron kalender di Pengaturan dulu.")
                "$n blok belajar ditambahkan ke kalender."
            }
            "kuis" -> {
                val cards = (p["kartu"] as? JsonArray).orEmpty().mapIndexedNotNull { idx, el ->
                    val o = el as? JsonObject ?: return@mapIndexedNotNull null
                    StudyCard(
                        id = "k$idx",
                        q = (o["q"] as? JsonPrimitive)?.contentOrNull ?: return@mapIndexedNotNull null,
                        options = (o["options"] as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull }.orEmpty(),
                        answer = (o["answer"] as? JsonPrimitive)?.intOrNull ?: -1,
                        back = (o["back"] as? JsonPrimitive)?.contentOrNull,
                        explain = (o["explain"] as? JsonPrimitive)?.contentOrNull,
                    )
                }
                if (cards.isEmpty()) throw IllegalStateException("Kartu kosong")
                Study.addDeck(Deck(Planner.newId("d"), s("judul") ?: "Kartu belajar", i("courseId"), s("sumber"), System.currentTimeMillis(), cards))
                "${cards.size} kartu disimpan. Buka Materi → Belajar & kuis."
            }
            else -> throw IllegalStateException("Aksi tidak dikenal")
        }
    }

    // ---------- To-do & perubahan jadwal ----------

    /** Jadwal/to-do berubah: alarm, mode senyap, widget, dan kalender ikut dihitung ulang. */
    private fun plannerChanged() {
        refreshAlarms()
        viewModelScope.launch {
            runCatching { SinauWidget.refresh(appCtx) }
            if (CalendarSync.isEnabled(appCtx)) runCatching { CalendarSync.sync(appCtx, data.value) }
        }
    }

    fun addTodo(title: String, courseId: Int?, due: Long?, alarm: Boolean, note: String? = null) {
        if (title.isBlank()) return
        Planner.addTodo(
            Todo(
                id = Planner.newId("t"), title = title.trim(), note = note?.takeIf { it.isNotBlank() }, courseId = courseId,
                due = due, alarm = alarm && due != null, source = "manual", createdAt = System.currentTimeMillis(),
            ),
        )
        plannerChanged()
    }

    fun toggleTodo(id: String) {
        Planner.toggleTodo(id)
        plannerChanged()
    }

    fun deleteTodo(id: String) {
        Planner.deleteTodo(id)
        plannerChanged()
    }

    fun toggleAutoTodo(key: String) = Planner.toggleAuto(key)

    fun previewWeekly() {
        viewModelScope.launch(Dispatchers.IO) { runCatching { Weekly.post(appCtx, snapshot()) } }
    }

    fun deleteChange(id: String) {
        Planner.deleteChange(id)
        plannerChanged()
    }

    /** Percakapan baru; yang lama tetap tersimpan di riwayat. */
    fun newChat() {
        if (aiStatus.value != null) return
        session.reset()
        threadId.value = null
        chat.value = emptyList()
    }

    fun clearChat() = newChat()

    fun openThread(id: Long) {
        if (aiStatus.value != null) return
        viewModelScope.launch {
            val t = chatDao.thread(id) ?: return@launch
            val msgs = chatDao.messages(id)
            session.restore(runCatching { Json.parseToJsonElement(t.context) as? JsonArray }.getOrNull() ?: JsonArray(emptyList()))
            threadId.value = id
            chat.value = msgs.map { m ->
                val ex = ChatCodec.decode(m.proposal)
                ChatMsg(m.role, m.text, ex.blocks, m.added, m.id, ex)
            }
        }
    }

    fun deleteThread(id: Long) {
        viewModelScope.launch {
            chatDao.deleteThread(id)
            if (threadId.value == id) newChat()
        }
    }

    fun deleteAllThreads() {
        viewModelScope.launch {
            chatDao.deleteAll()
            newChat()
        }
    }

    fun acceptBlocks(index: Int) {
        val msg = chat.value.getOrNull(index) ?: return
        val blocks = msg.proposal ?: return
        viewModelScope.launch {
            val added = runCatching { CalendarSync.addStudyBlocks(appCtx, blocks) }.getOrDefault(0)
            if (added > 0) {
                chat.update { list -> list.mapIndexed { i, m -> if (i == index) m.copy(added = true) else m } }
                if (msg.id > 0) chatDao.markAdded(msg.id)
            }
            message.value = if (added > 0) "$added blok belajar ditambahkan ke kalender."
            else "Belum bisa menambah ke kalender. Aktifkan sinkron kalender di Pengaturan."
        }
    }

    private fun encodeBlocks(list: List<StudyBlock>): String = buildJsonArray {
        list.forEach { b ->
            addJsonObject {
                put("title", b.title)
                put("start", b.start)
                put("end", b.end)
                b.courseId?.let { put("courseId", it) }
            }
        }
    }.toString()

    private fun decodeBlocks(s: String): List<StudyBlock>? = runCatching {
        (Json.parseToJsonElement(s) as JsonArray).mapNotNull { el ->
            val o = el as? JsonObject ?: return@mapNotNull null
            StudyBlock(
                (o["title"] as? JsonPrimitive)?.contentOrNull ?: "Belajar",
                (o["start"] as? JsonPrimitive)?.longOrNull ?: return@mapNotNull null,
                (o["end"] as? JsonPrimitive)?.longOrNull ?: return@mapNotNull null,
                (o["courseId"] as? JsonPrimitive)?.intOrNull,
            )
        }
    }.getOrNull()

    fun saveAi(c: AiConfig) {
        aiSettings.save(c)
        aiConfig.value = c
        session.reset()
    }

    suspend fun loadModels(c: AiConfig): List<String> =
        llm.models(c).filterNot { m -> listOf("embed", "imagen", "tts", "veo", "aqa", "image", "audio").any { it in m } }

    suspend fun testAi(c: AiConfig): String = llm.ping(c)

    // ---------- Cadangan ----------

    fun exportBackup(uri: Uri) {
        viewModelScope.launch {
            message.value = runCatching {
                val text = Backup.export(repo.noteList(), chatDao)
                withContext(Dispatchers.IO) {
                    (appCtx.contentResolver.openOutputStream(uri) ?: error("Tidak bisa menulis file")).use {
                        it.write(text.toByteArray())
                    }
                }
                "Cadangan tersimpan."
            }.getOrElse { "Gagal menyimpan cadangan: ${it.message}" }
        }
    }

    fun importBackup(uri: Uri) {
        viewModelScope.launch {
            message.value = runCatching {
                val text = withContext(Dispatchers.IO) {
                    (appCtx.contentResolver.openInputStream(uri) ?: error("Tidak bisa membaca file")).use { it.readBytes().decodeToString() }
                }
                val (n, t) = Backup.import(text, { repo.saveNote(it) }, chatDao)
                "Dipulihkan: $n catatan, $t percakapan."
            }.getOrElse { "Gagal memulihkan: ${it.message}" }
        }
    }

    // ---------- Diagnostik ----------

    fun diagnostics(): List<Pair<String, String>> = listOf(
        "Sinkron terakhir" to (if (repo.lastSync == 0L) "belum pernah" else agoText(repo.lastSync, ZonedDateTime.now(WIB))),
        "Rekap presensi" to (if (repo.lastAttendanceSync == 0L) "belum pernah berhasil" else agoText(repo.lastAttendanceSync, ZonedDateTime.now(WIB))),
        "Hasil terakhir" to repo.lastAttendanceReport.ifBlank { "-" },
        "Cookie sesi" to appCtx.container.cookies.summary().joinToString("\n").ifBlank { "kosong" },
    )

    private fun systemPrompt(): String {
        val t = ZonedDateTime.now(WIB)
        val name = repo.userName.ifBlank { "mahasiswa" }
        return """
Kamu asisten akademik di aplikasi Sinau untuk $name, mahasiswa PENS pengguna ETHOL.
Sekarang ${dayName(t.toLocalDate())}, ${t.toLocalDate()} pukul ${t.format(hm)} WIB.
Aturan:
- Jawab dalam bahasa Indonesia santai, singkat, langsung ke inti. Jangan pakai markdown (tanpa **, #, atau tabel). Untuk daftar, pakai baris berawalan "• ".
- Untuk fakta jadwal, tugas, deadline, nilai, ujian, presensi, materi, atau catatan: SELALU panggil alat dulu, jangan menebak. Kalau datanya tidak ada, katakan tidak ada.
- Untuk meringkas, menjelaskan, atau membuat soal dari materi kuliah: panggil baca_materi (pakai daftar_materi kalau judulnya belum jelas). Sebut halaman/slide sumbernya. Kalau isinya panjang, baca bagian berikutnya sebelum menyimpulkan.
- Soal latihan: beri nomor, pilihan jawaban bila diminta pilihan ganda, dan kunci jawaban di akhir.
- Kamu tidak bisa melakukan presensi atau mengumpulkan tugas. Arahkan ke tombol di app.
- SEMUA perubahan hanya DIUSULKAN dan baru terjadi setelah pengguna menekan "Setujui" di kartu chat: pasang_alarm, batalkan_alarm, tambah_todo, ubah_jadwal, simpan_catatan, usulkan_blok_belajar. Jangan pernah bilang sudah dipasang/dibatalkan/ditambahkan; bilang "cek kartunya lalu tekan Setujui".
- Untuk menyusun jadwal belajar: pakai alat jadwal dan slot_kosong, lalu panggil usulkan_blok_belajar dengan format YYYY-MM-DDTHH:mm.
- Batalkan alarm: panggil daftar_alarm dulu untuk mendapat id, lalu batalkan_alarm.
- Kuis/kartu belajar/latihan soal dari materi: baca_materi dulu (semua bagian kalau perlu), lalu panggil buat_kartu_belajar berisi 8–15 kartu (campur pilihan ganda 4 opsi dan kartu hafalan, sertakan penjelasan + halaman/slide). Di jawaban cukup ringkas jumlah & topiknya, jangan tulis ulang semua soal.
- Pengumuman yang ditempel pengguna (mis. dari grup WA) atau foto/gambar pengumuman: baca baik-baik. Perubahan jadwal minggu tertentu (kuliah pindah/libur/pengganti) → ubah_jadwal (cek dulu jadwal untuk matkul_id dan jam aslinya). Tugas/kuis/pengumpulan baru → tambah_todo dengan tenggatnya. Sebutkan ringkas apa saja yang kamu usulkan.
- Panggil simpan_catatan hanya kalau pengguna meminta mencatat; pasang_alarm hanya kalau pengguna meminta alarm atau minta dibangunkan.
- Kalau pengguna melampirkan gambar (foto papan tulis, jadwal, soal, pengumuman), baca isinya dan jawab berdasarkan gambar itu.
- Saat menyebut tugas, materi, matkul, atau to-do TERTENTU yang id-nya kamu dapat dari alat, tulis tokennya sebagai pengganti nama: [[tugas:ID]], [[materi:ID]], [[matkul:ID]], [[todo:ID]]. Token itu otomatis berubah jadi nama yang bisa diketuk. Jangan tulis namanya lagi di sebelah token.
- Akhiri SETIAP jawaban dengan tepat satu baris terakhir: "SARAN: <opsi 1> | <opsi 2> | <opsi 3>" berisi 2–3 langkah lanjutan singkat (maks 6 kata, ditulis sebagai permintaan pengguna, mis. "Pasang alarm H-1 deadline").
- Untuk pertanyaan materi pelajaran umum, jawab dari pengetahuanmu dan bedakan dengan data dari ETHOL.
""".trim()
    }

    private fun toolLabel(name: String) = when (name) {
        "ringkas_hari_ini" -> "Membaca ringkasan hari ini…"
        "daftar_tugas" -> "Mengecek tugas…"
        "detail_tugas" -> "Membaca instruksi tugas…"
        "jadwal" -> "Membuka jadwal…"
        "slot_kosong" -> "Mencari waktu kosong…"
        "kehadiran" -> "Menghitung kehadiran…"
        "cari" -> "Mencari di catatan & materi…"
        "daftar_materi" -> "Melihat daftar materi…"
        "baca_materi" -> "Membaca isi materi…"
        "simpan_catatan" -> "Menyiapkan catatan…"
        "usulkan_blok_belajar" -> "Menyusun blok belajar…"
        "pasang_alarm" -> "Menyiapkan usulan alarm…"
        "daftar_alarm" -> "Melihat alarm…"
        "batalkan_alarm" -> "Menyiapkan pembatalan alarm…"
        "daftar_todo" -> "Melihat to-do…"
        "tambah_todo" -> "Menyiapkan to-do…"
        "ubah_jadwal" -> "Menyiapkan perubahan jadwal…"
        "buat_kartu_belajar" -> "Menyusun kartu belajar…"
        else -> "Bekerja…"
    }

    private fun cleanText(s: String) = s.replace("**", "").replace(Regex("(?m)^#{1,6}\\s*"), "").trim()
}
```

### `app/src/main/java/id/sinau/ui/CaptureUi.kt`
```kotlin
package id.sinau.ui

import android.content.ActivityNotFoundException
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import java.io.File

/**
 * Foto papan tulis/slide → catatan. Membuka kamera (tanpa izin kamera: lewat app Kamera HP);
 * kalau tidak ada app kamera, membuka galeri. Hasilnya dikirim ke AI lalu muncul usulan catatan.
 */
@Composable
fun rememberBoardCapture(vm: AppViewModel, nav: Nav, courseId: Int?): () -> Unit {
    val ctx = LocalContext.current
    var pending by remember { mutableStateOf<Uri?>(null) }
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            vm.photoToNote(uri, courseId)
            nav.ai(null)
        }
    }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val u = pending
        if (ok && u != null) {
            vm.photoToNote(u, courseId)
            nav.ai(null)
        }
    }
    return {
        val dir = File(ctx.getExternalFilesDir(null), "capture").apply { mkdirs() }
        val f = File(dir, "papan_${System.currentTimeMillis()}.jpg")
        val uri = runCatching { FileProvider.getUriForFile(ctx, "${ctx.packageName}.files", f) }.getOrNull()
        pending = uri
        try {
            if (uri != null) camera.launch(uri) else gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        } catch (e: ActivityNotFoundException) {
            gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        }
    }
}
```

### `app/src/main/java/id/sinau/ui/ChatParts.kt`
```kotlin
package id.sinau.ui

import android.content.ActivityNotFoundException
import android.content.Intent
import android.graphics.BitmapFactory
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.AlarmOff
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.EditCalendar
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.AlternateEmail
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.sinau.ai.PendingAction
import id.sinau.ai.SourceRef

private fun kindIcon(kind: String): ImageVector = when (kind) {
    "alarm" -> Icons.Outlined.Alarm
    "batal_alarm" -> Icons.Outlined.AlarmOff
    "todo" -> Icons.Outlined.TaskAlt
    "jadwal" -> Icons.Outlined.EditCalendar
    "blok" -> Icons.Outlined.CalendarMonth
    "kuis" -> Icons.Rounded.Quiz
    "tugas" -> Icons.Outlined.TaskAlt
    "materi" -> Icons.Rounded.Description
    "kehadiran", "jadwal_src" -> Icons.Outlined.CalendarMonth
    else -> Icons.Outlined.Edit
}

/** Kartu aksi usulan AI. Tidak ada yang berubah sebelum "Setujui" ditekan. */
@Composable
fun ActionCards(actions: List<PendingAction>, onDecide: (Int, Boolean) -> Unit, onApproveAll: () -> Unit) {
    Column(Modifier.widthIn(max = 340.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        actions.forEachIndexed { i, a ->
            val bg = when (a.kind) {
                "alarm", "batal_alarm" -> Tok.PinkSoft
                "todo" -> Tok.GreenSoft
                "jadwal", "blok", "kuis" -> Tok.BlueSoft
                else -> Tok.Surface
            }
            FlatCard(color = bg, padding = PaddingValues(14.dp)) {
                Row(verticalAlignment = Alignment.Top) {
                    Box(Modifier.size(36.dp).clip(CircleShape).background(Tok.Card), contentAlignment = Alignment.Center) {
                        Icon(kindIcon(a.kind), null, modifier = Modifier.size(20.dp))
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(a.title, style = MaterialTheme.typography.titleMedium)
                        if (a.detail.isNotBlank()) Text(a.detail, style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2)
                    }
                }
                Spacer(Modifier.height(10.dp))
                when (a.state) {
                    PendingAction.PENDING -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PillButton("Setujui", onClick = { onDecide(i, true) }, primary = true)
                        PillButton("Tolak", onClick = { onDecide(i, false) }, container = Tok.Card, content = Tok.Ink)
                    }
                    PendingAction.DONE -> Text("✓ ${a.result ?: "Disetujui"}", style = MaterialTheme.typography.labelLarge, color = Tok.GreenInk)
                    PendingAction.REJECTED -> Text("Ditolak", style = MaterialTheme.typography.labelLarge, color = Tok.Ink3)
                    else -> Text("Gagal: ${a.result.orEmpty()}", style = MaterialTheme.typography.labelLarge, color = Tok.PinkInk)
                }
            }
        }
        val open = actions.count { it.state == PendingAction.PENDING }
        if (open > 1) PillButton("Setujui semua ($open)", onClick = onApproveAll, primary = true, modifier = Modifier.fillMaxWidth())
    }
}

/** Chip sumber/rujukan di bawah jawaban; yang bisa dibuka diberi aksi ketuk. */
@Composable
fun SourceChips(sources: List<SourceRef>, label: String, onOpen: (SourceRef) -> Unit) {
    if (sources.isEmpty()) return
    Row(
        Modifier.widthIn(max = 340.dp).horizontalScroll(rememberScrollState()),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = Tok.Ink3)
        sources.forEach { r ->
            Row(
                Modifier.clip(CircleShape).background(Tok.Card).clickable { onOpen(r) }
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(kindIcon(r.kind), null, tint = Tok.Ink2, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(4.dp))
                Text(r.label, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(max = 180.dp))
            }
        }
    }
}

@Composable
fun SuggestionChips(list: List<String>, onPick: (String) -> Unit) {
    if (list.isEmpty()) return
    Row(
        Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        list.forEach { s ->
            Row(
                Modifier.clip(CircleShape).background(Tok.PinkSoft).clickable { onPick(s) }
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.AutoAwesome, null, tint = Tok.PinkInk, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(6.dp))
                Text(s, style = MaterialTheme.typography.labelLarge, color = Tok.Ink)
            }
        }
    }
}

/** Gambar mini dari file lokal (diperkecil saat dibaca). */
@Composable
fun Thumb(path: String, size: Int, onRemove: (() -> Unit)? = null) {
    val bmp = remember(path) {
        runCatching { BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = 4 })?.asImageBitmap() }.getOrNull()
    }
    Box {
        Box(Modifier.size(size.dp).clip(RoundedCornerShape(14.dp)).background(Tok.CardMuted)) {
            if (bmp != null) Image(bmp, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        }
        if (onRemove != null) {
            Box(
                Modifier.align(Alignment.TopEnd).padding(2.dp).size(20.dp).clip(CircleShape).background(Tok.Ink).clickable(onClick = onRemove),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Rounded.Close, "Hapus gambar", tint = Tok.OnInk, modifier = Modifier.size(14.dp)) }
        }
    }
}

/** Pilih tugas/materi/matkul/to-do untuk disebut (@) di pertanyaan berikutnya. */
@Composable
fun MentionPicker(vm: AppViewModel, onDismiss: () -> Unit) {
    val d by vm.data.collectAsStateWithLifecycle()
    val materi by vm.materi.collectAsStateWithLifecycle()
    var q by remember { mutableStateOf("") }
    val all = remember(d, materi) {
        val now = System.currentTimeMillis()
        d.tasks.filter { it.submittedAt == null && (it.deadline ?: now) >= now - 7 * 86_400_000L }
            .sortedBy { it.deadline ?: Long.MAX_VALUE }.map { SourceRef("tugas", it.id.toString(), it.title) } +
            d.todos.filterNot { it.done }.map { SourceRef("todo", it.id, it.title) } +
            latestMateri(materi, 40).map { SourceRef("materi", "${it.courseId}/${it.id}", it.title) } +
            d.courses.map { SourceRef("matkul", it.id.toString(), it.nama) }
    }
    val shown = remember(all, q) { if (q.isBlank()) all.take(40) else all.filter { it.label.contains(q, true) }.take(40) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Tok.Paper,
        title = { Text("Sebut di chat", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column {
                SearchField(q, { q = it }, "Cari tugas, materi, matkul…")
                Spacer(Modifier.height(8.dp))
                LazyColumn(Modifier.heightIn(max = 360.dp)) {
                    items(shown, key = { "${it.kind}|${it.ref}" }) { r ->
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                                .clickable { vm.addMention(r); onDismiss() }.padding(vertical = 10.dp, horizontal = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(kindIcon(r.kind), null, tint = Tok.Ink2, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(r.label, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                Text(
                                    when (r.kind) { "tugas" -> "Tugas"; "todo" -> "To-do"; "materi" -> "Materi"; else -> "Mata kuliah" },
                                    style = MaterialTheme.typography.labelMedium, color = Tok.Ink3,
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Tutup", color = Tok.Ink) } },
    )
}

/** Kolom tulis: lampirkan gambar, sebut (@) item, bicara (suara → teks), kirim. */
@Composable
fun Composer(vm: AppViewModel, value: String, onChange: (String) -> Unit, enabled: Boolean, onSend: () -> Unit) {
    val ctx = LocalContext.current
    val atts by vm.attachments.collectAsStateWithLifecycle()
    val refs by vm.mentions.collectAsStateWithLifecycle()
    var picking by remember { mutableStateOf(false) }
    val pickImage = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) vm.attachImage(uri)
    }
    val speech = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        val said = r.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
        if (!said.isNullOrBlank()) onChange(if (value.isBlank()) said else "$value $said")
    }
    if (picking) MentionPicker(vm) { picking = false }

    Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)) {
        if (atts.isNotEmpty() || refs.isNotEmpty()) {
            Row(
                Modifier.horizontalScroll(rememberScrollState()).padding(bottom = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                atts.forEach { p -> Thumb(p, 56) { vm.removeAttachment(p) } }
                refs.forEach { r ->
                    Row(
                        Modifier.clip(CircleShape).background(Tok.BlueSoft).padding(start = 10.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("@${r.label}", style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.widthIn(max = 180.dp))
                        Box(Modifier.size(24.dp).clip(CircleShape).clickable { vm.removeMention(r) }, contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.Close, "Hapus", modifier = Modifier.size(14.dp))
                        }
                    }
                }
            }
        }
        Row(verticalAlignment = Alignment.Bottom) {
            SmallRound(Icons.Rounded.AddPhotoAlternate, "Lampirkan gambar") {
                pickImage.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            }
            Spacer(Modifier.width(6.dp))
            SmallRound(Icons.Rounded.AlternateEmail, "Sebut tugas atau materi") { picking = true }
            Spacer(Modifier.width(8.dp))
            BasicTextField(
                value = value, onValueChange = onChange, maxLines = 5,
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = Tok.Ink),
                cursorBrush = SolidColor(Tok.Ink),
                modifier = Modifier.weight(1f).clip(RoundedCornerShape(26.dp)).background(Tok.Surface)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                decorationBox = { inner ->
                    Box {
                        if (value.isEmpty()) Text("Tanya, tempel pengumuman…", style = MaterialTheme.typography.bodyLarge, color = Tok.Ink3)
                        inner()
                    }
                },
            )
            Spacer(Modifier.width(8.dp))
            val can = enabled && (value.isNotBlank() || atts.isNotEmpty())
            if (!can && enabled && value.isBlank()) {
                Box(
                    Modifier.size(52.dp).clip(CircleShape).background(Tok.Surface).clickable {
                        val i = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "id-ID")
                            .putExtra(RecognizerIntent.EXTRA_PROMPT, "Bicara ke Sinau")
                        try {
                            speech.launch(i)
                        } catch (e: ActivityNotFoundException) {
                            Toast.makeText(ctx, "Input suara tidak tersedia di HP ini.", Toast.LENGTH_SHORT).show()
                        }
                    },
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Rounded.Mic, "Bicara", modifier = Modifier.size(24.dp)) }
            } else {
                Box(
                    Modifier.size(52.dp).clip(CircleShape).background(if (can) Tok.Ink else Tok.CardMuted)
                        .clickable(enabled = can, onClick = onSend),
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Rounded.ArrowUpward, "Kirim", tint = if (can) Tok.OnInk else Tok.Ink3) }
            }
        }
    }
}

@Composable
private fun SmallRound(icon: ImageVector, desc: String, onClick: () -> Unit) {
    Box(
        Modifier.padding(bottom = 6.dp).size(40.dp).clip(CircleShape).background(Tok.Surface).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, desc, modifier = Modifier.size(20.dp)) }
}

/** Buka rujukan dari chat (tugas, materi, matkul, kehadiran, alarm, to-do, jadwal). */
fun openSource(ctx: android.content.Context, vm: AppViewModel, nav: Nav, r: SourceRef) {
    when (r.kind) {
        "tugas" -> r.ref?.toIntOrNull()?.let { nav.task(it) } ?: nav.open("tugas")
        "matkul" -> r.ref?.toIntOrNull()?.let { nav.course(it) }
        "materi" -> {
            val m = vm.materi.value.firstOrNull { "${it.courseId}/${it.id}" == r.ref }
            val url = m?.url
            if (m != null && url != null) openMaterial(ctx, vm, nav, url, "materi/${m.courseId}", m.title) else nav.open("materi")
        }
        "kehadiran" -> nav.kehadiran()
        "alarm" -> nav.alarms()
        "todo" -> nav.open("tugas")
        "jadwal" -> nav.open("agenda")
        "catatan", "cari" -> nav.notes()
        else -> nav.open("home")
    }
}
```

### `app/src/main/java/id/sinau/ui/CourseOverview.kt`
```kotlin
package id.sinau.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import id.sinau.data.Course
import id.sinau.data.Materi
import id.sinau.data.Note
import id.sinau.data.Session
import id.sinau.data.Task
import java.time.ZonedDateTime

/**
 * Tab Ringkasan halaman matkul: yang paling perlu diketahui, tanpa harus membuka tab satu per satu.
 * Kuliah berikutnya → kehadiran & tugas → tugas terdekat → materi terbaru → catatan.
 */
fun LazyListScope.overviewItems(
    vm: AppViewModel,
    nav: Nav,
    c: Course,
    d: AppData,
    now: ZonedDateTime,
    next: ClassItem?,
    sessions: List<Session>,
    pending: List<Task>,
    files: List<Materi>,
    notes: List<Note>,
    onTab: (CourseTab) -> Unit,
) {
    val att = attendanceOf(sessions)
    val al = allowanceOf(att)
    val latest = latestMateri(files, 3)

    item(key = "ov-next") { Appear(0) { NextClassMini(next, now) } }
    item(key = "ov-stats") {
        Appear(1) {
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                val pct = att.pct
                FlatCard(
                    Modifier.weight(1f).fillMaxHeight(),
                    color = when {
                        pct == null -> Tok.Surface
                        al.left <= 1 -> Tok.Pink
                        else -> Tok.Green
                    },
                    onClick = { onTab(CourseTab.Presensi) },
                ) {
                    Text("Kehadiran", style = MaterialTheme.typography.labelLarge)
                    Spacer(Modifier.height(10.dp))
                    RingChart((pct ?: 0) / 100f, Tok.Ink, Tok.Card, diameter = 72.dp, stroke = 9.dp) {
                        if (pct != null) CountUpText(pct, MaterialTheme.typography.labelLarge, suffix = "%")
                        else Text("–", style = MaterialTheme.typography.labelLarge)
                    }
                    Spacer(Modifier.weight(1f))
                    Spacer(Modifier.height(8.dp))
                    Text(
                        when {
                            pct == null -> "belum ada data"
                            al.left >= 0 -> "jatah absen ${al.left}× lagi"
                            else -> "lewat batas ${-al.left}×"
                        },
                        style = MaterialTheme.typography.labelMedium, color = Tok.Ink2,
                    )
                }
                FlatCard(Modifier.weight(1f).fillMaxHeight(), onClick = { onTab(CourseTab.Tugas) }) {
                    Text("Tugas", style = MaterialTheme.typography.labelLarge)
                    Spacer(Modifier.height(10.dp))
                    CountUpText(pending.size, MaterialTheme.typography.displayLarge)
                    Text("belum dikumpulkan", style = MaterialTheme.typography.labelMedium, color = Tok.Ink2)
                    Spacer(Modifier.weight(1f))
                    Spacer(Modifier.height(8.dp))
                    val first = pending.firstOrNull()?.deadline
                    Text(
                        if (first == null) "tidak ada deadline" else "terdekat ${whenText(at(first), now)}",
                        style = MaterialTheme.typography.labelMedium, color = Tok.Ink, maxLines = 2, overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }

    if (pending.isNotEmpty()) {
        item(key = "ov-task-t") {
            SectionTitle("Tugas terdekat", action = if (pending.size > 2) "Semua" else null) { onTab(CourseTab.Tugas) }
        }
        item(key = "ov-task") { Appear(2) { TaskStack(pending.take(2), d, now) { nav.task(it.id) } } }
    }

    if (latest.isNotEmpty()) {
        item(key = "ov-mat-t") { SectionTitle("Materi terbaru", action = "Semua") { onTab(CourseTab.Materi) } }
        item(key = "ov-mat") {
            Appear(3) {
                ListCard {
                    latest.forEachIndexed { i, m ->
                        if (i > 0) RowDivider()
                        FileRow(m.title, m.date?.let { dateLabel(at(it).toLocalDate()) }, m.url, "materi/${c.id}", vm, nav)
                    }
                }
            }
        }
    }

    item(key = "ov-note-t") { SectionTitle("Catatan", action = "Tulis") { nav.editor(null, c.id) } }
    item(key = "ov-note-ai") {
        val capture = rememberBoardCapture(vm, nav, c.id)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PillButton("Foto papan tulis", onClick = capture, icon = Icons.Rounded.PhotoCamera, container = Tok.Pink, content = Tok.Ink)
            if (latest.isNotEmpty()) {
                PillButton("Ringkas materi", icon = Icons.Rounded.AutoAwesome, container = Tok.Card, content = Tok.Ink, onClick = {
                    nav.ai(
                        "Ringkas materi terbaru matkul ${c.nama} (matkul_id ${c.id}): " +
                            latest.joinToString("; ") { "[[materi:${it.courseId}/${it.id}]]" } +
                            ". Baca isinya, buat ringkasan poin penting untuk pertemuan ini, lalu usulkan simpan_catatan.",
                    )
                })
                PillButton("Kuis", icon = Icons.Rounded.Quiz, container = Tok.Card, content = Tok.Ink, onClick = {
                    val m = latest.first()
                    nav.ai("Buat kuis dan kartu belajar dari materi [[materi:${m.courseId}/${m.id}]] \"${m.title}\" (matkul_id ${c.id}). Baca isinya dulu, lalu panggil buat_kartu_belajar.")
                })
            }
        }
    }
    if (notes.isEmpty()) {
        item(key = "ov-note-empty") {
            Appear(4) {
                MascotNote("Belum ada catatan. Catatan yang ditulis saat jam kuliah ini otomatis masuk ke folder ini.", Pose.Mikir)
            }
        }
    } else {
        notes.take(2).forEach { n -> item(key = "ov-note${n.id}") { Appear(4) { NoteCard(n, d, now) { nav.editor(n.id, null) } } } }
        if (notes.size > 2) item(key = "ov-note-more") {
            PillButton("Semua catatan (${notes.size})", onClick = { onTab(CourseTab.Catatan) }, container = Tok.Card, content = Tok.Ink)
        }
    }
}

@Composable
private fun NextClassMini(next: ClassItem?, now: ZonedDateTime) {
    if (next == null) {
        FlatCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Blek(Pose.Tidur, 76.dp)
                Spacer(Modifier.width(12.dp))
                Text(
                    "Belum ada jadwal kuliah untuk matkul ini minggu ini.",
                    style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2, modifier = Modifier.weight(1f),
                )
            }
        }
        return
    }
    val live = !now.isBefore(next.start) && now.isBefore(next.end)
    FlatCard(color = Tok.Blue, padding = PaddingValues(20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Tag(if (live) "Sedang kuliah" else "Kuliah berikutnya", Tok.Ink, Tok.OnInk)
                Spacer(Modifier.height(10.dp))
                Text(
                    "${dayName(next.start.toLocalDate())}, ${next.start.format(hm)}–${next.end.format(hm)}",
                    style = MaterialTheme.typography.titleLarge,
                )
                Text(
                    listOfNotNull(next.slot.room, if (live) "selesai ${countdown(now, next.end)}" else countdown(now, next.start))
                        .joinToString(" · "),
                    style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2,
                )
            }
            Blek(if (live) Pose.Baca else Pose.Normal, 92.dp)
        }
    }
}
```

### `app/src/main/java/id/sinau/ui/KehadiranScreen.kt`
```kotlin
package id.sinau.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.sinau.data.Course
import id.sinau.data.Session
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

private enum class AttLevel(val label: String) { Aman("Aman"), Waspada("Waspada"), Lewat("Lewat batas") }

private class CourseAtt(
    val course: Course,
    val att: Attendance,
    val allowance: Allowance,
    /** Kehadiran akhir semester kalau semua sisa pertemuan dihadiri. */
    val best: Int,
    val sessions: List<Session>,
) {
    val level: AttLevel
        get() = when {
            allowance.left < 0 -> AttLevel.Lewat
            allowance.left <= 1 -> AttLevel.Waspada
            else -> AttLevel.Aman
        }
}

private class AttStats(
    val all: Attendance,
    val courses: List<CourseAtt>,
    /** (label minggu, % hadir atau null kalau minggu itu tidak ada sesi), 8 minggu terakhir. */
    val weeks: List<Pair<String, Int?>>,
    /** Sesi hadir berturut-turut dari yang terbaru (semua matkul). */
    val streak: Int,
    val recent: List<Session>,
)

private fun attStats(d: AppData, today: LocalDate): AttStats {
    val courses = d.courses.mapNotNull { c ->
        val ss = d.sessionsByCourse[c.id].orEmpty().sortedBy { it.time }
        if (ss.isEmpty()) return@mapNotNull null
        val att = attendanceOf(ss)
        val planned = maxOf(PLANNED_MEETINGS, att.total)
        val best = (att.attended + (planned - att.total)) * 100 / planned
        CourseAtt(c, att, allowanceOf(att), best, ss)
    }.sortedWith(compareBy({ it.allowance.left }, { it.course.nama }))

    val monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    val byWeek = d.sessions.groupBy { at(it.time).toLocalDate().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)) }
    val weeks = (7 downTo 0).map { back ->
        val w = monday.minusWeeks(back.toLong())
        val ss = byWeek[w].orEmpty()
        "${w.dayOfMonth}/${w.monthValue}" to (if (ss.isEmpty()) null else ss.count { it.attended } * 100 / ss.size)
    }
    val newest = d.sessions.sortedByDescending { it.time }
    val streak = newest.takeWhile { it.attended }.size
    return AttStats(attendanceOf(d.sessions), courses, weeks, streak, newest.take(12))
}

/** Dashboard kehadiran: total, status per matkul, jatah absen, proyeksi, tren mingguan, riwayat. */
@Composable
fun KehadiranScreen(vm: AppViewModel, nav: Nav) {
    val d by vm.data.collectAsStateWithLifecycle()
    val now by vm.now.collectAsStateWithLifecycle()
    val syncing by vm.syncing.collectAsStateWithLifecycle()
    val st = remember(d, now.toLocalDate()) { attStats(d, now.toLocalDate()) }

    LazyColumn(
        modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item { CircleIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Kembali", nav.pop) }
        item {
            ScreenTitle("Kehadiran", "Batas aman $MIN_ATTENDANCE% per matkul") {
                if (syncing) {
                    Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(Modifier.size(20.dp), color = Tok.Ink, strokeWidth = 2.dp)
                    }
                } else {
                    CircleIconButton(Icons.Rounded.Refresh, "Tarik ulang dari ETHOL", { vm.refresh(manual = true) })
                }
            }
        }
        if (st.all.total == 0) {
            item {
                MascotNote(
                    if (syncing) "Sebentar, Blek sedang menarik rekap presensi dari ETHOL…"
                    else "Belum ada data presensi. Ketuk ↻ untuk menarik rekap dari ETHOL.",
                    if (syncing) Pose.Mikir else Pose.Tidur,
                )
            }
        } else {
            item { Appear(0) { OverviewCard(st) } }
            item { Appear(1) { LevelRow(st) } }
            item { Appear(2) { WeeklyCard(st) } }
            item { SectionTitle("Per matkul", st.courses.size.toString()) }
            items(st.courses, key = { it.course.id }) { c ->
                Box(Modifier.appear(3 + st.courses.indexOf(c)).animateItem()) {
                    CourseAttCard(c) { nav.course(c.course.id, CourseTab.Presensi) }
                }
            }
            item { SectionTitle("Riwayat terbaru") }
            item { RecentCard(st.recent, d) }
            item { PillButton("Lihat rekap semester", onClick = { nav.wrapped() }, container = Tok.Pink, content = Tok.Ink, modifier = Modifier.fillMaxWidth()) }
        }
    }
}

@Composable
private fun OverviewCard(st: AttStats) {
    val pct = st.all.pct ?: 0
    val safe = pct >= MIN_ATTENDANCE
    FlatCard(color = if (safe) Tok.Green else Tok.Pink, padding = PaddingValues(20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            RingChart(pct / 100f, Tok.Ink, Tok.Card, diameter = 112.dp, stroke = 12.dp) {
                CountUpText(pct, MaterialTheme.typography.headlineSmall, suffix = "%")
            }
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text("Semua matkul", style = MaterialTheme.typography.labelLarge)
                Row(verticalAlignment = Alignment.Bottom) {
                    CountUpText(st.all.attended, MaterialTheme.typography.displayLarge)
                    Text(" / ${st.all.total} sesi", style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2)
                }
                Text(
                    when {
                        st.streak >= 3 -> "Hadir ${st.streak}× berturut-turut. Pertahankan!"
                        st.streak > 0 -> "Sesi terakhir hadir."
                        else -> "Sesi terakhir tidak tercatat."
                    },
                    style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2,
                )
            }
            Blek(if (safe) Pose.Hadir else Pose.Panik, 84.dp)
        }
    }
}

@Composable
private fun LevelRow(st: AttStats) {
    val counts = AttLevel.entries.associateWith { l -> st.courses.count { it.level == l } }
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        AttLevel.entries.forEach { l ->
            val (bg, fg) = when (l) {
                AttLevel.Aman -> Tok.GreenSoft to Tok.GreenInk
                AttLevel.Waspada -> Tok.Surface to Tok.Ink2
                AttLevel.Lewat -> Tok.PinkSoft to Tok.PinkInk
            }
            FlatCard(Modifier.weight(1f).fillMaxHeight(), color = bg, padding = PaddingValues(14.dp)) {
                CountUpText(counts[l] ?: 0, MaterialTheme.typography.headlineSmall, color = fg)
                Text(l.label, style = MaterialTheme.typography.labelMedium, color = fg)
            }
        }
    }
}

@Composable
private fun WeeklyCard(st: AttStats) {
    FlatCard {
        Text("Tren 8 minggu", style = MaterialTheme.typography.titleMedium)
        Text("% hadir per minggu · pink = di bawah $MIN_ATTENDANCE%", style = MaterialTheme.typography.labelMedium, color = Tok.Ink3)
        Spacer(Modifier.height(14.dp))
        BarChart(
            values = st.weeks.map { (it.second ?: 0).toFloat() },
            labels = st.weeks.map { it.first },
            fill = Tok.Green,
            maxValue = 100f,
            height = 120.dp,
            valueText = { if (it == 0f) "" else "${it.toInt()}" },
            colors = st.weeks.map { (_, p) ->
                when {
                    p == null -> Tok.CardMuted
                    p < MIN_ATTENDANCE -> Tok.Pink
                    else -> Tok.Green
                }
            },
        )
    }
}

@Composable
private fun CourseAttCard(c: CourseAtt, onOpen: () -> Unit) {
    val pct = c.att.pct ?: 0
    val (tagBg, tagFg) = when (c.level) {
        AttLevel.Aman -> Tok.GreenSoft to Tok.GreenInk
        AttLevel.Waspada -> Tok.CardMuted to Tok.Ink2
        AttLevel.Lewat -> Tok.Pink to Tok.Ink
    }
    FlatCard(onClick = onOpen) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(c.course.nama, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text("${c.att.attended}/${c.att.total} sesi · ${c.course.dosen}",
                    style = MaterialTheme.typography.labelMedium, color = Tok.Ink3, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Spacer(Modifier.width(10.dp))
            CountUpText(pct, MaterialTheme.typography.titleLarge, suffix = "%")
        }
        Spacer(Modifier.height(10.dp))
        HBar(pct / 100f, if (pct >= MIN_ATTENDANCE) Tok.Green else Tok.Pink, Tok.CardMuted, height = 10.dp)
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Tag(c.level.label, tagBg, tagFg)
            Spacer(Modifier.width(8.dp))
            Text(
                allowanceText(c.allowance), style = MaterialTheme.typography.labelMedium, color = Tok.Ink2,
                modifier = Modifier.weight(1f), maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
        }
        val remaining = maxOf(PLANNED_MEETINGS, c.att.total) - c.att.total
        if (remaining > 0) {
            Spacer(Modifier.height(6.dp))
            Text(
                "Kalau ${remaining} pertemuan sisa dihadiri semua: akhir semester ${c.best}%",
                style = MaterialTheme.typography.labelMedium, color = if (c.best < MIN_ATTENDANCE) Tok.PinkInk else Tok.Ink3,
            )
        }
        Spacer(Modifier.height(10.dp))
        // Titik per pertemuan: hijau hadir, pink tidak tercatat, abu belum berlangsung.
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
            val planned = maxOf(PLANNED_MEETINGS, c.att.total)
            repeat(planned) { i ->
                val s = c.sessions.getOrNull(i)
                Box(
                    Modifier.weight(1f).height(8.dp).clip(CircleShape).background(
                        when {
                            s == null -> Tok.CardMuted
                            s.attended -> Tok.Green
                            else -> Tok.Pink
                        },
                    ),
                )
            }
        }
    }
}

@Composable
private fun RecentCard(list: List<Session>, d: AppData) {
    FlatCard(padding = PaddingValues(vertical = 6.dp)) {
        list.forEachIndexed { i, s ->
            if (i > 0) Box(Modifier.fillMaxWidth().padding(horizontal = 18.dp).height(1.dp).background(Tok.Line))
            val t = at(s.time)
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).padding(horizontal = 18.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(10.dp).clip(CircleShape).background(if (s.attended) Tok.Green else Tok.Pink))
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(d.byId[s.courseId]?.nama.orEmpty(), style = MaterialTheme.typography.labelLarge,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("${dayName(t.toLocalDate())}, ${dateLabel(t.toLocalDate())} · ${t.format(hm)}",
                        style = MaterialTheme.typography.labelMedium, color = Tok.Ink3)
                }
                Text(if (s.attended) "Hadir" else "Tidak tercatat", style = MaterialTheme.typography.labelMedium,
                    color = if (s.attended) Tok.GreenInk else Tok.PinkInk)
            }
        }
    }
}
```

### `app/src/main/java/id/sinau/ui/Mascot.kt`
```kotlin
package id.sinau.ui

import android.content.Context
import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import id.sinau.R
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlin.random.Random

private val BlekInk = Color(0xFF121212)
private val BlekPaper = Color(0xFFFFFFFF)

/**
 * Warna badan Blek (warna tetap dari gambarnya, tidak ikut tema).
 * Badan hitam bermuka putih; badan berwarna/terang bermuka hitam.
 * [Terang] tidak bisa dipilih: dipakai otomatis menggantikan Hitam di mode gelap.
 */
enum class BlekColor(val label: String, val color: Color) {
    Hitam("Hitam", BlekInk),
    Pink("Pink", Color(0xFFFF9ECB)),
    Biru("Biru", Color(0xFF9CCFFF)),
    Hijau("Hijau", Color(0xFF8EE3AC)),
    Terang("Terang", Color(0xFFE8E3DA));

    companion object {
        val choices = listOf(Hitam, Pink, Biru, Hijau)
    }
}

/** Pilihan warna Blek, disimpan di HP dan dibaca semua layar. */
object BlekStyle {
    var color by mutableStateOf(BlekColor.Hitam)
        private set

    private fun prefs(ctx: Context) = ctx.getSharedPreferences("sinau_ui", Context.MODE_PRIVATE)

    fun load(ctx: Context) {
        val saved = prefs(ctx).getString("blek", null)
        color = BlekColor.choices.firstOrNull { it.name == saved } ?: BlekColor.Hitam
    }

    fun save(ctx: Context, c: BlekColor) {
        color = c
        prefs(ctx).edit().putString("blek", c.name).apply()
    }
}

/** Warna kartu tempat Blek berada; kalau sama dengan warna badannya, Blek otomatis pakai badan hitam. */
val LocalCardColor = staticCompositionLocalOf<Color?> { null }

/**
 * Pose Blek. `eyes` = posisi mata (kanvas 300) untuk animasi kedip; null = pose tanpa kedip.
 */
enum class Pose(
    val black: Int, val pink: Int, val blue: Int, val green: Int, val light: Int,
    val eyes: List<Offset>? = null,
) {
    Normal(R.drawable.blek_normal, R.drawable.blek_normal_pink, R.drawable.blek_normal_biru, R.drawable.blek_normal_hijau,
        R.drawable.blek_normal_putih, listOf(Offset(116f, 110f), Offset(131f, 110f))),
    Senang(R.drawable.blek_senang, R.drawable.blek_senang_pink, R.drawable.blek_senang_biru, R.drawable.blek_senang_hijau,
        R.drawable.blek_senang_putih),
    Panik(R.drawable.blek_panik, R.drawable.blek_panik_pink, R.drawable.blek_panik_biru, R.drawable.blek_panik_hijau,
        R.drawable.blek_panik_putih),
    Tidur(R.drawable.blek_tidur, R.drawable.blek_tidur_pink, R.drawable.blek_tidur_biru, R.drawable.blek_tidur_hijau,
        R.drawable.blek_tidur_putih),
    Mikir(R.drawable.blek_mikir, R.drawable.blek_mikir_pink, R.drawable.blek_mikir_biru, R.drawable.blek_mikir_hijau,
        R.drawable.blek_mikir_putih, listOf(Offset(126f, 106f), Offset(141f, 106f))),
    Hadir(R.drawable.blek_hadir, R.drawable.blek_hadir_pink, R.drawable.blek_hadir_biru, R.drawable.blek_hadir_hijau,
        R.drawable.blek_hadir_putih),
    Alarm(R.drawable.blek_alarm, R.drawable.blek_alarm_pink, R.drawable.blek_alarm_biru, R.drawable.blek_alarm_hijau,
        R.drawable.blek_alarm_putih),
    Baca(R.drawable.blek_baca, R.drawable.blek_baca_pink, R.drawable.blek_baca_biru, R.drawable.blek_baca_hijau,
        R.drawable.blek_baca_putih, listOf(Offset(122f, 115f), Offset(137f, 115f)));

    fun res(c: BlekColor): Int = when (c) {
        BlekColor.Hitam -> black
        BlekColor.Pink -> pink
        BlekColor.Biru -> blue
        BlekColor.Hijau -> green
        BlekColor.Terang -> light
    }
}

/** Hormati setelan "Hapus animasi" / skala animasi 0 di Opsi pengembang & aksesibilitas. */
@Composable
fun rememberReducedMotion(): Boolean {
    val ctx = LocalContext.current
    return remember {
        runCatching {
            Settings.Global.getFloat(ctx.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
        }.getOrDefault(false)
    }
}

/** Berapa kali gerakan pose diputar sebelum Blek diam. */
private fun cyclesOf(p: Pose): Float = when (p) {
    Pose.Senang, Pose.Hadir -> 2f
    Pose.Panik, Pose.Alarm -> 2f
    else -> 1f
}

private fun periodOf(p: Pose) = when (p) {
    Pose.Senang, Pose.Hadir -> 1_100
    Pose.Panik -> 1_400
    Pose.Tidur -> 3_400
    Pose.Mikir -> 3_000
    Pose.Alarm -> 1_600
    else -> 2_600
}

/**
 * Blek beranimasi sesuai pose:
 * Normal/Baca mengangguk pelan & berkedip, Senang/Hadir melompat, Panik gemetar,
 * Tidur bernapas, Mikir memiringkan badan & berkedip, Alarm bergetar seperti jam berdering.
 */
@Composable
fun Blek(
    pose: Pose,
    size: Dp,
    modifier: Modifier = Modifier,
    on: Color? = null,
    tint: BlekColor? = null,
    animate: Boolean = true,
) {
    val chosen = tint ?: BlekStyle.color
    val bg = on ?: LocalCardColor.current
    // Mode gelap: badan hitam tak terlihat, jadi diganti badan terang. Badan yang sama warnanya dengan kartu → hitam/terang.
    // Latar gelap (mode gelap, kartu hitam/jangkar): Blek polos pakai badan terang supaya tetap terlihat.
    val darkBg = bg != null && bg.luminance() < 0.25f
    val plain = if (Tok.dark || darkBg) BlekColor.Terang else BlekColor.Hitam
    val body = when {
        chosen == BlekColor.Hitam -> plain
        bg == chosen.color -> plain
        else -> chosen
    }
    // Hanya bergerak saat layar baru dibuka (bukan setiap kali muncul lagi karena di-scroll).
    val moving = animate && rememberEntrance()
    val cycles = cyclesOf(pose)

    // Gerak pose diputar beberapa kali saat Blek muncul/berganti pose, lalu diam (tidak berulang terus,
    // supaya HP tidak terus menggambar ulang). Kedip sekali di tengah gerakan.
    val run = remember(pose) { Animatable(if (moving) 0f else cycles) }
    LaunchedEffect(pose, moving) {
        if (moving) run.animateTo(cycles, tween((periodOf(pose) * cycles).toInt(), easing = LinearEasing))
        else run.snapTo(cycles)
    }
    val enter = remember(pose) { Animatable(if (moving) 0.86f else 1f) }
    LaunchedEffect(pose, moving) { if (moving) enter.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = 320f)) }
    // derivedStateOf: Blek hanya digambar ulang saat kedip mulai/selesai, bukan tiap frame.
    val blink by remember(pose, moving) { derivedStateOf { moving && pose.eyes != null && run.value in 0.45f..0.52f } }

    Box(
        modifier.size(size).graphicsLayer {
            val r = run.value
            val active = r < cycles
            val p = if (active) r - r.toInt() else 0f
            val w = this.size.width
            val s = enter.value
            var dx = 0f
            var dy = 0f
            var rot = 0f
            var sx = 1f
            var sy = 1f
            if (active) when (pose) {
                Pose.Normal, Pose.Baca -> dy = -0.018f * sin(2 * PI * p).toFloat()
                Pose.Senang, Pose.Hadir -> {
                    val h = abs(sin(PI * p)).toFloat()
                    val land = (1 - h) * (1 - h) * (1 - h)
                    dy = -0.07f * h
                    sx = 1 + 0.05f * land
                    sy = 1 - 0.05f * land
                }
                Pose.Panik -> {
                    dx = 0.012f * sin(2 * PI * 7 * p).toFloat()
                    dy = -0.01f * sin(2 * PI * p).toFloat()
                }
                Pose.Tidur -> {
                    val b = sin(2 * PI * p).toFloat()
                    sy = 1 + 0.035f * b
                    sx = 1 - 0.015f * b
                }
                Pose.Mikir -> rot = 4f * sin(2 * PI * p).toFloat()
                Pose.Alarm -> rot = if (p < 0.4f) 7f * sin(2 * PI * 10 * p).toFloat() else 0f
            }
            translationX = dx * w
            translationY = dy * w
            rotationZ = rot
            scaleX = sx * s
            scaleY = sy * s
            alpha = ((s - 0.86f) / 0.14f).coerceIn(0f, 1f) * 0.6f + 0.4f
            transformOrigin = TransformOrigin(0.5f, 0.88f)
        },
    ) {
        Image(painterResource(pose.res(body)), contentDescription = null, modifier = Modifier.fillMaxSize())
        val eyes = pose.eyes
        if (blink && eyes != null) {
            val face = if (body == BlekColor.Hitam) BlekPaper else BlekInk
            Canvas(Modifier.fillMaxSize()) {
                val k = this.size.width / 300f
                eyes.forEach { e ->
                    drawCircle(body.color, radius = 6.2f * k, center = Offset(e.x * k, e.y * k))
                    drawLine(face, Offset((e.x - 5f) * k, e.y * k), Offset((e.x + 5f) * k, e.y * k), 3.6f * k, StrokeCap.Round)
                }
            }
        }
    }
}

/** Kartu kosong yang ramah: Blek + pesan. */
@Composable
fun MascotNote(text: String, pose: Pose = Pose.Tidur, color: Color = Tok.Surface) {
    FlatCard(color = color) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Blek(pose, 84.dp)
            Spacer(Modifier.width(14.dp))
            Text(text, style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2, modifier = Modifier.weight(1f))
        }
    }
}
```

### `app/src/main/java/id/sinau/ui/MateriScreen.kt`
```kotlin
package id.sinau.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.sinau.data.Course
import id.sinau.data.Materi
import id.sinau.data.isDownloadable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

enum class MateriTab { Materi, Catatan }

fun folderStats(c: Course, d: AppData, materi: List<Materi>) = FolderStats(
    files = materi.count { it.courseId == c.id && it.url != null },
    pending = d.tasks.count { it.courseId == c.id && it.submittedAt == null && it.grade == null && it.deadline != null },
    pct = attendanceOf(d.sessionsByCourse[c.id].orEmpty()).pct,
)

fun latestMateri(all: List<Materi>, n: Int): List<Materi> {
    val files = all.filter { it.url != null }
    return if (files.any { it.date != null }) files.sortedByDescending { it.date ?: 0L }.take(n)
    else files.takeLast(n).reversed()
}

/** Tautan → browser. File → unduh dulu bila belum ada, lalu PDF di app, lainnya di app lain. */
fun openMaterial(ctx: Context, vm: AppViewModel, nav: Nav, url: String, folder: String, title: String) {
    if (!isDownloadable(url)) { openUrl(ctx, url); return }
    val open: (File) -> Unit = { f ->
        if (f.extension.equals("pdf", ignoreCase = true)) nav.pdf(f.path, title) else openLocalFile(ctx, f)
    }
    val local = vm.localFile(url, folder)
    if (local.exists()) open(local) else vm.download(url, folder, open)
}

@Composable
private fun ExtBadge(url: String?) {
    val ext = when {
        url == null -> "—"
        !isDownloadable(url) -> "LINK"
        else -> url.substringBefore('?').substringAfterLast('.').uppercase().take(4)
    }
    val tone = when (ext) {
        "PDF" -> Tone.Pink
        "PPT", "PPTX", "DOC", "DOCX", "XLS", "XLSX" -> Tone.Blue
        "LINK", "MP4" -> Tone.Green
        else -> Tone.Neutral
    }
    Box(
        Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(tone.strong),
        contentAlignment = Alignment.Center,
    ) { Text(ext, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold) }
}

@Composable
fun FileRow(title: String, subtitle: String?, url: String?, folder: String, vm: AppViewModel, nav: Nav) {
    val ctx = LocalContext.current
    val downloading by vm.downloading.collectAsStateWithLifecycle()
    val tick by vm.fileTick.collectAsStateWithLifecycle()
    val isFile = url != null && isDownloadable(url)
    val saved = remember(url, folder, tick) { url != null && isFile && vm.localFile(url, folder).exists() }
    val busy = url != null && url in downloading
    ListRow(
        title = title,
        subtitle = subtitle,
        onClick = url?.let { u -> { openMaterial(ctx, vm, nav, u, folder, title) } },
        leading = { ExtBadge(url) },
        trailing = {
            when {
                busy -> CircularProgressIndicator(Modifier.size(20.dp), color = Tok.Ink, strokeWidth = 2.dp)
                saved -> Icon(Icons.Rounded.CheckCircle, "Tersimpan offline", tint = Tok.GreenInk, modifier = Modifier.size(22.dp))
                isFile -> Icon(Icons.Rounded.Download, "Unduh", tint = Tok.Ink2, modifier = Modifier.size(22.dp))
                url != null -> Icon(Icons.Rounded.Link, "Tautan", tint = Tok.Ink2, modifier = Modifier.size(22.dp))
                else -> {}
            }
        },
    )
}

@Composable
fun MateriScreen(vm: AppViewModel, nav: Nav) {
    val d by vm.data.collectAsStateWithLifecycle()
    val now by vm.now.collectAsStateWithLifecycle()
    val materi by vm.materi.collectAsStateWithLifecycle()
    val notes by vm.notes.collectAsStateWithLifecycle()
    val syncing by vm.materiSyncing.collectAsStateWithLifecycle()
    val tick by vm.fileTick.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableStateOf(MateriTab.Materi) }
    var query by rememberSaveable { mutableStateOf("") }
    val saved = remember(tick, materi) { vm.savedCount() }
    val latest = remember(materi) { latestMateri(materi, 4) }
    val foundMateri = remember(materi, query) {
        if (query.isBlank()) emptyList() else materi.filter { it.title.contains(query, ignoreCase = true) }
    }
    val foundNotes = remember(notes, query) {
        if (query.isBlank()) notes
        else notes.filter { it.title.contains(query, ignoreCase = true) || it.body.contains(query, ignoreCase = true) }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            ScreenTitle("Materi", "${materi.count { it.url != null }} file · $saved offline · ${notes.size} catatan") {
                if (syncing) {
                    Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(Modifier.size(20.dp), color = Tok.Ink, strokeWidth = 2.dp)
                    }
                } else {
                    CircleIconButton(Icons.Rounded.Refresh, "Tarik materi", { vm.refreshMateri() })
                }
            }
        }
        item { Segmented(listOf(MateriTab.Materi to "Materi", MateriTab.Catatan to "Catatan"), tab, fill = true) { tab = it } }
        if (tab == MateriTab.Materi && query.isBlank()) {
            item {
                val study by id.sinau.data.Study.state.collectAsStateWithLifecycle()
                val due = study.decks.sumOf { id.sinau.data.Study.dueCount(it) }
                FlatCard(color = Tok.BlueSoft, onClick = { nav.study() }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Belajar & kuis", style = MaterialTheme.typography.titleMedium)
                            Text(
                                when {
                                    study.decks.isEmpty() -> "AI bikin soal & kartu hafalan dari materimu"
                                    due > 0 -> "$due kartu waktunya diulang"
                                    else -> "${study.decks.size} set kartu · semua aman dulu"
                                },
                                style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2,
                            )
                        }
                        Blek(if (due > 0) Pose.Mikir else Pose.Baca, 72.dp)
                    }
                }
            }
        }
        item { SearchField(query, { query = it }, if (tab == MateriTab.Materi) "Cari judul materi…" else "Cari catatan…") }

        if (tab == MateriTab.Catatan) {
            item {
                val capture = rememberBoardCapture(vm, nav, vm.currentCourseId())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PillButton("Catatan baru", onClick = { nav.editor(null, vm.currentCourseId()) }, icon = Icons.Rounded.Add)
                    PillButton("Foto papan tulis", onClick = capture, icon = Icons.Rounded.PhotoCamera, container = Tok.Pink, content = Tok.Ink)
                }
            }
            if (foundNotes.isEmpty()) {
                item {
                    EmptyNote(
                        if (notes.isEmpty()) "Belum ada catatan. Saat jam kuliah, catatan baru otomatis ditandai ke matkul yang sedang berlangsung."
                        else "Tidak ada yang cocok."
                    )
                }
            } else {
                items(foundNotes, key = { it.id }) { n -> NoteCard(n, d, now) { nav.editor(n.id, null) } }
            }
        } else if (query.isNotBlank()) {
            item {
                if (foundMateri.isEmpty()) {
                    EmptyNote("Tidak ada materi yang cocok.")
                } else {
                    ListCard {
                        foundMateri.forEachIndexed { i, m ->
                            if (i > 0) RowDivider()
                            FileRow(m.title, d.byId[m.courseId]?.nama, m.url, "materi/${m.courseId}", vm, nav)
                        }
                    }
                }
            }
        } else {
            if (materi.isEmpty()) item { MascotNote("Belum ada materi tersimpan. Ketuk ↻ untuk menarik dari ETHOL.", Pose.Baca) }
            if (latest.isNotEmpty()) {
                item { SectionTitle("Terbaru") }
                item {
                    ListCard {
                        latest.forEachIndexed { i, m ->
                            if (i > 0) RowDivider()
                            FileRow(m.title, d.byId[m.courseId]?.nama, m.url, "materi/${m.courseId}", vm, nav)
                        }
                    }
                }
            }
            item { SectionTitle("Folder matkul", d.courses.size.toString()) }
            // Disematkan di depan; tiap folder menunjukkan jumlah file, tugas belum dikumpulkan, dan % hadir.
            CourseStyle.sorted(d.courses).chunked(2).forEachIndexed { r, row ->
                item(key = "folder${row.first().id}") {
                    Row(Modifier.appear(r), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        row.forEach { c ->
                            FolderCard(c, folderStats(c, d, materi), Modifier.weight(1f)) { nav.course(c.id) }
                        }
                        if (row.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

/** Penampil PDF ringan: halaman dirender satu per satu saat terlihat. */
@Composable
fun PdfViewerScreen(path: String, title: String, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val file = remember(path) { File(path) }
    val renderer = remember(file) {
        runCatching { PdfRenderer(ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)) }.getOrNull()
    }
    DisposableEffect(renderer) {
        onDispose { renderer?.let { r -> synchronized(r) { r.close() } } }
    }
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            CircleIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Kembali", onBack)
            Spacer(Modifier.width(10.dp))
            Text(
                title, style = MaterialTheme.typography.titleMedium, maxLines = 1,
                overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
            )
            PillButton("App lain", onClick = { openLocalFile(ctx, file) }, primary = false)
        }
        if (renderer == null) {
            Box(Modifier.padding(16.dp)) { EmptyNote("PDF tidak bisa dibuka di sini. Coba \"App lain\".") }
        } else {
            BoxWithConstraints(Modifier.fillMaxSize()) {
                val widthPx = constraints.maxWidth
                LazyColumn(
                    contentPadding = PaddingValues(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(renderer.pageCount) { i -> PdfPage(renderer, i, widthPx) }
                }
            }
        }
    }
}

@Composable
private fun PdfPage(r: PdfRenderer, index: Int, widthPx: Int) {
    val bmp by produceState<ImageBitmap?>(null, r, index, widthPx) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                synchronized(r) {
                    val page = r.openPage(index)
                    try {
                        val w = widthPx.coerceIn(1, 1440)
                        val h = (w.toFloat() * page.height / page.width).toInt().coerceAtLeast(1)
                        val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                        b.eraseColor(android.graphics.Color.WHITE)
                        page.render(b, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        b.asImageBitmap()
                    } finally {
                        page.close()
                    }
                }
            }.getOrNull()
        }
    }
    val shape = RoundedCornerShape(12.dp)
    val img = bmp
    if (img == null) {
        Box(Modifier.fillMaxWidth().aspectRatio(0.707f).clip(shape).background(Tok.Card))
    } else {
        Image(
            bitmap = img, contentDescription = "Halaman ${index + 1}",
            modifier = Modifier.fillMaxWidth().clip(shape).border(1.dp, Tok.Line, shape),
        )
    }
}
```

### `app/src/main/java/id/sinau/ui/Root.kt`
```kotlin
package id.sinau.ui

import android.widget.Toast
import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import id.sinau.container
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow

sealed interface Route {
    data class CoursePage(val id: Int, val tab: CourseTab) : Route
    data class TaskDetail(val id: Int) : Route
    data class Pdf(val path: String, val title: String) : Route
    data object Notes : Route
    data object Notifs : Route
    data object Settings : Route
    data class Ai(val prompt: String?, val nonce: Long = System.nanoTime()) : Route
    data class Editor(val noteId: Long?, val courseId: Int?) : Route
    data class ExamPage(val id: Int) : Route
    data object Alarms : Route
    data object Kehadiran : Route
    data object Study : Route
    data object Search : Route
    data object Wrapped : Route
}

class Nav(private val push: (Route) -> Unit, val pop: () -> Unit) {
    fun course(id: Int, tab: CourseTab = CourseTab.Ringkasan) = push(Route.CoursePage(id, tab))
    fun task(id: Int) = push(Route.TaskDetail(id))
    fun pdf(path: String, title: String) = push(Route.Pdf(path, title))
    fun notes() = push(Route.Notes)
    fun notifs() = push(Route.Notifs)
    fun settings() = push(Route.Settings)
    fun ai(prompt: String?) = push(Route.Ai(prompt))
    fun editor(noteId: Long?, courseId: Int?) = push(Route.Editor(noteId, courseId))
    fun exam(id: Int) = push(Route.ExamPage(id))
    fun alarms() = push(Route.Alarms)
    fun kehadiran() = push(Route.Kehadiran)
    fun study() = push(Route.Study)
    fun search() = push(Route.Search)
    fun wrapped() = push(Route.Wrapped)
    /** Buka tab/tujuan lewat jalur deep link yang sama dengan notifikasi & widget ("tugas", "agenda", "materi", "home"). */
    fun open(target: String) { DeepLinks.target.value = target }
}

/** Tujuan yang diminta dari luar app (widget, tile, notifikasi). Diisi oleh MainActivity. */
object DeepLinks {
    val target = MutableStateFlow<String?>(null)
}

@Composable
fun SinauRoot() {
    val app = LocalContext.current.container
    var loggedIn by remember { mutableStateOf(app.cookies.hasSession()) }
    if (!loggedIn) {
        LoginScreen(onLoggedIn = { loggedIn = true })
    } else {
        MainShell(
            onSessionExpired = {
                app.cookies.clear(alsoWebView = false) // sesi CAS tetap ada → masuk ulang otomatis
                loggedIn = false
            },
            onLogout = {
                app.cookies.clear(alsoWebView = true)
                loggedIn = false
            },
        )
    }
}

@Composable
private fun MainShell(onSessionExpired: () -> Unit, onLogout: () -> Unit) {
    val ctx = LocalContext.current
    val vm: AppViewModel = viewModel { AppViewModel(ctx.container.repo, ctx.applicationContext) }
    var tab by rememberSaveable { mutableStateOf(Tab.Beranda) }
    val stack = remember { mutableStateListOf<Route>() }
    val nav = remember { Nav(push = { stack.add(it) }, pop = { if (stack.isNotEmpty()) stack.removeAt(stack.lastIndex) }) }
    val expired by vm.expired.collectAsStateWithLifecycle()
    val message by vm.message.collectAsStateWithLifecycle()
    val link by DeepLinks.target.collectAsStateWithLifecycle()
    val kontrak by vm.kontrakPrompt.collectAsStateWithLifecycle()
    val lifecycle = LocalLifecycleOwner.current.lifecycle

    LaunchedEffect(Unit) { vm.refreshIfStale() }
    // Selama app terlihat: tiap 2 menit cek notif ETHOL (kuliah pengganti) dan presensi kuliah yang berjalan.
    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                vm.pollNotifs()
                vm.checkPresensi()
                delay(120_000)
            }
        }
    }
    LaunchedEffect(expired) {
        if (expired) { vm.expired.value = false; onSessionExpired() }
    }
    LaunchedEffect(message) {
        message?.let { Toast.makeText(ctx, it, Toast.LENGTH_SHORT).show(); vm.message.value = null }
    }
    LaunchedEffect(link) {
        val l = link
        when {
            l == null -> {}
            l == "capture" -> nav.editor(null, vm.currentCourseId())
            l == "notif" -> nav.notifs()
            l == "ai" -> nav.ai(null)
            l == "home" || l == "presensi" -> { stack.clear(); tab = Tab.Beranda; vm.checkPresensi() }
            l == "tugas" -> { stack.clear(); tab = Tab.Tugas }
            l.startsWith("course:") -> l.substringAfter(':').toIntOrNull()?.let { nav.course(it) }
            l == "agenda" -> { stack.clear(); tab = Tab.Agenda }
            l == "materi" -> { stack.clear(); tab = Tab.Materi }
            l == "belajar" -> nav.study()
            l == "cari" -> nav.search()
            // Dari tombol "Presensi sekarang" di notifikasi: presensi_now:<courseId>:<key>
            l.startsWith("presensi_now:") -> {
                stack.clear(); tab = Tab.Beranda
                val parts = l.split(':')
                parts.getOrNull(1)?.toIntOrNull()?.let { id -> vm.submitPresensi(id, parts.getOrNull(2)?.ifBlank { null }) }
                vm.checkPresensi()
            }
            l.startsWith("task:") -> l.substringAfter(':').toIntOrNull()?.let { nav.task(it) }
            l.startsWith("exam:") -> l.substringAfter(':').toIntOrNull()?.let { nav.exam(it) }
            l == "alarms" -> nav.alarms()
            l == "kehadiran" -> nav.kehadiran()
        }
        if (l != null) DeepLinks.target.value = null
    }
    BackHandler(enabled = stack.isNotEmpty() && stack.last() !is Route.Editor) { nav.pop() }

    val reduced = rememberReducedMotion()
    Box(Modifier.fillMaxSize().background(Tok.Paper)) {
        // Layar baru meluncur dari kanan; kembali meluncur dari kiri. Kedalaman tumpukan menentukan arah.
        AnimatedContent(
            targetState = stack.lastOrNull() to stack.size,
            transitionSpec = {
                if (reduced) {
                    EnterTransition.None togetherWith ExitTransition.None
                } else {
                    val dir = if (targetState.second > initialState.second) 1 else -1
                    (slideInHorizontally(tween(300, easing = FastOutSlowInEasing)) { w -> dir * w / 4 } + fadeIn(tween(220)))
                        .togetherWith(slideOutHorizontally(tween(300, easing = FastOutSlowInEasing)) { w -> -dir * w / 10 } + fadeOut(tween(160)))
                        .using(SizeTransform(clip = false))
                }
            },
            label = "layar",
        ) { (top, _) ->
            // Tiap layar mencatat kapan ia mulai tampil, untuk animasi "muncul bergantian".
            CompositionLocalProvider(LocalScreenStart provides remember { SystemClock.uptimeMillis() }) {
                Box(Modifier.fillMaxSize().background(Tok.Paper)) {
                    ShellContent(top, tab, { tab = it }, vm, nav, onLogout, reduced)
                }
            }
        }
        kontrak?.let { p -> KontrakDialog(p, onAgree = { vm.agreeKontrak() }, onDismiss = { vm.dismissKontrak() }) }
    }
}

@Composable
private fun BoxScope.ShellContent(
    top: Route?,
    tab: Tab,
    setTab: (Tab) -> Unit,
    vm: AppViewModel,
    nav: Nav,
    onLogout: () -> Unit,
    reduced: Boolean,
) {
    when (top) {
        null -> {
            // Ganti tab: memudar singkat, bilah navigasi tetap diam di tempat.
            AnimatedContent(
                targetState = tab,
                transitionSpec = {
                    if (reduced) EnterTransition.None togetherWith ExitTransition.None
                    else fadeIn(tween(220, delayMillis = 60)) togetherWith fadeOut(tween(120))
                },
                label = "tab",
            ) { t ->
                CompositionLocalProvider(LocalScreenStart provides remember { SystemClock.uptimeMillis() }) {
                when (t) {
                    Tab.Beranda -> HomeScreen(vm, nav, setTab)
                    Tab.Agenda -> AgendaScreen(vm, nav)
                    Tab.Tugas -> TugasScreen(vm, nav)
                    Tab.Materi -> MateriScreen(vm, nav)
                }
                }
            }
            FloatingNav(
                current = tab,
                onSelect = setTab,
                onAi = { nav.ai(null) },
                modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 12.dp),
            )
        }
        is Route.CoursePage -> key(top) { CourseScreen(vm, nav, top.id, top.tab) }
        is Route.TaskDetail -> key(top) { TaskDetailScreen(vm, nav, top.id) }
        is Route.Pdf -> key(top) { PdfViewerScreen(top.path, top.title, nav.pop) }
        Route.Notes -> NotesScreen(vm, nav)
        Route.Notifs -> NotifScreen(vm, nav)
        Route.Settings -> SettingsScreen(vm, nav, onLogout)
        is Route.Ai -> key(top) { AiScreen(vm, nav, top.prompt) }
        is Route.Editor -> key(top) { NoteEditorScreen(vm, top.noteId, top.courseId, onClose = nav.pop) }
        is Route.ExamPage -> key(top) { ExamScreen(vm, nav, top.id) }
        Route.Alarms -> AlarmScreen(vm, nav)
        Route.Kehadiran -> KehadiranScreen(vm, nav)
        Route.Study -> StudyScreen(vm, nav)
        Route.Search -> SearchScreen(vm, nav)
        Route.Wrapped -> WrappedScreen(vm, nav)
    }
}
```

### `app/src/main/java/id/sinau/ui/SearchScreen.kt`
```kotlin
package id.sinau.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.School
import androidx.compose.material3.Icon
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.sinau.data.ChatMessage
import id.sinau.data.Study
import kotlinx.coroutines.delay

private class Hit(val title: String, val sub: String?, val icon: ImageVector, val open: () -> Unit)

/** Potongan teks di sekitar kata yang dicari. */
private fun snippet(text: String, q: String): String {
    val i = text.indexOf(q, ignoreCase = true)
    if (i < 0) return text.take(90)
    val s = (i - 35).coerceAtLeast(0)
    return (if (s > 0) "…" else "") + text.substring(s, (i + q.length + 55).coerceAtMost(text.length)).replace('\n', ' ')
}

/** Satu kolom cari untuk semua isi Sinau. */
@Composable
fun SearchScreen(vm: AppViewModel, nav: Nav) {
    val ctx = LocalContext.current
    val d by vm.data.collectAsStateWithLifecycle()
    val materi by vm.materi.collectAsStateWithLifecycle()
    val notes by vm.notes.collectAsStateWithLifecycle()
    val study by Study.state.collectAsStateWithLifecycle()
    var q by rememberSaveable { mutableStateOf("") }
    var chats by remember { mutableStateOf<List<ChatMessage>>(emptyList()) }
    LaunchedEffect(q) {
        delay(250)
        chats = if (q.trim().length >= 2) vm.searchChats(q) else emptyList()
    }
    val k = q.trim()
    val groups: List<Pair<String, List<Hit>>> = remember(k, d, materi, notes, study, chats) {
        if (k.length < 2) return@remember emptyList()
        fun has(s: String?) = s?.contains(k, ignoreCase = true) == true
        listOf(
            "Tugas" to d.tasks.filter { has(it.title) || has(it.description) }.take(8).map { t ->
                Hit(t.title, d.byId[t.courseId]?.nama, Icons.Outlined.TaskAlt) { nav.task(t.id) }
            },
            "To-do" to d.todos.filter { has(it.title) || has(it.note) }.take(6).map { t ->
                Hit(t.title, t.courseId?.let { d.byId[it]?.nama } ?: "to-do", Icons.Outlined.TaskAlt) { nav.open("tugas") }
            },
            "Materi" to materi.filter { it.url != null && has(it.title) }.take(8).map { m ->
                Hit(m.title, d.byId[m.courseId]?.nama, Icons.Outlined.Book) {
                    m.url?.let { u -> openMaterial(ctx, vm, nav, u, "materi/${m.courseId}", m.title) }
                }
            },
            "Catatan" to notes.filter { has(it.title) || has(it.body) }.take(8).map { n ->
                Hit(n.title.ifBlank { "Catatan" }, snippet(n.body, k), Icons.Outlined.Edit) { nav.editor(n.id, null) }
            },
            "Mata kuliah" to d.courses.filter { has(it.nama) || has(it.dosen) }.take(6).map { c ->
                Hit(c.nama, c.dosen, CourseStyle.icon(c).icon) { nav.course(c.id) }
            },
            "Kartu belajar" to study.decks.flatMap { dk -> dk.cards.filter { has(it.q) || has(it.back) }.map { dk to it } }.take(6).map { (dk, c) ->
                Hit(c.q, dk.title, Icons.Rounded.Quiz) { nav.study() }
            },
            "Chat AI" to chats.take(8).map { m ->
                Hit(snippet(m.text, k), if (m.role == "user") "kamu" else "Blek", Icons.Outlined.ChatBubbleOutline) {
                    vm.openThread(m.threadId)
                    nav.ai(null)
                }
            },
        ).filter { it.second.isNotEmpty() }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item { CircleIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Kembali", nav.pop) }
        item { ScreenTitle("Cari", "Tugas, materi, catatan, to-do, kartu, dan chat") }
        item { SearchField(q, { q = it }, "Ketik minimal 2 huruf…") }
        when {
            k.length < 2 -> item { MascotNote("Cari apa saja: judul tugas, isi catatan, nama dosen, atau obrolan dengan Blek.", Pose.Baca) }
            groups.isEmpty() -> item { MascotNote("Tidak ketemu \"$k\". Coba kata lain.", Pose.Mikir) }
            else -> groups.forEachIndexed { gi, (label, hits) ->
                item(key = "h$label") { SectionTitle(label, hits.size.toString()) }
                item(key = "l$label") {
                    ListCard(Modifier.appear(gi)) {
                        hits.forEachIndexed { i, h ->
                            if (i > 0) RowDivider()
                            ListRow(
                                title = h.title, subtitle = h.sub, onClick = h.open,
                                leading = { Icon(h.icon, null, tint = Tok.Ink2, modifier = Modifier.size(22.dp)) },
                            )
                        }
                    }
                }
            }
        }
    }
}
```

### `app/src/main/java/id/sinau/ui/SettingsScreen.kt`
```kotlin
package id.sinau.ui

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.sinau.ai.AiConfig
import id.sinau.ai.AiProvider
import id.sinau.system.CalendarSync
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(vm: AppViewModel, nav: Nav, onLogout: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val saved by vm.aiConfig.collectAsStateWithLifecycle()
    val calendarOn by vm.calendarOn.collectAsStateWithLifecycle()
    var provider by remember(saved) { mutableStateOf(AiProvider.entries.firstOrNull { it.name == saved.provider } ?: AiProvider.Gemini) }
    var baseUrl by remember(saved) { mutableStateOf(saved.baseUrl) }
    var key by remember(saved) { mutableStateOf(saved.apiKey) }
    var model by remember(saved) { mutableStateOf(saved.model) }
    var models by remember { mutableStateOf<List<String>>(emptyList()) }
    var status by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val draft = AiConfig(provider.name, baseUrl.trim(), model.trim(), key.trim())
    val calPerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { res ->
        if (res.values.all { it }) vm.setCalendar(true) else status = "Izin kalender ditolak."
    }
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) vm.exportBackup(uri)
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.importBackup(uri)
    }
    var diag by remember { mutableStateOf<List<Pair<String, String>>?>(null) }
    val run: (String, suspend () -> String) -> Unit = { label, block ->
        if (!busy) {
            busy = true
            status = label
            scope.launch {
                status = runCatching { block() }.getOrElse { it.message ?: "Gagal" }
                busy = false
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item { CircleIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Kembali", nav.pop) }
        item { ScreenTitle("Pengaturan") }

        item { SectionTitle("Asisten AI") }
        item {
            FlatCard {
                Text("Penyedia", style = MaterialTheme.typography.labelLarge, color = Tok.Ink2)
                Spacer(Modifier.height(8.dp))
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AiProvider.entries.forEach { p ->
                        ChoiceChip(p.label, provider == p) {
                            provider = p
                            if (p != AiProvider.Lainnya) baseUrl = p.baseUrl
                            model = p.defaultModel
                            models = emptyList()
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
                if (provider == AiProvider.Lainnya) {
                    Field("Base URL (format OpenAI)", baseUrl) { baseUrl = it }
                    Spacer(Modifier.height(12.dp))
                }
                Field("API key", key, secret = true) { key = it }
                if (provider.keyUrl.isNotBlank()) {
                    Text(
                        "Ambil API key ${provider.label} →", style = MaterialTheme.typography.labelLarge, color = Tok.BlueInk,
                        modifier = Modifier.padding(top = 8.dp).clickable { openUrl(ctx, provider.keyUrl) },
                    )
                }
                Spacer(Modifier.height(12.dp))
                Field("Model", model) { model = it }
                if (models.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        models.forEach { m -> ChoiceChip(m, m == model, Tok.Blue) { model = m } }
                    }
                }
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PillButton("Muat model", container = Tok.Card, content = Tok.Ink, onClick = {
                        run("Memuat daftar model…") {
                            val list = vm.loadModels(draft)
                            models = list.sortedByDescending { "flash" in it || ":free" in it }
                            "${list.size} model ditemukan. Ketuk salah satu untuk memilih."
                        }
                    })
                    PillButton("Tes", container = Tok.Card, content = Tok.Ink, onClick = {
                        run("Menghubungi AI…") { "Berhasil, AI menjawab: " + vm.testAi(draft) }
                    })
                }
                Spacer(Modifier.height(10.dp))
                PillButton(
                    "Simpan", onClick = { vm.saveAi(draft); status = "Tersimpan." },
                    modifier = Modifier.fillMaxWidth(), large = true,
                )
                status?.let {
                    Spacer(Modifier.height(8.dp))
                    Text(it, style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2)
                }
            }
        }
        item {
            FlatCard(color = Tok.PinkSoft) {
                Text("Soal privasi", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Saat kamu bertanya, Sinau hanya mengirim pertanyaanmu dan hasil alat yang relevan (jadwal, judul tugas, potongan catatan) ke penyedia AI. Cookie ETHOL dan password tidak pernah dikirim. Di paket gratis Gemini, data bisa dipakai Google untuk meningkatkan produknya, jadi hindari menulis data sensitif di catatan.",
                    style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2,
                )
            }
        }

        item { SectionTitle("Kalender HP") }
        item {
            FlatCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Sinkron ke kalender", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Kuliah 4 minggu ke depan, ujian, dan deadline masuk ke kalender \"Sinau\". Blok belajar dari AI juga di sini.",
                            style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2,
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Switch(
                        checked = calendarOn,
                        onCheckedChange = { on ->
                            when {
                                !on -> vm.setCalendar(false)
                                CalendarSync.hasPermission(ctx) -> vm.setCalendar(true)
                                else -> calPerm.launch(arrayOf(Manifest.permission.READ_CALENDAR, Manifest.permission.WRITE_CALENDAR))
                            }
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Tok.OnInk, checkedTrackColor = Tok.Ink,
                            uncheckedThumbColor = Tok.Ink3, uncheckedTrackColor = Tok.CardMuted,
                            uncheckedBorderColor = Color.Transparent,
                        ),
                    )
                }
                if (calendarOn) {
                    Spacer(Modifier.height(12.dp))
                    PillButton("Sinkron sekarang", container = Tok.Card, content = Tok.Ink, onClick = { vm.syncCalendar() })
                }
            }
        }

        item { SectionTitle("Widget & Quick Settings") }
        item {
            FlatCard {
                Text("Widget layar utama", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Tekan lama layar utama → Widget → Sinau. Isinya kuliah berikutnya, status presensi, dan deadline terdekat.",
                    style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2,
                )
                Spacer(Modifier.height(12.dp))
                Text("Tile Quick Settings", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Tarik panel notifikasi → ketuk ikon edit → seret tile \"Catat\" dan \"Presensi\" ke panel.",
                    style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2,
                )
            }
        }

        item { SectionTitle("Tampilan") }
        item {
            FlatCard {
                Text("Tema", style = MaterialTheme.typography.titleMedium)
                Text(
                    "\"Ikuti HP\" berganti sendiri mengikuti mode gelap di setelan HP.",
                    style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2,
                )
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ThemeMode.entries.forEach { m ->
                        ChoiceChip(m.label, Tok.mode == m) { Tok.save(ctx, m) }
                    }
                }
            }
        }

        item {
            val auto by vm.autoNote.collectAsStateWithLifecycle()
            FlatCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Catatan otomatis", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Saat kuliah mulai, Sinau membuat draf catatan (pertemuan ke-, jam, ruang, materi terbaru).",
                            style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2,
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Switch(
                        checked = auto, onCheckedChange = { vm.setAutoNote(it) },
                        colors = SwitchDefaults.colors(checkedThumbColor = Tok.OnInk, checkedTrackColor = Tok.Ink),
                    )
                }
            }
        }
        item {
            FlatCard(color = Tok.Pink, onClick = { nav.wrapped() }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Rekap semester", style = MaterialTheme.typography.titleMedium)
                        Text("Kehadiran, tugas, matkul paling rajin, dan belajar, dalam kartu yang bisa dibagikan.",
                            style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2)
                    }
                    Blek(Pose.Senang, 72.dp)
                }
            }
        }

        item { SectionTitle("Maskot") }
        item {
            FlatCard {
                Text("Warna Blek", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Badan hitam bermuka putih; badan berwarna bermuka hitam. Di mode gelap Blek hitam jadi terang, dan di kartu yang warnanya sama Blek otomatis jadi polos supaya tetap kelihatan.",
                    style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2,
                )
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BlekColor.choices.forEach { c ->
                        val sel = BlekStyle.color == c
                        Column(
                            Modifier.weight(1f).clip(RoundedCornerShape(20.dp)).background(Tok.Card)
                                .then(if (sel) Modifier.border(2.dp, Tok.Ink, RoundedCornerShape(20.dp)) else Modifier)
                                .clickable { BlekStyle.save(ctx, c) }
                                .padding(vertical = 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Blek(if (sel) Pose.Senang else Pose.Normal, 56.dp, on = Tok.Card, tint = c, animate = sel)
                            Text(
                                if (c == BlekColor.Hitam && Tok.dark) "Hitam/terang" else c.label,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (sel) Tok.Ink else Tok.Ink3,
                            )
                        }
                    }
                }
            }
        }

        item { SectionTitle("Alarm") }
        item {
            FlatCard(onClick = { nav.alarms() }) {
                Text("Alarm kuliah, deadline & ujian", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Bunyi seperti alarm jam, tetap tepat waktu walau HP tidur. Atur di sini, atau minta AI: \"bangunin aku jam 5\".",
                    style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2,
                )
                Spacer(Modifier.height(12.dp))
                PillButton("Atur alarm", onClick = { nav.alarms() })
            }
        }

        item { SectionTitle("Cadangan") }
        item {
            FlatCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Catatan & riwayat chat AI", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Simpan ke satu file JSON (mis. ke Drive), lalu pulihkan di HP baru. Data ETHOL tidak perlu dicadangkan.",
                            style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2,
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Blek(Pose.Normal, 68.dp)
                }
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PillButton("Ekspor", onClick = {
                        val stamp = java.time.LocalDate.now(id.sinau.WIB).toString()
                        exportLauncher.launch("sinau-cadangan-$stamp.json")
                    })
                    PillButton("Pulihkan", container = Tok.Card, content = Tok.Ink, onClick = {
                        importLauncher.launch(arrayOf("application/json", "text/plain", "application/octet-stream"))
                    })
                }
            }
        }

        item { SectionTitle("Status sinkron") }
        item {
            FlatCard {
                Text("Diagnostik", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Kalau presensi tidak tersinkron, buka ini dan kirim tangkapan layarnya. Nilai cookie tidak ditampilkan.",
                    style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2,
                )
                Spacer(Modifier.height(12.dp))
                val rows = diag
                if (rows == null) {
                    PillButton("Tampilkan", container = Tok.Card, content = Tok.Ink, onClick = { diag = vm.diagnostics() })
                } else {
                    rows.forEach { (k, v) ->
                        Text(k, style = MaterialTheme.typography.labelLarge, color = Tok.Ink2)
                        Text(v, style = MaterialTheme.typography.bodyMedium)
                        Spacer(Modifier.height(8.dp))
                    }
                    PillButton("Muat ulang", container = Tok.Card, content = Tok.Ink, onClick = { diag = vm.diagnostics() })
                }
            }
        }

        item { SectionTitle("Akun") }
        item {
            FlatCard {
                Text(vm.userName.ifBlank { "Mahasiswa PENS" }, style = MaterialTheme.typography.titleMedium)
                Text("Masuk lewat SSO PENS", style = MaterialTheme.typography.bodyMedium, color = Tok.Ink3)
                Spacer(Modifier.height(12.dp))
                PillButton("Keluar", onClick = onLogout, container = Tok.Pink, content = Tok.Ink)
            }
        }
        item {
            Text(
                "Sinau v1.0 · bukan aplikasi resmi PENS", style = MaterialTheme.typography.labelMedium,
                color = Tok.Ink3, modifier = Modifier.padding(start = 4.dp),
            )
        }
    }
}

@Composable
private fun Field(label: String, value: String, secret: Boolean = false, onChange: (String) -> Unit) {
    Column {
        Text(label, style = MaterialTheme.typography.labelLarge, color = Tok.Ink2)
        Spacer(Modifier.height(6.dp))
        BasicTextField(
            value = value, onValueChange = onChange, singleLine = true,
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = Tok.Ink),
            cursorBrush = SolidColor(Tok.Ink),
            visualTransformation = if (secret) PasswordVisualTransformation() else VisualTransformation.None,
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Tok.Card)
                .padding(horizontal = 16.dp, vertical = 14.dp),
        )
    }
}
```

### `app/src/main/java/id/sinau/ui/StudyScreen.kt`
```kotlin
package id.sinau.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.sinau.data.Deck
import id.sinau.data.Study
import id.sinau.data.StudyCard

/** Belajar & kuis: set kartu dari AI, diulang dengan jeda makin panjang untuk yang sudah dikuasai. */
@Composable
fun StudyScreen(vm: AppViewModel, nav: Nav) {
    val st by Study.state.collectAsStateWithLifecycle()
    val d by vm.data.collectAsStateWithLifecycle()
    var running by rememberSaveable { mutableStateOf<String?>(null) }
    var picking by remember { mutableStateOf(false) }
    val now = System.currentTimeMillis()

    val deck = st.decks.firstOrNull { it.id == running }
    if (deck != null) {
        Session(deck, onExit = { running = null })
        return
    }
    if (picking) MateriPicker(vm, onDismiss = { picking = false }) { m ->
        picking = false
        val course = d.byId[m.courseId]
        nav.ai(
            "Buat kuis dan kartu belajar dari materi [[materi:${m.courseId}/${m.id}]] \"${m.title}\"" +
                (course?.let { " (matkul ${it.nama}, matkul_id ${it.id})" } ?: "") +
                ". Baca isinya dulu, lalu panggil buat_kartu_belajar.",
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item { CircleIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Kembali", nav.pop) }
        val due = st.decks.sumOf { Study.dueCount(it, now) }
        item { ScreenTitle("Belajar & kuis", if (st.decks.isEmpty()) "Kartu dibuat AI dari isi materimu" else "$due kartu waktunya diulang") }
        item {
            FlatCard(color = Tok.Pink) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Buat dari materi", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Pilih file materi; Blek membaca isinya lalu menyusun soal pilihan ganda & kartu hafalan. Kamu yang menyetujui.",
                            style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2,
                        )
                        Spacer(Modifier.height(10.dp))
                        PillButton("Pilih materi", onClick = { picking = true }, icon = Icons.Rounded.AutoAwesome, primary = true)
                    }
                    Blek(Pose.Baca, 88.dp)
                }
            }
        }
        if (st.decks.isEmpty()) {
            item { MascotNote("Belum ada kartu. Mulai dari satu materi yang paling bikin bingung.", Pose.Mikir) }
        } else {
            item { SectionTitle("Set kartu", st.decks.size.toString()) }
            items(st.decks, key = { it.id }) { dk ->
                DeckCard(dk, d.byId[dk.courseId ?: -1]?.nama, now, onStart = { running = dk.id }, onDelete = { Study.deleteDeck(dk.id) })
            }
        }
    }
}

@Composable
private fun DeckCard(dk: Deck, course: String?, now: Long, onStart: () -> Unit, onDelete: () -> Unit) {
    var confirm by remember { mutableStateOf(false) }
    if (confirm) AlertDialog(
        onDismissRequest = { confirm = false },
        containerColor = Tok.Paper,
        title = { Text("Hapus \"${dk.title}\"?") },
        text = { Text("${dk.cards.size} kartu dan riwayat latihannya akan dihapus.") },
        confirmButton = { TextButton(onClick = { confirm = false; onDelete() }) { Text("Hapus", color = Tok.PinkInk) } },
        dismissButton = { TextButton(onClick = { confirm = false }) { Text("Batal", color = Tok.Ink) } },
    )
    val mastered = dk.cards.count { it.box >= 3 }
    val due = Study.dueCount(dk, now)
    FlatCard(onClick = onStart) {
        Row(verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f)) {
                Text(dk.title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(
                    listOfNotNull(course, "${dk.cards.size} kartu", if (due > 0) "$due perlu diulang" else "semua aman dulu").joinToString(" · "),
                    style = MaterialTheme.typography.labelMedium, color = Tok.Ink3,
                )
            }
            Box(Modifier.size(36.dp).clip(CircleShape).clickable { confirm = true }, contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.Delete, "Hapus set", tint = Tok.Ink3, modifier = Modifier.size(20.dp))
            }
        }
        Spacer(Modifier.height(10.dp))
        HBar(if (dk.cards.isEmpty()) 0f else mastered.toFloat() / dk.cards.size, Tok.Green, Tok.CardMuted, height = 8.dp)
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("$mastered dari ${dk.cards.size} dikuasai", style = MaterialTheme.typography.labelMedium, color = Tok.Ink2, modifier = Modifier.weight(1f))
            PillButton(if (due > 0) "Ulangi $due" else "Latihan lagi", onClick = onStart, primary = due > 0,
                container = if (due > 0) null else Tok.Card, content = if (due > 0) null else Tok.Ink)
        }
    }
}

/** Sesi latihan: kartu jatuh tempo dulu, maks 20 kartu. */
@Composable
private fun Session(deck: Deck, onExit: () -> Unit) {
    val queue = remember(deck.id) {
        val now = System.currentTimeMillis()
        (deck.cards.filter { it.due <= now }.shuffled() + deck.cards.filter { it.due > now }.sortedBy { it.box }).take(20)
    }
    var idx by rememberSaveable(deck.id) { mutableStateOf(0) }
    var score by rememberSaveable(deck.id) { mutableStateOf(0) }

    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CircleIconButton(Icons.Rounded.Close, "Selesai", onExit)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(deck.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (idx < queue.size) Text("Kartu ${idx + 1} dari ${queue.size}", style = MaterialTheme.typography.labelMedium, color = Tok.Ink3)
            }
        }
        Spacer(Modifier.height(10.dp))
        ProgressSegments(idx, queue.size, Tok.Ink, Tok.CardMuted, height = 6.dp)
        Spacer(Modifier.height(16.dp))
        AnimatedContent(
            targetState = idx,
            transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(120)) },
            label = "kartu",
            modifier = Modifier.weight(1f),
        ) { i ->
            val card = queue.getOrNull(i)
            if (card == null) {
                Summary(score, queue.size, onAgain = { idx = 0; score = 0 }, onExit = onExit)
            } else if (card.isChoice) {
                ChoiceCard(card) { ok ->
                    Study.grade(deck.id, card.id, ok)
                    if (ok) score++
                    idx++
                }
            } else {
                FlipCard(card) { ok ->
                    Study.grade(deck.id, card.id, ok)
                    if (ok) score++
                    idx++
                }
            }
        }
    }
}

@Composable
private fun ChoiceCard(card: StudyCard, onNext: (Boolean) -> Unit) {
    var picked by remember(card.id) { mutableStateOf<Int?>(null) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Tag("Pilihan ganda", Tok.BlueSoft, Tok.BlueInk)
        Spacer(Modifier.height(10.dp))
        Text(card.q, style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(16.dp))
        card.options.forEachIndexed { i, opt ->
            val p = picked
            val bg = when {
                p == null -> Tok.Surface
                i == card.answer -> Tok.Green
                i == p -> Tok.Pink
                else -> Tok.Surface
            }
            Row(
                Modifier.fillMaxWidth().padding(vertical = 4.dp).clip(RoundedCornerShape(18.dp)).background(bg)
                    .clickable(enabled = p == null) { picked = i }.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(28.dp).clip(CircleShape).background(Tok.Card), contentAlignment = Alignment.Center) {
                    when {
                        p != null && i == card.answer -> Icon(Icons.Rounded.Check, null, modifier = Modifier.size(16.dp))
                        p != null && i == p -> Icon(Icons.Rounded.Close, null, modifier = Modifier.size(16.dp))
                        else -> Text("${'A' + i}", style = MaterialTheme.typography.labelLarge)
                    }
                }
                Spacer(Modifier.width(12.dp))
                Text(opt, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
            }
        }
        val p = picked
        if (p != null) {
            Spacer(Modifier.height(12.dp))
            Text(
                if (p == card.answer) "Benar!" else "Kurang tepat. Jawabannya ${'A' + card.answer}.",
                style = MaterialTheme.typography.titleMedium, color = if (p == card.answer) Tok.GreenInk else Tok.PinkInk,
            )
            card.explain?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2) }
            Spacer(Modifier.height(14.dp))
            PillButton("Lanjut", onClick = { onNext(p == card.answer) }, primary = true, large = true, modifier = Modifier.fillMaxWidth())
        }
    }
}

/** Kartu hafalan: ketuk untuk membalik (animasi sekali), lalu nilai sendiri Lupa/Ingat. */
@Composable
private fun FlipCard(card: StudyCard, onNext: (Boolean) -> Unit) {
    var flipped by remember(card.id) { mutableStateOf(false) }
    val reduced = rememberReducedMotion()
    val rot by animateFloatAsState(if (flipped) 180f else 0f, tween(if (reduced) 0 else 420), label = "balik")
    Column(Modifier.fillMaxSize()) {
        Tag("Kartu hafalan", Tok.GreenSoft, Tok.GreenInk)
        Spacer(Modifier.height(12.dp))
        Box(
            Modifier.fillMaxWidth().weight(1f)
                .graphicsLayer { rotationY = rot; cameraDistance = 12f * density }
                .clip(RoundedCornerShape(28.dp)).background(if (rot <= 90f) Tok.Blue else Tok.Green)
                .clickable { flipped = !flipped }.padding(24.dp),
            contentAlignment = Alignment.Center,
        ) {
            val back = rot > 90f
            Column(
                Modifier.graphicsLayer { rotationY = if (back) 180f else 0f }.verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(if (back) card.back.orEmpty() else card.q, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
                if (back) card.explain?.let {
                    Spacer(Modifier.height(10.dp))
                    Text(it, style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2, textAlign = TextAlign.Center)
                }
                if (!back) {
                    Spacer(Modifier.height(14.dp))
                    Text("Ketuk untuk melihat jawaban", style = MaterialTheme.typography.labelMedium, color = Tok.Ink2)
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        if (flipped) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PillButton("Lupa", onClick = { onNext(false) }, container = Tok.Pink, content = Tok.Ink, large = true, modifier = Modifier.weight(1f))
                PillButton("Ingat", onClick = { onNext(true) }, primary = true, large = true, modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun Summary(score: Int, total: Int, onAgain: () -> Unit, onExit: () -> Unit) {
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Blek(if (total > 0 && score * 100 / total >= 70) Pose.Senang else Pose.Mikir, 160.dp)
        Spacer(Modifier.height(12.dp))
        Text("$score dari $total benar", style = MaterialTheme.typography.headlineSmall)
        Text(
            if (total > 0 && score == total) "Sempurna! Kartu ini akan muncul lagi beberapa hari lagi."
            else "Yang salah muncul lagi 10 menit lagi; yang benar diulang makin jarang.",
            style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2, textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(20.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PillButton("Ulangi", onClick = onAgain, container = Tok.Surface, content = Tok.Ink)
            PillButton("Selesai", onClick = onExit, primary = true)
        }
    }
}

/** Pilih satu file materi (untuk dibuat kuis). */
@Composable
fun MateriPicker(vm: AppViewModel, onDismiss: () -> Unit, onPick: (id.sinau.data.Materi) -> Unit) {
    val d by vm.data.collectAsStateWithLifecycle()
    val materi by vm.materi.collectAsStateWithLifecycle()
    var q by remember { mutableStateOf("") }
    val shown = remember(materi, q) {
        materi.filter { it.url != null && (q.isBlank() || it.title.contains(q, true) || d.byId[it.courseId]?.nama?.contains(q, true) == true) }
            .sortedByDescending { it.date ?: 0L }.take(60)
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Tok.Paper,
        title = { Text("Pilih materi", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column {
                SearchField(q, { q = it }, "Cari judul atau matkul…")
                Spacer(Modifier.height(8.dp))
                if (shown.isEmpty()) Text("Belum ada materi. Tarik dulu di tab Materi.", style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2)
                LazyColumn(Modifier.heightIn(max = 380.dp)) {
                    items(shown, key = { "${it.courseId}/${it.id}" }) { m ->
                        Column(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable { onPick(m) }
                                .padding(vertical = 10.dp, horizontal = 6.dp),
                        ) {
                            Text(m.title, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text(d.byId[m.courseId]?.nama.orEmpty(), style = MaterialTheme.typography.labelMedium, color = Tok.Ink3)
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Tutup", color = Tok.Ink) } },
    )
}
```

### `app/src/main/java/id/sinau/ui/TodayScreen.kt`
```kotlin
package id.sinau.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.sinau.WIB
import id.sinau.data.Exam
import id.sinau.data.PresensiStatus
import id.sinau.data.Session
import id.sinau.data.Task
import java.time.DayOfWeek
import java.time.ZonedDateTime
import java.time.temporal.TemporalAdjusters

private const val HOUR = 3_600_000L
private const val DAY = 24 * HOUR
private val weekLabels = listOf("Sen", "Sel", "Rab", "Kam", "Jum", "Sab", "Min")

private data class HomeState(
    val brief: AnnotatedString,
    val current: ClassItem?,
    val next: ClassItem?,
    val pending: List<Task>,
    val weekDone: Int,
    val weekTotal: Int,
    val week: List<Float>,
    val todayIndex: Int,
    val missed: List<Session>,
    val exams: List<Exam>,
    val att: Attendance,
    /** Matkul dengan sisa jatah absen paling sedikit (nama, sisa). */
    val tightest: Pair<String, Int>?,
)

/*
 * Warna kartu Beranda, satu arti per warna:
 * biru = kuliah · hijau = presensi & kehadiran aman · pink = mendesak (pink muda = deadline belum mendesak)
 * · hitam = ringkasan AI · netral = statistik & daftar.
 */
private fun buildHome(d: AppData, now: ZonedDateTime, name: String): HomeState {
    val nowMs = now.toInstant().toEpochMilli()
    val today = now.toLocalDate()
    val todays = classesOn(today, d.slots, d.byId)
    val current = todays.firstOrNull { !now.isBefore(it.start.minusMinutes(5)) && now.isBefore(it.end) }
    val next = nextClass(d.slots, d.byId, now).first
    val leftToday = todays.count { it.end.isAfter(now) }
    val pending = d.tasks.filter { it.submittedAt == null && (it.deadline ?: 0L) > nowMs }.sortedBy { it.deadline }
    val monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    val ws = monday.atStartOfDay(WIB).toInstant().toEpochMilli()
    val we = monday.plusDays(7).atStartOfDay(WIB).toInstant().toEpochMilli()
    val weekTasks = d.tasks.filter { (it.deadline ?: -1L) in ws until we }
    val missed = d.sessions.filter { !it.attended && it.time in (nowMs - 7 * DAY)..(nowMs - 2 * HOUR) }
        .sortedByDescending { it.time }
    val exams = d.exams.filter { (it.end ?: it.start ?: 0L) > nowMs }.sortedBy { it.start }.take(3)

    val strong = SpanStyle(color = Tok.OnAnchor)
    val brief = buildAnnotatedString {
        append("Hai, ")
        withStyle(strong) { append(name.substringBefore(' ').ifBlank { "kamu" }) }
        append("! ")
        when {
            current != null -> {
                append("Sekarang ")
                withStyle(strong) { append(current.course.nama) }
                append(" sampai ${current.end.format(hm)}")
                current.slot.room?.let { append(" di "); withStyle(strong) { append(it) } }
                append(". ")
            }
            next != null && leftToday > 0 -> {
                append("Masih ada $leftToday kuliah hari ini, mulai ")
                withStyle(strong) { append(next.course.nama) }
                append(" jam ${next.start.format(hm)}. ")
            }
            next != null -> {
                append("Hari ini tidak ada kuliah lagi. Berikutnya ")
                withStyle(strong) { append(next.course.nama) }
                append(" ${whenText(next.start, now)}. ")
            }
            else -> append("Tidak ada kuliah terjadwal. ")
        }
        val first = pending.firstOrNull()
        if (first == null) {
            withStyle(strong) { append("Semua tugas beres. ") }
        } else {
            append("${pending.size} tugas belum dikumpulkan, terdekat ")
            withStyle(strong) { append(first.title) }
            append(" ${whenText(at(first.deadline ?: nowMs), now)}. ")
        }
        if (missed.isNotEmpty()) {
            withStyle(strong) { append("${missed.size} presensi tidak tercatat") }
            append(" minggu ini. ")
        }
        val e = exams.firstOrNull()
        val s = e?.start
        if (e != null && s != null && s - nowMs < 7 * DAY) {
            append(if (e.jenis == 2) "UAS berikutnya " else "UTS berikutnya ")
            withStyle(strong) { append(whenText(at(s), now)) }
            append(": ${d.byId[e.courseId]?.nama ?: "-"}.")
        }
    }
    return HomeState(
        brief, current, next, pending,
        weekTasks.count { it.submittedAt != null }, weekTasks.size,
        (0..6).map { loadOn(monday.plusDays(it.toLong()), d).toFloat() }, now.dayOfWeek.value - 1,
        missed, exams, attendanceOf(d.sessions),
        d.courses.mapNotNull { c ->
            val a = attendanceOf(d.sessionsByCourse[c.id].orEmpty())
            if (a.total == 0) null else c.nama to allowanceOf(a).left
        }.minByOrNull { it.second },
    )
}

@Composable
fun HomeScreen(vm: AppViewModel, nav: Nav, onTab: (Tab) -> Unit) {
    val d by vm.data.collectAsStateWithLifecycle()
    val now by vm.now.collectAsStateWithLifecycle()
    val syncing by vm.syncing.collectAsStateWithLifecycle()
    val lastSync by vm.lastSync.collectAsStateWithLifecycle()
    val presensi by vm.presensi.collectAsStateWithLifecycle()
    val pengganti by vm.pengganti.collectAsStateWithLifecycle()
    val notifs by vm.notifs.collectAsStateWithLifecycle()
    val materi by vm.materi.collectAsStateWithLifecycle()
    val s = remember(d, now, Tok.dark) { buildHome(d, now, vm.userName) }
    val newMateri = remember(materi) { latestMateri(materi, 3) }

    LazyColumn(
        modifier = Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            HomeHeader(
                now, syncing, lastSync, notifs.count { it.unread },
                onRefresh = { vm.refresh(manual = true) }, onNotif = { nav.notifs() }, onSettings = { nav.settings() },
                onAlarm = { nav.alarms() },
            )
        }
        // Pintu ke pencarian global.
        item {
            Row(
                Modifier.fillMaxWidth().clip(CircleShape).background(Tok.Surface).clickable { nav.search() }
                    .padding(horizontal = 18.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.Search, null, tint = Tok.Ink3, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(10.dp))
                Text("Cari tugas, materi, catatan, chat…", style = MaterialTheme.typography.bodyLarge, color = Tok.Ink3)
            }
        }
        item { SetupCard() }
        // Data pertama belum ada (baru login): kerangka berkilau, bukan layar kosong.
        if (d.courses.isEmpty() && syncing) {
            item { Skeleton(height = 132.dp) }
            item { Skeleton(height = 96.dp) }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Skeleton(Modifier.weight(1f), height = 190.dp)
                    Skeleton(Modifier.weight(1f), height = 190.dp)
                }
            }
            item { Skeleton(height = 150.dp) }
        }
        val cur = s.current
        if (cur != null) item { Appear(0) { PresensiCard(vm, cur, presensi?.takeIf { it.courseId == cur.course.id }, now) } }
        pengganti.forEach { p ->
            d.byId[p.courseId]?.let { c -> item(key = "pg${p.courseId}") { Appear(1) { PenggantiCard(vm, c, p.key) } } }
        }
        item { Appear(1) { BriefCard(s.brief) { nav.ai(null) } } }
        s.pending.firstOrNull()?.let { t ->
            val dl = t.deadline
            if (dl != null && dl - now.toInstant().toEpochMilli() < 3 * DAY) {
                item { Appear(2) { DeadlineCountdownCard(t, d, dl) { nav.task(t.id) } } }
            }
        }
        val nx = s.next
        if (cur == null && nx != null) item { Appear(3) { NextClassCard(nx, now) { nav.course(nx.course.id) } } }
        item { Appear(4) { StatsRow(s, onAtt = { nav.kehadiran() }) { onTab(Tab.Tugas) } } }
        item {
            val todos = remember(d, now) { todoItems(d, now) }
            Appear(5) { TodoCard(vm, nav, todos, max = 3) { onTab(Tab.Tugas) } }
        }
        item { Appear(6) { WeekLoadCard(s) { onTab(Tab.Agenda) } } }
        item {
            SectionTitle(
                "Belum dikumpulkan", s.pending.size.takeIf { it > 0 }?.toString(),
                action = if (s.pending.size > 4) "Semua" else null,
            ) { onTab(Tab.Tugas) }
        }
        item {
            Appear(6) {
                if (s.pending.isEmpty()) CelebrateCard("Semua tugas sudah dikumpulkan.")
                else TaskStack(s.pending.take(4), d, now) { nav.task(it.id) }
            }
        }
        if (s.missed.isNotEmpty()) {
            item { SectionTitle("Presensi tidak tercatat") }
            item { MissedCard(s.missed, d) { nav.course(it, CourseTab.Presensi) } }
        }
        if (newMateri.isNotEmpty()) {
            item { SectionTitle("Materi baru", action = "Semua") { onTab(Tab.Materi) } }
            item {
                ListCard {
                    newMateri.forEachIndexed { i, m ->
                        if (i > 0) RowDivider()
                        FileRow(m.title, d.byId[m.courseId]?.nama, m.url, "materi/${m.courseId}", vm, nav)
                    }
                }
            }
        }
        if (s.exams.isNotEmpty()) {
            item { SectionTitle("Ujian terdekat") }
            s.exams.forEach { e -> item(key = "exam${e.id}") { ExamCard(e, d, now) { nav.exam(e.id) } } }
        }
        if (s.att.total > 0) {
            item { SectionTitle("Kehadiran", action = "Detail") { nav.kehadiran() } }
            item { AttendanceByCourse(d) { nav.course(it, CourseTab.Presensi) } }
        }
    }
}

@Composable
private fun HomeHeader(
    now: ZonedDateTime,
    syncing: Boolean,
    lastSync: Long,
    unread: Int,
    onRefresh: () -> Unit,
    onNotif: () -> Unit,
    onSettings: () -> Unit,
    onAlarm: () -> Unit,
) {
    Column(Modifier.padding(top = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Hari ini", style = MaterialTheme.typography.displayLarge, modifier = Modifier.weight(1f))
            CircleIconButton(Icons.Outlined.Alarm, "Alarm", onAlarm)
            Spacer(Modifier.width(8.dp))
            CircleIconButton(Icons.Outlined.Notifications, "Notifikasi", onNotif, badge = unread)
            Spacer(Modifier.width(8.dp))
            CircleIconButton(Icons.Outlined.Settings, "Pengaturan", onSettings)
        }
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(8.dp).clip(CircleShape).background(Tok.Pink))
            Spacer(Modifier.width(8.dp))
            Text("${dayName(now.toLocalDate())}, ${dateLabel(now.toLocalDate())}", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.width(8.dp))
            Text(
                when {
                    syncing -> "· menyinkronkan…"
                    lastSync == 0L -> "· belum disinkron"
                    else -> "· ${agoText(lastSync, now)}"
                },
                style = MaterialTheme.typography.bodyMedium, color = Tok.Ink3,
            )
            Spacer(Modifier.weight(1f))
            if (syncing) {
                CircularProgressIndicator(Modifier.size(18.dp), color = Tok.Ink, strokeWidth = 2.dp)
            } else {
                Icon(
                    Icons.Rounded.Refresh, "Sinkron ulang", tint = Tok.Ink2,
                    modifier = Modifier.size(40.dp).clip(CircleShape).clickable(onClick = onRefresh).padding(9.dp),
                )
            }
        }
    }
}

@Composable
private fun PresensiCard(vm: AppViewModel, cls: ClassItem, s: PresensiStatus?, now: ZonedDateTime) {
    val celebrateKey = "${cls.course.id}@${cls.start.toLocalDate()}"
    val ctx = LocalContext.current
    val time = "${cls.start.format(hm)}–${cls.end.format(hm)}" + (cls.slot.room?.let { " · $it" } ?: "")
    when {
        s != null && s.open && !s.attended -> FlatCard(color = Tok.Green, padding = PaddingValues(20.dp)) {
            SideEffect { Celebrate.arm(celebrateKey) }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Tag("PRESENSI DIBUKA", Tok.Ink, Tok.OnInk)
                    Spacer(Modifier.height(12.dp))
                    Text(cls.course.nama, style = MaterialTheme.typography.headlineSmall)
                    Text(time, style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2)
                }
                Blek(Pose.Normal, 88.dp)
            }
            Spacer(Modifier.height(16.dp))
            PresensiButton(vm, cls.course, s.key)
            Spacer(Modifier.height(8.dp))
            PillButton(
                "Buka di ETHOL", icon = Icons.Rounded.Language, container = Tok.Card, content = Tok.Ink,
                onClick = { openUrl(ctx, "https://ethol.pens.ac.id/mahasiswa/matakuliah/${cls.course.id}") },
                modifier = Modifier.fillMaxWidth(),
            )
        }
        s != null && s.attended -> {
            val play = remember(celebrateKey) { Celebrate.consume(celebrateKey) }
            ConfettiBox(play) {
                FlatCard(color = Tok.Green) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Blek(Pose.Hadir, 84.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Presensi tercatat", style = MaterialTheme.typography.titleMedium)
                            Text("${cls.course.nama} · $time", style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2)
                        }
                        Icon(Icons.Rounded.CheckCircle, null, tint = Tok.Ink, modifier = Modifier.size(26.dp))
                    }
                }
            }
        }
        else -> FlatCard(color = Tok.Blue) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Tag("Sedang kuliah", Tok.Ink, Tok.OnInk)
                Spacer(Modifier.weight(1f))
                Text("selesai ${countdown(now, cls.end)}", style = MaterialTheme.typography.labelMedium, color = Tok.Ink2)
            }
            Spacer(Modifier.height(12.dp))
            Text(cls.course.nama, style = MaterialTheme.typography.headlineSmall)
            Text(time, style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2)
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(8.dp).clip(CircleShape).background(Tok.Ink))
                Spacer(Modifier.width(8.dp))
                Text("Menunggu dosen membuka presensi · dicek tiap 2 menit", style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

/** Hitung mundur detik demi detik untuk deadline terdekat (≤ 3 hari). */
@Composable
private fun DeadlineCountdownCard(t: Task, d: AppData, deadline: Long, onClick: () -> Unit) {
    val left = deadline - rememberTicker(1_000L)
    val urgent = left < DAY
    FlatCard(color = if (urgent) Tok.Pink else Tok.PinkSoft, onClick = onClick, padding = PaddingValues(20.dp)) {
        Tag("Deadline terdekat", Tok.Ink, Tok.OnInk)
        Spacer(Modifier.height(10.dp))
        Text(t.title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Text(d.byId[t.courseId]?.nama.orEmpty(), style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(4.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Column(Modifier.weight(1f)) {
                Text(countdownClock(left), style = MaterialTheme.typography.displayLarge)
                Text("sampai ${whenText(at(deadline), at(System.currentTimeMillis()))}", style = MaterialTheme.typography.labelMedium, color = Tok.Ink2)
            }
            Blek(if (urgent) Pose.Panik else Pose.Normal, 104.dp)
        }
    }
}

@Composable
private fun BriefCard(text: AnnotatedString, onAi: () -> Unit) {
    FlatCard(color = Tok.Anchor, padding = PaddingValues(22.dp)) {
        Text(text, style = MaterialTheme.typography.headlineSmall, color = Tok.OnAnchorMuted)
        Spacer(Modifier.height(16.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Dirangkum dari ETHOL", style = MaterialTheme.typography.labelMedium,
                color = Tok.OnAnchorMuted, modifier = Modifier.weight(1f),
            )
            PillButton("Tanya AI", onClick = onAi, icon = Icons.Rounded.AutoAwesome, container = Tok.Pink, content = Tok.Ink)
        }
    }
}

@Composable
private fun NextClassCard(n: ClassItem, now: ZonedDateTime, onClick: () -> Unit) {
    FlatCard(color = Tok.Blue, onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Tag("Kuliah berikutnya", Tok.Ink, Tok.OnInk)
            Spacer(Modifier.weight(1f))
            Text(countdown(now, n.start), style = MaterialTheme.typography.labelLarge)
        }
        Spacer(Modifier.height(14.dp))
        Text(n.course.nama, style = MaterialTheme.typography.headlineSmall)
        Text(
            "${dayLabel(n.start, now)} · ${n.start.format(hm)}–${n.end.format(hm)}",
            style = MaterialTheme.typography.bodyLarge, color = Tok.Ink2,
        )
        Spacer(Modifier.height(12.dp))
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            n.slot.room?.let { Tag(it, Tok.Card, Tok.Ink) }
            Tag(n.course.dosen, Tok.Card, Tok.Ink)
        }
    }
}

@Composable
private fun StatsRow(s: HomeState, onAtt: () -> Unit, onTasks: () -> Unit) {
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        val pct = s.att.pct
        FlatCard(
            Modifier.weight(1f).fillMaxHeight(),
            color = if ((pct ?: 100) < MIN_ATTENDANCE) Tok.Pink else Tok.Green,
            onClick = onAtt,
        ) {
            Text("Kehadiran", style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.height(12.dp))
            RingChart((pct ?: 0) / 100f, Tok.Ink, Tok.Card, diameter = 88.dp, stroke = 10.dp) {
                if (pct != null) CountUpText(pct, MaterialTheme.typography.titleMedium, suffix = "%")
                else Text("–", style = MaterialTheme.typography.titleMedium)
            }
            Spacer(Modifier.weight(1f))
            Spacer(Modifier.height(8.dp))
            Text(
                if (s.att.total == 0) "belum ada data" else "${s.att.attended}/${s.att.total} sesi",
                style = MaterialTheme.typography.labelMedium, color = Tok.Ink2,
            )
            s.tightest?.let { (name, left) ->
                Text(
                    if (left >= 0) "jatah absen $name: ${left}×" else "$name lewat batas",
                    style = MaterialTheme.typography.labelMedium, color = Tok.Ink, maxLines = 2, overflow = TextOverflow.Ellipsis,
                )
            }
        }
        FlatCard(Modifier.weight(1f).fillMaxHeight(), onClick = onTasks) {
            Text("Tugas minggu ini", style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.height(12.dp))
            if (s.weekTotal == 0) {
                Text("–", style = MaterialTheme.typography.displayLarge)
            } else {
                Row(verticalAlignment = Alignment.Bottom) {
                    CountUpText(s.weekDone, MaterialTheme.typography.displayLarge)
                    Text("/${s.weekTotal}", style = MaterialTheme.typography.displayLarge, color = Tok.Ink3)
                }
            }
            Spacer(Modifier.weight(1f))
            Spacer(Modifier.height(8.dp))
            ProgressSegments(s.weekDone, s.weekTotal, Tok.Ink, Tok.Card)
            Spacer(Modifier.height(8.dp))
            val left = s.weekTotal - s.weekDone
            Text(
                when {
                    s.weekTotal == 0 -> "tidak ada deadline"
                    left == 0 -> "semua beres!"
                    else -> "$left lagi menuju beres"
                },
                style = MaterialTheme.typography.labelMedium, color = Tok.Ink2,
            )
        }
    }
}

@Composable
private fun WeekLoadCard(s: HomeState, onClick: () -> Unit) {
    FlatCard(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Beban minggu ini", style = MaterialTheme.typography.titleMedium)
                Text("kuliah + deadline + ujian per hari", style = MaterialTheme.typography.labelMedium, color = Tok.Ink3)
            }
            Tag("total ${s.week.sum().toInt()}", Tok.CardMuted, Tok.Ink)
        }
        Spacer(Modifier.height(16.dp))
        BarChart(
            values = s.week, labels = weekLabels, fill = Tok.Blue,
            highlight = s.todayIndex, colors = s.week.map { loadColor(it.toInt()) }, height = 120.dp,
        )
        Spacer(Modifier.height(12.dp))
        LoadLegend()
    }
}

@Composable
private fun MissedCard(list: List<Session>, d: AppData, onOpen: (Int) -> Unit) {
    FlatCard(color = Tok.Pink, padding = PaddingValues(vertical = 6.dp)) {
        Row(Modifier.padding(start = 18.dp, end = 18.dp, top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Blek(Pose.Panik, 68.dp)
            Spacer(Modifier.width(10.dp))
            Text("Cek lagi sesi ini, ya.", style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
        }
        list.forEachIndexed { i, s ->
            if (i > 0) Box(Modifier.fillMaxWidth().padding(horizontal = 18.dp).height(1.dp).background(Tok.Card.copy(alpha = 0.6f)))
            val t = at(s.time)
            Row(
                Modifier.fillMaxWidth().clickable { onOpen(s.courseId) }.padding(horizontal = 18.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(d.byId[s.courseId]?.nama ?: "-", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "${dayName(t.toLocalDate())}, ${dateLabel(t.toLocalDate())} ${t.format(hm)}",
                        style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2,
                    )
                }
                Tag("Cek", Tok.Ink, Tok.OnInk)
            }
        }
        Text(
            "Kalau sebenarnya hadir, hubungi dosen secepatnya.",
            style = MaterialTheme.typography.labelMedium, color = Tok.Ink2,
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp),
        )
    }
}

@Composable
private fun ExamCard(e: Exam, d: AppData, now: ZonedDateTime, onOpen: () -> Unit) {
    val st = e.start?.let(::at)
    FlatCard(padding = PaddingValues(12.dp), onClick = onOpen) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(
                Modifier.size(68.dp).clip(RoundedCornerShape(22.dp)).background(Tok.Pink),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text(st?.dayOfMonth?.toString() ?: "–", style = MaterialTheme.typography.titleLarge)
                Text(st?.let { dayName(it.toLocalDate(), short = true) }.orEmpty(), style = MaterialTheme.typography.labelMedium)
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(if (e.jenis == 2) "UAS" else "UTS", style = MaterialTheme.typography.labelMedium, color = Tok.Ink3)
                Text(
                    d.byId[e.courseId]?.nama ?: "-", style = MaterialTheme.typography.titleMedium,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                Text(
                    listOfNotNull(st?.format(hm), e.room, st?.let { shortLeft(now, it) + " lagi" }).joinToString(" · "),
                    style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2,
                )
            }
            Spacer(Modifier.width(8.dp))
            PillButton("Buka", onClick = onOpen)
        }
    }
}

@Composable
private fun AttendanceByCourse(d: AppData, onOpen: (Int) -> Unit) {
    FlatCard {
        Text("Kehadiran per matkul", style = MaterialTheme.typography.titleMedium)
        Text("batas aman $MIN_ATTENDANCE% · angka kanan = sisa jatah absen", style = MaterialTheme.typography.labelMedium, color = Tok.Ink3)
        Spacer(Modifier.height(12.dp))
        d.courses.forEach { c ->
            val att = attendanceOf(d.sessionsByCourse[c.id].orEmpty())
            val pct = att.pct
            val left = allowanceOf(att).left
            if (pct != null) {
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { onOpen(c.id) }.padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        c.nama, style = MaterialTheme.typography.labelMedium, color = Tok.Ink2,
                        maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.width(112.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    HBar(pct / 100f, if (pct < MIN_ATTENDANCE) Tok.Pink else Tok.Green, Tok.CardMuted, Modifier.weight(1f))
                    Text("$pct%", style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.End, modifier = Modifier.width(48.dp))
                    Spacer(Modifier.width(6.dp))
                    Tag(
                        if (left >= 0) "${left}×" else "lewat", if (left <= 1) Tok.Pink else Tok.CardMuted, Tok.Ink,
                        Modifier.width(52.dp),
                    )
                }
            }
        }
    }
}

private fun notifGranted(ctx: Context) = Build.VERSION.SDK_INT < 33 ||
    ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

private fun batteryIgnored(ctx: Context) =
    ctx.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(ctx.packageName)

@Composable
private fun SetupCard() {
    val ctx = LocalContext.current
    var notifOk by remember { mutableStateOf(notifGranted(ctx)) }
    var batteryOk by remember { mutableStateOf(batteryIgnored(ctx)) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { notifOk = it }
    LifecycleResumeEffect(Unit) {
        notifOk = notifGranted(ctx)
        batteryOk = batteryIgnored(ctx)
        onPauseOrDispose { }
    }
    if (notifOk && batteryOk) return

    FlatCard {
        Text("Biar presensi & deadline tidak terlewat", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(4.dp))
        Text("ColorOS sering menghentikan app di latar. Izinkan ini:", style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2)
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (!notifOk) PillButton("Notifikasi", icon = Icons.Outlined.Notifications, onClick = {
                if (Build.VERSION.SDK_INT >= 33) launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
            })
            if (!batteryOk) PillButton("Baterai", icon = Icons.Outlined.BatteryChargingFull, container = Tok.CardMuted, content = Tok.Ink, onClick = {
                runCatching {
                    ctx.startActivity(
                        Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${ctx.packageName}"))
                    )
                }
            })
        }
        Spacer(Modifier.height(10.dp))
        Text(
            "Lalu di Setelan → Baterai → pengaturan per aplikasi → Sinau: izinkan aktivitas latar belakang & mulai otomatis.",
            style = MaterialTheme.typography.labelMedium, color = Tok.Ink3,
        )
    }
}
```

### `app/src/main/java/id/sinau/ui/WrappedScreen.kt`
```kotlin
package id.sinau.ui

import android.content.Intent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.sinau.data.Study
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private class WrapCard(val bg: Color, val pose: Pose, val kicker: String, val big: String, val line1: String, val line2: String)

private fun buildWrap(d: AppData, notes: Int, threads: Int, answered: Int, correct: Int, name: String): List<WrapCard> {
    val att = attendanceOf(d.sessions)
    var best = 0
    var run = 0
    d.sessions.sortedBy { it.time }.forEach { s -> run = if (s.attended) run + 1 else 0; best = maxOf(best, run) }
    val submitted = d.tasks.filter { it.submittedAt != null }
    val onTime = submitted.count { t -> val dl = t.deadline; dl == null || (t.submittedAt ?: 0L) <= dl }
    val grades = d.tasks.mapNotNull { it.grade }
    val perCourse = d.courses.mapNotNull { c ->
        val a = attendanceOf(d.sessionsByCourse[c.id].orEmpty())
        if (a.total < 3) null else c to (a.pct ?: 0)
    }
    val diligent = perCourse.maxByOrNull { it.second }
    val busiest = d.courses.maxByOrNull { c -> d.tasks.count { it.courseId == c.id } }
    val busyCount = busiest?.let { c -> d.tasks.count { it.courseId == c.id } } ?: 0
    val todosDone = d.todos.count { it.done }
    return listOf(
        WrapCard(Tok.Pink, Pose.Senang, "Rekap semester", "Halo, ${name.ifBlank { "kamu" }}!",
            "Ini semester kamu bersama Sinau.", "Ketuk kanan untuk lanjut →"),
        WrapCard(if ((att.pct ?: 0) >= MIN_ATTENDANCE) Tok.Green else Tok.Pink, Pose.Hadir, "Kehadiran",
            att.pct?.let { "$it%" } ?: "–",
            "Hadir ${att.attended} dari ${att.total} sesi.",
            if (best >= 3) "Rekor hadir berturut-turut: $best sesi." else "Semester depan, kejar rekor hadir beruntun!"),
        WrapCard(Tok.Blue, Pose.Baca, "Tugas", "${submitted.size}",
            "tugas dikumpulkan" + if (submitted.isNotEmpty()) ", ${onTime * 100 / submitted.size}% tepat waktu." else ".",
            if (grades.isNotEmpty()) "Rata-rata nilai ${grades.average().toInt()}." else "Nilai belum keluar semua."),
        WrapCard(Tok.Green, Pose.Normal, "Matkul paling rajin", diligent?.first?.nama ?: "–",
            diligent?.let { "Kehadiran ${it.second}%." } ?: "Belum cukup data presensi.",
            busiest?.takeIf { busyCount > 0 }?.let { "Paling banyak tugas: ${it.nama} ($busyCount)." } ?: ""),
        WrapCard(Tok.Blue, Pose.Mikir, "Belajar", "$notes catatan",
            if (answered > 0) "$answered kartu dijawab, ${correct * 100 / answered}% benar." else "Belum latihan kartu. Coba Belajar & kuis!",
            listOfNotNull(
                if (todosDone > 0) "$todosDone to-do beres" else null,
                if (threads > 0) "$threads obrolan dengan Blek" else null,
            ).joinToString(" · ")),
        WrapCard(Tok.Anchor, Pose.Senang, "Sampai jumpa", "Semester depan,",
            "makin ringan lagi.", "Bagikan kartu favoritmu ↓"),
    )
}

/** Rekap semester ala story: ketuk kanan/kiri untuk pindah, bagikan kartu sebagai gambar. */
@Composable
fun WrappedScreen(vm: AppViewModel, nav: Nav) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val d by vm.data.collectAsStateWithLifecycle()
    val notes by vm.notes.collectAsStateWithLifecycle()
    val threads by vm.threads.collectAsStateWithLifecycle()
    val st by Study.state.collectAsStateWithLifecycle()
    val cards = remember(d, notes.size, threads.size, st.answered) {
        buildWrap(d, notes.size, threads.size, st.answered, st.correct, vm.userName)
    }
    var page by remember { mutableStateOf(0) }
    var forward by remember { mutableStateOf(true) }
    val layer = rememberGraphicsLayer()

    Column(Modifier.fillMaxSize().background(Tok.Paper).statusBarsPadding().navigationBarsPadding().padding(16.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            cards.indices.forEach { i ->
                Box(Modifier.weight(1f).height(4.dp).clip(CircleShape).background(if (i <= page) Tok.Ink else Tok.CardMuted))
            }
        }
        Spacer(Modifier.height(12.dp))
        Box(
            Modifier.weight(1f).fillMaxWidth()
                // Kartu digambar ke layer supaya bisa disimpan sebagai gambar untuk dibagikan.
                .drawWithContent {
                    layer.record { this@drawWithContent.drawContent() }
                    drawLayer(layer)
                },
        ) {
            AnimatedContent(
                targetState = page,
                transitionSpec = {
                    val dir = if (forward) 1 else -1
                    (slideInHorizontally(tween(280)) { w -> dir * w / 5 } + fadeIn(tween(220))) togetherWith fadeOut(tween(140))
                },
                label = "rekap",
            ) { p ->
                val c = cards[p]
                val onDark = c.bg == Tok.Anchor
                val ink = if (onDark) Tok.OnAnchor else Tok.Ink
                Column(
                    Modifier.fillMaxSize().clip(RoundedCornerShape(32.dp)).background(c.bg).padding(28.dp),
                ) {
                    Text(c.kicker.uppercase(), style = MaterialTheme.typography.labelLarge, color = if (onDark) Tok.OnAnchorMuted else Tok.Ink2)
                    Spacer(Modifier.height(12.dp))
                    Text(c.big, style = MaterialTheme.typography.displayLarge.copy(fontSize = 48.sp, lineHeight = 52.sp), color = ink)
                    Spacer(Modifier.height(12.dp))
                    Text(c.line1, style = MaterialTheme.typography.headlineSmall, color = ink)
                    if (c.line2.isNotBlank()) {
                        Spacer(Modifier.height(8.dp))
                        Text(c.line2, style = MaterialTheme.typography.bodyLarge, color = if (onDark) Tok.OnAnchorMuted else Tok.Ink2)
                    }
                    Spacer(Modifier.weight(1f))
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text("Sinau", style = MaterialTheme.typography.titleLarge, color = ink, modifier = Modifier.weight(1f))
                        Blek(c.pose, 150.dp, on = c.bg)
                    }
                }
            }
            // Area ketuk kiri/kanan (tanpa efek ripple).
            Row(Modifier.matchParentSize()) {
                Box(
                    Modifier.weight(1f).fillMaxHeight().clickable(remember { MutableInteractionSource() }, null) {
                        if (page > 0) { forward = false; page-- }
                    },
                )
                Box(
                    Modifier.weight(2f).fillMaxHeight().clickable(remember { MutableInteractionSource() }, null) {
                        if (page < cards.lastIndex) { forward = true; page++ }
                    },
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PillButton("Tutup", onClick = nav.pop, icon = Icons.Rounded.Close, container = Tok.Surface, content = Tok.Ink, modifier = Modifier.weight(1f))
            PillButton("Bagikan", icon = Icons.Rounded.Share, primary = true, modifier = Modifier.weight(1f), onClick = {
                scope.launch {
                    runCatching {
                        val bmp = layer.toImageBitmap().asAndroidBitmap()
                        val file = withContext(Dispatchers.IO) {
                            val dir = File(ctx.getExternalFilesDir(null), "share").apply { mkdirs() }
                            File(dir, "sinau_rekap.png").also { f -> f.outputStream().use { bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) } }
                        }
                        val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.files", file)
                        val send = Intent(Intent.ACTION_SEND).setType("image/png").putExtra(Intent.EXTRA_STREAM, uri)
                            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        ctx.startActivity(Intent.createChooser(send, "Bagikan rekap"))
                    }.onFailure { android.widget.Toast.makeText(ctx, "Gagal membuat gambar.", android.widget.Toast.LENGTH_SHORT).show() }
                }
            })
        }
    }
}
```

### `app/src/main/java/id/sinau/SinauApp.kt`
```kotlin
package id.sinau

import id.sinau.data.Planner
import android.app.Application
import android.content.Context
import id.sinau.data.CookieStore
import id.sinau.data.EtholApi
import id.sinau.data.Repository
import id.sinau.data.SinauDb
import id.sinau.system.Alarms
import id.sinau.work.NotifWorker
import id.sinau.work.Notifs
import java.time.ZoneId

val WIB: ZoneId = ZoneId.of("Asia/Jakarta")

class SinauApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        Planner.init(this)
        id.sinau.data.Study.init(this)
        container = AppContainer(this)
        Notifs.createChannels(this)
        Alarms.createChannel(this)
        NotifWorker.schedule(this)
        Alarms.rescheduleAsync(this)
    }
}

class AppContainer(context: Context) {
    val prefs = context.getSharedPreferences("sinau", Context.MODE_PRIVATE)
    val cookies = CookieStore(context)
    val api = EtholApi(context, cookies)
    val repo = Repository(api, SinauDb.get(context).dao(), prefs)
}

val Context.container: AppContainer get() = (applicationContext as SinauApp).container
```
