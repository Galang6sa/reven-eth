package id.sinau.ui

import android.widget.Toast
import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import id.sinau.container
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableStateFlow

sealed interface Route {
    data class CoursePage(val id: Int, val tab: CourseTab) : Route
    data class TaskDetail(val id: Int) : Route
    /** [original] = file asli bila [path] hasil konversi PPT/DOC; [page] mulai dari 0. */
    data class Pdf(val path: String, val title: String, val original: String? = null, val page: Int = 0, val courseId: Int? = null) : Route
    data object Notes : Route
    data object Notifs : Route
    data object Settings : Route
    /** [courseId] terisi = chat khusus matkul itu. */
    data class Ai(val prompt: String?, val courseId: Int? = null, val nonce: Long = System.nanoTime()) : Route
    data class Editor(val noteId: Long?, val courseId: Int?) : Route
    data class ExamPage(val id: Int) : Route
    data object Alarms : Route
    data object Kehadiran : Route
    data object Study : Route
    data object Search : Route
    data object Wrapped : Route
    data class Glossary(val courseId: Int?) : Route
    data class Prep(val examId: Int) : Route
    data class Recorder(val courseId: Int?) : Route
    data object AiLog : Route
    data object Memory : Route
    data object Owner : Route
}

class Nav(private val push: (Route) -> Unit, val pop: () -> Unit) {
    fun course(id: Int, tab: CourseTab = CourseTab.Ringkasan) = push(Route.CoursePage(id, tab))
    fun task(id: Int) = push(Route.TaskDetail(id))
    fun pdf(path: String, title: String, original: String? = null, page: Int = 0, courseId: Int? = null) =
        push(Route.Pdf(path, title, original, page, courseId))
    fun notes() = push(Route.Notes)
    fun notifs() = push(Route.Notifs)
    fun settings() = push(Route.Settings)
    fun ai(prompt: String?, courseId: Int? = null) = push(Route.Ai(prompt, courseId))
    fun editor(noteId: Long?, courseId: Int?) = push(Route.Editor(noteId, courseId))
    fun exam(id: Int) = push(Route.ExamPage(id))
    fun alarms() = push(Route.Alarms)
    fun kehadiran() = push(Route.Kehadiran)
    fun study() = push(Route.Study)
    fun search() = push(Route.Search)
    fun wrapped() = push(Route.Wrapped)
    fun glossary(courseId: Int?) = push(Route.Glossary(courseId))
    fun prep(examId: Int) = push(Route.Prep(examId))
    fun recorder(courseId: Int?) = push(Route.Recorder(courseId))
    fun aiLog() = push(Route.AiLog)
    fun memory() = push(Route.Memory)
    fun owner() = push(Route.Owner)
    /** Buka tab/tujuan lewat jalur deep link yang sama dengan notifikasi & widget ("tugas", "agenda", "materi", "home"). */
    fun open(target: String) { DeepLinks.target.value = target }
}

/** Teks/gambar yang dibagikan dari app lain, menunggu dibuka di chat. */
object SharedIn {
    class Payload(val text: String?, val uris: List<android.net.Uri>)
    val payload = MutableStateFlow<Payload?>(null)
    fun take(): Payload? = payload.value.also { payload.value = null }
}

/** Tujuan yang diminta dari luar app (widget, tile, notifikasi). Diisi oleh MainActivity. */
object DeepLinks {
    val target = MutableStateFlow<String?>(null)
}

@Composable
fun SinauRoot() {
    val ctx = LocalContext.current
    // Gerbang izin pemilik (hanya bila persetujuan online diaktifkan di sinau-online.properties).
    val gate by id.sinau.system.Online.gate.collectAsStateWithLifecycle()
    val onlineScope = rememberCoroutineScope()
    var firstCheck by remember { mutableStateOf(true) }
    // Cek izin saat app dibuka, lalu tiap kali app dibuka lagi bila cek terakhir lebih dari 3 jam lalu.
    androidx.lifecycle.compose.LifecycleResumeEffect(Unit) {
        if (id.sinau.system.Online.enabled) {
            val force = firstCheck
            firstCheck = false
            onlineScope.launch {
                if (force) id.sinau.system.Online.refresh(ctx) else id.sinau.system.Online.refreshIfStale(ctx)
            }
        }
        onPauseOrDispose { }
    }
    // Kunci tepat saat masa langganan habis walau app sedang terbuka.
    val until by id.sinau.system.Online.until.collectAsStateWithLifecycle()
    LaunchedEffect(until) {
        val u = until
        if (u != null) {
            val wait = u - id.sinau.system.Online.nowMs(ctx)
            if (wait > 0) delay(wait + 1_000)
            id.sinau.system.Online.init(ctx)
        }
    }
    val g = gate
    if (g is id.sinau.system.Online.Gate.Locked) {
        GateScreen(g)
        return
    }
    val app = ctx.container
    var loggedIn by remember { mutableStateOf(app.cookies.hasSession()) }
    if (!loggedIn) {
        LoginScreen(onLoggedIn = { loggedIn = true })
    } else {
        MainShell(
            onSessionExpired = {
                app.cookies.clear(alsoWebView = false) // sesi CAS tetap ada → masuk ulang otomatis
                loggedIn = false
            },
            onLogout = {
                app.cookies.clear(alsoWebView = true)
                loggedIn = false
            },
        )
    }
}

