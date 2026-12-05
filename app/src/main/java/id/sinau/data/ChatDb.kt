package id.sinau.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

/**
 * Riwayat chat AI disimpan di database terpisah dari cache ETHOL.
 * Cache ETHOL boleh dibuang saat skemanya berubah; riwayat chat tidak ikut terhapus.
 */
@Entity
data class ChatThread(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val createdAt: Long,
    val updatedAt: Long,
    /** Riwayat format OpenAI (termasuk tool-call) dalam JSON, supaya konteks AI bisa dipulihkan. */
    val context: String = "[]",
)

@Entity(indices = [Index("threadId")])
data class ChatMessage(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val threadId: Long,
    val role: String,
    val text: String,
    /** Usulan blok belajar (JSON) bila ada. */
    val proposal: String? = null,
    val added: Boolean = false,
    val createdAt: Long,
)

@Dao
abstract class ChatDao {
    @Query("SELECT * FROM ChatThread ORDER BY updatedAt DESC") abstract fun threads(): Flow<List<ChatThread>>
    @Query("SELECT * FROM ChatThread ORDER BY updatedAt DESC") abstract suspend fun threadList(): List<ChatThread>
    @Query("SELECT * FROM ChatThread WHERE id = :id") abstract suspend fun thread(id: Long): ChatThread?
    @Query("SELECT * FROM ChatMessage WHERE threadId = :threadId ORDER BY id") abstract suspend fun messages(threadId: Long): List<ChatMessage>
    @Query("SELECT * FROM ChatMessage WHERE text LIKE '%' || :q || '%' ORDER BY id DESC LIMIT 20") abstract suspend fun search(q: String): List<ChatMessage>

    @Insert abstract suspend fun insertThread(t: ChatThread): Long
    @Insert abstract suspend fun insertMessage(m: ChatMessage): Long

    @Query("UPDATE ChatThread SET context = :context, updatedAt = :updatedAt WHERE id = :id")
    abstract suspend fun updateContext(id: Long, context: String, updatedAt: Long)
    @Query("UPDATE ChatThread SET title = :title WHERE id = :id") abstract suspend fun rename(id: Long, title: String)
    @Query("UPDATE ChatMessage SET added = 1 WHERE id = :id") abstract suspend fun markAdded(id: Long)
    @Query("UPDATE ChatMessage SET proposal = :extras WHERE id = :id") abstract suspend fun setExtras(id: Long, extras: String?)

    @Query("DELETE FROM ChatMessage WHERE threadId = :id") abstract suspend fun deleteMessages(id: Long)
    @Query("DELETE FROM ChatMessage WHERE id = :id") abstract suspend fun deleteMessage(id: Long)
    @Query("DELETE FROM ChatThread WHERE id = :id") abstract suspend fun deleteThreadRow(id: Long)

    @Transaction
    open suspend fun deleteThread(id: Long) {
        deleteMessages(id)
        deleteThreadRow(id)
    }

    @Query("DELETE FROM ChatMessage") abstract suspend fun deleteAllMessages()
    @Query("DELETE FROM ChatThread") abstract suspend fun deleteAllThreads()

    @Transaction
    open suspend fun deleteAll() {
        deleteAllMessages()
        deleteAllThreads()
    }
}

@Database(entities = [ChatThread::class, ChatMessage::class], version = 1, exportSchema = false)
abstract class ChatDb : RoomDatabase() {
    abstract fun dao(): ChatDao

    companion object {
        @Volatile private var instance: ChatDb? = null

        fun get(ctx: Context): ChatDb = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(ctx.applicationContext, ChatDb::class.java, "sinau_chat.db")
                .build().also { instance = it }
        }
    }
}
