# Update Sinau v0.7

Diterapkan otomatis oleh GitHub Actions (apply_update.py), lalu APK baru di-build ke Releases.
File ini berisi SEMUA perubahan sejak versi di repo (v0.5 + v0.6 + v0.7), jadi aman dipakai walau update sebelumnya belum diterapkan.

Baru di v0.7:
- Halaman login baru: layar sambutan (Blek + ringkasan fitur) → halaman SSO resmi PENS dengan bilah atas
  (alamat situs + gembok, progres memuat, tombol kembali) → layar "Berhasil masuk!". Halaman SSO dimuat di belakang
  sejak awal, jadi kalau sesi SSO masih ada, Sinau masuk sendiri tanpa diketuk. Ada layar "coba lagi" kalau SSO gagal dimuat.
- Blek berwarna: pilih badan hitam, pink, biru, atau hijau di Pengaturan > Maskot. Badan hitam bermuka putih;
  badan berwarna bermuka hitam. Di kartu yang warnanya sama dengan badannya, Blek otomatis jadi hitam supaya tetap kelihatan.
- Animasi:
  - Blek bergerak sesuai pose: halo & baca mengangguk pelan sambil berkedip, hadir & senang melompat, panik gemetar,
    tidur bernapas, mikir memiringkan badan sambil berkedip, alarm bergetar seperti jam berdering. Muncul dengan efek pegas.
  - Kartu dan tombol mengecil sedikit saat ditekan.
  - Cincin dan bar kehadiran terisi pelan-pelan.
  - Layar baru meluncur dari kanan, kembali meluncur dari kiri; ganti tab memudar; tombol tab bergeser halus.
  - Semua animasi mati otomatis kalau "Hapus animasi" / skala animasi 0 di setelan HP.

Dari v0.6:
- Alarm seperti jam (suara alarm, layar penuh di layar kunci, tepat waktu): kuliah pertama, setiap kuliah, deadline, ujian,
  alarm sendiri, tunda/lewati/tes, dan lewat AI ("bangunin aku besok jam 5").
- Maskot Blek flat (8 pose), ikon app, ikon tema Android 13, ikon notifikasi.

Dari v0.5:
- Perbaikan sinkron presensi (refresh benar-benar menarik ulang, gagal tidak mengunci 6 jam, sinkron di latar, cookie refresh tidak dobel).
- Kuliah pengganti terdeteksi dari notif ETHOL; presensi 1-tap + persetujuan kontrak kuliah.
- Sisa jatah absen, hitung mundur deadline, baca semua notifikasi.
- Riwayat chat AI, AI membaca isi materi PDF/PPTX/DOCX, Mode ujian, ekspor/pulihkan catatan + chat.

Dependensi baru (sejak v0.5): com.tom-roush:pdfbox-android:2.0.27.0.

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
        versionCode = 7
        versionName = "0.7"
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
    </application>
</manifest>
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
    private const val VERSION = 1

    suspend fun export(notes: List<Note>, chat: ChatDao): String {
        val threads = chat.threadList()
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
                    val msgs = chat.messages(t.id)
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
        return root.toString()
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

### `app/src/main/java/id/sinau/data/CookieStore.kt`
```kotlin
package id.sinau.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import java.io.File
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Enkripsi AES-GCM dengan kunci di Android Keystore (kunci tidak pernah keluar dari HP). */
object CryptoBox {
    private const val ALIAS = "sinau_cookies"

    private fun key(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        gen.init(
            KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .build()
        )
        return gen.generateKey()
    }

    fun encrypt(plain: ByteArray): ByteArray {
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.ENCRYPT_MODE, key())
        return c.iv + c.doFinal(plain)
    }

    fun decrypt(data: ByteArray): ByteArray {
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, data, 0, 12))
        return c.doFinal(data, 12, data.size - 12)
    }
}

/** Cookie jar OkHttp yang persisten & terenkripsi, khusus cookie ETHOL. */
class CookieStore(context: Context) : CookieJar {
    private val file = File(context.filesDir, "cookies.bin")
    private val base = "https://ethol.pens.ac.id/".toHttpUrl()
    private val jar = linkedMapOf<String, Cookie>()

    init { load() }

    private fun Cookie.id() = "$domain|$path|$name"

    /**
     * Cookie dari server menggantikan cookie bernama sama di path mana pun.
     * Cookie hasil impor WebView semuanya ber-path "/", sedangkan server bisa mengirim ulang cookie refresh
     * dengan path khusus. Tanpa ini jar menyimpan dua cookie bernama sama, server membaca yang lama,
     * refresh gagal, dan sesi dianggap habis tiap ±15 menit.
     */
    @Synchronized
    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
        cookies.forEach { c ->
            jar.entries.removeAll { (_, old) -> old.name == c.name && old.domain == c.domain }
            jar[c.id()] = c
        }
        persist()
    }

    /** Ringkasan untuk layar diagnostik: nama, path, dan masa berlaku. Nilai cookie tidak pernah ditampilkan. */
    @Synchronized
    fun summary(): List<String> = jar.values.map { c ->
        val exp = if (c.persistent) java.time.Instant.ofEpochMilli(c.expiresAt).toString().take(16).replace('T', ' ') else "sesi"
        "${c.name} · path ${c.path} · $exp"
    }

    @Synchronized
    override fun loadForRequest(url: HttpUrl): List<Cookie> {
        val now = System.currentTimeMillis()
        jar.values.removeAll { it.persistent && it.expiresAt < now }
        return jar.values.filter { it.matches(url) }
    }

    @Synchronized
    fun hasSession() = jar.isNotEmpty()

    /** Salin cookie ETHOL dari WebView setelah login CAS (cek beberapa path, cookie refresh bisa ber-path khusus). */
    @Synchronized
    fun importFromWebView() {
        val cm = android.webkit.CookieManager.getInstance()
        val found = linkedMapOf<String, String>()
        listOf("/", "/api/", "/api/auth/", "/api/auth/refresh").forEach { path ->
            cm.getCookie("https://ethol.pens.ac.id$path")?.split(";")?.forEach { part ->
                val i = part.indexOf('=')
                if (i > 0) found[part.substring(0, i).trim()] = part.substring(i + 1).trim()
            }
        }
        jar.clear()
        found.forEach { (name, value) ->
            val c = Cookie.Builder().name(name).value(value)
                .hostOnlyDomain("ethol.pens.ac.id").path("/").secure().httpOnly().build()
            jar[c.id()] = c
        }
        persist()
    }

    /** alsoWebView=false: sesi CAS tetap ada, jadi login ulang otomatis tanpa password. */
    @Synchronized
    fun clear(alsoWebView: Boolean) {
        jar.clear()
        file.delete()
        if (alsoWebView) android.webkit.CookieManager.getInstance().removeAllCookies(null)
    }

    private fun persist() {
        val text = jar.values.joinToString("\n") { it.toString() }
        file.writeBytes(CryptoBox.encrypt(text.toByteArray()))
    }

    private fun load() {
        if (!file.exists()) return
        runCatching {
            String(CryptoBox.decrypt(file.readBytes()))
                .lineSequence().filter { it.isNotBlank() }
                .mapNotNull { Cookie.parse(base, it) }
                .forEach { jar[it.id()] = it }
        }.onFailure { file.delete() }
    }
}
```

### `app/src/main/java/id/sinau/data/Db.kt`
```kotlin
package id.sinau.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.*
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

@Entity data class Course(
    @PrimaryKey val id: Int, val kuliahAsal: Int, val schema: Int, val nama: String,
    val dosen: String, val nomorDosen: Int?, val kelas: String, val colorIndex: Int,
)
@Entity(primaryKeys = ["courseId", "day", "start"])
data class Slot(val courseId: Int, val day: Int, val start: String, val end: String, val room: String?)
@Entity data class Task(
    @PrimaryKey val id: Int, val courseId: Int, val title: String, val description: String?,
    val deadline: Long?, val submittedAt: Long?, val grade: Double?, val fileUrls: String,
    val lecturerNote: String?, val submissionFile: String?,
)
@Entity data class Exam(
    @PrimaryKey val id: Int, val courseId: Int, val jenis: Int,
    val start: Long?, val end: Long?, val room: String?, val url: String?,
)
@Entity data class Notif(
    @PrimaryKey val id: String, val code: String, val text: String,
    val urlWeb: String?, val related: String?, val createdAt: Long, val unread: Boolean,
)
@Entity(primaryKeys = ["courseId", "key"])
data class Session(val courseId: Int, val key: String, val time: Long, val attended: Boolean)
@Entity(primaryKeys = ["courseId", "id"])
data class Materi(val courseId: Int, val id: String, val title: String, val url: String?, val date: Long?, val position: Int)
/** Satu-satunya data pribadi. Kolomnya jangan diubah tanpa menyesuaikan rescueNotes(). */
@Entity data class Note(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val courseId: Int?, val title: String, val body: String,
    val createdAt: Long, val updatedAt: Long,
)

@Dao
abstract class SinauDao {
    @Upsert abstract suspend fun upsertCourses(x: List<Course>)
    @Query("DELETE FROM Course WHERE id NOT IN (:keep)") abstract suspend fun pruneCourses(keep: List<Int>)
    @Query("SELECT * FROM Course ORDER BY nama") abstract fun courses(): Flow<List<Course>>
    @Query("SELECT * FROM Course ORDER BY id") abstract suspend fun courseList(): List<Course>
    @Query("SELECT COUNT(*) FROM Course") abstract suspend fun courseCount(): Int

    @Query("DELETE FROM Slot") abstract suspend fun clearSlots()
    @Insert(onConflict = OnConflictStrategy.REPLACE) abstract suspend fun insertSlots(x: List<Slot>)
    @Transaction open suspend fun replaceSlots(x: List<Slot>) { clearSlots(); insertSlots(x) }
    @Query("SELECT * FROM Slot") abstract fun slots(): Flow<List<Slot>>
    @Query("SELECT * FROM Slot") abstract suspend fun slotList(): List<Slot>

    @Upsert abstract suspend fun upsertTasks(x: List<Task>)
    @Query("DELETE FROM Task WHERE courseId = :courseId AND id NOT IN (:keep)")
    abstract suspend fun pruneTasks(courseId: Int, keep: List<Int>)
    @Query("SELECT * FROM Task ORDER BY deadline") abstract fun tasks(): Flow<List<Task>>
    @Query("SELECT * FROM Task") abstract suspend fun taskList(): List<Task>

    @Upsert abstract suspend fun upsertExams(x: List<Exam>)
    @Query("SELECT * FROM Exam ORDER BY start") abstract fun exams(): Flow<List<Exam>>

    @Upsert abstract suspend fun upsertNotifs(x: List<Notif>)
    @Query("SELECT id FROM Notif") abstract suspend fun notifIds(): List<String>
    @Query("SELECT COUNT(*) FROM Notif") abstract suspend fun notifCount(): Int
    @Query("UPDATE Notif SET unread = :unread WHERE id = :id") abstract suspend fun setUnread(id: String, unread: Boolean)
    @Query("UPDATE Notif SET unread = 0") abstract suspend fun markAllRead()
    @Query("SELECT * FROM Notif WHERE code = :code AND createdAt >= :since ORDER BY createdAt DESC")
    abstract suspend fun notifsSince(code: String, since: Long): List<Notif>
    @Query("SELECT * FROM Notif ORDER BY createdAt DESC") abstract fun notifs(): Flow<List<Notif>>

    @Query("DELETE FROM Session WHERE courseId = :courseId") abstract suspend fun clearSessions(courseId: Int)
    @Insert(onConflict = OnConflictStrategy.REPLACE) abstract suspend fun insertSessions(x: List<Session>)
    @Transaction open suspend fun replaceSessions(courseId: Int, x: List<Session>) {
        clearSessions(courseId); insertSessions(x)
    }
    @Query("SELECT * FROM Session ORDER BY time") abstract fun sessions(): Flow<List<Session>>

    @Query("DELETE FROM Materi WHERE courseId = :courseId") abstract suspend fun clearMateri(courseId: Int)
    @Insert(onConflict = OnConflictStrategy.REPLACE) abstract suspend fun insertMateri(x: List<Materi>)
    @Transaction open suspend fun replaceMateri(courseId: Int, x: List<Materi>) {
        clearMateri(courseId); insertMateri(x)
    }
    @Query("SELECT * FROM Materi ORDER BY courseId, position") abstract fun materi(): Flow<List<Materi>>

    @Query("SELECT * FROM Note ORDER BY updatedAt DESC") abstract fun notes(): Flow<List<Note>>
    @Query("SELECT * FROM Note ORDER BY updatedAt DESC") abstract suspend fun noteList(): List<Note>
    @Insert(onConflict = OnConflictStrategy.REPLACE) abstract suspend fun saveNote(n: Note): Long
    @Query("DELETE FROM Note WHERE id = :id") abstract suspend fun deleteNote(id: Long)
}

private const val DB_VERSION = 3

@Database(
    entities = [Course::class, Slot::class, Task::class, Exam::class, Notif::class, Session::class, Materi::class, Note::class],
    version = DB_VERSION,
    exportSchema = false,
)
abstract class SinauDb : RoomDatabase() {
    abstract fun dao(): SinauDao

    companion object {
        @Volatile private var instance: SinauDb? = null

        fun get(ctx: Context): SinauDb = instance ?: synchronized(this) {
            instance ?: build(ctx).also { instance = it }
        }

        /** Cache ETHOL boleh dibuang saat skema berubah; catatan diselamatkan dulu lalu dimasukkan kembali. */
        private fun build(ctx: Context): SinauDb {
            val rescued = rescueNotes(ctx).toMutableList()
            return Room.databaseBuilder(ctx, SinauDb::class.java, "sinau.db")
                .fallbackToDestructiveMigration()
                .addCallback(object : Callback() {
                    override fun onOpen(db: SupportSQLiteDatabase) {
                        rescued.forEach { db.insert("Note", SQLiteDatabase.CONFLICT_REPLACE, it) }
                        rescued.clear()
                    }
                })
                .build()
        }

        private fun rescueNotes(ctx: Context): List<ContentValues> {
            val f = ctx.getDatabasePath("sinau.db")
            if (!f.exists()) return emptyList()
            return runCatching {
                SQLiteDatabase.openDatabase(f.path, null, SQLiteDatabase.OPEN_READWRITE).use { db ->
                    if (db.version >= DB_VERSION) return@use emptyList()
                    db.rawQuery("SELECT id, courseId, title, body, createdAt, updatedAt FROM Note", null).use { c ->
                        buildList {
                            while (c.moveToNext()) add(ContentValues().apply {
                                put("id", c.getLong(0))
                                if (c.isNull(1)) putNull("courseId") else put("courseId", c.getInt(1))
                                put("title", c.getString(2))
                                put("body", c.getString(3))
                                put("createdAt", c.getLong(4))
                                put("updatedAt", c.getLong(5))
                            })
                        }
                    }
                }
            }.getOrDefault(emptyList())
        }
    }
}
```

### `app/src/main/java/id/sinau/data/DocText.kt`
```kotlin
package id.sinau.data

import android.content.Context
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import java.io.File
import java.util.zip.ZipFile

/** Ambil teks dari materi yang sudah diunduh (PDF, PPTX, DOCX, TXT) supaya bisa dibaca AI. Semua di HP. */
object DocText {
    @Volatile private var pdfReady = false

    private fun initPdf(ctx: Context) {
        if (pdfReady) return
        synchronized(this) {
            if (!pdfReady) {
                PDFBoxResourceLoader.init(ctx.applicationContext)
                pdfReady = true
            }
        }
    }

    /** true kalau formatnya bisa dibaca langsung; PPT/DOC lama dikonversi dulu lewat server ETHOL. */
    fun readable(ext: String) = ext.lowercase() in setOf("pdf", "pptx", "docx", "txt", "md", "csv")
    fun needsConversion(ext: String) = ext.lowercase() in setOf("ppt", "doc", "xls", "xlsx")

    /** Teks mentah, dengan cache di cacheDir supaya ekstraksi berat hanya sekali per file. */
    fun extract(ctx: Context, file: File): String {
        val cache = File(ctx.cacheDir, "materi_teks/${file.name}.${file.length()}.${file.lastModified()}.txt")
        if (cache.exists()) return cache.readText()
        val text = when (file.extension.lowercase()) {
            "pdf" -> pdf(ctx, file)
            "pptx" -> pptx(file)
            "docx" -> docx(file)
            else -> file.readText().take(400_000)
        }.replace(Regex("[ \\t]+"), " ").replace(Regex("\\n{3,}"), "\n\n").trim()
        cache.parentFile?.mkdirs()
        cache.writeText(text)
        return text
    }

    private fun pdf(ctx: Context, file: File): String {
        initPdf(ctx)
        return PDDocument.load(file).use { doc ->
            val pages = doc.numberOfPages
            val stripper = PDFTextStripper()
            val sb = StringBuilder()
            // Per halaman supaya AI bisa menyebut nomor slide/halaman.
            for (p in 1..minOf(pages, 300)) {
                stripper.startPage = p
                stripper.endPage = p
                val t = stripper.getText(doc).trim()
                if (t.isNotEmpty()) sb.append("[Halaman ").append(p).append("]\n").append(t).append("\n\n")
            }
            sb.toString()
        }
    }

    private val pptText = Regex("<a:t>([^<]*)</a:t>")
    private val docxPara = Regex("<w:p[ >].*?</w:p>", RegexOption.DOT_MATCHES_ALL)
    private val docxText = Regex("<w:t[^>]*>([^<]*)</w:t>")
    private val slideNo = Regex("""ppt/slides/slide(\d+)\.xml""")

    private fun pptx(file: File): String = ZipFile(file).use { zip ->
        zip.entries().toList()
            .mapNotNull { e -> slideNo.matchEntire(e.name)?.groupValues?.get(1)?.toIntOrNull()?.let { it to e } }
            .sortedBy { it.first }
            .joinToString("\n\n") { (n, e) ->
                val xml = zip.getInputStream(e).bufferedReader().readText()
                "[Slide $n]\n" + pptText.findAll(xml).joinToString("\n") { unescape(it.groupValues[1]) }
            }
    }

    private fun docx(file: File): String = ZipFile(file).use { zip ->
        val entry = zip.getEntry("word/document.xml") ?: return ""
        val xml = zip.getInputStream(entry).bufferedReader().readText()
        docxPara.findAll(xml).joinToString("\n") { p ->
            docxText.findAll(p.value).joinToString("") { unescape(it.groupValues[1]) }
        }
    }

    private fun unescape(s: String) = s.replace("&lt;", "<").replace("&gt;", ">")
        .replace("&quot;", "\"").replace("&apos;", "'").replace("&amp;", "&")
}
```

### `app/src/main/java/id/sinau/data/EtholApi.kt`
```kotlin
package id.sinau.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import okhttp3.Cache
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.File
import java.util.concurrent.TimeUnit

class AuthExpired : Exception("Sesi ETHOL habis")
class HttpError(val code: Int) : Exception("HTTP $code")

@Serializable data class UserDto(val nomor: Int = 0, val nipnrp: String = "", val nama: String = "")
@Serializable data class ConfigDto(
    @SerialName("tahun_aktif") val tahun: Int = 0,
    @SerialName("semester_aktif") val semester: Int = 0,
)
@Serializable data class MatkulDto(val nama: String = "")
@Serializable data class KuliahDto(
    val nomor: Int,
    @SerialName("kuliah_asal") val kuliahAsal: Int? = null,
    val jenisSchema: Int = 4,
    val matakuliah: MatkulDto = MatkulDto(),
    val dosen: String? = null,
    @SerialName("gelar_dpn") val gelarDpn: String? = null,
    @SerialName("gelar_blk") val gelarBlk: String? = null,
    @SerialName("nomor_dosen") val nomorDosen: Int? = null,
    @SerialName("kode_kelas") val kodeKelas: String? = null,
    val pararel: String? = null,
)
@Serializable data class KuliahRef(val nomor: Int, val jenisSchema: Int? = null)
@Serializable data class HariKuliahReq(val kuliahs: List<KuliahRef>, val tahun: Int, val semester: Int)
@Serializable data class JadwalDto(
    val kuliah: Int,
    @SerialName("nomor_hari") val nomorHari: Int = 0,
    @SerialName("jam_awal") val jamAwal: String = "",
    @SerialName("jam_akhir") val jamAkhir: String = "",
    val ruang: String? = null,
)
@Serializable data class FileDto(val path: String? = null)
@Serializable data class TugasDto(
    val id: Int,
    val title: String = "",
    val description: String? = null,
    val deadline: String? = null,
    val file: List<FileDto> = emptyList(),
    val grade: Double? = null,
    @SerialName("lecturer_note") val lecturerNote: String? = null,
    @SerialName("submission_time") val submissionTime: String? = null,
    @SerialName("submission_file") val submissionFile: String? = null,
)
@Serializable data class UjianWaktu(val nomor: Int = 0, val mulai: String? = null, val selesai: String? = null)
@Serializable data class NamaObj(val nama: String? = null)
@Serializable data class ServerObj(val url: String? = null)
@Serializable data class UjianDto(
    val nomor: Int = 0,
    @SerialName("jenis_ujian") val jenis: Int = 0,
    val ujian: UjianWaktu = UjianWaktu(),
    val ruang: NamaObj = NamaObj(),
    val server: ServerObj = ServerObj(),
)
@Serializable data class SesiDto(val key: String? = null, val open: JsonPrimitive? = null) {
    val isOpen: Boolean
        get() = open?.booleanOrNull ?: open?.intOrNull?.let { it == 1 } ?: !key.isNullOrBlank()
}
@Serializable data class SesiDosenDto(val key: String = "", val waktu: String = "")
@Serializable data class RiwayatDto(val key: String = "", val tanggal: String = "")
@Serializable data class DosenEmailDto(val nama: String = "", val email: String? = null)
@Serializable data class ConferenceDto(val url: String? = null)
@Serializable data class JumlahDto(val jumlah: Int = 0)
@Serializable data class NotifDto(
    val idNotifikasi: String,
    val keterangan: String = "",
    val status: String? = null,
    val urlWeb: String? = null,
    val kodeNotifikasi: String = "",
    val dataTerkait: String? = null,
    val createdAt: String = "",
)
@Serializable data class BacaNotifReq(val idNotifikasi: String)
@Serializable data class BacaSemuaReq(val filterNotif: String)

/** Kontrak kuliah/RPS. Kalau `ada` dan belum disetujui, web ETHOL menolak presensi. */
@Serializable data class KontrakDto(
    val ada: Boolean = false,
    val nomor: Int? = null,
    val isi: String? = null,
    val urlRps: String? = null,
    val namaFile: String? = null,
    val sudahSetuju: Boolean = false,
)
@Serializable data class KontrakSetujuReq(val kuliah: Int, @SerialName("jenis_schema") val jenisSchema: Int)

/** Body persis seperti yang dikirim web ETHOL saat tombol Presensi ditekan. */
@Serializable data class PresensiReq(
    val kuliah: Int,
    @SerialName("jenis_schema") val jenisSchema: Int,
    val mahasiswa: Int,
    val key: String,
    @SerialName("kuliah_asal") val kuliahAsal: Int?,
)

/** ETHOL kadang membalas `sukses/pesan`, kadang `success/message`. */
@Serializable data class HasilDto(
    val sukses: Boolean? = null,
    val success: Boolean? = null,
    val pesan: String? = null,
    val message: String? = null,
) {
    val ok: Boolean get() = sukses ?: success ?: true
    val text: String? get() = pesan ?: message
}

@Serializable data class NomorReq(val nomor: Int)
@Serializable data class CekSoalDto(val urlSoal: String? = null, val pesan: String? = null)

/** Jawaban ujian yang sudah diunggah (maks. 2 kali upload). */
@Serializable data class JawabanUjianDto(
    @SerialName("jumlah_upload") val jumlahUpload: Int = 0,
    @SerialName("tgl_upload") val tglUpload: String? = null,
    @SerialName("tgl_upload_indonesia") val tglUploadIndonesia: String? = null,
    val terlambat: Int = 0,
    val nilai: JsonElement? = null,
    @SerialName("tgl_dinilai_indonesia") val tglDinilaiIndonesia: String? = null,
    val keterangan: String? = null,
    @SerialName("url_jawaban") val urlJawaban: String? = null,
) {
    val nilaiText: String? get() = (nilai as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() && it != "null" }
}

private val spaceBeforeExt = Regex(""" +(\.[A-Za-z0-9]+)$""")

/**
 * Ubah path dari API (relatif, berspasi, atau URL penuh) jadi URL yang valid.
 * Web ETHOL membuang spasi sebelum ekstensi ("nama .pdf" → "nama.pdf"); tanpa ini sebagian unduhan 404.
 */
fun etholFileUrl(path: String): String {
    val raw = path.trim()
    val q = raw.indexOf('?')
    val p = if (q >= 0) raw.substring(0, q).replace(spaceBeforeExt, "$1") + raw.substring(q)
    else raw.replace(spaceBeforeExt, "$1")
    if (p.startsWith("http://") || p.startsWith("https://")) return p.replace(" ", "%20")
    val clean = p.trimStart('/')
    val b = "https://ethol.pens.ac.id/".toHttpUrl().newBuilder()
    if ('%' in clean) b.addEncodedPathSegments(clean) else b.addPathSegments(clean)
    return b.build().toString()
}

class EtholApi(context: Context, cookies: CookieStore) {
    private val base = "https://ethol.pens.ac.id/api"
    private val jsonType = "application/json".toMediaType()

    @OptIn(ExperimentalSerializationApi::class)
    val json = Json { ignoreUnknownKeys = true; coerceInputValues = true; isLenient = true; explicitNulls = false }

    private val bare = OkHttpClient.Builder()
        .cookieJar(cookies)
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(120, TimeUnit.SECONDS)
        .addInterceptor { chain ->
            chain.proceed(
                chain.request().newBuilder()
                    .header("Accept", "application/json, text/plain, */*")
                    .header("Origin", "https://ethol.pens.ac.id")
                    .header("Referer", "https://ethol.pens.ac.id/")
                    .build()
            )
        }
        .build()

    private val client = bare.newBuilder()
        .cache(Cache(File(context.cacheDir, "http"), 10L * 1024 * 1024))
        .build()

    private val refreshLock = Any()
    @Volatile private var lastRefresh = 0L

    private fun refresh(): Boolean {
        synchronized(refreshLock) {
            if (System.currentTimeMillis() - lastRefresh < 10_000) return true
            val req = Request.Builder().url("$base/auth/refresh").post(ByteArray(0).toRequestBody()).build()
            val ok = runCatching { bare.newCall(req).execute().use { it.isSuccessful } }.getOrDefault(false)
            if (ok) lastRefresh = System.currentTimeMillis()
            return ok
        }
    }

    /** Hanya 401 yang berarti token habis (sama seperti web ETHOL). 403 = ditolak, bukan sesi habis. */
    private fun call(req: Request): String {
        for (attempt in 0..1) {
            client.newCall(req).execute().use { r ->
                when {
                    r.code == 401 -> if (attempt == 1 || !refresh()) throw AuthExpired()
                    !r.isSuccessful -> throw HttpError(r.code)
                    else -> return r.body?.string().orEmpty()
                }
            }
        }
        throw AuthExpired()
    }

    private fun url(path: String, q: Array<out Pair<String, Any?>>): HttpUrl =
        "$base$path".toHttpUrl().newBuilder().apply {
            q.forEach { (k, v) -> if (v != null) addQueryParameter(k, v.toString()) }
        }.build()

    private suspend fun raw(path: String, vararg q: Pair<String, Any?>): String =
        withContext(Dispatchers.IO) { call(Request.Builder().url(url(path, q)).build()) }

    private suspend inline fun <reified T> get(path: String, vararg q: Pair<String, Any?>): T =
        withContext(Dispatchers.IO) { json.decodeFromString<T>(call(Request.Builder().url(url(path, q)).build())) }

    private suspend inline fun <reified B, reified T> post(path: String, body: B): T =
        withContext(Dispatchers.IO) {
            val rb = json.encodeToString(body).toRequestBody(jsonType)
            json.decodeFromString<T>(call(Request.Builder().url("$base$path").post(rb).build()).ifBlank { "{}" })
        }

    private suspend inline fun <reified B> put(path: String, body: B) {
        withContext(Dispatchers.IO) {
            val rb = json.encodeToString(body).toRequestBody(jsonType)
            call(Request.Builder().url("$base$path").put(rb).build())
        }
    }

    suspend fun validasiToken(): UserDto = get("/auth/validasi-token")
    suspend fun config(): ConfigDto = get("/auth/config")
    suspend fun kuliah(tahun: Int, semester: Int): List<KuliahDto> =
        get("/kuliah", "tahun" to tahun, "semester" to semester)
    suspend fun jadwal(refs: List<KuliahRef>, tahun: Int, semester: Int): List<JadwalDto> =
        post("/kuliah/hari-kuliah-in", HariKuliahReq(refs, tahun, semester))
    suspend fun tugas(kuliah: Int, schema: Int): List<TugasDto> =
        get("/tugas", "kuliah" to kuliah, "jenisSchema" to schema)
    suspend fun ujian(tahun: Int, semester: Int, jenis: Int): List<UjianDto> =
        get("/ujian/daftar-ujian", "tahun" to tahun, "semester" to semester, "jenis" to jenis)
    suspend fun sesiDosen(tahun: Int, semester: Int, kuliah: Int, dosen: Int?): List<SesiDosenDto> =
        get(
            "/presensi/get-tanggal-presensi-dosen-per-semester",
            "tahun" to tahun, "semester" to semester, "kuliah" to kuliah, "dosen" to dosen,
        )
    suspend fun riwayat(kuliah: Int, schema: Int, nomor: Int): List<RiwayatDto> =
        get("/presensi/riwayat", "kuliah" to kuliah, "jenis_schema" to schema, "nomor" to nomor)
    suspend fun dosenEmail(nomor: Int): List<DosenEmailDto> = get("/pegawai/dosenemailpens", "nomor" to nomor)
    suspend fun conference(dosen: Int): ConferenceDto = get("/conference-lainnya", "dosen" to dosen)
    suspend fun belumBaca(): JumlahDto = get("/notifikasi/mahasiswa-belum-baca")
    suspend fun notifikasi(): List<NotifDto> = get("/notifikasi/mahasiswa", "filterNotif" to "SEMUA")
    suspend fun bacaNotif(id: String) = put("/notifikasi/mahasiswa-baca-notif", BacaNotifReq(id))
    suspend fun bacaSemuaNotif() = put("/notifikasi/mahasiswa-baca-semua", BacaSemuaReq("SEMUA"))
    suspend fun materiRaw(matakuliah: Int, schema: Int): String =
        raw("/materi", "matakuliah" to matakuliah, "jenis_schema" to schema)

    // ---- Presensi & kontrak ----
    suspend fun kontrak(kuliah: Int, schema: Int, mahasiswa: Int): KontrakDto =
        get("/kontrak", "kuliah" to kuliah, "jenis_schema" to schema, "mahasiswa" to mahasiswa)
    suspend fun setujuKontrak(kuliah: Int, schema: Int): HasilDto =
        post("/kontrak/setuju", KontrakSetujuReq(kuliah, schema))
    suspend fun presensi(req: PresensiReq): HasilDto = post("/presensi/mahasiswa", req)

    // ---- Ujian ----
    suspend fun cekSoal(nomorUjian: Int): CekSoalDto = post("/ujian/cek-soal", NomorReq(nomorUjian))
    suspend fun jawabanUjian(nomorUjian: Int): List<JawabanUjianDto> = withContext(Dispatchers.IO) {
        val body = raw("/ujian/jawaban", "nomor" to nomorUjian).ifBlank { "[]" }
        val items = when (val el = json.parseToJsonElement(body)) {
            is JsonArray -> el.toList()
            is JsonObject -> (el["data"] as? JsonArray)?.toList() ?: listOf(el)
            else -> emptyList()
        }
        items.mapNotNull { runCatching { json.decodeFromJsonElement(JawabanUjianDto.serializer(), it) }.getOrNull() }
    }

    /** Upload jawaban ujian: multipart `ujian`, `mahasiswa`, `file` (sama seperti web). */
    suspend fun submitJawabanUjian(nomorUjian: Int, mahasiswa: Int, file: File, fileName: String): HasilDto =
        withContext(Dispatchers.IO) {
            val mime = android.webkit.MimeTypeMap.getSingleton()
                .getMimeTypeFromExtension(fileName.substringAfterLast('.', "").lowercase()) ?: "application/octet-stream"
            val body = MultipartBody.Builder().setType(MultipartBody.FORM)
                .addFormDataPart("ujian", nomorUjian.toString())
                .addFormDataPart("mahasiswa", mahasiswa.toString())
                .addFormDataPart("file", fileName, file.asRequestBody(mime.toMediaTypeOrNull()))
                .build()
            val text = call(Request.Builder().url("$base/ujian/submit").post(body).build())
            runCatching { json.decodeFromString<HasilDto>(text.ifBlank { "{}" }) }.getOrDefault(HasilDto())
        }

    /** Respons aktif-kuliah bisa [] atau objek; dibaca longgar. */
    suspend fun aktifKuliah(kuliah: Int, schema: Int): List<SesiDto> = withContext(Dispatchers.IO) {
        val body = raw("/presensi/aktif-kuliah", "kuliah" to kuliah, "jenis_schema" to schema).ifBlank { "[]" }
        val items = when (val el = json.parseToJsonElement(body)) {
            is JsonArray -> el.toList()
            is JsonObject -> listOf(el)
            else -> emptyList()
        }
        items.mapNotNull { runCatching { json.decodeFromJsonElement(SesiDto.serializer(), it) }.getOrNull() }
    }

    /** Unduh file (materi/lampiran) ke dest, lewat file .part supaya tidak ada file setengah jadi. */
    suspend fun download(url: String, dest: File): Unit = withContext(Dispatchers.IO) {
        fetchTo(Request.Builder().url(url).build(), dest)
    }

    /** PPT/DOC lama dikonversi server ETHOL ke PDF (dipakai web untuk pratinjau). */
    suspend fun officePreview(fileUrl: String, dest: File): Unit = withContext(Dispatchers.IO) {
        fetchTo(Request.Builder().url(url("/office-preview", arrayOf("url" to fileUrl))).build(), dest)
    }

    private fun fetchTo(req: Request, dest: File) {
        for (attempt in 0..1) {
            bare.newCall(req).execute().use { r ->
                when {
                    r.code == 401 -> if (attempt == 1 || !refresh()) throw AuthExpired()
                    !r.isSuccessful -> throw HttpError(r.code)
                    else -> {
                        dest.parentFile?.mkdirs()
                        val tmp = File(dest.path + ".part")
                        val body = r.body ?: throw HttpError(r.code)
                        body.byteStream().use { input -> tmp.outputStream().use { input.copyTo(it) } }
                        if (dest.exists()) dest.delete()
                        if (!tmp.renameTo(dest)) throw HttpError(-1)
                        return
                    }
                }
            }
        }
    }
}
```

### `app/src/main/java/id/sinau/data/MateriParser.kt`
```kotlin
package id.sinau.data

import id.sinau.WIB
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

private val fileExt = Regex("""\.(pdf|pptx?|docx?|xlsx?|zip|rar|png|jpe?g|mp4|txt)$""", RegexOption.IGNORE_CASE)
private val stamp = Regex("""_\d{10,}(?=\.[A-Za-z0-9]+$)""")
private val badChars = Regex("""[\\/:*?"<>|]""")

fun isDownloadable(url: String) = !url.contains("youtu") && fileExt.containsMatchIn(url.substringBefore('?'))

/** Nama file rapi dari URL: decode %20, buang angka timestamp di belakang nama. */
fun fileNameOf(url: String): String {
    val last = android.net.Uri.decode(url.substringBefore('?').substringAfterLast('/'))
    return last.replace(stamp, "").replace(badChars, "_").ifBlank { "file" }
}

/**
 * Format respons /materi belum terdokumentasi, jadi dibaca longgar:
 * cari judul & tanggal dengan beberapa nama kunci umum, dan kumpulkan semua string yang tampak seperti file/tautan.
 */
fun parseMateri(json: Json, body: String, courseId: Int): List<Materi> {
    val root = runCatching { json.parseToJsonElement(body) }.getOrNull() ?: return emptyList()
    val arr: List<JsonElement> = when (root) {
        is JsonArray -> root
        is JsonObject -> (root["data"] as? JsonArray) ?: (root.values.firstOrNull { it is JsonArray } as? JsonArray) ?: emptyList()
        else -> emptyList()
    }
    val out = mutableListOf<Materi>()
    val seenUrls = HashSet<String>()
    arr.forEachIndexed { i, el ->
        val o = el as? JsonObject ?: return@forEachIndexed
        val id = o.text("id", "nomor", "id_materi", "idMateri") ?: "i$i"
        val title = (o.text("judul", "nama", "title", "nama_materi", "materi", "keterangan") ?: "Materi ${i + 1}").trim()
        // ETHOL memakai kunci "created" (ISO); kunci lain disimpan untuk jaga-jaga.
        val date = o.text("created", "created_at", "createdAt", "tanggal", "waktu", "tanggal_upload", "updated_at")?.let(::parseAnyDate)
        // File yang sama sering diunggah ulang untuk beberapa kelas; web ETHOL menampilkannya sekali.
        val found = mutableListOf<String>().also { collectFiles(o, it) }
        // tipe 2 = tautan (YouTube, Drive, dll.) yang tidak selalu berakhiran nama file.
        if (o.text("tipe") == "2") o.text("path")?.let { found += it }
        val all = found.distinct()
        val files = all.filter { seenUrls.add(etholFileUrl(it)) }
        if (all.isNotEmpty() && files.isEmpty()) return@forEachIndexed
        if (files.isEmpty()) {
            out += Materi(courseId, id, title, null, date, out.size)
        } else {
            files.forEachIndexed { j, f ->
                val url = etholFileUrl(f)
                val single = files.size == 1
                out += Materi(
                    courseId, if (single) id else "$id#$j",
                    if (single) title else "$title · ${fileNameOf(url)}", url, date, out.size,
                )
            }
        }
    }
    return out
}

private fun JsonObject.text(vararg keys: String): String? = keys.firstNotNullOfOrNull { k ->
    (this[k] as? JsonPrimitive)?.takeIf { it !is JsonNull }?.content?.takeIf { it.isNotBlank() }
}

private fun collectFiles(el: JsonElement, out: MutableList<String>) {
    when (el) {
        is JsonObject -> el.values.forEach { collectFiles(it, out) }
        is JsonArray -> el.forEach { collectFiles(it, out) }
        is JsonPrimitive -> if (el.isString) {
            val s = el.content.trim()
            if (s.contains("upload/") || fileExt.containsMatchIn(s.substringBefore('?')) || s.contains("youtu")) out += s
        }
    }
}

private val dateFormats = listOf("yyyy-MM-dd HH:mm:ss", "dd-MM-yyyy HH:mm:ss", "yyyy-MM-dd", "dd-MM-yyyy")
    .map { DateTimeFormatter.ofPattern(it) }

fun parseAnyDate(s: String): Long? {
    runCatching { return Instant.parse(s).toEpochMilli() }
    for (f in dateFormats) {
        runCatching { return LocalDateTime.parse(s, f).atZone(WIB).toInstant().toEpochMilli() }
        runCatching { return LocalDate.parse(s, f).atStartOfDay(WIB).toInstant().toEpochMilli() }
    }
    return null
}
```

### `app/src/main/java/id/sinau/data/Repository.kt`
```kotlin
package id.sinau.data

import android.content.SharedPreferences
import androidx.core.content.edit
import id.sinau.WIB
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import java.io.File
import java.time.Instant
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

data class PresensiStatus(val courseId: Int, val open: Boolean, val key: String?, val attended: Boolean, val checkedAt: Long)

/** Hasil sinkron presensi: berapa matkul berhasil/gagal, untuk ditampilkan (bukan ditelan diam-diam). */
data class SyncReport(val ok: Int, val failed: Int, val error: String? = null, val skipped: Boolean = false)

sealed interface PresensiResult {
    data class Success(val message: String) : PresensiResult
    data class NeedKontrak(val kontrak: KontrakDto) : PresensiResult
    data class Failed(val message: String) : PresensiResult
}

class Repository(
    private val api: EtholApi,
    private val dao: SinauDao,
    private val prefs: SharedPreferences,
) {
    val courses = dao.courses()
    val slots = dao.slots()
    val tasks = dao.tasks()
    val exams = dao.exams()
    val sessions = dao.sessions()
    val notes = dao.notes()
    val notifs = dao.notifs()
    val materi = dao.materi()

    val userName: String get() = prefs.getString("nama", "").orEmpty()
    val userNomor: Int get() = prefs.getInt("nomor", 0)
    val lastSync: Long get() = prefs.getLong("lastSync", 0L)
    val lastAttendanceSync: Long get() = prefs.getLong("attSync", 0L)
    val lastAttendanceReport: String get() = prefs.getString("attReport", "").orEmpty()

    suspend fun hasData() = dao.courseCount() > 0
    suspend fun courseList() = dao.courseList()
    suspend fun slotList() = dao.slotList()
    suspend fun taskList() = dao.taskList()
    suspend fun noteList() = dao.noteList()

    suspend fun syncAll() = coroutineScope {
        val user = api.validasiToken()
        val cfg = api.config()
        prefs.edit {
            putInt("nomor", user.nomor); putString("nama", user.nama)
            putInt("tahun", cfg.tahun); putInt("semester", cfg.semester)
        }
        val kuliah = api.kuliah(cfg.tahun, cfg.semester).sortedBy { it.nomor }
        val courses = kuliah.mapIndexed { i, k ->
            Course(
                id = k.nomor, kuliahAsal = k.kuliahAsal ?: k.nomor, schema = k.jenisSchema,
                nama = k.matakuliah.nama, dosen = k.fullDosen(), nomorDosen = k.nomorDosen,
                kelas = listOfNotNull(k.kodeKelas, k.pararel).joinToString(" "), colorIndex = i,
            )
        }
        dao.upsertCourses(courses)
        dao.pruneCourses(courses.map { it.id })

        val jadwal = async { api.jadwal(kuliah.map { KuliahRef(it.nomor, it.jenisSchema) }, cfg.tahun, cfg.semester) }
        val ujian = async {
            listOf(1, 2).flatMap { j -> runCatching { api.ujian(cfg.tahun, cfg.semester, j) }.getOrDefault(emptyList()) }
        }
        val gate = Semaphore(3)
        val tugas = courses.map { c ->
            async { gate.withPermit { c.id to runCatching { api.tugas(c.id, c.schema) }.getOrNull() } }
        }
        dao.replaceSlots(jadwal.await().map { Slot(it.kuliah, it.nomorHari, it.jamAwal, it.jamAkhir, it.ruang) })
        dao.upsertExams(ujian.await().map { it.toEntity() })
        tugas.awaitAll().forEach { (courseId, list) ->
            if (list != null) {
                dao.upsertTasks(list.map { it.toEntity(courseId) })
                dao.pruneTasks(courseId, list.map { it.id })
            }
        }
        prefs.edit { putLong("lastSync", System.currentTimeMillis()) }
    }

    /** Cek jumlah belum dibaca dulu (respons kecil); ambil daftar lengkap hanya kalau berubah. Mengembalikan notif baru. */
    suspend fun syncNotifs(): List<Notif> {
        val count = api.belumBaca().jumlah
        val empty = dao.notifCount() == 0
        if (!empty && count == prefs.getInt("unread", -1)) return emptyList()
        val list = api.notifikasi()
        // Arti nilai `status` belum pasti: pilih nilai yang jumlahnya cocok dengan angka belum-dibaca.
        val unreadCode = listOf("1", "2", "0").firstOrNull { code -> list.count { it.status == code } == count } ?: "1"
        val known = dao.notifIds().toHashSet()
        val items = list.map { it.toEntity(unread = it.status == unreadCode) }
        dao.upsertNotifs(items)
        prefs.edit { putInt("unread", count) }
        return if (empty) emptyList() else items.filter { it.id !in known }
    }

    suspend fun markRead(id: String) {
        dao.setUnread(id, false)
        runCatching { api.bacaNotif(id) }
        prefs.edit { putInt("unread", (prefs.getInt("unread", 1) - 1).coerceAtLeast(0)) }
    }

    /** "Baca semua": lokal dulu supaya langsung terasa, lalu ke ETHOL. */
    suspend fun markAllRead() {
        dao.markAllRead()
        prefs.edit { putInt("unread", 0) }
        api.bacaSemuaNotif()
    }

    /** Notif "dosen membuka presensi" dalam rentang waktu tertentu (untuk kuliah pengganti di luar jadwal). */
    suspend fun presensiNotifsSince(since: Long): List<Notif> = dao.notifsSince("PRESENSI-KULIAH", since)

    /** Materi per matkul; paling sering tiap 30 menit kecuali dipaksa. */
    suspend fun syncMateri(force: Boolean = false, onlyCourse: Int? = null) {
        val fresh = System.currentTimeMillis() - prefs.getLong("materiSync", 0L) < 30 * 60_000L
        if (fresh && !force && onlyCourse == null) return
        val gate = Semaphore(3)
        val results = coroutineScope {
            dao.courseList().filter { onlyCourse == null || it.id == onlyCourse }.map { c ->
                async { gate.withPermit { c.id to runCatching { parseMateri(api.json, api.materiRaw(c.id, c.schema), c.id) }.getOrNull() } }
            }.awaitAll()
        }
        results.forEach { (id, list) -> if (list != null) dao.replaceMateri(id, list) }
        if (onlyCourse == null) prefs.edit { putLong("materiSync", System.currentTimeMillis()) }
    }

    /**
     * Rekap kehadiran: sesi yang dibuka dosen vs riwayat presensimu, dicocokkan lewat `key` (sama seperti web ETHOL).
     * Tanpa force paling sering tiap 6 jam. Penanda waktu HANYA ditulis kalau ada matkul yang berhasil,
     * dan kalau semuanya gagal error-nya dilempar (dulu ditelan diam-diam lalu terkunci 6 jam).
     */
    suspend fun syncAttendance(force: Boolean = false, onlyCourse: Int? = null): SyncReport {
        val fresh = System.currentTimeMillis() - prefs.getLong("attSync", 0L) < 6 * 3_600_000L
        if (fresh && !force && onlyCourse == null) return SyncReport(0, 0, skipped = true)
        val tahun = prefs.getInt("tahun", 0)
        val semester = prefs.getInt("semester", 0)
        val nomor = prefs.getInt("nomor", 0)
        if (tahun == 0 || nomor == 0) return SyncReport(0, 0, "Data akun belum ada, sinkron penuh dulu.")
        val gate = Semaphore(3)
        val outcomes = coroutineScope {
            dao.courseList().filter { onlyCourse == null || it.id == onlyCourse }.map { c ->
                async {
                    gate.withPermit {
                        c to runCatching {
                            val hadir = api.riwayat(c.id, c.schema, nomor).map { it.key }.toSet()
                            // Sama seperti web: tanpa nomor dosen, daftar sesi dianggap kosong.
                            val sesi = c.nomorDosen?.let { api.sesiDosen(tahun, semester, c.id, it) }.orEmpty()
                            sesi.filter { it.key.isNotBlank() }.map { Session(c.id, it.key, iso(it.waktu), it.key in hadir) }
                        }
                    }
                }
            }.awaitAll()
        }
        val ok = outcomes.filter { it.second.isSuccess }
        ok.forEach { (c, r) -> dao.replaceSessions(c.id, r.getOrThrow()) }
        val failed = outcomes.filter { it.second.isFailure }
        val firstError = failed.firstOrNull()?.second?.exceptionOrNull()
        val report = SyncReport(ok.size, failed.size, firstError?.let { it.message ?: it.javaClass.simpleName })
        prefs.edit {
            if (ok.isNotEmpty() && onlyCourse == null) putLong("attSync", System.currentTimeMillis())
            putString(
                "attReport",
                "${ok.size} matkul berhasil" + (if (failed.isNotEmpty()) ", ${failed.size} gagal (${report.error})" else ""),
            )
        }
        if (ok.isEmpty() && firstError != null) throw firstError
        return report
    }

    /** Status presensi sesi yang sedang berjalan + apakah kamu sudah tercatat. */
    suspend fun presensiStatus(c: Course): PresensiStatus {
        val nomor = prefs.getInt("nomor", 0)
        val open = api.aktifKuliah(c.id, c.schema).firstOrNull { it.isOpen && !it.key.isNullOrBlank() }
        val attended = open?.key?.let { k -> api.riwayat(c.id, c.schema, nomor).any { it.key == k } } ?: false
        return PresensiStatus(c.id, open != null, open?.key, attended, System.currentTimeMillis())
    }

    suspend fun kontrak(c: Course): KontrakDto = api.kontrak(c.id, c.schema, prefs.getInt("nomor", 0))

    suspend fun setujuKontrak(c: Course): Boolean = api.setujuKontrak(c.id, c.schema).ok

    /**
     * Presensi yang dipicu pengguna (tombol), dengan body yang sama persis seperti web ETHOL.
     * Kalau kontrak kuliah ada dan belum disetujui, kembalikan NeedKontrak supaya UI menampilkan isinya dulu.
     */
    suspend fun submitPresensi(c: Course, key: String, kontrakChecked: Boolean = false): PresensiResult {
        val nomor = prefs.getInt("nomor", 0)
        if (nomor == 0) return PresensiResult.Failed("Data akun belum ada. Tarik sinkron dulu.")
        if (!kontrakChecked) {
            val k = runCatching { kontrak(c) }.getOrNull()
            if (k != null && k.ada && !k.sudahSetuju) return PresensiResult.NeedKontrak(k)
        }
        val r = api.presensi(PresensiReq(c.id, c.schema, nomor, key, c.kuliahAsal))
        // Web ETHOL hanya menganggap berhasil bila `sukses` bernilai true.
        val success = r.sukses == true || r.success == true
        if (!success) return PresensiResult.Failed(r.text ?: "Presensi ditolak ETHOL.")
        runCatching { syncAttendance(force = true, onlyCourse = c.id) }
        return PresensiResult.Success(r.text ?: "Presensi tercatat.")
    }

    /** true hanya pertama kali untuk key ini (dipakai supaya notifikasi tidak berulang). */
    @Synchronized
    fun firstTime(key: String): Boolean {
        val set = prefs.getStringSet("once", emptySet()).orEmpty().toMutableSet()
        if (!set.add(key)) return false
        if (set.size > 600) { set.clear(); set.add(key) }
        prefs.edit { putStringSet("once", set) }
        return true
    }

    suspend fun download(url: String, dest: File) = api.download(url, dest)
    suspend fun officePreview(url: String, dest: File) = api.officePreview(url, dest)

    // ---- Ujian ----
    suspend fun soalUjian(examId: Int): String? = api.cekSoal(examId).urlSoal?.takeIf { it.isNotBlank() }
    suspend fun jawabanUjian(examId: Int): JawabanUjianDto? = api.jawabanUjian(examId).firstOrNull()
    suspend fun kirimJawabanUjian(examId: Int, file: File, name: String): HasilDto =
        api.submitJawabanUjian(examId, prefs.getInt("nomor", 0), file, name)

    suspend fun lecturerContact(c: Course): Pair<String?, String?> = coroutineScope {
        val d = c.nomorDosen ?: return@coroutineScope (null to null)
        val email = async { runCatching { api.dosenEmail(d).firstOrNull()?.email }.getOrNull() }
        val conf = async { runCatching { api.conference(d).url }.getOrNull() }
        email.await() to conf.await()
    }

    suspend fun saveNote(n: Note): Long = dao.saveNote(n)
    suspend fun deleteNote(id: Long) = dao.deleteNote(id)
}

private val etholTime = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")

private fun String?.wib(): Long? = this?.let {
    runCatching { LocalDateTime.parse(it, etholTime).atZone(WIB).toInstant().toEpochMilli() }.getOrNull()
}

private fun iso(s: String): Long = runCatching { Instant.parse(s).toEpochMilli() }.getOrDefault(0L)

private fun KuliahDto.fullDosen(): String {
    val front = listOfNotNull(gelarDpn?.trim()?.takeIf { it.isNotEmpty() }, dosen?.trim()).joinToString(" ")
    val back = gelarBlk?.trim()?.takeIf { it.isNotEmpty() }
    return if (back != null) "$front, $back" else front
}

private fun TugasDto.toEntity(courseId: Int) = Task(
    id = id, courseId = courseId, title = title, description = description,
    deadline = deadline.wib(), submittedAt = submissionTime.wib(), grade = grade,
    fileUrls = file.mapNotNull { it.path }.joinToString("\n"),
    lecturerNote = lecturerNote?.takeIf { it.isNotBlank() },
    submissionFile = submissionFile?.takeIf { it.isNotBlank() && !it.endsWith("/null") },
)

private fun UjianDto.toEntity() = Exam(
    id = ujian.nomor, courseId = nomor, jenis = jenis,
    start = ujian.mulai.wib(), end = ujian.selesai.wib(), room = ruang.nama, url = server.url,
)

private fun NotifDto.toEntity(unread: Boolean) = Notif(
    id = idNotifikasi, code = kodeNotifikasi, text = keterangan,
    urlWeb = urlWeb, related = dataTerkait, createdAt = iso(createdAt), unread = unread,
)
```

### `app/src/main/java/id/sinau/ai/AiTools.kt`
```kotlin
package id.sinau.ai

import androidx.core.text.HtmlCompat
import id.sinau.WIB
import id.sinau.data.Materi
import id.sinau.data.Note
import id.sinau.data.Task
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
    /** Pasang alarm sekali; mengembalikan pesan konfirmasi. */
    private val addAlarm: (String, Long) -> String,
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
        tool("pasang_alarm", "Pasang alarm berbunyi di HP pada waktu tertentu. HANYA jika pengguna meminta alarm/dibangunkan/diingatkan dengan bunyi.",
            mapOf(
                "waktu" to prop("string", "YYYY-MM-DDTHH:mm (WIB)"),
                "judul" to prop("string", "Label alarm, mis. 'Bangun, kuliah Pancasila'"),
            ), listOf("waktu"))
        tool("simpan_catatan", "Simpan catatan baru. HANYA jika pengguna meminta mencatat.",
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
                else -> err("Alat tidak dikenal: $name")
            }
        } catch (e: Exception) {
            err(e.message ?: "Gagal menjalankan alat")
        }
        return out.toString()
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

    private suspend fun note(a: JsonObject): JsonObject {
        val isi = a.str("isi") ?: return err("Isi catatan kosong")
        val t = System.currentTimeMillis()
        saveNote(Note(courseId = a.int("matkul_id"), title = a.str("judul").orEmpty(), body = isi, createdAt = t, updatedAt = t))
        return buildJsonObject { put("ok", true) }
    }

    private fun alarm(a: JsonObject): JsonObject {
        val t = a.str("waktu")?.let(::parseDt) ?: return err("Format waktu tidak valid; pakai YYYY-MM-DDTHH:mm")
        val msg = addAlarm(a.str("judul").orEmpty(), t.atZone(WIB).toInstant().toEpochMilli())
        return buildJsonObject { put("hasil", msg) }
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

    suspend fun ask(cfg: AiConfig, system: String, text: String, onTool: (String) -> Unit): String {
        val mark = history.size
        try {
            history += buildJsonObject { put("role", "user"); put("content", text) }
            repeat(6) {
                val sys = buildJsonObject { put("role", "system"); put("content", system) }
                val reply = client.complete(cfg, listOf(sys) + history, tools.spec)
                history += reply
                val calls = reply["tool_calls"] as? JsonArray
                if (calls.isNullOrEmpty()) {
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

    fun createChannel(ctx: Context) {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(CHANNEL) != null) return
        val sound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
        val ch = NotificationChannel(CHANNEL, "Alarm", NotificationManager.IMPORTANCE_HIGH).apply {
            description = "Alarm kuliah, deadline, ujian, dan alarm buatanmu"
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

    @SuppressLint("MissingPermission")
    fun ring(ctx: Context, key: String, title: String, text: String, kind: String, target: String) {
        createChannel(ctx)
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
        val n = NotificationCompat.Builder(ctx, CHANNEL)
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
        // Bunyi diulang terus sampai notifikasi ditutup (seperti alarm jam).
        n.flags = n.flags or Notification.FLAG_INSISTENT
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        NotificationManagerCompat.from(ctx).notify(id, n)
    }

    fun stop(ctx: Context, notifId: Int) {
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

### `app/src/main/java/id/sinau/work/NotifWorker.kt`
```kotlin
package id.sinau.work

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.service.quicksettings.TileService
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.*
import id.sinau.R
import id.sinau.WIB
import id.sinau.container
import id.sinau.data.AuthExpired
import id.sinau.data.Course
import id.sinau.data.Notif
import id.sinau.data.PresensiStatus
import id.sinau.data.Repository
import id.sinau.data.Task
import id.sinau.system.Alarms
import id.sinau.system.CalendarSync
import id.sinau.system.Launch
import id.sinau.system.PresensiTileService
import id.sinau.system.SinauWidget
import id.sinau.system.snapshot
import id.sinau.ui.classesOn
import id.sinau.ui.courseId
import java.time.Duration
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit

/**
 * Tiap ±15 menit: notif ETHOL (termasuk presensi kuliah pengganti), pengingat deadline,
 * cek presensi untuk kuliah hari ini, sinkron penuh + rekap presensi tiap 6 jam, kalender sekali sehari, widget.
 */
class NotifWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        val ctx = applicationContext
        val c = ctx.container
        if (!c.cookies.hasSession()) return Result.success()
        val now = ZonedDateTime.now(WIB)
        return try {
            if (now.hour in 6..22 && BgSync.due(ctx)) {
                runCatching {
                    c.repo.syncAll()
                    BgSync.mark(ctx)
                    // Dulu rekap presensi hanya diperbarui saat app dibuka.
                    c.repo.syncAttendance(force = true)
                }
            }
            if (now.hour >= 6) {
                val fresh = c.repo.syncNotifs()
                fresh.filter { it.code != "PRESENSI-KULIAH" }.forEach { Notifs.show(ctx, it) }
                PresensiWatch.fromNotifs(ctx, c.repo, fresh.filter { it.code == "PRESENSI-KULIAH" })
            }
            Reminders.run(ctx, c.repo, now)
            PresensiWatch.run(ctx, c.repo, now)
            if (CalendarSync.isEnabled(ctx) && CalendarSync.hasPermission(ctx) && CalendarSync.due(ctx)) {
                runCatching { CalendarSync.sync(ctx, c.repo.snapshot()) }
            }
            runCatching { SinauWidget.refresh(ctx) }
            runCatching { Alarms.reschedule(ctx) }
            Result.success()
        } catch (e: AuthExpired) {
            Notifs.loginNeeded(ctx)
            Result.success()
        } catch (e: Exception) {
            Result.retry()
        }
    }

    companion object {
        fun schedule(ctx: Context) {
            val req = PeriodicWorkRequestBuilder<NotifWorker>(15, TimeUnit.MINUTES)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 5, TimeUnit.MINUTES)
                .build()
            WorkManager.getInstance(ctx).enqueueUniquePeriodicWork("ethol-notif", ExistingPeriodicWorkPolicy.KEEP, req)
        }
    }
}

/** Sinkron penuh di latar maksimal tiap 6 jam, supaya widget/pengingat tetap segar walau app jarang dibuka. */
private object BgSync {
    private fun prefs(ctx: Context) = ctx.getSharedPreferences("sinau_bg", Context.MODE_PRIVATE)
    fun due(ctx: Context) = System.currentTimeMillis() - prefs(ctx).getLong("full", 0L) > 6 * 3_600_000L
    fun mark(ctx: Context) = prefs(ctx).edit().putLong("full", System.currentTimeMillis()).apply()
}

class PresensiCheckWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        val c = applicationContext.container
        if (!c.cookies.hasSession()) return Result.success()
        val id = inputData.getInt("courseId", 0)
        val end = inputData.getLong("end", 0L)
        val course = c.repo.courseList().firstOrNull { it.id == id } ?: return Result.success()
        runCatching { PresensiWatch.check(applicationContext, c.repo, course, end) }
        return Result.success()
    }
}

object PresensiWatch {
    private val offsets = listOf(3L, 8L, 15L, 25L, 40L)

    private fun prefs(ctx: Context) = ctx.getSharedPreferences("sinau_presensi", Context.MODE_PRIVATE)

    /** Matkul yang presensinya sedang terbuka (dibaca widget & tile). */
    fun openCourse(ctx: Context): Int? {
        val p = prefs(ctx)
        if (p.getLong("until", 0L) < System.currentTimeMillis()) return null
        return p.getInt("id", -1).takeIf { it > 0 }
    }

    fun openCourseName(ctx: Context): String? = if (openCourse(ctx) != null) prefs(ctx).getString("name", null) else null

    suspend fun run(ctx: Context, repo: Repository, now: ZonedDateTime) {
        val courses = repo.courseList().associateBy { it.id }
        val today = classesOn(now.toLocalDate(), repo.slotList(), courses)
        val wm = WorkManager.getInstance(ctx)
        for (cls in today) {
            val end = cls.end.toInstant().toEpochMilli()
            if (!now.isBefore(cls.start) && now.isBefore(cls.end)) runCatching { check(ctx, repo, cls.course, end) }
            for (m in offsets) {
                val at = cls.start.plusMinutes(m)
                if (!at.isAfter(now) || !at.isBefore(cls.end)) continue
                val req = OneTimeWorkRequestBuilder<PresensiCheckWorker>()
                    .setInitialDelay(Duration.between(now, at).toMillis(), TimeUnit.MILLISECONDS)
                    .setInputData(workDataOf("courseId" to cls.course.id, "end" to end))
                    .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                    .build()
                wm.enqueueUniqueWork("presensi-${cls.course.id}-${now.toLocalDate()}-$m", ExistingWorkPolicy.KEEP, req)
            }
        }
    }

    /**
     * Kuliah pengganti: dosen bisa membuka presensi di luar jadwal (Sabtu, malam, hari lain).
     * Begitu notif ETHOL "PRESENSI-KULIAH" masuk, cek langsung tanpa melihat jadwal.
     */
    suspend fun fromNotifs(ctx: Context, repo: Repository, list: List<Notif>) {
        if (list.isEmpty()) return
        val courses = repo.courseList().associateBy { it.id }
        list.distinctBy { it.courseId() }.forEach { n ->
            val course = n.courseId()?.let { courses[it] }
            if (course == null) { Notifs.show(ctx, n); return@forEach }
            val done = runCatching { check(ctx, repo, course, System.currentTimeMillis() + 2 * 3_600_000L) }.isSuccess
            if (!done) Notifs.show(ctx, n)
        }
    }

    suspend fun check(ctx: Context, repo: Repository, course: Course, classEnd: Long): PresensiStatus {
        val s = repo.presensiStatus(course)
        val changed = store(ctx, course, s, classEnd)
        if (s.open && !s.attended && s.key != null && repo.firstTime("presensi-${s.key}")) Notifs.presensi(ctx, course, s.key)
        if (s.attended) Notifs.cancelPresensi(ctx, course)
        if (changed) {
            runCatching { TileService.requestListeningState(ctx, ComponentName(ctx, PresensiTileService::class.java)) }
            runCatching { SinauWidget.refresh(ctx) }
        }
        return s
    }

    /** Simpan status terbuka untuk widget & tile; mengembalikan true bila status berubah. */
    private fun store(ctx: Context, course: Course, s: PresensiStatus, until: Long): Boolean {
        val p = prefs(ctx)
        val wasOpen = p.getInt("id", -1) == course.id && p.getLong("until", 0L) > System.currentTimeMillis()
        val isOpen = s.open && !s.attended
        when {
            isOpen -> p.edit().putInt("id", course.id).putString("name", course.nama)
                .putLong("until", if (until > 0) until else System.currentTimeMillis() + 3_600_000L).apply()
            wasOpen -> p.edit().clear().apply()
        }
        return isOpen != wasOpen
    }
}

object Reminders {
    private val windows = listOf(1L to "1 jam lagi", 3L to "3 jam lagi", 24L to "kurang dari 24 jam")

    suspend fun run(ctx: Context, repo: Repository, now: ZonedDateTime) {
        val courses = repo.courseList().associateBy { it.id }
        val nowMs = now.toInstant().toEpochMilli()
        for (t in repo.taskList()) {
            val dl = t.deadline ?: continue
            if (t.submittedAt != null || dl <= nowMs) continue
            val hit = windows.firstOrNull { (h, _) -> dl - nowMs <= h * 3_600_000L } ?: continue
            // Tandai jendela ini & yang lebih longgar sekaligus, supaya tidak muncul beruntun.
            val fresh = windows.filter { it.first >= hit.first }.map { repo.firstTime("deadline-${t.id}-${it.first}") }.first()
            if (fresh) Notifs.reminder(ctx, t, courses[t.courseId], hit.second)
        }
    }
}

object Notifs {
    private const val PRESENSI = "presensi"
    private const val TUGAS = "tugas"
    private const val PENGINGAT = "pengingat"
    private const val INFO = "info"
    private const val AKUN = "akun"

    /** Ikon status bar: siluet Blek (putih, dibaca sistem sebagai alpha). */
    private val icon = R.drawable.ic_stat_blek

    fun createChannels(ctx: Context) {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        listOf(
            NotificationChannel(PRESENSI, "Presensi dibuka", NotificationManager.IMPORTANCE_HIGH),
            NotificationChannel(TUGAS, "Tugas & nilai", NotificationManager.IMPORTANCE_DEFAULT),
            NotificationChannel(PENGINGAT, "Pengingat deadline", NotificationManager.IMPORTANCE_HIGH),
            NotificationChannel(INFO, "Materi & info lain", NotificationManager.IMPORTANCE_LOW),
            NotificationChannel(AKUN, "Akun", NotificationManager.IMPORTANCE_DEFAULT),
        ).forEach(nm::createNotificationChannel)
    }

    fun show(ctx: Context, n: Notif) {
        val (channel, title) = when (n.code) {
            "PRESENSI-KULIAH" -> PRESENSI to "Presensi dibuka"
            "TUGAS-BARU" -> TUGAS to "Tugas baru"
            "TUGAS-DINILAI" -> TUGAS to "Tugas dinilai"
            "PENGINGAT-TUGAS" -> return // Sinau punya pengingat sendiri
            "MATERI-BARU" -> INFO to "Materi baru"
            else -> INFO to "ETHOL"
        }
        post(
            ctx, n.id.hashCode(),
            NotificationCompat.Builder(ctx, channel)
                .setSmallIcon(icon)
                .setContentTitle(title)
                .setContentText(n.text)
                .setStyle(NotificationCompat.BigTextStyle().bigText(n.text))
                .setContentIntent(Launch.pending(ctx, "notif", n.id.hashCode()))
                .setAutoCancel(true),
        )
    }

    /**
     * "Presensi sekarang" membuka Sinau lalu langsung mengirim presensi (tetap atas ketukanmu).
     * Lewat app, bukan di latar, supaya kontrak kuliah yang belum disetujui bisa ditampilkan dulu.
     */
    fun presensi(ctx: Context, course: Course, key: String) {
        post(
            ctx, course.id,
            NotificationCompat.Builder(ctx, PRESENSI)
                .setSmallIcon(icon)
                .setContentTitle("Presensi dibuka")
                .setContentText(course.nama)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_REMINDER)
                .setContentIntent(Launch.pending(ctx, "presensi", course.id))
                .addAction(0, "Presensi sekarang", Launch.pending(ctx, "presensi_now:${course.id}:$key", course.id + 500_000))
                .setTimeoutAfter(3 * 3_600_000L)
                .setAutoCancel(true),
        )
    }

    fun cancelPresensi(ctx: Context, course: Course) {
        NotificationManagerCompat.from(ctx).cancel(course.id)
    }

    /** Pengingat deadline dengan hitung mundur langsung di panel notifikasi. */
    fun reminder(ctx: Context, t: Task, course: Course?, label: String) {
        val b = NotificationCompat.Builder(ctx, PENGINGAT)
            .setSmallIcon(icon)
            .setContentTitle("Deadline $label")
            .setContentText(listOfNotNull(t.title, course?.nama).joinToString(" · "))
            .setContentIntent(Launch.pending(ctx, "task:${t.id}", 100_000 + t.id))
            .setAutoCancel(true)
        t.deadline?.let { dl ->
            val left = dl - System.currentTimeMillis()
            if (left > 0) {
                b.setWhen(dl).setShowWhen(true).setUsesChronometer(true).setChronometerCountDown(true)
                b.setTimeoutAfter(left)
            }
        }
        post(ctx, 100_000 + t.id, b)
    }

    fun loginNeeded(ctx: Context) {
        post(
            ctx, 1,
            NotificationCompat.Builder(ctx, AKUN)
                .setSmallIcon(icon)
                .setContentTitle("Login ETHOL lagi")
                .setContentText("Sesi habis. Buka Sinau untuk masuk ulang.")
                .setContentIntent(Launch.pending(ctx, "home", 1))
                .setOnlyAlertOnce(true)
                .setAutoCancel(true),
        )
    }

    @SuppressLint("MissingPermission")
    private fun post(ctx: Context, id: Int, b: NotificationCompat.Builder) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        NotificationManagerCompat.from(ctx).notify(id, b.build())
    }
}
```

### `app/src/main/java/id/sinau/ui/AgendaScreen.kt`
```kotlin
package id.sinau.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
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
            listOfNotNull(it.slot.room, it.course.dosen).joinToString(" · "), it.course.id, null,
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
            items(entries) { e ->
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
                        Modifier.size(40.dp).clip(CircleShape).background(if (sel) Tok.Ink else loadColor(loads[i])),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("${day.dayOfMonth}", style = MaterialTheme.typography.labelLarge, color = if (sel) Color.White else Tok.Ink)
                    }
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
            if (e.kind == Kind.Ujian) Tag(e.kind.label, Tok.Ink, Color.White) else Tag(e.kind.label, Tok.Card, Tok.Ink)
            Spacer(Modifier.height(8.dp))
            Text(e.title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (e.subtitle.isNotBlank()) {
                Text(e.subtitle, style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2, maxLines = 2, overflow = TextOverflow.Ellipsis)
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.sinau.ai.ChatMsg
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
                itemsIndexed(chat) { i, m -> Bubble(m) { vm.acceptBlocks(i) } }
                status?.let { s -> item { Thinking(s) } }
            }
            InputBar(input, { input = it }, enabled = status == null) {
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
        FlatCard(color = Tok.Ink, padding = PaddingValues(22.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Tanya apa saja soal kuliahmu.", style = MaterialTheme.typography.headlineSmall,
                    color = Color.White, modifier = Modifier.weight(1f),
                )
                Box(Modifier.size(76.dp).clip(CircleShape).background(Tok.Pink), contentAlignment = Alignment.Center) {
                    Blek(Pose.Mikir, 64.dp, on = Tok.Pink)
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                "Aku Blek. Aku membaca jadwal, tugas, presensi, catatan, dan isi file materimu di Sinau. Aku tidak bisa presensi atau mengumpulkan tugas untukmu.",
                style = MaterialTheme.typography.bodyMedium, color = Tok.OnInkMuted,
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
private fun Bubble(m: ChatMsg, onAccept: () -> Unit) {
    val mine = m.role == "user"
    Column(Modifier.fillMaxWidth(), horizontalAlignment = if (mine) Alignment.End else Alignment.Start) {
        val shape = if (mine) RoundedCornerShape(22.dp, 22.dp, 6.dp, 22.dp) else RoundedCornerShape(22.dp, 22.dp, 22.dp, 6.dp)
        SelectionContainer {
            Text(
                m.text, style = MaterialTheme.typography.bodyLarge, color = if (mine) Color.White else Tok.Ink,
                modifier = Modifier.widthIn(max = 320.dp).clip(shape)
                    .background(if (mine) Tok.Ink else Tok.Surface)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            )
        }
        m.proposal?.let { blocks ->
            Spacer(Modifier.height(8.dp))
            ProposalCard(blocks, m.added, onAccept)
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
        if (added) Tag("Sudah di kalender ✓", Tok.Ink, Color.White)
        else PillButton("Tambah ke kalender", onClick = onAccept, icon = Icons.Outlined.CalendarMonth)
    }
}

@Composable
private fun Thinking(text: String) {
    Row(
        Modifier.clip(RoundedCornerShape(22.dp)).background(Tok.Surface).padding(start = 8.dp, end = 16.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Blek(Pose.Mikir, 36.dp)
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
        ) { Icon(Icons.Rounded.ArrowUpward, "Kirim", tint = if (can) Color.White else Tok.Ink3) }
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
            FlatCard(color = Tok.Ink, padding = PaddingValues(22.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Alarm berikutnya", style = MaterialTheme.typography.labelLarge, color = Tok.OnInkMuted)
                        Spacer(Modifier.height(6.dp))
                        if (next == null) {
                            Text("Belum ada", style = MaterialTheme.typography.headlineSmall, color = Color.White)
                            Text("Nyalakan salah satu di bawah.", style = MaterialTheme.typography.bodyMedium, color = Tok.OnInkMuted)
                        } else {
                            Text(Alarms.describe(next, now), style = MaterialTheme.typography.headlineSmall, color = Color.White)
                            Text(next.title, style = MaterialTheme.typography.bodyMedium, color = Tok.OnInkMuted, maxLines = 2, overflow = TextOverflow.Ellipsis)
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
                                Text(
                                    "Lewati", style = MaterialTheme.typography.labelLarge, color = Tok.PinkInk,
                                    modifier = Modifier.clip(CircleShape).clickable { vm.skipAlarm(a.key) }
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                )
                            },
                        )
                    }
                }
            }
        }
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
            checkedThumbColor = Color.White, checkedTrackColor = Tok.Ink,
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
import id.sinau.ai.ChatMsg
import id.sinau.ai.LlmClient
import id.sinau.ai.StudyBlock
import id.sinau.container
import id.sinau.data.*
import id.sinau.system.AlarmPrefs
import id.sinau.system.Alarms
import id.sinau.system.CalendarSync
import id.sinau.system.CustomAlarm
import id.sinau.system.PlannedAlarm
import id.sinau.system.SinauWidget
import id.sinau.work.Notifs
import id.sinau.work.PresensiWatch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.addJsonObject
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
    val aiStatus = MutableStateFlow<String?>(null)
    val threadId = MutableStateFlow<Long?>(null)
    val threads: StateFlow<List<ChatThread>> = chatDao.threads().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val data: StateFlow<AppData> =
        combine(repo.courses, repo.slots, repo.tasks, repo.exams, repo.sessions) { c, s, t, e, ss ->
            AppData(c, s, t, e, ss)
        }.stateIn(viewModelScope, SharingStarted.Eagerly, AppData())
    val notes: StateFlow<List<Note>> = repo.notes.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val notifs: StateFlow<List<Notif>> = repo.notifs.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val materi: StateFlow<List<Materi>> = repo.materi.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val aiTools = AiTools(
        data = { data.value },
        notes = { notes.value },
        materi = { materi.value },
        saveNote = { repo.saveNote(it) },
        onProposal = { pendingProposal = it },
        readMateri = { materiText(it) },
        addAlarm = { label, atMs -> addOneTimeAlarm(label, atMs) },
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
                    val p = Alarms.plan(appCtx, snapshot())
                    Alarms.apply(appCtx, p)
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
        if (q.isEmpty() || aiStatus.value != null) return
        val cfg = aiConfig.value
        if (!cfg.ready) {
            chat.update {
                it + ChatMsg("user", q) +
                    ChatMsg("assistant", "AI belum diatur. Buka Pengaturan → Asisten AI, tempel API key, lalu Simpan.")
            }
            return
        }
        aiStatus.value = "Berpikir…"
        viewModelScope.launch {
            try {
                val tid = threadId.value ?: chatDao.insertThread(
                    ChatThread(title = q.take(60), createdAt = System.currentTimeMillis(), updatedAt = System.currentTimeMillis())
                ).also { threadId.value = it }
                val userId = chatDao.insertMessage(ChatMessage(threadId = tid, role = "user", text = q, createdAt = System.currentTimeMillis()))
                chat.update { it + ChatMsg("user", q, id = userId) }
                pendingProposal = null
                val answer = try {
                    session.ask(cfg, systemPrompt(), q) { name -> aiStatus.value = toolLabel(name) }
                } catch (e: Exception) {
                    "Gagal menghubungi AI: ${e.message ?: "periksa koneksi"}"
                }
                val clean = cleanText(answer)
                val prop = pendingProposal
                val at = System.currentTimeMillis()
                val aid = chatDao.insertMessage(
                    ChatMessage(threadId = tid, role = "assistant", text = clean, proposal = prop?.let { encodeBlocks(it) }, createdAt = at)
                )
                chatDao.updateContext(tid, session.snapshot().toString(), at)
                chat.update { it + ChatMsg("assistant", clean, proposal = prop, id = aid) }
            } catch (e: Exception) {
                message.value = "Chat gagal disimpan: ${e.message}"
            } finally {
                pendingProposal = null
                aiStatus.value = null
            }
        }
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
            chat.value = msgs.map { m -> ChatMsg(m.role, m.text, m.proposal?.let { decodeBlocks(it) }, m.added, m.id) }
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
- Untuk menyusun jadwal belajar: pakai alat jadwal dan slot_kosong, lalu panggil usulkan_blok_belajar dengan format YYYY-MM-DDTHH:mm. Jangan bilang sudah masuk kalender; pengguna yang menekan tombol konfirmasi.
- Panggil simpan_catatan hanya kalau pengguna meminta mencatat sesuatu.
- Panggil pasang_alarm hanya kalau pengguna meminta alarm atau minta dibangunkan; sebutkan waktu alarmnya di jawaban.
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
        "simpan_catatan" -> "Menyimpan catatan…"
        "usulkan_blok_belajar" -> "Menyusun blok belajar…"
        "pasang_alarm" -> "Memasang alarm…"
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
    val reduced = rememberReducedMotion()
    val anim = remember { Animatable(if (reduced) fraction else 0f) }
    LaunchedEffect(fraction) {
        if (reduced) anim.snapTo(fraction) else anim.animateTo(fraction, tween(900, easing = FastOutSlowInEasing))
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
    val reduced = rememberReducedMotion()
    val anim = remember { Animatable(if (reduced) fraction else 0f) }
    LaunchedEffect(fraction) {
        if (reduced) anim.snapTo(fraction) else anim.animateTo(fraction, tween(800, easing = FastOutSlowInEasing))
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
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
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
                                    .then(if (day == selected) Modifier.border(2.dp, Tok.Ink, CircleShape) else Modifier)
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
        }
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
    CompositionLocalProvider(LocalCardColor provides color) {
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
    val fg = content ?: if (primary) Color.White else Tok.Ink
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
    ) { Text(text, style = MaterialTheme.typography.labelLarge, color = Color.White) }
}

@Composable
fun ChoiceChip(text: String, selected: Boolean, color: Color = Tok.Ink, onClick: () -> Unit) {
    val fg = if (selected && color == Tok.Ink) Color.White else Tok.Ink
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
                style = MaterialTheme.typography.labelMedium, color = Color.White,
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
                label, style = MaterialTheme.typography.labelLarge, color = if (sel) Color.White else Tok.Ink2,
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
            Blek(Pose.Senang, 52.dp)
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
        modifier.clip(CircleShape).background(Tok.Ink).padding(6.dp),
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
            val chip by animateColorAsState(if (sel) Tok.Card else Tok.Ink, label = "tab")
            val tint by animateColorAsState(if (sel) Tok.Ink else Tok.OnInkMuted, label = "ikon")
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

### `app/src/main/java/id/sinau/ui/Format.kt`
```kotlin
package id.sinau.ui

import id.sinau.WIB
import id.sinau.data.Course
import id.sinau.data.Session
import id.sinau.data.Slot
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

data class ClassItem(val course: Course, val slot: Slot, val start: ZonedDateTime, val end: ZonedDateTime)

fun classesOn(date: LocalDate, slots: List<Slot>, byId: Map<Int, Course>): List<ClassItem> =
    slots.filter { it.day == date.dayOfWeek.value }.mapNotNull { s ->
        val c = byId[s.courseId] ?: return@mapNotNull null
        val st = runCatching { LocalTime.parse(s.start) }.getOrNull() ?: return@mapNotNull null
        val en = runCatching { LocalTime.parse(s.end) }.getOrNull() ?: st.plusMinutes(100)
        ClassItem(c, s, date.atTime(st).atZone(WIB), date.atTime(en).atZone(WIB))
    }.sortedBy { it.start }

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

### `app/src/main/java/id/sinau/ui/LoginScreen.kt`
```kotlin
package id.sinau.ui

import android.graphics.Bitmap
import android.net.Uri
import android.view.View
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import id.sinau.container
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val START = "https://ethol.pens.ac.id/api/auth/cas-redirect"

private enum class LoginStep { Sambut, Sso }

private enum class Cek { Diam, Memeriksa, Berhasil }

/**
 * Alur masuk: layar sambutan → halaman SSO resmi PENS → "berhasil masuk".
 * Halaman SSO dimuat sejak awal di belakang layar sambutan, jadi kalau sesi SSO masih ada
 * (mis. sesi ETHOL habis), Sinau masuk sendiri tanpa perlu diketuk.
 * Password hanya diketik di halaman resmi PENS; Sinau cuma menyimpan cookie sesi.
 */
@Composable
fun LoginScreen(onLoggedIn: () -> Unit) {
    val app = LocalContext.current.container
    val scope = rememberCoroutineScope()
    val reduced = rememberReducedMotion()

    var step by rememberSaveable { mutableStateOf(LoginStep.Sambut) }
    var cek by remember { mutableStateOf(Cek.Diam) }
    var note by remember { mutableStateOf<String?>(null) }
    var progress by remember { mutableIntStateOf(0) }
    var pageUrl by remember { mutableStateOf<String?>(null) }
    var loadError by remember { mutableStateOf(false) }
    var web by remember { mutableStateOf<WebView?>(null) }

    val tryFinish: () -> Unit = {
        if (cek == Cek.Diam) {
            cek = Cek.Memeriksa
            scope.launch {
                CookieManager.getInstance().flush()
                app.cookies.importFromWebView()
                val ok = runCatching { app.api.validasiToken() }.isSuccess
                if (ok) {
                    note = null
                    cek = Cek.Berhasil
                } else {
                    cek = Cek.Diam
                    note = "Login belum terdeteksi. Selesaikan login SSO dulu."
                }
            }
        }
    }

    LaunchedEffect(cek) {
        if (cek == Cek.Berhasil) {
            delay(if (reduced) 300 else 1_100)
            onLoggedIn()
        }
    }

    BackHandler(enabled = step == LoginStep.Sso && cek == Cek.Diam) { step = LoginStep.Sambut }

    Box(Modifier.fillMaxSize().background(Tok.Paper)) {
        // Lapisan bawah: halaman SSO. Bergeser sedikit dari kanan saat dibuka.
        val shift by animateFloatAsState(
            if (step == LoginStep.Sso || reduced) 0f else 0.08f,
            tween(320, easing = FastOutSlowInEasing), label = "sso",
        )
        Column(
            Modifier.fillMaxSize().graphicsLayer { translationX = shift * size.width }
                .statusBarsPadding().navigationBarsPadding().imePadding(),
        ) {
            SsoHeader(pageUrl, loading = progress in 1..99 && !loadError, onBack = { step = LoginStep.Sambut })
            SsoProgress(progress, visible = !loadError)
            Box(
                Modifier.weight(1f).fillMaxWidth().padding(horizontal = 12.dp)
                    .clip(RoundedCornerShape(24.dp)).border(1.dp, Tok.Line, RoundedCornerShape(24.dp)),
            ) {
                AndroidView(
                    factory = { c ->
                        WebView(c).apply {
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                            webChromeClient = object : WebChromeClient() {
                                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                    progress = newProgress
                                }
                            }
                            webViewClient = object : WebViewClient() {
                                override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                                    pageUrl = url
                                }
                                override fun onPageFinished(view: WebView?, url: String?) {
                                    if (isEtholPage(url)) tryFinish()
                                }
                                override fun doUpdateVisitedHistory(view: WebView?, url: String?, isReload: Boolean) {
                                    pageUrl = url
                                    if (isEtholPage(url)) tryFinish()
                                }
                                override fun onReceivedError(view: WebView?, request: WebResourceRequest?, error: WebResourceError?) {
                                    if (request?.isForMainFrame == true) loadError = true
                                }
                            }
                            loadUrl(START)
                        }.also { web = it }
                    },
                    update = { v ->
                        // Selama layar sambutan menutupi, isi halaman SSO tidak dibacakan TalkBack.
                        v.importantForAccessibility =
                            if (step == LoginStep.Sso) View.IMPORTANT_FOR_ACCESSIBILITY_AUTO
                            else View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
                    },
                    onRelease = { v -> v.stopLoading(); v.destroy() },
                    modifier = Modifier.fillMaxSize(),
                )
                if (loadError) {
                    SsoError(onRetry = {
                        loadError = false
                        progress = 0
                        web?.loadUrl(START)
                    })
                }
            }
            SsoFooter(note, onContinue = tryFinish)
        }

        // Lapisan tengah: layar sambutan.
        AnimatedVisibility(
            visible = step == LoginStep.Sambut,
            enter = if (reduced) EnterTransition.None
            else fadeIn(tween(220)) + slideInHorizontally(tween(320, easing = FastOutSlowInEasing)) { -it / 6 },
            exit = if (reduced) ExitTransition.None
            else fadeOut(tween(200)) + slideOutHorizontally(tween(320, easing = FastOutSlowInEasing)) { -it / 6 },
        ) {
            Welcome(onStart = { step = LoginStep.Sso })
        }

        // Lapisan atas: memeriksa sesi / berhasil.
        AnimatedVisibility(
            visible = cek != Cek.Diam,
            enter = if (reduced) EnterTransition.None else fadeIn(tween(180)),
            exit = if (reduced) ExitTransition.None else fadeOut(tween(180)),
        ) {
            Checking(done = cek == Cek.Berhasil)
        }
    }
}

/** Lapisan penutup menahan sentuhan supaya tidak tembus ke halaman SSO di bawahnya. */
private fun Modifier.blockTouches() = pointerInput(Unit) {
    awaitPointerEventScope { while (true) awaitPointerEvent() }
}

@Composable
private fun Welcome(onStart: () -> Unit) {
    Column(
        Modifier.fillMaxSize().background(Tok.Paper).blockTouches()
            .statusBarsPadding().navigationBarsPadding()
            .padding(horizontal = 20.dp).padding(top = 12.dp, bottom = 16.dp),
    ) {
        BoxWithConstraints(
            Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(32.dp)).background(Tok.Blue),
        ) {
            val blek = minOf(maxHeight * 0.74f, maxWidth * 0.66f, 250.dp)
            // Lingkaran lembut di belakang Blek: kedalaman tanpa bayangan.
            Box(
                Modifier.align(Alignment.BottomCenter).offset(y = blek * 0.28f)
                    .size(blek * 1.35f).clip(CircleShape).background(Tok.BlueSoft),
            )
            Row(
                Modifier.align(Alignment.TopStart).fillMaxWidth().padding(20.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Sinau", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                Tag("ETHOL · PENS", Tok.Card, Tok.Ink)
            }
            Blek(Pose.Normal, blek, Modifier.align(Alignment.BottomCenter).padding(bottom = 6.dp), on = Tok.Blue)
        }

        Spacer(Modifier.height(24.dp))
        Text("Kuliah jadi lebih ringan.", style = MaterialTheme.typography.displayLarge)
        Spacer(Modifier.height(8.dp))
        Text(
            "Jadwal, presensi, tugas, dan materi ETHOL di satu tempat. Blek ikut mengingatkan.",
            style = MaterialTheme.typography.bodyLarge, color = Tok.Ink2,
        )
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Tag("Presensi 1-tap", Tok.GreenSoft, Tok.GreenInk)
            Tag("Alarm", Tok.PinkSoft, Tok.PinkInk)
            Tag("Tanya AI", Tok.BlueSoft, Tok.BlueInk)
        }

        Spacer(Modifier.height(24.dp))
        PillButton(
            "Masuk dengan SSO PENS", onClick = onStart, icon = Icons.AutoMirrored.Rounded.Login,
            large = true, modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.Top) {
            Icon(Icons.Rounded.Lock, null, tint = Tok.Ink3, modifier = Modifier.padding(top = 1.dp).size(14.dp))
            Spacer(Modifier.width(6.dp))
            Text(
                "Kamu login di halaman resmi PENS. Password tidak disimpan; Sinau hanya menyimpan sesi login, terenkripsi di HP ini.",
                style = MaterialTheme.typography.labelMedium, color = Tok.Ink3,
            )
        }
    }
}

@Composable
private fun SsoHeader(url: String?, loading: Boolean, onBack: () -> Unit) {
    val host = url?.let { runCatching { Uri.parse(it).host }.getOrNull() }
    val secure = url?.startsWith("https://") == true
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CircleIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Kembali", onBack)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text("Login SSO PENS", style = MaterialTheme.typography.titleMedium)
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (secure) {
                    Icon(Icons.Rounded.Lock, "Koneksi aman", tint = Tok.GreenInk, modifier = Modifier.size(12.dp))
                    Spacer(Modifier.width(4.dp))
                }
                Text(
                    host ?: "Membuka…", style = MaterialTheme.typography.labelMedium, color = Tok.Ink3,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Blek(if (loading) Pose.Mikir else Pose.Normal, 48.dp)
    }
}

@Composable
private fun SsoProgress(progress: Int, visible: Boolean) {
    val fill by animateFloatAsState(progress / 100f, tween(250), label = "muat")
    val alpha by animateFloatAsState(if (visible && progress in 1..99) 1f else 0f, tween(300), label = "muat-tampil")
    Box(
        Modifier.fillMaxWidth().padding(horizontal = 28.dp, vertical = 6.dp).height(4.dp)
            .graphicsLayer { this.alpha = alpha }.clip(CircleShape).background(Tok.CardMuted),
    ) {
        Box(Modifier.fillMaxHeight().fillMaxWidth(fill.coerceIn(0.03f, 1f)).clip(CircleShape).background(Tok.Ink))
    }
}

@Composable
private fun SsoError(onRetry: () -> Unit) {
    Column(
        Modifier.fillMaxSize().background(Tok.Paper).blockTouches().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Blek(Pose.Panik, 140.dp)
        Spacer(Modifier.height(12.dp))
        Text("Halaman SSO tidak bisa dibuka", style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
        Spacer(Modifier.height(6.dp))
        Text(
            "Cek koneksi internet, lalu coba lagi. Kalau server PENS sedang gangguan, tunggu sebentar.",
            style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2, textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(16.dp))
        PillButton("Coba lagi", onClick = onRetry, icon = Icons.Rounded.Refresh)
    }
}

@Composable
private fun SsoFooter(note: String?, onContinue: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            note ?: "Sudah login tapi tidak pindah otomatis?",
            style = MaterialTheme.typography.bodyMedium,
            color = if (note != null) Tok.PinkInk else Tok.Ink2,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(12.dp))
        PillButton("Lanjutkan", onClick = onContinue)
    }
}

@Composable
private fun Checking(done: Boolean) {
    val target = if (done) Tok.GreenSoft else Tok.Paper
    val bg by animateColorAsState(target, tween(350), label = "cek")
    Column(
        Modifier.fillMaxSize().background(bg).blockTouches().statusBarsPadding().navigationBarsPadding().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Blek(if (done) Pose.Hadir else Pose.Mikir, 190.dp, on = target)
        Spacer(Modifier.height(20.dp))
        Text(
            if (done) "Berhasil masuk!" else "Memeriksa sesi…",
            style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            if (done) "Menyiapkan jadwal dan presensimu." else "Sebentar, Blek cek ke ETHOL dulu.",
            style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2, textAlign = TextAlign.Center,
        )
    }
}

private fun isEtholPage(url: String?) =
    url != null && url.startsWith("https://ethol.pens.ac.id/") && !url.contains("/api/auth/")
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

/** Warna badan Blek (dari palet Sinau). Badan hitam bermuka putih; badan berwarna bermuka hitam. */
enum class BlekColor(val label: String, val color: Color) {
    Hitam("Hitam", Tok.Ink),
    Pink("Pink", Tok.Pink),
    Biru("Biru", Tok.Blue),
    Hijau("Hijau", Tok.Green),
}

/** Pilihan warna Blek, disimpan di HP dan dibaca semua layar. */
object BlekStyle {
    var color by mutableStateOf(BlekColor.Hitam)
        private set

    private fun prefs(ctx: Context) = ctx.getSharedPreferences("sinau_ui", Context.MODE_PRIVATE)

    fun load(ctx: Context) {
        val saved = prefs(ctx).getString("blek", null)
        color = BlekColor.entries.firstOrNull { it.name == saved } ?: BlekColor.Hitam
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
enum class Pose(val black: Int, val pink: Int, val blue: Int, val green: Int, val eyes: List<Offset>? = null) {
    Normal(R.drawable.blek_normal, R.drawable.blek_normal_pink, R.drawable.blek_normal_biru, R.drawable.blek_normal_hijau,
        listOf(Offset(116f, 110f), Offset(131f, 110f))),
    Senang(R.drawable.blek_senang, R.drawable.blek_senang_pink, R.drawable.blek_senang_biru, R.drawable.blek_senang_hijau),
    Panik(R.drawable.blek_panik, R.drawable.blek_panik_pink, R.drawable.blek_panik_biru, R.drawable.blek_panik_hijau),
    Tidur(R.drawable.blek_tidur, R.drawable.blek_tidur_pink, R.drawable.blek_tidur_biru, R.drawable.blek_tidur_hijau),
    Mikir(R.drawable.blek_mikir, R.drawable.blek_mikir_pink, R.drawable.blek_mikir_biru, R.drawable.blek_mikir_hijau,
        listOf(Offset(126f, 106f), Offset(141f, 106f))),
    Hadir(R.drawable.blek_hadir, R.drawable.blek_hadir_pink, R.drawable.blek_hadir_biru, R.drawable.blek_hadir_hijau),
    Alarm(R.drawable.blek_alarm, R.drawable.blek_alarm_pink, R.drawable.blek_alarm_biru, R.drawable.blek_alarm_hijau),
    Baca(R.drawable.blek_baca, R.drawable.blek_baca_pink, R.drawable.blek_baca_biru, R.drawable.blek_baca_hijau,
        listOf(Offset(122f, 115f), Offset(137f, 115f)));

    fun res(c: BlekColor): Int = when (c) {
        BlekColor.Hitam -> black
        BlekColor.Pink -> pink
        BlekColor.Biru -> blue
        BlekColor.Hijau -> green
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
    val body = if (chosen != BlekColor.Hitam && bg == chosen.color) BlekColor.Hitam else chosen
    val moving = animate && !rememberReducedMotion()

    val phase = if (moving) {
        val inf = rememberInfiniteTransition(label = "blek")
        inf.animateFloat(
            0f, 1f, infiniteRepeatable(tween(periodOf(pose), easing = LinearEasing), RepeatMode.Restart), label = "fase",
        )
    } else remember { mutableFloatStateOf(0f) }

    val enter = remember(pose) { Animatable(if (moving) 0.86f else 1f) }
    LaunchedEffect(pose, moving) { if (moving) enter.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = 320f)) }

    var blink by remember { mutableStateOf(false) }
    if (moving && pose.eyes != null) {
        LaunchedEffect(pose) {
            while (true) {
                delay(Random.nextLong(2_400, 4_800))
                blink = true
                delay(130)
                blink = false
            }
        }
    }

    Box(
        modifier.size(size).graphicsLayer {
            val p = phase.value
            val w = this.size.width
            val s = enter.value
            var dx = 0f
            var dy = 0f
            var rot = 0f
            var sx = 1f
            var sy = 1f
            when (pose) {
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
            val face = if (body == BlekColor.Hitam) Color.White else Tok.Ink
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
            Blek(pose, 64.dp)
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
import id.sinau.data.Materi
import id.sinau.data.isDownloadable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

enum class MateriTab { Materi, Catatan }

private val folderColors = listOf(Tok.Green, Tok.Blue, Tok.Pink)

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

/** Folder matkul (ref "Saved"): bentuk folder = model mental "tempat file". */
@Composable
private fun FolderCard(name: String, count: Int, color: Color, modifier: Modifier, onClick: () -> Unit) {
    Column(modifier.clip(RoundedCornerShape(22.dp)).clickable(onClick = onClick)) {
        Box(Modifier.width(72.dp).height(16.dp).clip(RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp)).background(color))
        Column(
            Modifier.fillMaxWidth().height(124.dp)
                .clip(RoundedCornerShape(topEnd = 22.dp, bottomStart = 22.dp, bottomEnd = 22.dp))
                .background(color).padding(16.dp),
        ) {
            Avatar(name, 36.dp, bg = Tok.Card)
            Spacer(Modifier.weight(1f))
            Text(name, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text("$count file", style = MaterialTheme.typography.labelMedium, color = Tok.Ink2)
        }
    }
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
        item { SearchField(query, { query = it }, if (tab == MateriTab.Materi) "Cari judul materi…" else "Cari catatan…") }

        if (tab == MateriTab.Catatan) {
            item { PillButton("Catatan baru", onClick = { nav.editor(null, vm.currentCourseId()) }, icon = Icons.Rounded.Add) }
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
            d.courses.chunked(2).forEachIndexed { r, row ->
                item(key = "folder$r") {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        row.forEachIndexed { j, c ->
                            FolderCard(
                                c.nama, materi.count { it.courseId == c.id }, folderColors[(r * 2 + j) % 3],
                                Modifier.weight(1f),
                            ) { nav.course(c.id, CourseTab.Materi) }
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

### `app/src/main/java/id/sinau/ui/MatkulScreen.kt`
```kotlin
package id.sinau.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.sinau.data.Session
import id.sinau.data.Task
import kotlin.math.roundToInt

enum class CourseTab(val label: String) { Materi("Materi"), Tugas("Tugas"), Presensi("Presensi"), Catatan("Catatan") }

@Composable
fun CourseScreen(vm: AppViewModel, nav: Nav, courseId: Int, initial: CourseTab) {
    val ctx = LocalContext.current
    val d by vm.data.collectAsStateWithLifecycle()
    val now by vm.now.collectAsStateWithLifecycle()
    val notes by vm.notes.collectAsStateWithLifecycle()
    val materi by vm.materi.collectAsStateWithLifecycle()
    val syncing by vm.syncing.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableStateOf(initial) }
    var contact by remember { mutableStateOf<Pair<String?, String?>>(null to null) }
    val c = d.byId[courseId]
    LaunchedEffect(courseId, c != null) {
        if (c != null) contact = runCatching { vm.contact(c) }.getOrDefault(null to null)
    }
    if (c == null) {
        Column(Modifier.fillMaxSize().statusBarsPadding().padding(16.dp)) {
            CircleIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Kembali", nav.pop)
            Spacer(Modifier.height(12.dp))
            EmptyNote("Mata kuliah tidak ditemukan.")
        }
        return
    }
    val sessions = d.sessionsByCourse[courseId].orEmpty()
    val pct = attendanceOf(sessions).pct
    // Warna hero = status kehadiran (Similarity): hijau aman, pink di bawah batas, biru belum ada data.
    val hero = when {
        pct == null -> Tok.Blue
        pct < MIN_ATTENDANCE -> Tok.Pink
        else -> Tok.Green
    }
    val tasks = remember(d) { d.tasks.filter { it.courseId == courseId }.sortedByDescending { it.deadline ?: 0L } }
    val files = remember(materi) { materi.filter { it.courseId == courseId } }
    val courseNotes = remember(notes) { notes.filter { it.courseId == courseId } }
    val next = remember(d, now) { nextClassOf(courseId, d, now) }
    val info = listOfNotNull(
        c.kelas.ifBlank { null },
        next?.let { "${dayName(it.start.toLocalDate())} ${it.start.format(hm)}" + (it.slot.room?.let { r -> " · $r" } ?: "") },
    ).joinToString(" · ")

    LazyColumn(
        modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item { CircleIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Kembali", nav.pop) }
        item {
            FlatCard(color = hero, padding = PaddingValues(22.dp)) {
                Text(c.nama, style = MaterialTheme.typography.headlineSmall)
                Spacer(Modifier.height(4.dp))
                Text(c.dosen, style = MaterialTheme.typography.bodyLarge)
                if (info.isNotBlank()) Text(info, style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2)
                Spacer(Modifier.height(16.dp))
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    contact.first?.let { email ->
                        PillButton("Email dosen", onClick = { openUrl(ctx, "mailto:$email") }, icon = Icons.Rounded.Email)
                    }
                    contact.second?.let { url ->
                        PillButton("Kelas virtual", onClick = { openUrl(ctx, url) }, icon = Icons.Rounded.Videocam, container = Tok.Card, content = Tok.Ink)
                    }
                    PillButton(
                        "ETHOL", onClick = { openUrl(ctx, "https://ethol.pens.ac.id/mahasiswa/matakuliah/$courseId") },
                        icon = Icons.Rounded.Language, container = Tok.Card, content = Tok.Ink,
                    )
                }
            }
        }
        item {
            PillButton(
                "Tanya AI soal matkul ini", icon = Icons.Rounded.AutoAwesome,
                container = Tok.Pink, content = Tok.Ink, modifier = Modifier.fillMaxWidth(),
                onClick = { nav.ai("Apa yang perlu aku perhatikan di matkul ${c.nama}? Cek tugas, kehadiran, dan materi terbarunya.") },
            )
        }
        item { Segmented(CourseTab.entries.map { it to it.label }, tab, fill = true) { tab = it } }
        when (tab) {
            CourseTab.Materi ->
                if (files.isEmpty()) {
                    item { EmptyNote("Belum ada materi. Tarik ulang dari tab Materi.") }
                } else {
                    item {
                        ListCard {
                            files.forEachIndexed { i, m ->
                                if (i > 0) RowDivider()
                                FileRow(m.title, m.date?.let { dateLabel(at(it).toLocalDate()) }, m.url, "materi/$courseId", vm, nav)
                            }
                        }
                    }
                }
            CourseTab.Tugas -> {
                val graded = tasks.filter { it.grade != null }.sortedBy { it.deadline ?: 0L }.takeLast(8)
                if (graded.size >= 2) item { GradeChart(graded) }
                if (tasks.isEmpty()) item { EmptyNote("Belum ada tugas.") }
                else item { TaskStack(tasks, d, now) { nav.task(it.id) } }
            }
            CourseTab.Presensi -> item { AttendanceDetail(sessions, syncing) { vm.refreshAttendance(courseId) } }
            CourseTab.Catatan -> {
                item { PillButton("Catatan baru", onClick = { nav.editor(null, courseId) }, icon = Icons.Rounded.Edit) }
                if (courseNotes.isEmpty()) item { EmptyNote("Belum ada catatan untuk matkul ini.") }
                else items(courseNotes, key = { it.id }) { n -> NoteCard(n, d, now) { nav.editor(n.id, null) } }
            }
        }
    }
}

@Composable
private fun AttendanceDetail(sessions: List<Session>, syncing: Boolean, onRefresh: () -> Unit) {
    val att = attendanceOf(sessions)
    val pct = att.pct
    val al = allowanceOf(att)
    Column {
        if (att.total > 0) {
            FlatCard(color = if (al.left <= 1) Tok.Pink else Tok.Green) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Blek(
                        when {
                            al.left < 0 -> Pose.Panik
                            al.left <= 1 -> Pose.Mikir
                            else -> Pose.Senang
                        },
                        60.dp,
                    )
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            if (al.left >= 0) "Sisa jatah absen: ${al.left}×" else "Lewat batas ${-al.left}×",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(allowanceText(al), style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2)
                        Text(
                            "Asumsi $PLANNED_MEETINGS pertemuan, wajib hadir $MIN_ATTENDANCE%.",
                            style = MaterialTheme.typography.labelMedium, color = Tok.Ink3,
                        )
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
        }
        FlatCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                RingChart(
                    (pct ?: 0) / 100f, if ((pct ?: 100) < MIN_ATTENDANCE) Tok.Pink else Tok.Green,
                    Tok.CardMuted, diameter = 92.dp, stroke = 12.dp,
                ) { Text(pct?.let { "$it%" } ?: "–", style = MaterialTheme.typography.titleMedium) }
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    Text("Kehadiran", style = MaterialTheme.typography.titleMedium)
                    Text(
                        if (att.total == 0) "Belum ada data. Tarik ulang di bawah." else "Hadir ${att.attended} dari ${att.total} sesi",
                        style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2,
                    )
                    val missed = att.total - att.attended
                    if (missed > 0) Text("$missed sesi tidak tercatat", style = MaterialTheme.typography.labelLarge, color = Tok.PinkInk)
                }
            }
            if (sessions.isNotEmpty()) {
                Spacer(Modifier.height(16.dp))
                sessions.chunked(7).forEachIndexed { row, chunk ->
                    Row(Modifier.padding(vertical = 3.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        chunk.forEachIndexed { i, s ->
                            Box(
                                Modifier.size(34.dp).clip(CircleShape).background(if (s.attended) Tok.Green else Tok.Pink),
                                contentAlignment = Alignment.Center,
                            ) { Text("${row * 7 + i + 1}", style = MaterialTheme.typography.labelLarge) }
                        }
                    }
                }
                val missedList = sessions.filter { !it.attended }
                if (missedList.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    missedList.forEach { s ->
                        val t = at(s.time)
                        Text(
                            "• ${dayName(t.toLocalDate())}, ${dateLabel(t.toLocalDate())} ${t.format(hm)}",
                            style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2,
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    listOf(Tok.Green to "Hadir", Tok.Pink to "Tidak tercatat").forEach { (color, label) ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(10.dp).clip(CircleShape).background(color))
                            Spacer(Modifier.width(4.dp))
                            Text(label, style = MaterialTheme.typography.labelMedium, color = Tok.Ink2)
                        }
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            PillButton(
                if (syncing) "Menarik…" else "Tarik ulang dari ETHOL", icon = Icons.Rounded.Refresh,
                container = Tok.Card, content = Tok.Ink, onClick = { if (!syncing) onRefresh() },
            )
        }
    }
}

@Composable
private fun GradeChart(graded: List<Task>) {
    FlatCard {
        Text("Nilai tugas", style = MaterialTheme.typography.titleMedium)
        Text(
            "rata-rata ${graded.mapNotNull { it.grade }.average().roundToInt()}",
            style = MaterialTheme.typography.labelMedium, color = Tok.Ink3,
        )
        Spacer(Modifier.height(12.dp))
        BarChart(
            values = graded.map { (it.grade ?: 0.0).toFloat() },
            labels = graded.indices.map { "T${it + 1}" },
            fill = Tok.Blue, highlight = graded.lastIndex, highlightFill = Tok.Pink,
            height = 110.dp, maxValue = 100f, valueText = { it.roundToInt().toString() },
        )
    }
}
```

### `app/src/main/java/id/sinau/ui/NotifScreen.kt`
```kotlin
package id.sinau.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.HowToReg
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.sinau.data.Notif
import java.time.LocalDate
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit

enum class NotifFilter(val label: String) {
    Semua("Semua"), Presensi("Presensi"), Tugas("Tugas"), Materi("Materi"), Lainnya("Lainnya")
}

private fun Notif.group(): NotifFilter = when {
    code.startsWith("PRESENSI") -> NotifFilter.Presensi
    code.startsWith("TUGAS") || code.startsWith("PENGINGAT-TUGAS") -> NotifFilter.Tugas
    code.startsWith("MATERI") -> NotifFilter.Materi
    else -> NotifFilter.Lainnya
}

private fun Notif.tone(): Tone = when {
    code == "TUGAS-DINILAI" -> Tone.Green
    group() == NotifFilter.Presensi -> Tone.Green
    group() == NotifFilter.Tugas -> Tone.Pink
    group() == NotifFilter.Materi -> Tone.Blue
    else -> Tone.Neutral
}

private fun Notif.icon(): ImageVector = when (group()) {
    NotifFilter.Presensi -> Icons.Outlined.HowToReg
    NotifFilter.Tugas -> Icons.Outlined.TaskAlt
    NotifFilter.Materi -> Icons.Outlined.Book
    else -> Icons.Outlined.Notifications
}

/** Id matkul dari urlWeb (/matakuliah/{id}) atau dataTerkait ("{kuliah}-{schema}"). */
fun Notif.courseId(): Int? =
    Regex("""/matakuliah/(\d+)""").find(urlWeb.orEmpty())?.groupValues?.get(1)?.toIntOrNull()
        ?: related?.substringBefore('-')?.toIntOrNull()

private fun dayHeader(date: LocalDate, now: ZonedDateTime): String =
    when (ChronoUnit.DAYS.between(date, now.toLocalDate())) {
        0L -> "Hari ini"
        1L -> "Kemarin"
        else -> "${dayName(date)}, ${dateLabel(date)}"
    }

@Composable
fun NotifScreen(vm: AppViewModel, nav: Nav) {
    val notifs by vm.notifs.collectAsStateWithLifecycle()
    val now by vm.now.collectAsStateWithLifecycle()
    var filter by rememberSaveable { mutableStateOf(NotifFilter.Semua) }
    var unreadOnly by rememberSaveable { mutableStateOf(false) }
    val shown = remember(notifs, filter, unreadOnly) {
        notifs.filter { (filter == NotifFilter.Semua || it.group() == filter) && (!unreadOnly || it.unread) }
    }
    val grouped = remember(shown) { shown.groupBy { at(it.createdAt).toLocalDate() } }
    val open: (Notif) -> Unit = { n ->
        vm.markRead(n)
        val cid = n.courseId()
        if (cid != null) {
            when (n.group()) {
                NotifFilter.Presensi -> nav.course(cid, CourseTab.Presensi)
                NotifFilter.Tugas -> nav.course(cid, CourseTab.Tugas)
                NotifFilter.Materi -> nav.course(cid, CourseTab.Materi)
                else -> nav.course(cid)
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item { CircleIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Kembali", nav.pop) }
        item {
            val unread = notifs.count { it.unread }
            ScreenTitle("Notifikasi", "$unread belum dibaca") {
                if (unread > 0) PillButton("Baca semua", onClick = { vm.markAllRead() }, icon = Icons.Rounded.DoneAll, primary = false)
            }
        }
        item {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NotifFilter.entries.forEach { f -> ChoiceChip(f.label, filter == f) { filter = f } }
                ChoiceChip("Belum dibaca", unreadOnly, Tok.Pink) { unreadOnly = !unreadOnly }
            }
        }
        if (shown.isEmpty()) item { MascotNote(if (unreadOnly) "Semua sudah dibaca. Santai dulu." else "Tidak ada notifikasi.") }
        grouped.forEach { (date, list) ->
            item(key = "h$date") {
                Text(
                    dayHeader(date, now), style = MaterialTheme.typography.labelLarge, color = Tok.Ink3,
                    modifier = Modifier.padding(top = 4.dp, start = 4.dp),
                )
            }
            item(key = "g$date") {
                ListCard {
                    list.forEachIndexed { i, n ->
                        if (i > 0) RowDivider()
                        NotifRow(n) { open(n) }
                    }
                }
            }
        }
    }
}

@Composable
private fun NotifRow(n: Notif, onClick: () -> Unit) {
    val tone = n.tone()
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 18.dp, vertical = 14.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(Modifier.size(40.dp).clip(CircleShape).background(tone.strong), contentAlignment = Alignment.Center) {
            Icon(n.icon(), null, tint = Tok.Ink, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                n.text, style = MaterialTheme.typography.bodyMedium,
                color = if (n.unread) Tok.Ink else Tok.Ink2,
                fontWeight = if (n.unread) FontWeight.Bold else null,
                maxLines = 3, overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(at(n.createdAt).format(hm), style = MaterialTheme.typography.labelMedium, color = Tok.Ink3)
        }
        if (n.unread) {
            Spacer(Modifier.width(8.dp))
            Box(Modifier.padding(top = 6.dp).size(10.dp).clip(CircleShape).background(Tok.PinkInk))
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
        if (mine) CircularProgressIndicator(Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
        else Icon(Icons.Rounded.HowToReg, null, tint = Color.White, modifier = Modifier.size(22.dp))
        Text(if (mine) "Mengirim presensi…" else "Presensi sekarang", style = MaterialTheme.typography.labelLarge, color = Color.White)
    }
}

/** Kartu presensi kuliah pengganti (dibuka di luar jadwal; terdeteksi dari notif ETHOL). */
@Composable
fun PenggantiCard(vm: AppViewModel, course: Course, key: String?) {
    val ctx = LocalContext.current
    FlatCard(color = Tok.Green, padding = PaddingValues(20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Tag("PRESENSI DIBUKA · DI LUAR JADWAL", Tok.Ink, Color.White)
                Spacer(Modifier.height(12.dp))
                Text(course.nama, style = MaterialTheme.typography.headlineSmall)
                Text("Kemungkinan kuliah pengganti", style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2)
            }
            Blek(Pose.Panik, 64.dp)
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
}

class Nav(private val push: (Route) -> Unit, val pop: () -> Unit) {
    fun course(id: Int, tab: CourseTab = CourseTab.Materi) = push(Route.CoursePage(id, tab))
    fun task(id: Int) = push(Route.TaskDetail(id))
    fun pdf(path: String, title: String) = push(Route.Pdf(path, title))
    fun notes() = push(Route.Notes)
    fun notifs() = push(Route.Notifs)
    fun settings() = push(Route.Settings)
    fun ai(prompt: String?) = push(Route.Ai(prompt))
    fun editor(noteId: Long?, courseId: Int?) = push(Route.Editor(noteId, courseId))
    fun exam(id: Int) = push(Route.ExamPage(id))
    fun alarms() = push(Route.Alarms)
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
            Box(Modifier.fillMaxSize().background(Tok.Paper)) {
                ShellContent(top, tab, { tab = it }, vm, nav, onLogout, reduced)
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
                when (t) {
                    Tab.Beranda -> HomeScreen(vm, nav, setTab)
                    Tab.Agenda -> AgendaScreen(vm, nav)
                    Tab.Tugas -> TugasScreen(vm, nav)
                    Tab.Materi -> MateriScreen(vm, nav)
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
                            checkedThumbColor = Color.White, checkedTrackColor = Tok.Ink,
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

        item { SectionTitle("Maskot") }
        item {
            FlatCard {
                Text("Warna Blek", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Badan hitam bermuka putih; badan berwarna bermuka hitam. Di kartu yang warnanya sama, Blek otomatis jadi hitam supaya tetap kelihatan.",
                    style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2,
                )
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BlekColor.entries.forEach { c ->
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
                                c.label, style = MaterialTheme.typography.labelLarge,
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
                    Blek(Pose.Normal, 52.dp)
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
                "Sinau v0.7 · bukan aplikasi resmi PENS", style = MaterialTheme.typography.labelMedium,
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

    val strong = SpanStyle(color = Color.White)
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
    val s = remember(d, now) { buildHome(d, now, vm.userName) }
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
        val cur = s.current
        if (cur != null) item { PresensiCard(vm, cur, presensi?.takeIf { it.courseId == cur.course.id }, now) }
        pengganti.forEach { p ->
            d.byId[p.courseId]?.let { c -> item(key = "pg${p.courseId}") { PenggantiCard(vm, c, p.key) } }
        }
        item { BriefCard(s.brief) { nav.ai(null) } }
        s.pending.firstOrNull()?.let { t ->
            val dl = t.deadline
            if (dl != null && dl - now.toInstant().toEpochMilli() < 3 * DAY) {
                item { DeadlineCountdownCard(t, d, dl) { nav.task(t.id) } }
            }
        }
        val nx = s.next
        if (cur == null && nx != null) item { NextClassCard(nx, now) { nav.course(nx.course.id) } }
        item { StatsRow(s) { onTab(Tab.Tugas) } }
        item { WeekLoadCard(s) { onTab(Tab.Agenda) } }
        item {
            SectionTitle(
                "Belum dikumpulkan", s.pending.size.takeIf { it > 0 }?.toString(),
                action = if (s.pending.size > 4) "Semua" else null,
            ) { onTab(Tab.Tugas) }
        }
        item {
            if (s.pending.isEmpty()) CelebrateCard("Semua tugas sudah dikumpulkan.")
            else TaskStack(s.pending.take(4), d, now) { nav.task(it.id) }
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
        if (s.att.total > 0) item { AttendanceByCourse(d) { nav.course(it, CourseTab.Presensi) } }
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
    val ctx = LocalContext.current
    val time = "${cls.start.format(hm)}–${cls.end.format(hm)}" + (cls.slot.room?.let { " · $it" } ?: "")
    when {
        s != null && s.open && !s.attended -> FlatCard(color = Tok.Green, padding = PaddingValues(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Tag("PRESENSI DIBUKA", Tok.Ink, Color.White)
                    Spacer(Modifier.height(12.dp))
                    Text(cls.course.nama, style = MaterialTheme.typography.headlineSmall)
                    Text(time, style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2)
                }
                Blek(Pose.Normal, 64.dp)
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
        s != null && s.attended -> FlatCard(color = Tok.Green) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Blek(Pose.Hadir, 60.dp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("Presensi tercatat", style = MaterialTheme.typography.titleMedium)
                    Text("${cls.course.nama} · $time", style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2)
                }
                Icon(Icons.Rounded.CheckCircle, null, tint = Tok.Ink, modifier = Modifier.size(26.dp))
            }
        }
        else -> FlatCard(color = Tok.Blue) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Tag("Sedang kuliah", Tok.Ink, Color.White)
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
    FlatCard(color = if (urgent) Tok.Pink else Tok.Blue, onClick = onClick, padding = PaddingValues(20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Tag("Deadline terdekat", Tok.Ink, Color.White)
                Spacer(Modifier.height(10.dp))
                Text(t.title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(d.byId[t.courseId]?.nama.orEmpty(), style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Blek(if (urgent) Pose.Panik else Pose.Normal, 56.dp)
        }
        Spacer(Modifier.height(12.dp))
        Text(countdownClock(left), style = MaterialTheme.typography.displayLarge)
        Text("sampai ${whenText(at(deadline), at(System.currentTimeMillis()))}", style = MaterialTheme.typography.labelMedium, color = Tok.Ink2)
    }
}

@Composable
private fun BriefCard(text: AnnotatedString, onAi: () -> Unit) {
    FlatCard(color = Tok.Ink, padding = PaddingValues(22.dp)) {
        Text(text, style = MaterialTheme.typography.headlineSmall, color = Tok.OnInkMuted)
        Spacer(Modifier.height(16.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Dirangkum dari ETHOL", style = MaterialTheme.typography.labelMedium,
                color = Tok.OnInkMuted, modifier = Modifier.weight(1f),
            )
            PillButton("Tanya AI", onClick = onAi, icon = Icons.Rounded.AutoAwesome, container = Tok.Pink, content = Tok.Ink)
        }
    }
}

@Composable
private fun NextClassCard(n: ClassItem, now: ZonedDateTime, onClick: () -> Unit) {
    FlatCard(color = Tok.Blue, onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Tag("Kuliah berikutnya", Tok.Ink, Color.White)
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
private fun StatsRow(s: HomeState, onTasks: () -> Unit) {
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        val pct = s.att.pct
        FlatCard(
            Modifier.weight(1f).fillMaxHeight(),
            color = if ((pct ?: 100) < MIN_ATTENDANCE) Tok.Pink else Tok.Green,
        ) {
            Text("Kehadiran", style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.height(12.dp))
            RingChart((pct ?: 0) / 100f, Tok.Ink, Tok.Card, diameter = 88.dp, stroke = 10.dp) {
                Text(pct?.let { "$it%" } ?: "–", style = MaterialTheme.typography.titleMedium)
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
        FlatCard(Modifier.weight(1f).fillMaxHeight(), color = Tok.Blue, onClick = onTasks) {
            Text("Tugas minggu ini", style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.height(12.dp))
            Text(if (s.weekTotal == 0) "–" else "${s.weekDone}/${s.weekTotal}", style = MaterialTheme.typography.displayLarge)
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
            Blek(Pose.Panik, 44.dp)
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
                Tag("Cek", Tok.Ink, Color.White)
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

/** Kartu tugas bertumpuk (ref pet care): lingkaran kosong = belum (Zeigarnik), terisi = selesai. */
@Composable
fun TaskStack(list: List<Task>, d: AppData, now: ZonedDateTime, onOpen: (Task) -> Unit) {
    val nowMs = now.toInstant().toEpochMilli()
    Column(verticalArrangement = Arrangement.spacedBy((-22).dp)) {
        list.forEachIndexed { i, t ->
            val tone = taskTone(t, nowMs)
            FlatCard(
                color = tone.strong,
                onClick = { onOpen(t) },
                padding = PaddingValues(start = 20.dp, end = 18.dp, top = 18.dp, bottom = if (i == list.lastIndex) 20.dp else 40.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            d.byId[t.courseId]?.nama ?: "Mata kuliah", style = MaterialTheme.typography.labelMedium,
                            color = Tok.Ink2, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(t.title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Spacer(Modifier.height(6.dp))
                        Text(taskWhen(t, now), style = MaterialTheme.typography.bodyMedium)
                    }
                    Spacer(Modifier.width(12.dp))
                    val g = t.grade
                    when {
                        g != null -> Tag("Nilai ${g.roundToInt()}", Tok.Card, Tok.Ink)
                        t.submittedAt != null -> Box(
                            Modifier.size(30.dp).clip(CircleShape).background(Tok.Ink),
                            contentAlignment = Alignment.Center,
                        ) { Icon(Icons.Rounded.Check, "Terkumpul", tint = Color.White, modifier = Modifier.size(18.dp)) }
                        else -> Box(Modifier.size(30.dp).border(2.dp, Tok.Ink, CircleShape))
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
                    Tag("Nilai ${it.roundToInt()}", Tok.Ink, Color.White)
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
                            Tag("Mode $label", Tok.Ink, Color.White)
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
                        Blek(Pose.Hadir, 48.dp)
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
                                Icon(Icons.Rounded.Check, null, tint = Color.White, modifier = Modifier.size(16.dp))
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
        setContent {
            SinauTheme {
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
                            "Buka Sinau", onClick = open, container = Color.White.copy(alpha = 0.6f), content = Tok.Ink,
                            modifier = Modifier.weight(1f), large = true,
                        )
                    }
                }
            }
        }
    }
}
```

### `app/src/main/java/id/sinau/MainActivity.kt`
```kotlin
package id.sinau

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import id.sinau.system.Launch
import id.sinau.ui.BlekStyle
import id.sinau.ui.DeepLinks
import id.sinau.ui.SinauRoot
import id.sinau.ui.SinauTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
        )
        handle(intent)
        BlekStyle.load(this)
        setContent { SinauTheme { SinauRoot() } }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handle(intent)
    }

    /** Widget, tile, dan notifikasi membuka layar tertentu lewat extra "sinau_open". */
    private fun handle(i: Intent?) {
        val target = i?.getStringExtra(Launch.EXTRA) ?: return
        DeepLinks.target.value = target
        i.removeExtra(Launch.EXTRA)
    }
}
```

### `app/src/main/java/id/sinau/SinauApp.kt`
```kotlin
package id.sinau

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

### `app/src/main/res/drawable/blek_alarm.xml`
```xml
<?xml version="1.0" encoding="utf-8"?>
<!-- Blek (alarm) - maskot Sinau, flat -->
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="120dp" android:height="120dp"
    android:viewportWidth="300" android:viewportHeight="300">
    <path android:pathData="M106,270 a44,5.5 0 1,0 88,0 a44,5.5 0 1,0 -88,0 Z" android:fillColor="#121212" android:fillAlpha="0.08" />
    <path android:pathData="M134,190 C133.3,196.7 131.3,218 130,230 C128.7,242 126.7,256.7 126,262" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="9" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M166,190 C166.7,196.7 168.7,218 170,230 C171.3,242 173.3,256.7 174,262" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="9" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M129,267 C129,257 111,257 106,267 Z" android:fillColor="#121212" />
    <path android:pathData="M171,267 C171,257 189,257 194,267 Z" android:fillColor="#121212" />
    <path android:pathData="M210.8,130 C209.8,132.7 208.8,135.1 207.9,137.6 C207,140.1 206.2,142.4 205.5,144.9 C204.8,147.3 204.2,149.7 203.6,152.2 C203.1,154.7 202.6,157.4 202,160 C201.3,162.7 200.8,165.6 199.8,168.2 C198.7,170.8 197.5,173.6 195.8,175.8 C194,178 191.8,179.9 189.4,181.3 C187,182.7 184.1,183.6 181.3,184.3 C178.6,184.9 175.7,185.1 172.9,185.4 C170.2,185.6 167.5,185.7 165,185.8 C162.4,185.9 159.9,186.1 157.4,186.1 C154.9,186.2 152.5,186 150,186.2 C147.5,186.4 145.5,185.3 142.5,187.2 C139.4,189.1 135.8,194.7 131.9,197.7 C127.9,200.8 121.2,207.3 118.7,205.6 C116.1,204 117.3,192.6 116.7,187.7 C116.1,182.7 116.1,178.6 114.8,175.8 C113.5,173.1 111,172.6 108.9,171.1 C106.8,169.6 104.5,168.3 102.2,166.7 C99.9,165.1 97.4,163.6 95.1,161.7 C92.9,159.8 90.4,157.8 88.5,155.5 C86.6,153.1 84.8,150.5 83.7,147.8 C82.6,145 81.9,141.9 81.8,139 C81.8,136 82.4,132.9 83.2,130 C84.1,127.1 85.6,124.3 86.9,121.7 C88.3,119.1 90,116.7 91.4,114.3 C92.9,111.9 94.4,109.8 95.7,107.5 C97,105.2 98.2,103.1 99.2,100.7 C100.3,98.3 101.1,95.8 101.9,93.1 C102.7,90.3 103.2,87.3 104.2,84.2 C105.1,81.1 105.9,77.5 107.4,74.5 C108.9,71.5 110.8,68.4 113.2,66.3 C115.6,64.3 118.8,62.8 121.9,62.2 C125,61.6 128.7,62.1 132,62.7 C135.3,63.4 138.6,65 141.6,66.1 C144.6,67.3 147.3,68.8 150,69.9 C152.7,71 155.1,71.9 157.5,72.7 C160,73.5 162.3,74.1 164.9,74.4 C167.4,74.8 169.9,75 172.8,75 C175.6,75 178.7,74.6 182,74.6 C185.3,74.5 189,74.2 192.4,74.8 C195.7,75.3 199.3,76.3 202.1,77.9 C204.9,79.5 207.4,81.9 209.4,84.4 C211.4,87 212.9,90 214.1,93 C215.3,96 216.1,99.3 216.4,102.5 C216.8,105.7 216.6,109.1 216.2,112.3 C215.8,115.4 214.8,118.6 213.9,121.6 C213,124.5 211.8,127.3 210.8,130 Z" android:fillColor="#121212" />
    <path android:pathData="M223.3,73.1 a6.5,6.5 0 1,0 13,0 a6.5,6.5 0 1,0 -13,0 Z" android:fillColor="#121212" />
    <path android:pathData="M248.7,84.3 a3.6,3.6 0 1,0 7.2,0 a3.6,3.6 0 1,0 -7.2,0 Z" android:fillColor="#121212" />
    <path android:pathData="M73.7,204 a3.2,3.2 0 1,0 6.4,0 a3.2,3.2 0 1,0 -6.4,0 Z" android:fillColor="#121212" />
    <path android:pathData="M112.5,104 L123.5,104" android:fillColor="#00000000" android:strokeColor="#FFFFFF" android:strokeWidth="3.6" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M127.5,104 L138.5,104" android:fillColor="#00000000" android:strokeColor="#FFFFFF" android:strokeWidth="3.6" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M121,119 L131,118" android:fillColor="#00000000" android:strokeColor="#FFFFFF" android:strokeWidth="3.6" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M123.2,150.4 a10.2,10.2 0 1,0 20.4,0 a10.2,10.2 0 1,0 -20.4,0 Z" android:fillColor="#121212" />
    <path android:pathData="M160.4,150.4 a10.2,10.2 0 1,0 20.4,0 a10.2,10.2 0 1,0 -20.4,0 Z" android:fillColor="#121212" />
    <path android:pathData="M137,205 L130.4,213.4" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="6" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M167,205 L173.6,213.4" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="6" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M122,178 a30,30 0 1,0 60,0 a30,30 0 1,0 -60,0 Z" android:fillColor="#FF9ECB" />
    <path android:pathData="M131,178 a21,21 0 1,0 42,0 a21,21 0 1,0 -42,0 Z" android:fillColor="#FFFFFF" />
    <path android:pathData="M152,178 L152,164.5" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="4" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M152,178 L162.2,181.6" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="4" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M149.4,178 a2.6,2.6 0 1,0 5.2,0 a2.6,2.6 0 1,0 -5.2,0 Z" android:fillColor="#121212" />
    <path android:pathData="M108.5,139 L96.5,129.4" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="4" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M195.5,139 L207.5,129.4" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="4" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M104,161.5 L89,161.5" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="4" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M200,161.5 L215,161.5" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="4" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M96,150 C97.3,154.3 99.7,169.7 104,176 C108.3,182.3 119,186 122,188" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="9" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M204,150 C203,154.3 201.7,169.7 198,176 C194.3,182.3 184.7,186 182,188" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="9" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M114.5,188 a7.5,7.5 0 1,0 15,0 a7.5,7.5 0 1,0 -15,0 Z" android:fillColor="#121212" />
    <path android:pathData="M174.5,188 a7.5,7.5 0 1,0 15,0 a7.5,7.5 0 1,0 -15,0 Z" android:fillColor="#121212" />
</vector>
```

### `app/src/main/res/drawable/blek_alarm_biru.xml`
```xml
<?xml version="1.0" encoding="utf-8"?>
<!-- Blek (alarm, badan biru) - maskot Sinau, flat -->
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="120dp" android:height="120dp"
    android:viewportWidth="300" android:viewportHeight="300">
    <path android:pathData="M106,270 a44,5.5 0 1,0 88,0 a44,5.5 0 1,0 -88,0 Z" android:fillColor="#121212" android:fillAlpha="0.08" />
    <path android:pathData="M134,190 C133.3,196.7 131.3,218 130,230 C128.7,242 126.7,256.7 126,262" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="9" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M166,190 C166.7,196.7 168.7,218 170,230 C171.3,242 173.3,256.7 174,262" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="9" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M129,267 C129,257 111,257 106,267 Z" android:fillColor="#121212" />
    <path android:pathData="M171,267 C171,257 189,257 194,267 Z" android:fillColor="#121212" />
    <path android:pathData="M210.8,130 C209.8,132.7 208.8,135.1 207.9,137.6 C207,140.1 206.2,142.4 205.5,144.9 C204.8,147.3 204.2,149.7 203.6,152.2 C203.1,154.7 202.6,157.4 202,160 C201.3,162.7 200.8,165.6 199.8,168.2 C198.7,170.8 197.5,173.6 195.8,175.8 C194,178 191.8,179.9 189.4,181.3 C187,182.7 184.1,183.6 181.3,184.3 C178.6,184.9 175.7,185.1 172.9,185.4 C170.2,185.6 167.5,185.7 165,185.8 C162.4,185.9 159.9,186.1 157.4,186.1 C154.9,186.2 152.5,186 150,186.2 C147.5,186.4 145.5,185.3 142.5,187.2 C139.4,189.1 135.8,194.7 131.9,197.7 C127.9,200.8 121.2,207.3 118.7,205.6 C116.1,204 117.3,192.6 116.7,187.7 C116.1,182.7 116.1,178.6 114.8,175.8 C113.5,173.1 111,172.6 108.9,171.1 C106.8,169.6 104.5,168.3 102.2,166.7 C99.9,165.1 97.4,163.6 95.1,161.7 C92.9,159.8 90.4,157.8 88.5,155.5 C86.6,153.1 84.8,150.5 83.7,147.8 C82.6,145 81.9,141.9 81.8,139 C81.8,136 82.4,132.9 83.2,130 C84.1,127.1 85.6,124.3 86.9,121.7 C88.3,119.1 90,116.7 91.4,114.3 C92.9,111.9 94.4,109.8 95.7,107.5 C97,105.2 98.2,103.1 99.2,100.7 C100.3,98.3 101.1,95.8 101.9,93.1 C102.7,90.3 103.2,87.3 104.2,84.2 C105.1,81.1 105.9,77.5 107.4,74.5 C108.9,71.5 110.8,68.4 113.2,66.3 C115.6,64.3 118.8,62.8 121.9,62.2 C125,61.6 128.7,62.1 132,62.7 C135.3,63.4 138.6,65 141.6,66.1 C144.6,67.3 147.3,68.8 150,69.9 C152.7,71 155.1,71.9 157.5,72.7 C160,73.5 162.3,74.1 164.9,74.4 C167.4,74.8 169.9,75 172.8,75 C175.6,75 178.7,74.6 182,74.6 C185.3,74.5 189,74.2 192.4,74.8 C195.7,75.3 199.3,76.3 202.1,77.9 C204.9,79.5 207.4,81.9 209.4,84.4 C211.4,87 212.9,90 214.1,93 C215.3,96 216.1,99.3 216.4,102.5 C216.8,105.7 216.6,109.1 216.2,112.3 C215.8,115.4 214.8,118.6 213.9,121.6 C213,124.5 211.8,127.3 210.8,130 Z" android:fillColor="#9CCFFF" />
    <path android:pathData="M223.3,73.1 a6.5,6.5 0 1,0 13,0 a6.5,6.5 0 1,0 -13,0 Z" android:fillColor="#9CCFFF" />
    <path android:pathData="M248.7,84.3 a3.6,3.6 0 1,0 7.2,0 a3.6,3.6 0 1,0 -7.2,0 Z" android:fillColor="#9CCFFF" />
    <path android:pathData="M73.7,204 a3.2,3.2 0 1,0 6.4,0 a3.2,3.2 0 1,0 -6.4,0 Z" android:fillColor="#9CCFFF" />
    <path android:pathData="M112.5,104 L123.5,104" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="3.6" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M127.5,104 L138.5,104" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="3.6" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M121,119 L131,118" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="3.6" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M123.2,150.4 a10.2,10.2 0 1,0 20.4,0 a10.2,10.2 0 1,0 -20.4,0 Z" android:fillColor="#121212" />
    <path android:pathData="M160.4,150.4 a10.2,10.2 0 1,0 20.4,0 a10.2,10.2 0 1,0 -20.4,0 Z" android:fillColor="#121212" />
    <path android:pathData="M137,205 L130.4,213.4" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="6" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M167,205 L173.6,213.4" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="6" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M122,178 a30,30 0 1,0 60,0 a30,30 0 1,0 -60,0 Z" android:fillColor="#FF9ECB" />
    <path android:pathData="M131,178 a21,21 0 1,0 42,0 a21,21 0 1,0 -42,0 Z" android:fillColor="#FFFFFF" />
    <path android:pathData="M152,178 L152,164.5" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="4" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M152,178 L162.2,181.6" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="4" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M149.4,178 a2.6,2.6 0 1,0 5.2,0 a2.6,2.6 0 1,0 -5.2,0 Z" android:fillColor="#121212" />
    <path android:pathData="M108.5,139 L96.5,129.4" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="4" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M195.5,139 L207.5,129.4" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="4" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M104,161.5 L89,161.5" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="4" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M200,161.5 L215,161.5" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="4" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M96,150 C97.3,154.3 99.7,169.7 104,176 C108.3,182.3 119,186 122,188" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="9" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M204,150 C203,154.3 201.7,169.7 198,176 C194.3,182.3 184.7,186 182,188" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="9" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M114.5,188 a7.5,7.5 0 1,0 15,0 a7.5,7.5 0 1,0 -15,0 Z" android:fillColor="#121212" />
    <path android:pathData="M174.5,188 a7.5,7.5 0 1,0 15,0 a7.5,7.5 0 1,0 -15,0 Z" android:fillColor="#121212" />
</vector>
```

### `app/src/main/res/drawable/blek_alarm_hijau.xml`
```xml
<?xml version="1.0" encoding="utf-8"?>
<!-- Blek (alarm, badan hijau) - maskot Sinau, flat -->
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="120dp" android:height="120dp"
    android:viewportWidth="300" android:viewportHeight="300">
    <path android:pathData="M106,270 a44,5.5 0 1,0 88,0 a44,5.5 0 1,0 -88,0 Z" android:fillColor="#121212" android:fillAlpha="0.08" />
    <path android:pathData="M134,190 C133.3,196.7 131.3,218 130,230 C128.7,242 126.7,256.7 126,262" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="9" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M166,190 C166.7,196.7 168.7,218 170,230 C171.3,242 173.3,256.7 174,262" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="9" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M129,267 C129,257 111,257 106,267 Z" android:fillColor="#121212" />
    <path android:pathData="M171,267 C171,257 189,257 194,267 Z" android:fillColor="#121212" />
    <path android:pathData="M210.8,130 C209.8,132.7 208.8,135.1 207.9,137.6 C207,140.1 206.2,142.4 205.5,144.9 C204.8,147.3 204.2,149.7 203.6,152.2 C203.1,154.7 202.6,157.4 202,160 C201.3,162.7 200.8,165.6 199.8,168.2 C198.7,170.8 197.5,173.6 195.8,175.8 C194,178 191.8,179.9 189.4,181.3 C187,182.7 184.1,183.6 181.3,184.3 C178.6,184.9 175.7,185.1 172.9,185.4 C170.2,185.6 167.5,185.7 165,185.8 C162.4,185.9 159.9,186.1 157.4,186.1 C154.9,186.2 152.5,186 150,186.2 C147.5,186.4 145.5,185.3 142.5,187.2 C139.4,189.1 135.8,194.7 131.9,197.7 C127.9,200.8 121.2,207.3 118.7,205.6 C116.1,204 117.3,192.6 116.7,187.7 C116.1,182.7 116.1,178.6 114.8,175.8 C113.5,173.1 111,172.6 108.9,171.1 C106.8,169.6 104.5,168.3 102.2,166.7 C99.9,165.1 97.4,163.6 95.1,161.7 C92.9,159.8 90.4,157.8 88.5,155.5 C86.6,153.1 84.8,150.5 83.7,147.8 C82.6,145 81.9,141.9 81.8,139 C81.8,136 82.4,132.9 83.2,130 C84.1,127.1 85.6,124.3 86.9,121.7 C88.3,119.1 90,116.7 91.4,114.3 C92.9,111.9 94.4,109.8 95.7,107.5 C97,105.2 98.2,103.1 99.2,100.7 C100.3,98.3 101.1,95.8 101.9,93.1 C102.7,90.3 103.2,87.3 104.2,84.2 C105.1,81.1 105.9,77.5 107.4,74.5 C108.9,71.5 110.8,68.4 113.2,66.3 C115.6,64.3 118.8,62.8 121.9,62.2 C125,61.6 128.7,62.1 132,62.7 C135.3,63.4 138.6,65 141.6,66.1 C144.6,67.3 147.3,68.8 150,69.9 C152.7,71 155.1,71.9 157.5,72.7 C160,73.5 162.3,74.1 164.9,74.4 C167.4,74.8 169.9,75 172.8,75 C175.6,75 178.7,74.6 182,74.6 C185.3,74.5 189,74.2 192.4,74.8 C195.7,75.3 199.3,76.3 202.1,77.9 C204.9,79.5 207.4,81.9 209.4,84.4 C211.4,87 212.9,90 214.1,93 C215.3,96 216.1,99.3 216.4,102.5 C216.8,105.7 216.6,109.1 216.2,112.3 C215.8,115.4 214.8,118.6 213.9,121.6 C213,124.5 211.8,127.3 210.8,130 Z" android:fillColor="#8EE3AC" />
    <path android:pathData="M223.3,73.1 a6.5,6.5 0 1,0 13,0 a6.5,6.5 0 1,0 -13,0 Z" android:fillColor="#8EE3AC" />
    <path android:pathData="M248.7,84.3 a3.6,3.6 0 1,0 7.2,0 a3.6,3.6 0 1,0 -7.2,0 Z" android:fillColor="#8EE3AC" />
    <path android:pathData="M73.7,204 a3.2,3.2 0 1,0 6.4,0 a3.2,3.2 0 1,0 -6.4,0 Z" android:fillColor="#8EE3AC" />
    <path android:pathData="M112.5,104 L123.5,104" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="3.6" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M127.5,104 L138.5,104" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="3.6" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M121,119 L131,118" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="3.6" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M123.2,150.4 a10.2,10.2 0 1,0 20.4,0 a10.2,10.2 0 1,0 -20.4,0 Z" android:fillColor="#121212" />
    <path android:pathData="M160.4,150.4 a10.2,10.2 0 1,0 20.4,0 a10.2,10.2 0 1,0 -20.4,0 Z" android:fillColor="#121212" />
    <path android:pathData="M137,205 L130.4,213.4" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="6" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M167,205 L173.6,213.4" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="6" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M122,178 a30,30 0 1,0 60,0 a30,30 0 1,0 -60,0 Z" android:fillColor="#FF9ECB" />
    <path android:pathData="M131,178 a21,21 0 1,0 42,0 a21,21 0 1,0 -42,0 Z" android:fillColor="#FFFFFF" />
    <path android:pathData="M152,178 L152,164.5" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="4" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M152,178 L162.2,181.6" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="4" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M149.4,178 a2.6,2.6 0 1,0 5.2,0 a2.6,2.6 0 1,0 -5.2,0 Z" android:fillColor="#121212" />
    <path android:pathData="M108.5,139 L96.5,129.4" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="4" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M195.5,139 L207.5,129.4" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="4" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M104,161.5 L89,161.5" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="4" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M200,161.5 L215,161.5" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="4" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M96,150 C97.3,154.3 99.7,169.7 104,176 C108.3,182.3 119,186 122,188" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="9" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M204,150 C203,154.3 201.7,169.7 198,176 C194.3,182.3 184.7,186 182,188" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="9" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M114.5,188 a7.5,7.5 0 1,0 15,0 a7.5,7.5 0 1,0 -15,0 Z" android:fillColor="#121212" />
    <path android:pathData="M174.5,188 a7.5,7.5 0 1,0 15,0 a7.5,7.5 0 1,0 -15,0 Z" android:fillColor="#121212" />
</vector>
```

### `app/src/main/res/drawable/blek_alarm_pink.xml`
```xml
<?xml version="1.0" encoding="utf-8"?>
<!-- Blek (alarm, badan pink) - maskot Sinau, flat -->
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="120dp" android:height="120dp"
    android:viewportWidth="300" android:viewportHeight="300">
    <path android:pathData="M106,270 a44,5.5 0 1,0 88,0 a44,5.5 0 1,0 -88,0 Z" android:fillColor="#121212" android:fillAlpha="0.08" />
    <path android:pathData="M134,190 C133.3,196.7 131.3,218 130,230 C128.7,242 126.7,256.7 126,262" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="9" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M166,190 C166.7,196.7 168.7,218 170,230 C171.3,242 173.3,256.7 174,262" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="9" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M129,267 C129,257 111,257 106,267 Z" android:fillColor="#121212" />
    <path android:pathData="M171,267 C171,257 189,257 194,267 Z" android:fillColor="#121212" />
    <path android:pathData="M210.8,130 C209.8,132.7 208.8,135.1 207.9,137.6 C207,140.1 206.2,142.4 205.5,144.9 C204.8,147.3 204.2,149.7 203.6,152.2 C203.1,154.7 202.6,157.4 202,160 C201.3,162.7 200.8,165.6 199.8,168.2 C198.7,170.8 197.5,173.6 195.8,175.8 C194,178 191.8,179.9 189.4,181.3 C187,182.7 184.1,183.6 181.3,184.3 C178.6,184.9 175.7,185.1 172.9,185.4 C170.2,185.6 167.5,185.7 165,185.8 C162.4,185.9 159.9,186.1 157.4,186.1 C154.9,186.2 152.5,186 150,186.2 C147.5,186.4 145.5,185.3 142.5,187.2 C139.4,189.1 135.8,194.7 131.9,197.7 C127.9,200.8 121.2,207.3 118.7,205.6 C116.1,204 117.3,192.6 116.7,187.7 C116.1,182.7 116.1,178.6 114.8,175.8 C113.5,173.1 111,172.6 108.9,171.1 C106.8,169.6 104.5,168.3 102.2,166.7 C99.9,165.1 97.4,163.6 95.1,161.7 C92.9,159.8 90.4,157.8 88.5,155.5 C86.6,153.1 84.8,150.5 83.7,147.8 C82.6,145 81.9,141.9 81.8,139 C81.8,136 82.4,132.9 83.2,130 C84.1,127.1 85.6,124.3 86.9,121.7 C88.3,119.1 90,116.7 91.4,114.3 C92.9,111.9 94.4,109.8 95.7,107.5 C97,105.2 98.2,103.1 99.2,100.7 C100.3,98.3 101.1,95.8 101.9,93.1 C102.7,90.3 103.2,87.3 104.2,84.2 C105.1,81.1 105.9,77.5 107.4,74.5 C108.9,71.5 110.8,68.4 113.2,66.3 C115.6,64.3 118.8,62.8 121.9,62.2 C125,61.6 128.7,62.1 132,62.7 C135.3,63.4 138.6,65 141.6,66.1 C144.6,67.3 147.3,68.8 150,69.9 C152.7,71 155.1,71.9 157.5,72.7 C160,73.5 162.3,74.1 164.9,74.4 C167.4,74.8 169.9,75 172.8,75 C175.6,75 178.7,74.6 182,74.6 C185.3,74.5 189,74.2 192.4,74.8 C195.7,75.3 199.3,76.3 202.1,77.9 C204.9,79.5 207.4,81.9 209.4,84.4 C211.4,87 212.9,90 214.1,93 C215.3,96 216.1,99.3 216.4,102.5 C216.8,105.7 216.6,109.1 216.2,112.3 C215.8,115.4 214.8,118.6 213.9,121.6 C213,124.5 211.8,127.3 210.8,130 Z" android:fillColor="#FF9ECB" />
    <path android:pathData="M223.3,73.1 a6.5,6.5 0 1,0 13,0 a6.5,6.5 0 1,0 -13,0 Z" android:fillColor="#FF9ECB" />
    <path android:pathData="M248.7,84.3 a3.6,3.6 0 1,0 7.2,0 a3.6,3.6 0 1,0 -7.2,0 Z" android:fillColor="#FF9ECB" />
    <path android:pathData="M73.7,204 a3.2,3.2 0 1,0 6.4,0 a3.2,3.2 0 1,0 -6.4,0 Z" android:fillColor="#FF9ECB" />
    <path android:pathData="M112.5,104 L123.5,104" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="3.6" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M127.5,104 L138.5,104" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="3.6" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M121,119 L131,118" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="3.6" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M123.2,150.4 a10.2,10.2 0 1,0 20.4,0 a10.2,10.2 0 1,0 -20.4,0 Z" android:fillColor="#121212" />
    <path android:pathData="M160.4,150.4 a10.2,10.2 0 1,0 20.4,0 a10.2,10.2 0 1,0 -20.4,0 Z" android:fillColor="#121212" />
    <path android:pathData="M137,205 L130.4,213.4" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="6" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M167,205 L173.6,213.4" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="6" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M122,178 a30,30 0 1,0 60,0 a30,30 0 1,0 -60,0 Z" android:fillColor="#FF9ECB" />
    <path android:pathData="M131,178 a21,21 0 1,0 42,0 a21,21 0 1,0 -42,0 Z" android:fillColor="#FFFFFF" />
    <path android:pathData="M152,178 L152,164.5" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="4" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M152,178 L162.2,181.6" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="4" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M149.4,178 a2.6,2.6 0 1,0 5.2,0 a2.6,2.6 0 1,0 -5.2,0 Z" android:fillColor="#121212" />
    <path android:pathData="M108.5,139 L96.5,129.4" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="4" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M195.5,139 L207.5,129.4" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="4" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M104,161.5 L89,161.5" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="4" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M200,161.5 L215,161.5" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="4" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M96,150 C97.3,154.3 99.7,169.7 104,176 C108.3,182.3 119,186 122,188" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="9" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M204,150 C203,154.3 201.7,169.7 198,176 C194.3,182.3 184.7,186 182,188" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="9" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M114.5,188 a7.5,7.5 0 1,0 15,0 a7.5,7.5 0 1,0 -15,0 Z" android:fillColor="#121212" />
    <path android:pathData="M174.5,188 a7.5,7.5 0 1,0 15,0 a7.5,7.5 0 1,0 -15,0 Z" android:fillColor="#121212" />
</vector>
```

### `app/src/main/res/drawable/blek_baca.xml`
```xml
<?xml version="1.0" encoding="utf-8"?>
<!-- Blek (baca) - maskot Sinau, flat -->
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="120dp" android:height="120dp"
    android:viewportWidth="300" android:viewportHeight="300">
    <path android:pathData="M106,270 a44,5.5 0 1,0 88,0 a44,5.5 0 1,0 -88,0 Z" android:fillColor="#121212" android:fillAlpha="0.08" />
    <path android:pathData="M134,186 C133.7,193 133,215.3 132,228 C131,240.7 128.7,256.3 128,262" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="9" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M166,186 C166.3,193 167,215.3 168,228 C169,240.7 171.3,256.3 172,262" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="9" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M131,267 C131,257 113,257 108,267 Z" android:fillColor="#121212" />
    <path android:pathData="M169,267 C169,257 187,257 192,267 Z" android:fillColor="#121212" />
    <path android:pathData="M210.8,130 C209.8,132.7 208.8,135.1 207.9,137.6 C207,140.1 206.2,142.4 205.5,144.9 C204.8,147.3 204.2,149.7 203.6,152.2 C203.1,154.7 202.6,157.4 202,160 C201.3,162.7 200.8,165.6 199.8,168.2 C198.7,170.8 197.5,173.6 195.8,175.8 C194,178 191.8,179.9 189.4,181.3 C187,182.7 184.1,183.6 181.3,184.3 C178.6,184.9 175.7,185.1 172.9,185.4 C170.2,185.6 167.5,185.7 165,185.8 C162.4,185.9 159.9,186.1 157.4,186.1 C154.9,186.2 152.5,186 150,186.2 C147.5,186.4 145.5,185.3 142.5,187.2 C139.4,189.1 135.8,194.7 131.9,197.7 C127.9,200.8 121.2,207.3 118.7,205.6 C116.1,204 117.3,192.6 116.7,187.7 C116.1,182.7 116.1,178.6 114.8,175.8 C113.5,173.1 111,172.6 108.9,171.1 C106.8,169.6 104.5,168.3 102.2,166.7 C99.9,165.1 97.4,163.6 95.1,161.7 C92.9,159.8 90.4,157.8 88.5,155.5 C86.6,153.1 84.8,150.5 83.7,147.8 C82.6,145 81.9,141.9 81.8,139 C81.8,136 82.4,132.9 83.2,130 C84.1,127.1 85.6,124.3 86.9,121.7 C88.3,119.1 90,116.7 91.4,114.3 C92.9,111.9 94.4,109.8 95.7,107.5 C97,105.2 98.2,103.1 99.2,100.7 C100.3,98.3 101.1,95.8 101.9,93.1 C102.7,90.3 103.2,87.3 104.2,84.2 C105.1,81.1 105.9,77.5 107.4,74.5 C108.9,71.5 110.8,68.4 113.2,66.3 C115.6,64.3 118.8,62.8 121.9,62.2 C125,61.6 128.7,62.1 132,62.7 C135.3,63.4 138.6,65 141.6,66.1 C144.6,67.3 147.3,68.8 150,69.9 C152.7,71 155.1,71.9 157.5,72.7 C160,73.5 162.3,74.1 164.9,74.4 C167.4,74.8 169.9,75 172.8,75 C175.6,75 178.7,74.6 182,74.6 C185.3,74.5 189,74.2 192.4,74.8 C195.7,75.3 199.3,76.3 202.1,77.9 C204.9,79.5 207.4,81.9 209.4,84.4 C211.4,87 212.9,90 214.1,93 C215.3,96 216.1,99.3 216.4,102.5 C216.8,105.7 216.6,109.1 216.2,112.3 C215.8,115.4 214.8,118.6 213.9,121.6 C213,124.5 211.8,127.3 210.8,130 Z" android:fillColor="#121212" />
    <path android:pathData="M223.3,73.1 a6.5,6.5 0 1,0 13,0 a6.5,6.5 0 1,0 -13,0 Z" android:fillColor="#121212" />
    <path android:pathData="M248.7,84.3 a3.6,3.6 0 1,0 7.2,0 a3.6,3.6 0 1,0 -7.2,0 Z" android:fillColor="#121212" />
    <path android:pathData="M73.7,204 a3.2,3.2 0 1,0 6.4,0 a3.2,3.2 0 1,0 -6.4,0 Z" android:fillColor="#121212" />
    <path android:pathData="M117.8,115 a4.2,4.2 0 1,0 8.4,0 a4.2,4.2 0 1,0 -8.4,0 Z" android:fillColor="#FFFFFF" />
    <path android:pathData="M132.8,115 a4.2,4.2 0 1,0 8.4,0 a4.2,4.2 0 1,0 -8.4,0 Z" android:fillColor="#FFFFFF" />
    <path android:pathData="M124,128 Q130,135 136,128" android:fillColor="#00000000" android:strokeColor="#FFFFFF" android:strokeWidth="3.6" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M98,158 C99,161 102,171.3 104,176 C106,180.7 109,184.3 110,186" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="9" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M202,158 C201,161 198,171.3 196,176 C194,180.7 191,184.3 190,186" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="9" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M96,178 L204,178 L204,222 Q150,214 96,222 Z" android:fillColor="#8EE3AC" />
    <path android:pathData="M150,214 Q125,204 100,214 L100,174 Q125,164 150,174 Z" android:fillColor="#FFFFFF" />
    <path android:pathData="M150,214 Q175,204 200,214 L200,174 Q175,164 150,174 Z" android:fillColor="#F5F3EF" />
    <path android:pathData="M110,182 L140,180" android:fillColor="#00000000" android:strokeColor="#EBE7E0" android:strokeWidth="3" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M110,190 L140,188" android:fillColor="#00000000" android:strokeColor="#EBE7E0" android:strokeWidth="3" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M110,198 L140,196" android:fillColor="#00000000" android:strokeColor="#EBE7E0" android:strokeWidth="3" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M160,180 L190,182" android:fillColor="#00000000" android:strokeColor="#EBE7E0" android:strokeWidth="3" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M160,188 L190,190" android:fillColor="#00000000" android:strokeColor="#EBE7E0" android:strokeWidth="3" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M160,196 L190,198" android:fillColor="#00000000" android:strokeColor="#EBE7E0" android:strokeWidth="3" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M96.5,190 a7.5,7.5 0 1,0 15,0 a7.5,7.5 0 1,0 -15,0 Z" android:fillColor="#121212" />
    <path android:pathData="M188.5,190 a7.5,7.5 0 1,0 15,0 a7.5,7.5 0 1,0 -15,0 Z" android:fillColor="#121212" />
</vector>
```

### `app/src/main/res/drawable/blek_baca_biru.xml`
```xml
<?xml version="1.0" encoding="utf-8"?>
<!-- Blek (baca, badan biru) - maskot Sinau, flat -->
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="120dp" android:height="120dp"
    android:viewportWidth="300" android:viewportHeight="300">
    <path android:pathData="M106,270 a44,5.5 0 1,0 88,0 a44,5.5 0 1,0 -88,0 Z" android:fillColor="#121212" android:fillAlpha="0.08" />
    <path android:pathData="M134,186 C133.7,193 133,215.3 132,228 C131,240.7 128.7,256.3 128,262" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="9" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M166,186 C166.3,193 167,215.3 168,228 C169,240.7 171.3,256.3 172,262" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="9" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M131,267 C131,257 113,257 108,267 Z" android:fillColor="#121212" />
    <path android:pathData="M169,267 C169,257 187,257 192,267 Z" android:fillColor="#121212" />
    <path android:pathData="M210.8,130 C209.8,132.7 208.8,135.1 207.9,137.6 C207,140.1 206.2,142.4 205.5,144.9 C204.8,147.3 204.2,149.7 203.6,152.2 C203.1,154.7 202.6,157.4 202,160 C201.3,162.7 200.8,165.6 199.8,168.2 C198.7,170.8 197.5,173.6 195.8,175.8 C194,178 191.8,179.9 189.4,181.3 C187,182.7 184.1,183.6 181.3,184.3 C178.6,184.9 175.7,185.1 172.9,185.4 C170.2,185.6 167.5,185.7 165,185.8 C162.4,185.9 159.9,186.1 157.4,186.1 C154.9,186.2 152.5,186 150,186.2 C147.5,186.4 145.5,185.3 142.5,187.2 C139.4,189.1 135.8,194.7 131.9,197.7 C127.9,200.8 121.2,207.3 118.7,205.6 C116.1,204 117.3,192.6 116.7,187.7 C116.1,182.7 116.1,178.6 114.8,175.8 C113.5,173.1 111,172.6 108.9,171.1 C106.8,169.6 104.5,168.3 102.2,166.7 C99.9,165.1 97.4,163.6 95.1,161.7 C92.9,159.8 90.4,157.8 88.5,155.5 C86.6,153.1 84.8,150.5 83.7,147.8 C82.6,145 81.9,141.9 81.8,139 C81.8,136 82.4,132.9 83.2,130 C84.1,127.1 85.6,124.3 86.9,121.7 C88.3,119.1 90,116.7 91.4,114.3 C92.9,111.9 94.4,109.8 95.7,107.5 C97,105.2 98.2,103.1 99.2,100.7 C100.3,98.3 101.1,95.8 101.9,93.1 C102.7,90.3 103.2,87.3 104.2,84.2 C105.1,81.1 105.9,77.5 107.4,74.5 C108.9,71.5 110.8,68.4 113.2,66.3 C115.6,64.3 118.8,62.8 121.9,62.2 C125,61.6 128.7,62.1 132,62.7 C135.3,63.4 138.6,65 141.6,66.1 C144.6,67.3 147.3,68.8 150,69.9 C152.7,71 155.1,71.9 157.5,72.7 C160,73.5 162.3,74.1 164.9,74.4 C167.4,74.8 169.9,75 172.8,75 C175.6,75 178.7,74.6 182,74.6 C185.3,74.5 189,74.2 192.4,74.8 C195.7,75.3 199.3,76.3 202.1,77.9 C204.9,79.5 207.4,81.9 209.4,84.4 C211.4,87 212.9,90 214.1,93 C215.3,96 216.1,99.3 216.4,102.5 C216.8,105.7 216.6,109.1 216.2,112.3 C215.8,115.4 214.8,118.6 213.9,121.6 C213,124.5 211.8,127.3 210.8,130 Z" android:fillColor="#9CCFFF" />
    <path android:pathData="M223.3,73.1 a6.5,6.5 0 1,0 13,0 a6.5,6.5 0 1,0 -13,0 Z" android:fillColor="#9CCFFF" />
    <path android:pathData="M248.7,84.3 a3.6,3.6 0 1,0 7.2,0 a3.6,3.6 0 1,0 -7.2,0 Z" android:fillColor="#9CCFFF" />
    <path android:pathData="M73.7,204 a3.2,3.2 0 1,0 6.4,0 a3.2,3.2 0 1,0 -6.4,0 Z" android:fillColor="#9CCFFF" />
    <path android:pathData="M117.8,115 a4.2,4.2 0 1,0 8.4,0 a4.2,4.2 0 1,0 -8.4,0 Z" android:fillColor="#121212" />
    <path android:pathData="M132.8,115 a4.2,4.2 0 1,0 8.4,0 a4.2,4.2 0 1,0 -8.4,0 Z" android:fillColor="#121212" />
    <path android:pathData="M124,128 Q130,135 136,128" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="3.6" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M98,158 C99,161 102,171.3 104,176 C106,180.7 109,184.3 110,186" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="9" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M202,158 C201,161 198,171.3 196,176 C194,180.7 191,184.3 190,186" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="9" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M96,178 L204,178 L204,222 Q150,214 96,222 Z" android:fillColor="#8EE3AC" />
    <path android:pathData="M150,214 Q125,204 100,214 L100,174 Q125,164 150,174 Z" android:fillColor="#FFFFFF" />
    <path android:pathData="M150,214 Q175,204 200,214 L200,174 Q175,164 150,174 Z" android:fillColor="#F5F3EF" />
    <path android:pathData="M110,182 L140,180" android:fillColor="#00000000" android:strokeColor="#EBE7E0" android:strokeWidth="3" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M110,190 L140,188" android:fillColor="#00000000" android:strokeColor="#EBE7E0" android:strokeWidth="3" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M110,198 L140,196" android:fillColor="#00000000" android:strokeColor="#EBE7E0" android:strokeWidth="3" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M160,180 L190,182" android:fillColor="#00000000" android:strokeColor="#EBE7E0" android:strokeWidth="3" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M160,188 L190,190" android:fillColor="#00000000" android:strokeColor="#EBE7E0" android:strokeWidth="3" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M160,196 L190,198" android:fillColor="#00000000" android:strokeColor="#EBE7E0" android:strokeWidth="3" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M96.5,190 a7.5,7.5 0 1,0 15,0 a7.5,7.5 0 1,0 -15,0 Z" android:fillColor="#121212" />
    <path android:pathData="M188.5,190 a7.5,7.5 0 1,0 15,0 a7.5,7.5 0 1,0 -15,0 Z" android:fillColor="#121212" />
</vector>
```

### `app/src/main/res/drawable/blek_baca_hijau.xml`
```xml
<?xml version="1.0" encoding="utf-8"?>
<!-- Blek (baca, badan hijau) - maskot Sinau, flat -->
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="120dp" android:height="120dp"
    android:viewportWidth="300" android:viewportHeight="300">
    <path android:pathData="M106,270 a44,5.5 0 1,0 88,0 a44,5.5 0 1,0 -88,0 Z" android:fillColor="#121212" android:fillAlpha="0.08" />
    <path android:pathData="M134,186 C133.7,193 133,215.3 132,228 C131,240.7 128.7,256.3 128,262" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="9" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M166,186 C166.3,193 167,215.3 168,228 C169,240.7 171.3,256.3 172,262" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="9" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M131,267 C131,257 113,257 108,267 Z" android:fillColor="#121212" />
    <path android:pathData="M169,267 C169,257 187,257 192,267 Z" android:fillColor="#121212" />
    <path android:pathData="M210.8,130 C209.8,132.7 208.8,135.1 207.9,137.6 C207,140.1 206.2,142.4 205.5,144.9 C204.8,147.3 204.2,149.7 203.6,152.2 C203.1,154.7 202.6,157.4 202,160 C201.3,162.7 200.8,165.6 199.8,168.2 C198.7,170.8 197.5,173.6 195.8,175.8 C194,178 191.8,179.9 189.4,181.3 C187,182.7 184.1,183.6 181.3,184.3 C178.6,184.9 175.7,185.1 172.9,185.4 C170.2,185.6 167.5,185.7 165,185.8 C162.4,185.9 159.9,186.1 157.4,186.1 C154.9,186.2 152.5,186 150,186.2 C147.5,186.4 145.5,185.3 142.5,187.2 C139.4,189.1 135.8,194.7 131.9,197.7 C127.9,200.8 121.2,207.3 118.7,205.6 C116.1,204 117.3,192.6 116.7,187.7 C116.1,182.7 116.1,178.6 114.8,175.8 C113.5,173.1 111,172.6 108.9,171.1 C106.8,169.6 104.5,168.3 102.2,166.7 C99.9,165.1 97.4,163.6 95.1,161.7 C92.9,159.8 90.4,157.8 88.5,155.5 C86.6,153.1 84.8,150.5 83.7,147.8 C82.6,145 81.9,141.9 81.8,139 C81.8,136 82.4,132.9 83.2,130 C84.1,127.1 85.6,124.3 86.9,121.7 C88.3,119.1 90,116.7 91.4,114.3 C92.9,111.9 94.4,109.8 95.7,107.5 C97,105.2 98.2,103.1 99.2,100.7 C100.3,98.3 101.1,95.8 101.9,93.1 C102.7,90.3 103.2,87.3 104.2,84.2 C105.1,81.1 105.9,77.5 107.4,74.5 C108.9,71.5 110.8,68.4 113.2,66.3 C115.6,64.3 118.8,62.8 121.9,62.2 C125,61.6 128.7,62.1 132,62.7 C135.3,63.4 138.6,65 141.6,66.1 C144.6,67.3 147.3,68.8 150,69.9 C152.7,71 155.1,71.9 157.5,72.7 C160,73.5 162.3,74.1 164.9,74.4 C167.4,74.8 169.9,75 172.8,75 C175.6,75 178.7,74.6 182,74.6 C185.3,74.5 189,74.2 192.4,74.8 C195.7,75.3 199.3,76.3 202.1,77.9 C204.9,79.5 207.4,81.9 209.4,84.4 C211.4,87 212.9,90 214.1,93 C215.3,96 216.1,99.3 216.4,102.5 C216.8,105.7 216.6,109.1 216.2,112.3 C215.8,115.4 214.8,118.6 213.9,121.6 C213,124.5 211.8,127.3 210.8,130 Z" android:fillColor="#8EE3AC" />
    <path android:pathData="M223.3,73.1 a6.5,6.5 0 1,0 13,0 a6.5,6.5 0 1,0 -13,0 Z" android:fillColor="#8EE3AC" />
    <path android:pathData="M248.7,84.3 a3.6,3.6 0 1,0 7.2,0 a3.6,3.6 0 1,0 -7.2,0 Z" android:fillColor="#8EE3AC" />
    <path android:pathData="M73.7,204 a3.2,3.2 0 1,0 6.4,0 a3.2,3.2 0 1,0 -6.4,0 Z" android:fillColor="#8EE3AC" />
    <path android:pathData="M117.8,115 a4.2,4.2 0 1,0 8.4,0 a4.2,4.2 0 1,0 -8.4,0 Z" android:fillColor="#121212" />
    <path android:pathData="M132.8,115 a4.2,4.2 0 1,0 8.4,0 a4.2,4.2 0 1,0 -8.4,0 Z" android:fillColor="#121212" />
    <path android:pathData="M124,128 Q130,135 136,128" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="3.6" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M98,158 C99,161 102,171.3 104,176 C106,180.7 109,184.3 110,186" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="9" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M202,158 C201,161 198,171.3 196,176 C194,180.7 191,184.3 190,186" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="9" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M96,178 L204,178 L204,222 Q150,214 96,222 Z" android:fillColor="#8EE3AC" />
    <path android:pathData="M150,214 Q125,204 100,214 L100,174 Q125,164 150,174 Z" android:fillColor="#FFFFFF" />
    <path android:pathData="M150,214 Q175,204 200,214 L200,174 Q175,164 150,174 Z" android:fillColor="#F5F3EF" />
    <path android:pathData="M110,182 L140,180" android:fillColor="#00000000" android:strokeColor="#EBE7E0" android:strokeWidth="3" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M110,190 L140,188" android:fillColor="#00000000" android:strokeColor="#EBE7E0" android:strokeWidth="3" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M110,198 L140,196" android:fillColor="#00000000" android:strokeColor="#EBE7E0" android:strokeWidth="3" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M160,180 L190,182" android:fillColor="#00000000" android:strokeColor="#EBE7E0" android:strokeWidth="3" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M160,188 L190,190" android:fillColor="#00000000" android:strokeColor="#EBE7E0" android:strokeWidth="3" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M160,196 L190,198" android:fillColor="#00000000" android:strokeColor="#EBE7E0" android:strokeWidth="3" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M96.5,190 a7.5,7.5 0 1,0 15,0 a7.5,7.5 0 1,0 -15,0 Z" android:fillColor="#121212" />
    <path android:pathData="M188.5,190 a7.5,7.5 0 1,0 15,0 a7.5,7.5 0 1,0 -15,0 Z" android:fillColor="#121212" />
</vector>
```

### `app/src/main/res/drawable/blek_baca_pink.xml`
```xml
<?xml version="1.0" encoding="utf-8"?>
<!-- Blek (baca, badan pink) - maskot Sinau, flat -->
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="120dp" android:height="120dp"
    android:viewportWidth="300" android:viewportHeight="300">
    <path android:pathData="M106,270 a44,5.5 0 1,0 88,0 a44,5.5 0 1,0 -88,0 Z" android:fillColor="#121212" android:fillAlpha="0.08" />
    <path android:pathData="M134,186 C133.7,193 133,215.3 132,228 C131,240.7 128.7,256.3 128,262" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="9" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M166,186 C166.3,193 167,215.3 168,228 C169,240.7 171.3,256.3 172,262" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="9" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M131,267 C131,257 113,257 108,267 Z" android:fillColor="#121212" />
    <path android:pathData="M169,267 C169,257 187,257 192,267 Z" android:fillColor="#121212" />
    <path android:pathData="M210.8,130 C209.8,132.7 208.8,135.1 207.9,137.6 C207,140.1 206.2,142.4 205.5,144.9 C204.8,147.3 204.2,149.7 203.6,152.2 C203.1,154.7 202.6,157.4 202,160 C201.3,162.7 200.8,165.6 199.8,168.2 C198.7,170.8 197.5,173.6 195.8,175.8 C194,178 191.8,179.9 189.4,181.3 C187,182.7 184.1,183.6 181.3,184.3 C178.6,184.9 175.7,185.1 172.9,185.4 C170.2,185.6 167.5,185.7 165,185.8 C162.4,185.9 159.9,186.1 157.4,186.1 C154.9,186.2 152.5,186 150,186.2 C147.5,186.4 145.5,185.3 142.5,187.2 C139.4,189.1 135.8,194.7 131.9,197.7 C127.9,200.8 121.2,207.3 118.7,205.6 C116.1,204 117.3,192.6 116.7,187.7 C116.1,182.7 116.1,178.6 114.8,175.8 C113.5,173.1 111,172.6 108.9,171.1 C106.8,169.6 104.5,168.3 102.2,166.7 C99.9,165.1 97.4,163.6 95.1,161.7 C92.9,159.8 90.4,157.8 88.5,155.5 C86.6,153.1 84.8,150.5 83.7,147.8 C82.6,145 81.9,141.9 81.8,139 C81.8,136 82.4,132.9 83.2,130 C84.1,127.1 85.6,124.3 86.9,121.7 C88.3,119.1 90,116.7 91.4,114.3 C92.9,111.9 94.4,109.8 95.7,107.5 C97,105.2 98.2,103.1 99.2,100.7 C100.3,98.3 101.1,95.8 101.9,93.1 C102.7,90.3 103.2,87.3 104.2,84.2 C105.1,81.1 105.9,77.5 107.4,74.5 C108.9,71.5 110.8,68.4 113.2,66.3 C115.6,64.3 118.8,62.8 121.9,62.2 C125,61.6 128.7,62.1 132,62.7 C135.3,63.4 138.6,65 141.6,66.1 C144.6,67.3 147.3,68.8 150,69.9 C152.7,71 155.1,71.9 157.5,72.7 C160,73.5 162.3,74.1 164.9,74.4 C167.4,74.8 169.9,75 172.8,75 C175.6,75 178.7,74.6 182,74.6 C185.3,74.5 189,74.2 192.4,74.8 C195.7,75.3 199.3,76.3 202.1,77.9 C204.9,79.5 207.4,81.9 209.4,84.4 C211.4,87 212.9,90 214.1,93 C215.3,96 216.1,99.3 216.4,102.5 C216.8,105.7 216.6,109.1 216.2,112.3 C215.8,115.4 214.8,118.6 213.9,121.6 C213,124.5 211.8,127.3 210.8,130 Z" android:fillColor="#FF9ECB" />
    <path android:pathData="M223.3,73.1 a6.5,6.5 0 1,0 13,0 a6.5,6.5 0 1,0 -13,0 Z" android:fillColor="#FF9ECB" />
    <path android:pathData="M248.7,84.3 a3.6,3.6 0 1,0 7.2,0 a3.6,3.6 0 1,0 -7.2,0 Z" android:fillColor="#FF9ECB" />
    <path android:pathData="M73.7,204 a3.2,3.2 0 1,0 6.4,0 a3.2,3.2 0 1,0 -6.4,0 Z" android:fillColor="#FF9ECB" />
    <path android:pathData="M117.8,115 a4.2,4.2 0 1,0 8.4,0 a4.2,4.2 0 1,0 -8.4,0 Z" android:fillColor="#121212" />
    <path android:pathData="M132.8,115 a4.2,4.2 0 1,0 8.4,0 a4.2,4.2 0 1,0 -8.4,0 Z" android:fillColor="#121212" />
    <path android:pathData="M124,128 Q130,135 136,128" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="3.6" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M98,158 C99,161 102,171.3 104,176 C106,180.7 109,184.3 110,186" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="9" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M202,158 C201,161 198,171.3 196,176 C194,180.7 191,184.3 190,186" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="9" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M96,178 L204,178 L204,222 Q150,214 96,222 Z" android:fillColor="#8EE3AC" />
    <path android:pathData="M150,214 Q125,204 100,214 L100,174 Q125,164 150,174 Z" android:fillColor="#FFFFFF" />
    <path android:pathData="M150,214 Q175,204 200,214 L200,174 Q175,164 150,174 Z" android:fillColor="#F5F3EF" />
    <path android:pathData="M110,182 L140,180" android:fillColor="#00000000" android:strokeColor="#EBE7E0" android:strokeWidth="3" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M110,190 L140,188" android:fillColor="#00000000" android:strokeColor="#EBE7E0" android:strokeWidth="3" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M110,198 L140,196" android:fillColor="#00000000" android:strokeColor="#EBE7E0" android:strokeWidth="3" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M160,180 L190,182" android:fillColor="#00000000" android:strokeColor="#EBE7E0" android:strokeWidth="3" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M160,188 L190,190" android:fillColor="#00000000" android:strokeColor="#EBE7E0" android:strokeWidth="3" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M160,196 L190,198" android:fillColor="#00000000" android:strokeColor="#EBE7E0" android:strokeWidth="3" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M96.5,190 a7.5,7.5 0 1,0 15,0 a7.5,7.5 0 1,0 -15,0 Z" android:fillColor="#121212" />
    <path android:pathData="M188.5,190 a7.5,7.5 0 1,0 15,0 a7.5,7.5 0 1,0 -15,0 Z" android:fillColor="#121212" />
</vector>
```

### `app/src/main/res/drawable/blek_hadir.xml`
```xml
<?xml version="1.0" encoding="utf-8"?>
<!-- Blek (hadir) - maskot Sinau, flat -->
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="120dp" android:height="120dp"
    android:viewportWidth="300" android:viewportHeight="300">
    <path android:pathData="M106,270 a44,5.5 0 1,0 88,0 a44,5.5 0 1,0 -88,0 Z" android:fillColor="#121212" android:fillAlpha="0.08" />
    <path android:pathData="M136,186 C135.7,193.3 135,217.3 134,230 C133,242.7 130.7,256.7 130,262" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="9" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M164,186 C164.3,193.3 165,217.3 166,230 C167,242.7 169.3,256.7 170,262" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="9" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M133,267 C133,257 115,257 110,267 Z" android:fillColor="#121212" />
    <path android:pathData="M167,267 C167,257 185,257 190,267 Z" android:fillColor="#121212" />
    <path android:pathData="M94,154 C90.3,156.3 72.7,163 72,168 C71.3,173 87,181.3 90,184" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="9" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M204,118 C206.3,111 214.3,89.3 218,76 C221.7,62.7 224.7,44.3 226,38" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="9" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M210.8,136 C209.8,138.7 208.8,141.1 207.9,143.6 C207,146.1 206.2,148.4 205.5,150.9 C204.8,153.3 204.2,155.7 203.6,158.2 C203.1,160.7 202.6,163.4 202,166 C201.3,168.7 200.8,171.6 199.8,174.2 C198.7,176.8 197.5,179.6 195.8,181.8 C194,184 191.8,185.9 189.4,187.3 C187,188.7 184.1,189.6 181.3,190.3 C178.6,190.9 175.7,191.1 172.9,191.4 C170.2,191.6 167.5,191.7 165,191.8 C162.4,191.9 159.9,192.1 157.4,192.1 C154.9,192.2 152.5,192 150,192.2 C147.5,192.4 145.5,191.3 142.5,193.2 C139.4,195.1 135.8,200.7 131.9,203.7 C127.9,206.8 121.2,213.3 118.7,211.6 C116.1,210 117.3,198.6 116.7,193.7 C116.1,188.7 116.1,184.6 114.8,181.8 C113.5,179.1 111,178.6 108.9,177.1 C106.8,175.6 104.5,174.3 102.2,172.7 C99.9,171.1 97.4,169.6 95.1,167.7 C92.9,165.8 90.4,163.8 88.5,161.5 C86.6,159.1 84.8,156.5 83.7,153.8 C82.6,151 81.9,147.9 81.8,145 C81.8,142 82.4,138.9 83.2,136 C84.1,133.1 85.6,130.3 86.9,127.7 C88.3,125.1 90,122.7 91.4,120.3 C92.9,117.9 94.4,115.8 95.7,113.5 C97,111.2 98.2,109.1 99.2,106.7 C100.3,104.3 101.1,101.8 101.9,99.1 C102.7,96.3 103.2,93.3 104.2,90.2 C105.1,87.1 105.9,83.5 107.4,80.5 C108.9,77.5 110.8,74.4 113.2,72.3 C115.6,70.3 118.8,68.8 121.9,68.2 C125,67.6 128.7,68.1 132,68.7 C135.3,69.4 138.6,71 141.6,72.1 C144.6,73.3 147.3,74.8 150,75.9 C152.7,77 155.1,77.9 157.5,78.7 C160,79.5 162.3,80.1 164.9,80.4 C167.4,80.8 169.9,81 172.8,81 C175.6,81 178.7,80.6 182,80.6 C185.3,80.5 189,80.2 192.4,80.8 C195.7,81.3 199.3,82.3 202.1,83.9 C204.9,85.5 207.4,87.9 209.4,90.4 C211.4,93 212.9,96 214.1,99 C215.3,102 216.1,105.3 216.4,108.5 C216.8,111.7 216.6,115.1 216.2,118.3 C215.8,121.4 214.8,124.6 213.9,127.6 C213,130.5 211.8,133.3 210.8,136 Z" android:fillColor="#121212" />
    <path android:pathData="M223.3,79.1 a6.5,6.5 0 1,0 13,0 a6.5,6.5 0 1,0 -13,0 Z" android:fillColor="#121212" />
    <path android:pathData="M248.7,90.3 a3.6,3.6 0 1,0 7.2,0 a3.6,3.6 0 1,0 -7.2,0 Z" android:fillColor="#121212" />
    <path android:pathData="M73.7,210 a3.2,3.2 0 1,0 6.4,0 a3.2,3.2 0 1,0 -6.4,0 Z" android:fillColor="#121212" />
    <path android:pathData="M117,114 Q122,107 127,114" android:fillColor="#00000000" android:strokeColor="#FFFFFF" android:strokeWidth="3.6" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M132,114 Q137,107 142,114" android:fillColor="#00000000" android:strokeColor="#FFFFFF" android:strokeWidth="3.6" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M122,126 Q130,142 138,126 Z" android:fillColor="#FF9ECB" />
    <path android:pathData="M84.5,186 a7.5,7.5 0 1,0 15,0 a7.5,7.5 0 1,0 -15,0 Z" android:fillColor="#121212" />
    <path android:pathData="M218.5,34 a7.5,7.5 0 1,0 15,0 a7.5,7.5 0 1,0 -15,0 Z" android:fillColor="#121212" />
    <path android:pathData="M61,31 L83,31 A21,21 0 0,1 104,52 L104,52 A21,21 0 0,1 83,73 L61,73 A21,21 0 0,1 40,52 L40,52 A21,21 0 0,1 61,31 Z" android:fillColor="#8EE3AC" />
    <path android:pathData="M77.1,71 L92.5,85 L91.2,71 Z" android:fillColor="#8EE3AC" />
    <path android:pathData="M62,52 L69,59 L83,44" android:fillColor="#00000000" android:strokeColor="#0E5A2E" android:strokeWidth="5" android:strokeLineCap="round" android:strokeLineJoin="round" />
</vector>
```

### `app/src/main/res/drawable/blek_hadir_biru.xml`
```xml
<?xml version="1.0" encoding="utf-8"?>
<!-- Blek (hadir, badan biru) - maskot Sinau, flat -->
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="120dp" android:height="120dp"
    android:viewportWidth="300" android:viewportHeight="300">
    <path android:pathData="M106,270 a44,5.5 0 1,0 88,0 a44,5.5 0 1,0 -88,0 Z" android:fillColor="#121212" android:fillAlpha="0.08" />
    <path android:pathData="M136,186 C135.7,193.3 135,217.3 134,230 C133,242.7 130.7,256.7 130,262" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="9" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M164,186 C164.3,193.3 165,217.3 166,230 C167,242.7 169.3,256.7 170,262" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="9" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M133,267 C133,257 115,257 110,267 Z" android:fillColor="#121212" />
    <path android:pathData="M167,267 C167,257 185,257 190,267 Z" android:fillColor="#121212" />
    <path android:pathData="M94,154 C90.3,156.3 72.7,163 72,168 C71.3,173 87,181.3 90,184" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="9" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M204,118 C206.3,111 214.3,89.3 218,76 C221.7,62.7 224.7,44.3 226,38" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="9" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M210.8,136 C209.8,138.7 208.8,141.1 207.9,143.6 C207,146.1 206.2,148.4 205.5,150.9 C204.8,153.3 204.2,155.7 203.6,158.2 C203.1,160.7 202.6,163.4 202,166 C201.3,168.7 200.8,171.6 199.8,174.2 C198.7,176.8 197.5,179.6 195.8,181.8 C194,184 191.8,185.9 189.4,187.3 C187,188.7 184.1,189.6 181.3,190.3 C178.6,190.9 175.7,191.1 172.9,191.4 C170.2,191.6 167.5,191.7 165,191.8 C162.4,191.9 159.9,192.1 157.4,192.1 C154.9,192.2 152.5,192 150,192.2 C147.5,192.4 145.5,191.3 142.5,193.2 C139.4,195.1 135.8,200.7 131.9,203.7 C127.9,206.8 121.2,213.3 118.7,211.6 C116.1,210 117.3,198.6 116.7,193.7 C116.1,188.7 116.1,184.6 114.8,181.8 C113.5,179.1 111,178.6 108.9,177.1 C106.8,175.6 104.5,174.3 102.2,172.7 C99.9,171.1 97.4,169.6 95.1,167.7 C92.9,165.8 90.4,163.8 88.5,161.5 C86.6,159.1 84.8,156.5 83.7,153.8 C82.6,151 81.9,147.9 81.8,145 C81.8,142 82.4,138.9 83.2,136 C84.1,133.1 85.6,130.3 86.9,127.7 C88.3,125.1 90,122.7 91.4,120.3 C92.9,117.9 94.4,115.8 95.7,113.5 C97,111.2 98.2,109.1 99.2,106.7 C100.3,104.3 101.1,101.8 101.9,99.1 C102.7,96.3 103.2,93.3 104.2,90.2 C105.1,87.1 105.9,83.5 107.4,80.5 C108.9,77.5 110.8,74.4 113.2,72.3 C115.6,70.3 118.8,68.8 121.9,68.2 C125,67.6 128.7,68.1 132,68.7 C135.3,69.4 138.6,71 141.6,72.1 C144.6,73.3 147.3,74.8 150,75.9 C152.7,77 155.1,77.9 157.5,78.7 C160,79.5 162.3,80.1 164.9,80.4 C167.4,80.8 169.9,81 172.8,81 C175.6,81 178.7,80.6 182,80.6 C185.3,80.5 189,80.2 192.4,80.8 C195.7,81.3 199.3,82.3 202.1,83.9 C204.9,85.5 207.4,87.9 209.4,90.4 C211.4,93 212.9,96 214.1,99 C215.3,102 216.1,105.3 216.4,108.5 C216.8,111.7 216.6,115.1 216.2,118.3 C215.8,121.4 214.8,124.6 213.9,127.6 C213,130.5 211.8,133.3 210.8,136 Z" android:fillColor="#9CCFFF" />
    <path android:pathData="M223.3,79.1 a6.5,6.5 0 1,0 13,0 a6.5,6.5 0 1,0 -13,0 Z" android:fillColor="#9CCFFF" />
    <path android:pathData="M248.7,90.3 a3.6,3.6 0 1,0 7.2,0 a3.6,3.6 0 1,0 -7.2,0 Z" android:fillColor="#9CCFFF" />
    <path android:pathData="M73.7,210 a3.2,3.2 0 1,0 6.4,0 a3.2,3.2 0 1,0 -6.4,0 Z" android:fillColor="#9CCFFF" />
    <path android:pathData="M117,114 Q122,107 127,114" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="3.6" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M132,114 Q137,107 142,114" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="3.6" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M122,126 Q130,142 138,126 Z" android:fillColor="#121212" />
    <path android:pathData="M84.5,186 a7.5,7.5 0 1,0 15,0 a7.5,7.5 0 1,0 -15,0 Z" android:fillColor="#121212" />
    <path android:pathData="M218.5,34 a7.5,7.5 0 1,0 15,0 a7.5,7.5 0 1,0 -15,0 Z" android:fillColor="#121212" />
    <path android:pathData="M61,31 L83,31 A21,21 0 0,1 104,52 L104,52 A21,21 0 0,1 83,73 L61,73 A21,21 0 0,1 40,52 L40,52 A21,21 0 0,1 61,31 Z" android:fillColor="#8EE3AC" />
    <path android:pathData="M77.1,71 L92.5,85 L91.2,71 Z" android:fillColor="#8EE3AC" />
    <path android:pathData="M62,52 L69,59 L83,44" android:fillColor="#00000000" android:strokeColor="#0E5A2E" android:strokeWidth="5" android:strokeLineCap="round" android:strokeLineJoin="round" />
</vector>
```

### `app/src/main/res/drawable/blek_hadir_hijau.xml`
```xml
<?xml version="1.0" encoding="utf-8"?>
<!-- Blek (hadir, badan hijau) - maskot Sinau, flat -->
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="120dp" android:height="120dp"
    android:viewportWidth="300" android:viewportHeight="300">
    <path android:pathData="M106,270 a44,5.5 0 1,0 88,0 a44,5.5 0 1,0 -88,0 Z" android:fillColor="#121212" android:fillAlpha="0.08" />
    <path android:pathData="M136,186 C135.7,193.3 135,217.3 134,230 C133,242.7 130.7,256.7 130,262" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="9" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M164,186 C164.3,193.3 165,217.3 166,230 C167,242.7 169.3,256.7 170,262" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="9" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M133,267 C133,257 115,257 110,267 Z" android:fillColor="#121212" />
    <path android:pathData="M167,267 C167,257 185,257 190,267 Z" android:fillColor="#121212" />
    <path android:pathData="M94,154 C90.3,156.3 72.7,163 72,168 C71.3,173 87,181.3 90,184" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="9" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M204,118 C206.3,111 214.3,89.3 218,76 C221.7,62.7 224.7,44.3 226,38" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="9" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M210.8,136 C209.8,138.7 208.8,141.1 207.9,143.6 C207,146.1 206.2,148.4 205.5,150.9 C204.8,153.3 204.2,155.7 203.6,158.2 C203.1,160.7 202.6,163.4 202,166 C201.3,168.7 200.8,171.6 199.8,174.2 C198.7,176.8 197.5,179.6 195.8,181.8 C194,184 191.8,185.9 189.4,187.3 C187,188.7 184.1,189.6 181.3,190.3 C178.6,190.9 175.7,191.1 172.9,191.4 C170.2,191.6 167.5,191.7 165,191.8 C162.4,191.9 159.9,192.1 157.4,192.1 C154.9,192.2 152.5,192 150,192.2 C147.5,192.4 145.5,191.3 142.5,193.2 C139.4,195.1 135.8,200.7 131.9,203.7 C127.9,206.8 121.2,213.3 118.7,211.6 C116.1,210 117.3,198.6 116.7,193.7 C116.1,188.7 116.1,184.6 114.8,181.8 C113.5,179.1 111,178.6 108.9,177.1 C106.8,175.6 104.5,174.3 102.2,172.7 C99.9,171.1 97.4,169.6 95.1,167.7 C92.9,165.8 90.4,163.8 88.5,161.5 C86.6,159.1 84.8,156.5 83.7,153.8 C82.6,151 81.9,147.9 81.8,145 C81.8,142 82.4,138.9 83.2,136 C84.1,133.1 85.6,130.3 86.9,127.7 C88.3,125.1 90,122.7 91.4,120.3 C92.9,117.9 94.4,115.8 95.7,113.5 C97,111.2 98.2,109.1 99.2,106.7 C100.3,104.3 101.1,101.8 101.9,99.1 C102.7,96.3 103.2,93.3 104.2,90.2 C105.1,87.1 105.9,83.5 107.4,80.5 C108.9,77.5 110.8,74.4 113.2,72.3 C115.6,70.3 118.8,68.8 121.9,68.2 C125,67.6 128.7,68.1 132,68.7 C135.3,69.4 138.6,71 141.6,72.1 C144.6,73.3 147.3,74.8 150,75.9 C152.7,77 155.1,77.9 157.5,78.7 C160,79.5 162.3,80.1 164.9,80.4 C167.4,80.8 169.9,81 172.8,81 C175.6,81 178.7,80.6 182,80.6 C185.3,80.5 189,80.2 192.4,80.8 C195.7,81.3 199.3,82.3 202.1,83.9 C204.9,85.5 207.4,87.9 209.4,90.4 C211.4,93 212.9,96 214.1,99 C215.3,102 216.1,105.3 216.4,108.5 C216.8,111.7 216.6,115.1 216.2,118.3 C215.8,121.4 214.8,124.6 213.9,127.6 C213,130.5 211.8,133.3 210.8,136 Z" android:fillColor="#8EE3AC" />
    <path android:pathData="M223.3,79.1 a6.5,6.5 0 1,0 13,0 a6.5,6.5 0 1,0 -13,0 Z" android:fillColor="#8EE3AC" />
    <path android:pathData="M248.7,90.3 a3.6,3.6 0 1,0 7.2,0 a3.6,3.6 0 1,0 -7.2,0 Z" android:fillColor="#8EE3AC" />
    <path android:pathData="M73.7,210 a3.2,3.2 0 1,0 6.4,0 a3.2,3.2 0 1,0 -6.4,0 Z" android:fillColor="#8EE3AC" />
    <path android:pathData="M117,114 Q122,107 127,114" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="3.6" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M132,114 Q137,107 142,114" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="3.6" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M122,126 Q130,142 138,126 Z" android:fillColor="#121212" />
    <path android:pathData="M84.5,186 a7.5,7.5 0 1,0 15,0 a7.5,7.5 0 1,0 -15,0 Z" android:fillColor="#121212" />
    <path android:pathData="M218.5,34 a7.5,7.5 0 1,0 15,0 a7.5,7.5 0 1,0 -15,0 Z" android:fillColor="#121212" />
    <path android:pathData="M61,31 L83,31 A21,21 0 0,1 104,52 L104,52 A21,21 0 0,1 83,73 L61,73 A21,21 0 0,1 40,52 L40,52 A21,21 0 0,1 61,31 Z" android:fillColor="#8EE3AC" />
    <path android:pathData="M77.1,71 L92.5,85 L91.2,71 Z" android:fillColor="#8EE3AC" />
    <path android:pathData="M62,52 L69,59 L83,44" android:fillColor="#00000000" android:strokeColor="#0E5A2E" android:strokeWidth="5" android:strokeLineCap="round" android:strokeLineJoin="round" />
</vector>
```

### `app/src/main/res/drawable/blek_hadir_pink.xml`
```xml
<?xml version="1.0" encoding="utf-8"?>
<!-- Blek (hadir, badan pink) - maskot Sinau, flat -->
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="120dp" android:height="120dp"
    android:viewportWidth="300" android:viewportHeight="300">
    <path android:pathData="M106,270 a44,5.5 0 1,0 88,0 a44,5.5 0 1,0 -88,0 Z" android:fillColor="#121212" android:fillAlpha="0.08" />
    <path android:pathData="M136,186 C135.7,193.3 135,217.3 134,230 C133,242.7 130.7,256.7 130,262" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="9" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M164,186 C164.3,193.3 165,217.3 166,230 C167,242.7 169.3,256.7 170,262" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="9" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M133,267 C133,257 115,257 110,267 Z" android:fillColor="#121212" />
    <path android:pathData="M167,267 C167,257 185,257 190,267 Z" android:fillColor="#121212" />
    <path android:pathData="M94,154 C90.3,156.3 72.7,163 72,168 C71.3,173 87,181.3 90,184" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="9" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M204,118 C206.3,111 214.3,89.3 218,76 C221.7,62.7 224.7,44.3 226,38" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="9" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M210.8,136 C209.8,138.7 208.8,141.1 207.9,143.6 C207,146.1 206.2,148.4 205.5,150.9 C204.8,153.3 204.2,155.7 203.6,158.2 C203.1,160.7 202.6,163.4 202,166 C201.3,168.7 200.8,171.6 199.8,174.2 C198.7,176.8 197.5,179.6 195.8,181.8 C194,184 191.8,185.9 189.4,187.3 C187,188.7 184.1,189.6 181.3,190.3 C178.6,190.9 175.7,191.1 172.9,191.4 C170.2,191.6 167.5,191.7 165,191.8 C162.4,191.9 159.9,192.1 157.4,192.1 C154.9,192.2 152.5,192 150,192.2 C147.5,192.4 145.5,191.3 142.5,193.2 C139.4,195.1 135.8,200.7 131.9,203.7 C127.9,206.8 121.2,213.3 118.7,211.6 C116.1,210 117.3,198.6 116.7,193.7 C116.1,188.7 116.1,184.6 114.8,181.8 C113.5,179.1 111,178.6 108.9,177.1 C106.8,175.6 104.5,174.3 102.2,172.7 C99.9,171.1 97.4,169.6 95.1,167.7 C92.9,165.8 90.4,163.8 88.5,161.5 C86.6,159.1 84.8,156.5 83.7,153.8 C82.6,151 81.9,147.9 81.8,145 C81.8,142 82.4,138.9 83.2,136 C84.1,133.1 85.6,130.3 86.9,127.7 C88.3,125.1 90,122.7 91.4,120.3 C92.9,117.9 94.4,115.8 95.7,113.5 C97,111.2 98.2,109.1 99.2,106.7 C100.3,104.3 101.1,101.8 101.9,99.1 C102.7,96.3 103.2,93.3 104.2,90.2 C105.1,87.1 105.9,83.5 107.4,80.5 C108.9,77.5 110.8,74.4 113.2,72.3 C115.6,70.3 118.8,68.8 121.9,68.2 C125,67.6 128.7,68.1 132,68.7 C135.3,69.4 138.6,71 141.6,72.1 C144.6,73.3 147.3,74.8 150,75.9 C152.7,77 155.1,77.9 157.5,78.7 C160,79.5 162.3,80.1 164.9,80.4 C167.4,80.8 169.9,81 172.8,81 C175.6,81 178.7,80.6 182,80.6 C185.3,80.5 189,80.2 192.4,80.8 C195.7,81.3 199.3,82.3 202.1,83.9 C204.9,85.5 207.4,87.9 209.4,90.4 C211.4,93 212.9,96 214.1,99 C215.3,102 216.1,105.3 216.4,108.5 C216.8,111.7 216.6,115.1 216.2,118.3 C215.8,121.4 214.8,124.6 213.9,127.6 C213,130.5 211.8,133.3 210.8,136 Z" android:fillColor="#FF9ECB" />
    <path android:pathData="M223.3,79.1 a6.5,6.5 0 1,0 13,0 a6.5,6.5 0 1,0 -13,0 Z" android:fillColor="#FF9ECB" />
    <path android:pathData="M248.7,90.3 a3.6,3.6 0 1,0 7.2,0 a3.6,3.6 0 1,0 -7.2,0 Z" android:fillColor="#FF9ECB" />
    <path android:pathData="M73.7,210 a3.2,3.2 0 1,0 6.4,0 a3.2,3.2 0 1,0 -6.4,0 Z" android:fillColor="#FF9ECB" />
    <path android:pathData="M117,114 Q122,107 127,114" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="3.6" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M132,114 Q137,107 142,114" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="3.6" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M122,126 Q130,142 138,126 Z" android:fillColor="#121212" />
    <path android:pathData="M84.5,186 a7.5,7.5 0 1,0 15,0 a7.5,7.5 0 1,0 -15,0 Z" android:fillColor="#121212" />
    <path android:pathData="M218.5,34 a7.5,7.5 0 1,0 15,0 a7.5,7.5 0 1,0 -15,0 Z" android:fillColor="#121212" />
    <path android:pathData="M61,31 L83,31 A21,21 0 0,1 104,52 L104,52 A21,21 0 0,1 83,73 L61,73 A21,21 0 0,1 40,52 L40,52 A21,21 0 0,1 61,31 Z" android:fillColor="#8EE3AC" />
    <path android:pathData="M77.1,71 L92.5,85 L91.2,71 Z" android:fillColor="#8EE3AC" />
    <path android:pathData="M62,52 L69,59 L83,44" android:fillColor="#00000000" android:strokeColor="#0E5A2E" android:strokeWidth="5" android:strokeLineCap="round" android:strokeLineJoin="round" />
</vector>
```

### `app/src/main/res/drawable/blek_mikir.xml`
```xml
<?xml version="1.0" encoding="utf-8"?>
<!-- Blek (mikir) - maskot Sinau, flat -->
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="120dp" android:height="120dp"
    android:viewportWidth="300" android:viewportHeight="300">
    <path android:pathData="M106,270 a44,5.5 0 1,0 88,0 a44,5.5 0 1,0 -88,0 Z" android:fillColor="#121212" android:fillAlpha="0.08" />
    <path android:pathData="M134,186 C133.7,193 133,215.3 132,228 C131,240.7 128.7,256.3 128,262" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="9" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M166,186 C166.3,193 167,215.3 168,228 C169,240.7 171.3,256.3 172,262" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="9" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M131,267 C131,257 113,257 108,267 Z" android:fillColor="#121212" />
    <path android:pathData="M169,267 C169,257 187,257 192,267 Z" android:fillColor="#121212" />
    <path android:pathData="M206,150 C208.3,154.3 216.7,167.7 220,176 C223.3,184.3 225,196 226,200" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="9" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M210.8,134 C209.8,136.7 208.8,139.1 207.9,141.6 C207,144.1 206.2,146.4 205.5,148.9 C204.8,151.3 204.2,153.7 203.6,156.2 C203.1,158.7 202.6,161.4 202,164 C201.3,166.7 200.8,169.6 199.8,172.2 C198.7,174.8 197.5,177.6 195.8,179.8 C194,182 191.8,183.9 189.4,185.3 C187,186.7 184.1,187.6 181.3,188.3 C178.6,188.9 175.7,189.1 172.9,189.4 C170.2,189.6 167.5,189.7 165,189.8 C162.4,189.9 159.9,190.1 157.4,190.1 C154.9,190.2 152.5,190 150,190.2 C147.5,190.4 145.5,189.3 142.5,191.2 C139.4,193.1 135.8,198.7 131.9,201.7 C127.9,204.8 121.2,211.3 118.7,209.6 C116.1,208 117.3,196.6 116.7,191.7 C116.1,186.7 116.1,182.6 114.8,179.8 C113.5,177.1 111,176.6 108.9,175.1 C106.8,173.6 104.5,172.3 102.2,170.7 C99.9,169.1 97.4,167.6 95.1,165.7 C92.9,163.8 90.4,161.8 88.5,159.5 C86.6,157.1 84.8,154.5 83.7,151.8 C82.6,149 81.9,145.9 81.8,143 C81.8,140 82.4,136.9 83.2,134 C84.1,131.1 85.6,128.3 86.9,125.7 C88.3,123.1 90,120.7 91.4,118.3 C92.9,115.9 94.4,113.8 95.7,111.5 C97,109.2 98.2,107.1 99.2,104.7 C100.3,102.3 101.1,99.8 101.9,97.1 C102.7,94.3 103.2,91.3 104.2,88.2 C105.1,85.1 105.9,81.5 107.4,78.5 C108.9,75.5 110.8,72.4 113.2,70.3 C115.6,68.3 118.8,66.8 121.9,66.2 C125,65.6 128.7,66.1 132,66.7 C135.3,67.4 138.6,69 141.6,70.1 C144.6,71.3 147.3,72.8 150,73.9 C152.7,75 155.1,75.9 157.5,76.7 C160,77.5 162.3,78.1 164.9,78.4 C167.4,78.8 169.9,79 172.8,79 C175.6,79 178.7,78.6 182,78.6 C185.3,78.5 189,78.2 192.4,78.8 C195.7,79.3 199.3,80.3 202.1,81.9 C204.9,83.5 207.4,85.9 209.4,88.4 C211.4,91 212.9,94 214.1,97 C215.3,100 216.1,103.3 216.4,106.5 C216.8,109.7 216.6,113.1 216.2,116.3 C215.8,119.4 214.8,122.6 213.9,125.6 C213,128.5 211.8,131.3 210.8,134 Z" android:fillColor="#121212" />
    <path android:pathData="M223.3,77.1 a6.5,6.5 0 1,0 13,0 a6.5,6.5 0 1,0 -13,0 Z" android:fillColor="#121212" />
    <path android:pathData="M248.7,88.3 a3.6,3.6 0 1,0 7.2,0 a3.6,3.6 0 1,0 -7.2,0 Z" android:fillColor="#121212" />
    <path android:pathData="M73.7,208 a3.2,3.2 0 1,0 6.4,0 a3.2,3.2 0 1,0 -6.4,0 Z" android:fillColor="#121212" />
    <path android:pathData="M98,166 C100.7,165 109.3,164 114,160 C118.7,156 124,145 126,142" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="9" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M121.8,106 a4.2,4.2 0 1,0 8.4,0 a4.2,4.2 0 1,0 -8.4,0 Z" android:fillColor="#FFFFFF" />
    <path android:pathData="M136.8,106 a4.2,4.2 0 1,0 8.4,0 a4.2,4.2 0 1,0 -8.4,0 Z" android:fillColor="#FFFFFF" />
    <path android:pathData="M129,125 L139,124" android:fillColor="#00000000" android:strokeColor="#FFFFFF" android:strokeWidth="3.6" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M118.5,138 a7.5,7.5 0 1,0 15,0 a7.5,7.5 0 1,0 -15,0 Z" android:fillColor="#121212" />
    <path android:pathData="M218.5,204 a7.5,7.5 0 1,0 15,0 a7.5,7.5 0 1,0 -15,0 Z" android:fillColor="#121212" />
    <path android:pathData="M208.5,70 a5.5,5.5 0 1,0 11,0 a5.5,5.5 0 1,0 -11,0 Z" android:fillColor="#9CCFFF" />
    <path android:pathData="M220.5,50 a8.5,8.5 0 1,0 17,0 a8.5,8.5 0 1,0 -17,0 Z" android:fillColor="#9CCFFF" />
    <path android:pathData="M242,12 L266,12 A16,16 0 0,1 282,28 L282,28 A16,16 0 0,1 266,44 L242,44 A16,16 0 0,1 226,28 L226,28 A16,16 0 0,1 242,12 Z" android:fillColor="#9CCFFF" />
    <path android:pathData="M249.5,42 L236.1,56 L237.2,42 Z" android:fillColor="#9CCFFF" />
    <path android:pathData="M237.4,28 a3.6,3.6 0 1,0 7.2,0 a3.6,3.6 0 1,0 -7.2,0 Z" android:fillColor="#0B4A85" />
    <path android:pathData="M250.4,28 a3.6,3.6 0 1,0 7.2,0 a3.6,3.6 0 1,0 -7.2,0 Z" android:fillColor="#0B4A85" />
    <path android:pathData="M263.4,28 a3.6,3.6 0 1,0 7.2,0 a3.6,3.6 0 1,0 -7.2,0 Z" android:fillColor="#0B4A85" />
</vector>
```

### `app/src/main/res/drawable/blek_mikir_biru.xml`
```xml
<?xml version="1.0" encoding="utf-8"?>
<!-- Blek (mikir, badan biru) - maskot Sinau, flat -->
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="120dp" android:height="120dp"
    android:viewportWidth="300" android:viewportHeight="300">
    <path android:pathData="M106,270 a44,5.5 0 1,0 88,0 a44,5.5 0 1,0 -88,0 Z" android:fillColor="#121212" android:fillAlpha="0.08" />
    <path android:pathData="M134,186 C133.7,193 133,215.3 132,228 C131,240.7 128.7,256.3 128,262" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="9" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M166,186 C166.3,193 167,215.3 168,228 C169,240.7 171.3,256.3 172,262" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="9" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M131,267 C131,257 113,257 108,267 Z" android:fillColor="#121212" />
    <path android:pathData="M169,267 C169,257 187,257 192,267 Z" android:fillColor="#121212" />
    <path android:pathData="M206,150 C208.3,154.3 216.7,167.7 220,176 C223.3,184.3 225,196 226,200" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="9" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M210.8,134 C209.8,136.7 208.8,139.1 207.9,141.6 C207,144.1 206.2,146.4 205.5,148.9 C204.8,151.3 204.2,153.7 203.6,156.2 C203.1,158.7 202.6,161.4 202,164 C201.3,166.7 200.8,169.6 199.8,172.2 C198.7,174.8 197.5,177.6 195.8,179.8 C194,182 191.8,183.9 189.4,185.3 C187,186.7 184.1,187.6 181.3,188.3 C178.6,188.9 175.7,189.1 172.9,189.4 C170.2,189.6 167.5,189.7 165,189.8 C162.4,189.9 159.9,190.1 157.4,190.1 C154.9,190.2 152.5,190 150,190.2 C147.5,190.4 145.5,189.3 142.5,191.2 C139.4,193.1 135.8,198.7 131.9,201.7 C127.9,204.8 121.2,211.3 118.7,209.6 C116.1,208 117.3,196.6 116.7,191.7 C116.1,186.7 116.1,182.6 114.8,179.8 C113.5,177.1 111,176.6 108.9,175.1 C106.8,173.6 104.5,172.3 102.2,170.7 C99.9,169.1 97.4,167.6 95.1,165.7 C92.9,163.8 90.4,161.8 88.5,159.5 C86.6,157.1 84.8,154.5 83.7,151.8 C82.6,149 81.9,145.9 81.8,143 C81.8,140 82.4,136.9 83.2,134 C84.1,131.1 85.6,128.3 86.9,125.7 C88.3,123.1 90,120.7 91.4,118.3 C92.9,115.9 94.4,113.8 95.7,111.5 C97,109.2 98.2,107.1 99.2,104.7 C100.3,102.3 101.1,99.8 101.9,97.1 C102.7,94.3 103.2,91.3 104.2,88.2 C105.1,85.1 105.9,81.5 107.4,78.5 C108.9,75.5 110.8,72.4 113.2,70.3 C115.6,68.3 118.8,66.8 121.9,66.2 C125,65.6 128.7,66.1 132,66.7 C135.3,67.4 138.6,69 141.6,70.1 C144.6,71.3 147.3,72.8 150,73.9 C152.7,75 155.1,75.9 157.5,76.7 C160,77.5 162.3,78.1 164.9,78.4 C167.4,78.8 169.9,79 172.8,79 C175.6,79 178.7,78.6 182,78.6 C185.3,78.5 189,78.2 192.4,78.8 C195.7,79.3 199.3,80.3 202.1,81.9 C204.9,83.5 207.4,85.9 209.4,88.4 C211.4,91 212.9,94 214.1,97 C215.3,100 216.1,103.3 216.4,106.5 C216.8,109.7 216.6,113.1 216.2,116.3 C215.8,119.4 214.8,122.6 213.9,125.6 C213,128.5 211.8,131.3 210.8,134 Z" android:fillColor="#9CCFFF" />
    <path android:pathData="M223.3,77.1 a6.5,6.5 0 1,0 13,0 a6.5,6.5 0 1,0 -13,0 Z" android:fillColor="#9CCFFF" />
    <path android:pathData="M248.7,88.3 a3.6,3.6 0 1,0 7.2,0 a3.6,3.6 0 1,0 -7.2,0 Z" android:fillColor="#9CCFFF" />
    <path android:pathData="M73.7,208 a3.2,3.2 0 1,0 6.4,0 a3.2,3.2 0 1,0 -6.4,0 Z" android:fillColor="#9CCFFF" />
    <path android:pathData="M98,166 C100.7,165 109.3,164 114,160 C118.7,156 124,145 126,142" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="9" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M121.8,106 a4.2,4.2 0 1,0 8.4,0 a4.2,4.2 0 1,0 -8.4,0 Z" android:fillColor="#121212" />
    <path android:pathData="M136.8,106 a4.2,4.2 0 1,0 8.4,0 a4.2,4.2 0 1,0 -8.4,0 Z" android:fillColor="#121212" />
    <path android:pathData="M129,125 L139,124" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="3.6" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M118.5,138 a7.5,7.5 0 1,0 15,0 a7.5,7.5 0 1,0 -15,0 Z" android:fillColor="#121212" />
    <path android:pathData="M218.5,204 a7.5,7.5 0 1,0 15,0 a7.5,7.5 0 1,0 -15,0 Z" android:fillColor="#121212" />
    <path android:pathData="M208.5,70 a5.5,5.5 0 1,0 11,0 a5.5,5.5 0 1,0 -11,0 Z" android:fillColor="#9CCFFF" />
    <path android:pathData="M220.5,50 a8.5,8.5 0 1,0 17,0 a8.5,8.5 0 1,0 -17,0 Z" android:fillColor="#9CCFFF" />
    <path android:pathData="M242,12 L266,12 A16,16 0 0,1 282,28 L282,28 A16,16 0 0,1 266,44 L242,44 A16,16 0 0,1 226,28 L226,28 A16,16 0 0,1 242,12 Z" android:fillColor="#9CCFFF" />
    <path android:pathData="M249.5,42 L236.1,56 L237.2,42 Z" android:fillColor="#9CCFFF" />
    <path android:pathData="M237.4,28 a3.6,3.6 0 1,0 7.2,0 a3.6,3.6 0 1,0 -7.2,0 Z" android:fillColor="#0B4A85" />
    <path android:pathData="M250.4,28 a3.6,3.6 0 1,0 7.2,0 a3.6,3.6 0 1,0 -7.2,0 Z" android:fillColor="#0B4A85" />
    <path android:pathData="M263.4,28 a3.6,3.6 0 1,0 7.2,0 a3.6,3.6 0 1,0 -7.2,0 Z" android:fillColor="#0B4A85" />
</vector>
```

### `app/src/main/res/drawable/blek_mikir_hijau.xml`
```xml
<?xml version="1.0" encoding="utf-8"?>
<!-- Blek (mikir, badan hijau) - maskot Sinau, flat -->
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="120dp" android:height="120dp"
    android:viewportWidth="300" android:viewportHeight="300">
    <path android:pathData="M106,270 a44,5.5 0 1,0 88,0 a44,5.5 0 1,0 -88,0 Z" android:fillColor="#121212" android:fillAlpha="0.08" />
    <path android:pathData="M134,186 C133.7,193 133,215.3 132,228 C131,240.7 128.7,256.3 128,262" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="9" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M166,186 C166.3,193 167,215.3 168,228 C169,240.7 171.3,256.3 172,262" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="9" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M131,267 C131,257 113,257 108,267 Z" android:fillColor="#121212" />
    <path android:pathData="M169,267 C169,257 187,257 192,267 Z" android:fillColor="#121212" />
    <path android:pathData="M206,150 C208.3,154.3 216.7,167.7 220,176 C223.3,184.3 225,196 226,200" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="9" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M210.8,134 C209.8,136.7 208.8,139.1 207.9,141.6 C207,144.1 206.2,146.4 205.5,148.9 C204.8,151.3 204.2,153.7 203.6,156.2 C203.1,158.7 202.6,161.4 202,164 C201.3,166.7 200.8,169.6 199.8,172.2 C198.7,174.8 197.5,177.6 195.8,179.8 C194,182 191.8,183.9 189.4,185.3 C187,186.7 184.1,187.6 181.3,188.3 C178.6,188.9 175.7,189.1 172.9,189.4 C170.2,189.6 167.5,189.7 165,189.8 C162.4,189.9 159.9,190.1 157.4,190.1 C154.9,190.2 152.5,190 150,190.2 C147.5,190.4 145.5,189.3 142.5,191.2 C139.4,193.1 135.8,198.7 131.9,201.7 C127.9,204.8 121.2,211.3 118.7,209.6 C116.1,208 117.3,196.6 116.7,191.7 C116.1,186.7 116.1,182.6 114.8,179.8 C113.5,177.1 111,176.6 108.9,175.1 C106.8,173.6 104.5,172.3 102.2,170.7 C99.9,169.1 97.4,167.6 95.1,165.7 C92.9,163.8 90.4,161.8 88.5,159.5 C86.6,157.1 84.8,154.5 83.7,151.8 C82.6,149 81.9,145.9 81.8,143 C81.8,140 82.4,136.9 83.2,134 C84.1,131.1 85.6,128.3 86.9,125.7 C88.3,123.1 90,120.7 91.4,118.3 C92.9,115.9 94.4,113.8 95.7,111.5 C97,109.2 98.2,107.1 99.2,104.7 C100.3,102.3 101.1,99.8 101.9,97.1 C102.7,94.3 103.2,91.3 104.2,88.2 C105.1,85.1 105.9,81.5 107.4,78.5 C108.9,75.5 110.8,72.4 113.2,70.3 C115.6,68.3 118.8,66.8 121.9,66.2 C125,65.6 128.7,66.1 132,66.7 C135.3,67.4 138.6,69 141.6,70.1 C144.6,71.3 147.3,72.8 150,73.9 C152.7,75 155.1,75.9 157.5,76.7 C160,77.5 162.3,78.1 164.9,78.4 C167.4,78.8 169.9,79 172.8,79 C175.6,79 178.7,78.6 182,78.6 C185.3,78.5 189,78.2 192.4,78.8 C195.7,79.3 199.3,80.3 202.1,81.9 C204.9,83.5 207.4,85.9 209.4,88.4 C211.4,91 212.9,94 214.1,97 C215.3,100 216.1,103.3 216.4,106.5 C216.8,109.7 216.6,113.1 216.2,116.3 C215.8,119.4 214.8,122.6 213.9,125.6 C213,128.5 211.8,131.3 210.8,134 Z" android:fillColor="#8EE3AC" />
    <path android:pathData="M223.3,77.1 a6.5,6.5 0 1,0 13,0 a6.5,6.5 0 1,0 -13,0 Z" android:fillColor="#8EE3AC" />
    <path android:pathData="M248.7,88.3 a3.6,3.6 0 1,0 7.2,0 a3.6,3.6 0 1,0 -7.2,0 Z" android:fillColor="#8EE3AC" />
    <path android:pathData="M73.7,208 a3.2,3.2 0 1,0 6.4,0 a3.2,3.2 0 1,0 -6.4,0 Z" android:fillColor="#8EE3AC" />
    <path android:pathData="M98,166 C100.7,165 109.3,164 114,160 C118.7,156 124,145 126,142" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="9" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M121.8,106 a4.2,4.2 0 1,0 8.4,0 a4.2,4.2 0 1,0 -8.4,0 Z" android:fillColor="#121212" />
    <path android:pathData="M136.8,106 a4.2,4.2 0 1,0 8.4,0 a4.2,4.2 0 1,0 -8.4,0 Z" android:fillColor="#121212" />
    <path android:pathData="M129,125 L139,124" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="3.6" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M118.5,138 a7.5,7.5 0 1,0 15,0 a7.5,7.5 0 1,0 -15,0 Z" android:fillColor="#121212" />
    <path android:pathData="M218.5,204 a7.5,7.5 0 1,0 15,0 a7.5,7.5 0 1,0 -15,0 Z" android:fillColor="#121212" />
    <path android:pathData="M208.5,70 a5.5,5.5 0 1,0 11,0 a5.5,5.5 0 1,0 -11,0 Z" android:fillColor="#9CCFFF" />
    <path android:pathData="M220.5,50 a8.5,8.5 0 1,0 17,0 a8.5,8.5 0 1,0 -17,0 Z" android:fillColor="#9CCFFF" />
    <path android:pathData="M242,12 L266,12 A16,16 0 0,1 282,28 L282,28 A16,16 0 0,1 266,44 L242,44 A16,16 0 0,1 226,28 L226,28 A16,16 0 0,1 242,12 Z" android:fillColor="#9CCFFF" />
    <path android:pathData="M249.5,42 L236.1,56 L237.2,42 Z" android:fillColor="#9CCFFF" />
    <path android:pathData="M237.4,28 a3.6,3.6 0 1,0 7.2,0 a3.6,3.6 0 1,0 -7.2,0 Z" android:fillColor="#0B4A85" />
    <path android:pathData="M250.4,28 a3.6,3.6 0 1,0 7.2,0 a3.6,3.6 0 1,0 -7.2,0 Z" android:fillColor="#0B4A85" />
    <path android:pathData="M263.4,28 a3.6,3.6 0 1,0 7.2,0 a3.6,3.6 0 1,0 -7.2,0 Z" android:fillColor="#0B4A85" />
</vector>
```

### `app/src/main/res/drawable/blek_mikir_pink.xml`
```xml
<?xml version="1.0" encoding="utf-8"?>
<!-- Blek (mikir, badan pink) - maskot Sinau, flat -->
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="120dp" android:height="120dp"
    android:viewportWidth="300" android:viewportHeight="300">
    <path android:pathData="M106,270 a44,5.5 0 1,0 88,0 a44,5.5 0 1,0 -88,0 Z" android:fillColor="#121212" android:fillAlpha="0.08" />
    <path android:pathData="M134,186 C133.7,193 133,215.3 132,228 C131,240.7 128.7,256.3 128,262" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="9" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M166,186 C166.3,193 167,215.3 168,228 C169,240.7 171.3,256.3 172,262" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="9" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M131,267 C131,257 113,257 108,267 Z" android:fillColor="#121212" />
    <path android:pathData="M169,267 C169,257 187,257 192,267 Z" android:fillColor="#121212" />
    <path android:pathData="M206,150 C208.3,154.3 216.7,167.7 220,176 C223.3,184.3 225,196 226,200" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="9" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M210.8,134 C209.8,136.7 208.8,139.1 207.9,141.6 C207,144.1 206.2,146.4 205.5,148.9 C204.8,151.3 204.2,153.7 203.6,156.2 C203.1,158.7 202.6,161.4 202,164 C201.3,166.7 200.8,169.6 199.8,172.2 C198.7,174.8 197.5,177.6 195.8,179.8 C194,182 191.8,183.9 189.4,185.3 C187,186.7 184.1,187.6 181.3,188.3 C178.6,188.9 175.7,189.1 172.9,189.4 C170.2,189.6 167.5,189.7 165,189.8 C162.4,189.9 159.9,190.1 157.4,190.1 C154.9,190.2 152.5,190 150,190.2 C147.5,190.4 145.5,189.3 142.5,191.2 C139.4,193.1 135.8,198.7 131.9,201.7 C127.9,204.8 121.2,211.3 118.7,209.6 C116.1,208 117.3,196.6 116.7,191.7 C116.1,186.7 116.1,182.6 114.8,179.8 C113.5,177.1 111,176.6 108.9,175.1 C106.8,173.6 104.5,172.3 102.2,170.7 C99.9,169.1 97.4,167.6 95.1,165.7 C92.9,163.8 90.4,161.8 88.5,159.5 C86.6,157.1 84.8,154.5 83.7,151.8 C82.6,149 81.9,145.9 81.8,143 C81.8,140 82.4,136.9 83.2,134 C84.1,131.1 85.6,128.3 86.9,125.7 C88.3,123.1 90,120.7 91.4,118.3 C92.9,115.9 94.4,113.8 95.7,111.5 C97,109.2 98.2,107.1 99.2,104.7 C100.3,102.3 101.1,99.8 101.9,97.1 C102.7,94.3 103.2,91.3 104.2,88.2 C105.1,85.1 105.9,81.5 107.4,78.5 C108.9,75.5 110.8,72.4 113.2,70.3 C115.6,68.3 118.8,66.8 121.9,66.2 C125,65.6 128.7,66.1 132,66.7 C135.3,67.4 138.6,69 141.6,70.1 C144.6,71.3 147.3,72.8 150,73.9 C152.7,75 155.1,75.9 157.5,76.7 C160,77.5 162.3,78.1 164.9,78.4 C167.4,78.8 169.9,79 172.8,79 C175.6,79 178.7,78.6 182,78.6 C185.3,78.5 189,78.2 192.4,78.8 C195.7,79.3 199.3,80.3 202.1,81.9 C204.9,83.5 207.4,85.9 209.4,88.4 C211.4,91 212.9,94 214.1,97 C215.3,100 216.1,103.3 216.4,106.5 C216.8,109.7 216.6,113.1 216.2,116.3 C215.8,119.4 214.8,122.6 213.9,125.6 C213,128.5 211.8,131.3 210.8,134 Z" android:fillColor="#FF9ECB" />
    <path android:pathData="M223.3,77.1 a6.5,6.5 0 1,0 13,0 a6.5,6.5 0 1,0 -13,0 Z" android:fillColor="#FF9ECB" />
    <path android:pathData="M248.7,88.3 a3.6,3.6 0 1,0 7.2,0 a3.6,3.6 0 1,0 -7.2,0 Z" android:fillColor="#FF9ECB" />
    <path android:pathData="M73.7,208 a3.2,3.2 0 1,0 6.4,0 a3.2,3.2 0 1,0 -6.4,0 Z" android:fillColor="#FF9ECB" />
    <path android:pathData="M98,166 C100.7,165 109.3,164 114,160 C118.7,156 124,145 126,142" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="9" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M121.8,106 a4.2,4.2 0 1,0 8.4,0 a4.2,4.2 0 1,0 -8.4,0 Z" android:fillColor="#121212" />
    <path android:pathData="M136.8,106 a4.2,4.2 0 1,0 8.4,0 a4.2,4.2 0 1,0 -8.4,0 Z" android:fillColor="#121212" />
    <path android:pathData="M129,125 L139,124" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="3.6" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M118.5,138 a7.5,7.5 0 1,0 15,0 a7.5,7.5 0 1,0 -15,0 Z" android:fillColor="#121212" />
    <path android:pathData="M218.5,204 a7.5,7.5 0 1,0 15,0 a7.5,7.5 0 1,0 -15,0 Z" android:fillColor="#121212" />
    <path android:pathData="M208.5,70 a5.5,5.5 0 1,0 11,0 a5.5,5.5 0 1,0 -11,0 Z" android:fillColor="#9CCFFF" />
    <path android:pathData="M220.5,50 a8.5,8.5 0 1,0 17,0 a8.5,8.5 0 1,0 -17,0 Z" android:fillColor="#9CCFFF" />
    <path android:pathData="M242,12 L266,12 A16,16 0 0,1 282,28 L282,28 A16,16 0 0,1 266,44 L242,44 A16,16 0 0,1 226,28 L226,28 A16,16 0 0,1 242,12 Z" android:fillColor="#9CCFFF" />
    <path android:pathData="M249.5,42 L236.1,56 L237.2,42 Z" android:fillColor="#9CCFFF" />
    <path android:pathData="M237.4,28 a3.6,3.6 0 1,0 7.2,0 a3.6,3.6 0 1,0 -7.2,0 Z" android:fillColor="#0B4A85" />
    <path android:pathData="M250.4,28 a3.6,3.6 0 1,0 7.2,0 a3.6,3.6 0 1,0 -7.2,0 Z" android:fillColor="#0B4A85" />
    <path android:pathData="M263.4,28 a3.6,3.6 0 1,0 7.2,0 a3.6,3.6 0 1,0 -7.2,0 Z" android:fillColor="#0B4A85" />
</vector>
```

### `app/src/main/res/drawable/blek_normal.xml`
```xml
<?xml version="1.0" encoding="utf-8"?>
<!-- Blek (normal) - maskot Sinau, flat -->
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="120dp" android:height="120dp"
    android:viewportWidth="300" android:viewportHeight="300">
    <path android:pathData="M106,270 a44,5.5 0 1,0 88,0 a44,5.5 0 1,0 -88,0 Z" android:fillColor="#121212" android:fillAlpha="0.08" />
    <path android:pathData="M134,186 C133.5,193 132,215.3 131,228 C130,240.7 128.5,256.3 128,262" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="9" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M166,186 C166.7,193 169,215.3 170,228 C171,240.7 171.7,256.3 172,262" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="9" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M133,267 C133,257 115,257 110,267 Z" android:fillColor="#121212" />
    <path android:pathData="M167,267 C167,257 185,257 190,267 Z" android:fillColor="#121212" />
    <path android:pathData="M92,150 C89.7,153.7 81.7,164.3 78,172 C74.3,179.7 71.3,192 70,196" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="9" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M208,130 C211.3,126 223,115 228,106 C233,97 236.3,81 238,76" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="9" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M210.8,132 C209.8,134.7 208.8,137.1 207.9,139.6 C207,142.1 206.2,144.4 205.5,146.9 C204.8,149.3 204.2,151.7 203.6,154.2 C203.1,156.7 202.6,159.4 202,162 C201.3,164.7 200.8,167.6 199.8,170.2 C198.7,172.8 197.5,175.6 195.8,177.8 C194,180 191.8,181.9 189.4,183.3 C187,184.7 184.1,185.6 181.3,186.3 C178.6,186.9 175.7,187.1 172.9,187.4 C170.2,187.6 167.5,187.7 165,187.8 C162.4,187.9 159.9,188.1 157.4,188.1 C154.9,188.2 152.5,188 150,188.2 C147.5,188.4 145.5,187.3 142.5,189.2 C139.4,191.1 135.8,196.7 131.9,199.7 C127.9,202.8 121.2,209.3 118.7,207.6 C116.1,206 117.3,194.6 116.7,189.7 C116.1,184.7 116.1,180.6 114.8,177.8 C113.5,175.1 111,174.6 108.9,173.1 C106.8,171.6 104.5,170.3 102.2,168.7 C99.9,167.1 97.4,165.6 95.1,163.7 C92.9,161.8 90.4,159.8 88.5,157.5 C86.6,155.1 84.8,152.5 83.7,149.8 C82.6,147 81.9,143.9 81.8,141 C81.8,138 82.4,134.9 83.2,132 C84.1,129.1 85.6,126.3 86.9,123.7 C88.3,121.1 90,118.7 91.4,116.3 C92.9,113.9 94.4,111.8 95.7,109.5 C97,107.2 98.2,105.1 99.2,102.7 C100.3,100.3 101.1,97.8 101.9,95.1 C102.7,92.3 103.2,89.3 104.2,86.2 C105.1,83.1 105.9,79.5 107.4,76.5 C108.9,73.5 110.8,70.4 113.2,68.3 C115.6,66.3 118.8,64.8 121.9,64.2 C125,63.6 128.7,64.1 132,64.7 C135.3,65.4 138.6,67 141.6,68.1 C144.6,69.3 147.3,70.8 150,71.9 C152.7,73 155.1,73.9 157.5,74.7 C160,75.5 162.3,76.1 164.9,76.4 C167.4,76.8 169.9,77 172.8,77 C175.6,77 178.7,76.6 182,76.6 C185.3,76.5 189,76.2 192.4,76.8 C195.7,77.3 199.3,78.3 202.1,79.9 C204.9,81.5 207.4,83.9 209.4,86.4 C211.4,89 212.9,92 214.1,95 C215.3,98 216.1,101.3 216.4,104.5 C216.8,107.7 216.6,111.1 216.2,114.3 C215.8,117.4 214.8,120.6 213.9,123.6 C213,126.5 211.8,129.3 210.8,132 Z" android:fillColor="#121212" />
    <path android:pathData="M223.3,75.1 a6.5,6.5 0 1,0 13,0 a6.5,6.5 0 1,0 -13,0 Z" android:fillColor="#121212" />
    <path android:pathData="M248.7,86.3 a3.6,3.6 0 1,0 7.2,0 a3.6,3.6 0 1,0 -7.2,0 Z" android:fillColor="#121212" />
    <path android:pathData="M73.7,206 a3.2,3.2 0 1,0 6.4,0 a3.2,3.2 0 1,0 -6.4,0 Z" android:fillColor="#121212" />
    <path android:pathData="M111.8,110 a4.2,4.2 0 1,0 8.4,0 a4.2,4.2 0 1,0 -8.4,0 Z" android:fillColor="#FFFFFF" />
    <path android:pathData="M126.8,110 a4.2,4.2 0 1,0 8.4,0 a4.2,4.2 0 1,0 -8.4,0 Z" android:fillColor="#FFFFFF" />
    <path android:pathData="M118,126 Q124,133 130,126" android:fillColor="#00000000" android:strokeColor="#FFFFFF" android:strokeWidth="3.6" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M62.5,198 a7.5,7.5 0 1,0 15,0 a7.5,7.5 0 1,0 -15,0 Z" android:fillColor="#121212" />
    <path android:pathData="M230.5,72 a7.5,7.5 0 1,0 15,0 a7.5,7.5 0 1,0 -15,0 Z" android:fillColor="#121212" />
    <path android:pathData="M254,60 L262,51" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="4" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M258,76 L268,73" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="4" android:strokeLineCap="round" android:strokeLineJoin="round" />
</vector>
```

### `app/src/main/res/drawable/blek_normal_biru.xml`
```xml
<?xml version="1.0" encoding="utf-8"?>
<!-- Blek (normal, badan biru) - maskot Sinau, flat -->
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="120dp" android:height="120dp"
    android:viewportWidth="300" android:viewportHeight="300">
    <path android:pathData="M106,270 a44,5.5 0 1,0 88,0 a44,5.5 0 1,0 -88,0 Z" android:fillColor="#121212" android:fillAlpha="0.08" />
    <path android:pathData="M134,186 C133.5,193 132,215.3 131,228 C130,240.7 128.5,256.3 128,262" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="9" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M166,186 C166.7,193 169,215.3 170,228 C171,240.7 171.7,256.3 172,262" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="9" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M133,267 C133,257 115,257 110,267 Z" android:fillColor="#121212" />
    <path android:pathData="M167,267 C167,257 185,257 190,267 Z" android:fillColor="#121212" />
    <path android:pathData="M92,150 C89.7,153.7 81.7,164.3 78,172 C74.3,179.7 71.3,192 70,196" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="9" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M208,130 C211.3,126 223,115 228,106 C233,97 236.3,81 238,76" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="9" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M210.8,132 C209.8,134.7 208.8,137.1 207.9,139.6 C207,142.1 206.2,144.4 205.5,146.9 C204.8,149.3 204.2,151.7 203.6,154.2 C203.1,156.7 202.6,159.4 202,162 C201.3,164.7 200.8,167.6 199.8,170.2 C198.7,172.8 197.5,175.6 195.8,177.8 C194,180 191.8,181.9 189.4,183.3 C187,184.7 184.1,185.6 181.3,186.3 C178.6,186.9 175.7,187.1 172.9,187.4 C170.2,187.6 167.5,187.7 165,187.8 C162.4,187.9 159.9,188.1 157.4,188.1 C154.9,188.2 152.5,188 150,188.2 C147.5,188.4 145.5,187.3 142.5,189.2 C139.4,191.1 135.8,196.7 131.9,199.7 C127.9,202.8 121.2,209.3 118.7,207.6 C116.1,206 117.3,194.6 116.7,189.7 C116.1,184.7 116.1,180.6 114.8,177.8 C113.5,175.1 111,174.6 108.9,173.1 C106.8,171.6 104.5,170.3 102.2,168.7 C99.9,167.1 97.4,165.6 95.1,163.7 C92.9,161.8 90.4,159.8 88.5,157.5 C86.6,155.1 84.8,152.5 83.7,149.8 C82.6,147 81.9,143.9 81.8,141 C81.8,138 82.4,134.9 83.2,132 C84.1,129.1 85.6,126.3 86.9,123.7 C88.3,121.1 90,118.7 91.4,116.3 C92.9,113.9 94.4,111.8 95.7,109.5 C97,107.2 98.2,105.1 99.2,102.7 C100.3,100.3 101.1,97.8 101.9,95.1 C102.7,92.3 103.2,89.3 104.2,86.2 C105.1,83.1 105.9,79.5 107.4,76.5 C108.9,73.5 110.8,70.4 113.2,68.3 C115.6,66.3 118.8,64.8 121.9,64.2 C125,63.6 128.7,64.1 132,64.7 C135.3,65.4 138.6,67 141.6,68.1 C144.6,69.3 147.3,70.8 150,71.9 C152.7,73 155.1,73.9 157.5,74.7 C160,75.5 162.3,76.1 164.9,76.4 C167.4,76.8 169.9,77 172.8,77 C175.6,77 178.7,76.6 182,76.6 C185.3,76.5 189,76.2 192.4,76.8 C195.7,77.3 199.3,78.3 202.1,79.9 C204.9,81.5 207.4,83.9 209.4,86.4 C211.4,89 212.9,92 214.1,95 C215.3,98 216.1,101.3 216.4,104.5 C216.8,107.7 216.6,111.1 216.2,114.3 C215.8,117.4 214.8,120.6 213.9,123.6 C213,126.5 211.8,129.3 210.8,132 Z" android:fillColor="#9CCFFF" />
    <path android:pathData="M223.3,75.1 a6.5,6.5 0 1,0 13,0 a6.5,6.5 0 1,0 -13,0 Z" android:fillColor="#9CCFFF" />
    <path android:pathData="M248.7,86.3 a3.6,3.6 0 1,0 7.2,0 a3.6,3.6 0 1,0 -7.2,0 Z" android:fillColor="#9CCFFF" />
    <path android:pathData="M73.7,206 a3.2,3.2 0 1,0 6.4,0 a3.2,3.2 0 1,0 -6.4,0 Z" android:fillColor="#9CCFFF" />
    <path android:pathData="M111.8,110 a4.2,4.2 0 1,0 8.4,0 a4.2,4.2 0 1,0 -8.4,0 Z" android:fillColor="#121212" />
    <path android:pathData="M126.8,110 a4.2,4.2 0 1,0 8.4,0 a4.2,4.2 0 1,0 -8.4,0 Z" android:fillColor="#121212" />
    <path android:pathData="M118,126 Q124,133 130,126" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="3.6" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M62.5,198 a7.5,7.5 0 1,0 15,0 a7.5,7.5 0 1,0 -15,0 Z" android:fillColor="#121212" />
    <path android:pathData="M230.5,72 a7.5,7.5 0 1,0 15,0 a7.5,7.5 0 1,0 -15,0 Z" android:fillColor="#121212" />
    <path android:pathData="M254,60 L262,51" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="4" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M258,76 L268,73" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="4" android:strokeLineCap="round" android:strokeLineJoin="round" />
</vector>
```

### `app/src/main/res/drawable/blek_normal_hijau.xml`
```xml
<?xml version="1.0" encoding="utf-8"?>
<!-- Blek (normal, badan hijau) - maskot Sinau, flat -->
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="120dp" android:height="120dp"
    android:viewportWidth="300" android:viewportHeight="300">
    <path android:pathData="M106,270 a44,5.5 0 1,0 88,0 a44,5.5 0 1,0 -88,0 Z" android:fillColor="#121212" android:fillAlpha="0.08" />
    <path android:pathData="M134,186 C133.5,193 132,215.3 131,228 C130,240.7 128.5,256.3 128,262" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="9" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M166,186 C166.7,193 169,215.3 170,228 C171,240.7 171.7,256.3 172,262" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="9" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M133,267 C133,257 115,257 110,267 Z" android:fillColor="#121212" />
    <path android:pathData="M167,267 C167,257 185,257 190,267 Z" android:fillColor="#121212" />
    <path android:pathData="M92,150 C89.7,153.7 81.7,164.3 78,172 C74.3,179.7 71.3,192 70,196" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="9" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M208,130 C211.3,126 223,115 228,106 C233,97 236.3,81 238,76" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="9" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M210.8,132 C209.8,134.7 208.8,137.1 207.9,139.6 C207,142.1 206.2,144.4 205.5,146.9 C204.8,149.3 204.2,151.7 203.6,154.2 C203.1,156.7 202.6,159.4 202,162 C201.3,164.7 200.8,167.6 199.8,170.2 C198.7,172.8 197.5,175.6 195.8,177.8 C194,180 191.8,181.9 189.4,183.3 C187,184.7 184.1,185.6 181.3,186.3 C178.6,186.9 175.7,187.1 172.9,187.4 C170.2,187.6 167.5,187.7 165,187.8 C162.4,187.9 159.9,188.1 157.4,188.1 C154.9,188.2 152.5,188 150,188.2 C147.5,188.4 145.5,187.3 142.5,189.2 C139.4,191.1 135.8,196.7 131.9,199.7 C127.9,202.8 121.2,209.3 118.7,207.6 C116.1,206 117.3,194.6 116.7,189.7 C116.1,184.7 116.1,180.6 114.8,177.8 C113.5,175.1 111,174.6 108.9,173.1 C106.8,171.6 104.5,170.3 102.2,168.7 C99.9,167.1 97.4,165.6 95.1,163.7 C92.9,161.8 90.4,159.8 88.5,157.5 C86.6,155.1 84.8,152.5 83.7,149.8 C82.6,147 81.9,143.9 81.8,141 C81.8,138 82.4,134.9 83.2,132 C84.1,129.1 85.6,126.3 86.9,123.7 C88.3,121.1 90,118.7 91.4,116.3 C92.9,113.9 94.4,111.8 95.7,109.5 C97,107.2 98.2,105.1 99.2,102.7 C100.3,100.3 101.1,97.8 101.9,95.1 C102.7,92.3 103.2,89.3 104.2,86.2 C105.1,83.1 105.9,79.5 107.4,76.5 C108.9,73.5 110.8,70.4 113.2,68.3 C115.6,66.3 118.8,64.8 121.9,64.2 C125,63.6 128.7,64.1 132,64.7 C135.3,65.4 138.6,67 141.6,68.1 C144.6,69.3 147.3,70.8 150,71.9 C152.7,73 155.1,73.9 157.5,74.7 C160,75.5 162.3,76.1 164.9,76.4 C167.4,76.8 169.9,77 172.8,77 C175.6,77 178.7,76.6 182,76.6 C185.3,76.5 189,76.2 192.4,76.8 C195.7,77.3 199.3,78.3 202.1,79.9 C204.9,81.5 207.4,83.9 209.4,86.4 C211.4,89 212.9,92 214.1,95 C215.3,98 216.1,101.3 216.4,104.5 C216.8,107.7 216.6,111.1 216.2,114.3 C215.8,117.4 214.8,120.6 213.9,123.6 C213,126.5 211.8,129.3 210.8,132 Z" android:fillColor="#8EE3AC" />
    <path android:pathData="M223.3,75.1 a6.5,6.5 0 1,0 13,0 a6.5,6.5 0 1,0 -13,0 Z" android:fillColor="#8EE3AC" />
    <path android:pathData="M248.7,86.3 a3.6,3.6 0 1,0 7.2,0 a3.6,3.6 0 1,0 -7.2,0 Z" android:fillColor="#8EE3AC" />
    <path android:pathData="M73.7,206 a3.2,3.2 0 1,0 6.4,0 a3.2,3.2 0 1,0 -6.4,0 Z" android:fillColor="#8EE3AC" />
    <path android:pathData="M111.8,110 a4.2,4.2 0 1,0 8.4,0 a4.2,4.2 0 1,0 -8.4,0 Z" android:fillColor="#121212" />
    <path android:pathData="M126.8,110 a4.2,4.2 0 1,0 8.4,0 a4.2,4.2 0 1,0 -8.4,0 Z" android:fillColor="#121212" />
    <path android:pathData="M118,126 Q124,133 130,126" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="3.6" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M62.5,198 a7.5,7.5 0 1,0 15,0 a7.5,7.5 0 1,0 -15,0 Z" android:fillColor="#121212" />
    <path android:pathData="M230.5,72 a7.5,7.5 0 1,0 15,0 a7.5,7.5 0 1,0 -15,0 Z" android:fillColor="#121212" />
    <path android:pathData="M254,60 L262,51" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="4" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M258,76 L268,73" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="4" android:strokeLineCap="round" android:strokeLineJoin="round" />
</vector>
```

### `app/src/main/res/drawable/blek_normal_pink.xml`
```xml
<?xml version="1.0" encoding="utf-8"?>
<!-- Blek (normal, badan pink) - maskot Sinau, flat -->
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="120dp" android:height="120dp"
    android:viewportWidth="300" android:viewportHeight="300">
    <path android:pathData="M106,270 a44,5.5 0 1,0 88,0 a44,5.5 0 1,0 -88,0 Z" android:fillColor="#121212" android:fillAlpha="0.08" />
    <path android:pathData="M134,186 C133.5,193 132,215.3 131,228 C130,240.7 128.5,256.3 128,262" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="9" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M166,186 C166.7,193 169,215.3 170,228 C171,240.7 171.7,256.3 172,262" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="9" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M133,267 C133,257 115,257 110,267 Z" android:fillColor="#121212" />
    <path android:pathData="M167,267 C167,257 185,257 190,267 Z" android:fillColor="#121212" />
    <path android:pathData="M92,150 C89.7,153.7 81.7,164.3 78,172 C74.3,179.7 71.3,192 70,196" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="9" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M208,130 C211.3,126 223,115 228,106 C233,97 236.3,81 238,76" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="9" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M210.8,132 C209.8,134.7 208.8,137.1 207.9,139.6 C207,142.1 206.2,144.4 205.5,146.9 C204.8,149.3 204.2,151.7 203.6,154.2 C203.1,156.7 202.6,159.4 202,162 C201.3,164.7 200.8,167.6 199.8,170.2 C198.7,172.8 197.5,175.6 195.8,177.8 C194,180 191.8,181.9 189.4,183.3 C187,184.7 184.1,185.6 181.3,186.3 C178.6,186.9 175.7,187.1 172.9,187.4 C170.2,187.6 167.5,187.7 165,187.8 C162.4,187.9 159.9,188.1 157.4,188.1 C154.9,188.2 152.5,188 150,188.2 C147.5,188.4 145.5,187.3 142.5,189.2 C139.4,191.1 135.8,196.7 131.9,199.7 C127.9,202.8 121.2,209.3 118.7,207.6 C116.1,206 117.3,194.6 116.7,189.7 C116.1,184.7 116.1,180.6 114.8,177.8 C113.5,175.1 111,174.6 108.9,173.1 C106.8,171.6 104.5,170.3 102.2,168.7 C99.9,167.1 97.4,165.6 95.1,163.7 C92.9,161.8 90.4,159.8 88.5,157.5 C86.6,155.1 84.8,152.5 83.7,149.8 C82.6,147 81.9,143.9 81.8,141 C81.8,138 82.4,134.9 83.2,132 C84.1,129.1 85.6,126.3 86.9,123.7 C88.3,121.1 90,118.7 91.4,116.3 C92.9,113.9 94.4,111.8 95.7,109.5 C97,107.2 98.2,105.1 99.2,102.7 C100.3,100.3 101.1,97.8 101.9,95.1 C102.7,92.3 103.2,89.3 104.2,86.2 C105.1,83.1 105.9,79.5 107.4,76.5 C108.9,73.5 110.8,70.4 113.2,68.3 C115.6,66.3 118.8,64.8 121.9,64.2 C125,63.6 128.7,64.1 132,64.7 C135.3,65.4 138.6,67 141.6,68.1 C144.6,69.3 147.3,70.8 150,71.9 C152.7,73 155.1,73.9 157.5,74.7 C160,75.5 162.3,76.1 164.9,76.4 C167.4,76.8 169.9,77 172.8,77 C175.6,77 178.7,76.6 182,76.6 C185.3,76.5 189,76.2 192.4,76.8 C195.7,77.3 199.3,78.3 202.1,79.9 C204.9,81.5 207.4,83.9 209.4,86.4 C211.4,89 212.9,92 214.1,95 C215.3,98 216.1,101.3 216.4,104.5 C216.8,107.7 216.6,111.1 216.2,114.3 C215.8,117.4 214.8,120.6 213.9,123.6 C213,126.5 211.8,129.3 210.8,132 Z" android:fillColor="#FF9ECB" />
    <path android:pathData="M223.3,75.1 a6.5,6.5 0 1,0 13,0 a6.5,6.5 0 1,0 -13,0 Z" android:fillColor="#FF9ECB" />
    <path android:pathData="M248.7,86.3 a3.6,3.6 0 1,0 7.2,0 a3.6,3.6 0 1,0 -7.2,0 Z" android:fillColor="#FF9ECB" />
    <path android:pathData="M73.7,206 a3.2,3.2 0 1,0 6.4,0 a3.2,3.2 0 1,0 -6.4,0 Z" android:fillColor="#FF9ECB" />
    <path android:pathData="M111.8,110 a4.2,4.2 0 1,0 8.4,0 a4.2,4.2 0 1,0 -8.4,0 Z" android:fillColor="#121212" />
    <path android:pathData="M126.8,110 a4.2,4.2 0 1,0 8.4,0 a4.2,4.2 0 1,0 -8.4,0 Z" android:fillColor="#121212" />
    <path android:pathData="M118,126 Q124,133 130,126" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="3.6" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M62.5,198 a7.5,7.5 0 1,0 15,0 a7.5,7.5 0 1,0 -15,0 Z" android:fillColor="#121212" />
    <path android:pathData="M230.5,72 a7.5,7.5 0 1,0 15,0 a7.5,7.5 0 1,0 -15,0 Z" android:fillColor="#121212" />
    <path android:pathData="M254,60 L262,51" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="4" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M258,76 L268,73" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="4" android:strokeLineCap="round" android:strokeLineJoin="round" />
</vector>
```

### `app/src/main/res/drawable/blek_panik.xml`
```xml
<?xml version="1.0" encoding="utf-8"?>
<!-- Blek (panik) - maskot Sinau, flat -->
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="120dp" android:height="120dp"
    android:viewportWidth="300" android:viewportHeight="300">
    <path android:pathData="M94,262 a52,5.5 0 1,0 104,0 a52,5.5 0 1,0 -104,0 Z" android:fillColor="#121212" android:fillAlpha="0.08" />
    <path android:pathData="M140,182 C137,187 129,203.3 122,212 C115,220.7 102,230.3 98,234" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="9" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M160,184 C165.3,188 187.7,197 192,208 C196.3,219 187,243 186,250" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="9" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M105,240 C105,230 87,230 82,240 Z" android:fillColor="#121212" />
    <path android:pathData="M181,255 C181,245 199,245 204,255 Z" android:fillColor="#121212" />
    <path android:pathData="M94,132 C89.3,129.3 74,117.3 66,116 C58,114.7 49.3,122.7 46,124" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="9" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M209.3,114.7 C208.9,117.6 208.5,120.2 208.1,122.8 C207.8,125.4 207.6,127.9 207.4,130.4 C207.3,132.9 207.2,135.4 207.2,138 C207.2,140.6 207.3,143.2 207.3,145.9 C207.2,148.7 207.3,151.6 206.9,154.4 C206.4,157.2 205.9,160.2 204.6,162.7 C203.4,165.2 201.7,167.6 199.6,169.5 C197.6,171.4 195,172.9 192.4,174.1 C189.9,175.4 187.1,176.2 184.5,177 C181.9,177.9 179.3,178.5 176.8,179.2 C174.3,179.9 171.9,180.6 169.5,181.2 C167,181.8 164.7,182.1 162.3,182.9 C159.9,183.6 157.7,183 155.1,185.5 C152.6,188 150.3,194.2 147.1,198.1 C143.9,201.9 138.8,209.7 135.9,208.7 C133.1,207.6 131.8,196.3 130.1,191.5 C128.4,186.8 127.6,182.8 125.7,180.4 C123.8,178 121.3,178.1 118.9,177.1 C116.5,176.1 113.9,175.3 111.3,174.3 C108.7,173.2 106,172.2 103.4,170.9 C100.7,169.6 97.9,168.1 95.6,166.3 C93.2,164.4 90.8,162.3 89.1,159.8 C87.5,157.4 86.1,154.5 85.4,151.6 C84.7,148.8 84.7,145.6 84.9,142.6 C85.1,139.6 85.9,136.5 86.6,133.7 C87.4,130.8 88.5,128.1 89.4,125.5 C90.3,122.8 91.4,120.4 92.1,117.9 C92.9,115.4 93.6,113 94.1,110.5 C94.5,107.9 94.8,105.3 95,102.5 C95.2,99.6 95,96.5 95.3,93.3 C95.5,90 95.5,86.4 96.3,83.1 C97.1,79.9 98.3,76.4 100.2,73.9 C102.1,71.3 104.9,69.2 107.8,67.9 C110.7,66.7 114.4,66.4 117.7,66.3 C121.1,66.2 124.7,67 127.9,67.5 C131,68 134,68.8 136.9,69.3 C139.7,69.8 142.3,70.2 144.9,70.4 C147.4,70.6 149.8,70.7 152.4,70.5 C155,70.4 157.4,70 160.2,69.4 C163,68.8 166,67.7 169.1,66.9 C172.3,66.2 175.9,65 179.3,64.8 C182.7,64.6 186.4,64.8 189.5,65.8 C192.6,66.7 195.5,68.6 198,70.6 C200.5,72.6 202.7,75.2 204.5,77.9 C206.3,80.6 207.8,83.6 208.8,86.7 C209.9,89.7 210.4,93 210.7,96.2 C211,99.4 210.8,102.8 210.5,105.8 C210.3,108.9 209.7,111.9 209.3,114.7 Z" android:fillColor="#121212" />
    <path android:pathData="M208.9,55 a6.5,6.5 0 1,0 13,0 a6.5,6.5 0 1,0 -13,0 Z" android:fillColor="#121212" />
    <path android:pathData="M236.2,61.1 a3.6,3.6 0 1,0 7.2,0 a3.6,3.6 0 1,0 -7.2,0 Z" android:fillColor="#121212" />
    <path android:pathData="M91.6,216.2 a3.2,3.2 0 1,0 6.4,0 a3.2,3.2 0 1,0 -6.4,0 Z" android:fillColor="#121212" />
    <path android:pathData="M111,104 a7,7 0 1,0 14,0 a7,7 0 1,0 -14,0 Z" android:fillColor="#FFFFFF" />
    <path android:pathData="M117.5,104.5 a3,3 0 1,0 6,0 a3,3 0 1,0 -6,0 Z" android:fillColor="#121212" />
    <path android:pathData="M126,104 a7,7 0 1,0 14,0 a7,7 0 1,0 -14,0 Z" android:fillColor="#FFFFFF" />
    <path android:pathData="M132.5,104.5 a3,3 0 1,0 6,0 a3,3 0 1,0 -6,0 Z" android:fillColor="#121212" />
    <path android:pathData="M120,126 L124,123 L128,126 L132,123 L136,126" android:fillColor="#00000000" android:strokeColor="#FFFFFF" android:strokeWidth="3" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M36.5,126 a7.5,7.5 0 1,0 15,0 a7.5,7.5 0 1,0 -15,0 Z" android:fillColor="#121212" />
    <path android:pathData="M206,150 C209.3,151 220.7,155.7 226,156 C231.3,156.3 236,152.7 238,152" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="9" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M231,118 L279,118 A5,5 0 0,1 284,123 L284,153 A5,5 0 0,1 279,158 L231,158 A5,5 0 0,1 226,153 L226,123 A5,5 0 0,1 231,118 Z" android:fillColor="#121212" />
    <path android:pathData="M233,123 L277,123 A2,2 0 0,1 279,125 L279,151 A2,2 0 0,1 277,153 L233,153 A2,2 0 0,1 231,151 L231,125 A2,2 0 0,1 233,123 Z" android:fillColor="#9CCFFF" />
    <path android:pathData="M218,157 L290,157 L296,165 L212,165 Z" android:fillColor="#121212" />
    <path android:pathData="M232.5,152 a7.5,7.5 0 1,0 15,0 a7.5,7.5 0 1,0 -15,0 Z" android:fillColor="#121212" />
    <path android:pathData="M96,60 C90,68 89,73 89,75 C89,79 92,82 96,82 C100,82 103,79 103,75 C103,73 102,68 96,60 Z" android:fillColor="#9CCFFF" />
    <path android:pathData="M78,87 C73.8,92.6 73.1,96.1 73.1,97.5 C73.1,100.3 75.2,102.4 78,102.4 C80.8,102.4 82.9,100.3 82.9,97.5 C82.9,96.1 82.2,92.6 78,87 Z" android:fillColor="#9CCFFF" />
    <path android:pathData="M26,182 L58,182" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="4" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M18,198 L44,198" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="4" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M32,214 L60,214" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="4" android:strokeLineCap="round" android:strokeLineJoin="round" />
</vector>
```

### `app/src/main/res/drawable/blek_panik_biru.xml`
```xml
<?xml version="1.0" encoding="utf-8"?>
<!-- Blek (panik, badan biru) - maskot Sinau, flat -->
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="120dp" android:height="120dp"
    android:viewportWidth="300" android:viewportHeight="300">
    <path android:pathData="M94,262 a52,5.5 0 1,0 104,0 a52,5.5 0 1,0 -104,0 Z" android:fillColor="#121212" android:fillAlpha="0.08" />
    <path android:pathData="M140,182 C137,187 129,203.3 122,212 C115,220.7 102,230.3 98,234" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="9" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M160,184 C165.3,188 187.7,197 192,208 C196.3,219 187,243 186,250" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="9" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M105,240 C105,230 87,230 82,240 Z" android:fillColor="#121212" />
    <path android:pathData="M181,255 C181,245 199,245 204,255 Z" android:fillColor="#121212" />
    <path android:pathData="M94,132 C89.3,129.3 74,117.3 66,116 C58,114.7 49.3,122.7 46,124" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="9" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M209.3,114.7 C208.9,117.6 208.5,120.2 208.1,122.8 C207.8,125.4 207.6,127.9 207.4,130.4 C207.3,132.9 207.2,135.4 207.2,138 C207.2,140.6 207.3,143.2 207.3,145.9 C207.2,148.7 207.3,151.6 206.9,154.4 C206.4,157.2 205.9,160.2 204.6,162.7 C203.4,165.2 201.7,167.6 199.6,169.5 C197.6,171.4 195,172.9 192.4,174.1 C189.9,175.4 187.1,176.2 184.5,177 C181.9,177.9 179.3,178.5 176.8,179.2 C174.3,179.9 171.9,180.6 169.5,181.2 C167,181.8 164.7,182.1 162.3,182.9 C159.9,183.6 157.7,183 155.1,185.5 C152.6,188 150.3,194.2 147.1,198.1 C143.9,201.9 138.8,209.7 135.9,208.7 C133.1,207.6 131.8,196.3 130.1,191.5 C128.4,186.8 127.6,182.8 125.7,180.4 C123.8,178 121.3,178.1 118.9,177.1 C116.5,176.1 113.9,175.3 111.3,174.3 C108.7,173.2 106,172.2 103.4,170.9 C100.7,169.6 97.9,168.1 95.6,166.3 C93.2,164.4 90.8,162.3 89.1,159.8 C87.5,157.4 86.1,154.5 85.4,151.6 C84.7,148.8 84.7,145.6 84.9,142.6 C85.1,139.6 85.9,136.5 86.6,133.7 C87.4,130.8 88.5,128.1 89.4,125.5 C90.3,122.8 91.4,120.4 92.1,117.9 C92.9,115.4 93.6,113 94.1,110.5 C94.5,107.9 94.8,105.3 95,102.5 C95.2,99.6 95,96.5 95.3,93.3 C95.5,90 95.5,86.4 96.3,83.1 C97.1,79.9 98.3,76.4 100.2,73.9 C102.1,71.3 104.9,69.2 107.8,67.9 C110.7,66.7 114.4,66.4 117.7,66.3 C121.1,66.2 124.7,67 127.9,67.5 C131,68 134,68.8 136.9,69.3 C139.7,69.8 142.3,70.2 144.9,70.4 C147.4,70.6 149.8,70.7 152.4,70.5 C155,70.4 157.4,70 160.2,69.4 C163,68.8 166,67.7 169.1,66.9 C172.3,66.2 175.9,65 179.3,64.8 C182.7,64.6 186.4,64.8 189.5,65.8 C192.6,66.7 195.5,68.6 198,70.6 C200.5,72.6 202.7,75.2 204.5,77.9 C206.3,80.6 207.8,83.6 208.8,86.7 C209.9,89.7 210.4,93 210.7,96.2 C211,99.4 210.8,102.8 210.5,105.8 C210.3,108.9 209.7,111.9 209.3,114.7 Z" android:fillColor="#9CCFFF" />
    <path android:pathData="M208.9,55 a6.5,6.5 0 1,0 13,0 a6.5,6.5 0 1,0 -13,0 Z" android:fillColor="#9CCFFF" />
    <path android:pathData="M236.2,61.1 a3.6,3.6 0 1,0 7.2,0 a3.6,3.6 0 1,0 -7.2,0 Z" android:fillColor="#9CCFFF" />
    <path android:pathData="M91.6,216.2 a3.2,3.2 0 1,0 6.4,0 a3.2,3.2 0 1,0 -6.4,0 Z" android:fillColor="#9CCFFF" />
    <path android:pathData="M111,104 a7,7 0 1,0 14,0 a7,7 0 1,0 -14,0 Z" android:fillColor="#FFFFFF" />
    <path android:pathData="M117.5,104.5 a3,3 0 1,0 6,0 a3,3 0 1,0 -6,0 Z" android:fillColor="#121212" />
    <path android:pathData="M126,104 a7,7 0 1,0 14,0 a7,7 0 1,0 -14,0 Z" android:fillColor="#FFFFFF" />
    <path android:pathData="M132.5,104.5 a3,3 0 1,0 6,0 a3,3 0 1,0 -6,0 Z" android:fillColor="#121212" />
    <path android:pathData="M120,126 L124,123 L128,126 L132,123 L136,126" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="3" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M36.5,126 a7.5,7.5 0 1,0 15,0 a7.5,7.5 0 1,0 -15,0 Z" android:fillColor="#121212" />
    <path android:pathData="M206,150 C209.3,151 220.7,155.7 226,156 C231.3,156.3 236,152.7 238,152" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="9" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M231,118 L279,118 A5,5 0 0,1 284,123 L284,153 A5,5 0 0,1 279,158 L231,158 A5,5 0 0,1 226,153 L226,123 A5,5 0 0,1 231,118 Z" android:fillColor="#121212" />
    <path android:pathData="M233,123 L277,123 A2,2 0 0,1 279,125 L279,151 A2,2 0 0,1 277,153 L233,153 A2,2 0 0,1 231,151 L231,125 A2,2 0 0,1 233,123 Z" android:fillColor="#9CCFFF" />
    <path android:pathData="M218,157 L290,157 L296,165 L212,165 Z" android:fillColor="#121212" />
    <path android:pathData="M232.5,152 a7.5,7.5 0 1,0 15,0 a7.5,7.5 0 1,0 -15,0 Z" android:fillColor="#121212" />
    <path android:pathData="M96,60 C90,68 89,73 89,75 C89,79 92,82 96,82 C100,82 103,79 103,75 C103,73 102,68 96,60 Z" android:fillColor="#9CCFFF" />
    <path android:pathData="M78,87 C73.8,92.6 73.1,96.1 73.1,97.5 C73.1,100.3 75.2,102.4 78,102.4 C80.8,102.4 82.9,100.3 82.9,97.5 C82.9,96.1 82.2,92.6 78,87 Z" android:fillColor="#9CCFFF" />
    <path android:pathData="M26,182 L58,182" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="4" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M18,198 L44,198" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="4" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M32,214 L60,214" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="4" android:strokeLineCap="round" android:strokeLineJoin="round" />
</vector>
```

### `app/src/main/res/drawable/blek_panik_hijau.xml`
```xml
<?xml version="1.0" encoding="utf-8"?>
<!-- Blek (panik, badan hijau) - maskot Sinau, flat -->
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="120dp" android:height="120dp"
    android:viewportWidth="300" android:viewportHeight="300">
    <path android:pathData="M94,262 a52,5.5 0 1,0 104,0 a52,5.5 0 1,0 -104,0 Z" android:fillColor="#121212" android:fillAlpha="0.08" />
    <path android:pathData="M140,182 C137,187 129,203.3 122,212 C115,220.7 102,230.3 98,234" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="9" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M160,184 C165.3,188 187.7,197 192,208 C196.3,219 187,243 186,250" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="9" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M105,240 C105,230 87,230 82,240 Z" android:fillColor="#121212" />
    <path android:pathData="M181,255 C181,245 199,245 204,255 Z" android:fillColor="#121212" />
    <path android:pathData="M94,132 C89.3,129.3 74,117.3 66,116 C58,114.7 49.3,122.7 46,124" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="9" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M209.3,114.7 C208.9,117.6 208.5,120.2 208.1,122.8 C207.8,125.4 207.6,127.9 207.4,130.4 C207.3,132.9 207.2,135.4 207.2,138 C207.2,140.6 207.3,143.2 207.3,145.9 C207.2,148.7 207.3,151.6 206.9,154.4 C206.4,157.2 205.9,160.2 204.6,162.7 C203.4,165.2 201.7,167.6 199.6,169.5 C197.6,171.4 195,172.9 192.4,174.1 C189.9,175.4 187.1,176.2 184.5,177 C181.9,177.9 179.3,178.5 176.8,179.2 C174.3,179.9 171.9,180.6 169.5,181.2 C167,181.8 164.7,182.1 162.3,182.9 C159.9,183.6 157.7,183 155.1,185.5 C152.6,188 150.3,194.2 147.1,198.1 C143.9,201.9 138.8,209.7 135.9,208.7 C133.1,207.6 131.8,196.3 130.1,191.5 C128.4,186.8 127.6,182.8 125.7,180.4 C123.8,178 121.3,178.1 118.9,177.1 C116.5,176.1 113.9,175.3 111.3,174.3 C108.7,173.2 106,172.2 103.4,170.9 C100.7,169.6 97.9,168.1 95.6,166.3 C93.2,164.4 90.8,162.3 89.1,159.8 C87.5,157.4 86.1,154.5 85.4,151.6 C84.7,148.8 84.7,145.6 84.9,142.6 C85.1,139.6 85.9,136.5 86.6,133.7 C87.4,130.8 88.5,128.1 89.4,125.5 C90.3,122.8 91.4,120.4 92.1,117.9 C92.9,115.4 93.6,113 94.1,110.5 C94.5,107.9 94.8,105.3 95,102.5 C95.2,99.6 95,96.5 95.3,93.3 C95.5,90 95.5,86.4 96.3,83.1 C97.1,79.9 98.3,76.4 100.2,73.9 C102.1,71.3 104.9,69.2 107.8,67.9 C110.7,66.7 114.4,66.4 117.7,66.3 C121.1,66.2 124.7,67 127.9,67.5 C131,68 134,68.8 136.9,69.3 C139.7,69.8 142.3,70.2 144.9,70.4 C147.4,70.6 149.8,70.7 152.4,70.5 C155,70.4 157.4,70 160.2,69.4 C163,68.8 166,67.7 169.1,66.9 C172.3,66.2 175.9,65 179.3,64.8 C182.7,64.6 186.4,64.8 189.5,65.8 C192.6,66.7 195.5,68.6 198,70.6 C200.5,72.6 202.7,75.2 204.5,77.9 C206.3,80.6 207.8,83.6 208.8,86.7 C209.9,89.7 210.4,93 210.7,96.2 C211,99.4 210.8,102.8 210.5,105.8 C210.3,108.9 209.7,111.9 209.3,114.7 Z" android:fillColor="#8EE3AC" />
    <path android:pathData="M208.9,55 a6.5,6.5 0 1,0 13,0 a6.5,6.5 0 1,0 -13,0 Z" android:fillColor="#8EE3AC" />
    <path android:pathData="M236.2,61.1 a3.6,3.6 0 1,0 7.2,0 a3.6,3.6 0 1,0 -7.2,0 Z" android:fillColor="#8EE3AC" />
    <path android:pathData="M91.6,216.2 a3.2,3.2 0 1,0 6.4,0 a3.2,3.2 0 1,0 -6.4,0 Z" android:fillColor="#8EE3AC" />
    <path android:pathData="M111,104 a7,7 0 1,0 14,0 a7,7 0 1,0 -14,0 Z" android:fillColor="#FFFFFF" />
    <path android:pathData="M117.5,104.5 a3,3 0 1,0 6,0 a3,3 0 1,0 -6,0 Z" android:fillColor="#121212" />
    <path android:pathData="M126,104 a7,7 0 1,0 14,0 a7,7 0 1,0 -14,0 Z" android:fillColor="#FFFFFF" />
    <path android:pathData="M132.5,104.5 a3,3 0 1,0 6,0 a3,3 0 1,0 -6,0 Z" android:fillColor="#121212" />
    <path android:pathData="M120,126 L124,123 L128,126 L132,123 L136,126" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="3" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M36.5,126 a7.5,7.5 0 1,0 15,0 a7.5,7.5 0 1,0 -15,0 Z" android:fillColor="#121212" />
    <path android:pathData="M206,150 C209.3,151 220.7,155.7 226,156 C231.3,156.3 236,152.7 238,152" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="9" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M231,118 L279,118 A5,5 0 0,1 284,123 L284,153 A5,5 0 0,1 279,158 L231,158 A5,5 0 0,1 226,153 L226,123 A5,5 0 0,1 231,118 Z" android:fillColor="#121212" />
    <path android:pathData="M233,123 L277,123 A2,2 0 0,1 279,125 L279,151 A2,2 0 0,1 277,153 L233,153 A2,2 0 0,1 231,151 L231,125 A2,2 0 0,1 233,123 Z" android:fillColor="#9CCFFF" />
    <path android:pathData="M218,157 L290,157 L296,165 L212,165 Z" android:fillColor="#121212" />
    <path android:pathData="M232.5,152 a7.5,7.5 0 1,0 15,0 a7.5,7.5 0 1,0 -15,0 Z" android:fillColor="#121212" />
    <path android:pathData="M96,60 C90,68 89,73 89,75 C89,79 92,82 96,82 C100,82 103,79 103,75 C103,73 102,68 96,60 Z" android:fillColor="#9CCFFF" />
    <path android:pathData="M78,87 C73.8,92.6 73.1,96.1 73.1,97.5 C73.1,100.3 75.2,102.4 78,102.4 C80.8,102.4 82.9,100.3 82.9,97.5 C82.9,96.1 82.2,92.6 78,87 Z" android:fillColor="#9CCFFF" />
    <path android:pathData="M26,182 L58,182" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="4" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M18,198 L44,198" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="4" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M32,214 L60,214" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="4" android:strokeLineCap="round" android:strokeLineJoin="round" />
</vector>
```

### `app/src/main/res/drawable/blek_panik_pink.xml`
```xml
<?xml version="1.0" encoding="utf-8"?>
<!-- Blek (panik, badan pink) - maskot Sinau, flat -->
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="120dp" android:height="120dp"
    android:viewportWidth="300" android:viewportHeight="300">
    <path android:pathData="M94,262 a52,5.5 0 1,0 104,0 a52,5.5 0 1,0 -104,0 Z" android:fillColor="#121212" android:fillAlpha="0.08" />
    <path android:pathData="M140,182 C137,187 129,203.3 122,212 C115,220.7 102,230.3 98,234" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="9" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M160,184 C165.3,188 187.7,197 192,208 C196.3,219 187,243 186,250" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="9" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M105,240 C105,230 87,230 82,240 Z" android:fillColor="#121212" />
    <path android:pathData="M181,255 C181,245 199,245 204,255 Z" android:fillColor="#121212" />
    <path android:pathData="M94,132 C89.3,129.3 74,117.3 66,116 C58,114.7 49.3,122.7 46,124" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="9" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M209.3,114.7 C208.9,117.6 208.5,120.2 208.1,122.8 C207.8,125.4 207.6,127.9 207.4,130.4 C207.3,132.9 207.2,135.4 207.2,138 C207.2,140.6 207.3,143.2 207.3,145.9 C207.2,148.7 207.3,151.6 206.9,154.4 C206.4,157.2 205.9,160.2 204.6,162.7 C203.4,165.2 201.7,167.6 199.6,169.5 C197.6,171.4 195,172.9 192.4,174.1 C189.9,175.4 187.1,176.2 184.5,177 C181.9,177.9 179.3,178.5 176.8,179.2 C174.3,179.9 171.9,180.6 169.5,181.2 C167,181.8 164.7,182.1 162.3,182.9 C159.9,183.6 157.7,183 155.1,185.5 C152.6,188 150.3,194.2 147.1,198.1 C143.9,201.9 138.8,209.7 135.9,208.7 C133.1,207.6 131.8,196.3 130.1,191.5 C128.4,186.8 127.6,182.8 125.7,180.4 C123.8,178 121.3,178.1 118.9,177.1 C116.5,176.1 113.9,175.3 111.3,174.3 C108.7,173.2 106,172.2 103.4,170.9 C100.7,169.6 97.9,168.1 95.6,166.3 C93.2,164.4 90.8,162.3 89.1,159.8 C87.5,157.4 86.1,154.5 85.4,151.6 C84.7,148.8 84.7,145.6 84.9,142.6 C85.1,139.6 85.9,136.5 86.6,133.7 C87.4,130.8 88.5,128.1 89.4,125.5 C90.3,122.8 91.4,120.4 92.1,117.9 C92.9,115.4 93.6,113 94.1,110.5 C94.5,107.9 94.8,105.3 95,102.5 C95.2,99.6 95,96.5 95.3,93.3 C95.5,90 95.5,86.4 96.3,83.1 C97.1,79.9 98.3,76.4 100.2,73.9 C102.1,71.3 104.9,69.2 107.8,67.9 C110.7,66.7 114.4,66.4 117.7,66.3 C121.1,66.2 124.7,67 127.9,67.5 C131,68 134,68.8 136.9,69.3 C139.7,69.8 142.3,70.2 144.9,70.4 C147.4,70.6 149.8,70.7 152.4,70.5 C155,70.4 157.4,70 160.2,69.4 C163,68.8 166,67.7 169.1,66.9 C172.3,66.2 175.9,65 179.3,64.8 C182.7,64.6 186.4,64.8 189.5,65.8 C192.6,66.7 195.5,68.6 198,70.6 C200.5,72.6 202.7,75.2 204.5,77.9 C206.3,80.6 207.8,83.6 208.8,86.7 C209.9,89.7 210.4,93 210.7,96.2 C211,99.4 210.8,102.8 210.5,105.8 C210.3,108.9 209.7,111.9 209.3,114.7 Z" android:fillColor="#FF9ECB" />
    <path android:pathData="M208.9,55 a6.5,6.5 0 1,0 13,0 a6.5,6.5 0 1,0 -13,0 Z" android:fillColor="#FF9ECB" />
    <path android:pathData="M236.2,61.1 a3.6,3.6 0 1,0 7.2,0 a3.6,3.6 0 1,0 -7.2,0 Z" android:fillColor="#FF9ECB" />
    <path android:pathData="M91.6,216.2 a3.2,3.2 0 1,0 6.4,0 a3.2,3.2 0 1,0 -6.4,0 Z" android:fillColor="#FF9ECB" />
    <path android:pathData="M111,104 a7,7 0 1,0 14,0 a7,7 0 1,0 -14,0 Z" android:fillColor="#FFFFFF" />
    <path android:pathData="M117.5,104.5 a3,3 0 1,0 6,0 a3,3 0 1,0 -6,0 Z" android:fillColor="#121212" />
    <path android:pathData="M126,104 a7,7 0 1,0 14,0 a7,7 0 1,0 -14,0 Z" android:fillColor="#FFFFFF" />
    <path android:pathData="M132.5,104.5 a3,3 0 1,0 6,0 a3,3 0 1,0 -6,0 Z" android:fillColor="#121212" />
    <path android:pathData="M120,126 L124,123 L128,126 L132,123 L136,126" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="3" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M36.5,126 a7.5,7.5 0 1,0 15,0 a7.5,7.5 0 1,0 -15,0 Z" android:fillColor="#121212" />
    <path android:pathData="M206,150 C209.3,151 220.7,155.7 226,156 C231.3,156.3 236,152.7 238,152" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="9" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M231,118 L279,118 A5,5 0 0,1 284,123 L284,153 A5,5 0 0,1 279,158 L231,158 A5,5 0 0,1 226,153 L226,123 A5,5 0 0,1 231,118 Z" android:fillColor="#121212" />
    <path android:pathData="M233,123 L277,123 A2,2 0 0,1 279,125 L279,151 A2,2 0 0,1 277,153 L233,153 A2,2 0 0,1 231,151 L231,125 A2,2 0 0,1 233,123 Z" android:fillColor="#9CCFFF" />
    <path android:pathData="M218,157 L290,157 L296,165 L212,165 Z" android:fillColor="#121212" />
    <path android:pathData="M232.5,152 a7.5,7.5 0 1,0 15,0 a7.5,7.5 0 1,0 -15,0 Z" android:fillColor="#121212" />
    <path android:pathData="M96,60 C90,68 89,73 89,75 C89,79 92,82 96,82 C100,82 103,79 103,75 C103,73 102,68 96,60 Z" android:fillColor="#9CCFFF" />
    <path android:pathData="M78,87 C73.8,92.6 73.1,96.1 73.1,97.5 C73.1,100.3 75.2,102.4 78,102.4 C80.8,102.4 82.9,100.3 82.9,97.5 C82.9,96.1 82.2,92.6 78,87 Z" android:fillColor="#9CCFFF" />
    <path android:pathData="M26,182 L58,182" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="4" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M18,198 L44,198" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="4" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M32,214 L60,214" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="4" android:strokeLineCap="round" android:strokeLineJoin="round" />
</vector>
```

### `app/src/main/res/drawable/blek_senang.xml`
```xml
<?xml version="1.0" encoding="utf-8"?>
<!-- Blek (senang) - maskot Sinau, flat -->
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="120dp" android:height="120dp"
    android:viewportWidth="300" android:viewportHeight="300">
    <path android:pathData="M110,268 a40,5 0 1,0 80,0 a40,5 0 1,0 -80,0 Z" android:fillColor="#121212" android:fillAlpha="0.08" />
    <path android:pathData="M136,176 C133.7,179.7 122,191.7 122,198 C122,204.3 133.7,211.3 136,214" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="9" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M164,176 C166.3,179.7 178,191.7 178,198 C178,204.3 166.3,211.3 164,214" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="9" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M149,219 C149,209 131,209 126,219 Z" android:fillColor="#121212" />
    <path android:pathData="M151,219 C151,209 169,209 174,219 Z" android:fillColor="#121212" />
    <path android:pathData="M98,110 C93.7,105 77.7,90.3 72,80 C66.3,69.7 65.3,53.3 64,48" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="9" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M202,110 C206.3,105 222.3,90.3 228,80 C233.7,69.7 234.7,53.3 236,48" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="9" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M210.8,120 C209.8,122.7 208.8,125.1 207.9,127.6 C207,130.1 206.2,132.4 205.5,134.9 C204.8,137.3 204.2,139.7 203.6,142.2 C203.1,144.7 202.6,147.4 202,150 C201.3,152.7 200.8,155.6 199.8,158.2 C198.7,160.8 197.5,163.6 195.8,165.8 C194,168 191.8,169.9 189.4,171.3 C187,172.7 184.1,173.6 181.3,174.3 C178.6,174.9 175.7,175.1 172.9,175.4 C170.2,175.6 167.5,175.7 165,175.8 C162.4,175.9 159.9,176.1 157.4,176.1 C154.9,176.2 152.5,176 150,176.2 C147.5,176.4 145.5,175.3 142.5,177.2 C139.4,179.1 135.8,184.7 131.9,187.7 C127.9,190.8 121.2,197.3 118.7,195.6 C116.1,194 117.3,182.6 116.7,177.7 C116.1,172.7 116.1,168.6 114.8,165.8 C113.5,163.1 111,162.6 108.9,161.1 C106.8,159.6 104.5,158.3 102.2,156.7 C99.9,155.1 97.4,153.6 95.1,151.7 C92.9,149.8 90.4,147.8 88.5,145.5 C86.6,143.1 84.8,140.5 83.7,137.8 C82.6,135 81.9,131.9 81.8,129 C81.8,126 82.4,122.9 83.2,120 C84.1,117.1 85.6,114.3 86.9,111.7 C88.3,109.1 90,106.7 91.4,104.3 C92.9,101.9 94.4,99.8 95.7,97.5 C97,95.2 98.2,93.1 99.2,90.7 C100.3,88.3 101.1,85.8 101.9,83.1 C102.7,80.3 103.2,77.3 104.2,74.2 C105.1,71.1 105.9,67.5 107.4,64.5 C108.9,61.5 110.8,58.4 113.2,56.3 C115.6,54.3 118.8,52.8 121.9,52.2 C125,51.6 128.7,52.1 132,52.7 C135.3,53.4 138.6,55 141.6,56.1 C144.6,57.3 147.3,58.8 150,59.9 C152.7,61 155.1,61.9 157.5,62.7 C160,63.5 162.3,64.1 164.9,64.4 C167.4,64.8 169.9,65 172.8,65 C175.6,65 178.7,64.6 182,64.6 C185.3,64.5 189,64.2 192.4,64.8 C195.7,65.3 199.3,66.3 202.1,67.9 C204.9,69.5 207.4,71.9 209.4,74.4 C211.4,77 212.9,80 214.1,83 C215.3,86 216.1,89.3 216.4,92.5 C216.8,95.7 216.6,99.1 216.2,102.3 C215.8,105.4 214.8,108.6 213.9,111.6 C213,114.5 211.8,117.3 210.8,120 Z" android:fillColor="#121212" />
    <path android:pathData="M223.3,63.1 a6.5,6.5 0 1,0 13,0 a6.5,6.5 0 1,0 -13,0 Z" android:fillColor="#121212" />
    <path android:pathData="M248.7,74.3 a3.6,3.6 0 1,0 7.2,0 a3.6,3.6 0 1,0 -7.2,0 Z" android:fillColor="#121212" />
    <path android:pathData="M73.7,194 a3.2,3.2 0 1,0 6.4,0 a3.2,3.2 0 1,0 -6.4,0 Z" android:fillColor="#121212" />
    <path android:pathData="M115,100 Q120,93 125,100" android:fillColor="#00000000" android:strokeColor="#FFFFFF" android:strokeWidth="3.6" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M130,100 Q135,93 140,100" android:fillColor="#00000000" android:strokeColor="#FFFFFF" android:strokeWidth="3.6" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M120,112 Q128,128 136,112 Z" android:fillColor="#FF9ECB" />
    <path android:pathData="M56.5,44 a7.5,7.5 0 1,0 15,0 a7.5,7.5 0 1,0 -15,0 Z" android:fillColor="#121212" />
    <path android:pathData="M228.5,44 a7.5,7.5 0 1,0 15,0 a7.5,7.5 0 1,0 -15,0 Z" android:fillColor="#121212" />
    <path android:pathData="M35.8,115.5 L46.1,119.3 L44.2,124.5 L33.9,120.7 Z" android:fillColor="#FF9ECB" />
    <path android:pathData="M245.9,118.4 L255.4,112.9 L258.1,117.6 L248.6,123.1 Z" android:fillColor="#8EE3AC" />
    <path android:pathData="M60.6,166 L67.6,174.4 L63.4,178 L56.4,169.6 Z" android:fillColor="#9CCFFF" />
    <path android:pathData="M232.1,176.2 L242.9,174.3 L243.9,179.8 L233.1,181.7 Z" android:fillColor="#FF9ECB" />
    <path android:pathData="M145.4,19.9 L156,22.8 L154.6,28.1 L144,25.2 Z" android:fillColor="#8EE3AC" />
    <path android:pathData="M94,29.4 L102.4,22.4 L106,26.6 L97.6,33.6 Z" android:fillColor="#9CCFFF" />
    <path android:pathData="M197.1,20.6 L206.1,26.9 L202.9,31.4 L193.9,25.1 Z" android:fillColor="#FF9ECB" />
</vector>
```

### `app/src/main/res/drawable/blek_senang_biru.xml`
```xml
<?xml version="1.0" encoding="utf-8"?>
<!-- Blek (senang, badan biru) - maskot Sinau, flat -->
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="120dp" android:height="120dp"
    android:viewportWidth="300" android:viewportHeight="300">
    <path android:pathData="M110,268 a40,5 0 1,0 80,0 a40,5 0 1,0 -80,0 Z" android:fillColor="#121212" android:fillAlpha="0.08" />
    <path android:pathData="M136,176 C133.7,179.7 122,191.7 122,198 C122,204.3 133.7,211.3 136,214" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="9" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M164,176 C166.3,179.7 178,191.7 178,198 C178,204.3 166.3,211.3 164,214" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="9" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M149,219 C149,209 131,209 126,219 Z" android:fillColor="#121212" />
    <path android:pathData="M151,219 C151,209 169,209 174,219 Z" android:fillColor="#121212" />
    <path android:pathData="M98,110 C93.7,105 77.7,90.3 72,80 C66.3,69.7 65.3,53.3 64,48" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="9" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M202,110 C206.3,105 222.3,90.3 228,80 C233.7,69.7 234.7,53.3 236,48" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="9" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M210.8,120 C209.8,122.7 208.8,125.1 207.9,127.6 C207,130.1 206.2,132.4 205.5,134.9 C204.8,137.3 204.2,139.7 203.6,142.2 C203.1,144.7 202.6,147.4 202,150 C201.3,152.7 200.8,155.6 199.8,158.2 C198.7,160.8 197.5,163.6 195.8,165.8 C194,168 191.8,169.9 189.4,171.3 C187,172.7 184.1,173.6 181.3,174.3 C178.6,174.9 175.7,175.1 172.9,175.4 C170.2,175.6 167.5,175.7 165,175.8 C162.4,175.9 159.9,176.1 157.4,176.1 C154.9,176.2 152.5,176 150,176.2 C147.5,176.4 145.5,175.3 142.5,177.2 C139.4,179.1 135.8,184.7 131.9,187.7 C127.9,190.8 121.2,197.3 118.7,195.6 C116.1,194 117.3,182.6 116.7,177.7 C116.1,172.7 116.1,168.6 114.8,165.8 C113.5,163.1 111,162.6 108.9,161.1 C106.8,159.6 104.5,158.3 102.2,156.7 C99.9,155.1 97.4,153.6 95.1,151.7 C92.9,149.8 90.4,147.8 88.5,145.5 C86.6,143.1 84.8,140.5 83.7,137.8 C82.6,135 81.9,131.9 81.8,129 C81.8,126 82.4,122.9 83.2,120 C84.1,117.1 85.6,114.3 86.9,111.7 C88.3,109.1 90,106.7 91.4,104.3 C92.9,101.9 94.4,99.8 95.7,97.5 C97,95.2 98.2,93.1 99.2,90.7 C100.3,88.3 101.1,85.8 101.9,83.1 C102.7,80.3 103.2,77.3 104.2,74.2 C105.1,71.1 105.9,67.5 107.4,64.5 C108.9,61.5 110.8,58.4 113.2,56.3 C115.6,54.3 118.8,52.8 121.9,52.2 C125,51.6 128.7,52.1 132,52.7 C135.3,53.4 138.6,55 141.6,56.1 C144.6,57.3 147.3,58.8 150,59.9 C152.7,61 155.1,61.9 157.5,62.7 C160,63.5 162.3,64.1 164.9,64.4 C167.4,64.8 169.9,65 172.8,65 C175.6,65 178.7,64.6 182,64.6 C185.3,64.5 189,64.2 192.4,64.8 C195.7,65.3 199.3,66.3 202.1,67.9 C204.9,69.5 207.4,71.9 209.4,74.4 C211.4,77 212.9,80 214.1,83 C215.3,86 216.1,89.3 216.4,92.5 C216.8,95.7 216.6,99.1 216.2,102.3 C215.8,105.4 214.8,108.6 213.9,111.6 C213,114.5 211.8,117.3 210.8,120 Z" android:fillColor="#9CCFFF" />
    <path android:pathData="M223.3,63.1 a6.5,6.5 0 1,0 13,0 a6.5,6.5 0 1,0 -13,0 Z" android:fillColor="#9CCFFF" />
    <path android:pathData="M248.7,74.3 a3.6,3.6 0 1,0 7.2,0 a3.6,3.6 0 1,0 -7.2,0 Z" android:fillColor="#9CCFFF" />
    <path android:pathData="M73.7,194 a3.2,3.2 0 1,0 6.4,0 a3.2,3.2 0 1,0 -6.4,0 Z" android:fillColor="#9CCFFF" />
    <path android:pathData="M115,100 Q120,93 125,100" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="3.6" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M130,100 Q135,93 140,100" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="3.6" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M120,112 Q128,128 136,112 Z" android:fillColor="#121212" />
    <path android:pathData="M56.5,44 a7.5,7.5 0 1,0 15,0 a7.5,7.5 0 1,0 -15,0 Z" android:fillColor="#121212" />
    <path android:pathData="M228.5,44 a7.5,7.5 0 1,0 15,0 a7.5,7.5 0 1,0 -15,0 Z" android:fillColor="#121212" />
    <path android:pathData="M35.8,115.5 L46.1,119.3 L44.2,124.5 L33.9,120.7 Z" android:fillColor="#FF9ECB" />
    <path android:pathData="M245.9,118.4 L255.4,112.9 L258.1,117.6 L248.6,123.1 Z" android:fillColor="#8EE3AC" />
    <path android:pathData="M60.6,166 L67.6,174.4 L63.4,178 L56.4,169.6 Z" android:fillColor="#9CCFFF" />
    <path android:pathData="M232.1,176.2 L242.9,174.3 L243.9,179.8 L233.1,181.7 Z" android:fillColor="#FF9ECB" />
    <path android:pathData="M145.4,19.9 L156,22.8 L154.6,28.1 L144,25.2 Z" android:fillColor="#8EE3AC" />
    <path android:pathData="M94,29.4 L102.4,22.4 L106,26.6 L97.6,33.6 Z" android:fillColor="#9CCFFF" />
    <path android:pathData="M197.1,20.6 L206.1,26.9 L202.9,31.4 L193.9,25.1 Z" android:fillColor="#FF9ECB" />
</vector>
```

### `app/src/main/res/drawable/blek_senang_hijau.xml`
```xml
<?xml version="1.0" encoding="utf-8"?>
<!-- Blek (senang, badan hijau) - maskot Sinau, flat -->
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="120dp" android:height="120dp"
    android:viewportWidth="300" android:viewportHeight="300">
    <path android:pathData="M110,268 a40,5 0 1,0 80,0 a40,5 0 1,0 -80,0 Z" android:fillColor="#121212" android:fillAlpha="0.08" />
    <path android:pathData="M136,176 C133.7,179.7 122,191.7 122,198 C122,204.3 133.7,211.3 136,214" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="9" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M164,176 C166.3,179.7 178,191.7 178,198 C178,204.3 166.3,211.3 164,214" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="9" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M149,219 C149,209 131,209 126,219 Z" android:fillColor="#121212" />
    <path android:pathData="M151,219 C151,209 169,209 174,219 Z" android:fillColor="#121212" />
    <path android:pathData="M98,110 C93.7,105 77.7,90.3 72,80 C66.3,69.7 65.3,53.3 64,48" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="9" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M202,110 C206.3,105 222.3,90.3 228,80 C233.7,69.7 234.7,53.3 236,48" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="9" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M210.8,120 C209.8,122.7 208.8,125.1 207.9,127.6 C207,130.1 206.2,132.4 205.5,134.9 C204.8,137.3 204.2,139.7 203.6,142.2 C203.1,144.7 202.6,147.4 202,150 C201.3,152.7 200.8,155.6 199.8,158.2 C198.7,160.8 197.5,163.6 195.8,165.8 C194,168 191.8,169.9 189.4,171.3 C187,172.7 184.1,173.6 181.3,174.3 C178.6,174.9 175.7,175.1 172.9,175.4 C170.2,175.6 167.5,175.7 165,175.8 C162.4,175.9 159.9,176.1 157.4,176.1 C154.9,176.2 152.5,176 150,176.2 C147.5,176.4 145.5,175.3 142.5,177.2 C139.4,179.1 135.8,184.7 131.9,187.7 C127.9,190.8 121.2,197.3 118.7,195.6 C116.1,194 117.3,182.6 116.7,177.7 C116.1,172.7 116.1,168.6 114.8,165.8 C113.5,163.1 111,162.6 108.9,161.1 C106.8,159.6 104.5,158.3 102.2,156.7 C99.9,155.1 97.4,153.6 95.1,151.7 C92.9,149.8 90.4,147.8 88.5,145.5 C86.6,143.1 84.8,140.5 83.7,137.8 C82.6,135 81.9,131.9 81.8,129 C81.8,126 82.4,122.9 83.2,120 C84.1,117.1 85.6,114.3 86.9,111.7 C88.3,109.1 90,106.7 91.4,104.3 C92.9,101.9 94.4,99.8 95.7,97.5 C97,95.2 98.2,93.1 99.2,90.7 C100.3,88.3 101.1,85.8 101.9,83.1 C102.7,80.3 103.2,77.3 104.2,74.2 C105.1,71.1 105.9,67.5 107.4,64.5 C108.9,61.5 110.8,58.4 113.2,56.3 C115.6,54.3 118.8,52.8 121.9,52.2 C125,51.6 128.7,52.1 132,52.7 C135.3,53.4 138.6,55 141.6,56.1 C144.6,57.3 147.3,58.8 150,59.9 C152.7,61 155.1,61.9 157.5,62.7 C160,63.5 162.3,64.1 164.9,64.4 C167.4,64.8 169.9,65 172.8,65 C175.6,65 178.7,64.6 182,64.6 C185.3,64.5 189,64.2 192.4,64.8 C195.7,65.3 199.3,66.3 202.1,67.9 C204.9,69.5 207.4,71.9 209.4,74.4 C211.4,77 212.9,80 214.1,83 C215.3,86 216.1,89.3 216.4,92.5 C216.8,95.7 216.6,99.1 216.2,102.3 C215.8,105.4 214.8,108.6 213.9,111.6 C213,114.5 211.8,117.3 210.8,120 Z" android:fillColor="#8EE3AC" />
    <path android:pathData="M223.3,63.1 a6.5,6.5 0 1,0 13,0 a6.5,6.5 0 1,0 -13,0 Z" android:fillColor="#8EE3AC" />
    <path android:pathData="M248.7,74.3 a3.6,3.6 0 1,0 7.2,0 a3.6,3.6 0 1,0 -7.2,0 Z" android:fillColor="#8EE3AC" />
    <path android:pathData="M73.7,194 a3.2,3.2 0 1,0 6.4,0 a3.2,3.2 0 1,0 -6.4,0 Z" android:fillColor="#8EE3AC" />
    <path android:pathData="M115,100 Q120,93 125,100" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="3.6" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M130,100 Q135,93 140,100" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="3.6" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M120,112 Q128,128 136,112 Z" android:fillColor="#121212" />
    <path android:pathData="M56.5,44 a7.5,7.5 0 1,0 15,0 a7.5,7.5 0 1,0 -15,0 Z" android:fillColor="#121212" />
    <path android:pathData="M228.5,44 a7.5,7.5 0 1,0 15,0 a7.5,7.5 0 1,0 -15,0 Z" android:fillColor="#121212" />
    <path android:pathData="M35.8,115.5 L46.1,119.3 L44.2,124.5 L33.9,120.7 Z" android:fillColor="#FF9ECB" />
    <path android:pathData="M245.9,118.4 L255.4,112.9 L258.1,117.6 L248.6,123.1 Z" android:fillColor="#8EE3AC" />
    <path android:pathData="M60.6,166 L67.6,174.4 L63.4,178 L56.4,169.6 Z" android:fillColor="#9CCFFF" />
    <path android:pathData="M232.1,176.2 L242.9,174.3 L243.9,179.8 L233.1,181.7 Z" android:fillColor="#FF9ECB" />
    <path android:pathData="M145.4,19.9 L156,22.8 L154.6,28.1 L144,25.2 Z" android:fillColor="#8EE3AC" />
    <path android:pathData="M94,29.4 L102.4,22.4 L106,26.6 L97.6,33.6 Z" android:fillColor="#9CCFFF" />
    <path android:pathData="M197.1,20.6 L206.1,26.9 L202.9,31.4 L193.9,25.1 Z" android:fillColor="#FF9ECB" />
</vector>
```

### `app/src/main/res/drawable/blek_senang_pink.xml`
```xml
<?xml version="1.0" encoding="utf-8"?>
<!-- Blek (senang, badan pink) - maskot Sinau, flat -->
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="120dp" android:height="120dp"
    android:viewportWidth="300" android:viewportHeight="300">
    <path android:pathData="M110,268 a40,5 0 1,0 80,0 a40,5 0 1,0 -80,0 Z" android:fillColor="#121212" android:fillAlpha="0.08" />
    <path android:pathData="M136,176 C133.7,179.7 122,191.7 122,198 C122,204.3 133.7,211.3 136,214" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="9" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M164,176 C166.3,179.7 178,191.7 178,198 C178,204.3 166.3,211.3 164,214" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="9" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M149,219 C149,209 131,209 126,219 Z" android:fillColor="#121212" />
    <path android:pathData="M151,219 C151,209 169,209 174,219 Z" android:fillColor="#121212" />
    <path android:pathData="M98,110 C93.7,105 77.7,90.3 72,80 C66.3,69.7 65.3,53.3 64,48" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="9" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M202,110 C206.3,105 222.3,90.3 228,80 C233.7,69.7 234.7,53.3 236,48" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="9" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M210.8,120 C209.8,122.7 208.8,125.1 207.9,127.6 C207,130.1 206.2,132.4 205.5,134.9 C204.8,137.3 204.2,139.7 203.6,142.2 C203.1,144.7 202.6,147.4 202,150 C201.3,152.7 200.8,155.6 199.8,158.2 C198.7,160.8 197.5,163.6 195.8,165.8 C194,168 191.8,169.9 189.4,171.3 C187,172.7 184.1,173.6 181.3,174.3 C178.6,174.9 175.7,175.1 172.9,175.4 C170.2,175.6 167.5,175.7 165,175.8 C162.4,175.9 159.9,176.1 157.4,176.1 C154.9,176.2 152.5,176 150,176.2 C147.5,176.4 145.5,175.3 142.5,177.2 C139.4,179.1 135.8,184.7 131.9,187.7 C127.9,190.8 121.2,197.3 118.7,195.6 C116.1,194 117.3,182.6 116.7,177.7 C116.1,172.7 116.1,168.6 114.8,165.8 C113.5,163.1 111,162.6 108.9,161.1 C106.8,159.6 104.5,158.3 102.2,156.7 C99.9,155.1 97.4,153.6 95.1,151.7 C92.9,149.8 90.4,147.8 88.5,145.5 C86.6,143.1 84.8,140.5 83.7,137.8 C82.6,135 81.9,131.9 81.8,129 C81.8,126 82.4,122.9 83.2,120 C84.1,117.1 85.6,114.3 86.9,111.7 C88.3,109.1 90,106.7 91.4,104.3 C92.9,101.9 94.4,99.8 95.7,97.5 C97,95.2 98.2,93.1 99.2,90.7 C100.3,88.3 101.1,85.8 101.9,83.1 C102.7,80.3 103.2,77.3 104.2,74.2 C105.1,71.1 105.9,67.5 107.4,64.5 C108.9,61.5 110.8,58.4 113.2,56.3 C115.6,54.3 118.8,52.8 121.9,52.2 C125,51.6 128.7,52.1 132,52.7 C135.3,53.4 138.6,55 141.6,56.1 C144.6,57.3 147.3,58.8 150,59.9 C152.7,61 155.1,61.9 157.5,62.7 C160,63.5 162.3,64.1 164.9,64.4 C167.4,64.8 169.9,65 172.8,65 C175.6,65 178.7,64.6 182,64.6 C185.3,64.5 189,64.2 192.4,64.8 C195.7,65.3 199.3,66.3 202.1,67.9 C204.9,69.5 207.4,71.9 209.4,74.4 C211.4,77 212.9,80 214.1,83 C215.3,86 216.1,89.3 216.4,92.5 C216.8,95.7 216.6,99.1 216.2,102.3 C215.8,105.4 214.8,108.6 213.9,111.6 C213,114.5 211.8,117.3 210.8,120 Z" android:fillColor="#FF9ECB" />
    <path android:pathData="M223.3,63.1 a6.5,6.5 0 1,0 13,0 a6.5,6.5 0 1,0 -13,0 Z" android:fillColor="#FF9ECB" />
    <path android:pathData="M248.7,74.3 a3.6,3.6 0 1,0 7.2,0 a3.6,3.6 0 1,0 -7.2,0 Z" android:fillColor="#FF9ECB" />
    <path android:pathData="M73.7,194 a3.2,3.2 0 1,0 6.4,0 a3.2,3.2 0 1,0 -6.4,0 Z" android:fillColor="#FF9ECB" />
    <path android:pathData="M115,100 Q120,93 125,100" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="3.6" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M130,100 Q135,93 140,100" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="3.6" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M120,112 Q128,128 136,112 Z" android:fillColor="#121212" />
    <path android:pathData="M56.5,44 a7.5,7.5 0 1,0 15,0 a7.5,7.5 0 1,0 -15,0 Z" android:fillColor="#121212" />
    <path android:pathData="M228.5,44 a7.5,7.5 0 1,0 15,0 a7.5,7.5 0 1,0 -15,0 Z" android:fillColor="#121212" />
    <path android:pathData="M35.8,115.5 L46.1,119.3 L44.2,124.5 L33.9,120.7 Z" android:fillColor="#FF9ECB" />
    <path android:pathData="M245.9,118.4 L255.4,112.9 L258.1,117.6 L248.6,123.1 Z" android:fillColor="#8EE3AC" />
    <path android:pathData="M60.6,166 L67.6,174.4 L63.4,178 L56.4,169.6 Z" android:fillColor="#9CCFFF" />
    <path android:pathData="M232.1,176.2 L242.9,174.3 L243.9,179.8 L233.1,181.7 Z" android:fillColor="#FF9ECB" />
    <path android:pathData="M145.4,19.9 L156,22.8 L154.6,28.1 L144,25.2 Z" android:fillColor="#8EE3AC" />
    <path android:pathData="M94,29.4 L102.4,22.4 L106,26.6 L97.6,33.6 Z" android:fillColor="#9CCFFF" />
    <path android:pathData="M197.1,20.6 L206.1,26.9 L202.9,31.4 L193.9,25.1 Z" android:fillColor="#FF9ECB" />
</vector>
```

### `app/src/main/res/drawable/blek_tidur.xml`
```xml
<?xml version="1.0" encoding="utf-8"?>
<!-- Blek (tidur) - maskot Sinau, flat -->
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="120dp" android:height="120dp"
    android:viewportWidth="300" android:viewportHeight="300">
    <path android:pathData="M80,268 a70,5.5 0 1,0 140,0 a70,5.5 0 1,0 -140,0 Z" android:fillColor="#121212" android:fillAlpha="0.08" />
    <path android:pathData="M71,222 L229,222 L229,284 Q150,276 71,284 Z" android:fillColor="#FF9ECB" />
    <path android:pathData="M150,276 Q112.5,266 75,276 L75,218 Q112.5,208 150,218 Z" android:fillColor="#FFFFFF" />
    <path android:pathData="M150,276 Q187.5,266 225,276 L225,218 Q187.5,208 150,218 Z" android:fillColor="#F5F3EF" />
    <path android:pathData="M90,226 L135,224" android:fillColor="#00000000" android:strokeColor="#EBE7E0" android:strokeWidth="3" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M90,234 L135,232" android:fillColor="#00000000" android:strokeColor="#EBE7E0" android:strokeWidth="3" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M90,242 L135,240" android:fillColor="#00000000" android:strokeColor="#EBE7E0" android:strokeWidth="3" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M165,224 L210,226" android:fillColor="#00000000" android:strokeColor="#EBE7E0" android:strokeWidth="3" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M165,232 L210,234" android:fillColor="#00000000" android:strokeColor="#EBE7E0" android:strokeWidth="3" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M165,240 L210,242" android:fillColor="#00000000" android:strokeColor="#EBE7E0" android:strokeWidth="3" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M203.3,194.3 C202.3,196.1 201.3,197.7 200.3,199.4 C199.4,201.1 198.6,202.7 197.9,204.3 C197.1,206 196.5,207.6 195.8,209.4 C195.1,211.1 194.6,212.9 193.9,214.7 C193.2,216.5 192.6,218.5 191.5,220.3 C190.4,222.1 189.2,223.9 187.6,225.3 C185.9,226.7 183.9,228 181.7,228.8 C179.5,229.6 176.9,230 174.4,230.3 C172,230.6 169.4,230.5 167,230.5 C164.6,230.4 162.3,230.3 160,230.2 C157.7,230.1 155.5,230 153.3,229.9 C151.1,229.8 149,229.5 146.8,229.4 C144.6,229.4 142.9,228.5 140.2,229.6 C137.4,230.8 133.9,234.4 130.3,236.3 C126.6,238.1 120.4,242.2 118.3,240.9 C116.1,239.5 117.8,231.7 117.6,228.1 C117.3,224.6 117.6,221.7 116.6,219.7 C115.6,217.7 113.4,217.2 111.6,215.9 C109.9,214.7 107.9,213.7 106,212.4 C104,211.1 102,209.8 100.1,208.4 C98.2,206.9 96.2,205.3 94.6,203.5 C93.1,201.8 91.6,199.8 90.8,197.8 C90,195.8 89.6,193.6 89.7,191.5 C89.8,189.4 90.5,187.3 91.4,185.3 C92.3,183.3 93.8,181.5 95.1,179.7 C96.5,178 98.1,176.4 99.5,174.9 C100.9,173.3 102.4,171.9 103.7,170.4 C104.9,168.9 106.1,167.5 107.1,165.9 C108.2,164.2 109,162.6 109.9,160.7 C110.7,158.8 111.4,156.7 112.4,154.6 C113.3,152.5 114.3,150 115.8,148.1 C117.3,146.1 119.1,144 121.3,142.7 C123.6,141.4 126.4,140.6 129.2,140.4 C131.9,140.2 135.1,140.8 138,141.5 C140.8,142.2 143.7,143.5 146.2,144.6 C148.8,145.6 151.1,146.8 153.4,147.8 C155.7,148.8 157.7,149.6 159.8,150.3 C162,151 164,151.6 166.2,152.1 C168.4,152.5 170.6,152.8 173.1,153 C175.6,153.2 178.3,153.1 181.2,153.3 C184.1,153.5 187.4,153.6 190.3,154.2 C193.2,154.8 196.2,155.8 198.6,157.1 C201,158.4 203,160.3 204.7,162.2 C206.3,164.1 207.4,166.3 208.3,168.5 C209.2,170.7 209.7,173.1 209.8,175.4 C209.9,177.6 209.6,180 209.1,182.2 C208.5,184.4 207.5,186.6 206.5,188.6 C205.6,190.6 204.4,192.5 203.3,194.3 Z" android:fillColor="#121212" />
    <path android:pathData="M217.4,155.7 a5.7,5.7 0 1,0 11.4,0 a5.7,5.7 0 1,0 -11.4,0 Z" android:fillColor="#121212" />
    <path android:pathData="M239.1,165.1 a3.2,3.2 0 1,0 6.3,0 a3.2,3.2 0 1,0 -6.3,0 Z" android:fillColor="#121212" />
    <path android:pathData="M78.9,236.8 a2.8,2.8 0 1,0 5.6,0 a2.8,2.8 0 1,0 -5.6,0 Z" android:fillColor="#121212" />
    <path android:pathData="M98,204 C96,207.3 88.3,217.7 86,224 C83.7,230.3 84.3,239 84,242" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="9" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M76.5,246 a7.5,7.5 0 1,0 15,0 a7.5,7.5 0 1,0 -15,0 Z" android:fillColor="#121212" />
    <path android:pathData="M202,206 C204,209 211.3,217.7 214,224 C216.7,230.3 217.3,240.7 218,244" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="9" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M210.5,248 a7.5,7.5 0 1,0 15,0 a7.5,7.5 0 1,0 -15,0 Z" android:fillColor="#121212" />
    <path android:pathData="M121,181 Q126,187 131,181" android:fillColor="#00000000" android:strokeColor="#FFFFFF" android:strokeWidth="3.6" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M136,181 Q141,187 146,181" android:fillColor="#00000000" android:strokeColor="#FFFFFF" android:strokeWidth="3.6" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M130.4,198 a3.6,4.6 0 1,0 7.2,0 a3.6,4.6 0 1,0 -7.2,0 Z" android:fillColor="#FF9ECB" />
    <path android:pathData="M214,118 L227.2,118 L214,132.4 L227.2,132.4" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="4.8" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M238,96.4 L247.2,96.4 L238,106.5 L247.2,106.5" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="3.36" android:strokeLineCap="round" android:strokeLineJoin="round" />
</vector>
```

### `app/src/main/res/drawable/blek_tidur_biru.xml`
```xml
<?xml version="1.0" encoding="utf-8"?>
<!-- Blek (tidur, badan biru) - maskot Sinau, flat -->
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="120dp" android:height="120dp"
    android:viewportWidth="300" android:viewportHeight="300">
    <path android:pathData="M80,268 a70,5.5 0 1,0 140,0 a70,5.5 0 1,0 -140,0 Z" android:fillColor="#121212" android:fillAlpha="0.08" />
    <path android:pathData="M71,222 L229,222 L229,284 Q150,276 71,284 Z" android:fillColor="#FF9ECB" />
    <path android:pathData="M150,276 Q112.5,266 75,276 L75,218 Q112.5,208 150,218 Z" android:fillColor="#FFFFFF" />
    <path android:pathData="M150,276 Q187.5,266 225,276 L225,218 Q187.5,208 150,218 Z" android:fillColor="#F5F3EF" />
    <path android:pathData="M90,226 L135,224" android:fillColor="#00000000" android:strokeColor="#EBE7E0" android:strokeWidth="3" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M90,234 L135,232" android:fillColor="#00000000" android:strokeColor="#EBE7E0" android:strokeWidth="3" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M90,242 L135,240" android:fillColor="#00000000" android:strokeColor="#EBE7E0" android:strokeWidth="3" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M165,224 L210,226" android:fillColor="#00000000" android:strokeColor="#EBE7E0" android:strokeWidth="3" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M165,232 L210,234" android:fillColor="#00000000" android:strokeColor="#EBE7E0" android:strokeWidth="3" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M165,240 L210,242" android:fillColor="#00000000" android:strokeColor="#EBE7E0" android:strokeWidth="3" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M203.3,194.3 C202.3,196.1 201.3,197.7 200.3,199.4 C199.4,201.1 198.6,202.7 197.9,204.3 C197.1,206 196.5,207.6 195.8,209.4 C195.1,211.1 194.6,212.9 193.9,214.7 C193.2,216.5 192.6,218.5 191.5,220.3 C190.4,222.1 189.2,223.9 187.6,225.3 C185.9,226.7 183.9,228 181.7,228.8 C179.5,229.6 176.9,230 174.4,230.3 C172,230.6 169.4,230.5 167,230.5 C164.6,230.4 162.3,230.3 160,230.2 C157.7,230.1 155.5,230 153.3,229.9 C151.1,229.8 149,229.5 146.8,229.4 C144.6,229.4 142.9,228.5 140.2,229.6 C137.4,230.8 133.9,234.4 130.3,236.3 C126.6,238.1 120.4,242.2 118.3,240.9 C116.1,239.5 117.8,231.7 117.6,228.1 C117.3,224.6 117.6,221.7 116.6,219.7 C115.6,217.7 113.4,217.2 111.6,215.9 C109.9,214.7 107.9,213.7 106,212.4 C104,211.1 102,209.8 100.1,208.4 C98.2,206.9 96.2,205.3 94.6,203.5 C93.1,201.8 91.6,199.8 90.8,197.8 C90,195.8 89.6,193.6 89.7,191.5 C89.8,189.4 90.5,187.3 91.4,185.3 C92.3,183.3 93.8,181.5 95.1,179.7 C96.5,178 98.1,176.4 99.5,174.9 C100.9,173.3 102.4,171.9 103.7,170.4 C104.9,168.9 106.1,167.5 107.1,165.9 C108.2,164.2 109,162.6 109.9,160.7 C110.7,158.8 111.4,156.7 112.4,154.6 C113.3,152.5 114.3,150 115.8,148.1 C117.3,146.1 119.1,144 121.3,142.7 C123.6,141.4 126.4,140.6 129.2,140.4 C131.9,140.2 135.1,140.8 138,141.5 C140.8,142.2 143.7,143.5 146.2,144.6 C148.8,145.6 151.1,146.8 153.4,147.8 C155.7,148.8 157.7,149.6 159.8,150.3 C162,151 164,151.6 166.2,152.1 C168.4,152.5 170.6,152.8 173.1,153 C175.6,153.2 178.3,153.1 181.2,153.3 C184.1,153.5 187.4,153.6 190.3,154.2 C193.2,154.8 196.2,155.8 198.6,157.1 C201,158.4 203,160.3 204.7,162.2 C206.3,164.1 207.4,166.3 208.3,168.5 C209.2,170.7 209.7,173.1 209.8,175.4 C209.9,177.6 209.6,180 209.1,182.2 C208.5,184.4 207.5,186.6 206.5,188.6 C205.6,190.6 204.4,192.5 203.3,194.3 Z" android:fillColor="#9CCFFF" />
    <path android:pathData="M217.4,155.7 a5.7,5.7 0 1,0 11.4,0 a5.7,5.7 0 1,0 -11.4,0 Z" android:fillColor="#9CCFFF" />
    <path android:pathData="M239.1,165.1 a3.2,3.2 0 1,0 6.3,0 a3.2,3.2 0 1,0 -6.3,0 Z" android:fillColor="#9CCFFF" />
    <path android:pathData="M78.9,236.8 a2.8,2.8 0 1,0 5.6,0 a2.8,2.8 0 1,0 -5.6,0 Z" android:fillColor="#9CCFFF" />
    <path android:pathData="M98,204 C96,207.3 88.3,217.7 86,224 C83.7,230.3 84.3,239 84,242" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="9" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M76.5,246 a7.5,7.5 0 1,0 15,0 a7.5,7.5 0 1,0 -15,0 Z" android:fillColor="#121212" />
    <path android:pathData="M202,206 C204,209 211.3,217.7 214,224 C216.7,230.3 217.3,240.7 218,244" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="9" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M210.5,248 a7.5,7.5 0 1,0 15,0 a7.5,7.5 0 1,0 -15,0 Z" android:fillColor="#121212" />
    <path android:pathData="M121,181 Q126,187 131,181" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="3.6" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M136,181 Q141,187 146,181" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="3.6" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M130.4,198 a3.6,4.6 0 1,0 7.2,0 a3.6,4.6 0 1,0 -7.2,0 Z" android:fillColor="#121212" />
    <path android:pathData="M214,118 L227.2,118 L214,132.4 L227.2,132.4" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="4.8" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M238,96.4 L247.2,96.4 L238,106.5 L247.2,106.5" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="3.36" android:strokeLineCap="round" android:strokeLineJoin="round" />
</vector>
```

### `app/src/main/res/drawable/blek_tidur_hijau.xml`
```xml
<?xml version="1.0" encoding="utf-8"?>
<!-- Blek (tidur, badan hijau) - maskot Sinau, flat -->
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="120dp" android:height="120dp"
    android:viewportWidth="300" android:viewportHeight="300">
    <path android:pathData="M80,268 a70,5.5 0 1,0 140,0 a70,5.5 0 1,0 -140,0 Z" android:fillColor="#121212" android:fillAlpha="0.08" />
    <path android:pathData="M71,222 L229,222 L229,284 Q150,276 71,284 Z" android:fillColor="#FF9ECB" />
    <path android:pathData="M150,276 Q112.5,266 75,276 L75,218 Q112.5,208 150,218 Z" android:fillColor="#FFFFFF" />
    <path android:pathData="M150,276 Q187.5,266 225,276 L225,218 Q187.5,208 150,218 Z" android:fillColor="#F5F3EF" />
    <path android:pathData="M90,226 L135,224" android:fillColor="#00000000" android:strokeColor="#EBE7E0" android:strokeWidth="3" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M90,234 L135,232" android:fillColor="#00000000" android:strokeColor="#EBE7E0" android:strokeWidth="3" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M90,242 L135,240" android:fillColor="#00000000" android:strokeColor="#EBE7E0" android:strokeWidth="3" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M165,224 L210,226" android:fillColor="#00000000" android:strokeColor="#EBE7E0" android:strokeWidth="3" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M165,232 L210,234" android:fillColor="#00000000" android:strokeColor="#EBE7E0" android:strokeWidth="3" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M165,240 L210,242" android:fillColor="#00000000" android:strokeColor="#EBE7E0" android:strokeWidth="3" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M203.3,194.3 C202.3,196.1 201.3,197.7 200.3,199.4 C199.4,201.1 198.6,202.7 197.9,204.3 C197.1,206 196.5,207.6 195.8,209.4 C195.1,211.1 194.6,212.9 193.9,214.7 C193.2,216.5 192.6,218.5 191.5,220.3 C190.4,222.1 189.2,223.9 187.6,225.3 C185.9,226.7 183.9,228 181.7,228.8 C179.5,229.6 176.9,230 174.4,230.3 C172,230.6 169.4,230.5 167,230.5 C164.6,230.4 162.3,230.3 160,230.2 C157.7,230.1 155.5,230 153.3,229.9 C151.1,229.8 149,229.5 146.8,229.4 C144.6,229.4 142.9,228.5 140.2,229.6 C137.4,230.8 133.9,234.4 130.3,236.3 C126.6,238.1 120.4,242.2 118.3,240.9 C116.1,239.5 117.8,231.7 117.6,228.1 C117.3,224.6 117.6,221.7 116.6,219.7 C115.6,217.7 113.4,217.2 111.6,215.9 C109.9,214.7 107.9,213.7 106,212.4 C104,211.1 102,209.8 100.1,208.4 C98.2,206.9 96.2,205.3 94.6,203.5 C93.1,201.8 91.6,199.8 90.8,197.8 C90,195.8 89.6,193.6 89.7,191.5 C89.8,189.4 90.5,187.3 91.4,185.3 C92.3,183.3 93.8,181.5 95.1,179.7 C96.5,178 98.1,176.4 99.5,174.9 C100.9,173.3 102.4,171.9 103.7,170.4 C104.9,168.9 106.1,167.5 107.1,165.9 C108.2,164.2 109,162.6 109.9,160.7 C110.7,158.8 111.4,156.7 112.4,154.6 C113.3,152.5 114.3,150 115.8,148.1 C117.3,146.1 119.1,144 121.3,142.7 C123.6,141.4 126.4,140.6 129.2,140.4 C131.9,140.2 135.1,140.8 138,141.5 C140.8,142.2 143.7,143.5 146.2,144.6 C148.8,145.6 151.1,146.8 153.4,147.8 C155.7,148.8 157.7,149.6 159.8,150.3 C162,151 164,151.6 166.2,152.1 C168.4,152.5 170.6,152.8 173.1,153 C175.6,153.2 178.3,153.1 181.2,153.3 C184.1,153.5 187.4,153.6 190.3,154.2 C193.2,154.8 196.2,155.8 198.6,157.1 C201,158.4 203,160.3 204.7,162.2 C206.3,164.1 207.4,166.3 208.3,168.5 C209.2,170.7 209.7,173.1 209.8,175.4 C209.9,177.6 209.6,180 209.1,182.2 C208.5,184.4 207.5,186.6 206.5,188.6 C205.6,190.6 204.4,192.5 203.3,194.3 Z" android:fillColor="#8EE3AC" />
    <path android:pathData="M217.4,155.7 a5.7,5.7 0 1,0 11.4,0 a5.7,5.7 0 1,0 -11.4,0 Z" android:fillColor="#8EE3AC" />
    <path android:pathData="M239.1,165.1 a3.2,3.2 0 1,0 6.3,0 a3.2,3.2 0 1,0 -6.3,0 Z" android:fillColor="#8EE3AC" />
    <path android:pathData="M78.9,236.8 a2.8,2.8 0 1,0 5.6,0 a2.8,2.8 0 1,0 -5.6,0 Z" android:fillColor="#8EE3AC" />
    <path android:pathData="M98,204 C96,207.3 88.3,217.7 86,224 C83.7,230.3 84.3,239 84,242" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="9" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M76.5,246 a7.5,7.5 0 1,0 15,0 a7.5,7.5 0 1,0 -15,0 Z" android:fillColor="#121212" />
    <path android:pathData="M202,206 C204,209 211.3,217.7 214,224 C216.7,230.3 217.3,240.7 218,244" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="9" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M210.5,248 a7.5,7.5 0 1,0 15,0 a7.5,7.5 0 1,0 -15,0 Z" android:fillColor="#121212" />
    <path android:pathData="M121,181 Q126,187 131,181" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="3.6" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M136,181 Q141,187 146,181" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="3.6" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M130.4,198 a3.6,4.6 0 1,0 7.2,0 a3.6,4.6 0 1,0 -7.2,0 Z" android:fillColor="#121212" />
    <path android:pathData="M214,118 L227.2,118 L214,132.4 L227.2,132.4" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="4.8" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M238,96.4 L247.2,96.4 L238,106.5 L247.2,106.5" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="3.36" android:strokeLineCap="round" android:strokeLineJoin="round" />
</vector>
```

### `app/src/main/res/drawable/blek_tidur_pink.xml`
```xml
<?xml version="1.0" encoding="utf-8"?>
<!-- Blek (tidur, badan pink) - maskot Sinau, flat -->
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="120dp" android:height="120dp"
    android:viewportWidth="300" android:viewportHeight="300">
    <path android:pathData="M80,268 a70,5.5 0 1,0 140,0 a70,5.5 0 1,0 -140,0 Z" android:fillColor="#121212" android:fillAlpha="0.08" />
    <path android:pathData="M71,222 L229,222 L229,284 Q150,276 71,284 Z" android:fillColor="#FF9ECB" />
    <path android:pathData="M150,276 Q112.5,266 75,276 L75,218 Q112.5,208 150,218 Z" android:fillColor="#FFFFFF" />
    <path android:pathData="M150,276 Q187.5,266 225,276 L225,218 Q187.5,208 150,218 Z" android:fillColor="#F5F3EF" />
    <path android:pathData="M90,226 L135,224" android:fillColor="#00000000" android:strokeColor="#EBE7E0" android:strokeWidth="3" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M90,234 L135,232" android:fillColor="#00000000" android:strokeColor="#EBE7E0" android:strokeWidth="3" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M90,242 L135,240" android:fillColor="#00000000" android:strokeColor="#EBE7E0" android:strokeWidth="3" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M165,224 L210,226" android:fillColor="#00000000" android:strokeColor="#EBE7E0" android:strokeWidth="3" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M165,232 L210,234" android:fillColor="#00000000" android:strokeColor="#EBE7E0" android:strokeWidth="3" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M165,240 L210,242" android:fillColor="#00000000" android:strokeColor="#EBE7E0" android:strokeWidth="3" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M203.3,194.3 C202.3,196.1 201.3,197.7 200.3,199.4 C199.4,201.1 198.6,202.7 197.9,204.3 C197.1,206 196.5,207.6 195.8,209.4 C195.1,211.1 194.6,212.9 193.9,214.7 C193.2,216.5 192.6,218.5 191.5,220.3 C190.4,222.1 189.2,223.9 187.6,225.3 C185.9,226.7 183.9,228 181.7,228.8 C179.5,229.6 176.9,230 174.4,230.3 C172,230.6 169.4,230.5 167,230.5 C164.6,230.4 162.3,230.3 160,230.2 C157.7,230.1 155.5,230 153.3,229.9 C151.1,229.8 149,229.5 146.8,229.4 C144.6,229.4 142.9,228.5 140.2,229.6 C137.4,230.8 133.9,234.4 130.3,236.3 C126.6,238.1 120.4,242.2 118.3,240.9 C116.1,239.5 117.8,231.7 117.6,228.1 C117.3,224.6 117.6,221.7 116.6,219.7 C115.6,217.7 113.4,217.2 111.6,215.9 C109.9,214.7 107.9,213.7 106,212.4 C104,211.1 102,209.8 100.1,208.4 C98.2,206.9 96.2,205.3 94.6,203.5 C93.1,201.8 91.6,199.8 90.8,197.8 C90,195.8 89.6,193.6 89.7,191.5 C89.8,189.4 90.5,187.3 91.4,185.3 C92.3,183.3 93.8,181.5 95.1,179.7 C96.5,178 98.1,176.4 99.5,174.9 C100.9,173.3 102.4,171.9 103.7,170.4 C104.9,168.9 106.1,167.5 107.1,165.9 C108.2,164.2 109,162.6 109.9,160.7 C110.7,158.8 111.4,156.7 112.4,154.6 C113.3,152.5 114.3,150 115.8,148.1 C117.3,146.1 119.1,144 121.3,142.7 C123.6,141.4 126.4,140.6 129.2,140.4 C131.9,140.2 135.1,140.8 138,141.5 C140.8,142.2 143.7,143.5 146.2,144.6 C148.8,145.6 151.1,146.8 153.4,147.8 C155.7,148.8 157.7,149.6 159.8,150.3 C162,151 164,151.6 166.2,152.1 C168.4,152.5 170.6,152.8 173.1,153 C175.6,153.2 178.3,153.1 181.2,153.3 C184.1,153.5 187.4,153.6 190.3,154.2 C193.2,154.8 196.2,155.8 198.6,157.1 C201,158.4 203,160.3 204.7,162.2 C206.3,164.1 207.4,166.3 208.3,168.5 C209.2,170.7 209.7,173.1 209.8,175.4 C209.9,177.6 209.6,180 209.1,182.2 C208.5,184.4 207.5,186.6 206.5,188.6 C205.6,190.6 204.4,192.5 203.3,194.3 Z" android:fillColor="#FF9ECB" />
    <path android:pathData="M217.4,155.7 a5.7,5.7 0 1,0 11.4,0 a5.7,5.7 0 1,0 -11.4,0 Z" android:fillColor="#FF9ECB" />
    <path android:pathData="M239.1,165.1 a3.2,3.2 0 1,0 6.3,0 a3.2,3.2 0 1,0 -6.3,0 Z" android:fillColor="#FF9ECB" />
    <path android:pathData="M78.9,236.8 a2.8,2.8 0 1,0 5.6,0 a2.8,2.8 0 1,0 -5.6,0 Z" android:fillColor="#FF9ECB" />
    <path android:pathData="M98,204 C96,207.3 88.3,217.7 86,224 C83.7,230.3 84.3,239 84,242" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="9" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M76.5,246 a7.5,7.5 0 1,0 15,0 a7.5,7.5 0 1,0 -15,0 Z" android:fillColor="#121212" />
    <path android:pathData="M202,206 C204,209 211.3,217.7 214,224 C216.7,230.3 217.3,240.7 218,244" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="9" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M210.5,248 a7.5,7.5 0 1,0 15,0 a7.5,7.5 0 1,0 -15,0 Z" android:fillColor="#121212" />
    <path android:pathData="M121,181 Q126,187 131,181" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="3.6" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M136,181 Q141,187 146,181" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="3.6" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M130.4,198 a3.6,4.6 0 1,0 7.2,0 a3.6,4.6 0 1,0 -7.2,0 Z" android:fillColor="#121212" />
    <path android:pathData="M214,118 L227.2,118 L214,132.4 L227.2,132.4" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="4.8" android:strokeLineCap="round" android:strokeLineJoin="round" />
    <path android:pathData="M238,96.4 L247.2,96.4 L238,106.5 L247.2,106.5" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="3.36" android:strokeLineCap="round" android:strokeLineJoin="round" />
</vector>
```

### `app/src/main/res/drawable/ic_launcher_fg.xml`
```xml
<?xml version="1.0" encoding="utf-8"?>
<!-- Ikon app: Blek -->
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="108dp" android:height="108dp"
    android:viewportWidth="108" android:viewportHeight="108">
    <group android:scaleX="0.3" android:scaleY="0.3" android:translateX="9" android:translateY="9">
        <path android:pathData="M226,150 C224.7,153.3 223.5,156.4 222.4,159.5 C221.3,162.6 220.3,165.6 219.4,168.6 C218.5,171.6 217.8,174.6 217.1,177.8 C216.3,180.9 215.8,184.2 215,187.5 C214.2,190.8 213.5,194.4 212.2,197.7 C210.9,201 209.4,204.5 207.2,207.2 C205,209.9 202.2,212.4 199.2,214.2 C196.2,216 192.6,217 189.2,217.9 C185.8,218.8 182.2,219 178.8,219.5 C175.4,220 172.2,220.3 169,220.9 C165.8,221.5 162.8,222.2 159.6,223.1 C156.5,224 153.3,225.2 150,226.3 C146.7,227.4 143.1,228.8 139.5,229.6 C135.9,230.3 132,231.1 128.3,230.9 C124.6,230.8 120.8,230 117.4,228.6 C114.1,227.2 111,224.8 108.2,222.3 C105.5,219.9 103.3,216.7 101,213.8 C98.8,210.9 97,207.9 94.9,205.1 C92.7,202.4 90.6,199.9 88.2,197.4 C85.9,194.9 83.2,192.6 80.6,190.1 C78.1,187.5 75.2,184.9 72.9,181.9 C70.6,179 68.4,175.7 67,172.2 C65.7,168.8 64.9,164.9 64.8,161.2 C64.7,157.5 65.5,153.6 66.5,150 C67.6,146.4 69.4,142.9 71.2,139.6 C72.9,136.4 75,133.3 76.8,130.4 C78.6,127.4 80.5,124.7 82.2,121.9 C83.8,119.1 85.3,116.4 86.6,113.4 C87.8,110.4 88.8,107.3 89.9,103.9 C90.9,100.4 91.5,96.6 92.7,92.7 C93.8,88.8 94.9,84.3 96.8,80.6 C98.7,76.9 101,73 104,70.4 C107.1,67.8 111,66 114.9,65.2 C118.8,64.5 123.4,65.1 127.5,65.9 C131.6,66.8 135.7,68.7 139.5,70.2 C143.2,71.7 146.7,73.5 150,74.8 C153.3,76.2 156.3,77.4 159.4,78.4 C162.5,79.3 165.4,80.1 168.6,80.6 C171.8,81 174.9,81.2 178.5,81.3 C182,81.3 185.9,80.8 190,80.7 C194.1,80.6 198.8,80.2 203,80.9 C207.2,81.6 211.6,82.9 215.1,84.9 C218.7,86.9 221.7,89.9 224.2,93 C226.7,96.2 228.6,100 230.1,103.8 C231.6,107.5 232.6,111.6 233,115.6 C233.5,119.6 233.3,123.8 232.8,127.8 C232.2,131.8 231,135.8 229.9,139.5 C228.8,143.2 227.3,146.7 226,150 Z" android:fillColor="#121212" />
        <path android:pathData="M117,140 a7,7 0 1,0 14,0 a7,7 0 1,0 -14,0 Z" android:fillColor="#FFFFFF" />
        <path android:pathData="M143,140 a7,7 0 1,0 14,0 a7,7 0 1,0 -14,0 Z" android:fillColor="#FFFFFF" />
        <path android:pathData="M128,162 Q137,172 146,162" android:fillColor="#00000000" android:strokeColor="#FFFFFF" android:strokeWidth="6" android:strokeLineCap="round" android:strokeLineJoin="round" />
    </group>
</vector>
```

### `app/src/main/res/drawable/ic_launcher_mono.xml`
```xml
<?xml version="1.0" encoding="utf-8"?>
<!-- Ikon tema Android 13+ -->
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="108dp" android:height="108dp"
    android:viewportWidth="108" android:viewportHeight="108">
    <group android:scaleX="0.3" android:scaleY="0.3" android:translateX="9" android:translateY="9">
        <path android:pathData="M226,150 C224.7,153.3 223.5,156.4 222.4,159.5 C221.3,162.6 220.3,165.6 219.4,168.6 C218.5,171.6 217.8,174.6 217.1,177.8 C216.3,180.9 215.8,184.2 215,187.5 C214.2,190.8 213.5,194.4 212.2,197.7 C210.9,201 209.4,204.5 207.2,207.2 C205,209.9 202.2,212.4 199.2,214.2 C196.2,216 192.6,217 189.2,217.9 C185.8,218.8 182.2,219 178.8,219.5 C175.4,220 172.2,220.3 169,220.9 C165.8,221.5 162.8,222.2 159.6,223.1 C156.5,224 153.3,225.2 150,226.3 C146.7,227.4 143.1,228.8 139.5,229.6 C135.9,230.3 132,231.1 128.3,230.9 C124.6,230.8 120.8,230 117.4,228.6 C114.1,227.2 111,224.8 108.2,222.3 C105.5,219.9 103.3,216.7 101,213.8 C98.8,210.9 97,207.9 94.9,205.1 C92.7,202.4 90.6,199.9 88.2,197.4 C85.9,194.9 83.2,192.6 80.6,190.1 C78.1,187.5 75.2,184.9 72.9,181.9 C70.6,179 68.4,175.7 67,172.2 C65.7,168.8 64.9,164.9 64.8,161.2 C64.7,157.5 65.5,153.6 66.5,150 C67.6,146.4 69.4,142.9 71.2,139.6 C72.9,136.4 75,133.3 76.8,130.4 C78.6,127.4 80.5,124.7 82.2,121.9 C83.8,119.1 85.3,116.4 86.6,113.4 C87.8,110.4 88.8,107.3 89.9,103.9 C90.9,100.4 91.5,96.6 92.7,92.7 C93.8,88.8 94.9,84.3 96.8,80.6 C98.7,76.9 101,73 104,70.4 C107.1,67.8 111,66 114.9,65.2 C118.8,64.5 123.4,65.1 127.5,65.9 C131.6,66.8 135.7,68.7 139.5,70.2 C143.2,71.7 146.7,73.5 150,74.8 C153.3,76.2 156.3,77.4 159.4,78.4 C162.5,79.3 165.4,80.1 168.6,80.6 C171.8,81 174.9,81.2 178.5,81.3 C182,81.3 185.9,80.8 190,80.7 C194.1,80.6 198.8,80.2 203,80.9 C207.2,81.6 211.6,82.9 215.1,84.9 C218.7,86.9 221.7,89.9 224.2,93 C226.7,96.2 228.6,100 230.1,103.8 C231.6,107.5 232.6,111.6 233,115.6 C233.5,119.6 233.3,123.8 232.8,127.8 C232.2,131.8 231,135.8 229.9,139.5 C228.8,143.2 227.3,146.7 226,150 Z M117,140 a7,7 0 1,0 14,0 a7,7 0 1,0 -14,0 Z M143,140 a7,7 0 1,0 14,0 a7,7 0 1,0 -14,0 Z" android:fillColor="#FFFFFF" android:fillType="evenOdd" />
    </group>
</vector>
```

### `app/src/main/res/drawable/ic_stat_blek.xml`
```xml
<?xml version="1.0" encoding="utf-8"?>
<!-- Ikon status bar -->
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="24dp" android:height="24dp"
    android:viewportWidth="300" android:viewportHeight="300">
    <path android:pathData="M226,150 C224.7,153.3 223.5,156.4 222.4,159.5 C221.3,162.6 220.3,165.6 219.4,168.6 C218.5,171.6 217.8,174.6 217.1,177.8 C216.3,180.9 215.8,184.2 215,187.5 C214.2,190.8 213.5,194.4 212.2,197.7 C210.9,201 209.4,204.5 207.2,207.2 C205,209.9 202.2,212.4 199.2,214.2 C196.2,216 192.6,217 189.2,217.9 C185.8,218.8 182.2,219 178.8,219.5 C175.4,220 172.2,220.3 169,220.9 C165.8,221.5 162.8,222.2 159.6,223.1 C156.5,224 153.3,225.2 150,226.3 C146.7,227.4 143.1,228.8 139.5,229.6 C135.9,230.3 132,231.1 128.3,230.9 C124.6,230.8 120.8,230 117.4,228.6 C114.1,227.2 111,224.8 108.2,222.3 C105.5,219.9 103.3,216.7 101,213.8 C98.8,210.9 97,207.9 94.9,205.1 C92.7,202.4 90.6,199.9 88.2,197.4 C85.9,194.9 83.2,192.6 80.6,190.1 C78.1,187.5 75.2,184.9 72.9,181.9 C70.6,179 68.4,175.7 67,172.2 C65.7,168.8 64.9,164.9 64.8,161.2 C64.7,157.5 65.5,153.6 66.5,150 C67.6,146.4 69.4,142.9 71.2,139.6 C72.9,136.4 75,133.3 76.8,130.4 C78.6,127.4 80.5,124.7 82.2,121.9 C83.8,119.1 85.3,116.4 86.6,113.4 C87.8,110.4 88.8,107.3 89.9,103.9 C90.9,100.4 91.5,96.6 92.7,92.7 C93.8,88.8 94.9,84.3 96.8,80.6 C98.7,76.9 101,73 104,70.4 C107.1,67.8 111,66 114.9,65.2 C118.8,64.5 123.4,65.1 127.5,65.9 C131.6,66.8 135.7,68.7 139.5,70.2 C143.2,71.7 146.7,73.5 150,74.8 C153.3,76.2 156.3,77.4 159.4,78.4 C162.5,79.3 165.4,80.1 168.6,80.6 C171.8,81 174.9,81.2 178.5,81.3 C182,81.3 185.9,80.8 190,80.7 C194.1,80.6 198.8,80.2 203,80.9 C207.2,81.6 211.6,82.9 215.1,84.9 C218.7,86.9 221.7,89.9 224.2,93 C226.7,96.2 228.6,100 230.1,103.8 C231.6,107.5 232.6,111.6 233,115.6 C233.5,119.6 233.3,123.8 232.8,127.8 C232.2,131.8 231,135.8 229.9,139.5 C228.8,143.2 227.3,146.7 226,150 Z M117,140 a7,7 0 1,0 14,0 a7,7 0 1,0 -14,0 Z M143,140 a7,7 0 1,0 14,0 a7,7 0 1,0 -14,0 Z" android:fillColor="#FFFFFF" android:fillType="evenOdd" />
</vector>
```

### `app/src/main/res/mipmap-anydpi-v26/ic_launcher.xml`
```xml
<?xml version="1.0" encoding="utf-8"?>
<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">
    <background android:drawable="@color/ic_bg" />
    <foreground android:drawable="@drawable/ic_launcher_fg" />
    <monochrome android:drawable="@drawable/ic_launcher_mono" />
</adaptive-icon>
```

### `app/src/main/res/values/colors.xml`
```xml
<resources>
    <!-- Latar ikon app: pink Sinau (sama dengan tombol AI) supaya Blek yang hitam menonjol. -->
    <color name="ic_bg">#FF9ECB</color>
</resources>
```
