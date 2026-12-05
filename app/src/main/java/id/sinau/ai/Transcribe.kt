package id.sinau.ai

import android.content.Context
import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.util.Base64
import kotlinx.serialization.json.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.TimeUnit

/**
 * Transkripsi rekaman kuliah dengan AI yang sudah diatur pengguna.
 * Groq → endpoint Whisper (/audio/transcriptions). Lainnya (Gemini, OpenRouter, …) → chat completions
 * dengan potongan input_audio. Bila format terkompresi ditolak, potongan diubah ke WAV 16 kHz mono lalu dicoba lagi.
 */
object Transcriber {
    class RateLimited : Exception("Batas pemakaian AI tercapai")
    class HttpFail(val code: Int, message: String) : Exception(message)

    private val http = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(300, TimeUnit.SECONDS)
        .writeTimeout(300, TimeUnit.SECONDS)
        .build()
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val jsonType = "application/json".toMediaType()

    private const val PROMPT =
        "Transkripsikan rekaman kuliah ini kata demi kata dalam bahasa aslinya (biasanya Bahasa Indonesia, kadang istilah Inggris). " +
            "Tulis hanya transkripnya, tanpa komentar atau ringkasan. Tandai bagian yang tidak jelas dengan [tidak jelas]. " +
            "Kalau tidak ada ucapan sama sekali, tulis [hening]."

    private fun url(cfg: AiConfig, path: String) = cfg.baseUrl.trim().trimEnd('/') + "/" + path

    /** Dipanggil di thread IO. */
    fun transcribe(ctx: Context, cfg: AiConfig, file: File, ext: String): String {
        val groq = cfg.provider == AiProvider.Groq.name
        val prefs = ctx.getSharedPreferences("sinau_ai_audio", Context.MODE_PRIVATE)
        if (!prefs.getBoolean("wav", false)) {
            try {
                return if (groq) whisper(cfg, file, ext) else chatAudio(cfg, file.readBytes(), ext)
            } catch (e: HttpFail) {
                if (e.code != 400 && e.code != 415 && e.code != 422) throw e
            }
        }
        // Format terkompresi ditolak → WAV 16 kHz mono (lebih besar, tapi diterima semua penyedia).
        val wav = File(file.parentFile, file.nameWithoutExtension + ".wav")
        try {
            if (!wav.exists() || wav.length() < 100) AudioWav.toWav(file, wav)
            val t = if (groq) whisper(cfg, wav, "wav") else chatAudio(cfg, wav.readBytes(), "wav")
            prefs.edit().putBoolean("wav", true).apply()
            return t
        } finally {
            wav.delete()
        }
    }

    private fun chatAudio(cfg: AiConfig, bytes: ByteArray, format: String): String {
        val b64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
        val payload = buildJsonObject {
            put("model", cfg.model.trim())
            putJsonArray("messages") {
                addJsonObject {
                    put("role", "user")
                    putJsonArray("content") {
                        addJsonObject { put("type", "text"); put("text", PROMPT) }
                        addJsonObject {
                            put("type", "input_audio")
                            putJsonObject("input_audio") {
                                put("data", b64)
                                put("format", format)
                            }
                        }
                    }
                }
            }
        }
        val req = Request.Builder().url(url(cfg, "chat/completions"))
            .header("Authorization", "Bearer ${cfg.apiKey.trim()}")
            .header("X-Title", "Sinau")
            .post(payload.toString().toRequestBody(jsonType)).build()
        http.newCall(req).execute().use { r ->
            val body = r.body?.string().orEmpty()
            check(r.code, body)
            val choice = (json.parseToJsonElement(body).jsonObject["choices"] as? JsonArray)?.firstOrNull() as? JsonObject
            val msg = choice?.get("message") as? JsonObject ?: throw HttpFail(-1, "Respons AI kosong.")
            return contentText(msg["content"])
        }
    }

    private fun whisper(cfg: AiConfig, file: File, ext: String): String {
        val mime = when (ext) {
            "ogg" -> "audio/ogg"
            "wav" -> "audio/wav"
            else -> "audio/aac"
        }
        val body = MultipartBody.Builder().setType(MultipartBody.FORM)
            .addFormDataPart("file", "kuliah.$ext", file.asRequestBody(mime.toMediaType()))
            .addFormDataPart("model", "whisper-large-v3-turbo")
            .addFormDataPart("language", "id")
            .addFormDataPart("response_format", "text")
            .addFormDataPart("temperature", "0")
            .build()
        val req = Request.Builder().url(url(cfg, "audio/transcriptions"))
            .header("Authorization", "Bearer ${cfg.apiKey.trim()}")
            .post(body).build()
        http.newCall(req).execute().use { r ->
            val text = r.body?.string().orEmpty()
            check(r.code, text)
            return text.trim()
        }
    }

    private fun check(code: Int, body: String) {
        if (code in 200..299) return
        val detail = runCatching {
            val el = json.parseToJsonElement(body)
            val obj = (if (el is JsonArray) el.firstOrNull() else el) as? JsonObject
            ((obj?.get("error") as? JsonObject)?.get("message") as? JsonPrimitive)?.contentOrNull
        }.getOrNull().orEmpty().take(200)
        when (code) {
            429 -> throw RateLimited()
            401, 403 -> throw HttpFail(code, "API key ditolak ($code).")
            else -> throw HttpFail(code, "Error $code dari penyedia AI. $detail".trim())
        }
    }

