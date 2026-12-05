# Update Sinau v0.9

Diterapkan otomatis oleh GitHub Actions (apply_update.py), lalu APK baru di-build ke Releases.
Berisi perubahan sejak v0.8 (commit "Terapkan update" terakhir di main).

Revisi:
- Mode gelap: teks & ikon yang tadinya hitam (tak terlihat) sekarang mengikuti tema.
- Animasi tidak berulang: Blek bergerak sekali saat layar dibuka lalu diam; grafik, angka, dan Blek tidak
  beranimasi ulang saat di-scroll. HP jauh lebih ringan.
- Alarm berbunyi & bergetar lewat layanan alarm sendiri (nada alarm di jalur suara alarm + getar), tidak lagi
  bergantung pada suara notifikasi. Opsi "Getar saja" dan "Pasang juga di app Jam HP"; tombol "Jam HP" per alarm.
- Blek lebih besar di kartu (terutama hitung mundur deadline di Beranda).
- Kartu tugas baru: strip urgensi, ikon & warna folder matkul, label sisa waktu, jumlah lampiran.
- Kalender: penanda hari ini (cincin pink) di minggu & bulan.

Chat AI:
- Semua perubahan lewat persetujuan: pasang/batalkan alarm, to-do, ubah jadwal, catatan, blok belajar muncul
  sebagai kartu "Setujui / Tolak" (ada "Setujui semua").
- Sumber jawaban (data yang dibaca AI) dan tugas/materi yang disebut AI bisa diketuk untuk dibuka.
- Saran langkah lanjut di bawah jawaban terakhir.
- Sebut (@) tugas/materi/matkul/to-do, lampirkan gambar (foto pengumuman/papan/soal), input suara.

Update B:
- Jadwal per minggu: perubahan jadwal per tanggal (pindah/libur/kuliah pengganti), dari pengumuman WA lewat AI.
  Berlaku di Beranda, Agenda, alarm, widget, mode senyap, dan kalender. Daftar & hapus di Agenda.
- To-do: manual + otomatis (tugas ETHOL ≤3 hari, presensi hari ini), tenggat & alarm, di Beranda dan Tugas;
  isi dari pengumuman/foto/suara lewat AI.
- Widget 2×2 "Kuliah berikutnya" dengan hitung mundur & Blek.
- Senyap otomatis saat kuliah (getar atau Jangan Ganggu), dengan tombol "Akhiri sekarang".
- Kalender HP: to-do ikut masuk, semua acara punya pengingat (kuliah 10 mnt, ujian/deadline 1 jam).
- Ringkasan mingguan tiap Minggu 19.00.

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
        versionCode = 9
        versionName = "0.9"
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

### `app/src/main/AndroidManifest.xml`
```xml
<?xml version="1.0" encoding="utf-8"?>
<manifest xmlns:android="http://schemas.android.com/apk/res/android">
    <uses-permission android:name="android.permission.INTERNET" />
    <uses-permission android:name="android.permission.POST_NOTIFICATIONS" />
    <uses-permission android:name="android.permission.REQUEST_IGNORE_BATTERY_OPTIMIZATIONS" />
    <uses-permission android:name="android.permission.READ_CALENDAR" />
    <uses-permission android:name="android.permission.WRITE_CALENDAR" />
    <!-- Alarm: tepat waktu (setAlarmClock), layar penuh di layar kunci, dan dijadwalkan ulang setelah HP restart -->
    <uses-permission android:name="android.permission.SCHEDULE_EXACT_ALARM" android:maxSdkVersion="32" />
    <uses-permission android:name="android.permission.USE_EXACT_ALARM" />
    <uses-permission android:name="android.permission.USE_FULL_SCREEN_INTENT" />
    <uses-permission android:name="android.permission.RECEIVE_BOOT_COMPLETED" />
    <uses-permission android:name="android.permission.VIBRATE" />
    <uses-permission android:name="android.permission.FOREGROUND_SERVICE" />
    <uses-permission android:name="android.permission.FOREGROUND_SERVICE_MEDIA_PLAYBACK" />
    <uses-permission android:name="android.permission.ACCESS_NOTIFICATION_POLICY" />
    <uses-permission android:name="com.android.alarm.permission.SET_ALARM" />

    <queries>
        <intent>
            <action android:name="android.speech.RecognitionService" />
        </intent>
        <intent>
            <action android:name="android.speech.action.RECOGNIZE_SPEECH" />
        </intent>
        <intent>
            <action android:name="android.intent.action.SET_ALARM" />
        </intent>
    </queries>

    <application
        android:name=".SinauApp"
        android:label="Sinau"
        android:icon="@mipmap/ic_launcher"
        android:allowBackup="false"
        android:theme="@style/Theme.Sinau">
        <activity
            android:name=".MainActivity"
            android:exported="true"
            android:launchMode="singleTop"
            android:windowSoftInputMode="adjustResize">
            <intent-filter>
                <action android:name="android.intent.action.MAIN" />
                <category android:name="android.intent.category.LAUNCHER" />
            </intent-filter>
        </activity>

        <activity
            android:name=".AlarmActivity"
            android:exported="false"
            android:excludeFromRecents="true"
            android:launchMode="singleTop"
            android:showWhenLocked="true"
            android:turnScreenOn="true"
            android:taskAffinity=""
            android:theme="@style/Theme.Sinau" />

        <receiver android:name=".system.AlarmReceiver" android:exported="false" />
        <receiver android:name=".system.AlarmActionReceiver" android:exported="false" />
        <receiver android:name=".system.AlarmBootReceiver" android:exported="true">
            <intent-filter>
                <action android:name="android.intent.action.BOOT_COMPLETED" />
                <action android:name="android.intent.action.MY_PACKAGE_REPLACED" />
                <action android:name="android.intent.action.TIME_SET" />
                <action android:name="android.intent.action.TIMEZONE_CHANGED" />
                <action android:name="android.app.action.SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED" />
            </intent-filter>
        </receiver>

        <provider
            android:name="androidx.core.content.FileProvider"
            android:authorities="${applicationId}.files"
            android:exported="false"
            android:grantUriPermissions="true">
            <meta-data
                android:name="android.support.FILE_PROVIDER_PATHS"
                android:resource="@xml/file_paths" />
        </provider>

        <receiver
            android:name=".system.SinauWidgetProvider"
            android:exported="false"
            android:label="Sinau">
            <intent-filter>
                <action android:name="android.appwidget.action.APPWIDGET_UPDATE" />
            </intent-filter>
            <meta-data
                android:name="android.appwidget.provider"
                android:resource="@xml/widget_sinau_info" />
        </receiver>

        <service
            android:name=".system.CaptureTileService"
            android:exported="true"
            android:icon="@drawable/ic_tile_note"
            android:label="Catat"
            android:permission="android.permission.BIND_QUICK_SETTINGS_TILE">
            <intent-filter>
                <action android:name="android.service.quicksettings.action.QS_TILE" />
            </intent-filter>
        </service>

        <service
            android:name=".system.PresensiTileService"
            android:exported="true"
            android:icon="@drawable/ic_tile_check"
            android:label="Presensi"
            android:permission="android.permission.BIND_QUICK_SETTINGS_TILE">
            <intent-filter>
                <action android:name="android.service.quicksettings.action.QS_TILE" />
            </intent-filter>
        </service>
        <!-- Membunyikan alarm (suara + getar) sampai dimatikan/ditunda. -->
        <service
            android:name=".system.AlarmRingService"
            android:exported="false"
            android:foregroundServiceType="mediaPlayback" />

        <receiver android:name=".system.QuietReceiver" android:exported="false" />
        <receiver android:name=".system.WeeklyReceiver" android:exported="false" />

        <receiver
            android:name=".system.NextWidgetProvider"
            android:exported="false"
            android:label="Kuliah berikutnya">
            <intent-filter>
                <action android:name="android.appwidget.action.APPWIDGET_UPDATE" />
            </intent-filter>
            <meta-data
                android:name="android.appwidget.provider"
                android:resource="@xml/widget_next_info" />
        </receiver>
    </application>
</manifest>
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

### `app/src/main/java/id/sinau/data/Planner.kt`
```kotlin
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

    // ---- perubahan jadwal ----
    fun addChange(c: ScheduleChange) = update { s -> s.copy(changes = s.changes + c) }
    fun deleteChange(id: String) = update { s -> s.copy(changes = s.changes.filterNot { it.id == id }) }
}
```

### `app/src/main/java/id/sinau/ai/Actions.kt`
```kotlin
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
) {
    companion object {
        const val PENDING = 0
        const val DONE = 1
        const val REJECTED = 2
        const val FAILED = 3
    }
}

/**
 * Sumber/rujukan sebuah jawaban: data yang dibaca AI atau item yang disebut.
 * [kind]: tugas (ref = id tugas), materi (ref = "courseId/id"), matkul (ref = id), jadwal, kehadiran, todo, alarm, catatan, ringkasan, cari.
 */
data class SourceRef(val kind: String, val ref: String?, val label: String)

/** Data tambahan satu pesan chat. Disimpan sebagai JSON di kolom `proposal` (kolom lama, tanpa migrasi database). */
data class ChatExtras(
    val blocks: List<StudyBlock>? = null,
    val actions: List<PendingAction> = emptyList(),
    val sources: List<SourceRef> = emptyList(),
    val suggestions: List<String> = emptyList(),
    val images: List<String> = emptyList(),
) {
    val isEmpty: Boolean
        get() = blocks == null && actions.isEmpty() && sources.isEmpty() && suggestions.isEmpty() && images.isEmpty()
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
                )
            }.orEmpty(),
            sources = (o["sumber"] as? JsonArray)?.mapNotNull { e ->
                val r = e as? JsonObject ?: return@mapNotNull null
                SourceRef(r.s("kind") ?: return@mapNotNull null, r.s("ref"), r.s("label").orEmpty())
            }.orEmpty(),
            suggestions = (o["saran"] as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull }.orEmpty(),
            images = (o["gambar"] as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull }.orEmpty(),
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

### `app/src/main/java/id/sinau/ai/ImageAttach.kt`
```kotlin
package id.sinau.ai

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import java.io.File

/**
 * Lampiran gambar untuk chat: diperkecil (sisi terpanjang ≤ 1280 px), disimpan sebagai JPEG di memori app.
 * File ini juga dipakai sebagai gambar mini di gelembung chat.
 */
object ImageAttach {
    private const val MAX = 1280

    fun dir(ctx: Context) = File(ctx.filesDir, "chat_img").apply { mkdirs() }

    fun save(ctx: Context, uri: Uri): String {
        val bmp = decode(ctx, uri) ?: throw IllegalStateException("Gambar tidak bisa dibuka")
        val f = File(dir(ctx), "img_${System.currentTimeMillis()}.jpg")
        f.outputStream().use { out -> bmp.compress(Bitmap.CompressFormat.JPEG, 82, out) }
        bmp.recycle()
        return f.path
    }

    private fun decode(ctx: Context, uri: Uri): Bitmap? {
        if (Build.VERSION.SDK_INT >= 28) {
            return runCatching {
                // ImageDecoder ikut memutar foto sesuai EXIF.
                ImageDecoder.decodeBitmap(ImageDecoder.createSource(ctx.contentResolver, uri)) { decoder, info, _ ->
                    val w = info.size.width
                    val h = info.size.height
                    val k = minOf(1f, MAX.toFloat() / maxOf(w, h))
                    decoder.setTargetSize((w * k).toInt().coerceAtLeast(1), (h * k).toInt().coerceAtLeast(1))
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                }
            }.getOrNull()
        }
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= MAX) sample *= 2
        val raw = ctx.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
        } ?: return null
        val k = minOf(1f, MAX.toFloat() / maxOf(raw.width, raw.height))
        if (k >= 1f) return raw
        val scaled = Bitmap.createScaledBitmap(raw, (raw.width * k).toInt(), (raw.height * k).toInt(), true)
        if (scaled !== raw) raw.recycle()
        return scaled
    }
}
```

### `app/src/main/java/id/sinau/ai/LlmClient.kt`
```kotlin
package id.sinau.ai

import android.content.Context
import android.util.Base64
import id.sinau.data.CryptoBox
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

enum class AiProvider(val label: String, val baseUrl: String, val keyUrl: String, val defaultModel: String) {
    Gemini("Gemini", "https://generativelanguage.googleapis.com/v1beta/openai/", "https://aistudio.google.com/app/apikey", "gemini-3.8-flash"),
    Groq("Groq", "https://api.groq.com/openai/v1/", "https://console.groq.com/keys", ""),
    OpenRouter("OpenRouter", "https://openrouter.ai/api/v1/", "https://openrouter.ai/keys", ""),
    Lainnya("Lainnya", "", "", ""),
}

data class AiConfig(
    val provider: String = AiProvider.Gemini.name,
    val baseUrl: String = AiProvider.Gemini.baseUrl,
    val model: String = AiProvider.Gemini.defaultModel,
    val apiKey: String = "",
) {
    val ready: Boolean get() = baseUrl.isNotBlank() && model.isNotBlank() && apiKey.isNotBlank()
}

data class ChatMsg(
    val role: String,
    val text: String,
    val proposal: List<StudyBlock>? = null,
    val added: Boolean = false,
    /** id baris di database riwayat chat (0 = belum disimpan). */
    val id: Long = 0,
    /** Aksi yang menunggu persetujuan, sumber, saran lanjutan, gambar terlampir. */
    val extras: ChatExtras = ChatExtras(),
)

class LlmError(message: String) : Exception(message)

/** Konfigurasi AI; API key dienkripsi dengan kunci Android Keystore yang sama dengan cookie ETHOL. */
class AiSettings(context: Context) {
    private val prefs = context.getSharedPreferences("sinau_ai", Context.MODE_PRIVATE)

    fun load(): AiConfig {
        val d = AiConfig()
        val key = prefs.getString("key", null)?.let { enc ->
            runCatching { String(CryptoBox.decrypt(Base64.decode(enc, Base64.NO_WRAP))) }.getOrNull()
        }.orEmpty()
        return AiConfig(
            provider = prefs.getString("provider", null) ?: d.provider,
            baseUrl = prefs.getString("base", null) ?: d.baseUrl,
            model = prefs.getString("model", null) ?: d.model,
            apiKey = key,
        )
    }

    fun save(c: AiConfig) {
        val e = prefs.edit()
            .putString("provider", c.provider)
            .putString("base", c.baseUrl)
            .putString("model", c.model)
        if (c.apiKey.isBlank()) e.remove("key")
        else e.putString("key", Base64.encodeToString(CryptoBox.encrypt(c.apiKey.toByteArray()), Base64.NO_WRAP))
        e.apply()
    }
}

fun contentText(el: JsonElement?): String = when (el) {
    null, is JsonNull -> ""
    is JsonPrimitive -> el.content
    is JsonArray -> el.joinToString("") { part -> ((part as? JsonObject)?.get("text") as? JsonPrimitive)?.content.orEmpty() }
    else -> ""
}

/** Klien chat-completions format OpenAI (dipakai Gemini, Groq, OpenRouter, dll). */
class LlmClient {
    private val http = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .build()
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val jsonType = "application/json".toMediaType()

    private fun request(cfg: AiConfig, path: String): Request.Builder =
        Request.Builder().url(cfg.baseUrl.trim().trimEnd('/') + "/" + path)
            .header("Authorization", "Bearer ${cfg.apiKey.trim()}")
            .header("X-Title", "Sinau")

    suspend fun models(cfg: AiConfig): List<String> = withContext(Dispatchers.IO) {
        http.newCall(request(cfg, "models").get().build()).execute().use { r ->
            val body = r.body?.string().orEmpty()
            if (!r.isSuccessful) throw LlmError(errorText(r.code, body))
            val data = json.parseToJsonElement(body).jsonObject["data"] as? JsonArray ?: JsonArray(emptyList())
            data.mapNotNull { ((it as? JsonObject)?.get("id") as? JsonPrimitive)?.contentOrNull?.removePrefix("models/") }
                .distinct().sorted()
        }
    }

    suspend fun complete(cfg: AiConfig, messages: List<JsonObject>, tools: JsonArray?): JsonObject = withContext(Dispatchers.IO) {
        val payload = buildJsonObject {
            put("model", cfg.model.trim())
            put("messages", JsonArray(messages))
            if (tools != null) {
                put("tools", tools)
                put("tool_choice", "auto")
            }
        }
        http.newCall(request(cfg, "chat/completions").post(payload.toString().toRequestBody(jsonType)).build()).execute().use { r ->
            val body = r.body?.string().orEmpty()
            if (!r.isSuccessful) throw LlmError(errorText(r.code, body))
            val choice = (json.parseToJsonElement(body).jsonObject["choices"] as? JsonArray)?.firstOrNull() as? JsonObject
            choice?.get("message") as? JsonObject ?: throw LlmError("Respons AI kosong.")
        }
    }

    suspend fun ping(cfg: AiConfig): String {
        val msg = complete(cfg, listOf(buildJsonObject { put("role", "user"); put("content", "Balas satu kata saja: OK") }), null)
        return contentText(msg["content"]).ifBlank { "(kosong)" }.take(60)
    }

    private fun errorText(code: Int, body: String): String {
        val detail = runCatching {
            val el = json.parseToJsonElement(body)
            val obj = (if (el is JsonArray) el.firstOrNull() else el) as? JsonObject
            ((obj?.get("error") as? JsonObject)?.get("message") as? JsonPrimitive)?.contentOrNull
        }.getOrNull()
        val head = when (code) {
            400 -> "Permintaan ditolak (400)."
            401, 403 -> "API key ditolak ($code)."
            404 -> "Model atau URL tidak ditemukan (404)."
            429 -> "Batas pemakaian tercapai (429). Tunggu sebentar atau ganti model."
            else -> "Error $code dari penyedia AI."
        }
        return if (detail.isNullOrBlank()) head else "$head ${detail.take(200)}"
    }
}

/** Percakapan dengan tool-calling: AI memanggil alat lokal (jadwal, tugas, dll) sampai bisa menjawab. */
class AiSession(private val client: LlmClient, private val tools: AiTools) {
    private val history = mutableListOf<JsonObject>()

    fun reset() = history.clear()

    /** Riwayat (termasuk tool-call) untuk disimpan ke database. */
    fun snapshot(): JsonArray = JsonArray(history.toList())

    /** Pulihkan konteks percakapan lama supaya AI ingat isi chat sebelumnya. */
    fun restore(saved: JsonArray) {
        history.clear()
        saved.forEach { el -> if (el is JsonObject) history.add(el) }
        trim()
    }

    /**
     * [images] = JPEG base64 (tanpa prefiks). Gambar hanya dikirim pada giliran ini; setelah selesai,
     * riwayat menyimpan teksnya saja supaya percakapan berikutnya tidak membawa data gambar yang besar.
     */
    suspend fun ask(
        cfg: AiConfig,
        system: String,
        text: String,
        images: List<String> = emptyList(),
        onTool: (String) -> Unit,
    ): String {
        val mark = history.size
        fun lighten() {
            if (images.isNotEmpty() && mark < history.size) {
                history[mark] = buildJsonObject { put("role", "user"); put("content", "$text\n[${images.size} gambar dilampirkan]") }
            }
        }
        try {
            history += buildJsonObject {
                put("role", "user")
                if (images.isEmpty()) {
                    put("content", text)
                } else {
                    putJsonArray("content") {
                        addJsonObject { put("type", "text"); put("text", text) }
                        images.forEach { b64 ->
                            addJsonObject {
                                put("type", "image_url")
                                putJsonObject("image_url") { put("url", "data:image/jpeg;base64,$b64") }
                            }
                        }
                    }
                }
            }
            repeat(6) {
                val sys = buildJsonObject { put("role", "system"); put("content", system) }
                val reply = client.complete(cfg, listOf(sys) + history, tools.spec)
                history += reply
                val calls = reply["tool_calls"] as? JsonArray
                if (calls.isNullOrEmpty()) {
                    lighten()
                    trim()
                    return contentText(reply["content"]).ifBlank { "Maaf, aku belum punya jawaban." }
                }
                for (call in calls) {
                    val o = call as? JsonObject ?: continue
                    val fn = o["function"] as? JsonObject
                    val name = (fn?.get("name") as? JsonPrimitive)?.contentOrNull.orEmpty()
                    val args = when (val a = fn?.get("arguments")) {
                        null -> "{}"
                        is JsonPrimitive -> a.contentOrNull.orEmpty()
                        else -> a.toString()
                    }
                    onTool(name)
                    val result = tools.execute(name, args)
                    history += buildJsonObject {
                        put("role", "tool")
                        put("tool_call_id", (o["id"] as? JsonPrimitive)?.contentOrNull.orEmpty())
                        put("content", result)
                    }
                }
            }
            lighten()
            trim()
            return "Permintaannya terlalu panjang untuk diselesaikan sekaligus. Coba lebih spesifik."
        } catch (e: Exception) {
            while (history.size > mark) history.removeAt(history.lastIndex)
            throw e
        }
    }

    /** Pangkas riwayat di batas pesan pengguna supaya pasangan tool-call tidak terpotong. */
    private fun trim() {
        while (history.size > 30) {
            history.removeAt(0)
            while (history.isNotEmpty() && (history[0]["role"] as? JsonPrimitive)?.contentOrNull != "user") history.removeAt(0)
        }
    }
}
```

### `app/src/main/java/id/sinau/system/AlarmRing.kt`
```kotlin
package id.sinau.system

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationManagerCompat

/**
 * Layanan latar depan yang MEMBUNYIKAN alarm: nada alarm diputar berulang di jalur suara alarm
 * (tetap bunyi saat HP mode getar/senyap selama volume alarm tidak 0) dan HP bergetar terus,
 * sampai Matikan/Tunda ditekan atau 10 menit berlalu. Cara yang sama dipakai app Jam.
 * Tidak lagi bergantung pada suara notifikasi yang sering dibisukan sistem/ColorOS.
 */
class AlarmRingService : Service() {
    private var player: MediaPlayer? = null
    private var vibrator: Vibrator? = null
    private var notifId = 0
    private val handler = Handler(Looper.getMainLooper())
    private val timeout = Runnable { stopSelf() }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val i = intent ?: return START_NOT_STICKY
        val key = i.getStringExtra("key") ?: return START_NOT_STICKY
        val title = i.getStringExtra("title").orEmpty()
        val text = i.getStringExtra("text").orEmpty()
        val kind = i.getStringExtra("kind").orEmpty()
        val target = i.getStringExtra("target") ?: "home"

        // Alarm baru saat alarm lain masih berbunyi: ganti notifikasinya.
        if (notifId != 0 && notifId != Alarms.notifId(key)) NotificationManagerCompat.from(this).cancel(notifId)
        notifId = Alarms.notifId(key)
        val n = Alarms.buildRing(this, key, title, text, kind, target, Alarms.RING_CHANNEL)
        if (Build.VERSION.SDK_INT >= 29) startForeground(notifId, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
        else startForeground(notifId, n)

        stopSound()
        if (!Alarms.vibrateOnly(this)) playSound()
        vibrate()
        handler.removeCallbacks(timeout)
        handler.postDelayed(timeout, 10 * 60_000L)
        return START_NOT_STICKY
    }

    private fun playSound() {
        val am = getSystemService(AudioManager::class.java)
        // Volume alarm 0 = alarm tak terdengar sama sekali; naikkan ke batas wajar.
        runCatching {
            val max = am.getStreamMaxVolume(AudioManager.STREAM_ALARM)
            if (am.getStreamVolume(AudioManager.STREAM_ALARM) == 0) {
                am.setStreamVolume(AudioManager.STREAM_ALARM, (max * 0.6f).toInt().coerceAtLeast(1), 0)
            }
            Unit
        }
        val uri = RingtoneManager.getActualDefaultRingtoneUri(this, RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            ?: return
        player = runCatching {
            MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build(),
                )
                setDataSource(this@AlarmRingService, uri)
                isLooping = true
                prepare()
                start()
            }
        }.getOrNull()
    }

    @Suppress("DEPRECATION")
    private fun vibrate() {
        val v = if (Build.VERSION.SDK_INT >= 31) getSystemService(VibratorManager::class.java)?.defaultVibrator
        else getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        vibrator = v
        if (v == null || !v.hasVibrator()) return
        val effect = VibrationEffect.createWaveform(longArrayOf(0, 900, 600, 900, 600), 0)
        runCatching {
            if (Build.VERSION.SDK_INT >= 33) v.vibrate(effect, VibrationAttributes.createForUsage(VibrationAttributes.USAGE_ALARM))
            else v.vibrate(effect, AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build())
        }
    }

    private fun stopSound() {
        runCatching { player?.stop() }
        runCatching { player?.release() }
        player = null
        runCatching { vibrator?.cancel() }
    }

    override fun onDestroy() {
        handler.removeCallbacks(timeout)
        stopSound()
        if (Build.VERSION.SDK_INT >= 24) stopForeground(STOP_FOREGROUND_REMOVE)
        if (notifId != 0) NotificationManagerCompat.from(this).cancel(notifId)
        super.onDestroy()
    }
}
```

