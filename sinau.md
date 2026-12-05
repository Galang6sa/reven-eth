Saya tidak bisa membuat file proyek di percakapan ini, jadi semua kode ada di bawah untuk kamu salin ke Android Studio.

Satu koreksi dulu soal endpoint. Ternyata `tugas-terakhir-mahasiswa` hanya mengembalikan **tugas terbaru per mata kuliah**. Di HAR-mu, Pancasila cuma muncul "W13" di endpoint itu, padahal `/tugas` berisi 4 tugas. Jadi sinkronisasi di kode ini memakai `/tugas` per MK, dengan maksimal 3 request paralel.

## Penyesuaian untuk OPPO A58 (Android 14, ColorOS 14, Helio G85)

- **Live Updates (Android 16) tidak tersedia di Android 14.** Untuk kuliah atau rekaman yang sedang berjalan, nanti cukup pakai notifikasi *ongoing* biasa.
- **ColorOS rajin menghentikan app yang jalan di latar.** App ini menampilkan kartu "Biar notifikasi tidak telat" di layar Hari ini. Kartu itu meminta izin notifikasi dan pengecualian optimasi baterai. Selain itu, kamu perlu mengaktifkan *mulai otomatis* secara manual di Setelan ColorOS. Walaupun semua sudah diizinkan, notifikasi tetap bisa telat 15 menit atau lebih, karena itu batas minimum WorkManager.
- **Helio G85 tidak kuat untuk Whisper on-device.** Mentranskrip kuliah 100 menit bisa makan berjam-jam dan bikin HP panas. Jadi fitur transkrip nanti pakai layanan speech-to-text cloud.
- **UI dibuat ringan.** Desainnya tanpa blur dan tanpa bayangan, hanya warna datar, jadi ringan untuk GPU G85.

## Token warna (dari referensi pilihanmu)

| Token | Nilai | Dipakai untuk |
|---|---|---|
| Paper | `#F5F1EA` | Latar krem, seperti referensi "Saved" |
| Card | `#FFFFFF` | Kartu |
| Ink | `#121212` | Kartu ringkasan gelap, nav pill, tombol utama |
| Accent | `#FFCF33` | Tombol tengah (＋) |
| Alert | `#FF3B30` | Titik merah untuk tanggal dan deadline mepet |
| 10 warna MK | vivid / soft / ink | Kuliah pakai vivid, kartu tugas pakai soft, teks pakai ink |

Tidak ada satu pun komponen yang memakai bayangan. Semua permukaan dibuat dari `background` + `clip` di level foundation, dan tidak ada `Card`, FAB, atau `elevation` bawaan Material.

## Isi build ini

Fase 0 ditambah layar Hari ini:
- Login SSO lewat WebView, cookie sesi disimpan terenkripsi.
- Sinkronisasi MK, jadwal, tugas, dan ujian ke database Room.
- Layar Hari ini: ringkasan, kuliah berikutnya, tumpukan tugas, dan ujian.
- Notifikasi ETHOL di background.
- Nav pill mengambang.

Tab Agenda, Matkul, dan Brain masih berupa placeholder.

## Cara pasang

1. **Buat proyek.** Di Android Studio pilih New Project → Empty Activity. Isi nama `Sinau`, package `id.sinau`, dan Min SDK 26.
2. **Samakan versi Gradle.** Di `gradle/wrapper/gradle-wrapper.properties`, set:
   `distributionUrl=https\://services.gradle.org/distributions/gradle-8.11.1-bin.zip`
   Versi plugin di bawah adalah kombinasi yang sudah teruji. Kalau Android Studio menyarankan upgrade, jalankan setelah app berhasil jalan.
3. **Pasang font.** Unduh Plus Jakarta Sans dari Google Fonts. Salin file Regular dan Bold ke `app/src/main/res/font/` dengan nama `plus_jakarta_sans_regular.ttf` dan `plus_jakarta_sans_bold.ttf`.
4. **Salin kode.** Ganti atau buat file-file di bawah. Hapus `MainActivity.kt` dan folder `ui/theme` bawaan template.
5. **Aktifkan USB debugging di A58.** Buka Setelan → Tentang perangkat → Versi, lalu ketuk *Nomor build* 7 kali. Setelah itu buka Setelan tambahan → Opsi pengembang → aktifkan Debugging USB. Run dari Android Studio.

### `build.gradle.kts` (root)
```kotlin
plugins {
    id("com.android.application") version "8.7.3" apply false
    id("org.jetbrains.kotlin.android") version "2.1.0" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.1.0" apply false
    id("org.jetbrains.kotlin.plugin.serialization") version "2.1.0" apply false
    id("com.google.devtools.ksp") version "2.1.0-1.0.29" apply false
}
```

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
    namespace = "id.sinau"
    compileSdk = 35
    defaultConfig {
        applicationId = "id.sinau"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "0.1"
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
}
```

### `app/src/main/AndroidManifest.xml`
```xml
<?xml version="1.0" encoding="utf-8"?>
<manifest xmlns:android="http://schemas.android.com/apk/res/android">
    <uses-permission android:name="android.permission.INTERNET" />
    <uses-permission android:name="android.permission.POST_NOTIFICATIONS" />
    <uses-permission android:name="android.permission.REQUEST_IGNORE_BATTERY_OPTIMIZATIONS" />

    <application
        android:name=".SinauApp"
        android:label="Sinau"
        android:icon="@mipmap/ic_launcher"
        android:allowBackup="false"
        android:theme="@style/Theme.Sinau">
        <activity
            android:name=".MainActivity"
            android:exported="true"
            android:windowSoftInputMode="adjustResize">
            <intent-filter>
                <action android:name="android.intent.action.MAIN" />
                <category android:name="android.intent.category.LAUNCHER" />
            </intent-filter>
        </activity>
    </application>
</manifest>
```

### `app/src/main/res/values/themes.xml`
```xml
<resources>
    <style name="Theme.Sinau" parent="android:Theme.Material.Light.NoActionBar">
        <item name="android:windowBackground">#F5F1EA</item>
    </style>
