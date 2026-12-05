# Update Sinau v1.3 · AI v2

Diterapkan otomatis oleh GitHub Actions (apply_update.py), lalu APK baru di-build ke Releases.
Berisi perubahan sejak v1.2.

Baru di v1.3:
- Jawaban muncul bertahap (streaming) dan bisa dihentikan dengan tombol ■; yang sudah tertulis tetap tersimpan.
- Format jawaban rapi: tebal, poin, nomor, daftar periksa, subjudul, dan kode. Nama tugas/materi/matkul di jawaban
  jadi tautan yang bisa diketuk; kutipan halaman (mis. "Topik 3 · hal. 7") membuka materi langsung di halamannya.
- Aksi per jawaban: salin, bacakan dengan suara, bagikan, simpan ke Catatan, ulangi jawaban terakhir, 👍/👎.
  👎 bisa memilih alasan lalu minta Blek memperbaiki jawabannya.
- Chat per matkul (Ringkasan matkul → Tanya AI): fokus ke tugas, materi, dan jadwal matkul itu; riwayat chat bisa disaring per matkul.
- Judul chat dibuat otomatis oleh AI (bisa diganti manual), dan obrolan panjang diringkas otomatis supaya Blek tetap ingat tanpa boros kuota.
- Memori Blek: Blek mengusulkan hal yang perlu diingat tentangmu (tetap lewat Setujui); bisa ditambah, diubah, dan dihapus.
- Riwayat aksi AI + Batalkan: semua aksi yang kamu setujui tercatat dan bisa dibatalkan (alarm, to-do, perubahan jadwal,
  catatan, kartu belajar, glosarium, memori). Tombol Batalkan juga ada langsung di kartu chat.
- Cek sebelum mengusulkan: Blek tidak mengusulkan to-do/alarm yang sudah ada, memeriksa kuliah asal sebelum memindah jadwal,
  dan memberi tanda ⚠ bila bentrok dengan kuliah/ujian lain.
- Cari di semua materi sekaligus: Blek bisa mencari kata di isi semua materi yang sudah diunduh; layar Cari juga
  menampilkan hasil dari isi materi dan glosarium.
- Model cadangan otomatis (Pengaturan → Asisten AI) saat model utama sibuk/kena batas, mode Hemat kuota,
  dan hitungan pemakaian AI hari ini.
- Tanya cepat yang bisa kamu atur sendiri (tombol ⚡ di kolom chat atau menu ⋮ → Atur tanya cepat).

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
        versionCode = 13
        versionName = "1.3"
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
    <uses-permission android:name="android.permission.SET_WALLPAPER" />
    <!-- Rekam kuliah (hanya saat pengguna menekan Mulai merekam) -->
    <uses-permission android:name="android.permission.RECORD_AUDIO" />
    <uses-permission android:name="android.permission.FOREGROUND_SERVICE_MICROPHONE" />
    <uses-permission android:name="android.permission.WAKE_LOCK" />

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
        <!-- Bacakan jawaban AI (Text-to-Speech) -->
        <intent>
            <action android:name="android.intent.action.TTS_SERVICE" />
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
            android:configChanges="orientation|screenSize|screenLayout|smallestScreenSize|keyboardHidden"
            android:launchMode="singleTop"
            android:windowSoftInputMode="adjustResize">
            <!-- Dibagikan dari app lain (mis. pengumuman grup WA): teks atau gambar → chat AI. -->
            <intent-filter android:label="Sinau">
                <action android:name="android.intent.action.SEND" />
                <category android:name="android.intent.category.DEFAULT" />
                <data android:mimeType="text/plain" />
            </intent-filter>
            <intent-filter android:label="Sinau">
                <action android:name="android.intent.action.SEND" />
                <action android:name="android.intent.action.SEND_MULTIPLE" />
                <category android:name="android.intent.category.DEFAULT" />
                <data android:mimeType="image/*" />
            </intent-filter>
        </activity>

        <!-- Ikon app: satu alias aktif (dipilih di Pengaturan). -->
        <activity-alias
            android:name=".IconPink"
            android:enabled="true"
            android:exported="true"
            android:icon="@mipmap/ic_launcher"
            android:roundIcon="@mipmap/ic_launcher"
            android:targetActivity=".MainActivity">
            <intent-filter>
                <action android:name="android.intent.action.MAIN" />
                <category android:name="android.intent.category.LAUNCHER" />
            </intent-filter>
        </activity-alias>
        <activity-alias
            android:name=".IconBiru"
            android:enabled="false"
            android:exported="true"
            android:icon="@mipmap/ic_launcher_biru"
            android:roundIcon="@mipmap/ic_launcher_biru"
            android:targetActivity=".MainActivity">
            <intent-filter>
                <action android:name="android.intent.action.MAIN" />
                <category android:name="android.intent.category.LAUNCHER" />
            </intent-filter>
        </activity-alias>
        <activity-alias
            android:name=".IconHijau"
            android:enabled="false"
            android:exported="true"
            android:icon="@mipmap/ic_launcher_hijau"
            android:roundIcon="@mipmap/ic_launcher_hijau"
            android:targetActivity=".MainActivity">
            <intent-filter>
                <action android:name="android.intent.action.MAIN" />
                <category android:name="android.intent.category.LAUNCHER" />
            </intent-filter>
        </activity-alias>
        <activity-alias
            android:name=".IconHitam"
            android:enabled="false"
            android:exported="true"
            android:icon="@mipmap/ic_launcher_hitam"
            android:roundIcon="@mipmap/ic_launcher_hitam"
            android:targetActivity=".MainActivity">
            <intent-filter>
                <action android:name="android.intent.action.MAIN" />
                <category android:name="android.intent.category.LAUNCHER" />
            </intent-filter>
        </activity-alias>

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
            android:name=".system.RecordService"
            android:exported="false"
            android:foregroundServiceType="microphone" />
        <service
            android:name=".system.AlarmRingService"
            android:exported="false"
            android:foregroundServiceType="mediaPlayback" />

        <receiver android:name=".system.QuietReceiver" android:exported="false" />
        <receiver android:name=".system.RoutineReceiver" android:exported="false" />
        <receiver
            android:name=".system.TodoWidgetProvider"
            android:exported="false"
            android:label="To-do Sinau">
            <intent-filter>
                <action android:name="android.appwidget.action.APPWIDGET_UPDATE" />
            </intent-filter>
            <meta-data
                android:name="android.appwidget.provider"
                android:resource="@xml/widget_todo_info" />
        </receiver>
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

### `app/src/main/java/id/sinau/data/AiStore.kt`
```kotlin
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
```

### `app/src/main/java/id/sinau/data/Backup.kt`
```kotlin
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
    @Query("DELETE FROM ChatMessage WHERE id = :id") abstract suspend fun deleteMessage(id: Long)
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
    /** Dokumen yang dilampirkan pengguna di percakapan ini. */
    private val attachedDocs: () -> List<DocRef> = { emptyList() },
    private val readAttached: suspend (DocRef) -> String = { "" },
    /** Glosarium yang sudah disimpan pengguna. */
    private val glossary: () -> List<id.sinau.data.Term> = { emptyList() },
    /** Memori pribadi yang sudah disimpan (untuk mencegah duplikat). */
    private val memory: () -> List<id.sinau.data.MemoryItem> = { emptyList() },
    /** Cari kata di ISI semua materi yang sudah diunduh: (kata, matkul?) → hasil. */
    private val searchMateri: suspend (String, String?) -> JsonElement = { _, _ -> JsonArray(emptyList()) },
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
        tool("usulkan_glosarium", "USULKAN istilah glosarium dari materi (pengguna yang menyetujui). Baca materinya dulu dengan baca_materi (semua bagian). Pilih 10–40 istilah penting beserta arti singkat yang mudah dipahami.",
            mapOf(
                "matkul_id" to prop("integer", "id matkul"),
                "sumber" to prop("string", "Judul materi sumber"),
                "materi" to prop("string", "Opsional, kode materi 'courseId/id' bila disebut pengguna"),
                "istilah" to buildJsonObject {
                    put("type", "array")
                    putJsonObject("items") {
                        put("type", "object")
                        putJsonObject("properties") {
                            put("istilah", prop("string", "Istilah, mis. 'Normalisasi'"))
                            put("arti", prop("string", "Arti/definisi singkat, 1–2 kalimat, bahasa Indonesia"))
                            put("halaman", prop("integer", "Opsional, halaman/slide sumber (mulai 1)"))
                        }
                        putJsonArray("required") { add("istilah"); add("arti") }
                    }
                },
            ), listOf("istilah"))
        tool("ingat", "USULKAN menyimpan hal tentang pengguna ke memori jangka panjang (pengguna yang menyetujui). " +
            "Pakai bila pengguna menyebut preferensi/fakta yang berguna di percakapan lain (mis. 'aku suka belajar malam', 'aku kelas 2 D4 IT B'), atau meminta 'ingat ...'.",
            mapOf("isi" to prop("string", "Satu kalimat singkat sudut pandang orang ketiga, mis. 'Suka belajar malam setelah jam 8'")),
            listOf("isi"))
        tool("cari_materi", "Cari kata/frasa di ISI semua file materi yang sudah diunduh (bukan hanya judul). Hasil: materi, halaman, cuplikan, dan kode materi untuk dikutip.",
            mapOf(
                "kata" to prop("string", "Kata atau frasa yang dicari"),
                "matkul" to prop("string", "Opsional, sebagian nama matkul"),
            ), listOf("kata"))
        tool("glosarium", "Cari istilah di glosarium yang sudah disimpan pengguna (arti + sumber halaman).",
            mapOf(
                "kata" to prop("string", "Opsional, istilah yang dicari"),
                "matkul" to prop("string", "Opsional, sebagian nama matkul"),
            ))
        tool("baca_lampiran", "Baca bagian lain dari dokumen yang DILAMPIRKAN pengguna di percakapan ini (bukan materi ETHOL).",
            mapOf(
                "nama" to prop("string", "Nama file lampiran (boleh sebagian)"),
                "bagian" to prop("integer", "Bagian ke- (mulai 1)"),
            ), listOf("nama"))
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
                "isi" to prop("string", "Isi catatan. Boleh markdown: ## judul, **tebal**, - poin, 1. nomor, - [ ] checklist, `kode`."),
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
                "baca_lampiran" -> readAttachment(a.str("nama").orEmpty(), a.int("bagian") ?: 1)
                "usulkan_glosarium" -> proposeGlossary(d, a)
                "ingat" -> remember(a)
                "cari_materi" -> {
                    val q = a.str("kata") ?: return err("kata kosong").toString()
                    searchMateri(q, a.str("matkul"))
                }
                "glosarium" -> glossaryLookup(d, a.str("kata"), a.str("matkul"))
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
        val skipped = mutableListOf<String>()
        val warn = mutableListOf<String>()
        fun norm(s: String) = s.lowercase().replace(Regex("[^a-z0-9]+"), " ").trim()
        val open = todos().filter { !it.done }
        arr.take(10).forEach { el ->
            val o = el as? JsonObject ?: return@forEach
            val judul = o.str("judul") ?: return@forEach
            val due = o.str("tenggat")?.let(::parseDt)?.atZone(WIB)?.toInstant()?.toEpochMilli()
            // Cek dulu: to-do yang sama (judul mirip & belum selesai) tidak diusulkan lagi.
            if (open.any { norm(it.title) == norm(judul) }) {
                skipped += "\"$judul\" sudah ada di to-do"
                return@forEach
            }
            if (due != null && due < System.currentTimeMillis()) warn += "tenggat \"$judul\" sudah lewat"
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
        if (n == 0) return err(if (skipped.isNotEmpty()) "Tidak ada yang baru: ${skipped.joinToString("; ")}" else "Tidak ada item yang valid")
        return buildJsonObject {
            put("status", "$n to-do diusulkan; menunggu pengguna menekan Setujui")
            if (skipped.isNotEmpty()) putJsonArray("dilewati") { skipped.forEach { add(it) } }
            if (warn.isNotEmpty()) putJsonArray("peringatan") { warn.forEach { add(it) } }
        }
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
            // Cek dulu sebelum mengusulkan.
            val origin = classesOn(tgl, d.slots, d.byId, d.changes).firstOrNull { it.course.id == course.id }
            if (jenis != "tambah" && origin == null) {
                problems += "${course.nama} tidak ada kuliah pada ${day(tgl)} (cek alat jadwal)"
                return@forEach
            }
            if (d.changes.any { it.courseId == course.id && it.date == tgl.toString() && it.kind == jenis }) {
                problems += "perubahan ${course.nama} ${day(tgl)} sudah tercatat"
                return@forEach
            }
            val warnings = mutableListOf<String>()
            if (jenis != "batal") {
                val target = if (jenis == "pindah") baru ?: tgl else tgl
                val st = mulai?.let { runCatching { LocalTime.parse(it.padStart(5, '0')) }.getOrNull() } ?: origin?.start?.toLocalTime()
                val en = selesai?.let { runCatching { LocalTime.parse(it.padStart(5, '0')) }.getOrNull() }
                    ?: origin?.end?.toLocalTime() ?: st?.plusMinutes(100)
                if (st != null && en != null) warnings += clashes(d, target, st, en, course.id)
            }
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
                if (warnings.isNotEmpty()) "⚠ " + warnings.joinToString("; ") else null,
            ).joinToString(" · ")
            if (warnings.isNotEmpty()) problems += "${course.nama}: ${warnings.joinToString("; ")} (tetap diusulkan, beri tahu pengguna)"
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
            if (problems.isNotEmpty()) putJsonArray("catatan_cek") { problems.forEach { add(it) } }
        }
    }

    /** Kuliah/ujian lain yang bentrok dengan [st]–[en] pada [date]. */
    private fun clashes(d: AppData, date: LocalDate, st: LocalTime, en: LocalTime, exceptCourse: Int?): List<String> {
        val out = mutableListOf<String>()
        classesOn(date, d.slots, d.byId, d.changes).forEach { c ->
            if (c.course.id == exceptCourse) return@forEach
            val cs = c.start.toLocalTime()
            val ce = c.end.toLocalTime()
            if (st < ce && cs < en) out += "bentrok dengan ${c.course.nama} ${cs.format(hm)}–${ce.format(hm)}"
        }
        d.exams.forEach { e ->
            val s = e.start?.let { at(it) } ?: return@forEach
            if (s.toLocalDate() != date) return@forEach
            val ee = e.end?.let { at(it).toLocalTime() } ?: s.toLocalTime().plusMinutes(90)
            if (st < ee && s.toLocalTime() < en) out += "bentrok dengan ujian ${d.byId[e.courseId]?.nama.orEmpty()} ${s.format(hm)}"
        }
        return out
    }

    private fun remember(a: JsonObject): JsonObject {
        val isi = a.str("isi")?.trim()?.take(300) ?: return err("isi kosong")
        fun norm(s: String) = s.lowercase().replace(Regex("[^a-z0-9]+"), " ").trim()
        if (memory().any { norm(it.text) == norm(isi) }) return err("Sudah ada di memori.")
        onAction(PendingAction("ingat", "Ingat: $isi", "Disimpan di memori Blek; bisa dihapus di Pengaturan → Memori Blek.",
            buildJsonObject { put("isi", isi) }))
        return pending("Ingat: $isi")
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
            put("kode", "${m.courseId}/${m.id}")
            put("kutip", "tulis [[hal:${m.courseId}/${m.id}:NOMOR_HALAMAN]] saat mengutip isi materi ini")
            put("file", fileNameOf(m.url.orEmpty()))
            put("matkul", d.byId[m.courseId]?.nama ?: "-")
            put("bagian", p)
            put("total_bagian", total)
            put("isi", text.substring((p - 1) * size, minOf(text.length, p * size)))
        }
    }

    private fun proposeGlossary(d: AppData, a: JsonObject): JsonObject {
        val arr = a["istilah"] as? JsonArray ?: return err("istilah kosong")
        val items = arr.take(60).mapNotNull { el ->
            val o = el as? JsonObject ?: return@mapNotNull null
            val t = o.str("istilah") ?: return@mapNotNull null
            val def = o.str("arti") ?: return@mapNotNull null
            buildJsonObject {
                put("t", t.take(80))
                put("d", def.take(600))
                o.int("halaman")?.let { put("p", it) }
            }
        }
        if (items.isEmpty()) return err("Tidak ada istilah yang valid (butuh istilah + arti)")
        val cid = a.int("matkul_id")?.takeIf { d.byId.containsKey(it) }
        val src = a.str("sumber")
        onAction(PendingAction(
            "glosarium", "Simpan ${items.size} istilah ke glosarium",
            listOfNotNull(
                cid?.let { d.byId[it]?.nama },
                src,
                items.take(4).joinToString(", ") { (it["t"] as? JsonPrimitive)?.contentOrNull.orEmpty() } + if (items.size > 4) ", …" else "",
            ).joinToString(" · "),
            buildJsonObject {
                cid?.let { put("courseId", it) }
                src?.let { put("sumber", it) }
                a.str("materi")?.let { put("materi", it) }
                put("istilah", JsonArray(items))
            },
        ))
        return buildJsonObject { put("status", "${items.size} istilah diusulkan; menunggu pengguna menekan Setujui. Jangan tulis ulang semua istilah di jawaban.") }
    }

    private fun glossaryLookup(d: AppData, q: String?, matkul: String?): JsonElement {
        val list = glossary().filter { t ->
            (matkul == null || t.courseId?.let { d.byId[it]?.nama }?.contains(matkul, true) == true) &&
                (q == null || t.term.contains(q, true) || t.def.contains(q, true))
        }.take(40)
        if (list.isEmpty()) return err(if (glossary().isEmpty()) "Glosarium masih kosong." else "Istilah tidak ditemukan di glosarium.")
        return buildJsonArray {
            list.forEach { t ->
                addJsonObject {
                    put("istilah", t.term)
                    put("arti", t.def)
                    t.courseId?.let { put("matkul", d.byId[it]?.nama ?: "-") }
                    t.source?.let { put("sumber", it) }
                    t.page?.let { put("halaman", it) }
                }
            }
        }
    }

    private suspend fun readAttachment(q: String, part: Int): JsonObject {
        val docs = attachedDocs()
        if (docs.isEmpty()) return err("Tidak ada dokumen terlampir di percakapan ini.")
        val doc = docs.lastOrNull { it.name.contains(q, ignoreCase = true) } ?: docs.last()
        val text = readAttached(doc)
        if (text.isBlank()) return err("Isi dokumen tidak terbaca (mungkin hasil scan).")
        val total = ((text.length + DocAttach.PART - 1) / DocAttach.PART).coerceAtLeast(1)
        val p = part.coerceIn(1, total)
        return buildJsonObject {
            put("nama", doc.name)
            put("bagian", p)
            put("total_bagian", total)
            put("isi", DocAttach.part(text, p))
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
        val when_ = "${dayName(z.toLocalDate())} ${dateLabel(z.toLocalDate())} ${z.format(hm)}"
        // Cek dulu: jangan usulkan alarm kembar.
        val twin = alarmList().mapNotNull { it as? JsonObject }.firstOrNull { it.str("waktu") == when_ }
        if (twin != null) return err("Sudah ada alarm pada $when_ (${twin.str("judul").orEmpty()}). Tidak perlu dipasang lagi.")
        val title = "Pasang alarm $when_"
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
        val clash = blocks.flatMap { b ->
            val s = at(b.start)
            clashes(data(), s.toLocalDate(), s.toLocalTime(), at(b.end).toLocalTime(), null).map { "${b.title}: $it" }
        }
        if (clash.isNotEmpty()) return err("Ada blok yang bentrok, susun ulang: ${clash.take(4).joinToString("; ")}")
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

### `app/src/main/java/id/sinau/ai/LlmClient.kt`
```kotlin
package id.sinau.ai

import android.content.Context
import android.util.Base64
import id.sinau.data.CryptoBox
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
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
    /** Dipakai otomatis bila model utama sibuk/kena batas (penyedia & API key sama). */
    val fallbackModel: String = "",
    /** Mode hemat kuota: riwayat lebih pendek, ringkasan lebih cepat, tanpa judul AI. */
    val saver: Boolean = false,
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

/** [code] = status HTTP (0 bila bukan galat HTTP). */
class LlmError(message: String, val code: Int = 0) : Exception(message) {
    /** Galat yang layak dicoba ulang dengan model cadangan. */
    val transient: Boolean get() = code == 429 || code == 404 || code >= 500
}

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
            fallbackModel = prefs.getString("fallback", null).orEmpty(),
            saver = prefs.getBoolean("saver", false),
        )
    }

    fun save(c: AiConfig) {
        val e = prefs.edit()
            .putString("provider", c.provider)
            .putString("base", c.baseUrl)
            .putString("model", c.model)
            .putString("fallback", c.fallbackModel.trim())
            .putBoolean("saver", c.saver)
        if (c.apiKey.isBlank()) e.remove("key")
        else e.putString("key", Base64.encodeToString(CryptoBox.encrypt(c.apiKey.toByteArray()), Base64.NO_WRAP))
        e.apply()
    }
}

/** Pemakaian AI per hari (jumlah permintaan & token yang dilaporkan penyedia), untuk ditampilkan di Pengaturan. */
object AiUsage {
    private var prefs: android.content.SharedPreferences? = null
    fun init(ctx: Context) {
        prefs = ctx.applicationContext.getSharedPreferences("sinau_ai_usage", Context.MODE_PRIVATE)
    }

    private fun today() = java.time.LocalDate.now(id.sinau.WIB).toString()

    @Synchronized
    fun record(tokens: Int) {
        val p = prefs ?: return
        val d = today()
        val sameDay = p.getString("day", null) == d
        p.edit()
            .putString("day", d)
            .putInt("req", (if (sameDay) p.getInt("req", 0) else 0) + 1)
            .putInt("tok", (if (sameDay) p.getInt("tok", 0) else 0) + tokens.coerceAtLeast(0))
            .apply()
    }