### `app/src/main/java/id/sinau/system/Alarms.kt`
```kotlin
package id.sinau.system

import android.Manifest
import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import id.sinau.AlarmActivity
import id.sinau.R
import id.sinau.WIB
import id.sinau.container
import id.sinau.ui.AppData
import id.sinau.ui.classesOn
import id.sinau.ui.dayName
import id.sinau.ui.hm
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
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
import kotlinx.serialization.json.putJsonArray
import java.time.Instant
import java.time.LocalTime
import java.time.ZonedDateTime

/** Alarm buatan sendiri: berulang per hari (days 1=Sen..7=Min) atau sekali pada waktu tertentu (at). */
data class CustomAlarm(
    val id: Long,
    val label: String,
    val hour: Int,
    val minute: Int,
    val days: Set<Int> = emptySet(),
    val at: Long? = null,
    val enabled: Boolean = true,
)

/** Satu alarm yang akan berbunyi. `target` = tujuan saat dibuka ("home", "task:<id>", "exam:<id>"). */
data class PlannedAlarm(val key: String, val at: Long, val title: String, val text: String, val kind: String, val target: String)

/** Pengaturan alarm otomatis dari jadwal ETHOL. Semua lead time dalam menit. */
data class AlarmPrefs(
    val firstClass: Boolean = false,
    val firstLead: Int = 60,
    val eachClass: Boolean = false,
    val eachLead: Int = 10,
    val deadline: Boolean = true,
    val deadlineLead: Int = 180,
    val exam: Boolean = true,
    val examLead: Int = 60,
)

/**
 * Alarm Sinau memakai AlarmManager.setAlarmClock: tepat waktu, tetap jalan saat HP tidur,
 * dan tidak ditunda penghemat baterai seperti WorkManager. Bunyi memakai suara alarm HP,
 * berulang sampai dimatikan/ditunda, plus layar penuh di layar kunci.
 */
object Alarms {
    const val CHANNEL = "alarm_v1"
    private const val ACTION_FIRE = "id.sinau.ALARM_FIRE"
    const val ACTION_SNOOZE = "id.sinau.ALARM_SNOOZE"
    const val ACTION_DISMISS = "id.sinau.ALARM_DISMISS"
    const val SNOOZE_MIN = 5
    private const val HORIZON_DAYS = 7L

    private fun prefs(ctx: Context) = ctx.getSharedPreferences("sinau_alarm", Context.MODE_PRIVATE)

    // ---------- Pengaturan ----------

    fun load(ctx: Context): AlarmPrefs {
        val p = prefs(ctx)
        val d = AlarmPrefs()
        return AlarmPrefs(
            firstClass = p.getBoolean("first", d.firstClass), firstLead = p.getInt("firstLead", d.firstLead),
            eachClass = p.getBoolean("each", d.eachClass), eachLead = p.getInt("eachLead", d.eachLead),
            deadline = p.getBoolean("deadline", d.deadline), deadlineLead = p.getInt("deadlineLead", d.deadlineLead),
            exam = p.getBoolean("exam", d.exam), examLead = p.getInt("examLead", d.examLead),
        )
    }

    fun save(ctx: Context, a: AlarmPrefs) {
        prefs(ctx).edit()
            .putBoolean("first", a.firstClass).putInt("firstLead", a.firstLead)
            .putBoolean("each", a.eachClass).putInt("eachLead", a.eachLead)
            .putBoolean("deadline", a.deadline).putInt("deadlineLead", a.deadlineLead)
            .putBoolean("exam", a.exam).putInt("examLead", a.examLead)
            .apply()
    }

    fun customList(ctx: Context): List<CustomAlarm> {
        val raw = prefs(ctx).getString("custom", "[]").orEmpty()
        val arr = runCatching { Json.parseToJsonElement(raw) as? JsonArray }.getOrNull() ?: return emptyList()
        return arr.mapNotNull { el ->
            val o = el as? JsonObject ?: return@mapNotNull null
            CustomAlarm(
                id = o.long("id") ?: return@mapNotNull null,
                label = o.str("label").orEmpty(),
                hour = o.int("hour") ?: 6,
                minute = o.int("minute") ?: 0,
                days = (o["days"] as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.intOrNull }?.toSet().orEmpty(),
                at = o.long("at"),
                enabled = (o["enabled"] as? JsonPrimitive)?.booleanOrNull ?: true,
            )
        }
    }

    fun saveCustom(ctx: Context, list: List<CustomAlarm>) {
        val arr = buildJsonArray {
            list.forEach { c ->
                addJsonObject {
                    put("id", c.id)
                    put("label", c.label)
                    put("hour", c.hour)
                    put("minute", c.minute)
                    putJsonArray("days") { c.days.sorted().forEach { add(JsonPrimitive(it)) } }
                    c.at?.let { put("at", it) }
                    put("enabled", c.enabled)
                }
            }
        }
        prefs(ctx).edit().putString("custom", arr.toString()).apply()
    }

    fun skipped(ctx: Context): Set<String> = prefs(ctx).getStringSet("skip", emptySet()).orEmpty()

    fun toggleSkip(ctx: Context, key: String) {
        val s = skipped(ctx).toMutableSet()
        if (!s.add(key)) s.remove(key)
        if (s.size > 200) s.clear()
        prefs(ctx).edit().putStringSet("skip", s).apply()
    }

    // ---------- Perencanaan ----------

    fun plan(ctx: Context, d: AppData, now: ZonedDateTime = ZonedDateTime.now(WIB)): List<PlannedAlarm> {
        val a = load(ctx)
        val nowMs = now.toInstant().toEpochMilli()
        val until = now.plusDays(HORIZON_DAYS + 1).toInstant().toEpochMilli()
        val out = mutableListOf<PlannedAlarm>()
        val today = now.toLocalDate()
        for (i in 0..HORIZON_DAYS) {
            val date = today.plusDays(i)
            val classes = classesOn(date, d.slots, d.byId)
            if (a.firstClass && classes.isNotEmpty()) {
                val c = classes.first()
                out += PlannedAlarm(
                    "pertama-$date", c.start.minusMinutes(a.firstLead.toLong()).toInstant().toEpochMilli(),
                    "Kuliah pertama ${c.start.format(hm)}",
                    listOfNotNull(c.course.nama, c.slot.room).joinToString(" · "),
                    "kuliah", "home",
                )
            }
            if (a.eachClass) classes.forEach { c ->
                out += PlannedAlarm(
                    "kuliah-${c.course.id}-$date-${c.start.format(hm)}",
                    c.start.minusMinutes(a.eachLead.toLong()).toInstant().toEpochMilli(),
                    "${c.course.nama} ${a.eachLead} menit lagi",
                    listOfNotNull("Mulai ${c.start.format(hm)}", c.slot.room).joinToString(" · "),
                    "kuliah", "home",
                )
            }
        }
        if (a.deadline) d.tasks.forEach { t ->
            val dl = t.deadline ?: return@forEach
            if (t.submittedAt != null || t.grade != null) return@forEach
            out += PlannedAlarm(
                "deadline-${t.id}-${a.deadlineLead}", dl - a.deadlineLead * 60_000L,
                "Deadline: ${t.title}",
                listOfNotNull(d.byId[t.courseId]?.nama, "batas ${at(dl).format(hm)}").joinToString(" · "),
                "deadline", "task:${t.id}",
            )
        }
        if (a.exam) d.exams.forEach { e ->
            val st = e.start ?: return@forEach
            out += PlannedAlarm(
                "ujian-${e.id}-${a.examLead}", st - a.examLead * 60_000L,
                (if (e.jenis == 2) "UAS " else "UTS ") + (d.byId[e.courseId]?.nama ?: ""),
                listOfNotNull("Mulai ${at(st).format(hm)}", e.room).joinToString(" · "),
                "ujian", "exam:${e.id}",
            )
        }
        customList(ctx).filter { it.enabled }.forEach { c -> out += customOccurrences(c, now) }
        // To-do yang diminta pakai alarm: berbunyi saat tenggatnya (dikurangi jeda deadline).
        id.sinau.data.Planner.state.value.todos.filter { it.alarm && !it.done }.forEach { t ->
            val due = t.due ?: return@forEach
            out += PlannedAlarm(
                "todo-${t.id}", due - a.deadlineLead * 60_000L, "To-do: ${t.title}",
                listOfNotNull(t.courseId?.let { d.byId[it]?.nama }, "tenggat ${at(due).format(hm)}").joinToString(" · "),
                "deadline", "tugas",
            )
        }
        val skip = skipped(ctx)
        return out.filter { it.at in (nowMs + 5_000)..until && it.key !in skip }
            .distinctBy { it.key }.sortedBy { it.at }.take(48)
    }

    private fun customOccurrences(c: CustomAlarm, now: ZonedDateTime): List<PlannedAlarm> {
        val label = c.label.ifBlank { "Alarm" }
        c.at?.let { ms -> return listOf(PlannedAlarm("custom-${c.id}", ms, label, "Alarm sekali", "custom", "alarms")) }
        val time = LocalTime.of(c.hour.coerceIn(0, 23), c.minute.coerceIn(0, 59))
        return (0..HORIZON_DAYS).mapNotNull { i ->
            val date = now.toLocalDate().plusDays(i)
            if (c.days.isNotEmpty() && date.dayOfWeek.value !in c.days) return@mapNotNull null
            val t = date.atTime(time).atZone(WIB)
            if (!t.isAfter(now)) return@mapNotNull null
            PlannedAlarm("custom-${c.id}-$date", t.toInstant().toEpochMilli(), label,
                if (c.days.isEmpty()) "Alarm sekali" else "Alarm rutin", "custom", "alarms")
        }.let { if (c.days.isEmpty()) it.take(1) else it }
    }

    private fun at(ms: Long) = Instant.ofEpochMilli(ms).atZone(WIB)

    // ---------- Penjadwalan ----------

    fun canExact(ctx: Context): Boolean =
        Build.VERSION.SDK_INT < 31 || ctx.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()

    fun canFullScreen(ctx: Context): Boolean =
        Build.VERSION.SDK_INT < 34 || ctx.getSystemService(NotificationManager::class.java).canUseFullScreenIntent()

    fun exactSettingsIntent(ctx: Context): Intent =
        if (Build.VERSION.SDK_INT >= 31) Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:${ctx.packageName}"))
        else Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${ctx.packageName}"))

    fun fullScreenSettingsIntent(ctx: Context): Intent =
        if (Build.VERSION.SDK_INT >= 34) Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, Uri.parse("package:${ctx.packageName}"))
        else Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${ctx.packageName}"))

    private fun fireIntent(ctx: Context, a: PlannedAlarm): Intent =
        Intent(ctx, AlarmReceiver::class.java)
            .setAction(ACTION_FIRE)
            .setData(Uri.parse("sinau-alarm://${Uri.encode(a.key)}"))
            .putExtra("key", a.key).putExtra("title", a.title).putExtra("text", a.text)
            .putExtra("kind", a.kind).putExtra("target", a.target).putExtra("at", a.at)

    private fun cancelKey(ctx: Context, key: String) {
        val i = Intent(ctx, AlarmReceiver::class.java).setAction(ACTION_FIRE).setData(Uri.parse("sinau-alarm://${Uri.encode(key)}"))
        PendingIntent.getBroadcast(ctx, 0, i, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_NO_CREATE)?.let {
            ctx.getSystemService(AlarmManager::class.java).cancel(it)
            it.cancel()
        }
    }

    private fun schedule(ctx: Context, a: PlannedAlarm) {
        val am = ctx.getSystemService(AlarmManager::class.java)
        val pi = PendingIntent.getBroadcast(ctx, 0, fireIntent(ctx, a), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        try {
            if (canExact(ctx)) am.setAlarmClock(AlarmManager.AlarmClockInfo(a.at, Launch.pending(ctx, "alarms", 9_001)), pi)
            else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, a.at, pi)
        } catch (e: SecurityException) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, a.at, pi)
        }
    }

    /** Hitung ulang semua alarm 7 hari ke depan; alarm lama yang tidak relevan dibatalkan. */
    @Synchronized
    fun apply(ctx: Context, list: List<PlannedAlarm>) {
        val p = prefs(ctx)
        val old = p.getStringSet("scheduled", emptySet()).orEmpty()
        val keys = list.map { it.key }.toSet()
        (old - keys).forEach { cancelKey(ctx, it) }
        list.forEach { schedule(ctx, it) }
        p.edit().putStringSet("scheduled", keys).apply()
    }

    suspend fun reschedule(ctx: Context) {
        val d = ctx.container.repo.snapshot()
        apply(ctx, plan(ctx, d))
        runCatching { QuietMode.reschedule(ctx, d) }
        runCatching { Weekly.schedule(ctx) }
        runCatching { NextWidget.refresh(ctx) }
    }

    fun rescheduleAsync(ctx: Context) {
        val app = ctx.applicationContext
        CoroutineScope(Dispatchers.IO).launch { runCatching { reschedule(app) } }
    }

    /** Tunda: alarm sekali beberapa menit lagi (tidak ikut dibatalkan saat jadwal dihitung ulang). */
    fun snooze(ctx: Context, title: String, text: String, kind: String, target: String, minutes: Int = SNOOZE_MIN) {
        val at = System.currentTimeMillis() + minutes * 60_000L
        schedule(ctx, PlannedAlarm("tunda-$at", at, title, text, kind, target))
    }

    /** Alarm uji 10 detik lagi, untuk memastikan izin & suara di HP ini. */
    fun test(ctx: Context) {
        val at = System.currentTimeMillis() + 10_000L
        schedule(ctx, PlannedAlarm("tes-$at", at, "Tes alarm Sinau", "Kalau ini bunyi, alarm sudah siap.", "custom", "alarms"))
    }

    // ---------- Bunyi ----------

    /** Kanal notifikasi alarm SENYAP: suara & getar diputar sendiri oleh [AlarmRingService]. */
    const val RING_CHANNEL = "alarm_ring_v2"

    fun createChannel(ctx: Context) {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(RING_CHANNEL) == null) {
            nm.createNotificationChannel(
                NotificationChannel(RING_CHANNEL, "Alarm berbunyi", NotificationManager.IMPORTANCE_HIGH).apply {
                    description = "Layar alarm yang sedang berbunyi (suara & getar diatur di Sinau → Alarm)"
                    setSound(null, null)
                    enableVibration(false)
                    lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                },
            )
        }
        if (nm.getNotificationChannel(CHANNEL) != null) return
        val sound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
        val ch = NotificationChannel(CHANNEL, "Alarm (cadangan)", NotificationManager.IMPORTANCE_HIGH).apply {
            description = "Dipakai bila layanan alarm tidak bisa dimulai"
            setSound(
                sound,
                AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build(),
            )
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 900, 500, 900, 500, 900)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }
        nm.createNotificationChannel(ch)
    }

    fun notifId(key: String) = 700_000 + (key.hashCode() and 0xFFFFF)

    // ---------- Pilihan bunyi ----------

    fun vibrateOnly(ctx: Context) = prefs(ctx).getBoolean("getar", false)
    fun setVibrateOnly(ctx: Context, v: Boolean) = prefs(ctx).edit().putBoolean("getar", v).apply()
    fun useClockApp(ctx: Context) = prefs(ctx).getBoolean("jamhp", false)
    fun setUseClockApp(ctx: Context, v: Boolean) = prefs(ctx).edit().putBoolean("jamhp", v).apply()

    /** Volume alarm HP (0 = alarm tidak akan terdengar). */
    fun alarmVolume(ctx: Context): Int =
        runCatching { ctx.getSystemService(android.media.AudioManager::class.java).getStreamVolume(android.media.AudioManager.STREAM_ALARM) }.getOrDefault(1)

    /**
     * Pasang alarm yang sama di app Jam bawaan HP (cadangan kalau HP mematikan Sinau di latar).
     * Sekali: hanya untuk waktu ≤ 24 jam lagi (app Jam memasang jam itu pada kemunculan berikutnya).
     * Rutin: [days] = 1 (Senin) .. 7 (Minggu).
     */
    fun setInClockApp(ctx: Context, label: String, hour: Int, minute: Int, days: Set<Int> = emptySet()): Boolean {
        val i = Intent(android.provider.AlarmClock.ACTION_SET_ALARM)
            .putExtra(android.provider.AlarmClock.EXTRA_HOUR, hour)
            .putExtra(android.provider.AlarmClock.EXTRA_MINUTES, minute)
            .putExtra(android.provider.AlarmClock.EXTRA_MESSAGE, label.ifBlank { "Sinau" }.take(60))
            .putExtra(android.provider.AlarmClock.EXTRA_VIBRATE, true)
            .putExtra(android.provider.AlarmClock.EXTRA_SKIP_UI, true)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (days.isNotEmpty()) {
            // java.util.Calendar: Minggu = 1, Senin = 2, ...
            val cal = ArrayList(days.map { d -> if (d == 7) java.util.Calendar.SUNDAY else d + 1 })
            i.putExtra(android.provider.AlarmClock.EXTRA_DAYS, cal)
        }
        return runCatching { ctx.startActivity(i) }.isSuccess
    }

    fun buildRing(ctx: Context, key: String, title: String, text: String, kind: String, target: String, channel: String): Notification {
        val id = notifId(key)
        fun extras(i: Intent) = i.putExtra("key", key).putExtra("title", title).putExtra("text", text)
            .putExtra("kind", kind).putExtra("target", target).putExtra("notifId", id)
        val full = PendingIntent.getActivity(
            ctx, id, extras(Intent(ctx, AlarmActivity::class.java)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_USER_ACTION),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val snooze = PendingIntent.getBroadcast(
            ctx, id + 1, extras(Intent(ctx, AlarmActionReceiver::class.java).setAction(ACTION_SNOOZE)),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val dismiss = PendingIntent.getBroadcast(
            ctx, id + 2, extras(Intent(ctx, AlarmActionReceiver::class.java).setAction(ACTION_DISMISS)),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        return NotificationCompat.Builder(ctx, channel)
            .setSmallIcon(R.drawable.ic_stat_blek)
            .setContentTitle(title)
            .setContentText(text)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setFullScreenIntent(full, true)
            .setContentIntent(full)
            .addAction(0, "Tunda $SNOOZE_MIN mnt", snooze)
            .addAction(0, "Matikan", dismiss)
            .setTimeoutAfter(10 * 60_000L)
            .build()
    }

    /** Bunyikan alarm lewat [AlarmRingService]; kalau sistem menolak, pakai notifikasi bersuara sebagai cadangan. */
    @SuppressLint("MissingPermission")
    fun ring(ctx: Context, key: String, title: String, text: String, kind: String, target: String) {
        createChannel(ctx)
        val svc = Intent(ctx, AlarmRingService::class.java)
            .putExtra("key", key).putExtra("title", title).putExtra("text", text)
            .putExtra("kind", kind).putExtra("target", target)
        val started = runCatching { ContextCompat.startForegroundService(ctx, svc) }.isSuccess
        if (started) return
        val n = buildRing(ctx, key, title, text, kind, target, CHANNEL)
        // Bunyi diulang terus sampai notifikasi ditutup (seperti alarm jam).
        n.flags = n.flags or Notification.FLAG_INSISTENT
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        NotificationManagerCompat.from(ctx).notify(notifId(key), n)
    }

    fun stop(ctx: Context, notifId: Int) {
        runCatching { ctx.stopService(Intent(ctx, AlarmRingService::class.java)) }
        NotificationManagerCompat.from(ctx).cancel(notifId)
    }

    fun describe(a: PlannedAlarm, now: ZonedDateTime): String {
        val t = at(a.at)
        val day = when (t.toLocalDate()) {
            now.toLocalDate() -> "Hari ini"
            now.toLocalDate().plusDays(1) -> "Besok"
            else -> dayName(t.toLocalDate())
        }
        return "$day ${t.format(hm)}"
    }

    private fun JsonObject.str(k: String) = (this[k] as? JsonPrimitive)?.contentOrNull
    private fun JsonObject.int(k: String) = (this[k] as? JsonPrimitive)?.intOrNull
    private fun JsonObject.long(k: String) = (this[k] as? JsonPrimitive)?.longOrNull
}

/** Dipicu AlarmManager saat waktunya tiba. */
class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val key = intent.getStringExtra("key") ?: return
        Alarms.ring(
            context, key,
            intent.getStringExtra("title").orEmpty(), intent.getStringExtra("text").orEmpty(),
            intent.getStringExtra("kind").orEmpty(), intent.getStringExtra("target") ?: "home",
        )
        Alarms.rescheduleAsync(context)
    }
}

/** Tombol "Tunda" dan "Matikan" di notifikasi alarm. */
class AlarmActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        Alarms.stop(context, intent.getIntExtra("notifId", 0))
        if (intent.action == Alarms.ACTION_SNOOZE) {
            Alarms.snooze(
                context, intent.getStringExtra("title").orEmpty(), intent.getStringExtra("text").orEmpty(),
                intent.getStringExtra("kind").orEmpty(), intent.getStringExtra("target") ?: "home",
            )
        }
    }
}

/** Alarm hilang saat HP restart/app diperbarui/jam diubah: jadwalkan ulang. */
class AlarmBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                Alarms.reschedule(context.applicationContext)
            } catch (e: Exception) {
                // dicoba lagi saat app dibuka atau worker berikutnya
            } finally {
                pending.finish()
            }
        }
    }
}
```