    /** Ringkasan kuliah (markdown) dari transkrip lengkap. */
    suspend fun summarize(cfg: AiConfig, course: String?, date: String, transcript: String): String {
        val prompt = "Ini transkrip rekaman kuliah" + (course?.let { " $it" } ?: "") + " tanggal $date.\n" +
            "Buat catatan kuliah dalam markdown Bahasa Indonesia dengan bagian:\n" +
            "## Ringkasan (3–5 kalimat)\n## Poin penting (poin-poin sesuai alur kuliah, sebut menit bila jelas)\n" +
            "## Istilah\n## Tugas, tenggat & pengumuman (tulis 'Tidak ada' bila dosen tidak menyebutkan)\n" +
            "## Pertanyaan untuk diulang (3–5)\n" +
            "Jangan mengarang hal yang tidak ada di transkrip.\n\n---\n" + transcript.take(200_000)
        val msg = LlmClient().complete(cfg, listOf(buildJsonObject { put("role", "user"); put("content", prompt) }), null)
        return contentText(msg["content"]).trim()
    }
}

/** Dekode audio (OGG/Opus, AAC) ke WAV 16 kHz mono 16-bit, langsung ditulis ke file supaya hemat memori. */
object AudioWav {
    private const val OUT_RATE = 16_000

    fun toWav(src: File, dst: File) {
        val ex = MediaExtractor()
        ex.setDataSource(src.path)
        val track = (0 until ex.trackCount).firstOrNull {
            ex.getTrackFormat(it).getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true
        } ?: error("Tidak ada audio di rekaman")
        ex.selectTrack(track)
        val fmt = ex.getTrackFormat(track)
        val codec = MediaCodec.createDecoderByType(fmt.getString(MediaFormat.KEY_MIME)!!)
        codec.configure(fmt, null, null, 0)
        codec.start()
        var inRate = fmt.getInteger(MediaFormat.KEY_SAMPLE_RATE)
        var channels = fmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceAtLeast(1)
        var isFloat = false
        val out = RandomAccessFile(dst, "rw")
        out.setLength(0)
        out.write(ByteArray(44))
        var dataBytes = 0L
        var acc = 0L
        var sum = 0L
        var count = 0
        val outBuf = ByteBuffer.allocate(8192).order(ByteOrder.LITTLE_ENDIAN)
        fun emit(s: Int) {
            outBuf.putShort(s.coerceIn(-32768, 32767).toShort())
            if (outBuf.remaining() < 2) {
                out.write(outBuf.array(), 0, outBuf.position())
                dataBytes += outBuf.position()
                outBuf.clear()
            }
        }
        try {
            val info = MediaCodec.BufferInfo()
            var inputDone = false
            var idle = 0
            while (true) {
                if (!inputDone) {
                    val i = codec.dequeueInputBuffer(10_000)
                    if (i >= 0) {
                        val buf = codec.getInputBuffer(i)!!
                        val n = ex.readSampleData(buf, 0)
                        if (n < 0) {
                            codec.queueInputBuffer(i, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            inputDone = true
                        } else {
                            codec.queueInputBuffer(i, 0, n, ex.sampleTime, 0)
                            ex.advance()
                        }
                    }
                }
                val o = codec.dequeueOutputBuffer(info, 10_000)
                if (o == MediaCodec.INFO_TRY_AGAIN_LATER) {
                    // Pengaman: dekoder yang tidak pernah mengirim akhir-stream.
                    if (inputDone && ++idle > 300) break
                    continue
                }
                idle = 0
                if (o == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    val f = codec.outputFormat
                    inRate = f.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                    channels = f.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceAtLeast(1)
                    isFloat = f.containsKey(MediaFormat.KEY_PCM_ENCODING) &&
                        f.getInteger(MediaFormat.KEY_PCM_ENCODING) == AudioFormat.ENCODING_PCM_FLOAT
                } else if (o >= 0) {
                    val buf = codec.getOutputBuffer(o)!!.order(ByteOrder.LITTLE_ENDIAN)
                    buf.position(info.offset)
                    buf.limit(info.offset + info.size)
                    val bytesPer = if (isFloat) 4 else 2
                    val frames = info.size / (bytesPer * channels)
                    repeat(frames) {
                        var mix = 0
                        repeat(channels) {
                            mix += if (isFloat) (buf.float * 32767f).toInt() else buf.short.toInt()
                        }
                        // Turunkan laju sampel dengan rata-rata (cukup untuk suara).
                        sum += mix / channels
                        count++
                        acc += OUT_RATE
                        if (acc >= inRate) {
                            acc -= inRate
                            emit((sum / count).toInt())
                            sum = 0
                            count = 0
                        }
                    }
                    codec.releaseOutputBuffer(o, false)
                    if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) break
                }
            }
            if (outBuf.position() > 0) {
                out.write(outBuf.array(), 0, outBuf.position())
                dataBytes += outBuf.position()
            }
            // Header WAV
            val h = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
            h.put("RIFF".toByteArray()).putInt((36 + dataBytes).toInt()).put("WAVE".toByteArray())
            h.put("fmt ".toByteArray()).putInt(16).putShort(1).putShort(1).putInt(OUT_RATE).putInt(OUT_RATE * 2)
                .putShort(2).putShort(16)
            h.put("data".toByteArray()).putInt(dataBytes.toInt())
            out.seek(0)
            out.write(h.array())
        } finally {
            runCatching { codec.stop() }
            runCatching { codec.release() }
            runCatching { ex.release() }
            out.close()
        }
    }
}