    /** (permintaan, token) hari ini. */
    fun today(ctx: Context): Pair<Int, Int> {
        val p = prefs ?: ctx.getSharedPreferences("sinau_ai_usage", Context.MODE_PRIVATE)
        return if (p.getString("day", null) == today()) p.getInt("req", 0) to p.getInt("tok", 0) else 0 to 0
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
            if (!r.isSuccessful) throw LlmError(errorText(r.code, body), r.code)
            val data = json.parseToJsonElement(body).jsonObject["data"] as? JsonArray ?: JsonArray(emptyList())
            data.mapNotNull { ((it as? JsonObject)?.get("id") as? JsonPrimitive)?.contentOrNull?.removePrefix("models/") }
                .distinct().sorted()
        }
    }

    private fun payload(cfg: AiConfig, messages: List<JsonObject>, tools: JsonArray?, maxTokens: Int?, stream: Boolean) = buildJsonObject {
        put("model", cfg.model.trim())
        put("messages", JsonArray(messages))
        if (tools != null) {
            put("tools", tools)
            put("tool_choice", "auto")
        }
        maxTokens?.let { put("max_tokens", it) }
        if (stream) put("stream", true)
    }

    private fun usageOf(o: JsonObject?): Int {
        val u = o?.get("usage") as? JsonObject ?: return 0
        return (u["total_tokens"] as? JsonPrimitive)?.intOrNull
            ?: (((u["prompt_tokens"] as? JsonPrimitive)?.intOrNull ?: 0) + ((u["completion_tokens"] as? JsonPrimitive)?.intOrNull ?: 0))
    }

    suspend fun complete(cfg: AiConfig, messages: List<JsonObject>, tools: JsonArray?, maxTokens: Int? = null): JsonObject =
        withContext(Dispatchers.IO) {
            val body = payload(cfg, messages, tools, maxTokens, false)
            http.newCall(request(cfg, "chat/completions").post(body.toString().toRequestBody(jsonType)).build()).execute().use { r ->
                val text = r.body?.string().orEmpty()
                if (!r.isSuccessful) throw LlmError(errorText(r.code, text), r.code)
                val root = json.parseToJsonElement(text).jsonObject
                AiUsage.record(usageOf(root))
                val choice = (root["choices"] as? JsonArray)?.firstOrNull() as? JsonObject
                choice?.get("message") as? JsonObject ?: throw LlmError("Respons AI kosong.")
            }
        }

    /**
     * Sama seperti [complete] tapi teks dikirim bertahap ke [onDelta] (Server-Sent Events).
     * Potongan tool_calls digabung lagi jadi pesan utuh. Bila penyedia tidak mendukung streaming, pakai [complete].
     */
    suspend fun stream(
        cfg: AiConfig,
        messages: List<JsonObject>,
        tools: JsonArray?,
        onDelta: (String) -> Unit,
    ): JsonObject = withContext(Dispatchers.IO) {
        val body = payload(cfg, messages, tools, null, true)
        val call = http.newCall(request(cfg, "chat/completions").header("Accept", "text/event-stream")
            .post(body.toString().toRequestBody(jsonType)).build())
        val job = coroutineContext[kotlinx.coroutines.Job]
        val handle = job?.invokeOnCompletion { if (it != null) call.cancel() }
        try {
            call.execute().use { r ->
                if (!r.isSuccessful) {
                    val text = r.body?.string().orEmpty()
                    throw LlmError(errorText(r.code, text), r.code)
                }
                val type = r.header("Content-Type").orEmpty()
                val src = r.body?.source() ?: throw LlmError("Respons AI kosong.")
                if (!type.contains("event-stream")) {
                    // Penyedia mengabaikan "stream": jawabannya JSON biasa.
                    val root = json.parseToJsonElement(src.readUtf8()).jsonObject
                    AiUsage.record(usageOf(root))
                    val msg = ((root["choices"] as? JsonArray)?.firstOrNull() as? JsonObject)?.get("message") as? JsonObject
                        ?: throw LlmError("Respons AI kosong.")
                    contentText(msg["content"]).takeIf { it.isNotEmpty() }?.let(onDelta)
                    return@withContext msg
                }
                val content = StringBuilder()
                val calls = sortedMapOf<Int, Triple<StringBuilder, StringBuilder, StringBuilder>>() // id, name, args
                var tokens = 0
                while (true) {
                    ensureActive()
                    val line = src.readUtf8Line() ?: break
                    if (!line.startsWith("data:")) continue
                    val data = line.removePrefix("data:").trim()
                    if (data == "[DONE]") break
                    if (data.isEmpty()) continue
                    val obj = runCatching { json.parseToJsonElement(data).jsonObject }.getOrNull() ?: continue
                    (obj["error"] as? JsonObject)?.let { e ->
                        throw LlmError(((e["message"] as? JsonPrimitive)?.contentOrNull ?: "Error dari penyedia AI.").take(200),
                            (e["code"] as? JsonPrimitive)?.intOrNull ?: 0)
                    }
                    usageOf(obj).takeIf { it > 0 }?.let { tokens = it }
                    val delta = ((obj["choices"] as? JsonArray)?.firstOrNull() as? JsonObject)?.get("delta") as? JsonObject ?: continue
                    val piece = contentText(delta["content"])
                    if (piece.isNotEmpty()) {
                        content.append(piece)
                        onDelta(piece)
                    }
                    (delta["tool_calls"] as? JsonArray)?.forEachIndexed { pos, el ->
                        val tc = el as? JsonObject ?: return@forEachIndexed
                        val idx = (tc["index"] as? JsonPrimitive)?.intOrNull ?: pos
                        val slot = calls.getOrPut(idx) { Triple(StringBuilder(), StringBuilder(), StringBuilder()) }
                        (tc["id"] as? JsonPrimitive)?.contentOrNull?.let { if (slot.first.isEmpty()) slot.first.append(it) }
                        val fn = tc["function"] as? JsonObject
                        (fn?.get("name") as? JsonPrimitive)?.contentOrNull?.let { if (slot.second.isEmpty()) slot.second.append(it) }
                        when (val a = fn?.get("arguments")) {
                            is JsonPrimitive -> a.contentOrNull?.let { slot.third.append(it) }
                            is JsonObject -> slot.third.append(a.toString())
                            else -> Unit
                        }
                    }
                }
                AiUsage.record(tokens)
                buildJsonObject {
                    put("role", "assistant")
                    if (content.isNotEmpty() || calls.isEmpty()) put("content", content.toString()) else put("content", JsonNull)
                    if (calls.isNotEmpty()) putJsonArray("tool_calls") {
                        calls.forEach { (idx, c) ->
                            addJsonObject {
                                put("id", c.first.toString().ifEmpty { "call_${idx}_${System.nanoTime() % 100000}" })
                                put("type", "function")
                                putJsonObject("function") {
                                    put("name", c.second.toString())
                                    put("arguments", c.third.toString().ifBlank { "{}" })
                                }
                            }
                        }
                    }
                }
            }
        } finally {
            handle?.dispose()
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

    private fun role(o: JsonObject) = (o["role"] as? JsonPrimitive)?.contentOrNull

    /**
     * Buang giliran terakhir (pesan pengguna terakhir dan semua sesudahnya), untuk "Ulangi jawaban".
     * Hanya bila pesan itu memang diawali [expected] (giliran yang gagal sudah tidak ada di riwayat).
     */
    fun rollbackLastTurn(expected: String) {
        val i = history.indexOfLast { role(it) == "user" }
        if (i < 0 || !contentText(history[i]["content"]).startsWith(expected)) return
        while (history.size > i) history.removeAt(history.lastIndex)
    }

    /** Catat giliran yang dihentikan pengguna supaya konteksnya tetap ada. */
    fun rememberTurn(user: String, answer: String) {
        history += buildJsonObject { put("role", "user"); put("content", user) }
        history += buildJsonObject { put("role", "assistant"); put("content", answer) }
    }

    /**
     * Satu panggilan model; bila model utama sibuk/kena batas dan ada model cadangan, coba sekali dengan cadangan.
     * [onDelta] diisi → teks dialirkan bertahap.
     */
    private suspend fun call(
        cfg: AiConfig,
        messages: List<JsonObject>,
        onDelta: ((String) -> Unit)?,
        onNote: (String) -> Unit,
    ): JsonObject {
        suspend fun once(c: AiConfig): JsonObject =
            if (onDelta == null) client.complete(c, messages, tools.spec)
            else try {
                client.stream(c, messages, tools.spec, onDelta)
            } catch (e: LlmError) {
                // Sebagian penyedia menolak streaming + alat: ulangi tanpa streaming.
                if (e.code == 400) client.complete(c, messages, tools.spec).also { m ->
                    contentText(m["content"]).takeIf { it.isNotEmpty() }?.let(onDelta)
                } else throw e
            }
        return try {
            once(cfg)
        } catch (e: LlmError) {
            val fb = cfg.fallbackModel.trim()
            if (!e.transient || fb.isEmpty() || fb == cfg.model.trim()) throw e
            onNote("cadangan")
            once(cfg.copy(model = fb))
        }
    }

    /**
     * [images] = JPEG base64 (tanpa prefiks). Gambar hanya dikirim pada giliran ini; setelah selesai,
     * riwayat menyimpan teksnya saja supaya percakapan berikutnya tidak membawa data gambar yang besar.
     * [onDelta] menerima potongan teks jawaban akhir (streaming); null = tanpa streaming.
     */
    suspend fun ask(
        cfg: AiConfig,
        system: String,
        text: String,
        images: List<String> = emptyList(),
        /** Teks pengganti di riwayat setelah giliran ini (mis. isi dokumen lampiran diganti keterangan singkat). */
        light: String? = null,
        onDelta: ((String) -> Unit)? = null,
        onTool: (String) -> Unit,
    ): String {
        val mark = history.size
        fun lighten() {
            if ((images.isNotEmpty() || light != null) && mark < history.size) {
                val kept = (light ?: text) + if (images.isNotEmpty()) "\n[${images.size} gambar dilampirkan]" else ""
                history[mark] = buildJsonObject { put("role", "user"); put("content", kept) }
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
                val reply = call(cfg, listOf(sys) + history, onDelta, onTool)
                history += reply
                val calls = reply["tool_calls"] as? JsonArray
                if (calls.isNullOrEmpty()) {
                    lighten()
                    trim(cfg.saver)
                    return contentText(reply["content"]).ifBlank { "Maaf, aku belum punya jawaban." }
                }
                for (c in calls) {
                    val o = c as? JsonObject ?: continue
                    val fn = o["function"] as? JsonObject
                    val name = (fn?.get("name") as? JsonPrimitive)?.contentOrNull.orEmpty()
                    val args = when (val a = fn?.get("arguments")) {
                        null -> "{}"
                        is JsonPrimitive -> a.contentOrNull.orEmpty()
                        else -> a.toString()
                    }
                    onTool(name)
                    var result = tools.execute(name, args)
                    // Hemat kuota: hasil alat yang sangat panjang dipotong.
                    val cap = if (cfg.saver) 8_000 else 16_000
                    if (result.length > cap) result = result.take(cap) + "…(dipotong)"
                    history += buildJsonObject {
                        put("role", "tool")
                        put("tool_call_id", (o["id"] as? JsonPrimitive)?.contentOrNull.orEmpty())
                        put("content", result)
                    }
                }
            }
            lighten()
            trim(cfg.saver)
            return "Permintaannya terlalu panjang untuk diselesaikan sekaligus. Coba lebih spesifik."
        } catch (e: Exception) {
            while (history.size > mark) history.removeAt(history.lastIndex)
            throw e
        }
    }

    private fun size(): Int = history.sumOf { it.toString().length }

    /**
     * Ringkas obrolan panjang: bagian lama diganti satu ringkasan singkat supaya konteks tetap ingat
     * tapi kuota tidak membengkak. Dipotong di batas pesan pengguna supaya pasangan tool-call utuh.
     * Mengembalikan true bila ada yang diringkas.
     */
    suspend fun compact(cfg: AiConfig): Boolean {
        val limitChars = if (cfg.saver) 14_000 else 36_000
        val limitMsgs = if (cfg.saver) 16 else 32
        if (size() < limitChars && history.size < limitMsgs) return false
        val userIdx = history.indices.filter { role(history[it]) == "user" }
        val keepTurns = if (cfg.saver) 2 else 4
        if (userIdx.size <= keepTurns) return false
        val cut = userIdx[userIdx.size - keepTurns]
        val old = history.subList(0, cut).toList()
        val transcript = old.joinToString("\n") { m ->
            val r = role(m).orEmpty()
            val c = contentText(m["content"]).take(1500)
            when (r) {
                "tool" -> "[hasil alat] ${c.take(400)}"
                "assistant" -> if (c.isBlank()) "" else "Asisten: $c"
                else -> "Pengguna: $c"
            }
        }.take(24_000)
        val sum = runCatching {
            val msg = client.complete(
                cfg,
                listOf(buildJsonObject {
                    put("role", "user")
                    put("content", "Ringkas percakapan berikut dalam maksimal 150 kata (bahasa Indonesia): fakta penting, keputusan, " +
                        "data yang sudah dicek, dan permintaan yang belum selesai. Tanpa basa-basi.\n\n$transcript")
                }),
                null, maxTokens = 400,
            )
            contentText(msg["content"]).trim()
        }.getOrNull()?.takeIf { it.isNotBlank() } ?: return false
        val rest = history.subList(cut, history.size).toList()
        history.clear()
        history += buildJsonObject { put("role", "user"); put("content", "[Ringkasan percakapan sebelumnya]\n$sum") }
        history += buildJsonObject { put("role", "assistant"); put("content", "Oke, aku ingat ringkasan itu.") }
        history += rest
        return true
    }

    /** Batas keras: pangkas di batas pesan pengguna supaya pasangan tool-call tidak terpotong. */
    private fun trim(saver: Boolean = false) {
        val max = if (saver) 24 else 48
        while (history.size > max) {
            history.removeAt(0)
            while (history.isNotEmpty() && role(history[0]) != "user") history.removeAt(0)
        }
    }
}
```

### `app/src/main/java/id/sinau/ui/AiExtras.kt`
```kotlin
package id.sinau.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.KeyboardArrowUp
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.sinau.data.AiLogEntry
import id.sinau.data.AiStore
import id.sinau.data.MemoryItem

@Composable
private fun TextBox(value: String, onChange: (String) -> Unit, placeholder: String, minLines: Int = 1) {
    BasicTextField(
        value = value, onValueChange = onChange, minLines = minLines,
        textStyle = MaterialTheme.typography.bodyLarge.copy(color = Tok.Ink),
        cursorBrush = SolidColor(Tok.Ink),
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Tok.Surface).padding(14.dp),
        decorationBox = { inner ->
            Box {
                if (value.isEmpty()) Text(placeholder, style = MaterialTheme.typography.bodyLarge, color = Tok.Ink3)
                inner()
            }
        },
    )
}

private fun kindLabel(kind: String) = when (kind) {
    "alarm" -> "Alarm"
    "batal_alarm" -> "Batal alarm"
    "todo" -> "To-do"
    "jadwal" -> "Jadwal"
    "catatan" -> "Catatan"
    "blok" -> "Blok belajar"
    "kuis" -> "Kartu belajar"
    "glosarium" -> "Glosarium"
    "ingat" -> "Memori"
    else -> "Aksi"
}

// =====================================================================
// Riwayat aksi AI + Batalkan
// =====================================================================

