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
