package id.sinau.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.graphics.Bitmap
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.util.LruCache
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Undo
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.StickyNote2
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import id.sinau.data.Annots
import id.sinau.data.DocAnnot
import id.sinau.data.DocText
import id.sinau.data.Note
import id.sinau.data.PageNote
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.Closeable
import java.io.File
import kotlin.math.hypot
import id.sinau.data.InkStroke as HlStroke
import androidx.compose.ui.graphics.drawscope.Stroke as DrawStroke

// =====================================================================
// PDF: renderer + ukuran halaman + cache bitmap
// =====================================================================

/** PdfRenderer dibungkus supaya aman dipakai dari beberapa coroutine (satu halaman terbuka pada satu waktu). */
class PdfDoc private constructor(private val pfd: ParcelFileDescriptor, private val r: PdfRenderer) : Closeable {
    val pageCount: Int = r.pageCount
    private val w = FloatArray(pageCount)
    private val h = FloatArray(pageCount)
    private val cache = object : LruCache<String, Bitmap>(((Runtime.getRuntime().maxMemory() / 1024) / 8).toInt()) {
        override fun sizeOf(key: String, value: Bitmap) = value.byteCount / 1024
    }
    @Volatile private var closed = false

    init {
        for (i in 0 until pageCount) {
            r.openPage(i).use { p ->
                w[i] = p.width.toFloat().coerceAtLeast(1f)
                h[i] = p.height.toFloat().coerceAtLeast(1f)
            }
        }
    }

    /** tinggi/lebar halaman. */
    fun aspect(i: Int): Float = if (i in 0 until pageCount) h[i] / w[i] else 1.414f

    /** Halaman utuh pada ukuran [width] px (tinggi mengikuti rasio). */
    fun render(i: Int, width: Int): Bitmap? {
        val bw = width.coerceIn(1, 2000)
        val key = "$i@$bw"
        cache.get(key)?.let { return it }
        val bh = (bw * aspect(i)).toInt().coerceIn(1, 4000)
        val b = synchronized(this) {
            if (closed) return null
            runCatching {
                r.openPage(i).use { p ->
                    Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888).also { bmp ->
                        bmp.eraseColor(android.graphics.Color.WHITE)
                        p.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    }
                }
            }.getOrNull()
        } ?: return null
        cache.put(key, b)
        return b
    }

    /**
     * Render tajam hanya bagian yang terlihat saat di-zoom: halaman selebar [cw] px, diperbesar [s] kali,
     * digeser [ox],[oy] dari tengah layar berukuran [vw]×[vh].
     */
    fun renderViewport(i: Int, vw: Int, vh: Int, cw: Float, s: Float, ox: Float, oy: Float): Bitmap? {
        if (vw <= 0 || vh <= 0) return null
        return synchronized(this) { if (closed) null else viewport(i, vw, vh, cw, s, ox, oy) }
    }

    private fun viewport(i: Int, vw: Int, vh: Int, cw: Float, s: Float, ox: Float, oy: Float): Bitmap? =
        runCatching {
            r.openPage(i).use { p ->
                val k = cw / w[i] * s
                val tx = vw / 2f - cw * s / 2f + ox
                val ch = cw * aspect(i)
                val ty = vh / 2f - ch * s / 2f + oy
                val bmp = Bitmap.createBitmap(vw, vh, Bitmap.Config.ARGB_8888)
                val canvas = android.graphics.Canvas(bmp)
                canvas.drawRect(tx, ty, tx + cw * s, ty + ch * s, Paint().apply { color = android.graphics.Color.WHITE })
                val m = Matrix().apply {
                    setScale(k, k)
                    postTranslate(tx, ty)
                }
                p.render(bmp, null, m, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                bmp
            }
        }.getOrNull()

    override fun close() {
        synchronized(this) {
            if (closed) return
            closed = true
            runCatching { r.close() }
            runCatching { pfd.close() }
        }
        cache.evictAll()
    }

    companion object {
        fun open(file: File): PdfDoc? = runCatching {
            val pfd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
            try {
                PdfDoc(pfd, PdfRenderer(pfd))
            } catch (e: Exception) {
                pfd.close()
                throw e
            }
        }.getOrNull()
    }
}

