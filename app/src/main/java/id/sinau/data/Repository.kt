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
