package id.sinau.ai

import android.content.Context
import android.util.Base64
import id.sinau.data.CryptoBox
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

enum class AiProvider(val label: String, val baseUrl: String, val keyUrl: String, val defaultModel: String) {
    Gemini("Gemini", "https://generativelanguage.googleapis.com/v1beta/openai/", "https://aistudio.google.com/app/apikey", "gemini-3.8-flash"),
    Groq("Groq", "https://api.groq.com/openai/v1/", "https://console.groq.com/keys", ""),
    OpenRouter("OpenRouter", "https://openrouter.ai/api/v1/", "https://openrouter.ai/keys", ""),
    Lainnya("Lainnya", "", "", ""),
}

data class AiConfig(
    val provider: String = AiProvider.Gemini.name,
    val baseUrl: String = AiProvider.Gemini.baseUrl,
    val model: String = AiProvider.Gemini.defaultModel,
    val apiKey: String = "",
    /** Dipakai otomatis bila model utama sibuk/kena batas (penyedia & API key sama). */
    val fallbackModel: String = "",
    /** Mode hemat kuota: riwayat lebih pendek, ringkasan lebih cepat, tanpa judul AI. */
    val saver: Boolean = false,
) {
    val ready: Boolean get() = baseUrl.isNotBlank() && model.isNotBlank() && apiKey.isNotBlank()
}

data class ChatMsg(
    val role: String,
    val text: String,
    val proposal: List<StudyBlock>? = null,
    val added: Boolean = false,
    /** id baris di database riwayat chat (0 = belum disimpan). */
    val id: Long = 0,
    /** Aksi yang menunggu persetujuan, sumber, saran lanjutan, gambar terlampir. */
    val extras: ChatExtras = ChatExtras(),
)

/** [code] = status HTTP (0 bila bukan galat HTTP). */
class LlmError(message: String, val code: Int = 0) : Exception(message) {
    /** Galat yang layak dicoba ulang dengan model cadangan. */
    val transient: Boolean get() = code == 429 || code == 404 || code >= 500
}

/** Konfigurasi AI; API key dienkripsi dengan kunci Android Keystore yang sama dengan cookie ETHOL. */
class AiSettings(context: Context) {
    private val prefs = context.getSharedPreferences("sinau_ai", Context.MODE_PRIVATE)

    fun load(): AiConfig {
        val d = AiConfig()
        val key = prefs.getString("key", null)?.let { enc ->
            runCatching { String(CryptoBox.decrypt(Base64.decode(enc, Base64.NO_WRAP))) }.getOrNull()
        }.orEmpty()
        return AiConfig(
            provider = prefs.getString("provider", null) ?: d.provider,
            baseUrl = prefs.getString("base", null) ?: d.baseUrl,
            model = prefs.getString("model", null) ?: d.model,
            apiKey = key,
            fallbackModel = prefs.getString("fallback", null).orEmpty(),
            saver = prefs.getBoolean("saver", false),
        )
    }

    fun save(c: AiConfig) {
        val e = prefs.edit()
            .putString("provider", c.provider)
            .putString("base", c.baseUrl)
            .putString("model", c.model)
            .putString("fallback", c.fallbackModel.trim())
            .putBoolean("saver", c.saver)
        if (c.apiKey.isBlank()) e.remove("key")
        else e.putString("key", Base64.encodeToString(CryptoBox.encrypt(c.apiKey.toByteArray()), Base64.NO_WRAP))
        e.apply()
    }
}

/** Pemakaian AI per hari (jumlah permintaan & token yang dilaporkan penyedia), untuk ditampilkan di Pengaturan. */
object AiUsage {
    private var prefs: android.content.SharedPreferences? = null
    fun init(ctx: Context) {
        prefs = ctx.applicationContext.getSharedPreferences("sinau_ai_usage", Context.MODE_PRIVATE)
    }

    private fun today() = java.time.LocalDate.now(id.sinau.WIB).toString()

    @Synchronized
    fun record(tokens: Int) {
        val p = prefs ?: return
        val d = today()
        val sameDay = p.getString("day", null) == d
        p.edit()
            .putString("day", d)
            .putInt("req", (if (sameDay) p.getInt("req", 0) else 0) + 1)
            .putInt("tok", (if (sameDay) p.getInt("tok", 0) else 0) + tokens.coerceAtLeast(0))
            .apply()
    }