### `app/src/main/java/id/sinau/system/CalendarSync.kt`
```kotlin
package id.sinau.system

import android.Manifest
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.BaseColumns
import android.provider.CalendarContract
import android.provider.CalendarContract.Calendars
import android.provider.CalendarContract.Events
import android.provider.CalendarContract.Reminders
import androidx.core.content.ContextCompat
import id.sinau.data.Planner
import id.sinau.WIB
import id.sinau.ai.StudyBlock
import id.sinau.ui.AppData
import id.sinau.ui.classesOn
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.ZonedDateTime

/**
 * Kalender lokal "Sinau" di HP. Acara otomatis (kuliah, ujian, deadline) diganti total tiap sinkron;
 * blok belajar dari AI ditandai berbeda supaya tidak ikut terhapus.
 */
object CalendarSync {
    private const val ACCOUNT = "Sinau"
    private const val AUTO = "[sinau:auto]"
    private const val STUDY = "[sinau:belajar]"
    private const val TZ = "Asia/Jakarta"

    private fun prefs(ctx: Context) = ctx.getSharedPreferences("sinau_calendar", Context.MODE_PRIVATE)

    fun isEnabled(ctx: Context) = prefs(ctx).getBoolean("on", false)
    fun setEnabled(ctx: Context, on: Boolean) = prefs(ctx).edit().putBoolean("on", on).apply()
    fun due(ctx: Context) = System.currentTimeMillis() - prefs(ctx).getLong("last", 0L) > 20 * 3_600_000L

    fun hasPermission(ctx: Context) = listOf(Manifest.permission.READ_CALENDAR, Manifest.permission.WRITE_CALENDAR)
        .all { ContextCompat.checkSelfPermission(ctx, it) == PackageManager.PERMISSION_GRANTED }

    private fun asSyncAdapter(uri: Uri): Uri = uri.buildUpon()
        .appendQueryParameter(CalendarContract.CALLER_IS_SYNCADAPTER, "true")
        .appendQueryParameter(Calendars.ACCOUNT_NAME, ACCOUNT)
        .appendQueryParameter(Calendars.ACCOUNT_TYPE, CalendarContract.ACCOUNT_TYPE_LOCAL)
        .build()

    private fun calendarId(ctx: Context, create: Boolean): Long? {
        val cr = ctx.contentResolver
        cr.query(
            Calendars.CONTENT_URI, arrayOf(BaseColumns._ID),
            "${Calendars.ACCOUNT_NAME}=? AND ${Calendars.ACCOUNT_TYPE}=?",
            arrayOf(ACCOUNT, CalendarContract.ACCOUNT_TYPE_LOCAL), null,
        )?.use { c -> if (c.moveToFirst()) return c.getLong(0) }
        if (!create) return null
        val v = ContentValues().apply {
            put(Calendars.ACCOUNT_NAME, ACCOUNT)
            put(Calendars.ACCOUNT_TYPE, CalendarContract.ACCOUNT_TYPE_LOCAL)
            put(Calendars.NAME, "sinau")
            put(Calendars.CALENDAR_DISPLAY_NAME, "Sinau")
            put(Calendars.CALENDAR_COLOR, 0xFF9CCFFF.toInt())
            put(Calendars.CALENDAR_ACCESS_LEVEL, Calendars.CAL_ACCESS_OWNER)
            put(Calendars.OWNER_ACCOUNT, ACCOUNT)
            put(Calendars.VISIBLE, 1)
            put(Calendars.SYNC_EVENTS, 1)
            put(Calendars.CALENDAR_TIME_ZONE, TZ)
        }
        return cr.insert(asSyncAdapter(Calendars.CONTENT_URI), v)?.lastPathSegment?.toLongOrNull()
    }

    private fun event(cal: Long, title: String, start: Long, end: Long, location: String?, desc: String) =
        ContentValues().apply {
            put(Events.CALENDAR_ID, cal)
            put(Events.TITLE, title)
            put(Events.DTSTART, start)
            put(Events.DTEND, end)
            put(Events.EVENT_TIMEZONE, TZ)
            put(Events.DESCRIPTION, desc)
            if (location != null) put(Events.EVENT_LOCATION, location)
        }

    /** Ganti semua acara otomatis: kuliah 4 minggu ke depan, ujian, dan deadline yang belum dikumpulkan. */
    suspend fun sync(ctx: Context, d: AppData): Int = withContext(Dispatchers.IO) {
        if (!hasPermission(ctx)) throw IllegalStateException("Izin kalender belum diberikan")
        val cal = calendarId(ctx, create = true) ?: throw IllegalStateException("Kalender Sinau tidak bisa dibuat")
        val cr = ctx.contentResolver
        cr.delete(
            asSyncAdapter(Events.CONTENT_URI),
            "${Events.CALENDAR_ID}=? AND ${Events.DESCRIPTION} LIKE ?",
            arrayOf(cal.toString(), "%$AUTO%"),
        )
        val now = ZonedDateTime.now(WIB)
        val nowMs = now.toInstant().toEpochMilli()
        // (acara, pengingat menit sebelum mulai) — pengingat memakai notifikasi + getar app Kalender HP.
        val rows = mutableListOf<Pair<ContentValues, Int>>()
        for (i in 0L until 28L) {
            classesOn(now.toLocalDate().plusDays(i), d.slots, d.byId).forEach { c ->
                val changed = c.change?.let { ch -> " (jadwal diubah" + (ch.note?.let { n -> ": $n" } ?: "") + ")" }.orEmpty()
                rows += event(
                    cal, c.course.nama + changed, c.start.toInstant().toEpochMilli(), c.end.toInstant().toEpochMilli(),
                    c.slot.room, "Kuliah · ${c.course.dosen}\n$AUTO",
                ) to 10
            }
        }
        d.exams.forEach { e ->
            val s = e.start ?: return@forEach
            if (s <= nowMs) return@forEach
            val name = d.byId[e.courseId]?.nama ?: "Ujian"
            rows += event(cal, (if (e.jenis == 2) "UAS " else "UTS ") + name, s, e.end ?: (s + 100 * 60_000L), e.room, "Ujian\n$AUTO") to 60
        }
        d.tasks.forEach { t ->
            val dl = t.deadline ?: return@forEach
            if (t.submittedAt != null || dl <= nowMs) return@forEach
            rows += event(cal, "Deadline: ${t.title}", dl - 30 * 60_000L, dl, null, "${d.byId[t.courseId]?.nama.orEmpty()}\n$AUTO") to 60
        }
        Planner.state.value.todos.forEach { t ->
            val due = t.due ?: return@forEach
            if (t.done || due <= nowMs) return@forEach
            rows += event(cal, "To-do: ${t.title}", due - 30 * 60_000L, due, null, "${t.note.orEmpty()}\n$AUTO") to 30
        }
        var n = 0
        rows.forEach { (values, minutes) ->
            values.put(Events.HAS_ALARM, 1)
            val uri = runCatching { cr.insert(asSyncAdapter(Events.CONTENT_URI), values) }.getOrNull() ?: return@forEach
            n++
            val id = uri.lastPathSegment?.toLongOrNull() ?: return@forEach
            runCatching {
                cr.insert(
                    CalendarContract.Reminders.CONTENT_URI,
                    ContentValues().apply {
                        put(CalendarContract.Reminders.EVENT_ID, id)
                        put(CalendarContract.Reminders.MINUTES, minutes)
                        put(CalendarContract.Reminders.METHOD, CalendarContract.Reminders.METHOD_ALERT)
                    },
                )
            }
        }
        prefs(ctx).edit().putLong("last", System.currentTimeMillis()).apply()
        n
    }

    /** Hapus kalender Sinau beserta semua acaranya (dipakai saat sinkron dimatikan). */
    suspend fun clear(ctx: Context): Unit = withContext(Dispatchers.IO) {
        if (!hasPermission(ctx)) return@withContext
        val id = calendarId(ctx, create = false) ?: return@withContext
        ctx.contentResolver.delete(asSyncAdapter(Calendars.CONTENT_URI), "${BaseColumns._ID}=?", arrayOf(id.toString()))
        Unit
    }

    /** Blok belajar usulan AI yang sudah dikonfirmasi pengguna; diberi pengingat 10 menit sebelumnya. */
    suspend fun addStudyBlocks(ctx: Context, blocks: List<StudyBlock>): Int = withContext(Dispatchers.IO) {
        if (!isEnabled(ctx) || !hasPermission(ctx)) return@withContext 0
        val cal = calendarId(ctx, create = true) ?: return@withContext 0
        val cr = ctx.contentResolver
        var n = 0
        blocks.forEach { b ->
            val values = event(cal, b.title, b.start, b.end, null, "Blok belajar dari Asisten Sinau\n$STUDY")
                .apply { put(Events.HAS_ALARM, 1) }
            val id = cr.insert(asSyncAdapter(Events.CONTENT_URI), values)?.lastPathSegment?.toLongOrNull() ?: return@forEach
            cr.insert(Reminders.CONTENT_URI, ContentValues().apply {
                put(Reminders.EVENT_ID, id)
                put(Reminders.MINUTES, 10)
                put(Reminders.METHOD, Reminders.METHOD_ALERT)
            })
            n++
        }
        n
    }
}
```

### `app/src/main/java/id/sinau/system/Daily.kt`
```kotlin
package id.sinau.system

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.provider.Settings
import android.widget.RemoteViews
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import id.sinau.R
import id.sinau.WIB
import id.sinau.container
import id.sinau.data.Planner
import id.sinau.ui.AppData
import id.sinau.ui.allowanceOf
import id.sinau.ui.attendanceOf
import id.sinau.ui.classesOn
import id.sinau.ui.dayName
import id.sinau.ui.hm
import id.sinau.ui.nextClass
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.ZonedDateTime
import java.time.temporal.TemporalAdjusters

private fun exactOrNot(ctx: Context, at: Long, pi: PendingIntent) {
    val am = ctx.getSystemService(AlarmManager::class.java)
    runCatching {
        if (Alarms.canExact(ctx)) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
    }.onFailure { am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi) }
}

// =====================================================================
// Mode senyap otomatis saat kuliah
// =====================================================================

/**
 * Saat kuliah mulai HP dibuat getar (atau Jangan Ganggu bila diizinkan), saat selesai dikembalikan
 * ke mode sebelumnya. Selama aktif ada notifikasi dengan tombol "Akhiri sekarang", jadi HP tidak
 * pernah terjebak senyap. Mengikuti jadwal yang sudah diubah per minggu.
 */
object QuietMode {
    private const val CHANNEL = "senyap_v1"
    private const val NOTIF = 880_001
    const val ACTION_START = "id.sinau.SENYAP_MULAI"
    const val ACTION_END = "id.sinau.SENYAP_SELESAI"
    const val ACTION_STOP = "id.sinau.SENYAP_AKHIRI"

    private fun prefs(ctx: Context) = ctx.getSharedPreferences("sinau_senyap", Context.MODE_PRIVATE)
    fun isOn(ctx: Context) = prefs(ctx).getBoolean("on", false)
    fun setOn(ctx: Context, v: Boolean) {
        prefs(ctx).edit().putBoolean("on", v).apply()
        if (!v) end(ctx)
    }
    /** true = Jangan Ganggu (butuh izin), false = getar saja. */
    fun useDnd(ctx: Context) = prefs(ctx).getBoolean("dnd", false)
    fun setUseDnd(ctx: Context, v: Boolean) = prefs(ctx).edit().putBoolean("dnd", v).apply()
    fun hasDndAccess(ctx: Context) = ctx.getSystemService(NotificationManager::class.java).isNotificationPolicyAccessGranted
    fun dndSettings(): Intent = Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)

    private fun pi(ctx: Context, action: String, key: String, extra: Long = 0L, name: String = ""): PendingIntent =
        PendingIntent.getBroadcast(
            ctx, 0,
            Intent(ctx, QuietReceiver::class.java).setAction(action).setData(Uri.parse("sinau-senyap://$key"))
                .putExtra("until", extra).putExtra("name", name),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

    /** Jadwalkan mulai/selesai untuk kuliah 2 hari ke depan (dipanggil tiap jadwal/alarm dihitung ulang). */
    fun reschedule(ctx: Context, d: AppData) {
        val am = ctx.getSystemService(AlarmManager::class.java)
        val p = prefs(ctx)
        p.getStringSet("keys", emptySet()).orEmpty().forEach { k ->
            listOf(ACTION_START, ACTION_END).forEach { a ->
                PendingIntent.getBroadcast(
                    ctx, 0, Intent(ctx, QuietReceiver::class.java).setAction(a).setData(Uri.parse("sinau-senyap://$k")),
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_NO_CREATE,
                )?.let { am.cancel(it); it.cancel() }
            }
        }
        if (!isOn(ctx)) {
            p.edit().putStringSet("keys", emptySet()).apply()
            return
        }
        val now = ZonedDateTime.now(WIB)
        val nowMs = now.toInstant().toEpochMilli()
        // Kuliah berurutan (jeda ≤ 20 menit) digabung jadi satu blok senyap.
        val blocks = mutableListOf<Triple<Long, Long, String>>()
        (0L..1L).flatMap { classesOn(now.toLocalDate().plusDays(it), d.slots, d.byId) }.sortedBy { it.start }.forEach { c ->
            val s = c.start.toInstant().toEpochMilli()
            val e = c.end.toInstant().toEpochMilli()
            val last = blocks.lastOrNull()
            if (last != null && s - last.second <= 20 * 60_000L) blocks[blocks.lastIndex] = Triple(last.first, maxOf(last.second, e), last.third)
            else blocks += Triple(s, e, c.course.nama)
        }
        val keys = mutableSetOf<String>()
        blocks.filter { it.second > nowMs }.forEach { (s, e, name) ->
            val key = "b$s"
            keys += key
            if (s > nowMs) exactOrNot(ctx, s, pi(ctx, ACTION_START, key, e, name))
            else if (!isActive(ctx)) start(ctx, e, name)
            exactOrNot(ctx, e, pi(ctx, ACTION_END, key))
        }
        p.edit().putStringSet("keys", keys).apply()
    }

    private fun isActive(ctx: Context) = prefs(ctx).getBoolean("active", false)

    fun start(ctx: Context, until: Long, name: String) {
        if (!isOn(ctx) || isActive(ctx)) return
        val am = ctx.getSystemService(AudioManager::class.java)
        val nm = ctx.getSystemService(NotificationManager::class.java)
        val prevRinger = am.ringerMode
        val prevFilter = nm.currentInterruptionFilter
        val dnd = useDnd(ctx) && hasDndAccess(ctx)
        val ok = runCatching {
            if (dnd) {
                nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_PRIORITY)
            } else if (am.ringerMode == AudioManager.RINGER_MODE_NORMAL) {
                am.ringerMode = AudioManager.RINGER_MODE_VIBRATE
            }
            Unit
        }.isSuccess
        if (!ok) return
        prefs(ctx).edit().putBoolean("active", true).putInt("prevRinger", prevRinger).putInt("prevFilter", prevFilter)
            .putBoolean("usedDnd", dnd).apply()
        createChannel(ctx)
        val stop = PendingIntent.getBroadcast(
            ctx, 1, Intent(ctx, QuietReceiver::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val endText = java.time.Instant.ofEpochMilli(until).atZone(WIB).format(hm)
        val n = NotificationCompat.Builder(ctx, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_blek)
            .setContentTitle(if (dnd) "Jangan Ganggu selama kuliah" else "HP getar selama kuliah")
            .setContentText("$name · kembali normal $endText")
            .setOngoing(true)
            .setSilent(true)
            .addAction(0, "Akhiri sekarang", stop)
            .setContentIntent(Launch.pending(ctx, "home", 34))
            .build()
        runCatching { NotificationManagerCompat.from(ctx).notify(NOTIF, n) }
    }

    fun end(ctx: Context) {
        val p = prefs(ctx)
        if (!p.getBoolean("active", false)) return
        val am = ctx.getSystemService(AudioManager::class.java)
        val nm = ctx.getSystemService(NotificationManager::class.java)
        runCatching {
            if (p.getBoolean("usedDnd", false)) {
                if (nm.currentInterruptionFilter == NotificationManager.INTERRUPTION_FILTER_PRIORITY) {
                    nm.setInterruptionFilter(p.getInt("prevFilter", NotificationManager.INTERRUPTION_FILTER_ALL))
                }
            } else if (am.ringerMode == AudioManager.RINGER_MODE_VIBRATE) {
                // Hanya dikembalikan kalau pengguna tidak mengubahnya sendiri selama kuliah.
                am.ringerMode = p.getInt("prevRinger", AudioManager.RINGER_MODE_NORMAL)
            }
            Unit
        }
        p.edit().putBoolean("active", false).apply()
        NotificationManagerCompat.from(ctx).cancel(NOTIF)
    }

    private fun createChannel(ctx: Context) {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(CHANNEL) != null) return
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL, "Mode senyap kuliah", NotificationManager.IMPORTANCE_LOW).apply {
                description = "Tanda HP sedang disenyapkan selama kuliah"
            },
        )
    }
}

class QuietReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            QuietMode.ACTION_START -> QuietMode.start(context, intent.getLongExtra("until", 0L), intent.getStringExtra("name").orEmpty())
            QuietMode.ACTION_END, QuietMode.ACTION_STOP -> QuietMode.end(context)
        }
    }
}

// =====================================================================
// Ringkasan mingguan (Minggu 19.00)
// =====================================================================

object Weekly {
    private const val CHANNEL = "ringkasan_v1"
    private fun prefs(ctx: Context) = ctx.getSharedPreferences("sinau_mingguan", Context.MODE_PRIVATE)
    fun isOn(ctx: Context) = prefs(ctx).getBoolean("on", true)
    fun setOn(ctx: Context, v: Boolean) {
        prefs(ctx).edit().putBoolean("on", v).apply()
        schedule(ctx)
    }

    private fun pi(ctx: Context) = PendingIntent.getBroadcast(
        ctx, 0, Intent(ctx, WeeklyReceiver::class.java),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    fun schedule(ctx: Context) {
        val am = ctx.getSystemService(AlarmManager::class.java)
        if (!isOn(ctx)) {
            am.cancel(pi(ctx))
            return
        }
        val now = ZonedDateTime.now(WIB)
        var t = now.with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY)).withHour(19).withMinute(0).withSecond(0).withNano(0)
        if (!t.isAfter(now)) t = t.plusWeeks(1)
        // Tidak perlu tepat ke detik: boleh ditunda sedikit oleh sistem.
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, t.toInstant().toEpochMilli(), pi(ctx))
    }

    /** Isi ringkasan untuk Senin–Minggu berikutnya. */
    fun summary(d: AppData, now: ZonedDateTime): Pair<String, String> {
        val monday = now.toLocalDate().with(TemporalAdjusters.next(DayOfWeek.MONDAY))
        val days = (0L..6L).map { monday.plusDays(it) }
        val ws = monday.atStartOfDay(WIB).toInstant().toEpochMilli()
        val we = monday.plusDays(7).atStartOfDay(WIB).toInstant().toEpochMilli()
        val classes = days.associateWith { classesOn(it, d.slots, d.byId) }
        val tasks = d.tasks.filter { it.submittedAt == null && (it.deadline ?: -1L) in ws until we }.sortedBy { it.deadline }
        val exams = d.exams.filter { (it.start ?: -1L) in ws until we }
        val todos = Planner.state.value.todos.filter { !it.done && (it.due ?: -1L) in ws until we }
        val changes = Planner.state.value.changes.count { c -> days.any { it.toString() == c.date || it.toString() == c.newDate } }
        val busiest = days.maxByOrNull { day ->
            classes[day].orEmpty().size + tasks.count { java.time.Instant.ofEpochMilli(it.deadline ?: 0L).atZone(WIB).toLocalDate() == day }
        }
        val tight = d.courses.mapNotNull { c ->
            val att = attendanceOf(d.sessionsByCourse[c.id].orEmpty())
            if (att.total == 0) null else c.nama to allowanceOf(att).left
        }.minByOrNull { it.second }
        val total = classes.values.sumOf { it.size }
        val title = "Minggu depan: $total kuliah · ${tasks.size + todos.size} deadline" + (if (exams.isNotEmpty()) " · ${exams.size} ujian" else "")
        val lines = buildList {
            val busyN = busiest?.let { classes[it].orEmpty().size } ?: 0
            if (busiest != null && busyN > 0) add("Paling padat ${dayName(busiest)} ($busyN kuliah)")
            tasks.take(3).forEach { t ->
                val z = java.time.Instant.ofEpochMilli(t.deadline ?: 0L).atZone(WIB)
                add("• ${t.title} — ${dayName(z.toLocalDate(), short = true)} ${z.format(hm)}")
            }
            todos.take(2).forEach { add("• ${it.title} (to-do)") }
            if (exams.isNotEmpty()) add("Ujian: " + exams.joinToString { d.byId[it.courseId]?.nama ?: "ujian" })
            if (changes > 0) add("$changes perubahan jadwal minggu itu")
            if (tight != null && tight.second <= 2) {
                add(if (tight.second >= 0) "Jatah absen ${tight.first} tinggal ${tight.second}×" else "${tight.first} sudah lewat batas absen")
            }
        }
        return title to lines.joinToString("\n").ifBlank { "Belum ada kuliah atau deadline. Waktunya nyicil!" }
    }

    fun post(ctx: Context, d: AppData) {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(CHANNEL) == null) {
            nm.createNotificationChannel(NotificationChannel(CHANNEL, "Ringkasan mingguan", NotificationManager.IMPORTANCE_DEFAULT))
        }
        val (title, body) = summary(d, ZonedDateTime.now(WIB))
        val n = NotificationCompat.Builder(ctx, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_blek)
            .setContentTitle(title)
            .setContentText(body.lineSequence().firstOrNull().orEmpty())
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setAutoCancel(true)
            .setContentIntent(Launch.pending(ctx, "agenda", 35))
            .build()
        runCatching { NotificationManagerCompat.from(ctx).notify(880_002, n) }
    }
}

class WeeklyReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                Weekly.post(context, context.container.repo.snapshot())
            } catch (e: Exception) {
                // dicoba minggu depan
            } finally {
                Weekly.schedule(context)
                pending.finish()
            }
        }
    }
}

// =====================================================================
// Widget 2×2 "Kuliah berikutnya"
// =====================================================================

class NextWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                NextWidget.refresh(context.applicationContext)
            } catch (e: Exception) {
                // tetap tampilkan isi terakhir
            } finally {
                pending.finish()
            }
        }
    }
}

object NextWidget {
    suspend fun refresh(ctx: Context) {
        val mgr = AppWidgetManager.getInstance(ctx)
        val ids = mgr.getAppWidgetIds(ComponentName(ctx, NextWidgetProvider::class.java))
        if (ids.isEmpty()) return
        val d = ctx.container.repo.snapshot()
        mgr.updateAppWidget(ids, build(ctx, d, ZonedDateTime.now(WIB)))
        // Perbarui lagi tepat saat kuliah berikutnya mulai/selesai.
        val (c, live) = nextClass(d.slots, d.byId, ZonedDateTime.now(WIB))
        if (c != null) {
            val at = (if (live) c.end else c.start).toInstant().toEpochMilli() + 1_000L
            exactOrNot(
                ctx, at,
                PendingIntent.getBroadcast(
                    ctx, 0,
                    Intent(ctx, NextWidgetProvider::class.java).setAction(AppWidgetManager.ACTION_APPWIDGET_UPDATE)
                        .putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids),
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                ),
            )
        }
    }

    private fun build(ctx: Context, d: AppData, now: ZonedDateTime): RemoteViews {
        val v = RemoteViews(ctx.packageName, R.layout.widget_next)
        val (c, live) = nextClass(d.slots, d.byId, now)
        v.setOnClickPendingIntent(R.id.wn_root, Launch.pending(ctx, if (c != null) "course:${c.course.id}" else "home", 36))
        if (c == null) {
            v.setTextViewText(R.id.wn_label, "Kuliah")
            v.setTextViewText(R.id.wn_name, "Tidak ada jadwal")
            v.setTextViewText(R.id.wn_time, "7 hari ke depan kosong")
            v.setTextViewText(R.id.wn_count_label, "")
            v.setChronometer(R.id.wn_count, SystemClock.elapsedRealtime(), "", false)
            v.setImageViewResource(R.id.wn_blek, R.drawable.blek_tidur)
            return v
        }
        val day = when (c.start.toLocalDate()) {
            now.toLocalDate() -> "Hari ini"
            now.toLocalDate().plusDays(1) -> "Besok"
            else -> dayName(c.start.toLocalDate())
        }
        v.setTextViewText(R.id.wn_label, if (live) "Sedang kuliah" else "Kuliah berikutnya · $day")
        v.setTextViewText(R.id.wn_name, c.course.nama)
        v.setTextViewText(R.id.wn_time, "${c.start.format(hm)}–${c.end.format(hm)}" + (c.slot.room?.let { " · $it" } ?: ""))
        val target = (if (live) c.end else c.start).toInstant().toEpochMilli()
        val base = SystemClock.elapsedRealtime() + (target - System.currentTimeMillis())
        v.setChronometer(R.id.wn_count, base, null, true)
        if (Build.VERSION.SDK_INT >= 24) v.setChronometerCountDown(R.id.wn_count, true)
        v.setTextViewText(R.id.wn_count_label, if (live) "sampai selesai" else "lagi")
        v.setImageViewResource(R.id.wn_blek, if (live) R.drawable.blek_baca else R.drawable.blek_normal)
        return v
    }
}
```

