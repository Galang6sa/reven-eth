package id.sinau.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.*
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

@Entity data class Course(
    @PrimaryKey val id: Int, val kuliahAsal: Int, val schema: Int, val nama: String,
    val dosen: String, val nomorDosen: Int?, val kelas: String, val colorIndex: Int,
)
@Entity(primaryKeys = ["courseId", "day", "start"])
data class Slot(val courseId: Int, val day: Int, val start: String, val end: String, val room: String?)
@Entity data class Task(
    @PrimaryKey val id: Int, val courseId: Int, val title: String, val description: String?,
    val deadline: Long?, val submittedAt: Long?, val grade: Double?, val fileUrls: String,
    val lecturerNote: String?, val submissionFile: String?,
)
@Entity data class Exam(
    @PrimaryKey val id: Int, val courseId: Int, val jenis: Int,
    val start: Long?, val end: Long?, val room: String?, val url: String?,
)
@Entity data class Notif(
    @PrimaryKey val id: String, val code: String, val text: String,
    val urlWeb: String?, val related: String?, val createdAt: Long, val unread: Boolean,
)
@Entity(primaryKeys = ["courseId", "key"])
data class Session(val courseId: Int, val key: String, val time: Long, val attended: Boolean)
@Entity(primaryKeys = ["courseId", "id"])
data class Materi(val courseId: Int, val id: String, val title: String, val url: String?, val date: Long?, val position: Int)
/** Satu-satunya data pribadi. Kolomnya jangan diubah tanpa menyesuaikan rescueNotes(). */
@Entity data class Note(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val courseId: Int?, val title: String, val body: String,
    val createdAt: Long, val updatedAt: Long,
)

@Dao
abstract class SinauDao {
    @Upsert abstract suspend fun upsertCourses(x: List<Course>)
    @Query("DELETE FROM Course WHERE id NOT IN (:keep)") abstract suspend fun pruneCourses(keep: List<Int>)
    @Query("SELECT * FROM Course ORDER BY nama") abstract fun courses(): Flow<List<Course>>
    @Query("SELECT * FROM Course ORDER BY id") abstract suspend fun courseList(): List<Course>
    @Query("SELECT COUNT(*) FROM Course") abstract suspend fun courseCount(): Int

    @Query("DELETE FROM Slot") abstract suspend fun clearSlots()
    @Insert(onConflict = OnConflictStrategy.REPLACE) abstract suspend fun insertSlots(x: List<Slot>)
    @Transaction open suspend fun replaceSlots(x: List<Slot>) { clearSlots(); insertSlots(x) }
    @Query("SELECT * FROM Slot") abstract fun slots(): Flow<List<Slot>>
    @Query("SELECT * FROM Slot") abstract suspend fun slotList(): List<Slot>

    @Upsert abstract suspend fun upsertTasks(x: List<Task>)
    @Query("DELETE FROM Task WHERE courseId = :courseId AND id NOT IN (:keep)")
    abstract suspend fun pruneTasks(courseId: Int, keep: List<Int>)
    @Query("SELECT * FROM Task ORDER BY deadline") abstract fun tasks(): Flow<List<Task>>
    @Query("SELECT * FROM Task") abstract suspend fun taskList(): List<Task>

    @Upsert abstract suspend fun upsertExams(x: List<Exam>)
    @Query("SELECT * FROM Exam ORDER BY start") abstract fun exams(): Flow<List<Exam>>

    @Upsert abstract suspend fun upsertNotifs(x: List<Notif>)
    @Query("SELECT id FROM Notif") abstract suspend fun notifIds(): List<String>
    @Query("SELECT COUNT(*) FROM Notif") abstract suspend fun notifCount(): Int
    @Query("UPDATE Notif SET unread = :unread WHERE id = :id") abstract suspend fun setUnread(id: String, unread: Boolean)
    @Query("UPDATE Notif SET unread = 0") abstract suspend fun markAllRead()
    @Query("SELECT * FROM Notif WHERE code = :code AND createdAt >= :since ORDER BY createdAt DESC")
    abstract suspend fun notifsSince(code: String, since: Long): List<Notif>
    @Query("SELECT * FROM Notif ORDER BY createdAt DESC") abstract fun notifs(): Flow<List<Notif>>