    /** (permintaan, token) hari ini. */
    fun today(ctx: Context): Pair<Int, Int> {
        val p = prefs ?: ctx.getSharedPreferences("sinau_ai_usage", Context.MODE_PRIVATE)
        return if (p.getString("day", null) == today()) p.getInt("req", 0) to p.getInt("tok", 0) else 0 to 0
    }
}

fun contentText(el: JsonElement?): String = when (el) {
    null, is JsonNull -> ""
    is JsonPrimitive -> el.content
    is JsonArray -> el.joinToString("") { part -> ((part as? JsonObject)?.get("text") as? JsonPrimitive)?.content.orEmpty() }
    else -> ""
}

/** Klien chat-completions format OpenAI (dipakai Gemini, Groq, OpenRouter, dll). */
class LlmClient {
    private val http = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .build()
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val jsonType = "application/json".toMediaType()

    private fun request(cfg: AiConfig, path: String): Request.Builder =
        Request.Builder().url(cfg.baseUrl.trim().trimEnd('/') + "/" + path)
            .header("Authorization", "Bearer ${cfg.apiKey.trim()}")
            .header("X-Title", "Sinau")

    suspend fun models(cfg: AiConfig): List<String> = withContext(Dispatchers.IO) {
        http.newCall(request(cfg, "models").get().build()).execute().use { r ->
            val body = r.body?.string().orEmpty()
            if (!r.isSuccessful) throw LlmError(errorText(r.code, body), r.code)
            val data = json.parseToJsonElement(body).jsonObject["data"] as? JsonArray ?: JsonArray(emptyList())
            data.mapNotNull { ((it as? JsonObject)?.get("id") as? JsonPrimitive)?.contentOrNull?.removePrefix("models/") }
                .distinct().sorted()
        }
    }

    private fun payload(cfg: AiConfig, messages: List<JsonObject>, tools: JsonArray?, maxTokens: Int?, stream: Boolean) = buildJsonObject {
        put("model", cfg.model.trim())
        put("messages", JsonArray(if (isGemini(cfg)) withSignatures(messages) else messages))
        if (tools != null) {
            put("tools", tools)
            put("tool_choice", "auto")
        }
        maxTokens?.let { put("max_tokens", it) }
        if (stream) put("stream", true)
    }

    private fun isGemini(cfg: AiConfig) = cfg.baseUrl.contains("generativelanguage.googleapis.com")

    /**
     * Gemini 3 menolak tool call di riwayat yang tidak membawa thought_signature. Riwayat yang tersimpan sebelum
     * perbaikan ini tidak punya tanda tangan, jadi tool call pertama tiap pesan diberi penanda lewati resmi dari Google.
     */
    private fun withSignatures(messages: List<JsonObject>): List<JsonObject> = messages.map { m ->
        val calls = m["tool_calls"] as? JsonArray
        if ((m["role"] as? JsonPrimitive)?.contentOrNull != "assistant" || calls.isNullOrEmpty()) return@map m
        val first = calls.first() as? JsonObject ?: return@map m
        val sig = ((first["extra_content"] as? JsonObject)?.get("google") as? JsonObject)?.get("thought_signature")
        if (sig != null) return@map m
        val patched = JsonObject(first + ("extra_content" to buildJsonObject {
            putJsonObject("google") { put("thought_signature", "skip_thought_signature_validator") }
        }))
        JsonObject(m + ("tool_calls" to JsonArray(listOf(patched) + calls.drop(1))))
    }

    private fun usageOf(o: JsonObject?): Int {
        val u = o?.get("usage") as? JsonObject ?: return 0
        return (u["total_tokens"] as? JsonPrimitive)?.intOrNull
            ?: (((u["prompt_tokens"] as? JsonPrimitive)?.intOrNull ?: 0) + ((u["completion_tokens"] as? JsonPrimitive)?.intOrNull ?: 0))
    }

