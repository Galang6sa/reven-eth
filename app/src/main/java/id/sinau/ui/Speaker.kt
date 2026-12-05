package id.sinau.ui

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.widget.Toast
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.util.Locale

/** Bacakan jawaban AI dengan mesin suara HP (Text-to-Speech), Bahasa Indonesia bila tersedia. */
object Speaker {
    private var tts: TextToSpeech? = null
    private var ready = false
    private var pending: Pair<Long, String>? = null
    private val _speaking = MutableStateFlow<Long?>(null)
    /** id pesan yang sedang dibacakan. */
    val speaking: StateFlow<Long?> = _speaking

    private fun plain(text: String): String =
        mdPlain(text.replace(Regex("""\[([^\]]+)]\([^)]+\)"""), "$1"))
            .replace("☐ ", "").replace("☑ ", "").replace("🖼", "")
            .replace(Regex("[*_`#>]+"), "")

    fun speak(ctx: Context, id: Long, text: String) {
        val p = plain(text)
        if (p.isBlank()) return
        val t = tts
        if (t == null) {
            pending = id to p
            val app = ctx.applicationContext
            tts = TextToSpeech(app) init@{ status ->
                ready = status == TextToSpeech.SUCCESS
                if (!ready) {
                    Toast.makeText(app, "Mesin suara HP tidak tersedia.", Toast.LENGTH_SHORT).show()
                    tts = null
                    return@init
                }
                val e = tts ?: return@init
                val id0 = Locale("id", "ID")
                if (e.isLanguageAvailable(id0) >= TextToSpeech.LANG_AVAILABLE) e.language = id0
                else Toast.makeText(app, "Suara Bahasa Indonesia belum terpasang; pakai bahasa bawaan HP.", Toast.LENGTH_LONG).show()
                e.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) = Unit
                    override fun onDone(utteranceId: String?) {
                        if (utteranceId?.endsWith(":akhir") == true) _speaking.value = null
                    }
                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        _speaking.value = null
                    }
                })
                pending?.let { (pid, ptext) -> start(pid, ptext) }
                pending = null
            }
            return
        }
        if (ready) start(id, p) else pending = id to p
    }

    private fun start(id: Long, text: String) {
        val e = tts ?: return
        e.stop()
        val max = (TextToSpeech.getMaxSpeechInputLength() - 100).coerceAtLeast(500)
        val chunks = mutableListOf<String>()
        val sb = StringBuilder()
        // Potong per kalimat supaya tidak melewati batas panjang mesin suara.
        text.split(Regex("(?<=[.!?\n])\\s+")).forEach { s ->
            if (sb.length + s.length + 1 > max && sb.isNotEmpty()) {
                chunks += sb.toString()
                sb.clear()
            }
            sb.append(s).append(' ')
        }
        if (sb.isNotBlank()) chunks += sb.toString()
        _speaking.value = id
        chunks.forEachIndexed { i, c ->
            val tag = "u$id-$i" + if (i == chunks.lastIndex) ":akhir" else ""
            e.speak(c, if (i == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD, null, tag)
        }
    }

    fun stop() {
        tts?.stop()
        pending = null
        _speaking.value = null
    }
}