@Composable
private fun MainShell(onSessionExpired: () -> Unit, onLogout: () -> Unit) {
    val ctx = LocalContext.current
    val vm: AppViewModel = viewModel { AppViewModel(ctx.container.repo, ctx.applicationContext) }
    var tab by rememberSaveable { mutableStateOf(Tab.Beranda) }
    val stack = remember { mutableStateListOf<Route>() }
    val nav = remember { Nav(push = { stack.add(it) }, pop = { if (stack.isNotEmpty()) stack.removeAt(stack.lastIndex) }) }
    val expired by vm.expired.collectAsStateWithLifecycle()
    val message by vm.message.collectAsStateWithLifecycle()
    val link by DeepLinks.target.collectAsStateWithLifecycle()
    val kontrak by vm.kontrakPrompt.collectAsStateWithLifecycle()
    val lifecycle = LocalLifecycleOwner.current.lifecycle

    LaunchedEffect(Unit) { vm.refreshIfStale() }
    // Cek versi baru di GitHub Releases (paling sering 2× sehari).
    LaunchedEffect(Unit) { id.sinau.system.Updates.check(ctx) }
    // Tur perkenalan bersama Blek: sekali setelah login (atau diputar ulang dari Pengaturan).
    LaunchedEffect(Unit) { Tour.checkFirst(ctx) }
    if (Tour.visible) TourDialog(onDone = { Tour.finish(ctx) })
    // Selama app terlihat: tiap 2 menit cek notif ETHOL (kuliah pengganti) dan presensi kuliah yang berjalan.
    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                vm.pollNotifs()
                vm.checkPresensi()
                delay(120_000)
            }
        }
    }
    LaunchedEffect(expired) {
        if (expired) { vm.expired.value = false; onSessionExpired() }
    }
    LaunchedEffect(message) {
        message?.let { Toast.makeText(ctx, it, Toast.LENGTH_SHORT).show(); vm.message.value = null }
    }
    LaunchedEffect(link) {
        val l = link
        when {
            l == null -> {}
            l == "capture" -> nav.editor(null, vm.currentCourseId())
            l == "notif" -> nav.notifs()
            l == "ai" -> nav.ai(null)
            l == "home" || l == "presensi" -> { stack.clear(); tab = Tab.Beranda; vm.checkPresensi() }
            l == "tugas" -> { stack.clear(); tab = Tab.Tugas }
            l.startsWith("course:") -> l.substringAfter(':').toIntOrNull()?.let { nav.course(it) }
            l == "agenda" -> { stack.clear(); tab = Tab.Agenda }
            l == "materi" -> { stack.clear(); tab = Tab.Materi }
            l == "belajar" -> nav.study()
            l == "share" -> {
                stack.clear()
                SharedIn.take()?.let { p -> vm.fromShare(p.text, p.uris) }
                nav.ai(null)
            }
            l == "cari" -> nav.search()
            l == "rekam" -> nav.recorder(null)
            l == "pemilik" -> nav.owner()
            // Dari tombol "Presensi sekarang" di notifikasi: presensi_now:<courseId>:<key>
            l.startsWith("presensi_now:") -> {
                stack.clear(); tab = Tab.Beranda
                val parts = l.split(':')
                parts.getOrNull(1)?.toIntOrNull()?.let { id -> vm.submitPresensi(id, parts.getOrNull(2)?.ifBlank { null }) }
                vm.checkPresensi()
            }
            l.startsWith("task:") -> l.substringAfter(':').toIntOrNull()?.let { nav.task(it) }
            l.startsWith("exam:") -> l.substringAfter(':').toIntOrNull()?.let { nav.exam(it) }
            l == "alarms" -> nav.alarms()
            l == "kehadiran" -> nav.kehadiran()
        }
        if (l != null) DeepLinks.target.value = null
    }
    BackHandler(enabled = stack.isNotEmpty() && stack.last() !is Route.Editor) { nav.pop() }

    val reduced = rememberReducedMotion()
    Box(Modifier.fillMaxSize().background(Tok.Paper)) {
        // Layar baru meluncur dari kanan; kembali meluncur dari kiri. Kedalaman tumpukan menentukan arah.
        AnimatedContent(
            targetState = stack.lastOrNull() to stack.size,
            transitionSpec = {
                if (reduced) {
                    EnterTransition.None togetherWith ExitTransition.None
                } else {
                    val dir = if (targetState.second > initialState.second) 1 else -1
                    (slideInHorizontally(tween(300, easing = FastOutSlowInEasing)) { w -> dir * w / 4 } + fadeIn(tween(220)))
                        .togetherWith(slideOutHorizontally(tween(300, easing = FastOutSlowInEasing)) { w -> -dir * w / 10 } + fadeOut(tween(160)))
                        .using(SizeTransform(clip = false))
                }
            },
            label = "layar",
        ) { (top, _) ->
            // Tiap layar mencatat kapan ia mulai tampil, untuk animasi "muncul bergantian".
            CompositionLocalProvider(LocalScreenStart provides remember { SystemClock.uptimeMillis() }) {
                Box(Modifier.fillMaxSize().background(Tok.Paper)) {
                    ShellContent(top, tab, { tab = it }, vm, nav, onLogout, reduced)
                }
            }
        }
        kontrak?.let { p -> KontrakDialog(p, onAgree = { vm.agreeKontrak() }, onDismiss = { vm.dismissKontrak() }) }
    }
}

