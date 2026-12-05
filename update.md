Iterasi v0.2 sudah siap. Isinya:

- **Tampilan full pastel.** Latar krem, kartu pastel per mata kuliah, nav pill lilac, dan tidak ada lagi blok gelap. Tetap tanpa bayangan.
- **6 grafik:**
  1. Beban minggu ini (bar chart per hari).
  2. Ring kehadiran.
  3. Kehadiran per matkul (bar horizontal).
  4. Heatmap kalender bulanan.
  5. Titik riwayat sesi (hadir / tidak tercatat).
  6. Nilai tugas.
- **Tab Agenda:** strip minggu atau heatmap bulan, plus timeline harian gabungan kuliah, deadline, dan ujian.
- **Tab Matkul:** rekap kehadiran dari riwayat presensi ETHOL. Halaman detail tiap matkul berisi email dosen, link kelas virtual, semua tugas, nilai, dan catatan.
- **Tab Brain:** catatan dengan pencarian dan filter matkul.
- **Tombol (＋) tangkap cepat:** langsung membuka editor dengan keyboard siap. Kalau dipakai saat jam kuliah, catatan otomatis ditandai ke matkul yang sedang berlangsung.

Belum ada di iterasi ini: AI, transkrip, widget, sinkron ke kalender HP, kumpul tugas, dan tombol Hadir.

## Cara pasang (mulai sekarang cukup 1 langkah per update)

**Sekali saja:**
1. Buat file `apply_update.py` di repo dengan isi di bawah.
2. Ganti isi `.github/workflows/build.yml` dengan versi baru di bawah.

**Setiap update, termasuk yang ini:**
- Buat file `update.md` di repo, lalu tempel **seluruh jawaban ini** (pakai tombol Copy).
- Commit.

Actions akan menerapkan semua file, menghapus `update.md`, mem-build, lalu APK baru muncul di Releases. Pasang menimpa versi lama.

Kalau Jalur A dari jawaban sebelumnya belum kamu jalankan (`sinau.md` + `build_project.py`), buat juga dua file itu. Workflow baru ini menangani keduanya sekaligus.

Catatan: database lokal naik ke versi 2. Cache data ETHOL di HP akan dikosongkan sekali, lalu otomatis disinkron ulang. Catatan Brain baru ada mulai versi ini, dan update berikutnya akan memakai migrasi supaya catatanmu tidak pernah terhapus.

