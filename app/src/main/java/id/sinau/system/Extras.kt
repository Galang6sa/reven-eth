package id.sinau.system

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import android.view.View
import android.widget.RemoteViews
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import id.sinau.R
import id.sinau.WIB
import id.sinau.container
import id.sinau.data.Backup
import id.sinau.data.ChatDb
import id.sinau.data.CourseInfo
import id.sinau.data.Planner
import id.sinau.data.Study
import id.sinau.ui.todoItems
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit

// =====================================================================
// Widget to-do (bisa dicentang langsung dari layar utama)
// =====================================================================

class TodoWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                TodoWidget.refresh(context.applicationContext)
            } catch (e: Exception) {
                // tetap tampilkan isi terakhir
            } finally {
                pending.finish()
            }
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == TodoWidget.ACTION_TOGGLE) {
            val key = intent.getStringExtra("key") ?: return
            if (key.startsWith("m:")) Planner.toggleTodo(key.removePrefix("m:")) else Planner.toggleAuto(key)
            val pending = goAsync()
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    TodoWidget.refresh(context.applicationContext)
                    Alarms.reschedule(context.applicationContext)
                } catch (e: Exception) {
                    // abaikan
                } finally {
                    pending.finish()
                }
            }
            return
        }
        super.onReceive(context, intent)
    }
}

object TodoWidget {
    const val ACTION_TOGGLE = "id.sinau.TODO_TOGGLE"
    private val rows = listOf(R.id.wt_row0, R.id.wt_row1, R.id.wt_row2, R.id.wt_row3, R.id.wt_row4)
    private val checks = listOf(R.id.wt_chk0, R.id.wt_chk1, R.id.wt_chk2, R.id.wt_chk3, R.id.wt_chk4)
    private val texts = listOf(R.id.wt_txt0, R.id.wt_txt1, R.id.wt_txt2, R.id.wt_txt3, R.id.wt_txt4)

    suspend fun refresh(ctx: Context) {
        val mgr = AppWidgetManager.getInstance(ctx)
        val ids = mgr.getAppWidgetIds(ComponentName(ctx, TodoWidgetProvider::class.java))
        if (ids.isEmpty()) return
        val d = ctx.container.repo.snapshot()
        val open = todoItems(d, ZonedDateTime.now(WIB)).filter { !it.done }
        val v = RemoteViews(ctx.packageName, R.layout.widget_todo)
        v.setTextViewText(R.id.wt_title, if (open.isEmpty()) "To-do" else "To-do · ${open.size}")
        v.setOnClickPendingIntent(R.id.wt_title, Launch.pending(ctx, "tugas", 37))
        v.setViewVisibility(R.id.wt_empty, if (open.isEmpty()) View.VISIBLE else View.GONE)
        rows.indices.forEach { i ->
            val item = open.getOrNull(i)
            if (item == null) {
                v.setViewVisibility(rows[i], View.GONE)
            } else {
                v.setViewVisibility(rows[i], View.VISIBLE)
                v.setTextViewText(texts[i], item.title)
                v.setImageViewResource(checks[i], R.drawable.widget_check_off)
                val toggle = android.app.PendingIntent.getBroadcast(
                    ctx, 600 + i,
                    Intent(ctx, TodoWidgetProvider::class.java).setAction(ACTION_TOGGLE).putExtra("key", item.key)
                        .setData(Uri.parse("sinau-todo://${Uri.encode(item.key)}")),
                    android.app.PendingIntent.FLAG_IMMUTABLE or android.app.PendingIntent.FLAG_UPDATE_CURRENT,
                )
                v.setOnClickPendingIntent(rows[i], toggle)
            }
        }
        mgr.updateAppWidget(ids, v)
    }
}

// =====================================================================
// Cadangan otomatis mingguan ke folder pilihan (bisa folder Google Drive lewat app Drive)
// =====================================================================

object AutoBackup {
    private const val WORK = "cadangan_mingguan"
    private const val KEEP = 4
    private fun prefs(ctx: Context) = ctx.getSharedPreferences("sinau_cadangan", Context.MODE_PRIVATE)

    fun folder(ctx: Context): Uri? = prefs(ctx).getString("uri", null)?.let(Uri::parse)
    fun last(ctx: Context): Long = prefs(ctx).getLong("last", 0L)
    fun lastError(ctx: Context): String? = prefs(ctx).getString("err", null)

    fun setFolder(ctx: Context, tree: Uri) {
        runCatching {
            ctx.contentResolver.takePersistableUriPermission(
                tree, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
            )
        }
        prefs(ctx).edit().putString("uri", tree.toString()).apply()
        schedule(ctx)
    }

    fun turnOff(ctx: Context) {
        folder(ctx)?.let { u ->
            runCatching {
                ctx.contentResolver.releasePersistableUriPermission(
                    u, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
                )
            }
        }
        prefs(ctx).edit().remove("uri").apply()
        WorkManager.getInstance(ctx).cancelUniqueWork(WORK)
    }

    fun schedule(ctx: Context) {
        if (folder(ctx) == null) return
        WorkManager.getInstance(ctx).enqueueUniquePeriodicWork(
            WORK, ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<BackupWorker>(7, TimeUnit.DAYS).build(),
        )
    }

    /** Tulis satu file cadangan lengkap ke folder, simpan 4 terbaru. */
    suspend fun runNow(ctx: Context): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val tree = folder(ctx) ?: error("Folder cadangan belum dipilih")
            val cr = ctx.contentResolver
            val text = Backup.export(
                ctx.container.repo.noteList(), ChatDb.get(ctx).dao(),
                mapOf("planner" to Planner.exportJson(), "study" to Study.exportJson(), "infoDosen" to CourseInfo.exportJson(ctx)),
            )
            val rootId = DocumentsContract.getTreeDocumentId(tree)
            val parent = DocumentsContract.buildDocumentUriUsingTree(tree, rootId)
            val name = "sinau-cadangan-${LocalDate.now(WIB)}.json"
            val doc = DocumentsContract.createDocument(cr, parent, "application/json", name) ?: error("Tidak bisa membuat file")
            (cr.openOutputStream(doc) ?: error("Tidak bisa menulis file")).use { it.write(text.toByteArray()) }
            // Hapus cadangan lama, simpan beberapa terbaru.
            val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, rootId)
            val old = mutableListOf<Pair<String, String>>()
            cr.query(
                children,
                arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME),
                null, null, null,
            )?.use { c ->
                while (c.moveToNext()) {
                    val n = c.getString(1) ?: continue
                    if (n.startsWith("sinau-cadangan-")) old += c.getString(0) to n
                }
            }
            old.sortedByDescending { it.second }.drop(KEEP).forEach { (id, _) ->
                runCatching { DocumentsContract.deleteDocument(cr, DocumentsContract.buildDocumentUriUsingTree(tree, id)) }
            }
            prefs(ctx).edit().putLong("last", System.currentTimeMillis()).remove("err").apply()
            name
        }.onFailure { e -> prefs(ctx).edit().putString("err", e.message ?: "gagal").apply() }
    }
}

class BackupWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result =
        if (AutoBackup.runNow(applicationContext).isSuccess) Result.success() else Result.retry()
}