    @Query("DELETE FROM Session WHERE courseId = :courseId") abstract suspend fun clearSessions(courseId: Int)
    @Insert(onConflict = OnConflictStrategy.REPLACE) abstract suspend fun insertSessions(x: List<Session>)
    @Transaction open suspend fun replaceSessions(courseId: Int, x: List<Session>) {
        clearSessions(courseId); insertSessions(x)
    }
    @Query("SELECT * FROM Session ORDER BY time") abstract fun sessions(): Flow<List<Session>>

    @Query("DELETE FROM Materi WHERE courseId = :courseId") abstract suspend fun clearMateri(courseId: Int)
    @Insert(onConflict = OnConflictStrategy.REPLACE) abstract suspend fun insertMateri(x: List<Materi>)
    @Transaction open suspend fun replaceMateri(courseId: Int, x: List<Materi>) {
        clearMateri(courseId); insertMateri(x)
    }
    @Query("SELECT * FROM Materi ORDER BY courseId, position") abstract fun materi(): Flow<List<Materi>>

    @Query("SELECT * FROM Note ORDER BY updatedAt DESC") abstract fun notes(): Flow<List<Note>>
    @Query("SELECT * FROM Note ORDER BY updatedAt DESC") abstract suspend fun noteList(): List<Note>
    @Insert(onConflict = OnConflictStrategy.REPLACE) abstract suspend fun saveNote(n: Note): Long
    @Query("DELETE FROM Note WHERE id = :id") abstract suspend fun deleteNote(id: Long)
}

private const val DB_VERSION = 3

@Database(
    entities = [Course::class, Slot::class, Task::class, Exam::class, Notif::class, Session::class, Materi::class, Note::class],
    version = DB_VERSION,
    exportSchema = false,
)
abstract class SinauDb : RoomDatabase() {
    abstract fun dao(): SinauDao

    companion object {
        @Volatile private var instance: SinauDb? = null

        fun get(ctx: Context): SinauDb = instance ?: synchronized(this) {
            instance ?: build(ctx).also { instance = it }
        }

        /** Cache ETHOL boleh dibuang saat skema berubah; catatan diselamatkan dulu lalu dimasukkan kembali. */
        private fun build(ctx: Context): SinauDb {
            val rescued = rescueNotes(ctx).toMutableList()
            return Room.databaseBuilder(ctx, SinauDb::class.java, "sinau.db")
                .fallbackToDestructiveMigration()
                .addCallback(object : Callback() {
                    override fun onOpen(db: SupportSQLiteDatabase) {
                        rescued.forEach { db.insert("Note", SQLiteDatabase.CONFLICT_REPLACE, it) }
                        rescued.clear()
                    }
                })
                .build()
        }

        private fun rescueNotes(ctx: Context): List<ContentValues> {
            val f = ctx.getDatabasePath("sinau.db")
            if (!f.exists()) return emptyList()
            return runCatching {
                SQLiteDatabase.openDatabase(f.path, null, SQLiteDatabase.OPEN_READWRITE).use { db ->
                    if (db.version >= DB_VERSION) return@use emptyList()
                    db.rawQuery("SELECT id, courseId, title, body, createdAt, updatedAt FROM Note", null).use { c ->
                        buildList {
                            while (c.moveToNext()) add(ContentValues().apply {
                                put("id", c.getLong(0))
                                if (c.isNull(1)) putNull("courseId") else put("courseId", c.getInt(1))
                                put("title", c.getString(2))
                                put("body", c.getString(3))
                                put("createdAt", c.getLong(4))
                                put("updatedAt", c.getLong(5))
                            })
                        }
                    }
                }
            }.getOrDefault(emptyList())
        }
    }
}
