package id.sinau.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File

/**
 * Satu kartu: pilihan ganda ([options] + [answer] = indeks benar) atau kartu hafalan ([back]).
 * [box] = kotak Leitner 0..5; makin tinggi makin jarang diulang. [due] = kapan muncul lagi.
 */
@Serializable
data class StudyCard(
    val id: String,
    val q: String,
    val options: List<String> = emptyList(),
    val answer: Int = -1,
    val back: String? = null,
    val explain: String? = null,
    val box: Int = 0,
    val due: Long = 0,
    val right: Int = 0,
    val wrong: Int = 0,
) {
    val isChoice: Boolean get() = options.size >= 2 && answer in options.indices
}

@Serializable
data class Deck(
    val id: String,
    val title: String,
    val courseId: Int? = null,
    val source: String? = null,
    val createdAt: Long = 0,
    val cards: List<StudyCard> = emptyList(),
)

@Serializable
data class StudyState(
    val decks: List<Deck> = emptyList(),
    /** Total jawaban (untuk rekap semester). */
    val answered: Int = 0,
    val correct: Int = 0,
)

/** Kartu belajar & kuis, disimpan sebagai JSON di memori app (tidak ikut sinkron ETHOL). */
object Study {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val _state = MutableStateFlow(StudyState())
    val state: StateFlow<StudyState> = _state
    private var file: File? = null

    /** Jeda ulang per kotak (hari): kotak 1 = besok, 2 = lusa, 3 = 4 hari, dst. */
    private val intervalDays = listOf(0L, 1L, 2L, 4L, 8L, 16L)

    @Synchronized
    fun init(ctx: Context) {
        if (file != null) return
        val f = File(ctx.applicationContext.filesDir, "study.json")
        file = f
        _state.value = runCatching { json.decodeFromString(StudyState.serializer(), f.readText()) }.getOrDefault(StudyState())
    }

    @Synchronized
    private fun update(block: (StudyState) -> StudyState) {
        val next = block(_state.value)
        _state.value = next
        val f = file ?: return
        runCatching {
            val tmp = File(f.parentFile, f.name + ".tmp")
            tmp.writeText(json.encodeToString(StudyState.serializer(), next))
            tmp.renameTo(f)
        }
    }

    fun addDeck(d: Deck) = update { s -> s.copy(decks = listOf(d) + s.decks) }
    fun deleteDeck(id: String) = update { s -> s.copy(decks = s.decks.filterNot { it.id == id }) }

    /** Benar → naik kotak & muncul lagi nanti; salah → kembali ke kotak 1, muncul lagi 10 menit. */
    fun grade(deckId: String, cardId: String, correct: Boolean) = update { s ->
        val now = System.currentTimeMillis()
        s.copy(
            answered = s.answered + 1,
            correct = s.correct + if (correct) 1 else 0,
            decks = s.decks.map { d ->
                if (d.id != deckId) d else d.copy(cards = d.cards.map { c ->
                    if (c.id != cardId) c
                    else if (correct) {
                        val box = (c.box + 1).coerceAtMost(5)
                        c.copy(box = box, due = now + intervalDays[box] * 86_400_000L, right = c.right + 1)
                    } else {
                        c.copy(box = 1, due = now + 10 * 60_000L, wrong = c.wrong + 1)
                    }
                })
            },
        )
    }

    fun exportJson(): String = json.encodeToString(StudyState.serializer(), _state.value)

    fun importJson(s: String) {
        val o = runCatching { json.decodeFromString(StudyState.serializer(), s) }.getOrNull() ?: return
        update { cur -> cur.copy(decks = cur.decks + o.decks.filter { d -> cur.decks.none { it.id == d.id } }) }
    }

    fun dueCount(d: Deck, now: Long = System.currentTimeMillis()) = d.cards.count { it.due <= now }
}