@Composable
private fun BoxScope.ShellContent(
    top: Route?,
    tab: Tab,
    setTab: (Tab) -> Unit,
    vm: AppViewModel,
    nav: Nav,
    onLogout: () -> Unit,
    reduced: Boolean,
) {
    when (top) {
        null -> {
            // Ganti tab: memudar singkat, bilah navigasi tetap diam di tempat.
            AnimatedContent(
                targetState = tab,
                transitionSpec = {
                    if (reduced) EnterTransition.None togetherWith ExitTransition.None
                    else fadeIn(tween(220, delayMillis = 60)) togetherWith fadeOut(tween(120))
                },
                label = "tab",
            ) { t ->
                CompositionLocalProvider(LocalScreenStart provides remember { SystemClock.uptimeMillis() }) {
                when (t) {
                    Tab.Beranda -> HomeScreen(vm, nav, setTab)
                    Tab.Agenda -> AgendaScreen(vm, nav)
                    Tab.Tugas -> TugasScreen(vm, nav)
                    Tab.Materi -> MateriScreen(vm, nav)
                }
                }
            }
            FloatingNav(
                current = tab,
                onSelect = setTab,
                onAi = { nav.ai(null) },
                modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 12.dp),
            )
        }
        is Route.CoursePage -> key(top) { CourseScreen(vm, nav, top.id, top.tab) }
        is Route.TaskDetail -> key(top) { TaskDetailScreen(vm, nav, top.id) }
        is Route.Pdf -> key(top) { DocViewerScreen(vm, nav, top.path, top.title, top.original, top.page, top.courseId) }
        Route.Notes -> NotesScreen(vm, nav)
        Route.Notifs -> NotifScreen(vm, nav)
        Route.Settings -> SettingsScreen(vm, nav, onLogout)
        is Route.Ai -> key(top) { AiScreen(vm, nav, top.prompt, top.courseId) }
        is Route.Editor -> key(top) { NoteEditorScreen(vm, top.noteId, top.courseId, onClose = nav.pop) }
        is Route.ExamPage -> key(top) { ExamScreen(vm, nav, top.id) }
        Route.Alarms -> AlarmScreen(vm, nav)
        Route.Kehadiran -> KehadiranScreen(vm, nav)
        Route.Study -> StudyScreen(vm, nav)
        Route.Search -> SearchScreen(vm, nav)
        Route.Wrapped -> WrappedScreen(vm, nav)
        is Route.Glossary -> key(top) { GlossaryScreen(vm, nav, top.courseId) }
        is Route.Prep -> key(top) { PrepScreen(vm, nav, top.examId) }
        is Route.Recorder -> key(top) { RecorderScreen(vm, nav, top.courseId) }
        Route.AiLog -> AiLogScreen(vm, nav)
        Route.Memory -> MemoryScreen(vm, nav)
        Route.Owner -> OwnerScreen(vm, nav)
    }
}