</resources>
```

### `java/id/sinau/SinauApp.kt`
```kotlin
package id.sinau

import android.app.Application
import android.content.Context
import id.sinau.data.CookieStore
import id.sinau.data.EtholApi
import id.sinau.data.Repository
import id.sinau.data.SinauDb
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
        NotifWorker.schedule(this)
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

### `java/id/sinau/MainActivity.kt`
```kotlin
package id.sinau

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import id.sinau.ui.SinauRoot
import id.sinau.ui.SinauTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
        )
        setContent { SinauTheme { SinauRoot() } }
    }
}
```

### `java/id/sinau/data/CookieStore.kt`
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

    @Synchronized
    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
        cookies.forEach { jar[it.id()] = it }
        persist()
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

### `java/id/sinau/data/EtholApi.kt`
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
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.intOrNull
import okhttp3.Cache
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.File
import java.util.concurrent.TimeUnit

class AuthExpired : Exception("Sesi ETHOL habis")
class HttpError(val code: Int) : Exception("HTTP $code")

// ---- DTO (semua field punya default supaya tahan perubahan kecil di API) ----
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
    @SerialName("submission_time") val submissionTime: String? = null,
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
    val isOpen: Boolean get() = open?.booleanOrNull ?: (open?.intOrNull == 1)
}
@Serializable data class JumlahDto(val jumlah: Int = 0)
@Serializable data class NotifDto(
    val idNotifikasi: String,
    val keterangan: String = "",
    val urlWeb: String? = null,
    val kodeNotifikasi: String = "",
    val dataTerkait: String? = null,
    val createdAt: String = "",
)

class EtholApi(context: Context, cookies: CookieStore) {
    private val base = "https://ethol.pens.ac.id/api"

    @OptIn(ExperimentalSerializationApi::class)
    val json = Json { ignoreUnknownKeys = true; coerceInputValues = true; isLenient = true; explicitNulls = false }

    private val bare = OkHttpClient.Builder()
        .cookieJar(cookies)
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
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

    // Cache HTTP: OkHttp otomatis kirim If-None-Match (ETag); server balas 304 kalau data sama.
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

    /** Kalau 401/403: refresh token sekali, lalu ulangi. */
    private fun call(req: Request): String {
        for (attempt in 0..1) {
            client.newCall(req).execute().use { r ->
                when {
                    r.code == 401 || r.code == 403 -> if (attempt == 1 || !refresh()) throw AuthExpired()
                    !r.isSuccessful -> throw HttpError(r.code)
                    else -> return r.body?.string().orEmpty()
                }
            }
        }
        throw AuthExpired()
    }

    private suspend inline fun <reified T> get(path: String, vararg q: Pair<String, Any?>): T =
        withContext(Dispatchers.IO) {
            val url = "$base$path".toHttpUrl().newBuilder().apply {
                q.forEach { (k, v) -> if (v != null) addQueryParameter(k, v.toString()) }
            }.build()
            json.decodeFromString<T>(call(Request.Builder().url(url).build()))
        }

    private suspend inline fun <reified B, reified T> post(path: String, body: B): T =
        withContext(Dispatchers.IO) {
            val rb = json.encodeToString(body).toRequestBody("application/json".toMediaType())
            json.decodeFromString<T>(call(Request.Builder().url("$base$path").post(rb).build()))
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
    suspend fun aktifKuliah(kuliah: Int, schema: Int): List<SesiDto> =
        get("/presensi/aktif-kuliah", "kuliah" to kuliah, "jenis_schema" to schema)
    suspend fun belumBaca(): JumlahDto = get("/notifikasi/mahasiswa-belum-baca")
    suspend fun notifikasi(): List<NotifDto> = get("/notifikasi/mahasiswa", "filterNotif" to "SEMUA")
}
```

### `java/id/sinau/data/Db.kt`
```kotlin
package id.sinau.data

import android.content.Context
import androidx.room.*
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
)
@Entity data class Exam(
    @PrimaryKey val id: Int, val courseId: Int, val jenis: Int,
    val start: Long?, val end: Long?, val room: String?, val url: String?,
)
@Entity data class Notif(
    @PrimaryKey val id: String, val code: String, val text: String,
    val urlWeb: String?, val related: String?, val createdAt: Long,
)

@Dao
abstract class SinauDao {
    @Upsert abstract suspend fun upsertCourses(x: List<Course>)
    @Query("DELETE FROM Course WHERE id NOT IN (:keep)") abstract suspend fun pruneCourses(keep: List<Int>)
    @Query("SELECT * FROM Course ORDER BY nama") abstract fun courses(): Flow<List<Course>>

    @Query("DELETE FROM Slot") abstract suspend fun clearSlots()
    @Insert(onConflict = OnConflictStrategy.REPLACE) abstract suspend fun insertSlots(x: List<Slot>)
    @Transaction open suspend fun replaceSlots(x: List<Slot>) { clearSlots(); insertSlots(x) }
    @Query("SELECT * FROM Slot") abstract fun slots(): Flow<List<Slot>>

    @Upsert abstract suspend fun upsertTasks(x: List<Task>)
    @Query("DELETE FROM Task WHERE courseId = :courseId AND id NOT IN (:keep)")
    abstract suspend fun pruneTasks(courseId: Int, keep: List<Int>)
    @Query("SELECT * FROM Task ORDER BY deadline") abstract fun tasks(): Flow<List<Task>>

    @Upsert abstract suspend fun upsertExams(x: List<Exam>)
    @Query("SELECT * FROM Exam ORDER BY start") abstract fun exams(): Flow<List<Exam>>

    @Insert(onConflict = OnConflictStrategy.IGNORE) abstract suspend fun insertNotifs(x: List<Notif>): List<Long>
    @Query("SELECT COUNT(*) FROM Notif") abstract suspend fun notifCount(): Int
}