    suspend fun complete(cfg: AiConfig, messages: List<JsonObject>, tools: JsonArray?, maxTokens: Int? = null): JsonObject =
        withContext(Dispatchers.IO) {
            val body = payload(cfg, messages, tools, maxTokens, false)
            http.newCall(request(cfg, "chat/completions").post(body.toString().toRequestBody(jsonType)).build()).execute().use { r ->
                val text = r.body?.string().orEmpty()
                if (!r.isSuccessful) throw LlmError(errorText(r.code, text), r.code)
                val root = json.parseToJsonElement(text).jsonObject
                AiUsage.record(usageOf(root))
                val choice = (root["choices"] as? JsonArray)?.firstOrNull() as? JsonObject
                choice?.get("message") as? JsonObject ?: throw LlmError("Respons AI kosong.")
            }
        }

    /**
     * Sama seperti [complete] tapi teks dikirim bertahap ke [onDelta] (Server-Sent Events).
     * Potongan tool_calls digabung lagi jadi pesan utuh. Bila penyedia tidak mendukung streaming, pakai [complete].
     */
    suspend fun stream(
        cfg: AiConfig,
        messages: List<JsonObject>,
        tools: JsonArray?,
        onDelta: (String) -> Unit,
    ): JsonObject = withContext(Dispatchers.IO) {
        val body = payload(cfg, messages, tools, null, true)
        val call = http.newCall(request(cfg, "chat/completions").header("Accept", "text/event-stream")
            .post(body.toString().toRequestBody(jsonType)).build())
        val job = coroutineContext[kotlinx.coroutines.Job]
        val handle = job?.invokeOnCompletion { if (it != null) call.cancel() }
        try {
            call.execute().use { r ->
                if (!r.isSuccessful) {
                    val text = r.body?.string().orEmpty()
                    throw LlmError(errorText(r.code, text), r.code)
                }
                val type = r.header("Content-Type").orEmpty()
                val src = r.body?.source() ?: throw LlmError("Respons AI kosong.")
                if (!type.contains("event-stream")) {
                    // Penyedia mengabaikan "stream": jawabannya JSON biasa.
                    val root = json.parseToJsonElement(src.readUtf8()).jsonObject
                    AiUsage.record(usageOf(root))
                    val msg = ((root["choices"] as? JsonArray)?.firstOrNull() as? JsonObject)?.get("message") as? JsonObject
                        ?: throw LlmError("Respons AI kosong.")
                    contentText(msg["content"]).takeIf { it.isNotEmpty() }?.let(onDelta)
                    return@withContext msg
                }
                val content = StringBuilder()
                val calls = sortedMapOf<Int, Triple<StringBuilder, StringBuilder, StringBuilder>>() // id, name, args
                // Gemini 3: thought_signature ada di extra_content (per tool call atau di delta); WAJIB dikirim balik.
                val callExtra = mutableMapOf<Int, JsonObject>()
                var msgExtra: JsonObject? = null
                var tokens = 0
                while (true) {
                    ensureActive()
                    val line = src.readUtf8Line() ?: break
                    if (!line.startsWith("data:")) continue
                    val data = line.removePrefix("data:").trim()
                    if (data == "[DONE]") break
                    if (data.isEmpty()) continue
                    val obj = runCatching { json.parseToJsonElement(data).jsonObject }.getOrNull() ?: continue
                    (obj["error"] as? JsonObject)?.let { e ->
                        throw LlmError(((e["message"] as? JsonPrimitive)?.contentOrNull ?: "Error dari penyedia AI.").take(200),
                            (e["code"] as? JsonPrimitive)?.intOrNull ?: 0)
                    }
                    usageOf(obj).takeIf { it > 0 }?.let { tokens = it }
                    val delta = ((obj["choices"] as? JsonArray)?.firstOrNull() as? JsonObject)?.get("delta") as? JsonObject ?: continue
                    (delta["extra_content"] as? JsonObject)?.let { msgExtra = mergeExtra(msgExtra, it) }
                    val piece = contentText(delta["content"])
                    if (piece.isNotEmpty()) {
                        content.append(piece)
                        onDelta(piece)
                    }
                    (delta["tool_calls"] as? JsonArray)?.forEachIndexed { pos, el ->
                        val tc = el as? JsonObject ?: return@forEachIndexed
                        val fn0 = tc["function"] as? JsonObject
                        // Gemini kadang tidak mengirim "index": potongan berisi id/nama baru = tool call baru.
                        val starts = tc["id"] != null || fn0?.get("name") != null
                        val idx = (tc["index"] as? JsonPrimitive)?.intOrNull
                            ?: if (starts && calls.isNotEmpty() && calls[calls.lastKey()]?.second?.isNotEmpty() == true) calls.lastKey() + 1
                            else if (calls.isEmpty()) pos else calls.lastKey()
                        val slot = calls.getOrPut(idx) { Triple(StringBuilder(), StringBuilder(), StringBuilder()) }
                        (tc["extra_content"] as? JsonObject)?.let { callExtra[idx] = mergeExtra(callExtra[idx], it) }
                        (tc["id"] as? JsonPrimitive)?.contentOrNull?.let { if (slot.first.isEmpty()) slot.first.append(it) }
                        val fn = tc["function"] as? JsonObject
                        (fn?.get("name") as? JsonPrimitive)?.contentOrNull?.let { if (slot.second.isEmpty()) slot.second.append(it) }
                        when (val a = fn?.get("arguments")) {
                            is JsonPrimitive -> a.contentOrNull?.let { slot.third.append(it) }
                            is JsonObject -> slot.third.append(a.toString())
                            else -> Unit
                        }
                    }
                }
                AiUsage.record(tokens)
                buildJsonObject {
                    put("role", "assistant")
                    if (content.isNotEmpty() || calls.isEmpty()) put("content", content.toString())
                    // Tanda tangan di tingkat pesan dipakai untuk tool call pertama bila tool call tidak membawanya sendiri.
                    if (calls.isNotEmpty() && callExtra.isEmpty() && msgExtra != null) callExtra[calls.firstKey()] = msgExtra!!
                    else if (content.isNotEmpty()) msgExtra?.let { put("extra_content", it) }
                    if (calls.isNotEmpty()) putJsonArray("tool_calls") {
                        calls.forEach { (idx, c) ->
                            addJsonObject {
                                put("id", c.first.toString().ifEmpty { "call_${idx}_${System.nanoTime() % 100000}" })
                                put("type", "function")
                                callExtra[idx]?.let { put("extra_content", it) }
                                putJsonObject("function") {
                                    put("name", c.second.toString())
                                    put("arguments", c.third.toString().ifBlank { "{}" })
                                }
                            }
                        }
                    }
                }
            }
        } finally {
            handle?.dispose()
        }
    }