### `app/src/main/java/id/sinau/ui/AgendaScreen.kt`
```kotlin
package id.sinau.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Icon
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters

enum class AgendaMode { Week, Month }
enum class Kind(val label: String) { Kuliah("Kuliah"), Deadline("Deadline"), Terkumpul("Terkumpul"), Ujian("Ujian") }

data class AgendaEntry(
    val start: ZonedDateTime,
    val end: ZonedDateTime?,
    val kind: Kind,
    val tone: Tone,
    val title: String,
    val subtitle: String,
    val courseId: Int?,
    val taskId: Int?,
    val examId: Int? = null,
)

fun entriesOn(date: LocalDate, d: AppData): List<AgendaEntry> {
    val classes = classesOn(date, d.slots, d.byId).map {
        AgendaEntry(
            it.start, it.end, Kind.Kuliah, Tone.Blue, it.course.nama,
            listOfNotNull(
                it.change?.let { ch -> if (ch.kind == "tambah") "kuliah tambahan" else "jadwal diubah" },
                it.slot.room, it.change?.note, it.course.dosen,
            ).joinToString(" · "), it.course.id, null,
        )
    }
    val tasks = d.tasks.mapNotNull { t ->
        val dl = t.deadline?.let(::at) ?: return@mapNotNull null
        if (dl.toLocalDate() != date) return@mapNotNull null
        val done = t.submittedAt != null
        AgendaEntry(
            dl, null, if (done) Kind.Terkumpul else Kind.Deadline, if (done) Tone.Green else Tone.Pink,
            t.title, d.byId[t.courseId]?.nama.orEmpty(), t.courseId, t.id,
        )
    }
    val exams = d.exams.mapNotNull { e ->
        val st = e.start?.let(::at) ?: return@mapNotNull null
        if (st.toLocalDate() != date) return@mapNotNull null
        AgendaEntry(
            st, e.end?.let(::at), Kind.Ujian, Tone.Pink,
            (if (e.jenis == 2) "UAS " else "UTS ") + (d.byId[e.courseId]?.nama ?: ""), e.room.orEmpty(), e.courseId, null,
            examId = e.id,
        )
    }
    return (classes + tasks + exams).sortedBy { it.start }
}

@Composable
fun AgendaScreen(vm: AppViewModel, nav: Nav) {
    val d by vm.data.collectAsStateWithLifecycle()
    val now by vm.now.collectAsStateWithLifecycle()
    val today = now.toLocalDate()
    var mode by rememberSaveable { mutableStateOf(AgendaMode.Week) }
    var selected by remember { mutableStateOf(today) }
    var month by remember { mutableStateOf(YearMonth.from(today)) }
    val entries = remember(d, selected) { entriesOn(selected, d) }

    LazyColumn(
        modifier = Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item { ScreenTitle("Agenda", "${dayName(selected)}, ${dateLabel(selected)}") }
        // Perubahan jadwal 14 hari ke depan (dari pengumuman dosen / AI) + cara menambahkannya.
        item {
            val upcoming = d.changes.filter { ch ->
                val a = runCatching { LocalDate.parse(ch.newDate ?: ch.date) }.getOrNull()
                val b = runCatching { LocalDate.parse(ch.date) }.getOrNull()
                listOfNotNull(a, b).any { !it.isBefore(today) && it.isBefore(today.plusDays(15)) }
            }
            ScheduleChangesCard(upcoming, d, onDelete = { vm.deleteChange(it) }) {
                nav.ai("Ada perubahan jadwal kuliah. Aku tempel pengumumannya (atau kirim fotonya), tolong usulkan perubahan jadwal minggu itu.")
            }
        }
        item { Segmented(listOf(AgendaMode.Week to "Minggu", AgendaMode.Month to "Bulan"), mode) { mode = it } }
        item {
            when (mode) {
                AgendaMode.Week -> WeekStrip(selected, today, d) { selected = it; month = YearMonth.from(it) }
                AgendaMode.Month -> MonthCard(month, selected, today, d, onMonth = { month = it }) { selected = it }
            }
        }
        item {
            SectionTitle(
                if (selected == today) "Hari ini" else "${dayName(selected)}, ${dateLabel(selected)}",
                entries.size.takeIf { it > 0 }?.toString(),
            )
        }
        if (entries.isEmpty()) {
            item { MascotNote("Kosong. Waktu yang pas untuk nyicil tugas atau istirahat.", Pose.Tidur) }
        } else {
            itemsIndexed(entries) { i, e ->
                Box(Modifier.appear(i)) {
                    AgendaRow(e) {
                        when {
                            e.examId != null -> nav.exam(e.examId)
                            e.taskId != null -> nav.task(e.taskId)
                            e.courseId != null -> nav.course(e.courseId)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WeekStrip(selected: LocalDate, today: LocalDate, d: AppData, onSelect: (LocalDate) -> Unit) {
    val monday = selected.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    val loads = remember(d, monday) { (0..6).map { entriesOn(monday.plusDays(it.toLong()), d).size } }
    FlatCard(padding = PaddingValues(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CircleIconButton(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, "Minggu lalu", { onSelect(selected.minusWeeks(1)) }, bg = Tok.CardMuted)
            Text(
                "${dateLabel(monday)} – ${dateLabel(monday.plusDays(6))}",
                modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center,
            )
            CircleIconButton(Icons.AutoMirrored.Rounded.KeyboardArrowRight, "Minggu depan", { onSelect(selected.plusWeeks(1)) }, bg = Tok.CardMuted)
        }
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            for (i in 0..6) {
                val day = monday.plusDays(i.toLong())
                val sel = day == selected
                Column(
                    Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).clickable { onSelect(day) }.padding(vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        dayName(day, short = true), style = MaterialTheme.typography.labelMedium,
                        color = if (day == today) Tok.Ink else Tok.Ink3,
                        fontWeight = if (day == today) FontWeight.Bold else null,
                    )
                    Spacer(Modifier.height(6.dp))
                    Box(
                        Modifier.size(40.dp).clip(CircleShape).background(if (sel) Tok.Ink else loadColor(loads[i]))
                            // Hari ini: cincin pink (tetap terlihat walau hari lain yang dipilih).
                            .then(if (day == today && !sel) Modifier.border(2.5.dp, Tok.PinkInk, CircleShape) else Modifier),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("${day.dayOfMonth}", style = MaterialTheme.typography.labelLarge, color = if (sel) Tok.OnInk else Tok.Ink)
                    }
                    Spacer(Modifier.height(4.dp))
                    Box(Modifier.size(6.dp).clip(CircleShape).background(if (day == today) Tok.PinkInk else Color.Transparent))
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        LoadLegend()
    }
}

@Composable
private fun MonthCard(
    month: YearMonth,
    selected: LocalDate,
    today: LocalDate,
    d: AppData,
    onMonth: (YearMonth) -> Unit,
    onSelect: (LocalDate) -> Unit,
) {
    val perDay = remember(d, month) {
        (1..month.lengthOfMonth()).associate { month.atDay(it) to entriesOn(month.atDay(it), d) }
    }
    val load = remember(perDay) { perDay.mapValues { it.value.size } }
    val marks = remember(perDay) {
        perDay.filterValues { list -> list.any { it.kind == Kind.Deadline || it.kind == Kind.Ujian } }.keys
    }
    FlatCard(padding = PaddingValues(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CircleIconButton(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, "Bulan lalu", { onMonth(month.minusMonths(1)) }, bg = Tok.CardMuted)
            Text(
                month.format(DateTimeFormatter.ofPattern("MMMM yyyy", idLocale)),
                modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center,
            )
            CircleIconButton(Icons.AutoMirrored.Rounded.KeyboardArrowRight, "Bulan depan", { onMonth(month.plusMonths(1)) }, bg = Tok.CardMuted)
        }
        Spacer(Modifier.height(12.dp))
        HeatmapCalendar(month, load, marks, selected, today, onSelect)
    }
}

/** Jam dan kegiatan disambung garis (Uniform Connectedness). */
@Composable
private fun AgendaRow(e: AgendaEntry, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
        Column(Modifier.width(56.dp).fillMaxHeight().padding(top = 16.dp)) {
            Text(e.start.format(hm), style = MaterialTheme.typography.labelLarge)
            e.end?.let { Text(it.format(hm), style = MaterialTheme.typography.labelMedium, color = Tok.Ink3) }
            Spacer(Modifier.height(6.dp))
            Box(Modifier.padding(start = 2.dp).width(2.dp).weight(1f).background(Tok.Line))
        }
        FlatCard(Modifier.weight(1f), color = e.tone.strong, onClick = onClick) {
            if (e.kind == Kind.Ujian) Tag(e.kind.label, Tok.Ink, Tok.OnInk) else Tag(e.kind.label, Tok.Card, Tok.Ink)
            Spacer(Modifier.height(8.dp))
            Text(e.title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (e.subtitle.isNotBlank()) {
                Text(e.subtitle, style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}


@Composable
private fun ScheduleChangesCard(
    list: List<id.sinau.data.ScheduleChange>,
    d: AppData,
    onDelete: (String) -> Unit,
    onAi: () -> Unit,
) {
    FlatCard(color = if (list.isEmpty()) Tok.Surface else Tok.BlueSoft) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Perubahan jadwal", style = MaterialTheme.typography.titleMedium)
                Text(
                    if (list.isEmpty()) "Dosen pindah/libur? Tempel pengumumannya ke AI." else "${list.size} perubahan berlaku",
                    style = MaterialTheme.typography.labelMedium, color = Tok.Ink3,
                )
            }
            PillButton("Ubah lewat AI", onClick = onAi, icon = Icons.Rounded.AutoAwesome, container = Tok.Pink, content = Tok.Ink)
        }
        list.forEach { ch ->
            Spacer(Modifier.height(8.dp))
            val name = d.byId[ch.courseId]?.nama ?: "Matkul"
            val day = { s: String -> runCatching { LocalDate.parse(s) }.getOrNull()?.let { "${dayName(it, short = true)} ${dateLabel(it)}" } ?: s }
            val text = when (ch.kind) {
                "batal" -> "$name ditiadakan · ${day(ch.date)}"
                "tambah" -> "$name tambahan · ${day(ch.date)} ${ch.newStart.orEmpty()}"
                else -> "$name: ${day(ch.date)} → ${day(ch.newDate ?: ch.date)} ${ch.newStart.orEmpty()}"
            } + (ch.room?.let { " · $it" } ?: "")
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                Box(Modifier.size(32.dp).clip(CircleShape).clickable { onDelete(ch.id) }, contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Close, "Hapus perubahan", tint = Tok.Ink3, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}
```

### `app/src/main/java/id/sinau/ui/AiScreen.kt`
```kotlin
package id.sinau.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.History
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.sinau.ai.ChatMsg
import id.sinau.ai.SourceRef
import id.sinau.ai.StudyBlock
import id.sinau.data.ChatThread
import java.time.ZonedDateTime

/** Saran pertanyaan (Paradox of the Active User): langsung pakai tanpa harus tahu caranya. */
private val suggestions = listOf(
    "Tugas apa saja yang belum aku kumpulkan?",
    "Susun jadwal belajar minggu ini sesuai deadline",
    "Ringkas hari ini",
    "Kehadiranku aman semua? Berapa jatah absenku?",
    "Ringkas materi terbaru dan bikin 5 soal latihan",
)

@Composable
fun AiScreen(vm: AppViewModel, nav: Nav, initialPrompt: String?) {
    val chat by vm.chat.collectAsStateWithLifecycle()
    val status by vm.aiStatus.collectAsStateWithLifecycle()
    val cfg by vm.aiConfig.collectAsStateWithLifecycle()
    val threads by vm.threads.collectAsStateWithLifecycle()
    val currentId by vm.threadId.collectAsStateWithLifecycle()
    val now by vm.now.collectAsStateWithLifecycle()
    val ctx = LocalContext.current
    var input by rememberSaveable { mutableStateOf("") }
    var showHistory by rememberSaveable { mutableStateOf(false) }
    val listState = rememberLazyListState()

    // Pertanyaan dari layar lain (tugas, matkul) selalu dibuka sebagai percakapan baru.
    LaunchedEffect(initialPrompt) {
        if (!initialPrompt.isNullOrBlank()) {
            vm.newChat()
            vm.sendAi(initialPrompt)
        }
    }
    LaunchedEffect(chat.size, status) {
        val count = (if (chat.isEmpty()) 1 else 0) + chat.size + (if (status != null) 1 else 0)
        if (count > 0) listState.animateScrollToItem(count - 1)
    }

    Column(Modifier.fillMaxSize().background(Tok.Paper).statusBarsPadding().navigationBarsPadding().imePadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            CircleIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Kembali", nav.pop)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("Asisten", style = MaterialTheme.typography.titleLarge)
                Text(
                    if (cfg.ready) cfg.model else "belum diatur", style = MaterialTheme.typography.labelMedium,
                    color = Tok.Ink3, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
            CircleIconButton(
                Icons.Rounded.History, "Riwayat chat", { showHistory = !showHistory },
                bg = if (showHistory) Tok.Pink else Tok.Surface,
            )
            Spacer(Modifier.width(8.dp))
            if (chat.isNotEmpty()) {
                CircleIconButton(Icons.Rounded.Edit, "Percakapan baru", { vm.newChat(); showHistory = false })
                Spacer(Modifier.width(8.dp))
            }
            CircleIconButton(Icons.Outlined.Settings, "Pengaturan AI", { nav.settings() })
        }
        if (showHistory) {
            HistoryList(
                threads, currentId, now,
                modifier = Modifier.weight(1f),
                onOpen = { vm.openThread(it); showHistory = false },
                onDelete = { vm.deleteThread(it) },
                onDeleteAll = { vm.deleteAllThreads() },
                onNew = { vm.newChat(); showHistory = false },
            )
        } else {
            LazyColumn(
                Modifier.weight(1f).fillMaxWidth(),
                state = listState,
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (chat.isEmpty()) item {
                    Intro(
                        cfg.ready, threads.take(3), now,
                        onSetup = { nav.settings() }, onPick = { vm.sendAi(it) }, onResume = { vm.openThread(it) },
                    )
                }
                itemsIndexed(chat) { i, m ->
                    Bubble(
                        m, last = i == chat.lastIndex && status == null,
                        onAccept = { vm.acceptBlocks(i) },
                        onDecide = { a, ok -> vm.decideAction(i, a, ok) },
                        onApproveAll = { vm.approveAll(i) },
                        onSource = { r -> openSource(ctx, vm, nav, r) },
                        onSuggest = { s -> vm.sendAi(s) },
                    )
                }
                status?.let { s -> item { Thinking(s) } }
            }
            Composer(vm, input, { input = it }, enabled = status == null) {
                vm.sendAi(input)
                input = ""
            }
        }
    }
}

@Composable
private fun Intro(
    ready: Boolean,
    recent: List<ChatThread>,
    now: ZonedDateTime,
    onSetup: () -> Unit,
    onPick: (String) -> Unit,
    onResume: (Long) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        FlatCard(color = Tok.Anchor, padding = PaddingValues(22.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Tanya apa saja soal kuliahmu.", style = MaterialTheme.typography.headlineSmall,
                    color = Tok.OnAnchor, modifier = Modifier.weight(1f),
                )
                Box(Modifier.size(76.dp).clip(CircleShape).background(Tok.Pink), contentAlignment = Alignment.Center) {
                    Blek(Pose.Mikir, 64.dp, on = Tok.Pink)
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                "Aku Blek. Aku membaca jadwal, tugas, presensi, catatan, dan isi file materimu di Sinau. Aku tidak bisa presensi atau mengumpulkan tugas untukmu.",
                style = MaterialTheme.typography.bodyMedium, color = Tok.OnAnchorMuted,
            )
            if (!ready) {
                Spacer(Modifier.height(14.dp))
                PillButton("Atur AI dulu", onClick = onSetup, container = Tok.Pink, content = Tok.Ink)
            }
        }
        if (recent.isNotEmpty()) {
            Text("Lanjutkan", style = MaterialTheme.typography.labelLarge, color = Tok.Ink3, modifier = Modifier.padding(start = 4.dp, top = 4.dp))
            recent.forEach { t ->
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Tok.BlueSoft)
                        .clickable { onResume(t.id) }.padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(t.title, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(agoText(t.updatedAt, now), style = MaterialTheme.typography.labelMedium, color = Tok.Ink3)
                    }
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = Tok.Ink3)
                }
            }
            Text("Atau mulai yang baru", style = MaterialTheme.typography.labelLarge, color = Tok.Ink3, modifier = Modifier.padding(start = 4.dp, top = 4.dp))
        }
        if (ready) suggestions.forEach { s ->
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Tok.Surface)
                    .clickable { onPick(s) }.padding(horizontal = 18.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(s, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = Tok.Ink3)
            }
        }
    }
}

@Composable
private fun Bubble(
    m: ChatMsg,
    last: Boolean,
    onAccept: () -> Unit,
    onDecide: (Int, Boolean) -> Unit,
    onApproveAll: () -> Unit,
    onSource: (SourceRef) -> Unit,
    onSuggest: (String) -> Unit,
) {
    val mine = m.role == "user"
    val ex = m.extras
    Column(
        Modifier.fillMaxWidth(),
        horizontalAlignment = if (mine) Alignment.End else Alignment.Start,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (ex.images.isNotEmpty()) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { ex.images.forEach { p -> Thumb(p, 96) } }
        }
        val shape = if (mine) RoundedCornerShape(22.dp, 22.dp, 6.dp, 22.dp) else RoundedCornerShape(22.dp, 22.dp, 22.dp, 6.dp)
        SelectionContainer {
            Text(
                m.text, style = MaterialTheme.typography.bodyLarge, color = if (mine) Tok.OnInk else Tok.Ink,
                modifier = Modifier.widthIn(max = 320.dp).clip(shape)
                    .background(if (mine) Tok.Ink else Tok.Surface)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            )
        }
        // Usulan blok belajar format lama (chat dari versi sebelumnya).
        if (ex.actions.isEmpty()) m.proposal?.let { blocks -> ProposalCard(blocks, m.added, onAccept) }
        if (ex.actions.isNotEmpty()) ActionCards(ex.actions, onDecide, onApproveAll)
        SourceChips(ex.sources, if (mine) "Disebut" else "Sumber", onSource)
        if (!mine && last) SuggestionChips(ex.suggestions, onSuggest)
    }
}

@Composable
private fun ProposalCard(blocks: List<StudyBlock>, added: Boolean, onAccept: () -> Unit) {
    FlatCard(Modifier.widthIn(max = 340.dp), color = Tok.Blue) {
        Text("Usulan blok belajar", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(8.dp))
        blocks.forEach { b ->
            val s = at(b.start)
            val e = at(b.end)
            Row(Modifier.padding(vertical = 4.dp)) {
                Text(
                    "${dayName(s.toLocalDate(), short = true)} ${dateLabel(s.toLocalDate())}\n${s.format(hm)}–${e.format(hm)}",
                    style = MaterialTheme.typography.labelMedium, color = Tok.Ink2, modifier = Modifier.width(96.dp),
                )
                Text(b.title, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            }
        }
        Spacer(Modifier.height(10.dp))
        if (added) Tag("Sudah di kalender ✓", Tok.Ink, Tok.OnInk)
        else PillButton("Tambah ke kalender", onClick = onAccept, icon = Icons.Outlined.CalendarMonth)
    }
}

@Composable
private fun Thinking(text: String) {
    Row(
        Modifier.clip(RoundedCornerShape(22.dp)).background(Tok.Surface).padding(start = 8.dp, end = 16.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Blek(Pose.Mikir, 44.dp)
        Spacer(Modifier.width(8.dp))
        CircularProgressIndicator(Modifier.size(16.dp), color = Tok.Ink, strokeWidth = 2.dp)
        Spacer(Modifier.width(10.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2)
    }
}

/** Daftar percakapan tersimpan (riwayat chat). */
@Composable
private fun HistoryList(
    threads: List<ChatThread>,
    currentId: Long?,
    now: ZonedDateTime,
    modifier: Modifier,
    onOpen: (Long) -> Unit,
    onDelete: (Long) -> Unit,
    onDeleteAll: () -> Unit,
    onNew: () -> Unit,
) {
    var confirmAll by remember { mutableStateOf(false) }
    LazyColumn(
        modifier.fillMaxWidth(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Riwayat chat", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                PillButton("Chat baru", onClick = onNew, icon = Icons.Rounded.Edit)
            }
        }
        if (threads.isEmpty()) {
            item { MascotNote("Belum ada percakapan tersimpan. Semua chat baru otomatis tersimpan di HP ini.") }
        }
        threads.forEach { t ->
            item(key = t.id) {
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp))
                        .background(if (t.id == currentId) Tok.BlueSoft else Tok.Surface)
                        .clickable { onOpen(t.id) }.padding(start = 18.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(t.title, style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(agoText(t.updatedAt, now), style = MaterialTheme.typography.labelMedium, color = Tok.Ink3)
                    }
                    Box(
                        Modifier.size(44.dp).clip(CircleShape).clickable { onDelete(t.id) },
                        contentAlignment = Alignment.Center,
                    ) { Icon(Icons.Outlined.Delete, "Hapus", tint = Tok.Ink3, modifier = Modifier.size(20.dp)) }
                }
            }
        }
        if (threads.size > 1) {
            item {
                if (confirmAll) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PillButton("Ya, hapus semua", onClick = { onDeleteAll(); confirmAll = false }, container = Tok.Pink, content = Tok.Ink)
                        PillButton("Batal", onClick = { confirmAll = false }, primary = false)
                    }
                } else {
                    PillButton("Hapus semua riwayat", onClick = { confirmAll = true }, primary = false, icon = Icons.Outlined.Delete)
                }
            }
        }
    }
}

@Composable
private fun InputBar(value: String, onChange: (String) -> Unit, enabled: Boolean, onSend: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.Bottom) {
        BasicTextField(
            value = value, onValueChange = onChange, maxLines = 5,
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = Tok.Ink),
            cursorBrush = SolidColor(Tok.Ink),
            modifier = Modifier.weight(1f).clip(RoundedCornerShape(26.dp)).background(Tok.Surface)
                .padding(horizontal = 18.dp, vertical = 14.dp),
            decorationBox = { inner ->
                Box {
                    if (value.isEmpty()) Text("Tanya atau minta sesuatu…", style = MaterialTheme.typography.bodyLarge, color = Tok.Ink3)
                    inner()
                }
            },
        )
        Spacer(Modifier.width(8.dp))
        val can = enabled && value.isNotBlank()
        Box(
            Modifier.size(52.dp).clip(CircleShape).background(if (can) Tok.Ink else Tok.CardMuted)
                .clickable(enabled = can, onClick = onSend),
            contentAlignment = Alignment.Center,
        ) { Icon(Icons.Rounded.ArrowUpward, "Kirim", tint = if (can) Tok.OnInk else Tok.Ink3) }
    }
}
```