@Database(entities = [Course::class, Slot::class, Task::class, Exam::class, Notif::class], version = 1, exportSchema = false)
abstract class SinauDb : RoomDatabase() {
    abstract fun dao(): SinauDao

    companion object {
        @Volatile private var instance: SinauDb? = null
        fun get(ctx: Context): SinauDb = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(ctx, SinauDb::class.java, "sinau.db")
                .fallbackToDestructiveMigration()
                .build().also { instance = it }
        }
    }
}
```

### `java/id/sinau/data/Repository.kt`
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
import java.time.Instant
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

class Repository(
    private val api: EtholApi,
    private val dao: SinauDao,
    private val prefs: SharedPreferences,
) {
    val courses = dao.courses()
    val slots = dao.slots()
    val tasks = dao.tasks()
    val exams = dao.exams()

    val userName: String get() = prefs.getString("nama", "").orEmpty()
    val lastSync: Long get() = prefs.getLong("lastSync", 0L)

    suspend fun syncAll() = coroutineScope {
        val user = api.validasiToken()
        val cfg = api.config()
        prefs.edit { putInt("nomor", user.nomor); putString("nama", user.nama) }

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
        val gate = Semaphore(3) // maksimal 3 request paralel, jangan bebani server kampus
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

    /** Untuk worker: cek jumlah belum dibaca dulu (respons kecil), ambil daftar lengkap hanya kalau berubah. */
    suspend fun checkNotifs(): List<Notif> {
        val count = api.belumBaca().jumlah
        if (count == prefs.getInt("unread", -1)) return emptyList()
        prefs.edit { putInt("unread", count) }
        val firstRun = dao.notifCount() == 0
        val items = api.notifikasi().map { it.toEntity() }
        val ids = dao.insertNotifs(items)
        if (firstRun) return emptyList() // sinkron pertama = baseline, jangan banjiri 140 notifikasi
        return items.filterIndexed { i, _ -> ids[i] != -1L }
    }
}

private val etholTime = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")

private fun String?.wib(): Long? = this?.let {
    runCatching { LocalDateTime.parse(it, etholTime).atZone(WIB).toInstant().toEpochMilli() }.getOrNull()
}

private fun KuliahDto.fullDosen(): String {
    val front = listOfNotNull(gelarDpn?.trim()?.takeIf { it.isNotEmpty() }, dosen?.trim()).joinToString(" ")
    val back = gelarBlk?.trim()?.takeIf { it.isNotEmpty() }
    return if (back != null) "$front, $back" else front
}

private fun TugasDto.toEntity(courseId: Int) = Task(
    id = id, courseId = courseId, title = title, description = description,
    deadline = deadline.wib(), submittedAt = submissionTime.wib(), grade = grade,
    fileUrls = file.mapNotNull { it.path }.joinToString("\n"),
)

private fun UjianDto.toEntity() = Exam(
    id = ujian.nomor, courseId = nomor, jenis = jenis,
    start = ujian.mulai.wib(), end = ujian.selesai.wib(), room = ruang.nama, url = server.url,
)

private fun NotifDto.toEntity() = Notif(
    id = idNotifikasi, code = kodeNotifikasi, text = keterangan, urlWeb = urlWeb, related = dataTerkait,
    createdAt = runCatching { Instant.parse(createdAt).toEpochMilli() }.getOrDefault(0L),
)
```

### `java/id/sinau/work/NotifWorker.kt`
```kotlin
package id.sinau.work

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.*
import id.sinau.WIB
import id.sinau.container
import id.sinau.data.AuthExpired
import id.sinau.data.Notif
import java.time.LocalTime
import java.util.concurrent.TimeUnit

class NotifWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        val c = applicationContext.container
        if (!c.cookies.hasSession()) return Result.success()
        if (LocalTime.now(WIB).hour < 6) return Result.success() // jeda malam, kasihan server
        return try {
            c.repo.checkNotifs().forEach { Notifs.show(applicationContext, it) }
            Result.success()
        } catch (e: AuthExpired) {
            Notifs.loginNeeded(applicationContext)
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
            WorkManager.getInstance(ctx)
                .enqueueUniquePeriodicWork("ethol-notif", ExistingPeriodicWorkPolicy.KEEP, req)
        }
    }
}

object Notifs {
    private const val PRESENSI = "presensi"
    private const val TUGAS = "tugas"
    private const val INFO = "info"
    private const val AKUN = "akun"

    fun createChannels(ctx: Context) {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        listOf(
            NotificationChannel(PRESENSI, "Presensi dibuka", NotificationManager.IMPORTANCE_HIGH),
            NotificationChannel(TUGAS, "Tugas & nilai", NotificationManager.IMPORTANCE_DEFAULT),
            NotificationChannel(INFO, "Info lain (materi, kuis)", NotificationManager.IMPORTANCE_LOW),
            NotificationChannel(AKUN, "Akun", NotificationManager.IMPORTANCE_DEFAULT),
        ).forEach(nm::createNotificationChannel)
    }

    // Jatah notifikasi: hanya presensi & tugas yang "bunyi", sisanya senyap.
    fun show(ctx: Context, n: Notif) {
        val (channel, title) = when (n.code) {
            "PRESENSI-KULIAH" -> PRESENSI to "Presensi dibuka"
            "TUGAS-BARU" -> TUGAS to "Tugas baru"
            "TUGAS-DINILAI" -> TUGAS to "Tugas dinilai"
            "MATERI-BARU" -> INFO to "Materi baru"
            "PENGINGAT-TUGAS" -> INFO to "Pengingat tugas"
            else -> INFO to "ETHOL"
        }
        val url = "https://ethol.pens.ac.id/mahasiswa" + (n.urlWeb ?: "/beranda")
        val tap = PendingIntent.getActivity(
            ctx, n.id.hashCode(), Intent(Intent.ACTION_VIEW, Uri.parse(url)), PendingIntent.FLAG_IMMUTABLE,
        )
        post(
            ctx, n.id.hashCode(),
            NotificationCompat.Builder(ctx, channel)
                .setSmallIcon(android.R.drawable.ic_popup_reminder)
                .setContentTitle(title)
                .setContentText(n.text)
                .setStyle(NotificationCompat.BigTextStyle().bigText(n.text))
                .setContentIntent(tap)
                .setAutoCancel(true),
        )
    }

    fun loginNeeded(ctx: Context) {
        val launch = ctx.packageManager.getLaunchIntentForPackage(ctx.packageName)
        val tap = launch?.let { PendingIntent.getActivity(ctx, 1, it, PendingIntent.FLAG_IMMUTABLE) }
        post(
            ctx, 1,
            NotificationCompat.Builder(ctx, AKUN)
                .setSmallIcon(android.R.drawable.ic_popup_reminder)
                .setContentTitle("Login ETHOL lagi")
                .setContentText("Sesi habis. Buka Sinau untuk masuk ulang.")
                .setContentIntent(tap)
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

### `java/id/sinau/ui/Theme.kt`
```kotlin
package id.sinau.ui

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.sinau.R

