Ini satu update besar (v0.3) yang berisi semua yang bisa dibuat sekarang.

**Isi update ini:**
- **Warna lebih bersih.** Hanya hijau, pink, dan biru, masing-masing dengan satu arti. Latar abu muda, kartu putih bergaris tipis, dan tanpa bayangan.
- **Navigasi baru:** Beranda · Agenda · Tugas · Materi · Notif.
- **Agenda:** strip minggu dan heatmap bulan tetap ada. Heatmap kini satu skala biru, dengan titik pink untuk hari yang ada deadline atau ujian.
- **Presensi:** selama jam kuliah, app mengecek status presensi otomatis. Saat jam kuliah, kartu di Beranda menunjukkan status: menunggu dosen, terbuka, atau tercatat. Kalau app ditutup, status dicek di latar sekitar menit ke-3, 8, 15, 25, dan 40 kuliah, lalu muncul notifikasi heads-up saat presensi dibuka. Sesi yang tidak tercatat masuk daftar "Perlu tindakan".
- **Notif:** inbox dengan filter. Ketuk notifikasi untuk membuka halaman terkait di app, dan status dibaca ikut tersinkron ke ETHOL lewat endpoint `mahasiswa-baca-notif` yang kamu capture.
- **Materi:** materi per matkul, unduh untuk offline, PDF dibuka langsung di app, dan pencarian judul.
- **Tugas:** daftar Belum / Terkumpul / Dinilai, plus halaman detail berisi instruksi dosen, lampiran dosen, kirimanmu, nilai, dan catatan dosen.
- **Pengingat deadline:** H-1, 3 jam, dan 1 jam sebelum deadline.
- **Halaman matkul:** dosen, email, kelas virtual, dan segmen Materi · Tugas · Presensi · Catatan.

**Cara pasang:** sama seperti sebelumnya. Tempel seluruh jawaban ini (pakai tombol Copy) ke file `update.md` di repo, lalu Commit. File yang tidak ada di sini (LoginScreen, Format, CookieStore, SinauApp, MainActivity) tidak berubah.

**Catatan:**
- **Tombol Hadir dan Kumpulkan sementara membuka ETHOL web.** Penggantinya menunggu HAR presensi dan kumpul tugas.
- **Isi respons `/api/materi` belum pernah saya lihat.** Jadi daftar materi dibaca secara longgar: app mencari judul, tanggal, dan semua path file dalam respons. Kalau daftar materi tampil aneh, tempel satu respons `/api/materi` ke sini.
- **Status notif "dibaca" ditebak dari jumlah.** App mencocokkan nilai `status` mana yang jumlahnya sama dengan angka `mahasiswa-belum-baca`, karena arti nilainya belum terkonfirmasi.
- **Cache data ETHOL di HP dikosongkan sekali.** Catatanmu dipindahkan dulu sebelum database diperbarui, jadi tidak hilang.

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
            android:launchMode="singleTop"
            android:windowSoftInputMode="adjustResize">
            <intent-filter>
                <action android:name="android.intent.action.MAIN" />
                <category android:name="android.intent.category.LAUNCHER" />
            </intent-filter>
        </activity>
        <provider
            android:name="androidx.core.content.FileProvider"
            android:authorities="${applicationId}.files"
            android:exported="false"
            android:grantUriPermissions="true">
            <meta-data
                android:name="android.support.FILE_PROVIDER_PATHS"
                android:resource="@xml/file_paths" />
        </provider>
    </application>
</manifest>
```

### `app/src/main/res/xml/file_paths.xml`
```xml
<?xml version="1.0" encoding="utf-8"?>
<paths>
    <external-files-path name="files" path="." />
</paths>
```

### `app/src/main/res/values/themes.xml`
```xml
<resources>
    <style name="Theme.Sinau" parent="android:Theme.Material.Light.NoActionBar">
        <item name="android:windowBackground">#F5F6F8</item>
    </style>
</resources>
```

### `app/src/main/res/values/colors.xml`
```xml
<resources>
    <color name="ic_bg">#E8F0FE</color>
</resources>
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
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.intOrNull
import okhttp3.Cache
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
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