@Composable
fun AiLogScreen(vm: AppViewModel, nav: Nav) {
    val st by AiStore.state.collectAsStateWithLifecycle()
    val now by vm.now.collectAsStateWithLifecycle()
    var confirm by remember { mutableStateOf<AiLogEntry?>(null) }
    confirm?.let { e ->
        AlertDialog(
            onDismissRequest = { confirm = null },
            containerColor = Tok.Paper,
            title = { Text("Batalkan aksi ini?", style = MaterialTheme.typography.titleLarge) },
            text = { Text("${e.title}\n\nPerubahan dari aksi ini dikembalikan seperti sebelum disetujui.") },
            confirmButton = {
                TextButton(onClick = {
                    vm.undoLog(e.id)
                    confirm = null
                }) { Text("Batalkan aksi", color = Tok.Ink) }
            },
            dismissButton = { TextButton(onClick = { confirm = null }) { Text("Tutup", color = Tok.Ink2) } },
        )
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { CircleIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Kembali", nav.pop) }
        item { ScreenTitle("Riwayat aksi AI", "Semua yang kamu setujui dari chat") }
        if (st.log.isEmpty()) {
            item { MascotNote("Belum ada aksi. Usulan Blek (alarm, to-do, jadwal, catatan, kartu) muncul di sini setelah kamu setujui.", Pose.Tidur) }
        } else {
            items(st.log, key = { it.id }) { e ->
                FlatCard(padding = PaddingValues(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Tag(kindLabel(e.kind), if (e.undone) Tok.Card else Tok.BlueSoft, Tok.Ink)
                        Spacer(Modifier.weight(1f))
                        Text(agoText(e.at, now), style = MaterialTheme.typography.labelMedium, color = Tok.Ink3)
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(e.title, style = MaterialTheme.typography.titleSmall, color = if (e.undone) Tok.Ink3 else Tok.Ink)
                    if (e.detail.isNotBlank()) {
                        Text(e.detail, style = MaterialTheme.typography.bodySmall, color = Tok.Ink2, maxLines = 3)
                    }
                    Spacer(Modifier.height(10.dp))
                    when {
                        e.undone -> Text("Dibatalkan", style = MaterialTheme.typography.labelLarge, color = Tok.Ink3)
                        e.undo != null -> PillButton("Batalkan", onClick = { confirm = e }, container = Tok.Card, content = Tok.Ink)
                        else -> Text("Tidak bisa dibatalkan dari Sinau", style = MaterialTheme.typography.labelMedium, color = Tok.Ink3)
                    }
                }
            }
        }
    }
}

// =====================================================================
// Memori Blek
// =====================================================================

@Composable
fun MemoryScreen(vm: AppViewModel, nav: Nav) {
    val st by AiStore.state.collectAsStateWithLifecycle()
    var draft by remember { mutableStateOf("") }
    var editing by remember { mutableStateOf<MemoryItem?>(null) }
    editing?.let { m ->
        var t by remember(m.id) { mutableStateOf(m.text) }
        AlertDialog(
            onDismissRequest = { editing = null },
            containerColor = Tok.Paper,
            title = { Text("Ubah ingatan", style = MaterialTheme.typography.titleLarge) },
            text = { TextBox(t, { t = it }, "Satu kalimat singkat", minLines = 2) },
            confirmButton = {
                TextButton(onClick = {
                    if (t.isBlank()) AiStore.deleteMemory(m.id) else AiStore.editMemory(m.id, t)
                    editing = null
                }) { Text("Simpan", color = Tok.Ink) }
            },
            dismissButton = { TextButton(onClick = { editing = null }) { Text("Batal", color = Tok.Ink2) } },
        )
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { CircleIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Kembali", nav.pop) }
        item { ScreenTitle("Memori Blek", "${st.memory.size} hal yang diingat") }
        item {
            FlatCard(color = Tok.Pink) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "Blek mengingat preferensi & fakta tentangmu di semua percakapan, mis. \"suka belajar malam\" atau \"kelas 2 D4 IT B\". " +
                            "Blek hanya menambah ingatan setelah kamu setujui.",
                        style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(8.dp))
                    Blek(Pose.Mikir, 64.dp)
                }
                Spacer(Modifier.height(12.dp))
                TextBox(draft, { draft = it }, "Tambah sendiri, mis. Lebih suka penjelasan dengan contoh")
                Spacer(Modifier.height(8.dp))
                PillButton("Tambah", icon = Icons.Rounded.Add, onClick = {
                    if (draft.isNotBlank()) {
                        AiStore.addMemory(draft)
                        draft = ""
                    }
                })
            }
        }
        if (st.memory.isEmpty()) {
            item { MascotNote("Belum ada ingatan. Coba bilang ke Blek: \"ingat ya, aku lebih fokus belajar pagi\".", Pose.Tidur) }
        } else {
            items(st.memory.reversed(), key = { it.id }) { m ->
                FlatCard(padding = PaddingValues(start = 16.dp, end = 6.dp, top = 8.dp, bottom = 8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(m.text, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                        Box(Modifier.size(40.dp).clip(CircleShape).clickable { editing = m }, contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.Edit, "Ubah", tint = Tok.Ink3, modifier = Modifier.size(18.dp))
                        }
                        Box(Modifier.size(40.dp).clip(CircleShape).clickable { AiStore.deleteMemory(m.id) }, contentAlignment = Alignment.Center) {
                            Icon(Icons.Outlined.Delete, "Lupakan", tint = Tok.Ink3, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }
}

// =====================================================================
// Tanya cepat yang bisa diatur sendiri
// =====================================================================

@Composable
fun QuickEditDialog(onDismiss: () -> Unit) {
    val st by AiStore.state.collectAsStateWithLifecycle()
    var list by remember { mutableStateOf(st.quick ?: AiStore.defaultQuick) }
    var draft by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Tok.Paper,
        title = { Text("Tanya cepat", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Tombol pertanyaan yang sering kamu pakai. Ketuk ↑ untuk menaikkan urutan.", style = MaterialTheme.typography.bodySmall, color = Tok.Ink2)
                list.forEachIndexed { i, q ->
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Tok.Surface).padding(start = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(q, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f).padding(vertical = 10.dp))
                        if (i > 0) {
                            Box(Modifier.size(36.dp).clip(CircleShape).clickable {
                                list = list.toMutableList().also { l -> l.add(i - 1, l.removeAt(i)) }
                            }, contentAlignment = Alignment.Center) { Icon(Icons.Rounded.KeyboardArrowUp, "Naikkan", modifier = Modifier.size(18.dp)) }
                        }
                        Box(Modifier.size(36.dp).clip(CircleShape).clickable { list = list - q }, contentAlignment = Alignment.Center) {
                            Icon(Icons.Outlined.Delete, "Hapus", tint = Tok.Ink3, modifier = Modifier.size(18.dp))
                        }
                    }
                }
                Spacer(Modifier.height(4.dp))
                TextBox(draft, { draft = it }, "Pertanyaan baru…")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PillButton("Tambah", icon = Icons.Rounded.Add, container = Tok.Card, content = Tok.Ink, onClick = {
                        if (draft.isNotBlank() && list.size < 12) {
                            list = list + draft.trim()
                            draft = ""
                        }
                    })
                    PillButton("Bawaan", container = Tok.Card, content = Tok.Ink, onClick = { list = AiStore.defaultQuick })
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                AiStore.setQuick(if (draft.isNotBlank()) list + draft.trim() else list)
                onDismiss()
            }) { Text("Simpan", color = Tok.Ink) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal", color = Tok.Ink2) } },
    )
}

/** Alasan jawaban kurang tepat → AI memperbaiki, atau cukup simpan nilainya. */
@Composable
fun FeedbackDialog(onDismiss: () -> Unit, onOnlyRate: () -> Unit, onImprove: (String) -> Unit) {
    val reasons = listOf("Salah / tidak akurat", "Kurang lengkap", "Terlalu panjang", "Tidak sesuai pertanyaan", "Sumbernya keliru")
    var picked by remember { mutableStateOf<String?>(null) }
    var note by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Tok.Paper,
        title = { Text("Apa yang kurang?", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                reasons.forEach { r ->
                    Text(
                        r, style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                            .background(if (picked == r) Tok.Ink else Tok.Surface)
                            .clickable { picked = r }.padding(horizontal = 14.dp, vertical = 10.dp),
                        color = if (picked == r) Tok.OnInk else Tok.Ink,
                    )
                }
                TextBox(note, { note = it }, "Detail (opsional)")
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val reason = listOfNotNull(picked, note.trim().ifBlank { null }).joinToString(" — ").ifBlank { "kurang tepat" }
                onImprove(reason)
            }) { Text("Perbaiki jawaban", color = Tok.Ink) }
        },
        dismissButton = { TextButton(onClick = onOnlyRate) { Text("Simpan nilai saja", color = Tok.Ink2) } },
    )
}
```

### `app/src/main/java/id/sinau/ui/AiScreen.kt`
```kotlin
package id.sinau.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.NoteAdd
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.StopCircle
import androidx.compose.material.icons.rounded.ThumbDown
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.sinau.ai.ChatMsg
import id.sinau.ai.SourceRef
import id.sinau.ai.StudyBlock
import id.sinau.data.AiStore
import id.sinau.data.ChatThread
import java.time.ZonedDateTime

private fun copyText(ctx: Context, text: String) {
    val cm = ctx.getSystemService(ClipboardManager::class.java)
    cm.setPrimaryClip(ClipData.newPlainText("Jawaban Blek", text))
    Toast.makeText(ctx, "Disalin.", Toast.LENGTH_SHORT).show()
}

/** Teks jawaban tanpa sintaks tautan internal, untuk disalin/dibagikan. */
private fun shareable(text: String) = text.replace(Regex("""\[([^\]]+)]\(sinau:[^)]+\)"""), "$1")

@Composable
fun AiScreen(vm: AppViewModel, nav: Nav, initialPrompt: String?, courseId: Int? = null) {
    val chat by vm.chat.collectAsStateWithLifecycle()
    val status by vm.aiStatus.collectAsStateWithLifecycle()
    val stream by vm.streamText.collectAsStateWithLifecycle()
    val cfg by vm.aiConfig.collectAsStateWithLifecycle()
    val threads by vm.threads.collectAsStateWithLifecycle()
    val currentId by vm.threadId.collectAsStateWithLifecycle()
    val focus by vm.chatCourse.collectAsStateWithLifecycle()
    val store by AiStore.state.collectAsStateWithLifecycle()
    val speaking by Speaker.speaking.collectAsStateWithLifecycle()
    val d by vm.data.collectAsStateWithLifecycle()
    val now by vm.now.collectAsStateWithLifecycle()
    val ctx = LocalContext.current
    var input by rememberSaveable { mutableStateOf("") }
    var showHistory by rememberSaveable { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    var editQuick by remember { mutableStateOf(false) }
    var feedbackFor by remember { mutableStateOf<Int?>(null) }
    val listState = rememberLazyListState()
    val course = focus?.let { d.byId[it] }

    // Pertanyaan dari layar lain (tugas, matkul) selalu dibuka sebagai percakapan baru.
    LaunchedEffect(initialPrompt, courseId) {
        if (!initialPrompt.isNullOrBlank()) {
            vm.newChat(courseId)
            vm.sendAi(initialPrompt)
        } else if (courseId != null && vm.chatCourse.value != courseId) {
            vm.newChat(courseId)
        }
    }
    DisposableEffect(Unit) { onDispose { Speaker.stop() } }
    // Ikuti jawaban yang sedang ditulis tanpa animasi berulang (lompat langsung ke bawah).
    val streamLen = stream?.length ?: 0
    LaunchedEffect(chat.size, status, streamLen / 200) {
        val count = (if (chat.isEmpty()) 1 else 0) + chat.size + (if (status != null) 1 else 0)
        if (count > 0) listState.scrollToItem(count - 1, scrollOffset = Int.MAX_VALUE / 2)
    }

    if (editQuick) QuickEditDialog { editQuick = false }
    feedbackFor?.let { idx ->
        FeedbackDialog(
            onDismiss = { feedbackFor = null },
            onOnlyRate = {
                vm.rate(idx, -1)
                feedbackFor = null
            },
            onImprove = { reason ->
                feedbackFor = null
                vm.improve(idx, reason)
            },
        )
    }

    Column(Modifier.fillMaxSize().background(Tok.Paper).statusBarsPadding().navigationBarsPadding().imePadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            CircleIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Kembali", nav.pop)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("Asisten", style = MaterialTheme.typography.titleLarge)
                Text(
                    when {
                        !cfg.ready -> "belum diatur"
                        course != null -> "Khusus ${course.nama}"
                        else -> cfg.model + if (cfg.saver) " · hemat" else ""
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = Tok.Ink3, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = if (course != null) Modifier.clickable { nav.course(course.id) } else Modifier,
                )
            }
            CircleIconButton(
                Icons.Rounded.History, "Riwayat chat", { showHistory = !showHistory },
                bg = if (showHistory) Tok.Pink else Tok.Surface,
            )
            Spacer(Modifier.width(8.dp))
            if (chat.isNotEmpty()) {
                CircleIconButton(Icons.Rounded.Edit, "Percakapan baru", { vm.newChat(focus); showHistory = false })
                Spacer(Modifier.width(8.dp))
            }
            Box {
                CircleIconButton(Icons.Rounded.MoreVert, "Menu lain", { menu = true })
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }, containerColor = Tok.Paper) {
                    if (chat.size >= 4) DropdownMenuItem(text = { Text("Ringkas obrolan ini") }, onClick = { menu = false; vm.summarizeChat() })
                    if (course != null) DropdownMenuItem(text = { Text("Chat umum (semua matkul)") }, onClick = { menu = false; vm.newChat(null) })
                    DropdownMenuItem(text = { Text("Riwayat aksi AI") }, onClick = { menu = false; nav.aiLog() })
                    DropdownMenuItem(text = { Text("Memori Blek") }, onClick = { menu = false; nav.memory() })
                    DropdownMenuItem(text = { Text("Atur tanya cepat") }, onClick = { menu = false; editQuick = true })
                    DropdownMenuItem(
                        text = { Text("Pengaturan AI") },
                        leadingIcon = { Icon(Icons.Outlined.Settings, null) },
                        onClick = { menu = false; nav.settings() },
                    )
                }
            }
        }
        if (showHistory) {
            HistoryList(
                vm, threads, currentId, now, d, store.threads,
                modifier = Modifier.weight(1f),
                onOpen = { vm.openThread(it); showHistory = false },
                onDelete = { vm.deleteThread(it) },
                onDeleteAll = { vm.deleteAllThreads() },
                onNew = { vm.newChat(focus); showHistory = false },
            )
        } else {
            LazyColumn(
                Modifier.weight(1f).fillMaxWidth(),
                state = listState,
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (chat.isEmpty()) item {
                    val recent = threads.filter { t -> focus == null || store.threads[t.id.toString()]?.courseId == focus }.take(3)
                    Intro(
                        cfg.ready, recent, now, course?.nama, AiStore.quick(),
                        onSetup = { nav.settings() }, onPick = { vm.sendAi(it) }, onResume = { vm.openThread(it) },
                        onEditQuick = { editQuick = true },
                    )
                }
                itemsIndexed(chat) { i, m ->
                    val isLast = i == chat.lastIndex && status == null
                    Bubble(
                        m, last = isLast,
                        rating = store.ratings[m.id.toString()] ?: 0,
                        speaking = speaking == m.id && m.id > 0,
                        onAccept = { vm.acceptBlocks(i) },
                        onDecide = { a, ok -> vm.decideAction(i, a, ok) },
                        onUndo = { a -> vm.undoAction(i, a) },
                        onApproveAll = { vm.approveAll(i) },
                        onSource = { r -> openSource(ctx, vm, nav, r) },
                        onLink = { url -> openSinauLink(ctx, vm, nav, url) },
                        onSuggest = { s -> vm.sendAi(s) },
                        onDoc = { dref -> openChatDoc(ctx, nav, dref) },
                        onCopy = { copyText(ctx, shareable(m.text)) },
                        onSpeak = { if (speaking == m.id) Speaker.stop() else Speaker.speak(ctx, m.id, m.text) },
                        onShare = {
                            val intent = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, shareable(m.text))
                            runCatching { ctx.startActivity(Intent.createChooser(intent, "Bagikan jawaban")) }
                        },
                        onSave = { vm.saveAnswerAsNote(i) },
                        onRegenerate = if (isLast && status == null) ({ vm.regenerate() }) else null,
                        onRate = { v ->
                            if (v < 0) feedbackFor = i
                            else vm.rate(i, if ((store.ratings[m.id.toString()] ?: 0) == v) 0 else v)
                            Unit
                        },
                    )
                }
                status?.let { s ->
                    item {
                        val live = stream
                        if (live.isNullOrBlank()) Thinking(s)
                        else StreamingBubble(live)
                    }
                }
            }
            Composer(
                vm, input, { input = it }, enabled = status == null,
                onStop = if (status != null) ({ vm.stopAi() }) else null,
                quick = AiStore.quick(),
                onEditQuick = { editQuick = true },
            ) {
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
    courseName: String?,
    quick: List<String>,
    onSetup: () -> Unit,
    onPick: (String) -> Unit,
    onResume: (Long) -> Unit,
    onEditQuick: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        FlatCard(color = Tok.Anchor, padding = PaddingValues(22.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (courseName != null) "Tanya apa saja soal $courseName." else "Tanya apa saja soal kuliahmu.",
                    style = MaterialTheme.typography.headlineSmall,
                    color = Tok.OnAnchor, modifier = Modifier.weight(1f),
                )
                Box(Modifier.size(76.dp).clip(CircleShape).background(Tok.Pink), contentAlignment = Alignment.Center) {
                    Blek(Pose.Mikir, 64.dp, on = Tok.Pink)
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                if (courseName != null) "Percakapan ini fokus ke $courseName: tugas, materi, jadwal, dan catatannya."
                else "Aku Blek. Aku membaca jadwal, tugas, presensi, catatan, dan isi file materimu di Sinau. Aku tidak bisa presensi atau mengumpulkan tugas untukmu.",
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
        }
        if (ready) {
            Row(Modifier.padding(start = 4.dp, top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Tanya cepat", style = MaterialTheme.typography.labelLarge, color = Tok.Ink3, modifier = Modifier.weight(1f))
                Text(
                    "Atur", style = MaterialTheme.typography.labelLarge, color = Tok.Ink2,
                    modifier = Modifier.clip(CircleShape).clickable(onClick = onEditQuick).padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
            quick.forEach { s ->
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
}

@Composable
private fun Bubble(
    m: ChatMsg,
    last: Boolean,
    rating: Int,
    speaking: Boolean,
    onAccept: () -> Unit,
    onDecide: (Int, Boolean) -> Unit,
    onUndo: (Int) -> Unit,
    onApproveAll: () -> Unit,
    onSource: (SourceRef) -> Unit,
    onLink: (String) -> Unit,
    onSuggest: (String) -> Unit,
    onDoc: (id.sinau.ai.DocRef) -> Unit,
    onCopy: () -> Unit,
    onSpeak: () -> Unit,
    onShare: () -> Unit,
    onSave: () -> Unit,
    onRegenerate: (() -> Unit)?,
    onRate: (Int) -> Unit,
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
        ex.docs.forEach { dref -> DocChip(dref.name, onClick = { onDoc(dref) }) }
        val shape = if (mine) RoundedCornerShape(22.dp, 22.dp, 6.dp, 22.dp) else RoundedCornerShape(22.dp, 22.dp, 22.dp, 6.dp)
        if (mine) {
            SelectionContainer {
                Text(
                    m.text, style = MaterialTheme.typography.bodyLarge, color = Tok.OnInk,
                    modifier = Modifier.widthIn(max = 320.dp).clip(shape).background(Tok.Ink)
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                )
            }
        } else {
            SelectionContainer {
                MdView(
                    m.text,
                    modifier = Modifier.widthIn(max = 340.dp).clip(shape).background(Tok.Surface)
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    onLink = onLink,
                )
            }
        }
        // Usulan blok belajar format lama (chat dari versi sebelumnya).
        if (ex.actions.isEmpty()) m.proposal?.let { blocks -> ProposalCard(blocks, m.added, onAccept) }
        if (ex.actions.isNotEmpty()) ActionCards(ex.actions, onDecide, onApproveAll, onUndo)
        SourceChips(ex.sources, if (mine) "Disebut" else "Sumber", onSource)
        if (!mine && m.id > 0) {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                MiniAction(Icons.Rounded.ContentCopy, "Salin", onClick = onCopy)
                MiniAction(if (speaking) Icons.Rounded.StopCircle else Icons.Rounded.VolumeUp, if (speaking) "Berhenti membacakan" else "Bacakan", on = speaking, onClick = onSpeak)
                MiniAction(Icons.Rounded.Share, "Bagikan", onClick = onShare)
                MiniAction(Icons.Rounded.NoteAdd, "Simpan ke catatan", onClick = onSave)
                if (onRegenerate != null) MiniAction(Icons.Rounded.Refresh, "Ulangi jawaban", onClick = onRegenerate)
                MiniAction(Icons.Rounded.ThumbUp, "Membantu", on = rating > 0) { onRate(1) }
                MiniAction(Icons.Rounded.ThumbDown, "Kurang tepat", on = rating < 0) { onRate(-1) }
            }
        }
        if (!mine && last) SuggestionChips(ex.suggestions, onSuggest)
    }
}

@Composable
private fun MiniAction(icon: ImageVector, desc: String, on: Boolean = false, onClick: () -> Unit) {
    Box(
        Modifier.size(36.dp).clip(CircleShape).background(if (on) Tok.Ink else androidx.compose.ui.graphics.Color.Transparent)
            .clickable(onClickLabel = desc, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, desc, tint = if (on) Tok.OnInk else Tok.Ink3, modifier = Modifier.size(18.dp)) }
}

/** Jawaban yang sedang ditulis AI (streaming). */
@Composable
private fun StreamingBubble(text: String) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        MdView(
            text,
            modifier = Modifier.widthIn(max = 340.dp).clip(RoundedCornerShape(22.dp, 22.dp, 22.dp, 6.dp))
                .background(Tok.Surface).padding(horizontal = 16.dp, vertical = 12.dp),
        )
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 6.dp)) {
            Blek(Pose.Baca, 32.dp, animate = false, tappable = false)
            Spacer(Modifier.width(6.dp))
            Text("menulis…", style = MaterialTheme.typography.labelMedium, color = Tok.Ink3)
        }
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
        Blek(Pose.Mikir, 44.dp, tappable = false)
        Spacer(Modifier.width(8.dp))
        CircularProgressIndicator(Modifier.size(16.dp), color = Tok.Ink, strokeWidth = 2.dp)
        Spacer(Modifier.width(10.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2)
    }
}

/** Daftar percakapan tersimpan (riwayat chat), bisa disaring per matkul dan diganti namanya. */
@Composable
private fun HistoryList(
    vm: AppViewModel,
    threads: List<ChatThread>,
    currentId: Long?,
    now: ZonedDateTime,
    d: AppData,
    metas: Map<String, id.sinau.data.ThreadMeta>,
    modifier: Modifier,
    onOpen: (Long) -> Unit,
    onDelete: (Long) -> Unit,
    onDeleteAll: () -> Unit,
    onNew: () -> Unit,
) {
    var confirmAll by remember { mutableStateOf(false) }
    var filter by rememberSaveable { mutableStateOf<Int?>(null) }
    var renaming by remember { mutableStateOf<ChatThread?>(null) }
    val courseIds = remember(threads, metas) { threads.mapNotNull { metas[it.id.toString()]?.courseId }.distinct() }
    val shown = threads.filter { t -> filter == null || metas[t.id.toString()]?.courseId == filter }
    renaming?.let { t ->
        var name by remember(t.id) { mutableStateOf(t.title) }
        AlertDialog(
            onDismissRequest = { renaming = null },
            containerColor = Tok.Paper,
            title = { Text("Ganti nama", style = MaterialTheme.typography.titleLarge) },
            text = {
                BasicTextField(
                    value = name, onValueChange = { name = it.take(60) }, singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = Tok.Ink), cursorBrush = SolidColor(Tok.Ink),
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Tok.Surface).padding(14.dp),
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    if (name.isNotBlank()) vm.renameThread(t.id, name.trim())
                    renaming = null
                }) { Text("Simpan", color = Tok.Ink) }
            },
            dismissButton = { TextButton(onClick = { renaming = null }) { Text("Batal", color = Tok.Ink2) } },
        )
    }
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
        if (courseIds.isNotEmpty()) {
            item {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ChoiceChip("Semua", filter == null) { filter = null }
                    courseIds.forEach { cid -> d.byId[cid]?.let { c -> ChoiceChip(c.nama, filter == cid) { filter = cid } } }
                }
            }
        }
        if (shown.isEmpty()) {
            item { MascotNote("Belum ada percakapan tersimpan. Semua chat baru otomatis tersimpan di HP ini.") }
        }
        shown.forEach { t ->
            item(key = t.id) {
                val cname = metas[t.id.toString()]?.courseId?.let { d.byId[it]?.nama }
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp))
                        .background(if (t.id == currentId) Tok.BlueSoft else Tok.Surface)
                        .clickable { onOpen(t.id) }.padding(start = 18.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(t.title, style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(
                            listOfNotNull(cname, agoText(t.updatedAt, now)).joinToString(" · "),
                            style = MaterialTheme.typography.labelMedium, color = Tok.Ink3,
                        )
                    }
                    Box(
                        Modifier.size(40.dp).clip(CircleShape).clickable { renaming = t },
                        contentAlignment = Alignment.Center,
                    ) { Icon(Icons.Rounded.Edit, "Ganti nama", tint = Tok.Ink3, modifier = Modifier.size(18.dp)) }
                    Box(
                        Modifier.size(40.dp).clip(CircleShape).clickable { onDelete(t.id) },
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
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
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
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import java.io.File
import java.time.ZonedDateTime

/** Hasil cari di isi materi: [page] mulai 1 (null bila tidak diketahui). */
data class MateriHit(val materi: Materi, val page: Int?, val snippet: String)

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
    /** Dokumen terlampir untuk pesan berikutnya, beserta teksnya (diambil di HP). */
    val docAttachments = MutableStateFlow<List<Pair<id.sinau.ai.DocRef, String>>>(emptyList())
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
        attachedDocs = { chat.value.flatMap { it.extras.docs } },
        readAttached = { d -> withContext(Dispatchers.IO) { DocText.extract(appCtx, File(d.path)) } },
        glossary = { Learn.state.value.terms },
        memory = { AiStore.state.value.memory },
        searchMateri = { q, m -> searchMateriForAi(q, m) },
    )
    private val session = AiSession(llm, aiTools)

    val userName: String get() = repo.userName

    init {
        viewModelScope.launch {
            while (true) { delay(60_000); now.value = ZonedDateTime.now(WIB) }
        }
        viewModelScope.launch { data.collect { BlekTalk.data = it } }
    }

    /** Snapshot langsung dari database (tidak menunggu flow UI), dipakai kalender & widget. */
    suspend fun snapshot(): AppData {
        val p = Planner.state.value
        return AppData(
            repo.courses.first(), repo.slots.first(), repo.tasks.first(), repo.exams.first(), repo.sessions.first(),
            p.changes, p.todos, p.autoDone,
        )
    }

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

    /** PDF hasil konversi ETHOL untuk file PPT/DOC [original] (disimpan di samping unduhan). */
    fun previewFileOf(original: File): File =
        File(filesRoot, "pratinjau/${original.parentFile?.name ?: "lain"}/${original.nameWithoutExtension}.pdf")

    /** Konversi PPT/DOC → PDF lewat ETHOL (sekali), lalu [then] dengan file PDF-nya, atau null bila gagal. */
    fun preview(url: String, original: File, then: (File?) -> Unit) {
        val pdf = previewFileOf(original)
        if (pdf.exists() && pdf.length() > 0) {
            then(pdf)
            return
        }
        if (url in downloading.value) return
        viewModelScope.launch {
            downloading.update { it + url }
            message.value = "Menyiapkan pratinjau…"
            try {
                repo.officePreview(url, pdf)
                then(pdf)
            } catch (e: AuthExpired) {
                expired.value = true
            } catch (e: Exception) {
                message.value = "Pratinjau gagal, dibuka di app lain."
                then(null)
            } finally {
                downloading.update { it - url }
            }
        }
    }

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
                val pdf = previewFileOf(f)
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
                    runCatching { id.sinau.system.Routine.reschedule(appCtx, snap) }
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

    /** Teks jawaban yang sedang dialirkan (streaming); null = tidak ada. */
    val streamText = MutableStateFlow<String?>(null)
    /** Matkul yang jadi fokus percakapan ini (chat per matkul); null = umum. */
    val chatCourse = MutableStateFlow<Int?>(null)
    private var aiJob: Job? = null
    private val sessionLock = Mutex()

    /** Bagian teks yang aman ditampilkan selama streaming: tanpa baris SARAN dan token yang belum lengkap. */
    private fun visibleStream(sb: CharSequence): String {
        var t = sb.toString()
        val sug = t.indexOf("\nSARAN:")
        if (sug >= 0) t = t.substring(0, sug)
        val open = t.lastIndexOf("[[")
        if (open >= 0 && t.indexOf("]]", open) < 0) t = t.substring(0, open)
        return Regex("""\[\[(tugas|materi|matkul|todo|hal):[^\]]+]]""").replace(t, "…").trimEnd()
    }

    /** [display] = teks yang tampil di gelembung (bila beda dari instruksi lengkap yang dikirim ke AI). */
    fun sendAi(text: String, display: String? = null) {
        val q = text.trim()
        val imgs = attachments.value
        val refs = mentions.value
        val docs = docAttachments.value
        if ((q.isEmpty() && imgs.isEmpty() && docs.isEmpty()) || aiStatus.value != null) return
        val modelText = q.ifEmpty { if (docs.isNotEmpty()) "Ringkas dokumen ini: poin utama, istilah penting, dan hal yang perlu diperhatikan." else "Lihat gambar ini." }
        val shown = display?.trim()?.ifEmpty { null } ?: modelText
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
        docAttachments.value = emptyList()
        aiStatus.value = when {
            docs.isNotEmpty() -> "Membaca dokumen…"
            imgs.isNotEmpty() -> "Melihat gambar…"
            else -> "Berpikir…"
        }
        val course = chatCourse.value
        aiJob = viewModelScope.launch {
            val partial = StringBuilder()
            var lastEmit = 0L
            fun emit() {
                val t = android.os.SystemClock.uptimeMillis()
                if (t - lastEmit < 60) return
                lastEmit = t
                streamText.value = visibleStream(partial)
            }
            var tid: Long? = null
            try {
                val id0 = threadId.value ?: chatDao.insertThread(
                    ChatThread(title = shown.take(60), createdAt = System.currentTimeMillis(), updatedAt = System.currentTimeMillis())
                ).also { n ->
                    threadId.value = n
                    AiStore.setMeta(n, ThreadMeta(courseId = course))
                }
                tid = id0
                val userExtras = ChatExtras(
                    sources = refs, images = imgs, docs = docs.map { it.first },
                    prompt = modelText.takeIf { it != shown },
                )
                val userId = chatDao.insertMessage(
                    ChatMessage(threadId = id0, role = "user", text = shown, proposal = ChatCodec.encode(userExtras), createdAt = System.currentTimeMillis())
                )
                chat.update { it + ChatMsg("user", shown, id = userId, extras = userExtras) }
                synchronized(turnActions) { turnActions.clear() }
                synchronized(turnSources) { turnSources.clear() }
                val prompt = buildString {
                    append(modelText)
                    if (refs.isNotEmpty()) {
                        append("\n\n(Yang disebut pengguna: ")
                        append(refs.joinToString("; ") { r -> "${r.kind} id ${r.ref} \"${r.label}\"" })
                        append(")")
                    }
                }
                // Isi dokumen hanya dikirim pada giliran ini; di riwayat diganti keterangan supaya hemat kuota.
                val withDocs = if (docs.isEmpty()) prompt else buildString {
                    append(prompt)
                    docs.forEach { (d, text) ->
                        append("\n\n[Lampiran: ").append(d.name)
                        if (text.isBlank()) {
                            append(" — teksnya tidak terbaca (mungkin hasil scan); lihat gambar halamannya bila terlampir.]")
                        } else {
                            append(" — bagian 1 dari ").append(d.parts)
                            if (d.parts > 1) append("; bagian lain bisa dibaca dengan baca_lampiran")
                            append("]\n").append(id.sinau.ai.DocAttach.part(text, 1))
                        }
                    }
                }
                val light = if (docs.isEmpty()) null else prompt + docs.joinToString("") { (d, _) ->
                    "\n[Lampiran: ${d.name} (${d.parts} bagian) — isinya bisa dibaca lagi dengan baca_lampiran]"
                }
                val b64 = withContext(Dispatchers.IO) {
                    imgs.mapNotNull { p -> runCatching { android.util.Base64.encodeToString(File(p).readBytes(), android.util.Base64.NO_WRAP) }.getOrNull() }
                }
                val answer = try {
                    sessionLock.withLock {
                        session.ask(
                            cfg, systemPrompt(course), withDocs, b64, light,
                            onDelta = { piece ->
                                partial.append(piece)
                                emit()
                            },
                        ) { name ->
                            // Teks sebelum alat dipanggil biasanya hanya pengantar: mulai ulang tampilan streaming.
                            partial.clear()
                            streamText.value = null
                            aiStatus.value = toolLabel(name)
                        }
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    "Gagal menghubungi AI: ${e.message ?: "periksa koneksi"}"
                }
                streamText.value = null
                finishAnswer(id0, answer)
                viewModelScope.launch { afterTurn(id0, cfg, shown, answer) }
            } catch (e: CancellationException) {
                // Dihentikan pengguna: simpan yang sudah tertulis supaya tidak hilang.
                val got = partial.toString()
                val t = tid
                withContext(NonCancellable) {
                    streamText.value = null
                    if (t != null) {
                        val stopped = (if (got.isBlank()) "" else got.substringBefore("\nSARAN:").trimEnd() + "\n\n") + "_(dihentikan)_"
                        session.rememberTurn(modelText, stopped)
                        runCatching { finishAnswer(t, stopped) }
                    }
                }
            } catch (e: Exception) {
                message.value = "Chat gagal disimpan: ${e.message}"
            } finally {
                aiStatus.value = null
                streamText.value = null
                aiJob = null
            }
        }
    }

    /** Hentikan jawaban yang sedang ditulis AI. */
    fun stopAi() {
        aiJob?.cancel()
    }

    private suspend fun finishAnswer(tid: Long, answer: String) {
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
    }

    /** Setelah menjawab: ringkas riwayat yang sudah panjang, lalu beri judul percakapan (sekali). */
    private suspend fun afterTurn(tid: Long, cfg: AiConfig, question: String, answer: String) {
        runCatching {
            val compacted = sessionLock.withLock { if (threadId.value == tid) session.compact(cfg) else false }
            if (compacted) chatDao.updateContext(tid, session.snapshot().toString(), System.currentTimeMillis())
        }
        val meta = AiStore.meta(tid)
        if (meta.titled || answer.startsWith("Gagal menghubungi AI")) return
        if (cfg.saver) {
            AiStore.setMeta(tid, meta.copy(titled = true))
            return
        }
        runCatching {
            val msg = llm.complete(
                cfg,
                listOf(buildJsonObject {
                    put("role", "user")
                    put("content", "Buat judul 2–5 kata (bahasa Indonesia, tanpa tanda kutip, tanpa titik) untuk percakapan ini.\n" +
                        "Pengguna: ${question.take(300)}\nAsisten: ${answer.take(500)}\nBalas judulnya saja.")
                }),
                null, maxTokens = 20,
            )
            val title = id.sinau.ai.contentText(msg["content"]).lineSequence().firstOrNull().orEmpty()
                .trim().trim('"', '\'', '.', '*', '#', ' ').take(60)
            if (title.length >= 3) chatDao.rename(tid, title)
        }
        AiStore.setMeta(tid, meta.copy(titled = true))
    }

    /** Ulangi jawaban terakhir: giliran terakhir dibuang lalu pertanyaan yang sama dikirim lagi (beserta lampirannya). */
    fun regenerate() {
        if (aiStatus.value != null) return
        val list = chat.value
        val ui = list.indexOfLast { it.role == "user" }
        if (ui < 0) return
        val user = list[ui]
        viewModelScope.launch {
            sessionLock.withLock { session.rollbackLastTurn((user.extras.prompt ?: user.text).take(30)) }
            list.drop(ui).forEach { m -> if (m.id > 0) runCatching { chatDao.deleteMessage(m.id) } }
            chat.value = list.take(ui)
            threadId.value?.let { t -> runCatching { chatDao.updateContext(t, session.snapshot().toString(), System.currentTimeMillis()) } }
            attachments.value = user.extras.images.filter { File(it).exists() }
            mentions.value = user.extras.sources
            docAttachments.value = withContext(Dispatchers.IO) {
                user.extras.docs.mapNotNull { d -> runCatching { d to DocText.extract(appCtx, File(d.path)) }.getOrNull() }
            }
            sendAi(user.extras.prompt ?: user.text, display = user.text)
        }
    }

    /** Nilai jawaban: 1 = membantu, -1 = kurang, 0 = hapus nilai. */
    fun rate(index: Int, v: Int) {
        val m = chat.value.getOrNull(index) ?: return
        if (m.id > 0) AiStore.rate(m.id, v)
    }

    /** Jawaban kurang tepat → minta AI memperbaiki dengan alasan dari pengguna. */
    fun improve(index: Int, reason: String) {
        rate(index, -1)
        sendAi(
            "Jawabanmu sebelumnya kurang pas: $reason. Perbaiki jawabannya; cek ulang datanya dengan alat bila perlu.",
            display = "👎 $reason · tolong perbaiki",
        )
    }

    /** Simpan satu jawaban AI sebagai catatan (dipicu tombol pengguna). */
    fun saveAnswerAsNote(index: Int) {
        val m = chat.value.getOrNull(index) ?: return
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val q = chat.value.take(index).lastOrNull { it.role == "user" }?.text.orEmpty()
            val title = q.lineSequence().firstOrNull().orEmpty().take(60).ifBlank { "Jawaban Blek" }
            val body = m.text.replace(Regex("""\[([^\]]+)]\(sinau:[^)]+\)"""), "$1")
            repo.saveNote(Note(courseId = chatCourse.value, title = title, body = body, createdAt = now, updatedAt = now))
            message.value = "Disimpan ke Catatan."
        }
    }

    fun summarizeChat() {
        sendAi(
            "Ringkas percakapan kita sejauh ini dalam poin-poin singkat: kesimpulan, keputusan, dan hal yang belum selesai.",
            display = "Ringkas obrolan ini",
        )
    }

    /** Ganti token [[tugas:ID]] / [[materi:ID]] / [[matkul:ID]] / [[todo:ID]] / [[hal:KODE:HAL]] jadi tautan yang bisa diketuk. */
    private fun resolveMentions(text: String): Pair<String, List<SourceRef>> {
        val refs = mutableListOf<SourceRef>()
        val d = data.value
        val out = Regex("""\[\[(tugas|materi|matkul|todo|hal):([^\]]+)]]""").replace(text) { m ->
            val kind = m.groupValues[1]
            val id = m.groupValues[2].trim()
            val label = when (kind) {
                "tugas" -> id.toIntOrNull()?.let { i -> d.tasks.firstOrNull { it.id == i }?.title }
                "materi" -> materi.value.firstOrNull { "${it.courseId}/${it.id}" == id }?.title
                "matkul" -> id.toIntOrNull()?.let { i -> d.byId[i]?.nama }
                "hal" -> {
                    val key = id.substringBeforeLast(':')
                    val page = id.substringAfterLast(':').toIntOrNull()
                    materi.value.firstOrNull { "${it.courseId}/${it.id}" == key }?.let { mt ->
                        mt.title.take(40) + (page?.let { " · hal. $it" } ?: "")
                    }
                }
                else -> Planner.state.value.todos.firstOrNull { it.id == id }?.title
            }
            if (label == null) {
                ""
            } else {
                refs += SourceRef(kind, id, label)
                "[" + label.replace("[", "(").replace("]", ")") + "](sinau:$kind/$id)"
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

    /** Lampirkan dokumen (maks 2 per pesan). PDF hasil scan: 3 halaman pertama ikut dikirim sebagai gambar. */
    fun attachDoc(uri: Uri) {
        viewModelScope.launch {
            message.value = "Membaca dokumen…"
            val res = withContext(Dispatchers.IO) { runCatching { id.sinau.ai.DocAttach.save(appCtx, uri) } }
            res.onSuccess { (d, text) ->
                docAttachments.update { (it + (d to text)).takeLast(2) }
                if (text.isBlank() && d.path.endsWith(".pdf", ignoreCase = true)) {
                    val pages = withContext(Dispatchers.IO) {
                        (0 until 3).mapNotNull { p -> runCatching { pageImageForAi(appCtx, File(d.path), p) }.getOrNull() }
                    }
                    attachments.update { (it + pages).takeLast(3) }
                    message.value = "Teks tidak terbaca; halaman pertama dikirim sebagai gambar."
                } else {
                    message.value = null
                }
            }.onFailure { e -> message.value = e.message ?: "Dokumen tidak bisa dibaca." }
        }
    }

    fun removeDoc(path: String) = docAttachments.update { list -> list.filter { it.first.path != path } }

    /**
     * Cari kata di ISI semua materi yang sudah diunduh (PDF/PPTX/DOCX, PPT/DOC lewat hasil konversi).
     * Teks tiap file diambil sekali lalu disimpan di cache, jadi pencarian berikutnya cepat.
     */
    suspend fun searchMateri(q: String, matkul: String? = null, limit: Int = 30): List<MateriHit> = withContext(Dispatchers.IO) {
        val needle = q.trim()
        if (needle.length < 2) return@withContext emptyList()
        val d = data.value
        val pool = materi.value.filter { m -> m.url?.let { isDownloadable(it) } == true }
            .filter { m -> matkul == null || d.byId[m.courseId]?.nama?.contains(matkul, true) == true }
        val hits = mutableListOf<MateriHit>()
        for (m in pool) {
            val f = localFile(m.url ?: continue, "materi/${m.courseId}")
            if (!f.exists()) continue
            val src = when {
                DocText.readable(f.extension) -> f
                DocText.needsConversion(f.extension) -> previewFileOf(f).takeIf { it.exists() }
                else -> null
            } ?: continue
            val text = runCatching { DocText.extract(appCtx, src) }.getOrNull() ?: continue
            var from = 0
            var n = 0
            while (n < 3 && hits.size < limit) {
                val i = text.indexOf(needle, from, ignoreCase = true)
                if (i < 0) break
                val mark = maxOf(text.lastIndexOf("[Halaman ", i), text.lastIndexOf("[Slide ", i))
                val page = if (mark < 0) null else Regex("""\d+""").find(text, mark)?.value?.toIntOrNull()
                val s = (i - 70).coerceAtLeast(0)
                val e = (i + needle.length + 110).coerceAtMost(text.length)
                hits += MateriHit(m, page, (if (s > 0) "…" else "") + text.substring(s, e).replace(Regex("\\s+"), " ").trim() + "…")
                from = i + needle.length
                n++
            }
            if (hits.size >= limit) break
        }
        hits
    }

    private suspend fun searchMateriForAi(q: String, matkul: String?): kotlinx.serialization.json.JsonElement {
        val hits = searchMateri(q, matkul, 15)
        if (hits.isEmpty()) return buildJsonObject {
            put("hasil", 0)
            put("catatan", "Tidak ditemukan di file yang sudah diunduh. File yang belum diunduh tidak ikut dicari; pakai daftar_materi lalu baca_materi.")
        }
        hits.firstOrNull()?.let { h -> synchronized(turnSources) { turnSources += SourceRef("materi", "${h.materi.courseId}/${h.materi.id}", h.materi.title) } }
        return buildJsonArray {
            hits.forEach { h ->
                addJsonObject {
                    put("materi", h.materi.title)
                    put("matkul", data.value.byId[h.materi.courseId]?.nama ?: "-")
                    put("kode", "${h.materi.courseId}/${h.materi.id}")
                    h.page?.let { put("halaman", it) }
                    put("cuplikan", h.snippet)
                }
            }
        }
    }

    /** Tanya AI tentang satu halaman dokumen: gambar halaman + teksnya dikirim ke chat baru. */
    fun askPage(file: File, title: String, page: Int, question: String, courseId: Int?) {
        viewModelScope.launch {
            val (img, text) = preparePage(appCtx, file, page)
            newChat()
            mentions.value = emptyList()
            attachments.value = listOfNotNull(img)
            val c = courseId?.let { data.value.byId[it] }
            sendAi(
                buildString {
                    append("Pertanyaan tentang halaman ").append(page + 1).append(" dari \"").append(title).append('"')
                    c?.let { append(" (matkul ").append(it.nama).append(", matkul_id ").append(it.id).append(')') }
                    if (img != null) append(". Gambar halamannya terlampir")
                    if (text.isNotBlank()) append(". Teks halamannya:\n---\n").append(text).append("\n---\n") else append(".\n")
                    append("Pertanyaan: ").append(question)
                },
                display = "📄 $title · hal. ${page + 1}\n$question",
            )
        }
    }

    // ---------- Rekaman kuliah ----------

    /** Simpan ringkasan (+ transkrip) rekaman sebagai catatan matkul — dipicu tombol pengguna. */
    fun saveRecordingNote(r: id.sinau.data.Recording) {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val body = buildString {
                append(r.summary.orEmpty().trim())
                if (r.transcript.isNotBlank()) append("\n\n---\n\n## Transkrip\n\n").append(r.transcript)
            }
            val noteId = repo.saveNote(Note(courseId = r.courseId, title = "Rekaman: ${r.title}".take(80), body = body, createdAt = now, updatedAt = now))
            id.sinau.data.Recordings.update(r.id) { it.copy(noteId = noteId) }
            message.value = "Ringkasan disimpan ke Catatan."
        }
    }

    /** Chat baru dengan transkrip rekaman terlampir sebagai dokumen (pengguna tinggal bertanya). */
    fun askRecording(r: id.sinau.data.Recording) {
        if (aiStatus.value != null) return
        viewModelScope.launch {
            val text = buildString {
                r.summary?.let { append("RINGKASAN\n").append(it).append("\n\nTRANSKRIP\n") }
                append(r.transcript)
            }
            val ref = withContext(Dispatchers.IO) {
                val f = File(id.sinau.ai.DocAttach.dir(appCtx), "transkrip_${r.id}.txt")
                f.writeText(text)
                id.sinau.ai.DocRef("Transkrip ${r.title}.txt", f.path, ((text.length + id.sinau.ai.DocAttach.PART - 1) / id.sinau.ai.DocAttach.PART).coerceAtLeast(1))
            }
            newChat()
            mentions.value = emptyList()
            attachments.value = emptyList()
            docAttachments.value = listOf(ref to text)
        }
    }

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
                display = "📷 Foto papan tulis" + (c?.let { " · ${it.nama}" } ?: ""),
            )
        }
    }

    /** Teks/gambar yang dibagikan dari app lain (mis. pengumuman grup WA) → chat baru, AI mengusulkan jadwal/to-do. */
    fun fromShare(text: String?, uris: List<Uri>) {
        viewModelScope.launch {
            val paths = withContext(Dispatchers.IO) {
                uris.take(3).mapNotNull { u -> runCatching { ImageAttach.save(appCtx, u) }.getOrNull() }
            }
            val body = text?.trim().orEmpty().take(6000)
            if (body.isEmpty() && paths.isEmpty()) {
                message.value = "Tidak ada teks atau gambar yang bisa dibaca."
                return@launch
            }
            newChat()
            mentions.value = emptyList()
            attachments.value = paths
            sendAi(
                buildString {
                    append("Ini pesan/pengumuman yang aku bagikan dari aplikasi lain (biasanya grup WA kelas)")
                    if (paths.isNotEmpty()) append(", lihat juga gambarnya")
                    append(". Pahami isinya. Perubahan jadwal kuliah → usulkan ubah_jadwal (cek jadwal dulu). ")
                    append("Tugas/kuis/pengumpulan/barang yang harus dibawa → usulkan tambah_todo dengan tenggat. ")
                    append("Ujian → sebutkan. Kalau tidak ada yang perlu dicatat, cukup ringkas.")
                    if (body.isNotEmpty()) append("\n\n---\n").append(body)
                },
                display = if (body.isNotEmpty()) "📩 $body" else "📩 Gambar dibagikan",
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
                        { (msg, undo) ->
                            // Catat ke riwayat aksi AI supaya bisa dibatalkan nanti.
                            val logId = Planner.newId("L")
                            AiStore.log(
                                AiLogEntry(
                                    logId, act.kind, act.title, act.detail, System.currentTimeMillis(),
                                    undo?.toString(), threadId = threadId.value,
                                )
                            )
                            act.copy(state = PendingAction.DONE, result = msg, logId = logId)
                        },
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

    /** Batalkan aksi dari kartu chat. */
    fun undoAction(msgIndex: Int, actIndex: Int) {
        val id = chat.value.getOrNull(msgIndex)?.extras?.actions?.getOrNull(actIndex)?.logId ?: return
        undoLog(id)
    }

    /** Batalkan aksi AI yang sudah dijalankan (dipicu tombol pengguna di chat atau Riwayat aksi). */
    fun undoLog(id: String) {
        viewModelScope.launch {
            actionLock.withLock {
                message.value = runCatching { performUndo(id) }.getOrElse { "Gagal membatalkan: ${it.message}" }
            }
        }
    }

    private suspend fun performUndo(logId: String): String {
        val e = AiStore.entry(logId) ?: throw IllegalStateException("Riwayat tidak ditemukan")
        if (e.undone) return "Sudah dibatalkan."
        val u = e.undo?.let { runCatching { Json.parseToJsonElement(it) as? JsonObject }.getOrNull() }
            ?: throw IllegalStateException("Aksi ini tidak bisa dibatalkan dari Sinau.")
        fun s(k: String) = (u[k] as? JsonPrimitive)?.contentOrNull
        fun l(k: String) = (u[k] as? JsonPrimitive)?.longOrNull
        when (s("t")) {
            "alarm" -> deleteCustomAlarm(l("id") ?: throw IllegalStateException("id alarm hilang"))
            "alarm_restore" -> {
                val o = u["alarm"] as? JsonObject ?: throw IllegalStateException("Data alarm hilang")
                fun os(k: String) = (o[k] as? JsonPrimitive)?.contentOrNull
                val restored = CustomAlarm(
                    id = (o["id"] as? JsonPrimitive)?.longOrNull ?: System.currentTimeMillis(),
                    label = os("label").orEmpty(),
                    hour = (o["hour"] as? JsonPrimitive)?.intOrNull ?: 6,
                    minute = (o["minute"] as? JsonPrimitive)?.intOrNull ?: 0,
                    days = (o["days"] as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.intOrNull }?.toSet().orEmpty(),
                    at = (o["at"] as? JsonPrimitive)?.longOrNull,
                    enabled = (o["enabled"] as? JsonPrimitive)?.booleanOrNull ?: true,
                )
                if (customAlarms.value.none { it.id == restored.id }) saveCustom(customAlarms.value + restored)
            }
            "skip" -> {
                val k = s("key").orEmpty()
                if (k in Alarms.skipped(appCtx)) Alarms.toggleSkip(appCtx, k)
                refreshAlarms()
            }
            "todo" -> {
                Planner.deleteTodo(s("id").orEmpty())
                plannerChanged()
            }
            "jadwal" -> {
                Planner.deleteChange(s("id").orEmpty())
                plannerChanged()
            }
            "catatan" -> repo.deleteNote(l("id") ?: throw IllegalStateException("id catatan hilang"))
            "deck" -> Study.deleteDeck(s("id").orEmpty())
            "terms" -> (u["ids"] as? JsonArray)?.forEach { el -> (el as? JsonPrimitive)?.contentOrNull?.let { Learn.deleteTerm(it) } }
            "memori" -> AiStore.deleteMemory(s("id").orEmpty())
            else -> throw IllegalStateException("Aksi ini tidak bisa dibatalkan.")
        }
        AiStore.markUndone(logId)
        // Kartu di chat yang sedang terbuka ikut berubah jadi "Dibatalkan".
        val list = chat.value
        list.forEachIndexed { i, m ->
            if (m.extras.actions.none { it.logId == logId }) return@forEachIndexed
            val ex = m.extras.copy(actions = m.extras.actions.map { if (it.logId == logId) it.copy(state = PendingAction.UNDONE) else it })
            chat.update { l -> l.mapIndexed { j, x -> if (j == i) x.copy(extras = ex) else x } }
            if (m.id > 0) runCatching { chatDao.setExtras(m.id, ChatCodec.encode(ex)) }
        }
        return "Dibatalkan: ${e.title}"
    }

    private suspend fun runAction(a: PendingAction): Pair<String, JsonObject?> {
        val p = a.payload
        fun s(k: String) = (p[k] as? JsonPrimitive)?.contentOrNull
        fun l(k: String) = (p[k] as? JsonPrimitive)?.longOrNull
        fun i(k: String) = (p[k] as? JsonPrimitive)?.intOrNull
        return when (a.kind) {
            "alarm" -> {
                val atMs = l("at") ?: throw IllegalStateException("Waktu alarm tidak ada")
                if (atMs <= System.currentTimeMillis()) throw IllegalStateException("Waktunya sudah lewat")
                val before = customAlarms.value.map { it.id }.toSet()
                val res = addOneTimeAlarm(s("judul").orEmpty(), atMs)
                val undo = customAlarms.value.firstOrNull { it.id !in before }?.let { c -> buildJsonObject { put("t", "alarm"); put("id", c.id) } }
                // Cadangan di app Jam HP (hanya bisa untuk ≤ 24 jam lagi).
                if (Alarms.useClockApp(appCtx) && atMs - System.currentTimeMillis() < 86_400_000L) {
                    val z = at(atMs)
                    if (Alarms.setInClockApp(appCtx, s("judul").orEmpty(), z.hour, z.minute)) {
                        return "$res Juga dipasang di app Jam (yang di app Jam hapus manual bila dibatalkan)." to undo
                    }
                }
                res to undo
            }
            "batal_alarm" -> {
                val id = s("id").orEmpty()
                val undo: JsonObject? = when {
                    id.startsWith("c:") -> {
                        val cid = id.removePrefix("c:").toLongOrNull() ?: throw IllegalStateException("id alarm tidak valid")
                        val old = customAlarms.value.firstOrNull { it.id == cid } ?: throw IllegalStateException("Alarm sudah tidak ada")
                        deleteCustomAlarm(cid)
                        buildJsonObject {
                            put("t", "alarm_restore")
                            put("alarm", buildJsonObject {
                                put("id", old.id)
                                put("label", old.label)
                                put("hour", old.hour)
                                put("minute", old.minute)
                                put("days", JsonArray(old.days.map { JsonPrimitive(it) }))
                                old.at?.let { put("at", it) }
                                put("enabled", old.enabled)
                            })
                        }
                    }
                    id.startsWith("p:") -> {
                        val key = id.removePrefix("p:")
                        val toggled = key !in Alarms.skipped(appCtx)
                        if (toggled) Alarms.toggleSkip(appCtx, key)
                        refreshAlarms()
                        if (toggled) buildJsonObject { put("t", "skip"); put("key", key) } else null
                    }
                    else -> throw IllegalStateException("id alarm tidak valid")
                }
                "Alarm dibatalkan." to undo
            }
            "todo" -> {
                val tid = Planner.newId("t")
                Planner.addTodo(
                    Todo(
                        id = tid, title = s("judul").orEmpty().ifBlank { "To-do" }, note = s("catatan"),
                        courseId = i("courseId"), due = l("due"), alarm = (p["alarm"] as? JsonPrimitive)?.booleanOrNull == true,
                        source = "ai", createdAt = System.currentTimeMillis(),
                    ),
                )
                refreshAlarms()
                "To-do ditambahkan." to buildJsonObject { put("t", "todo"); put("id", tid) }
            }
            "jadwal" -> {
                val jid = Planner.newId("j")
                Planner.addChange(
                    ScheduleChange(
                        id = jid, courseId = i("courseId") ?: throw IllegalStateException("Matkul tidak ada"),
                        kind = s("kind") ?: "pindah", date = s("date") ?: throw IllegalStateException("Tanggal tidak ada"),
                        fromStart = s("fromStart"), newDate = s("newDate"), newStart = s("newStart"), newEnd = s("newEnd"),
                        room = s("room"), note = s("note"), createdAt = System.currentTimeMillis(),
                    ),
                )
                plannerChanged()
                "Jadwal minggu itu diperbarui." to buildJsonObject { put("t", "jadwal"); put("id", jid) }
            }
            "catatan" -> {
                val t = System.currentTimeMillis()
                val nid = repo.saveNote(Note(courseId = i("courseId"), title = s("judul").orEmpty(), body = s("isi").orEmpty(), createdAt = t, updatedAt = t))
                "Catatan disimpan." to buildJsonObject { put("t", "catatan"); put("id", nid) }
            }
            "blok" -> {
                val blocks = ChatCodec.blocksFrom(p["blocks"]).orEmpty()
                val n = CalendarSync.addStudyBlocks(appCtx, blocks)
                if (n <= 0) throw IllegalStateException("Aktifkan sinkron kalender di Pengaturan dulu.")
                "$n blok belajar ditambahkan ke kalender (hapus dari app Kalender bila perlu)." to null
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
                val did = Planner.newId("d")
                Study.addDeck(Deck(did, s("judul") ?: "Kartu belajar", i("courseId"), s("sumber"), System.currentTimeMillis(), cards))
                "${cards.size} kartu disimpan. Buka Materi → Belajar & kuis." to buildJsonObject { put("t", "deck"); put("id", did) }
            }
            "glosarium" -> {
                val cid = i("courseId")
                val now = System.currentTimeMillis()
                val base = Planner.newId("g")
                val terms = (p["istilah"] as? JsonArray).orEmpty().mapIndexedNotNull { idx, el ->
                    val o = el as? JsonObject ?: return@mapIndexedNotNull null
                    Term(
                        id = "$base-$idx", courseId = cid,
                        term = (o["t"] as? JsonPrimitive)?.contentOrNull ?: return@mapIndexedNotNull null,
                        def = (o["d"] as? JsonPrimitive)?.contentOrNull ?: return@mapIndexedNotNull null,
                        source = s("sumber"), materi = s("materi"), page = (o["p"] as? JsonPrimitive)?.intOrNull, at = now,
                    )
                }
                if (terms.isEmpty()) throw IllegalStateException("Istilah kosong")
                val existing = Learn.state.value.terms.map { it.id }.toSet()
                val n = Learn.addTerms(terms)
                // Hanya istilah yang benar-benar baru yang dihapus saat dibatalkan.
                val added = Learn.state.value.terms.map { it.id }.filter { it !in existing }
                "${terms.size} istilah disimpan ($n baru). Buka halaman matkul → Glosarium." to
                    buildJsonObject { put("t", "terms"); put("ids", JsonArray(added.map { JsonPrimitive(it) })) }
            }
            "ingat" -> {
                val m = AiStore.addMemory(s("isi") ?: throw IllegalStateException("Isi kosong"))
                "Diingat. Kelola di Pengaturan → Memori Blek." to buildJsonObject { put("t", "memori"); put("id", m.id) }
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
            runCatching { id.sinau.system.TodoWidget.refresh(appCtx) }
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

    /** Percakapan baru; yang lama tetap tersimpan di riwayat. [courseId] = chat khusus satu matkul. */
    fun newChat(courseId: Int? = null) {
        if (aiStatus.value != null) return
        session.reset()
        threadId.value = null
        chat.value = emptyList()
        chatCourse.value = courseId
    }

    fun clearChat() = newChat()

    fun openThread(id: Long) {
        if (aiStatus.value != null) return
        viewModelScope.launch {
            val t = chatDao.thread(id) ?: return@launch
            val msgs = chatDao.messages(id)
            session.restore(runCatching { Json.parseToJsonElement(t.context) as? JsonArray }.getOrNull() ?: JsonArray(emptyList()))
            threadId.value = id
            chatCourse.value = AiStore.meta(id).courseId
            chat.value = msgs.map { m ->
                val ex = ChatCodec.decode(m.proposal)
                ChatMsg(m.role, m.text, ex.blocks, m.added, m.id, ex)
            }
        }
    }

    fun renameThread(id: Long, title: String) {
        viewModelScope.launch {
            chatDao.rename(id, title.take(60))
            AiStore.setMeta(id, AiStore.meta(id).copy(titled = true))
        }
    }

    fun deleteThread(id: Long) {
        viewModelScope.launch {
            chatDao.deleteThread(id)
            AiStore.dropMeta(id)
            if (threadId.value == id) newChat()
        }
    }

    fun deleteAllThreads() {
        viewModelScope.launch {
            chatDao.deleteAll()
            AiStore.dropMeta(null)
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
                val text = Backup.export(repo.noteList(), chatDao, backupExtras())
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
                restoreExtras(Backup.extras(text))
                "Dipulihkan: $n catatan, $t percakapan."
            }.getOrElse { "Gagal memulihkan: ${it.message}" }
        }
    }

    private fun backupExtras(): Map<String, String> = id.sinau.data.BackupExtras.collect(appCtx)

    private fun restoreExtras(x: Map<String, String>) {
        id.sinau.data.BackupExtras.restore(appCtx, x)
        if (x.isNotEmpty()) refreshAlarms()
    }

    // ---------- Diagnostik ----------

    fun diagnostics(): List<Pair<String, String>> = listOf(
        "Sinkron terakhir" to (if (repo.lastSync == 0L) "belum pernah" else agoText(repo.lastSync, ZonedDateTime.now(WIB))),
        "Rekap presensi" to (if (repo.lastAttendanceSync == 0L) "belum pernah berhasil" else agoText(repo.lastAttendanceSync, ZonedDateTime.now(WIB))),
        "Hasil terakhir" to repo.lastAttendanceReport.ifBlank { "-" },
        "Cookie sesi" to appCtx.container.cookies.summary().joinToString("\n").ifBlank { "kosong" },
    )

    private fun systemPrompt(courseId: Int? = null): String {
        val t = ZonedDateTime.now(WIB)
        val name = repo.userName.ifBlank { "mahasiswa" }
        val cfg = aiConfig.value
        val mem = AiStore.state.value.memory
        val focus = courseId?.let { data.value.byId[it] }
        return buildString {
            append("""
Kamu Blek, asisten akademik di aplikasi Sinau untuk $name, mahasiswa PENS pengguna ETHOL.
Sekarang ${dayName(t.toLocalDate())}, ${t.toLocalDate()} pukul ${t.format(hm)} WIB.
Aturan:
- Jawab dalam bahasa Indonesia santai, langsung ke inti${if (cfg.saver) ", sesingkat mungkin" else ""}.
- Format markdown sederhana: **tebal** untuk istilah penting, poin "- ", nomor "1. ", "- [ ] " untuk daftar periksa, "### " untuk subjudul bila jawaban panjang, `kode` dan blok ``` untuk kode/rumus. Jangan pakai tabel.
- Untuk fakta jadwal, tugas, deadline, nilai, ujian, presensi, materi, atau catatan: SELALU panggil alat dulu, jangan menebak. Kalau datanya tidak ada, katakan tidak ada.
- Untuk meringkas, menjelaskan, atau membuat soal dari materi: panggil baca_materi (pakai daftar_materi kalau judulnya belum jelas, atau cari_materi untuk mencari topik di isi semua materi). Kalau isinya panjang, baca bagian berikutnya sebelum menyimpulkan.
- Saat menjelaskan isi materi, kutip halamannya dengan token [[hal:KODE:HALAMAN]] (KODE dari baca_materi/cari_materi), mis. [[hal:123/456:7]]. Token itu jadi tautan yang membuka halaman tersebut.
- Soal latihan: beri nomor, pilihan jawaban bila diminta pilihan ganda, dan kunci jawaban di akhir.
- Kamu tidak bisa melakukan presensi atau mengumpulkan tugas. Arahkan ke tombol di app.
- SEMUA perubahan hanya DIUSULKAN dan baru terjadi setelah pengguna menekan "Setujui" di kartu chat: pasang_alarm, batalkan_alarm, tambah_todo, ubah_jadwal, simpan_catatan, usulkan_blok_belajar, buat_kartu_belajar, usulkan_glosarium, ingat. Jangan pernah bilang sudah dipasang/dibatalkan/ditambahkan; bilang "cek kartunya lalu tekan Setujui". Pengguna juga bisa membatalkan aksi yang sudah disetujui lewat tombol Batalkan.
- Cek dulu sebelum mengusulkan: lihat daftar_todo / daftar_alarm / jadwal supaya tidak mengusulkan yang sudah ada atau bentrok. Kalau hasil alat berisi "peringatan", "dilewati", atau "catatan_cek", sampaikan singkat ke pengguna.
- Untuk menyusun jadwal belajar: pakai alat jadwal dan slot_kosong, lalu panggil usulkan_blok_belajar dengan format YYYY-MM-DDTHH:mm.
- Batalkan alarm: panggil daftar_alarm dulu untuk mendapat id, lalu batalkan_alarm.
- Kuis/kartu belajar dari materi: baca_materi dulu (semua bagian kalau perlu), lalu panggil buat_kartu_belajar berisi 8–15 kartu (campur pilihan ganda 4 opsi dan kartu hafalan, sertakan penjelasan + halaman/slide). Di jawaban cukup ringkas jumlah & topiknya.
- Pengumuman yang ditempel pengguna (mis. dari grup WA) atau foto pengumuman: perubahan jadwal minggu tertentu → ubah_jadwal (cek jadwal dulu); tugas/kuis/pengumpulan baru → tambah_todo dengan tenggatnya. Sebutkan ringkas apa saja yang kamu usulkan.
- Panggil simpan_catatan hanya kalau pengguna meminta mencatat; pasang_alarm hanya kalau pengguna meminta alarm atau minta dibangunkan.
- Usulkan ingat hanya untuk preferensi/fakta tentang pengguna yang jelas berguna di percakapan lain. Jangan simpan data sensitif (password, NIK, kesehatan).
- Kalau pengguna melampirkan gambar atau dokumen, jawab berdasarkan isinya.
- Saat menyebut tugas, materi, matkul, atau to-do TERTENTU yang id-nya kamu dapat dari alat, tulis tokennya sebagai pengganti nama: [[tugas:ID]], [[materi:ID]], [[matkul:ID]], [[todo:ID]]. Jangan tulis namanya lagi di sebelah token.
- Akhiri SETIAP jawaban dengan tepat satu baris terakhir: "SARAN: <opsi 1> | <opsi 2> | <opsi 3>" berisi 2–3 langkah lanjutan singkat (maks 6 kata, ditulis sebagai permintaan pengguna).
- Untuk pertanyaan materi pelajaran umum, jawab dari pengetahuanmu dan bedakan dengan data dari ETHOL.
""".trim())
            if (focus != null) {
                append("\n\nPercakapan ini khusus matkul ${focus.nama} (matkul_id ${focus.id}, dosen ${focus.dosen}). ")
                append("Utamakan tugas, materi, jadwal, dan catatan matkul ini; isi matkul_id ${focus.id} di alat yang memerlukannya.")
            }
            if (mem.isNotEmpty()) {
                append("\n\nYang kamu ingat tentang pengguna (dari memori yang ia setujui):\n")
                mem.takeLast(20).forEach { append("- ").append(it.text).append('\n') }
            }
        }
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
        "baca_lampiran" -> "Membaca lampiran…"
        "cari_materi" -> "Mencari di isi semua materi…"
        "ingat" -> "Menyiapkan memori…"
        "glosarium" -> "Membuka glosarium…"
        "usulkan_glosarium" -> "Menyusun glosarium…"
        "cadangan" -> "Model utama sibuk, pakai model cadangan…"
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

    private fun cleanText(s: String) = s.replace(Regex("(?m)^#{4,6}\\s*"), "### ").trim()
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
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
    "glosarium" -> Icons.Rounded.Description
    "tugas" -> Icons.Outlined.TaskAlt
    "materi", "hal" -> Icons.Rounded.Description
    "kehadiran", "jadwal_src" -> Icons.Outlined.CalendarMonth
    else -> Icons.Outlined.Edit
}

/** Kartu aksi usulan AI. Tidak ada yang berubah sebelum "Setujui" ditekan. */
@Composable
fun ActionCards(
    actions: List<PendingAction>,
    onDecide: (Int, Boolean) -> Unit,
    onApproveAll: () -> Unit,
    onUndo: (Int) -> Unit = {},
) {
    Column(Modifier.widthIn(max = 340.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        actions.forEachIndexed { i, a ->
            val bg = when (a.kind) {
                "alarm", "batal_alarm" -> Tok.PinkSoft
                "todo" -> Tok.GreenSoft
                "jadwal", "blok", "kuis", "glosarium" -> Tok.BlueSoft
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
                    PendingAction.DONE -> Column {
                        Text("✓ ${a.result ?: "Disetujui"}", style = MaterialTheme.typography.labelLarge, color = Tok.GreenInk)
                        val canUndo = a.logId != null && id.sinau.data.AiStore.entry(a.logId)?.undo != null
                        if (canUndo) {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "Batalkan", style = MaterialTheme.typography.labelLarge, color = Tok.Ink,
                                modifier = Modifier.clip(CircleShape).background(Tok.Card).clickable { onUndo(i) }
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                            )
                        }
                    }
                    PendingAction.UNDONE -> Text("↩ Dibatalkan", style = MaterialTheme.typography.labelLarge, color = Tok.Ink3)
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
fun Composer(
    vm: AppViewModel,
    value: String,
    onChange: (String) -> Unit,
    enabled: Boolean,
    onStop: (() -> Unit)? = null,
    quick: List<String> = emptyList(),
    onEditQuick: () -> Unit = {},
    onSend: () -> Unit,
) {
    val ctx = LocalContext.current
    val atts by vm.attachments.collectAsStateWithLifecycle()
    val refs by vm.mentions.collectAsStateWithLifecycle()
    val docs by vm.docAttachments.collectAsStateWithLifecycle()
    var picking by remember { mutableStateOf(false) }
    var attachMenu by remember { mutableStateOf(false) }
    var showQuick by remember { mutableStateOf(false) }
    val pickImage = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) vm.attachImage(uri)
    }
    val pickDoc = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.attachDoc(uri)
    }
    val speech = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        val said = r.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
        if (!said.isNullOrBlank()) onChange(if (value.isBlank()) said else "$value $said")
    }
    if (picking) MentionPicker(vm) { picking = false }

    Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)) {
        if (showQuick && enabled && quick.isNotEmpty()) {
            Row(
                Modifier.horizontalScroll(rememberScrollState()).padding(bottom = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                quick.forEach { q ->
                    Text(
                        q, style = MaterialTheme.typography.labelLarge, maxLines = 1,
                        modifier = Modifier.clip(CircleShape).background(Tok.BlueSoft).clickable {
                            showQuick = false
                            vm.sendAi(q)
                        }.padding(horizontal = 14.dp, vertical = 9.dp),
                    )
                }
                Text(
                    "Atur…", style = MaterialTheme.typography.labelLarge, color = Tok.Ink2,
                    modifier = Modifier.clip(CircleShape).background(Tok.Surface).clickable {
                        showQuick = false
                        onEditQuick()
                    }.padding(horizontal = 14.dp, vertical = 9.dp),
                )
            }
        }
        if (atts.isNotEmpty() || refs.isNotEmpty() || docs.isNotEmpty()) {
            Row(
                Modifier.horizontalScroll(rememberScrollState()).padding(bottom = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                atts.forEach { p -> Thumb(p, 56) { vm.removeAttachment(p) } }
                docs.forEach { (d, _) -> DocChip(d.name, onRemove = { vm.removeDoc(d.path) }) }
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
            Box {
                SmallRound(Icons.Rounded.AttachFile, "Lampirkan gambar atau dokumen") { attachMenu = true }
                DropdownMenu(expanded = attachMenu, onDismissRequest = { attachMenu = false }, containerColor = Tok.Paper) {
                    DropdownMenuItem(
                        text = { Text("Gambar") },
                        leadingIcon = { Icon(Icons.Rounded.AddPhotoAlternate, null) },
                        onClick = {
                            attachMenu = false
                            pickImage.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("Dokumen (PDF, Word, PPT, teks)") },
                        leadingIcon = { Icon(Icons.Rounded.Description, null) },
                        onClick = {
                            attachMenu = false
                            pickDoc.launch(id.sinau.ai.DocAttach.types)
                        },
                    )
                }
            }
            Spacer(Modifier.width(6.dp))
            SmallRound(Icons.Rounded.AlternateEmail, "Sebut tugas atau materi") { picking = true }
            if (quick.isNotEmpty() && value.isBlank()) {
                Spacer(Modifier.width(6.dp))
                SmallRound(Icons.Rounded.Bolt, "Tanya cepat") { showQuick = !showQuick }
            }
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
            val can = enabled && (value.isNotBlank() || atts.isNotEmpty() || docs.isNotEmpty())
            if (onStop != null) {
                Box(
                    Modifier.size(52.dp).clip(CircleShape).background(Tok.Ink).clickable(onClickLabel = "Hentikan jawaban", onClick = onStop),
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Rounded.Stop, "Hentikan", tint = Tok.OnInk, modifier = Modifier.size(24.dp)) }
            } else if (!can && enabled && value.isBlank()) {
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

/** Chip dokumen terlampir (di komposer dengan tombol hapus, di gelembung bisa diketuk untuk dibuka). */
@Composable
fun DocChip(name: String, onClick: (() -> Unit)? = null, onRemove: (() -> Unit)? = null) {
    Row(
        Modifier.widthIn(max = 260.dp).clip(RoundedCornerShape(14.dp)).background(Tok.PinkSoft)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(start = 10.dp, end = if (onRemove != null) 4.dp else 12.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.Description, null, tint = Tok.Ink, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(name, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
        if (onRemove != null) {
            Box(Modifier.size(24.dp).clip(CircleShape).clickable(onClick = onRemove), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Close, "Hapus lampiran", modifier = Modifier.size(14.dp))
            }
        }
    }
}

/** Buka dokumen lampiran chat: PDF di penampil Sinau, lainnya di app lain. */
fun openChatDoc(ctx: android.content.Context, nav: Nav, d: id.sinau.ai.DocRef) {
    val f = java.io.File(d.path)
    if (!f.exists()) {
        android.widget.Toast.makeText(ctx, "File lampiran sudah tidak ada.", android.widget.Toast.LENGTH_SHORT).show()
        return
    }
    if (f.extension.equals("pdf", ignoreCase = true)) nav.pdf(f.path, d.name) else openLocalFile(ctx, f)
}

@Composable
private fun SmallRound(icon: ImageVector, desc: String, onClick: () -> Unit) {
    Box(
        Modifier.padding(bottom = 6.dp).size(40.dp).clip(CircleShape).background(Tok.Surface).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, desc, modifier = Modifier.size(20.dp)) }
}

/** Buka tautan "sinau:jenis/ref" dari teks jawaban AI. */
fun openSinauLink(ctx: android.content.Context, vm: AppViewModel, nav: Nav, url: String) {
    val body = url.removePrefix("sinau:")
    val kind = body.substringBefore('/')
    val ref = body.substringAfter('/', "")
    openSource(ctx, vm, nav, SourceRef(kind, ref.ifEmpty { null }, ""))
}

/** Buka rujukan dari chat (tugas, materi, matkul, kehadiran, alarm, to-do, jadwal, halaman materi). */
fun openSource(ctx: android.content.Context, vm: AppViewModel, nav: Nav, r: SourceRef) {
    when (r.kind) {
        "tugas" -> r.ref?.toIntOrNull()?.let { nav.task(it) } ?: nav.open("tugas")
        "matkul" -> r.ref?.toIntOrNull()?.let { nav.course(it) }
        "materi" -> {
            val m = vm.materi.value.firstOrNull { "${it.courseId}/${it.id}" == r.ref }
            val url = m?.url
            if (m != null && url != null) openMaterial(ctx, vm, nav, url, "materi/${m.courseId}", m.title) else nav.open("materi")
        }
        "hal" -> {
            // ref = "courseId/materiId:halaman"
            val ref = r.ref.orEmpty()
            val key = ref.substringBeforeLast(':')
            val page = ref.substringAfterLast(':', "1").toIntOrNull() ?: 1
            val m = vm.materi.value.firstOrNull { "${it.courseId}/${it.id}" == key }
            val url = m?.url
            if (m != null && url != null) openMaterial(ctx, vm, nav, url, "materi/${m.courseId}", m.title, page = (page - 1).coerceAtLeast(0))
            else nav.open("materi")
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
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Book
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
    dosenEmail: String? = null,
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

    item(key = "ov-dosen") { Appear(2) { DosenCard(c, dosenEmail) } }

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

    item(key = "ov-learn-t") { SectionTitle("Belajar") }
    item(key = "ov-learn") {
        val learn by id.sinau.data.Learn.state.collectAsStateWithLifecycle()
        val terms = learn.terms.count { it.courseId == c.id }
        val nowMs = now.toInstant().toEpochMilli()
        val exam = d.exams.filter { it.courseId == c.id && (it.start ?: 0L) > nowMs }.minByOrNull { it.start ?: Long.MAX_VALUE }
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (exam != null) {
                PillButton(
                    "Persiapan ${if (exam.jenis == 2) "UAS" else "UTS"}", icon = Icons.Rounded.School,
                    container = Tok.Green, content = Tok.Ink, onClick = { nav.prep(exam.id) },
                )
            }
            PillButton(
                if (terms > 0) "Glosarium · $terms" else "Glosarium", icon = Icons.Rounded.Book,
                container = Tok.Card, content = Tok.Ink, onClick = { nav.glossary(c.id) },
            )
            PillButton("Tanya AI", icon = Icons.Rounded.AutoAwesome, container = Tok.Pink, content = Tok.Ink, onClick = { nav.ai(null, c.id) })
            PillButton("Rekam kuliah", icon = Icons.Rounded.Mic, container = Tok.Card, content = Tok.Ink, onClick = { nav.recorder(c.id) })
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

### `app/src/main/java/id/sinau/ui/DocViewer.kt`
```kotlin
package id.sinau.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.graphics.Bitmap
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.util.LruCache
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Undo
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.StickyNote2
import androidx.compose.material.icons.rounded.CleaningServices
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
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import id.sinau.data.Annots
import id.sinau.data.DocAnnot
import id.sinau.data.DocText
import id.sinau.data.Note
import id.sinau.data.PageNote
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.Closeable
import java.io.File
import kotlin.math.hypot
import id.sinau.data.InkStroke as HlStroke
import androidx.compose.ui.graphics.drawscope.Stroke as DrawStroke

// =====================================================================
// PDF: renderer + ukuran halaman + cache bitmap
// =====================================================================

/** PdfRenderer dibungkus supaya aman dipakai dari beberapa coroutine (satu halaman terbuka pada satu waktu). */
class PdfDoc private constructor(private val pfd: ParcelFileDescriptor, private val r: PdfRenderer) : Closeable {
    val pageCount: Int = r.pageCount
    private val w = FloatArray(pageCount)
    private val h = FloatArray(pageCount)
    private val cache = object : LruCache<String, Bitmap>(((Runtime.getRuntime().maxMemory() / 1024) / 8).toInt()) {
        override fun sizeOf(key: String, value: Bitmap) = value.byteCount / 1024
    }
    @Volatile private var closed = false

    init {
        for (i in 0 until pageCount) {
            r.openPage(i).use { p ->
                w[i] = p.width.toFloat().coerceAtLeast(1f)
                h[i] = p.height.toFloat().coerceAtLeast(1f)
            }
        }
    }

    /** tinggi/lebar halaman. */
    fun aspect(i: Int): Float = if (i in 0 until pageCount) h[i] / w[i] else 1.414f

    /** Halaman utuh pada ukuran [width] px (tinggi mengikuti rasio). */
    fun render(i: Int, width: Int): Bitmap? {
        val bw = width.coerceIn(1, 2000)
        val key = "$i@$bw"
        cache.get(key)?.let { return it }
        val bh = (bw * aspect(i)).toInt().coerceIn(1, 4000)
        val b = synchronized(this) {
            if (closed) return null
            runCatching {
                r.openPage(i).use { p ->
                    Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888).also { bmp ->
                        bmp.eraseColor(android.graphics.Color.WHITE)
                        p.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    }
                }
            }.getOrNull()
        } ?: return null
        cache.put(key, b)
        return b
    }

    /**
     * Render tajam hanya bagian yang terlihat saat di-zoom: halaman selebar [cw] px, diperbesar [s] kali,
     * digeser [ox],[oy] dari tengah layar berukuran [vw]×[vh].
     */
    fun renderViewport(i: Int, vw: Int, vh: Int, cw: Float, s: Float, ox: Float, oy: Float): Bitmap? {
        if (vw <= 0 || vh <= 0) return null
        return synchronized(this) { if (closed) null else viewport(i, vw, vh, cw, s, ox, oy) }
    }

    private fun viewport(i: Int, vw: Int, vh: Int, cw: Float, s: Float, ox: Float, oy: Float): Bitmap? =
        runCatching {
            r.openPage(i).use { p ->
                val k = cw / w[i] * s
                val tx = vw / 2f - cw * s / 2f + ox
                val ch = cw * aspect(i)
                val ty = vh / 2f - ch * s / 2f + oy
                val bmp = Bitmap.createBitmap(vw, vh, Bitmap.Config.ARGB_8888)
                val canvas = android.graphics.Canvas(bmp)
                canvas.drawRect(tx, ty, tx + cw * s, ty + ch * s, Paint().apply { color = android.graphics.Color.WHITE })
                val m = Matrix().apply {
                    setScale(k, k)
                    postTranslate(tx, ty)
                }
                p.render(bmp, null, m, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                bmp
            }
        }.getOrNull()

    override fun close() {
        synchronized(this) {
            if (closed) return
            closed = true
            runCatching { r.close() }
            runCatching { pfd.close() }
        }
        cache.evictAll()
    }

    companion object {
        fun open(file: File): PdfDoc? = runCatching {
            val pfd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
            try {
                PdfDoc(pfd, PdfRenderer(pfd))
            } catch (e: Exception) {
                pfd.close()
                throw e
            }
        }.getOrNull()
    }
}

/** Gambar halaman untuk dikirim ke AI (sisi terpanjang ≤ 1400 px, JPEG). */
fun pageImageForAi(ctx: Context, file: File, page: Int): String? {
    val doc = PdfDoc.open(file) ?: return null
    return doc.use { d ->
        val a = d.aspect(page)
        val width = if (a >= 1f) (1400 / a).toInt() else 1400
        val bmp = d.render(page, width) ?: return@use null
        val out = File(id.sinau.ai.ImageAttach.dir(ctx), "hal_${System.currentTimeMillis()}.jpg")
        out.outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 85, it) }
        out.path
    }
}

/** Warna stabilo: pink, biru, hijau (nilai palet terang supaya tetap cerah di atas kertas putih). */
private val HL = listOf(Color(0xFFFF9ECB), Color(0xFF9CCFFF), Color(0xFF8EE3AC))

private enum class Tool { None, Stabilo, Hapus }

private tailrec fun Context.activity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.activity()
    else -> null
}

// =====================================================================
// Layar penampil
// =====================================================================

/**
 * Penampil dokumen: daftar halaman (gulir) dan mode halaman (layar penuh, cubit untuk zoom, ketuk 2× untuk zoom,
 * stabilo, catatan per halaman, tanya AI tentang halaman). PPT/DOC sudah dikonversi ke PDF sebelum sampai sini.
 * [original] = file asli (untuk "App lain" & kunci anotasi), [startPage] mulai dari 0.
 */
@Composable
fun DocViewerScreen(
    vm: AppViewModel,
    nav: Nav,
    path: String,
    title: String,
    original: String? = null,
    startPage: Int = 0,
    courseId: Int? = null,
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val file = remember(path) { File(path) }
    val key = original ?: path
    var doc by remember { mutableStateOf<PdfDoc?>(null) }
    var failed by remember { mutableStateOf(false) }
    LaunchedEffect(path) {
        val d = withContext(Dispatchers.IO) { PdfDoc.open(file) }
        failed = d == null
        doc = d
    }
    DisposableEffect(path) { onDispose { doc?.close() } }

    var annot by remember(key) { mutableStateOf(Annots.load(ctx, key)) }
    val saveLock = remember { Mutex() }
    fun update(f: (DocAnnot) -> DocAnnot) {
        val n = f(annot).copy(title = title, courseId = courseId ?: annot.courseId)
        annot = n
        scope.launch(Dispatchers.IO) { saveLock.withLock { Annots.save(ctx, n) } }
    }

    val count = doc?.pageCount ?: 0
    var pageMode by rememberSaveable { mutableStateOf(startPage > 0) }
    val pager = rememberPagerState(initialPage = startPage) { count }
    val list = rememberLazyListState(startPage)
    var jump by remember { mutableStateOf(false) }
    var notesOpen by remember { mutableStateOf(false) }
    var asking by remember { mutableStateOf<Int?>(null) }
    var noteFor by remember { mutableStateOf<Int?>(null) }
    val resumeAt = remember(key) { if (startPage == 0 && annot.lastPage > 0) annot.lastPage else null }

    fun openOther() {
        openLocalFile(ctx, File(original ?: path))
    }
    fun goPage(i: Int) {
        val p = i.coerceIn(0, (count - 1).coerceAtLeast(0))
        scope.launch {
            if (pageMode) pager.scrollToPage(p) else list.scrollToItem(p)
        }
    }

    // Ingat halaman terakhir.
    val current = if (pageMode) pager.currentPage else list.firstVisibleItemIndex
    LaunchedEffect(current, count) {
        if (count == 0) return@LaunchedEffect
        delay(1200)
        if (annot.lastPage != current) update { it.copy(lastPage = current) }
    }

    BackHandler(enabled = pageMode) {
        val p = pager.currentPage
        pageMode = false
        scope.launch { list.scrollToItem(p) }
    }

    Box(Modifier.fillMaxSize().background(Tok.Paper)) {
        val d = doc
        when {
            failed -> Column(Modifier.fillMaxSize().statusBarsPadding().padding(12.dp)) {
                ViewerBar(title, null, onBack = nav.pop, onOther = ::openOther)
                Spacer(Modifier.height(12.dp))
                EmptyNote("Dokumen tidak bisa dibuka di sini. Coba \"App lain\".")
            }
            d == null -> Column(
                Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Blek(Pose.Baca, 96.dp)
                Spacer(Modifier.height(8.dp))
                Text("Membuka…", style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2)
            }
            pageMode -> PageMode(
                d, pager, title, annot,
                onBack = {
                    val p = pager.currentPage
                    pageMode = false
                    scope.launch { list.scrollToItem(p) }
                },
                onJump = { jump = true },
                onNote = { noteFor = it },
                onAsk = { asking = it },
                update = ::update,
            )
            else -> Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
                ViewerBar(
                    title, "${(list.firstVisibleItemIndex + 1).coerceAtMost(count)}/$count",
                    onBack = nav.pop, onOther = ::openOther, onPages = { jump = true },
                    onNotes = if (annot.notes.isNotEmpty()) ({ notesOpen = true }) else null,
                )
                if (resumeAt != null && list.firstVisibleItemIndex == 0) {
                    Row(Modifier.padding(horizontal = 12.dp).padding(bottom = 8.dp)) {
                        PillButton("Lanjut hal. ${resumeAt + 1}", onClick = { goPage(resumeAt) }, container = Tok.Blue, content = Tok.Ink)
                    }
                }
                BoxWithConstraints(Modifier.fillMaxSize()) {
                    val widthPx = constraints.maxWidth - with(LocalDensity.current) { 24.dp.roundToPx() }
                    LazyColumn(
                        state = list,
                        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(count) { i ->
                            ListPage(d, i, widthPx, annot, onOpen = {
                                scope.launch { pager.scrollToPage(i) }
                                pageMode = true
                            })
                        }
                        item {
                            Text(
                                "Ketuk halaman untuk memperbesar, stabilo, atau tanya AI.",
                                style = MaterialTheme.typography.labelMedium, color = Tok.Ink3,
                                modifier = Modifier.fillMaxWidth().padding(8.dp),
                            )
                        }
                    }
                }
            }
        }
    }

    if (jump && count > 0) JumpDialog(count, onDismiss = { jump = false }) { goPage(it) }
    noteFor?.let { p ->
        PageNoteDialog(p, annot.noteOf(p)?.text.orEmpty(), onDismiss = { noteFor = null }) { text ->
            update { a ->
                val rest = a.notes.filter { it.page != p }
                a.copy(notes = if (text.isBlank()) rest else (rest + PageNote(p, text.trim(), System.currentTimeMillis())).sortedBy { it.page })
            }
            noteFor = null
        }
    }
    if (notesOpen) {
        NotesListDialog(
            annot, onDismiss = { notesOpen = false },
            onGo = { p ->
                notesOpen = false
                goPage(p)
            },
            onToNote = {
                val body = buildString {
                    append("Catatan dari **").append(title).append("**\n\n")
                    annot.notes.sortedBy { it.page }.forEach { n -> append("- **Hal. ").append(n.page + 1).append("** — ").append(n.text.replace("\n", " ")).append('\n') }
                }
                val now = System.currentTimeMillis()
                vm.saveNote(Note(courseId = courseId, title = "Catatan: $title".take(80), body = body.trimEnd(), createdAt = now, updatedAt = now))
                vm.message.value = "Disimpan ke Catatan."
                notesOpen = false
            },
        )
    }
    asking?.let { p ->
        AskPageDialog(p, onDismiss = { asking = null }) { q ->
            asking = null
            vm.askPage(file, title, p, q, courseId)
            nav.ai(null)
        }
    }
}

@Composable
private fun ViewerBar(
    title: String,
    pages: String?,
    onBack: () -> Unit,
    onOther: () -> Unit,
    onPages: (() -> Unit)? = null,
    onNotes: (() -> Unit)? = null,
) {
    Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
        CircleIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Kembali", onBack)
        Spacer(Modifier.width(10.dp))
        Text(
            title, style = MaterialTheme.typography.titleMedium, maxLines = 1,
            overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
        )
        if (pages != null) {
            Text(
                pages, style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.clip(CircleShape).background(Tok.Surface)
                    .then(if (onPages != null) Modifier.clickable(onClick = onPages) else Modifier)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            )
            Spacer(Modifier.width(6.dp))
        }
        if (onNotes != null) {
            CircleIconButton(Icons.Rounded.StickyNote2, "Catatan halaman", onNotes)
            Spacer(Modifier.width(6.dp))
        }
        CircleIconButton(Icons.Rounded.OpenInNew, "Buka di app lain", onOther)
    }
}

@Composable
private fun ListPage(d: PdfDoc, i: Int, widthPx: Int, annot: DocAnnot, onOpen: () -> Unit) {
    val bmp by produceState<ImageBitmap?>(null, d, i, widthPx) {
        value = withContext(Dispatchers.IO) { d.render(i, widthPx)?.asImageBitmap() }
    }
    val shape = RoundedCornerShape(12.dp)
    val strokes = remember(annot.strokes, i) { annot.strokes.filter { it.page == i } }
    val note = annot.noteOf(i)
    Column {
        Box(
            Modifier.fillMaxWidth().aspectRatio(1f / d.aspect(i)).clip(shape).border(1.dp, Tok.Line, shape)
                .background(Color.White)
                // Cubit dua jari di halaman juga membuka mode zoom.
                .pointerInput(Unit) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        do {
                            val ev = awaitPointerEvent()
                            if (ev.changes.count { it.pressed } >= 2) {
                                onOpen()
                                break
                            }
                        } while (ev.changes.any { it.pressed })
                    }
                }
                .clickable(onClick = onOpen),
        ) {
            bmp?.let { Image(it, contentDescription = "Halaman ${i + 1}", modifier = Modifier.fillMaxSize()) }
            if (strokes.isNotEmpty()) StrokesCanvas(strokes, null, Modifier.fillMaxSize())
        }
        Row(Modifier.padding(start = 4.dp, top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("${i + 1}", style = MaterialTheme.typography.labelMedium, color = Tok.Ink3)
            if (note != null) {
                Spacer(Modifier.width(8.dp))
                Text(
                    "📝 ${note.text}", style = MaterialTheme.typography.labelMedium, color = Tok.Ink2,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun StrokesCanvas(strokes: List<HlStroke>, live: Pair<List<Offset>, HlStroke>?, modifier: Modifier) {
    Canvas(modifier) {
        strokes.forEach { s -> drawHl(s.pts, s.color, s.w) }
        live?.let { (pts, s) ->
            val flat = ArrayList<Float>(pts.size * 2)
            pts.forEach { p ->
                flat += p.x / size.width
                flat += p.y / size.height
            }
            drawHl(flat, s.color, s.w)
        }
    }
}

private fun DrawScope.drawHl(pts: List<Float>, color: Int, w: Float) {
    if (pts.size < 2) return
    val path = Path()
    path.moveTo(pts[0] * size.width, pts[1] * size.height)
    var i = 2
    if (pts.size == 2) path.lineTo(pts[0] * size.width + 0.5f, pts[1] * size.height)
    while (i + 1 < pts.size) {
        path.lineTo(pts[i] * size.width, pts[i + 1] * size.height)
        i += 2
    }
    drawPath(
        path, HL.getOrElse(color) { HL[0] }, alpha = 0.55f,
        style = DrawStroke(width = w * size.width, cap = StrokeCap.Round, join = StrokeJoin.Round),
        blendMode = BlendMode.Multiply,
    )
}

@Composable
private fun PageMode(
    d: PdfDoc,
    pager: androidx.compose.foundation.pager.PagerState,
    title: String,
    annot: DocAnnot,
    onBack: () -> Unit,
    onJump: () -> Unit,
    onNote: (Int) -> Unit,
    onAsk: (Int) -> Unit,
    update: ((DocAnnot) -> DocAnnot) -> Unit,
) {
    val ctx = LocalContext.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    var chrome by remember { mutableStateOf(true) }
    var full by rememberSaveable { mutableStateOf(false) }
    var landscape by rememberSaveable { mutableStateOf(false) }
    var tool by remember { mutableStateOf(Tool.None) }
    var color by rememberSaveable { mutableStateOf(0) }
    var zoomed by remember { mutableStateOf(false) }
    val added = remember { mutableStateListOf<Long>() }

    // Layar penuh: sembunyikan status bar & navigasi (geser dari tepi untuk memunculkan sementara).
    DisposableEffect(full) {
        val win = ctx.activity()?.window
        val ctl = win?.let { WindowCompat.getInsetsController(it, view) }
        if (full) {
            ctl?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            ctl?.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            ctl?.show(WindowInsetsCompat.Type.systemBars())
        }
        onDispose { ctl?.show(WindowInsetsCompat.Type.systemBars()) }
    }
    DisposableEffect(landscape) {
        val act = ctx.activity()
        act?.requestedOrientation = if (landscape) ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        else ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        onDispose { act?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED }
    }
    LaunchedEffect(pager.currentPage) { zoomed = false }

    Box(Modifier.fillMaxSize().background(Tok.Paper)) {
        HorizontalPager(
            state = pager,
            modifier = Modifier.fillMaxSize().then(if (full) Modifier else Modifier.systemBarsPadding()),
            userScrollEnabled = tool == Tool.None && !zoomed,
            beyondViewportPageCount = 1,
            key = { it },
        ) { i ->
            ZoomPage(
                d, i, annot.strokes.filter { it.page == i }, tool, color,
                onTap = { chrome = !chrome },
                onZoom = { z -> if (i == pager.currentPage) zoomed = z },
                onStroke = { s ->
                    added += s.id
                    update { a -> a.copy(strokes = a.strokes + s) }
                },
                onErase = { id -> update { a -> a.copy(strokes = a.strokes.filter { it.id != id }) } },
            )
        }

        if (chrome || tool != Tool.None) {
            // Bilah atas
            Row(
                Modifier.fillMaxWidth().align(Alignment.TopCenter)
                    .then(if (full) Modifier else Modifier.statusBarsPadding())
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CircleIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Daftar halaman", onBack)
                Spacer(Modifier.width(8.dp))
                Text(
                    title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).clip(CircleShape).background(Tok.Surface).padding(horizontal = 12.dp, vertical = 8.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    "${pager.currentPage + 1}/${d.pageCount}", style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.clip(CircleShape).background(Tok.Surface).clickable(onClick = onJump)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                )
                Spacer(Modifier.width(6.dp))
                CircleIconButton(Icons.Rounded.ScreenRotation, if (landscape) "Kembali tegak" else "Putar mendatar", { landscape = !landscape })
                Spacer(Modifier.width(6.dp))
                CircleIconButton(
                    if (full) Icons.Rounded.FullscreenExit else Icons.Rounded.Fullscreen,
                    if (full) "Keluar layar penuh" else "Layar penuh", { full = !full },
                )
            }

            // Bilah bawah
            Column(
                Modifier.fillMaxWidth().align(Alignment.BottomCenter)
                    .then(if (full) Modifier else Modifier.navigationBarsPadding())
                    .padding(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (tool != Tool.None) {
                    Row(
                        Modifier.clip(CircleShape).background(Tok.Surface).padding(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        HL.forEachIndexed { k, c ->
                            Box(
                                Modifier.size(36.dp).clip(CircleShape).background(c)
                                    .then(if (tool == Tool.Stabilo && color == k) Modifier.border(3.dp, Tok.Ink, CircleShape) else Modifier)
                                    .clickable {
                                        color = k
                                        tool = Tool.Stabilo
                                    },
                            )
                        }
                        ToolChip(Icons.Rounded.CleaningServices, "Hapus", tool == Tool.Hapus) { tool = Tool.Hapus }
                        ToolChip(Icons.Rounded.Undo, "Urungkan", false) {
                            val last = added.removeLastOrNull()
                            if (last != null) update { a -> a.copy(strokes = a.strokes.filter { it.id != last }) }
                        }
                        ToolChip(Icons.Rounded.Check, "Selesai", true) { tool = Tool.None }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        if (tool == Tool.Hapus) "Ketuk goresan untuk menghapus." else "Geser satu jari untuk menyorot. Dua jari untuk zoom.",
                        style = MaterialTheme.typography.labelMedium, color = Tok.Ink2,
                        modifier = Modifier.clip(CircleShape).background(Tok.Surface).padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                } else {
                    Row(
                        Modifier.clip(CircleShape).background(Tok.Surface).horizontalScroll(rememberScrollState()).padding(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        ToolChip(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, "Sebelumnya", false) {
                            scope.launch { pager.animateScrollToPage((pager.currentPage - 1).coerceAtLeast(0)) }
                        }
                        ToolChip(Icons.Rounded.Brush, "Stabilo", false) { tool = Tool.Stabilo }
                        val hasNote = annot.noteOf(pager.currentPage) != null
                        ToolChip(Icons.Rounded.EditNote, if (hasNote) "Catatan ✓" else "Catatan", hasNote) { onNote(pager.currentPage) }
                        ToolChip(Icons.Rounded.AutoAwesome, "Tanya AI", false) { onAsk(pager.currentPage) }
                        ToolChip(Icons.AutoMirrored.Rounded.KeyboardArrowRight, "Berikutnya", false) {
                            scope.launch { pager.animateScrollToPage((pager.currentPage + 1).coerceAtMost(d.pageCount - 1)) }
                        }
                    }
                    annot.noteOf(pager.currentPage)?.let { n ->
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "📝 ${n.text}", style = MaterialTheme.typography.bodySmall, maxLines = 3, overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Tok.Surface)
                                .clickable { onNote(pager.currentPage) }.padding(horizontal = 12.dp, vertical = 8.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ToolChip(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, on: Boolean, onClick: () -> Unit) {
    val labelled = label.length > 1 && label !in setOf("Sebelumnya", "Berikutnya", "Urungkan", "Hapus", "Selesai")
    Row(
        Modifier.height(40.dp).clip(CircleShape).background(if (on) Tok.Ink else Color.Transparent)
            .clickable(onClick = onClick).padding(horizontal = if (labelled) 12.dp else 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, label, tint = if (on) Tok.OnInk else Tok.Ink, modifier = Modifier.size(22.dp))
        if (labelled) {
            Spacer(Modifier.width(6.dp))
            Text(label, style = MaterialTheme.typography.labelLarge, color = if (on) Tok.OnInk else Tok.Ink)
        }
    }
}

/** Satu halaman yang bisa dicubit/digeser; gambar tajam dirender ulang untuk bagian terlihat setelah zoom berhenti. */
@Composable
private fun ZoomPage(
    d: PdfDoc,
    index: Int,
    strokes: List<HlStroke>,
    tool: Tool,
    color: Int,
    onTap: () -> Unit,
    onZoom: (Boolean) -> Unit,
    onStroke: (HlStroke) -> Unit,
    onErase: (Long) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val strokesNow by rememberUpdatedState(strokes)
    val tapNow by rememberUpdatedState(onTap)
    val zoomNow by rememberUpdatedState(onZoom)
    val strokeNow by rememberUpdatedState(onStroke)
    val eraseNow by rememberUpdatedState(onErase)
    BoxWithConstraints(Modifier.fillMaxSize().clipToBounds()) {
        val vw = constraints.maxWidth.toFloat()
        val vh = constraints.maxHeight.toFloat()
        val aspect = d.aspect(index)
        val cw = if (vw * aspect <= vh) vw else vh / aspect
        val ch = cw * aspect
        val density = LocalDensity.current
        val cwDp = with(density) { cw.toDp() }
        val chDp = with(density) { ch.toDp() }

        var scale by remember { mutableStateOf(1f) }
        var off by remember { mutableStateOf(Offset.Zero) }
        fun clamp(o: Offset, s: Float): Offset {
            val mx = ((cw * s - vw) / 2f).coerceAtLeast(0f)
            val my = ((ch * s - vh) / 2f).coerceAtLeast(0f)
            return Offset(o.x.coerceIn(-mx, mx), o.y.coerceIn(-my, my))
        }

        val base by produceState<ImageBitmap?>(null, d, index, cw) {
            value = withContext(Dispatchers.IO) { d.render(index, cw.toInt().coerceAtMost(1600))?.asImageBitmap() }
        }
        var sharp by remember { mutableStateOf<Pair<ImageBitmap, Triple<Float, Float, Float>>?>(null) }
        LaunchedEffect(scale, off, cw) {
            if (scale <= 1.05f) {
                sharp = null
                return@LaunchedEffect
            }
            delay(220)
            val s = scale
            val o = off
            val b = withContext(Dispatchers.IO) { d.renderViewport(index, vw.toInt(), vh.toInt(), cw, s, o.x, o.y) }
            sharp = b?.let { it.asImageBitmap() to Triple(s, o.x, o.y) }
        }
        val sharpNow = sharp?.takeIf { it.second == Triple(scale, off.x, off.y) }?.first

        val layer = Modifier.align(Alignment.Center).size(cwDp, chDp).graphicsLayer {
            scaleX = scale
            scaleY = scale
            translationX = off.x
            translationY = off.y
        }

        Box(
            Modifier.fillMaxSize()
                .pointerInput(tool, cw, vw, vh) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        do {
                            val ev = awaitPointerEvent()
                            val n = ev.changes.count { it.pressed }
                            if (n >= 2 || (scale > 1.01f && tool == Tool.None)) {
                                val z = ev.calculateZoom()
                                val pan = ev.calculatePan()
                                val c = ev.calculateCentroid(useCurrent = true)
                                if (c.isSpecified && (z != 1f || pan != Offset.Zero)) {
                                    val ns = (scale * z).coerceIn(1f, 5f)
                                    val cc = c - Offset(vw / 2f, vh / 2f)
                                    val no = cc - (cc - off) * (ns / scale) + pan
                                    scale = ns
                                    off = clamp(no, ns)
                                    zoomNow(ns > 1.01f)
                                    ev.changes.forEach { if (it.positionChanged()) it.consume() }
                                }
                            }
                        } while (ev.changes.any { it.pressed })
                        if (scale < 1.03f) {
                            scale = 1f
                            off = Offset.Zero
                            zoomNow(false)
                        }
                    }
                }
                .then(
                    if (tool == Tool.None) Modifier.pointerInput(cw, vw, vh) {
                        detectTapGestures(
                            onTap = { tapNow() },
                            onDoubleTap = { pos ->
                                val from = scale
                                val fromOff = off
                                val to = if (from > 1.01f) 1f else 2.5f
                                val cc = pos - Offset(vw / 2f, vh / 2f)
                                val target = if (to == 1f) Offset.Zero else clamp(cc - (cc - fromOff) * (to / from), to)
                                scope.launch {
                                    animate(0f, 1f, animationSpec = spring(stiffness = 500f)) { v, _ ->
                                        scale = from + (to - from) * v
                                        off = fromOff + (target - fromOff) * v
                                    }
                                    zoomNow(to > 1.01f)
                                }
                            },
                        )
                    } else Modifier,
                ),
        ) {
            Box(layer.background(Color.White)) {
                base?.let { Image(it, contentDescription = "Halaman ${index + 1}", modifier = Modifier.fillMaxSize()) }
            }
            if (sharpNow != null) Image(sharpNow, contentDescription = null, modifier = Modifier.fillMaxSize())

            var live by remember { mutableStateOf<List<Offset>?>(null) }
            val draft = HlStroke(index, color, (26f / (cw * scale)).coerceIn(0.006f, 0.06f), emptyList())
            Box(
                layer.pointerInput(tool, color, scale, cw) {
                    when (tool) {
                        Tool.Stabilo -> awaitEachGesture {
                            val down = awaitFirstDown()
                            down.consume()
                            val pts = mutableListOf(down.position)
                            live = pts.toList()
                            var cancelled = false
                            while (true) {
                                val ev = awaitPointerEvent()
                                if (ev.changes.count { it.pressed } >= 2) {
                                    cancelled = true
                                    break
                                }
                                val c = ev.changes.firstOrNull { it.id == down.id } ?: break
                                if (!c.pressed) break
                                if (hypot(c.position.x - pts.last().x, c.position.y - pts.last().y) > 2f) {
                                    pts += c.position
                                    live = pts.toList()
                                }
                                c.consume()
                            }
                            live = null
                            if (!cancelled) {
                                val w = size.width.toFloat().coerceAtLeast(1f)
                                val h = size.height.toFloat().coerceAtLeast(1f)
                                val flat = ArrayList<Float>(pts.size * 2)
                                pts.forEach { p ->
                                    flat += (p.x / w).coerceIn(0f, 1f)
                                    flat += (p.y / h).coerceIn(0f, 1f)
                                }
                                strokeNow(draft.copy(pts = flat, id = System.currentTimeMillis()))
                            }
                        }
                        Tool.Hapus -> detectTapGestures { pos ->
                            val w = size.width.toFloat().coerceAtLeast(1f)
                            val h = size.height.toFloat().coerceAtLeast(1f)
                            val nx = pos.x / w
                            val ny = pos.y / h
                            val hit = strokesNow.map { s ->
                                var best = Float.MAX_VALUE
                                var k = 0
                                while (k + 1 < s.pts.size) {
                                    best = minOf(best, hypot(s.pts[k] - nx, (s.pts[k + 1] - ny) * h / w))
                                    k += 2
                                }
                                s to best - s.w / 2f
                            }.filter { it.second < 0.03f }.minByOrNull { it.second }?.first
                            if (hit != null) eraseNow(hit.id)
                        }
                        Tool.None -> Unit
                    }
                },
            ) {
                StrokesCanvas(strokes, live?.let { it to draft }, Modifier.fillMaxSize())
            }
        }
    }
}

// =====================================================================
// Dialog
// =====================================================================

@Composable
private fun JumpDialog(count: Int, onDismiss: () -> Unit, onGo: (Int) -> Unit) {
    var t by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Tok.Paper,
        title = { Text("Ke halaman", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column {
                InputBox(t, { s -> t = s.filter { it.isDigit() }.take(4) }, "1–$count", keyboard = KeyboardType.Number)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                t.toIntOrNull()?.let { onGo(it - 1) }
                onDismiss()
            }) { Text("Buka", color = Tok.Ink) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal", color = Tok.Ink2) } },
    )
}

@Composable
private fun InputBox(
    value: String,
    onChange: (String) -> Unit,
    placeholder: String,
    minLines: Int = 1,
    keyboard: KeyboardType = KeyboardType.Text,
) {
    BasicTextField(
        value = value, onValueChange = onChange, minLines = minLines,
        textStyle = MaterialTheme.typography.bodyLarge.copy(color = Tok.Ink),
        cursorBrush = SolidColor(Tok.Ink),
        keyboardOptions = KeyboardOptions(keyboardType = keyboard),
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Tok.Surface).padding(14.dp),
        decorationBox = { inner ->
            Box {
                if (value.isEmpty()) Text(placeholder, style = MaterialTheme.typography.bodyLarge, color = Tok.Ink3)
                inner()
            }
        },
    )
}

@Composable
private fun PageNoteDialog(page: Int, initial: String, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var t by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Tok.Paper,
        title = { Text("Catatan hal. ${page + 1}", style = MaterialTheme.typography.titleLarge) },
        text = { Column { InputBox(t, { t = it }, "Poin penting, pertanyaan, rumus…", minLines = 4) } },
        confirmButton = { TextButton(onClick = { onSave(t) }) { Text(if (t.isBlank() && initial.isNotBlank()) "Hapus" else "Simpan", color = Tok.Ink) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal", color = Tok.Ink2) } },
    )
}

@Composable
private fun NotesListDialog(annot: DocAnnot, onDismiss: () -> Unit, onGo: (Int) -> Unit, onToNote: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Tok.Paper,
        title = { Text("Catatan halaman", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                annot.notes.sortedBy { it.page }.forEach { n ->
                    Column(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Tok.Surface)
                            .clickable { onGo(n.page) }.padding(12.dp),
                    ) {
                        Text("Hal. ${n.page + 1}", style = MaterialTheme.typography.labelLarge, color = Tok.Ink3)
                        Text(n.text, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onToNote) { Text("Jadikan catatan", color = Tok.Ink) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Tutup", color = Tok.Ink2) } },
    )
}

@Composable
private fun AskPageDialog(page: Int, onDismiss: () -> Unit, onAsk: (String) -> Unit) {
    var t by remember { mutableStateOf("") }
    val quick = listOf(
        "Jelaskan halaman ini dengan bahasa sederhana",
        "Ringkas poin pentingnya",
        "Buat 3 soal latihan dari halaman ini",
        "Terjemahkan ke Bahasa Indonesia",
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Tok.Paper,
        title = { Text("Tanya hal. ${page + 1}", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                quick.forEach { q ->
                    Text(
                        q, style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Tok.Surface)
                            .clickable { onAsk(q) }.padding(horizontal = 14.dp, vertical = 10.dp),
                    )
                }
                InputBox(t, { t = it }, "Atau tulis pertanyaanmu…", minLines = 2)
            }
        },
        confirmButton = { TextButton(onClick = { if (t.isNotBlank()) onAsk(t.trim()) }) { Text("Tanya", color = Tok.Ink) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal", color = Tok.Ink2) } },
    )
}

/** Teks satu halaman dari hasil DocText ("[Halaman N]" per halaman). */
fun pageTextOf(all: String, page: Int): String {
    val head = "[Halaman ${page + 1}]"
    val start = all.indexOf(head)
    if (start < 0) return ""
    val from = start + head.length
    val next = all.indexOf("[Halaman ", from)
    return all.substring(from, if (next < 0) all.length else next).trim()
}

/** Dipakai vm: gambar + teks halaman untuk ditanyakan ke AI. */
suspend fun preparePage(ctx: Context, file: File, page: Int): Pair<String?, String> = withContext(Dispatchers.IO) {
    val img = runCatching { pageImageForAi(ctx, file, page) }.getOrNull()
    val text = runCatching { pageTextOf(DocText.extract(ctx, file), page) }.getOrDefault("")
    img to text.take(6000)
}
```

### `app/src/main/java/id/sinau/ui/Md.kt`
```kotlin
package id.sinau.ui

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

// =====================================================================
// Markdown ringan untuk catatan (dan nanti jawaban AI):
// # judul, **tebal**, *miring* / _miring_, ~~coret~~, `kode`, - poin, 1. nomor, - [ ] checklist,
// > kutipan, ``` blok kode ```, --- garis, ![](path) gambar.
// =====================================================================

sealed interface MdBlock {
    data class Heading(val level: Int, val text: String) : MdBlock
    data class Para(val text: String) : MdBlock
    data class Bullet(val text: String, val indent: Int) : MdBlock
    data class Numbered(val n: String, val text: String, val indent: Int) : MdBlock
    data class Check(val done: Boolean, val text: String, val line: Int) : MdBlock
    data class Quote(val text: String) : MdBlock
    data class Code(val text: String) : MdBlock
    data class Img(val path: String) : MdBlock
    data object Rule : MdBlock
    data object Gap : MdBlock
}

private val checkRx = Regex("""^(\s*)[-*•]\s+\[( |x|X)]\s+(.*)$""")
private val bulletRx = Regex("""^(\s*)[-*•]\s+(.*)$""")
private val numRx = Regex("""^(\s*)(\d{1,3})[.)]\s+(.*)$""")
private val headRx = Regex("""^(#{1,3})\s+(.*)$""")
private val imgRx = Regex("""^!\[[^\]]*]\(([^)]+)\)\s*$""")

fun parseMd(text: String): List<MdBlock> {
    val out = mutableListOf<MdBlock>()
    val lines = text.lines()
    var i = 0
    val para = StringBuilder()
    fun flush() {
        if (para.isNotEmpty()) {
            out += MdBlock.Para(para.toString())
            para.clear()
        }
    }
    while (i < lines.size) {
        val raw = lines[i]
        val t = raw.trim()
        when {
            t.startsWith("```") -> {
                flush()
                val sb = StringBuilder()
                i++
                while (i < lines.size && !lines[i].trim().startsWith("```")) {
                    if (sb.isNotEmpty()) sb.append('\n')
                    sb.append(lines[i])
                    i++
                }
                out += MdBlock.Code(sb.toString())
            }
            t.isEmpty() -> {
                flush()
                if (out.lastOrNull() !is MdBlock.Gap) out += MdBlock.Gap
            }
            t == "---" || t == "***" -> {
                flush()
                out += MdBlock.Rule
            }
            imgRx.matches(t) -> {
                flush()
                out += MdBlock.Img(imgRx.find(t)!!.groupValues[1])
            }
            headRx.matches(t) -> {
                flush()
                val m = headRx.find(t)!!
                out += MdBlock.Heading(m.groupValues[1].length, m.groupValues[2])
            }
            checkRx.matches(raw) -> {
                flush()
                val m = checkRx.find(raw)!!
                out += MdBlock.Check(m.groupValues[2].isNotBlank(), m.groupValues[3], i)
            }
            bulletRx.matches(raw) && !t.startsWith("**") -> {
                flush()
                val m = bulletRx.find(raw)!!
                out += MdBlock.Bullet(m.groupValues[2], m.groupValues[1].length / 2)
            }
            numRx.matches(raw) -> {
                flush()
                val m = numRx.find(raw)!!
                out += MdBlock.Numbered(m.groupValues[2], m.groupValues[3], m.groupValues[1].length / 2)
            }
            t.startsWith(">") -> {
                flush()
                out += MdBlock.Quote(t.removePrefix(">").trim())
            }
            else -> {
                if (para.isNotEmpty()) para.append('\n')
                para.append(raw.trimEnd())
            }
        }
        i++
    }
    flush()
    while (out.lastOrNull() is MdBlock.Gap) out.removeAt(out.lastIndex)
    while (out.firstOrNull() is MdBlock.Gap) out.removeAt(0)
    return out
}

private val inlineRx = Regex(
    """\[([^\]]+)]\(((?:sinau:|https?:/{2})[^)\s]+)\)|\*\*(.+?)\*\*|__(.+?)__|~~(.+?)~~|`([^`]+)`|\*(?!\s)([^*]+?)\*|(?<![A-Za-z0-9])_(?!\s)([^_]+?)_(?![A-Za-z0-9])"""
)

/**
 * **tebal**, *miring*, _miring_, ~~coret~~, `kode`, [teks](tautan) → teks bergaya.
 * Tautan "sinau:jenis/ref" (rujukan tugas, materi, halaman) memanggil [onLink]; tautan web dibuka di browser.
 */
fun mdInline(
    s: String,
    code: SpanStyle = SpanStyle(fontFamily = FontFamily.Monospace),
    onLink: ((String) -> Unit)? = null,
    linkStyle: SpanStyle = SpanStyle(fontWeight = FontWeight.SemiBold, textDecoration = TextDecoration.Underline),
): AnnotatedString = buildAnnotatedString {
    var last = 0
    inlineRx.findAll(s).forEach { m ->
        append(s.substring(last, m.range.first))
        val g = m.groupValues
        when {
            g[1].isNotEmpty() -> {
                val url = g[2]
                when {
                    url.startsWith("http") -> withLink(LinkAnnotation.Url(url, TextLinkStyles(linkStyle))) { append(g[1]) }
                    onLink != null -> withLink(
                        LinkAnnotation.Clickable(url, TextLinkStyles(linkStyle), linkInteractionListener = { onLink(url) })
                    ) { append(g[1]) }
                    else -> withStyle(linkStyle) { append(g[1]) }
                }
            }
            g[3].isNotEmpty() -> withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(mdInline(g[3], code, onLink, linkStyle)) }
            g[4].isNotEmpty() -> withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(mdInline(g[4], code, onLink, linkStyle)) }
            g[5].isNotEmpty() -> withStyle(SpanStyle(textDecoration = TextDecoration.LineThrough)) { append(g[5]) }
            g[6].isNotEmpty() -> withStyle(code) { append(g[6]) }
            g[7].isNotEmpty() -> withStyle(SpanStyle(fontStyle = FontStyle.Italic)) { append(g[7]) }
            g[8].isNotEmpty() -> withStyle(SpanStyle(fontStyle = FontStyle.Italic)) { append(g[8]) }
        }
        last = m.range.last + 1
    }
    append(s.substring(last))
}

/** Teks polos untuk cuplikan (daftar catatan, notifikasi). */
fun mdPlain(s: String): String = s.lines().joinToString("\n") { line ->
    val t = line.trim()
    when {
        imgRx.matches(t) -> "🖼"
        checkRx.matches(line) -> checkRx.find(line)!!.let { (if (it.groupValues[2].isNotBlank()) "☑ " else "☐ ") + it.groupValues[3] }
        headRx.matches(t) -> headRx.find(t)!!.groupValues[2]
        t.startsWith("```") || t == "---" -> ""
        else -> line
    }
}.replace(Regex("""\*\*|__|~~|`"""), "").replace(Regex("\n{2,}"), "\n").trim()

/** Ganti status checklist pada baris ke-[line]. */
fun toggleCheck(text: String, line: Int): String {
    val lines = text.lines().toMutableList()
    if (line !in lines.indices) return text
    val m = checkRx.find(lines[line]) ?: return text
    val done = m.groupValues[2].isNotBlank()
    lines[line] = "${m.groupValues[1]}- [${if (done) " " else "x"}] ${m.groupValues[3]}"
    return lines.joinToString("\n")
}

@Composable
fun MdView(
    text: String,
    modifier: Modifier = Modifier,
    onToggle: ((Int) -> Unit)? = null,
    onImage: ((File) -> Unit)? = null,
    onLink: ((String) -> Unit)? = null,
) {
    val blocks = remember(text) { parseMd(text) }
    val codeStyle = SpanStyle(fontFamily = FontFamily.Monospace, background = Tok.Card)
    val linkStyle = SpanStyle(color = Tok.BlueInk, fontWeight = FontWeight.SemiBold)
    fun inl(t: String) = mdInline(t, codeStyle, onLink, linkStyle)
    val body = MaterialTheme.typography.bodyLarge
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        blocks.forEach { b ->
            when (b) {
                is MdBlock.Heading -> Text(
                    inl(b.text),
                    style = when (b.level) {
                        1 -> MaterialTheme.typography.headlineSmall
                        2 -> MaterialTheme.typography.titleLarge
                        else -> MaterialTheme.typography.titleMedium
                    },
                    modifier = Modifier.padding(top = 6.dp),
                )
                is MdBlock.Para -> Text(inl(b.text), style = body)
                is MdBlock.Bullet -> Row(Modifier.padding(start = (b.indent * 16).dp)) {
                    Text(if (b.indent == 0) "•" else "◦", style = body, modifier = Modifier.width(18.dp))
                    Text(inl(b.text), style = body, modifier = Modifier.weight(1f))
                }
                is MdBlock.Numbered -> Row(Modifier.padding(start = (b.indent * 16).dp)) {
                    Text("${b.n}.", style = body, modifier = Modifier.widthIn(min = 22.dp).padding(end = 4.dp))
                    Text(inl(b.text), style = body, modifier = Modifier.weight(1f))
                }
                is MdBlock.Check -> Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                        .then(if (onToggle != null) Modifier.clickable { onToggle(b.line) } else Modifier)
                        .padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        Modifier.size(22.dp).clip(RoundedCornerShape(7.dp))
                            .background(if (b.done) Tok.Ink else Tok.Paper)
                            .border(2.dp, Tok.Ink, RoundedCornerShape(7.dp)),
                        contentAlignment = Alignment.Center,
                    ) { if (b.done) Icon(Icons.Rounded.Check, null, tint = Tok.OnInk, modifier = Modifier.size(16.dp)) }
                    Spacer(Modifier.width(10.dp))
                    Text(
                        inl(b.text), style = body,
                        color = if (b.done) Tok.Ink3 else Tok.Ink,
                        textDecoration = if (b.done) TextDecoration.LineThrough else null,
                        modifier = Modifier.weight(1f),
                    )
                }
                is MdBlock.Quote -> Row(Modifier.height(IntrinsicSize.Min)) {
                    Box(Modifier.width(3.dp).fillMaxHeight().clip(CircleShape).background(Tok.Blue))
                    Spacer(Modifier.width(10.dp))
                    Text(inl(b.text), style = body, color = Tok.Ink2)
                }
                is MdBlock.Code -> Text(
                    b.text, style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Tok.Card)
                        .horizontalScroll(rememberScrollState()).padding(12.dp),
                    softWrap = false,
                )
                is MdBlock.Img -> MdImage(b.path, onImage)
                MdBlock.Rule -> Box(Modifier.fillMaxWidth().padding(vertical = 8.dp).height(1.dp).background(Tok.Line))
                MdBlock.Gap -> Spacer(Modifier.height(6.dp))
            }
        }
    }
}

@Composable
private fun MdImage(path: String, onImage: ((File) -> Unit)?) {
    val file = remember(path) { File(path) }
    val bmp by produceState<ImageBitmap?>(null, path) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(file.path, o)
                var sample = 1
                while (o.outWidth / (sample * 2) >= 1080) sample *= 2
                BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = sample })?.asImageBitmap()
            }.getOrNull()
        }
    }
    val shape = RoundedCornerShape(14.dp)
    val img = bmp
    if (img == null) {
        Text(
            if (file.exists()) "Memuat gambar…" else "🖼 Gambar tidak ada di HP ini",
            style = MaterialTheme.typography.labelMedium, color = Tok.Ink3,
            modifier = Modifier.fillMaxWidth().clip(shape).background(Tok.Card).padding(14.dp),
        )
    } else {
        Image(
            img, contentDescription = "Gambar catatan", contentScale = ContentScale.FillWidth,
            modifier = Modifier.fillMaxWidth().clip(shape).border(1.dp, Tok.Line, shape)
                .then(if (onImage != null) Modifier.clickable { onImage(file) } else Modifier),
        )
    }
}