### `app/src/main/java/id/sinau/ui/AlarmScreen.kt`
```kotlin
package id.sinau.ui

import android.app.TimePickerDialog
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.sinau.system.AlarmPrefs
import id.sinau.system.Alarms
import id.sinau.system.Weekly
import id.sinau.system.QuietMode
import id.sinau.system.CustomAlarm

private val dayShort = listOf("Sen", "Sel", "Rab", "Kam", "Jum", "Sab", "Min")

@Composable
fun AlarmScreen(vm: AppViewModel, nav: Nav) {
    val ctx = LocalContext.current
    val prefs by vm.alarmPrefs.collectAsStateWithLifecycle()
    val custom by vm.customAlarms.collectAsStateWithLifecycle()
    val plan by vm.alarmPlan.collectAsStateWithLifecycle()
    val now by vm.now.collectAsStateWithLifecycle()
    var exactOk by remember { mutableStateOf(Alarms.canExact(ctx)) }
    var fullOk by remember { mutableStateOf(Alarms.canFullScreen(ctx)) }
    var adding by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(Unit) { vm.refreshAlarms() }
    LifecycleResumeEffect(Unit) {
        exactOk = Alarms.canExact(ctx)
        fullOk = Alarms.canFullScreen(ctx)
        onPauseOrDispose { }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item { CircleIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Kembali", nav.pop) }
        item { ScreenTitle("Alarm", "Bunyi keras, tepat waktu, walau HP tidur") }

        item {
            val next = plan.firstOrNull()
            FlatCard(color = Tok.Anchor, padding = PaddingValues(22.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Alarm berikutnya", style = MaterialTheme.typography.labelLarge, color = Tok.OnAnchorMuted)
                        Spacer(Modifier.height(6.dp))
                        if (next == null) {
                            Text("Belum ada", style = MaterialTheme.typography.headlineSmall, color = Tok.OnAnchor)
                            Text("Nyalakan salah satu di bawah.", style = MaterialTheme.typography.bodyMedium, color = Tok.OnAnchorMuted)
                        } else {
                            Text(Alarms.describe(next, now), style = MaterialTheme.typography.headlineSmall, color = Tok.OnAnchor)
                            Text(next.title, style = MaterialTheme.typography.bodyMedium, color = Tok.OnAnchorMuted, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    Box(Modifier.size(76.dp).clip(CircleShape).background(Tok.Pink), contentAlignment = Alignment.Center) {
                        Blek(if (next == null) Pose.Tidur else Pose.Alarm, 70.dp, on = Tok.Pink)
                    }
                }
                Spacer(Modifier.height(14.dp))
                PillButton(
                    "Tes alarm (10 detik)", icon = Icons.Rounded.NotificationsActive,
                    container = Tok.Pink, content = Tok.Ink, onClick = { vm.testAlarm() },
                )
            }
        }

        if (!exactOk || !fullOk) {
            item {
                FlatCard(color = Tok.PinkSoft) {
                    Text("Biar alarm benar-benar bunyi", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Izinkan dua hal ini. Di ColorOS juga nyalakan \"Mulai otomatis\" untuk Sinau supaya alarm tetap ada setelah HP restart.",
                        style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2,
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (!exactOk) PillButton("Alarm tepat waktu", onClick = {
                            runCatching { ctx.startActivity(Alarms.exactSettingsIntent(ctx)) }
                        })
                        if (!fullOk) PillButton("Layar penuh", container = Tok.Card, content = Tok.Ink, onClick = {
                            runCatching { ctx.startActivity(Alarms.fullScreenSettingsIntent(ctx)) }
                        })
                    }
                }
            }
        }

        item { SectionTitle("Bunyi") }
        item {
            var vib by remember { mutableStateOf(Alarms.vibrateOnly(ctx)) }
            var clock by remember { mutableStateOf(Alarms.useClockApp(ctx)) }
            val vol = remember(now) { Alarms.alarmVolume(ctx) }
            FlatCard {
                if (vol == 0 && !vib) {
                    Text(
                        "Volume alarm HP sedang 0. Sinau akan menaikkannya saat alarm berbunyi, tapi sebaiknya naikkan sendiri di pengaturan suara.",
                        style = MaterialTheme.typography.bodyMedium, color = Tok.PinkInk,
                    )
                    Spacer(Modifier.height(10.dp))
                }
                SwitchRow("Getar saja", "Alarm bergetar tanpa suara", vib) { vib = it; Alarms.setVibrateOnly(ctx, it) }
                Spacer(Modifier.height(10.dp))
                SwitchRow(
                    "Pasang juga di app Jam HP",
                    "Alarm yang kamu setujui dari AI ikut dipasang di app Jam bawaan, sebagai cadangan kalau HP mematikan Sinau",
                    clock,
                ) { clock = it; Alarms.setUseClockApp(ctx, it) }
            }
        }

        item { SectionTitle("Saat kuliah & akhir pekan") }
        item {
            var quiet by remember { mutableStateOf(QuietMode.isOn(ctx)) }
            var dnd by remember { mutableStateOf(QuietMode.useDnd(ctx)) }
            var dndOk by remember { mutableStateOf(QuietMode.hasDndAccess(ctx)) }
            var weekly by remember { mutableStateOf(Weekly.isOn(ctx)) }
            LifecycleResumeEffect(Unit) {
                dndOk = QuietMode.hasDndAccess(ctx)
                onPauseOrDispose { }
            }
            FlatCard {
                SwitchRow(
                    "Senyap otomatis saat kuliah",
                    "HP getar saat kuliah mulai, kembali normal saat selesai. Ada tombol \"Akhiri sekarang\" di notifikasi.",
                    quiet,
                ) { quiet = it; QuietMode.setOn(ctx, it); vm.refreshAlarms() }
                if (quiet) {
                    Spacer(Modifier.height(10.dp))
                    SwitchRow("Pakai Jangan Ganggu", "Lebih senyap dari getar; butuh izin sekali", dnd && dndOk) { v ->
                        if (v && !dndOk) runCatching { ctx.startActivity(QuietMode.dndSettings()) }
                        dnd = v
                        QuietMode.setUseDnd(ctx, v)
                    }
                }
                Spacer(Modifier.height(10.dp))
                SwitchRow("Ringkasan mingguan", "Minggu 19.00: kuliah, deadline, ujian, dan jatah absen minggu depan", weekly) {
                    weekly = it
                    Weekly.setOn(ctx, it)
                }
                if (weekly) {
                    Spacer(Modifier.height(8.dp))
                    PillButton("Lihat contohnya sekarang", container = Tok.Card, content = Tok.Ink, onClick = { vm.previewWeekly() })
                }
            }
        }

        item { SectionTitle("Otomatis dari ETHOL") }
        item {
            FlatCard {
                AutoRow(
                    "Bangun untuk kuliah pertama", "Tiap hari ada kuliah, sebelum kuliah pertama",
                    prefs.firstClass, prefs.firstLead, listOf(30, 60, 90, 120), ::minuteLabel,
                    onToggle = { vm.setAlarmPrefs(prefs.copy(firstClass = it)) },
                    onLead = { vm.setAlarmPrefs(prefs.copy(firstLead = it)) },
                )
                RowDivider()
                AutoRow(
                    "Sebelum setiap kuliah", "Termasuk kuliah kedua dan seterusnya",
                    prefs.eachClass, prefs.eachLead, listOf(5, 10, 15, 30), ::minuteLabel,
                    onToggle = { vm.setAlarmPrefs(prefs.copy(eachClass = it)) },
                    onLead = { vm.setAlarmPrefs(prefs.copy(eachLead = it)) },
                )
                RowDivider()
                AutoRow(
                    "Deadline tugas", "Hanya tugas yang belum dikumpulkan",
                    prefs.deadline, prefs.deadlineLead, listOf(60, 180, 360, 1440), ::minuteLabel,
                    onToggle = { vm.setAlarmPrefs(prefs.copy(deadline = it)) },
                    onLead = { vm.setAlarmPrefs(prefs.copy(deadlineLead = it)) },
                )
                RowDivider()
                AutoRow(
                    "Ujian (UTS/UAS)", "Sebelum ujian dimulai",
                    prefs.exam, prefs.examLead, listOf(30, 60, 120, 1440), ::minuteLabel,
                    onToggle = { vm.setAlarmPrefs(prefs.copy(exam = it)) },
                    onLead = { vm.setAlarmPrefs(prefs.copy(examLead = it)) },
                )
            }
        }

        item {
            SectionTitle("Alarm buatanmu", action = if (adding) null else "Tambah") { adding = true }
        }
        if (adding) {
            item {
                NewAlarmCard(
                    onCancel = { adding = false },
                    onSave = { label, h, m, days ->
                        vm.addCustomAlarm(label, h, m, days)
                        adding = false
                    },
                )
            }
        }
        if (custom.isEmpty() && !adding) {
            item { MascotNote("Belum ada. Ketuk Tambah, atau minta AI: \"bangunin aku besok jam 5\".", Pose.Tidur) }
        }
        custom.forEach { c -> item(key = "c${c.id}") { CustomRow(c, { vm.toggleCustomAlarm(c.id) }, { vm.deleteCustomAlarm(c.id) }) } }

        item { SectionTitle("7 hari ke depan", plan.size.takeIf { it > 0 }?.toString()) }
        if (plan.isEmpty()) {
            item { EmptyNote("Tidak ada alarm terjadwal.") }
        } else {
            item {
                ListCard {
                    plan.forEachIndexed { i, a ->
                        if (i > 0) RowDivider()
                        ListRow(
                            title = a.title,
                            subtitle = "${Alarms.describe(a, now)} · ${a.text}",
                            trailing = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    // App Jam hanya bisa memasang jam berikutnya, jadi hanya untuk ≤ 24 jam lagi.
                                    if (a.at - System.currentTimeMillis() < 86_400_000L) {
                                        Text(
                                            "Jam HP", style = MaterialTheme.typography.labelLarge, color = Tok.BlueInk,
                                            modifier = Modifier.clip(CircleShape).clickable {
                                                val z = at(a.at)
                                                if (!Alarms.setInClockApp(ctx, a.title, z.hour, z.minute)) {
                                                    android.widget.Toast.makeText(ctx, "App Jam tidak ditemukan.", android.widget.Toast.LENGTH_SHORT).show()
                                                }
                                            }.padding(horizontal = 8.dp, vertical = 8.dp),
                                        )
                                    }
                                    Text(
                                        "Lewati", style = MaterialTheme.typography.labelLarge, color = Tok.PinkInk,
                                        modifier = Modifier.clip(CircleShape).clickable { vm.skipAlarm(a.key) }
                                            .padding(horizontal = 10.dp, vertical = 8.dp),
                                    )
                                }
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SwitchRow(title: String, sub: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(sub, style = MaterialTheme.typography.labelMedium, color = Tok.Ink3)
        }
        Spacer(Modifier.width(10.dp))
        Switch(
            checked = checked, onCheckedChange = onChange,
            colors = SwitchDefaults.colors(checkedThumbColor = Tok.OnInk, checkedTrackColor = Tok.Ink),
        )
    }
}

private fun minuteLabel(m: Int): String = when {
    m >= 1440 && m % 1440 == 0 -> "${m / 1440} hari"
    m >= 60 && m % 60 == 0 -> "${m / 60} jam"
    else -> "$m mnt"
}

@Composable
private fun AutoRow(
    title: String,
    subtitle: String,
    on: Boolean,
    lead: Int,
    options: List<Int>,
    label: (Int) -> String,
    onToggle: (Boolean) -> Unit,
    onLead: (Int) -> Unit,
) {
    Column(Modifier.padding(vertical = 10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = Tok.Ink3)
            }
            Spacer(Modifier.width(10.dp))
            InkSwitch(on, onToggle)
        }
        if (on) {
            Spacer(Modifier.height(10.dp))
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                options.forEach { o -> ChoiceChip("${label(o)} sebelum", o == lead, Tok.Blue) { onLead(o) } }
            }
        }
    }
}

@Composable
private fun InkSwitch(checked: Boolean, onChange: (Boolean) -> Unit) {
    Switch(
        checked = checked, onCheckedChange = onChange,
        colors = SwitchDefaults.colors(
            checkedThumbColor = Tok.OnInk, checkedTrackColor = Tok.Ink,
            uncheckedThumbColor = Tok.Ink3, uncheckedTrackColor = Tok.CardMuted,
            uncheckedBorderColor = Color.Transparent,
        ),
    )
}

@Composable
private fun CustomRow(c: CustomAlarm, onToggle: () -> Unit, onDelete: () -> Unit) {
    FlatCard(color = if (c.enabled) Tok.BlueSoft else Tok.Surface) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("%02d.%02d".format(c.hour, c.minute), style = MaterialTheme.typography.displayLarge,
                    color = if (c.enabled) Tok.Ink else Tok.Ink3)
                Text(
                    listOf(
                        c.label.ifBlank { "Alarm" },
                        when {
                            c.at != null -> "sekali, " + Alarms.describe(
                                id.sinau.system.PlannedAlarm("", c.at, "", "", "", ""), at(System.currentTimeMillis()),
                            )
                            c.days.isEmpty() -> "sekali"
                            c.days.size == 7 -> "tiap hari"
                            else -> c.days.sorted().joinToString(" ") { dayShort[it - 1] }
                        },
                    ).joinToString(" · "),
                    style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2,
                )
            }
            InkSwitch(c.enabled) { onToggle() }
            Spacer(Modifier.width(4.dp))
            Box(Modifier.size(44.dp).clip(CircleShape).clickable(onClick = onDelete), contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.Delete, "Hapus", tint = Tok.Ink3, modifier = Modifier.size(20.dp))
            }
        }
    }
}

@Composable
private fun NewAlarmCard(onCancel: () -> Unit, onSave: (String, Int, Int, Set<Int>) -> Unit) {
    val ctx = LocalContext.current
    var hour by rememberSaveable { mutableIntStateOf(6) }
    var minute by rememberSaveable { mutableIntStateOf(0) }
    var label by rememberSaveable { mutableStateOf("") }
    var days by remember { mutableStateOf(setOf<Int>()) }
    FlatCard(color = Tok.BlueSoft) {
        Text(
            "%02d.%02d".format(hour, minute), style = MaterialTheme.typography.displayLarge,
            modifier = Modifier.clip(RoundedCornerShape(16.dp)).clickable {
                TimePickerDialog(ctx, { _, h, m -> hour = h; minute = m }, hour, minute, true).show()
            }.padding(horizontal = 4.dp),
        )
        Text("Ketuk jam untuk mengubah", style = MaterialTheme.typography.labelMedium, color = Tok.Ink3)
        Spacer(Modifier.height(12.dp))
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            dayShort.forEachIndexed { i, d ->
                val v = i + 1
                ChoiceChip(d, v in days) { days = if (v in days) days - v else days + v }
            }
        }
        Text(
            if (days.isEmpty()) "Tanpa hari dipilih = bunyi sekali." else "Berulang tiap hari yang dipilih.",
            style = MaterialTheme.typography.labelMedium, color = Tok.Ink3, modifier = Modifier.padding(top = 6.dp),
        )
        Spacer(Modifier.height(12.dp))
        BasicTextField(
            value = label, onValueChange = { label = it }, singleLine = true,
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = Tok.Ink),
            cursorBrush = SolidColor(Tok.Ink),
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Tok.Card)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            decorationBox = { inner ->
                Box {
                    if (label.isEmpty()) Text("Label, mis. Bangun! Kuliah pagi", style = MaterialTheme.typography.bodyLarge, color = Tok.Ink3)
                    inner()
                }
            },
        )
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PillButton("Simpan", icon = Icons.Rounded.Add, onClick = { onSave(label, hour, minute, days) })
            PillButton("Batal", primary = false, onClick = onCancel)
        }
    }
}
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
        else -> "Bekerja…"
    }

    private fun cleanText(s: String) = s.replace("**", "").replace(Regex("(?m)^#{1,6}\\s*"), "").trim()
}
```

### `app/src/main/java/id/sinau/ui/Charts.kt`
```kotlin
package id.sinau.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.YearMonth

/** Bar dengan track membulat (gaya "Macronutrients"); warna per-bar opsional untuk tingkat beban. */
@Composable
fun BarChart(
    values: List<Float>,
    labels: List<String>,
    fill: Color,
    modifier: Modifier = Modifier,
    highlight: Int? = null,
    highlightFill: Color = Tok.Ink,
    track: Color = Tok.CardMuted,
    height: Dp = 120.dp,
    maxValue: Float? = null,
    valueText: (Float) -> String = { if (it == 0f) "" else it.toInt().toString() },
    colors: List<Color>? = null,
) {
    val max = (maxValue ?: values.maxOrNull() ?: 0f).coerceAtLeast(1f)
    val shape = RoundedCornerShape(16.dp)
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        values.forEachIndexed { i, v ->
            val hi = i == highlight
            val barColor = colors?.getOrNull(i) ?: if (hi) highlightFill else fill
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    valueText(v), style = MaterialTheme.typography.labelMedium,
                    color = if (hi) Tok.Ink else Tok.Ink3, fontWeight = if (hi) FontWeight.Bold else null,
                )
                Spacer(Modifier.height(4.dp))
                Box(
                    Modifier.fillMaxWidth().height(height).clip(shape).background(track),
                    contentAlignment = Alignment.BottomCenter,
                ) {
                    if (v > 0f) Box(
                        Modifier.fillMaxWidth().fillMaxHeight((v / max).coerceIn(0.08f, 1f))
                            .clip(shape).background(barColor)
                            .then(if (hi && colors != null) Modifier.border(2.dp, Tok.Ink, shape) else Modifier)
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    labels.getOrElse(i) { "" }, style = MaterialTheme.typography.labelMedium, maxLines = 1,
                    color = if (hi) Tok.Ink else Tok.Ink3, fontWeight = if (hi) FontWeight.Bold else null,
                )
            }
        }
    }
}

@Composable
fun RingChart(
    fraction: Float,
    fill: Color,
    track: Color,
    diameter: Dp = 88.dp,
    stroke: Dp = 10.dp,
    center: @Composable () -> Unit = {},
) {
    // Cincin terisi dari 0 saat pertama tampil, lalu bergeser halus kalau angkanya berubah.
    val entrance = rememberEntrance()
    val anim = remember { Animatable(if (entrance) 0f else fraction) }
    LaunchedEffect(fraction) {
        if (entrance) anim.animateTo(fraction, tween(900, easing = FastOutSlowInEasing)) else anim.snapTo(fraction)
    }
    Box(Modifier.size(diameter), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val sw = stroke.toPx()
            val topLeft = Offset(sw / 2, sw / 2)
            val arc = Size(size.width - sw, size.height - sw)
            drawArc(track, -90f, 360f, false, topLeft, arc, style = Stroke(sw))
            val sweep = 360f * anim.value.coerceIn(0f, 1f)
            if (sweep > 0f) drawArc(fill, -90f, sweep, false, topLeft, arc, style = Stroke(sw, cap = StrokeCap.Round))
        }
        center()
    }
}

@Composable
fun HBar(fraction: Float, fill: Color, track: Color, modifier: Modifier = Modifier, height: Dp = 12.dp) {
    val entrance = rememberEntrance()
    val anim = remember { Animatable(if (entrance) 0f else fraction) }
    LaunchedEffect(fraction) {
        if (entrance) anim.animateTo(fraction, tween(800, easing = FastOutSlowInEasing)) else anim.snapTo(fraction)
    }
    Box(modifier.fillMaxWidth().height(height).clip(CircleShape).background(track)) {
        val w = anim.value.coerceIn(0f, 1f)
        if (w > 0f) Box(Modifier.fillMaxHeight().fillMaxWidth(w).clip(CircleShape).background(fill))
    }
}

/** Progres bersegmen (Goal-Gradient): tiap segmen = satu tugas. */
@Composable
fun ProgressSegments(done: Int, total: Int, fill: Color, track: Color, modifier: Modifier = Modifier, height: Dp = 10.dp) {
    if (total <= 0 || total > 10) {
        HBar(if (total <= 0) 0f else done.toFloat() / total, fill, track, modifier, height)
        return
    }
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        repeat(total) { i ->
            Box(Modifier.weight(1f).height(height).clip(CircleShape).background(if (i < done) fill else track))
        }
    }
}

/** Skala beban yang sama di seluruh app: sepi → ringan (hijau) → sedang (biru) → padat (pink). */
fun loadColor(n: Int): Color = when {
    n <= 0 -> Tok.CardMuted
    n <= 2 -> Tok.Green
    n <= 4 -> Tok.Blue
    else -> Tok.Pink
}

@Composable
fun LoadLegend(extra: (@Composable () -> Unit)? = null) {
    Row(
        Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        listOf("Sepi" to 0, "Ringan" to 1, "Sedang" to 3, "Padat" to 5).forEach { (label, n) ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(10.dp).clip(CircleShape).background(loadColor(n)))
                Spacer(Modifier.width(4.dp))
                Text(label, style = MaterialTheme.typography.labelMedium, color = Tok.Ink2)
            }
        }
        extra?.invoke()
    }
}

/** Heatmap bulanan (ref "Activity"); titik hitam = ada deadline/ujian. */
@Composable
fun HeatmapCalendar(
    month: YearMonth,
    load: Map<LocalDate, Int>,
    marks: Set<LocalDate>,
    selected: LocalDate,
    today: LocalDate,
    onSelect: (LocalDate) -> Unit,
) {
    val offset = month.atDay(1).dayOfWeek.value - 1
    val cells: List<LocalDate?> = List(offset) { null } + (1..month.lengthOfMonth()).map { month.atDay(it) }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("Sen", "Sel", "Rab", "Kam", "Jum", "Sab", "Min").forEach {
                Text(
                    it, modifier = Modifier.weight(1f), style = MaterialTheme.typography.labelMedium,
                    color = Tok.Ink3, textAlign = TextAlign.Center,
                )
            }
        }
        cells.chunked(7).forEach { week ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                for (i in 0 until 7) {
                    val day = week.getOrNull(i)
                    Box(Modifier.weight(1f).aspectRatio(1f), contentAlignment = Alignment.Center) {
                        if (day != null) {
                            Box(
                                Modifier.fillMaxSize().clip(CircleShape).background(loadColor(load[day] ?: 0))
                                    .then(
                                        when {
                                            day == selected -> Modifier.border(2.dp, Tok.Ink, CircleShape)
                                            day == today -> Modifier.border(2.5.dp, Tok.PinkInk, CircleShape)
                                            else -> Modifier
                                        },
                                    )
                                    .clickable { onSelect(day) },
                                contentAlignment = Alignment.Center,
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        "${day.dayOfMonth}", style = MaterialTheme.typography.labelLarge, color = Tok.Ink,
                                        fontWeight = if (day == today) FontWeight.Bold else FontWeight.Normal,
                                    )
                                    if (day in marks) Box(Modifier.size(5.dp).clip(CircleShape).background(Tok.Ink))
                                }
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        LoadLegend {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(6.dp).clip(CircleShape).background(Tok.Ink))
                Spacer(Modifier.width(4.dp))
                Text("Deadline", style = MaterialTheme.typography.labelMedium, color = Tok.Ink2)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(10.dp).border(2.dp, Tok.PinkInk, CircleShape))
                Spacer(Modifier.width(4.dp))
                Text("Hari ini", style = MaterialTheme.typography.labelMedium, color = Tok.Ink2)
            }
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
                "jadwal", "blok" -> Tok.BlueSoft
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

### `app/src/main/java/id/sinau/ui/Components.kt`
```kotlin
package id.sinau.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.webkit.MimeTypeMap
import android.widget.Toast
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import kotlinx.coroutines.delay
import java.io.File
import java.time.Duration
import java.time.ZonedDateTime

/** Batas kehadiran aman; di bawah ini warnanya pink. */
const val MIN_ATTENDANCE = 75

private val CardShape = RoundedCornerShape(28.dp)

/** Kartu netral default: abu-krem muda di atas latar putih (tanpa bayangan, tanpa garis). */
@Composable
fun FlatCard(
    modifier: Modifier = Modifier,
    color: Color = Tok.Surface,
    border: Boolean = false,
    onClick: (() -> Unit)? = null,
    padding: PaddingValues = PaddingValues(18.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    // Kartu yang bisa diketuk sedikit mengecil saat ditekan (umpan balik fisik).
    val scale by animateFloatAsState(if (pressed && onClick != null) 0.97f else 1f, spring(stiffness = 600f), label = "kartu")
    var m = modifier.fillMaxWidth().graphicsLayer { scaleX = scale; scaleY = scale }.clip(CardShape).background(color)
    if (border) m = m.border(1.dp, Tok.Line, CardShape)
    if (onClick != null) m = m.clickable(interactionSource = interaction, indication = LocalIndication.current, onClick = onClick)
    CompositionLocalProvider(
        LocalCardColor provides color,
        LocalContentColor provides if (color == Tok.Anchor) Tok.OnAnchor else Tok.Ink,
    ) {
        Column(m.padding(padding), content = content)
    }
}

@Composable
fun ListCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) =
    FlatCard(modifier, padding = PaddingValues(vertical = 4.dp), content = content)

@Composable
fun RowDivider() {
    Box(Modifier.fillMaxWidth().padding(horizontal = 18.dp).height(1.dp).background(Tok.Line))
}

@Composable
fun ListRow(
    title: String,
    subtitle: String? = null,
    onClick: (() -> Unit)? = null,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        Modifier.fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leading != null) {
            leading()
            Spacer(Modifier.width(14.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = Tok.Ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (!subtitle.isNullOrBlank()) {
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = Tok.Ink3, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
        if (trailing != null) {
            Spacer(Modifier.width(10.dp))
            trailing()
        }
    }
}

@Composable
fun PillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    primary: Boolean = true,
    container: Color? = null,
    content: Color? = null,
    large: Boolean = false,
) {
    val bg = container ?: if (primary) Tok.Ink else Tok.Surface
    val fg = content ?: if (primary) Tok.OnInk else Tok.Ink
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.94f else 1f, spring(stiffness = 700f), label = "tombol")
    Row(
        modifier.graphicsLayer { scaleX = scale; scaleY = scale }.clip(CircleShape).background(bg)
            .clickable(interactionSource = interaction, indication = LocalIndication.current, onClick = onClick)
            .heightIn(min = if (large) 56.dp else 44.dp)
            .padding(horizontal = 20.dp, vertical = if (large) 16.dp else 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
    ) {
        if (icon != null) Icon(icon, null, tint = fg, modifier = Modifier.size(20.dp))
        Text(text, style = MaterialTheme.typography.labelLarge, color = fg)
    }
}

@Composable
fun Tag(text: String, bg: Color, fg: Color, modifier: Modifier = Modifier) {
    Text(
        text, style = MaterialTheme.typography.labelMedium, color = fg,
        maxLines = 1, overflow = TextOverflow.Ellipsis,
        modifier = modifier.clip(CircleShape).background(bg).padding(horizontal = 12.dp, vertical = 5.dp),
    )
}

@Composable
fun StatusChip(text: String, tone: Tone, modifier: Modifier = Modifier) = Tag(text, tone.strong, Tok.Ink, modifier)

@Composable
fun CountBadge(text: String) {
    Box(
        Modifier.defaultMinSize(minWidth = 28.dp, minHeight = 28.dp).clip(CircleShape).background(Tok.Ink)
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text, style = MaterialTheme.typography.labelLarge, color = Tok.OnInk) }
}

@Composable
fun ChoiceChip(text: String, selected: Boolean, color: Color = Tok.Ink, onClick: () -> Unit) {
    val fg = if (selected && color == Tok.Ink) Tok.OnInk else Tok.Ink
    Text(
        text, style = MaterialTheme.typography.labelLarge, color = fg, maxLines = 1,
        modifier = Modifier.clip(CircleShape).background(if (selected) color else Tok.Surface)
            .clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 10.dp),
    )
}

fun initials(s: String) = s.split(" ")
    .filter { it.isNotBlank() && it.first().isLetter() }
    .take(2).joinToString("") { it.first().uppercase() }
    .ifBlank { "MK" }

@Composable
fun Avatar(name: String, size: Dp = 40.dp, bg: Color = Tok.Card) {
    Box(Modifier.size(size).clip(CircleShape).background(bg), contentAlignment = Alignment.Center) {
        Text(initials(name), style = MaterialTheme.typography.labelLarge, color = Tok.Ink)
    }
}

@Composable
fun SectionTitle(text: String, trailing: String? = null, action: String? = null, onAction: (() -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
        if (trailing != null) CountBadge(trailing)
        if (action != null && onAction != null) {
            Text(
                action, style = MaterialTheme.typography.labelLarge, color = Tok.Ink,
                modifier = Modifier.clip(CircleShape).clickable(onClick = onAction).padding(horizontal = 10.dp, vertical = 8.dp),
            )
        }
    }
}

@Composable
fun ScreenTitle(title: String, subtitle: String? = null, actions: @Composable RowScope.() -> Unit = {}) {
    Row(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.displayLarge)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = Tok.Ink3)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically, content = actions)
    }
}

@Composable
fun CircleIconButton(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit,
    tint: Color = Tok.Ink,
    bg: Color = Tok.Surface,
    badge: Int = 0,
) {
    Box {
        Box(
            Modifier.size(48.dp).clip(CircleShape).background(bg).clickable(onClick = onClick),
            contentAlignment = Alignment.Center,
        ) { Icon(icon, description, tint = tint, modifier = Modifier.size(22.dp)) }
        if (badge > 0) {
            Text(
                if (badge > 99) "99+" else "$badge",
                style = MaterialTheme.typography.labelMedium, color = Tok.OnInk,
                modifier = Modifier.align(Alignment.TopEnd).offset(x = 6.dp, y = (-4).dp)
                    .clip(CircleShape).background(Tok.Ink).border(2.dp, Tok.Paper, CircleShape)
                    .padding(horizontal = 6.dp, vertical = 1.dp),
            )
        }
    }
}

