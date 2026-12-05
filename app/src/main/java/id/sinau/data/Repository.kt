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