// ---------- Bantuan editor ----------

/** Bungkus pilihan dengan penanda (mis. ** untuk tebal); tanpa pilihan, kursor diletakkan di tengah. */
fun mdWrap(v: TextFieldValue, mark: String): TextFieldValue {
    val s = v.selection.min
    val e = v.selection.max
    val t = v.text
    return if (s == e) {
        TextFieldValue(t.substring(0, s) + mark + mark + t.substring(e), TextRange(s + mark.length))
    } else {
        TextFieldValue(t.substring(0, s) + mark + t.substring(s, e) + mark + t.substring(e), TextRange(s + mark.length, e + mark.length))
    }
}

private val anyPrefix = Regex("""^(\s*)(#{1,3}\s+|[-*•]\s+\[[ xX]]\s+|[-*•]\s+|\d{1,3}[.)]\s+|>\s*)""")

/** Pasang/lepas awalan baris (judul, poin, checklist, nomor, kutipan) di baris kursor. */
fun mdLine(v: TextFieldValue, prefix: String): TextFieldValue {
    val t = v.text
    val cur = v.selection.min.coerceIn(0, t.length)
    val start = t.lastIndexOf('\n', (cur - 1).coerceAtLeast(-1)).let { if (cur == 0) 0 else it + 1 }
    val end = t.indexOf('\n', cur).let { if (it < 0) t.length else it }
    val line = t.substring(start, end)
    val m = anyPrefix.find(line)
    val indent = m?.groupValues?.get(1).orEmpty()
    val existing = m?.groupValues?.get(2).orEmpty()
    val content = if (m != null) line.substring(m.range.last + 1) else line
    val same = existing.trim().replace(Regex("\\[[xX]]"), "[ ]") == prefix.trim()
    val newLine = if (same) indent + content else indent + prefix + content
    val delta = newLine.length - line.length
    val nt = t.substring(0, start) + newLine + t.substring(end)
    val pos = (cur + delta).coerceIn(start, start + newLine.length)
    return TextFieldValue(nt, TextRange(pos))
}