object Tok {
    val Paper = Color(0xFFF5F1EA)
    val Card = Color(0xFFFFFFFF)
    val CardMuted = Color(0xFFEDE8DF)
    val Ink = Color(0xFF121212)
    val Ink2 = Color(0xFF6B6760)
    val Ink3 = Color(0xFF8E8A84)
    val Line = Color(0xFFE2DCD2)
    val Accent = Color(0xFFFFCF33)
    val Alert = Color(0xFFFF3B30)
    val NavIdle = Color(0xFFB9B4AC)
}

/** Satu MK = satu warna di semua layar. vivid: blok besar, soft: kartu, ink: teks di atasnya. */
data class CourseColor(val vivid: Color, val soft: Color, val ink: Color)

val CoursePalette = listOf(
    CourseColor(Color(0xFFF45B4E), Color(0xFFFFDAD5), Color(0xFF5C1A14)), // coral
    CourseColor(Color(0xFFFFCF33), Color(0xFFFFF0BF), Color(0xFF4D3A00)), // kuning
    CourseColor(Color(0xFF3D7BF2), Color(0xFFD7E5FF), Color(0xFF0F2A66)), // biru
    CourseColor(Color(0xFF3FC271), Color(0xFFD3F4DF), Color(0xFF0E4A26)), // hijau
    CourseColor(Color(0xFFB98AF0), Color(0xFFECDFFD), Color(0xFF3A1F66)), // lilac
    CourseColor(Color(0xFFFF9B26), Color(0xFFFFE3C2), Color(0xFF5A2F00)), // jeruk
    CourseColor(Color(0xFFFF6FBF), Color(0xFFFFD8EE), Color(0xFF5E0F3D)), // pink
    CourseColor(Color(0xFF3CC8E6), Color(0xFFD0F3FB), Color(0xFF0B4552)), // aqua
    CourseColor(Color(0xFFA8D83A), Color(0xFFEEF8CF), Color(0xFF3A4A05)), // lime
    CourseColor(Color(0xFFD9B88F), Color(0xFFF3E7D6), Color(0xFF4A3520)), // pasir
)

fun courseColor(index: Int) = CoursePalette[index.mod(CoursePalette.size)]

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
    displayLarge = style(40, 44, true, -1.2),
    headlineSmall = style(22, 30, true, -0.3),
    titleLarge = style(20, 26, true, -0.2),
    titleMedium = style(16, 22, true),
    bodyLarge = style(16, 24, false),
    bodyMedium = style(14, 20, false),
    labelLarge = style(14, 18, true),
    labelMedium = style(12, 16, false),
)

@Composable
fun SinauTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = Tok.Ink, onPrimary = Color.White,
            secondary = Tok.Ink2, onSecondary = Color.White,
            background = Tok.Paper, onBackground = Tok.Ink,
            surface = Tok.Paper, onSurface = Tok.Ink,
            surfaceVariant = Tok.CardMuted, onSurfaceVariant = Tok.Ink2,
            surfaceTint = Color.Transparent, // matikan overlay "elevasi" Material 3
            outline = Tok.Line, outlineVariant = Tok.Line,
            error = Tok.Alert,
            surfaceContainerLowest = Tok.Card, surfaceContainerLow = Tok.Card, surfaceContainer = Tok.Card,
            surfaceContainerHigh = Tok.CardMuted, surfaceContainerHighest = Tok.CardMuted,
        ),
        typography = SinauType,
        shapes = Shapes(
            small = RoundedCornerShape(12.dp),
            medium = RoundedCornerShape(16.dp),
            large = RoundedCornerShape(24.dp),
        ),
        content = content,
    )
}
```

### `java/id/sinau/ui/Components.kt`
```kotlin
package id.sinau.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

// Aturan: TIDAK ADA bayangan. Pemisah hanya beda tone, garis 1 dp, atau blok warna.
private val CardShape = RoundedCornerShape(24.dp)

@Composable
fun FlatCard(
    modifier: Modifier = Modifier,
    color: Color = Tok.Card,
    outlined: Boolean = false,
    onClick: (() -> Unit)? = null,
    padding: PaddingValues = PaddingValues(18.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    var m = modifier.fillMaxWidth().clip(CardShape).background(color)
    if (outlined) m = m.border(1.dp, Tok.Line, CardShape)
    if (onClick != null) m = m.clickable(onClick = onClick)
    Column(m.padding(padding), content = content)
}

@Composable
fun PillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    dark: Boolean = true,
) {
    val fg = if (dark) Color.White else Tok.Ink
    Row(
        modifier.clip(CircleShape).background(if (dark) Tok.Ink else Tok.CardMuted)
            .clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (icon != null) Icon(icon, null, tint = fg, modifier = Modifier.size(18.dp))
        Text(text, style = MaterialTheme.typography.labelLarge, color = fg)
    }
}

