package id.sinau

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import id.sinau.system.Launch
import id.sinau.ui.BlekStyle
import id.sinau.ui.DeepLinks
import id.sinau.ui.SinauRoot
import id.sinau.ui.SinauTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
        )
        handle(intent)
        BlekStyle.load(this)
        setContent { SinauTheme { SinauRoot() } }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handle(intent)
    }

    /** Widget, tile, dan notifikasi membuka layar tertentu lewat extra "sinau_open". */
    private fun handle(i: Intent?) {
        val target = i?.getStringExtra(Launch.EXTRA) ?: return
        DeepLinks.target.value = target
        i.removeExtra(Launch.EXTRA)
    }
}