/** Sisipkan blok (gambar, garis, kode) di baris sendiri pada posisi kursor. */
fun mdBlock(v: TextFieldValue, block: String): TextFieldValue {
    val t = v.text
    val cur = v.selection.max.coerceIn(0, t.length)
    val before = t.substring(0, cur)
    val after = t.substring(cur)
    val pre = if (before.isEmpty() || before.endsWith("\n")) "" else "\n"
    val post = if (after.startsWith("\n")) "" else "\n"
    val nt = before + pre + block + post + after
    return TextFieldValue(nt, TextRange((before + pre + block + post).length))
}

/** Enter di baris daftar: lanjutkan poin/checklist/nomor; Enter di poin kosong: akhiri daftar. */
fun mdContinueList(old: TextFieldValue, new: TextFieldValue): TextFieldValue {
    if (new.text.length != old.text.length + 1) return new
    val pos = new.selection.min
    if (pos <= 0 || new.text[pos - 1] != '\n') return new
    val t = new.text
    val lineStart = t.lastIndexOf('\n', pos - 2).let { it + 1 }
    val prev = t.substring(lineStart, pos - 1)
    val m = anyPrefix.find(prev) ?: return new
    val pfx = m.groupValues[2]
    if (pfx.startsWith("#") || pfx.startsWith(">")) return new
    val content = prev.substring(m.range.last + 1)
    if (content.isBlank()) {
        // Poin kosong → hapus awalannya, keluar dari daftar.
        val nt = t.substring(0, lineStart) + t.substring(pos)
        return TextFieldValue(nt, TextRange(lineStart))
    }
    val next = when {
        Regex("""^[-*•]\s+\[[ xX]]""").containsMatchIn(pfx) -> "- [ ] "
        Regex("""^\d""").containsMatchIn(pfx) -> "${(pfx.takeWhile { it.isDigit() }.toIntOrNull() ?: 0) + 1}. "
        else -> pfx
    }
    val ins = m.groupValues[1] + next
    val nt = t.substring(0, pos) + ins + t.substring(pos)
    return TextFieldValue(nt, TextRange(pos + ins.length))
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
    /** [original] = file asli bila [path] hasil konversi PPT/DOC; [page] mulai dari 0. */
    data class Pdf(val path: String, val title: String, val original: String? = null, val page: Int = 0, val courseId: Int? = null) : Route
    data object Notes : Route
    data object Notifs : Route
    data object Settings : Route
    /** [courseId] terisi = chat khusus matkul itu. */
    data class Ai(val prompt: String?, val courseId: Int? = null, val nonce: Long = System.nanoTime()) : Route
    data class Editor(val noteId: Long?, val courseId: Int?) : Route
    data class ExamPage(val id: Int) : Route
    data object Alarms : Route
    data object Kehadiran : Route
    data object Study : Route
    data object Search : Route
    data object Wrapped : Route
    data class Glossary(val courseId: Int?) : Route
    data class Prep(val examId: Int) : Route
    data class Recorder(val courseId: Int?) : Route
    data object AiLog : Route
    data object Memory : Route
}

