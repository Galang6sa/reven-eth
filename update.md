# Update Sinau v1.1 · Harian & Blek

Diterapkan otomatis oleh GitHub Actions (apply_update.py), lalu APK baru di-build ke Releases.
Berisi perubahan sejak v1.0 (commit "Terapkan update" terakhir di main).

Baru di v1.1:
- Bagikan ke Sinau: dari WA (atau app lain) pilih Bagikan → Sinau. Teks/gambar pengumuman dibaca AI,
  lalu AI mengusulkan perubahan jadwal minggu itu atau to-do. Tetap lewat Setujui.
- Notifikasi kuliah berlangsung: hitung mundur sampai kuliah selesai, dengan tombol Presensi & Catatan.
  Presensi tetap kamu yang tekan.
- Saran jam tidur (malam sebelum kuliah pagi) + tombol pasang alarm bangun; checklist barang sebelum berangkat.
  Atur di Pengaturan → Rutinitas & libur (waktu perjalanan, siap-siap, lama tidur).
- Libur nasional otomatis (SKB 2026–2027): kuliah, alarm, dan pengingat ikut libur. Cuti bersama bisa ikut dihitung (default mati).
- Info dosen per matkul (Ringkasan matkul): WA (langsung buka chat), email, ruang, jam konsultasi, catatan,
  dan barang yang perlu dibawa (dipakai checklist berangkat).
- Ekspor jadwal (Agenda → ikon bagikan): gambar PNG, PDF, atau langsung jadi wallpaper layar kunci.
- Widget To-do: centang to-do langsung dari layar utama.
- Cadangan otomatis mingguan ke folder pilihan (bisa folder Google Drive); 4 cadangan terbaru disimpan.
  Cadangan kini juga berisi to-do, perubahan jadwal, kartu belajar, dan info dosen.
- Ikon app alternatif: pink, biru, hijau, hitam (Pengaturan → Tampilan).
- Ketuk Blek: Blek bergerak dan memberi info singkat (kuliah berikutnya, tugas mepet, libur, to-do).
- Tur perkenalan bersama Blek + cek izin penting (muncul sekali; bisa diputar lagi di Pengaturan → Bantuan).

Catatan: karena ikon app kini bisa diganti, ikon Sinau di layar utama mungkin hilang setelah update ini.
Tambahkan lagi dari laci aplikasi.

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
        versionCode = 11
        versionName = "1.1"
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
```

### `app/src/main/java/id/sinau/data/CourseInfo.kt`
```kotlin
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
```

### `app/src/main/java/id/sinau/data/Holidays.kt`
```kotlin
package id.sinau.data

import android.content.Context
import java.time.LocalDate

/**
 * Libur nasional & cuti bersama Indonesia (SKB 3 Menteri 2026 dan 2027).
 * Kuliah pada tanggal libur otomatis ditiadakan di jadwal, alarm, mode senyap, widget, dan kalender.
 * Cuti bersama hanya ikut libur kalau diaktifkan (kampus bisa tetap kuliah).
 */
object Holidays {
    private val nasional = mapOf(
        // 2026
        "2026-01-01" to "Tahun Baru Masehi", "2026-01-16" to "Isra Mikraj", "2026-02-17" to "Tahun Baru Imlek",
        "2026-03-19" to "Hari Suci Nyepi", "2026-03-21" to "Idulfitri", "2026-03-22" to "Idulfitri",
        "2026-04-03" to "Wafat Yesus Kristus", "2026-04-05" to "Paskah", "2026-05-01" to "Hari Buruh",
        "2026-05-14" to "Kenaikan Yesus Kristus", "2026-05-27" to "Iduladha", "2026-05-31" to "Waisak",
        "2026-06-01" to "Hari Lahir Pancasila", "2026-06-16" to "Tahun Baru Islam", "2026-08-17" to "Hari Kemerdekaan",
        "2026-08-25" to "Maulid Nabi", "2026-12-25" to "Natal",
        // 2027
        "2027-01-01" to "Tahun Baru Masehi", "2027-01-05" to "Isra Mikraj", "2027-02-06" to "Tahun Baru Imlek",
        "2027-03-08" to "Hari Suci Nyepi", "2027-03-10" to "Idulfitri", "2027-03-11" to "Idulfitri",
        "2027-03-26" to "Wafat Yesus Kristus", "2027-03-28" to "Paskah", "2027-05-01" to "Hari Buruh",
        "2027-05-06" to "Kenaikan Yesus Kristus", "2027-05-17" to "Iduladha", "2027-05-20" to "Waisak",
        "2027-06-01" to "Hari Lahir Pancasila", "2027-06-06" to "Tahun Baru Islam", "2027-08-15" to "Maulid Nabi",
        "2027-08-17" to "Hari Kemerdekaan", "2027-12-25" to "Natal", "2027-12-26" to "Isra Mikraj",
    )
    private val cuti = mapOf(
        // 2026
        "2026-02-16" to "Cuti bersama Imlek", "2026-03-18" to "Cuti bersama Nyepi", "2026-03-20" to "Cuti bersama Idulfitri",
        "2026-03-23" to "Cuti bersama Idulfitri", "2026-03-24" to "Cuti bersama Idulfitri", "2026-05-15" to "Cuti bersama Kenaikan",
        "2026-05-28" to "Cuti bersama Iduladha", "2026-12-24" to "Cuti bersama Natal",
        // 2027
        "2027-02-05" to "Cuti bersama Imlek", "2027-03-09" to "Cuti bersama Idulfitri", "2027-03-12" to "Cuti bersama Idulfitri",
        "2027-03-15" to "Cuti bersama Idulfitri", "2027-03-25" to "Cuti bersama Wafat Yesus", "2027-05-18" to "Cuti bersama Iduladha",
        "2027-05-19" to "Cuti bersama Waisak", "2027-12-24" to "Cuti bersama Natal",
    )

    @Volatile var enabled = true
        private set
    @Volatile var includeCuti = false
        private set

    private fun prefs(ctx: Context) = ctx.getSharedPreferences("sinau_libur", Context.MODE_PRIVATE)

    fun init(ctx: Context) {
        val p = prefs(ctx)
        enabled = p.getBoolean("on", true)
        includeCuti = p.getBoolean("cuti", false)
    }

    fun set(ctx: Context, on: Boolean, withCuti: Boolean) {
        enabled = on
        includeCuti = withCuti
        prefs(ctx).edit().putBoolean("on", on).putBoolean("cuti", withCuti).apply()
    }

    /** Beberapa libur berikutnya mulai [from] (cuti bersama ditandai), untuk Pengaturan. */
    fun upcoming(from: LocalDate, n: Int = 3): List<Pair<LocalDate, String>> =
        (nasional.map { it.key to it.value } + cuti.map { it.key to "${it.value} (cuti bersama)" })
            .mapNotNull { (k, v) -> runCatching { LocalDate.parse(k) }.getOrNull()?.let { it to v } }
            .filter { !it.first.isBefore(from) }
            .sortedBy { it.first }
            .take(n)

    /** Nama hari libur/cuti pada [date] (apa pun pengaturannya), untuk ditampilkan. */
    fun name(date: LocalDate): String? = nasional[date.toString()] ?: cuti[date.toString()]

