package id.sinau.ui

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import id.sinau.container
import kotlinx.coroutines.delay

sealed interface Route {
    data class CoursePage(val id: Int, val tab: CourseTab) : Route
    data class TaskDetail(val id: Int) : Route
    data class Pdf(val path: String, val title: String) : Route
    data object Notes : Route
    data class Editor(val noteId: Long?, val courseId: Int?) : Route
}

class Nav(private val push: (Route) -> Unit, val pop: () -> Unit) {
    fun course(id: Int, tab: CourseTab = CourseTab.Materi) = push(Route.CoursePage(id, tab))
    fun task(id: Int) = push(Route.TaskDetail(id))
    fun pdf(path: String, title: String) = push(Route.Pdf(path, title))
    fun notes() = push(Route.Notes)
    fun editor(noteId: Long?, courseId: Int?) = push(Route.Editor(noteId, courseId))
}

@Composable
fun SinauRoot() {
    val app = LocalContext.current.container
    var loggedIn by remember { mutableStateOf(app.cookies.hasSession()) }
    if (!loggedIn) {
        LoginScreen(onLoggedIn = { loggedIn = true })
    } else {
        MainShell(onSessionExpired = {
            app.cookies.clear(alsoWebView = false) // sesi CAS tetap ada → masuk ulang otomatis
            loggedIn = false
        })
    }
}

@Composable
private fun MainShell(onSessionExpired: () -> Unit) {
    val ctx = LocalContext.current
    val vm: AppViewModel = viewModel { AppViewModel(ctx.container.repo, ctx.applicationContext) }
    var tab by rememberSaveable { mutableStateOf(Tab.Beranda) }
    val stack = remember { mutableStateListOf<Route>() }
    val nav = remember { Nav(push = { stack.add(it) }, pop = { if (stack.isNotEmpty()) stack.removeAt(stack.lastIndex) }) }
    val expired by vm.expired.collectAsStateWithLifecycle()
    val message by vm.message.collectAsStateWithLifecycle()
    val notifs by vm.notifs.collectAsStateWithLifecycle()
    val lifecycle = LocalLifecycleOwner.current.lifecycle

    LaunchedEffect(Unit) { vm.refreshIfStale() }
    // Selama app terlihat: cek presensi tiap 2 menit (hanya kalau ada kuliah yang sedang berjalan).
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
    BackHandler(enabled = stack.isNotEmpty() && stack.last() !is Route.Editor) { nav.pop() }

    Column(Modifier.fillMaxSize().background(Tok.Paper)) {
        Box(Modifier.weight(1f)) {
            when (val top = stack.lastOrNull()) {
                null -> when (tab) {
                    Tab.Beranda -> HomeScreen(vm, nav) { tab = it }
                    Tab.Agenda -> AgendaScreen(vm, nav)
                    Tab.Tugas -> TugasScreen(vm, nav)
                    Tab.Materi -> MateriScreen(vm, nav)
                    Tab.Notif -> NotifScreen(vm, nav)
                }
                is Route.CoursePage -> key(top) { CourseScreen(vm, nav, top.id, top.tab) }
                is Route.TaskDetail -> key(top) { TaskDetailScreen(vm, nav, top.id) }
                is Route.Pdf -> key(top) { PdfViewerScreen(top.path, top.title, nav.pop) }
                Route.Notes -> NotesScreen(vm, nav)
                is Route.Editor -> key(top) { NoteEditorScreen(vm, top.noteId, top.courseId, onClose = nav.pop) }
            }
        }
        if (stack.isEmpty()) BottomBar(tab, notifs.count { it.unread }) { tab = it }
    }
}