@Composable
fun <T> Segmented(
    options: List<Pair<T, String>>,
    selected: T,
    modifier: Modifier = Modifier,
    fill: Boolean = false,
    onSelect: (T) -> Unit,
) {
    Row(
        modifier.then(if (fill) Modifier.fillMaxWidth() else Modifier)
            .clip(CircleShape).background(Tok.Surface).padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        options.forEach { (value, label) ->
            val sel = value == selected
            Text(
                label, style = MaterialTheme.typography.labelLarge, color = if (sel) Tok.OnInk else Tok.Ink2,
                maxLines = 1, textAlign = TextAlign.Center,
                modifier = (if (fill) Modifier.weight(1f) else Modifier)
                    .clip(CircleShape).background(if (sel) Tok.Ink else Color.Transparent)
                    .clickable { onSelect(value) }
                    .padding(horizontal = if (fill) 6.dp else 20.dp, vertical = 10.dp),
            )
        }
    }
}

@Composable
fun SearchField(value: String, onChange: (String) -> Unit, placeholder: String) {
    Row(
        Modifier.fillMaxWidth().clip(CircleShape).background(Tok.Surface).padding(horizontal = 18.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.Search, null, tint = Tok.Ink3, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        BasicTextField(
            value = value, onValueChange = onChange, singleLine = true,
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = Tok.Ink),
            cursorBrush = SolidColor(Tok.Ink),
            modifier = Modifier.weight(1f),
            decorationBox = { inner ->
                Box {
                    if (value.isEmpty()) Text(placeholder, style = MaterialTheme.typography.bodyLarge, color = Tok.Ink3)
                    inner()
                }
            },
        )
    }
}

@Composable
fun EmptyNote(text: String) {
    FlatCard(color = Tok.Surface) {
        Text(text, style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2)
    }
}

/** Momen "puncak" (Peak-End): dibuat jelas dan menyenangkan, ditemani Blek yang senang. */
@Composable
fun CelebrateCard(text: String) {
    FlatCard(color = Tok.Green) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Blek(Pose.Senang, 76.dp)
            Spacer(Modifier.width(12.dp))
            Text(text, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            Icon(Icons.Rounded.CheckCircle, null, tint = Tok.Ink, modifier = Modifier.size(22.dp))
        }
    }
}

/** Waktu sekarang yang diperbarui tiap [stepMs] selama composable terlihat. */
@Composable
fun rememberTicker(stepMs: Long): Long {
    var t by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(stepMs) {
        while (true) {
            t = System.currentTimeMillis()
            delay(stepMs)
        }
    }
    return t
}

/** Hitung mundur yang berdetak tiap detik, mis. "03:12:09". */
@Composable
fun LiveCountdown(targetMs: Long, style: TextStyle, color: Color = Tok.Ink, modifier: Modifier = Modifier) {
    val now = rememberTicker(1_000L)
    Text(countdownClock(targetMs - now), style = style, color = color, modifier = modifier)
}

fun shortLeft(from: ZonedDateTime, to: ZonedDateTime): String {
    val m = Duration.between(from, to).toMinutes()
    return when {
        m < 60 -> "${m.coerceAtLeast(0)} mnt"
        m < 1440 -> "${m / 60} jam"
        else -> "${m / 1440} hari"
    }
}

enum class Tab(val label: String, val icon: ImageVector) {
    Beranda("Beranda", Icons.Outlined.WbSunny),
    Agenda("Agenda", Icons.Outlined.CalendarMonth),
    Tugas("Tugas", Icons.Outlined.TaskAlt),
    Materi("Materi", Icons.Outlined.Book),
}

/** Pill hitam mengambang (ref "Today"); tombol AI pink di tengah supaya paling mudah dijangkau & dikenali. */
@Composable
fun FloatingNav(current: Tab, onSelect: (Tab) -> Unit, onAi: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier.clip(CircleShape).background(Tok.Anchor).padding(6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Tab.entries.forEachIndexed { i, tab ->
            if (i == 2) {
                Box(
                    Modifier.size(56.dp).clip(CircleShape).background(Tok.Pink).clickable(onClick = onAi),
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Rounded.AutoAwesome, "Asisten AI", tint = Tok.Ink, modifier = Modifier.size(26.dp)) }
            }
            val sel = tab == current
            // Pindah tab: latar putih & warna ikon bergeser halus, bukan lompat.
            val chip by animateColorAsState(if (sel) Tok.OnAnchor else Tok.Anchor, label = "tab")
            val tint by animateColorAsState(if (sel) Tok.Anchor else Tok.OnAnchorMuted, label = "ikon")
            Box(
                Modifier.size(52.dp).clip(CircleShape)
                    .background(chip)
                    .clickable { onSelect(tab) },
                contentAlignment = Alignment.Center,
            ) { Icon(tab.icon, tab.label, tint = tint) }
        }
    }
}

fun openUrl(ctx: Context, url: String) {
    runCatching {
        ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}

fun openLocalFile(ctx: Context, file: File) {
    val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.files", file)
    val mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(file.extension.lowercase()) ?: "*/*"
    val intent = Intent(Intent.ACTION_VIEW).setDataAndType(uri, mime)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { ctx.startActivity(intent) }
        .onFailure { Toast.makeText(ctx, "Tidak ada aplikasi untuk membuka file ini", Toast.LENGTH_SHORT).show() }
}
```

### `app/src/main/java/id/sinau/ui/CourseOverview.kt`
```kotlin
package id.sinau.ui

import androidx.compose.foundation.layout.*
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

### `app/src/main/java/id/sinau/ui/Format.kt`
```kotlin
package id.sinau.ui

import id.sinau.WIB
import id.sinau.data.Course
import id.sinau.data.Session
import id.sinau.data.Slot
import id.sinau.data.ScheduleChange
import id.sinau.data.Planner
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

val hm: DateTimeFormatter = DateTimeFormatter.ofPattern("HH.mm")
val idLocale: Locale = Locale.forLanguageTag("id-ID")
private val dMMM = DateTimeFormatter.ofPattern("d MMM", idLocale)

fun at(ms: Long): ZonedDateTime = Instant.ofEpochMilli(ms).atZone(WIB)

fun dayName(d: LocalDate, short: Boolean = false): String = d.dayOfWeek.getDisplayName(
    if (short) java.time.format.TextStyle.SHORT else java.time.format.TextStyle.FULL, idLocale,
)

fun dateLabel(d: LocalDate): String = d.format(dMMM)

fun countdown(from: ZonedDateTime, to: ZonedDateTime): String {
    val m = Duration.between(from, to).toMinutes()
    return when {
        m < 1 -> "sekarang"
        m < 60 -> "$m mnt lagi"
        m < 1440 -> "${m / 60} jam ${m % 60} mnt lagi"
        else -> "${m / 1440} hari lagi"
    }
}

fun whenText(t: ZonedDateTime, now: ZonedDateTime): String {
    val day = when (ChronoUnit.DAYS.between(now.toLocalDate(), t.toLocalDate())) {
        0L -> "hari ini"
        1L -> "besok"
        in 2L..6L -> dayName(t.toLocalDate())
        else -> dateLabel(t.toLocalDate())
    }
    return "$day ${t.format(hm)}"
}

fun dayLabel(t: ZonedDateTime, now: ZonedDateTime): String =
    when (ChronoUnit.DAYS.between(now.toLocalDate(), t.toLocalDate())) {
        0L -> "Hari ini"
        1L -> "Besok"
        else -> dayName(t.toLocalDate())
    }

fun agoText(ms: Long, now: ZonedDateTime): String {
    val m = Duration.between(Instant.ofEpochMilli(ms), now.toInstant()).toMinutes()
    return when {
        m < 1 -> "barusan"
        m < 60 -> "$m mnt lalu"
        m < 1440 -> "${m / 60} jam lalu"
        m < 2880 -> "kemarin"
        else -> dateLabel(at(ms).toLocalDate())
    }
}

/** [change] terisi kalau kuliah ini hasil perubahan jadwal minggu itu (pindah/tambahan). */
data class ClassItem(
    val course: Course,
    val slot: Slot,
    val start: ZonedDateTime,
    val end: ZonedDateTime,
    val change: ScheduleChange? = null,
)

private fun parseClock(s: String?): LocalTime? = s?.let { runCatching { LocalTime.parse(it.trim().take(5)) }.getOrNull() }

/**
 * Kuliah pada [date]: jadwal tetap ETHOL, lalu diterapkan perubahan per tanggal ([changes]):
 * batal/pindah menghapus kuliah asal, pindah/tambah menambah kuliah di tanggal tujuan.
 */
fun classesOn(
    date: LocalDate,
    slots: List<Slot>,
    byId: Map<Int, Course>,
    changes: List<ScheduleChange> = Planner.state.value.changes,
): List<ClassItem> {
    val ds = date.toString()
    val base = slots.filter { it.day == date.dayOfWeek.value }.mapNotNull { s ->
        val c = byId[s.courseId] ?: return@mapNotNull null
        val st = parseClock(s.start) ?: return@mapNotNull null
        val en = parseClock(s.end) ?: st.plusMinutes(100)
        ClassItem(c, s, date.atTime(st).atZone(WIB), date.atTime(en).atZone(WIB))
    }
    if (changes.isEmpty()) return base.sortedBy { it.start }
    val removed = changes.filter { (it.kind == "pindah" || it.kind == "batal") && it.date == ds }
    val kept = base.filterNot { ci ->
        removed.any { ch -> ch.courseId == ci.course.id && (ch.fromStart == null || ch.fromStart.take(5) == ci.slot.start.take(5)) }
    }
    val added = changes.filter { (it.kind == "pindah" && (it.newDate ?: it.date) == ds) || (it.kind == "tambah" && it.date == ds) }
        .mapNotNull { ch ->
            val c = byId[ch.courseId] ?: return@mapNotNull null
            val orig = slots.firstOrNull { it.courseId == ch.courseId && (ch.fromStart == null || it.start.take(5) == ch.fromStart.take(5)) }
            val st = parseClock(ch.newStart) ?: parseClock(orig?.start) ?: return@mapNotNull null
            val origLen = orig?.let { o ->
                val a = parseClock(o.start)
                val b = parseClock(o.end)
                if (a != null && b != null) Duration.between(a, b).toMinutes() else null
            } ?: 100L
            val en = parseClock(ch.newEnd) ?: st.plusMinutes(origLen)
            val slot = Slot(ch.courseId, date.dayOfWeek.value, st.toString(), en.toString(), ch.room ?: orig?.room)
            ClassItem(c, slot, date.atTime(st).atZone(WIB), date.atTime(en).atZone(WIB), ch)
        }
    return (kept + added).sortedBy { it.start }
}

fun nextClass(slots: List<Slot>, byId: Map<Int, Course>, now: ZonedDateTime): Pair<ClassItem?, Boolean> {
    for (d in 0L..7L) {
        val hit = classesOn(now.toLocalDate().plusDays(d), slots, byId).firstOrNull { it.end.isAfter(now) } ?: continue
        return hit to !hit.start.isAfter(now)
    }
    return null to false
}

fun nextClassOf(courseId: Int, d: AppData, now: ZonedDateTime): ClassItem? {
    for (i in 0L..7L) {
        val hit = classesOn(now.toLocalDate().plusDays(i), d.slots, d.byId)
            .firstOrNull { it.course.id == courseId && it.end.isAfter(now) }
        if (hit != null) return hit
    }
    return null
}

/** Beban harian = jumlah kuliah + deadline + ujian di tanggal itu. */
fun loadOn(date: LocalDate, d: AppData): Int =
    classesOn(date, d.slots, d.byId).size +
        d.tasks.count { t -> t.deadline?.let { at(it).toLocalDate() == date } == true } +
        d.exams.count { e -> e.start?.let { at(it).toLocalDate() == date } == true }

data class Attendance(val attended: Int, val total: Int) {
    val pct: Int? get() = if (total == 0) null else attended * 100 / total
}

fun attendanceOf(s: List<Session>) = Attendance(s.count { it.attended }, s.size)

/** Web ETHOL menghitung satu semester 16 pertemuan; kalau sesi yang dibuka sudah lebih banyak, pakai jumlah itu. */
const val PLANNED_MEETINGS = 16

/** Jatah absen: berapa kali lagi boleh tidak hadir sebelum kehadiran akhir di bawah [MIN_ATTENDANCE]%. */
data class Allowance(val allowed: Int, val used: Int) {
    val left: Int get() = allowed - used
}

fun allowanceOf(a: Attendance): Allowance {
    val planned = maxOf(PLANNED_MEETINGS, a.total)
    val mustAttend = (planned * MIN_ATTENDANCE + 99) / 100
    return Allowance(planned - mustAttend, a.total - a.attended)
}

fun allowanceText(al: Allowance): String = when {
    al.left > 1 -> "Masih boleh absen ${al.left}× sebelum di bawah $MIN_ATTENDANCE%"
    al.left == 1 -> "Tinggal 1× lagi boleh absen sebelum di bawah $MIN_ATTENDANCE%"
    al.left == 0 -> "Jatah absen habis. Jangan bolos lagi."
    else -> "Sudah lewat batas ${-al.left}× dari jatah absen"
}

/** Hitung mundur presisi detik: "2 hari 03:12:09" atau "03:12:09". */
fun countdownClock(leftMs: Long): String {
    if (leftMs <= 0) return "lewat"
    val s = leftMs / 1000
    val days = s / 86_400
    val clock = "%02d:%02d:%02d".format((s % 86_400) / 3600, (s % 3600) / 60, s % 60)
    return if (days > 0) "$days hari $clock" else clock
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
    val plain = if (Tok.dark) BlekColor.Terang else BlekColor.Hitam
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

### `app/src/main/java/id/sinau/ui/Motion.kt`
```kotlin
package id.sinau.ui

import android.os.SystemClock
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

/** Waktu (uptime) saat layar yang sedang tampil mulai dibuat. Disediakan Root untuk tiap layar. */
val LocalScreenStart = staticCompositionLocalOf { 0L }

/**
 * true hanya untuk elemen yang tampil saat layar baru dibuka. Elemen yang tersusun ulang karena
 * di-scroll keluar-masuk TIDAK dianimasikan lagi (supaya scroll tetap ringan).
 */
@Composable
fun rememberEntrance(): Boolean {
    val reduced = rememberReducedMotion()
    val start = LocalScreenStart.current
    return remember { !reduced && SystemClock.uptimeMillis() - start < 700 }
}

/**
 * Muncul sambil naik sedikit dan memudar, bergantian menurut [index].
 * Hanya untuk elemen yang tampil saat layar baru dibuka; elemen yang muncul karena digulir tidak dianimasikan.
 */
fun Modifier.appear(index: Int): Modifier = composed {
    val reduced = rememberReducedMotion()
    val start = LocalScreenStart.current
    val animate = remember { !reduced && SystemClock.uptimeMillis() - start < 700 }
    val p = remember { Animatable(if (animate) 0f else 1f) }
    if (animate) {
        LaunchedEffect(Unit) {
            delay(index.coerceIn(0, 8) * 45L)
            p.animateTo(1f, tween(380, easing = FastOutSlowInEasing))
        }
    }
    graphicsLayer {
        alpha = p.value
        translationY = (1f - p.value) * 22.dp.toPx()
    }
}

/** Pembungkus [appear] untuk isi item LazyColumn. */
@Composable
fun Appear(index: Int, content: @Composable () -> Unit) {
    Box(Modifier.appear(index)) { content() }
}

/** Angka yang menghitung naik ke nilainya (dan bergeser halus kalau nilainya berubah). */
@Composable
fun CountUpText(
    value: Int,
    style: TextStyle,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    prefix: String = "",
    suffix: String = "",
) {
    val entrance = rememberEntrance()
    val anim = remember { Animatable(if (entrance) 0f else value.toFloat()) }
    LaunchedEffect(value) {
        if (entrance) anim.animateTo(value.toFloat(), tween(750, easing = FastOutSlowInEasing))
        else anim.snapTo(value.toFloat())
    }
    Text("$prefix${anim.value.roundToInt()}$suffix", style = style, color = color, modifier = modifier)
}

/** Kotak abu dengan kilau bergerak, pengganti kartu selama data pertama dimuat. */
@Composable
fun Skeleton(modifier: Modifier = Modifier, height: Dp = 96.dp, shape: Shape = RoundedCornerShape(28.dp)) {
    val reduced = rememberReducedMotion()
    val x: State<Float> = if (reduced) {
        remember { mutableFloatStateOf(0.5f) }
    } else {
        rememberInfiniteTransition(label = "kilau").animateFloat(
            -0.6f, 1.6f, infiniteRepeatable(tween(1_300, easing = LinearEasing), RepeatMode.Restart), label = "x",
        )
    }
    Box(
        modifier.fillMaxWidth().height(height).clip(shape).drawBehind {
            val w = size.width
            val c = x.value
            drawRect(
                Brush.linearGradient(
                    listOf(Tok.Surface, Tok.CardMuted, Tok.Surface),
                    start = Offset(w * (c - 0.4f), 0f),
                    end = Offset(w * (c + 0.4f), size.height),
                ),
            )
        },
    )
}

/**
 * Perayaan hanya untuk perubahan yang dilihat langsung: kartu pernah tampil "terbuka" ([arm]),
 * lalu berubah jadi "selesai" ([consume] = true sekali). Membuka app saat sudah selesai tidak memicu confetti.
 */
object Celebrate {
    private val armed = mutableSetOf<String>()
    fun arm(key: String) { armed.add(key) }
    fun consume(key: String): Boolean = armed.remove(key)
}

private class Bit(val angle: Float, val speed: Float, val spin: Float, val color: Int, val w: Float, val h: Float)

/**
 * Ledakan confetti kecil di atas isi [content] (warna palet Sinau, tanpa garis).
 * Diputar sekali saat pertama tampil, kalau [play] true.
 */
@Composable
fun ConfettiBox(play: Boolean, modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    val reduced = rememberReducedMotion()
    val run = play && !reduced
    val t = remember { Animatable(if (run) 0f else 1f) }
    if (run) LaunchedEffect(Unit) { t.animateTo(1f, tween(1_400, easing = LinearEasing)) }
    val bits = remember {
        List(26) {
            Bit(
                angle = (-PI / 2 + (Random.nextFloat() - 0.5f) * PI * 1.4f).toFloat(),
                speed = 0.55f + Random.nextFloat() * 0.6f,
                spin = (Random.nextFloat() - 0.5f) * 720f,
                color = it % 3,
                w = 6f + Random.nextFloat() * 5f,
                h = 10f + Random.nextFloat() * 6f,
            )
        }
    }
    Box(modifier) {
        content()
        if (t.value < 1f) {
            val palette = listOf(Color(0xFFFF9ECB), Color(0xFF9CCFFF), Color(0xFF8EE3AC))
            Canvas(Modifier.fillMaxSize()) {
                val p = t.value
                val origin = Offset(size.width * 0.5f, size.height * 0.55f)
                val reach = size.minDimension * 0.9f
                bits.forEach { b ->
                    val d = reach * b.speed * (1f - (1f - p) * (1f - p))
                    val gravity = reach * 0.55f * p * p
                    val pos = Offset(origin.x + cos(b.angle) * d, origin.y + sin(b.angle) * d + gravity)
                    rotate(b.spin * p, pos) {
                        drawRect(
                            palette[b.color].copy(alpha = ((1f - p) * 1.6f).coerceIn(0f, 1f)),
                            topLeft = Offset(pos.x - b.w / 2, pos.y - b.h / 2),
                            size = Size(b.w * density / 2.5f, b.h * density / 2.5f),
                        )
                    }
                }
            }
        }
    }
}
```

### `app/src/main/java/id/sinau/ui/PresensiUi.kt`
```kotlin
package id.sinau.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.rounded.HowToReg
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.text.HtmlCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.sinau.data.Course
import id.sinau.data.etholFileUrl

/**
 * Tombol presensi 1-tap: mengirim presensi ke ETHOL persis seperti tombol di web.
 * Tidak pernah otomatis; selalu menunggu ketukanmu.
 */
@Composable
fun PresensiButton(vm: AppViewModel, course: Course, key: String?, modifier: Modifier = Modifier) {
    val busy by vm.presensiBusy.collectAsStateWithLifecycle()
    val mine = busy == course.id
    Row(
        modifier.fillMaxWidth().clip(CircleShape).background(Tok.Ink)
            .clickable(enabled = busy == null) { vm.submitPresensi(course.id, key) }
            .heightIn(min = 56.dp).padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
    ) {
        if (mine) CircularProgressIndicator(Modifier.size(20.dp), color = Tok.OnInk, strokeWidth = 2.dp)
        else Icon(Icons.Rounded.HowToReg, null, tint = Tok.OnInk, modifier = Modifier.size(22.dp))
        Text(if (mine) "Mengirim presensi…" else "Presensi sekarang", style = MaterialTheme.typography.labelLarge, color = Tok.OnInk)
    }
}

/** Kartu presensi kuliah pengganti (dibuka di luar jadwal; terdeteksi dari notif ETHOL). */
@Composable
fun PenggantiCard(vm: AppViewModel, course: Course, key: String?) {
    val ctx = LocalContext.current
    FlatCard(color = Tok.Green, padding = PaddingValues(20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Tag("PRESENSI DIBUKA · DI LUAR JADWAL", Tok.Ink, Tok.OnInk)
                Spacer(Modifier.height(12.dp))
                Text(course.nama, style = MaterialTheme.typography.headlineSmall)
                Text("Kemungkinan kuliah pengganti", style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2)
            }
            Blek(Pose.Panik, 80.dp)
        }
        Spacer(Modifier.height(16.dp))
        PresensiButton(vm, course, key)
        Spacer(Modifier.height(8.dp))
        PillButton(
            "Buka di ETHOL", icon = Icons.Rounded.Language, container = Tok.Card, content = Tok.Ink,
            modifier = Modifier.fillMaxWidth(),
            onClick = { openUrl(ctx, "https://ethol.pens.ac.id/mahasiswa/matakuliah/${course.id}") },
        )
    }
}