    suspend fun ping(cfg: AiConfig): String {
        val msg = complete(cfg, listOf(buildJsonObject { put("role", "user"); put("content", "Balas satu kata saja: OK") }), null)
        return contentText(msg["content"]).ifBlank { "(kosong)" }.take(60)
    }

    private fun errorText(code: Int, body: String): String {
        val detail = runCatching {
            val el = json.parseToJsonElement(body)
            val obj = (if (el is JsonArray) el.firstOrNull() else el) as? JsonObject
            ((obj?.get("error") as? JsonObject)?.get("message") as? JsonPrimitive)?.contentOrNull
        }.getOrNull()
        val head = when (code) {
            400 -> "Permintaan ditolak (400)."
            401, 403 -> "API key ditolak ($code)."
            404 -> "Model atau URL tidak ditemukan (404)."
            429 -> "Batas pemakaian tercapai (429). Tunggu sebentar atau ganti model."
            else -> "Error $code dari penyedia AI."
        }
        return if (detail.isNullOrBlank()) head else "$head ${detail.take(200)}"
    }
}

/** Percakapan dengan tool-calling: AI memanggil alat lokal (jadwal, tugas, dll) sampai bisa menjawab. */
class AiSession(private val client: LlmClient, private val tools: AiTools) {
    private val history = mutableListOf<JsonObject>()

    fun reset() = history.clear()

    /** Riwayat (termasuk tool-call) untuk disimpan ke database. */
    fun snapshot(): JsonArray = JsonArray(history.toList())

    /** Pulihkan konteks percakapan lama supaya AI ingat isi chat sebelumnya. */
    fun restore(saved: JsonArray) {
        history.clear()
        saved.forEach { el -> if (el is JsonObject) history.add(el) }
        trim()
    }