### `apply_update.py`
```python
#!/usr/bin/env python3
"""Terapkan file-file dari update.md (jawaban Claude) ke repo, lalu hapus update.md."""
import re
import sys
from pathlib import Path

SRC = Path(sys.argv[1] if len(sys.argv) > 1 else "update.md")
md = SRC.read_text(encoding="utf-8").replace("\r\n", "\n")
pattern = r"^#{2,4}[ \t]+`([^`]+)`[^\n]*\n+```[^\n]*\n(.*?)\n```"

written = []
for path, body in re.findall(pattern, md, re.M | re.S):
    path = path.strip()
    if path.startswith("java/"):
        path = "app/src/main/" + path
    p = Path(path)
    if p.is_absolute() or ".." in p.parts or path.startswith(".github/"):
        print(f"  lewati {path}")
        continue
    p.parent.mkdir(parents=True, exist_ok=True)
    p.write_text(body.rstrip() + "\n", encoding="utf-8")
    written.append(path)

if not written:
    sys.exit("Tidak ada file di update.md. Salin jawaban Claude pakai tombol Copy.")

# Kalau font belum terpasang, pakai font sistem supaya build tetap jalan
theme = Path("app/src/main/java/id/sinau/ui/Theme.kt")
if theme.exists() and not Path("app/src/main/res/font/plus_jakarta_sans_regular.ttf").exists():
    t = re.sub(r"val Jakarta = FontFamily\(.*?\n\)", "val Jakarta = FontFamily.Default",
               theme.read_text(encoding="utf-8"), flags=re.S)
    theme.write_text(t, encoding="utf-8")

SRC.unlink()
print(f"✓ {len(written)} file diperbarui:")
for w in written:
    print("  " + w)
```

### `.github/workflows/build.yml`
```yaml
name: Build APK

on:
  push:
    branches: [main]
  workflow_dispatch:

permissions:
  contents: write

concurrency:
  group: build
  cancel-in-progress: true

jobs:
  build:
    runs-on: ubuntu-latest
    steps:
      - uses: actions/checkout@v4

      - uses: actions/setup-java@v4
        with:
          distribution: temurin
          java-version: "17"

      - name: Siapkan git
        run: |
          git config user.name "sinau-bot"
          git config user.email "sinau-bot@users.noreply.github.com"

      - name: Rakit proyek (sekali saja)
        run: |
          if [ ! -f app/build.gradle.kts ]; then
            python3 build_project.py sinau.md
            git add -A && git commit -m "Rakit proyek Sinau" && git push
          fi

      - name: Terapkan update.md (kalau ada)
        run: |
          if [ -f update.md ]; then
            python3 apply_update.py update.md
            git add -A && git commit -m "Terapkan update" && git push
          fi

      - uses: gradle/actions/setup-gradle@v4
        with:
          gradle-version: "8.11.1"

      - name: Build APK
        run: gradle assembleDebug

      - name: Terbitkan APK ke Releases
        env:
          GH_TOKEN: ${{ github.token }}
        run: |
          cp app/build/outputs/apk/debug/app-debug.apk sinau-${{ github.run_number }}.apk
          gh release create "build-${{ github.run_number }}" sinau-${{ github.run_number }}.apk \
            --title "Sinau build ${{ github.run_number }}" \
            --notes "Build otomatis dari commit ${{ github.sha }}"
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
@Serializable data class SesiDosenDto(val key: String = "", val waktu: String = "")
@Serializable data class RiwayatDto(val key: String = "", val tanggal: String = "")
@Serializable data class DosenEmailDto(val nama: String = "", val email: String? = null)
@Serializable data class ConferenceDto(val url: String? = null)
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
/** Satu sesi presensi yang dibuka dosen; attended = key-nya ada di riwayat presensimu. */
@Entity(primaryKeys = ["courseId", "key"])
data class Session(val courseId: Int, val key: String, val time: Long, val attended: Boolean)
/** Catatan milikmu (data pribadi, bukan cache: jangan pernah dihapus saat migrasi). */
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

    @Upsert abstract suspend fun upsertTasks(x: List<Task>)
    @Query("DELETE FROM Task WHERE courseId = :courseId AND id NOT IN (:keep)")
    abstract suspend fun pruneTasks(courseId: Int, keep: List<Int>)
    @Query("SELECT * FROM Task ORDER BY deadline") abstract fun tasks(): Flow<List<Task>>

    @Upsert abstract suspend fun upsertExams(x: List<Exam>)
    @Query("SELECT * FROM Exam ORDER BY start") abstract fun exams(): Flow<List<Exam>>

    @Insert(onConflict = OnConflictStrategy.IGNORE) abstract suspend fun insertNotifs(x: List<Notif>): List<Long>
    @Query("SELECT COUNT(*) FROM Notif") abstract suspend fun notifCount(): Int

    @Query("DELETE FROM Session WHERE courseId = :courseId") abstract suspend fun clearSessions(courseId: Int)
    @Insert(onConflict = OnConflictStrategy.REPLACE) abstract suspend fun insertSessions(x: List<Session>)
    @Transaction open suspend fun replaceSessions(courseId: Int, x: List<Session>) {
        clearSessions(courseId); insertSessions(x)
    }
    @Query("SELECT * FROM Session ORDER BY time") abstract fun sessions(): Flow<List<Session>>

    @Query("SELECT * FROM Note ORDER BY updatedAt DESC") abstract fun notes(): Flow<List<Note>>
    @Insert(onConflict = OnConflictStrategy.REPLACE) abstract suspend fun saveNote(n: Note): Long
    @Query("DELETE FROM Note WHERE id = :id") abstract suspend fun deleteNote(id: Long)
}

@Database(
    entities = [Course::class, Slot::class, Task::class, Exam::class, Notif::class, Session::class, Note::class],
    version = 2,
    exportSchema = false,
)
abstract class SinauDb : RoomDatabase() {
    abstract fun dao(): SinauDao

    companion object {
        @Volatile private var instance: SinauDb? = null
        // v1 → v2 hanya cache ETHOL, aman dihapus. Mulai v3 WAJIB pakai Migration agar Note tidak hilang.
        fun get(ctx: Context): SinauDb = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(ctx, SinauDb::class.java, "sinau.db")
                .fallbackToDestructiveMigrationFrom(1)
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
    val sessions = dao.sessions()
    val notes = dao.notes()

    val userName: String get() = prefs.getString("nama", "").orEmpty()
    val lastSync: Long get() = prefs.getLong("lastSync", 0L)

    suspend fun hasData() = dao.courseCount() > 0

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

    /** Email dosen & link kelas virtual, diambil saat halaman matkul dibuka. */
    suspend fun lecturerContact(c: Course): Pair<String?, String?> = coroutineScope {
        val d = c.nomorDosen ?: return@coroutineScope (null to null)
        val email = async { runCatching { api.dosenEmail(d).firstOrNull()?.email }.getOrNull() }
        val conf = async { runCatching { api.conference(d).url }.getOrNull() }
        email.await() to conf.await()
    }

    suspend fun saveNote(n: Note): Long = dao.saveNote(n)
    suspend fun deleteNote(id: Long) = dao.deleteNote(id)

    suspend fun checkNotifs(): List<Notif> {
        val count = api.belumBaca().jumlah
        if (count == prefs.getInt("unread", -1)) return emptyList()
        prefs.edit { putInt("unread", count) }
        val firstRun = dao.notifCount() == 0
        val items = api.notifikasi().map { it.toEntity() }
        val ids = dao.insertNotifs(items)
        if (firstRun) return emptyList()
        return items.filterIndexed { i, _ -> ids[i] != -1L }
    }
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
)

private fun UjianDto.toEntity() = Exam(
    id = ujian.nomor, courseId = nomor, jenis = jenis,
    start = ujian.mulai.wib(), end = ujian.selesai.wib(), room = ruang.nama, url = server.url,
)

private fun NotifDto.toEntity() = Notif(
    id = idNotifikasi, code = kodeNotifikasi, text = keterangan,
    urlWeb = urlWeb, related = dataTerkait, createdAt = iso(createdAt),
)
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

/** Token warna pastel. Tanpa bayangan: hierarki dari beda warna, bukan elevasi. */
object Tok {
    val Paper = Color(0xFFF3EEE6)      // krem pastel (latar)
    val Card = Color(0xFFFFFFFF)
    val CardMuted = Color(0xFFEAE3D9)  // track grafik, chip netral
    val Ink = Color(0xFF231F2B)
    val Ink2 = Color(0xFF57516A)
    val Ink3 = Color(0xFF7A7387)
    val Line = Color(0xFFE2DACE)

    val Lilac = Color(0xFFE3DAFF);  val LilacDeep = Color(0xFFC4B3FF)
    val Butter = Color(0xFFFFEDB0); val ButterDeep = Color(0xFFFFD86B)
    val Mint = Color(0xFFCFF2E0);   val MintDeep = Color(0xFF8FDDB6)
    val Blush = Color(0xFFFFD9E6);  val BlushDeep = Color(0xFFFFA9C6)
    val Sky = Color(0xFFD6E9FF);    val SkyDeep = Color(0xFF9FCBFF)
    val Peach = Color(0xFFFFDCC7);  val PeachDeep = Color(0xFFFFB98F)

    val Alert = Color(0xFFFF6B6B)
    val NavBg = Color(0xFFD9CCFF)
    val NavIdle = Color(0xFF6E6488)
}

/** Satu MK = satu keluarga warna di semua layar. soft: kartu, deep: grafik & blok, ink: teks aksen. */
data class CourseColor(val soft: Color, val deep: Color, val ink: Color)

val CoursePalette = listOf(
    CourseColor(Color(0xFFFFD9D3), Color(0xFFFFB1A6), Color(0xFF7A2E25)), // coral
    CourseColor(Color(0xFFFFEDB0), Color(0xFFFFD86B), Color(0xFF6B5200)), // butter
    CourseColor(Color(0xFFD6E9FF), Color(0xFF9FCBFF), Color(0xFF1F4A80)), // sky
    CourseColor(Color(0xFFCFF2E0), Color(0xFF8FDDB6), Color(0xFF1D5C3E)), // mint
    CourseColor(Color(0xFFE3DAFF), Color(0xFFC4B3FF), Color(0xFF45328C)), // lilac
    CourseColor(Color(0xFFFFDCC7), Color(0xFFFFB98F), Color(0xFF7A3E12)), // peach
    CourseColor(Color(0xFFFFD9E6), Color(0xFFFFA9C6), Color(0xFF7D2448)), // blush
    CourseColor(Color(0xFFCDF3F3), Color(0xFF8EE0E2), Color(0xFF155A5C)), // aqua
    CourseColor(Color(0xFFE6F5C4), Color(0xFFC6E98A), Color(0xFF45560F)), // lime
    CourseColor(Color(0xFFF1E4D3), Color(0xFFE0C7A5), Color(0xFF5A4127)), // pasir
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
            surfaceTint = Color.Transparent,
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material.icons.rounded.Add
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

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
        modifier.clip(CircleShape).background(if (dark) Tok.Ink else Tok.Card)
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
fun ChoiceChip(text: String, selected: Boolean, color: Color = Tok.LilacDeep, onClick: () -> Unit) {
    Text(
        text, style = MaterialTheme.typography.labelLarge, color = Tok.Ink, maxLines = 1,
        modifier = Modifier.clip(CircleShape).background(if (selected) color else Tok.Card)
            .clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 8.dp),
    )
}

@Composable
fun SectionTitle(text: String, trailing: String? = null) {
    Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
        if (trailing != null) Tag(trailing, Tok.LilacDeep, Tok.Ink)
    }
}

@Composable
fun ScreenTitle(title: String, subtitle: String? = null) {
    Column(Modifier.fillMaxWidth().padding(top = 8.dp)) {
        Text(title, style = MaterialTheme.typography.displayLarge)
        if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = Tok.Ink3)
    }
}