/** Gambar halaman untuk dikirim ke AI (sisi terpanjang ≤ 1400 px, JPEG). */
fun pageImageForAi(ctx: Context, file: File, page: Int): String? {
    val doc = PdfDoc.open(file) ?: return null
    return doc.use { d ->
        val a = d.aspect(page)
        val width = if (a >= 1f) (1400 / a).toInt() else 1400
        val bmp = d.render(page, width) ?: return@use null
        val out = File(id.sinau.ai.ImageAttach.dir(ctx), "hal_${System.currentTimeMillis()}.jpg")
        out.outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 85, it) }
        out.path
    }
}

/** Warna stabilo: pink, biru, hijau (nilai palet terang supaya tetap cerah di atas kertas putih). */
private val HL = listOf(Color(0xFFFF9ECB), Color(0xFF9CCFFF), Color(0xFF8EE3AC))

private enum class Tool { None, Stabilo, Hapus }

private tailrec fun Context.activity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.activity()
    else -> null
}

// =====================================================================
// Layar penampil
// =====================================================================

/**
 * Penampil dokumen: daftar halaman (gulir) dan mode halaman (layar penuh, cubit untuk zoom, ketuk 2× untuk zoom,
 * stabilo, catatan per halaman, tanya AI tentang halaman). PPT/DOC sudah dikonversi ke PDF sebelum sampai sini.
 * [original] = file asli (untuk "App lain" & kunci anotasi), [startPage] mulai dari 0.
 */