class Nav(private val push: (Route) -> Unit, val pop: () -> Unit) {
    fun course(id: Int, tab: CourseTab = CourseTab.Ringkasan) = push(Route.CoursePage(id, tab))
    fun task(id: Int) = push(Route.TaskDetail(id))
    fun pdf(path: String, title: String, original: String? = null, page: Int = 0, courseId: Int? = null) =
        push(Route.Pdf(path, title, original, page, courseId))
    fun notes() = push(Route.Notes)
    fun notifs() = push(Route.Notifs)
    fun settings() = push(Route.Settings)
    fun ai(prompt: String?, courseId: Int? = null) = push(Route.Ai(prompt, courseId))
    fun editor(noteId: Long?, courseId: Int?) = push(Route.Editor(noteId, courseId))
    fun exam(id: Int) = push(Route.ExamPage(id))
    fun alarms() = push(Route.Alarms)
    fun kehadiran() = push(Route.Kehadiran)
    fun study() = push(Route.Study)
    fun search() = push(Route.Search)
    fun wrapped() = push(Route.Wrapped)
    fun glossary(courseId: Int?) = push(Route.Glossary(courseId))
    fun prep(examId: Int) = push(Route.Prep(examId))
    fun recorder(courseId: Int?) = push(Route.Recorder(courseId))
    fun aiLog() = push(Route.AiLog)
    fun memory() = push(Route.Memory)
    /** Buka tab/tujuan lewat jalur deep link yang sama dengan notifikasi & widget ("tugas", "agenda", "materi", "home"). */
    fun open(target: String) { DeepLinks.target.value = target }
}