/** Ubah path dari API (relatif, berspasi, atau URL penuh) jadi URL yang valid. */
fun etholFileUrl(path: String): String {
    val p = path.trim()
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
            json.decodeFromString<T>(call(Request.Builder().url("$base$path").post(rb).build()))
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
    suspend fun materiRaw(matakuliah: Int, schema: Int): String =
        raw("/materi", "matakuliah" to matakuliah, "jenis_schema" to schema)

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
        val req = Request.Builder().url(url).build()
        for (attempt in 0..1) {
            bare.newCall(req).execute().use { r ->
                when {
                    r.code == 401 || r.code == 403 -> if (attempt == 1 || !refresh()) throw AuthExpired()
                    !r.isSuccessful -> throw HttpError(r.code)
                    else -> {
                        dest.parentFile?.mkdirs()
                        val tmp = File(dest.path + ".part")
                        val body = r.body ?: throw HttpError(r.code)
                        body.byteStream().use { input -> tmp.outputStream().use { input.copyTo(it) } }
                        if (!tmp.renameTo(dest)) throw HttpError(-1)
                        return@withContext
                    }
                }
            }
        }
    }
}
```

### `java/id/sinau/data/MateriParser.kt`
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
    arr.forEachIndexed { i, el ->
        val o = el as? JsonObject ?: return@forEachIndexed
        val id = o.text("id", "nomor", "id_materi", "idMateri") ?: "i$i"
        val title = (o.text("judul", "nama", "title", "nama_materi", "materi", "keterangan") ?: "Materi ${i + 1}").trim()
        val date = o.text("created_at", "createdAt", "tanggal", "waktu", "tanggal_upload", "updated_at")?.let(::parseAnyDate)
        val files = mutableListOf<String>().also { collectFiles(o, it) }.distinct()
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

### `java/id/sinau/data/Db.kt`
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
import java.io.File
import java.time.Instant
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

data class PresensiStatus(val courseId: Int, val open: Boolean, val key: String?, val attended: Boolean, val checkedAt: Long)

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
    val lastSync: Long get() = prefs.getLong("lastSync", 0L)

    suspend fun hasData() = dao.courseCount() > 0
    suspend fun courseList() = dao.courseList()
    suspend fun slotList() = dao.slotList()
    suspend fun taskList() = dao.taskList()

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

    /** Rekap kehadiran: sesi yang dibuka dosen vs riwayat presensimu. Paling sering tiap 6 jam kecuali dipaksa. */
    suspend fun syncAttendance(force: Boolean = false) {
        val fresh = System.currentTimeMillis() - prefs.getLong("attSync", 0L) < 6 * 3_600_000L
        if (fresh && !force) return
        val tahun = prefs.getInt("tahun", 0)
        val semester = prefs.getInt("semester", 0)
        val nomor = prefs.getInt("nomor", 0)
        if (tahun == 0 || nomor == 0) return
        val gate = Semaphore(3)
        val results = coroutineScope {
            dao.courseList().map { c ->
                async {
                    gate.withPermit {
                        runCatching {
                            val hadir = api.riwayat(c.id, c.schema, nomor).map { it.key }.toSet()
                            val sesi = api.sesiDosen(tahun, semester, c.id, c.nomorDosen)
                            c.id to sesi.filter { it.key.isNotBlank() }
                                .map { Session(c.id, it.key, iso(it.waktu), it.key in hadir) }
                        }.getOrNull()
                    }
                }
            }.awaitAll()
        }
        results.filterNotNull().forEach { (id, list) -> dao.replaceSessions(id, list) }
        prefs.edit { putLong("attSync", System.currentTimeMillis()) }
    }

    /** Status presensi sesi yang sedang berjalan + apakah kamu sudah tercatat. */
    suspend fun presensiStatus(c: Course): PresensiStatus {
        val nomor = prefs.getInt("nomor", 0)
        val open = api.aktifKuliah(c.id, c.schema).firstOrNull { it.isOpen && !it.key.isNullOrBlank() }
        val attended = open?.key?.let { k -> api.riwayat(c.id, c.schema, nomor).any { it.key == k } } ?: false
        return PresensiStatus(c.id, open != null, open?.key, attended, System.currentTimeMillis())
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
import id.sinau.data.Course
import id.sinau.data.Notif
import id.sinau.data.Repository
import id.sinau.data.Task
import id.sinau.ui.classesOn
import java.time.Duration
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit

/** Tiap ±15 menit: notif ETHOL, pengingat deadline, dan rencana cek presensi untuk kuliah hari ini. */
class NotifWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        val c = applicationContext.container
        if (!c.cookies.hasSession()) return Result.success()
        val now = ZonedDateTime.now(WIB)
        return try {
            if (now.hour >= 6) c.repo.syncNotifs().forEach { Notifs.show(applicationContext, it) }
            Reminders.run(applicationContext, c.repo, now)
            PresensiWatch.run(applicationContext, c.repo, now)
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
            WorkManager.getInstance(ctx).enqueueUniquePeriodicWork("ethol-notif", ExistingPeriodicWorkPolicy.KEEP, req)
        }
    }
}

class PresensiCheckWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        val c = applicationContext.container
        if (!c.cookies.hasSession()) return Result.success()
        val id = inputData.getInt("courseId", 0)
        val course = c.repo.courseList().firstOrNull { it.id == id } ?: return Result.success()
        runCatching { PresensiWatch.check(applicationContext, c.repo, course) }
        return Result.success()
    }
}

object PresensiWatch {
    private val offsets = listOf(3L, 8L, 15L, 25L, 40L)

    suspend fun run(ctx: Context, repo: Repository, now: ZonedDateTime) {
        val courses = repo.courseList().associateBy { it.id }
        val today = classesOn(now.toLocalDate(), repo.slotList(), courses)
        val wm = WorkManager.getInstance(ctx)
        for (cls in today) {
            if (!now.isBefore(cls.start) && now.isBefore(cls.end)) runCatching { check(ctx, repo, cls.course) }
            for (m in offsets) {
                val at = cls.start.plusMinutes(m)
                if (!at.isAfter(now) || !at.isBefore(cls.end)) continue
                val req = OneTimeWorkRequestBuilder<PresensiCheckWorker>()
                    .setInitialDelay(Duration.between(now, at).toMillis(), TimeUnit.MILLISECONDS)
                    .setInputData(workDataOf("courseId" to cls.course.id))
                    .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                    .build()
                wm.enqueueUniqueWork("presensi-${cls.course.id}-${now.toLocalDate()}-$m", ExistingWorkPolicy.KEEP, req)
            }
        }
    }

    suspend fun check(ctx: Context, repo: Repository, course: Course) {
        val s = repo.presensiStatus(course)
        if (s.open && !s.attended && s.key != null && repo.firstTime("presensi-${s.key}")) Notifs.presensi(ctx, course)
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

    private fun appIntent(ctx: Context, req: Int): PendingIntent? =
        ctx.packageManager.getLaunchIntentForPackage(ctx.packageName)
            ?.addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
            ?.let { PendingIntent.getActivity(ctx, req, it, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT) }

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
                .setSmallIcon(android.R.drawable.ic_popup_reminder)
                .setContentTitle(title)
                .setContentText(n.text)
                .setStyle(NotificationCompat.BigTextStyle().bigText(n.text))
                .setContentIntent(appIntent(ctx, n.id.hashCode()))
                .setAutoCancel(true),
        )
    }

    fun presensi(ctx: Context, course: Course) {
        val web = PendingIntent.getActivity(
            ctx, course.id + 7,
            Intent(Intent.ACTION_VIEW, Uri.parse("https://ethol.pens.ac.id/mahasiswa/matakuliah/${course.id}")),
            PendingIntent.FLAG_IMMUTABLE,
        )
        post(
            ctx, course.id,
            NotificationCompat.Builder(ctx, PRESENSI)
                .setSmallIcon(android.R.drawable.ic_popup_reminder)
                .setContentTitle("Presensi dibuka")
                .setContentText(course.nama)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setContentIntent(appIntent(ctx, course.id))
                .addAction(0, "Buka presensi", web)
                .setAutoCancel(true),
        )
    }

    fun reminder(ctx: Context, t: Task, course: Course?, label: String) {
        post(
            ctx, 100_000 + t.id,
            NotificationCompat.Builder(ctx, PENGINGAT)
                .setSmallIcon(android.R.drawable.ic_popup_reminder)
                .setContentTitle("Deadline $label")
                .setContentText(listOfNotNull(t.title, course?.nama).joinToString(" · "))
                .setContentIntent(appIntent(ctx, 100_000 + t.id))
                .setAutoCancel(true),
        )
    }

    fun loginNeeded(ctx: Context) {
        post(
            ctx, 1,
            NotificationCompat.Builder(ctx, AKUN)
                .setSmallIcon(android.R.drawable.ic_popup_reminder)
                .setContentTitle("Login ETHOL lagi")
                .setContentText("Sesi habis. Buka Sinau untuk masuk ulang.")
                .setContentIntent(appIntent(ctx, 1))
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

/** Netral + 3 warna status. Warna hanya untuk arti, bukan dekorasi. */
object Tok {
    val Paper = Color(0xFFF5F6F8)
    val Card = Color(0xFFFFFFFF)
    val CardMuted = Color(0xFFEEF0F3)
    val Line = Color(0xFFE3E6EB)
    val Ink = Color(0xFF111827)
    val Ink2 = Color(0xFF4B5563)
    val Ink3 = Color(0xFF6B7280)

    val Blue = Color(0xFF2563EB)      // aksi & info
    val BlueSoft = Color(0xFFE8F0FE)
    val BlueMid = Color(0xFFBCD0FA)
    val BlueInk = Color(0xFF1E3A8A)

    val Green = Color(0xFF15803D)     // beres: hadir, terkumpul, presensi terbuka
    val GreenSoft = Color(0xFFE7F5EC)
    val GreenInk = Color(0xFF14532D)

    val Pink = Color(0xFFDB2777)      // perlu perhatian: deadline, tidak tercatat, belum dibaca
    val PinkSoft = Color(0xFFFCE7F1)
    val PinkInk = Color(0xFF831843)
}

enum class Tone(val soft: Color, val strong: Color, val ink: Color) {
    Neutral(Tok.CardMuted, Tok.Ink2, Tok.Ink2),
    Blue(Tok.BlueSoft, Tok.Blue, Tok.BlueInk),
    Green(Tok.GreenSoft, Tok.Green, Tok.GreenInk),
    Pink(Tok.PinkSoft, Tok.Pink, Tok.PinkInk),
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
    displayLarge = style(30, 36, true, -0.8),
    headlineSmall = style(22, 28, true, -0.3),
    titleLarge = style(18, 24, true, -0.2),
    titleMedium = style(16, 22, true),
    bodyLarge = style(16, 22, false),
    bodyMedium = style(14, 20, false),
    labelLarge = style(14, 18, true),
    labelMedium = style(12, 16, false),
)

@Composable
fun SinauTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = Tok.Blue, onPrimary = Color.White,
            secondary = Tok.Ink2, onSecondary = Color.White,
            background = Tok.Paper, onBackground = Tok.Ink,
            surface = Tok.Paper, onSurface = Tok.Ink,
            surfaceVariant = Tok.CardMuted, onSurfaceVariant = Tok.Ink2,
            surfaceTint = Color.Transparent,
            outline = Tok.Line, outlineVariant = Tok.Line,
            error = Tok.Pink,
            surfaceContainerLowest = Tok.Card, surfaceContainerLow = Tok.Card, surfaceContainer = Tok.Card,
            surfaceContainerHigh = Tok.CardMuted, surfaceContainerHighest = Tok.CardMuted,
        ),
        typography = SinauType,
        shapes = Shapes(
            small = RoundedCornerShape(10.dp),
            medium = RoundedCornerShape(14.dp),
            large = RoundedCornerShape(20.dp),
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
import android.webkit.MimeTypeMap
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import java.io.File
import java.time.Duration
import java.time.ZonedDateTime

/** Batas kehadiran untuk warna peringatan (pink). */
const val MIN_ATTENDANCE = 75

private val CardShape = RoundedCornerShape(20.dp)

@Composable
fun FlatCard(
    modifier: Modifier = Modifier,
    color: Color = Tok.Card,
    border: Boolean = color == Tok.Card,
    onClick: (() -> Unit)? = null,
    padding: PaddingValues = PaddingValues(16.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    var m = modifier.fillMaxWidth().clip(CardShape).background(color)
    if (border) m = m.border(1.dp, Tok.Line, CardShape)
    if (onClick != null) m = m.clickable(onClick = onClick)
    Column(m.padding(padding), content = content)
}

@Composable
fun ListCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) =
    FlatCard(modifier, padding = PaddingValues(0.dp), content = content)

@Composable
fun RowDivider() {
    Box(Modifier.fillMaxWidth().padding(start = 16.dp).height(1.dp).background(Tok.Line))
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
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leading != null) {
            leading()
            Spacer(Modifier.width(12.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = Tok.Ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (!subtitle.isNullOrBlank()) {
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = Tok.Ink3, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
        if (trailing != null) {
            Spacer(Modifier.width(8.dp))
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
) {
    val bg = container ?: if (primary) Tok.Blue else Tok.Card
    val fg = content ?: if (primary) Color.White else Tok.Ink
    var m = modifier.clip(CircleShape).background(bg)
    if (!primary && container == null) m = m.border(1.dp, Tok.Line, CircleShape)
    Row(
        m.clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 10.dp),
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
fun StatusChip(text: String, tone: Tone, modifier: Modifier = Modifier) = Tag(text, tone.soft, tone.ink, modifier)

@Composable
fun ChoiceChip(text: String, selected: Boolean, color: Color = Tok.BlueSoft, onClick: () -> Unit) {
    var m = Modifier.clip(CircleShape).background(if (selected) color else Tok.Card)
    if (!selected) m = m.border(1.dp, Tok.Line, CircleShape)
    Text(
        text, style = MaterialTheme.typography.labelLarge, color = Tok.Ink, maxLines = 1,
        modifier = m.clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 8.dp),
    )
}

fun initials(s: String) = s.split(" ")
    .filter { it.isNotBlank() && it.first().isLetter() }
    .take(2).joinToString("") { it.first().uppercase() }
    .ifBlank { "MK" }

@Composable
fun Avatar(name: String, size: Dp = 40.dp) {
    Box(Modifier.size(size).clip(CircleShape).background(Tok.CardMuted), contentAlignment = Alignment.Center) {
        Text(initials(name), style = MaterialTheme.typography.labelLarge, color = Tok.Ink2)
    }
}

@Composable
fun SectionTitle(text: String, trailing: String? = null, action: String? = null, onAction: (() -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
        if (trailing != null) StatusChip(trailing, Tone.Neutral)
        if (action != null && onAction != null) {
            Text(
                action, style = MaterialTheme.typography.labelLarge, color = Tok.Blue,
                modifier = Modifier.clip(CircleShape).clickable(onClick = onAction).padding(horizontal = 8.dp, vertical = 4.dp),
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
        actions()
    }
}

@Composable
fun CircleIconButton(icon: ImageVector, description: String, onClick: () -> Unit, tint: Color = Tok.Ink) {
    Box(
        Modifier.size(44.dp).clip(CircleShape).background(Tok.Card).border(1.dp, Tok.Line, CircleShape).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, description, tint = tint, modifier = Modifier.size(22.dp)) }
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
            .clip(CircleShape).background(Tok.CardMuted).padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        options.forEach { (value, label) ->
            val sel = value == selected
            Text(
                label, style = MaterialTheme.typography.labelLarge, color = if (sel) Tok.Ink else Tok.Ink2,
                maxLines = 1, textAlign = TextAlign.Center,
                modifier = (if (fill) Modifier.weight(1f) else Modifier)
                    .clip(CircleShape).background(if (sel) Tok.Card else Color.Transparent)
                    .clickable { onSelect(value) }
                    .padding(horizontal = if (fill) 6.dp else 16.dp, vertical = 8.dp),
            )
        }
    }
}

@Composable
fun SearchField(value: String, onChange: (String) -> Unit, placeholder: String) {
    Row(
        Modifier.fillMaxWidth().clip(CircleShape).background(Tok.Card).border(1.dp, Tok.Line, CircleShape)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.Search, null, tint = Tok.Ink3, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        BasicTextField(
            value = value, onValueChange = onChange, singleLine = true,
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = Tok.Ink),
            cursorBrush = SolidColor(Tok.Blue),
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
    FlatCard(color = Tok.CardMuted) {
        Text(text, style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2)
    }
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
    Beranda("Beranda", Icons.Outlined.Home),
    Agenda("Agenda", Icons.Outlined.CalendarMonth),
    Tugas("Tugas", Icons.Outlined.TaskAlt),
    Materi("Materi", Icons.Outlined.Book),
    Notif("Notif", Icons.Outlined.Notifications),
}

@Composable
fun BottomBar(current: Tab, badge: Int, onSelect: (Tab) -> Unit) {
    Column(Modifier.fillMaxWidth().background(Tok.Card)) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(Tok.Line))
        Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(vertical = 4.dp)) {
            Tab.entries.forEach { tab ->
                val sel = tab == current
                Column(
                    Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).clickable { onSelect(tab) }.padding(vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box {
                        Icon(tab.icon, null, tint = if (sel) Tok.Blue else Tok.Ink3)
                        if (tab == Tab.Notif && badge > 0) {
                            Text(
                                if (badge > 99) "99+" else "$badge",
                                style = MaterialTheme.typography.labelMedium, color = Color.White,
                                modifier = Modifier.align(Alignment.TopEnd).offset(x = 12.dp, y = (-6).dp)
                                    .clip(CircleShape).background(Tok.Pink).padding(horizontal = 5.dp),
                            )
                        }
                    }
                    Text(tab.label, style = MaterialTheme.typography.labelMedium, color = if (sel) Tok.Blue else Tok.Ink3)
                }
            }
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

### `java/id/sinau/ui/Charts.kt`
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
import androidx.compose.runtime.Composable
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

@Composable
fun BarChart(
    values: List<Float>,
    labels: List<String>,
    fill: Color,
    modifier: Modifier = Modifier,
    highlight: Int? = null,
    highlightFill: Color = Tok.Blue,
    track: Color = Tok.CardMuted,
    height: Dp = 110.dp,
    maxValue: Float? = null,
    valueText: (Float) -> String = { if (it == 0f) "" else it.toInt().toString() },
) {
    val max = (maxValue ?: values.maxOrNull() ?: 0f).coerceAtLeast(1f)
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        values.forEachIndexed { i, v ->
            val hi = i == highlight
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(valueText(v), style = MaterialTheme.typography.labelMedium, color = if (hi) Tok.Ink else Tok.Ink3)
                Spacer(Modifier.height(4.dp))
                Box(
                    Modifier.fillMaxWidth().height(height).clip(RoundedCornerShape(10.dp)).background(track),
                    contentAlignment = Alignment.BottomCenter,
                ) {
                    if (v > 0f) Box(
                        Modifier.fillMaxWidth().fillMaxHeight((v / max).coerceIn(0.06f, 1f))
                            .clip(RoundedCornerShape(10.dp)).background(if (hi) highlightFill else fill)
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
    Box(Modifier.size(diameter), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val sw = stroke.toPx()
            val topLeft = Offset(sw / 2, sw / 2)
            val arc = Size(size.width - sw, size.height - sw)
            drawArc(track, -90f, 360f, false, topLeft, arc, style = Stroke(sw))
            val sweep = 360f * fraction.coerceIn(0f, 1f)
            if (sweep > 0f) drawArc(fill, -90f, sweep, false, topLeft, arc, style = Stroke(sw, cap = StrokeCap.Round))
        }
        center()
    }
}

@Composable
fun HBar(fraction: Float, fill: Color, track: Color, modifier: Modifier = Modifier, height: Dp = 8.dp) {
    Box(modifier.fillMaxWidth().height(height).clip(CircleShape).background(track)) {
        Box(Modifier.fillMaxHeight().fillMaxWidth(fraction.coerceIn(0f, 1f)).clip(CircleShape).background(fill))
    }
}

fun loadColor(n: Int): Color = when {
    n <= 0 -> Tok.CardMuted
    n <= 2 -> Tok.BlueSoft
    n <= 4 -> Tok.BlueMid
    else -> Tok.Blue
}

/** Heatmap satu skala biru (padat = biru tua) + titik pink untuk hari dengan deadline/ujian. */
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
                            val n = load[day] ?: 0
                            Box(
                                Modifier.fillMaxSize().clip(CircleShape).background(loadColor(n))
                                    .then(if (day == selected) Modifier.border(2.dp, Tok.Ink, CircleShape) else Modifier)
                                    .clickable { onSelect(day) },
                                contentAlignment = Alignment.Center,
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        "${day.dayOfMonth}", style = MaterialTheme.typography.labelLarge,
                                        color = if (n >= 5) Color.White else Tok.Ink,
                                        fontWeight = if (day == today) FontWeight.Bold else FontWeight.Normal,
                                    )
                                    if (day in marks) Box(Modifier.size(5.dp).clip(CircleShape).background(Tok.Pink))
                                }
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(2.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            listOf("Sepi" to 0, "Ringan" to 1, "Sedang" to 3, "Padat" to 5).forEach { (label, n) ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(10.dp).clip(CircleShape).background(loadColor(n)))
                    Spacer(Modifier.width(4.dp))
                    Text(label, style = MaterialTheme.typography.labelMedium, color = Tok.Ink2)
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(6.dp).clip(CircleShape).background(Tok.Pink))
                Spacer(Modifier.width(4.dp))
                Text("Deadline", style = MaterialTheme.typography.labelMedium, color = Tok.Ink2)
            }
        }
    }
}
```