    /** Nama libur kalau kuliah pada [date] ditiadakan menurut pengaturan; null = kuliah seperti biasa. */
    fun off(date: LocalDate): String? {
        if (!enabled) return null
        val k = date.toString()
        return nasional[k] ?: if (includeCuti) cuti[k] else null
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

    fun exportJson(): String = json.encodeToString(StudyState.serializer(), _state.value)

    fun importJson(s: String) {
        val o = runCatching { json.decodeFromString(StudyState.serializer(), s) }.getOrNull() ?: return
        update { cur -> cur.copy(decks = cur.decks + o.decks.filter { d -> cur.decks.none { it.id == d.id } }) }
    }

    fun dueCount(d: Deck, now: Long = System.currentTimeMillis()) = d.cards.count { it.due <= now }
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
        runCatching { Routine.reschedule(ctx, d) }
        runCatching { Weekly.schedule(ctx) }
        runCatching { NextWidget.refresh(ctx) }
        runCatching { TodoWidget.refresh(ctx) }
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

### `app/src/main/java/id/sinau/system/Extras.kt`
```kotlin
package id.sinau.system

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import android.view.View
import android.widget.RemoteViews
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import id.sinau.R
import id.sinau.WIB
import id.sinau.container
import id.sinau.data.Backup
import id.sinau.data.ChatDb
import id.sinau.data.CourseInfo
import id.sinau.data.Planner
import id.sinau.data.Study
import id.sinau.ui.todoItems
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit

// =====================================================================
// Widget to-do (bisa dicentang langsung dari layar utama)
// =====================================================================

class TodoWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                TodoWidget.refresh(context.applicationContext)
            } catch (e: Exception) {
                // tetap tampilkan isi terakhir
            } finally {
                pending.finish()
            }
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == TodoWidget.ACTION_TOGGLE) {
            val key = intent.getStringExtra("key") ?: return
            if (key.startsWith("m:")) Planner.toggleTodo(key.removePrefix("m:")) else Planner.toggleAuto(key)
            val pending = goAsync()
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    TodoWidget.refresh(context.applicationContext)
                    Alarms.reschedule(context.applicationContext)
                } catch (e: Exception) {
                    // abaikan
                } finally {
                    pending.finish()
                }
            }
            return
        }
        super.onReceive(context, intent)
    }
}

object TodoWidget {
    const val ACTION_TOGGLE = "id.sinau.TODO_TOGGLE"
    private val rows = listOf(R.id.wt_row0, R.id.wt_row1, R.id.wt_row2, R.id.wt_row3, R.id.wt_row4)
    private val checks = listOf(R.id.wt_chk0, R.id.wt_chk1, R.id.wt_chk2, R.id.wt_chk3, R.id.wt_chk4)
    private val texts = listOf(R.id.wt_txt0, R.id.wt_txt1, R.id.wt_txt2, R.id.wt_txt3, R.id.wt_txt4)

    suspend fun refresh(ctx: Context) {
        val mgr = AppWidgetManager.getInstance(ctx)
        val ids = mgr.getAppWidgetIds(ComponentName(ctx, TodoWidgetProvider::class.java))
        if (ids.isEmpty()) return
        val d = ctx.container.repo.snapshot()
        val open = todoItems(d, ZonedDateTime.now(WIB)).filter { !it.done }
        val v = RemoteViews(ctx.packageName, R.layout.widget_todo)
        v.setTextViewText(R.id.wt_title, if (open.isEmpty()) "To-do" else "To-do · ${open.size}")
        v.setOnClickPendingIntent(R.id.wt_title, Launch.pending(ctx, "tugas", 37))
        v.setViewVisibility(R.id.wt_empty, if (open.isEmpty()) View.VISIBLE else View.GONE)
        rows.indices.forEach { i ->
            val item = open.getOrNull(i)
            if (item == null) {
                v.setViewVisibility(rows[i], View.GONE)
            } else {
                v.setViewVisibility(rows[i], View.VISIBLE)
                v.setTextViewText(texts[i], item.title)
                v.setImageViewResource(checks[i], R.drawable.widget_check_off)
                val toggle = android.app.PendingIntent.getBroadcast(
                    ctx, 600 + i,
                    Intent(ctx, TodoWidgetProvider::class.java).setAction(ACTION_TOGGLE).putExtra("key", item.key)
                        .setData(Uri.parse("sinau-todo://${Uri.encode(item.key)}")),
                    android.app.PendingIntent.FLAG_IMMUTABLE or android.app.PendingIntent.FLAG_UPDATE_CURRENT,
                )
                v.setOnClickPendingIntent(rows[i], toggle)
            }
        }
        mgr.updateAppWidget(ids, v)
    }
}

// =====================================================================
// Cadangan otomatis mingguan ke folder pilihan (bisa folder Google Drive lewat app Drive)
// =====================================================================

object AutoBackup {
    private const val WORK = "cadangan_mingguan"
    private const val KEEP = 4
    private fun prefs(ctx: Context) = ctx.getSharedPreferences("sinau_cadangan", Context.MODE_PRIVATE)

    fun folder(ctx: Context): Uri? = prefs(ctx).getString("uri", null)?.let(Uri::parse)
    fun last(ctx: Context): Long = prefs(ctx).getLong("last", 0L)
    fun lastError(ctx: Context): String? = prefs(ctx).getString("err", null)

    fun setFolder(ctx: Context, tree: Uri) {
        runCatching {
            ctx.contentResolver.takePersistableUriPermission(
                tree, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
            )
        }
        prefs(ctx).edit().putString("uri", tree.toString()).apply()
        schedule(ctx)
    }

    fun turnOff(ctx: Context) {
        folder(ctx)?.let { u ->
            runCatching {
                ctx.contentResolver.releasePersistableUriPermission(
                    u, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
                )
            }
        }
        prefs(ctx).edit().remove("uri").apply()
        WorkManager.getInstance(ctx).cancelUniqueWork(WORK)
    }

    fun schedule(ctx: Context) {
        if (folder(ctx) == null) return
        WorkManager.getInstance(ctx).enqueueUniquePeriodicWork(
            WORK, ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<BackupWorker>(7, TimeUnit.DAYS).build(),
        )
    }

    /** Tulis satu file cadangan lengkap ke folder, simpan 4 terbaru. */
    suspend fun runNow(ctx: Context): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val tree = folder(ctx) ?: error("Folder cadangan belum dipilih")
            val cr = ctx.contentResolver
            val text = Backup.export(
                ctx.container.repo.noteList(), ChatDb.get(ctx).dao(),
                mapOf("planner" to Planner.exportJson(), "study" to Study.exportJson(), "infoDosen" to CourseInfo.exportJson(ctx)),
            )
            val rootId = DocumentsContract.getTreeDocumentId(tree)
            val parent = DocumentsContract.buildDocumentUriUsingTree(tree, rootId)
            val name = "sinau-cadangan-${LocalDate.now(WIB)}.json"
            val doc = DocumentsContract.createDocument(cr, parent, "application/json", name) ?: error("Tidak bisa membuat file")
            (cr.openOutputStream(doc) ?: error("Tidak bisa menulis file")).use { it.write(text.toByteArray()) }
            // Hapus cadangan lama, simpan beberapa terbaru.
            val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, rootId)
            val old = mutableListOf<Pair<String, String>>()
            cr.query(
                children,
                arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME),
                null, null, null,
            )?.use { c ->
                while (c.moveToNext()) {
                    val n = c.getString(1) ?: continue
                    if (n.startsWith("sinau-cadangan-")) old += c.getString(0) to n
                }
            }
            old.sortedByDescending { it.second }.drop(KEEP).forEach { (id, _) ->
                runCatching { DocumentsContract.deleteDocument(cr, DocumentsContract.buildDocumentUriUsingTree(tree, id)) }
            }
            prefs(ctx).edit().putLong("last", System.currentTimeMillis()).remove("err").apply()
            name
        }.onFailure { e -> prefs(ctx).edit().putString("err", e.message ?: "gagal").apply() }
    }
}

class BackupWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result =
        if (AutoBackup.runNow(applicationContext).isSuccess) Result.success() else Result.retry()
}
```

### `app/src/main/java/id/sinau/system/Integrations.kt`
```kotlin
package id.sinau.system

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.widget.RemoteViews
import id.sinau.MainActivity
import id.sinau.R
import id.sinau.WIB
import id.sinau.container
import id.sinau.data.Repository
import id.sinau.ui.AppData
import id.sinau.ui.at
import id.sinau.ui.classesOn
import id.sinau.ui.dayLabel
import id.sinau.ui.hm
import id.sinau.ui.nextClass
import id.sinau.ui.shortLeft
import id.sinau.ui.whenText
import id.sinau.work.PresensiWatch
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.ZonedDateTime

/** Membuka app ke layar tertentu: "home", "presensi", "capture", "notif", "ai". */
object Launch {
    const val EXTRA = "sinau_open"

    fun intent(ctx: Context, target: String): Intent =
        Intent(ctx, MainActivity::class.java)
            .putExtra(EXTRA, target)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)

    fun pending(ctx: Context, target: String, req: Int): PendingIntent =
        PendingIntent.getActivity(ctx, req, intent(ctx, target), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
}

/** Snapshot data langsung dari database (untuk worker, widget, kalender). */
suspend fun Repository.snapshot(): AppData {
    val p = id.sinau.data.Planner.state.value
    return AppData(courses.first(), slots.first(), tasks.first(), exams.first(), sessions.first(), p.changes, p.todos, p.autoDone)
}

// ---------------- Widget ----------------

class SinauWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                SinauWidget.refresh(context.applicationContext)
            } catch (e: Exception) {
                // widget tetap menampilkan isi terakhir
            } finally {
                pending.finish()
            }
        }
    }
}

/** Widget 4×2: kiri = kuliah/presensi, kanan = deadline terdekat. Warna mengikuti arti yang sama dengan app. */
object SinauWidget {
    suspend fun refresh(ctx: Context) {
        val mgr = AppWidgetManager.getInstance(ctx)
        val ids = mgr.getAppWidgetIds(ComponentName(ctx, SinauWidgetProvider::class.java))
        if (ids.isEmpty()) return
        val d = ctx.container.repo.snapshot()
        mgr.updateAppWidget(ids, build(ctx, d, ZonedDateTime.now(WIB), PresensiWatch.openCourse(ctx)))
    }

    private fun build(ctx: Context, d: AppData, now: ZonedDateTime, openId: Int?): RemoteViews {
        val v = RemoteViews(ctx.packageName, R.layout.widget_sinau)
        val nowMs = now.toInstant().toEpochMilli()
        val current = classesOn(now.toLocalDate(), d.slots, d.byId)
            .firstOrNull { !now.isBefore(it.start.minusMinutes(5)) && now.isBefore(it.end) }
        val next = current ?: nextClass(d.slots, d.byId, now).first

        when {
            current != null && openId == current.course.id ->
                classBox(v, "PRESENSI DIBUKA", current.course.nama, "Ketuk untuk presensi", R.drawable.widget_block_green)
            current != null ->
                classBox(
                    v, "Sedang kuliah", current.course.nama,
                    "${current.start.format(hm)}–${current.end.format(hm)}" + (current.slot.room?.let { " · $it" } ?: ""),
                    R.drawable.widget_block_blue,
                )
            next != null ->
                classBox(
                    v, "Kuliah · ${dayLabel(next.start, now)}", next.course.nama,
                    "${next.start.format(hm)}–${next.end.format(hm)}" + (next.slot.room?.let { " · $it" } ?: ""),
                    R.drawable.widget_block_blue,
                )
            else -> classBox(v, "Kuliah", "Tidak ada jadwal", "", R.drawable.widget_block_blue)
        }

        val pending = d.tasks.filter { it.submittedAt == null && (it.deadline ?: 0L) > nowMs }.sortedBy { it.deadline }
        val t = pending.firstOrNull()
        if (t == null) {
            taskBox(v, "Tugas", "Semua beres ✓", "", R.drawable.widget_block_green)
        } else {
            val dl = t.deadline ?: nowMs
            val left = dl - nowMs
            val bg = when {
                left < 86_400_000L -> R.drawable.widget_block_pink
                left < 3 * 86_400_000L -> R.drawable.widget_block_blue
                else -> R.drawable.widget_block_green
            }
            taskBox(v, "Deadline · ${pending.size} tugas", t.title, "${whenText(at(dl), now)} · ${shortLeft(now, at(dl))} lagi", bg)
        }

        v.setOnClickPendingIntent(R.id.widget_root, Launch.pending(ctx, "home", 31))
        v.setOnClickPendingIntent(R.id.w_class_box, Launch.pending(ctx, if (openId != null) "presensi" else "home", 32))
        v.setOnClickPendingIntent(R.id.w_task_box, Launch.pending(ctx, "home", 33))
        return v
    }

    private fun classBox(v: RemoteViews, label: String, name: String, time: String, bg: Int) {
        v.setTextViewText(R.id.w_class_label, label)
        v.setTextViewText(R.id.w_class_name, name)
        v.setTextViewText(R.id.w_class_time, time)
        v.setInt(R.id.w_class_box, "setBackgroundResource", bg)
    }

    private fun taskBox(v: RemoteViews, label: String, name: String, time: String, bg: Int) {
        v.setTextViewText(R.id.w_task_label, label)
        v.setTextViewText(R.id.w_task_name, name)
        v.setTextViewText(R.id.w_task_time, time)
        v.setInt(R.id.w_task_box, "setBackgroundResource", bg)
    }
}

// ---------------- Tile Quick Settings ----------------

/** Tile "Catat": langsung membuka editor catatan, otomatis ditandai ke kuliah yang sedang berlangsung. */
class CaptureTileService : TileService() {
    override fun onStartListening() {
        super.onStartListening()
        qsTile?.let { t ->
            t.label = "Catat"
            t.state = Tile.STATE_INACTIVE
            if (Build.VERSION.SDK_INT >= 29) t.subtitle = "Sinau"
            t.updateTile()
        }
    }

    override fun onClick() {
        super.onClick()
        openFromTile(this, "capture")
    }
}

/** Tile "Presensi": menyala saat sesi presensi terbuka di kuliah yang sedang berjalan. */
class PresensiTileService : TileService() {
    override fun onStartListening() {
        super.onStartListening()
        val name = PresensiWatch.openCourseName(this)
        qsTile?.let { t ->
            t.label = "Presensi"
            t.state = if (name != null) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
            if (Build.VERSION.SDK_INT >= 29) t.subtitle = name ?: "Belum dibuka"
            t.updateTile()
        }
    }

    override fun onClick() {
        super.onClick()
        openFromTile(this, "presensi")
    }
}

/** Android 14+ wajib PendingIntent; versi lama memakai Intent. */
private fun openFromTile(s: TileService, target: String) {
    if (Build.VERSION.SDK_INT >= 34) {
        s.startActivityAndCollapse(Launch.pending(s, target, target.hashCode()))
    } else {
        @Suppress("DEPRECATION")
        s.startActivityAndCollapse(Launch.intent(s, target))
    }
}
```

### `app/src/main/java/id/sinau/system/Routine.kt`
```kotlin
package id.sinau.system

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import id.sinau.R
import id.sinau.WIB
import id.sinau.container
import id.sinau.data.CourseInfo
import id.sinau.ui.AppData
import id.sinau.ui.ClassItem
import id.sinau.ui.classesOn
import id.sinau.ui.dayName
import id.sinau.ui.hm
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZonedDateTime

/**
 * Rutinitas harian:
 * - Notifikasi kuliah berlangsung (menetap selama kuliah: hitung mundur, ruang, tombol presensi & catatan).
 * - Saran jam tidur (malam sebelum hari kuliah) dengan tombol pasang alarm bangun.
 * - Checklist sebelum berangkat (barang bawaan matkul hari itu).
 */
object Routine {
    private const val CH_LIVE = "kuliah_live_v1"
    private const val CH_DAILY = "rutin_v1"
    const val A_LIVE = "id.sinau.RUTIN_KULIAH"
    const val A_BED = "id.sinau.RUTIN_TIDUR"
    const val A_WAKE = "id.sinau.RUTIN_PASANG_BANGUN"
    const val A_CHECK = "id.sinau.RUTIN_CHECKLIST"
    const val N_LIVE = 881_000
    const val N_BED = 882_001
    const val N_CHECK = 882_002

    data class Prefs(
        val live: Boolean = true,
        val bedtime: Boolean = false,
        val checklist: Boolean = true,
        val travelMin: Int = 45,
        val prepMin: Int = 45,
        val sleepMin: Int = 450,
    )

    private fun prefs(ctx: Context) = ctx.getSharedPreferences("sinau_rutin", Context.MODE_PRIVATE)

    fun load(ctx: Context): Prefs {
        val p = prefs(ctx)
        val d = Prefs()
        return Prefs(
            p.getBoolean("live", d.live), p.getBoolean("bed", d.bedtime), p.getBoolean("check", d.checklist),
            p.getInt("travel", d.travelMin), p.getInt("prep", d.prepMin), p.getInt("sleep", d.sleepMin),
        )
    }

    fun save(ctx: Context, v: Prefs) {
        prefs(ctx).edit().putBoolean("live", v.live).putBoolean("bed", v.bedtime).putBoolean("check", v.checklist)
            .putInt("travel", v.travelMin).putInt("prep", v.prepMin).putInt("sleep", v.sleepMin).apply()
    }

    private fun intent(ctx: Context, action: String, key: String) =
        Intent(ctx, RoutineReceiver::class.java).setAction(action).setData(Uri.parse("sinau-rutin://$key"))

    private fun pi(ctx: Context, i: Intent) =
        PendingIntent.getBroadcast(ctx, 0, i, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

    private fun at(ctx: Context, ms: Long, p: PendingIntent) {
        val am = ctx.getSystemService(AlarmManager::class.java)
        runCatching {
            if (Alarms.canExact(ctx)) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, ms, p)
            else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, ms, p)
        }
    }

    /** Hari kuliah berikutnya setelah [after] (maks 7 hari), beserta kuliah pertamanya. */
    private fun firstClassAfter(d: AppData, after: ZonedDateTime): ClassItem? {
        for (i in 0L..7L) {
            val c = classesOn(after.toLocalDate().plusDays(i), d.slots, d.byId).firstOrNull { it.start.isAfter(after) }
            if (c != null) return c
        }
        return null
    }

    /** Dipanggil setiap jadwal/alarm dihitung ulang. */
    fun reschedule(ctx: Context, d: AppData) {
        val am = ctx.getSystemService(AlarmManager::class.java)
        val store = prefs(ctx)
        store.getStringSet("keys", emptySet()).orEmpty().forEach { k ->
            val (action, key) = k.split('|', limit = 2).let { it[0] to it.getOrElse(1) { "" } }
            PendingIntent.getBroadcast(ctx, 0, intent(ctx, action, key), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_NO_CREATE)
                ?.let { am.cancel(it); it.cancel() }
        }
        val p = load(ctx)
        val now = ZonedDateTime.now(WIB)
        val nowMs = now.toInstant().toEpochMilli()
        val keys = mutableSetOf<String>()

        if (p.live) {
            (0L..1L).flatMap { classesOn(now.toLocalDate().plusDays(it), d.slots, d.byId) }.forEach { c ->
                val s = c.start.toInstant().toEpochMilli()
                val e = c.end.toInstant().toEpochMilli()
                if (e <= nowMs) return@forEach
                val key = "${c.course.id}-$s"
                val i = intent(ctx, A_LIVE, key).putExtra("id", c.course.id).putExtra("name", c.course.nama)
                    .putExtra("room", c.slot.room).putExtra("start", s).putExtra("end", e)
                if (s > nowMs) {
                    at(ctx, s, pi(ctx, i))
                    keys += "$A_LIVE|$key"
                } else {
                    showLive(ctx, c.course.id, c.course.nama, c.slot.room, s, e)
                }
            }
        }
        val next = firstClassAfter(d, now.plusHours(3))
        if (next != null) {
            val leave = next.start.minusMinutes(p.travelMin.toLong())
            val wake = leave.minusMinutes(p.prepMin.toLong())
            if (p.bedtime) {
                val bed = wake.minusMinutes(p.sleepMin.toLong())
                val notify = bed.minusMinutes(30).toInstant().toEpochMilli()
                if (notify > nowMs) {
                    val key = "bed-${next.start.toLocalDate()}"
                    at(ctx, notify, pi(ctx, intent(ctx, A_BED, key)
                        .putExtra("wake", wake.toInstant().toEpochMilli()).putExtra("bed", bed.toInstant().toEpochMilli())
                        .putExtra("name", next.course.nama).putExtra("start", next.start.toInstant().toEpochMilli())))
                    keys += "$A_BED|$key"
                }
            }
            if (p.checklist) {
                val notify = leave.minusMinutes(15).toInstant().toEpochMilli()
                if (notify > nowMs) {
                    val key = "check-${next.start.toLocalDate()}"
                    at(ctx, notify, pi(ctx, intent(ctx, A_CHECK, key).putExtra("day", next.start.toLocalDate().toString())
                        .putExtra("leave", leave.toInstant().toEpochMilli())))
                    keys += "$A_CHECK|$key"
                }
            }
        }
        store.edit().putStringSet("keys", keys).apply()
    }

    /** Barang bawaan untuk semua kuliah pada [day]. */
    fun bring(d: AppData, day: LocalDate): List<Pair<String, String>> =
        classesOn(day, d.slots, d.byId).flatMap { c -> CourseInfo.get(c.course.id).bawa.map { it to c.course.nama } }
            .distinctBy { it.first.lowercase() }

    private fun channels(ctx: Context) {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(CH_LIVE) == null) {
            nm.createNotificationChannel(NotificationChannel(CH_LIVE, "Kuliah berlangsung", NotificationManager.IMPORTANCE_LOW).apply {
                description = "Notifikasi menetap selama kuliah: sisa waktu, ruang, tombol presensi"
            })
        }
        if (nm.getNotificationChannel(CH_DAILY) == null) {
            nm.createNotificationChannel(NotificationChannel(CH_DAILY, "Rutinitas harian", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "Saran jam tidur dan checklist sebelum berangkat"
            })
        }
    }

    private fun notify(ctx: Context, id: Int, n: android.app.Notification) {
        runCatching { NotificationManagerCompat.from(ctx).notify(id, n) }
    }

    fun showLive(ctx: Context, courseId: Int, name: String, room: String?, start: Long, end: Long) {
        val now = System.currentTimeMillis()
        if (end <= now) return
        channels(ctx)
        val endText = Instant.ofEpochMilli(end).atZone(WIB).format(hm)
        val n = NotificationCompat.Builder(ctx, CH_LIVE)
            .setSmallIcon(R.drawable.ic_stat_blek)
            .setContentTitle(name)
            .setContentText(listOfNotNull(room, "selesai $endText").joinToString(" · "))
            .setOngoing(true)
            .setSilent(true)
            .setWhen(end)
            .setShowWhen(true)
            .setUsesChronometer(true)
            .setChronometerCountDown(true)
            .setTimeoutAfter(end - now)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setContentIntent(Launch.pending(ctx, "course:$courseId", 40))
            .addAction(0, "Presensi", Launch.pending(ctx, "presensi", 41))
            .addAction(0, "Catatan", Launch.pending(ctx, "course:$courseId", 42))
            .build()
        notify(ctx, N_LIVE, n)
    }

    fun showBedtime(ctx: Context, wake: Long, bed: Long, name: String, start: Long) {
        channels(ctx)
        val w = Instant.ofEpochMilli(wake).atZone(WIB)
        val b = Instant.ofEpochMilli(bed).atZone(WIB)
        val s = Instant.ofEpochMilli(start).atZone(WIB)
        val set = PendingIntent.getBroadcast(
            ctx, 2, Intent(ctx, RoutineReceiver::class.java).setAction(A_WAKE).putExtra("wake", wake).putExtra("name", name),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val n = NotificationCompat.Builder(ctx, CH_DAILY)
            .setSmallIcon(R.drawable.ic_stat_blek)
            .setContentTitle("Tidur jam ${b.format(hm)} ya")
            .setContentText("Besok $name ${s.format(hm)}. Bangun ${w.format(hm)} biar tidak buru-buru.")
            .setStyle(NotificationCompat.BigTextStyle().bigText(
                "Kuliah pertama: $name, ${dayName(s.toLocalDate())} ${s.format(hm)}.\n" +
                    "Bangun ${w.format(hm)} (siap-siap + perjalanan), tidur ${b.format(hm)} supaya tidurnya cukup.",
            ))
            .setAutoCancel(true)
            .addAction(0, "Pasang alarm ${w.format(hm)}", set)
            .setContentIntent(Launch.pending(ctx, "alarms", 43))
            .build()
        notify(ctx, N_BED, n)
    }

    fun showChecklist(ctx: Context, d: AppData, day: LocalDate, leave: Long) {
        val items = bring(d, day)
        if (items.isEmpty()) return
        channels(ctx)
        val l = Instant.ofEpochMilli(leave).atZone(WIB)
        val body = items.joinToString("\n") { (thing, course) -> "☐ $thing  ($course)" }
        val n = NotificationCompat.Builder(ctx, CH_DAILY)
            .setSmallIcon(R.drawable.ic_stat_blek)
            .setContentTitle("Berangkat ${l.format(hm)} · cek bawaan")
            .setContentText(items.joinToString(", ") { it.first })
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setAutoCancel(true)
            .setContentIntent(Launch.pending(ctx, "home", 44))
            .build()
        notify(ctx, N_CHECK, n)
    }
}

class RoutineReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Routine.A_LIVE -> Routine.showLive(
                context, intent.getIntExtra("id", 0), intent.getStringExtra("name").orEmpty(), intent.getStringExtra("room"),
                intent.getLongExtra("start", 0L), intent.getLongExtra("end", 0L),
            )
            Routine.A_BED -> Routine.showBedtime(
                context, intent.getLongExtra("wake", 0L), intent.getLongExtra("bed", 0L),
                intent.getStringExtra("name").orEmpty(), intent.getLongExtra("start", 0L),
            )
            Routine.A_WAKE -> {
                val wake = intent.getLongExtra("wake", 0L)
                if (wake > System.currentTimeMillis()) {
                    val z = Instant.ofEpochMilli(wake).atZone(WIB)
                    val list = Alarms.customList(context) +
                        CustomAlarm(System.currentTimeMillis(), "Bangun, kuliah ${intent.getStringExtra("name").orEmpty()}", z.hour, z.minute, emptySet(), wake)
                    Alarms.saveCustom(context, list)
                    Alarms.rescheduleAsync(context)
                }
                NotificationManagerCompat.from(context).cancel(Routine.N_BED)
            }
            Routine.A_CHECK -> {
                val pending = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        val day = runCatching { LocalDate.parse(intent.getStringExtra("day")) }.getOrNull() ?: return@launch
                        Routine.showChecklist(context, context.container.repo.snapshot(), day, intent.getLongExtra("leave", 0L))
                    } catch (e: Exception) {
                        // lewati
                    } finally {
                        pending.finish()
                    }
                }
            }
        }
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
import kotlinx.coroutines.launch
import androidx.compose.material.icons.rounded.Share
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
    var exporting by remember { mutableStateOf(false) }
    if (exporting) ExportDialog(d, selected) { exporting = false }

    LazyColumn(
        modifier = Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            ScreenTitle("Agenda", "${dayName(selected)}, ${dateLabel(selected)}") {
                CircleIconButton(Icons.Rounded.Share, "Ekspor jadwal", { exporting = true })
            }
        }
        id.sinau.data.Holidays.name(selected)?.let { h ->
            item {
                FlatCard(color = Tok.GreenSoft) {
                    Text(h, style = MaterialTheme.typography.titleMedium)
                    Text(
                        if (id.sinau.data.Holidays.off(selected) != null) "Libur: kuliah, alarm, dan mode senyap hari ini dilewati."
                        else "Cuti bersama: jadwal kuliah tetap ditampilkan (bisa diubah di Pengaturan).",
                        style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2,
                    )
                }
            }
        }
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


@Composable
private fun ExportDialog(d: AppData, day: LocalDate, onDismiss: () -> Unit) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    val monday = day.minusDays((day.dayOfWeek.value - 1).toLong())
    var busy by remember { mutableStateOf(false) }
    fun run(lock: Boolean, then: suspend (android.graphics.Bitmap) -> Unit) {
        if (busy) return
        busy = true
        scope.launch {
            val bmp = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { ScheduleExport.render(ctx, d, monday, lock) }
            runCatching { then(bmp) }
            busy = false
            onDismiss()
        }
    }
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Tok.Paper,
        title = { Text("Ekspor jadwal", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Minggu ${dateLabel(monday)} – ${dateLabel(monday.plusDays(6))}", style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2)
                PillButton("Gambar (PNG)", onClick = { run(false) { ScheduleExport.sharePng(ctx, it) } }, modifier = Modifier.fillMaxWidth(), primary = true)
                PillButton("PDF untuk dicetak", onClick = { run(false) { ScheduleExport.sharePdf(ctx, it) } }, modifier = Modifier.fillMaxWidth(),
                    container = Tok.Surface, content = Tok.Ink)
                PillButton("Jadikan wallpaper layar kunci", modifier = Modifier.fillMaxWidth(), container = Tok.Surface, content = Tok.Ink, onClick = {
                    run(true) { bmp ->
                        val ok = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { ScheduleExport.setLockWallpaper(ctx, bmp) }
                        android.widget.Toast.makeText(ctx, if (ok) "Wallpaper layar kunci dipasang." else "Gagal memasang wallpaper.", android.widget.Toast.LENGTH_SHORT).show()
                    }
                })
                if (busy) Text("Menyiapkan gambar…", style = MaterialTheme.typography.labelMedium, color = Tok.Ink3)
            }
        },
        confirmButton = { androidx.compose.material3.TextButton(onClick = onDismiss) { Text("Tutup", color = Tok.Ink) } },
    )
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

    /** [display] = teks yang tampil di gelembung (bila beda dari instruksi lengkap yang dikirim ke AI). */
    fun sendAi(text: String, display: String? = null) {
        val q = text.trim()
        val imgs = attachments.value
        val refs = mentions.value
        if ((q.isEmpty() && imgs.isEmpty()) || aiStatus.value != null) return
        val modelText = q.ifEmpty { "Lihat gambar ini." }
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
                    append(modelText)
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

    private fun backupExtras(): Map<String, String> = mapOf(
        "planner" to Planner.exportJson(),
        "study" to Study.exportJson(),
        "infoDosen" to id.sinau.data.CourseInfo.exportJson(appCtx),
    )

    private fun restoreExtras(x: Map<String, String>) {
        x["planner"]?.let { Planner.importJson(it) }
        x["study"]?.let { Study.importJson(it) }
        x["infoDosen"]?.let { id.sinau.data.CourseInfo.importJson(appCtx, it) }
        if (x.isNotEmpty()) refreshAlarms()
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

### `app/src/main/java/id/sinau/ui/BlekTalk.kt`
```kotlin
package id.sinau.ui

import id.sinau.WIB
import id.sinau.data.Holidays
import java.time.ZonedDateTime

/**
 * Kalimat Blek saat diketuk. Ketukan pertama memakai info paling relevan (libur, kuliah, tugas mepet),
 * ketukan berikutnya bergiliran ke kalimat lain. [data] diperbarui oleh AppViewModel.
 */
object BlekTalk {
    @Volatile var data: AppData = AppData()

    fun line(pose: Pose, taps: Int): String {
        val now = ZonedDateTime.now(WIB)
        val d = data
        val nowMs = now.toInstant().toEpochMilli()
        val lines = mutableListOf<String>()

        Holidays.name(now.toLocalDate())?.let { lines += "Hari ini libur: $it. Istirahat yang cukup, ya." }
        val byId = d.courses.associateBy { it.id }
        val (next, live) = runCatching { nextClass(d.slots, byId, now) }.getOrDefault(null to false)
        if (next != null) {
            val name = next.course.nama
            lines += when {
                live -> "Sekarang kuliah $name. Jangan lupa presensi!"
                next.start.toLocalDate() == now.toLocalDate() -> "Kuliah berikutnya $name, jam ${next.start.format(hm)}."
                else -> "Kuliah berikutnya ${dayName(next.start.toLocalDate()).lowercase()}: $name."
            }
        }
        val soon = d.tasks.count { t ->
            val dl = t.deadline
            t.submittedAt == null && dl != null && dl - nowMs in 0..86_400_000L
        }
        if (soon > 0) lines += "Ada $soon tugas yang tenggatnya kurang dari sehari. Semangat!"
        val open = runCatching { todoItems(d, now).count { !it.done } }.getOrDefault(0)
        if (open > 0) lines += "Masih ada $open to-do. Satu-satu saja."

        lines += when (pose) {
            Pose.Tidur -> "Zzz… lima menit lagi."
            Pose.Panik -> "Tarik napas. Kerjakan yang tenggatnya paling dekat dulu."
            Pose.Mikir -> "Hmm… lagi mikir. Kalau buntu, tanya AI saja."
            Pose.Senang, Pose.Hadir -> "Yay! Hari yang bagus."
            Pose.Alarm -> "Kring! Bangun, bangun!"
            Pose.Baca -> "Lagi baca materi. Mau ikut?"
            Pose.Normal -> "Halo! Aku Blek."
        }
        lines += listOf(
            "Jangan lupa minum air.",
            "Sudah istirahatkan mata belum?",
            "Ketuk lagi kalau bosan.",
        )
        if (taps > 0 && taps % 7 == 0) return "Hei, geli!"
        return lines[(taps - 1).coerceAtLeast(0) % lines.size]
    }
}
```

### `app/src/main/java/id/sinau/ui/CourseInfoUi.kt`
```kotlin
package id.sinau.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import id.sinau.data.Course
import id.sinau.data.CourseInfo
import id.sinau.data.CourseNote

/** Nomor WA → tautan wa.me (0812… → 62812…). */
fun waLink(number: String): String? {
    val digits = number.filter { it.isDigit() }
    if (digits.length < 8) return null
    val intl = if (digits.startsWith("0")) "62" + digits.drop(1) else digits
    return "https://wa.me/$intl"
}

/** Kartu info dosen & barang bawaan di Ringkasan matkul. */
@Composable
fun DosenCard(c: Course, emailFromEthol: String?) {
    val ctx = LocalContext.current
    val info = CourseInfo.get(c.id)
    var editing by remember { mutableStateOf(false) }
    if (editing) CourseInfoDialog(c) { editing = false }
    val email = info.email.ifBlank { emailFromEthol.orEmpty() }
    FlatCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Avatar(c.dosen, 44.dp, bg = Tok.Card)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(c.dosen, style = MaterialTheme.typography.titleMedium)
                Text(
                    listOfNotNull(info.ruang.ifBlank { null }?.let { "Ruang $it" }, info.konsultasi.ifBlank { null }?.let { "Konsultasi $it" })
                        .joinToString(" · ").ifBlank { "Ketuk ✎ untuk isi ruang & jam konsultasi" },
                    style = MaterialTheme.typography.labelMedium, color = Tok.Ink3,
                )
            }
            CircleIconButton(Icons.Outlined.Edit, "Ubah info dosen", { editing = true }, bg = Tok.Card)
        }
        if (info.catatan.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            Text(info.catatan, style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2)
        }
        if (info.bawa.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            Text("Bawa tiap kuliah", style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.height(6.dp))
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                info.bawa.forEach { Tag(it, Tok.Card, Tok.Ink) }
            }
        }
        val wa = waLink(info.wa)
        if (wa != null || email.isNotBlank()) {
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                wa?.let { PillButton("WhatsApp", onClick = { openUrl(ctx, it) }, icon = Icons.Rounded.Chat, container = Tok.Green, content = Tok.Ink) }
                if (email.isNotBlank()) PillButton("Email", onClick = { openUrl(ctx, "mailto:$email") }, icon = Icons.Rounded.Email, container = Tok.Card, content = Tok.Ink)
            }
        }
    }
}

