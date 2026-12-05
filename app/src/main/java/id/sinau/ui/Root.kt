package id.sinau.ui

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import id.sinau.container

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
    var tab by rememberSaveable { mutableStateOf(Tab.Today) }
    Box(Modifier.fillMaxSize().background(Tok.Paper)) {
        when (tab) {
            Tab.Today -> TodayScreen(onSessionExpired)
            else -> ComingSoon(tab)
        }
        FloatingNav(
            current = tab,
            onSelect = { tab = it },
            onCapture = { Toast.makeText(ctx, "Tangkap cepat hadir di Fase 2", Toast.LENGTH_SHORT).show() },
            modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 12.dp),
        )
    }
}

@Composable
private fun ComingSoon(tab: Tab) {
    Column(Modifier.fillMaxSize().statusBarsPadding().padding(20.dp)) {
        Text(tab.label, style = MaterialTheme.typography.displayLarge)
        Spacer(Modifier.height(8.dp))
        Text("Dibangun di fase berikutnya.", style = MaterialTheme.typography.bodyLarge, color = Tok.Ink2)
    }
}