    private fun role(o: JsonObject) = (o["role"] as? JsonPrimitive)?.contentOrNull

    /**
     * Buang giliran terakhir (pesan pengguna terakhir dan semua sesudahnya), untuk "Ulangi jawaban".
     * Hanya bila pesan itu memang diawali [expected] (giliran yang gagal sudah tidak ada di riwayat).
     */
    fun rollbackLastTurn(expected: String) {
        val i = history.indexOfLast { role(it) == "user" }
        if (i < 0 || !contentText(history[i]["content"]).startsWith(expected)) return
        while (history.size > i) history.removeAt(history.lastIndex)
    }

    /** Catat giliran yang dihentikan pengguna supaya konteksnya tetap ada. */
    fun rememberTurn(user: String, answer: String) {
        history += buildJsonObject { put("role", "user"); put("content", user) }
        history += buildJsonObject { put("role", "assistant"); put("content", answer) }
    }

    /**
     * Satu panggilan model; bila model utama sibuk/kena batas dan ada model cadangan, coba sekali dengan cadangan.
     * [onDelta] diisi → teks dialirkan bertahap.
     */
    private suspend fun call(
        cfg: AiConfig,
        messages: List<JsonObject>,
        onDelta: ((String) -> Unit)?,
        onNote: (String) -> Unit,
    ): JsonObject {
        suspend fun once(c: AiConfig): JsonObject =
            if (onDelta == null) client.complete(c, messages, tools.spec)
            else try {
                client.stream(c, messages, tools.spec, onDelta)
            } catch (e: LlmError) {
                // Sebagian penyedia menolak streaming + alat: ulangi tanpa streaming.
                if (e.code == 400) client.complete(c, messages, tools.spec).also { m ->
                    contentText(m["content"]).takeIf { it.isNotEmpty() }?.let(onDelta)
                } else throw e
            }
        return try {
            once(cfg)
        } catch (e: LlmError) {
            val fb = cfg.fallbackModel.trim()
            if (!e.transient || fb.isEmpty() || fb == cfg.model.trim()) throw e
            onNote("cadangan")
            once(cfg.copy(model = fb))
        }
    }

    /**
     * [images] = JPEG base64 (tanpa prefiks). Gambar hanya dikirim pada giliran ini; setelah selesai,
     * riwayat menyimpan teksnya saja supaya percakapan berikutnya tidak membawa data gambar yang besar.
     * [onDelta] menerima potongan teks jawaban akhir (streaming); null = tanpa streaming.
     */
    suspend fun ask(
        cfg: AiConfig,
        system: String,
        text: String,
        images: List<String> = emptyList(),
        /** Teks pengganti di riwayat setelah giliran ini (mis. isi dokumen lampiran diganti keterangan singkat). */
        light: String? = null,
        onDelta: ((String) -> Unit)? = null,
        onTool: (String) -> Unit,
    ): String {
        val mark = history.size
        fun lighten() {
            if ((images.isNotEmpty() || light != null) && mark < history.size) {
                val kept = (light ?: text) + if (images.isNotEmpty()) "\n[${images.size} gambar dilampirkan]" else ""
                history[mark] = buildJsonObject { put("role", "user"); put("content", kept) }
            }
        }
        try {
            history += buildJsonObject {
                put("role", "user")
                if (images.isEmpty()) {
                    put("content", text)
                } else {
                    putJsonArray("content") {
                        addJsonObject { put("type", "text"); put("text", text) }
                        images.forEach { b64 ->
                            addJsonObject {
                                put("type", "image_url")
                                putJsonObject("image_url") { put("url", "data:image/jpeg;base64,$b64") }
                            }
                        }
                    }
                }
            }
            repeat(6) {
                val sys = buildJsonObject { put("role", "system"); put("content", system) }
                val reply = call(cfg, listOf(sys) + history, onDelta, onTool)
                history += reply
                val calls = reply["tool_calls"] as? JsonArray
                if (calls.isNullOrEmpty()) {
                    lighten()
                    trim(cfg.saver)
                    return contentText(reply["content"]).ifBlank { "Maaf, aku belum punya jawaban." }
                }
                for (c in calls) {
                    val o = c as? JsonObject ?: continue
                    val fn = o["function"] as? JsonObject
                    val name = (fn?.get("name") as? JsonPrimitive)?.contentOrNull.orEmpty()
                    val args = when (val a = fn?.get("arguments")) {
                        null -> "{}"
                        is JsonPrimitive -> a.contentOrNull.orEmpty()
                        else -> a.toString()
                    }
                    onTool(name)
                    var result = tools.execute(name, args)
                    // Hemat kuota: hasil alat yang sangat panjang dipotong.
                    val cap = if (cfg.saver) 8_000 else 16_000
                    if (result.length > cap) result = result.take(cap) + "…(dipotong)"
                    history += buildJsonObject {
                        put("role", "tool")
                        put("tool_call_id", (o["id"] as? JsonPrimitive)?.contentOrNull.orEmpty())
                        put("content", result)
                    }
                }
            }
            lighten()
            trim(cfg.saver)
            return "Permintaannya terlalu panjang untuk diselesaikan sekaligus. Coba lebih spesifik."
        } catch (e: Exception) {
            while (history.size > mark) history.removeAt(history.lastIndex)
            throw e
        }
    }

