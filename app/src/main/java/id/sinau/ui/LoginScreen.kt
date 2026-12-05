package id.sinau.ui

import android.graphics.Bitmap
import android.net.Uri
import android.view.View
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import id.sinau.container
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val START = "https://ethol.pens.ac.id/api/auth/cas-redirect"

private enum class LoginStep { Sambut, Sso }

private enum class Cek { Diam, Memeriksa, Berhasil }

/**
 * Alur masuk: layar sambutan → halaman SSO resmi PENS → "berhasil masuk".
 * Halaman SSO dimuat sejak awal di belakang layar sambutan, jadi kalau sesi SSO masih ada
 * (mis. sesi ETHOL habis), Sinau masuk sendiri tanpa perlu diketuk.
 * Password hanya diketik di halaman resmi PENS; Sinau cuma menyimpan cookie sesi.
 */
@Composable
fun LoginScreen(onLoggedIn: () -> Unit) {
    val app = LocalContext.current.container
    val scope = rememberCoroutineScope()
    val reduced = rememberReducedMotion()

    var step by rememberSaveable { mutableStateOf(LoginStep.Sambut) }
    var cek by remember { mutableStateOf(Cek.Diam) }
    var note by remember { mutableStateOf<String?>(null) }
    var progress by remember { mutableIntStateOf(0) }
    var pageUrl by remember { mutableStateOf<String?>(null) }
    var loadError by remember { mutableStateOf(false) }
    var web by remember { mutableStateOf<WebView?>(null) }

    val tryFinish: () -> Unit = {
        if (cek == Cek.Diam) {
            cek = Cek.Memeriksa
            scope.launch {
                CookieManager.getInstance().flush()
                app.cookies.importFromWebView()
                val ok = runCatching { app.api.validasiToken() }.isSuccess
                if (ok) {
                    note = null
                    cek = Cek.Berhasil
                } else {
                    cek = Cek.Diam
                    note = "Login belum terdeteksi. Selesaikan login SSO dulu."
                }
            }
        }
    }

    LaunchedEffect(cek) {
        if (cek == Cek.Berhasil) {
            delay(if (reduced) 300 else 1_100)
            onLoggedIn()
        }
    }

    BackHandler(enabled = step == LoginStep.Sso && cek == Cek.Diam) { step = LoginStep.Sambut }

    Box(Modifier.fillMaxSize().background(Tok.Paper)) {
        // Lapisan bawah: halaman SSO. Bergeser sedikit dari kanan saat dibuka.
        val shift by animateFloatAsState(
            if (step == LoginStep.Sso || reduced) 0f else 0.08f,
            tween(320, easing = FastOutSlowInEasing), label = "sso",
        )
        Column(
            Modifier.fillMaxSize().graphicsLayer { translationX = shift * size.width }
                .statusBarsPadding().navigationBarsPadding().imePadding(),
        ) {
            SsoHeader(pageUrl, loading = progress in 1..99 && !loadError, onBack = { step = LoginStep.Sambut })
            SsoProgress(progress, visible = !loadError)
            Box(
                Modifier.weight(1f).fillMaxWidth().padding(horizontal = 12.dp)
                    .clip(RoundedCornerShape(24.dp)).border(1.dp, Tok.Line, RoundedCornerShape(24.dp)),
            ) {
                AndroidView(
                    factory = { c ->
                        WebView(c).apply {
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                            webChromeClient = object : WebChromeClient() {
                                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                    progress = newProgress
                                }
                            }
                            webViewClient = object : WebViewClient() {
                                override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                                    pageUrl = url
                                }
                                override fun onPageFinished(view: WebView?, url: String?) {
                                    if (isEtholPage(url)) tryFinish()
                                }
                                override fun doUpdateVisitedHistory(view: WebView?, url: String?, isReload: Boolean) {
                                    pageUrl = url
                                    if (isEtholPage(url)) tryFinish()
                                }
                                override fun onReceivedError(view: WebView?, request: WebResourceRequest?, error: WebResourceError?) {
                                    if (request?.isForMainFrame == true) loadError = true
                                }
                            }
                            loadUrl(START)
                        }.also { web = it }
                    },
                    update = { v ->
                        // Selama layar sambutan menutupi, isi halaman SSO tidak dibacakan TalkBack.
                        v.importantForAccessibility =
                            if (step == LoginStep.Sso) View.IMPORTANT_FOR_ACCESSIBILITY_AUTO
                            else View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
                    },
                    onRelease = { v -> v.stopLoading(); v.destroy() },
                    modifier = Modifier.fillMaxSize(),
                )
                if (loadError) {
                    SsoError(onRetry = {
                        loadError = false
                        progress = 0
                        web?.loadUrl(START)
                    })
                }
            }
            SsoFooter(note, onContinue = tryFinish)
        }

        // Lapisan tengah: layar sambutan.
        AnimatedVisibility(
            visible = step == LoginStep.Sambut,
            enter = if (reduced) EnterTransition.None
            else fadeIn(tween(220)) + slideInHorizontally(tween(320, easing = FastOutSlowInEasing)) { -it / 6 },
            exit = if (reduced) ExitTransition.None
            else fadeOut(tween(200)) + slideOutHorizontally(tween(320, easing = FastOutSlowInEasing)) { -it / 6 },
        ) {
            Welcome(onStart = { step = LoginStep.Sso })
        }

        // Lapisan atas: memeriksa sesi / berhasil.
        AnimatedVisibility(
            visible = cek != Cek.Diam,
            enter = if (reduced) EnterTransition.None else fadeIn(tween(180)),
            exit = if (reduced) ExitTransition.None else fadeOut(tween(180)),
        ) {
            Checking(done = cek == Cek.Berhasil)
        }
    }
}