### `java/id/sinau/ui/AppViewModel.kt`
```kotlin
package id.sinau.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import id.sinau.WIB
import id.sinau.data.*
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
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

class AppViewModel(private val repo: Repository, app: Context) : ViewModel() {
    private val filesRoot: File = app.getExternalFilesDir("unduhan") ?: File(app.filesDir, "unduhan")

    val now = MutableStateFlow(ZonedDateTime.now(WIB))
    val syncing = MutableStateFlow(false)
    val materiSyncing = MutableStateFlow(false)
    val message = MutableStateFlow<String?>(null)
    val expired = MutableStateFlow(false)
    val lastSync = MutableStateFlow(repo.lastSync)
    val presensi = MutableStateFlow<PresensiStatus?>(null)
    val downloading = MutableStateFlow<Set<String>>(emptySet())
    val fileTick = MutableStateFlow(0)

    val data: StateFlow<AppData> =
        combine(repo.courses, repo.slots, repo.tasks, repo.exams, repo.sessions) { c, s, t, e, ss ->
            AppData(c, s, t, e, ss)
        }.stateIn(viewModelScope, SharingStarted.Eagerly, AppData())
    val notes: StateFlow<List<Note>> = repo.notes.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val notifs: StateFlow<List<Notif>> = repo.notifs.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val materi: StateFlow<List<Materi>> = repo.materi.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val userName: String get() = repo.userName

    init {
        viewModelScope.launch {
            while (true) { delay(60_000); now.value = ZonedDateTime.now(WIB) }
        }
    }

    fun refreshIfStale() {
        viewModelScope.launch {
            if (!repo.hasData() || System.currentTimeMillis() - repo.lastSync > 10 * 60_000) refresh()
        }
    }

    fun refresh(force: Boolean = false) {
        if (syncing.value) return
        viewModelScope.launch {
            syncing.value = true
            try {
                repo.syncAll()
                runCatching { repo.syncNotifs() }
                runCatching { repo.syncMateri(force) }
                runCatching { repo.syncAttendance(force) }
            } catch (e: AuthExpired) {
                expired.value = true
            } catch (e: Exception) {
                message.value = "Gagal sinkron. Menampilkan data terakhir."
            } finally {
                syncing.value = false
                lastSync.value = repo.lastSync
                now.value = ZonedDateTime.now(WIB)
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

    /** Dipanggil berkala saat app terbuka; hanya berjalan kalau ada kuliah yang sedang berlangsung. */
    fun checkPresensi() {
        val d = data.value
        val t = ZonedDateTime.now(WIB)
        val cls = classesOn(t.toLocalDate(), d.slots, d.byId)
            .firstOrNull { !t.isBefore(it.start.minusMinutes(5)) && t.isBefore(it.end) }
        if (cls == null) { presensi.value = null; return }
        viewModelScope.launch {
            runCatching { repo.presensiStatus(cls.course) }.onSuccess { presensi.value = it }
        }
    }

    fun markRead(n: Notif) {
        if (n.unread) viewModelScope.launch { repo.markRead(n.id) }
    }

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
}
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
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Edit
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.sinau.data.PresensiStatus
import id.sinau.data.Session
import id.sinau.data.Task
import java.time.ZonedDateTime

private const val HOUR = 3_600_000L
private const val DAY = 24 * HOUR

@Composable
fun HomeScreen(vm: AppViewModel, nav: Nav, onTab: (Tab) -> Unit) {
    val ctx = LocalContext.current
    val d by vm.data.collectAsStateWithLifecycle()
    val now by vm.now.collectAsStateWithLifecycle()
    val syncing by vm.syncing.collectAsStateWithLifecycle()
    val lastSync by vm.lastSync.collectAsStateWithLifecycle()
    val presensi by vm.presensi.collectAsStateWithLifecycle()
    val notifs by vm.notifs.collectAsStateWithLifecycle()
    val materi by vm.materi.collectAsStateWithLifecycle()
    val nowMs = now.toInstant().toEpochMilli()

    val current = remember(d, now) {
        classesOn(now.toLocalDate(), d.slots, d.byId)
            .firstOrNull { !now.isBefore(it.start.minusMinutes(5)) && now.isBefore(it.end) }
    }
    val next = remember(d, now) { nextClass(d.slots, d.byId, now).first }
    val dueSoon = remember(d, now) {
        d.tasks.filter { it.submittedAt == null && (it.deadline ?: 0L) in (nowMs + 1)..(nowMs + 3 * DAY) }
            .sortedBy { it.deadline }
    }
    val missed = remember(d, now) {
        d.sessions.filter { !it.attended && it.time in (nowMs - 7 * DAY)..(nowMs - 2 * HOUR) }
            .sortedByDescending { it.time }
    }
    val unread = notifs.count { it.unread }
    val newMateri = remember(materi) { latestMateri(materi, 3) }
    val exams = remember(d, now) { d.exams.filter { (it.end ?: it.start ?: 0L) > nowMs }.sortedBy { it.start }.take(3) }
    val att = attendanceOf(d.sessions)
    val status = when {
        syncing -> "menyinkronkan…"
        lastSync == 0L -> "belum disinkron"
        else -> "disinkron ${agoText(lastSync, now)}"
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            ScreenTitle("Beranda", "${dayName(now.toLocalDate())}, ${dateLabel(now.toLocalDate())} · $status") {
                CircleIconButton(Icons.Rounded.Edit, "Catatan", { nav.notes() })
                Spacer(Modifier.width(8.dp))
                if (syncing) {
                    Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(Modifier.size(18.dp), color = Tok.Blue, strokeWidth = 2.dp)
                    }
                } else {
                    CircleIconButton(Icons.Rounded.Refresh, "Sinkron ulang", { vm.refresh() })
                }
            }
        }
        item { SetupCard() }
        if (current != null) {
            item { PresensiCard(current, presensi?.takeIf { it.courseId == current.course.id }, now) }
        } else if (next != null) {
            item { NextClassCard(next, now) { nav.course(next.course.id) } }
        }
        item { SectionTitle("Perlu tindakan") }
        item { ActionList(dueSoon, missed, unread, d, now, nav, onTab) }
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
        if (att.total > 0) item { AttendanceCard(d, att) }
        if (exams.isNotEmpty()) {
            item { SectionTitle("Ujian terdekat") }
            item {
                ListCard {
                    exams.forEachIndexed { i, e ->
                        if (i > 0) RowDivider()
                        val st = e.start?.let(::at)
                        ListRow(
                            title = (if (e.jenis == 2) "UAS " else "UTS ") + (d.byId[e.courseId]?.nama ?: ""),
                            subtitle = listOfNotNull(
                                st?.let { "${dayName(it.toLocalDate(), true)} ${dateLabel(it.toLocalDate())} ${it.format(hm)}" },
                                e.room,
                            ).joinToString(" · "),
                            onClick = e.url?.let { u -> { openUrl(ctx, u) } },
                            trailing = { st?.let { StatusChip(shortLeft(now, it), Tone.Pink) } },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PresensiCard(cls: ClassItem, s: PresensiStatus?, now: ZonedDateTime) {
    val ctx = LocalContext.current
    val time = "${cls.start.format(hm)}–${cls.end.format(hm)}" + (cls.slot.room?.let { " · $it" } ?: "")
    when {
        s != null && s.open && !s.attended -> FlatCard(color = Tok.Green) {
            Text("Presensi dibuka", style = MaterialTheme.typography.labelLarge, color = Color.White)
            Spacer(Modifier.height(4.dp))
            Text(cls.course.nama, style = MaterialTheme.typography.headlineSmall, color = Color.White)
            Text(time, style = MaterialTheme.typography.bodyMedium, color = Color.White)
            Spacer(Modifier.height(14.dp))
            PillButton(
                "Presensi di ETHOL",
                onClick = { openUrl(ctx, "https://ethol.pens.ac.id/mahasiswa/matakuliah/${cls.course.id}") },
                container = Color.White, content = Tok.GreenInk,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                "Setelah presensi, kembali ke sini. Status dicek otomatis.",
                style = MaterialTheme.typography.labelMedium, color = Color.White,
            )
        }
        s != null && s.attended -> FlatCard(color = Tok.GreenSoft) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.CheckCircle, null, tint = Tok.Green)
                Spacer(Modifier.width(8.dp))
                Text("Presensi tercatat", style = MaterialTheme.typography.titleMedium, color = Tok.GreenInk)
            }
            Spacer(Modifier.height(4.dp))
            Text("${cls.course.nama} · $time", style = MaterialTheme.typography.bodyMedium, color = Tok.GreenInk)
        }
        else -> FlatCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                StatusChip("Sedang kuliah", Tone.Blue)
                Spacer(Modifier.weight(1f))
                Text("selesai ${countdown(now, cls.end)}", style = MaterialTheme.typography.labelMedium, color = Tok.Ink3)
            }
            Spacer(Modifier.height(10.dp))
            Text(cls.course.nama, style = MaterialTheme.typography.titleLarge)
            Text(time, style = MaterialTheme.typography.bodyMedium, color = Tok.Ink3)
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(8.dp).clip(CircleShape).background(Tok.Blue))
                Spacer(Modifier.width(8.dp))
                Text(
                    "Menunggu dosen membuka presensi · dicek otomatis",
                    style = MaterialTheme.typography.bodyMedium, color = Tok.BlueInk,
                )
            }
        }
    }
}

@Composable
private fun NextClassCard(n: ClassItem, now: ZonedDateTime, onClick: () -> Unit) {
    FlatCard(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            StatusChip("Kuliah berikutnya", Tone.Blue)
            Spacer(Modifier.weight(1f))
            Text(countdown(now, n.start), style = MaterialTheme.typography.labelMedium, color = Tok.Ink3)
        }
        Spacer(Modifier.height(10.dp))
        Text(n.course.nama, style = MaterialTheme.typography.titleLarge)
        Text(
            "${dayLabel(n.start, now)} · ${n.start.format(hm)}–${n.end.format(hm)}" + (n.slot.room?.let { " · $it" } ?: ""),
            style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2,
        )
        Text(n.course.dosen, style = MaterialTheme.typography.bodyMedium, color = Tok.Ink3, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun ActionList(
    dueSoon: List<Task>,
    missed: List<Session>,
    unread: Int,
    d: AppData,
    now: ZonedDateTime,
    nav: Nav,
    onTab: (Tab) -> Unit,
) {
    if (dueSoon.isEmpty() && missed.isEmpty() && unread == 0) {
        FlatCard(color = Tok.GreenSoft) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.CheckCircle, null, tint = Tok.Green)
                Spacer(Modifier.width(8.dp))
                Text("Tidak ada yang mendesak.", style = MaterialTheme.typography.bodyLarge, color = Tok.GreenInk)
            }
        }
        return
    }
    ListCard {
        var n = 0
        dueSoon.forEach { t ->
            if (n++ > 0) RowDivider()
            ListRow(
                t.title, d.byId[t.courseId]?.nama, onClick = { nav.task(t.id) },
                trailing = { StatusChip(shortLeft(now, at(t.deadline ?: 0L)), Tone.Pink) },
            )
        }
        missed.forEach { s ->
            if (n++ > 0) RowDivider()
            val t = at(s.time)
            ListRow(
                "Presensi tidak tercatat",
                "${d.byId[s.courseId]?.nama ?: "-"} · ${dayName(t.toLocalDate(), true)} ${dateLabel(t.toLocalDate())} ${t.format(hm)}",
                onClick = { nav.course(s.courseId, CourseTab.Presensi) },
                trailing = { StatusChip("Cek", Tone.Pink) },
            )
        }
        if (unread > 0) {
            if (n++ > 0) RowDivider()
            ListRow("$unread notifikasi belum dibaca", null, onClick = { onTab(Tab.Notif) }, trailing = { StatusChip("Buka", Tone.Blue) })
        }
    }
}

@Composable
private fun AttendanceCard(d: AppData, att: Attendance) {
    FlatCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            val pct = att.pct ?: 0
            RingChart(pct / 100f, if (pct < MIN_ATTENDANCE) Tok.Pink else Tok.Green, Tok.CardMuted, diameter = 72.dp, stroke = 9.dp) {
                Text("$pct%", style = MaterialTheme.typography.titleMedium)
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text("Kehadiran", style = MaterialTheme.typography.titleMedium)
                Text("Hadir ${att.attended} dari ${att.total} sesi", style = MaterialTheme.typography.bodyMedium, color = Tok.Ink3)
            }
        }
        Spacer(Modifier.height(12.dp))
        d.courses.forEach { c ->
            val a = attendanceOf(d.sessionsByCourse[c.id].orEmpty())
            val pct = a.pct
            if (pct != null) {
                Row(Modifier.padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        c.nama, style = MaterialTheme.typography.labelMedium, color = Tok.Ink2,
                        maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.width(120.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    HBar(pct / 100f, if (pct < MIN_ATTENDANCE) Tok.Pink else Tok.Green, Tok.CardMuted, Modifier.weight(1f))
                    Text("$pct%", style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.End, modifier = Modifier.width(44.dp))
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
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (!notifOk) PillButton("Izinkan notifikasi", icon = Icons.Outlined.Notifications, onClick = {
                if (Build.VERSION.SDK_INT >= 33) launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
            })
            if (!batteryOk) PillButton("Atur baterai", icon = Icons.Outlined.BatteryChargingFull, primary = false, onClick = {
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

### `java/id/sinau/ui/AgendaScreen.kt`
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
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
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
            item { EmptyNote("Kosong. Waktu yang pas untuk nyicil tugas atau istirahat.") }
        } else {
            items(entries) { e ->
                AgendaRow(e) {
                    when {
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
    val busy = remember(d, monday) { (0..6).map { entriesOn(monday.plusDays(it.toLong()), d).isNotEmpty() } }
    FlatCard(padding = PaddingValues(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CircleIconButton(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, "Minggu lalu", { onSelect(selected.minusWeeks(1)) })
            Text(
                "${dateLabel(monday)} – ${dateLabel(monday.plusDays(6))}",
                modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center,
            )
            CircleIconButton(Icons.AutoMirrored.Rounded.KeyboardArrowRight, "Minggu depan", { onSelect(selected.plusWeeks(1)) })
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            for (i in 0..6) {
                val day = monday.plusDays(i.toLong())
                val sel = day == selected
                Column(
                    Modifier.weight(1f).clip(RoundedCornerShape(14.dp))
                        .background(if (sel) Tok.Blue else Color.Transparent)
                        .clickable { onSelect(day) }.padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(dayName(day, short = true), style = MaterialTheme.typography.labelMedium, color = if (sel) Color.White else Tok.Ink3)
                    Text(
                        "${day.dayOfMonth}", style = MaterialTheme.typography.titleMedium,
                        color = if (sel) Color.White else Tok.Ink,
                        fontWeight = if (day == today) FontWeight.Bold else FontWeight.Normal,
                    )
                    Spacer(Modifier.height(4.dp))
                    Box(
                        Modifier.size(5.dp).clip(CircleShape)
                            .background(if (!busy[i]) Color.Transparent else if (sel) Color.White else Tok.Blue)
                    )
                }
            }
        }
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
            CircleIconButton(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, "Bulan lalu", { onMonth(month.minusMonths(1)) })
            Text(
                month.format(DateTimeFormatter.ofPattern("MMMM yyyy", idLocale)),
                modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center,
            )
            CircleIconButton(Icons.AutoMirrored.Rounded.KeyboardArrowRight, "Bulan depan", { onMonth(month.plusMonths(1)) })
        }
        Spacer(Modifier.height(12.dp))
        HeatmapCalendar(month, load, marks, selected, today, onSelect)
    }
}

@Composable
private fun AgendaRow(e: AgendaEntry, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        Column(Modifier.width(52.dp).padding(top = 14.dp)) {
            Text(e.start.format(hm), style = MaterialTheme.typography.labelLarge)
            e.end?.let { Text(it.format(hm), style = MaterialTheme.typography.labelMedium, color = Tok.Ink3) }
        }
        FlatCard(Modifier.weight(1f), onClick = onClick, padding = PaddingValues(0.dp)) {
            Row(Modifier.height(IntrinsicSize.Min)) {
                Box(Modifier.width(4.dp).fillMaxHeight().background(e.tone.strong))
                Column(Modifier.padding(14.dp)) {
                    StatusChip(e.kind.label, e.tone)
                    Spacer(Modifier.height(6.dp))
                    Text(e.title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    if (e.subtitle.isNotBlank()) {
                        Text(e.subtitle, style = MaterialTheme.typography.bodyMedium, color = Tok.Ink3, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}
```

