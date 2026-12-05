package id.sinau.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.sinau.data.Materi
import id.sinau.data.isDownloadable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

fun latestMateri(all: List<Materi>, n: Int): List<Materi> {
    val files = all.filter { it.url != null }
    return if (files.any { it.date != null }) files.sortedByDescending { it.date ?: 0L }.take(n)
    else files.takeLast(n).reversed()
}

/** Tautan → browser. File → unduh dulu kalau belum ada, lalu PDF dibuka di app, lainnya di app lain. */
fun openMaterial(ctx: Context, vm: AppViewModel, nav: Nav, url: String, folder: String, title: String) {
    if (!isDownloadable(url)) { openUrl(ctx, url); return }
    val open: (File) -> Unit = { f ->
        if (f.extension.equals("pdf", ignoreCase = true)) nav.pdf(f.path, title) else openLocalFile(ctx, f)
    }
    val local = vm.localFile(url, folder)
    if (local.exists()) open(local) else vm.download(url, folder, open)
}

@Composable
private fun ExtBadge(url: String?) {
    val ext = when {
        url == null -> "—"
        !isDownloadable(url) -> "LINK"
        else -> url.substringBefore('?').substringAfterLast('.').uppercase().take(4)
    }
    Box(
        Modifier.size(40.dp).clip(RoundedCornerShape(10.dp)).background(Tok.CardMuted),
        contentAlignment = Alignment.Center,
    ) { Text(ext, style = MaterialTheme.typography.labelMedium, color = Tok.Ink2) }
}

@Composable
fun FileRow(title: String, subtitle: String?, url: String?, folder: String, vm: AppViewModel, nav: Nav) {
    val ctx = LocalContext.current
    val downloading by vm.downloading.collectAsStateWithLifecycle()
    val tick by vm.fileTick.collectAsStateWithLifecycle()
    val isFile = url != null && isDownloadable(url)
    val saved = remember(url, folder, tick) { url != null && isFile && vm.localFile(url, folder).exists() }
    val busy = url != null && url in downloading
    ListRow(
        title = title,
        subtitle = subtitle,
        onClick = url?.let { u -> { openMaterial(ctx, vm, nav, u, folder, title) } },
        leading = { ExtBadge(url) },
        trailing = {
            when {
                busy -> CircularProgressIndicator(Modifier.size(18.dp), color = Tok.Blue, strokeWidth = 2.dp)
                saved -> Icon(Icons.Rounded.CheckCircle, "Tersimpan offline", tint = Tok.Green, modifier = Modifier.size(20.dp))
                isFile -> Icon(Icons.Rounded.Download, "Unduh", tint = Tok.Ink3, modifier = Modifier.size(20.dp))
                url != null -> Icon(Icons.Rounded.Link, "Tautan", tint = Tok.Ink3, modifier = Modifier.size(20.dp))
                else -> {}
            }
        },
    )
}

