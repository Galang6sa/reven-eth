package id.sinau.ui

import android.webkit.CookieManager
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import id.sinau.container
import kotlinx.coroutines.launch

private const val START = "https://ethol.pens.ac.id/api/auth/cas-redirect"

@Composable
fun LoginScreen(onLoggedIn: () -> Unit) {
    val app = LocalContext.current.container
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf<String?>(null) }

    val tryFinish: () -> Unit = {
        if (!busy) {
            busy = true
            scope.launch {
                CookieManager.getInstance().flush()
                app.cookies.importFromWebView()
                val ok = runCatching { app.api.validasiToken() }.isSuccess
                busy = false
                if (ok) onLoggedIn() else note = "Login belum terdeteksi. Selesaikan login SSO dulu."
            }
        }
    }

    Column(Modifier.fillMaxSize().background(Tok.Paper).statusBarsPadding()) {
        Column(Modifier.padding(20.dp)) {
            Text("Masuk", style = MaterialTheme.typography.displayLarge)
            Spacer(Modifier.height(6.dp))
            Text(
                "Login SSO PENS seperti biasa. Password tidak disimpan; Sinau hanya menyimpan sesi login, terenkripsi di HP ini.",
                style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2,
            )
            note?.let {
                Spacer(Modifier.height(10.dp))
                Tag(it, Tok.CardMuted, Tok.Ink)
            }
        }
        AndroidView(
            factory = { c ->
                WebView(c).apply {
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                    webViewClient = object : WebViewClient() {
                        override fun onPageFinished(view: WebView?, url: String?) {
                            if (isEtholPage(url)) tryFinish()
                        }
                        override fun doUpdateVisitedHistory(view: WebView?, url: String?, isReload: Boolean) {
                            if (isEtholPage(url)) tryFinish()
                        }
                    }
                    loadUrl(START)
                }
            },
            modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 12.dp)
                .clip(RoundedCornerShape(24.dp)).border(1.dp, Tok.Line, RoundedCornerShape(24.dp)),
        )
        PillButton(
            "Sudah login? Lanjutkan", onClick = tryFinish,
            modifier = Modifier.align(Alignment.CenterHorizontally).navigationBarsPadding().padding(16.dp),
        )
    }
}

private fun isEtholPage(url: String?) =
    url != null && url.startsWith("https://ethol.pens.ac.id/") && !url.contains("/api/auth/")