@Composable
fun Tag(text: String, bg: Color, fg: Color, modifier: Modifier = Modifier) {
    Text(
        text, style = MaterialTheme.typography.labelMedium, color = fg,
        maxLines = 1, overflow = TextOverflow.Ellipsis,
        modifier = modifier.clip(CircleShape).background(bg).padding(horizontal = 10.dp, vertical = 4.dp),
    )
}

@Composable
fun SectionTitle(text: String, trailing: String? = null) {
    Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
        if (trailing != null) Tag(trailing, Tok.Ink, Color.White)
    }
}

enum class Tab(val label: String, val icon: ImageVector) {
    Today("Hari ini", Icons.Outlined.WbSunny),
    Agenda("Agenda", Icons.Outlined.CalendarMonth),
    Matkul("Matkul", Icons.Outlined.School),
    Brain("Brain", Icons.Outlined.Lightbulb),
}

/** Nav pill gelap mengambang. Terlihat "melayang" karena kontras warna, bukan bayangan. */
@Composable
fun FloatingNav(current: Tab, onSelect: (Tab) -> Unit, onCapture: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier.clip(CircleShape).background(Tok.Ink).padding(6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Tab.entries.forEachIndexed { i, tab ->
            if (i == 2) {
                Box(
                    Modifier.size(52.dp).clip(CircleShape).background(Tok.Accent).clickable(onClick = onCapture),
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Rounded.Add, "Tangkap cepat", tint = Tok.Ink, modifier = Modifier.size(26.dp)) }
            }
            val sel = tab == current
            Box(
                Modifier.size(52.dp).clip(CircleShape)
                    .background(if (sel) Color.White else Color.Transparent)
                    .clickable { onSelect(tab) },
                contentAlignment = Alignment.Center,
            ) { Icon(tab.icon, tab.label, tint = if (sel) Tok.Ink else Tok.NavIdle) }
        }
    }
}

fun openUrl(ctx: Context, url: String) {
    runCatching {
        ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
```

### `java/id/sinau/ui/LoginScreen.kt`
```kotlin
package id.sinau.ui

import android.webkit.CookieManager
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import id.sinau.container
import kotlinx.coroutines.launch

private const val START = "https://ethol.pens.ac.id/api/auth/cas-redirect"

@Composable
fun LoginScreen(onLoggedIn: () -> Unit) {
    val app = LocalContext.current.container
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf<String?>(null) }

    val tryFinish: () -> Unit = {
        if (!busy) {
            busy = true
            scope.launch {
                CookieManager.getInstance().flush()
                app.cookies.importFromWebView()
                val ok = runCatching { app.api.validasiToken() }.isSuccess
                busy = false
                if (ok) onLoggedIn() else note = "Login belum terdeteksi. Selesaikan login SSO dulu."
            }
        }
    }

    Column(Modifier.fillMaxSize().background(Tok.Paper).statusBarsPadding()) {
        Column(Modifier.padding(20.dp)) {
            Text("Masuk", style = MaterialTheme.typography.displayLarge)
            Spacer(Modifier.height(6.dp))
            Text(
                "Login SSO PENS seperti biasa. Password tidak disimpan; Sinau hanya menyimpan sesi login, terenkripsi di HP ini.",
                style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2,
            )
            note?.let {
                Spacer(Modifier.height(10.dp))
                Tag(it, Tok.CardMuted, Tok.Ink)
            }
        }
        AndroidView(
            factory = { c ->
                WebView(c).apply {
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                    webViewClient = object : WebViewClient() {
                        override fun onPageFinished(view: WebView?, url: String?) {
                            if (isEtholPage(url)) tryFinish()
                        }
                        override fun doUpdateVisitedHistory(view: WebView?, url: String?, isReload: Boolean) {
                            if (isEtholPage(url)) tryFinish()
                        }
                    }
                    loadUrl(START)
                }
            },
            modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 12.dp)
                .clip(RoundedCornerShape(24.dp)).border(1.dp, Tok.Line, RoundedCornerShape(24.dp)),
        )
        PillButton(
            "Sudah login? Lanjutkan", onClick = tryFinish,
            modifier = Modifier.align(Alignment.CenterHorizontally).navigationBarsPadding().padding(16.dp),
        )
    }
}

private fun isEtholPage(url: String?) =
    url != null && url.startsWith("https://ethol.pens.ac.id/") && !url.contains("/api/auth/")