/** Teks/gambar yang dibagikan dari app lain, menunggu dibuka di chat. */
object SharedIn {
    class Payload(val text: String?, val uris: List<android.net.Uri>)
    val payload = MutableStateFlow<Payload?>(null)
    fun take(): Payload? = payload.value.also { payload.value = null }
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
    // Tur perkenalan bersama Blek: sekali setelah login (atau diputar ulang dari Pengaturan).
    LaunchedEffect(Unit) { Tour.checkFirst(ctx) }
    if (Tour.visible) TourDialog(onDone = { Tour.finish(ctx) })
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
            l == "share" -> {
                stack.clear()
                SharedIn.take()?.let { p -> vm.fromShare(p.text, p.uris) }
                nav.ai(null)
            }
            l == "cari" -> nav.search()
            l == "rekam" -> nav.recorder(null)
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
        is Route.Pdf -> key(top) { DocViewerScreen(vm, nav, top.path, top.title, top.original, top.page, top.courseId) }
        Route.Notes -> NotesScreen(vm, nav)
        Route.Notifs -> NotifScreen(vm, nav)
        Route.Settings -> SettingsScreen(vm, nav, onLogout)
        is Route.Ai -> key(top) { AiScreen(vm, nav, top.prompt, top.courseId) }
        is Route.Editor -> key(top) { NoteEditorScreen(vm, top.noteId, top.courseId, onClose = nav.pop) }
        is Route.ExamPage -> key(top) { ExamScreen(vm, nav, top.id) }
        Route.Alarms -> AlarmScreen(vm, nav)
        Route.Kehadiran -> KehadiranScreen(vm, nav)
        Route.Study -> StudyScreen(vm, nav)
        Route.Search -> SearchScreen(vm, nav)
        Route.Wrapped -> WrappedScreen(vm, nav)
        is Route.Glossary -> key(top) { GlossaryScreen(vm, nav, top.courseId) }
        is Route.Prep -> key(top) { PrepScreen(vm, nav, top.examId) }
        is Route.Recorder -> key(top) { RecorderScreen(vm, nav, top.courseId) }
        Route.AiLog -> AiLogScreen(vm, nav)
        Route.Memory -> MemoryScreen(vm, nav)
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
    var inside by remember { mutableStateOf<List<MateriHit>>(emptyList()) }
    var searchingInside by remember { mutableStateOf(false) }
    val learn by id.sinau.data.Learn.state.collectAsStateWithLifecycle()
    LaunchedEffect(q) {
        delay(250)
        chats = if (q.trim().length >= 2) vm.searchChats(q) else emptyList()
        // Isi materi lebih berat: tunggu sedikit lebih lama setelah berhenti mengetik.
        delay(400)
        if (q.trim().length >= 3) {
            searchingInside = true
            inside = vm.searchMateri(q, limit = 20)
            searchingInside = false
        } else {
            inside = emptyList()
        }
    }
    val k = q.trim()
    val groups: List<Pair<String, List<Hit>>> = remember(k, d, materi, notes, study, chats, inside, learn) {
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
            "Isi materi" to inside.map { h ->
                Hit(
                    h.materi.title + (h.page?.let { " · hal. $it" } ?: ""), h.snippet, Icons.Outlined.Book,
                ) {
                    h.materi.url?.let { u -> openMaterial(ctx, vm, nav, u, "materi/${h.materi.courseId}", h.materi.title, page = ((h.page ?: 1) - 1).coerceAtLeast(0)) }
                }
            },
            "Glosarium" to learn.terms.filter { has(it.term) || has(it.def) }.take(6).map { t ->
                Hit(t.term, t.def, Icons.Rounded.School) { nav.glossary(t.courseId) }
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
        item { ScreenTitle("Cari", "Tugas, materi (judul & isi), catatan, glosarium, kartu, dan chat") }
        item { SearchField(q, { q = it }, "Ketik minimal 2 huruf…") }
        when {
            k.length < 2 -> item { MascotNote("Cari apa saja: judul tugas, isi catatan, nama dosen, atau obrolan dengan Blek.", Pose.Baca) }
            groups.isEmpty() -> item {
                MascotNote(
                    if (searchingInside) "Mencari di isi materi…" else "Tidak ketemu \"$k\". Coba kata lain. Isi materi hanya dicari di file yang sudah diunduh.",
                    Pose.Mikir,
                )
            }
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
    var fallback by remember(saved) { mutableStateOf(saved.fallbackModel) }
    var saver by remember(saved) { mutableStateOf(saved.saver) }
    var models by remember { mutableStateOf<List<String>>(emptyList()) }
    var status by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val draft = AiConfig(provider.name, baseUrl.trim(), model.trim(), key.trim(), fallback.trim(), saver)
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
                            fallback = ""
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
                Spacer(Modifier.height(12.dp))
                Field("Model cadangan (opsional)", fallback) { fallback = it }
                Text(
                    "Dipakai otomatis kalau model utama sibuk atau kena batas pemakaian.",
                    style = MaterialTheme.typography.labelMedium, color = Tok.Ink3, modifier = Modifier.padding(top = 4.dp),
                )
                if (models.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        models.filter { it != model }.forEach { m -> ChoiceChip(m, m == fallback, Tok.Green) { fallback = if (fallback == m) "" else m } }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Hemat kuota", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Jawaban lebih singkat, riwayat chat lebih cepat diringkas, hasil alat dipotong, tanpa judul chat dari AI.",
                            style = MaterialTheme.typography.bodySmall, color = Tok.Ink2,
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Switch(
                        checked = saver, onCheckedChange = { saver = it },
                        colors = SwitchDefaults.colors(checkedThumbColor = Tok.OnInk, checkedTrackColor = Tok.Ink),
                    )
                }
                val (req, tok) = remember(status) { id.sinau.ai.AiUsage.today(ctx) }
                Text(
                    "Hari ini: $req permintaan" + if (tok > 0) " · ±${"%,d".format(tok).replace(',', '.')} token" else "",
                    style = MaterialTheme.typography.labelMedium, color = Tok.Ink3, modifier = Modifier.padding(top = 8.dp),
                )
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
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PillButton("Memori Blek", container = Tok.Surface, content = Tok.Ink, onClick = { nav.memory() })
                PillButton("Riwayat aksi AI", container = Tok.Surface, content = Tok.Ink, onClick = { nav.aiLog() })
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
                    "Tekan lama layar utama → Widget → Sinau. Ada widget kuliah berikutnya (presensi & deadline terdekat) dan widget To-do yang bisa dicentang langsung.",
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

        item { AppIconCard() }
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
                            Blek(if (sel) Pose.Senang else Pose.Normal, 56.dp, on = Tok.Card, tint = c, animate = sel, tappable = false)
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

        item { SectionTitle("Rutinitas & libur") }
        item { RoutineCard(vm) }
        item { HolidayCard(vm) }

        item { SectionTitle("Cadangan") }
        item {
            FlatCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Catatan, chat AI, to-do & kartu belajar", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Simpan ke satu file JSON (mis. ke Drive), lalu pulihkan di HP baru. Info dosen & perubahan jadwal ikut tersimpan. Data ETHOL tidak perlu dicadangkan.",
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

        item { AutoBackupCard() }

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

        item { SectionTitle("Bantuan") }
        item { TourCard() }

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
                "Sinau v1.3 · bukan aplikasi resmi PENS", style = MaterialTheme.typography.labelMedium,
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

### `app/src/main/java/id/sinau/ui/Speaker.kt`
```kotlin
package id.sinau.ui

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.widget.Toast
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.util.Locale

/** Bacakan jawaban AI dengan mesin suara HP (Text-to-Speech), Bahasa Indonesia bila tersedia. */
object Speaker {
    private var tts: TextToSpeech? = null
    private var ready = false
    private var pending: Pair<Long, String>? = null
    private val _speaking = MutableStateFlow<Long?>(null)
    /** id pesan yang sedang dibacakan. */
    val speaking: StateFlow<Long?> = _speaking

    private fun plain(text: String): String =
        mdPlain(text.replace(Regex("""\[([^\]]+)]\([^)]+\)"""), "$1"))
            .replace("☐ ", "").replace("☑ ", "").replace("🖼", "")
            .replace(Regex("[*_`#>]+"), "")

    fun speak(ctx: Context, id: Long, text: String) {
        val p = plain(text)
        if (p.isBlank()) return
        val t = tts
        if (t == null) {
            pending = id to p
            val app = ctx.applicationContext
            tts = TextToSpeech(app) init@{ status ->
                ready = status == TextToSpeech.SUCCESS
                if (!ready) {
                    Toast.makeText(app, "Mesin suara HP tidak tersedia.", Toast.LENGTH_SHORT).show()
                    tts = null
                    return@init
                }
                val e = tts ?: return@init
                val id0 = Locale("id", "ID")
                if (e.isLanguageAvailable(id0) >= TextToSpeech.LANG_AVAILABLE) e.language = id0
                else Toast.makeText(app, "Suara Bahasa Indonesia belum terpasang; pakai bahasa bawaan HP.", Toast.LENGTH_LONG).show()
                e.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) = Unit
                    override fun onDone(utteranceId: String?) {
                        if (utteranceId?.endsWith(":akhir") == true) _speaking.value = null
                    }
                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        _speaking.value = null
                    }
                })
                pending?.let { (pid, ptext) -> start(pid, ptext) }
                pending = null
            }
            return
        }
        if (ready) start(id, p) else pending = id to p
    }