/** Lapisan penutup menahan sentuhan supaya tidak tembus ke halaman SSO di bawahnya. */
private fun Modifier.blockTouches() = pointerInput(Unit) {
    awaitPointerEventScope { while (true) awaitPointerEvent() }
}

@Composable
private fun Welcome(onStart: () -> Unit) {
    Column(
        Modifier.fillMaxSize().background(Tok.Paper).blockTouches()
            .statusBarsPadding().navigationBarsPadding()
            .padding(horizontal = 20.dp).padding(top = 12.dp, bottom = 16.dp),
    ) {
        BoxWithConstraints(
            Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(32.dp)).background(Tok.Blue),
        ) {
            val blek = minOf(maxHeight * 0.74f, maxWidth * 0.66f, 250.dp)
            // Lingkaran lembut di belakang Blek: kedalaman tanpa bayangan.
            Box(
                Modifier.align(Alignment.BottomCenter).offset(y = blek * 0.28f)
                    .size(blek * 1.35f).clip(CircleShape).background(Tok.BlueSoft),
            )
            Row(
                Modifier.align(Alignment.TopStart).fillMaxWidth().padding(20.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Sinau", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                Tag("ETHOL · PENS", Tok.Card, Tok.Ink)
            }
            Blek(Pose.Normal, blek, Modifier.align(Alignment.BottomCenter).padding(bottom = 6.dp), on = Tok.Blue)
        }

        Spacer(Modifier.height(24.dp))
        Text("Kuliah jadi lebih ringan.", style = MaterialTheme.typography.displayLarge)
        Spacer(Modifier.height(8.dp))
        Text(
            "Jadwal, presensi, tugas, dan materi ETHOL di satu tempat. Blek ikut mengingatkan.",
            style = MaterialTheme.typography.bodyLarge, color = Tok.Ink2,
        )
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Tag("Presensi 1-tap", Tok.GreenSoft, Tok.GreenInk)
            Tag("Alarm", Tok.PinkSoft, Tok.PinkInk)
            Tag("Tanya AI", Tok.BlueSoft, Tok.BlueInk)
        }

        Spacer(Modifier.height(24.dp))
        PillButton(
            "Masuk dengan SSO PENS", onClick = onStart, icon = Icons.AutoMirrored.Rounded.Login,
            large = true, modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.Top) {
            Icon(Icons.Rounded.Lock, null, tint = Tok.Ink3, modifier = Modifier.padding(top = 1.dp).size(14.dp))
            Spacer(Modifier.width(6.dp))
            Text(
                "Kamu login di halaman resmi PENS. Password tidak disimpan; Sinau hanya menyimpan sesi login, terenkripsi di HP ini.",
                style = MaterialTheme.typography.labelMedium, color = Tok.Ink3,
            )
        }
    }
}