```

### `java/id/sinau/ui/TodayScreen.kt`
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
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import id.sinau.WIB
import id.sinau.container
import id.sinau.data.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

private val hm = DateTimeFormatter.ofPattern("HH.mm")
private val idLocale: Locale = Locale.forLanguageTag("id-ID")

data class ClassItem(val course: Course, val slot: Slot, val start: ZonedDateTime, val end: ZonedDateTime)
data class TaskItem(val task: Task, val course: Course?)
data class ExamItem(val exam: Exam, val course: Course?)

data class TodayState(
    val now: ZonedDateTime = ZonedDateTime.now(WIB),
    val brief: AnnotatedString = AnnotatedString(""),
    val next: ClassItem? = null,
    val ongoing: Boolean = false,
    val pending: List<TaskItem> = emptyList(),
    val exams: List<ExamItem> = emptyList(),
    val lastSync: Long = 0L,
)

class TodayViewModel(private val repo: Repository) : ViewModel() {
    private val clock = MutableStateFlow(ZonedDateTime.now(WIB))
    val syncing = MutableStateFlow(false)
    val message = MutableStateFlow<String?>(null)
    val expired = MutableStateFlow(false)

    val state: StateFlow<TodayState> =
        combine(repo.courses, repo.slots, repo.tasks, repo.exams, clock) { c, s, t, e, now ->
            buildToday(c, s, t, e, now, repo.userName, repo.lastSync)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TodayState())

    init {
        viewModelScope.launch {
            while (true) { delay(60_000); clock.value = ZonedDateTime.now(WIB) }
        }
    }

    /** Hemat server: sinkron penuh paling sering tiap 10 menit (kecuali ditekan manual). */
    fun refreshIfStale() {
        if (System.currentTimeMillis() - repo.lastSync > 10 * 60_000) refresh()
    }

    fun refresh() {
        if (syncing.value) return
        viewModelScope.launch {
            syncing.value = true
            message.value = null
            try {
                repo.syncAll()
            } catch (e: AuthExpired) {
                expired.value = true
            } catch (e: Exception) {
                message.value = "Gagal sinkron. Menampilkan data terakhir."
            } finally {
                syncing.value = false
                clock.value = ZonedDateTime.now(WIB)
            }
        }
    }
}

// ---------- logika layar (murni, gampang dites) ----------

private fun classesOn(date: LocalDate, slots: List<Slot>, byId: Map<Int, Course>): List<ClassItem> =
    slots.filter { it.day == date.dayOfWeek.value }.mapNotNull { s ->
        val c = byId[s.courseId] ?: return@mapNotNull null
        val st = runCatching { LocalTime.parse(s.start) }.getOrNull() ?: return@mapNotNull null
        val en = runCatching { LocalTime.parse(s.end) }.getOrNull() ?: st.plusMinutes(100)
        ClassItem(c, s, date.atTime(st).atZone(WIB), date.atTime(en).atZone(WIB))
    }.sortedBy { it.start }

private fun nextClass(slots: List<Slot>, byId: Map<Int, Course>, now: ZonedDateTime): Pair<ClassItem?, Boolean> {
    for (d in 0L..7L) {
        val hit = classesOn(now.toLocalDate().plusDays(d), slots, byId).firstOrNull { it.end.isAfter(now) } ?: continue
        return hit to !hit.start.isAfter(now)
    }
    return null to false
}

private fun countdown(from: ZonedDateTime, to: ZonedDateTime): String {
    val m = Duration.between(from, to).toMinutes()
    return when {
        m < 1 -> "sekarang"
        m < 60 -> "$m mnt lagi"
        m < 1440 -> "${m / 60} jam ${m % 60} mnt lagi"
        else -> "${m / 1440} hari lagi"
    }
}

private fun whenText(t: ZonedDateTime, now: ZonedDateTime): String {
    val day = when (ChronoUnit.DAYS.between(now.toLocalDate(), t.toLocalDate())) {
        0L -> "hari ini"
        1L -> "besok"
        in 2L..6L -> t.dayOfWeek.getDisplayName(java.time.format.TextStyle.FULL, idLocale)
        else -> t.format(DateTimeFormatter.ofPattern("d MMM", idLocale))
    }
    return "$day ${t.format(hm)}"
}

private fun dayLabel(t: ZonedDateTime, now: ZonedDateTime): String =
    when (ChronoUnit.DAYS.between(now.toLocalDate(), t.toLocalDate())) {
        0L -> "Hari ini"
        1L -> "Besok"
        else -> t.dayOfWeek.getDisplayName(java.time.format.TextStyle.FULL, idLocale)
    }

private fun at(ms: Long) = Instant.ofEpochMilli(ms).atZone(WIB)

private fun buildToday(
    courses: List<Course>, slots: List<Slot>, tasks: List<Task>, exams: List<Exam>,
    now: ZonedDateTime, name: String, lastSync: Long,
): TodayState {
    val byId = courses.associateBy { it.id }
    val nowMs = now.toInstant().toEpochMilli()
    val (next, ongoing) = nextClass(slots, byId, now)
    val leftToday = classesOn(now.toLocalDate(), slots, byId).count { it.end.isAfter(now) }
    val pending = tasks.filter { it.submittedAt == null && (it.deadline ?: 0L) > nowMs }
        .sortedBy { it.deadline }.map { TaskItem(it, byId[it.courseId]) }
    val upcoming = exams.filter { (it.end ?: it.start ?: 0L) > nowMs }
        .sortedBy { it.start }.take(6).map { ExamItem(it, byId[it.courseId]) }

    // Gaya referensi "Today": kalimat abu-abu, kata kunci putih.
    val strong = SpanStyle(color = Color.White)
    val brief = buildAnnotatedString {
        append("Hai, ")
        withStyle(strong) { append(name.substringBefore(' ').ifBlank { "kamu" }) }
        append("! ")
        when {
            next != null && ongoing -> {
                append("Sekarang ")
                withStyle(strong) { append(next.course.nama) }
                append(" sampai ${next.end.format(hm)}")
                next.slot.room?.let { append(" di "); withStyle(strong) { append(it) } }
                append(". ")
            }
            next != null && leftToday > 0 -> {
                append("Masih ada $leftToday kuliah hari ini, mulai ")
                withStyle(strong) { append(next.course.nama) }
                append(" jam ${next.start.format(hm)}")
                next.slot.room?.let { append(" di "); withStyle(strong) { append(it) } }
                append(". ")
            }
            else -> append("Hari ini tidak ada kuliah lagi. ")
        }
        val first = pending.firstOrNull()
        if (first == null) {
            append("Semua tugas sudah dikumpulkan. ")
        } else {
            append("${pending.size} tugas belum dikumpulkan, terdekat ")
            withStyle(strong) { append(first.task.title) }
            append(" (${first.course?.nama ?: "-"}) ${whenText(at(first.task.deadline!!), now)}. ")
        }
        upcoming.firstOrNull()?.let { e ->
            val s = e.exam.start
            if (s != null && s - nowMs < 7L * 24 * 3_600_000) {
                append(if (e.exam.jenis == 2) "UAS berikutnya " else "UTS berikutnya ")
                withStyle(strong) { append(whenText(at(s), now)) }
                append(": ${e.course?.nama ?: "-"}.")
            }
        }
    }
    return TodayState(now, brief, next, ongoing, pending, upcoming, lastSync)
}

// ---------- UI ----------

@Composable
fun TodayScreen(onSessionExpired: () -> Unit) {
    val ctx = LocalContext.current
    val vm: TodayViewModel = viewModel { TodayViewModel(ctx.container.repo) }
    val s by vm.state.collectAsStateWithLifecycle()
    val syncing by vm.syncing.collectAsStateWithLifecycle()
    val message by vm.message.collectAsStateWithLifecycle()
    val expired by vm.expired.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) { vm.refreshIfStale() }
    LaunchedEffect(expired) {
        if (expired) { vm.expired.value = false; onSessionExpired() }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(Tok.Paper).statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item { Header(s, syncing, vm::refresh) }
        message?.let { m -> item { Tag(m, Tok.CardMuted, Tok.Ink2) } }
        item { SetupCard() }
        item { BriefCard(s.brief) }
        s.next?.let { n -> item { NextClassCard(n, s.ongoing, s.now) } }
        item { SectionTitle("Belum dikumpulkan", s.pending.size.takeIf { it > 0 }?.toString()) }
        item {
            if (s.pending.isEmpty()) EmptyNote("Tidak ada tugas yang menunggu.")
            else TaskStack(s.pending, s.now)
        }
        if (s.exams.isNotEmpty()) {
            item { SectionTitle("Ujian terdekat") }
            items(s.exams, key = { it.exam.id }) { ExamRow(it, s.now) }
        }
    }
}

@Composable
private fun Header(s: TodayState, syncing: Boolean, onRefresh: () -> Unit) {
    Column(Modifier.padding(top = 8.dp)) {
        Row(verticalAlignment = Alignment.Top) {
            Text("Hari ini", style = MaterialTheme.typography.displayLarge, modifier = Modifier.weight(1f))
            Column(horizontalAlignment = Alignment.End, modifier = Modifier.padding(top = 6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(7.dp).clip(CircleShape).background(Tok.Alert))
                    Spacer(Modifier.width(6.dp))
                    Text(s.now.format(DateTimeFormatter.ofPattern("d MMM", idLocale)), style = MaterialTheme.typography.titleMedium)
                }
                Text(
                    s.now.dayOfWeek.getDisplayName(java.time.format.TextStyle.FULL, idLocale),
                    style = MaterialTheme.typography.bodyMedium, color = Tok.Ink3,
                )
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            val label = when {
                syncing -> "Menyinkronkan…"
                s.lastSync == 0L -> "Belum disinkron"
                else -> "Disinkron ${minutesAgo(s.lastSync, s.now)}"
            }
            Text(label, style = MaterialTheme.typography.labelMedium, color = Tok.Ink3)
            if (syncing) {
                Spacer(Modifier.width(8.dp))
                CircularProgressIndicator(Modifier.size(14.dp), color = Tok.Ink, strokeWidth = 2.dp)
            } else {
                IconButton(onClick = onRefresh, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Rounded.Refresh, "Sinkron ulang", tint = Tok.Ink2, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

private fun minutesAgo(ms: Long, now: ZonedDateTime): String {
    val m = Duration.between(Instant.ofEpochMilli(ms), now.toInstant()).toMinutes()
    return when {
        m < 1 -> "barusan"
        m < 60 -> "$m mnt lalu"
        m < 1440 -> "${m / 60} jam lalu"
        else -> "${m / 1440} hari lalu"
    }
}

@Composable
private fun BriefCard(text: AnnotatedString) {
    FlatCard(color = Tok.Ink, padding = PaddingValues(22.dp)) {
        Text(text, style = MaterialTheme.typography.headlineSmall, color = Tok.Ink3)
        Spacer(Modifier.height(14.dp))
        Text("Dirangkum dari jadwal, tugas & ujian ETHOL", style = MaterialTheme.typography.labelMedium, color = Tok.Ink3)
    }
}

@Composable
private fun NextClassCard(n: ClassItem, ongoing: Boolean, now: ZonedDateTime) {
    val ctx = LocalContext.current
    val cc = courseColor(n.course.colorIndex)
    FlatCard(color = cc.vivid, onClick = { openUrl(ctx, "https://ethol.pens.ac.id/mahasiswa/matakuliah/${n.course.id}") }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Tag(if (ongoing) "Sedang berlangsung" else "Kuliah berikutnya", Tok.Ink, Color.White)
            Spacer(Modifier.weight(1f))
            Text(
                if (ongoing) "selesai ${countdown(now, n.end)}" else countdown(now, n.start),
                style = MaterialTheme.typography.labelLarge, color = Tok.Ink,
            )
        }
        Spacer(Modifier.height(14.dp))
        Text(n.course.nama, style = MaterialTheme.typography.titleLarge, color = Tok.Ink)
        Spacer(Modifier.height(2.dp))
        Text(
            "${dayLabel(n.start, now)} · ${n.start.format(hm)}–${n.end.format(hm)}",
            style = MaterialTheme.typography.bodyLarge, color = Tok.Ink,
        )
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            n.slot.room?.let { Tag(it, cc.soft, cc.ink) }
            Tag(n.course.dosen, cc.soft, cc.ink, Modifier.weight(1f, fill = false))
        }
    }
}

/** Kartu tugas bertumpuk ala referensi pet care; pemisahnya warna, bukan bayangan. */
@Composable
private fun TaskStack(list: List<TaskItem>, now: ZonedDateTime) {
    val ctx = LocalContext.current
    Column(verticalArrangement = Arrangement.spacedBy((-18).dp)) {
        list.forEachIndexed { i, item ->
            val cc = courseColor(item.course?.colorIndex ?: 0)
            val deadline = at(item.task.deadline ?: 0L)
            val urgent = Duration.between(now, deadline).toHours() < 24
            FlatCard(
                color = cc.soft,
                padding = PaddingValues(start = 18.dp, end = 18.dp, top = 16.dp, bottom = if (i == list.lastIndex) 18.dp else 36.dp),
                onClick = { openUrl(ctx, "https://ethol.pens.ac.id/mahasiswa/matakuliah/${item.task.courseId}/tugas") },
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            item.course?.nama ?: "Mata kuliah", style = MaterialTheme.typography.labelMedium,
                            color = cc.ink, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            item.task.title, style = MaterialTheme.typography.titleMedium,
                            color = Tok.Ink, maxLines = 2, overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.height(6.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (urgent) {
                                Box(Modifier.size(7.dp).clip(CircleShape).background(Tok.Alert))
                                Spacer(Modifier.width(6.dp))
                            }
                            Text(
                                "${whenText(deadline, now)} · ${countdown(now, deadline)}",
                                style = MaterialTheme.typography.bodyMedium, color = cc.ink,
                            )
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    Box(Modifier.size(26.dp).border(1.5.dp, cc.ink, CircleShape))
                }
            }
        }
    }
}

@Composable
private fun ExamRow(e: ExamItem, now: ZonedDateTime) {
    val ctx = LocalContext.current
    val cc = courseColor(e.course?.colorIndex ?: 0)
    val start = e.exam.start?.let { at(it) }
    FlatCard(padding = PaddingValues(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(
                Modifier.size(64.dp).clip(RoundedCornerShape(18.dp)).background(cc.vivid),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text(start?.dayOfMonth?.toString() ?: "–", style = MaterialTheme.typography.titleLarge, color = Tok.Ink)
                Text(
                    start?.dayOfWeek?.getDisplayName(java.time.format.TextStyle.SHORT, idLocale).orEmpty(),
                    style = MaterialTheme.typography.labelMedium, color = Tok.Ink,
                )
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(if (e.exam.jenis == 2) "UAS" else "UTS", style = MaterialTheme.typography.labelMedium, color = Tok.Ink3)
                Text(
                    e.course?.nama ?: "-", style = MaterialTheme.typography.titleMedium,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                Text(
                    listOfNotNull(start?.format(hm), e.exam.room, start?.let { countdown(now, it) }).joinToString(" · "),
                    style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2,
                )
            }
            e.exam.url?.let { url ->
                Spacer(Modifier.width(8.dp))
                PillButton("Buka", onClick = { openUrl(ctx, url) })
            }
        }
    }
}

@Composable
private fun EmptyNote(text: String) {
    FlatCard(color = Tok.CardMuted) {
        Text(text, style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2)
    }
}

private fun notifGranted(ctx: Context) = Build.VERSION.SDK_INT < 33 ||
    ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

private fun batteryIgnored(ctx: Context) =
    ctx.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(ctx.packageName)

/** Khusus ColorOS: minta izin tepat saat dibutuhkan, lalu hilang sendiri. */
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

    FlatCard(color = Tok.Paper, outlined = true) {
        Text("Biar notifikasi tidak telat", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(4.dp))
        Text(
            "ColorOS sering menghentikan app di latar. Izinkan ini:",
            style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2,
        )
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (!notifOk) PillButton("Notifikasi", icon = Icons.Outlined.Notifications, onClick = {
                if (Build.VERSION.SDK_INT >= 33) launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
            })
            if (!batteryOk) PillButton("Baterai", icon = Icons.Outlined.BatteryChargingFull, dark = false, onClick = {
                runCatching {
                    ctx.startActivity(
                        Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${ctx.packageName}"))
                    )
                }
            })
        }
        Spacer(Modifier.height(10.dp))
        Text(
            "Lalu di Setelan → Baterai → pengaturan per aplikasi → Sinau: izinkan aktivitas latar belakang & mulai otomatis. Nama menu bisa sedikit beda.",
            style = MaterialTheme.typography.labelMedium, color = Tok.Ink3,
        )
    }
}
```