### `java/id/sinau/ui/TugasScreen.kt`
```kotlin
package id.sinau.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.text.HtmlCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.sinau.data.Course
import id.sinau.data.Task
import id.sinau.data.etholFileUrl
import id.sinau.data.fileNameOf
import java.time.ZonedDateTime
import kotlin.math.roundToInt

enum class TaskFilter(val label: String) { Belum("Belum"), Terkumpul("Terkumpul"), Dinilai("Dinilai") }

private const val DAY_MS = 86_400_000L

@Composable
fun TugasScreen(vm: AppViewModel, nav: Nav) {
    val d by vm.data.collectAsStateWithLifecycle()
    val now by vm.now.collectAsStateWithLifecycle()
    var filter by rememberSaveable { mutableStateOf(TaskFilter.Belum) }
    val groups = remember(d, now) {
        val nowMs = now.toInstant().toEpochMilli()
        mapOf(
            TaskFilter.Belum to d.tasks
                .filter { it.submittedAt == null && it.grade == null && (it.deadline ?: Long.MAX_VALUE) > nowMs - 30 * DAY_MS }
                .sortedWith(compareBy<Task> { (it.deadline ?: Long.MAX_VALUE) < nowMs }.thenBy { it.deadline ?: Long.MAX_VALUE }),
            TaskFilter.Terkumpul to d.tasks.filter { it.submittedAt != null && it.grade == null }.sortedByDescending { it.submittedAt ?: 0L },
            TaskFilter.Dinilai to d.tasks.filter { it.grade != null }.sortedByDescending { it.deadline ?: 0L },
        )
    }
    val list = groups[filter].orEmpty()

    LazyColumn(
        modifier = Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { ScreenTitle("Tugas", "${groups[TaskFilter.Belum].orEmpty().size} belum dikumpulkan") }
        item {
            Segmented(TaskFilter.entries.map { it to "${it.label} ${groups[it].orEmpty().size}" }, filter, fill = true) { filter = it }
        }
        if (list.isEmpty()) {
            item {
                EmptyNote(
                    when (filter) {
                        TaskFilter.Belum -> "Tidak ada tugas yang menunggu."
                        TaskFilter.Terkumpul -> "Belum ada tugas terkumpul yang menunggu nilai."
                        TaskFilter.Dinilai -> "Belum ada tugas yang dinilai."
                    }
                )
            }
        } else {
            item {
                ListCard {
                    list.forEachIndexed { i, t ->
                        if (i > 0) RowDivider()
                        TaskListRow(t, d.byId[t.courseId], now) { nav.task(t.id) }
                    }
                }
            }
        }
    }
}

@Composable
fun TaskListRow(t: Task, course: Course?, now: ZonedDateTime, onClick: () -> Unit) {
    val nowMs = now.toInstant().toEpochMilli()
    ListRow(t.title, course?.nama, onClick = onClick, trailing = {
        val g = t.grade
        val dl = t.deadline
        when {
            g != null -> StatusChip("Nilai ${g.roundToInt()}", Tone.Blue)
            t.submittedAt != null -> StatusChip("Terkumpul", Tone.Green)
            dl == null -> {}
            dl < nowMs -> StatusChip("Terlewat", Tone.Pink)
            dl - nowMs < 3 * DAY_MS -> StatusChip(shortLeft(now, at(dl)), Tone.Pink)
            else -> StatusChip(dateLabel(at(dl).toLocalDate()), Tone.Neutral)
        }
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
    val desc = remember(t.description) {
        t.description?.let { HtmlCompat.fromHtml(it, HtmlCompat.FROM_HTML_MODE_COMPACT).toString().trim() }.orEmpty()
    }
    val files = remember(t.fileUrls) { t.fileUrls.lines().filter { it.isNotBlank() }.map(::etholFileUrl) }
    val nowMs = now.toInstant().toEpochMilli()
    val webUrl = "https://ethol.pens.ac.id/mahasiswa/matakuliah/${t.courseId}/tugas"

    LazyColumn(
        modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { CircleIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Kembali", nav.pop) }
        item {
            Column {
                Text(
                    c?.nama.orEmpty(), style = MaterialTheme.typography.labelLarge, color = Tok.Blue,
                    modifier = Modifier.clickable { nav.course(t.courseId, CourseTab.Tugas) },
                )
                Spacer(Modifier.height(4.dp))
                Text(t.title, style = MaterialTheme.typography.headlineSmall)
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val dl = t.deadline
                    when {
                        t.grade != null -> StatusChip("Dinilai", Tone.Blue)
                        t.submittedAt != null -> StatusChip("Terkumpul", Tone.Green)
                        dl != null && dl < nowMs -> StatusChip("Terlewat", Tone.Pink)
                        else -> StatusChip("Belum dikumpulkan", Tone.Pink)
                    }
                    Spacer(Modifier.width(8.dp))
                    if (dl != null) {
                        Text("Deadline ${whenText(at(dl), now)}", style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2)
                    }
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
            item { SectionTitle("Lampiran dosen") }
            item {
                ListCard {
                    files.forEachIndexed { i, url ->
                        if (i > 0) RowDivider()
                        FileRow(fileNameOf(url), null, url, "tugas/${t.id}", vm, nav)
                    }
                }
            }
        }
        item { SectionTitle("Kirimanmu") }
        item {
            val sub = t.submittedAt
            if (sub != null) {
                FlatCard(color = Tok.GreenSoft) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.CheckCircle, null, tint = Tok.Green)
                        Spacer(Modifier.width(8.dp))
                        Text("Terkumpul ${whenText(at(sub), now)}", style = MaterialTheme.typography.titleMedium, color = Tok.GreenInk)
                    }
                    t.submissionFile?.let { f ->
                        Spacer(Modifier.height(4.dp))
                        Text(fileNameOf(etholFileUrl(f)), style = MaterialTheme.typography.bodyMedium, color = Tok.GreenInk)
                    }
                }
            } else {
                EmptyNote("Belum ada kiriman.")
            }
        }
        if (t.grade != null || t.lecturerNote != null) {
            item {
                FlatCard(color = Tok.BlueSoft) {
                    t.grade?.let { Text("Nilai ${it.roundToInt()}", style = MaterialTheme.typography.headlineSmall, color = Tok.BlueInk) }
                    t.lecturerNote?.let {
                        Spacer(Modifier.height(4.dp))
                        Text(it, style = MaterialTheme.typography.bodyLarge, color = Tok.BlueInk)
                    }
                }
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                PillButton(
                    if (t.submittedAt != null) "Ganti kiriman di ETHOL" else "Kumpulkan di ETHOL",
                    onClick = { openUrl(ctx, webUrl) }, icon = Icons.Rounded.Upload,
                )
                PillButton("Catatan untuk tugas ini", onClick = { nav.editor(null, t.courseId) }, icon = Icons.Rounded.Edit, primary = false)
                Text(
                    "Kumpul langsung dari app menyusul setelah HAR kumpul tugas tersedia.",
                    style = MaterialTheme.typography.labelMedium, color = Tok.Ink3,
                )
            }
        }
    }
}
```

