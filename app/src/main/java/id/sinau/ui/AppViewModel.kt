package id.sinau.ui

import android.content.Context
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
import id.sinau.data.*
import id.sinau.system.CalendarSync
import id.sinau.system.SinauWidget
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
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
    private val appCtx: Context = app.applicationContext
    private val filesRoot: File = appCtx.getExternalFilesDir("unduhan") ?: File(appCtx.filesDir, "unduhan")
    private val aiSettings = AiSettings(appCtx)
    private val llm = LlmClient()
    private var pendingProposal: List<StudyBlock>? = null

    val now = MutableStateFlow(ZonedDateTime.now(WIB))
    val syncing = MutableStateFlow(false)
    val materiSyncing = MutableStateFlow(false)
    val message = MutableStateFlow<String?>(null)
    val expired = MutableStateFlow(false)
    val lastSync = MutableStateFlow(repo.lastSync)
    val presensi = MutableStateFlow<PresensiStatus?>(null)
    val downloading = MutableStateFlow<Set<String>>(emptySet())
    val fileTick = MutableStateFlow(0)
    val calendarOn = MutableStateFlow(CalendarSync.isEnabled(appCtx))

    val aiConfig = MutableStateFlow(aiSettings.load())
    val chat = MutableStateFlow<List<ChatMsg>>(emptyList())
    val aiStatus = MutableStateFlow<String?>(null)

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

    fun refresh(force: Boolean = false) {
        if (syncing.value) return
        viewModelScope.launch {
            syncing.value = true
            try {
                repo.syncAll()
                runCatching { repo.syncNotifs() }
                runCatching { repo.syncMateri(force) }
                runCatching { repo.syncAttendance(force) }
                if (CalendarSync.isEnabled(appCtx)) runCatching { CalendarSync.sync(appCtx, snapshot()) }
                runCatching { SinauWidget.refresh(appCtx) }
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

    // ---------- Asisten AI ----------

    fun sendAi(text: String) {
        val q = text.trim()
        if (q.isEmpty() || aiStatus.value != null) return
        chat.update { it + ChatMsg("user", q) }
        val cfg = aiConfig.value
        if (!cfg.ready) {
            chat.update { it + ChatMsg("assistant", "AI belum diatur. Buka Pengaturan → Asisten AI, tempel API key, lalu Simpan.") }
            return
        }
        viewModelScope.launch {
            aiStatus.value = "Berpikir…"
            pendingProposal = null
            val answer = try {
                session.ask(cfg, systemPrompt(), q) { name -> aiStatus.value = toolLabel(name) }
            } catch (e: Exception) {
                "Gagal menghubungi AI: ${e.message ?: "periksa koneksi"}"
            }
            chat.update { it + ChatMsg("assistant", cleanText(answer), proposal = pendingProposal) }
            pendingProposal = null
            aiStatus.value = null
        }
    }

    fun clearChat() {
        session.reset()
        chat.value = emptyList()
    }

    fun acceptBlocks(index: Int) {
        val blocks = chat.value.getOrNull(index)?.proposal ?: return
        viewModelScope.launch {
            val added = runCatching { CalendarSync.addStudyBlocks(appCtx, blocks) }.getOrDefault(0)
            if (added > 0) chat.update { list -> list.mapIndexed { i, m -> if (i == index) m.copy(added = true) else m } }
            message.value = if (added > 0) "$added blok belajar ditambahkan ke kalender."
            else "Belum bisa menambah ke kalender. Aktifkan sinkron kalender di Pengaturan."
        }
    }

    fun saveAi(c: AiConfig) {
        aiSettings.save(c)
        aiConfig.value = c
        session.reset()
    }

    suspend fun loadModels(c: AiConfig): List<String> =
        llm.models(c).filterNot { m -> listOf("embed", "imagen", "tts", "veo", "aqa", "image", "audio").any { it in m } }

    suspend fun testAi(c: AiConfig): String = llm.ping(c)

    private fun systemPrompt(): String {
        val t = ZonedDateTime.now(WIB)
        val name = repo.userName.ifBlank { "mahasiswa" }
        return """
Kamu asisten akademik di aplikasi Sinau untuk $name, mahasiswa PENS pengguna ETHOL.
Sekarang ${dayName(t.toLocalDate())}, ${t.toLocalDate()} pukul ${t.format(hm)} WIB.
Aturan:
- Jawab dalam bahasa Indonesia santai, singkat, langsung ke inti. Jangan pakai markdown (tanpa **, #, atau tabel). Untuk daftar, pakai baris berawalan "• ".
- Untuk fakta jadwal, tugas, deadline, nilai, ujian, presensi, materi, atau catatan: SELALU panggil alat dulu, jangan menebak. Kalau datanya tidak ada, katakan tidak ada.
- Kamu tidak bisa melakukan presensi atau mengumpulkan tugas. Arahkan ke tombol di app.
- Untuk menyusun jadwal belajar: pakai alat jadwal dan slot_kosong, lalu panggil usulkan_blok_belajar dengan format YYYY-MM-DDTHH:mm. Jangan bilang sudah masuk kalender; pengguna yang menekan tombol konfirmasi.
- Panggil simpan_catatan hanya kalau pengguna meminta mencatat sesuatu.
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
        "simpan_catatan" -> "Menyimpan catatan…"
        "usulkan_blok_belajar" -> "Menyusun blok belajar…"
        else -> "Bekerja…"
    }

    private fun cleanText(s: String) = s.replace("**", "").replace(Regex("(?m)^#{1,6}\\s*"), "").trim()
}