@Composable
fun CircleIconButton(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit,
    bg: Color = Tok.Card,
    tint: Color = Tok.Ink,
) {
    Box(
        Modifier.size(44.dp).clip(CircleShape).background(bg).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, description, tint = tint, modifier = Modifier.size(22.dp)) }
}

@Composable
fun <T> Segmented(options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit) {
    Row(
        Modifier.clip(CircleShape).background(Tok.CardMuted).padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        options.forEach { (value, label) ->
            Text(
                label, style = MaterialTheme.typography.labelLarge, color = Tok.Ink,
                modifier = Modifier.clip(CircleShape)
                    .background(if (value == selected) Tok.ButterDeep else Color.Transparent)
                    .clickable { onSelect(value) }
                    .padding(horizontal = 18.dp, vertical = 8.dp),
            )
        }
    }
}

@Composable
fun SearchField(value: String, onChange: (String) -> Unit, placeholder: String) {
    Row(
        Modifier.fillMaxWidth().clip(CircleShape).background(Tok.Card).padding(horizontal = 16.dp, vertical = 12.dp),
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
    FlatCard(color = Tok.CardMuted) {
        Text(text, style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2)
    }
}

enum class Tab(val label: String, val icon: ImageVector) {
    Today("Hari ini", Icons.Outlined.WbSunny),
    Agenda("Agenda", Icons.Outlined.CalendarMonth),
    Matkul("Matkul", Icons.Outlined.School),
    Brain("Brain", Icons.Outlined.Lightbulb),
}

/** Nav pill lilac mengambang; terlihat "melayang" karena kontras warna, bukan bayangan. */
@Composable
fun FloatingNav(current: Tab, onSelect: (Tab) -> Unit, onCapture: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier.clip(CircleShape).background(Tok.NavBg).padding(6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Tab.entries.forEachIndexed { i, tab ->
            if (i == 2) {
                Box(
                    Modifier.size(52.dp).clip(CircleShape).background(Tok.ButterDeep).clickable(onClick = onCapture),
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Rounded.Add, "Tangkap cepat", tint = Tok.Ink, modifier = Modifier.size(26.dp)) }
            }
            val sel = tab == current
            Box(
                Modifier.size(52.dp).clip(CircleShape)
                    .background(if (sel) Tok.Card else Color.Transparent)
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

/** Bar chart vertikal: track pastel + isi membulat. */
@Composable
fun BarChart(
    values: List<Float>,
    labels: List<String>,
    fill: Color,
    modifier: Modifier = Modifier,
    highlight: Int? = null,
    highlightFill: Color = Tok.LilacDeep,
    track: Color = Tok.CardMuted,
    height: Dp = 120.dp,
    maxValue: Float? = null,
    valueText: (Float) -> String = { if (it == 0f) "" else it.toInt().toString() },
) {
    val max = (maxValue ?: values.maxOrNull() ?: 0f).coerceAtLeast(1f)
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        values.forEachIndexed { i, v ->
            val hi = i == highlight
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(valueText(v), style = MaterialTheme.typography.labelMedium, color = if (hi) Tok.Ink else Tok.Ink2)
                Spacer(Modifier.height(4.dp))
                Box(
                    Modifier.fillMaxWidth().height(height).clip(RoundedCornerShape(14.dp)).background(track),
                    contentAlignment = Alignment.BottomCenter,
                ) {
                    if (v > 0f) Box(
                        Modifier.fillMaxWidth().fillMaxHeight((v / max).coerceIn(0.08f, 1f))
                            .clip(RoundedCornerShape(14.dp)).background(if (hi) highlightFill else fill)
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
    diameter: Dp = 96.dp,
    stroke: Dp = 12.dp,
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
fun HBar(fraction: Float, fill: Color, track: Color, modifier: Modifier = Modifier, height: Dp = 10.dp) {
    Box(modifier.fillMaxWidth().height(height).clip(CircleShape).background(track)) {
        Box(Modifier.fillMaxHeight().fillMaxWidth(fraction.coerceIn(0f, 1f)).clip(CircleShape).background(fill))
    }
}

fun loadColor(n: Int): Color = when {
    n <= 0 -> Tok.CardMuted
    n <= 2 -> Tok.Sky
    n <= 4 -> Tok.MintDeep
    else -> Tok.BlushDeep
}

/** Kalender heatmap ala referensi "Activity": warna = seberapa padat harinya. */
@Composable
fun HeatmapCalendar(
    month: YearMonth,
    load: Map<LocalDate, Int>,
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
                                Text(
                                    "${day.dayOfMonth}", style = MaterialTheme.typography.labelLarge, color = Tok.Ink,
                                    fontWeight = if (day == today) FontWeight.Bold else FontWeight.Normal,
                                )
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(2.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            listOf("Sepi" to 0, "Ringan" to 1, "Sedang" to 3, "Padat" to 5).forEach { (label, n) ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(10.dp).clip(CircleShape).background(loadColor(n)))
                    Spacer(Modifier.width(4.dp))
                    Text(label, style = MaterialTheme.typography.labelMedium, color = Tok.Ink2)
                }
            }
        }
    }
}
```

### `java/id/sinau/ui/Format.kt`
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
```

### `java/id/sinau/ui/AppViewModel.kt`
```kotlin
package id.sinau.ui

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
import kotlinx.coroutines.launch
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

/** Satu ViewModel untuk semua layar: data dari Room (offline-first), sinkron ke ETHOL di belakang. */
class AppViewModel(private val repo: Repository) : ViewModel() {
    val now = MutableStateFlow(ZonedDateTime.now(WIB))
    val syncing = MutableStateFlow(false)
    val message = MutableStateFlow<String?>(null)
    val expired = MutableStateFlow(false)
    val lastSync = MutableStateFlow(repo.lastSync)

    val data: StateFlow<AppData> =
        combine(repo.courses, repo.slots, repo.tasks, repo.exams, repo.sessions) { c, s, t, e, ss ->
            AppData(c, s, t, e, ss)
        }.stateIn(viewModelScope, SharingStarted.Eagerly, AppData())

    val notes: StateFlow<List<Note>> = repo.notes.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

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

    fun refresh(forceAttendance: Boolean = false) {
        if (syncing.value) return
        viewModelScope.launch {
            syncing.value = true
            message.value = null
            try {
                repo.syncAll()
                runCatching { repo.syncAttendance(force = forceAttendance) }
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

    suspend fun contact(c: Course): Pair<String?, String?> = repo.lecturerContact(c)

    fun saveNote(n: Note): Job = viewModelScope.launch { repo.saveNote(n) }
    fun deleteNote(id: Long): Job = viewModelScope.launch { repo.deleteNote(id) }

    /** Kuliah yang sedang/baru saja/akan segera berlangsung → tag otomatis untuk tangkap cepat. */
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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.sinau.data.Course
import id.sinau.data.Exam
import id.sinau.data.Task
import java.time.DayOfWeek
import java.time.Duration
import java.time.ZonedDateTime
import java.time.temporal.TemporalAdjusters

private data class TaskItem(val task: Task, val course: Course?)
private data class ExamItem(val exam: Exam, val course: Course?)
private data class TodayState(
    val brief: AnnotatedString,
    val next: ClassItem?,
    val ongoing: Boolean,
    val pending: List<TaskItem>,
    val exams: List<ExamItem>,
    val attendance: Attendance,
    val week: List<Float>,
    val todayIndex: Int,
)

private val weekLabels = listOf("Sen", "Sel", "Rab", "Kam", "Jum", "Sab", "Min")

private fun buildToday(d: AppData, now: ZonedDateTime, name: String): TodayState {
    val nowMs = now.toInstant().toEpochMilli()
    val (next, ongoing) = nextClass(d.slots, d.byId, now)
    val leftToday = classesOn(now.toLocalDate(), d.slots, d.byId).count { it.end.isAfter(now) }
    val pending = d.tasks.filter { it.submittedAt == null && (it.deadline ?: 0L) > nowMs }
        .sortedBy { it.deadline }.map { TaskItem(it, d.byId[it.courseId]) }
    val exams = d.exams.filter { (it.end ?: it.start ?: 0L) > nowMs }
        .sortedBy { it.start }.take(6).map { ExamItem(it, d.byId[it.courseId]) }
    val monday = now.toLocalDate().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    val week = (0..6).map { loadOn(monday.plusDays(it.toLong()), d).toFloat() }

    val strong = SpanStyle(color = Tok.Ink)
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
            append(" ${whenText(at(first.task.deadline!!), now)}. ")
        }
        exams.firstOrNull()?.let { e ->
            val s = e.exam.start
            if (s != null && s - nowMs < 7L * 24 * 3_600_000) {
                append(if (e.exam.jenis == 2) "UAS berikutnya " else "UTS berikutnya ")
                withStyle(strong) { append(whenText(at(s), now)) }
                append(": ${e.course?.nama ?: "-"}.")
            }
        }
    }
    return TodayState(brief, next, ongoing, pending, exams, attendanceOf(d.sessions), week, now.dayOfWeek.value - 1)
}

@Composable
fun TodayScreen(vm: AppViewModel) {
    val d by vm.data.collectAsStateWithLifecycle()
    val now by vm.now.collectAsStateWithLifecycle()
    val syncing by vm.syncing.collectAsStateWithLifecycle()
    val message by vm.message.collectAsStateWithLifecycle()
    val lastSync by vm.lastSync.collectAsStateWithLifecycle()
    val s = remember(d, now) { buildToday(d, now, vm.userName) }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(Tok.Paper).statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item { Header(now, syncing, lastSync) { vm.refresh() } }
        message?.let { m -> item { Tag(m, Tok.Blush, Tok.Ink) } }
        item { SetupCard() }
        item { BriefCard(s.brief) }
        s.next?.let { n -> item { NextClassCard(n, s.ongoing, now) } }
        item { StatsRow(s, now) }
        item { WeekLoadCard(s) }
        item { SectionTitle("Belum dikumpulkan", s.pending.size.takeIf { it > 0 }?.toString()) }
        item {
            if (s.pending.isEmpty()) EmptyNote("Tidak ada tugas yang menunggu.")
            else TaskStack(s.pending, now)
        }
        if (s.exams.isNotEmpty()) {
            item { SectionTitle("Ujian terdekat") }
            items(s.exams, key = { it.exam.id }) { ExamRow(it, now) }
        }
    }
}

@Composable
private fun Header(now: ZonedDateTime, syncing: Boolean, lastSync: Long, onRefresh: () -> Unit) {
    Column(Modifier.padding(top = 8.dp)) {
        Row(verticalAlignment = Alignment.Top) {
            Text("Hari ini", style = MaterialTheme.typography.displayLarge, modifier = Modifier.weight(1f))
            Column(horizontalAlignment = Alignment.End, modifier = Modifier.padding(top = 6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(7.dp).clip(CircleShape).background(Tok.Alert))
                    Spacer(Modifier.width(6.dp))
                    Text(dateLabel(now.toLocalDate()), style = MaterialTheme.typography.titleMedium)
                }
                Text(dayName(now.toLocalDate()), style = MaterialTheme.typography.bodyMedium, color = Tok.Ink3)
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            val label = when {
                syncing -> "Menyinkronkan…"
                lastSync == 0L -> "Belum disinkron"
                else -> "Disinkron ${agoText(lastSync, now)}"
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

@Composable
private fun BriefCard(text: AnnotatedString) {
    FlatCard(color = Tok.Lilac, padding = PaddingValues(22.dp)) {
        Text(text, style = MaterialTheme.typography.headlineSmall, color = Tok.Ink2)
        Spacer(Modifier.height(14.dp))
        Text("Dirangkum dari jadwal, tugas & ujian ETHOL", style = MaterialTheme.typography.labelMedium, color = Tok.Ink2)
    }
}

@Composable
private fun NextClassCard(n: ClassItem, ongoing: Boolean, now: ZonedDateTime) {
    val ctx = LocalContext.current
    val cc = courseColor(n.course.colorIndex)
    FlatCard(color = cc.soft, onClick = { openUrl(ctx, "https://ethol.pens.ac.id/mahasiswa/matakuliah/${n.course.id}") }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Tag(if (ongoing) "Sedang berlangsung" else "Kuliah berikutnya", cc.deep, Tok.Ink)
            Spacer(Modifier.weight(1f))
            Text(
                if (ongoing) "selesai ${countdown(now, n.end)}" else countdown(now, n.start),
                style = MaterialTheme.typography.labelLarge, color = cc.ink,
            )
        }
        Spacer(Modifier.height(14.dp))
        Text(n.course.nama, style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(2.dp))
        Text(
            "${dayLabel(n.start, now)} · ${n.start.format(hm)}–${n.end.format(hm)}",
            style = MaterialTheme.typography.bodyLarge, color = cc.ink,
        )
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            n.slot.room?.let { Tag(it, Tok.Card, cc.ink) }
            Tag(n.course.dosen, Tok.Card, cc.ink, Modifier.weight(1f, fill = false))
        }
    }
}

@Composable
private fun StatsRow(s: TodayState, now: ZonedDateTime) {
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        FlatCard(Modifier.weight(1f).fillMaxHeight(), color = Tok.Mint) {
            Text("Kehadiran", style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.height(10.dp))
            val pct = s.attendance.pct
            RingChart((pct ?: 0) / 100f, Tok.MintDeep, Tok.Card, diameter = 84.dp, stroke = 10.dp) {
                Text(pct?.let { "$it%" } ?: "–", style = MaterialTheme.typography.titleMedium)
            }
            Spacer(Modifier.height(8.dp))
            Text(
                if (s.attendance.total == 0) "Belum ada data" else "${s.attendance.attended}/${s.attendance.total} sesi",
                style = MaterialTheme.typography.labelMedium, color = Tok.Ink2,
            )
        }
        FlatCard(Modifier.weight(1f).fillMaxHeight(), color = Tok.Butter) {
            Text("Tugas aktif", style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.height(10.dp))
            Text("${s.pending.size}", style = MaterialTheme.typography.displayLarge)
            Spacer(Modifier.weight(1f))
            Text(
                s.pending.firstOrNull()?.let { "Terdekat ${whenText(at(it.task.deadline!!), now)}" } ?: "Semua beres",
                style = MaterialTheme.typography.labelMedium, color = Tok.Ink2,
            )
        }
    }
}

@Composable
private fun WeekLoadCard(s: TodayState) {
    FlatCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Beban minggu ini", style = MaterialTheme.typography.titleMedium)
                Text("kuliah + deadline + ujian per hari", style = MaterialTheme.typography.labelMedium, color = Tok.Ink3)
            }
            Tag("total ${s.week.sum().toInt()}", Tok.Lilac, Tok.Ink)
        }
        Spacer(Modifier.height(14.dp))
        BarChart(
            values = s.week, labels = weekLabels, fill = Tok.SkyDeep,
            highlight = s.todayIndex, highlightFill = Tok.LilacDeep, height = 110.dp,
        )
    }
}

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
                            maxLines = 2, overflow = TextOverflow.Ellipsis,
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
                Modifier.size(64.dp).clip(RoundedCornerShape(18.dp)).background(cc.deep),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text(start?.dayOfMonth?.toString() ?: "–", style = MaterialTheme.typography.titleLarge)
                Text(start?.let { dayName(it.toLocalDate(), short = true) }.orEmpty(), style = MaterialTheme.typography.labelMedium)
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

    FlatCard(color = Tok.Peach) {
        Text("Biar notifikasi tidak telat", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(4.dp))
        Text("ColorOS sering menghentikan app di latar. Izinkan ini:", style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2)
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
            "Lalu di Setelan → Baterai → pengaturan per aplikasi → Sinau: izinkan aktivitas latar belakang & mulai otomatis.",
            style = MaterialTheme.typography.labelMedium, color = Tok.Ink2,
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
import id.sinau.data.Course
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters

enum class AgendaMode { Week, Month }
enum class Kind(val label: String) { Kuliah("Kuliah"), Deadline("Deadline"), Ujian("Ujian") }

data class AgendaEntry(
    val start: ZonedDateTime,
    val end: ZonedDateTime?,
    val kind: Kind,
    val title: String,
    val subtitle: String,
    val course: Course?,
)

/** Satu timeline gabungan: kuliah + deadline + ujian pada tanggal tertentu. */
fun entriesOn(date: LocalDate, d: AppData): List<AgendaEntry> {
    val classes = classesOn(date, d.slots, d.byId).map {
        AgendaEntry(
            it.start, it.end, Kind.Kuliah, it.course.nama,
            listOfNotNull(it.slot.room, it.course.dosen).joinToString(" · "), it.course,
        )
    }
    val tasks = d.tasks.mapNotNull { t ->
        val dl = t.deadline?.let(::at) ?: return@mapNotNull null
        if (dl.toLocalDate() != date) return@mapNotNull null
        val c = d.byId[t.courseId]
        AgendaEntry(
            dl, null, Kind.Deadline, t.title,
            listOfNotNull(c?.nama, if (t.submittedAt != null) "sudah dikumpulkan" else null).joinToString(" · "), c,
        )
    }
    val exams = d.exams.mapNotNull { e ->
        val st = e.start?.let(::at) ?: return@mapNotNull null
        if (st.toLocalDate() != date) return@mapNotNull null
        val c = d.byId[e.courseId]
        AgendaEntry(
            st, e.end?.let(::at), Kind.Ujian,
            (if (e.jenis == 2) "UAS " else "UTS ") + (c?.nama ?: ""), e.room.orEmpty(), c,
        )
    }
    return (classes + tasks + exams).sortedBy { it.start }
}

@Composable
fun AgendaScreen(vm: AppViewModel) {
    val d by vm.data.collectAsStateWithLifecycle()
    val now by vm.now.collectAsStateWithLifecycle()
    val today = now.toLocalDate()
    var mode by rememberSaveable { mutableStateOf(AgendaMode.Week) }
    var selected by remember { mutableStateOf(today) }
    var month by remember { mutableStateOf(YearMonth.from(today)) }
    val entries = remember(d, selected) { entriesOn(selected, d) }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(Tok.Paper).statusBarsPadding(),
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
            item { EmptyNote("Kosong. Waktu yang pas untuk nyicil tugas atau istirahat.") }
        } else {
            items(entries) { AgendaRow(it) }
        }
    }
}

@Composable
private fun WeekStrip(selected: LocalDate, today: LocalDate, d: AppData, onSelect: (LocalDate) -> Unit) {
    val monday = selected.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    val busy = remember(d, monday) { (0..6).map { entriesOn(monday.plusDays(it.toLong()), d).isNotEmpty() } }
    FlatCard(padding = PaddingValues(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CircleIconButton(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, "Minggu lalu", { onSelect(selected.minusWeeks(1)) }, bg = Tok.CardMuted)
            Text(
                "${dateLabel(monday)} – ${dateLabel(monday.plusDays(6))}",
                modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center,
            )
            CircleIconButton(Icons.AutoMirrored.Rounded.KeyboardArrowRight, "Minggu depan", { onSelect(selected.plusWeeks(1)) }, bg = Tok.CardMuted)
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            for (i in 0..6) {
                val day = monday.plusDays(i.toLong())
                val sel = day == selected
                Column(
                    Modifier.weight(1f).clip(RoundedCornerShape(18.dp))
                        .background(if (sel) Tok.LilacDeep else Color.Transparent)
                        .clickable { onSelect(day) }.padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(dayName(day, short = true), style = MaterialTheme.typography.labelMedium, color = if (sel) Tok.Ink else Tok.Ink3)
                    Text(
                        "${day.dayOfMonth}", style = MaterialTheme.typography.titleMedium,
                        fontWeight = if (day == today) FontWeight.Bold else FontWeight.Normal,
                    )
                    Spacer(Modifier.height(4.dp))
                    Box(Modifier.size(5.dp).clip(CircleShape).background(if (busy[i]) Tok.Ink else Color.Transparent))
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
    val load = remember(d, month) {
        (1..month.lengthOfMonth()).associate { month.atDay(it) to entriesOn(month.atDay(it), d).size }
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
        HeatmapCalendar(month, load, selected, today, onSelect)
    }
}

@Composable
private fun AgendaRow(e: AgendaEntry) {
    val cc = courseColor(e.course?.colorIndex ?: 0)
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        Column(Modifier.width(56.dp).padding(top = 14.dp)) {
            Text(e.start.format(hm), style = MaterialTheme.typography.labelLarge)
            e.end?.let { Text(it.format(hm), style = MaterialTheme.typography.labelMedium, color = Tok.Ink3) }
        }
        FlatCard(Modifier.weight(1f), color = cc.soft, padding = PaddingValues(14.dp)) {
            val tagBg = when (e.kind) {
                Kind.Kuliah -> cc.deep
                Kind.Deadline -> Tok.ButterDeep
                Kind.Ujian -> Tok.BlushDeep
            }
            Tag(e.kind.label, tagBg, Tok.Ink)
            Spacer(Modifier.height(6.dp))
            Text(e.title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (e.subtitle.isNotBlank()) {
                Text(e.subtitle, style = MaterialTheme.typography.bodyMedium, color = cc.ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}
```

### `java/id/sinau/ui/MatkulScreen.kt`
```kotlin
package id.sinau.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.sinau.data.Course
import id.sinau.data.Session
import id.sinau.data.Task
import java.time.ZonedDateTime
import kotlin.math.roundToInt

@Composable
fun MatkulScreen(vm: AppViewModel, onOpen: (Int) -> Unit) {
    val d by vm.data.collectAsStateWithLifecycle()
    val now by vm.now.collectAsStateWithLifecycle()
    val syncing by vm.syncing.collectAsStateWithLifecycle()

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(Tok.Paper).statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item { ScreenTitle("Matkul", "${d.courses.size} mata kuliah semester ini") }
        item { AttendanceOverview(d, syncing) { vm.refresh(forceAttendance = true) } }
        items(d.courses, key = { it.id }) { c -> CourseCard(c, d, now) { onOpen(c.id) } }
    }
}

@Composable
private fun AttendanceOverview(d: AppData, syncing: Boolean, onRefresh: () -> Unit) {
    val all = attendanceOf(d.sessions)
    FlatCard(color = Tok.Mint) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            RingChart((all.pct ?: 0) / 100f, Tok.MintDeep, Tok.Card, diameter = 104.dp) {
                Text(all.pct?.let { "$it%" } ?: "–", style = MaterialTheme.typography.titleLarge)
            }
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text("Kehadiran semester", style = MaterialTheme.typography.titleMedium)
                Text(
                    if (all.total == 0) "Belum ada data presensi." else "Hadir ${all.attended} dari ${all.total} sesi",
                    style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2,
                )
                Spacer(Modifier.height(10.dp))
                PillButton(if (syncing) "Menarik data…" else "Perbarui", onClick = { if (!syncing) onRefresh() }, dark = false)
            }
        }
        if (all.total > 0) {
            Spacer(Modifier.height(16.dp))
            d.courses.forEach { c ->
                val a = attendanceOf(d.sessionsByCourse[c.id].orEmpty())
                if (a.total > 0) {
                    Row(Modifier.padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            c.nama, style = MaterialTheme.typography.labelMedium, maxLines = 1,
                            overflow = TextOverflow.Ellipsis, modifier = Modifier.width(118.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        HBar(a.attended.toFloat() / a.total, courseColor(c.colorIndex).deep, Tok.Card, Modifier.weight(1f))
                        Text(
                            "${a.pct}%", style = MaterialTheme.typography.labelLarge,
                            textAlign = TextAlign.End, modifier = Modifier.width(48.dp),
                        )
                    }
                }
            }
        }
    }
}

private fun initials(s: String) = s.split(" ")
    .filter { it.isNotBlank() && it.first().isLetter() }
    .take(2).joinToString("") { it.first().uppercase() }
    .ifBlank { "MK" }

@Composable
private fun CourseCard(c: Course, d: AppData, now: ZonedDateTime, onClick: () -> Unit) {
    val cc = courseColor(c.colorIndex)
    val next = nextClassOf(c.id, d, now)
    val nowMs = now.toInstant().toEpochMilli()
    val pending = d.tasks.count { it.courseId == c.id && it.submittedAt == null && (it.deadline ?: 0L) > nowMs }
    val a = attendanceOf(d.sessionsByCourse[c.id].orEmpty())
    FlatCard(color = cc.soft, onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(cc.deep),
                contentAlignment = Alignment.Center,
            ) { Text(initials(c.nama), style = MaterialTheme.typography.labelLarge) }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(c.nama, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(c.dosen, style = MaterialTheme.typography.bodyMedium, color = cc.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            next?.let {
                Tag(
                    "${dayName(it.start.toLocalDate(), short = true)} ${it.start.format(hm)}" +
                        (it.slot.room?.let { r -> " · $r" } ?: ""),
                    Tok.Card, cc.ink,
                )
            }
            if (pending > 0) Tag("$pending tugas aktif", Tok.Card, cc.ink)
            if (a.total > 0) Tag("Hadir ${a.attended}/${a.total}", Tok.Card, cc.ink)
        }
    }
}

@Composable
fun CourseDetailScreen(vm: AppViewModel, courseId: Int, onBack: () -> Unit, onNote: (Long?, Int?) -> Unit) {
    val ctx = LocalContext.current
    val d by vm.data.collectAsStateWithLifecycle()
    val now by vm.now.collectAsStateWithLifecycle()
    val notes by vm.notes.collectAsStateWithLifecycle()
    val c = d.byId[courseId]
    if (c == null) {
        Box(Modifier.fillMaxSize().background(Tok.Paper).statusBarsPadding().padding(16.dp)) {
            EmptyNote("Mata kuliah tidak ditemukan.")
        }
        return
    }
    val cc = courseColor(c.colorIndex)
    var contact by remember { mutableStateOf<Pair<String?, String?>>(null to null) }
    LaunchedEffect(courseId) { contact = runCatching { vm.contact(c) }.getOrDefault(null to null) }
    val sessions = d.sessionsByCourse[courseId].orEmpty()
    val att = attendanceOf(sessions)
    val tasks = d.tasks.filter { it.courseId == courseId }.sortedByDescending { it.deadline ?: 0L }
    val graded = tasks.filter { it.grade != null }.sortedBy { it.deadline ?: 0L }.takeLast(8)
    val courseNotes = notes.filter { it.courseId == courseId }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(Tok.Paper).statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 40.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item { CircleIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Kembali", onBack) }
        item {
            FlatCard(color = cc.deep) {
                Text(c.nama, style = MaterialTheme.typography.headlineSmall)
                Spacer(Modifier.height(4.dp))
                Text(c.dosen, style = MaterialTheme.typography.bodyLarge)
                Text(c.kelas, style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2)
                Spacer(Modifier.height(14.dp))
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    contact.first?.let { email ->
                        PillButton("Email dosen", onClick = { openUrl(ctx, "mailto:$email") }, icon = Icons.Rounded.Email)
                    }
                    contact.second?.let { url ->
                        PillButton("Kelas virtual", onClick = { openUrl(ctx, url) }, icon = Icons.Rounded.Videocam, dark = false)
                    }
                    PillButton(
                        "ETHOL", onClick = { openUrl(ctx, "https://ethol.pens.ac.id/mahasiswa/matakuliah/$courseId") },
                        icon = Icons.Rounded.Language, dark = false,
                    )
                }
            }
        }
        item { AttendanceDetail(sessions, att, cc) }
        item { SectionTitle("Tugas", tasks.size.takeIf { it > 0 }?.toString()) }
        if (graded.size >= 2) item { GradeChart(graded, cc) }
        if (tasks.isEmpty()) {
            item { EmptyNote("Belum ada tugas.") }
        } else {
            items(tasks, key = { it.id }) { t ->
                TaskRow(t, cc, now) { openUrl(ctx, "https://ethol.pens.ac.id/mahasiswa/matakuliah/$courseId/tugas") }
            }
        }
        item { SectionTitle("Catatan", courseNotes.size.takeIf { it > 0 }?.toString()) }
        item { PillButton("Catatan baru", onClick = { onNote(null, courseId) }, icon = Icons.Rounded.Edit) }
        items(courseNotes, key = { it.id }) { n -> NoteCard(n, d, now) { onNote(n.id, null) } }
    }
}

@Composable
private fun AttendanceDetail(sessions: List<Session>, att: Attendance, cc: CourseColor) {
    FlatCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            RingChart((att.pct ?: 0) / 100f, cc.deep, Tok.CardMuted, diameter = 92.dp) {
                Text(att.pct?.let { "$it%" } ?: "–", style = MaterialTheme.typography.titleMedium)
            }
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text("Kehadiran", style = MaterialTheme.typography.titleMedium)
                Text(
                    if (att.total == 0) "Belum ada data. Ketuk Perbarui di tab Matkul." else "Hadir ${att.attended} dari ${att.total} sesi",
                    style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2,
                )
                val missed = att.total - att.attended
                if (missed > 0) Text("$missed sesi tidak tercatat", style = MaterialTheme.typography.bodyMedium, color = Tok.Alert)
            }
        }
        if (sessions.isNotEmpty()) {
            Spacer(Modifier.height(14.dp))
            sessions.chunked(8).forEachIndexed { row, chunk ->
                Row(Modifier.padding(vertical = 3.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    chunk.forEachIndexed { i, s ->
                        Box(
                            Modifier.size(30.dp).clip(CircleShape).background(if (s.attended) Tok.MintDeep else Tok.BlushDeep),
                            contentAlignment = Alignment.Center,
                        ) { Text("${row * 8 + i + 1}", style = MaterialTheme.typography.labelMedium) }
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
                listOf(Tok.MintDeep to "Hadir", Tok.BlushDeep to "Tidak tercatat").forEach { (color, label) ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(10.dp).clip(CircleShape).background(color))
                        Spacer(Modifier.width(4.dp))
                        Text(label, style = MaterialTheme.typography.labelMedium, color = Tok.Ink2)
                    }
                }
            }
        }
    }
}

@Composable
private fun GradeChart(graded: List<Task>, cc: CourseColor) {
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
            fill = cc.deep, highlight = graded.lastIndex, highlightFill = Tok.LilacDeep,
            height = 100.dp, maxValue = 100f, valueText = { it.roundToInt().toString() },
        )
    }
}

@Composable
private fun TaskRow(t: Task, cc: CourseColor, now: ZonedDateTime, onClick: () -> Unit) {
    FlatCard(onClick = onClick, padding = PaddingValues(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (t.submittedAt != null) {
                Box(
                    Modifier.size(28.dp).clip(CircleShape).background(Tok.MintDeep),
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Rounded.Check, "Sudah dikumpulkan", tint = Tok.Ink, modifier = Modifier.size(16.dp)) }
            } else {
                Box(Modifier.size(28.dp).border(1.5.dp, cc.ink, CircleShape))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(t.title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                val info = when {
                    t.submittedAt != null -> "Dikumpulkan ${whenText(at(t.submittedAt), now)}"
                    t.deadline != null -> "Deadline ${whenText(at(t.deadline), now)}"
                    else -> "Tanpa deadline"
                }
                Text(info, style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2)
            }
            t.grade?.let { g ->
                Spacer(Modifier.width(8.dp))
                Tag("Nilai ${g.roundToInt()}", Tok.Butter, Tok.Ink)
            }
        }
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
fun BrainScreen(vm: AppViewModel, onOpen: (Long) -> Unit) {
    val notes by vm.notes.collectAsStateWithLifecycle()
    val d by vm.data.collectAsStateWithLifecycle()
    val now by vm.now.collectAsStateWithLifecycle()
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf<Int?>(null) }
    val used = remember(notes, d) { d.courses.filter { c -> notes.any { it.courseId == c.id } } }
    val shown = remember(notes, query, filter) {
        notes.filter { n ->
            (filter == null || n.courseId == filter) &&
                (query.isBlank() || n.title.contains(query, true) || n.body.contains(query, true))
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(Tok.Paper).statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item { ScreenTitle("Brain", "${notes.size} catatan") }
        item { SearchField(query, { query = it }, "Cari catatan…") }
        if (used.isNotEmpty()) item {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ChoiceChip("Semua", filter == null) { filter = null }
                used.forEach { c -> ChoiceChip(c.nama, filter == c.id, courseColor(c.colorIndex).deep) { filter = c.id } }
            }
        }
        if (shown.isEmpty()) {
            item {
                FlatCard(color = Tok.Lilac) {
                    Text(
                        if (notes.isEmpty()) "Mulai tangkap pikiranmu" else "Tidak ada yang cocok",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Ketuk tombol + kuning di bawah. Saat jam kuliah, catatan otomatis ditandai ke matkul yang sedang berlangsung.",
                        style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2,
                    )
                }
            }
        } else {
            items(shown, key = { it.id }) { n -> NoteCard(n, d, now) { onOpen(n.id) } }
        }
    }
}

@Composable
fun NoteCard(n: Note, d: AppData, now: ZonedDateTime, onClick: () -> Unit) {
    val course = n.courseId?.let { d.byId[it] }
    val cc = course?.let { courseColor(it.colorIndex) }
    FlatCard(color = cc?.soft ?: Tok.Lilac, onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Tag(course?.nama ?: "Umum", cc?.deep ?: Tok.LilacDeep, Tok.Ink, Modifier.weight(1f, fill = false))
            Spacer(Modifier.weight(1f))
            Text(agoText(n.updatedAt, now), style = MaterialTheme.typography.labelMedium, color = Tok.Ink3)
        }
        Spacer(Modifier.height(10.dp))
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

    val cc = courseId?.let { id -> d.byId[id]?.let { courseColor(it.colorIndex) } }
    Column(
        Modifier.fillMaxSize().background(cc?.soft ?: Tok.Lilac)
            .statusBarsPadding().navigationBarsPadding().imePadding()
    ) {
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            CircleIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Simpan dan kembali", saveAndClose)
            Spacer(Modifier.weight(1f))
            if (existing != null) {
                CircleIconButton(Icons.Rounded.Delete, "Hapus catatan", { vm.deleteNote(existing.id); onClose() })
                Spacer(Modifier.width(8.dp))
            }
            PillButton("Simpan", onClick = saveAndClose, icon = Icons.Rounded.Check)
        }
        Row(
            Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            ChoiceChip("Umum", courseId == null) { courseId = null }
            d.courses.forEach { c -> ChoiceChip(c.nama, courseId == c.id, courseColor(c.colorIndex).deep) { courseId = c.id } }
        }
        if (existing == null && initialCourse != null && courseId == initialCourse) {
            Text(
                "Otomatis ditandai ke kuliah yang sedang berlangsung",
                style = MaterialTheme.typography.labelMedium, color = Tok.Ink2,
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
        textStyle = style.copy(color = Tok.Ink), cursorBrush = SolidColor(Tok.Ink),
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

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import id.sinau.container

sealed interface Route {
    data class CourseDetail(val id: Int) : Route
    data class Editor(val noteId: Long?, val courseId: Int?) : Route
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
    val vm: AppViewModel = viewModel { AppViewModel(ctx.container.repo) }
    var tab by rememberSaveable { mutableStateOf(Tab.Today) }
    val stack = remember { mutableStateListOf<Route>() }
    val expired by vm.expired.collectAsStateWithLifecycle()
    val pop: () -> Unit = { if (stack.isNotEmpty()) stack.removeAt(stack.lastIndex) }

    LaunchedEffect(Unit) { vm.refreshIfStale() }
    LaunchedEffect(expired) {
        if (expired) { vm.expired.value = false; onSessionExpired() }
    }
    BackHandler(enabled = stack.isNotEmpty() && stack.last() !is Route.Editor, onBack = pop)

    Box(Modifier.fillMaxSize().background(Tok.Paper)) {
        when (val top = stack.lastOrNull()) {
            null -> {
                when (tab) {
                    Tab.Today -> TodayScreen(vm)
                    Tab.Agenda -> AgendaScreen(vm)
                    Tab.Matkul -> MatkulScreen(vm, onOpen = { stack.add(Route.CourseDetail(it)) })
                    Tab.Brain -> BrainScreen(vm, onOpen = { stack.add(Route.Editor(it, null)) })
                }
                FloatingNav(
                    current = tab,
                    onSelect = { tab = it },
                    onCapture = { stack.add(Route.Editor(null, vm.currentCourseId())) },
                    modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 12.dp),
                )
            }
            is Route.CourseDetail -> CourseDetailScreen(
                vm, top.id, onBack = pop,
                onNote = { noteId, courseId -> stack.add(Route.Editor(noteId, courseId)) },
            )
            is Route.Editor -> key(top) { NoteEditorScreen(vm, top.noteId, top.courseId, onClose = pop) }
        }
    }
}
```

Kalau run di Actions merah, tempel log langkah yang gagal ke sini. Iterasi berikutnya butuh satu keputusan darimu dulu: untuk AI asisten dan transkrip kuliah, kamu mau pakai layanan cloud dengan API key sendiri (lebih pintar dan akurat, ada biaya per pemakaian), atau mau saya kerjakan dulu fitur yang tidak butuh layanan luar, yaitu sinkron kalender HP, widget layar utama, dan kumpul tugas lewat share sheet?