    private fun start(id: Long, text: String) {
        val e = tts ?: return
        e.stop()
        val max = (TextToSpeech.getMaxSpeechInputLength() - 100).coerceAtLeast(500)
        val chunks = mutableListOf<String>()
        val sb = StringBuilder()
        // Potong per kalimat supaya tidak melewati batas panjang mesin suara.
        text.split(Regex("(?<=[.!?\n])\\s+")).forEach { s ->
            if (sb.length + s.length + 1 > max && sb.isNotEmpty()) {
                chunks += sb.toString()
                sb.clear()
            }
            sb.append(s).append(' ')
        }
        if (sb.isNotBlank()) chunks += sb.toString()
        _speaking.value = id
        chunks.forEachIndexed { i, c ->
            val tag = "u$id-$i" + if (i == chunks.lastIndex) ":akhir" else ""
            e.speak(c, if (i == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD, null, tag)
        }
    }

    fun stop() {
        tts?.stop()
        pending = null
        _speaking.value = null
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
        id.sinau.data.Learn.init(this)
        id.sinau.data.Recordings.init(this)
        id.sinau.data.AiStore.init(this)
        id.sinau.ai.AiUsage.init(this)
        id.sinau.data.Holidays.init(this)
        id.sinau.data.CourseInfo.init(this)
        id.sinau.system.AutoBackup.schedule(this)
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