@Composable
private fun Field(label: String, value: String, hint: String, onChange: (String) -> Unit) {
    Text(label, style = MaterialTheme.typography.labelLarge)
    Spacer(Modifier.height(4.dp))
    BasicTextField(
        value = value, onValueChange = onChange, maxLines = 3,
        textStyle = MaterialTheme.typography.bodyLarge.copy(color = Tok.Ink), cursorBrush = SolidColor(Tok.Ink),
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Tok.Surface).padding(12.dp),
        decorationBox = { inner ->
            Box {
                if (value.isEmpty()) Text(hint, style = MaterialTheme.typography.bodyLarge, color = Tok.Ink3)
                inner()
            }
        },
    )
    Spacer(Modifier.height(10.dp))
}

@Composable
fun CourseInfoDialog(c: Course, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val cur = CourseInfo.get(c.id)
    var wa by remember { mutableStateOf(cur.wa) }
    var email by remember { mutableStateOf(cur.email) }
    var ruang by remember { mutableStateOf(cur.ruang) }
    var konsultasi by remember { mutableStateOf(cur.konsultasi) }
    var catatan by remember { mutableStateOf(cur.catatan) }
    var bawa by remember { mutableStateOf(cur.bawa.joinToString(", ")) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Tok.Paper,
        title = { Text("Info ${c.nama}", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Field("WhatsApp dosen", wa, "0812…") { wa = it }
                Field("Email", email, "dosen@pens.ac.id") { email = it }
                Field("Ruang dosen", ruang, "mis. D-405") { ruang = it }
                Field("Jam konsultasi", konsultasi, "mis. Selasa 13–15") { konsultasi = it }
                Field("Barang bawaan tiap kuliah", bawa, "laptop, kabel LAN (pisahkan dengan koma)") { bawa = it }
                Field("Catatan", catatan, "mis. tidak terima tugas telat") { catatan = it }
                Text("Barang bawaan dipakai untuk checklist sebelum berangkat.", style = MaterialTheme.typography.labelMedium, color = Tok.Ink3)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                CourseInfo.save(
                    ctx, c.id,
                    CourseNote(
                        wa.trim(), email.trim(), ruang.trim(), konsultasi.trim(), catatan.trim(),
                        bawa.split(',', '\n').map { it.trim() }.filter { it.isNotEmpty() }.distinct().take(12),
                    ),
                )
                onDismiss()
            }) { Text("Simpan", color = Tok.Ink) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal", color = Tok.Ink2) } },
    )
}

/** Kartu "Bawa hari ini" di Beranda (dari barang bawaan matkul yang kuliah hari ini). */
@Composable
fun BringCard(items: List<Pair<String, String>>) {
    if (items.isEmpty()) return
    FlatCard(color = Tok.GreenSoft) {
        Text("Bawa hari ini", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(6.dp))
        items.forEach { (thing, course) ->
            Text("• $thing", style = MaterialTheme.typography.bodyLarge)
            Text("   $course", style = MaterialTheme.typography.labelMedium, color = Tok.Ink3)
        }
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
    // Libur nasional (dan cuti bersama bila diaktifkan): jadwal tetap ditiadakan, kuliah pengganti tetap ada.
    val holiday = id.sinau.data.Holidays.off(date) != null
    val base = if (holiday) emptyList() else slots.filter { it.day == date.dayOfWeek.value }.mapNotNull { s ->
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
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import id.sinau.R
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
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
    tappable: Boolean = true,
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
    // Ketuk Blek (yang cukup besar): gerakannya diputar sekali lagi + gelembung kalimat singkat.
    val canTap = tappable && size >= 56.dp
    var taps by remember { mutableIntStateOf(0) }
    var talk by remember { mutableStateOf<String?>(null) }
    val poke = remember { Animatable(1f) }
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val source = remember { MutableInteractionSource() }
    LaunchedEffect(taps) {
        if (taps > 0) {
            delay(2800)
            talk = null
        }
    }

    // Gerak pose diputar beberapa kali saat Blek muncul/berganti pose, lalu diam (tidak berulang terus,
    // supaya HP tidak terus menggambar ulang). Kedip sekali di tengah gerakan.
    val run = remember(pose) { Animatable(if (moving) 0f else cycles) }
    val tapFrom = (cycles - 1f).coerceAtLeast(0f)
    LaunchedEffect(pose, moving, taps) {
        when {
            taps > 0 -> {
                run.snapTo(tapFrom)
                run.animateTo(cycles, tween(((cycles - tapFrom) * periodOf(pose)).toInt(), easing = LinearEasing))
            }
            moving -> run.animateTo(cycles, tween((periodOf(pose) * cycles).toInt(), easing = LinearEasing))
            else -> run.snapTo(cycles)
        }
    }
    val enter = remember(pose) { Animatable(if (moving) 0.86f else 1f) }
    LaunchedEffect(pose, moving) { if (moving) enter.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = 320f)) }
    // derivedStateOf: Blek hanya digambar ulang saat kedip mulai/selesai, bukan tiap frame.
    val blink by remember(pose, moving, taps) {
        derivedStateOf {
            val r = if (taps > 0) run.value - tapFrom else run.value
            (moving || taps > 0) && pose.eyes != null && r in 0.45f..0.52f
        }
    }
    val tapMod = if (!canTap) Modifier else Modifier.clickable(
        interactionSource = source, indication = null, onClickLabel = "Ketuk Blek",
    ) {
        taps++
        talk = BlekTalk.line(pose, taps)
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        scope.launch {
            poke.snapTo(0.9f)
            poke.animateTo(1f, spring(dampingRatio = 0.4f, stiffness = 420f))
        }
    }

    Box(
        modifier.size(size).then(tapMod).graphicsLayer {
            val r = run.value
            val active = r < cycles
            val p = if (active) r - r.toInt() else 0f
            val w = this.size.width
            val s = enter.value * poke.value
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
            alpha = ((enter.value - 0.86f) / 0.14f).coerceIn(0f, 1f) * 0.6f + 0.4f
            transformOrigin = TransformOrigin(0.5f, 0.88f)
        },
    ) {
        Image(painterResource(pose.res(body)), contentDescription = null, modifier = Modifier.fillMaxSize())
        talk?.let { t ->
            Popup(popupPositionProvider = AboveAnchor, onDismissRequest = { talk = null }) {
                Text(
                    t, style = MaterialTheme.typography.bodyMedium, color = Tok.Ink,
                    modifier = Modifier.widthIn(max = 240.dp)
                        .background(Tok.Card, RoundedCornerShape(16.dp))
                        .border(1.dp, Tok.Line, RoundedCornerShape(16.dp))
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                )
            }
        }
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

/** Gelembung kalimat di atas Blek (atau di bawahnya bila tak cukup ruang), tetap di dalam layar. */
private object AboveAnchor : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect, windowSize: IntSize, layoutDirection: LayoutDirection, popupContentSize: IntSize,
    ): IntOffset {
        val gap = 16
        val maxX = (windowSize.width - popupContentSize.width).coerceAtLeast(0)
        val x = (anchorBounds.left + (anchorBounds.width - popupContentSize.width) / 2).coerceIn(0, maxX)
        val above = anchorBounds.top - popupContentSize.height - gap
        return IntOffset(x, if (above >= 0) above else anchorBounds.bottom + gap)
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
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Icon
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
import id.sinau.data.Materi
import id.sinau.data.Session
import id.sinau.data.Task
import kotlin.math.roundToInt

enum class CourseTab(val label: String) {
    Ringkasan("Ringkasan"), Materi("Materi"), Tugas("Tugas"), Presensi("Presensi"), Catatan("Catatan")
}

private const val DAY_MS = 86_400_000L

/**
 * Materi dikelompokkan per pertemuan: tanggal unggah dicocokkan dengan tanggal sesi presensi matkul itu.
 * Tanpa data sesi → per pekan. Tanpa tanggal sama sekali → satu daftar.
 */
private fun groupMateri(files: List<Materi>, sessions: List<Session>): List<Pair<String, List<Materi>>> {
    if (files.none { it.date != null }) return listOf("" to files)
    val times = sessions.map { it.time }.sorted()
    return files.sortedByDescending { it.date ?: 0L }.groupBy { m ->
        val dt = m.date
        if (dt == null) {
            "Tanpa tanggal"
        } else {
            val day = at(dt).toLocalDate()
            val n = times.count { it <= dt + DAY_MS / 2 }
            if (times.isNotEmpty() && n > 0) "Pertemuan $n" else {
                val monday = day.minusDays((day.dayOfWeek.value - 1).toLong())
                "Pekan ${dateLabel(monday)}"
            }
        }
    }.toList()
}

@Composable
fun CourseScreen(vm: AppViewModel, nav: Nav, courseId: Int, initial: CourseTab) {
    val ctx = LocalContext.current
    val d by vm.data.collectAsStateWithLifecycle()
    val now by vm.now.collectAsStateWithLifecycle()
    val notes by vm.notes.collectAsStateWithLifecycle()
    val materi by vm.materi.collectAsStateWithLifecycle()
    val syncing by vm.syncing.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableStateOf(initial) }
    var styling by remember { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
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
    // Warna hero = warna folder matkul (bisa diatur); status kehadiran ada di tab Ringkasan & Presensi.
    val hero = CourseStyle.color(c).color
    val tasks = remember(d) { d.tasks.filter { it.courseId == courseId }.sortedByDescending { it.deadline ?: 0L } }
    val files = remember(materi) { materi.filter { it.courseId == courseId } }
    val courseNotes = remember(notes) { notes.filter { it.courseId == courseId } }
    val nowMs = now.toInstant().toEpochMilli()
    val pending = remember(d, now) {
        tasks.filter { t ->
            val dl = t.deadline
            t.submittedAt == null && t.grade == null && dl != null && dl > nowMs - 7 * DAY_MS
        }.sortedBy { it.deadline }
    }
    val groups = remember(files, sessions, query) {
        groupMateri(if (query.isBlank()) files else files.filter { it.title.contains(query, ignoreCase = true) }, sessions)
    }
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
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircleIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Kembali", nav.pop)
                Spacer(Modifier.weight(1f))
                val pinned = CourseStyle.pinned(c)
                CircleIconButton(
                    if (pinned) Icons.Rounded.PushPin else Icons.Outlined.PushPin,
                    if (pinned) "Lepas sematan" else "Sematkan folder",
                    { CourseStyle.setPinned(ctx, c, !pinned) },
                )
                Spacer(Modifier.width(8.dp))
                CircleIconButton(Icons.Rounded.Palette, "Atur tampilan folder", { styling = true })
            }
        }
        item {
            FlatCard(color = hero, padding = PaddingValues(22.dp)) {
                Box(Modifier.size(44.dp).clip(CircleShape).background(Tok.Card), contentAlignment = Alignment.Center) {
                    Icon(CourseStyle.icon(c).icon, null, tint = Tok.Ink, modifier = Modifier.size(24.dp))
                }
                Spacer(Modifier.height(12.dp))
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
        item {
            Row(Modifier.horizontalScroll(rememberScrollState())) {
                Segmented(CourseTab.entries.map { it to it.label }, tab) { tab = it }
            }
        }
        when (tab) {
            CourseTab.Ringkasan -> overviewItems(
                vm, nav, c, d, now, next, sessions, pending, files, courseNotes,
                onTab = { tab = it },
                dosenEmail = contact.first,
            )
            CourseTab.Materi ->
                if (files.isEmpty()) {
                    item { MascotNote("Belum ada materi di matkul ini. Tarik ulang dari tab Materi.", Pose.Baca) }
                } else {
                    if (files.size > 6) item { SearchField(query, { query = it }, "Cari di materi ${c.nama}…") }
                    if (groups.all { it.second.isEmpty() }) item { EmptyNote("Tidak ada materi yang cocok.") }
                    groups.forEachIndexed { gi, (label, list) ->
                        if (list.isNotEmpty()) {
                            if (label.isNotBlank()) item(key = "g$label") { SectionTitle(label, list.size.toString()) }
                            item(key = "l$label") {
                                ListCard(Modifier.appear(gi)) {
                                    list.forEachIndexed { i, m ->
                                        if (i > 0) RowDivider()
                                        FileRow(m.title, m.date?.let { dateLabel(at(it).toLocalDate()) }, m.url, "materi/$courseId", vm, nav)
                                    }
                                }
                            }
                        }
                    }
                }
            CourseTab.Tugas -> {
                val graded = tasks.filter { it.grade != null }.sortedBy { it.deadline ?: 0L }.takeLast(8)
                if (graded.size >= 2) item { GradeChart(graded) }
                if (tasks.isEmpty()) item { MascotNote("Belum ada tugas di matkul ini.", Pose.Senang) }
                else item { TaskStack(tasks, d, now) { nav.task(it.id) } }
            }
            CourseTab.Presensi -> item { AttendanceDetail(sessions, syncing) { vm.refreshAttendance(courseId) } }
            CourseTab.Catatan -> {
                item { PillButton("Catatan baru", onClick = { nav.editor(null, courseId) }, icon = Icons.Rounded.Edit) }
                if (courseNotes.isEmpty()) item { MascotNote("Belum ada catatan. Catatan yang ditulis saat jam kuliah ini otomatis masuk ke sini.", Pose.Mikir) }
                else items(courseNotes, key = { it.id }) { n -> NoteCard(n, d, now) { nav.editor(n.id, null) } }
            }
        }
    }
    if (styling) CourseStyleDialog(c, folderStats(c, d, materi)) { styling = false }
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

### `app/src/main/java/id/sinau/ui/ScheduleExport.kt`
```kotlin
package id.sinau.ui

import android.app.WallpaperManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import id.sinau.R
import id.sinau.data.Holidays
import java.io.File
import java.time.LocalDate

/** Jadwal satu minggu digambar ke Bitmap (tegak 1080 px, cocok jadi wallpaper), lalu PNG/PDF/wallpaper. */
object ScheduleExport {
    private const val W = 1080

    fun render(ctx: Context, d: AppData, monday: LocalDate, forLockScreen: Boolean = false): Bitmap {
        val bold = runCatching { ResourcesCompat.getFont(ctx, R.font.plus_jakarta_sans_bold) }.getOrNull() ?: Typeface.DEFAULT_BOLD
        val reg = runCatching { ResourcesCompat.getFont(ctx, R.font.plus_jakarta_sans_regular) }.getOrNull() ?: Typeface.DEFAULT
        fun paint(size: Float, tf: Typeface, color: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = size; typeface = tf; this.color = color }
        val ink = 0xFF121212.toInt()
        val ink2 = 0xFF4A4640.toInt()
        val blue = 0xFF9CCFFF.toInt()
        val green = 0xFFDDF5E5.toInt()
        val surface = 0xFFF5F3EF.toInt()

        val days = (0L..6L).map { monday.plusDays(it) }.map { it to classesOn(it, d.slots, d.byId) }
            .filter { (day, list) -> list.isNotEmpty() || day.dayOfWeek.value <= 5 }
        val top = if (forLockScreen) 520f else 90f
        val rowH = 128f
        val contentH = days.sumOf { (_, list) -> (maxOf(list.size, 1) * rowH + 70f).toDouble() }.toFloat()
        val h = maxOf(if (forLockScreen) 2340f else 0f, top + 180f + contentH + 200f).toInt()

        val bmp = Bitmap.createBitmap(W, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(0xFFFFFFFF.toInt())
        var y = top
        c.drawText("Jadwal kuliah", 72f, y + 70f, paint(72f, bold, ink))
        c.drawText("${dateLabel(monday)} – ${dateLabel(monday.plusDays(6))} ${monday.plusDays(6).year}", 72f, y + 130f, paint(36f, reg, ink2))
        y += 190f
        val block = Paint(Paint.ANTI_ALIAS_FLAG)
        days.forEach { (day, list) ->
            c.drawText(dayName(day), 72f, y + 44f, paint(40f, bold, ink))
            val holiday = Holidays.name(day)
            if (holiday != null) c.drawText(holiday, 420f, y + 44f, paint(30f, reg, 0xFF0E5A2E.toInt()))
            y += 66f
            if (list.isEmpty()) {
                block.color = if (holiday != null) green else surface
                c.drawRoundRect(RectF(72f, y, W - 72f, y + rowH - 20f), 36f, 36f, block)
                c.drawText(if (holiday != null) "Libur" else "Tidak ada kuliah", 108f, y + 68f, paint(32f, reg, ink2))
                y += rowH
            } else {
                list.forEach { ci ->
                    block.color = blue
                    c.drawRoundRect(RectF(72f, y, W - 72f, y + rowH - 20f), 36f, 36f, block)
                    c.drawText("${ci.start.format(hm)}–${ci.end.format(hm)}", 108f, y + 46f, paint(30f, reg, ink2))
                    val name = ci.course.nama.let { if (it.length > 34) it.take(33) + "…" else it }
                    c.drawText(name, 108f, y + 88f, paint(36f, bold, ink))
                    ci.slot.room?.let { r ->
                        val p = paint(30f, reg, ink2)
                        c.drawText(r, W - 108f - p.measureText(r), y + 46f, p)
                    }
                    y += rowH
                }
            }
            y += 4f
        }
        ContextCompat.getDrawable(ctx, R.drawable.blek_normal)?.let { dr ->
            dr.setBounds(W - 72 - 200, h - 260, W - 72, h - 60)
            dr.draw(c)
        }
        c.drawText("Sinau", 72f, h - 110f, paint(44f, bold, ink))
        return bmp
    }

    private fun outFile(ctx: Context, name: String): File {
        val dir = File(ctx.getExternalFilesDir(null), "share").apply { mkdirs() }
        return File(dir, name)
    }

    private fun share(ctx: Context, f: File, mime: String) {
        val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.files", f)
        val send = Intent(Intent.ACTION_SEND).setType(mime).putExtra(Intent.EXTRA_STREAM, uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        ctx.startActivity(Intent.createChooser(send, "Bagikan jadwal").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    fun sharePng(ctx: Context, bmp: Bitmap) {
        val f = outFile(ctx, "jadwal_sinau.png")
        f.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        share(ctx, f, "image/png")
    }

    fun sharePdf(ctx: Context, bmp: Bitmap) {
        val doc = PdfDocument()
        // A4 dalam point (1/72 inci).
        val page = doc.startPage(PdfDocument.PageInfo.Builder(595, 842, 1).create())
        val scale = minOf(595f / bmp.width, 842f / bmp.height)
        val w = bmp.width * scale
        val h = bmp.height * scale
        page.canvas.drawBitmap(bmp, null, RectF((595 - w) / 2, 0f, (595 + w) / 2, h), Paint(Paint.FILTER_BITMAP_FLAG))
        doc.finishPage(page)
        val f = outFile(ctx, "jadwal_sinau.pdf")
        f.outputStream().use { doc.writeTo(it) }
        doc.close()
        share(ctx, f, "application/pdf")
    }

    /** Pasang sebagai wallpaper layar kunci (ruang atas dikosongkan untuk jam). */
    fun setLockWallpaper(ctx: Context, bmp: Bitmap): Boolean = runCatching {
        val wm = WallpaperManager.getInstance(ctx)
        if (Build.VERSION.SDK_INT >= 24) wm.setBitmap(bmp, null, true, WallpaperManager.FLAG_LOCK) else wm.setBitmap(bmp)
        true
    }.getOrDefault(false)
}
```

### `app/src/main/java/id/sinau/ui/SettingsMore.kt`
```kotlin
package id.sinau.ui

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.provider.DocumentsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import id.sinau.R
import id.sinau.WIB
import id.sinau.data.Holidays
import id.sinau.system.AutoBackup
import id.sinau.system.Routine
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZonedDateTime

// =====================================================================
// Ikon app alternatif (activity-alias di manifest)
// =====================================================================

object AppIcon {
    enum class Choice(val alias: String, val label: String, val bg: Int, val fg: Int) {
        Pink("IconPink", "Pink", R.color.ic_bg, R.drawable.ic_launcher_fg),
        Biru("IconBiru", "Biru", R.color.ic_bg_biru, R.drawable.ic_launcher_fg),
        Hijau("IconHijau", "Hijau", R.color.ic_bg_hijau, R.drawable.ic_launcher_fg),
        Hitam("IconHitam", "Hitam", R.color.ic_bg_hitam, R.drawable.ic_launcher_fg_terang),
    }

    private fun cn(ctx: Context, c: Choice) = ComponentName(ctx.packageName, "id.sinau.${c.alias}")

    fun current(ctx: Context): Choice {
        val pm = ctx.packageManager
        return Choice.entries.firstOrNull { c ->
            val st = runCatching { pm.getComponentEnabledSetting(cn(ctx, c)) }.getOrDefault(PackageManager.COMPONENT_ENABLED_STATE_DEFAULT)
            st == PackageManager.COMPONENT_ENABLED_STATE_ENABLED ||
                (st == PackageManager.COMPONENT_ENABLED_STATE_DEFAULT && c == Choice.Pink)
        } ?: Choice.Pink
    }

    /** Aktifkan ikon pilihan dulu, baru matikan yang lain, supaya selalu ada satu ikon di laci app. */
    fun set(ctx: Context, choice: Choice) {
        val pm = ctx.packageManager
        runCatching {
            pm.setComponentEnabledSetting(cn(ctx, choice), PackageManager.COMPONENT_ENABLED_STATE_ENABLED, PackageManager.DONT_KILL_APP)
            Choice.entries.filter { it != choice }.forEach {
                pm.setComponentEnabledSetting(cn(ctx, it), PackageManager.COMPONENT_ENABLED_STATE_DISABLED, PackageManager.DONT_KILL_APP)
            }
        }
    }
}

@Composable
fun AppIconCard() {
    val ctx = LocalContext.current
    var cur by remember { mutableStateOf(AppIcon.current(ctx)) }
    FlatCard {
        Text("Ikon app", style = MaterialTheme.typography.titleMedium)
        Text(
            "Ikon di layar utama bisa hilang sebentar setelah diganti. Kalau begitu, tambahkan lagi dari laci aplikasi.",
            style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2,
        )
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AppIcon.Choice.entries.forEach { c ->
                val sel = cur == c
                Column(
                    Modifier.weight(1f).clip(RoundedCornerShape(20.dp)).background(Tok.Card)
                        .then(if (sel) Modifier.border(2.dp, Tok.Ink, RoundedCornerShape(20.dp)) else Modifier)
                        .clickable {
                            if (!sel) {
                                AppIcon.set(ctx, c)
                                cur = c
                            }
                        }
                        .padding(vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(Modifier.size(52.dp).clip(CircleShape).background(colorResource(c.bg))) {
                        Image(painterResource(c.fg), contentDescription = null, modifier = Modifier.fillMaxSize())
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(c.label, style = MaterialTheme.typography.labelLarge, color = if (sel) Tok.Ink else Tok.Ink3)
                }
            }
        }
    }
}

// =====================================================================
// Rutinitas: kuliah berlangsung, saran jam tidur, checklist berangkat
// =====================================================================

@Composable
private fun ToggleRow(title: String, desc: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(desc, style = MaterialTheme.typography.bodySmall, color = Tok.Ink2)
        }
        Spacer(Modifier.width(10.dp))
        Switch(
            checked = checked, onCheckedChange = onChange,
            colors = SwitchDefaults.colors(checkedThumbColor = Tok.OnInk, checkedTrackColor = Tok.Ink),
        )
    }
}

@Composable
private fun StepRow(label: String, value: String, onMinus: () -> Unit, onPlus: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Box(
            Modifier.size(34.dp).clip(CircleShape).background(Tok.Card).clickable(onClick = onMinus),
            contentAlignment = Alignment.Center,
        ) { Icon(Icons.Rounded.Remove, contentDescription = "Kurangi $label", tint = Tok.Ink, modifier = Modifier.size(18.dp)) }
        Text(
            value, style = MaterialTheme.typography.titleSmall,
            modifier = Modifier.widthIn(min = 76.dp).padding(horizontal = 6.dp),
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
        Box(
            Modifier.size(34.dp).clip(CircleShape).background(Tok.Card).clickable(onClick = onPlus),
            contentAlignment = Alignment.Center,
        ) { Icon(Icons.Rounded.Add, contentDescription = "Tambah $label", tint = Tok.Ink, modifier = Modifier.size(18.dp)) }
    }
}

private fun durText(min: Int): String = when {
    min < 60 -> "$min mnt"
    min % 60 == 0 -> "${min / 60} jam"
    else -> "${min / 60} j ${min % 60} m"
}

@Composable
fun RoutineCard(vm: AppViewModel) {
    val ctx = LocalContext.current
    var p by remember { mutableStateOf(Routine.load(ctx)) }
    fun update(n: Routine.Prefs) {
        p = n
        Routine.save(ctx, n)
        vm.refreshAlarms()
    }
    FlatCard {
        Text("Rutinitas harian", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(12.dp))
        ToggleRow(
            "Kuliah berlangsung", "Notifikasi hitung mundur sampai kuliah selesai, dengan tombol Presensi & Catatan.",
            p.live,
        ) { update(p.copy(live = it)) }
        Spacer(Modifier.height(12.dp))
        ToggleRow(
            "Checklist sebelum berangkat", "15 menit sebelum berangkat: barang yang perlu dibawa (atur di info dosen tiap matkul).",
            p.checklist,
        ) { update(p.copy(checklist = it)) }
        Spacer(Modifier.height(12.dp))
        ToggleRow(
            "Saran jam tidur", "Malam sebelum kuliah pagi, Sinau menyarankan jam tidur dan bisa memasang alarm bangun.",
            p.bedtime,
        ) { update(p.copy(bedtime = it)) }
        Spacer(Modifier.height(14.dp))
        StepRow("Perjalanan", durText(p.travelMin),
            { update(p.copy(travelMin = (p.travelMin - 5).coerceAtLeast(0))) },
            { update(p.copy(travelMin = (p.travelMin + 5).coerceAtMost(240))) })
        Spacer(Modifier.height(8.dp))
        StepRow("Siap-siap", durText(p.prepMin),
            { update(p.copy(prepMin = (p.prepMin - 5).coerceAtLeast(0))) },
            { update(p.copy(prepMin = (p.prepMin + 5).coerceAtMost(180))) })
        Spacer(Modifier.height(8.dp))
        StepRow("Lama tidur", durText(p.sleepMin),
            { update(p.copy(sleepMin = (p.sleepMin - 30).coerceAtLeast(240))) },
            { update(p.copy(sleepMin = (p.sleepMin + 30).coerceAtMost(600))) })
        Spacer(Modifier.height(10.dp))
        val wake = LocalTime.of(7, 0).minusMinutes((p.travelMin + p.prepMin).toLong())
        val bed = wake.minusMinutes(p.sleepMin.toLong())
        Text(
            "Contoh: kuliah 07.00 → berangkat ${LocalTime.of(7, 0).minusMinutes(p.travelMin.toLong()).format(hm)}, " +
                "bangun ${wake.format(hm)}, tidur ${bed.format(hm)}.",
            style = MaterialTheme.typography.labelMedium, color = Tok.Ink3,
        )
    }
}

@Composable
fun HolidayCard(vm: AppViewModel) {
    val ctx = LocalContext.current
    var on by remember { mutableStateOf(Holidays.enabled) }
    var cuti by remember { mutableStateOf(Holidays.includeCuti) }
    fun apply(o: Boolean, c: Boolean) {
        on = o
        cuti = c
        Holidays.set(ctx, o, c)
        vm.refreshAlarms()
    }
    FlatCard {
        ToggleRow(
            "Libur nasional otomatis", "Pada tanggal merah, jadwal kuliah tetap ditiadakan (alarm & pengingat ikut libur). Kuliah pengganti tetap muncul.",
            on,
        ) { apply(it, cuti) }
        if (on) {
            Spacer(Modifier.height(12.dp))
            ToggleRow("Cuti bersama juga libur", "Kampus tidak selalu ikut cuti bersama, jadi defaultnya mati.", cuti) { apply(on, it) }
        }
        val next = remember { Holidays.upcoming(LocalDate.now(WIB)) }
        if (next.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            Text("Berikutnya", style = MaterialTheme.typography.labelLarge, color = Tok.Ink3)
            next.forEach { (date, name) ->
                Text("${dayName(date, short = true)}, ${dateLabel(date)} · $name", style = MaterialTheme.typography.bodySmall, color = Tok.Ink2)
            }
        }
    }
}

// =====================================================================
// Cadangan otomatis mingguan
// =====================================================================

@Composable
fun AutoBackupCard() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var tick by remember { mutableStateOf(0) }
    var busy by remember { mutableStateOf(false) }
    var msg by remember { mutableStateOf<String?>(null) }
    val folder = remember(tick) { AutoBackup.folder(ctx) }
    val last = remember(tick) { AutoBackup.last(ctx) }
    val err = remember(tick) { AutoBackup.lastError(ctx) }
    fun backupNow() {
        if (busy) return
        busy = true
        scope.launch {
            msg = AutoBackup.runNow(ctx).fold({ "Tersimpan: $it" }, { "Gagal: ${it.message}" })
            busy = false
            tick += 1
        }
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            AutoBackup.setFolder(ctx, uri)
            tick += 1
            backupNow()
        }
    }
    FlatCard {
        Text("Cadangan otomatis mingguan", style = MaterialTheme.typography.titleMedium)
        if (folder == null) {
            Text(
                "Pilih folder sekali, lalu Sinau menyimpan cadangan tiap minggu (4 terbaru disimpan). Pilih folder Google Drive di pemilih file supaya aman di cloud.",
                style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2,
            )
            Spacer(Modifier.height(12.dp))
            PillButton("Pilih folder", onClick = { picker.launch(null) })
        } else {
            val name = runCatching { DocumentsContract.getTreeDocumentId(folder) }.getOrNull()
                ?.substringAfter(':')?.takeIf { it.isNotBlank() && it.length < 60 && !it.contains('=') }
                ?: "folder pilihanmu"
            Text("Aktif · disimpan ke $name", style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2)
            Text(
                if (last == 0L) "Belum ada cadangan." else "Terakhir: ${agoText(last, ZonedDateTime.now(WIB))}",
                style = MaterialTheme.typography.bodySmall, color = Tok.Ink3,
            )
            if (err != null && msg == null) Text("Gagal terakhir: $err", style = MaterialTheme.typography.bodySmall, color = Tok.PinkInk)
            msg?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = Tok.Ink2) }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PillButton(if (busy) "Menyimpan…" else "Cadangkan sekarang", onClick = { backupNow() })
                PillButton("Matikan", container = Tok.Card, content = Tok.Ink, onClick = {
                    AutoBackup.turnOff(ctx)
                    msg = null
                    tick += 1
                })
            }
        }
    }
}

// =====================================================================
// Tur perkenalan
// =====================================================================

@Composable
fun TourCard() {
    FlatCard(onClick = { Tour.replay() }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Tur perkenalan", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Putar lagi tur singkat bersama Blek dan cek izin penting (notifikasi, alarm, baterai).",
                    style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2,
                )
            }
            Spacer(Modifier.width(8.dp))
            Blek(Pose.Senang, 64.dp, tappable = false)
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
                "Sinau v1.1 · bukan aplikasi resmi PENS", style = MaterialTheme.typography.labelMedium,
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
        // Libur nasional hari ini.
        id.sinau.data.Holidays.name(now.toLocalDate())?.let { h ->
            item {
                FlatCard(color = Tok.GreenSoft) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Hari ini $h", style = MaterialTheme.typography.titleMedium)
                            Text(
                                if (id.sinau.data.Holidays.off(now.toLocalDate()) != null) "Kuliah, alarm, dan mode senyap hari ini dilewati."
                                else "Cuti bersama: jadwal kuliah tetap ditampilkan.",
                                style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2,
                            )
                        }
                        Blek(Pose.Tidur, 72.dp)
                    }
                }
            }
        }
        item { BringCard(remember(d, now.toLocalDate()) { id.sinau.system.Routine.bring(d, now.toLocalDate()) }) }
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

### `app/src/main/java/id/sinau/ui/Tour.kt`
```kotlin
package id.sinau.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.os.SystemClock
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import id.sinau.system.Alarms

/** Tur perkenalan bersama Blek: muncul sekali setelah login, bisa diputar lagi dari Pengaturan. */
object Tour {
    var visible by mutableStateOf(false)

    private fun prefs(ctx: Context) = ctx.getSharedPreferences("sinau_ui", Context.MODE_PRIVATE)

    fun checkFirst(ctx: Context) {
        if (!prefs(ctx).getBoolean("tour_done", false)) visible = true
    }

    fun replay() {
        visible = true
    }

    fun finish(ctx: Context) {
        prefs(ctx).edit().putBoolean("tour_done", true).apply()
        visible = false
    }
}

private class TourPage(val pose: Pose, val color: Color, val title: String, val body: String)

@Composable
fun TourDialog(onDone: () -> Unit) {
    val pages = listOf(
        TourPage(
            Pose.Senang, Tok.Pink, "Halo, aku Blek!",
            "Sinau merangkum ETHOL: jadwal, tugas, materi, dan presensi dalam satu tempat. Ketuk aku kapan saja untuk info singkat.",
        ),
        TourPage(
            Pose.Normal, Tok.Blue, "Beranda & to-do",
            "Kuliah berikutnya, tenggat tugas, dan to-do hari ini ada di Beranda. Pasang widget To-do supaya bisa dicentang dari layar utama.",
        ),
        TourPage(
            Pose.Mikir, Tok.Green, "Tanya AI",
            "Tanya isi materi, minta ringkasan, atau bagikan pengumuman grup WA ke Sinau. AI hanya mengusulkan; perubahan baru terjadi setelah kamu setujui.",
        ),
        TourPage(
            Pose.Alarm, Tok.Pink, "Presensi & alarm",
            "Sinau mengingatkan presensi, kuliah yang sedang berlangsung, dan tenggat. Tombol presensi tetap kamu yang tekan.",
        ),
    )
    val last = pages.size // halaman terakhir: izin
    var i by rememberSaveable { mutableStateOf(0) }

    Dialog(
        onDismissRequest = { if (i > 0) i -= 1 },
        properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = false),
    ) {
        Column(Modifier.fillMaxSize().background(Tok.Paper).padding(horizontal = 24.dp, vertical = 20.dp)) {
            Row(Modifier.fillMaxWidth().height(40.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("${i + 1}/${last + 1}", style = MaterialTheme.typography.labelLarge, color = Tok.Ink3)
                Spacer(Modifier.weight(1f))
                if (i < last) {
                    Text(
                        "Lewati", style = MaterialTheme.typography.labelLarge, color = Tok.Ink2,
                        modifier = Modifier.clip(RoundedCornerShape(12.dp)).clickable { i = last }.padding(8.dp),
                    )
                }
            }
            key(i) {
                // Blek hanya bergerak sekali saat halaman berganti.
                CompositionLocalProvider(LocalScreenStart provides remember { SystemClock.uptimeMillis() }) {
                    Column(
                        Modifier.weight(1f).fillMaxWidth(),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        if (i < last) {
                            val p = pages[i]
                            Box(Modifier.size(200.dp).clip(CircleShape).background(p.color), contentAlignment = Alignment.Center) {
                                Blek(p.pose, 150.dp, on = p.color)
                            }
                            Spacer(Modifier.height(28.dp))
                            Text(p.title, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
                            Spacer(Modifier.height(10.dp))
                            Text(
                                p.body, style = MaterialTheme.typography.bodyLarge, color = Tok.Ink2,
                                textAlign = TextAlign.Center,
                            )
                        } else {
                            PermissionChecklist()
                        }
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalArrangement = Arrangement.Center) {
                repeat(last + 1) { k ->
                    Box(
                        Modifier.padding(horizontal = 4.dp).size(if (k == i) 22.dp else 8.dp, 8.dp)
                            .clip(CircleShape).background(if (k == i) Tok.Ink else Tok.Line),
                    )
                }
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                if (i > 0) PillButton("Kembali", onClick = { i -= 1 }, container = Tok.Card, content = Tok.Ink)
                Spacer(Modifier.weight(1f))
                PillButton(if (i == last) "Mulai" else "Lanjut", large = true, onClick = { if (i == last) onDone() else i += 1 })
            }
        }
    }
}

private class Perm(val title: String, val desc: String, val ok: Boolean, val ask: () -> Unit)

private fun notifOk(ctx: Context) = Build.VERSION.SDK_INT < 33 ||
    ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

private fun batteryOk(ctx: Context) =
    ctx.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(ctx.packageName)

@Composable
private fun PermissionChecklist() {
    val ctx = LocalContext.current
    var tick by remember { mutableStateOf(0) }
    val notif = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { tick += 1 }
    LifecycleResumeEffect(Unit) {
        tick += 1
        onPauseOrDispose { }
    }
    fun open(intent: Intent) {
        runCatching { ctx.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }
    val items = remember(tick) {
        listOf(
            Perm("Notifikasi", "Pengingat presensi, tenggat, dan kuliah berlangsung.", notifOk(ctx)) {
                if (Build.VERSION.SDK_INT >= 33) notif.launch(Manifest.permission.POST_NOTIFICATIONS)
            },
            Perm("Alarm tepat waktu", "Supaya alarm berbunyi pas walau HP tidur.", Alarms.canExact(ctx)) {
                open(Alarms.exactSettingsIntent(ctx))
            },
            Perm("Alarm layar penuh", "Alarm muncul di layar kunci seperti jam alarm.", Alarms.canFullScreen(ctx)) {
                open(Alarms.fullScreenSettingsIntent(ctx))
            },
            Perm("Baterai tanpa batasan", "ColorOS sering menghentikan app di latar.", batteryOk(ctx)) {
                open(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${ctx.packageName}")))
            },
        )
    }
    val allOk = items.all { it.ok }
    Blek(if (allOk) Pose.Hadir else Pose.Normal, 110.dp)
    Spacer(Modifier.height(16.dp))
    Text("Satu langkah lagi", style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
    Spacer(Modifier.height(6.dp))
    Text(
        if (allOk) "Semua izin sudah siap." else "Izinkan ini supaya pengingat tidak terlewat. Bisa juga nanti.",
        style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2, textAlign = TextAlign.Center,
    )
    Spacer(Modifier.height(16.dp))
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items.forEach { p ->
            FlatCard(padding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(p.title, style = MaterialTheme.typography.titleSmall)
                        Text(p.desc, style = MaterialTheme.typography.bodySmall, color = Tok.Ink2)
                    }
                    Spacer(Modifier.width(10.dp))
                    if (p.ok) {
                        Box(Modifier.size(34.dp).clip(CircleShape).background(Tok.Green), contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.Check, contentDescription = "Sudah diizinkan", tint = Tok.Ink, modifier = Modifier.size(20.dp))
                        }
                    } else {
                        PillButton("Izinkan", onClick = p.ask)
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
import id.sinau.ui.SharedIn
import androidx.core.content.IntentCompat
import android.net.Uri
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import id.sinau.system.Launch
import id.sinau.ui.BlekStyle
import id.sinau.ui.CourseStyle
import id.sinau.ui.DeepLinks
import id.sinau.ui.SinauRoot
import id.sinau.ui.SinauTheme
import id.sinau.ui.Tok

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Tok.load(this)
        // Ikon bilah sistem diatur ulang oleh SinauTheme setiap kali tema berganti.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { Tok.dark },
            navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { Tok.dark },
        )
        handle(intent)
        BlekStyle.load(this)
        CourseStyle.load(this)
        setContent { SinauTheme { SinauRoot() } }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handle(intent)
    }

    /** Widget, tile, dan notifikasi membuka layar tertentu lewat extra "sinau_open". */
    private fun handle(i: Intent?) {
        if (i == null) return
        // Dibagikan dari app lain (mis. WA): teks dan/atau gambar → chat AI.
        if (i.action == Intent.ACTION_SEND || i.action == Intent.ACTION_SEND_MULTIPLE) {
            val text = i.getStringExtra(Intent.EXTRA_TEXT) ?: i.getStringExtra(Intent.EXTRA_SUBJECT)
            val uris = if (i.action == Intent.ACTION_SEND) {
                listOfNotNull(IntentCompat.getParcelableExtra(i, Intent.EXTRA_STREAM, Uri::class.java))
            } else {
                IntentCompat.getParcelableArrayListExtra(i, Intent.EXTRA_STREAM, Uri::class.java).orEmpty()
            }
            val images = if (i.type?.startsWith("image/") == true || i.type == "*/*") uris else emptyList()
            SharedIn.payload.value = SharedIn.Payload(text, images)
            DeepLinks.target.value = "share"
            i.action = Intent.ACTION_MAIN
            return
        }
        val target = i.getStringExtra(Launch.EXTRA) ?: return
        DeepLinks.target.value = target
        i.removeExtra(Launch.EXTRA)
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

### `app/src/main/res/drawable/ic_launcher_fg_terang.xml`
```xml
<?xml version="1.0" encoding="utf-8"?>
<!-- Ikon app: Blek terang (ikon hitam) -->
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="108dp" android:height="108dp"
    android:viewportWidth="108" android:viewportHeight="108">
    <group android:scaleX="0.3" android:scaleY="0.3" android:translateX="9" android:translateY="9">
        <path android:pathData="M226,150 C224.7,153.3 223.5,156.4 222.4,159.5 C221.3,162.6 220.3,165.6 219.4,168.6 C218.5,171.6 217.8,174.6 217.1,177.8 C216.3,180.9 215.8,184.2 215,187.5 C214.2,190.8 213.5,194.4 212.2,197.7 C210.9,201 209.4,204.5 207.2,207.2 C205,209.9 202.2,212.4 199.2,214.2 C196.2,216 192.6,217 189.2,217.9 C185.8,218.8 182.2,219 178.8,219.5 C175.4,220 172.2,220.3 169,220.9 C165.8,221.5 162.8,222.2 159.6,223.1 C156.5,224 153.3,225.2 150,226.3 C146.7,227.4 143.1,228.8 139.5,229.6 C135.9,230.3 132,231.1 128.3,230.9 C124.6,230.8 120.8,230 117.4,228.6 C114.1,227.2 111,224.8 108.2,222.3 C105.5,219.9 103.3,216.7 101,213.8 C98.8,210.9 97,207.9 94.9,205.1 C92.7,202.4 90.6,199.9 88.2,197.4 C85.9,194.9 83.2,192.6 80.6,190.1 C78.1,187.5 75.2,184.9 72.9,181.9 C70.6,179 68.4,175.7 67,172.2 C65.7,168.8 64.9,164.9 64.8,161.2 C64.7,157.5 65.5,153.6 66.5,150 C67.6,146.4 69.4,142.9 71.2,139.6 C72.9,136.4 75,133.3 76.8,130.4 C78.6,127.4 80.5,124.7 82.2,121.9 C83.8,119.1 85.3,116.4 86.6,113.4 C87.8,110.4 88.8,107.3 89.9,103.9 C90.9,100.4 91.5,96.6 92.7,92.7 C93.8,88.8 94.9,84.3 96.8,80.6 C98.7,76.9 101,73 104,70.4 C107.1,67.8 111,66 114.9,65.2 C118.8,64.5 123.4,65.1 127.5,65.9 C131.6,66.8 135.7,68.7 139.5,70.2 C143.2,71.7 146.7,73.5 150,74.8 C153.3,76.2 156.3,77.4 159.4,78.4 C162.5,79.3 165.4,80.1 168.6,80.6 C171.8,81 174.9,81.2 178.5,81.3 C182,81.3 185.9,80.8 190,80.7 C194.1,80.6 198.8,80.2 203,80.9 C207.2,81.6 211.6,82.9 215.1,84.9 C218.7,86.9 221.7,89.9 224.2,93 C226.7,96.2 228.6,100 230.1,103.8 C231.6,107.5 232.6,111.6 233,115.6 C233.5,119.6 233.3,123.8 232.8,127.8 C232.2,131.8 231,135.8 229.9,139.5 C228.8,143.2 227.3,146.7 226,150 Z" android:fillColor="#E8E3DA" />
        <path android:pathData="M117,140 a7,7 0 1,0 14,0 a7,7 0 1,0 -14,0 Z" android:fillColor="#121212" />
        <path android:pathData="M143,140 a7,7 0 1,0 14,0 a7,7 0 1,0 -14,0 Z" android:fillColor="#121212" />
        <path android:pathData="M128,162 Q137,172 146,162" android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="6" android:strokeLineCap="round" android:strokeLineJoin="round" />
    </group>
</vector>
```

### `app/src/main/res/drawable/widget_check_off.xml`
```xml
<?xml version="1.0" encoding="utf-8"?>
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="22dp" android:height="22dp" android:viewportWidth="24" android:viewportHeight="24">
    <path android:fillColor="#00000000" android:strokeColor="#121212" android:strokeWidth="2"
        android:pathData="M12,3a9,9 0,1 0,0.01 0z" />
</vector>
```

### `app/src/main/res/drawable/widget_check_on.xml`
```xml
<?xml version="1.0" encoding="utf-8"?>
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="22dp" android:height="22dp" android:viewportWidth="24" android:viewportHeight="24">
    <path android:fillColor="#121212" android:pathData="M12,2a10,10 0,1 0,0.01 0z" />
    <path android:fillColor="#00000000" android:strokeColor="#FFFFFF" android:strokeWidth="2.2" android:strokeLineCap="round"
        android:strokeLineJoin="round" android:pathData="M7.5,12.5l3,3l6,-6.5" />
</vector>
```

### `app/src/main/res/layout/widget_todo.xml`
```xml
<?xml version="1.0" encoding="utf-8"?>
<LinearLayout xmlns:android="http://schemas.android.com/apk/res/android"
    android:id="@+id/wt_root"
    android:layout_width="match_parent"
    android:layout_height="match_parent"
    android:background="@drawable/widget_bg"
    android:orientation="vertical"
    android:padding="12dp">

    <TextView
        android:id="@+id/wt_title"
        android:layout_width="match_parent"
        android:layout_height="wrap_content"
        android:fontFamily="sans-serif-medium"
        android:text="To-do"
        android:textColor="#121212"
        android:textSize="15sp" />

    <TextView
        android:id="@+id/wt_empty"
        android:layout_width="match_parent"
        android:layout_height="wrap_content"
        android:layout_marginTop="8dp"
        android:text="Semua beres ✓"
        android:textColor="#4A4640"
        android:textSize="13sp"
        android:visibility="gone" />

    <LinearLayout
        android:id="@+id/wt_row0"
        android:layout_width="match_parent"
        android:layout_height="wrap_content"
        android:layout_marginTop="6dp"
        android:background="@drawable/widget_block_green"
        android:gravity="center_vertical"
        android:orientation="horizontal"
        android:paddingStart="10dp"
        android:paddingTop="8dp"
        android:paddingEnd="10dp"
        android:paddingBottom="8dp"
        android:visibility="gone">

        <ImageView
            android:id="@+id/wt_chk0"
            android:layout_width="22dp"
            android:layout_height="22dp"
            android:contentDescription="Centang"
            android:src="@drawable/widget_check_off" />

        <TextView
            android:id="@+id/wt_txt0"
            android:layout_width="0dp"
            android:layout_height="wrap_content"
            android:layout_marginStart="10dp"
            android:layout_weight="1"
            android:ellipsize="end"
            android:maxLines="1"
            android:textColor="#121212"
            android:textSize="13sp" />
    </LinearLayout>

    <LinearLayout
        android:id="@+id/wt_row1"
        android:layout_width="match_parent"
        android:layout_height="wrap_content"
        android:layout_marginTop="6dp"
        android:background="@drawable/widget_block_green"
        android:gravity="center_vertical"
        android:orientation="horizontal"
        android:paddingStart="10dp"
        android:paddingTop="8dp"
        android:paddingEnd="10dp"
        android:paddingBottom="8dp"
        android:visibility="gone">

        <ImageView
            android:id="@+id/wt_chk1"
            android:layout_width="22dp"
            android:layout_height="22dp"
            android:contentDescription="Centang"
            android:src="@drawable/widget_check_off" />

        <TextView
            android:id="@+id/wt_txt1"
            android:layout_width="0dp"
            android:layout_height="wrap_content"
            android:layout_marginStart="10dp"
            android:layout_weight="1"
            android:ellipsize="end"
            android:maxLines="1"
            android:textColor="#121212"
            android:textSize="13sp" />
    </LinearLayout>

    <LinearLayout
        android:id="@+id/wt_row2"
        android:layout_width="match_parent"
        android:layout_height="wrap_content"
        android:layout_marginTop="6dp"
        android:background="@drawable/widget_block_green"
        android:gravity="center_vertical"
        android:orientation="horizontal"
        android:paddingStart="10dp"
        android:paddingTop="8dp"
        android:paddingEnd="10dp"
        android:paddingBottom="8dp"
        android:visibility="gone">

        <ImageView
            android:id="@+id/wt_chk2"
            android:layout_width="22dp"
            android:layout_height="22dp"
            android:contentDescription="Centang"
            android:src="@drawable/widget_check_off" />

        <TextView
            android:id="@+id/wt_txt2"
            android:layout_width="0dp"
            android:layout_height="wrap_content"
            android:layout_marginStart="10dp"
            android:layout_weight="1"
            android:ellipsize="end"
            android:maxLines="1"
            android:textColor="#121212"
            android:textSize="13sp" />
    </LinearLayout>

    <LinearLayout
        android:id="@+id/wt_row3"
        android:layout_width="match_parent"
        android:layout_height="wrap_content"
        android:layout_marginTop="6dp"
        android:background="@drawable/widget_block_green"
        android:gravity="center_vertical"
        android:orientation="horizontal"
        android:paddingStart="10dp"
        android:paddingTop="8dp"
        android:paddingEnd="10dp"
        android:paddingBottom="8dp"
        android:visibility="gone">

        <ImageView
            android:id="@+id/wt_chk3"
            android:layout_width="22dp"
            android:layout_height="22dp"
            android:contentDescription="Centang"
            android:src="@drawable/widget_check_off" />

        <TextView
            android:id="@+id/wt_txt3"
            android:layout_width="0dp"
            android:layout_height="wrap_content"
            android:layout_marginStart="10dp"
            android:layout_weight="1"
            android:ellipsize="end"
            android:maxLines="1"
            android:textColor="#121212"
            android:textSize="13sp" />
    </LinearLayout>

    <LinearLayout
        android:id="@+id/wt_row4"
        android:layout_width="match_parent"
        android:layout_height="wrap_content"
        android:layout_marginTop="6dp"
        android:background="@drawable/widget_block_green"
        android:gravity="center_vertical"
        android:orientation="horizontal"
        android:paddingStart="10dp"
        android:paddingTop="8dp"
        android:paddingEnd="10dp"
        android:paddingBottom="8dp"
        android:visibility="gone">

        <ImageView
            android:id="@+id/wt_chk4"
            android:layout_width="22dp"
            android:layout_height="22dp"
            android:contentDescription="Centang"
            android:src="@drawable/widget_check_off" />

        <TextView
            android:id="@+id/wt_txt4"
            android:layout_width="0dp"
            android:layout_height="wrap_content"
            android:layout_marginStart="10dp"
            android:layout_weight="1"
            android:ellipsize="end"
            android:maxLines="1"
            android:textColor="#121212"
            android:textSize="13sp" />
    </LinearLayout>

</LinearLayout>
```

### `app/src/main/res/mipmap-anydpi-v26/ic_launcher_biru.xml`
```xml
<?xml version="1.0" encoding="utf-8"?>
<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">
    <background android:drawable="@color/ic_bg_biru" />
    <foreground android:drawable="@drawable/ic_launcher_fg" />
    <monochrome android:drawable="@drawable/ic_launcher_mono" />
</adaptive-icon>
```

### `app/src/main/res/mipmap-anydpi-v26/ic_launcher_hijau.xml`
```xml
<?xml version="1.0" encoding="utf-8"?>
<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">
    <background android:drawable="@color/ic_bg_hijau" />
    <foreground android:drawable="@drawable/ic_launcher_fg" />
    <monochrome android:drawable="@drawable/ic_launcher_mono" />
</adaptive-icon>
```

### `app/src/main/res/mipmap-anydpi-v26/ic_launcher_hitam.xml`
```xml
<?xml version="1.0" encoding="utf-8"?>
<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">
    <background android:drawable="@color/ic_bg_hitam" />
    <foreground android:drawable="@drawable/ic_launcher_fg_terang" />
    <monochrome android:drawable="@drawable/ic_launcher_mono" />
</adaptive-icon>
```

### `app/src/main/res/values/colors.xml`
```xml
<resources>
    <!-- Latar ikon app: pink Sinau (sama dengan tombol AI) supaya Blek yang hitam menonjol. -->
    <color name="ic_bg">#FF9ECB</color>
    <color name="ic_bg_biru">#9CCFFF</color>
    <color name="ic_bg_hijau">#8EE3AC</color>
    <color name="ic_bg_hitam">#121212</color>
</resources>
```

### `app/src/main/res/xml/widget_todo_info.xml`
```xml
<?xml version="1.0" encoding="utf-8"?>
<appwidget-provider xmlns:android="http://schemas.android.com/apk/res/android"
    android:initialLayout="@layout/widget_todo"
    android:previewLayout="@layout/widget_todo"
    android:minWidth="180dp"
    android:minHeight="180dp"
    android:minResizeWidth="110dp"
    android:minResizeHeight="110dp"
    android:targetCellWidth="3"
    android:targetCellHeight="3"
    android:resizeMode="horizontal|vertical"
    android:updatePeriodMillis="1800000"
    android:widgetCategory="home_screen" />
```