### `java/id/sinau/ui/MateriScreen.kt`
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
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
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.sinau.data.Materi
import id.sinau.data.isDownloadable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

fun latestMateri(all: List<Materi>, n: Int): List<Materi> {
    val files = all.filter { it.url != null }
    return if (files.any { it.date != null }) files.sortedByDescending { it.date ?: 0L }.take(n)
    else files.takeLast(n).reversed()
}

/** Buka materi: tautan → browser; file → unduh dulu kalau belum ada, lalu PDF di app / lainnya di app lain. */
fun openMaterial(ctx: Context, vm: AppViewModel, nav: Nav, url: String, folder: String, title: String) {
    if (!isDownloadable(url)) { openUrl(ctx, url); return }

Berikut bagian 2 dari update v0.3: lima file sisa, termasuk versi lengkap `MateriScreen.kt` yang terpotong di jawaban sebelumnya.

**Cara pasang:**
1. Buat `update.md`.
2. Tempel jawaban sebelumnya (bagian 1).
3. Tempel jawaban ini tepat di bawahnya.
4. Commit.

`MateriScreen.kt` yang terpotong di bagian 1 akan otomatis tertimpa oleh versi lengkap di bawah. Itu sebabnya ada blok penanda kecil di awal: jangan dihapus.

**Kalau bagian 1 sudah terlanjur di-commit sendiri:** tunggu run Actions-nya selesai (boleh merah), lalu buat `update.md` baru berisi jawaban ini saja.

```text
Sinau v0.3 · bagian 2 dari 2
```

### `java/id/sinau/ui/MateriScreen.kt`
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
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
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.sinau.data.Materi
import id.sinau.data.isDownloadable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

fun latestMateri(all: List<Materi>, n: Int): List<Materi> {
    val files = all.filter { it.url != null }
    return if (files.any { it.date != null }) files.sortedByDescending { it.date ?: 0L }.take(n)
    else files.takeLast(n).reversed()
}

/** Tautan → browser. File → unduh dulu kalau belum ada, lalu PDF dibuka di app, lainnya di app lain. */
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
    Box(
        Modifier.size(40.dp).clip(RoundedCornerShape(10.dp)).background(Tok.CardMuted),
        contentAlignment = Alignment.Center,
    ) { Text(ext, style = MaterialTheme.typography.labelMedium, color = Tok.Ink2) }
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
                busy -> CircularProgressIndicator(Modifier.size(18.dp), color = Tok.Blue, strokeWidth = 2.dp)
                saved -> Icon(Icons.Rounded.CheckCircle, "Tersimpan offline", tint = Tok.Green, modifier = Modifier.size(20.dp))
                isFile -> Icon(Icons.Rounded.Download, "Unduh", tint = Tok.Ink3, modifier = Modifier.size(20.dp))
                url != null -> Icon(Icons.Rounded.Link, "Tautan", tint = Tok.Ink3, modifier = Modifier.size(20.dp))
                else -> {}
            }
        },
    )
}