### `java/id/sinau/ui/Root.kt`
```kotlin
package id.sinau.ui

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import id.sinau.container

@Composable
fun SinauRoot() {
    val app = LocalContext.current.container
    var loggedIn by remember { mutableStateOf(app.cookies.hasSession()) }
    if (!loggedIn) {
        LoginScreen(onLoggedIn = { loggedIn = true })
    } else {
        MainShell(onSessionExpired = {
            app.cookies.clear(alsoWebView = false) // sesi CAS tetap ada → masuk ulang otomatis
            loggedIn = false
        })
    }
}

@Composable
private fun MainShell(onSessionExpired: () -> Unit) {
    val ctx = LocalContext.current
    var tab by rememberSaveable { mutableStateOf(Tab.Today) }
    Box(Modifier.fillMaxSize().background(Tok.Paper)) {
        when (tab) {
            Tab.Today -> TodayScreen(onSessionExpired)
            else -> ComingSoon(tab)
        }
        FloatingNav(
            current = tab,
            onSelect = { tab = it },
            onCapture = { Toast.makeText(ctx, "Tangkap cepat hadir di Fase 2", Toast.LENGTH_SHORT).show() },
            modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 12.dp),
        )
    }
}

@Composable
private fun ComingSoon(tab: Tab) {
    Column(Modifier.fillMaxSize().statusBarsPadding().padding(20.dp)) {
        Text(tab.label, style = MaterialTheme.typography.displayLarge)
        Spacer(Modifier.height(8.dp))
        Text("Dibangun di fase berikutnya.", style = MaterialTheme.typography.bodyLarge, color = Tok.Ink2)
    }
}
```

## Yang perlu kamu tahu saat mencoba

- **Ringkasan hari ini:** dengan datamu sekarang, kartu gelap di layar Hari ini akan menyebut bahwa hari ini tidak ada kuliah, tugas PTBD jatuh tempo Selasa 15.00, dan UAS berikutnya Senin 08.00.
- **Link dari app terbuka di browser.** Ketukan kartu dan notifikasi membuka browser, yang punya sesi login sendiri. Jadi sekali di awal Chrome mungkin minta login SSO.
- **Belum ada di build ini:** tombol Hadir (menunggu request presensi asli ter-capture), kumpul tugas, tab Agenda/Matkul/Brain, tangkap cepat, AI, transkrip, mode gelap, dan ikon notifikasi custom. Ikon notifikasi sementara memakai ikon bawaan Android.

Kalau build-nya error, tempel pesan error-nya ke sini. Kalau sudah jalan di A58, langkah berikutnya mau tab Agenda (timeline gabungan kuliah + tugas + ujian + sinkron kalender) atau tangkap cepat + Brain?
