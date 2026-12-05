package id.sinau.data

import android.content.Context
import androidx.room.*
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
)
@Entity data class Exam(
    @PrimaryKey val id: Int, val courseId: Int, val jenis: Int,
    val start: Long?, val end: Long?, val room: String?, val url: String?,
)
@Entity data class Notif(
    @PrimaryKey val id: String, val code: String, val text: String,
    val urlWeb: String?, val related: String?, val createdAt: Long,
)
/** Satu sesi presensi yang dibuka dosen; attended = key-nya ada di riwayat presensimu. */
@Entity(primaryKeys = ["courseId", "key"])
data class Session(val courseId: Int, val key: String, val time: Long, val attended: Boolean)
/** Catatan milikmu (data pribadi, bukan cache: jangan pernah dihapus saat migrasi). */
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

    @Upsert abstract suspend fun upsertTasks(x: List<Task>)
    @Query("DELETE FROM Task WHERE courseId = :courseId AND id NOT IN (:keep)")
    abstract suspend fun pruneTasks(courseId: Int, keep: List<Int>)
    @Query("SELECT * FROM Task ORDER BY deadline") abstract fun tasks(): Flow<List<Task>>

    @Upsert abstract suspend fun upsertExams(x: List<Exam>)
    @Query("SELECT * FROM Exam ORDER BY start") abstract fun exams(): Flow<List<Exam>>

    @Insert(onConflict = OnConflictStrategy.IGNORE) abstract suspend fun insertNotifs(x: List<Notif>): List<Long>
    @Query("SELECT COUNT(*) FROM Notif") abstract suspend fun notifCount(): Int

    @Query("DELETE FROM Session WHERE courseId = :courseId") abstract suspend fun clearSessions(courseId: Int)
    @Insert(onConflict = OnConflictStrategy.REPLACE) abstract suspend fun insertSessions(x: List<Session>)
    @Transaction open suspend fun replaceSessions(courseId: Int, x: List<Session>) {
        clearSessions(courseId); insertSessions(x)
    }
    @Query("SELECT * FROM Session ORDER BY time") abstract fun sessions(): Flow<List<Session>>

    @Query("SELECT * FROM Note ORDER BY updatedAt DESC") abstract fun notes(): Flow<List<Note>>
    @Insert(onConflict = OnConflictStrategy.REPLACE) abstract suspend fun saveNote(n: Note): Long
    @Query("DELETE FROM Note WHERE id = :id") abstract suspend fun deleteNote(id: Long)
}

@Database(
    entities = [Course::class, Slot::class, Task::class, Exam::class, Notif::class, Session::class, Note::class],
    version = 2,
    exportSchema = false,
)
abstract class SinauDb : RoomDatabase() {
    abstract fun dao(): SinauDao

    companion object {
        @Volatile private var instance: SinauDb? = null
        // v1 → v2 hanya cache ETHOL, aman dihapus. Mulai v3 WAJIB pakai Migration agar Note tidak hilang.
        fun get(ctx: Context): SinauDb = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(ctx, SinauDb::class.java, "sinau.db")
                .fallbackToDestructiveMigrationFrom(1)
                .build().also { instance = it }
        }
    }
}