@Composable
fun MateriScreen(vm: AppViewModel, nav: Nav) {
    val d by vm.data.collectAsStateWithLifecycle()
    val materi by vm.materi.collectAsStateWithLifecycle()
    val syncing by vm.materiSyncing.collectAsStateWithLifecycle()
    val tick by vm.fileTick.collectAsStateWithLifecycle()
    var query by rememberSaveable { mutableStateOf("") }
    val saved = remember(tick, materi) { vm.savedCount() }
    val fileCount = materi.count { it.url != null }
    val latest = remember(materi) { latestMateri(materi, 5) }
    val found = remember(materi, query) {
        if (query.isBlank()) emptyList() else materi.filter { it.title.contains(query, ignoreCase = true) }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            ScreenTitle("Materi", "$fileCount file · $saved tersimpan offline") {
                if (syncing) {
                    Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(Modifier.size(18.dp), color = Tok.Blue, strokeWidth = 2.dp)
                    }
                } else {
                    CircleIconButton(Icons.Rounded.Refresh, "Tarik materi", { vm.refreshMateri() })
                }
            }
        }
        item { SearchField(query, { query = it }, "Cari judul materi…") }
        if (query.isNotBlank()) {
            item {
                if (found.isEmpty()) {
                    EmptyNote("Tidak ada materi yang cocok.")
                } else {
                    ListCard {
                        found.forEachIndexed { i, m ->
                            if (i > 0) RowDivider()
                            FileRow(m.title, d.byId[m.courseId]?.nama, m.url, "materi/${m.courseId}", vm, nav)
                        }
                    }
                }
            }
        } else {
            if (materi.isEmpty()) item { EmptyNote("Belum ada materi tersimpan. Ketuk ↻ untuk menarik dari ETHOL.") }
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
            item { SectionTitle("Per mata kuliah") }
            item {
                ListCard {
                    d.courses.forEachIndexed { i, c ->
                        if (i > 0) RowDivider()
                        val n = materi.count { it.courseId == c.id }
                        ListRow(
                            c.nama, "$n materi",
                            onClick = { nav.course(c.id, CourseTab.Materi) },
                            leading = { Avatar(c.nama) },
                            trailing = { Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = Tok.Ink3) },
                        )
                    }
                }
            }
        }
    }
}