@Composable
fun DocViewerScreen(
    vm: AppViewModel,
    nav: Nav,
    path: String,
    title: String,
    original: String? = null,
    startPage: Int = 0,
    courseId: Int? = null,
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val file = remember(path) { File(path) }
    val key = original ?: path
    var doc by remember { mutableStateOf<PdfDoc?>(null) }
    var failed by remember { mutableStateOf(false) }
    LaunchedEffect(path) {
        val d = withContext(Dispatchers.IO) { PdfDoc.open(file) }
        if (d == null) failed = true else doc = d
    }
    DisposableEffect(path) { onDispose { doc?.close() } }

    var annot by remember(key) { mutableStateOf(Annots.load(ctx, key)) }
    val saveLock = remember { Mutex() }
    fun update(f: (DocAnnot) -> DocAnnot) {
        val n = f(annot).copy(title = title, courseId = courseId ?: annot.courseId)
        annot = n
        scope.launch(Dispatchers.IO) { saveLock.withLock { Annots.save(ctx, n) } }
    }

    val count = doc?.pageCount ?: 0
    var pageMode by rememberSaveable { mutableStateOf(startPage > 0) }
    val pager = rememberPagerState(initialPage = startPage) { count }
    val list = rememberLazyListState(startPage)
    var jump by remember { mutableStateOf(false) }
    var notesOpen by remember { mutableStateOf(false) }
    var asking by remember { mutableStateOf<Int?>(null) }
    var noteFor by remember { mutableStateOf<Int?>(null) }
    val resumeAt = remember(key) { if (startPage == 0 && annot.lastPage > 0) annot.lastPage else null }

    fun openOther() {
        openLocalFile(ctx, File(original ?: path))
    }
    fun goPage(i: Int) {
        val p = i.coerceIn(0, (count - 1).coerceAtLeast(0))
        scope.launch {
            if (pageMode) pager.scrollToPage(p) else list.scrollToItem(p)
        }
    }

    // Ingat halaman terakhir.
    val current = if (pageMode) pager.currentPage else list.firstVisibleItemIndex
    LaunchedEffect(current, count) {
        if (count == 0) return@LaunchedEffect
        delay(1200)
        if (annot.lastPage != current) update { it.copy(lastPage = current) }
    }

    BackHandler(enabled = pageMode) {
        val p = pager.currentPage
        pageMode = false
        scope.launch { list.scrollToItem(p) }
    }

    Box(Modifier.fillMaxSize().background(Tok.Paper)) {
        val d = doc
        when {
            failed -> Column(Modifier.fillMaxSize().statusBarsPadding().padding(12.dp)) {
                ViewerBar(title, null, onBack = nav.pop, onOther = ::openOther)
                Spacer(Modifier.height(12.dp))
                EmptyNote("Dokumen tidak bisa dibuka di sini. Coba \"App lain\".")
            }
            d == null -> Column(
                Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Blek(Pose.Baca, 96.dp)
                Spacer(Modifier.height(8.dp))
                Text("Membuka…", style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2)
            }
            pageMode -> PageMode(
                d, pager, title, annot,
                onBack = {
                    val p = pager.currentPage
                    pageMode = false
                    scope.launch { list.scrollToItem(p) }
                },
                onJump = { jump = true },
                onNote = { noteFor = it },
                onAsk = { asking = it },
                update = ::update,
            )
            else -> Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
                ViewerBar(
                    title, "${(list.firstVisibleItemIndex + 1).coerceAtMost(count)}/$count",
                    onBack = nav.pop, onOther = ::openOther, onPages = { jump = true },
                    onNotes = if (annot.notes.isNotEmpty()) ({ notesOpen = true }) else null,
                )
                if (resumeAt != null && list.firstVisibleItemIndex == 0) {
                    Row(Modifier.padding(horizontal = 12.dp).padding(bottom = 8.dp)) {
                        PillButton("Lanjut hal. ${resumeAt + 1}", onClick = { goPage(resumeAt) }, container = Tok.Blue, content = Tok.Ink)
                    }
                }
                BoxWithConstraints(Modifier.fillMaxSize()) {
                    val widthPx = constraints.maxWidth - with(LocalDensity.current) { 24.dp.roundToPx() }
                    LazyColumn(
                        state = list,
                        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(count) { i ->
                            ListPage(d, i, widthPx, annot, onOpen = {
                                scope.launch { pager.scrollToPage(i) }
                                pageMode = true
                            })
                        }
                        item {
                            Text(
                                "Ketuk halaman untuk memperbesar, stabilo, atau tanya AI.",
                                style = MaterialTheme.typography.labelMedium, color = Tok.Ink3,
                                modifier = Modifier.fillMaxWidth().padding(8.dp),
                            )
                        }
                    }
                }
            }
        }
    }

    if (jump && count > 0) JumpDialog(count, onDismiss = { jump = false }) { goPage(it) }
    noteFor?.let { p ->
        PageNoteDialog(p, annot.noteOf(p)?.text.orEmpty(), onDismiss = { noteFor = null }) { text ->
            update { a ->
                val rest = a.notes.filter { it.page != p }
                a.copy(notes = if (text.isBlank()) rest else (rest + PageNote(p, text.trim(), System.currentTimeMillis())).sortedBy { it.page })
            }
            noteFor = null
        }
    }
    if (notesOpen) {
        NotesListDialog(
            annot, onDismiss = { notesOpen = false },
            onGo = { p ->
                notesOpen = false
                goPage(p)
            },
            onToNote = {
                val body = buildString {
                    append("Catatan dari **").append(title).append("**\n\n")
                    annot.notes.sortedBy { it.page }.forEach { n -> append("- **Hal. ").append(n.page + 1).append("** — ").append(n.text.replace("\n", " ")).append('\n') }
                }
                val now = System.currentTimeMillis()
                vm.saveNote(Note(courseId = courseId, title = "Catatan: $title".take(80), body = body.trimEnd(), createdAt = now, updatedAt = now))
                vm.message.value = "Disimpan ke Catatan."
                notesOpen = false
            },
        )
    }
    asking?.let { p ->
        AskPageDialog(p, onDismiss = { asking = null }) { q ->
            asking = null
            vm.askPage(file, title, p, q, courseId)
            nav.ai(null)
        }
    }
}

@Composable
private fun ViewerBar(
    title: String,
    pages: String?,
    onBack: () -> Unit,
    onOther: () -> Unit,
    onPages: (() -> Unit)? = null,
    onNotes: (() -> Unit)? = null,
) {
    Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
        CircleIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Kembali", onBack)
        Spacer(Modifier.width(10.dp))
        Text(
            title, style = MaterialTheme.typography.titleMedium, maxLines = 1,
            overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
        )
        if (pages != null) {
            Text(
                pages, style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.clip(CircleShape).background(Tok.Surface)
                    .then(if (onPages != null) Modifier.clickable(onClick = onPages) else Modifier)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            )
            Spacer(Modifier.width(6.dp))
        }
        if (onNotes != null) {
            CircleIconButton(Icons.Rounded.StickyNote2, "Catatan halaman", onNotes)
            Spacer(Modifier.width(6.dp))
        }
        CircleIconButton(Icons.Rounded.OpenInNew, "Buka di app lain", onOther)
    }
}

