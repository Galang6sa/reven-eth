package id.sinau.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import id.sinau.container

sealed interface Route {
    data class CourseDetail(val id: Int) : Route
    data class Editor(val noteId: Long?, val courseId: Int?) : Route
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
    val vm: AppViewModel = viewModel { AppViewModel(ctx.container.repo) }
    var tab by rememberSaveable { mutableStateOf(Tab.Today) }
    val stack = remember { mutableStateListOf<Route>() }
    val expired by vm.expired.collectAsStateWithLifecycle()
    val pop: () -> Unit = { if (stack.isNotEmpty()) stack.removeAt(stack.lastIndex) }

    LaunchedEffect(Unit) { vm.refreshIfStale() }
    LaunchedEffect(expired) {
        if (expired) { vm.expired.value = false; onSessionExpired() }
    }
    BackHandler(enabled = stack.isNotEmpty() && stack.last() !is Route.Editor, onBack = pop)

    Box(Modifier.fillMaxSize().background(Tok.Paper)) {
        when (val top = stack.lastOrNull()) {
            null -> {
                when (tab) {
                    Tab.Today -> TodayScreen(vm)
                    Tab.Agenda -> AgendaScreen(vm)
                    Tab.Matkul -> MatkulScreen(vm, onOpen = { stack.add(Route.CourseDetail(it)) })
                    Tab.Brain -> BrainScreen(vm, onOpen = { stack.add(Route.Editor(it, null)) })
                }
                FloatingNav(
                    current = tab,
                    onSelect = { tab = it },
                    onCapture = { stack.add(Route.Editor(null, vm.currentCourseId())) },
                    modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 12.dp),
                )
            }
            is Route.CourseDetail -> CourseDetailScreen(
                vm, top.id, onBack = pop,
                onNote = { noteId, courseId -> stack.add(Route.Editor(noteId, courseId)) },
            )
            is Route.Editor -> key(top) { NoteEditorScreen(vm, top.noteId, top.courseId, onClose = pop) }
        }
    }
}