/** Penampil PDF sederhana: halaman dirender satu per satu saat terlihat (ringan untuk Helio G85). */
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
            Text(
                "Buka di app lain", style = MaterialTheme.typography.labelLarge, color = Tok.Blue,
                modifier = Modifier.clip(CircleShape).clickable { openLocalFile(ctx, file) }.padding(8.dp),
            )
        }
        if (renderer == null) {
            Box(Modifier.padding(16.dp)) { EmptyNote("PDF tidak bisa dibuka di sini. Coba \"Buka di app lain\".") }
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
    val shape = RoundedCornerShape(8.dp)
    val img = bmp
    if (img == null) {
        Box(Modifier.fillMaxWidth().aspectRatio(0.707f).clip(shape).background(Tok.Card).border(1.dp, Tok.Line, shape))
    } else {
        Image(
            bitmap = img, contentDescription = "Halaman ${index + 1}",
            modifier = Modifier.fillMaxWidth().clip(shape).border(1.dp, Tok.Line, shape),
        )
    }
}
```

### `java/id/sinau/ui/NotifScreen.kt`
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
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.HowToReg
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.TaskAlt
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
    code == "TUGAS-DINILAI" -> Tone.Blue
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
        modifier = Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { ScreenTitle("Notifikasi", "${notifs.count { it.unread }} belum dibaca") }
        item {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                NotifFilter.entries.forEach { f -> ChoiceChip(f.label, filter == f) { filter = f } }
                ChoiceChip("Belum dibaca", unreadOnly, Tok.PinkSoft) { unreadOnly = !unreadOnly }
            }
        }
        if (shown.isEmpty()) item { EmptyNote("Tidak ada notifikasi.") }
        grouped.forEach { (date, list) ->
            item(key = "h$date") {
                Text(
                    dayHeader(date, now), style = MaterialTheme.typography.labelLarge, color = Tok.Ink3,
                    modifier = Modifier.padding(top = 4.dp),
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
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(Modifier.size(36.dp).clip(CircleShape).background(tone.soft), contentAlignment = Alignment.Center) {
            Icon(n.icon(), null, tint = tone.ink, modifier = Modifier.size(18.dp))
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
            Box(Modifier.padding(top = 6.dp).size(8.dp).clip(CircleShape).background(Tok.Pink))
        }
    }
}
```

### `java/id/sinau/ui/MatkulScreen.kt`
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
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { CircleIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Kembali", nav.pop) }
        item {
            Column {
                Text(c.nama, style = MaterialTheme.typography.headlineSmall)
                Spacer(Modifier.height(4.dp))
                Text(c.dosen, style = MaterialTheme.typography.bodyLarge, color = Tok.Ink2)
                if (info.isNotBlank()) Text(info, style = MaterialTheme.typography.bodyMedium, color = Tok.Ink3)
                Spacer(Modifier.height(12.dp))
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    contact.first?.let { email ->
                        PillButton("Email dosen", onClick = { openUrl(ctx, "mailto:$email") }, icon = Icons.Rounded.Email, primary = false)
                    }
                    contact.second?.let { url ->
                        PillButton("Kelas virtual", onClick = { openUrl(ctx, url) }, icon = Icons.Rounded.Videocam, primary = false)
                    }
                    PillButton(
                        "ETHOL", onClick = { openUrl(ctx, "https://ethol.pens.ac.id/mahasiswa/matakuliah/$courseId") },
                        icon = Icons.Rounded.Language, primary = false,
                    )
                }
            }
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
                if (tasks.isEmpty()) {
                    item { EmptyNote("Belum ada tugas.") }
                } else {
                    item {
                        ListCard {
                            tasks.forEachIndexed { i, t ->
                                if (i > 0) RowDivider()
                                TaskListRow(t, c, now) { nav.task(t.id) }
                            }
                        }
                    }
                }
            }
            CourseTab.Presensi -> item { AttendanceDetail(sessions) }
            CourseTab.Catatan -> {
                item { PillButton("Catatan baru", onClick = { nav.editor(null, courseId) }, icon = Icons.Rounded.Edit) }
                if (courseNotes.isEmpty()) {
                    item { EmptyNote("Belum ada catatan untuk matkul ini.") }
                } else {
                    items(courseNotes, key = { it.id }) { n -> NoteCard(n, d, now) { nav.editor(n.id, null) } }
                }
            }
        }
    }
}

@Composable
private fun AttendanceDetail(sessions: List<Session>) {
    val att = attendanceOf(sessions)
    val pct = att.pct
    FlatCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            RingChart(
                (pct ?: 0) / 100f, if ((pct ?: 100) < MIN_ATTENDANCE) Tok.Pink else Tok.Green,
                Tok.CardMuted, diameter = 84.dp,
            ) { Text(pct?.let { "$it%" } ?: "–", style = MaterialTheme.typography.titleMedium) }
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text("Kehadiran", style = MaterialTheme.typography.titleMedium)
                Text(
                    if (att.total == 0) "Belum ada data. Ketuk ↻ di Beranda." else "Hadir ${att.attended} dari ${att.total} sesi",
                    style = MaterialTheme.typography.bodyMedium, color = Tok.Ink3,
                )
                val missed = att.total - att.attended
                if (missed > 0) Text("$missed sesi tidak tercatat", style = MaterialTheme.typography.bodyMedium, color = Tok.Pink)
            }
        }
        if (sessions.isNotEmpty()) {
            Spacer(Modifier.height(14.dp))
            sessions.chunked(8).forEachIndexed { row, chunk ->
                Row(Modifier.padding(vertical = 3.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    chunk.forEachIndexed { i, s ->
                        Box(
                            Modifier.size(30.dp).clip(CircleShape).background(if (s.attended) Tok.Green else Tok.Pink),
                            contentAlignment = Alignment.Center,
                        ) { Text("${row * 8 + i + 1}", style = MaterialTheme.typography.labelMedium, color = Color.White) }
                    }
                }
            }
            val missedList = sessions.filter { !it.attended }
            if (missedList.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                Text("Tidak tercatat:", style = MaterialTheme.typography.labelLarge, color = Tok.PinkInk)
                missedList.forEach { s ->
                    val t = at(s.time)
                    Text(
                        "• ${dayName(t.toLocalDate())}, ${dateLabel(t.toLocalDate())} ${t.format(hm)}",
                        style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2,
                    )
                }
            }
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
            fill = Tok.BlueMid, highlight = graded.lastIndex, highlightFill = Tok.Blue,
            height = 100.dp, maxValue = 100f, valueText = { it.roundToInt().toString() },
        )
    }
}
```

### `java/id/sinau/ui/BrainScreen.kt`
```kotlin
package id.sinau.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.sinau.data.Note
import java.time.ZonedDateTime