@Composable
fun MateriScreen(vm: AppViewModel, nav: Nav) {
    val d by vm.data.collectAsStateWithLifecycle()
    val materi by vm.materi.collectAsStateWithLifecycle()
    val syncing by vm.materiSyncing.collectAsStateWithLifecycle()
    val tick by vm.fileTick.collectAsStateWithLifecycle()
    var query by rememberSaveable { mutableStateOf("") }
    val saved = remember(tick, materi) { vm.savedCount() }
    val fileCount = materi.count { it.url != null }
    val latest = remember(materi) { latestMateri(materi, 5) }
    val found = remember(materi, query) {
        if (query.isBlank()) emptyList() else materi.filter { it.title.contains(query, ignoreCase = true) }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            ScreenTitle("Materi", "$fileCount file · $saved tersimpan offline") {
                if (syncing) {
                    Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(Modifier.size(18.dp), color = Tok.Blue, strokeWidth = 2.dp)
                    }
                } else {
                    CircleIconButton(Icons.Rounded.Refresh, "Tarik materi", { vm.refreshMateri() })
                }
            }
        }
        item { SearchField(query, { query = it }, "Cari judul materi…") }
        if (query.isNotBlank()) {
            item {
                if (found.isEmpty()) {
                    EmptyNote("Tidak ada materi yang cocok.")
                } else {
                    ListCard {
                        found.forEachIndexed { i, m ->
                            if (i > 0) RowDivider()
                            FileRow(m.title, d.byId[m.courseId]?.nama, m.url, "materi/${m.courseId}", vm, nav)
                        }
                    }
                }
            }
        } else {
            if (materi.isEmpty()) item { EmptyNote("Belum ada materi tersimpan. Ketuk ↻ untuk menarik dari ETHOL.") }
            if (latest.isNotEmpty()) {
                item { SectionTitle("Terbaru") }
                item {
                    ListCard {
                        latest.forEachIndexed { i, m ->
                            if (i > 0) RowDivider()
                            FileRow(m.title, d.byId[m.courseId]?.nama, m.url, "materi/${m.courseId}", vm, nav)
                        }
                    }
                }
            }
            item { SectionTitle("Per mata kuliah") }
            item {
                ListCard {
                    d.courses.forEachIndexed { i, c ->
                        if (i > 0) RowDivider()
                        val n = materi.count { it.courseId == c.id }
                        ListRow(
                            c.nama, "$n materi",
                            onClick = { nav.course(c.id, CourseTab.Materi) },
                            leading = { Avatar(c.nama) },
                            trailing = { Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = Tok.Ink3) },
                        )
                    }
                }
            }
        }
    }
}

/** Penampil PDF sederhana: halaman dirender satu per satu saat terlihat (ringan untuk Helio G85). */
@Composable
fun PdfViewerScreen(path: String, title: String, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val file = remember(path) { File(path) }
    val renderer = remember(file) {
        runCatching { PdfRenderer(ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)) }.getOrNull()
    }
    DisposableEffect(renderer) {
        onDispose { renderer?.let { r -> synchronized(r) { r.close() } } }
    }
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            CircleIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Kembali", onBack)
            Spacer(Modifier.width(10.dp))
            Text(
                title, style = MaterialTheme.typography.titleMedium, maxLines = 1,
                overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
            )
            Text(
                "Buka di app lain", style = MaterialTheme.typography.labelLarge, color = Tok.Blue,
                modifier = Modifier.clip(CircleShape).clickable { openLocalFile(ctx, file) }.padding(8.dp),
            )
        }
        if (renderer == null) {
            Box(Modifier.padding(16.dp)) { EmptyNote("PDF tidak bisa dibuka di sini. Coba \"Buka di app lain\".") }
        } else {
            BoxWithConstraints(Modifier.fillMaxSize()) {
                val widthPx = constraints.maxWidth
                LazyColumn(
                    contentPadding = PaddingValues(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(renderer.pageCount) { i -> PdfPage(renderer, i, widthPx) }
                }
            }
        }
    }
}

@Composable
private fun PdfPage(r: PdfRenderer, index: Int, widthPx: Int) {
    val bmp by produceState<ImageBitmap?>(null, r, index, widthPx) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                synchronized(r) {
                    val page = r.openPage(index)
                    try {
                        val w = widthPx.coerceIn(1, 1440)
                        val h = (w.toFloat() * page.height / page.width).toInt().coerceAtLeast(1)
                        val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                        b.eraseColor(android.graphics.Color.WHITE)
                        page.render(b, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        b.asImageBitmap()
                    } finally {
                        page.close()
                    }
                }
            }.getOrNull()
        }
    }
    val shape = RoundedCornerShape(8.dp)
    val img = bmp
    if (img == null) {
        Box(Modifier.fillMaxWidth().aspectRatio(0.707f).clip(shape).background(Tok.Card).border(1.dp, Tok.Line, shape))
    } else {
        Image(
            bitmap = img, contentDescription = "Halaman ${index + 1}",
            modifier = Modifier.fillMaxWidth().clip(shape).border(1.dp, Tok.Line, shape),
        )
    }
}
