package id.sinau.ui

import android.widget.Toast
import androidx.activity.compose.BackHandler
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
import kotlinx.coroutines.flow.MutableStateFlow

sealed interface Route {
    data class CoursePage(val id: Int, val tab: CourseTab) : Route
    data class TaskDetail(val id: Int) : Route
    data class Pdf(val path: String, val title: String) : Route
    data object Notes : Route
    data object Notifs : Route
    data object Settings : Route
    data class Ai(val prompt: String?, val nonce: Long = System.nanoTime()) : Route
    data class Editor(val noteId: Long?, val courseId: Int?) : Route
}

class Nav(private val push: (Route) -> Unit, val pop: () -> Unit) {
    fun course(id: Int, tab: CourseTab = CourseTab.Materi) = push(Route.CoursePage(id, tab))
    fun task(id: Int) = push(Route.TaskDetail(id))
    fun pdf(path: String, title: String) = push(Route.Pdf(path, title))
    fun notes() = push(Route.Notes)
    fun notifs() = push(Route.Notifs)
    fun settings() = push(Route.Settings)
    fun ai(prompt: String?) = push(Route.Ai(prompt))
    fun editor(noteId: Long?, courseId: Int?) = push(Route.Editor(noteId, courseId))
}

/** Tujuan yang diminta dari luar app (widget, tile, notifikasi). Diisi oleh MainActivity. */
object DeepLinks {
    val target = MutableStateFlow<String?>(null)
}

@Composable
fun SinauRoot() {
    val app = LocalContext.current.container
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
    val lifecycle = LocalLifecycleOwner.current.lifecycle

    LaunchedEffect(Unit) { vm.refreshIfStale() }
    // Selama app terlihat: cek presensi tiap 2 menit (hanya saat ada kuliah berjalan).
    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) { vm.checkPresensi(); delay(120_000) }
        }
    }
    LaunchedEffect(expired) {
        if (expired) { vm.expired.value = false; onSessionExpired() }
    }
    LaunchedEffect(message) {
        message?.let { Toast.makeText(ctx, it, Toast.LENGTH_SHORT).show(); vm.message.value = null }
    }
    LaunchedEffect(link) {
        when (link) {
            "capture" -> nav.editor(null, vm.currentCourseId())
            "notif" -> nav.notifs()
            "ai" -> nav.ai(null)
            "home", "presensi" -> { stack.clear(); tab = Tab.Beranda; vm.checkPresensi() }
        }
        if (link != null) DeepLinks.target.value = null
    }
    BackHandler(enabled = stack.isNotEmpty() && stack.last() !is Route.Editor) { nav.pop() }

    Box(Modifier.fillMaxSize().background(Tok.Paper)) {
        when (val top = stack.lastOrNull()) {
            null -> {
                when (tab) {
                    Tab.Beranda -> HomeScreen(vm, nav) { tab = it }
                    Tab.Agenda -> AgendaScreen(vm, nav)
                    Tab.Tugas -> TugasScreen(vm, nav)
                    Tab.Materi -> MateriScreen(vm, nav)
                }
                FloatingNav(
                    current = tab,
                    onSelect = { tab = it },
                    onAi = { nav.ai(null) },
                    modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 12.dp),
                )
            }
            is Route.CoursePage -> key(top) { CourseScreen(vm, nav, top.id, top.tab) }
            is Route.TaskDetail -> key(top) { TaskDetailScreen(vm, nav, top.id) }
            is Route.Pdf -> key(top) { PdfViewerScreen(top.path, top.title, nav.pop) }
            Route.Notes -> NotesScreen(vm, nav)
            Route.Notifs -> NotifScreen(vm, nav)
            Route.Settings -> SettingsScreen(vm, nav, onLogout)
            is Route.Ai -> key(top) { AiScreen(vm, nav, top.prompt) }
            is Route.Editor -> key(top) { NoteEditorScreen(vm, top.noteId, top.courseId, onClose = nav.pop) }
        }
    }
}
