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
