package id.sinau

import android.content.Intent
import id.sinau.ui.SharedIn
import androidx.core.content.IntentCompat
import android.net.Uri
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import id.sinau.system.Launch
import id.sinau.ui.BlekStyle
import id.sinau.ui.CourseStyle
import id.sinau.ui.DeepLinks
import id.sinau.ui.SinauRoot
import id.sinau.ui.SinauTheme
import id.sinau.ui.Tok

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Tok.load(this)
        // Ikon bilah sistem diatur ulang oleh SinauTheme setiap kali tema berganti.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { Tok.dark },
            navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { Tok.dark },
        )
        handle(intent)
        BlekStyle.load(this)
        CourseStyle.load(this)
        setContent { SinauTheme { SinauRoot() } }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handle(intent)
    }

    /** Widget, tile, dan notifikasi membuka layar tertentu lewat extra "sinau_open". */
    private fun handle(i: Intent?) {
        if (i == null) return
        // Dibagikan dari app lain (mis. WA): teks dan/atau gambar → chat AI.
        if (i.action == Intent.ACTION_SEND || i.action == Intent.ACTION_SEND_MULTIPLE) {
            val text = i.getStringExtra(Intent.EXTRA_TEXT) ?: i.getStringExtra(Intent.EXTRA_SUBJECT)
            val uris = if (i.action == Intent.ACTION_SEND) {
                listOfNotNull(IntentCompat.getParcelableExtra(i, Intent.EXTRA_STREAM, Uri::class.java))
            } else {
                IntentCompat.getParcelableArrayListExtra(i, Intent.EXTRA_STREAM, Uri::class.java).orEmpty()
            }
            val images = if (i.type?.startsWith("image/") == true || i.type == "*/*") uris else emptyList()
            SharedIn.payload.value = SharedIn.Payload(text, images)
            DeepLinks.target.value = "share"
            i.action = Intent.ACTION_MAIN
            return
        }
        val target = i.getStringExtra(Launch.EXTRA) ?: return
        DeepLinks.target.value = target
        i.removeExtra(Launch.EXTRA)
    }
}