@Composable
private fun ListPage(d: PdfDoc, i: Int, widthPx: Int, annot: DocAnnot, onOpen: () -> Unit) {
    val bmp by produceState<ImageBitmap?>(null, d, i, widthPx) {
        value = withContext(Dispatchers.IO) { d.render(i, widthPx)?.asImageBitmap() }
    }
    val shape = RoundedCornerShape(12.dp)
    val strokes = remember(annot.strokes, i) { annot.strokes.filter { it.page == i } }
    val note = annot.noteOf(i)
    Column {
        Box(
            Modifier.fillMaxWidth().aspectRatio(1f / d.aspect(i)).clip(shape).border(1.dp, Tok.Line, shape)
                .background(Color.White)
                // Cubit dua jari di halaman juga membuka mode zoom.
                .pointerInput(Unit) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        do {
                            val ev = awaitPointerEvent()
                            if (ev.changes.count { it.pressed } >= 2) {
                                onOpen()
                                break
                            }
                        } while (ev.changes.any { it.pressed })
                    }
                }
                .clickable(onClick = onOpen),
        ) {
            bmp?.let { Image(it, contentDescription = "Halaman ${i + 1}", modifier = Modifier.fillMaxSize()) }
            if (strokes.isNotEmpty()) StrokesCanvas(strokes, null, Modifier.fillMaxSize())
        }
        Row(Modifier.padding(start = 4.dp, top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("${i + 1}", style = MaterialTheme.typography.labelMedium, color = Tok.Ink3)
            if (note != null) {
                Spacer(Modifier.width(8.dp))
                Text(
                    "📝 ${note.text}", style = MaterialTheme.typography.labelMedium, color = Tok.Ink2,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun StrokesCanvas(strokes: List<HlStroke>, live: Pair<List<Offset>, HlStroke>?, modifier: Modifier) {
    Canvas(modifier) {
        strokes.forEach { s -> drawHl(s.pts, s.color, s.w) }
        live?.let { (pts, s) ->
            val flat = ArrayList<Float>(pts.size * 2)
            pts.forEach { p ->
                flat += p.x / size.width
                flat += p.y / size.height
            }
            drawHl(flat, s.color, s.w)
        }
    }
}

private fun DrawScope.drawHl(pts: List<Float>, color: Int, w: Float) {
    if (pts.size < 2) return
    val path = Path()
    path.moveTo(pts[0] * size.width, pts[1] * size.height)
    var i = 2
    if (pts.size == 2) path.lineTo(pts[0] * size.width + 0.5f, pts[1] * size.height)
    while (i + 1 < pts.size) {
        path.lineTo(pts[i] * size.width, pts[i + 1] * size.height)
        i += 2
    }
    drawPath(
        path, HL.getOrElse(color) { HL[0] }, alpha = 0.55f,
        style = DrawStroke(width = w * size.width, cap = StrokeCap.Round, join = StrokeJoin.Round),
        blendMode = BlendMode.Multiply,
    )
}

@Composable
private fun PageMode(
    d: PdfDoc,
    pager: androidx.compose.foundation.pager.PagerState,
    title: String,
    annot: DocAnnot,
    onBack: () -> Unit,
    onJump: () -> Unit,
    onNote: (Int) -> Unit,
    onAsk: (Int) -> Unit,
    update: ((DocAnnot) -> DocAnnot) -> Unit,
) {
    val ctx = LocalContext.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    var chrome by remember { mutableStateOf(true) }
    var full by rememberSaveable { mutableStateOf(false) }
    var landscape by rememberSaveable { mutableStateOf(false) }
    var tool by remember { mutableStateOf(Tool.None) }
    var color by rememberSaveable { mutableStateOf(0) }
    var zoomed by remember { mutableStateOf(false) }
    val added = remember { mutableStateListOf<Long>() }

    // Layar penuh: sembunyikan status bar & navigasi (geser dari tepi untuk memunculkan sementara).
    DisposableEffect(full) {
        val win = ctx.activity()?.window
        val ctl = win?.let { WindowCompat.getInsetsController(it, view) }
        if (full) {
            ctl?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            ctl?.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            ctl?.show(WindowInsetsCompat.Type.systemBars())
        }
        onDispose { ctl?.show(WindowInsetsCompat.Type.systemBars()) }
    }
    DisposableEffect(landscape) {
        val act = ctx.activity()
        act?.requestedOrientation = if (landscape) ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        else ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        onDispose { act?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED }
    }
    LaunchedEffect(pager.currentPage) { zoomed = false }

    Box(Modifier.fillMaxSize().background(Tok.Paper)) {
        HorizontalPager(
            state = pager,
            modifier = Modifier.fillMaxSize().then(if (full) Modifier else Modifier.systemBarsPadding()),
            userScrollEnabled = tool == Tool.None && !zoomed,
            beyondViewportPageCount = 1,
            key = { it },
        ) { i ->
            ZoomPage(
                d, i, annot.strokes.filter { it.page == i }, tool, color,
                onTap = { chrome = !chrome },
                onZoom = { z -> if (i == pager.currentPage) zoomed = z },
                onStroke = { s ->
                    added += s.id
                    update { a -> a.copy(strokes = a.strokes + s) }
                },
                onErase = { id -> update { a -> a.copy(strokes = a.strokes.filter { it.id != id }) } },
            )
        }

        if (chrome || tool != Tool.None) {
            // Bilah atas
            Row(
                Modifier.fillMaxWidth().align(Alignment.TopCenter)
                    .then(if (full) Modifier else Modifier.statusBarsPadding())
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CircleIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Daftar halaman", onBack)
                Spacer(Modifier.width(8.dp))
                Text(
                    title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).clip(CircleShape).background(Tok.Surface).padding(horizontal = 12.dp, vertical = 8.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    "${pager.currentPage + 1}/${d.pageCount}", style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.clip(CircleShape).background(Tok.Surface).clickable(onClick = onJump)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                )
                Spacer(Modifier.width(6.dp))
                CircleIconButton(Icons.Rounded.ScreenRotation, if (landscape) "Kembali tegak" else "Putar mendatar", { landscape = !landscape })
                Spacer(Modifier.width(6.dp))
                CircleIconButton(
                    if (full) Icons.Rounded.FullscreenExit else Icons.Rounded.Fullscreen,
                    if (full) "Keluar layar penuh" else "Layar penuh", { full = !full },
                )
            }

            // Bilah bawah
            Column(
                Modifier.fillMaxWidth().align(Alignment.BottomCenter)
                    .then(if (full) Modifier else Modifier.navigationBarsPadding())
                    .padding(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (tool != Tool.None) {
                    Row(
                        Modifier.clip(CircleShape).background(Tok.Surface).padding(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        HL.forEachIndexed { k, c ->
                            Box(
                                Modifier.size(36.dp).clip(CircleShape).background(c)
                                    .then(if (tool == Tool.Stabilo && color == k) Modifier.border(3.dp, Tok.Ink, CircleShape) else Modifier)
                                    .clickable {
                                        color = k
                                        tool = Tool.Stabilo
                                    },
                            )
                        }
                        ToolChip(Icons.Rounded.CleaningServices, "Hapus", tool == Tool.Hapus) { tool = Tool.Hapus }
                        ToolChip(Icons.Rounded.Undo, "Urungkan", false) {
                            val last = added.removeLastOrNull()
                            if (last != null) update { a -> a.copy(strokes = a.strokes.filter { it.id != last }) }
                        }
                        ToolChip(Icons.Rounded.Check, "Selesai", true) { tool = Tool.None }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        if (tool == Tool.Hapus) "Ketuk goresan untuk menghapus." else "Geser satu jari untuk menyorot. Dua jari untuk zoom.",
                        style = MaterialTheme.typography.labelMedium, color = Tok.Ink2,
                        modifier = Modifier.clip(CircleShape).background(Tok.Surface).padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                } else {
                    Row(
                        Modifier.clip(CircleShape).background(Tok.Surface).horizontalScroll(rememberScrollState()).padding(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        ToolChip(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, "Sebelumnya", false) {
                            scope.launch { pager.animateScrollToPage((pager.currentPage - 1).coerceAtLeast(0)) }
                        }
                        ToolChip(Icons.Rounded.Brush, "Stabilo", false) { tool = Tool.Stabilo }
                        val hasNote = annot.noteOf(pager.currentPage) != null
                        ToolChip(Icons.Rounded.EditNote, if (hasNote) "Catatan ✓" else "Catatan", hasNote) { onNote(pager.currentPage) }
                        ToolChip(Icons.Rounded.AutoAwesome, "Tanya AI", false) { onAsk(pager.currentPage) }
                        ToolChip(Icons.AutoMirrored.Rounded.KeyboardArrowRight, "Berikutnya", false) {
                            scope.launch { pager.animateScrollToPage((pager.currentPage + 1).coerceAtMost(d.pageCount - 1)) }
                        }
                    }
                    annot.noteOf(pager.currentPage)?.let { n ->
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "📝 ${n.text}", style = MaterialTheme.typography.bodySmall, maxLines = 3, overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Tok.Surface)
                                .clickable { onNote(pager.currentPage) }.padding(horizontal = 12.dp, vertical = 8.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ToolChip(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, on: Boolean, onClick: () -> Unit) {
    val labelled = label.length > 1 && label !in setOf("Sebelumnya", "Berikutnya", "Urungkan", "Hapus", "Selesai")
    Row(
        Modifier.height(40.dp).clip(CircleShape).background(if (on) Tok.Ink else Color.Transparent)
            .clickable(onClick = onClick).padding(horizontal = if (labelled) 12.dp else 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, label, tint = if (on) Tok.OnInk else Tok.Ink, modifier = Modifier.size(22.dp))
        if (labelled) {
            Spacer(Modifier.width(6.dp))
            Text(label, style = MaterialTheme.typography.labelLarge, color = if (on) Tok.OnInk else Tok.Ink)
        }
    }
}

/** Satu halaman yang bisa dicubit/digeser; gambar tajam dirender ulang untuk bagian terlihat setelah zoom berhenti. */
@Composable
private fun ZoomPage(
    d: PdfDoc,
    index: Int,
    strokes: List<HlStroke>,
    tool: Tool,
    color: Int,
    onTap: () -> Unit,
    onZoom: (Boolean) -> Unit,
    onStroke: (HlStroke) -> Unit,
    onErase: (Long) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val strokesNow by rememberUpdatedState(strokes)
    val tapNow by rememberUpdatedState(onTap)
    val zoomNow by rememberUpdatedState(onZoom)
    val strokeNow by rememberUpdatedState(onStroke)
    val eraseNow by rememberUpdatedState(onErase)
    BoxWithConstraints(Modifier.fillMaxSize().clipToBounds()) {
        val vw = constraints.maxWidth.toFloat()
        val vh = constraints.maxHeight.toFloat()
        val aspect = d.aspect(index)
        val cw = if (vw * aspect <= vh) vw else vh / aspect
        val ch = cw * aspect
        val density = LocalDensity.current
        val cwDp = with(density) { cw.toDp() }
        val chDp = with(density) { ch.toDp() }

        var scale by remember { mutableStateOf(1f) }
        var off by remember { mutableStateOf(Offset.Zero) }
        fun clamp(o: Offset, s: Float): Offset {
            val mx = ((cw * s - vw) / 2f).coerceAtLeast(0f)
            val my = ((ch * s - vh) / 2f).coerceAtLeast(0f)
            return Offset(o.x.coerceIn(-mx, mx), o.y.coerceIn(-my, my))
        }

        val base by produceState<ImageBitmap?>(null, d, index, cw) {
            value = withContext(Dispatchers.IO) { d.render(index, cw.toInt().coerceAtMost(1600))?.asImageBitmap() }
        }
        var sharp by remember { mutableStateOf<Pair<ImageBitmap, Triple<Float, Float, Float>>?>(null) }
        LaunchedEffect(scale, off, cw) {
            if (scale <= 1.05f) {
                sharp = null
                return@LaunchedEffect
            }
            delay(220)
            val s = scale
            val o = off
            val b = withContext(Dispatchers.IO) { d.renderViewport(index, vw.toInt(), vh.toInt(), cw, s, o.x, o.y) }
            sharp = b?.let { it.asImageBitmap() to Triple(s, o.x, o.y) }
        }
        val sharpNow = sharp?.takeIf { it.second == Triple(scale, off.x, off.y) }?.first

        val layer = Modifier.align(Alignment.Center).size(cwDp, chDp).graphicsLayer {
            scaleX = scale
            scaleY = scale
            translationX = off.x
            translationY = off.y
        }

        Box(
            Modifier.fillMaxSize()
                .pointerInput(tool, cw, vw, vh) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        do {
                            val ev = awaitPointerEvent()
                            val n = ev.changes.count { it.pressed }
                            if (n >= 2 || (scale > 1.01f && tool == Tool.None)) {
                                val z = ev.calculateZoom()
                                val pan = ev.calculatePan()
                                val c = ev.calculateCentroid(useCurrent = true)
                                if (c.isSpecified && (z != 1f || pan != Offset.Zero)) {
                                    val ns = (scale * z).coerceIn(1f, 5f)
                                    val cc = c - Offset(vw / 2f, vh / 2f)
                                    val no = cc - (cc - off) * (ns / scale) + pan
                                    scale = ns
                                    off = clamp(no, ns)
                                    zoomNow(ns > 1.01f)
                                    ev.changes.forEach { if (it.positionChanged()) it.consume() }
                                }
                            }
                        } while (ev.changes.any { it.pressed })
                        if (scale < 1.03f) {
                            scale = 1f
                            off = Offset.Zero
                            zoomNow(false)
                        }
                    }
                }
                .then(
                    if (tool == Tool.None) Modifier.pointerInput(cw, vw, vh) {
                        detectTapGestures(
                            onTap = { tapNow() },
                            onDoubleTap = { pos ->
                                val from = scale
                                val fromOff = off
                                val to = if (from > 1.01f) 1f else 2.5f
                                val cc = pos - Offset(vw / 2f, vh / 2f)
                                val target = if (to == 1f) Offset.Zero else clamp(cc - (cc - fromOff) * (to / from), to)
                                scope.launch {
                                    animate(0f, 1f, animationSpec = spring(stiffness = 500f)) { v, _ ->
                                        scale = from + (to - from) * v
                                        off = fromOff + (target - fromOff) * v
                                    }
                                    zoomNow(to > 1.01f)
                                }
                            },
                        )
                    } else Modifier,
                ),
        ) {
            Box(layer.background(Color.White)) {
                base?.let { Image(it, contentDescription = "Halaman ${index + 1}", modifier = Modifier.fillMaxSize()) }
            }
            if (sharpNow != null) Image(sharpNow, contentDescription = null, modifier = Modifier.fillMaxSize())

            var live by remember { mutableStateOf<List<Offset>?>(null) }
            val draft = HlStroke(index, color, (26f / (cw * scale)).coerceIn(0.006f, 0.06f), emptyList())
            Box(
                layer.pointerInput(tool, color, scale, cw) {
                    when (tool) {
                        Tool.Stabilo -> awaitEachGesture {
                            val down = awaitFirstDown()
                            down.consume()
                            val pts = mutableListOf(down.position)
                            live = pts.toList()
                            var cancelled = false
                            while (true) {
                                val ev = awaitPointerEvent()
                                if (ev.changes.count { it.pressed } >= 2) {
                                    cancelled = true
                                    break
                                }
                                val c = ev.changes.firstOrNull { it.id == down.id } ?: break
                                if (!c.pressed) break
                                if (hypot(c.position.x - pts.last().x, c.position.y - pts.last().y) > 2f) {
                                    pts += c.position
                                    live = pts.toList()
                                }
                                c.consume()
                            }
                            live = null
                            if (!cancelled) {
                                val w = size.width.toFloat().coerceAtLeast(1f)
                                val h = size.height.toFloat().coerceAtLeast(1f)
                                val flat = ArrayList<Float>(pts.size * 2)
                                pts.forEach { p ->
                                    flat += (p.x / w).coerceIn(0f, 1f)
                                    flat += (p.y / h).coerceIn(0f, 1f)
                                }
                                strokeNow(draft.copy(pts = flat, id = System.currentTimeMillis()))
                            }
                        }
                        Tool.Hapus -> detectTapGestures { pos ->
                            val w = size.width.toFloat().coerceAtLeast(1f)
                            val h = size.height.toFloat().coerceAtLeast(1f)
                            val nx = pos.x / w
                            val ny = pos.y / h
                            val hit = strokesNow.map { s ->
                                var best = Float.MAX_VALUE
                                var k = 0
                                while (k + 1 < s.pts.size) {
                                    best = minOf(best, hypot(s.pts[k] - nx, (s.pts[k + 1] - ny) * h / w))
                                    k += 2
                                }
                                s to best - s.w / 2f
                            }.filter { it.second < 0.03f }.minByOrNull { it.second }?.first
                            if (hit != null) eraseNow(hit.id)
                        }
                        Tool.None -> Unit
                    }
                },
            ) {
                StrokesCanvas(strokes, live?.let { it to draft }, Modifier.fillMaxSize())
            }
        }
    }
}

// =====================================================================
// Dialog
// =====================================================================

@Composable
private fun JumpDialog(count: Int, onDismiss: () -> Unit, onGo: (Int) -> Unit) {
    var t by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Tok.Paper,
        title = { Text("Ke halaman", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column {
                InputBox(t, { s -> t = s.filter { it.isDigit() }.take(4) }, "1–$count", keyboard = KeyboardType.Number)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                t.toIntOrNull()?.let { onGo(it - 1) }
                onDismiss()
            }) { Text("Buka", color = Tok.Ink) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal", color = Tok.Ink2) } },
    )
}

@Composable
private fun InputBox(
    value: String,
    onChange: (String) -> Unit,
    placeholder: String,
    minLines: Int = 1,
    keyboard: KeyboardType = KeyboardType.Text,
) {
    BasicTextField(
        value = value, onValueChange = onChange, minLines = minLines,
        textStyle = MaterialTheme.typography.bodyLarge.copy(color = Tok.Ink),
        cursorBrush = SolidColor(Tok.Ink),
        keyboardOptions = KeyboardOptions(keyboardType = keyboard),
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Tok.Surface).padding(14.dp),
        decorationBox = { inner ->
            Box {
                if (value.isEmpty()) Text(placeholder, style = MaterialTheme.typography.bodyLarge, color = Tok.Ink3)
                inner()
            }
        },
    )
}

@Composable
private fun PageNoteDialog(page: Int, initial: String, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var t by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Tok.Paper,
        title = { Text("Catatan hal. ${page + 1}", style = MaterialTheme.typography.titleLarge) },
        text = { Column { InputBox(t, { t = it }, "Poin penting, pertanyaan, rumus…", minLines = 4) } },
        confirmButton = { TextButton(onClick = { onSave(t) }) { Text(if (t.isBlank() && initial.isNotBlank()) "Hapus" else "Simpan", color = Tok.Ink) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal", color = Tok.Ink2) } },
    )
}

@Composable
private fun NotesListDialog(annot: DocAnnot, onDismiss: () -> Unit, onGo: (Int) -> Unit, onToNote: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Tok.Paper,
        title = { Text("Catatan halaman", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                annot.notes.sortedBy { it.page }.forEach { n ->
                    Column(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Tok.Surface)
                            .clickable { onGo(n.page) }.padding(12.dp),
                    ) {
                        Text("Hal. ${n.page + 1}", style = MaterialTheme.typography.labelLarge, color = Tok.Ink3)
                        Text(n.text, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onToNote) { Text("Jadikan catatan", color = Tok.Ink) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Tutup", color = Tok.Ink2) } },
    )
}

@Composable
private fun AskPageDialog(page: Int, onDismiss: () -> Unit, onAsk: (String) -> Unit) {
    var t by remember { mutableStateOf("") }
    val quick = listOf(
        "Jelaskan halaman ini dengan bahasa sederhana",
        "Ringkas poin pentingnya",
        "Buat 3 soal latihan dari halaman ini",
        "Terjemahkan ke Bahasa Indonesia",
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Tok.Paper,
        title = { Text("Tanya hal. ${page + 1}", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                quick.forEach { q ->
                    Text(
                        q, style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Tok.Surface)
                            .clickable { onAsk(q) }.padding(horizontal = 14.dp, vertical = 10.dp),
                    )
                }
                InputBox(t, { t = it }, "Atau tulis pertanyaanmu…", minLines = 2)
            }
        },
        confirmButton = { TextButton(onClick = { if (t.isNotBlank()) onAsk(t.trim()) }) { Text("Tanya", color = Tok.Ink) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal", color = Tok.Ink2) } },
    )
}

/** Teks satu halaman dari hasil DocText ("[Halaman N]" per halaman). */
fun pageTextOf(all: String, page: Int): String {
    val head = "[Halaman ${page + 1}]"
    val start = all.indexOf(head)
    if (start < 0) return ""
    val from = start + head.length
    val next = all.indexOf("[Halaman ", from)
    return all.substring(from, if (next < 0) all.length else next).trim()
}

/** Dipakai vm: gambar + teks halaman untuk ditanyakan ke AI. */
suspend fun preparePage(ctx: Context, file: File, page: Int): Pair<String?, String> = withContext(Dispatchers.IO) {
    val img = runCatching { pageImageForAi(ctx, file, page) }.getOrNull()
    val text = runCatching { pageTextOf(DocText.extract(ctx, file), page) }.getOrDefault("")
    img to text.take(6000)
}