/** Kontrak kuliah/RPS yang wajib disetujui sebelum ETHOL menerima presensi. */
@Composable
fun KontrakDialog(p: KontrakPrompt, onAgree: () -> Unit, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val text = remember(p.kontrak.isi) {
        HtmlCompat.fromHtml(p.kontrak.isi.orEmpty(), HtmlCompat.FROM_HTML_MODE_COMPACT).toString().trim()
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Tok.Paper,
        shape = RoundedCornerShape(28.dp),
        title = {
            Column {
                Text("Kontrak kuliah", style = MaterialTheme.typography.titleLarge)
                Text(p.course.nama, style = MaterialTheme.typography.bodyMedium, color = Tok.Ink3)
            }
        },
        text = {
            Column(Modifier.heightIn(max = 380.dp).verticalScroll(rememberScrollState())) {
                Text(
                    "ETHOL meminta kontrak kuliah ini disetujui dulu sebelum presensi bisa dikirim.",
                    style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2,
                )
                Spacer(Modifier.height(12.dp))
                if (text.isNotBlank() && text != "-") {
                    Text(text, style = MaterialTheme.typography.bodyMedium, color = Tok.Ink)
                    Spacer(Modifier.height(12.dp))
                }
                p.kontrak.urlRps?.let { url ->
                    PillButton(
                        "Lihat RPS", icon = Icons.Outlined.Description, primary = false,
                        onClick = { openUrl(ctx, etholFileUrl(url)) },
                    )
                }
            }
        },
        confirmButton = { PillButton("Setuju & presensi", onClick = onAgree) },
        dismissButton = { PillButton("Nanti", onClick = onDismiss, primary = false) },
    )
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
                "Sinau v0.9 · bukan aplikasi resmi PENS", style = MaterialTheme.typography.labelMedium,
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

### `app/src/main/java/id/sinau/ui/Theme.kt`
```kotlin
package id.sinau.ui

import android.app.Activity
import android.content.Context
import android.content.res.Configuration
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import id.sinau.R

/** Satu set warna. Terang = latar putih + hitam sebagai jangkar; gelap = kebalikannya, pastel jadi blok tua. */
@Immutable
class Pal(
    val paper: Color, val surface: Color, val card: Color, val cardMuted: Color, val line: Color,
    val ink: Color, val ink2: Color, val ink3: Color, val onInk: Color, val onInkMuted: Color,
    val anchor: Color, val onAnchor: Color, val onAnchorMuted: Color,
    val green: Color, val greenSoft: Color, val greenInk: Color,
    val blue: Color, val blueSoft: Color, val blueInk: Color,
    val pink: Color, val pinkSoft: Color, val pinkInk: Color,
)

private val Light = Pal(
    paper = Color(0xFFFFFFFF), surface = Color(0xFFF5F3EF), card = Color(0xFFFFFFFF),
    cardMuted = Color(0xFFEBE7E0), line = Color(0xFFE6E2DB),
    ink = Color(0xFF121212), ink2 = Color(0xFF4A4640), ink3 = Color(0xFF6B665E),
    onInk = Color(0xFFFFFFFF), onInkMuted = Color(0xFF8F8A83),
    anchor = Color(0xFF121212), onAnchor = Color(0xFFFFFFFF), onAnchorMuted = Color(0xFF8F8A83),
    green = Color(0xFF8EE3AC), greenSoft = Color(0xFFDDF5E5), greenInk = Color(0xFF0E5A2E),
    blue = Color(0xFF9CCFFF), blueSoft = Color(0xFFDFEEFF), blueInk = Color(0xFF0B4A85),
    pink = Color(0xFFFF9ECB), pinkSoft = Color(0xFFFFE2EF), pinkInk = Color(0xFF8A1550),
)

private val Dark = Pal(
    paper = Color(0xFF141312), surface = Color(0xFF1F1E1C), card = Color(0xFF2B2927),
    cardMuted = Color(0xFF34312E), line = Color(0xFF34312E),
    ink = Color(0xFFF3F1EC), ink2 = Color(0xFFC9C4BC), ink3 = Color(0xFF9E978E),
    onInk = Color(0xFF141312), onInkMuted = Color(0xFF7A746C),
    anchor = Color(0xFF2B2927), onAnchor = Color(0xFFF3F1EC), onAnchorMuted = Color(0xFF9E978E),
    green = Color(0xFF1F4A32), greenSoft = Color(0xFF172820), greenInk = Color(0xFF8EE3AC),
    blue = Color(0xFF1E3A5A), blueSoft = Color(0xFF16212E), blueInk = Color(0xFF9CCFFF),
    pink = Color(0xFF58233F), pinkSoft = Color(0xFF2C1923), pinkInk = Color(0xFFFF9ECB),
)

enum class ThemeMode(val label: String) { Sistem("Ikuti HP"), Terang("Terang"), Gelap("Gelap") }

/**
 * Token warna. Semua dibaca lewat getter dari [dark] (state Compose), jadi mengganti tema
 * langsung mewarnai ulang semua layar tanpa membuka ulang app.
 * Kartu netral dibedakan lewat isi (Surface), bukan bayangan.
 */
object Tok {
    var mode by mutableStateOf(ThemeMode.Sistem)
        private set
    private var systemDark by mutableStateOf(false)
    val dark: Boolean get() = when (mode) {
        ThemeMode.Sistem -> systemDark
        ThemeMode.Terang -> false
        ThemeMode.Gelap -> true
    }
    private val p: Pal get() = if (dark) Dark else Light

    private fun prefs(ctx: Context) = ctx.getSharedPreferences("sinau_ui", Context.MODE_PRIVATE)

    /** Dipanggil di onCreate tiap Activity (Activity dibuat ulang saat mode gelap HP berubah). */
    fun load(ctx: Context) {
        systemDark = (ctx.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
        val saved = prefs(ctx).getString("tema", null)
        mode = ThemeMode.entries.firstOrNull { it.name == saved } ?: ThemeMode.Sistem
    }

    fun save(ctx: Context, m: ThemeMode) {
        mode = m
        prefs(ctx).edit().putString("tema", m.name).apply()
    }

    val Paper: Color get() = p.paper          // latar halaman
    val Surface: Color get() = p.surface      // kartu netral, kolom cari, chip, tombol bulat
    val Card: Color get() = p.card            // elemen di atas kartu atau blok berwarna
    val CardMuted: Color get() = p.cardMuted  // track grafik, sel kosong, tag netral
    val Line: Color get() = p.line
    val Ink: Color get() = p.ink
    val Ink2: Color get() = p.ink2
    val Ink3: Color get() = p.ink3
    val OnInk: Color get() = p.onInk          // teks/ikon di atas latar Ink (tombol utama, tag hitam)
    val OnInkMuted: Color get() = p.onInkMuted
    /** Kartu besar "jangkar" (ringkasan AI, alarm, bilah navigasi): hitam di mode terang, abu tua di mode gelap. */
    val Anchor: Color get() = p.anchor
    val OnAnchor: Color get() = p.onAnchor
    val OnAnchorMuted: Color get() = p.onAnchorMuted

    val Green: Color get() = p.green          // aman · selesai · hadir
    val GreenSoft: Color get() = p.greenSoft
    val GreenInk: Color get() = p.greenInk

    val Blue: Color get() = p.blue            // info · kuliah · sedang
    val BlueSoft: Color get() = p.blueSoft
    val BlueInk: Color get() = p.blueInk

    val Pink: Color get() = p.pink            // mendesak · padat · ujian
    val PinkSoft: Color get() = p.pinkSoft
    val PinkInk: Color get() = p.pinkInk
}

enum class Tone {
    Neutral, Green, Blue, Pink;

    val soft: Color get() = when (this) {
        Neutral -> Tok.CardMuted
        Green -> Tok.GreenSoft
        Blue -> Tok.BlueSoft
        Pink -> Tok.PinkSoft
    }
    val strong: Color get() = when (this) {
        Neutral -> Tok.CardMuted
        Green -> Tok.Green
        Blue -> Tok.Blue
        Pink -> Tok.Pink
    }
    val ink: Color get() = when (this) {
        Neutral -> Tok.Ink2
        Green -> Tok.GreenInk
        Blue -> Tok.BlueInk
        Pink -> Tok.PinkInk
    }
}

val Jakarta = FontFamily(
    Font(R.font.plus_jakarta_sans_regular, FontWeight.Normal),
    Font(R.font.plus_jakarta_sans_bold, FontWeight.Bold),
)

private fun style(size: Int, line: Int, bold: Boolean, track: Double = 0.0) = TextStyle(
    fontFamily = Jakarta,
    fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
    fontSize = size.sp, lineHeight = line.sp, letterSpacing = track.sp,
)

val SinauType = Typography(
    displayLarge = style(40, 44, true, -1.4),
    headlineSmall = style(22, 30, true, -0.3),
    titleLarge = style(22, 28, true, -0.4),
    titleMedium = style(16, 22, true, -0.1),
    bodyLarge = style(16, 24, false),
    bodyMedium = style(14, 20, false),
    labelLarge = style(14, 18, true),
    labelMedium = style(12, 16, false),
)

@Composable
fun SinauTheme(content: @Composable () -> Unit) {
    val dark = Tok.dark
    // Ikon status bar & navigasi ikut tema (gelap di latar terang, terang di latar gelap).
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !dark
                isAppearanceLightNavigationBars = !dark
            }
        }
    }
    val base = if (dark) darkColorScheme() else lightColorScheme()
    MaterialTheme(
        colorScheme = base.copy(
            primary = Tok.Ink, onPrimary = Tok.OnInk,
            secondary = Tok.Ink2, onSecondary = Tok.OnInk,
            background = Tok.Paper, onBackground = Tok.Ink,
            surface = Tok.Paper, onSurface = Tok.Ink,
            surfaceVariant = Tok.Surface, onSurfaceVariant = Tok.Ink2,
            surfaceTint = Color.Transparent,
            outline = Tok.Line, outlineVariant = Tok.Line,
            error = Tok.PinkInk,
            surfaceContainerLowest = Tok.Paper, surfaceContainerLow = Tok.Surface, surfaceContainer = Tok.Surface,
            surfaceContainerHigh = Tok.CardMuted, surfaceContainerHighest = Tok.CardMuted,
            inverseSurface = Tok.Ink, inverseOnSurface = Tok.OnInk,
        ),
        typography = SinauType,
        shapes = Shapes(
            small = RoundedCornerShape(14.dp),
            medium = RoundedCornerShape(20.dp),
            large = RoundedCornerShape(28.dp),
        ),
    ) {
        // App tidak memakai Surface/Scaffold, jadi warna teks & ikon bawaan harus diset sendiri
        // (bawaannya hitam → tak terlihat di mode gelap).
        CompositionLocalProvider(LocalContentColor provides Tok.Ink, content = content)
    }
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

### `app/src/main/java/id/sinau/ui/TodoUi.kt`
```kotlin
package id.sinau.ui

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZonedDateTime

/** Satu baris to-do: manual (buatan pengguna/AI) atau otomatis (tugas ETHOL mendekati deadline, presensi hari ini). */
data class TodoItem(
    val key: String,
    val title: String,
    val sub: String?,
    val due: Long?,
    val done: Boolean,
    val auto: Boolean,
    val todoId: String? = null,
    val taskId: Int? = null,
)

private const val DAY_MS = 86_400_000L

fun todoItems(d: AppData, now: ZonedDateTime): List<TodoItem> {
    val nowMs = now.toInstant().toEpochMilli()
    val today = now.toLocalDate()
    val manual = d.todos.map { t ->
        TodoItem(
            "m:${t.id}", t.title,
            listOfNotNull(
                t.courseId?.let { d.byId[it]?.nama },
                t.due?.let { whenText(at(it), now) },
                if (t.alarm && t.due != null) "⏰" else null,
            ).joinToString(" · ").ifBlank { t.note },
            t.due, t.done, false, todoId = t.id,
        )
    }
    val tasks = d.tasks.filter { t ->
        val dl = t.deadline
        t.submittedAt == null && t.grade == null && dl != null && dl > nowMs && dl - nowMs < 3 * DAY_MS
    }.map { t ->
        val key = "t:${t.id}"
        TodoItem(key, "Kumpulkan: ${t.title}", "${d.byId[t.courseId]?.nama.orEmpty()} · ${whenText(at(t.deadline ?: nowMs), now)}",
            t.deadline, key in d.autoDone, true, taskId = t.id)
    }
    val presensi = classesOn(today, d.slots, d.byId).filter { it.end.toInstant().toEpochMilli() > nowMs - 2 * 3_600_000L }.map { c ->
        val key = "p:${c.course.id}@$today"
        val attended = d.sessionsByCourse[c.course.id].orEmpty().any { s -> s.attended && at(s.time).toLocalDate() == today }
        TodoItem(key, "Presensi ${c.course.nama}", "${c.start.format(hm)}–${c.end.format(hm)}" + (c.slot.room?.let { " · $it" } ?: ""),
            c.start.toInstant().toEpochMilli(), attended || key in d.autoDone, true)
    }
    return (manual.filter { !it.done || (it.due ?: 0L) > nowMs - DAY_MS } + tasks + presensi)
        .sortedWith(compareBy({ it.done }, { it.due ?: Long.MAX_VALUE }))
}

/** Kartu to-do. [max] membatasi jumlah baris (Beranda); null = semua (layar Tugas). */
@Composable
fun TodoCard(vm: AppViewModel, nav: Nav, items: List<TodoItem>, max: Int?, onAll: (() -> Unit)? = null) {
    var adding by remember { mutableStateOf(false) }
    if (adding) AddTodoDialog(vm, nav) { adding = false }
    val open = items.count { !it.done }
    val shown = if (max != null) items.filter { !it.done }.take(max) else items
    FlatCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("To-do", style = MaterialTheme.typography.titleMedium)
                Text(
                    if (open == 0) "Semua beres." else "$open belum selesai · otomatis + buatanmu",
                    style = MaterialTheme.typography.labelMedium, color = Tok.Ink3,
                )
            }
            PillButton("Tambah", onClick = { adding = true }, icon = Icons.Rounded.Add, primary = true)
        }
        if (shown.isNotEmpty()) Spacer(Modifier.height(8.dp))
        shown.forEach { item ->
            val tid = item.todoId
            TodoRow(
                item,
                onToggle = { if (tid != null) vm.toggleTodo(tid) else vm.toggleAutoTodo(item.key) },
                onOpen = { item.taskId?.let { nav.task(it) } },
                onDelete = if (tid != null) ({ vm.deleteTodo(tid) }) else null,
            )
        }
        if (max != null && open > max && onAll != null) {
            Spacer(Modifier.height(4.dp))
            Text(
                "Lihat semua ($open)", style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.clip(CircleShape).clickable(onClick = onAll).padding(vertical = 8.dp, horizontal = 4.dp),
            )
        }
    }
}

@Composable
private fun TodoRow(item: TodoItem, onToggle: () -> Unit, onOpen: () -> Unit, onDelete: (() -> Unit)?) {
    // Centang: lingkaran terisi + memantul sedikit (sekali, tidak berulang).
    val fill by animateColorAsState(if (item.done) Tok.Ink else Tok.Card, label = "centang")
    val bounce by animateFloatAsState(if (item.done) 1f else 0.9f, spring(dampingRatio = 0.4f, stiffness = 500f), label = "pantul")
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable(onClick = onOpen).padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(28.dp).graphicsLayer { scaleX = bounce; scaleY = bounce }.clip(CircleShape).background(fill)
                .border(2.dp, Tok.Ink, CircleShape).clickable(onClick = onToggle),
            contentAlignment = Alignment.Center,
        ) { if (item.done) Icon(Icons.Rounded.Check, "Selesai", tint = Tok.OnInk, modifier = Modifier.size(16.dp)) }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                item.title, style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis,
                color = if (item.done) Tok.Ink3 else Tok.Ink,
                textDecoration = if (item.done) TextDecoration.LineThrough else null,
            )
            val sub = listOfNotNull(if (item.auto) "otomatis" else null, item.sub?.takeIf { it.isNotBlank() }).joinToString(" · ")
            if (sub.isNotBlank()) Text(sub, style = MaterialTheme.typography.labelMedium, color = Tok.Ink3, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (onDelete != null && item.done) {
            Box(Modifier.size(32.dp).clip(CircleShape).clickable(onClick = onDelete), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Close, "Hapus", tint = Tok.Ink3, modifier = Modifier.size(18.dp))
            }
        }
    }
}

/** Tambah to-do manual. "Pakai AI" membuka chat untuk mengisi dari teks, foto, atau suara (tetap lewat persetujuan). */
@Composable
fun AddTodoDialog(vm: AppViewModel, nav: Nav, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val d = vm.data.value
    var title by remember { mutableStateOf("") }
    var course by remember { mutableStateOf<Int?>(vm.currentCourseId()) }
    var date by remember { mutableStateOf<LocalDate?>(null) }
    var time by remember { mutableStateOf(LocalTime.of(23, 59)) }
    var alarm by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Tok.Paper,
        title = { Text("To-do baru", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column {
                BasicTextField(
                    value = title, onValueChange = { title = it }, maxLines = 3,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = Tok.Ink), cursorBrush = SolidColor(Tok.Ink),
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Tok.Surface).padding(14.dp),
                    decorationBox = { inner ->
                        Box {
                            if (title.isEmpty()) Text("Mis. Kumpul laporan praktikum 3", style = MaterialTheme.typography.bodyLarge, color = Tok.Ink3)
                            inner()
                        }
                    },
                )
                Spacer(Modifier.height(12.dp))
                Text("Matkul", style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.height(6.dp))
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ChoiceChip("Tanpa", course == null) { course = null }
                    d.courses.forEach { c -> ChoiceChip(c.nama.take(22), course == c.id) { course = c.id } }
                }
                Spacer(Modifier.height(12.dp))
                Text("Tenggat", style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.height(6.dp))
                val today = LocalDate.now(id.sinau.WIB)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ChoiceChip("Tanpa", date == null) { date = null }
                    ChoiceChip("Hari ini", date == today) { date = today }
                    ChoiceChip("Besok", date == today.plusDays(1)) { date = today.plusDays(1) }
                    ChoiceChip(
                        date?.takeIf { it != today && it != today.plusDays(1) }?.let { "${dayName(it, short = true)} ${dateLabel(it)}" } ?: "Pilih…",
                        date != null && date != today && date != today.plusDays(1),
                    ) {
                        val base = date ?: today
                        DatePickerDialog(ctx, { _, y, m, dd -> date = LocalDate.of(y, m + 1, dd) }, base.year, base.monthValue - 1, base.dayOfMonth).show()
                    }
                }
                if (date != null) {
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "Jam ${"%02d.%02d".format(time.hour, time.minute)}", style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.clip(CircleShape).background(Tok.Surface)
                                .clickable { TimePickerDialog(ctx, { _, h, mm -> time = LocalTime.of(h, mm) }, time.hour, time.minute, true).show() }
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                        )
                        Spacer(Modifier.weight(1f))
                        Text("Alarm", style = MaterialTheme.typography.labelLarge)
                        Spacer(Modifier.width(6.dp))
                        Switch(
                            checked = alarm, onCheckedChange = { alarm = it },
                            colors = SwitchDefaults.colors(checkedThumbColor = Tok.OnInk, checkedTrackColor = Tok.Ink),
                        )
                    }
                }
                Spacer(Modifier.height(14.dp))
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Tok.PinkSoft).clickable {
                        onDismiss()
                        nav.ai("Aku mau menambah to-do. Aku akan tempel pengumuman, kirim foto, atau ketik tugasnya; usulkan to-do-nya ya.")
                    }.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.AutoAwesome, null, tint = Tok.PinkInk, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "Pakai AI: dari pengumuman WA, foto, atau suara",
                        style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f),
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val due = date?.atTime(time)?.atZone(id.sinau.WIB)?.toInstant()?.toEpochMilli()
                vm.addTodo(title, course, due, alarm)
                onDismiss()
            }, enabled = title.isNotBlank()) { Text("Simpan", color = if (title.isNotBlank()) Tok.Ink else Tok.Ink3) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal", color = Tok.Ink2) } },
    )
}
```

### `app/src/main/java/id/sinau/ui/TugasScreen.kt`
```kotlin
package id.sinau.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.text.HtmlCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.sinau.WIB
import id.sinau.data.Course
import id.sinau.data.Task
import id.sinau.data.etholFileUrl
import id.sinau.data.fileNameOf
import java.time.DayOfWeek
import java.time.ZonedDateTime
import java.time.temporal.TemporalAdjusters
import kotlin.math.roundToInt

enum class TaskFilter(val label: String) { Belum("Belum"), Terkumpul("Terkumpul"), Dinilai("Dinilai") }

private const val DAY_MS = 86_400_000L

/** Skala yang sama dengan heatmap: hijau aman/selesai, biru ≤3 hari, pink ≤24 jam atau terlewat. */
fun taskTone(t: Task, nowMs: Long): Tone {
    val dl = t.deadline
    return when {
        t.submittedAt != null || t.grade != null -> Tone.Green
        dl == null -> Tone.Neutral
        dl - nowMs < DAY_MS -> Tone.Pink
        dl - nowMs < 3 * DAY_MS -> Tone.Blue
        else -> Tone.Green
    }
}

fun taskWhen(t: Task, now: ZonedDateTime): String {
    val nowMs = now.toInstant().toEpochMilli()
    val sub = t.submittedAt
    val dl = t.deadline
    return when {
        sub != null -> "Dikumpulkan ${whenText(at(sub), now)}"
        dl == null -> "Tanpa deadline"
        dl < nowMs -> "Terlewat · ${whenText(at(dl), now)}"
        else -> "${whenText(at(dl), now)} · ${shortLeft(now, at(dl))} lagi"
    }
}

/** Daftar kartu tugas. */
@Composable
fun TaskStack(list: List<Task>, d: AppData, now: ZonedDateTime, onOpen: (Task) -> Unit) {
    val nowMs = now.toInstant().toEpochMilli()
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        list.forEach { t -> TaskCard(t, d, now, nowMs) { onOpen(t) } }
    }
}

/**
 * Kartu tugas: strip kiri = urgensi (pink mendesak, hijau selesai, netral masih lama),
 * ikon & warna folder matkul, label sisa waktu, jumlah lampiran, lingkaran centang (kosong = belum).
 */
@Composable
fun TaskCard(t: Task, d: AppData, now: ZonedDateTime, nowMs: Long, onClick: () -> Unit) {
    val course = d.byId[t.courseId]
    val dl = t.deadline
    val done = t.submittedAt != null || t.grade != null
    val left = dl?.let { it - nowMs }
    val urgent = !done && left != null && left < DAY_MS
    val soon = !done && left != null && left < 3 * DAY_MS
    val strip = when {
        done -> Tok.Green
        soon -> Tok.Pink
        else -> Tok.CardMuted
    }
    val files = remember(t.fileUrls) { t.fileUrls.lines().count { it.isNotBlank() } }
    FlatCard(color = if (urgent) Tok.PinkSoft else Tok.Surface, onClick = onClick, padding = PaddingValues(0.dp)) {
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
            Box(Modifier.width(6.dp).fillMaxHeight().background(strip))
            Column(Modifier.weight(1f).padding(start = 14.dp, end = 16.dp, top = 14.dp, bottom = 14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (course != null) {
                        Box(
                            Modifier.size(26.dp).clip(CircleShape).background(CourseStyle.color(course).color),
                            contentAlignment = Alignment.Center,
                        ) { Icon(CourseStyle.icon(course).icon, null, modifier = Modifier.size(15.dp)) }
                        Spacer(Modifier.width(8.dp))
                    }
                    Text(
                        course?.nama ?: "Mata kuliah", style = MaterialTheme.typography.labelMedium, color = Tok.Ink2,
                        maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(8.dp))
                    val g = t.grade
                    when {
                        g != null -> Tag("Nilai ${g.roundToInt()}", Tok.GreenSoft, Tok.GreenInk)
                        t.submittedAt != null -> Tag("Terkumpul", Tok.GreenSoft, Tok.GreenInk)
                        dl == null -> {}
                        left != null && left < 0 -> Tag("Terlewat", Tok.Pink, Tok.Ink)
                        soon -> Tag(shortLeft(now, at(dl)) + " lagi", Tok.Pink, Tok.Ink)
                        else -> Tag(shortLeft(now, at(dl)) + " lagi", Tok.CardMuted, Tok.Ink2)
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(t.title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Schedule, null, tint = Tok.Ink3, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(
                        taskWhen(t, now), style = MaterialTheme.typography.labelMedium, color = Tok.Ink2,
                        maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
                    )
                    if (files > 0) {
                        Icon(Icons.Rounded.AttachFile, "Lampiran", tint = Tok.Ink3, modifier = Modifier.size(14.dp))
                        Text("$files", style = MaterialTheme.typography.labelMedium, color = Tok.Ink3)
                        Spacer(Modifier.width(10.dp))
                    }
                    if (done) {
                        Box(Modifier.size(26.dp).clip(CircleShape).background(Tok.Ink), contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.Check, "Terkumpul", tint = Tok.OnInk, modifier = Modifier.size(16.dp))
                        }
                    } else {
                        Box(Modifier.size(26.dp).border(2.dp, Tok.Ink, CircleShape))
                    }
                }
            }
        }
    }
}

@Composable
fun TugasScreen(vm: AppViewModel, nav: Nav) {
    val d by vm.data.collectAsStateWithLifecycle()
    val now by vm.now.collectAsStateWithLifecycle()
    var filter by rememberSaveable { mutableStateOf(TaskFilter.Belum) }
    val nowMs = now.toInstant().toEpochMilli()
    val groups = remember(d, now) {
        mapOf(
            TaskFilter.Belum to d.tasks
                .filter { it.submittedAt == null && it.grade == null && (it.deadline ?: Long.MAX_VALUE) > nowMs - 30 * DAY_MS }
                .sortedWith(compareBy<Task> { (it.deadline ?: Long.MAX_VALUE) < nowMs }.thenBy { it.deadline ?: Long.MAX_VALUE }),
            TaskFilter.Terkumpul to d.tasks.filter { it.submittedAt != null && it.grade == null }.sortedByDescending { it.submittedAt ?: 0L },
            TaskFilter.Dinilai to d.tasks.filter { it.grade != null }.sortedByDescending { it.deadline ?: 0L },
        )
    }
    val week = remember(d, now) {
        val monday = now.toLocalDate().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val ws = monday.atStartOfDay(WIB).toInstant().toEpochMilli()
        val we = monday.plusDays(7).atStartOfDay(WIB).toInstant().toEpochMilli()
        d.tasks.filter { (it.deadline ?: -1L) in ws until we }
    }
    val list = groups[filter].orEmpty()

    LazyColumn(
        modifier = Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item { ScreenTitle("Tugas", "${groups[TaskFilter.Belum].orEmpty().size} belum dikumpulkan") }
        item { TodoCard(vm, nav, todoItems(d, now), max = null) }
        item {
            val done = week.count { it.submittedAt != null }
            FlatCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Target minggu ini", style = MaterialTheme.typography.titleMedium)
                        Text(
                            if (week.isEmpty()) "Tidak ada deadline minggu ini" else "$done dari ${week.size} tugas selesai",
                            style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2,
                        )
                    }
                    if (week.isNotEmpty()) Text("${done * 100 / week.size}%", style = MaterialTheme.typography.titleLarge)
                }
                Spacer(Modifier.height(12.dp))
                ProgressSegments(done, week.size, Tok.Green, Tok.CardMuted, height = 12.dp)
            }
        }
        item {
            Segmented(TaskFilter.entries.map { it to "${it.label} ${groups[it].orEmpty().size}" }, filter, fill = true) { filter = it }
        }
        if (filter == TaskFilter.Dinilai) {
            val graded = list.filter { it.grade != null }.sortedBy { it.deadline ?: 0L }.takeLast(8)
            if (graded.size >= 2) item { GradeCard(graded, d) }
        }
        item {
            when {
                list.isNotEmpty() -> TaskStack(list, d, now) { nav.task(it.id) }
                filter == TaskFilter.Belum -> CelebrateCard("Tidak ada tugas yang menunggu.")
                filter == TaskFilter.Terkumpul -> EmptyNote("Tidak ada kiriman yang menunggu nilai.")
                else -> EmptyNote("Belum ada tugas yang dinilai.")
            }
        }
    }
}