@Composable
private fun SsoHeader(url: String?, loading: Boolean, onBack: () -> Unit) {
    val host = url?.let { runCatching { Uri.parse(it).host }.getOrNull() }
    val secure = url?.startsWith("https://") == true
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CircleIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Kembali", onBack)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text("Login SSO PENS", style = MaterialTheme.typography.titleMedium)
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (secure) {
                    Icon(Icons.Rounded.Lock, "Koneksi aman", tint = Tok.GreenInk, modifier = Modifier.size(12.dp))
                    Spacer(Modifier.width(4.dp))
                }
                Text(
                    host ?: "Membuka…", style = MaterialTheme.typography.labelMedium, color = Tok.Ink3,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Blek(if (loading) Pose.Mikir else Pose.Normal, 48.dp)
    }
}

@Composable
private fun SsoProgress(progress: Int, visible: Boolean) {
    val fill by animateFloatAsState(progress / 100f, tween(250), label = "muat")
    val alpha by animateFloatAsState(if (visible && progress in 1..99) 1f else 0f, tween(300), label = "muat-tampil")
    Box(
        Modifier.fillMaxWidth().padding(horizontal = 28.dp, vertical = 6.dp).height(4.dp)
            .graphicsLayer { this.alpha = alpha }.clip(CircleShape).background(Tok.CardMuted),
    ) {
        Box(Modifier.fillMaxHeight().fillMaxWidth(fill.coerceIn(0.03f, 1f)).clip(CircleShape).background(Tok.Ink))
    }
}

@Composable
private fun SsoError(onRetry: () -> Unit) {
    Column(
        Modifier.fillMaxSize().background(Tok.Paper).blockTouches().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Blek(Pose.Panik, 140.dp)
        Spacer(Modifier.height(12.dp))
        Text("Halaman SSO tidak bisa dibuka", style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
        Spacer(Modifier.height(6.dp))
        Text(
            "Cek koneksi internet, lalu coba lagi. Kalau server PENS sedang gangguan, tunggu sebentar.",
            style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2, textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(16.dp))
        PillButton("Coba lagi", onClick = onRetry, icon = Icons.Rounded.Refresh)
    }
}

@Composable
private fun SsoFooter(note: String?, onContinue: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            note ?: "Sudah login tapi tidak pindah otomatis?",
            style = MaterialTheme.typography.bodyMedium,
            color = if (note != null) Tok.PinkInk else Tok.Ink2,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(12.dp))
        PillButton("Lanjutkan", onClick = onContinue)
    }
}

@Composable
private fun Checking(done: Boolean) {
    val target = if (done) Tok.GreenSoft else Tok.Paper
    val bg by animateColorAsState(target, tween(350), label = "cek")
    Column(
        Modifier.fillMaxSize().background(bg).blockTouches().statusBarsPadding().navigationBarsPadding().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Blek(if (done) Pose.Hadir else Pose.Mikir, 190.dp, on = target)
        Spacer(Modifier.height(20.dp))
        Text(
            if (done) "Berhasil masuk!" else "Memeriksa sesi…",
            style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            if (done) "Menyiapkan jadwal dan presensimu." else "Sebentar, Blek cek ke ETHOL dulu.",
            style = MaterialTheme.typography.bodyMedium, color = Tok.Ink2, textAlign = TextAlign.Center,
        )
    }
}

private fun isEtholPage(url: String?) =
    url != null && url.startsWith("https://ethol.pens.ac.id/") && !url.contains("/api/auth/")