@Composable
fun NotesScreen(vm: AppViewModel, nav: Nav) {
    val notes by vm.notes.collectAsStateWithLifecycle()
    val d by vm.data.collectAsStateWithLifecycle()
    val now by vm.now.collectAsStateWithLifecycle()
    var query by rememberSaveable { mutableStateOf("") }
    val shown = remember(notes, query) {
        if (query.isBlank()) notes
        else notes.filter { it.title.contains(query, ignoreCase = true) || it.body.contains(query, ignoreCase = true) }
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { CircleIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Kembali", nav.pop) }
        item {
            ScreenTitle("Catatan", "${notes.size} catatan") {
                PillButton("Baru", onClick = { nav.editor(null, vm.currentCourseId()) }, icon = Icons.Rounded.Add)
            }
        }
        item { SearchField(query, { query = it }, "Cari catatan…") }
        if (shown.isEmpty()) {
            item {
                EmptyNote(
                    if (notes.isEmpty()) "Belum ada catatan. Saat jam kuliah, catatan baru otomatis ditandai ke matkul yang sedang berlangsung."
                    else "Tidak ada yang cocok."
                )
            }
        } else {
            items(shown, key = { it.id }) { n -> NoteCard(n, d, now) { nav.editor(n.id, null) } }
        }
    }
}

@Composable
fun NoteCard(n: Note, d: AppData, now: ZonedDateTime, onClick: () -> Unit) {
    val course = n.courseId?.let { d.byId[it] }
    FlatCard(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            StatusChip(course?.nama ?: "Umum", if (course != null) Tone.Blue else Tone.Neutral, Modifier.weight(1f, fill = false))
            Spacer(Modifier.weight(1f))
            Text(agoText(n.updatedAt, now), style = MaterialTheme.typography.labelMedium, color = Tok.Ink3)
        }
        Spacer(Modifier.height(8.dp))
        val firstLine = n.body.lineSequence().firstOrNull { it.isNotBlank() }.orEmpty()
        val title = n.title.ifBlank { firstLine }.ifBlank { "Tanpa judul" }
        Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
        val snippet = if (n.title.isBlank()) n.body.substringAfter(firstLine).trim() else n.body.trim()
        if (snippet.isNotBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(snippet, style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2, maxLines = 3, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
fun NoteEditorScreen(vm: AppViewModel, noteId: Long?, initialCourse: Int?, onClose: () -> Unit) {
    val d by vm.data.collectAsStateWithLifecycle()
    val existing = remember(noteId) { noteId?.let { id -> vm.notes.value.firstOrNull { it.id == id } } }
    var title by rememberSaveable { mutableStateOf(existing?.title.orEmpty()) }
    var body by rememberSaveable { mutableStateOf(existing?.body.orEmpty()) }
    var courseId by rememberSaveable { mutableStateOf(existing?.courseId ?: initialCourse) }
    val createdAt = remember { existing?.createdAt ?: System.currentTimeMillis() }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { if (existing == null) focus.requestFocus() }

    val saveAndClose: () -> Unit = {
        val empty = title.isBlank() && body.isBlank()
        if (empty && existing != null) {
            vm.deleteNote(existing.id)
        } else if (!empty) {
            val changed = existing == null || existing.title != title || existing.body != body || existing.courseId != courseId
            if (changed) vm.saveNote(
                Note(
                    id = existing?.id ?: 0L, courseId = courseId, title = title.trim(), body = body.trimEnd(),
                    createdAt = createdAt, updatedAt = System.currentTimeMillis(),
                )
            )
        }
        onClose()
    }
    BackHandler(onBack = saveAndClose)

    Column(Modifier.fillMaxSize().background(Tok.Card).statusBarsPadding().navigationBarsPadding().imePadding()) {
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            CircleIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Simpan dan kembali", saveAndClose)
            Spacer(Modifier.weight(1f))
            if (existing != null) {
                CircleIconButton(Icons.Rounded.Delete, "Hapus catatan", { vm.deleteNote(existing.id); onClose() }, tint = Tok.Pink)
                Spacer(Modifier.width(8.dp))
            }
            PillButton("Simpan", onClick = saveAndClose, icon = Icons.Rounded.Check)
        }
        Row(
            Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            ChoiceChip("Umum", courseId == null) { courseId = null }
            d.courses.forEach { c -> ChoiceChip(c.nama, courseId == c.id) { courseId = c.id } }
        }
        if (existing == null && initialCourse != null && courseId == initialCourse) {
            Text(
                "Otomatis ditandai ke kuliah yang sedang berlangsung",
                style = MaterialTheme.typography.labelMedium, color = Tok.Ink3,
                modifier = Modifier.padding(start = 20.dp, top = 8.dp),
            )
        }
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(20.dp)) {
            PlainField(title, { title = it }, "Judul", MaterialTheme.typography.headlineSmall)
            Spacer(Modifier.height(12.dp))
            PlainField(
                body, { body = it }, "Tulis apa saja: poin dosen, ide, pertanyaan…",
                MaterialTheme.typography.bodyLarge, Modifier.fillMaxWidth().focusRequester(focus),
            )
        }
    }
}

@Composable
private fun PlainField(
    value: String,
    onChange: (String) -> Unit,
    placeholder: String,
    style: TextStyle,
    modifier: Modifier = Modifier.fillMaxWidth(),
) {
    BasicTextField(
        value = value, onValueChange = onChange, modifier = modifier,
        textStyle = style.copy(color = Tok.Ink), cursorBrush = SolidColor(Tok.Blue),
        decorationBox = { inner ->
            Box {
                if (value.isEmpty()) Text(placeholder, style = style, color = Tok.Ink3)
                inner()
            }
        },
    )
}
```

### `java/id/sinau/ui/Root.kt`
```kotlin
package id.sinau.ui

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import id.sinau.container
import kotlinx.coroutines.delay

sealed interface Route {
    data class CoursePage(val id: Int, val tab: CourseTab) : Route
    data class TaskDetail(val id: Int) : Route
    data class Pdf(val path: String, val title: String) : Route
    data object Notes : Route
    data class Editor(val noteId: Long?, val courseId: Int?) : Route
}

class Nav(private val push: (Route) -> Unit, val pop: () -> Unit) {
    fun course(id: Int, tab: CourseTab = CourseTab.Materi) = push(Route.CoursePage(id, tab))
    fun task(id: Int) = push(Route.TaskDetail(id))
    fun pdf(path: String, title: String) = push(Route.Pdf(path, title))
    fun notes() = push(Route.Notes)
    fun editor(noteId: Long?, courseId: Int?) = push(Route.Editor(noteId, courseId))
}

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
    val vm: AppViewModel = viewModel { AppViewModel(ctx.container.repo, ctx.applicationContext) }
    var tab by rememberSaveable { mutableStateOf(Tab.Beranda) }
    val stack = remember { mutableStateListOf<Route>() }
    val nav = remember { Nav(push = { stack.add(it) }, pop = { if (stack.isNotEmpty()) stack.removeAt(stack.lastIndex) }) }
    val expired by vm.expired.collectAsStateWithLifecycle()
    val message by vm.message.collectAsStateWithLifecycle()
    val notifs by vm.notifs.collectAsStateWithLifecycle()
    val lifecycle = LocalLifecycleOwner.current.lifecycle

    LaunchedEffect(Unit) { vm.refreshIfStale() }
    // Selama app terlihat: cek presensi tiap 2 menit (hanya kalau ada kuliah yang sedang berjalan).
    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) { vm.checkPresensi(); delay(120_000) }
        }
    }
    LaunchedEffect(expired) {
        if (expired) { vm.expired.value = false; onSessionExpired() }
    }
    LaunchedEffect(message) {
        message?.let { Toast.makeText(ctx, it, Toast.LENGTH_SHORT).show(); vm.message.value = null }
    }
    BackHandler(enabled = stack.isNotEmpty() && stack.last() !is Route.Editor) { nav.pop() }

    Column(Modifier.fillMaxSize().background(Tok.Paper)) {
        Box(Modifier.weight(1f)) {
            when (val top = stack.lastOrNull()) {
                null -> when (tab) {
                    Tab.Beranda -> HomeScreen(vm, nav) { tab = it }
                    Tab.Agenda -> AgendaScreen(vm, nav)
                    Tab.Tugas -> TugasScreen(vm, nav)
                    Tab.Materi -> MateriScreen(vm, nav)
                    Tab.Notif -> NotifScreen(vm, nav)
                }
                is Route.CoursePage -> key(top) { CourseScreen(vm, nav, top.id, top.tab) }
                is Route.TaskDetail -> key(top) { TaskDetailScreen(vm, nav, top.id) }
                is Route.Pdf -> key(top) { PdfViewerScreen(top.path, top.title, nav.pop) }
                Route.Notes -> NotesScreen(vm, nav)
                is Route.Editor -> key(top) { NoteEditorScreen(vm, top.noteId, top.courseId, onClose = nav.pop) }
            }
        }
        if (stack.isEmpty()) BottomBar(tab, notifs.count { it.unread }) { tab = it }
    }
}
```

Dengan dua bagian ini, update v0.3 lengkap. Setelah ini daftar iterasi tinggal satu update terakhir, yang isinya:
- **Butuh HAR dulu:** presensi dan kumpul tugas langsung dari app.
- **Bisa langsung:** widget, tile Quick Settings, dan sinkron kalender.
- **Opsional, butuh API key:** transkrip dan AI.

Kalau build gagal, tempel log langkah yang merah di Actions ke sini. Kalau daftar materi tampil aneh, tempel satu respons `/api/materi`.
