package id.sinau.ai

import androidx.core.text.HtmlCompat
import id.sinau.WIB
import id.sinau.data.Materi
import id.sinau.data.Note
import id.sinau.data.Task
import id.sinau.data.Todo
import id.sinau.data.etholFileUrl
import id.sinau.data.fileNameOf
import id.sinau.ui.AppData
import id.sinau.ui.Kind
import id.sinau.ui.at
import id.sinau.ui.allowanceOf
import id.sinau.ui.attendanceOf
import id.sinau.ui.classesOn
import id.sinau.ui.dateLabel
import id.sinau.ui.dayName
import id.sinau.ui.entriesOn
import id.sinau.ui.hm
import id.sinau.ui.whenText
import kotlinx.serialization.json.*
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZonedDateTime

data class StudyBlock(val title: String, val start: Long, val end: Long, val courseId: Int?)

private const val DAY = 86_400_000L

/** Alat lokal yang boleh dipanggil AI. Semua fakta diambil dari database Sinau, bukan dikarang model. */
class AiTools(
    private val data: () -> AppData,
    private val notes: () -> List<Note>,
    private val materi: () -> List<Materi>,
    private val saveNote: suspend (Note) -> Unit,
    private val onProposal: (List<StudyBlock>) -> Unit,
    /** Unduh (bila perlu) lalu ambil teks materi. Berjalan di HP; hanya potongan teks yang dikirim ke AI. */
    private val readMateri: suspend (Materi) -> String,
    /** (tidak dipakai lagi: alarm kini lewat persetujuan) */
    @Suppress("unused") private val addAlarm: (String, Long) -> String,
    /** Usulan aksi yang menunggu tombol Setujui pengguna. */
    private val onAction: (PendingAction) -> Unit = {},
    /** Catat data yang dibaca untuk ditampilkan sebagai "Sumber" jawaban. */
    private val onSource: (SourceRef) -> Unit = {},
    /** Alarm yang ada: custom ("c:<id>") dan otomatis 7 hari ke depan ("p:<kunci>"). */
    private val alarmList: () -> JsonArray = { JsonArray(emptyList()) },
    private val todos: () -> List<Todo> = { emptyList() },
    /** Dokumen yang dilampirkan pengguna di percakapan ini. */
    private val attachedDocs: () -> List<DocRef> = { emptyList() },
    private val readAttached: suspend (DocRef) -> String = { "" },
    /** Glosarium yang sudah disimpan pengguna. */
    private val glossary: () -> List<id.sinau.data.Term> = { emptyList() },
    /** Memori pribadi yang sudah disimpan (untuk mencegah duplikat). */
    private val memory: () -> List<id.sinau.data.MemoryItem> = { emptyList() },
    /** Cari kata di ISI semua materi yang sudah diunduh: (kata, matkul?) → hasil. */
    private val searchMateri: suspend (String, String?) -> JsonElement = { _, _ -> JsonArray(emptyList()) },
) {
    val spec: JsonArray = buildJsonArray {
        tool("ringkas_hari_ini", "Ringkasan hari ini: kuliah, tugas belum dikumpulkan, ujian 7 hari ke depan, presensi tidak tercatat.",
            mapOf("detail" to prop("boolean", "Opsional; boleh diabaikan.")))
        tool("daftar_tugas", "Daftar tugas dari ETHOL beserta id, matkul, deadline, status, nilai.",
            mapOf("status" to propEnum("Filter status", listOf("belum", "terkumpul", "dinilai", "semua"))))
        tool("detail_tugas", "Instruksi lengkap, lampiran, dan catatan dosen untuk satu tugas.",
            mapOf("id" to prop("integer", "id tugas dari daftar_tugas")), listOf("id"))
        tool("jadwal", "Kuliah, deadline, dan ujian per hari dalam rentang tanggal (maks 31 hari).",
            mapOf("dari" to prop("string", "YYYY-MM-DD"), "sampai" to prop("string", "YYYY-MM-DD")), listOf("dari", "sampai"))
        tool("slot_kosong", "Waktu kosong 07.00–21.00 di luar kuliah & ujian, untuk menyusun jadwal belajar.",
            mapOf(
                "dari" to prop("string", "YYYY-MM-DD"),
                "sampai" to prop("string", "YYYY-MM-DD"),
                "min_menit" to prop("integer", "Durasi minimal slot, default 60"),
            ), listOf("dari", "sampai"))
        tool("kehadiran", "Rekap kehadiran per mata kuliah, sisa jatah absen sebelum di bawah 75%, dan sesi yang tidak tercatat.",
            mapOf("matkul" to prop("string", "Opsional, sebagian nama matkul")))
        tool("cari", "Cari kata di catatan, judul materi, dan tugas.",
            mapOf("kata" to prop("string", "Kata kunci")), listOf("kata"))
        tool("daftar_materi", "Daftar file materi ETHOL (judul, nama file, tanggal) per mata kuliah.",
            mapOf("matkul" to prop("string", "Opsional, sebagian nama matkul")))
        tool("baca_materi", "Baca ISI file materi (PDF/PPTX/DOCX) untuk meringkas, menjelaskan, atau membuat soal latihan. Teks panjang dibagi per bagian.",
            mapOf(
                "judul" to prop("string", "Judul atau nama file materi, mis. 'Topik 7'"),
                "matkul" to prop("string", "Opsional, sebagian nama matkul untuk mempersempit"),
                "bagian" to prop("integer", "Opsional, bagian ke- (mulai 1) bila teks panjang"),
            ), listOf("judul"))
        tool("usulkan_glosarium", "USULKAN istilah glosarium dari materi (pengguna yang menyetujui). Baca materinya dulu dengan baca_materi (semua bagian). Pilih 10–40 istilah penting beserta arti singkat yang mudah dipahami.",
            mapOf(
                "matkul_id" to prop("integer", "id matkul"),
                "sumber" to prop("string", "Judul materi sumber"),
                "materi" to prop("string", "Opsional, kode materi 'courseId/id' bila disebut pengguna"),
                "istilah" to buildJsonObject {
                    put("type", "array")
                    putJsonObject("items") {
                        put("type", "object")
                        putJsonObject("properties") {
                            put("istilah", prop("string", "Istilah, mis. 'Normalisasi'"))
                            put("arti", prop("string", "Arti/definisi singkat, 1–2 kalimat, bahasa Indonesia"))
                            put("halaman", prop("integer", "Opsional, halaman/slide sumber (mulai 1)"))
                        }
                        putJsonArray("required") { add("istilah"); add("arti") }
                    }
                },
            ), listOf("istilah"))
        tool("ingat", "USULKAN menyimpan hal tentang pengguna ke memori jangka panjang (pengguna yang menyetujui). " +
            "Pakai bila pengguna menyebut preferensi/fakta yang berguna di percakapan lain (mis. 'aku suka belajar malam', 'aku kelas 2 D4 IT B'), atau meminta 'ingat ...'.",
            mapOf("isi" to prop("string", "Satu kalimat singkat sudut pandang orang ketiga, mis. 'Suka belajar malam setelah jam 8'")),
            listOf("isi"))
        tool("cari_materi", "Cari kata/frasa di ISI semua file materi yang sudah diunduh (bukan hanya judul). Hasil: materi, halaman, cuplikan, dan kode materi untuk dikutip.",
            mapOf(
                "kata" to prop("string", "Kata atau frasa yang dicari"),
                "matkul" to prop("string", "Opsional, sebagian nama matkul"),
            ), listOf("kata"))
        tool("glosarium", "Cari istilah di glosarium yang sudah disimpan pengguna (arti + sumber halaman).",
            mapOf(
                "kata" to prop("string", "Opsional, istilah yang dicari"),
                "matkul" to prop("string", "Opsional, sebagian nama matkul"),
            ))
        tool("baca_lampiran", "Baca bagian lain dari dokumen yang DILAMPIRKAN pengguna di percakapan ini (bukan materi ETHOL).",
            mapOf(
                "nama" to prop("string", "Nama file lampiran (boleh sebagian)"),
                "bagian" to prop("integer", "Bagian ke- (mulai 1)"),
            ), listOf("nama"))
        tool("daftar_alarm", "Daftar alarm yang aktif (buatan pengguna & otomatis 7 hari ke depan) beserta id-nya.", emptyMap())
        tool("batalkan_alarm", "USULKAN membatalkan alarm (pengguna yang menyetujui). Ambil id dari daftar_alarm.",
            mapOf("id" to prop("string", "id dari daftar_alarm, mis. 'c:1733' atau 'p:kuliah-12-2026-12-07-07.00'")), listOf("id"))
        tool("daftar_todo", "Daftar to-do buatan pengguna (belum & sudah selesai).", emptyMap())
        tool("tambah_todo", "USULKAN to-do/tugas baru (dari permintaan, pengumuman WA, foto, atau suara). Pengguna yang menyetujui.",
            mapOf("item" to buildJsonObject {
                put("type", "array")
                putJsonObject("items") {
                    put("type", "object")
                    putJsonObject("properties") {
                        put("judul", prop("string", "Apa yang harus dikerjakan"))
                        put("tenggat", prop("string", "Opsional, YYYY-MM-DDTHH:mm WIB"))
                        put("matkul_id", prop("integer", "Opsional, id matkul"))
                        put("catatan", prop("string", "Opsional, detail singkat"))
                        put("alarm", prop("boolean", "true kalau pengguna minta diingatkan dengan alarm"))
                    }
                    putJsonArray("required") { add("judul") }
                }
            }), listOf("item"))
        tool("ubah_jadwal", "USULKAN perubahan jadwal kuliah untuk tanggal tertentu saja (dosen memindah, meniadakan, atau menambah kuliah pengganti). Pengguna yang menyetujui.",
            mapOf("perubahan" to buildJsonObject {
                put("type", "array")
                putJsonObject("items") {
                    put("type", "object")
                    putJsonObject("properties") {
                        put("matkul_id", prop("integer", "id matkul (lihat alat jadwal)"))
                        put("jenis", propEnum("pindah = jadwal digeser; batal = ditiadakan; tambah = kuliah tambahan/pengganti", listOf("pindah", "batal", "tambah")))
                        put("tanggal", prop("string", "YYYY-MM-DD tanggal kuliah asal (untuk tambah: tanggal kuliahnya)"))
                        put("jam_asal", prop("string", "Opsional HH:mm jam mulai kuliah asal bila matkul ada 2x sehari"))
                        put("tanggal_baru", prop("string", "Untuk pindah: YYYY-MM-DD"))
                        put("mulai", prop("string", "HH:mm"))
                        put("selesai", prop("string", "Opsional HH:mm"))
                        put("ruang", prop("string", "Opsional"))
                        put("catatan", prop("string", "Opsional, mis. 'online via Zoom'"))
                    }
                    putJsonArray("required") { add("matkul_id"); add("jenis"); add("tanggal") }
                }
            }), listOf("perubahan"))
        tool("buat_kartu_belajar", "USULKAN satu set kartu belajar/kuis (pengguna yang menyetujui). Untuk kuis dari materi: baca_materi dulu.",
            mapOf(
                "judul" to prop("string", "Judul set, mis. 'Kuis Topik 7 – Normalisasi'"),
                "matkul_id" to prop("integer", "Opsional, id matkul"),
                "sumber" to prop("string", "Opsional, judul materi sumber"),
                "kartu" to buildJsonObject {
                    put("type", "array")
                    putJsonObject("items") {
                        put("type", "object")
                        putJsonObject("properties") {
                            put("tanya", prop("string", "Pertanyaan / sisi depan kartu"))
                            put("pilihan", buildJsonObject {
                                put("type", "array")
                                putJsonObject("items") { put("type", "string") }
                                put("description", "Untuk pilihan ganda: 4 opsi. Kosongkan untuk kartu hafalan.")
                            })
                            put("jawaban_benar", prop("integer", "Pilihan ganda: indeks opsi benar (mulai 0)"))
                            put("jawaban", prop("string", "Kartu hafalan: jawaban / sisi belakang"))
                            put("penjelasan", prop("string", "Opsional, alasan singkat + halaman/slide sumber"))
                        }
                        putJsonArray("required") { add("tanya") }
                    }
                },
            ), listOf("judul", "kartu"))
        tool("pasang_alarm", "USULKAN alarm berbunyi pada waktu tertentu (pengguna yang menyetujui). HANYA jika pengguna meminta alarm/dibangunkan/diingatkan dengan bunyi.",
            mapOf(
                "waktu" to prop("string", "YYYY-MM-DDTHH:mm (WIB)"),
                "judul" to prop("string", "Label alarm, mis. 'Bangun, kuliah Pancasila'"),
            ), listOf("waktu"))
        tool("simpan_catatan", "USULKAN catatan baru (pengguna yang menyetujui). HANYA jika pengguna meminta mencatat.",
            mapOf(
                "isi" to prop("string", "Isi catatan. Boleh markdown: ## judul, **tebal**, - poin, 1. nomor, - [ ] checklist, `kode`."),
                "judul" to prop("string", "Opsional"),
                "matkul_id" to prop("integer", "Opsional, id matkul"),
            ), listOf("isi"))
        tool("usulkan_blok_belajar", "Tampilkan usulan blok belajar ke pengguna. Pengguna yang menekan tombol untuk menambah ke kalender; jangan bilang sudah ditambahkan.",
            mapOf("blok" to buildJsonObject {
                put("type", "array")
                putJsonObject("items") {
                    put("type", "object")
                    putJsonObject("properties") {
                        put("judul", prop("string", "Nama kegiatan belajar"))
                        put("mulai", prop("string", "YYYY-MM-DDTHH:mm"))
                        put("selesai", prop("string", "YYYY-MM-DDTHH:mm"))
                        put("matkul_id", prop("integer", "Opsional"))
                    }
                    putJsonArray("required") { add("judul"); add("mulai"); add("selesai") }
                }
            }), listOf("blok"))
    }

    suspend fun execute(name: String, rawArgs: String): String {
        val a = runCatching { Json.parseToJsonElement(rawArgs.ifBlank { "{}" }).jsonObject }.getOrElse { JsonObject(emptyMap()) }
        val now = ZonedDateTime.now(WIB)
        val d = data()
        val out: JsonElement = try {
            when (name) {
                "ringkas_hari_ini" -> today(d, now)
                "daftar_tugas" -> tasks(d, now, a.str("status") ?: "belum")
                "detail_tugas" -> taskDetail(d, now, a.int("id"))
                "jadwal" -> schedule(d, a.date("dari") ?: now.toLocalDate(), a.date("sampai") ?: now.toLocalDate().plusDays(6))
                "slot_kosong" -> free(d, now, a.date("dari") ?: now.toLocalDate(), a.date("sampai") ?: now.toLocalDate().plusDays(6), a.int("min_menit") ?: 60)
                "kehadiran" -> attendance(d, a.str("matkul"))
                "cari" -> search(d, now, a.str("kata").orEmpty())
                "daftar_materi" -> listMateri(d, a.str("matkul"))
                "baca_materi" -> readDoc(d, a.str("judul").orEmpty(), a.str("matkul"), a.int("bagian") ?: 1)
                "baca_lampiran" -> readAttachment(a.str("nama").orEmpty(), a.int("bagian") ?: 1)
                "usulkan_glosarium" -> proposeGlossary(d, a)
                "ingat" -> remember(a)
                "cari_materi" -> {
                    val q = a.str("kata") ?: return err("kata kosong").toString()
                    searchMateri(q, a.str("matkul"))
                }
                "glosarium" -> glossaryLookup(d, a.str("kata"), a.str("matkul"))
                "simpan_catatan" -> note(a)
                "pasang_alarm" -> alarm(a)
                "usulkan_blok_belajar" -> propose(a)
                "daftar_alarm" -> alarmList()
                "batalkan_alarm" -> cancelAlarm(a)
                "daftar_todo" -> todoList(d)
                "tambah_todo" -> addTodos(d, a)
                "ubah_jadwal" -> changeSchedule(d, a)
                "buat_kartu_belajar" -> makeDeck(d, a)
                else -> err("Alat tidak dikenal: $name")
            }
        } catch (e: Exception) {
            err(e.message ?: "Gagal menjalankan alat")
        }
        sourceOf(name, a, d)?.let(onSource)
        return out.toString()
    }

    /** Rujukan umum per alat (rujukan spesifik materi dicatat di readDoc). */
    private fun sourceOf(name: String, a: JsonObject, d: AppData): SourceRef? = when (name) {
        "ringkas_hari_ini" -> SourceRef("ringkasan", null, "Ringkasan hari ini")
        "daftar_tugas" -> SourceRef("tugas", null, "Daftar tugas")
        "detail_tugas" -> a.int("id")?.let { id -> d.tasks.firstOrNull { it.id == id }?.let { SourceRef("tugas", id.toString(), it.title) } }
        "jadwal", "slot_kosong" -> SourceRef("jadwal", null, "Jadwal")
        "kehadiran" -> SourceRef("kehadiran", null, "Rekap kehadiran")
        "cari" -> SourceRef("cari", null, "Cari \"${a.str("kata").orEmpty()}\"")
        "daftar_materi" -> SourceRef("materi", null, "Daftar materi")
        "daftar_todo" -> SourceRef("todo", null, "To-do")
        "daftar_alarm" -> SourceRef("alarm", null, "Alarm")
        else -> null
    }

    private fun pending(title: String) = buildJsonObject {
        put("status", "diusulkan; menunggu pengguna menekan Setujui di chat")
        put("aksi", title)
    }

    private fun cancelAlarm(a: JsonObject): JsonObject {
        val id = a.str("id") ?: return err("id alarm kosong; pakai daftar_alarm")
        val found = alarmList().firstOrNull { (it as? JsonObject)?.str("id") == id } as? JsonObject
            ?: return err("Alarm $id tidak ditemukan; pakai daftar_alarm")
        val label = listOfNotNull(found.str("waktu"), found.str("judul")).joinToString(" · ")
        val title = "Batalkan alarm"
        onAction(PendingAction("batal_alarm", title, label, buildJsonObject { put("id", id) }))
        return pending("$title $label")
    }

    private fun todoList(d: AppData) = buildJsonArray {
        todos().sortedWith(compareBy({ it.done }, { it.due ?: Long.MAX_VALUE })).take(40).forEach { t ->
            addJsonObject {
                put("id", t.id)
                put("judul", t.title)
                put("selesai", t.done)
                t.due?.let { put("tenggat", "${dayName(at(it).toLocalDate())} ${dateLabel(at(it).toLocalDate())} ${at(it).format(hm)}") }
                t.courseId?.let { cid -> put("matkul", d.byId[cid]?.nama ?: "-") }
                t.note?.let { put("catatan", it) }
            }
        }
    }

    private fun addTodos(d: AppData, a: JsonObject): JsonObject {
        val arr = a["item"] as? JsonArray ?: return err("item kosong")
        var n = 0
        val skipped = mutableListOf<String>()
        val warn = mutableListOf<String>()
        fun norm(s: String) = s.lowercase().replace(Regex("[^a-z0-9]+"), " ").trim()
        val open = todos().filter { !it.done }
        arr.take(10).forEach { el ->
            val o = el as? JsonObject ?: return@forEach
            val judul = o.str("judul") ?: return@forEach
            val due = o.str("tenggat")?.let(::parseDt)?.atZone(WIB)?.toInstant()?.toEpochMilli()
            // Cek dulu: to-do yang sama (judul mirip & belum selesai) tidak diusulkan lagi.
            if (open.any { norm(it.title) == norm(judul) }) {
                skipped += "\"$judul\" sudah ada di to-do"
                return@forEach
            }
            if (due != null && due < System.currentTimeMillis()) warn += "tenggat \"$judul\" sudah lewat"
            val cid = o.int("matkul_id")?.takeIf { d.byId.containsKey(it) }
            val alarm = (o["alarm"] as? JsonPrimitive)?.booleanOrNull == true
            val detail = listOfNotNull(
                cid?.let { d.byId[it]?.nama },
                due?.let { "tenggat ${dayName(at(it).toLocalDate())} ${dateLabel(at(it).toLocalDate())} ${at(it).format(hm)}" },
                if (alarm && due != null) "dengan alarm" else null,
                o.str("catatan"),
            ).joinToString(" · ")
            onAction(PendingAction("todo", judul, detail, buildJsonObject {
                put("judul", judul)
                due?.let { put("due", it) }
                cid?.let { put("courseId", it) }
                o.str("catatan")?.let { put("catatan", it) }
                put("alarm", alarm && due != null)
            }))
            n++
        }
        if (n == 0) return err(if (skipped.isNotEmpty()) "Tidak ada yang baru: ${skipped.joinToString("; ")}" else "Tidak ada item yang valid")
        return buildJsonObject {
            put("status", "$n to-do diusulkan; menunggu pengguna menekan Setujui")
            if (skipped.isNotEmpty()) putJsonArray("dilewati") { skipped.forEach { add(it) } }
            if (warn.isNotEmpty()) putJsonArray("peringatan") { warn.forEach { add(it) } }
        }
    }

    private fun makeDeck(d: AppData, a: JsonObject): JsonObject {
        val arr = a["kartu"] as? JsonArray ?: return err("kartu kosong")
        val cards = arr.take(40).mapNotNull { el ->
            val o = el as? JsonObject ?: return@mapNotNull null
            val q = o.str("tanya") ?: return@mapNotNull null
            val opts = (o["pilihan"] as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull?.trim() }?.filter { it.isNotBlank() }.orEmpty()
            val idx = o.int("jawaban_benar") ?: -1
            val back = o.str("jawaban")
            if (opts.size >= 2 && idx !in opts.indices && back == null) return@mapNotNull null
            if (opts.size < 2 && back == null) return@mapNotNull null
            buildJsonObject {
                put("q", q)
                if (opts.size >= 2 && idx in opts.indices) {
                    putJsonArray("options") { opts.take(6).forEach { add(it) } }
                    put("answer", idx)
                }
                back?.let { put("back", it) }
                o.str("penjelasan")?.let { put("explain", it) }
            }
        }
        if (cards.isEmpty()) return err("Tidak ada kartu yang valid (pilihan ganda butuh pilihan + jawaban_benar, kartu hafalan butuh jawaban)")
        val judul = a.str("judul") ?: "Kartu belajar"
        val cid = a.int("matkul_id")?.takeIf { d.byId.containsKey(it) }
        val choice = cards.count { it.containsKey("options") }
        onAction(PendingAction(
            "kuis", "Simpan ${cards.size} kartu: $judul",
            listOfNotNull(
                cid?.let { d.byId[it]?.nama },
                if (choice > 0) "$choice pilihan ganda" else null,
                if (cards.size - choice > 0) "${cards.size - choice} kartu hafalan" else null,
            ).joinToString(" · "),
            buildJsonObject {
                put("judul", judul)
                cid?.let { put("courseId", it) }
                a.str("sumber")?.let { put("sumber", it) }
                put("kartu", JsonArray(cards))
            },
        ))
        return buildJsonObject { put("status", "${cards.size} kartu diusulkan; menunggu pengguna menekan Setujui. Jangan tulis ulang semua soal di jawaban.") }
    }

    private fun changeSchedule(d: AppData, a: JsonObject): JsonObject {
        val arr = a["perubahan"] as? JsonArray ?: return err("perubahan kosong")
        val problems = mutableListOf<String>()
        var n = 0
        arr.take(10).forEach { el ->
            val o = el as? JsonObject ?: return@forEach
            val cid = o.int("matkul_id")
            val course = cid?.let { d.byId[it] }
            val jenis = o.str("jenis")
            val tgl = o.date("tanggal")
            if (course == null || jenis !in setOf("pindah", "batal", "tambah") || tgl == null) {
                problems += "matkul_id/jenis/tanggal tidak valid: $o"
                return@forEach
            }
            val baru = o.date("tanggal_baru")
            val mulai = o.str("mulai")?.take(5)?.replace('.', ':')
            val selesai = o.str("selesai")?.take(5)?.replace('.', ':')
            if (jenis != "batal" && mulai == null && jenis == "tambah") {
                problems += "kuliah tambahan butuh jam mulai"
                return@forEach
            }
            val day = { x: LocalDate -> "${dayName(x)} ${dateLabel(x)}" }
            // Cek dulu sebelum mengusulkan.
            val origin = classesOn(tgl, d.slots, d.byId, d.changes).firstOrNull { it.course.id == course.id }
            if (jenis != "tambah" && origin == null) {
                problems += "${course.nama} tidak ada kuliah pada ${day(tgl)} (cek alat jadwal)"
                return@forEach
            }
            if (d.changes.any { it.courseId == course.id && it.date == tgl.toString() && it.kind == jenis }) {
                problems += "perubahan ${course.nama} ${day(tgl)} sudah tercatat"
                return@forEach
            }
            val warnings = mutableListOf<String>()
            if (jenis != "batal") {
                val target = if (jenis == "pindah") baru ?: tgl else tgl
                val st = mulai?.let { runCatching { LocalTime.parse(it.padStart(5, '0')) }.getOrNull() } ?: origin?.start?.toLocalTime()
                val en = selesai?.let { runCatching { LocalTime.parse(it.padStart(5, '0')) }.getOrNull() }
                    ?: origin?.end?.toLocalTime() ?: st?.plusMinutes(100)
                if (st != null && en != null) warnings += clashes(d, target, st, en, course.id)
            }
            val title = when (jenis) {
                "batal" -> "${course.nama} ditiadakan"
                "tambah" -> "Kuliah tambahan ${course.nama}"
                else -> "${course.nama} dipindah"
            }
            val detail = listOfNotNull(
                when (jenis) {
                    "batal" -> day(tgl)
                    "tambah" -> "${day(tgl)} $mulai" + (selesai?.let { "–$it" } ?: "")
                    else -> "dari ${day(tgl)} → ${day(baru ?: tgl)}" + (mulai?.let { " $it" } ?: "") + (selesai?.let { "–$it" } ?: "")
                },
                o.str("ruang"),
                o.str("catatan"),
                if (warnings.isNotEmpty()) "⚠ " + warnings.joinToString("; ") else null,
            ).joinToString(" · ")
            if (warnings.isNotEmpty()) problems += "${course.nama}: ${warnings.joinToString("; ")} (tetap diusulkan, beri tahu pengguna)"
            onAction(PendingAction("jadwal", title, detail, buildJsonObject {
                put("courseId", course.id)
                put("kind", jenis)
                put("date", tgl.toString())
                o.str("jam_asal")?.let { put("fromStart", it.take(5).replace('.', ':')) }
                baru?.let { put("newDate", it.toString()) }
                mulai?.let { put("newStart", it) }
                selesai?.let { put("newEnd", it) }
                o.str("ruang")?.let { put("room", it) }
                o.str("catatan")?.let { put("note", it) }
            }))
            n++
        }
        return buildJsonObject {
            put("status", "$n perubahan diusulkan; menunggu pengguna menekan Setujui")
            if (problems.isNotEmpty()) putJsonArray("catatan_cek") { problems.forEach { add(it) } }
        }
    }

    /** Kuliah/ujian lain yang bentrok dengan [st]–[en] pada [date]. */
    private fun clashes(d: AppData, date: LocalDate, st: LocalTime, en: LocalTime, exceptCourse: Int?): List<String> {
        val out = mutableListOf<String>()
        classesOn(date, d.slots, d.byId, d.changes).forEach { c ->
            if (c.course.id == exceptCourse) return@forEach
            val cs = c.start.toLocalTime()
            val ce = c.end.toLocalTime()
            if (st < ce && cs < en) out += "bentrok dengan ${c.course.nama} ${cs.format(hm)}–${ce.format(hm)}"
        }
        d.exams.forEach { e ->
            val s = e.start?.let { at(it) } ?: return@forEach
            if (s.toLocalDate() != date) return@forEach
            val ee = e.end?.let { at(it).toLocalTime() } ?: s.toLocalTime().plusMinutes(90)
            if (st < ee && s.toLocalTime() < en) out += "bentrok dengan ujian ${d.byId[e.courseId]?.nama.orEmpty()} ${s.format(hm)}"
        }
        return out
    }

    private fun remember(a: JsonObject): JsonObject {
        val isi = a.str("isi")?.trim()?.take(300) ?: return err("isi kosong")
        fun norm(s: String) = s.lowercase().replace(Regex("[^a-z0-9]+"), " ").trim()
        if (memory().any { norm(it.text) == norm(isi) }) return err("Sudah ada di memori.")
        onAction(PendingAction("ingat", "Ingat: $isi", "Disimpan di memori Blek; bisa dihapus di Pengaturan → Memori Blek.",
            buildJsonObject { put("isi", isi) }))
        return pending("Ingat: $isi")
    }

    private fun taskJson(t: Task, d: AppData, now: ZonedDateTime) = buildJsonObject {
        val nowMs = now.toInstant().toEpochMilli()
        put("id", t.id)
        put("judul", t.title)
        put("matkul", d.byId[t.courseId]?.nama ?: "-")
        t.deadline?.let { put("deadline", "${whenText(at(it), now)} (${at(it).toLocalDate()})") }
        put(
            "status", when {
                t.grade != null -> "dinilai"
                t.submittedAt != null -> "terkumpul"
                (t.deadline ?: Long.MAX_VALUE) < nowMs -> "terlewat"
                else -> "belum"
            }
        )
        t.grade?.let { put("nilai", it) }
    }

    private fun today(d: AppData, now: ZonedDateTime): JsonObject {
        val nowMs = now.toInstant().toEpochMilli()
        return buildJsonObject {
            put("sekarang", "${dayName(now.toLocalDate())}, ${now.toLocalDate()} ${now.format(hm)} WIB")
            putJsonArray("kuliah_hari_ini") {
                classesOn(now.toLocalDate(), d.slots, d.byId).forEach { c ->
                    addJsonObject {
                        put("matkul", c.course.nama)
                        put("jam", "${c.start.format(hm)}–${c.end.format(hm)}")
                        put("ruang", c.slot.room ?: "-")
                        put("dosen", c.course.dosen)
                    }
                }
            }
            putJsonArray("tugas_belum") {
                d.tasks.filter { it.submittedAt == null && (it.deadline ?: 0L) > nowMs }
                    .sortedBy { it.deadline }.take(8).forEach { add(taskJson(it, d, now)) }
            }
            putJsonArray("ujian_7_hari") {
                d.exams.filter { (it.start ?: 0L) in nowMs..(nowMs + 7 * DAY) }.sortedBy { it.start }.forEach { e ->
                    addJsonObject {
                        put("matkul", d.byId[e.courseId]?.nama ?: "-")
                        put("jenis", if (e.jenis == 2) "UAS" else "UTS")
                        put("waktu", whenText(at(e.start ?: nowMs), now))
                        put("ruang", e.room ?: "-")
                    }
                }
            }
            put("presensi_tidak_tercatat_7_hari", d.sessions.count { !it.attended && it.time in (nowMs - 7 * DAY)..nowMs })
        }
    }

    private fun tasks(d: AppData, now: ZonedDateTime, status: String) = buildJsonArray {
        val nowMs = now.toInstant().toEpochMilli()
        d.tasks.filter {
            when (status) {
                "terkumpul" -> it.submittedAt != null && it.grade == null
                "dinilai" -> it.grade != null
                "semua" -> true
                else -> it.submittedAt == null && (it.deadline ?: Long.MAX_VALUE) > nowMs - 7 * DAY
            }
        }.sortedBy { it.deadline ?: Long.MAX_VALUE }.take(30).forEach { add(taskJson(it, d, now)) }
    }

    private fun taskDetail(d: AppData, now: ZonedDateTime, id: Int?): JsonObject {
        val t = d.tasks.firstOrNull { it.id == id } ?: return err("Tugas tidak ditemukan")
        return buildJsonObject {
            put("tugas", taskJson(t, d, now))
            put("instruksi", HtmlCompat.fromHtml(t.description.orEmpty(), HtmlCompat.FROM_HTML_MODE_COMPACT).toString().trim().take(3000))
            putJsonArray("lampiran") { t.fileUrls.lines().filter { it.isNotBlank() }.forEach { add(fileNameOf(etholFileUrl(it))) } }
            t.lecturerNote?.let { put("catatan_dosen", it) }
        }
    }

    private fun schedule(d: AppData, from: LocalDate, to: LocalDate) = buildJsonArray {
        var day = from
        var n = 0
        while (!day.isAfter(to) && n < 31) {
            val current = day
            val es = entriesOn(current, d)
            addJsonObject {
                put("tanggal", current.toString())
                put("hari", dayName(current))
                putJsonArray("kegiatan") {
                    es.forEach { e ->
                        addJsonObject {
                            put("jenis", e.kind.label)
                            put("judul", e.title)
                            put("mulai", e.start.format(hm))
                            e.end?.let { put("selesai", it.format(hm)) }
                            if (e.subtitle.isNotBlank()) put("keterangan", e.subtitle)
                        }
                    }
                }
            }
            day = day.plusDays(1)
            n++
        }
    }

    private fun fmt(t: LocalTime) = "%02d.%02d".format(t.hour, t.minute)

    private fun free(d: AppData, now: ZonedDateTime, from: LocalDate, to: LocalDate, minMin: Int) = buildJsonArray {
        val today = now.toLocalDate()
        val endOfDay = LocalTime.of(21, 0)
        var day = maxOf(from, today)
        var n = 0
        while (!day.isAfter(to) && n < 31) {
            val current = day
            day = day.plusDays(1)
            n++
            var cursor = LocalTime.of(7, 0)
            if (current == today) {
                val t = now.toLocalTime()
                if (t.isAfter(LocalTime.of(20, 0))) continue
                cursor = maxOf(cursor, t.withSecond(0).withNano(0).plusMinutes(15))
            }
            val busy = entriesOn(current, d)
                .filter { it.kind == Kind.Kuliah || it.kind == Kind.Ujian }
                .map { it.start.toLocalTime() to (it.end?.toLocalTime() ?: it.start.toLocalTime().plusMinutes(100)) }
                .sortedBy { it.first }
            val slots = mutableListOf<String>()
            for ((s, e) in busy) {
                if (s.isAfter(cursor) && Duration.between(cursor, s).toMinutes() >= minMin) slots += "${fmt(cursor)}–${fmt(s)}"
                if (e.isAfter(cursor)) cursor = e
            }
            if (cursor.isBefore(endOfDay) && Duration.between(cursor, endOfDay).toMinutes() >= minMin) {
                slots += "${fmt(cursor)}–${fmt(endOfDay)}"
            }
            if (slots.isNotEmpty()) addJsonObject {
                put("tanggal", current.toString())
                put("hari", dayName(current))
                putJsonArray("kosong") { slots.forEach { add(it) } }
            }
        }
    }

    private fun attendance(d: AppData, filter: String?): JsonElement {
        val arr = buildJsonArray {
            d.courses.filter { filter == null || it.nama.contains(filter, ignoreCase = true) }.forEach { c ->
                val s = d.sessionsByCourse[c.id].orEmpty()
                val a = attendanceOf(s)
                if (a.total > 0) addJsonObject {
                    put("matkul", c.nama)
                    put("hadir", a.attended)
                    put("total", a.total)
                    put("persen", a.pct ?: 0)
                    val al = allowanceOf(a)
                    put("sisa_jatah_absen", al.left)
                    put("catatan_jatah", "asumsi 16 pertemuan per semester, batas hadir 75%")
                    putJsonArray("tidak_tercatat") {
                        s.filter { !it.attended }.forEach {
                            val t = at(it.time)
                            add("${dayName(t.toLocalDate())} ${dateLabel(t.toLocalDate())} ${t.format(hm)}")
                        }
                    }
                }
            }
        }
        return if (arr.isEmpty()) err("Belum ada data kehadiran. Minta pengguna menekan sinkron di Beranda.") else arr
    }

    private fun search(d: AppData, now: ZonedDateTime, q: String): JsonObject {
        if (q.isBlank()) return err("Kata kunci kosong")
        return buildJsonObject {
            putJsonArray("catatan") {
                notes().filter { it.title.contains(q, true) || it.body.contains(q, true) }.take(6).forEach { n ->
                    addJsonObject {
                        put("judul", n.title.ifBlank { n.body.take(40) })
                        put("isi", n.body.take(500))
                        put("matkul", n.courseId?.let { d.byId[it]?.nama } ?: "Umum")
                    }
                }
            }
            putJsonArray("materi") {
                materi().filter { it.title.contains(q, true) }.take(8).forEach { m ->
                    addJsonObject {
                        put("judul", m.title)
                        put("matkul", d.byId[m.courseId]?.nama ?: "-")
                    }
                }
            }
            putJsonArray("tugas") {
                d.tasks.filter { it.title.contains(q, true) || it.description.orEmpty().contains(q, true) }
                    .take(6).forEach { add(taskJson(it, d, now)) }
            }
        }
    }

    private fun listMateri(d: AppData, matkul: String?) = buildJsonArray {
        materi().filter { it.url != null }
            .filter { m -> matkul == null || d.byId[m.courseId]?.nama?.contains(matkul, true) == true }
            .take(60).forEach { m ->
                addJsonObject {
                    put("id", "${m.courseId}/${m.id}")
                    put("judul", m.title)
                    put("file", fileNameOf(m.url.orEmpty()))
                    put("matkul", d.byId[m.courseId]?.nama ?: "-")
                    m.date?.let { put("tanggal", dateLabel(at(it).toLocalDate())) }
                }
            }
    }

    private suspend fun readDoc(d: AppData, q: String, matkul: String?, part: Int): JsonObject {
        if (q.isBlank()) return err("Judul materi kosong")
        val words = q.lowercase().split(' ', '-', '_').filter { it.length > 1 }
        val pool = materi().filter { it.url != null }
            .filter { m -> matkul == null || d.byId[m.courseId]?.nama?.contains(matkul, true) == true }
        fun score(m: Materi): Int {
            val hay = (m.title + " " + fileNameOf(m.url.orEmpty())).lowercase()
            return if (hay.contains(q.lowercase())) 100 else words.count { hay.contains(it) }
        }
        val ranked = pool.map { it to score(it) }.filter { it.second > 0 }.sortedByDescending { it.second }
        val best = ranked.firstOrNull() ?: return err("Materi \"$q\" tidak ditemukan. Pakai daftar_materi untuk melihat judul yang ada.")
        val tied = ranked.filter { it.second == best.second }
        if (tied.size > 1 && best.second < 100) {
            return buildJsonObject {
                put("pilih_salah_satu", true)
                putJsonArray("kandidat") {
                    tied.take(6).forEach { (m, _) -> add("${m.title} · ${fileNameOf(m.url.orEmpty())} (${d.byId[m.courseId]?.nama ?: "-"})") }
                }
            }
        }
        val m = best.first
        onSource(SourceRef("materi", "${m.courseId}/${m.id}", m.title))
        val text = readMateri(m)
        if (text.isBlank()) return err("Isi file kosong atau berupa gambar hasil scan, jadi teksnya tidak bisa dibaca.")
        val size = 12_000
        val total = (text.length + size - 1) / size
        val p = part.coerceIn(1, total)
        return buildJsonObject {
            put("judul", m.title)
            put("kode", "${m.courseId}/${m.id}")
            put("kutip", "tulis [[hal:${m.courseId}/${m.id}:NOMOR_HALAMAN]] saat mengutip isi materi ini")
            put("file", fileNameOf(m.url.orEmpty()))
            put("matkul", d.byId[m.courseId]?.nama ?: "-")
            put("bagian", p)
            put("total_bagian", total)
            put("isi", text.substring((p - 1) * size, minOf(text.length, p * size)))
        }
    }

    private fun proposeGlossary(d: AppData, a: JsonObject): JsonObject {
        val arr = a["istilah"] as? JsonArray ?: return err("istilah kosong")
        val items = arr.take(60).mapNotNull { el ->
            val o = el as? JsonObject ?: return@mapNotNull null
            val t = o.str("istilah") ?: return@mapNotNull null
            val def = o.str("arti") ?: return@mapNotNull null
            buildJsonObject {
                put("t", t.take(80))
                put("d", def.take(600))
                o.int("halaman")?.let { put("p", it) }
            }
        }
        if (items.isEmpty()) return err("Tidak ada istilah yang valid (butuh istilah + arti)")
        val cid = a.int("matkul_id")?.takeIf { d.byId.containsKey(it) }
        val src = a.str("sumber")
        onAction(PendingAction(
            "glosarium", "Simpan ${items.size} istilah ke glosarium",
            listOfNotNull(
                cid?.let { d.byId[it]?.nama },
                src,
                items.take(4).joinToString(", ") { (it["t"] as? JsonPrimitive)?.contentOrNull.orEmpty() } + if (items.size > 4) ", …" else "",
            ).joinToString(" · "),
            buildJsonObject {
                cid?.let { put("courseId", it) }
                src?.let { put("sumber", it) }
                a.str("materi")?.let { put("materi", it) }
                put("istilah", JsonArray(items))
            },
        ))
        return buildJsonObject { put("status", "${items.size} istilah diusulkan; menunggu pengguna menekan Setujui. Jangan tulis ulang semua istilah di jawaban.") }
    }

    private fun glossaryLookup(d: AppData, q: String?, matkul: String?): JsonElement {
        val list = glossary().filter { t ->
            (matkul == null || t.courseId?.let { d.byId[it]?.nama }?.contains(matkul, true) == true) &&
                (q == null || t.term.contains(q, true) || t.def.contains(q, true))
        }.take(40)
        if (list.isEmpty()) return err(if (glossary().isEmpty()) "Glosarium masih kosong." else "Istilah tidak ditemukan di glosarium.")
        return buildJsonArray {
            list.forEach { t ->
                addJsonObject {
                    put("istilah", t.term)
                    put("arti", t.def)
                    t.courseId?.let { put("matkul", d.byId[it]?.nama ?: "-") }
                    t.source?.let { put("sumber", it) }
                    t.page?.let { put("halaman", it) }
                }
            }
        }
    }

    private suspend fun readAttachment(q: String, part: Int): JsonObject {
        val docs = attachedDocs()
        if (docs.isEmpty()) return err("Tidak ada dokumen terlampir di percakapan ini.")
        val doc = docs.lastOrNull { it.name.contains(q, ignoreCase = true) } ?: docs.last()
        val text = readAttached(doc)
        if (text.isBlank()) return err("Isi dokumen tidak terbaca (mungkin hasil scan).")
        val total = ((text.length + DocAttach.PART - 1) / DocAttach.PART).coerceAtLeast(1)
        val p = part.coerceIn(1, total)
        return buildJsonObject {
            put("nama", doc.name)
            put("bagian", p)
            put("total_bagian", total)
            put("isi", DocAttach.part(text, p))
        }
    }

    private fun note(a: JsonObject): JsonObject {
        val isi = a.str("isi") ?: return err("Isi catatan kosong")
        val judul = a.str("judul").orEmpty()
        onAction(PendingAction("catatan", "Simpan catatan" + (if (judul.isNotBlank()) ": $judul" else ""), isi.take(140), buildJsonObject {
            put("isi", isi)
            put("judul", judul)
            a.int("matkul_id")?.let { put("courseId", it) }
        }))
        return pending("simpan catatan")
    }

    private fun alarm(a: JsonObject): JsonObject {
        val t = a.str("waktu")?.let(::parseDt) ?: return err("Format waktu tidak valid; pakai YYYY-MM-DDTHH:mm")
        val ms = t.atZone(WIB).toInstant().toEpochMilli()
        if (ms <= System.currentTimeMillis()) return err("Waktunya sudah lewat")
        val label = a.str("judul") ?: "Alarm"
        val z = at(ms)
        val when_ = "${dayName(z.toLocalDate())} ${dateLabel(z.toLocalDate())} ${z.format(hm)}"
        // Cek dulu: jangan usulkan alarm kembar.
        val twin = alarmList().mapNotNull { it as? JsonObject }.firstOrNull { it.str("waktu") == when_ }
        if (twin != null) return err("Sudah ada alarm pada $when_ (${twin.str("judul").orEmpty()}). Tidak perlu dipasang lagi.")
        val title = "Pasang alarm $when_"
        onAction(PendingAction("alarm", title, label, buildJsonObject { put("judul", label); put("at", ms) }))
        return pending(title)
    }

    private fun propose(a: JsonObject): JsonObject {
        val arr = a["blok"] as? JsonArray ?: return err("blok kosong")
        val blocks = arr.mapNotNull { el ->
            val o = el as? JsonObject ?: return@mapNotNull null
            val s = o.str("mulai")?.let(::parseDt) ?: return@mapNotNull null
            val e = o.str("selesai")?.let(::parseDt) ?: return@mapNotNull null
            if (!e.isAfter(s)) return@mapNotNull null
            StudyBlock(
                o.str("judul") ?: "Belajar",
                s.atZone(WIB).toInstant().toEpochMilli(),
                e.atZone(WIB).toInstant().toEpochMilli(),
                o.int("matkul_id"),
            )
        }.take(14)
        if (blocks.isEmpty()) return err("Format waktu tidak valid; pakai YYYY-MM-DDTHH:mm")
        val clash = blocks.flatMap { b ->
            val s = at(b.start)
            clashes(data(), s.toLocalDate(), s.toLocalTime(), at(b.end).toLocalTime(), null).map { "${b.title}: $it" }
        }
        if (clash.isNotEmpty()) return err("Ada blok yang bentrok, susun ulang: ${clash.take(4).joinToString("; ")}")
        onProposal(blocks)
        onAction(PendingAction(
            "blok", "Tambah ${blocks.size} blok belajar ke kalender",
            blocks.joinToString("\n") { b ->
                val s = at(b.start)
                "${dayName(s.toLocalDate(), short = true)} ${s.format(hm)}–${at(b.end).format(hm)} ${b.title}"
            },
            buildJsonObject { put("blocks", ChatCodec.blocksJson(blocks)) },
        ))
        return buildJsonObject {
            put("status", "ditampilkan ke pengguna untuk dikonfirmasi")
            put("jumlah", blocks.size)
        }
    }

    private fun parseDt(s: String): LocalDateTime? = runCatching { LocalDateTime.parse(s.trim().take(16)) }.getOrNull()
}

private fun JsonArrayBuilder.tool(name: String, desc: String, props: Map<String, JsonElement>, required: List<String> = emptyList()) {
    addJsonObject {
        put("type", "function")
        putJsonObject("function") {
            put("name", name)
            put("description", desc)
            putJsonObject("parameters") {
                put("type", "object")
                put("properties", JsonObject(props))
                if (required.isNotEmpty()) putJsonArray("required") { required.forEach { add(it) } }
            }
        }
    }
}

private fun prop(type: String, desc: String) = buildJsonObject { put("type", type); put("description", desc) }

private fun propEnum(desc: String, values: List<String>) = buildJsonObject {
    put("type", "string")
    put("description", desc)
    putJsonArray("enum") { values.forEach { add(it) } }
}

private fun err(m: String) = buildJsonObject { put("error", m) }
private fun JsonObject.str(k: String) = (this[k] as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }
private fun JsonObject.int(k: String) = (this[k] as? JsonPrimitive)?.intOrNull ?: str(k)?.toIntOrNull()
private fun JsonObject.date(k: String) = str(k)?.let { runCatching { LocalDate.parse(it.take(10)) }.getOrNull() }