@Composable
private fun GradeCard(graded: List<Task>, d: AppData) {
    FlatCard {
        Text("Nilai terbaru", style = MaterialTheme.typography.titleMedium)
        Text(
            "rata-rata ${graded.mapNotNull { it.grade }.average().roundToInt()}",
            style = MaterialTheme.typography.labelMedium, color = Tok.Ink3,
        )
        Spacer(Modifier.height(14.dp))
        BarChart(
            values = graded.map { (it.grade ?: 0.0).toFloat() },
            labels = graded.map { initials(d.byId[it.courseId]?.nama ?: "-") },
            fill = Tok.Blue, highlight = graded.lastIndex, highlightFill = Tok.Pink,
            height = 110.dp, maxValue = 100f, valueText = { it.roundToInt().toString() },
        )
    }
}

/** Baris ringkas (dipakai di daftar padat). */
@Composable
fun TaskListRow(t: Task, course: Course?, now: ZonedDateTime, onClick: () -> Unit) {
    ListRow(t.title, course?.nama, onClick = onClick, trailing = {
        StatusChip(taskWhen(t, now).substringBefore(" · "), taskTone(t, now.toInstant().toEpochMilli()))
    })
}

@Composable
fun TaskDetailScreen(vm: AppViewModel, nav: Nav, taskId: Int) {
    val ctx = LocalContext.current
    val d by vm.data.collectAsStateWithLifecycle()
    val now by vm.now.collectAsStateWithLifecycle()
    val t = d.tasks.firstOrNull { it.id == taskId }
    if (t == null) {
        Column(Modifier.fillMaxSize().statusBarsPadding().padding(16.dp)) {
            CircleIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Kembali", nav.pop)
            Spacer(Modifier.height(12.dp))
            EmptyNote("Tugas tidak ditemukan.")
        }
        return
    }
    val c = d.byId[t.courseId]
    val nowMs = now.toInstant().toEpochMilli()
    val tone = taskTone(t, nowMs)
    val desc = remember(t.description) {
        t.description?.let { HtmlCompat.fromHtml(it, HtmlCompat.FROM_HTML_MODE_COMPACT).toString().trim() }.orEmpty()
    }
    val files = remember(t.fileUrls) { t.fileUrls.lines().filter { it.isNotBlank() }.map(::etholFileUrl) }
    val webUrl = "https://ethol.pens.ac.id/mahasiswa/matakuliah/${t.courseId}/tugas"

    LazyColumn(
        modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item { CircleIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Kembali", nav.pop) }
        item {
            FlatCard(color = tone.strong, padding = PaddingValues(22.dp)) {
                Text(
                    c?.nama.orEmpty(), style = MaterialTheme.typography.labelLarge, color = Tok.Ink2,
                    modifier = Modifier.clickable { nav.course(t.courseId, CourseTab.Tugas) },
                )
                Spacer(Modifier.height(6.dp))
                Text(t.title, style = MaterialTheme.typography.headlineSmall)
                Spacer(Modifier.height(16.dp))
                val dl = t.deadline
                val sub = t.submittedAt
                when {
                    sub != null -> Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.CheckCircle, null, tint = Tok.Ink, modifier = Modifier.size(28.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Terkumpul ${whenText(at(sub), now)}", style = MaterialTheme.typography.titleMedium)
                    }
                    dl != null && dl > nowMs -> {
                        // ≤ 3 hari: hitung mundur detik demi detik supaya terasa mendesak.
                        if (dl - nowMs < 3 * DAY_MS) LiveCountdown(dl, MaterialTheme.typography.displayLarge)
                        else Text("${shortLeft(now, at(dl))} lagi", style = MaterialTheme.typography.displayLarge)
                        Text("Deadline ${whenText(at(dl), now)}", style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2)
                    }
                    dl != null -> {
                        Text("Terlewat", style = MaterialTheme.typography.displayLarge)
                        Text("Deadline ${whenText(at(dl), now)}", style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2)
                    }
                    else -> Text("Tanpa deadline", style = MaterialTheme.typography.titleMedium)
                }
                t.grade?.let {
                    Spacer(Modifier.height(12.dp))
                    Tag("Nilai ${it.roundToInt()}", Tok.Ink, Tok.OnInk)
                }
            }
        }
        if (desc.isNotBlank()) {
            item {
                FlatCard {
                    Text("Instruksi", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(6.dp))
                    Text(desc, style = MaterialTheme.typography.bodyLarge, color = Tok.Ink2)
                }
            }
        }
        if (files.isNotEmpty()) {
            item { SectionTitle("Lampiran dosen", files.size.toString()) }
            item {
                ListCard {
                    files.forEachIndexed { i, url ->
                        if (i > 0) RowDivider()
                        FileRow(fileNameOf(url), null, url, "tugas/${t.id}", vm, nav)
                    }
                }
            }
        }
        t.submissionFile?.let { f ->
            item {
                FlatCard(color = Tok.GreenSoft) {
                    Text("Kirimanmu", style = MaterialTheme.typography.labelLarge, color = Tok.GreenInk)
                    Text(fileNameOf(etholFileUrl(f)), style = MaterialTheme.typography.bodyLarge)
                }
            }
        }
        t.lecturerNote?.let { note ->
            item {
                FlatCard(color = Tok.BlueSoft) {
                    Text("Catatan dosen", style = MaterialTheme.typography.labelLarge, color = Tok.BlueInk)
                    Spacer(Modifier.height(4.dp))
                    Text(note, style = MaterialTheme.typography.bodyLarge)
                }
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                PillButton(
                    if (t.submittedAt != null) "Ganti kiriman di ETHOL" else "Kumpulkan di ETHOL",
                    onClick = { openUrl(ctx, webUrl) }, icon = Icons.Rounded.Upload,
                    modifier = Modifier.fillMaxWidth(), large = true,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    PillButton(
                        "Tanya AI", icon = Icons.Rounded.AutoAwesome, container = Tok.Pink, content = Tok.Ink,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            nav.ai("Bantu aku mengerjakan tugas \"${t.title}\" (${c?.nama ?: "-"}). Jelaskan langkah-langkahnya dan susun jadwal pengerjaan sebelum deadline.")
                        },
                    )
                    PillButton(
                        "Catatan", icon = Icons.Rounded.Edit, primary = false,
                        modifier = Modifier.weight(1f), onClick = { nav.editor(null, t.courseId) },
                    )
                }
                Text(
                    "Kumpul langsung dari app menyusul setelah HAR kumpul tugas tersedia.",
                    style = MaterialTheme.typography.labelMedium, color = Tok.Ink3,
                )
            }
        }
    }
}
```

### `app/src/main/java/id/sinau/ui/UjianScreen.kt`
```kotlin
package id.sinau.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.sinau.data.Exam
import id.sinau.data.etholFileUrl
import id.sinau.data.fileNameOf

/**
 * Mode ujian: semua yang dibutuhkan saat UTS/UAS dalam satu layar —
 * hitung mundur, presensi ujian, soal, ruang ujian, upload jawaban, dan checklist.
 */
@Composable
fun ExamScreen(vm: AppViewModel, nav: Nav, examId: Int) {
    val ctx = LocalContext.current
    val d by vm.data.collectAsStateWithLifecycle()
    val live by vm.examLive.collectAsStateWithLifecycle()
    val tick by vm.checklistTick.collectAsStateWithLifecycle()
    val nowMs = rememberTicker(1_000L)
    val e = d.exams.firstOrNull { it.id == examId }
    var pendingUpload by remember { mutableStateOf<Uri?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> pendingUpload = uri }

    LaunchedEffect(examId, e != null) { if (e != null) vm.loadExam(e) }

    if (e == null) {
        Column(Modifier.fillMaxSize().statusBarsPadding().padding(16.dp)) {
            CircleIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Kembali", nav.pop)
            Spacer(Modifier.height(12.dp))
            MascotNote("Data ujian tidak ditemukan. Tarik sinkron di Beranda.", Pose.Panik)
        }
        return
    }
    val course = vm.courseForExam(e)
    val name = d.byId[e.courseId]?.nama ?: "Ujian"
    val label = if (e.jenis == 2) "UAS" else "UTS"
    val start = e.start
    val end = e.end
    val started = start != null && nowMs >= start
    val ended = end != null && nowMs > end
    val phase = when {
        ended -> "Selesai"
        started -> "Berlangsung"
        else -> "Belum dimulai"
    }
    val checklist = remember(examId, tick) { vm.checklist(examId) }

    LazyColumn(
        modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircleIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Kembali", nav.pop)
                Spacer(Modifier.weight(1f))
                CircleIconButton(Icons.Rounded.Refresh, "Muat ulang", { vm.loadExam(e) })
            }
        }
        item {
            FlatCard(color = if (started && !ended) Tok.Pink else Tok.Blue, padding = PaddingValues(22.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Tag("Mode $label", Tok.Ink, Tok.OnInk)
                            Tag(phase, Tok.Card, Tok.Ink)
                        }
                        Spacer(Modifier.height(10.dp))
                        Text(name, style = MaterialTheme.typography.headlineSmall)
                        Text(
                            listOfNotNull(
                                start?.let { "${dayName(at(it).toLocalDate())}, ${dateLabel(at(it).toLocalDate())} ${at(it).format(hm)}" },
                                end?.let { "s.d. ${at(it).format(hm)}" },
                                e.room,
                            ).joinToString(" · "),
                            style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2,
                        )
                    }
                    Blek(if (started && !ended) Pose.Panik else Pose.Mikir, 64.dp)
                }
                Spacer(Modifier.height(16.dp))
                when {
                    start != null && !started -> {
                        Text("Mulai dalam", style = MaterialTheme.typography.labelLarge, color = Tok.Ink2)
                        Text(countdownClock(start - nowMs), style = MaterialTheme.typography.displayLarge)
                    }
                    end != null && !ended -> {
                        Text("Sisa waktu", style = MaterialTheme.typography.labelLarge, color = Tok.Ink2)
                        Text(countdownClock(end - nowMs), style = MaterialTheme.typography.displayLarge)
                    }
                    else -> Text("Ujian sudah selesai.", style = MaterialTheme.typography.titleMedium)
                }
            }
        }

        if (live.loading) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(Modifier.size(18.dp), color = Tok.Ink, strokeWidth = 2.dp)
                    Spacer(Modifier.width(10.dp))
                    Text("Mengecek presensi, soal, dan jawaban di ETHOL…", style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2)
                }
            }
        }
        live.error?.let { err -> item { MascotNote("Gagal memuat: $err", Pose.Panik, Tok.PinkSoft) } }

        // 1. Presensi ujian
        item {
            val p = live.presensi
            FlatCard {
                Text("1 · Presensi ujian", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                when {
                    p != null && p.attended -> Row(verticalAlignment = Alignment.CenterVertically) {
                        Blek(Pose.Hadir, 64.dp)
                        Spacer(Modifier.width(10.dp))
                        Text("Presensi tercatat.", style = MaterialTheme.typography.bodyLarge)
                    }
                    p != null && p.open -> PresensiButton(vm, course, p.key)
                    else -> Text(
                        if (ended) "Ujian sudah selesai." else "Belum dibuka pengawas. Muat ulang saat ujian dimulai.",
                        style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2,
                    )
                }
            }
        }

        // 2. Soal + ruang ujian
        item {
            FlatCard {
                Text("2 · Soal & ruang ujian", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                val soal = live.soalUrl
                when {
                    soal == null -> Text(
                        if (live.loading) "…" else "Soal belum tersedia di ETHOL untuk ujian ini.",
                        style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2,
                    )
                    !started -> Text(
                        "Soal sudah diunggah dosen. Bisa dibuka saat ujian dimulai.",
                        style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2,
                    )
                    else -> PillButton(
                        "Buka soal", icon = Icons.Rounded.Description, modifier = Modifier.fillMaxWidth(), large = true,
                        onClick = { openMaterial(ctx, vm, nav, soal, "ujian/${e.id}", "Soal $label $name") },
                    )
                }
                e.url?.let { url ->
                    Spacer(Modifier.height(10.dp))
                    PillButton(
                        "Masuk ruang ujian", icon = Icons.Rounded.Videocam, container = Tok.Card, content = Tok.Ink,
                        modifier = Modifier.fillMaxWidth(), onClick = { openUrl(ctx, url) },
                    )
                    if (live.presensi?.attended != true) {
                        Text(
                            "Di web ETHOL, ruang ujian baru aktif setelah presensi.",
                            style = MaterialTheme.typography.labelMedium, color = Tok.Ink3,
                            modifier = Modifier.padding(top = 6.dp),
                        )
                    }
                }
            }
        }

        // 3. Jawaban
        item {
            val j = live.jawaban
            val used = j?.jumlahUpload ?: 0
            val left = (2 - used).coerceAtLeast(0)
            FlatCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("3 · Upload jawaban", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    Tag(if (left == 0) "Kesempatan habis" else "Sisa $left dari 2", if (left <= 1) Tok.Pink else Tok.Green, Tok.Ink)
                }
                Spacer(Modifier.height(8.dp))
                if (j != null && (j.tglUpload != null || j.urlJawaban != null)) {
                    FlatCard(color = Tok.Card, padding = PaddingValues(14.dp)) {
                        Text("Terkirim ${j.tglUploadIndonesia ?: j.tglUpload.orEmpty()}", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            if (j.terlambat == 1) "Status: terlambat" else "Status: tepat waktu",
                            style = MaterialTheme.typography.labelLarge, color = if (j.terlambat == 1) Tok.PinkInk else Tok.GreenInk,
                        )
                        Text(
                            j.nilaiText?.let { "Nilai: $it" } ?: "Belum dinilai",
                            style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2,
                        )
                        j.keterangan?.takeIf { it.isNotBlank() }?.let {
                            Text("Catatan dosen: $it", style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2)
                        }
                        j.urlJawaban?.let { url ->
                            Spacer(Modifier.height(8.dp))
                            PillButton(
                                "Lihat kirimanmu", primary = false,
                                onClick = { openMaterial(ctx, vm, nav, etholFileUrl(url), "ujian/${e.id}/jawaban", fileNameOf(url)) },
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                }
                if (left > 0) {
                    PillButton(
                        if (live.uploading) "Mengunggah…" else if (used > 0) "Ganti jawaban" else "Pilih file jawaban",
                        icon = Icons.Rounded.Upload, modifier = Modifier.fillMaxWidth(), large = true,
                        onClick = {
                            if (!live.uploading) picker.launch(
                                arrayOf(
                                    "application/pdf", "application/msword",
                                    "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                                    "application/vnd.ms-excel",
                                    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                                    "image/png", "image/jpeg", "application/zip",
                                )
                            )
                        },
                    )
                }
                Text(
                    "PDF, DOC/DOCX, XLS/XLSX, JPG/PNG, atau ZIP · maks. 20 MB · tiap upload menimpa file sebelumnya." +
                        if (ended) " Ujian sudah lewat; kiriman bisa ditandai terlambat." else "",
                    style = MaterialTheme.typography.labelMedium, color = Tok.Ink3, modifier = Modifier.padding(top = 8.dp),
                )
            }
        }

        // 4. Checklist
        item {
            FlatCard {
                val done = checklist.count { it.second }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Checklist", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    Tag("$done/${checklist.size}", Tok.CardMuted, Tok.Ink)
                }
                Spacer(Modifier.height(8.dp))
                checklist.forEach { (entry, checked) ->
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                            .clickable { vm.toggleChecklist(examId, entry) }.padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (checked) {
                            Box(Modifier.size(26.dp).clip(CircleShape).background(Tok.Ink), contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.Check, null, tint = Tok.OnInk, modifier = Modifier.size(16.dp))
                            }
                        } else {
                            Box(Modifier.size(26.dp).border(2.dp, Tok.Ink, CircleShape))
                        }
                        Spacer(Modifier.width(12.dp))
                        Text(entry, style = MaterialTheme.typography.bodyLarge, color = if (checked) Tok.Ink3 else Tok.Ink)
                    }
                }
                Spacer(Modifier.height(8.dp))
                AddItemField { vm.addChecklist(examId, it) }
            }
        }

        item {
            PillButton(
                "Belajar untuk $label ini bareng AI", icon = Icons.Rounded.AutoAwesome,
                container = Tok.Pink, content = Tok.Ink, modifier = Modifier.fillMaxWidth(),
                onClick = { nav.ai("Bantu aku belajar untuk $label $name: ringkas materi terpenting dari file materinya, lalu bikin 10 soal latihan beserta kunci jawaban.") },
            )
        }
    }

    pendingUpload?.let { uri ->
        AlertDialog(
            onDismissRequest = { pendingUpload = null },
            containerColor = Tok.Paper,
            shape = RoundedCornerShape(28.dp),
            title = { Text("Kirim jawaban?", style = MaterialTheme.typography.titleLarge) },
            text = {
                Text(
                    "Upload ke ETHOL dibatasi 2 kali per ujian dan menimpa kiriman sebelumnya. Pastikan file-nya sudah benar.",
                    style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2,
                )
            },
            confirmButton = { PillButton("Kirim", onClick = { vm.uploadJawaban(e, uri); pendingUpload = null }) },
            dismissButton = { PillButton("Batal", onClick = { pendingUpload = null }, primary = false) },
        )
    }
}

@Composable
private fun AddItemField(onAdd: (String) -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    Row(verticalAlignment = Alignment.CenterVertically) {
        BasicTextField(
            value = text, onValueChange = { text = it }, singleLine = true,
            textStyle = MaterialTheme.typography.bodyMedium.copy(color = Tok.Ink),
            cursorBrush = SolidColor(Tok.Ink),
            modifier = Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).background(Tok.Card)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            decorationBox = { inner ->
                Box {
                    if (text.isEmpty()) Text("Tambah item, mis. bawa KTM", style = MaterialTheme.typography.bodyMedium, color = Tok.Ink3)
                    inner()
                }
            },
        )
        Spacer(Modifier.width(8.dp))
        PillButton("Tambah", primary = false, onClick = {
            onAdd(text)
            text = ""
        })
    }
}
```

### `app/src/main/java/id/sinau/AlarmActivity.kt`
```kotlin
package id.sinau

import android.app.KeyguardManager
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.sinau.system.Alarms
import id.sinau.system.Launch
import id.sinau.ui.Blek
import id.sinau.ui.BlekStyle
import id.sinau.ui.PillButton
import id.sinau.ui.Pose
import id.sinau.ui.SinauTheme
import id.sinau.ui.Tok
import id.sinau.ui.hm
import id.sinau.ui.rememberTicker
import java.time.Instant

/** Layar penuh saat alarm berbunyi, tampil di atas layar kunci. */
class AlarmActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 27) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON)
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        render(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        render(intent)
    }

    private fun render(i: Intent) {
        val title = i.getStringExtra("title").orEmpty()
        val text = i.getStringExtra("text").orEmpty()
        val kind = i.getStringExtra("kind").orEmpty()
        val target = i.getStringExtra("target") ?: "home"
        val notifId = i.getIntExtra("notifId", 0)

        val stop = { Alarms.stop(this, notifId); finish() }
        val snooze = {
            Alarms.stop(this, notifId)
            Alarms.snooze(this, title, text, kind, target)
            finish()
        }
        val open = {
            Alarms.stop(this, notifId)
            // Buka kunci dulu (kalau terkunci), lalu ke layar terkait di Sinau.
            if (Build.VERSION.SDK_INT >= 26) {
                getSystemService(KeyguardManager::class.java)?.requestDismissKeyguard(this, null)
            }
            startActivity(Launch.intent(this, target))
            finish()
        }

        BlekStyle.load(this)
        Tok.load(this)
        val opened = android.os.SystemClock.uptimeMillis()
        setContent {
            SinauTheme {
              androidx.compose.runtime.CompositionLocalProvider(id.sinau.ui.LocalScreenStart provides opened) {
                val now = rememberTicker(1_000L)
                val bg = if (kind == "deadline" || kind == "ujian") Tok.Pink else Tok.Blue
                Column(
                    Modifier.fillMaxSize().background(bg)
                        .statusBarsPadding().navigationBarsPadding().padding(28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Spacer(Modifier.weight(1f))
                    Text(
                        Instant.ofEpochMilli(now).atZone(WIB).format(hm),
                        fontSize = 76.sp, style = MaterialTheme.typography.displayLarge, color = Tok.Ink,
                    )
                    Spacer(Modifier.height(18.dp))
                    Blek(if (kind == "deadline" || kind == "ujian") Pose.Panik else Pose.Alarm, 180.dp, on = bg)
                    Spacer(Modifier.height(18.dp))
                    Text(title, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center, color = Tok.Ink)
                    if (text.isNotBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Text(text, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center, color = Tok.Ink2)
                    }
                    Spacer(Modifier.weight(1f))
                    PillButton("Matikan", onClick = stop, modifier = Modifier.fillMaxWidth(), large = true)
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        PillButton(
                            "Tunda ${Alarms.SNOOZE_MIN} mnt", onClick = snooze, container = Tok.Card, content = Tok.Ink,
                            modifier = Modifier.weight(1f), large = true,
                        )
                        PillButton(
                            "Buka Sinau", onClick = open, container = Tok.Card.copy(alpha = 0.6f), content = Tok.Ink,
                            modifier = Modifier.weight(1f), large = true,
                        )
                    }
                }
              }
            }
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

### `app/src/main/res/layout/widget_next.xml`
```xml
<?xml version="1.0" encoding="utf-8"?>
<FrameLayout xmlns:android="http://schemas.android.com/apk/res/android"
    android:id="@+id/wn_root"
    android:layout_width="match_parent"
    android:layout_height="match_parent"
    android:background="@drawable/widget_block_blue"
    android:padding="14dp">

    <LinearLayout
        android:layout_width="match_parent"
        android:layout_height="match_parent"
        android:orientation="vertical">

        <TextView
            android:id="@+id/wn_label"
            android:layout_width="match_parent"
            android:layout_height="wrap_content"
            android:ellipsize="end"
            android:maxLines="1"
            android:text="Kuliah berikutnya"
            android:textColor="#4A4640"
            android:textSize="11sp" />

        <TextView
            android:id="@+id/wn_name"
            android:layout_width="match_parent"
            android:layout_height="wrap_content"
            android:layout_marginTop="4dp"
            android:ellipsize="end"
            android:fontFamily="sans-serif-medium"
            android:maxLines="2"
            android:text="Memuat…"
            android:textColor="#121212"
            android:textSize="16sp" />

        <TextView
            android:id="@+id/wn_time"
            android:layout_width="match_parent"
            android:layout_height="wrap_content"
            android:layout_marginTop="2dp"
            android:ellipsize="end"
            android:maxLines="1"
            android:textColor="#4A4640"
            android:textSize="12sp" />

        <Chronometer
            android:id="@+id/wn_count"
            android:layout_width="wrap_content"
            android:layout_height="wrap_content"
            android:layout_marginTop="6dp"
            android:fontFamily="sans-serif-medium"
            android:textColor="#121212"
            android:textSize="20sp" />

        <TextView
            android:id="@+id/wn_count_label"
            android:layout_width="wrap_content"
            android:layout_height="wrap_content"
            android:textColor="#4A4640"
            android:textSize="11sp" />
    </LinearLayout>

    <ImageView
        android:id="@+id/wn_blek"
        android:layout_width="64dp"
        android:layout_height="64dp"
        android:layout_gravity="bottom|end"
        android:contentDescription="Blek"
        android:src="@drawable/blek_normal" />
</FrameLayout>
```

### `app/src/main/res/xml/widget_next_info.xml`
```xml
<?xml version="1.0" encoding="utf-8"?>
<appwidget-provider xmlns:android="http://schemas.android.com/apk/res/android"
    android:initialLayout="@layout/widget_next"
    android:previewLayout="@layout/widget_next"
    android:minWidth="110dp"
    android:minHeight="110dp"
    android:minResizeWidth="110dp"
    android:minResizeHeight="110dp"
    android:targetCellWidth="2"
    android:targetCellHeight="2"
    android:resizeMode="horizontal|vertical"
    android:updatePeriodMillis="1800000"
    android:widgetCategory="home_screen" />
```