    private fun size(): Int = history.sumOf { it.toString().length }

    /**
     * Ringkas obrolan panjang: bagian lama diganti satu ringkasan singkat supaya konteks tetap ingat
     * tapi kuota tidak membengkak. Dipotong di batas pesan pengguna supaya pasangan tool-call utuh.
     * Mengembalikan true bila ada yang diringkas.
     */
    suspend fun compact(cfg: AiConfig): Boolean {
        val limitChars = if (cfg.saver) 14_000 else 36_000
        val limitMsgs = if (cfg.saver) 16 else 32
        if (size() < limitChars && history.size < limitMsgs) return false
        val userIdx = history.indices.filter { role(history[it]) == "user" }
        val keepTurns = if (cfg.saver) 2 else 4
        if (userIdx.size <= keepTurns) return false
        val cut = userIdx[userIdx.size - keepTurns]
        val old = history.subList(0, cut).toList()
        val transcript = old.joinToString("\n") { m ->
            val r = role(m).orEmpty()
            val c = contentText(m["content"]).take(1500)
            when (r) {
                "tool" -> "[hasil alat] ${c.take(400)}"
                "assistant" -> if (c.isBlank()) "" else "Asisten: $c"
                else -> "Pengguna: $c"
            }
        }.take(24_000)
        val sum = runCatching {
            val msg = client.complete(
                cfg,
                listOf(buildJsonObject {
                    put("role", "user")
                    put("content", "Ringkas percakapan berikut dalam maksimal 150 kata (bahasa Indonesia): fakta penting, keputusan, " +
                        "data yang sudah dicek, dan permintaan yang belum selesai. Tanpa basa-basi.\n\n$transcript")
                }),
                null, maxTokens = 400,
            )
            contentText(msg["content"]).trim()
        }.getOrNull()?.takeIf { it.isNotBlank() } ?: return false
        val rest = history.subList(cut, history.size).toList()
        history.clear()
        history += buildJsonObject { put("role", "user"); put("content", "[Ringkasan percakapan sebelumnya]\n$sum") }
        history += buildJsonObject { put("role", "assistant"); put("content", "Oke, aku ingat ringkasan itu.") }
        history += rest
        return true
    }

    /** Batas keras: pangkas di batas pesan pengguna supaya pasangan tool-call tidak terpotong. */
    private fun trim(saver: Boolean = false) {
        val max = if (saver) 24 else 48
        while (history.size > max) {
            history.removeAt(0)
            while (history.isNotEmpty() && role(history[0]) != "user") history.removeAt(0)
        }
    }
}

/** Gabung dua objek extra_content (isi "google" digabung, nilai baru menang). */
private fun mergeExtra(old: JsonObject?, new: JsonObject): JsonObject {
    if (old == null) return new
    val g = (old["google"] as? JsonObject).orEmpty() + (new["google"] as? JsonObject).orEmpty()
    return JsonObject(old + new + ("google" to JsonObject(g)))
}
