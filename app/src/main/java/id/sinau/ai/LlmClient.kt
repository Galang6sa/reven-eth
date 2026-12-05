package id.sinau.ai

import android.content.Context
import android.util.Base64
import id.sinau.data.CryptoBox
import kotlinx.coroutines.Dispatchers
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

class LlmError(message: String) : Exception(message)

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
        )
    }

    fun save(c: AiConfig) {
        val e = prefs.edit()
            .putString("provider", c.provider)
            .putString("base", c.baseUrl)
            .putString("model", c.model)
        if (c.apiKey.isBlank()) e.remove("key")
        else e.putString("key", Base64.encodeToString(CryptoBox.encrypt(c.apiKey.toByteArray()), Base64.NO_WRAP))
        e.apply()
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
            if (!r.isSuccessful) throw LlmError(errorText(r.code, body))
            val data = json.parseToJsonElement(body).jsonObject["data"] as? JsonArray ?: JsonArray(emptyList())
            data.mapNotNull { ((it as? JsonObject)?.get("id") as? JsonPrimitive)?.contentOrNull?.removePrefix("models/") }
                .distinct().sorted()
        }
    }

    suspend fun complete(cfg: AiConfig, messages: List<JsonObject>, tools: JsonArray?): JsonObject = withContext(Dispatchers.IO) {
        val payload = buildJsonObject {
            put("model", cfg.model.trim())
            put("messages", JsonArray(messages))
            if (tools != null) {
                put("tools", tools)
                put("tool_choice", "auto")
            }
        }
        http.newCall(request(cfg, "chat/completions").post(payload.toString().toRequestBody(jsonType)).build()).execute().use { r ->
            val body = r.body?.string().orEmpty()
            if (!r.isSuccessful) throw LlmError(errorText(r.code, body))
            val choice = (json.parseToJsonElement(body).jsonObject["choices"] as? JsonArray)?.firstOrNull() as? JsonObject
            choice?.get("message") as? JsonObject ?: throw LlmError("Respons AI kosong.")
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

    /**
     * [images] = JPEG base64 (tanpa prefiks). Gambar hanya dikirim pada giliran ini; setelah selesai,
     * riwayat menyimpan teksnya saja supaya percakapan berikutnya tidak membawa data gambar yang besar.
     */
    suspend fun ask(
        cfg: AiConfig,
        system: String,
        text: String,
        images: List<String> = emptyList(),
        /** Teks pengganti di riwayat setelah giliran ini (mis. isi dokumen lampiran diganti keterangan singkat). */
        light: String? = null,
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
                val reply = client.complete(cfg, listOf(sys) + history, tools.spec)
                history += reply
                val calls = reply["tool_calls"] as? JsonArray
                if (calls.isNullOrEmpty()) {
                    lighten()
                    trim()
                    return contentText(reply["content"]).ifBlank { "Maaf, aku belum punya jawaban." }
                }
                for (call in calls) {
                    val o = call as? JsonObject ?: continue
                    val fn = o["function"] as? JsonObject
                    val name = (fn?.get("name") as? JsonPrimitive)?.contentOrNull.orEmpty()
                    val args = when (val a = fn?.get("arguments")) {
                        null -> "{}"
                        is JsonPrimitive -> a.contentOrNull.orEmpty()
                        else -> a.toString()
                    }
                    onTool(name)
                    val result = tools.execute(name, args)
                    history += buildJsonObject {
                        put("role", "tool")
                        put("tool_call_id", (o["id"] as? JsonPrimitive)?.contentOrNull.orEmpty())
                        put("content", result)
                    }
                }
            }
            lighten()
            trim()
            return "Permintaannya terlalu panjang untuk diselesaikan sekaligus. Coba lebih spesifik."
        } catch (e: Exception) {
            while (history.size > mark) history.removeAt(history.lastIndex)
            throw e
        }
    }

    /** Pangkas riwayat di batas pesan pengguna supaya pasangan tool-call tidak terpotong. */
    private fun trim() {
        while (history.size > 30) {
            history.removeAt(0)
            while (history.isNotEmpty() && (history[0]["role"] as? JsonPrimitive)?.contentOrNull != "user") history.removeAt(0)
        }
    }
}
