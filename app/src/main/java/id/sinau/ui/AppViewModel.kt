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
